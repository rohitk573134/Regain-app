package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusFlowApplication
import com.example.data.local.dao.NotificationAppStat
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionMode
import com.example.data.local.entity.GoalProgressEntity
import com.example.data.local.entity.NotificationRecordEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.local.entity.WebsiteListType
import com.example.data.local.entity.WebsiteRuleEntity
import com.example.data.preferences.UserPreferencesState
import com.example.data.repository.FocusFlowRepository
import com.example.domain.AmbientAudioEngine
import com.example.domain.AmbientSoundscape
import com.example.domain.CoachBriefing
import com.example.domain.FrictionMode
import com.example.domain.HourlyUsageBucket
import com.example.domain.InstalledAppInfo
import com.example.domain.OfflineAiCoachEngine
import com.example.service.FocusTimerService
import com.example.service.FocusTimerState
import com.example.service.FocusTimerStateHolder
import com.example.service.LocalDnsVpnService
import com.example.service.PermissionChecker
import com.example.service.PermissionStatusSnapshot
import com.example.service.TimerPhase
import com.example.service.VpnBlockerStatus
import com.example.ui.theme.ThemeMode
import com.example.widget.FocusGlanceWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class MainUiState(
    val preferences: UserPreferencesState = UserPreferencesState(),
    val permissions: PermissionStatusSnapshot = PermissionStatusSnapshot(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val appRules: List<AppRuleEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val todayUsage: List<UsageSnapshotEntity> = emptyList(),
    val weekUsage: List<UsageSnapshotEntity> = emptyList(),
    val monthUsage: List<UsageSnapshotEntity> = emptyList(),
    val distractionsToday: List<DistractionEventEntity> = emptyList(),
    val websiteRules: List<WebsiteRuleEntity> = emptyList(),
    val notifications: List<NotificationRecordEntity> = emptyList(),
    val notificationAppStats: List<NotificationAppStat> = emptyList(),
    val todayGoal: GoalProgressEntity? = null,
    val achievements: List<AchievementEntity> = emptyList(),
    val hourlyUsage: List<HourlyUsageBucket> = emptyList(),
    val coachBriefing: CoachBriefing = OfflineAiCoachEngine.generateBriefing(
        prefs = UserPreferencesState(),
        todayUsage = emptyList(),
        weekUsage = emptyList(),
        sessions = emptyList(),
        rules = emptyList(),
        distractionsToday = emptyList(),
        hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ),
    val timerState: FocusTimerState = FocusTimerState(),
    val activeAmbientSound: AmbientSoundscape = AmbientSoundscape.OFF,
    val vpnRunning: Boolean = false,
    val vpnBlockedCount: Int = 0,
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FocusFlowApplication
    val repository = app.repository
    val appCatalogHelper = app.appCatalogHelper

    private val permissionsFlow = MutableStateFlow(PermissionChecker.checkAll(app))
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val hourlyUsageFlow = MutableStateFlow<List<HourlyUsageBucket>>(emptyList())
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val todayKey = FocusFlowRepository.todayDateKey()
    private val weekStartKey = FocusFlowRepository.dateKeyOffset(-6)
    private val monthStartKey = FocusFlowRepository.dateKeyOffset(-29)

    private val coreDataFlow = combine(
        repository.preferences,
        permissionsFlow,
        installedAppsFlow,
        repository.appRules,
        repository.schedules
    ) { prefs, perms, apps, rules, schedules ->
        CoreBundle(prefs, perms, apps, rules, schedules)
    }

    private val usageAndSessionsFlow = combine(
        repository.observeUsageForDate(todayKey),
        repository.observeUsageSince(weekStartKey),
        repository.observeUsageSince(monthStartKey),
        repository.focusSessions,
        repository.observeDistractionsForDate(todayKey)
    ) { todayU, weekU, monthU, sessions, distractions ->
        UsageBundle(todayU, weekU, monthU, sessions, distractions)
    }

    private val extrasFlow = combine(
        repository.websiteRules,
        repository.recentNotifications,
        repository.observeNotificationStatsForDate(todayKey),
        repository.observeGoalForDate(todayKey),
        repository.achievements
    ) { websites, notifs, notifStats, goal, achievements ->
        ExtrasBundle(websites, notifs, notifStats, goal, achievements)
    }

    private val liveServicesFlow = combine(
        FocusTimerStateHolder.state,
        VpnBlockerStatus.isRunning,
        VpnBlockerStatus.blockedQueryCount,
        AmbientAudioEngine.currentSound,
        snackbarFlow
    ) { timer, vpnRun, vpnCount, activeAmbient, snack ->
        LiveBundle(timer, vpnRun, vpnCount, activeAmbient, snack)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        usageAndSessionsFlow,
        extrasFlow,
        liveServicesFlow,
        hourlyUsageFlow
    ) { core, usage, extras, live, hourly ->
        val briefing = OfflineAiCoachEngine.generateBriefing(
            prefs = core.prefs,
            todayUsage = usage.today,
            weekUsage = usage.week,
            sessions = usage.sessions,
            rules = core.rules,
            distractionsToday = usage.distractions,
            hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            hourlyUsage = hourly
        )
        MainUiState(
            preferences = core.prefs,
            permissions = core.perms,
            installedApps = core.apps,
            appRules = core.rules,
            schedules = core.schedules,
            focusSessions = usage.sessions,
            todayUsage = usage.today,
            weekUsage = usage.week,
            monthUsage = usage.month,
            distractionsToday = usage.distractions,
            websiteRules = extras.websites,
            notifications = extras.notifs,
            notificationAppStats = extras.notifStats,
            todayGoal = extras.goal,
            achievements = extras.achievements,
            hourlyUsage = hourly,
            coachBriefing = briefing,
            timerState = live.timer,
            activeAmbientSound = live.activeAmbientSound,
            vpnRunning = live.vpnRunning,
            vpnBlockedCount = live.vpnBlockedCount,
            snackbarMessage = live.snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState()
    )

    init {
        loadInstalledApps()
        refreshSystemState()
    }

    fun refreshSystemState() {
        val perms = PermissionChecker.checkAll(app)
        permissionsFlow.value = perms
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureTodayGoalRow()
            if (perms.usageAccessGranted) {
                app.usageStatsTracker.syncRecentUsage(daysBack = 7)
                hourlyUsageFlow.value = app.usageStatsTracker.getTodayHourlyUsage()
            }
            FocusGlanceWidgetProvider.requestRefresh(app)
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            installedAppsFlow.value = appCatalogHelper.getLaunchableApps()
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun postMessage(message: String) {
        snackbarFlow.value = message
    }

    fun completeOnboarding(screenGoalMinutes: Int, focusGoalMinutes: Int) {
        viewModelScope.launch {
            repository.completeOnboarding(screenGoalMinutes, focusGoalMinutes)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun updateGoals(screenGoalMin: Int, focusGoalMin: Int, studyGoalMin: Int) {
        viewModelScope.launch {
            repository.updateGoals(screenGoalMin, focusGoalMin, studyGoalMin)
            FocusGlanceWidgetProvider.requestRefresh(app)
            postMessage("Daily goals updated.")
        }
    }

    fun updateTimerDefaults(focusMin: Int, breakMin: Int) {
        viewModelScope.launch { repository.updateTimerDefaults(focusMin, breakMin) }
    }

    fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null, pin: String? = null) {
        viewModelScope.launch {
            repository.setStrictMode(enabled, cooldownSeconds, pin)
            postMessage(if (enabled) "Strict Mode enabled." else "Strict Mode disabled.")
        }
    }

    suspend fun verifyStrictPin(pin: String): Boolean = repository.verifyStrictPin(pin)

    fun isRelaxingRuleLocked(): Boolean {
        val state = uiState.value
        val activeFocus = state.timerState.phase == TimerPhase.FOCUSING
        return state.preferences.strictModeEnabled && (activeFocus || state.preferences.strictModePinHash.isNotEmpty())
    }

    fun setProductiveMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setProductiveMode(enabled)
            postMessage(if (enabled) "Productive Mode activated." else "Productive Mode paused.")
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setFrictionMode(mode: FrictionMode) {
        viewModelScope.launch {
            repository.setFrictionMode(mode)
            postMessage("Launch friction set to ${mode.label}.")
        }
    }

    fun setAmbientSoundscape(soundscape: AmbientSoundscape) {
        viewModelScope.launch {
            val vol = uiState.value.preferences.ambientVolume
            repository.setAmbientSoundscape(soundscape, vol)
            if (soundscape == AmbientSoundscape.OFF) {
                AmbientAudioEngine.stop()
            } else if (uiState.value.timerState.phase == TimerPhase.FOCUSING ||
                AmbientAudioEngine.currentSound.value != AmbientSoundscape.OFF
            ) {
                AmbientAudioEngine.start(soundscape, vol)
            }
        }
    }

    fun toggleAmbientPreview(soundscape: AmbientSoundscape) {
        if (soundscape == AmbientSoundscape.OFF || AmbientAudioEngine.currentSound.value == soundscape) {
            AmbientAudioEngine.stop()
        } else {
            val vol = uiState.value.preferences.ambientVolume
            AmbientAudioEngine.start(soundscape, vol)
        }
    }

    fun setAmbientVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        AmbientAudioEngine.setVolume(clamped)
        viewModelScope.launch {
            repository.setAmbientSoundscape(uiState.value.preferences.ambientSoundscape, clamped)
        }
    }

    fun setPomodoroCycleConfig(roundsTarget: Int, longBreakMinutes: Int) {
        viewModelScope.launch {
            repository.setPomodoroCycleConfig(roundsTarget, longBreakMinutes)
        }
    }

    fun setBlockYoutubeShorts(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBlockYoutubeShorts(enabled)
            postMessage(if (enabled) "YouTube Shorts Shield active." else "YouTube Shorts Shield paused.")
        }
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBlockInstagramReels(enabled)
            postMessage(if (enabled) "Instagram Reels Shield active." else "Instagram Reels Shield paused.")
        }
    }

    fun addStudyChannel(channel: String) {
        val cleaned = channel.trim().replace(",", "")
        if (cleaned.isEmpty()) return
        val existing = uiState.value.preferences.studyChannelsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (existing.any { it.equals(cleaned, ignoreCase = true) }) return
        viewModelScope.launch {
            repository.setStudyChannelsCsv((existing + cleaned).joinToString(","))
            postMessage("Added '$cleaned' to Study Mode.")
        }
    }

    fun removeStudyChannel(channel: String) {
        val updated = uiState.value.preferences.studyChannelsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(channel.trim(), ignoreCase = true) }
        viewModelScope.launch {
            repository.setStudyChannelsCsv(updated.joinToString(","))
        }
    }

    fun setLastFocusSubject(subject: String) {
        viewModelScope.launch { repository.setLastFocusSubject(subject) }
    }

    fun toggleAppBlocked(appInfo: InstalledAppInfo, blocked: Boolean) {
        viewModelScope.launch {
            val existing = uiState.value.appRules.firstOrNull { it.packageName == appInfo.packageName }
            val updated = (existing ?: AppRuleEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                category = appInfo.category.name
            )).copy(isBlocked = blocked)
            repository.upsertAppRule(updated)
            FocusGlanceWidgetProvider.requestRefresh(app)
            postMessage(if (blocked) "${appInfo.appName} blocked." else "${appInfo.appName} unblocked.")
        }
    }

    fun setTemporaryBlock(appInfo: InstalledAppInfo, durationMinutes: Int) {
        viewModelScope.launch {
            val until = if (durationMinutes > 0) System.currentTimeMillis() + durationMinutes * 60_000L else 0L
            val existing = uiState.value.appRules.firstOrNull { it.packageName == appInfo.packageName }
            val updated = (existing ?: AppRuleEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                category = appInfo.category.name
            )).copy(blockUntilEpochMs = until)
            repository.upsertAppRule(updated)
            FocusGlanceWidgetProvider.requestRefresh(app)
            postMessage(
                if (durationMinutes > 0) "${appInfo.appName} locked for ${durationMinutes}m."
                else "Temporary lock cleared."
            )
        }
    }

    fun setDailyLimit(appInfo: InstalledAppInfo, limitMinutes: Int, warningPct: Int = 80) {
        viewModelScope.launch {
            val existing = uiState.value.appRules.firstOrNull { it.packageName == appInfo.packageName }
            val updated = (existing ?: AppRuleEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                category = appInfo.category.name
            )).copy(
                dailyLimitMinutes = limitMinutes.coerceAtLeast(0),
                warningThresholdPct = warningPct.coerceIn(50, 95)
            )
            repository.upsertAppRule(updated)
            FocusGlanceWidgetProvider.requestRefresh(app)
            postMessage(
                if (limitMinutes > 0) "${appInfo.appName} limit set to ${limitMinutes}m/day."
                else "Daily limit removed for ${appInfo.appName}."
            )
        }
    }

    fun toggleAllowedInFocus(appInfo: InstalledAppInfo, allowed: Boolean) {
        viewModelScope.launch {
            val existing = uiState.value.appRules.firstOrNull { it.packageName == appInfo.packageName }
            val updated = (existing ?: AppRuleEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                category = appInfo.category.name
            )).copy(isAllowedInFocus = allowed)
            repository.upsertAppRule(updated)
        }
    }

    fun toggleProductiveApp(appInfo: InstalledAppInfo, productive: Boolean) {
        viewModelScope.launch {
            val existing = uiState.value.appRules.firstOrNull { it.packageName == appInfo.packageName }
            val updated = (existing ?: AppRuleEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                category = appInfo.category.name
            )).copy(isProductiveApp = productive)
            repository.upsertAppRule(updated)
        }
    }

    fun saveSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            repository.upsertSchedule(schedule)
            postMessage("Schedule '${schedule.title}' saved.")
        }
    }

    fun toggleSchedule(schedule: ScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.upsertSchedule(schedule.copy(isEnabled = enabled))
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            repository.deleteSchedule(id)
            postMessage("Schedule deleted.")
        }
    }

    fun startFocusSession(
        focusMinutes: Int,
        breakMinutes: Int,
        mode: FocusSessionMode,
        goalLabel: String,
        rounds: Int = uiState.value.preferences.pomodoroRoundsTarget,
        longBreakMinutes: Int = uiState.value.preferences.longBreakMinutes
    ) {
        viewModelScope.launch {
            repository.updateTimerDefaults(focusMinutes, breakMinutes)
            repository.setPomodoroCycleConfig(rounds, longBreakMinutes)
            repository.setLastFocusSubject(goalLabel)
        }
        FocusTimerService.start(
            context = app,
            focusMinutes = focusMinutes,
            breakMinutes = breakMinutes,
            mode = mode,
            goalLabel = goalLabel,
            rounds = rounds,
            longBreakMinutes = longBreakMinutes
        )
    }

    fun pauseTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_PAUSE)
    fun resumeTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_RESUME)
    fun stopTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_STOP)
    fun skipBreak() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_SKIP_BREAK)

    fun upsertWebsiteRule(domain: String, listType: WebsiteListType, enabled: Boolean) {
        viewModelScope.launch {
            repository.upsertWebsiteRule(domain, listType, enabled)
        }
    }

    fun deleteWebsiteRule(domain: String) {
        viewModelScope.launch { repository.deleteWebsiteRule(domain) }
    }

    fun startLocalVpnBlocker() {
        viewModelScope.launch { repository.setWebsiteBlockerEnabled(true) }
        LocalDnsVpnService.start(app)
        postMessage("Local DNS Website Blocker started.")
    }

    fun stopLocalVpnBlocker() {
        viewModelScope.launch { repository.setWebsiteBlockerEnabled(false) }
        LocalDnsVpnService.stop(app)
        postMessage("Local DNS Website Blocker stopped.")
    }

    fun setNotificationBatching(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationBatchingEnabled(enabled)
            postMessage(if (enabled) "Distraction notifications will snooze during Focus." else "Notification batching paused.")
        }
    }

    fun clearNotifications() {
        viewModelScope.launch {
            repository.clearNotifications()
            postMessage("Notification history cleared.")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = repository.exportBackup(uri)
            postMessage(
                result.fold(
                    onSuccess = { "Backup exported locally." },
                    onFailure = { "Export failed: ${it.localizedMessage}" }
                )
            )
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importBackup(uri)
            postMessage(
                result.fold(
                    onSuccess = { count -> "Restored $count local rule entries." },
                    onFailure = { "Import failed: ${it.localizedMessage}" }
                )
            )
        }
    }

    private data class CoreBundle(
        val prefs: UserPreferencesState,
        val perms: PermissionStatusSnapshot,
        val apps: List<InstalledAppInfo>,
        val rules: List<AppRuleEntity>,
        val schedules: List<ScheduleEntity>
    )

    private data class UsageBundle(
        val today: List<UsageSnapshotEntity>,
        val week: List<UsageSnapshotEntity>,
        val month: List<UsageSnapshotEntity>,
        val sessions: List<FocusSessionEntity>,
        val distractions: List<DistractionEventEntity>
    )

    private data class ExtrasBundle(
        val websites: List<WebsiteRuleEntity>,
        val notifs: List<NotificationRecordEntity>,
        val notifStats: List<NotificationAppStat>,
        val goal: GoalProgressEntity?,
        val achievements: List<AchievementEntity>
    )

    private data class LiveBundle(
        val timer: FocusTimerState,
        val vpnRunning: Boolean,
        val vpnBlockedCount: Int,
        val activeAmbientSound: AmbientSoundscape,
        val snackbar: String?
    )
}
