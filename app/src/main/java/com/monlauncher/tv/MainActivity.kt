package com.monlauncher.tv

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private var apps by mutableStateOf(emptyList<TvApp>())
    private var homeButtonEnabled by mutableStateOf(false)
    private var dernierCrash by mutableStateOf<String?>(null)
    private var masquees by mutableStateOf(emptySet<String>())
    private var modeChoix by mutableStateOf(false)

    private val prefs by lazy { getSharedPreferences("reglages", MODE_PRIVATE) }

    private fun basculer(pkg: String) {
        masquees = if (pkg in masquees) masquees - pkg else masquees + pkg
        prefs.edit().putStringSet("applis_masquees", masquees).apply()
    }

    private val crashFile by lazy { File(filesDir, "dernier_crash.txt") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reglages.init(this)

        // Si l'appli plante, on garde l'erreur pour l'afficher au prochain lancement
        val precedent = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { crashFile.writeText(Log.getStackTraceString(e)) }
            precedent?.uncaughtException(thread, e)
        }
        dernierCrash = crashFile.takeIf { it.exists() }?.readText()
        masquees = prefs.getStringSet("applis_masquees", emptySet())?.toSet() ?: emptySet()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                BackHandler(enabled = true) { modeChoix = false }
                val crash = dernierCrash
                if (crash != null) {
                    EcranErreur(crash) {
                        crashFile.delete()
                        dernierCrash = null
                    }
                } else {
                    HomeScreen(
                        apps = apps,
                        masquees = masquees,
                        modeChoix = modeChoix,
                        onBasculer = ::basculer,
                        onModeChoix = { modeChoix = !modeChoix },
                        homeButtonEnabled = homeButtonEnabled,
                        onLaunch = ::launch,
                        onOpenSettings = { open(Intent(Settings.ACTION_SETTINGS)) },
                        onEnableHomeButton = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onReglages = { open(Intent(this@MainActivity, ReglagesActivity::class.java)) },
                        onLive = {
                            lifecycleScope.launch { LiveMecque.ouvrir(this@MainActivity, LiveMecque.videoId()) }
                        },
                        onTestAdhan = {
                            runCatching { AdhanScheduler.start(this@MainActivity, "Test") }
                                .onFailure { Toast.makeText(this@MainActivity, "Adhan impossible", Toast.LENGTH_SHORT).show() }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeButtonEnabled = HomeOverrideService.isEnabled(this)
        runCatching { AdhanScheduler.scheduleNext(this) }
        lifecycleScope.launch {
            apps = withContext(Dispatchers.Default) {
                runCatching { AppRepository.loadApps(this@MainActivity) }.getOrDefault(emptyList())
            }
        }
    }

    private fun launch(app: TvApp) = open(app.launchIntent)

    private fun open(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, "Impossible d'ouvrir", Toast.LENGTH_SHORT).show() }
    }
}

@androidx.compose.runtime.Composable
private fun EcranErreur(texte: String, onContinuer: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color(0xFF1A0E0E)).padding(32.dp)
    ) {
        Text("Mon Accueil a rencontré une erreur", color = Color.White, fontSize = 22.sp)
        Text(
            "Prends une photo de cet écran et envoie-la à Claude.",
            color = Color(0xFFE6C068), fontSize = 14.sp,
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onContinuer) { Text("Effacer et réessayer") }
        Spacer(Modifier.height(12.dp))
        Text(
            texte.take(3000),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 10.sp,
            modifier = Modifier.verticalScroll(rememberScrollState()),
        )
    }
}
