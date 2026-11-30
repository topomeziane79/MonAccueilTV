package com.monlauncher.tv

import android.icu.util.Calendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Calendrier hégirien (Umm al-Qura) via ICU, intégré à Android.
 * (java.time.HijrahDate n'est pas fiable sur Android.)
 */
object Hijri {

    data class HDate(val day: Int, val month: Int, val year: Int)

    private val MOIS_AR = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )
    private val MOIS_FR = listOf(
        "Mouharram", "Safar", "Rabi' al-awwal", "Rabi' ath-thani", "Joumada al-oula",
        "Joumada ath-thania", "Rajab", "Cha'bane", "Ramadan", "Chawwal",
        "Dhou al-qi'da", "Dhou al-hijja",
    )

    private data class Event(val nom: String, val month: Int, val day: Int)

    private val EVENTS = listOf(
        Event("Nouvel an hégirien", 1, 1),
        Event("Achoura", 1, 10),
        Event("Mawlid", 3, 12),
        Event("Isra wal Mi'raj", 7, 27),
        Event("Ramadan", 9, 1),
        Event("Laylat al-Qadr (27)", 9, 27),
        Event("Aïd el-Fitr", 10, 1),
        Event("Jour de 'Arafat", 12, 9),
        Event("Aïd el-Adha", 12, 10),
    )

    private val UTC = TimeZone.getTimeZone("UTC")

    private fun newCal() = IslamicCalendar(UTC).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    }

    /** Midi UTC du jour, pour éviter les problèmes de fuseau. */
    private fun millisOf(date: LocalDate) = date.toEpochDay() * 86_400_000L + 43_200_000L

    fun of(date: LocalDate): HDate {
        val cal = newCal()
        cal.timeInMillis = millisOf(date.plusDays(Config.AJUSTEMENT_HIJRI.toLong()))
        return HDate(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR),
        )
    }

    private fun toGregorian(year: Int, month: Int, day: Int): LocalDate {
        val cal = newCal()
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return LocalDate.ofEpochDay(Math.floorDiv(cal.timeInMillis, 86_400_000L))
            .minusDays(Config.AJUSTEMENT_HIJRI.toLong())
    }

    fun formatFr(h: HDate) = "${h.day} ${MOIS_FR[h.month - 1]} ${h.year}"
    fun formatAr(h: HDate) = "${h.day} ${MOIS_AR[h.month - 1]} ${h.year} هـ"

    /** Prochaines fêtes : (nom, nombre de jours restants). */
    fun nextEvents(today: LocalDate, count: Int = 2): List<Pair<String, Long>> {
        val year = runCatching { of(today).year }.getOrElse { return emptyList() }
        return (year..year + 1).flatMap { y ->
            EVENTS.mapNotNull { e ->
                runCatching { e.nom to toGregorian(y, e.month, e.day) }.getOrNull()
            }
        }
            .filter { !it.second.isBefore(today) }
            .sortedBy { it.second }
            .take(count)
            .map { it.first to ChronoUnit.DAYS.between(today, it.second) }
    }
}
