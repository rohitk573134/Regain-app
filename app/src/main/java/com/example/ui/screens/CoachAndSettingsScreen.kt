package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.FrictionMode
import com.example.domain.OfflineAiCoachEngine
import com.example.service.PermissionChecker
import com.example.ui.MainUiState
import com.example.ui.components.StrictModeUnlockDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

private enum class CoachSubTab(val label: String) {
    COACH("AI Coach & Streaks"),
    SETTINGS("Goals & Settings")
}

@Composable
fun CoachAndSettingsScreen(
    uiState: MainUiState,
    onVerifyStrictPin: suspend (String) -> Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onUpdateGoals: (screenMin: Int, focusMin: Int, studyMin: Int) -> Unit,
    onSetStrictMode: (enabled: Boolean, cooldownSec: Int?, pin: String?) -> Unit,
    onSetFrictionMode: (FrictionMode) -> Unit = {},
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestNotificationsPerm: () -> Unit,
    onNavigateFromCoachAction: (String) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showStrictDisableDialog by remember { mutableStateOf(false) }

    if (showStrictDisableDialog) {
        StrictModeUnlockDialog(
            hasPin = uiState.preferences.strictModePinHash.isNotEmpty(),
            cooldownSeconds = uiState.preferences.strictModeCooldownSeconds,
            onVerifyPin = onVerifyStrictPin,
            onConfirmed = {
                onSetStrictMode(false, null, null)
                showStrictDisableDialog = false
            },
            onDismiss = { showStrictDisableDialog = false }
        )
    }

    if (showPinSetupDialog) {
        var pinText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("Strict Mode PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set an optional numeric PIN required to turn off Strict Mode or loosen app blocks. Leave blank to use a breathing cooldown instead.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { if (it.length <= 8) pinText = it },
                        label = { Text("4-8 digit PIN (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetStrictMode(true, uiState.preferences.strictModeCooldownSeconds, pinText)
                    showPinSetupDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text("Cancel") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Coach & Settings", style = MaterialTheme.typography.headlineLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    CoachSubTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = subTab == idx,
                            onClick = { subTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = CoachSubTab.entries.size),
                            modifier = Modifier.testTag("coach_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label)
                        }
                    }
                }
            }

            if (CoachSubTab.entries[subTab] == CoachSubTab.COACH) {
                CoachTabContent(
                    uiState = uiState,
                    onShareProgress = {
                        val shareBody = buildString {
                            appendLine("FocusFlow Offline Wellbeing Summary")
                            appendLine("Score: ${uiState.coachBriefing.scoreOutOf100}/100")
                            appendLine("Streak: ${uiState.preferences.currentStreak} day(s) | Focus Points: ${uiState.preferences.focusPoints}")
                            appendLine(uiState.coachBriefing.dailySummary)
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareBody)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Focus Progress"))
                    },
                    onNavigateFromCoachAction = onNavigateFromCoachAction
                )
            } else {
                SettingsTabContent(
                    uiState = uiState,
                    onSetThemeMode = onSetThemeMode,
                    onUpdateGoals = onUpdateGoals,
                    onRequestToggleStrict = { wantEnable ->
                        if (wantEnable) onSetStrictMode(true, null, null)
                        else showStrictDisableDialog = true
                    },
                    onOpenPinSetup = { showPinSetupDialog = true },
                    onUpdateStrictCooldown = { sec -> onSetStrictMode(uiState.preferences.strictModeEnabled, sec, null) },
                    onSetFrictionMode = onSetFrictionMode,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onRequestNotificationsPerm = onRequestNotificationsPerm
                )
            }
        }
    }
}

