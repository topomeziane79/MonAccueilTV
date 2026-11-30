package com.monlauncher.tv

import android.content.Context
import android.content.Intent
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

    /** Liste toutes les applis TV installées, triées par nom. */
    fun loadApps(context: Context): List<TvApp> {
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

        return pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .mapNotNull { info ->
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
                            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                            .setClassName(ai.packageName, ai.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.getOrNull()
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
