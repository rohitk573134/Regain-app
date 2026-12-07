package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppCategory(val label: String) {
    SOCIAL("Social"),
    VIDEO("Video & Media"),
    GAMES("Games"),
    PRODUCTIVITY("Productivity"),
    UTILITY("Utilities"),
    OTHER("Other")
}

enum class FocusSessionMode(val label: String) {
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch"),
    DEEP_STUDY("Deep Study"),
    CUSTOM("Custom")
}

enum class FocusSessionStatus {
    COMPLETED,
    CANCELLED
}

enum class BlockReason(val label: String) {
    MANUAL_BLOCK("Blocked App"),
    TEMP_BLOCK("Timed Lock"),
    LIMIT_EXCEEDED("Daily Limit Reached"),
    SCHEDULE("Scheduled Block"),
    FOCUS_MODE("Focus Session Active"),
    SHORT_FORM_FEED("Short-Form Feed Shield")
}

enum class WebsiteListType {
    BLOCK,
    ALLOW
}

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: String = AppCategory.OTHER.name,
    val isBlocked: Boolean = false,
    val blockUntilEpochMs: Long = 0L,
    val dailyLimitMinutes: Int = 0,
    val warningThresholdPct: Int = 80,
    val isAllowedInFocus: Boolean = false,
    val isProductiveApp: Boolean = false
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int, // Bitmask: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64
    val targetPackagesCsv: String,
    val isEnabled: Boolean = true,
    val isStrict: Boolean = false
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val breakMinutes: Int,
    val startedAt: Long,
    val endedAt: Long,
    val status: String,
    val distractionAttempts: Int = 0,
    val goalLabel: String = "Deep Focus"
)

@Entity(
    tableName = "usage_snapshots",
    primaryKeys = ["dateKey", "packageName"]
)
data class UsageSnapshotEntity(
    val dateKey: String, // yyyy-MM-dd
    val packageName: String,
    val appName: String,
    val totalMinutes: Int,
    val launchCount: Int,
    val category: String = AppCategory.OTHER.name
)

@Entity(tableName = "distraction_events")
data class DistractionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val reason: String
)

@Entity(tableName = "website_rules")
data class WebsiteRuleEntity(
    @PrimaryKey val domain: String,
    val listType: String = WebsiteListType.BLOCK.name,
    val isEnabled: Boolean = true,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_records")
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val category: String,
    val timestamp: Long,
    val dateKey: String,
    val wasSuppressed: Boolean = false
)

@Entity(tableName = "goal_progress")
data class GoalProgressEntity(
    @PrimaryKey val dateKey: String,
    val dailyScreenGoalMinutes: Int,
    val focusGoalMinutes: Int,
    val focusCompletedMinutes: Int,
    val studyGoalMinutes: Int,
    val studyCompletedMinutes: Int,
    val streakCount: Int,
    val focusPoints: Int
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long = 0L,
    val progress: Int = 0,
    val target: Int = 1
)
