package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.backup.LocalBackupManager
import com.example.data.local.FocusFlowDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FocusFlowRepository
import com.example.domain.AppCatalogHelper
import com.example.domain.UsageStatsTracker
import com.example.service.ScheduleWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class FocusFlowApplication : Application() {

    lateinit var database: FocusFlowDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var repository: FocusFlowRepository
        private set
    lateinit var appCatalogHelper: AppCatalogHelper
        private set
    lateinit var usageStatsTracker: UsageStatsTracker
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = FocusFlowDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        val backupManager = LocalBackupManager(this, database, preferencesRepository)
        repository = FocusFlowRepository(database, preferencesRepository, backupManager)
        appCatalogHelper = AppCatalogHelper(this)
        usageStatsTracker = UsageStatsTracker(this, appCatalogHelper, repository)

        createNotificationChannels()
        appScope.launch {
            FocusFlowDatabase.seedInitialCatalog(database)
            repository.ensureTodayGoalRow()
        }
        enqueuePeriodicScheduleWorker()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val timerChannel = NotificationChannel(
                CHANNEL_FOCUS_TIMER,
                "Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active Pomodoro and deep focus countdown notifications"
            }
            val alertsChannel = NotificationChannel(
                CHANNEL_USAGE_ALERTS,
                "Limits & Focus Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily app usage limit warnings and session completion alerts"
            }
            val vpnChannel = NotificationChannel(
                CHANNEL_VPN_GUARD,
                "Local Website Blocker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "On-device DNS filter status notification"
            }
            nm.createNotificationChannels(listOf(timerChannel, alertsChannel, vpnChannel))
        }
    }

    fun enqueuePeriodicScheduleWorker() {
        runCatching {
            val wm = WorkManager.getInstance(this)
            val request = PeriodicWorkRequestBuilder<ScheduleWorker>(15, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(
                "focusflow_periodic_usage_check",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    companion object {
        const val CHANNEL_FOCUS_TIMER = "focus_timer_channel"
        const val CHANNEL_USAGE_ALERTS = "usage_alerts_channel"
        const val CHANNEL_VPN_GUARD = "vpn_guard_channel"
    }
}
