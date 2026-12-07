package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.LocalBackupManager
import com.example.data.local.FocusFlowDatabase
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionMode
import com.example.data.local.entity.FocusSessionStatus
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.WebsiteListType
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FocusFlowRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: FocusFlowDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var backupManager: LocalBackupManager
    private lateinit var repository: FocusFlowRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FocusFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(context)
        backupManager = LocalBackupManager(context, database, prefsRepo)
        repository = FocusFlowRepository(database, prefsRepo, backupManager)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches FocusFlow`() {
        assertEquals("FocusFlow", context.getString(R.string.app_name))
    }

    @Test
    fun `repository persists rules, focus sessions, and unlocks achievements`() = runTest {
        FocusFlowDatabase.seedInitialCatalog(database)

        repository.upsertAppRule(
            AppRuleEntity(
                packageName = "com.example.social",
                appName = "SocialApp",
                isBlocked = true
            )
        )
        repository.recordFocusSession(
            FocusSessionEntity(
                mode = FocusSessionMode.POMODORO.name,
                plannedMinutes = 25,
                completedMinutes = 25,
                breakMinutes = 5,
                startedAt = 1000L,
                endedAt = 2000L,
                status = FocusSessionStatus.COMPLETED.name,
                goalLabel = "Study"
            )
        )

        val rules = repository.getAllAppRulesOnce()
        assertEquals(1, rules.size)
        assertTrue(rules.first().isBlocked)

        val prefs = repository.getPreferencesSnapshot()
        assertTrue(prefs.focusPoints >= 50)
        assertEquals(1, prefs.currentStreak)

        val firstFocus = database.achievementDao().getAllAchievementsOnce().first { it.id == "first_focus" }
        assertTrue(firstFocus.isUnlocked)
    }

    @Test
    fun `backup json round trip restores schedules and website rules`() = runTest {
        repository.upsertSchedule(
            ScheduleEntity(
                title = "Work Morning",
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 12 * 60,
                daysMask = 31,
                targetPackagesCsv = "com.example.video",
                isEnabled = true
            )
        )
        repository.upsertWebsiteRule("https://www.reddit.com/r/all", WebsiteListType.BLOCK, true)

        val exported = backupManager.buildBackupJson()
        database.scheduleDao().clearAll()
        database.websiteRuleDao().clearAll()

        val restoredCount = backupManager.applyBackupJson(exported)
        assertTrue(restoredCount >= 2)
        val schedules = repository.getEnabledSchedulesOnce()
        assertEquals("Work Morning", schedules.first().title)
        val websites = repository.getEnabledWebsiteRulesOnce()
        assertTrue(websites.any { it.domain == "reddit.com" })
    }
}
