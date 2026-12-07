package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AmbientSoundscape
import com.example.domain.FrictionMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.focusFlowDataStore: DataStore<Preferences> by preferencesDataStore(name = "focusflow_prefs")

data class UserPreferencesState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val onboardingCompleted: Boolean = false,
    val dailyScreenGoalMinutes: Int = 180,
    val dailyFocusGoalMinutes: Int = 60,
    val dailyStudyGoalMinutes: Int = 90,
    val defaultFocusMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5,
    val strictModeEnabled: Boolean = false,
    val strictModeCooldownSeconds: Int = 20,
    val strictModePinHash: String = "",
    val productiveModeEnabled: Boolean = false,
    val websiteBlockerEnabled: Boolean = false,
    val notificationBatchingEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val focusPoints: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDateKey: String = "",
    val ambientSoundscape: AmbientSoundscape = AmbientSoundscape.OFF,
    val ambientVolume: Float = 0.45f,
    val frictionMode: FrictionMode = FrictionMode.BREATHE,
    val pomodoroRoundsTarget: Int = 4,
    val longBreakMinutes: Int = 15,
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val studyChannelsCsv: String = "3Blue1Brown,Khan Academy,MIT OpenCourseWare,Fireship",
    val lastFocusSubject: String = "Deep Focus"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DAILY_SCREEN_GOAL = intPreferencesKey("daily_screen_goal_minutes")
        val DAILY_FOCUS_GOAL = intPreferencesKey("daily_focus_goal_minutes")
        val DAILY_STUDY_GOAL = intPreferencesKey("daily_study_goal_minutes")
        val DEFAULT_FOCUS_MINUTES = intPreferencesKey("default_focus_minutes")
        val DEFAULT_BREAK_MINUTES = intPreferencesKey("default_break_minutes")
        val STRICT_MODE_ENABLED = booleanPreferencesKey("strict_mode_enabled")
        val STRICT_MODE_COOLDOWN = intPreferencesKey("strict_mode_cooldown_seconds")
        val STRICT_MODE_PIN_HASH = stringPreferencesKey("strict_mode_pin_hash")
        val PRODUCTIVE_MODE = booleanPreferencesKey("productive_mode_enabled")
        val WEBSITE_BLOCKER = booleanPreferencesKey("website_blocker_enabled")
        val NOTIFICATION_BATCHING = booleanPreferencesKey("notification_batching_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val FOCUS_POINTS = intPreferencesKey("focus_points")
        val CURRENT_STREAK = intPreferencesKey("current_streak")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val LAST_ACTIVE_DATE = stringPreferencesKey("last_active_date_key")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_soundscape")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val FRICTION_MODE = stringPreferencesKey("friction_mode")
        val POMODORO_ROUNDS = intPreferencesKey("pomodoro_rounds_target")
        val LONG_BREAK_MIN = intPreferencesKey("long_break_minutes")
        val BLOCK_YOUTUBE_SHORTS = booleanPreferencesKey("block_youtube_shorts")
        val BLOCK_INSTAGRAM_REELS = booleanPreferencesKey("block_instagram_reels")
        val STUDY_CHANNELS_CSV = stringPreferencesKey("study_channels_csv")
        val LAST_FOCUS_SUBJECT = stringPreferencesKey("last_focus_subject")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.focusFlowDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.DARK)
        val soundName = prefs[Keys.AMBIENT_SOUND] ?: AmbientSoundscape.OFF.name
        val sound = runCatching { AmbientSoundscape.valueOf(soundName) }.getOrDefault(AmbientSoundscape.OFF)
        val frictionName = prefs[Keys.FRICTION_MODE] ?: FrictionMode.BREATHE.name
        val friction = runCatching { FrictionMode.valueOf(frictionName) }.getOrDefault(FrictionMode.BREATHE)
        UserPreferencesState(
            themeMode = theme,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            dailyScreenGoalMinutes = prefs[Keys.DAILY_SCREEN_GOAL] ?: 180,
            dailyFocusGoalMinutes = prefs[Keys.DAILY_FOCUS_GOAL] ?: 60,
            dailyStudyGoalMinutes = prefs[Keys.DAILY_STUDY_GOAL] ?: 90,
            defaultFocusMinutes = prefs[Keys.DEFAULT_FOCUS_MINUTES] ?: 25,
            defaultBreakMinutes = prefs[Keys.DEFAULT_BREAK_MINUTES] ?: 5,
            strictModeEnabled = prefs[Keys.STRICT_MODE_ENABLED] ?: false,
            strictModeCooldownSeconds = prefs[Keys.STRICT_MODE_COOLDOWN] ?: 20,
            strictModePinHash = prefs[Keys.STRICT_MODE_PIN_HASH] ?: "",
            productiveModeEnabled = prefs[Keys.PRODUCTIVE_MODE] ?: false,
            websiteBlockerEnabled = prefs[Keys.WEBSITE_BLOCKER] ?: false,
            notificationBatchingEnabled = prefs[Keys.NOTIFICATION_BATCHING] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            focusPoints = prefs[Keys.FOCUS_POINTS] ?: 0,
            currentStreak = prefs[Keys.CURRENT_STREAK] ?: 0,
            longestStreak = prefs[Keys.LONGEST_STREAK] ?: 0,
            lastActiveDateKey = prefs[Keys.LAST_ACTIVE_DATE] ?: "",
            ambientSoundscape = sound,
            ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.45f,
            frictionMode = friction,
            pomodoroRoundsTarget = prefs[Keys.POMODORO_ROUNDS] ?: 4,
            longBreakMinutes = prefs[Keys.LONG_BREAK_MIN] ?: 15,
            blockYoutubeShorts = prefs[Keys.BLOCK_YOUTUBE_SHORTS] ?: true,
            blockInstagramReels = prefs[Keys.BLOCK_INSTAGRAM_REELS] ?: true,
            studyChannelsCsv = prefs[Keys.STUDY_CHANNELS_CSV] ?: "3Blue1Brown,Khan Academy,MIT OpenCourseWare,Fireship",
            lastFocusSubject = prefs[Keys.LAST_FOCUS_SUBJECT] ?: "Deep Focus"
        )
    }

    suspend fun getSnapshot(): UserPreferencesState = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.focusFlowDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun completeOnboarding(screenGoalMinutes: Int, focusGoalMinutes: Int) {
        context.focusFlowDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.DAILY_SCREEN_GOAL] = screenGoalMinutes.coerceIn(30, 720)
            it[Keys.DAILY_FOCUS_GOAL] = focusGoalMinutes.coerceIn(15, 480)
        }
    }

    suspend fun updateGoals(screenGoalMin: Int, focusGoalMin: Int, studyGoalMin: Int) {
        context.focusFlowDataStore.edit {
            it[Keys.DAILY_SCREEN_GOAL] = screenGoalMin.coerceIn(30, 720)
            it[Keys.DAILY_FOCUS_GOAL] = focusGoalMin.coerceIn(15, 480)
            it[Keys.DAILY_STUDY_GOAL] = studyGoalMin.coerceIn(15, 480)
        }
    }

    suspend fun updateTimerDefaults(focusMin: Int, breakMin: Int) {
        context.focusFlowDataStore.edit {
            it[Keys.DEFAULT_FOCUS_MINUTES] = focusMin.coerceIn(5, 180)
            it[Keys.DEFAULT_BREAK_MINUTES] = breakMin.coerceIn(1, 60)
        }
    }

    suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null, pinPlaintext: String? = null) {
        context.focusFlowDataStore.edit { prefs ->
            prefs[Keys.STRICT_MODE_ENABLED] = enabled
            if (cooldownSeconds != null) {
                prefs[Keys.STRICT_MODE_COOLDOWN] = cooldownSeconds.coerceIn(5, 120)
            }
            if (pinPlaintext != null) {
                prefs[Keys.STRICT_MODE_PIN_HASH] = if (pinPlaintext.isBlank()) "" else hashPin(pinPlaintext)
            }
        }
    }

    suspend fun verifyStrictPin(pinPlaintext: String): Boolean {
        val stored = getSnapshot().strictModePinHash
        if (stored.isEmpty()) return true
        return stored == hashPin(pinPlaintext)
    }

    suspend fun setProductiveMode(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.PRODUCTIVE_MODE] = enabled }
    }

    suspend fun setWebsiteBlockerEnabled(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.WEBSITE_BLOCKER] = enabled }
    }

    suspend fun setNotificationBatchingEnabled(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.NOTIFICATION_BATCHING] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAmbientSoundscape(soundscape: AmbientSoundscape, volume: Float? = null) {
        context.focusFlowDataStore.edit { prefs ->
            prefs[Keys.AMBIENT_SOUND] = soundscape.name
            if (volume != null) prefs[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setFrictionMode(mode: FrictionMode) {
        context.focusFlowDataStore.edit { it[Keys.FRICTION_MODE] = mode.name }
    }

    suspend fun setPomodoroCycleConfig(roundsTarget: Int, longBreakMinutes: Int) {
        context.focusFlowDataStore.edit {
            it[Keys.POMODORO_ROUNDS] = roundsTarget.coerceIn(1, 8)
            it[Keys.LONG_BREAK_MIN] = longBreakMinutes.coerceIn(5, 45)
        }
    }

    suspend fun setBlockYoutubeShorts(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.BLOCK_YOUTUBE_SHORTS] = enabled }
    }

    suspend fun setBlockInstagramReels(enabled: Boolean) {
        context.focusFlowDataStore.edit { it[Keys.BLOCK_INSTAGRAM_REELS] = enabled }
    }

    suspend fun setStudyChannelsCsv(csv: String) {
        context.focusFlowDataStore.edit { it[Keys.STUDY_CHANNELS_CSV] = csv }
    }

    suspend fun setLastFocusSubject(subject: String) {
        context.focusFlowDataStore.edit { it[Keys.LAST_FOCUS_SUBJECT] = subject.ifBlank { "Deep Focus" } }
    }

    suspend fun recordFocusCompletion(earnedPoints: Int, todayKey: String, yesterdayKey: String) {
        context.focusFlowDataStore.edit { prefs ->
            val currentPts = prefs[Keys.FOCUS_POINTS] ?: 0
            prefs[Keys.FOCUS_POINTS] = currentPts + earnedPoints

            val lastDate = prefs[Keys.LAST_ACTIVE_DATE] ?: ""
            val currentStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val newStreak = when (lastDate) {
                todayKey -> currentStreak.coerceAtLeast(1)
                yesterdayKey -> currentStreak + 1
                else -> 1
            }
            val longest = prefs[Keys.LONGEST_STREAK] ?: 0
            prefs[Keys.CURRENT_STREAK] = newStreak
            prefs[Keys.LONGEST_STREAK] = maxOf(longest, newStreak)
            prefs[Keys.LAST_ACTIVE_DATE] = todayKey
        }
    }

    suspend fun restoreFromBackup(state: UserPreferencesState) {
        context.focusFlowDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = state.themeMode.name
            prefs[Keys.DAILY_SCREEN_GOAL] = state.dailyScreenGoalMinutes
            prefs[Keys.DAILY_FOCUS_GOAL] = state.dailyFocusGoalMinutes
            prefs[Keys.DAILY_STUDY_GOAL] = state.dailyStudyGoalMinutes
            prefs[Keys.DEFAULT_FOCUS_MINUTES] = state.defaultFocusMinutes
            prefs[Keys.DEFAULT_BREAK_MINUTES] = state.defaultBreakMinutes
            prefs[Keys.STRICT_MODE_ENABLED] = state.strictModeEnabled
            prefs[Keys.STRICT_MODE_COOLDOWN] = state.strictModeCooldownSeconds
            prefs[Keys.PRODUCTIVE_MODE] = state.productiveModeEnabled
            prefs[Keys.WEBSITE_BLOCKER] = state.websiteBlockerEnabled
            prefs[Keys.NOTIFICATION_BATCHING] = state.notificationBatchingEnabled
            prefs[Keys.HAPTICS_ENABLED] = state.hapticsEnabled
            prefs[Keys.FOCUS_POINTS] = state.focusPoints
            prefs[Keys.CURRENT_STREAK] = state.currentStreak
            prefs[Keys.LONGEST_STREAK] = state.longestStreak
            prefs[Keys.LAST_ACTIVE_DATE] = state.lastActiveDateKey
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(pin.trim().toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
