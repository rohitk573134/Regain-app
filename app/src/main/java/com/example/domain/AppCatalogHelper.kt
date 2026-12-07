package com.example.domain

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.data.local.entity.AppCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory
)

class AppCatalogHelper(private val context: Context) {
    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    suspend fun getLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                val appInfo = info.activityInfo?.applicationInfo
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    category = inferCategory(pkg, appInfo)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    fun getAppNameOrPackage(packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    suspend fun getAppIconBitmap(packageName: String): Bitmap? = withContext(Dispatchers.IO) {
        iconCache[packageName]?.let { return@withContext it }
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable).also { iconCache[packageName] = it }
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceIn(64, 144)
        val height = drawable.intrinsicHeight.coerceIn(64, 144)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        fun inferCategory(packageName: String, appInfo: ApplicationInfo? = null): AppCategory {
            val lower = packageName.lowercase()
            when {
                lower.contains("instagram") || lower.contains("facebook") || lower.contains("snapchat") ||
                    lower.contains("twitter") || lower.contains("musically") || lower.contains("tiktok") ||
                    lower.contains("reddit") || lower.contains("whatsapp") || lower.contains("telegram") ||
                    lower.contains("discord") || lower.contains("threads") -> return AppCategory.SOCIAL

                lower.contains("youtube") || lower.contains("netflix") || lower.contains("twitch") ||
                    lower.contains("spotify") || lower.contains("disney") || lower.contains("primevideo") ||
                    lower.contains("hulu") || lower.contains("vimeo") -> return AppCategory.VIDEO

                lower.contains("game") || lower.contains("supercell") || lower.contains("roblox") ||
                    lower.contains("minecraft") || lower.contains("pubg") || lower.contains("ea.") -> return AppCategory.GAMES

                lower.contains("docs") || lower.contains("notion") || lower.contains("slack") ||
                    lower.contains("trello") || lower.contains("asana") || lower.contains("anki") ||
                    lower.contains("quizlet") || lower.contains("duolingo") || lower.contains("kindle") ||
                    lower.contains("obsidian") || lower.contains("calendar") || lower.contains("keep") -> return AppCategory.PRODUCTIVITY
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
                return when (appInfo.category) {
                    ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                    ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> AppCategory.VIDEO
                    ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                    else -> AppCategory.OTHER
                }
            }
            return AppCategory.OTHER
        }
    }
}
