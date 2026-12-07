package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.FocusFlowApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionMode
import com.example.data.local.entity.FocusSessionStatus
import com.example.domain.AmbientAudioEngine
import com.example.domain.AmbientSoundscape
import com.example.widget.FocusGlanceWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TimerPhase {
    IDLE,
    FOCUSING,
    PAUSED,
    BREAK
}

data class FocusTimerState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val mode: FocusSessionMode = FocusSessionMode.POMODORO,
    val goalLabel: String = "Deep Focus",
    val isCountUp: Boolean = false,
    val focusDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val currentRound: Int = 1,
    val totalRounds: Int = 1,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val totalPhaseSeconds: Int = 25 * 60,
    val distractionAttempts: Int = 0,
    val sessionStartedAtMs: Long = 0L,
    val pausedFromPhase: TimerPhase = TimerPhase.FOCUSING
)

object FocusTimerStateHolder {
    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    fun update(transform: (FocusTimerState) -> FocusTimerState) {
        _state.value = transform(_state.value)
    }

    fun isFocusBlockingActive(): Boolean {
        return _state.value.phase == TimerPhase.FOCUSING
    }

    fun incrementDistractionAttempt() {
        if (_state.value.phase == TimerPhase.FOCUSING) {
            _state.value = _state.value.copy(distractionAttempts = _state.value.distractionAttempts + 1)
        }
    }
}

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var phaseTargetElapsedMs: Long = 0L
    private var stopwatchOriginElapsedMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val focusMin = intent.getIntExtra(EXTRA_FOCUS_MINUTES, 25).coerceIn(1, 180)
                val breakMin = intent.getIntExtra(EXTRA_BREAK_MINUTES, 5).coerceIn(0, 60)
                val longBreakMin = intent.getIntExtra(EXTRA_LONG_BREAK_MINUTES, 15).coerceIn(5, 45)
                val rounds = intent.getIntExtra(EXTRA_ROUNDS, 1).coerceIn(1, 8)
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: FocusSessionMode.POMODORO.name
                val mode = runCatching { FocusSessionMode.valueOf(modeName) }.getOrDefault(FocusSessionMode.POMODORO)
                val goal = intent.getStringExtra(EXTRA_GOAL_LABEL) ?: "Deep Focus"
                startFocusSession(focusMin, breakMin, longBreakMin, rounds, mode, goal)
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_SKIP_BREAK -> advanceAfterBreakOrFinish()
            ACTION_STOP -> {
                val cur = FocusTimerStateHolder.state.value
                finishSessionAndReset(completed = cur.isCountUp && cur.elapsedSeconds >= 60)
            }
        }
        return START_NOT_STICKY
    }

    private fun startFocusSession(
        focusMin: Int,
        breakMin: Int,
        longBreakMin: Int,
        totalRounds: Int,
        mode: FocusSessionMode,
        goalLabel: String
    ) {
        val isCountUp = mode == FocusSessionMode.STOPWATCH
        val totalSec = focusMin * 60
        FocusTimerStateHolder.update {
            FocusTimerState(
                phase = TimerPhase.FOCUSING,
                mode = mode,
                goalLabel = goalLabel,
                isCountUp = isCountUp,
                focusDurationMinutes = focusMin,
                breakDurationMinutes = breakMin,
                longBreakMinutes = longBreakMin,
                currentRound = 1,
                totalRounds = if (isCountUp) 1 else totalRounds,
                remainingSeconds = if (isCountUp) 0 else totalSec,
                elapsedSeconds = 0,
                totalPhaseSeconds = totalSec,
                distractionAttempts = 0,
                sessionStartedAtMs = System.currentTimeMillis(),
                pausedFromPhase = TimerPhase.FOCUSING
            )
        }
        phaseTargetElapsedMs = SystemClock.elapsedRealtime() + totalSec * 1000L
        stopwatchOriginElapsedMs = SystemClock.elapsedRealtime()
        promoteToForeground()
        FocusGlanceWidgetProvider.requestRefresh(this)
        startSelectedAmbientSoundIfConfigured()
        startTicker()
    }

    private fun startSelectedAmbientSoundIfConfigured() {
        val app = application as FocusFlowApplication
        serviceScope.launch(Dispatchers.IO) {
            val prefs = app.repository.getPreferencesSnapshot()
            if (prefs.ambientSoundscape != AmbientSoundscape.OFF) {
                AmbientAudioEngine.start(prefs.ambientSoundscape, prefs.ambientVolume)
            }
        }
    }

    private fun pauseTimer() {
        val current = FocusTimerStateHolder.state.value
        if (current.phase == TimerPhase.FOCUSING || current.phase == TimerPhase.BREAK) {
            tickerJob?.cancel()
            AmbientAudioEngine.stop()
            FocusTimerStateHolder.update {
                it.copy(
                    phase = TimerPhase.PAUSED,
                    pausedFromPhase = current.phase
                )
            }
            updateNotification()
            FocusGlanceWidgetProvider.requestRefresh(this)
        }
    }

    private fun resumeTimer() {
        val current = FocusTimerStateHolder.state.value
        if (current.phase == TimerPhase.PAUSED) {
            val targetPhase = current.pausedFromPhase
            FocusTimerStateHolder.update { it.copy(phase = targetPhase) }
            phaseTargetElapsedMs = SystemClock.elapsedRealtime() + current.remainingSeconds * 1000L
            stopwatchOriginElapsedMs = SystemClock.elapsedRealtime() - current.elapsedSeconds * 1000L
            if (targetPhase == TimerPhase.FOCUSING) {
                startSelectedAmbientSoundIfConfigured()
            }
            FocusGlanceWidgetProvider.requestRefresh(this)
            startTicker()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (true) {
                val state = FocusTimerStateHolder.state.value
                if (state.phase != TimerPhase.FOCUSING && state.phase != TimerPhase.BREAK) break

                if (state.isCountUp && state.phase == TimerPhase.FOCUSING) {
                    val elapsedSec = ((SystemClock.elapsedRealtime() - stopwatchOriginElapsedMs) / 1000L).toInt().coerceAtLeast(0)
                    FocusTimerStateHolder.update { it.copy(elapsedSeconds = elapsedSec, remainingSeconds = elapsedSec) }
                    updateNotification()
                } else {
                    val remainingMs = (phaseTargetElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                    val elapsedSec = (state.totalPhaseSeconds - remainingSec).coerceAtLeast(0)
                    FocusTimerStateHolder.update { it.copy(remainingSeconds = remainingSec, elapsedSeconds = elapsedSec) }
                    updateNotification()

                    if (remainingMs <= 0L) {
                        onPhaseComplete()
                        break
                    }
                }
                delay(500L)
            }
        }
    }

    private fun onPhaseComplete() {
        val current = FocusTimerStateHolder.state.value
        triggerHapticCue()
        if (current.phase == TimerPhase.FOCUSING) {
            AmbientAudioEngine.stop()
            saveSessionRecord(completed = true, state = current)
            val isFinalRound = current.currentRound >= current.totalRounds
            val chosenBreakMin = if (isFinalRound && current.totalRounds > 1) {
                current.longBreakMinutes
            } else {
                current.breakDurationMinutes
            }
            if (chosenBreakMin > 0) {
                val breakSec = chosenBreakMin * 60
                FocusTimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.BREAK,
                        remainingSeconds = breakSec,
                        totalPhaseSeconds = breakSec,
                        pausedFromPhase = TimerPhase.BREAK
                    )
                }
                phaseTargetElapsedMs = SystemClock.elapsedRealtime() + breakSec * 1000L
                postCompletionAlert(
                    "Round ${current.currentRound}/${current.totalRounds} complete!",
                    "Enjoy a ${chosenBreakMin}m mindful break."
                )
                FocusGlanceWidgetProvider.requestRefresh(this)
                startTicker()
            } else {
                advanceAfterBreakOrFinish()
            }
        } else if (current.phase == TimerPhase.BREAK) {
            advanceAfterBreakOrFinish()
        }
    }

    private fun advanceAfterBreakOrFinish() {
        val current = FocusTimerStateHolder.state.value
        if (current.currentRound < current.totalRounds) {
            val nextRound = current.currentRound + 1
            val totalSec = current.focusDurationMinutes * 60
            FocusTimerStateHolder.update {
                it.copy(
                    phase = TimerPhase.FOCUSING,
                    currentRound = nextRound,
                    remainingSeconds = totalSec,
                    totalPhaseSeconds = totalSec,
                    distractionAttempts = 0,
                    sessionStartedAtMs = System.currentTimeMillis(),
                    pausedFromPhase = TimerPhase.FOCUSING
                )
            }
            phaseTargetElapsedMs = SystemClock.elapsedRealtime() + totalSec * 1000L
            postCompletionAlert("Round $nextRound/${current.totalRounds} started", "Stay steady and intentional.")
            startSelectedAmbientSoundIfConfigured()
            FocusGlanceWidgetProvider.requestRefresh(this)
            startTicker()
        } else {
            postCompletionAlert("Focus cycle complete!", "All ${current.totalRounds} round(s) recorded.")
            resetToIdle()
        }
    }

    private fun finishSessionAndReset(completed: Boolean) {
        tickerJob?.cancel()
        val current = FocusTimerStateHolder.state.value
        if (current.phase == TimerPhase.FOCUSING ||
            (current.phase == TimerPhase.PAUSED && current.pausedFromPhase == TimerPhase.FOCUSING)
        ) {
            saveSessionRecord(completed = completed, state = current)
        }
        resetToIdle()
    }

    private fun saveSessionRecord(completed: Boolean, state: FocusTimerState) {
        val app = application as FocusFlowApplication
        val elapsedSec = if (state.isCountUp) {
            state.elapsedSeconds.coerceAtLeast(0)
        } else {
            (state.totalPhaseSeconds - state.remainingSeconds).coerceAtLeast(0)
        }
        val completedMin = if (state.isCountUp) {
            (elapsedSec / 60).coerceAtLeast(0)
        } else if (completed) {
            state.focusDurationMinutes
        } else {
            (elapsedSec / 60).coerceAtLeast(0)
        }
        val plannedMin = if (state.isCountUp) completedMin.coerceAtLeast(1) else state.focusDurationMinutes
        val status = if (completed) FocusSessionStatus.COMPLETED else FocusSessionStatus.CANCELLED
        serviceScope.launch(Dispatchers.IO) {
            app.repository.recordFocusSession(
                FocusSessionEntity(
                    mode = state.mode.name,
                    plannedMinutes = plannedMin,
                    completedMinutes = completedMin,
                    breakMinutes = state.breakDurationMinutes,
                    startedAt = if (state.sessionStartedAtMs > 0L) state.sessionStartedAtMs else System.currentTimeMillis(),
                    endedAt = System.currentTimeMillis(),
                    status = status.name,
                    distractionAttempts = state.distractionAttempts,
                    goalLabel = state.goalLabel
                )
            )
        }
    }

    private fun resetToIdle() {
        tickerJob?.cancel()
        AmbientAudioEngine.stop()
        val prev = FocusTimerStateHolder.state.value
        FocusTimerStateHolder.update {
            FocusTimerState(
                phase = TimerPhase.IDLE,
                mode = prev.mode,
                goalLabel = prev.goalLabel,
                focusDurationMinutes = prev.focusDurationMinutes,
                breakDurationMinutes = prev.breakDurationMinutes,
                longBreakMinutes = prev.longBreakMinutes,
                currentRound = 1,
                totalRounds = prev.totalRounds,
                remainingSeconds = prev.focusDurationMinutes * 60,
                totalPhaseSeconds = prev.focusDurationMinutes * 60
            )
        }
        FocusGlanceWidgetProvider.requestRefresh(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun promoteToForeground() {
        val notification = buildTimerNotification(FocusTimerStateHolder.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildTimerNotification(FocusTimerStateHolder.state.value))
    }

    private fun buildTimerNotification(state: FocusTimerState): Notification {
        val mins = state.remainingSeconds / 60
        val secs = state.remainingSeconds % 60
        val formattedTime = String.format("%02d:%02d", mins, secs)
        val phaseTitle = when (state.phase) {
            TimerPhase.FOCUSING -> "${state.goalLabel} • $formattedTime"
            TimerPhase.PAUSED -> "Paused • $formattedTime"
            TimerPhase.BREAK -> "Mindful Break • $formattedTime"
            TimerPhase.IDLE -> "FocusFlow Ready"
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FocusTimerService::class.java).apply {
                action = if (state.phase == TimerPhase.PAUSED) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FocusTimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, FocusFlowApplication.CHANNEL_FOCUS_TIMER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(phaseTitle)
            .setContentText(
                if (state.phase == TimerPhase.BREAK) "Step away and recharge."
                else "Distracting apps stay paused on-device."
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                if (state.phase == TimerPhase.PAUSED) "Resume" else "Pause",
                toggleActionIntent
            )
            .addAction(0, "End", stopIntent)
            .build()
    }

    private fun postCompletionAlert(title: String, body: String) {
        if (!PermissionChecker.hasPostNotifications(this)) return
        val nm = getSystemService(NotificationManager::class.java)
        val openIntent = PendingIntent.getActivity(
            this,
            3,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, FocusFlowApplication.CHANNEL_USAGE_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        nm.notify(ALERT_NOTIFICATION_ID, notif)
    }

    private fun triggerHapticCue() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(260L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(260L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(260L)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_TIMER"
        const val ACTION_PAUSE = "com.example.action.PAUSE_TIMER"
        const val ACTION_RESUME = "com.example.action.RESUME_TIMER"
        const val ACTION_STOP = "com.example.action.STOP_TIMER"
        const val ACTION_SKIP_BREAK = "com.example.action.SKIP_BREAK"

        const val EXTRA_FOCUS_MINUTES = "extra_focus_minutes"
        const val EXTRA_BREAK_MINUTES = "extra_break_minutes"
        const val EXTRA_LONG_BREAK_MINUTES = "extra_long_break_minutes"
        const val EXTRA_ROUNDS = "extra_rounds"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_GOAL_LABEL = "extra_goal_label"

        private const val NOTIFICATION_ID = 2001
        private const val ALERT_NOTIFICATION_ID = 2002

        fun start(
            context: Context,
            focusMinutes: Int,
            breakMinutes: Int,
            mode: FocusSessionMode,
            goalLabel: String,
            rounds: Int = 1,
            longBreakMinutes: Int = 15
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_FOCUS_MINUTES, focusMinutes)
                putExtra(EXTRA_BREAK_MINUTES, breakMinutes)
                putExtra(EXTRA_LONG_BREAK_MINUTES, longBreakMinutes)
                putExtra(EXTRA_ROUNDS, rounds)
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_GOAL_LABEL, goalLabel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).apply { this.action = action }
            context.startService(intent)
        }
    }
}
