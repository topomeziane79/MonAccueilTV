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
const val EXTRA_JOUER = "jouer"

/** Programme la prochaine alarme d'adhan. */
object AdhanScheduler {

    fun nextAdhan(now: LocalDateTime): Pair<Prayer, LocalDateTime>? {
        val prieres = Reglages.prieresAdhan
        if (prieres.isEmpty()) return null
        for (d in 0L..1L) {
            val date = now.toLocalDate().plusDays(d)
            PrayerTimes.forDate(date)
                .filter { it.isPrayer && it.nameFr in prieres }
                .forEach { p ->
                    val at = date.atTime(p.time)
                    if (at.isAfter(now)) return p to at
                }
        }
        return null
    }

    fun scheduleNext(context: Context) {
        Reglages.init(context)
        val zone = Reglages.ville.zone
        val am = context.getSystemService(AlarmManager::class.java)
        // +1 min : évite de reprogrammer la même prière si l'alarme sonne en avance
        val (prayer, at) = nextAdhan(LocalDateTime.now(zone).plusMinutes(1)) ?: run {
            annuler(context, am)
            return
        }
        val pi = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, AdhanReceiver::class.java).putExtra(EXTRA_PRIERE, prayer.nameFr),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val show = PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val millis = at.atZone(zone).toInstant().toEpochMilli()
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

    private fun annuler(context: Context, am: AlarmManager) {
        val pi = PendingIntent.getBroadcast(
            context, 1, Intent(context, AdhanReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) am.cancel(pi)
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
            Intent.ACTION_BOOT_COMPLETED -> {
                Reglages.init(context)
                if (Reglages.demarrage) runCatching {
                    context.startActivity(
                        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure { Log.w(TAG, "Ouverture au démarrage refusée", it) }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> {
                val priere = intent.getStringExtra(EXTRA_PRIERE) ?: "Prière"
                runCatching { AdhanScheduler.start(context, priere) }
                    .onFailure {
                        Log.w(TAG, "Service refusé, l'écran de l'adhan joue lui-même", it)
                        runCatching {
                            context.startActivity(
                                Intent(context, AdhanActivity::class.java)
                                    .putExtra(EXTRA_PRIERE, priere)
                                    .putExtra(EXTRA_JOUER, true)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure { e -> Log.e(TAG, "Adhan non démarré", e) }
                    }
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

    private var lecteur: LecteurAdhan? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Reglages.init(this)
        val priere = intent?.getStringExtra(EXTRA_PRIERE) ?: "Prière"
        demarrerPremierPlan(priere)
        if (lecteur?.enLecture == true) return START_NOT_STICKY // déjà en cours
        _enCours.value = true
        if (Config.ALLUMER_TV_POUR_ADHAN) allumerEcran()
        runCatching {
            startActivity(
                Intent(this, AdhanActivity::class.java)
                    .putExtra(EXTRA_PRIERE, priere)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }.onFailure { Log.w(TAG, "Écran adhan non affiché", it) }
        val l = LecteurAdhan(this)
        lecteur = l
        l.jouer(Reglages.fichierAdhan, Reglages.volumeAdhan) { stopSelf() }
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
            .setContentText(Reglages.ville.nom)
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

    override fun onDestroy() {
        lecteur?.arreter()
        lecteur = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        _enCours.value = false
        super.onDestroy()
    }
}
