package com.monlauncher.tv

/**
 * Valeurs par défaut. La ville, la méthode, l'adhan, le volume, etc.
 * se changent directement sur la télé : tuile « Réglages ».
 */
object Config {
    const val VILLE_DEFAUT = "Repentigny"

    // Asr : 1 = Maliki / Chafi'i (Algérie), 2 = Hanafi
    const val ASR_FACTEUR = 1

    // Corrections manuelles en minutes : Fajr, Chourouk, Dhohr, Asr, Maghrib, Icha
    val CORRECTIONS_MINUTES = intArrayOf(0, 0, 0, 0, 0, 0)

    // Décale le calendrier hégirien si l'observation locale diffère (-1, 0 ou +1)
    const val AJUSTEMENT_HIJRI = 0

    // Prières avec adhan par défaut (Fajr retiré)
    val ADHAN_PRIERES = setOf("Dhohr", "Asr", "Maghrib", "Icha")

    // Allumer l'écran de la télé (si elle est en veille) pour l'adhan
    const val ALLUMER_TV_POUR_ADHAN = true

    // Volume de l'adhan par défaut (%)
    const val VOLUME_ADHAN_DEFAUT = 50

    // Durée d'affichage de chaque photo de fond
    const val DUREE_FOND_SECONDES = 300 // 5 minutes

    // Durée d'affichage de chaque dou'a
    const val DUREE_DOUA_SECONDES = 15
}

/** Angles de Fajr / Icha (ou Icha en minutes après Maghrib). */
enum class Methode(val nom: String, val fajr: Double, val isha: Double, val ishaMinutes: Int = 0) {
    ALGERIE("Algérie", 18.0, 17.0),
    ISNA("ISNA (Amérique du Nord)", 15.0, 15.0),
    MWL("Ligue islamique mondiale", 18.0, 17.0),
    UOIF("UOIF (France)", 12.0, 12.0),
    EGYPTE("Égypte", 19.5, 17.5),
    UMM_AL_QURA("Umm al-Qura (La Mecque)", 18.5, 0.0, 90),
}
