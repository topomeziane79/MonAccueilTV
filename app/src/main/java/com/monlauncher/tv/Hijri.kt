package com.monlauncher.tv

import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

/** Calendrier hégirien (Umm al-Qura, intégré à Android) + fêtes à venir. */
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

    fun of(date: LocalDate): HDate {
        val h = HijrahDate.from(date.plusDays(Config.AJUSTEMENT_HIJRI.toLong()))
        return HDate(
            h.get(ChronoField.DAY_OF_MONTH),
            h.get(ChronoField.MONTH_OF_YEAR),
            h.get(ChronoField.YEAR),
        )
    }

    fun formatFr(h: HDate) = "${h.day} ${MOIS_FR[h.month - 1]} ${h.year}"
    fun formatAr(h: HDate) = "${h.day} ${MOIS_AR[h.month - 1]} ${h.year} هـ"

    /** Prochaines fêtes : (nom, nombre de jours restants). */
    fun nextEvents(today: LocalDate, count: Int = 2): List<Pair<String, Long>> {
        val year = of(today).year
        return (year..year + 1).flatMap { y ->
            EVENTS.mapNotNull { e ->
                runCatching {
                    val g = LocalDate.from(HijrahChronology.INSTANCE.date(y, e.month, e.day))
                        .minusDays(Config.AJUSTEMENT_HIJRI.toLong())
                    e.nom to g
                }.getOrNull()
            }
        }
            .filter { !it.second.isBefore(today) }
            .sortedBy { it.second }
            .take(count)
            .map { it.first to ChronoUnit.DAYS.between(today, it.second) }
    }
}
