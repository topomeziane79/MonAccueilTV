package com.monlauncher.tv

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var apps by mutableStateOf(emptyList<TvApp>())
    private var homeButtonEnabled by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                // Sur l'écran d'accueil, le bouton Retour ne fait rien
                BackHandler(enabled = true) {}
                HomeScreen(
                    apps = apps,
                    homeButtonEnabled = homeButtonEnabled,
                    onLaunch = ::launch,
                    onOpenSettings = { open(Intent(Settings.ACTION_SETTINGS)) },
                    onEnableHomeButton = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeButtonEnabled = HomeOverrideService.isEnabled(this)
        // Recharge la liste à chaque retour (nouvelle appli installée, etc.)
        lifecycleScope.launch {
            apps = withContext(Dispatchers.Default) { AppRepository.loadApps(this@MainActivity) }
        }
    }

    private fun launch(app: TvApp) = open(app.launchIntent)

    private fun open(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, "Impossible d'ouvrir", Toast.LENGTH_SHORT).show() }
    }
}
