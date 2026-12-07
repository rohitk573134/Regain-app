package com.example.domain

import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.BlockReason
import com.example.data.local.entity.ScheduleEntity
import java.util.Calendar

data class BlockEvaluationResult(
    val shouldBlock: Boolean,
    val reason: BlockReason? = null,
    val detailLabel: String = ""
)

object ScheduleEvaluator {

    fun dayBitForCalendar(calendar: Calendar): Int {
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 8
            Calendar.FRIDAY -> 16
            Calendar.SATURDAY -> 32
            Calendar.SUNDAY -> 64
            else -> 1
        }
    }

    fun isScheduleActiveNow(schedule: ScheduleEntity, calendar: Calendar): Boolean {
        if (!schedule.isEnabled) return false
        val dayBit = dayBitForCalendar(calendar)
        if ((schedule.daysMask and dayBit) == 0) return false

        val nowMin = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val start = schedule.startMinuteOfDay
        val end = schedule.endMinuteOfDay

        return if (start <= end) {
            nowMin in start until end
        } else {
            // Overnight schedule (e.g., 22:00 to 07:00)
            nowMin >= start || nowMin < end
        }
    }

    fun evaluateAppAccess(
        packageName: String,
        rule: AppRuleEntity?,
        schedules: List<ScheduleEntity>,
        todayUsageMinutes: Int,
        isFocusActive: Boolean,
        isProductiveModeActive: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        calendar: Calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    ): BlockEvaluationResult {
        if (rule != null) {
            if (rule.isBlocked) {
                return BlockEvaluationResult(true, BlockReason.MANUAL_BLOCK, "Always blocked by your rule")
            }
            if (rule.blockUntilEpochMs > nowMillis) {
                val minsLeft = ((rule.blockUntilEpochMs - nowMillis) / 60_000L).coerceAtLeast(1)
                return BlockEvaluationResult(true, BlockReason.TEMP_BLOCK, "Locked for $minsLeft min")
            }
            if (rule.dailyLimitMinutes > 0 && todayUsageMinutes >= rule.dailyLimitMinutes) {
                return BlockEvaluationResult(
                    true,
                    BlockReason.LIMIT_EXCEEDED,
                    "Daily limit (${rule.dailyLimitMinutes}m) reached"
                )
            }
        }

        val matchingSchedule = schedules.firstOrNull { schedule ->
            isScheduleActiveNow(schedule, calendar) &&
                schedule.targetPackagesCsv.split(",")
                    .map { it.trim() }
                    .any { it == packageName }
        }
        if (matchingSchedule != null) {
            return BlockEvaluationResult(true, BlockReason.SCHEDULE, "Schedule: ${matchingSchedule.title}")
        }

        if (isFocusActive) {
            val allowed = rule?.isAllowedInFocus == true
            if (!allowed) {
                return BlockEvaluationResult(true, BlockReason.FOCUS_MODE, "Blocked during active Focus Session")
            }
        }

        if (isProductiveModeActive && rule != null && !rule.isProductiveApp && !rule.isAllowedInFocus) {
            val cat = rule.category
            if (cat == "SOCIAL" || cat == "VIDEO" || cat == "GAMES") {
                return BlockEvaluationResult(true, BlockReason.FOCUS_MODE, "Paused in Productive Mode")
            }
        }

        return BlockEvaluationResult(false)
    }

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val h24 = (minuteOfDay / 60) % 24
        val m = minuteOfDay % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format("%d:%02d %s", h12, m, amPm)
    }

    fun formatDaysMask(daysMask: Int): String {
        if (daysMask == 127) return "Every day"
        if (daysMask == 31) return "Weekdays"
        if (daysMask == 96) return "Weekends"
        val labels = listOf(1 to "Mon", 2 to "Tue", 4 to "Wed", 8 to "Thu", 16 to "Fri", 32 to "Sat", 64 to "Sun")
        val selected = labels.filter { (daysMask and it.first) != 0 }.map { it.second }
        return if (selected.isEmpty()) "No days" else selected.joinToString(", ")
    }
}
