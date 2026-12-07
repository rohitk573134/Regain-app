package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.FocusFlowApplication
import com.example.MainActivity
import com.example.R

class ScheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FocusFlowApplication ?: return Result.success()
        app.repository.ensureTodayGoalRow()

        if (app.usageStatsTracker.hasUsageAccess()) {
            val snapshots = app.usageStatsTracker.syncRecentUsage(daysBack = 1)
            val rules = app.repository.getAllAppRulesOnce().associateBy { it.packageName }

            if (PermissionChecker.hasPostNotifications(applicationContext)) {
                val nm = applicationContext.getSystemService(NotificationManager::class.java)
                snapshots.forEach { stat ->
                    val rule = rules[stat.packageName] ?: return@forEach
                    if (rule.dailyLimitMinutes > 0) {
                        val pct = (stat.totalMinutes * 100) / rule.dailyLimitMinutes
                        if (pct >= rule.warningThresholdPct && stat.totalMinutes < rule.dailyLimitMinutes) {
                            val remaining = rule.dailyLimitMinutes - stat.totalMinutes
                            val intent = PendingIntent.getActivity(
                                applicationContext,
                                stat.packageName.hashCode(),
                                Intent(applicationContext, MainActivity::class.java),
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val notif = NotificationCompat.Builder(applicationContext, FocusFlowApplication.CHANNEL_USAGE_ALERTS)
                                .setSmallIcon(R.drawable.ic_launcher_foreground)
                                .setContentTitle("${rule.appName}: ${remaining}m left today")
                                .setContentText("You've reached $pct% of your ${rule.dailyLimitMinutes}m daily limit.")
                                .setAutoCancel(true)
                                .setContentIntent(intent)
                                .build()
                            nm.notify(4000 + (stat.packageName.hashCode() and 0xFF), notif)
                        }
                    }
                }
            }
        }
        com.example.widget.FocusGlanceWidgetProvider.requestRefresh(applicationContext)
        return Result.success()
    }
}
