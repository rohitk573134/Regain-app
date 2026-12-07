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
import com.example.domain.AmbientAudioEngine
import com.example.domain.AmbientSoundscape
import com.example.domain.FrictionChallengeHelper
import com.example.domain.HourlyUsageBucket
import com.example.domain.OfflineAiCoachEngine
import com.example.domain.ScheduleEvaluator
import com.example.domain.ShortFormFeedDetector
import com.example.domain.ShortFormFeedType
import com.example.service.FocusTimerState
import com.example.service.TimerPhase
import com.example.ui.screens.StudyModeFilter
import com.example.widget.FocusGlanceWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.math.abs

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
    fun `offline ai coach produces actionable recommendations, peak window, and focus ratio`() {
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
        val hourly = listOf(
            HourlyUsageBucket(10, 12),
            HourlyUsageBucket(21, 42),
            HourlyUsageBucket(22, 11)
        )

        val briefing = OfflineAiCoachEngine.generateBriefing(
            prefs = prefs,
            todayUsage = usage,
            weekUsage = usage,
            sessions = sessions,
            rules = emptyList(),
            distractionsToday = distractions,
            hourOfDay = 21,
            hourlyUsage = hourly
        )
        assertTrue(briefing.scoreOutOf100 in 25..100)
        assertEquals("SocialGram", briefing.topDistractorName)
        assertTrue(briefing.peakDistractionWindow.contains("42m"))
        assertTrue(briefing.focusToScreenRatioPct in 1..99)
        assertTrue(briefing.recommendations.any { it.title.contains("Cap SocialGram") })
        assertTrue(briefing.recommendations.any { it.title.contains("Strict Mode") })
    }

    @Test
    fun `ambient audio synthesizer produces bounded non-zero pcm samples for all soundscapes`() {
        listOf(AmbientSoundscape.BROWN_NOISE, AmbientSoundscape.RAIN, AmbientSoundscape.FOREST).forEach { sound ->
            val buf = ShortArray(2048)
            val state = AmbientAudioEngine.DspState()
            AmbientAudioEngine.fillBuffer(sound, buf, 0.6f, state)
            val peak = buf.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible waveform for $sound", peak > 50)
        }

        val silentBuf = ShortArray(256)
        AmbientAudioEngine.fillBuffer(AmbientSoundscape.OFF, silentBuf, 0.8f, AmbientAudioEngine.DspState())
        assertTrue(silentBuf.all { it.toInt() == 0 })
    }

    @Test
    fun `friction challenge helper validates intention typing, math check, and grace pass expiry`() {
        FrictionChallengeHelper.clearAllGracePasses()
        assertTrue(FrictionChallengeHelper.matchesIntention("  Stay Mindful ", "stay mindful"))
        assertFalse(FrictionChallengeHelper.matchesIntention("skip", "stay mindful"))

        val math = FrictionChallengeHelper.generateMathChallenge()
        assertTrue(FrictionChallengeHelper.matchesMath(math.expectedAnswer.toString(), math.expectedAnswer))
        assertFalse(FrictionChallengeHelper.matchesMath("not_a_number", math.expectedAnswer))

        val now = 1_700_000_000_000L
        FrictionChallengeHelper.grantGracePass("com.social", minutes = 5, nowMs = now)
        assertTrue(FrictionChallengeHelper.hasActiveGracePass("com.social", nowMs = now + 60_000L))
        assertFalse(FrictionChallengeHelper.hasActiveGracePass("com.social", nowMs = now + 301_000L))
    }

    @Test
    fun `widget formatter produces accurate screen time, streak, countdown, and stopwatch text`() {
        val idleModel = FocusGlanceWidgetProvider.formatWidgetModel(
            todayScreenMinutes = 75,
            screenGoalMinutes = 180,
            currentStreak = 6,
            timerState = FocusTimerState(phase = TimerPhase.IDLE)
        )
        assertEquals("1h 15m today", idleModel.screenTimeText)
        assertEquals("6d streak", idleModel.streakBadgeText)
        assertEquals("Focus", idleModel.ctaLabel)

        val focusModel = FocusGlanceWidgetProvider.formatWidgetModel(
            todayScreenMinutes = 45,
            screenGoalMinutes = 180,
            currentStreak = 6,
            timerState = FocusTimerState(phase = TimerPhase.FOCUSING, remainingSeconds = 125)
        )
        assertTrue(focusModel.subtitleText.contains("02:05"))
        assertEquals("Open", focusModel.ctaLabel)

        val stopwatchModel = FocusGlanceWidgetProvider.formatWidgetModel(
            todayScreenMinutes = 45,
            screenGoalMinutes = 180,
            currentStreak = 6,
            timerState = FocusTimerState(phase = TimerPhase.FOCUSING, isCountUp = true, elapsedSeconds = 195)
        )
        assertTrue(stopwatchModel.subtitleText.contains("03:15 elapsed"))
    }

    @Test
    fun `short form detector identifies youtube shorts and instagram reels while ignoring regular views`() {
        assertEquals(
            ShortFormFeedType.YOUTUBE_SHORTS,
            ShortFormFeedDetector.detectFromMarkers(
                packageName = "com.google.android.youtube",
                markers = listOf("com.google.android.youtube:id/reel_watch_fragment"),
                blockYoutubeShorts = true,
                blockInstagramReels = true
            )
        )
        assertNull(
            ShortFormFeedDetector.detectFromMarkers(
                packageName = "com.google.android.youtube",
                markers = listOf("com.google.android.youtube:id/watch_player"),
                blockYoutubeShorts = true,
                blockInstagramReels = true
            )
        )
        assertEquals(
            ShortFormFeedType.INSTAGRAM_REELS,
            ShortFormFeedDetector.detectFromMarkers(
                packageName = "com.instagram.android",
                markers = listOf("com.instagram.android:id/clips_viewer_view_pager"),
                blockYoutubeShorts = true,
                blockInstagramReels = true
            )
        )
        assertNull(
            ShortFormFeedDetector.detectFromMarkers(
                packageName = "com.instagram.android",
                markers = listOf("com.instagram.android:id/clips_viewer_view_pager"),
                blockYoutubeShorts = true,
                blockInstagramReels = false
            )
        )
    }

    @Test
    fun `study mode filter blocks shorts and social domains while allowing educational lectures`() {
        assertTrue(StudyModeFilter.isBlockedStudyUrl("https://m.youtube.com/shorts/xyz123"))
        assertTrue(StudyModeFilter.isBlockedStudyUrl("https://www.instagram.com/reels/"))
        assertFalse(StudyModeFilter.isBlockedStudyUrl("https://m.youtube.com/watch?v=aircAruvnKk"))
        assertFalse(StudyModeFilter.isBlockedStudyUrl("https://m.youtube.com/results?search_query=3Blue1Brown"))
    }
}
