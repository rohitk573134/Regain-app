package com.example.service

import android.app.Notification
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.FocusFlowApplication
import com.example.domain.AppCatalogHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        val pkg = statusBarNotif.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return
        if (statusBarNotif.isOngoing) return

        val app = application as FocusFlowApplication
        val notification = statusBarNotif.notification
        val title = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.take(60) ?: ""
        val category = inferNotificationCategory(notification.category, pkg)

        scope.launch {
            val prefs = app.repository.getPreferencesSnapshot()
            val rule = app.repository.getAllAppRulesOnce().firstOrNull { it.packageName == pkg }
            val shouldSuppress = (prefs.notificationBatchingEnabled || FocusTimerStateHolder.isFocusBlockingActive()) &&
                (rule?.isAllowedInFocus != true) &&
                (category == "Social" || category == "Video & Media" || category == "Promo & Other")

            if (shouldSuppress && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    // Snooze non-essential distracting notification for 15 minutes during focus/batching
                    snoozeNotification(statusBarNotif.key, 15 * 60 * 1000L)
                }
            }

            val appName = rule?.appName ?: app.appCatalogHelper.getAppNameOrPackage(pkg)
            app.repository.recordNotification(
                packageName = pkg,
                appName = appName,
                title = title.ifBlank { "Notification" },
                category = category,
                wasSuppressed = shouldSuppress
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun inferNotificationCategory(sysCategory: String?, pkg: String): String {
        return when (sysCategory) {
            Notification.CATEGORY_SOCIAL, Notification.CATEGORY_MESSAGE -> "Social"
            Notification.CATEGORY_EMAIL, Notification.CATEGORY_EVENT, Notification.CATEGORY_REMINDER -> "Productivity"
            Notification.CATEGORY_PROMO, Notification.CATEGORY_RECOMMENDATION -> "Promo & Other"
            else -> AppCatalogHelper.inferCategory(pkg).label
        }
    }
}
