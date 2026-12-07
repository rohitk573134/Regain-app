package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.FocusSessionMode
import com.example.domain.AppCatalogHelper
import com.example.domain.OfflineAiCoachEngine
import com.example.domain.ScheduleEvaluator
import com.example.service.PermissionChecker
import com.example.service.TimerPhase
import com.example.ui.MainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.PermissionActionCard
import com.example.ui.components.ScreenTimeRingGauge
import com.example.ui.components.SevenDaySparkline
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    catalogHelper: AppCatalogHelper,
    onQuickStartFocus: (minutes: Int, breakMin: Int, mode: FocusSessionMode, label: String) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onToggleProductiveMode: (Boolean) -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToProtect: () -> Unit,
    onNavigateToCoach: () -> Unit
) {
    val context = LocalContext.current
    val todayMinutes = uiState.todayUsage.sumOf { it.totalMinutes }
    val activeSchedules = uiState.schedules.filter { ScheduleEvaluator.isScheduleActiveNow(it, Calendar.getInstance()) }
    val focusGoalMin = uiState.preferences.dailyFocusGoalMinutes
    val focusDoneMin = uiState.todayGoal?.focusCompletedMinutes ?: 0
    val studyDoneMin = uiState.todayGoal?.studyCompletedMinutes ?: 0
    val sevenDayTotals = remember(uiState.weekUsage) {
        val grouped = uiState.weekUsage.groupBy { it.dateKey }.mapValues { (_, list) -> list.sumOf { it.totalMinutes } }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            grouped[fmt.format(cal.time)] ?: 0
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FocusFlow",
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.semantics { heading() }
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "100% OFFLINE • ON-DEVICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onNavigateToCoach() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Current streak",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${uiState.preferences.currentStreak}d",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onNavigateToCoach() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = "Focus points",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${uiState.preferences.focusPoints}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.permissions.usageAccessGranted) {
                item {
                    PermissionActionCard(
                        title = "Enable Screen-Time Tracking",
                        description = "Grant Usage Access so FocusFlow can read real app screen time and enforce daily app limits offline.",
                        buttonLabel = "Grant Usage Access",
                        testTag = "dashboard_grant_usage",
                        onAction = { PermissionChecker.openUsageAccessSettings(context) }
                    )
                }
            }

            if (!uiState.permissions.accessibilityEnabled) {
                item {
                    PermissionActionCard(
                        title = "Enable App Blocker Service",
                        description = "Turn on FocusFlow Accessibility Service to pause blocked apps, active schedules, and Strict Mode.",
                        buttonLabel = "Enable App Blocker",
                        testTag = "dashboard_grant_accessibility",
                        onAction = { PermissionChecker.openAccessibilitySettings(context) }
                    )
                }
            }

            // Live Focus Timer Banner when active
            if (uiState.timerState.phase != TimerPhase.IDLE) {
                item {
                    val mins = uiState.timerState.remainingSeconds / 60
                    val secs = uiState.timerState.remainingSeconds % 60
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToFocus() }
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.timerState.phase == TimerPhase.BREAK) "Mindful Break" else uiState.timerState.goalLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = String.format("%02d:%02d remaining", mins, secs),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (uiState.timerState.phase == TimerPhase.PAUSED) onResumeTimer() else onPauseTimer()
                                },
                                modifier = Modifier.testTag("dashboard_timer_toggle")
                            ) {
                                Icon(
                                    imageVector = if (uiState.timerState.phase == TimerPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = "Pause or resume timer",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = onStopTimer,
                                modifier = Modifier.testTag("dashboard_timer_stop")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop timer",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Hero Screen-Time Ring + Goal Summary Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today's Wellbeing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FilterChip(
                                selected = uiState.preferences.productiveModeEnabled,
                                onClick = { onToggleProductiveMode(!uiState.preferences.productiveModeEnabled) },
                                label = { Text("Productive Mode") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("dashboard_productive_mode_chip")
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        ScreenTimeRingGauge(
                            usedMinutes = todayMinutes,
                            goalMinutes = uiState.preferences.dailyScreenGoalMinutes
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill(
                                label = "Focus Done",
                                value = "${focusDoneMin}m / ${focusGoalMin}m"
                            )
                            StatPill(
                                label = "Blocked",
                                value = "${uiState.distractionsToday.size} impulses"
                            )
                            StatPill(
                                label = "Schedules",
                                value = "${activeSchedules.size} active"
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        val focusRatio = (focusDoneMin.toFloat() / focusGoalMin.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { focusRatio },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Study: ${studyDoneMin}m / ${uiState.preferences.dailyStudyGoalMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "7d Focus Balance: ${uiState.coachBriefing.focusToScreenRatioPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 7-Day Screen-Time Trend Sparkline
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToInsights() }
                        .testTag("dashboard_trend_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("7-Day Screen Trend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Peak: ${uiState.coachBriefing.peakDistractionWindow}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SevenDaySparkline(
                            dailyMinutes = sevenDayTotals,
                            goalMinutes = uiState.preferences.dailyScreenGoalMinutes
                        )
                    }
                }
            }

            // Quick Focus Launch Presets
            if (uiState.timerState.phase == TimerPhase.IDLE) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quick Focus Launch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = onNavigateToFocus,
                                modifier = Modifier.testTag("dashboard_custom_focus_btn")
                            ) {
                                Text("Custom Timer")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val presets = listOf(
                                Triple(25, 5, "Pomodoro 25/5") to FocusSessionMode.POMODORO,
                                Triple(45, 10, "Deep Study 45m") to FocusSessionMode.DEEP_STUDY,
                                Triple(15, 3, "Quick Sprint 15m") to FocusSessionMode.CUSTOM
                            )
                            items(presets) { (spec, mode) ->
                                FilledTonalButton(
                                    onClick = { onQuickStartFocus(spec.first, spec.second, mode, spec.third) },
                                    modifier = Modifier.height(48.dp).testTag("quick_focus_${spec.first}")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(spec.third)
                                }
                            }
                        }
                    }
                }
            }

            // Offline AI Coach Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToCoach() }
                        .testTag("dashboard_coach_card")
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mascot_companion),
                            contentDescription = "Offline AI Coach Mascot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val mascotMood = when {
                                    uiState.coachBriefing.scoreOutOf100 >= 80 -> "Thriving"
                                    uiState.coachBriefing.scoreOutOf100 >= 55 -> "Steady"
                                    else -> "Needs Pause"
                                }
                                Text(
                                    text = "Coach • ${uiState.coachBriefing.scoreOutOf100}/100 • $mascotMood",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = uiState.coachBriefing.dailySummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Most Used Today
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Most Used Today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = onNavigateToInsights,
                        modifier = Modifier.testTag("dashboard_view_all_usage")
                    ) {
                        Text("Full Breakdown")
                    }
                }
            }

            if (uiState.todayUsage.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (uiState.permissions.usageAccessGranted) {
                                    "No significant app activity logged yet today."
                                } else {
                                    "Grant Usage Access above to inspect live screen time across your apps."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onNavigateToProtect,
                                modifier = Modifier.testTag("dashboard_configure_blocks")
                            ) {
                                Text("Configure App Rules")
                            }
                        }
                    }
                }
            } else {
                items(uiState.todayUsage.take(5), key = { it.packageName }) { usage ->
                    val rule = uiState.appRules.firstOrNull { it.packageName == usage.packageName }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToProtect() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconBadge(
                                packageName = usage.packageName,
                                appName = usage.appName,
                                catalogHelper = catalogHelper
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(usage.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = buildString {
                                        append("${usage.launchCount} opens")
                                        if (rule != null && rule.dailyLimitMinutes > 0) {
                                            val rem = (rule.dailyLimitMinutes - usage.totalMinutes).coerceAtLeast(0)
                                            append(" • ${rem}m left of ${rule.dailyLimitMinutes}m")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = OfflineAiCoachEngine.formatDuration(usage.totalMinutes),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
