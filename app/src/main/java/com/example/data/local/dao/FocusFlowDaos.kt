package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalProgressEntity
import com.example.data.local.entity.NotificationRecordEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.local.entity.WebsiteRuleEntity
import kotlinx.coroutines.flow.Flow

data class NotificationAppStat(
    val packageName: String,
    val appName: String,
    val category: String,
    val totalCount: Int,
    val suppressedCount: Int
)

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllRulesOnce(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<AppRuleEntity>)

    @Query("DELETE FROM app_rules")
    suspend fun clearAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startMinuteOfDay ASC")
    fun observeSchedules(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE isEnabled = 1")
    suspend fun getEnabledSchedulesOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules")
    suspend fun getAllSchedulesOnce(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: ScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedules(schedules: List<ScheduleEntity>)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedules")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllSessionsOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface UsageSnapshotDao {
    @Query("SELECT * FROM usage_snapshots WHERE dateKey = :dateKey ORDER BY totalMinutes DESC")
    fun observeUsageForDate(dateKey: String): Flow<List<UsageSnapshotEntity>>

    @Query("SELECT * FROM usage_snapshots WHERE dateKey >= :startDateKey ORDER BY dateKey ASC, totalMinutes DESC")
    fun observeUsageSince(startDateKey: String): Flow<List<UsageSnapshotEntity>>

    @Query("SELECT * FROM usage_snapshots WHERE dateKey = :dateKey")
    suspend fun getUsageForDateOnce(dateKey: String): List<UsageSnapshotEntity>

    @Query("SELECT * FROM usage_snapshots WHERE dateKey >= :startDateKey")
    suspend fun getUsageSinceOnce(startDateKey: String): List<UsageSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshots(snapshots: List<UsageSnapshotEntity>)
}

@Dao
interface DistractionEventDao {
    @Query("SELECT * FROM distraction_events WHERE dateKey = :dateKey ORDER BY timestamp DESC")
    fun observeEventsForDate(dateKey: String): Flow<List<DistractionEventEntity>>

    @Query("SELECT * FROM distraction_events ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentEvents(): Flow<List<DistractionEventEntity>>

    @Query("SELECT COUNT(*) FROM distraction_events WHERE dateKey = :dateKey")
    fun observeCountForDate(dateKey: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: DistractionEventEntity)
}

@Dao
interface WebsiteRuleDao {
    @Query("SELECT * FROM website_rules ORDER BY addedAt DESC")
    fun observeAllWebsiteRules(): Flow<List<WebsiteRuleEntity>>

    @Query("SELECT * FROM website_rules WHERE isEnabled = 1")
    suspend fun getEnabledWebsiteRulesOnce(): List<WebsiteRuleEntity>

    @Query("SELECT * FROM website_rules")
    suspend fun getAllWebsiteRulesOnce(): List<WebsiteRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: WebsiteRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<WebsiteRuleEntity>)

    @Query("DELETE FROM website_rules WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("DELETE FROM website_rules")
    suspend fun clearAll()
}

@Dao
interface NotificationRecordDao {
    @Query("SELECT * FROM notification_records ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentNotifications(): Flow<List<NotificationRecordEntity>>

    @Query(
        "SELECT packageName, appName, category, COUNT(*) AS totalCount, " +
            "SUM(CASE WHEN wasSuppressed = 1 THEN 1 ELSE 0 END) AS suppressedCount " +
            "FROM notification_records WHERE dateKey = :dateKey " +
            "GROUP BY packageName, appName, category ORDER BY totalCount DESC"
    )
    fun observeAppStatsForDate(dateKey: String): Flow<List<NotificationAppStat>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: NotificationRecordEntity)

    @Query("DELETE FROM notification_records")
    suspend fun clearAll()
}

@Dao
interface GoalProgressDao {
    @Query("SELECT * FROM goal_progress WHERE dateKey = :dateKey LIMIT 1")
    fun observeGoalForDate(dateKey: String): Flow<GoalProgressEntity?>

    @Query("SELECT * FROM goal_progress ORDER BY dateKey DESC LIMIT 30")
    fun observeRecentGoals(): Flow<List<GoalProgressEntity>>

    @Query("SELECT * FROM goal_progress WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getGoalForDateOnce(dateKey: String): GoalProgressEntity?

    @Query("SELECT * FROM goal_progress")
    suspend fun getAllGoalsOnce(): List<GoalProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<GoalProgressEntity>)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, target ASC")
    fun observeAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievementsOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(achievements: List<AchievementEntity>)

    @Update
    suspend fun updateAchievement(achievement: AchievementEntity)
}
