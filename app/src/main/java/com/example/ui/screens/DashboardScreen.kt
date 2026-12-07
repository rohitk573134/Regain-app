package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.FocusSessionMode
import com.example.domain.AppCatalogHelper
import com.example.domain.OfflineAiCoachEngine
import com.example.service.PermissionChecker
import com.example.service.TimerPhase
import com.example.ui.MainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.PermissionActionCard
import com.example.ui.components.ScreenTimeRingGauge
import com.example.ui.theme.JetBrainsMonoFamily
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
    onNavigateToCoach: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onOpenStudyMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val todayMinutes = uiState.todayUsage.sumOf { it.totalMinutes }
    val focusGoalMin = uiState.preferences.dailyFocusGoalMinutes
    val focusDoneMin = uiState.todayGoal?.focusCompletedMinutes ?: 0
    val studyDoneMin = uiState.todayGoal?.studyCompletedMinutes ?: 0
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Minimal Regain-style header: Brand + Streak + Coach + Settings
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
                        Text(
                            text = "Offline mindful focus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = CircleShape,
                            border = cardBorder,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onNavigateToCoach() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                            border = cardBorder,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onNavigateToCoach() }
                                .testTag("dashboard_coach_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_mascot_companion),
                                    contentDescription = "Open Offline AI Coach",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }

                        IconButton(
                            onClick = onNavigateToSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!uiState.permissions.usageAccessGranted) {
                item {
                    PermissionActionCard(
                        title = "Enable Screen-Time Tracking",
                        description = "Grant Usage Access so FocusFlow can read real app screen time and enforce limits offline.",
                        buttonLabel = "Grant Usage Access",
                        testTag = "dashboard_grant_usage",
                        onAction = { PermissionChecker.openUsageAccessSettings(context) }
                    )
                }
            }

            if (!uiState.permissions.accessibilityEnabled) {
                item {
                    PermissionActionCard(
                        title = "Enable App & Shorts Blocker",
                        description = "Turn on Accessibility Service to block distracting apps, YouTube Shorts, and Instagram Reels.",
                        buttonLabel = "Enable Blocker",
                        testTag = "dashboard_grant_accessibility",
                        onAction = { PermissionChecker.openAccessibilitySettings(context) }
                    )
                }
            }

            // Live Focus Timer Banner when active
            if (uiState.timerState.phase != TimerPhase.IDLE) {
                item {
                    val displaySecs = if (uiState.timerState.isCountUp) {
                        uiState.timerState.elapsedSeconds
                    } else {
                        uiState.timerState.remainingSeconds
                    }
                    val mins = displaySecs / 60
                    val secs = displaySecs % 60
                    val timerLabel = if (uiState.timerState.isCountUp) {
                        String.format(Locale.US, "%02d:%02d elapsed", mins, secs)
                    } else {
                        String.format(Locale.US, "%02d:%02d remaining", mins, secs)
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = cardBorder,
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
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.timerState.phase == TimerPhase.BREAK) "Mindful Break" else uiState.timerState.goalLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = timerLabel,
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

            // Hero Screen-Time Ring + Focus/Study Launchers
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FilterChip(
                                selected = uiState.preferences.productiveModeEnabled,
                                onClick = { onToggleProductiveMode(!uiState.preferences.productiveModeEnabled) },
                                label = { Text("Productive") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("dashboard_productive_mode_chip")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        ScreenTimeRingGauge(
                            usedMinutes = todayMinutes,
                            goalMinutes = uiState.preferences.dailyScreenGoalMinutes
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill(
                                label = "Focus Done",
                                value = "${focusDoneMin}m / ${focusGoalMin}m"
                            )
                            StatPill(
                                label = "Deflected",
                                value = "${uiState.distractionsToday.size}"
                            )
                            StatPill(
                                label = "Focus Ratio",
                                value = "${uiState.coachBriefing.focusToScreenRatioPct}%"
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        val focusRatio = (focusDoneMin.toFloat() / focusGoalMin.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { focusRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Study goal: ${studyDoneMin}m / ${uiState.preferences.dailyStudyGoalMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${uiState.preferences.focusPoints} pts",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    onQuickStartFocus(
                                        25,
                                        5,
                                        FocusSessionMode.POMODORO,
                                        uiState.preferences.lastFocusSubject
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("quick_focus_25")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Focus")
                            }
                            FilledTonalButton(
                                onClick = onOpenStudyMode,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("dashboard_study_mode_btn")
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Study Mode")
                            }
                        }
                    }
                }
            }

            // Compact Offline Coach Nudge
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToCoach() }
                        .testTag("dashboard_coach_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Coach • ${uiState.coachBriefing.scoreOutOf100}/100",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = uiState.coachBriefing.dailySummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Top 3 Apps Today
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Top Apps Today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(
                        onClick = onNavigateToInsights,
                        modifier = Modifier.testTag("dashboard_view_all_usage")
                    ) {
                        Text("Insights →")
                    }
                }
            }

            if (uiState.todayUsage.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = cardBorder,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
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
                            FilledTonalButton(
                                onClick = onNavigateToProtect,
                                modifier = Modifier.testTag("dashboard_configure_blocks")
                            ) {
                                Text("Configure App Rules")
                            }
                        }
                    }
                }
            } else {
                items(uiState.todayUsage.take(3), key = { it.packageName }) { usage ->
                    val rule = uiState.appRules.firstOrNull { it.packageName == usage.packageName }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = cardBorder,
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
                                            append(" • ${rem}m left")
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

            item { Spacer(modifier = Modifier.height(14.dp)) }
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