@Composable
private fun CoachTabContent(
    uiState: MainUiState,
    onShareProgress: () -> Unit,
    onNavigateFromCoachAction: (String) -> Unit
) {
    val briefing = uiState.coachBriefing
    val companionStage = when {
        uiState.preferences.focusPoints >= 600 -> "Ancient Pine Guardian"
        uiState.preferences.focusPoints >= 250 -> "Thriving Canopy Owl"
        uiState.preferences.focusPoints >= 80 -> "Steady Sapling"
        else -> "Mindful Sprout"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mascot_companion),
                            contentDescription = "FocusFlow AI Coach Mascot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Offline Rule-Based Coach", style = MaterialTheme.typography.labelLarge)
                            }
                            Text(briefing.greeting, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$companionStage • Score ${briefing.scoreOutOf100}/100",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Text(briefing.dailySummary, style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = briefing.weeklySummary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Peak window: ${briefing.peakDistractionWindow}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Focus balance: ${briefing.focusToScreenRatioPct}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Suggested block: ${briefing.suggestedFocusMinutes}m",
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedButton(
                            onClick = onShareProgress,
                            modifier = Modifier.testTag("coach_share_summary")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        item {
            Text("Personalized Recommendations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(briefing.recommendations) { rec ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(rec.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(onClick = { onNavigateFromCoachAction(rec.actionLabel) }) {
                        Text(rec.actionLabel)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Local Challenges & Rewards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Best Streak: ${uiState.preferences.longestStreak}d",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        items(uiState.achievements, key = { it.id }) { badge ->
            val ratio = (badge.progress.toFloat() / badge.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (badge.isUnlocked) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (badge.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (badge.isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(badge.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(badge.description, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = "${badge.progress}/${badge.target}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingsTabContent(
    uiState: MainUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onUpdateGoals: (Int, Int, Int) -> Unit,
    onRequestToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onUpdateStrictCooldown: (Int) -> Unit,
    onSetFrictionMode: (FrictionMode) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestNotificationsPerm: () -> Unit
) {
    val context = LocalContext.current
    var screenGoal by remember(uiState.preferences.dailyScreenGoalMinutes) {
        mutableFloatStateOf(uiState.preferences.dailyScreenGoalMinutes.toFloat())
    }
    var focusGoal by remember(uiState.preferences.dailyFocusGoalMinutes) {
        mutableFloatStateOf(uiState.preferences.dailyFocusGoalMinutes.toFloat())
    }
    var studyGoal by remember(uiState.preferences.dailyStudyGoalMinutes) {
        mutableFloatStateOf(uiState.preferences.dailyStudyGoalMinutes.toFloat())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Appearance
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = uiState.preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                }
            }
        }

        // Daily & Study Goals
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Daily & Study Goals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    GoalSliderRow("Screen Time Budget", screenGoal, 60f..480f, 13) { screenGoal = it }
                    GoalSliderRow("Daily Focus Goal", focusGoal, 15f..240f, 14) { focusGoal = it }
                    GoalSliderRow("Daily Study Goal", studyGoal, 15f..300f, 18) { studyGoal = it }
                    Button(
                        onClick = {
                            onUpdateGoals(screenGoal.roundToInt(), focusGoal.roundToInt(), studyGoal.roundToInt())
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_goals_button")
                    ) {
                        Text("Save Daily Goals")
                    }
                }
            }
        }

        // Strict Mode
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict Mode Protection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Prevents impulsive unlocking or loosening rules during active focus or strict locks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.preferences.strictModeEnabled,
                            onCheckedChange = onRequestToggleStrict,
                            modifier = Modifier.testTag("settings_strict_switch")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Breathing Cooldown", style = MaterialTheme.typography.bodySmall)
                        Text("${uiState.preferences.strictModeCooldownSeconds}s", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = uiState.preferences.strictModeCooldownSeconds.toFloat(),
                        onValueChange = { onUpdateStrictCooldown(it.roundToInt()) },
                        valueRange = 5f..60f,
                        steps = 10
                    )

                    OutlinedButton(
                        onClick = onOpenPinSetup,
                        modifier = Modifier.fillMaxWidth().testTag("settings_strict_pin_button")
                    ) {
                        Text(
                            if (uiState.preferences.strictModePinHash.isEmpty()) "Set Strict Mode PIN (Optional)"
                            else "Update / Clear Strict Mode PIN"
                        )
                    }
                }
            }
        }

        // Mindful App-Launch Friction
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mindful Launch Friction", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = uiState.preferences.frictionMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        FrictionMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = uiState.preferences.frictionMode == mode,
                                onClick = { onSetFrictionMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = FrictionMode.entries.size),
                                modifier = Modifier.testTag("friction_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Offline Backup & Restore
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local Data Backup (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Export or restore all app rules, schedules, focus sessions, and streaks locally—no cloud required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            modifier = Modifier.weight(1f).testTag("import_backup_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                }
            }
        }

        // Permissions Health
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Permissions Health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PermissionHealthRow("Usage Access", uiState.permissions.usageAccessGranted) {
                        PermissionChecker.openUsageAccessSettings(context)
                    }
                    PermissionHealthRow("Accessibility Blocker", uiState.permissions.accessibilityEnabled) {
                        PermissionChecker.openAccessibilitySettings(context)
                    }
                    PermissionHealthRow("Notification Listener", uiState.permissions.notificationListenerEnabled) {
                        PermissionChecker.openNotificationListenerSettings(context)
                    }
                    PermissionHealthRow("Timer & Limit Alerts", uiState.permissions.postNotificationsGranted) {
                        onRequestNotificationsPerm()
                    }
                }
            }
        }

        // Offline Scope Note
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("100% Offline Privacy Architecture", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "FocusFlow contains zero login gates, zero subscriptions, and zero analytics SDKs. Online multiplayer leaderboards and cloud device sync are intentionally omitted; local personal challenges, rule-based AI coaching, and JSON export provide full offline control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun GoalSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                OfflineAiCoachEngine.formatDuration(value.roundToInt()),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun PermissionHealthRow(
    label: String,
    granted: Boolean,
    onConfigure: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onConfigure) {
            Text(
                text = if (granted) "Active" else "Configure",
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
        }
    }
}
