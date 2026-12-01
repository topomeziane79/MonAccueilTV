package com.monlauncher.tv

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.ZoneId

data class Ville(
    val nom: String,
    val lat: Double,
    val lon: Double,
    val zone: ZoneId,
    val methode: Methode,
)

object Villes {
    private val QC = ZoneId.of("America/Toronto")
    private val DZ = ZoneId.of("Africa/Algiers")

    val TOUTES = listOf(
        // Québec / Canada
        Ville("Repentigny", 45.7422, -73.4500, QC, Methode.ISNA),
        Ville("Montréal", 45.5017, -73.5673, QC, Methode.ISNA),
        Ville("Laval", 45.6066, -73.7124, QC, Methode.ISNA),
        Ville("Longueuil", 45.5312, -73.5181, QC, Methode.ISNA),
        Ville("Terrebonne", 45.7000, -73.6470, QC, Methode.ISNA),
        Ville("Québec", 46.8139, -71.2080, QC, Methode.ISNA),
        Ville("Gatineau", 45.4765, -75.7013, QC, Methode.ISNA),
        Ville("Sherbrooke", 45.4042, -71.8929, QC, Methode.ISNA),
        Ville("Ottawa", 45.4215, -75.6972, QC, Methode.ISNA),
        Ville("Toronto", 43.6532, -79.3832, QC, Methode.ISNA),
        // Algérie
        Ville("Alger", 36.7538, 3.0588, DZ, Methode.ALGERIE),
        Ville("Oran", 35.6971, -0.6308, DZ, Methode.ALGERIE),
        Ville("Constantine", 36.3650, 6.6147, DZ, Methode.ALGERIE),
        Ville("Annaba", 36.9000, 7.7667, DZ, Methode.ALGERIE),
        Ville("Tizi Ouzou", 36.7169, 4.0497, DZ, Methode.ALGERIE),
        Ville("Béjaïa", 36.7509, 5.0567, DZ, Methode.ALGERIE),
        Ville("Sétif", 36.1911, 5.4137, DZ, Methode.ALGERIE),
        Ville("Blida", 36.4700, 2.8277, DZ, Methode.ALGERIE),
        Ville("Batna", 35.5550, 6.1740, DZ, Methode.ALGERIE),
        Ville("Tlemcen", 34.8783, -1.3150, DZ, Methode.ALGERIE),
    )

    fun parNom(nom: String?) = TOUTES.firstOrNull { it.nom == nom } ?: TOUTES.first()
}

/** Réglages choisis dans l'appli (écran Réglages), gardés sur la télé. */
object Reglages {
    private var prefs: SharedPreferences? = null
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences("reglages", Context.MODE_PRIVATE)
        }
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        prefs?.edit()?.apply(block)?.apply()
        _version.value++
    }

    var nomVille: String
        get() = prefs?.getString("ville", null) ?: Config.VILLE_DEFAUT
        set(v) = edit { putString("ville", v) }
    val ville: Ville get() = Villes.parNom(nomVille)

    /** "AUTO" (selon la ville) ou le nom d'une méthode */
    var choixMethode: String
        get() = prefs?.getString("methode", null) ?: "AUTO"
        set(v) = edit { putString("methode", v) }
    val methode: Methode
        get() = if (choixMethode == "AUTO") ville.methode
        else runCatching { Methode.valueOf(choixMethode) }.getOrDefault(ville.methode)

    var fichierAdhan: String
        get() = prefs?.getString("adhan", null) ?: "adhans/Adhan 1.mp3"
        set(v) = edit { putString("adhan", v) }

    /** Volume de l'adhan en % */
    var volumeAdhan: Int
        get() = prefs?.getInt("volume", Config.VOLUME_ADHAN_DEFAUT) ?: Config.VOLUME_ADHAN_DEFAUT
        set(v) = edit { putInt("volume", v.coerceIn(10, 100)) }

    var prieresAdhan: Set<String>
        get() = prefs?.getStringSet("prieres_adhan", null)?.toSet() ?: Config.ADHAN_PRIERES
        set(v) = edit { putStringSet("prieres_adhan", HashSet(v)) }

    /** Petite fenêtre du direct de La Mecque sur l'accueil */
    var liveMecque: Boolean
        get() = prefs?.getBoolean("live_mini", true) ?: true
        set(v) = edit { putBoolean("live_mini", v) }

    /** Ouvrir Mon Accueil quand la télé démarre */
    var demarrage: Boolean
        get() = prefs?.getBoolean("demarrage", true) ?: true
        set(v) = edit { putBoolean("demarrage", v) }
}

class MonAccueilApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Reglages.init(this)
    }
}
