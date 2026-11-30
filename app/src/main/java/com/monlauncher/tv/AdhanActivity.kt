package com.monlauncher.tv

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Écran affiché pendant l'adhan, même si la télé était en veille. */
class AdhanActivity : ComponentActivity() {

    private var priere by mutableStateOf("Prière")
    private var lecteurLocal: LecteurAdhan? = null
    private var joueLocal by mutableStateOf(false)
    private var arretParUtilisateur = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reglages.init(this)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        )
        priere = intent.getStringExtra(EXTRA_PRIERE) ?: priere
        if (intent.getBooleanExtra(EXTRA_JOUER, false) && !AdhanService.enCours.value) {
            jouerIci()
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val enCoursService by AdhanService.enCours.collectAsState()
                val enCours = enCoursService || joueLocal
                // Fermer l'écran quand l'adhan est terminé
                LaunchedEffect(enCours) {
                    if (!enCours) {
                        delay(1500)
                        if (!AdhanService.enCours.value && !joueLocal) {
                            if (Reglages.liveMecque && !arretParUtilisateur) {
                                LiveMecque.ouvrir(this@AdhanActivity, LiveMecque.videoId())
                            }
                            finish()
                        }
                    }
                }
                BackHandler { arreter() }
                EcranAdhan(
                    priere = priere,
                    afficherLive = Reglages.liveMecque,
                    onArreter = ::arreter,
                    onOuvrirLive = { id ->
                        stopService(Intent(this, AdhanService::class.java))
                        LiveMecque.ouvrir(this, id)
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        priere = intent.getStringExtra(EXTRA_PRIERE) ?: priere
    }

    /** Secours : la télé a refusé le service, l'écran joue l'adhan lui-même. */
    @Suppress("DEPRECATION")
    private fun jouerIci() {
        runCatching {
            val pm = getSystemService(android.os.PowerManager::class.java)
            pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "MonAccueil:adhan-ecran",
            ).acquire(5_000L)
        }
        val l = LecteurAdhan(this)
        lecteurLocal = l
        joueLocal = true
        l.jouer(Reglages.fichierAdhan, Reglages.volumeAdhan) { joueLocal = false }
    }

    override fun onDestroy() {
        lecteurLocal?.arreter()
        super.onDestroy()
    }

    private fun arreter() {
        arretParUtilisateur = true
        lecteurLocal?.arreter()
        joueLocal = false
        stopService(Intent(this, AdhanService::class.java))
        finish()
    }
}

@Composable
private fun EcranAdhan(
    priere: String,
    afficherLive: Boolean,
    onArreter: () -> Unit,
    onOuvrirLive: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    var videoId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(Unit) { videoId = LiveMecque.videoId() }

    val or = Color(0xFFE6C068)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF00452A), Color(0xFF061209)))),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxSize().padding(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(0.42f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("الأذان", color = or, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Adhan — $priere", color = Color.White, fontSize = 32.sp)
                Text(
                    "${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))} · ${Reglages.ville.nom}",
                    color = Color.White.copy(alpha = 0.7f), fontSize = 18.sp,
                )
                Spacer(Modifier.height(28.dp))
                Button(onClick = onArreter, modifier = Modifier.focusRequester(focus)) {
                    Text("Arrêter l'adhan")
                }
            }
            Spacer(Modifier.width(24.dp))
            Card(
                onClick = { videoId?.let(onOuvrirLive) },
                modifier = Modifier.weight(0.58f).aspectRatio(16f / 9f),
                scale = CardDefaults.scale(focusedScale = 1.04f),
                border = CardDefaults.border(
                    focusedBorder = Border(androidx.compose.foundation.BorderStroke(3.dp, or))
                ),
                colors = CardDefaults.colors(containerColor = Color(0xCC000000)),
            ) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🕋", fontSize = 56.sp)
                    Text("La Mecque en direct", color = or, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (afficherLive) "S'ouvrira à la fin de l'adhan — ou appuie ici"
                        else "Appuie ici pour regarder",
                        color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

