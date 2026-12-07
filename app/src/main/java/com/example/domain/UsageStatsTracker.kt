package com.example.domain

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.repository.FocusFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val totalMinutes: Int,
    val launchCount: Int,
    val category: String
)

data class HourlyUsageBucket(
    val hourOfDay: Int,
    val totalMinutes: Int
)

class UsageStatsTracker(
    private val context: Context,
    private val catalogHelper: AppCatalogHelper,
    private val repository: FocusFlowRepository
) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun syncRecentUsage(daysBack: Int = 7): List<UsageSnapshotEntity> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext emptyList()
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext emptyList()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val allSnapshots = mutableListOf<UsageSnapshotEntity>()
        val now = System.currentTimeMillis()

        for (offset in (daysBack - 1) downTo 0) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayStart = cal.timeInMillis
            val dayEnd = if (offset == 0) now else (dayStart + 24L * 60L * 60L * 1000L - 1L)
            val dateKey = dateFormat.format(Date(dayStart))

            val dayUsage = computeUsageForWindow(usageStatsManager, dayStart, dayEnd, dateKey)
            if (dayUsage.isNotEmpty()) {
                allSnapshots.addAll(dayUsage)
            }
        }

        if (allSnapshots.isNotEmpty()) {
            repository.saveUsageSnapshots(allSnapshots)
        }
        allSnapshots
    }

    suspend fun getTodayUsageMinutesForApp(packageName: String): Int = withContext(Dispatchers.IO) {
        if (hasUsageAccess()) {
            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usageStatsManager != null) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val map = computeUsageMapForWindow(usageStatsManager, cal.timeInMillis, System.currentTimeMillis())
                val stats = map[packageName]
                if (stats != null) return@withContext (stats.totalMs / 60_000L).toInt()
            }
        }
        val today = repository.getUsageForDateOnce(FocusFlowRepository.todayDateKey())
        today.firstOrNull { it.packageName == packageName }?.totalMinutes ?: 0
    }

    suspend fun getTodayHourlyUsage(): List<HourlyUsageBucket> = withContext(Dispatchers.IO) {
        val emptyBuckets = (0..23).map { HourlyUsageBucket(it, 0) }
        if (!hasUsageAccess()) return@withContext emptyBuckets
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext emptyBuckets

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = System.currentTimeMillis()
        val hourlyMs = LongArray(24)
        val activeStartByPkg = HashMap<String, Long>()
        val events = usm.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()
        val tmpCal = Calendar.getInstance()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == context.packageName) continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStartByPkg.containsKey(pkg)) {
                        activeStartByPkg[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val began = activeStartByPkg.remove(pkg) ?: continue
                    if (event.timeStamp > began) {
                        tmpCal.timeInMillis = began
                        val hr = tmpCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                        hourlyMs[hr] += (event.timeStamp - began)
                    }
                }
            }
        }
        (0..23).map { hr ->
            HourlyUsageBucket(hr, (hourlyMs[hr] / 60_000L).toInt())
        }
    }

    private data class MutableAppStat(var totalMs: Long = 0L, var launches: Int = 0, var activeStartMs: Long = 0L)

    private fun computeUsageForWindow(
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long,
        dateKey: String
    ): List<UsageSnapshotEntity> {
        val statsMap = computeUsageMapForWindow(usm, startMs, endMs)
        return statsMap.entries
            .mapNotNull { (pkg, stat) ->
                if (pkg == context.packageName) return@mapNotNull null
                val mins = (stat.totalMs / 60_000L).toInt()
                if (mins <= 0 && stat.launches <= 0) return@mapNotNull null
                UsageSnapshotEntity(
                    dateKey = dateKey,
                    packageName = pkg,
                    appName = catalogHelper.getAppNameOrPackage(pkg),
                    totalMinutes = mins.coerceAtLeast(if (stat.totalMs > 15_000L) 1 else 0),
                    launchCount = stat.launches,
                    category = AppCatalogHelper.inferCategory(pkg).name
                )
            }
            .sortedByDescending { it.totalMinutes }
    }

    private fun computeUsageMapForWindow(
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long
    ): Map<String, MutableAppStat> {
        val map = HashMap<String, MutableAppStat>()
        val events = usm.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val stat = map.getOrPut(pkg) { MutableAppStat() }
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (stat.activeStartMs == 0L) {
                        stat.activeStartMs = event.timeStamp
                    }
                    stat.launches += 1
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (stat.activeStartMs > 0L && event.timeStamp >= stat.activeStartMs) {
                        stat.totalMs += (event.timeStamp - stat.activeStartMs)
                        stat.activeStartMs = 0L
                    }
                }
            }
        }
        map.values.forEach { stat ->
            if (stat.activeStartMs > 0L && endMs > stat.activeStartMs) {
                stat.totalMs += (endMs - stat.activeStartMs)
                stat.activeStartMs = 0L
            }
        }
        return map
    }
}
