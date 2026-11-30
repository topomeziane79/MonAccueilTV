package com.monlauncher.tv

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class TvApp(
    val label: String,
    val packageName: String,
    val image: ImageBitmap,
    val isBanner: Boolean,
    val launchIntent: Intent,
)

object AppRepository {

    /**
     * Toutes les applis installées qu'on peut ouvrir :
     * d'abord les applis TV, puis les applis « téléphone » installées en plus.
     */
    fun loadApps(context: Context): List<TvApp> {
        val pm = context.packageManager
        fun query(category: String): List<Pair<ResolveInfo, String>> =
            runCatching {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
                    .map { it to category }
            }.getOrDefault(emptyList())

        val resolved = query(Intent.CATEGORY_LEANBACK_LAUNCHER) + query(Intent.CATEGORY_LAUNCHER)

        val apps = resolved
            .filter { (info, _) -> info.activityInfo.packageName != context.packageName }
            .distinctBy { (info, _) -> info.activityInfo.packageName }
            .mapNotNull { (info, category) ->
                runCatching {
                    val ai = info.activityInfo
                    val banner = ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm)
                    val image = if (banner != null) {
                        banner.toBitmap(320, 180).asImageBitmap()
                    } else {
                        info.loadIcon(pm).toBitmap(128, 128).asImageBitmap()
                    }
                    TvApp(
                        label = info.loadLabel(pm).toString(),
                        packageName = ai.packageName,
                        image = image,
                        isBanner = banner != null,
                        launchIntent = Intent(Intent.ACTION_MAIN)
                            .addCategory(category)
                            .setClassName(ai.packageName, ai.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure { Log.w("MonAccueil", "Appli ignorée", it) }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }

        Log.i("MonAccueil", "Applis trouvées : ${apps.size}")
        return apps
    }
}
