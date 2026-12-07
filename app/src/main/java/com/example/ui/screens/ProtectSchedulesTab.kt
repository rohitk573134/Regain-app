package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ScheduleEntity
import com.example.domain.InstalledAppInfo
import com.example.domain.ScheduleEvaluator
import com.example.ui.MainUiState
import kotlin.math.roundToInt

@Composable
fun ProtectSchedulesTab(
    uiState: MainUiState,
    onRequestRuleChange: (action: () -> Unit, isRelaxing: Boolean) -> Unit,
    onSaveSchedule: (ScheduleEntity) -> Unit,
    onToggleSchedule: (ScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateScheduleDialog(
            installedApps = uiState.installedApps,
            onSave = { schedule ->
                onSaveSchedule(schedule)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Recurring Schedules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Automatically block selected apps during study, work, or sleep hours.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_schedule_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (uiState.schedules.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No schedules created yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tap New to configure weekday focus windows, evening wind-downs, or study blocks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.schedules, key = { it.id }) { schedule ->
                val targetCount = schedule.targetPackagesCsv.split(",").count { it.isNotBlank() }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(schedule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (schedule.isStrict) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = MaterialTheme.shapes.extraSmall
                                        ) {
                                            Text(
                                                "Strict",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${ScheduleEvaluator.formatMinutesOfDay(schedule.startMinuteOfDay)} – ${ScheduleEvaluator.formatMinutesOfDay(schedule.endMinuteOfDay)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${ScheduleEvaluator.formatDaysMask(schedule.daysMask)} • $targetCount apps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    onRequestRuleChange({ onDeleteSchedule(schedule.id) }, schedule.isEnabled)
                                },
                                modifier = Modifier.testTag("delete_schedule_${schedule.id}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete ${schedule.title}")
                            }
                            Switch(
                                checked = schedule.isEnabled,
                                onCheckedChange = { enable ->
                                    onRequestRuleChange({ onToggleSchedule(schedule, enable) }, !enable)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateScheduleDialog(
    installedApps: List<InstalledAppInfo>,
    onSave: (ScheduleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("Morning Deep Work") }
    var startHour by remember { mutableFloatStateOf(9f) }
    var endHour by remember { mutableFloatStateOf(12f) }
    var daysMask by remember { mutableIntStateOf(31) } // Mon-Fri
    var strict by remember { mutableStateOf(false) }
    var selectedPackages by remember { mutableStateOf(setOf<String>()) }

    val dayOptions = listOf(
        1 to "M", 2 to "T", 4 to "W", 8 to "T", 16 to "F", 32 to "S", 64 to "S"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Blocking Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
                )

                Text("Weekdays", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dayOptions) { (bit, label) ->
                        val active = (daysMask and bit) != 0
                        FilterChip(
                            selected = active,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(label) }
                        )
                    }
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Start Time", style = MaterialTheme.typography.bodySmall)
                        Text(ScheduleEvaluator.formatMinutesOfDay(startHour.roundToInt() * 60), style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f, steps = 22)
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("End Time", style = MaterialTheme.typography.bodySmall)
                        Text(ScheduleEvaluator.formatMinutesOfDay(endHour.roundToInt() * 60), style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f, steps = 22)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Strict lock during schedule", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = strict, onCheckedChange = { strict = it })
                }

                Text("Select Apps to Block (${selectedPackages.size})", style = MaterialTheme.typography.labelLarge)
                LazyColumn(modifier = Modifier.height(140.dp)) {
                    items(installedApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in selectedPackages
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedPackages = if (isChecked) selectedPackages + app.packageName
                                    else selectedPackages - app.packageName
                                }
                            )
                            Text(app.appName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ScheduleEntity(
                            title = title.ifBlank { "Focus Schedule" },
                            startMinuteOfDay = startHour.roundToInt() * 60,
                            endMinuteOfDay = endHour.roundToInt() * 60,
                            daysMask = if (daysMask == 0) 31 else daysMask,
                            targetPackagesCsv = selectedPackages.joinToString(","),
                            isEnabled = true,
                            isStrict = strict
                        )
                    )
                },
                modifier = Modifier.testTag("save_schedule_confirm")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
