package com.example

import com.example.data.local.entity.AppCategory
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.BlockReason
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionStatus
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.preferences.UserPreferencesState
import com.example.domain.OfflineAiCoachEngine
import com.example.domain.ScheduleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FocusFlowCoreUnitTest {

    @Test
    fun `schedule evaluator enforces manual, timed, daily limit, and focus mode rules`() {
        val now = 1_700_000_000_000L
        val blockedRule = AppRuleEntity(packageName = "com.social", appName = "Social", isBlocked = true)
        val resManual = ScheduleEvaluator.evaluateAppAccess("com.social", blockedRule, emptyList(), 0, false, false, now)
        assertTrue(resManual.shouldBlock)
        assertEquals(BlockReason.MANUAL_BLOCK, resManual.reason)

        val limitRule = AppRuleEntity(packageName = "com.video", appName = "Video", dailyLimitMinutes = 30)
        val resLimitUnder = ScheduleEvaluator.evaluateAppAccess("com.video", limitRule, emptyList(), 20, false, false, now)
        assertFalse(resLimitUnder.shouldBlock)

        val resLimitOver = ScheduleEvaluator.evaluateAppAccess("com.video", limitRule, emptyList(), 30, false, false, now)
        assertTrue(resLimitOver.shouldBlock)
        assertEquals(BlockReason.LIMIT_EXCEEDED, resLimitOver.reason)

        val allowedInFocus = AppRuleEntity(packageName = "com.notes", appName = "Notes", isAllowedInFocus = true)
        val resFocusAllowed = ScheduleEvaluator.evaluateAppAccess("com.notes", allowedInFocus, emptyList(), 0, true, false, now)
        assertFalse(resFocusAllowed.shouldBlock)

        val resFocusBlocked = ScheduleEvaluator.evaluateAppAccess("com.social", null, emptyList(), 0, true, false, now)
        assertTrue(resFocusBlocked.shouldBlock)
        assertEquals(BlockReason.FOCUS_MODE, resFocusBlocked.reason)
    }

    @Test
    fun `schedule evaluator handles overnight schedules and weekdays`() {
        val mondayNight = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 15)
        }
        val overnight = ScheduleEntity(
            id = 1,
            title = "Sleep Guard",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
            daysMask = 127,
            targetPackagesCsv = "com.social,com.video",
            isEnabled = true
        )
        val res = ScheduleEvaluator.evaluateAppAccess(
            packageName = "com.social",
            rule = null,
            schedules = listOf(overnight),
            todayUsageMinutes = 0,
            isFocusActive = false,
            isProductiveModeActive = false,
            calendar = mondayNight
        )
        assertTrue(res.shouldBlock)
        assertEquals(BlockReason.SCHEDULE, res.reason)
    }

    @Test
    fun `offline ai coach produces actionable recommendations and bounded score`() {
        val prefs = UserPreferencesState(dailyScreenGoalMinutes = 120, currentStreak = 4, strictModeEnabled = false)
        val usage = listOf(
            UsageSnapshotEntity("2026-12-07", "com.social", "SocialGram", 65, 18, AppCategory.SOCIAL.name)
        )
        val sessions = listOf(
            FocusSessionEntity(1, "POMODORO", 25, 25, 5, 100L, 200L, FocusSessionStatus.COMPLETED.name)
        )
        val distractions = List(4) {
            DistractionEventEntity(it.toLong(), 100L, "2026-12-07", "com.social", "SocialGram", "BLOCKED")
        }

        val briefing = OfflineAiCoachEngine.generateBriefing(
            prefs = prefs,
            todayUsage = usage,
            weekUsage = usage,
            sessions = sessions,
            rules = emptyList(),
            distractionsToday = distractions,
            hourOfDay = 21
        )
        assertTrue(briefing.scoreOutOf100 in 25..100)
        assertEquals("SocialGram", briefing.topDistractorName)
        assertTrue(briefing.recommendations.any { it.title.contains("Cap SocialGram") })
        assertTrue(briefing.recommendations.any { it.title.contains("Strict Mode") })
    }
}
