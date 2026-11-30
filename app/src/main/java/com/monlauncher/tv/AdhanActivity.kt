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
import androidx.tv.material3.Button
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
                        if (!AdhanService.enCours.value && !joueLocal) finish()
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
                Modifier.weight(if (afficherLive) 0.42f else 1f),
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
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { videoId?.let(onOuvrirLive) }) {
                    Text("🕋 Ouvrir le direct en grand")
                }
            }
            if (afficherLive) {
                Spacer(Modifier.width(24.dp))
                Box(
                    Modifier
                        .weight(0.58f)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    val id = videoId
                    if (id == null) {
                        Text("Chargement du direct de La Mecque…", color = Color.White.copy(alpha = 0.7f))
                    } else {
                        FenetreLive(id)
                    }
                }
            }
        }
    }
}

/** Le direct de La Mecque, sans le son (l'adhan reste au premier plan). */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun FenetreLive(videoId: String) {
    var bloque by remember { mutableStateOf(false) }
    if (bloque) {
        Text(
            "Le direct ne peut pas s'afficher dans cette fenêtre.\nAppuie sur « Ouvrir le direct en grand ».",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 16.sp,
            modifier = Modifier.padding(24.dp),
        )
        return
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx: Context ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                isFocusable = false
                isFocusableInTouchMode = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
                        android.util.Log.i("MonAccueil", "Live: ${m.message()}")
                        return true
                    }
                }
                addJavascriptInterface(object {
                    @android.webkit.JavascriptInterface
                    fun erreur(code: Int) {
                        android.util.Log.w("MonAccueil", "Live: erreur YouTube $code")
                        post { bloque = true }
                    }
                }, "Android")
                val html = """
                    <html><head><meta name="viewport" content="width=device-width, initial-scale=1">
                    <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}
                    #p{width:100%;height:100%}</style></head>
                    <body><div id="p"></div>
                    <script src="https://www.youtube.com/iframe_api"></script>
                    <script>
                    function onYouTubeIframeAPIReady() {
                      new YT.Player('p', {
                        width: '100%', height: '100%', videoId: '$videoId',
                        playerVars: {autoplay: 1, mute: 1, controls: 0, playsinline: 1, rel: 0},
                        events: {
                          onReady: function(e) { console.log('pret'); e.target.mute(); e.target.playVideo(); },
                          onStateChange: function(e) { console.log('etat ' + e.data); },
                          onError: function(e) { console.log('erreur ' + e.data); Android.erreur(e.data); }
                        }
                      });
                    }
                    </script></body></html>
                """.trimIndent()
                loadDataWithBaseURL(
                    "https://topomeziane79.github.io/", html, "text/html", "utf-8", null,
                )
            }
        },
        onRelease = { it.destroy() },
    )
}
