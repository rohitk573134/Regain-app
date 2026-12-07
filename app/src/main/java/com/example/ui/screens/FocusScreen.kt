package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.FocusSessionMode
import com.example.data.local.entity.FocusSessionStatus
import com.example.domain.AmbientSoundscape
import com.example.domain.AppCatalogHelper
import com.example.domain.InstalledAppInfo
import com.example.service.TimerPhase
import com.example.ui.MainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FocusScreen(
    uiState: MainUiState,
    catalogHelper: AppCatalogHelper,
    onStartSession: (focusMin: Int, breakMin: Int, mode: FocusSessionMode, goalLabel: String, rounds: Int, longBreakMin: Int) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: () -> Unit,
    onSkipBreak: () -> Unit,
    onToggleAllowedInFocus: (InstalledAppInfo, Boolean) -> Unit,
    onSelectAmbientSound: (AmbientSoundscape) -> Unit = {},
    onToggleAmbientPreview: (AmbientSoundscape) -> Unit = {},
    onChangeAmbientVolume: (Float) -> Unit = {},
    onOpenStudyMode: () -> Unit = {}
) {
    val timer = uiState.timerState
    val isIdle = timer.phase == TimerPhase.IDLE
    var selectedMode by remember { mutableStateOf(timer.mode) }
    var focusMinutesSlider by remember(uiState.preferences.defaultFocusMinutes) {
        mutableFloatStateOf(uiState.preferences.defaultFocusMinutes.toFloat())
    }
    var breakMinutesSlider by remember(uiState.preferences.defaultBreakMinutes) {
        mutableFloatStateOf(uiState.preferences.defaultBreakMinutes.toFloat())
    }
    var roundsCount by remember(uiState.preferences.pomodoroRoundsTarget) {
        mutableIntStateOf(uiState.preferences.pomodoroRoundsTarget.coerceIn(1, 6))
    }
    var longBreakSlider by remember(uiState.preferences.longBreakMinutes) {
        mutableFloatStateOf(uiState.preferences.longBreakMinutes.toFloat())
    }
    var selectedGoal by remember(uiState.preferences.lastFocusSubject) {
        mutableStateOf(uiState.preferences.lastFocusSubject.ifBlank { "Deep Focus" })
    }
    var showAllowedAppsDialog by remember { mutableStateOf(false) }

    val subjectOptions = listOf("Deep Focus", "Coding", "Math", "Reading", "Exam Prep", "Writing")
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

    val isStopwatchIdle = isIdle && selectedMode == FocusSessionMode.STOPWATCH
    val isRunningCountUp = !isIdle && timer.isCountUp

    val displayedSeconds = when {
        isStopwatchIdle -> 0
        isIdle -> focusMinutesSlider.roundToInt() * 60
        isRunningCountUp -> timer.elapsedSeconds
        else -> timer.remainingSeconds
    }
    val targetFraction = when {
        isStopwatchIdle || isRunningCountUp -> 1f
        isIdle -> 1f
        else -> (displayedSeconds.toFloat() / timer.totalPhaseSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "focus_timer_sweep"
    )

    val mins = displayedSeconds / 60
    val secs = displayedSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)

    if (showAllowedAppsDialog) {
        AllowedAppsDialog(
            installedApps = uiState.installedApps,
            allowedPackages = uiState.appRules.filter { it.isAllowedInFocus }.map { it.packageName }.toSet(),
            catalogHelper = catalogHelper,
            onToggle = onToggleAllowedInFocus,
            onDismiss = { showAllowedAppsDialog = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("focus_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Focus",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onOpenStudyMode,
                            modifier = Modifier.testTag("focus_study_mode_button")
                        ) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Study")
                        }
                        OutlinedButton(
                            onClick = { showAllowedAppsDialog = true },
                            modifier = Modifier.testTag("focus_allowed_apps_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Allowed")
                        }
                    }
                }
            }

            if (isIdle) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        FocusSessionMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = selectedMode == mode,
                                onClick = {
                                    selectedMode = mode
                                    when (mode) {
                                        FocusSessionMode.POMODORO -> {
                                            focusMinutesSlider = 25f
                                            breakMinutesSlider = 5f
                                        }
                                        FocusSessionMode.STOPWATCH -> Unit
                                        FocusSessionMode.DEEP_STUDY -> {
                                            focusMinutesSlider = 50f
                                            breakMinutesSlider = 10f
                                            selectedGoal = "Exam Prep"
                                        }
                                        FocusSessionMode.CUSTOM -> Unit
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = FocusSessionMode.entries.size),
                                modifier = Modifier.testTag("focus_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Main Timer Ring Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = when (timer.phase) {
                                TimerPhase.BREAK -> MaterialTheme.colorScheme.tertiaryContainer
                                TimerPhase.FOCUSING -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = CircleShape
                        ) {
                            val badgeText = when (timer.phase) {
                                TimerPhase.IDLE -> {
                                    if (selectedMode == FocusSessionMode.STOPWATCH) "Stopwatch • Open-ended"
                                    else "${selectedMode.label} • ${roundsCount} Round(s)"
                                }
                                TimerPhase.FOCUSING -> {
                                    if (timer.isCountUp) "${timer.goalLabel} • Counting Up"
                                    else "${timer.goalLabel} • Round ${timer.currentRound}/${timer.totalRounds}"
                                }
                                TimerPhase.PAUSED -> "Paused • ${timer.goalLabel}"
                                TimerPhase.BREAK -> "Mindful Break • Round ${timer.currentRound}/${timer.totalRounds}"
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        val arcColor = if (timer.phase == TimerPhase.BREAK) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }

                        Box(
                            modifier = Modifier.size(230.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            ) {
                                val strokePx = 14.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = arcColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedSweep,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFamily)
                                )
                                if (!isIdle) {
                                    Text(
                                        text = if (isRunningCountUp) {
                                            "${timer.distractionAttempts} deflected • counting up"
                                        } else {
                                            "${timer.distractionAttempts} distractions deflected"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        if (isIdle) {
                            // Subject Tag Chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(subjectOptions) { label ->
                                    FilterChip(
                                        selected = selectedGoal == label,
                                        onClick = { selectedGoal = label },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(
                                            "focus_subject_${label.lowercase().replace(" ", "_")}"
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            if (selectedMode == FocusSessionMode.STOPWATCH) {
                                Text(
                                    text = "Count-up timer — tracks your focus minutes until you tap Finish.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Focus Duration", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${focusMinutesSlider.roundToInt()} min",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                        )
                                    }
                                    Slider(
                                        value = focusMinutesSlider,
                                        onValueChange = { focusMinutesSlider = it },
                                        valueRange = 5f..120f,
                                        steps = 22
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Break Duration", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${breakMinutesSlider.roundToInt()} min",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                        )
                                    }
                                    Slider(
                                        value = breakMinutesSlider,
                                        onValueChange = { breakMinutesSlider = it },
                                        valueRange = 0f..30f,
                                        steps = 5
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Pomodoro Rounds", style = MaterialTheme.typography.bodyMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(1, 2, 4, 6).forEach { count ->
                                                FilterChip(
                                                    selected = roundsCount == count,
                                                    onClick = { roundsCount = count },
                                                    label = { Text("${count}x") },
                                                    modifier = Modifier.testTag("focus_rounds_$count")
                                                )
                                            }
                                        }
                                    }
                                    if (roundsCount > 1) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Final Long Break", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${longBreakSlider.roundToInt()} min",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                            )
                                        }
                                        Slider(
                                            value = longBreakSlider,
                                            onValueChange = { longBreakSlider = it },
                                            valueRange = 5f..35f,
                                            steps = 5
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    if (selectedMode == FocusSessionMode.STOPWATCH) {
                                        onStartSession(25, 0, FocusSessionMode.STOPWATCH, selectedGoal, 1, 5)
                                    } else {
                                        onStartSession(
                                            focusMinutesSlider.roundToInt(),
                                            breakMinutesSlider.roundToInt(),
                                            selectedMode,
                                            selectedGoal,
                                            roundsCount,
                                            longBreakSlider.roundToInt()
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("focus_start_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (selectedMode == FocusSessionMode.STOPWATCH) "Start Stopwatch"
                                    else "Begin Focus Session"
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (timer.phase == TimerPhase.BREAK) {
                                    Button(
                                        onClick = onSkipBreak,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("focus_skip_break")
                                    ) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("End Break")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            if (timer.phase == TimerPhase.PAUSED) onResumeTimer() else onPauseTimer()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("focus_pause_resume")
                                    ) {
                                        Icon(
                                            if (timer.phase == TimerPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (timer.phase == TimerPhase.PAUSED) "Resume" else "Pause")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onStopTimer,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("focus_stop_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Finish")
                                }
                            }
                        }
                    }
                }
            }

            // Offline Ambient Soundscape Card
            item {
                val selectedSound = uiState.preferences.ambientSoundscape
                val isPreviewing = uiState.activeAmbientSound != AmbientSoundscape.OFF
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.testTag("focus_ambient_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Ambient Soundscape", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(selectedSound.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (selectedSound != AmbientSoundscape.OFF) {
                                OutlinedButton(
                                    onClick = { onToggleAmbientPreview(selectedSound) },
                                    modifier = Modifier.testTag("ambient_preview_button")
                                ) {
                                    Text(if (isPreviewing && uiState.activeAmbientSound == selectedSound) "Mute" else "Preview")
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AmbientSoundscape.entries) { sound ->
                                FilterChip(
                                    selected = selectedSound == sound,
                                    onClick = { onSelectAmbientSound(sound) },
                                    label = { Text(sound.label) },
                                    modifier = Modifier.testTag("ambient_chip_${sound.name.lowercase()}")
                                )
                            }
                        }

                        if (selectedSound != AmbientSoundscape.OFF) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Ambient volume",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Slider(
                                    value = uiState.preferences.ambientVolume,
                                    onValueChange = onChangeAmbientVolume,
                                    valueRange = 0.05f..1f,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${(uiState.preferences.ambientVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        }
                    }
                }
            }

            // Focus History
            item {
                Text("Focus Session History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (uiState.focusSessions.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = cardBorder,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(
                            text = "No focus sessions completed yet. Start a Pomodoro, Stopwatch, or Deep Study block above to build your streak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                val fmt = SimpleDateFormat("MMM d • h:mm a", Locale.US)
                items(uiState.focusSessions.take(25), key = { it.id }) { session ->
                    val completed = session.status == FocusSessionStatus.COMPLETED.name
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = cardBorder,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.goalLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${fmt.format(Date(session.startedAt))} • ${session.mode.lowercase().replace("_", " ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (session.mode == FocusSessionMode.STOPWATCH.name) {
                                        "${session.completedMinutes}m"
                                    } else {
                                        "${session.completedMinutes}/${session.plannedMinutes}m"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (completed) "Completed" else "Ended early",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun AllowedAppsDialog(
    installedApps: List<InstalledAppInfo>,
    allowedPackages: Set<String>,
    catalogHelper: AppCatalogHelper,
    onToggle: (InstalledAppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allowed During Focus") },
        text = {
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(installedApps, key = { it.packageName }) { app ->
                    val checked = app.packageName in allowedPackages
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconBadge(app.packageName, app.appName, catalogHelper, size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(app.appName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(app, it) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
