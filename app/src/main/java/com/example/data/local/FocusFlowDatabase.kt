package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AchievementDao
import com.example.data.local.dao.AppRuleDao
import com.example.data.local.dao.DistractionEventDao
import com.example.data.local.dao.FocusSessionDao
import com.example.data.local.dao.GoalProgressDao
import com.example.data.local.dao.NotificationRecordDao
import com.example.data.local.dao.ScheduleDao
import com.example.data.local.dao.UsageSnapshotDao
import com.example.data.local.dao.WebsiteRuleDao
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalProgressEntity
import com.example.data.local.entity.NotificationRecordEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.local.entity.WebsiteListType
import com.example.data.local.entity.WebsiteRuleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AppRuleEntity::class,
        ScheduleEntity::class,
        FocusSessionEntity::class,
        UsageSnapshotEntity::class,
        DistractionEventEntity::class,
        WebsiteRuleEntity::class,
        NotificationRecordEntity::class,
        GoalProgressEntity::class,
        AchievementEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FocusFlowDatabase : RoomDatabase() {
    abstract fun appRuleDao(): AppRuleDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun usageSnapshotDao(): UsageSnapshotDao
    abstract fun distractionEventDao(): DistractionEventDao
    abstract fun websiteRuleDao(): WebsiteRuleDao
    abstract fun notificationRecordDao(): NotificationRecordDao
    abstract fun goalProgressDao(): GoalProgressDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        @Volatile
        private var INSTANCE: FocusFlowDatabase? = null

        fun getInstance(context: Context): FocusFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): FocusFlowDatabase {
            return Room.databaseBuilder(
                appContext,
                FocusFlowDatabase::class.java,
                "focusflow_offline.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialCatalog(getInstance(appContext))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialCatalog(database: FocusFlowDatabase) {
            val achievementDao = database.achievementDao()
            if (achievementDao.getAllAchievementsOnce().isEmpty()) {
                achievementDao.upsertAll(defaultAchievements())
            }
            val websiteDao = database.websiteRuleDao()
            if (websiteDao.getAllWebsiteRulesOnce().isEmpty()) {
                websiteDao.upsertRules(defaultWebsiteSuggestions())
            }
        }

        fun defaultAchievements(): List<AchievementEntity> = listOf(
            AchievementEntity(
                id = "first_focus",
                title = "First Deep Breath",
                description = "Complete your very first focus or Pomodoro session.",
                iconKey = "sprout",
                target = 1
            ),
            AchievementEntity(
                id = "focus_5",
                title = "Steady Rhythm",
                description = "Finish 5 focus sessions without cancelling early.",
                iconKey = "timer",
                target = 5
            ),
            AchievementEntity(
                id = "focus_120m",
                title = "Two-Hour Flow",
                description = "Accumulate 120 total minutes of deep focus.",
                iconKey = "bolt",
                target = 120
            ),
            AchievementEntity(
                id = "streak_3",
                title = "3-Day Momentum",
                description = "Meet your focus goal 3 days in a row.",
                iconKey = "flame",
                target = 3
            ),
            AchievementEntity(
                id = "streak_7",
                title = "Forest Guardian",
                description = "Maintain a 7-day offline focus streak.",
                iconKey = "tree",
                target = 7
            ),
            AchievementEntity(
                id = "boundary_setter",
                title = "Intentional Boundaries",
                description = "Configure 3 or more app blocks or daily limits.",
                iconKey = "shield",
                target = 3
            ),
            AchievementEntity(
                id = "distraction_shield",
                title = "Impulse Resisted",
                description = "Stay steady through 10 blocked app redirects.",
                iconKey = "lock",
                target = 10
            )
        )

        fun defaultWebsiteSuggestions(): List<WebsiteRuleEntity> = listOf(
            WebsiteRuleEntity(domain = "youtube.com", listType = WebsiteListType.BLOCK.name, isEnabled = false),
            WebsiteRuleEntity(domain = "instagram.com", listType = WebsiteListType.BLOCK.name, isEnabled = false),
            WebsiteRuleEntity(domain = "reddit.com", listType = WebsiteListType.BLOCK.name, isEnabled = false),
            WebsiteRuleEntity(domain = "tiktok.com", listType = WebsiteListType.BLOCK.name, isEnabled = false),
            WebsiteRuleEntity(domain = "x.com", listType = WebsiteListType.BLOCK.name, isEnabled = false)
        )
    }
}
