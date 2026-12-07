package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.FocusFlowApplication
import com.example.MainActivity
import com.example.R
import com.example.data.repository.FocusFlowRepository
import com.example.domain.OfflineAiCoachEngine
import com.example.service.FocusTimerState
import com.example.service.FocusTimerStateHolder
import com.example.service.TimerPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class WidgetDisplayModel(
    val screenTimeText: String,
    val subtitleText: String,
    val streakBadgeText: String,
    val ctaLabel: String
)

class FocusGlanceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? FocusFlowApplication
                if (app != null) {
                    val prefs = app.repository.getPreferencesSnapshot()
                    val todayUsage = app.repository.getUsageForDateOnce(FocusFlowRepository.todayDateKey())
                    val todayMin = todayUsage.sumOf { it.totalMinutes }
                    val timer = FocusTimerStateHolder.state.value
                    val model = formatWidgetModel(
                        todayScreenMinutes = todayMin,
                        screenGoalMinutes = prefs.dailyScreenGoalMinutes,
                        currentStreak = prefs.currentStreak,
                        timerState = timer
                    )
                    appWidgetIds.forEach { id ->
                        appWidgetManager.updateAppWidget(id, buildRemoteViews(context, model))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_FOCUS_TAB = "extra_open_focus_tab"

        fun formatWidgetModel(
            todayScreenMinutes: Int,
            screenGoalMinutes: Int,
            currentStreak: Int,
            timerState: FocusTimerState
        ): WidgetDisplayModel {
            val screenText = "${OfflineAiCoachEngine.formatDuration(todayScreenMinutes)} today"
            val goalText = OfflineAiCoachEngine.formatDuration(screenGoalMinutes)
            val subtitle = when (timerState.phase) {
                TimerPhase.FOCUSING -> {
                    val displaySecs = if (timerState.isCountUp) timerState.elapsedSeconds else timerState.remainingSeconds
                    val m = displaySecs / 60
                    val s = displaySecs % 60
                    val suffix = if (timerState.isCountUp) "elapsed" else "left"
                    "Focusing • ${String.format("%02d:%02d", m, s)} $suffix"
                }
                TimerPhase.PAUSED -> "Focus paused • Tap to resume"
                TimerPhase.BREAK -> "Mindful break active"
                TimerPhase.IDLE -> "Budget: $goalText • 100% Offline"
            }
            val cta = if (timerState.phase == TimerPhase.IDLE) "Focus" else "Open"
            return WidgetDisplayModel(
                screenTimeText = screenText,
                subtitleText = subtitle,
                streakBadgeText = "${currentStreak}d streak",
                ctaLabel = cta
            )
        }

        fun buildRemoteViews(context: Context, model: WidgetDisplayModel): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_focusflow_glance)
            views.setTextViewText(R.id.widget_screen_time, model.screenTimeText)
            views.setTextViewText(R.id.widget_focus_status, model.subtitleText)
            views.setTextViewText(R.id.widget_streak_badge, model.streakBadgeText)
            views.setTextViewText(R.id.widget_focus_button, model.ctaLabel)

            val openHomeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openFocusIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_FOCUS_TAB, true)
            }
            val rootPending = PendingIntent.getActivity(
                context,
                10,
                openHomeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val focusPending = PendingIntent.getActivity(
                context,
                11,
                openFocusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, rootPending)
            views.setOnClickPendingIntent(R.id.widget_focus_button, focusPending)
            return views
        }

        fun requestRefresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, FocusGlanceWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, FocusGlanceWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
