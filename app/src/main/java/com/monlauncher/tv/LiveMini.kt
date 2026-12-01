package com.monlauncher.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text

private const val UA_MOBILE =
    "Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0.0.0 Mobile Safari/537.36"

/**
 * Script injecté dans la page YouTube : ne garde que la vidéo (plein cadre),
 * la lance et applique le son / muet.
 */
private fun script(muet: Boolean) = """
    (function(){
      window.__muet = $muet;
      if (!document.getElementById('__ma_style')) {
        var s = document.createElement('style'); s.id='__ma_style';
        s.textContent = 'html,body{background:#000!important;overflow:hidden!important}' +
          'body *{visibility:hidden!important}' +
          'video{visibility:visible!important;position:fixed!important;top:0!important;left:0!important;' +
          'width:100vw!important;height:100vh!important;object-fit:cover!important;z-index:2147483647!important;background:#000!important}';
        document.documentElement.appendChild(s);
      }
      var v = document.querySelector('video');
      if (v) { v.muted = window.__muet; if (!window.__muet) v.volume = 1.0; if (v.paused) v.play().catch(function(){}); }
      if (!window.__ma_timer) {
        window.__ma_timer = setInterval(function(){
          var v = document.querySelector('video');
          if (v) { v.muted = window.__muet; if (v.paused) v.play().catch(function(){}); }
        }, 2000);
        setInterval(function(){
          var v = document.querySelector('video');
          console.log('LIVEMINI ' + (v ? ('t=' + v.currentTime.toFixed(1) + ' rs=' + v.readyState + ' pause=' + v.paused + ' muet=' + v.muted + ' err=' + (v.error ? v.error.code : '-')) : 'pas de video') +
            ' | titre=' + document.title + ' | url=' + location.href.substring(0, 80) +
            ' | erreurs=' + Array.prototype.slice.call(document.querySelectorAll('[class*=error],[class*=Error]')).map(function(e){return e.textContent.replace(/\s+/g,' ').trim();}).filter(function(t){return t;}).join(' / ').substring(0, 200) +
            ' | lecteur=' + ((document.querySelector('#player, #movie_player, .player-container') || {}).textContent || '').replace(/\s+/g, ' ').trim().substring(0, 160));
        }, 10000);
      }
    })();
""".trimIndent()

/**
 * Petite fenêtre avec le direct de La Mecque, qui joue dans l'appli.
 * Appuyer dessus (OK) : son ↔ muet.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveMini(
    modifier: Modifier = Modifier,
    muetAuDepart: Boolean = true,
) {
    var muet by remember { mutableStateOf(muetAuDepart) }
    var videoId by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var bloque by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { videoId = LiveMecque.videoId() }

    // Couper le son / mettre en pause quand l'écran n'est plus affiché
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> webView?.apply {
                    evaluateJavascript("var v=document.querySelector('video'); if(v){v.muted=true; v.pause();}", null)
                    onPause()
                }
                Lifecycle.Event.ON_RESUME -> webView?.apply {
                    onResume()
                    evaluateJavascript(script(muet), null)
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(muet) { webView?.evaluateJavascript(script(muet), null) }

    val or = Color(0xFFE6C068)
    Card(
        onClick = { muet = !muet },
        modifier = modifier,
        scale = CardDefaults.scale(focusedScale = 1.06f),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, or))),
        colors = CardDefaults.colors(containerColor = Color.Black),
    ) {
        Box(Modifier.fillMaxSize()) {
            val id = videoId
            if (id != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx: Context -> creerWebView(ctx, id, onBloque = { bloque = it }) { webView = it; it.evaluateJavascript(script(muet), null) } },
                    onRelease = { it.destroy(); webView = null },
                )
            } else {
                Text("🕋 Chargement…", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center))
            }
            if (bloque) {
                Text(
                    "YouTube demande une vérification.\nOuvre une fois le direct dans l'appli YouTube, puis reviens.",
                    color = Color.White, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
            }
            Text(
                if (muet) "🔇 OK = son" else "🔊 OK = muet",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Text(
                "🕋 En direct",
                color = or,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun creerWebView(
    ctx: Context,
    id: String,
    onBloque: (Boolean) -> Unit,
    onPret: (WebView) -> Unit,
): WebView =
    WebView(ctx).apply {
        setBackgroundColor(AndroidColor.BLACK)
        isFocusable = false
        isFocusableInTouchMode = false
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.userAgentString = UA_MOBILE
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                val msg = m.message()
                if (msg.startsWith("LIVEMINI")) {
                    Log.i("MonAccueil", "Live: $msg")
                    val b = msg.contains("not a bot") || msg.contains("pas un robot") ||
                        msg.contains("Connectez-vous pour confirmer")
                    post { onBloque(b && !msg.contains(" rs=4")) }
                }
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                onPret(view)
                // La page YouTube se construit en plusieurs fois : on réapplique
                view.postDelayed({ onPret(view) }, 3000)
                view.postDelayed({ onPret(view) }, 8000)
            }
        }
        loadUrl("https://m.youtube.com/watch?v=$id&autoplay=1&mute=1")
    }
