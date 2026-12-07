package com.example.data.repository

import android.net.Uri
import com.example.data.backup.LocalBackupManager
import com.example.data.local.FocusFlowDatabase
import com.example.data.local.dao.NotificationAppStat
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionStatus
import com.example.data.local.entity.GoalProgressEntity
import com.example.data.local.entity.NotificationRecordEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.local.entity.WebsiteListType
import com.example.data.local.entity.WebsiteRuleEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserPreferencesState
import com.example.domain.AmbientSoundscape
import com.example.domain.FrictionMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FocusFlowRepository(
    private val database: FocusFlowDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val backupManager: LocalBackupManager
) {
    val preferences: Flow<UserPreferencesState> = prefsRepo.preferencesFlow
    val appRules: Flow<List<AppRuleEntity>> = database.appRuleDao().observeAllRules()
    val schedules: Flow<List<ScheduleEntity>> = database.scheduleDao().observeSchedules()
    val focusSessions: Flow<List<FocusSessionEntity>> = database.focusSessionDao().observeAllSessions()
    val websiteRules: Flow<List<WebsiteRuleEntity>> = database.websiteRuleDao().observeAllWebsiteRules()
    val recentNotifications: Flow<List<NotificationRecordEntity>> = database.notificationRecordDao().observeRecentNotifications()
    val achievements: Flow<List<AchievementEntity>> = database.achievementDao().observeAllAchievements()
    val recentDistractions: Flow<List<DistractionEventEntity>> = database.distractionEventDao().observeRecentEvents()
    val recentGoals: Flow<List<GoalProgressEntity>> = database.goalProgressDao().observeRecentGoals()

    fun observeUsageForDate(dateKey: String): Flow<List<UsageSnapshotEntity>> =
        database.usageSnapshotDao().observeUsageForDate(dateKey)

    fun observeUsageSince(startDateKey: String): Flow<List<UsageSnapshotEntity>> =
        database.usageSnapshotDao().observeUsageSince(startDateKey)

    fun observeDistractionsForDate(dateKey: String): Flow<List<DistractionEventEntity>> =
        database.distractionEventDao().observeEventsForDate(dateKey)

    fun observeNotificationStatsForDate(dateKey: String): Flow<List<NotificationAppStat>> =
        database.notificationRecordDao().observeAppStatsForDate(dateKey)

    fun observeGoalForDate(dateKey: String): Flow<GoalProgressEntity?> =
        database.goalProgressDao().observeGoalForDate(dateKey)

    suspend fun getPreferencesSnapshot(): UserPreferencesState = prefsRepo.getSnapshot()

    suspend fun setThemeMode(mode: ThemeMode) = prefsRepo.setThemeMode(mode)

    suspend fun completeOnboarding(screenGoalMinutes: Int, focusGoalMinutes: Int) {
        prefsRepo.completeOnboarding(screenGoalMinutes, focusGoalMinutes)
        ensureTodayGoalRow()
    }

    suspend fun updateGoals(screenGoalMin: Int, focusGoalMin: Int, studyGoalMin: Int) {
        prefsRepo.updateGoals(screenGoalMin, focusGoalMin, studyGoalMin)
        val todayKey = todayDateKey()
        val existing = database.goalProgressDao().getGoalForDateOnce(todayKey)
        val prefs = prefsRepo.getSnapshot()
        database.goalProgressDao().upsertGoal(
            (existing ?: GoalProgressEntity(
                dateKey = todayKey,
                dailyScreenGoalMinutes = screenGoalMin,
                focusGoalMinutes = focusGoalMin,
                focusCompletedMinutes = 0,
                studyGoalMinutes = studyGoalMin,
                studyCompletedMinutes = 0,
                streakCount = prefs.currentStreak,
                focusPoints = prefs.focusPoints
            )).copy(
                dailyScreenGoalMinutes = screenGoalMin,
                focusGoalMinutes = focusGoalMin,
                studyGoalMinutes = studyGoalMin
            )
        )
    }

    suspend fun updateTimerDefaults(focusMin: Int, breakMin: Int) =
        prefsRepo.updateTimerDefaults(focusMin, breakMin)

    suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null, pinPlaintext: String? = null) =
        prefsRepo.setStrictMode(enabled, cooldownSeconds, pinPlaintext)

    suspend fun verifyStrictPin(pinPlaintext: String): Boolean = prefsRepo.verifyStrictPin(pinPlaintext)
    suspend fun setProductiveMode(enabled: Boolean) = prefsRepo.setProductiveMode(enabled)
    suspend fun setWebsiteBlockerEnabled(enabled: Boolean) = prefsRepo.setWebsiteBlockerEnabled(enabled)
    suspend fun setNotificationBatchingEnabled(enabled: Boolean) = prefsRepo.setNotificationBatchingEnabled(enabled)
    suspend fun setHapticsEnabled(enabled: Boolean) = prefsRepo.setHapticsEnabled(enabled)

    suspend fun setAmbientSoundscape(soundscape: AmbientSoundscape, volume: Float? = null) =
        prefsRepo.setAmbientSoundscape(soundscape, volume)

    suspend fun setFrictionMode(mode: FrictionMode) = prefsRepo.setFrictionMode(mode)

    suspend fun setPomodoroCycleConfig(roundsTarget: Int, longBreakMinutes: Int) =
        prefsRepo.setPomodoroCycleConfig(roundsTarget, longBreakMinutes)

    suspend fun setBlockYoutubeShorts(enabled: Boolean) = prefsRepo.setBlockYoutubeShorts(enabled)

    suspend fun setBlockInstagramReels(enabled: Boolean) = prefsRepo.setBlockInstagramReels(enabled)

    suspend fun setStudyChannelsCsv(csv: String) = prefsRepo.setStudyChannelsCsv(csv)

    suspend fun setLastFocusSubject(subject: String) = prefsRepo.setLastFocusSubject(subject)

    suspend fun upsertAppRule(rule: AppRuleEntity) {
        database.appRuleDao().upsertRule(rule)
        recalculateAchievements()
    }

    suspend fun upsertAppRules(rules: List<AppRuleEntity>) {
        database.appRuleDao().upsertRules(rules)
        recalculateAchievements()
    }

    suspend fun getAllAppRulesOnce(): List<AppRuleEntity> = database.appRuleDao().getAllRulesOnce()

    suspend fun upsertSchedule(schedule: ScheduleEntity): Long =
        database.scheduleDao().upsertSchedule(schedule)

    suspend fun deleteSchedule(id: Long) = database.scheduleDao().deleteById(id)

    suspend fun getEnabledSchedulesOnce(): List<ScheduleEntity> =
        database.scheduleDao().getEnabledSchedulesOnce()

    suspend fun saveUsageSnapshots(snapshots: List<UsageSnapshotEntity>) {
        if (snapshots.isNotEmpty()) {
            database.usageSnapshotDao().upsertSnapshots(snapshots)
        }
    }

    suspend fun getUsageForDateOnce(dateKey: String): List<UsageSnapshotEntity> =
        database.usageSnapshotDao().getUsageForDateOnce(dateKey)

    suspend fun getUsageSinceOnce(startDateKey: String): List<UsageSnapshotEntity> =
        database.usageSnapshotDao().getUsageSinceOnce(startDateKey)

    suspend fun recordDistraction(packageName: String, appName: String, reason: String) {
        database.distractionEventDao().insertEvent(
            DistractionEventEntity(
                timestamp = System.currentTimeMillis(),
                dateKey = todayDateKey(),
                packageName = packageName,
                appName = appName,
                reason = reason
            )
        )
        recalculateAchievements()
    }

    suspend fun recordFocusSession(session: FocusSessionEntity) {
        database.focusSessionDao().insertSession(session)
        if (session.status == FocusSessionStatus.COMPLETED.name && session.completedMinutes > 0) {
            val pointsEarned = (session.completedMinutes * 2).coerceAtLeast(10)
            prefsRepo.recordFocusCompletion(
                earnedPoints = pointsEarned,
                todayKey = todayDateKey(),
                yesterdayKey = dateKeyOffset(-1)
            )
            val todayKey = todayDateKey()
            val prefs = prefsRepo.getSnapshot()
            val existing = database.goalProgressDao().getGoalForDateOnce(todayKey)
                ?: GoalProgressEntity(
                    dateKey = todayKey,
                    dailyScreenGoalMinutes = prefs.dailyScreenGoalMinutes,
                    focusGoalMinutes = prefs.dailyFocusGoalMinutes,
                    focusCompletedMinutes = 0,
                    studyGoalMinutes = prefs.dailyStudyGoalMinutes,
                    studyCompletedMinutes = 0,
                    streakCount = prefs.currentStreak,
                    focusPoints = prefs.focusPoints
                )
            val isStudy = session.mode == "DEEP_STUDY" || session.goalLabel.contains("study", ignoreCase = true)
            database.goalProgressDao().upsertGoal(
                existing.copy(
                    focusCompletedMinutes = existing.focusCompletedMinutes + session.completedMinutes,
                    studyCompletedMinutes = existing.studyCompletedMinutes + if (isStudy) session.completedMinutes else 0,
                    streakCount = prefs.currentStreak,
                    focusPoints = prefs.focusPoints
                )
            )
        }
        recalculateAchievements()
    }

    suspend fun upsertWebsiteRule(domain: String, listType: WebsiteListType, isEnabled: Boolean) {
        val cleaned = normalizeDomain(domain)
        if (cleaned.isNotEmpty()) {
            database.websiteRuleDao().upsertRule(
                WebsiteRuleEntity(
                    domain = cleaned,
                    listType = listType.name,
                    isEnabled = isEnabled
                )
            )
        }
    }

    suspend fun deleteWebsiteRule(domain: String) = database.websiteRuleDao().deleteByDomain(domain)

    suspend fun getEnabledWebsiteRulesOnce(): List<WebsiteRuleEntity> =
        database.websiteRuleDao().getEnabledWebsiteRulesOnce()

    suspend fun recordNotification(
        packageName: String,
        appName: String,
        title: String,
        category: String,
        wasSuppressed: Boolean
    ) {
        database.notificationRecordDao().insertRecord(
            NotificationRecordEntity(
                packageName = packageName,
                appName = appName,
                title = title,
                category = category,
                timestamp = System.currentTimeMillis(),
                dateKey = todayDateKey(),
                wasSuppressed = wasSuppressed
            )
        )
    }

    suspend fun clearNotifications() = database.notificationRecordDao().clearAll()

    suspend fun ensureTodayGoalRow() {
        val todayKey = todayDateKey()
        if (database.goalProgressDao().getGoalForDateOnce(todayKey) == null) {
            val prefs = prefsRepo.getSnapshot()
            database.goalProgressDao().upsertGoal(
                GoalProgressEntity(
                    dateKey = todayKey,
                    dailyScreenGoalMinutes = prefs.dailyScreenGoalMinutes,
                    focusGoalMinutes = prefs.dailyFocusGoalMinutes,
                    focusCompletedMinutes = 0,
                    studyGoalMinutes = prefs.dailyStudyGoalMinutes,
                    studyCompletedMinutes = 0,
                    streakCount = prefs.currentStreak,
                    focusPoints = prefs.focusPoints
                )
            )
        }
    }

    suspend fun recalculateAchievements() {
        FocusFlowDatabase.seedInitialCatalog(database)
        val achievements = database.achievementDao().getAllAchievementsOnce()
        val sessions = database.focusSessionDao().getAllSessionsOnce()
            .filter { it.status == FocusSessionStatus.COMPLETED.name }
        val completedCount = sessions.size
        val totalFocusMin = sessions.sumOf { it.completedMinutes }
        val prefs = prefsRepo.getSnapshot()
        val configuredRules = database.appRuleDao().getAllRulesOnce()
            .count { it.isBlocked || it.dailyLimitMinutes > 0 || it.blockUntilEpochMs > System.currentTimeMillis() }
        val distractionsCount = database.distractionEventDao().getAllCountCompat()

        val updated = achievements.map { item ->
            val newProgress = when (item.id) {
                "first_focus" -> completedCount.coerceAtMost(item.target)
                "focus_5" -> completedCount.coerceAtMost(item.target)
                "focus_120m" -> totalFocusMin.coerceAtMost(item.target)
                "streak_3" -> prefs.currentStreak.coerceAtMost(item.target)
                "streak_7" -> prefs.currentStreak.coerceAtMost(item.target)
                "boundary_setter" -> configuredRules.coerceAtMost(item.target)
                "distraction_shield" -> distractionsCount.coerceAtMost(item.target)
                else -> item.progress
            }
            val nowUnlocked = item.isUnlocked || newProgress >= item.target
            item.copy(
                progress = newProgress,
                isUnlocked = nowUnlocked,
                unlockedAt = if (nowUnlocked && item.unlockedAt == 0L) System.currentTimeMillis() else item.unlockedAt
            )
        }
        database.achievementDao().upsertAll(updated)
    }

    private suspend fun com.example.data.local.dao.DistractionEventDao.getAllCountCompat(): Int {
        // Count across recent goals/days via query or sum
        return database.query("SELECT COUNT(*) FROM distraction_events", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    suspend fun exportBackup(uri: Uri): Result<Int> = backupManager.exportToUri(uri)
    suspend fun importBackup(uri: Uri): Result<Int> = backupManager.importFromUri(uri)

    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        fun todayDateKey(): String = dateFormat.format(Date())

        fun dateKeyOffset(daysOffset: Int): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, daysOffset)
            return dateFormat.format(cal.time)
        }

        fun normalizeDomain(raw: String): String {
            return raw.trim()
                .lowercase(Locale.US)
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .substringBefore(":")
                .trim()
        }
    }
}
