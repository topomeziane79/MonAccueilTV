package com.monlauncher.tv

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

private const val TAG = "MonAccueil"
const val EXTRA_PRIERE = "priere"

/** Programme la prochaine alarme d'adhan. */
object AdhanScheduler {

    fun nextAdhan(now: LocalDateTime): Pair<Prayer, LocalDateTime>? {
        if (Config.ADHAN_PRIERES.isEmpty()) return null
        for (d in 0L..1L) {
            val date = now.toLocalDate().plusDays(d)
            PrayerTimes.forDate(date)
                .filter { it.isPrayer && it.nameFr in Config.ADHAN_PRIERES }
                .forEach { p ->
                    val at = date.atTime(p.time)
                    if (at.isAfter(now)) return p to at
                }
        }
        return null
    }

    fun scheduleNext(context: Context) {
        // +1 min : évite de reprogrammer la même prière si l'alarme sonne en avance
        val (prayer, at) = nextAdhan(LocalDateTime.now().plusMinutes(1)) ?: return
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, AdhanReceiver::class.java).putExtra(EXTRA_PRIERE, prayer.nameFr),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val show = PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        }.onFailure {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
        Log.i(TAG, "Prochain adhan : ${prayer.nameFr} à $at")
    }

    fun start(context: Context, priere: String) {
        ContextCompat.startForegroundService(
            context,
            Intent(context, AdhanService::class.java).putExtra(EXTRA_PRIERE, priere),
        )
    }
}

/** Reçoit l'alarme (et le redémarrage de la télé) */
class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> {
                val priere = intent.getStringExtra(EXTRA_PRIERE) ?: "Prière"
                runCatching { AdhanScheduler.start(context, priere) }
                    .onFailure { Log.e(TAG, "Adhan non démarré", it) }
            }
        }
        AdhanScheduler.scheduleNext(context)
    }
}

/** Joue l'adhan, allume l'écran et affiche la page de l'adhan. */
class AdhanService : Service() {

    companion object {
        private val _enCours = MutableStateFlow(false)
        val enCours: StateFlow<Boolean> = _enCours
        private const val CANAL = "adhan"
    }

    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeAvant = -1
    private var tone: ToneGenerator? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val priere = intent?.getStringExtra(EXTRA_PRIERE) ?: "Prière"
        demarrerPremierPlan(priere)
        if (player != null) return START_NOT_STICKY // déjà en cours
        _enCours.value = true
        if (Config.ALLUMER_TV_POUR_ADHAN) allumerEcran()
        runCatching {
            startActivity(
                Intent(this, AdhanActivity::class.java)
                    .putExtra(EXTRA_PRIERE, priere)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }.onFailure { Log.w(TAG, "Écran adhan non affiché", it) }
        jouer()
        return START_NOT_STICKY
    }

    private fun demarrerPremierPlan(priere: String) {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CANAL, "Adhan", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val ecran = PendingIntent.getActivity(
            this, 3,
            Intent(this, AdhanActivity::class.java).putExtra(EXTRA_PRIERE, priere)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Adhan — $priere")
            .setContentText(Config.VILLE)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(ecran, true)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(
            this, 1, notif,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
    }

    @Suppress("DEPRECATION")
    private fun allumerEcran() = runCatching {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "MonAccueil:adhan",
        ).apply { acquire(10 * 60 * 1000L) }
    }.onFailure { Log.w(TAG, "Écran non allumé", it) }

    private fun jouer() {
        val am = getSystemService(AudioManager::class.java)
        runCatching {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val actuel = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val min = (max * Config.VOLUME_MIN_ADHAN).roundToInt()
            if (actuel < min) {
                volumeAvant = actuel
                am.setStreamVolume(AudioManager.STREAM_MUSIC, min, 0)
            }
        }
        val fichier = runCatching { assets.openFd("adhan.mp3") }.getOrNull()
        val ok = runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            // Ton adhan : app/src/main/assets/adhan.mp3 — sinon la sonnerie d'alarme
            if (fichier != null) {
                fichier.use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            } else {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: Settings.System.DEFAULT_NOTIFICATION_URI
                mp.setDataSource(this, uri)
                mp.isLooping = false
            }
            mp.setOnCompletionListener { stopSelf() }
            mp.setOnErrorListener { _, _, _ -> stopSelf(); true }
            mp.prepare()
            mp.start()
            player = mp
        }.onFailure { Log.w(TAG, "Fichier adhan non lu, sonnerie de secours", it) }.isSuccess
        if (!ok) sonnerieSecours()
    }

    /** Si aucun son n'est disponible : 10 bips doux, toutes les 3 secondes. */
    private fun sonnerieSecours() {
        val tg = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()
            ?: run { stopSelf(); return }
        tone = tg
        var n = 0
        handler.post(object : Runnable {
            override fun run() {
                if (n++ >= 10) { stopSelf(); return }
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 600)
                handler.postDelayed(this, 3000)
            }
        })
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { tone?.release() }
        runCatching { player?.stop() }
        player?.release()
        player = null
        if (volumeAvant >= 0) runCatching {
            getSystemService(AudioManager::class.java)
                .setStreamVolume(AudioManager.STREAM_MUSIC, volumeAvant, 0)
        }
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        _enCours.value = false
        super.onDestroy()
    }
}
