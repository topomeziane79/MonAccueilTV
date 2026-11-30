package com.monlauncher.tv

/**
 * ===== RÉGLAGES — modifie ce fichier pour personnaliser ton accueil =====
 */
object Config {
    // Ville utilisée pour les heures de prière
    const val VILLE = "Repentigny"
    const val LATITUDE = 45.7422
    const val LONGITUDE = -73.4500

    // Méthode de calcul (voir la liste plus bas). Compare avec ta mosquée.
    val METHODE = Methode.ISNA

    // Asr : 1 = Maliki / Chafi'i (Algérie), 2 = Hanafi
    const val ASR_FACTEUR = 1

    // Corrections manuelles en minutes : Fajr, Chourouk, Dhohr, Asr, Maghrib, Icha
    val CORRECTIONS_MINUTES = intArrayOf(0, 0, 0, 0, 0, 0)

    // Décale le calendrier hégirien si l'observation locale diffère (-1, 0 ou +1)
    const val AJUSTEMENT_HIJRI = 0

    // ===== Adhan =====
    // Prières où l'adhan est joué (Fajr retiré). Ajoute "Fajr" pour l'activer aussi.
    val ADHAN_PRIERES = setOf("Dhohr", "Asr", "Maghrib", "Icha")

    // Allumer l'écran de la télé (si elle est en veille) pour l'adhan
    const val ALLUMER_TV_POUR_ADHAN = true

    // Volume minimum pendant l'adhan (0.5 = 50 %). Le volume d'avant est remis après.
    const val VOLUME_MIN_ADHAN = 0.5f

    // Durée d'affichage de chaque photo de fond
    const val DUREE_FOND_SECONDES = 300 // 5 minutes

    // Durée d'affichage de chaque dou'a
    const val DUREE_DOUA_SECONDES = 15
}

/** Angles de Fajr / Icha (ou Icha en minutes après Maghrib). */
enum class Methode(val fajr: Double, val isha: Double, val ishaMinutes: Int = 0) {
    ALGERIE(18.0, 17.0),        // Ministère des Affaires religieuses (Algérie)
    MWL(18.0, 17.0),            // Ligue islamique mondiale
    ISNA(15.0, 15.0),           // Amérique du Nord
    UOIF(12.0, 12.0),           // France
    EGYPTE(19.5, 17.5),
    UMM_AL_QURA(18.5, 0.0, 90), // La Mecque
}
