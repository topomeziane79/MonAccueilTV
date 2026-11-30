package com.monlauncher.tv

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Direct de La Mecque (KSA Qur'an TV, chaîne officielle). */
object LiveMecque {
    private const val CHAINE = "UCos52azQNBgW63_9uDJoPDA"
    private const val VIDEO_DEFAUT = "IsJTAdC3-Jw"

    @Volatile private var cache: String? = null

    /** Identifiant du direct actuel (il peut changer quand la chaîne relance le direct). */
    suspend fun videoId(): String = cache ?: withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://www.youtube.com/channel/$CHAINE/live").openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            c.setRequestProperty("Accept-Language", "fr")
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            val html = c.inputStream.bufferedReader().use { it.readText() }
            Regex("""rel="canonical" href="https://www\.youtube\.com/watch\?v=([\w-]{11})""")
                .find(html)?.groupValues?.get(1)
        }.onFailure { Log.w("MonAccueil", "Direct non trouvé", it) }.getOrNull() ?: VIDEO_DEFAUT
    }.also { cache = it }

    fun urlEmbed(id: String) =
        "https://www.youtube.com/embed/$id?autoplay=1&mute=1&controls=0&playsinline=1&rel=0"

    /** Ouvre le direct dans l'appli YouTube de la télé. */
    fun ouvrir(context: Context, id: String) {
        val uri = Uri.parse("https://www.youtube.com/watch?v=$id")
        val essais = listOf(
            Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.youtube.tv"),
            Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.youtube"),
            Intent(Intent.ACTION_VIEW, uri),
        )
        for (intent in essais) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        Toast.makeText(context, "YouTube n'est pas installé", Toast.LENGTH_LONG).show()
    }
}
