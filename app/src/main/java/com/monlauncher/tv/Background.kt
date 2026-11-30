package com.monlauncher.tv

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val DOSSIER = "fonds"
private val EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp")

/**
 * Diaporama des photos placées dans app/src/main/assets/fonds/
 * (ex. : Casbah d'Alger, Tassili, Ghardaïa, Constantine…).
 * Sans photos, un dégradé vert est affiché.
 */
@Composable
fun BackgroundSlideshow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val fichiers = remember {
        runCatching { context.assets.list(DOSSIER)?.toList() }.getOrNull().orEmpty()
            .filter { f -> EXTENSIONS.any { f.lowercase().endsWith(it) } }
            .sorted()
    }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(fichiers) {
        if (fichiers.isEmpty()) return@LaunchedEffect
        var i = 0
        while (true) {
            val nom = fichiers[i % fichiers.size]
            withContext(Dispatchers.IO) { decode(context, "$DOSSIER/$nom") }?.let { image = it }
            i++
            delay(Config.DUREE_FOND_SECONDES * 1000L)
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF00452A), Color(0xFF0B1A12))))
    ) {
        Crossfade(targetState = image, animationSpec = tween(1500), label = "fond") { img ->
            if (img != null) {
                Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

/** Charge une image réduite à ~1920 px de large pour économiser la mémoire. */
private fun decode(context: Context, path: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 1920) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
}.getOrNull()
