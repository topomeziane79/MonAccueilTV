package com.monlauncher.tv

import android.graphics.BitmapFactory
import android.text.Html
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Photos libres de droits de l'Algérie (nature et villes) depuis Wikimedia Commons.
 * Chaque photo affiche son auteur et sa licence, comme le demandent les licences libres.
 */
object WikimediaPhotos {

    data class Photo(val url: String, val credit: String)

    // Catégories de photos sélectionnées (qualité vérifiée par la communauté)
    private val CATEGORIES = listOf(
        // Nature
        "Quality images from Wiki Loves Earth 2015 in Algeria",
        "Quality images from Wiki Loves Earth 2016 in Algeria",
        "Quality images from Wiki Loves Earth 2017 in Algeria",
        "Quality images from Wiki Loves Earth 2018 in Algeria",
        "Landscapes of Algeria",
        "Mountains of Algeria",
        "Beaches of Algeria",
        "Sahara in Algeria",
        "Tassili n'Ajjer",
        "Djurdjura National Park",
        "Quality images of Tassili n'Ajjer",
        // Villes
        "Quality images of Algiers",
        "Casbah of Algiers",
        "Views of Algiers",
        "Ghardaïa",
        "Constantine, Algeria",
        "Oran",
        "Featured pictures of Algeria",
    )

    // On écarte ce qui n'est ni paysage ni ville (sport, portraits, musées, objets…)
    private val EXCLUS = listOf(
        "museum", "musée", "bardo", "coin", "stamp", "statue", "mosaic",
        "football", "soccer", "match", " vs ", "player", "joueur", "team", "équipe",
        "portrait", "minister", "ministre", "president", "président", "meeting",
        "concert", "conference", "interior", "intérieur", "manuscript", "logo", "map", "carte",
    )

    private const val USER_AGENT =
        "MonAccueilTV/1.0 (https://github.com/topomeziane79/MonAccueilTV)"

    suspend fun load(): List<Photo> = withContext(Dispatchers.IO) {
        val photos = CATEGORIES.flatMap { cat ->
            runCatching { fetchCategory(cat) }
                .onFailure { Log.w("MonAccueil", "Catégorie $cat indisponible", it) }
                .getOrDefault(emptyList())
        }.distinctBy { it.url }
        Log.i("MonAccueil", "Photos d'Algérie trouvées : ${photos.size}")
        photos.shuffled()
    }

    suspend fun download(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            open(url).inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        }.onFailure { Log.w("MonAccueil", "Photo non chargée", it) }.getOrNull()
    }

    private fun fetchCategory(category: String): List<Photo> {
        val api = "https://commons.wikimedia.org/w/api.php?action=query&format=json" +
            "&generator=categorymembers&gcmtype=file&gcmlimit=200" +
            "&gcmtitle=" + URLEncoder.encode("Category:$category", "UTF-8") +
            "&prop=imageinfo%7Ccategories&cllimit=50&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=1920" +
            "&iiextmetadatafilter=Artist%7CLicenseShortName%7CObjectName"
        val body = open(api).inputStream.bufferedReader().use { it.readText() }
        val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages")
            ?: return emptyList()

        val result = mutableListOf<Photo>()
        for (key in pages.keys()) {
            val page = pages.optJSONObject(key) ?: continue
            val title = page.optString("title")
            if (EXCLUS.any { title.contains(it, ignoreCase = true) }) continue
            val cats = page.optJSONArray("categories")?.toString().orEmpty()
            if (EXCLUS.any { cats.contains(it, ignoreCase = true) }) continue
            if (!title.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") }) continue
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val w = info.optInt("width")
            val h = info.optInt("height")
            if (w < 1600 || w < h * 1.3) continue // paysage uniquement
            val thumb = info.optString("thumburl")
            if (thumb.isEmpty()) continue
            val meta = info.optJSONObject("extmetadata")
            fun field(name: String) = meta?.optJSONObject(name)?.optString("value")
                ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() }
                .orEmpty()
            val nom = field("ObjectName").ifEmpty {
                title.removePrefix("File:").substringBeforeLast('.')
            }.take(60)
            val auteur = field("Artist").take(40)
            val licence = field("LicenseShortName")
            val credit = listOf(nom, auteur, licence, "Wikimedia Commons")
                .filter { it.isNotBlank() }.joinToString(" · ")
            result += Photo(thumb, credit)
        }
        return result
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            setRequestProperty("User-Agent", USER_AGENT)
            connectTimeout = 15_000
            readTimeout = 30_000
        }
}
