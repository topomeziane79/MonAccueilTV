package com.monlauncher.tv

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.*

data class Prayer(val nameFr: String, val nameAr: String, val time: LocalTime, val isPrayer: Boolean)
data class NextPrayer(val prayer: Prayer, val at: LocalDateTime)

/**
 * Calcul astronomique des heures de prière (algorithme classique type PrayTimes),
 * entièrement hors ligne.
 */
object PrayerTimes {

    /** Heure actuelle dans le fuseau de la ville choisie. */
    fun maintenant(ville: Ville = Reglages.ville): LocalDateTime = LocalDateTime.now(ville.zone)

    /** Heures de prière (heure locale de la ville). */
    fun forDate(
        date: LocalDate,
        ville: Ville = Reglages.ville,
        method: Methode = Reglages.methode,
    ): List<Prayer> {
        val lat = ville.lat
        val lon = ville.lon
        val zone: ZoneId = ville.zone
        val tz = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jd = julian(date) - lon / (15.0 * 24.0)

        fun midDay(t: Double) = fix(12 - sun(jd + t).eqt, 24.0)

        fun sunAngleTime(angle: Double, t: Double, ccw: Boolean = false): Double {
            val decl = sun(jd + t).decl
            val x = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) /
                (cos(rad(decl)) * cos(rad(lat)))
            val dt = deg(acos(x)) / 15.0
            return midDay(t) + if (ccw) -dt else dt
        }

        fun asrTime(factor: Int, t: Double): Double {
            val decl = sun(jd + t).decl
            val angle = -deg(atan(1.0 / (factor + tan(rad(abs(lat - decl))))))
            return sunAngleTime(angle, t)
        }

        val sunrise = sunAngleTime(0.833, 6 / 24.0, ccw = true)
        val dhuhr = midDay(12 / 24.0)
        val asr = asrTime(Config.ASR_FACTEUR, 13 / 24.0)
        val sunset = sunAngleTime(0.833, 18 / 24.0)
        val night = 24 - (sunset - sunrise)

        var fajr = sunAngleTime(method.fajr, 5 / 24.0, ccw = true)
        if (fajr.isNaN()) fajr = sunrise - night * method.fajr / 60.0 // hautes latitudes

        var isha = if (method.ishaMinutes > 0) sunset + method.ishaMinutes / 60.0
        else sunAngleTime(method.isha, 18 / 24.0)
        if (isha.isNaN()) isha = sunset + night * method.isha / 60.0

        val raw = listOf(fajr, sunrise, dhuhr, asr, sunset, isha)
        val names = listOf(
            Triple("Fajr", "الفجر", true),
            Triple("Chourouk", "الشروق", false),
            Triple("Dhohr", "الظهر", true),
            Triple("Asr", "العصر", true),
            Triple("Maghrib", "المغرب", true),
            Triple("Icha", "العشاء", true),
        )
        return raw.mapIndexed { i, h ->
            val local = h + tz - lon / 15.0 + Config.CORRECTIONS_MINUTES[i] / 60.0
            Prayer(names[i].first, names[i].second, toTime(local), names[i].third)
        }
    }

    /** Prochaine prière (aujourd'hui, sinon Fajr de demain). */
    fun next(now: LocalDateTime = maintenant()): NextPrayer {
        val today = now.toLocalDate()
        forDate(today).firstOrNull { it.isPrayer && it.time.isAfter(now.toLocalTime()) }
            ?.let { return NextPrayer(it, today.atTime(it.time)) }
        val tomorrow = today.plusDays(1)
        val fajr = forDate(tomorrow).first()
        return NextPrayer(fajr, tomorrow.atTime(fajr.time))
    }

    // ---- outils astronomiques ----

    private class Sun(val decl: Double, val eqt: Double)

    private fun sun(jd: Double): Sun {
        val d = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * d, 360.0)
        val q = fix(280.459 + 0.98564736 * d, 360.0)
        val l = fix(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)), 360.0)
        val e = 23.439 - 0.00000036 * d
        val ra = fix(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0, 24.0)
        return Sun(decl = deg(asin(sin(rad(e)) * sin(rad(l)))), eqt = q / 15.0 - ra)
    }

    private fun julian(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + date.dayOfMonth + b - 1524.5
    }

    private fun toTime(hours: Double): LocalTime {
        val minutes = (fix(hours, 24.0) * 60).roundToInt() % (24 * 60)
        return LocalTime.of(minutes / 60, minutes % 60)
    }

    private fun fix(a: Double, b: Double): Double = a - b * floor(a / b)
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
}
