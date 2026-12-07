package com.example.domain

import com.example.data.local.entity.AppCategory
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.DistractionEventEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.FocusSessionStatus
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.preferences.UserPreferencesState

data class CoachRecommendation(
    val title: String,
    val detail: String,
    val actionLabel: String
)

data class CoachBriefing(
    val greeting: String,
    val scoreOutOf100: Int,
    val dailySummary: String,
    val weeklySummary: String,
    val suggestedFocusMinutes: Int,
    val topDistractorName: String?,
    val peakDistractionWindow: String,
    val focusToScreenRatioPct: Int,
    val recommendations: List<CoachRecommendation>
)

object OfflineAiCoachEngine {

    fun generateBriefing(
        prefs: UserPreferencesState,
        todayUsage: List<UsageSnapshotEntity>,
        weekUsage: List<UsageSnapshotEntity>,
        sessions: List<FocusSessionEntity>,
        rules: List<AppRuleEntity>,
        distractionsToday: List<DistractionEventEntity>,
        hourOfDay: Int,
        hourlyUsage: List<HourlyUsageBucket> = emptyList()
    ): CoachBriefing {
        val greeting = when (hourOfDay) {
            in 5..11 -> "Good morning, mindful builder"
            in 12..17 -> "Stay steady this afternoon"
            in 18..22 -> "Wind down with intention"
            else -> "Protect your late-night rest"
        }

        val todayMinutes = todayUsage.sumOf { it.totalMinutes }
        val screenGoal = prefs.dailyScreenGoalMinutes.coerceAtLeast(30)
        val completedSessions = sessions.filter { it.status == FocusSessionStatus.COMPLETED.name }
        val totalFocusMin7d = completedSessions.sumOf { it.completedMinutes }
        val cancelledSessions = sessions.count { it.status == FocusSessionStatus.CANCELLED.name }

        val topDistractor = todayUsage
            .filter {
                it.category == AppCategory.SOCIAL.name ||
                    it.category == AppCategory.VIDEO.name ||
                    it.category == AppCategory.GAMES.name
            }
            .maxByOrNull { it.totalMinutes }
            ?: todayUsage.maxByOrNull { it.totalMinutes }

        val weekTotalMin = weekUsage.sumOf { it.totalMinutes }
        val activeDays = weekUsage.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        val dailyAvgMin = weekTotalMin / activeDays

        val goalRatio = (todayMinutes.toFloat() / screenGoal.toFloat()).coerceIn(0f, 2f)
        val usagePenalty = (goalRatio * 35f).toInt().coerceAtMost(45)
        val focusBonus = (completedSessions.size * 5).coerceAtMost(25)
        val streakBonus = (prefs.currentStreak * 4).coerceAtMost(20)
        val ruleBonus = if (rules.any { it.isBlocked || it.dailyLimitMinutes > 0 }) 10 else 0
        val score = (65 - usagePenalty + focusBonus + streakBonus + ruleBonus).coerceIn(25, 100)

        val dailySummary = when {
            todayMinutes == 0 ->
                "No screen-time recorded today yet. Starting a ${prefs.defaultFocusMinutes}-minute session sets a strong baseline."
            todayMinutes <= (screenGoal * 0.65).toInt() ->
                "You're at ${formatDuration(todayMinutes)} today—well under your ${formatDuration(screenGoal)} goal with ${distractionsToday.size} blocked impulses."
            todayMinutes <= screenGoal ->
                "You've used ${formatDuration(todayMinutes)} of your ${formatDuration(screenGoal)} daily budget. Keep distracting apps gated for the rest of the day."
            else ->
                "Today's usage (${formatDuration(todayMinutes)}) exceeded your ${formatDuration(screenGoal)} target. Enabling Strict Mode or a wind-down schedule can help."
        }

        val weeklySummary =
            "7-day average: ${formatDuration(dailyAvgMin)}/day across $activeDays tracked day(s). " +
                "Completed ${completedSessions.size} focus session(s) totaling ${formatDuration(totalFocusMin7d)}."

        val suggestedFocus = when {
            cancelledSessions > completedSessions.size -> 15
            prefs.currentStreak >= 5 -> 45
            else -> 25
        }

        val recommendations = buildList {
            if (topDistractor != null && topDistractor.totalMinutes >= 20) {
                val hasLimit = rules.any { it.packageName == topDistractor.packageName && (it.dailyLimitMinutes > 0 || it.isBlocked) }
                if (!hasLimit) {
                    add(
                        CoachRecommendation(
                            title = "Cap ${topDistractor.appName}",
                            detail = "${topDistractor.appName} leads today's screen time (${topDistractor.totalMinutes}m). Set a daily limit to curb automatic scrolling.",
                            actionLabel = "Open Limits"
                        )
                    )
                }
            }
            if (completedSessions.isEmpty()) {
                add(
                    CoachRecommendation(
                        title = "Start a ${suggestedFocus}m Anchor Block",
                        detail = "Short, predictable focus blocks build momentum without fatigue. Try one ${suggestedFocus}/5 Pomodoro cycle.",
                        actionLabel = "Start Timer"
                    )
                )
            } else if (prefs.currentStreak >= 3) {
                add(
                    CoachRecommendation(
                        title = "Level Up Deep Work (${suggestedFocus}m)",
                        detail = "Your ${prefs.currentStreak}-day streak shows strong consistency. Try extending focus intervals to $suggestedFocus minutes.",
                        actionLabel = "Launch Focus"
                    )
                )
            }
            if (!prefs.strictModeEnabled && distractionsToday.size >= 3) {
                add(
                    CoachRecommendation(
                        title = "Enable Strict Mode",
                        detail = "You hit ${distractionsToday.size} block reminders today. Strict Mode adds a calm cooldown before limits can be relaxed.",
                        actionLabel = "Configure Strict"
                    )
                )
            }
            if (hourOfDay >= 20) {
                add(
                    CoachRecommendation(
                        title = "Protect Sleep Hygiene",
                        detail = "Schedule an overnight block from 10:30 PM to 7:00 AM for social and video apps.",
                        actionLabel = "Add Schedule"
                    )
                )
            }
            if (isEmpty()) {
                add(
                    CoachRecommendation(
                        title = "Maintain Your Steady Flow",
                        detail = "Your screen balance looks healthy. Review your app limits weekly to keep priorities sharp.",
                        actionLabel = "View Insights"
                    )
                )
            }
        }

        val peakBucket = hourlyUsage.maxByOrNull { it.totalMinutes }?.takeIf { it.totalMinutes > 0 }
        val peakWindow = if (peakBucket != null) {
            val h1 = ScheduleEvaluator.formatMinutesOfDay(peakBucket.hourOfDay * 60)
            val h2 = ScheduleEvaluator.formatMinutesOfDay(((peakBucket.hourOfDay + 1) % 24) * 60)
            "$h1 – $h2 (${peakBucket.totalMinutes}m)"
        } else {
            "Balanced across day"
        }

        val totalTrackedAndFocused = weekTotalMin + totalFocusMin7d
        val focusRatioPct = if (totalTrackedAndFocused > 0) {
            ((totalFocusMin7d * 100f) / totalTrackedAndFocused.toFloat()).toInt().coerceIn(0, 100)
        } else 0

        return CoachBriefing(
            greeting = greeting,
            scoreOutOf100 = score,
            dailySummary = dailySummary,
            weeklySummary = weeklySummary,
            suggestedFocusMinutes = suggestedFocus,
            topDistractorName = topDistractor?.appName,
            peakDistractionWindow = peakWindow,
            focusToScreenRatioPct = focusRatioPct,
            recommendations = recommendations
        )
    }

    fun formatDuration(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
