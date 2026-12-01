package com.monlauncher.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter

private val Or = Color(0xFFE6C068)
private val HHMM = DateTimeFormatter.ofPattern("HH:mm")
private val PRIERES = listOf("Fajr", "Dhohr", "Asr", "Maghrib", "Icha")

/** Réglages sur la télé : ville, méthode, adhan, volume, prières, direct. */
class ReglagesActivity : ComponentActivity() {

    private lateinit var lecteur: LecteurAdhan

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reglages.init(this)
        lecteur = LecteurAdhan(this)
        val fichiers = AdhanFichiers.lister(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var ville by remember { mutableStateOf(Reglages.nomVille) }
                var methode by remember { mutableStateOf(Reglages.choixMethode) }
                var adhan by remember { mutableStateOf(AdhanFichiers.resoudre(this, Reglages.fichierAdhan)) }
                var volume by remember { mutableIntStateOf(Reglages.volumeAdhan) }
                var prieres by remember { mutableStateOf(Reglages.prieresAdhan) }
                var live by remember { mutableStateOf(Reglages.liveMecque) }
                var demarrage by remember { mutableStateOf(Reglages.demarrage) }
                var ecoute by remember { mutableStateOf(false) }

                fun ecouter(fichier: String?) {
                    if (fichier == null) return
                    ecoute = true
                    lecteur.jouer(fichier, volume) { ecoute = false }
                }

                fun stopEcoute() {
                    lecteur.arreter()
                    ecoute = false
                }

                val horaires = remember(ville, methode) {
                    runCatching {
                        val v = Villes.parNom(ville)
                        PrayerTimes.forDate(PrayerTimes.maintenant(v).toLocalDate(), v, Reglages.methode)
                            .filter { it.isPrayer }
                            .joinToString("   ") { "${it.nameFr} ${it.time.format(HHMM)}" }
                    }.getOrDefault("")
                }

                val premier = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    delay(250)
                    runCatching { premier.requestFocus() }
                }

                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF0E2A1D), Color(0xFF050B08)))),
                    contentPadding = PaddingValues(horizontal = 48.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        Text("Réglages", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                        Text(
                            "Avec les flèches de la télécommande, choisis puis appuie sur OK. Retour pour revenir à l'accueil.",
                            color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp,
                        )
                    }

                    item {
                        Section("Ville") {
                            Choix(
                                options = Villes.TOUTES.map { it.nom to it.nom },
                                choisi = { it == ville },
                                premier = premier,
                                onChoix = { ville = it; Reglages.nomVille = it },
                            )
                            if (horaires.isNotEmpty()) {
                                Text("Aujourd'hui : $horaires", color = Or, fontSize = 14.sp)
                            }
                        }
                    }

                    item {
                        Section("Méthode de calcul") {
                            Choix(
                                options = listOf("AUTO" to "Auto (selon la ville)") +
                                    Methode.entries.map { it.name to it.nom },
                                choisi = { it == methode },
                                onChoix = { methode = it; Reglages.choixMethode = it },
                            )
                        }
                    }

                    item {
                        Section("Adhan (appuie pour écouter)") {
                            if (fichiers.isEmpty()) {
                                Text(
                                    "Aucun fichier d'adhan dans l'appli : des bips seront joués.",
                                    color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp,
                                )
                            } else {
                                Choix(
                                    options = fichiers.map { it to AdhanFichiers.nom(it) },
                                    choisi = { it == adhan },
                                    onChoix = {
                                        adhan = it
                                        Reglages.fichierAdhan = it
                                        ecouter(it)
                                    },
                                )
                            }
                        }
                    }

                    item {
                        Section("Volume de l'adhan") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = {
                                    volume = (volume - 10).coerceAtLeast(10)
                                    Reglages.volumeAdhan = volume
                                }) { Text("−") }
                                Text(
                                    "$volume %",
                                    color = Color.White, fontSize = 22.sp,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                                Button(onClick = {
                                    volume = (volume + 10).coerceAtMost(100)
                                    Reglages.volumeAdhan = volume
                                }) { Text("+") }
                                Spacer(Modifier.width(24.dp))
                                OutlinedButton(onClick = { if (ecoute) stopEcoute() else ecouter(adhan) }) {
                                    Text(if (ecoute) "■ Arrêter l'écoute" else "▶ Écouter à ce volume")
                                }
                            }
                        }
                    }

                    item {
                        Section("Prières avec adhan") {
                            Choix(
                                options = PRIERES.map { it to it },
                                choisi = { it in prieres },
                                onChoix = {
                                    prieres = if (it in prieres) prieres - it else prieres + it
                                    Reglages.prieresAdhan = prieres
                                },
                            )
                        }
                    }

                    item {
                        Section("Petite fenêtre du direct de La Mecque sur l'accueil") {
                            Choix(
                                options = listOf("oui" to "Oui", "non" to "Non"),
                                choisi = { (it == "oui") == live },
                                onChoix = { live = it == "oui"; Reglages.liveMecque = live },
                            )
                        }
                    }

                    item {
                        Section("Démarrage") {
                            Choix(
                                options = listOf("oui" to "Ouvrir Mon Accueil quand la télé démarre", "non" to "Non"),
                                choisi = { (it == "oui") == demarrage },
                                onChoix = { demarrage = it == "oui"; Reglages.demarrage = demarrage },
                            )
                            val homeActif = remember { HomeOverrideService.isEnabled(this@ReglagesActivity) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (homeActif) "✓ Le bouton Home ouvre Mon Accueil (l'accueil Google TV reste installé)"
                                    else "✗ Le bouton Home ouvre encore l'accueil Google TV",
                                    color = if (homeActif) Or else Color(0xFFFF8A80), fontSize = 14.sp,
                                )
                                if (!homeActif) {
                                    Spacer(Modifier.width(16.dp))
                                    Button(onClick = {
                                        runCatching {
                                            startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                        }
                                    }) { Text("Activer") }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(40.dp)) }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        lecteur.arreter()
        AdhanScheduler.scheduleNext(this) // tient compte des nouveaux réglages
    }
}

@Composable
private fun Section(titre: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titre, color = Or, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Choix(
    options: List<Pair<String, String>>,
    choisi: (String) -> Boolean,
    onChoix: (String) -> Unit,
    premier: FocusRequester? = null,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
    ) {
        items(options, key = { it.first }) { (cle, libelle) ->
            val estPremier = premier != null && cle == options.first().first
            FilterChip(
                selected = choisi(cle),
                onClick = { onChoix(cle) },
                modifier = if (estPremier) Modifier.focusRequester(premier!!) else Modifier,
            ) {
                Text((if (choisi(cle)) "✓ " else "") + libelle)
            }
        }
    }
}
