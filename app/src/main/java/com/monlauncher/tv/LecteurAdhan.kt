package com.monlauncher.tv

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import java.io.File
import kotlin.math.roundToInt

/** Liste les fichiers d'adhan : assets/*.mp3 et assets/adhans/*.mp3 */
object AdhanFichiers {
    private val EXT = listOf(".mp3", ".m4a", ".ogg", ".aac", ".wav")

    fun lister(context: Context): List<String> {
        fun list(dossier: String) = runCatching { context.assets.list(dossier)?.toList() }
            .getOrNull().orEmpty()
            .filter { f -> EXT.any { f.lowercase().endsWith(it) } }
            .map { if (dossier.isEmpty()) it else "$dossier/$it" }
        return (list("") + list("adhans")).sortedBy { nom(it).lowercase() }
    }

    fun nom(chemin: String) =
        chemin.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ')

    /** Le fichier choisi s'il existe, sinon le premier disponible. */
    fun resoudre(context: Context, choix: String): String? {
        val tous = lister(context)
        return if (choix in tous) choix else tous.firstOrNull()
    }
}

/** Joue un adhan au volume voulu, puis remet le volume d'avant. */
class LecteurAdhan(private val context: Context) {

    private var player: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var volumeAvant = -1
    private val audio = context.getSystemService(AudioManager::class.java)

    val enLecture: Boolean get() = player != null || tone != null

    fun jouer(fichier: String, volumePct: Int, onFin: () -> Unit) {
        arreter()
        reglerVolume(volumePct)
        val chemin = AdhanFichiers.resoudre(context, fichier)
        val ok = runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            if (chemin != null) source(mp, chemin)
            else mp.setDataSource(
                context,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: Settings.System.DEFAULT_NOTIFICATION_URI,
            )
            mp.setOnCompletionListener { arreter(); onFin() }
            mp.setOnErrorListener { _, _, _ -> arreter(); onFin(); true }
            mp.prepare()
            mp.start()
            player = mp
        }.onFailure { Log.w("MonAccueil", "Adhan non lu ($chemin), bips de secours", it) }.isSuccess
        if (!ok) bips(onFin)
    }

    private fun source(mp: MediaPlayer, chemin: String) {
        val fd = runCatching { context.assets.openFd(chemin) }.getOrNull()
        if (fd != null) {
            fd.use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        } else {
            // Fichier compressé dans l'APK : on le copie d'abord
            val tmp = File(context.cacheDir, "adhan_tmp")
            context.assets.open(chemin).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            mp.setDataSource(tmp.absolutePath)
        }
    }

    private fun reglerVolume(pct: Int) = runCatching {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        volumeAvant = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val cible = (max * pct / 100f).roundToInt().coerceIn(1, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, cible, 0)
    }

    private fun bips(onFin: () -> Unit) {
        val tg = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()
            ?: run { arreter(); onFin(); return }
        tone = tg
        var n = 0
        handler.post(object : Runnable {
            override fun run() {
                if (n++ >= 10) { arreter(); onFin(); return }
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 600)
                handler.postDelayed(this, 3000)
            }
        })
    }

    fun arreter() {
        handler.removeCallbacksAndMessages(null)
        runCatching { tone?.release() }
        tone = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        if (volumeAvant >= 0) {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volumeAvant, 0) }
            volumeAvant = -1
        }
    }
}
