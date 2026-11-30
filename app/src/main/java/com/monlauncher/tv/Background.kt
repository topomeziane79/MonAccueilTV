package com.monlauncher.tv

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val DOSSIER = "fonds"
private val EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp")

private class Fond(val credit: String?, val load: suspend () -> ImageBitmap?)

/**
 * Diaporama : photos d'Algérie de Wikimedia Commons (nature et villes)
 * + tes propres photos placées dans app/src/main/assets/fonds/.
 * Change toutes les 5 minutes (Config.DUREE_FOND_SECONDES).
 */
@Composable
fun BackgroundSlideshow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var affiche by remember { mutableStateOf<Pair<ImageBitmap, String?>?>(null) }

    LaunchedEffect(Unit) {
        val locales = runCatching { context.assets.list(DOSSIER)?.toList() }.getOrNull().orEmpty()
            .filter { f -> EXTENSIONS.any { f.lowercase().endsWith(it) } }
            .map { nom -> Fond(null) { withContext(Dispatchers.IO) { decodeAsset(context, "$DOSSIER/$nom") } } }
        val enLigne = WikimediaPhotos.load()
            .map { p -> Fond(p.credit) { WikimediaPhotos.download(p.url) } }
        val tous = (locales + enLigne).shuffled()
        if (tous.isEmpty()) return@LaunchedEffect

        var i = 0
        var echecs = 0
        while (true) {
            val fond = tous[i % tous.size]
            i++
            val img = runCatching { fond.load() }.getOrNull()
            if (img != null) {
                affiche = img to fond.credit
                echecs = 0
                delay(Config.DUREE_FOND_SECONDES * 1000L)
            } else {
                echecs++
                delay(if (echecs > tous.size) 60_000L else 1_000L) // pas d'internet : on réessaie plus tard
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF00452A), Color(0xFF0B1A12))))
    ) {
        Crossfade(targetState = affiche, animationSpec = tween(2000), label = "fond") { a ->
            Box(Modifier.fillMaxSize()) {
                if (a != null) {
                    Image(a.first, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                // Voile sombre pour la lisibilité
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.65f),
                            0.45f to Color.Black.copy(alpha = 0.2f),
                            1f to Color.Black.copy(alpha = 0.8f),
                        )
                    )
                )
                a?.second?.let { credit ->
                    Text(
                        "📷 $credit",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                    )
                }
            }
        }
    }
}

/** Charge une image réduite à ~1920 px de large pour économiser la mémoire. */
private fun decodeAsset(context: Context, path: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 1920) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
}.getOrNull()
