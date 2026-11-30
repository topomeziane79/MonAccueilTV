package com.monlauncher.tv

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Écran affiché pendant l'adhan, même si la télé était en veille. */
class AdhanActivity : ComponentActivity() {

    private var priere by mutableStateOf("Prière")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val enCours by AdhanService.enCours.collectAsState()
                // Fermer l'écran quand l'adhan est terminé
                LaunchedEffect(enCours) {
                    if (!enCours) {
                        delay(1500)
                        if (!AdhanService.enCours.value) finish()
                    }
                }
                BackHandler { arreter() }
                EcranAdhan(priere, onArreter = ::arreter)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        priere = intent.getStringExtra(EXTRA_PRIERE) ?: priere
    }

    private fun arreter() {
        stopService(Intent(this, AdhanService::class.java))
        finish()
    }
}

@Composable
private fun EcranAdhan(priere: String, onArreter: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { focus.requestFocus() }
    }
    val or = Color(0xFFE6C068)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF00452A), Color(0xFF061209)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("الأذان", color = or, fontSize = 72.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Adhan — $priere", color = Color.White, fontSize = 36.sp)
            Text(
                "${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))} · ${Config.VILLE}",
                color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp,
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onArreter, modifier = Modifier.focusRequester(focus)) {
                Text("Arrêter l'adhan")
            }
        }
    }
}
