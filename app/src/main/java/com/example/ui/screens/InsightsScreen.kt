package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AppCategory
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.repository.FocusFlowRepository
import com.example.domain.AppCatalogHelper
import com.example.domain.InstalledAppInfo
import com.example.domain.OfflineAiCoachEngine
import com.example.service.PermissionChecker
import com.example.ui.MainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.ChartBarPoint
import com.example.ui.components.HourlyHeatmapChart
import com.example.ui.components.PermissionActionCard
import com.example.ui.components.StrictModeUnlockDialog
import com.example.ui.components.UsageBarChart
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class UsagePeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("7 Days"),
    MONTHLY("30 Days")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    uiState: MainUiState,
    catalogHelper: AppCatalogHelper,
    isRelaxingLocked: () -> Boolean = { false },
    onVerifyStrictPin: suspend (String) -> Boolean = { true },
    onRefreshUsage: () -> Unit,
    onOpenAppLimits: () -> Unit,
    onSetAppBlocked: (InstalledAppInfo, Boolean) -> Unit = { _, _ -> },
    onSetAppTempBlock: (InstalledAppInfo, Int) -> Unit = { _, _ -> },
    onSetAppDailyLimit: (InstalledAppInfo, Int, Int) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableIntStateOf(0) }
    val period = UsagePeriod.entries[selectedPeriod]
    var selectedUsageForSheet by remember { mutableStateOf<UsageSnapshotEntity?>(null) }
    var pendingStrictAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val chartPoints = remember(period, uiState.weekUsage, uiState.monthUsage) {
        val days = when (period) {
            UsagePeriod.DAILY -> 7
            UsagePeriod.WEEKLY -> 7
            UsagePeriod.MONTHLY -> 30
        }
        val source = if (days <= 7) uiState.weekUsage else uiState.monthUsage
        val grouped = source.groupBy { it.dateKey }.mapValues { (_, list) -> list.sumOf { it.totalMinutes } }
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val numFmt = SimpleDateFormat("d", Locale.US)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        (days - 1 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = keyFmt.format(cal.time)
            val label = if (days <= 7) dayFmt.format(cal.time).take(3) else numFmt.format(cal.time)
            ChartBarPoint(label = label, minutes = grouped[key] ?: 0, dateKey = key)
        }
    }

    var selectedDayIndex by remember(period) { mutableIntStateOf(chartPoints.lastIndex.coerceAtLeast(0)) }
    val activeDayKey = chartPoints.getOrNull(selectedDayIndex)?.dateKey ?: FocusFlowRepository.todayDateKey()

    val displayedApps: List<UsageSnapshotEntity> = remember(period, activeDayKey, uiState.todayUsage, uiState.weekUsage, uiState.monthUsage) {
        when (period) {
            UsagePeriod.DAILY -> {
                if (activeDayKey == FocusFlowRepository.todayDateKey()) uiState.todayUsage
                else uiState.weekUsage.filter { it.dateKey == activeDayKey }.sortedByDescending { it.totalMinutes }
            }
            UsagePeriod.WEEKLY -> aggregateUsageByApp(uiState.weekUsage)
            UsagePeriod.MONTHLY -> aggregateUsageByApp(uiState.monthUsage)
        }
    }

    val totalMinutes = displayedApps.sumOf { it.totalMinutes }
    val totalLaunches = displayedApps.sumOf { it.launchCount }
    val categoryTotals = remember(displayedApps) {
        displayedApps.groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.totalMinutes } }
            .entries.sortedByDescending { it.value }
    }

    if (pendingStrictAction != null) {
        StrictModeUnlockDialog(
            hasPin = uiState.preferences.strictModePinHash.isNotEmpty(),
            cooldownSeconds = uiState.preferences.strictModeCooldownSeconds,
            onVerifyPin = onVerifyStrictPin,
            onConfirmed = {
                pendingStrictAction?.invoke()
                pendingStrictAction = null
            },
            onDismiss = { pendingStrictAction = null }
        )
    }

    selectedUsageForSheet?.let { snapshot ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val rule = uiState.appRules.firstOrNull { it.packageName == snapshot.packageName }
        val targetApp = uiState.installedApps.firstOrNull { it.packageName == snapshot.packageName }
            ?: InstalledAppInfo(
                packageName = snapshot.packageName,
                appName = snapshot.appName,
                category = runCatching { AppCategory.valueOf(snapshot.category) }.getOrDefault(AppCategory.OTHER)
            )
        var limitSlider by remember(snapshot.packageName, rule?.dailyLimitMinutes) {
            mutableFloatStateOf((rule?.dailyLimitMinutes ?: 0).toFloat())
        }
        val runGuarded: (Boolean, () -> Unit) -> Unit = { relaxing, block ->
            if (relaxing && isRelaxingLocked()) {
                pendingStrictAction = block
            } else {
                block()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { selectedUsageForSheet = null },
            sheetState = sheetState,
            modifier = Modifier.testTag("insights_quick_limit_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconBadge(snapshot.packageName, snapshot.appName, catalogHelper, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snapshot.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${OfflineAiCoachEngine.formatDuration(snapshot.totalMinutes)} used • ${snapshot.launchCount} opens",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Block App Immediately", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Pauses launches until unblocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rule?.isBlocked == true,
                        onCheckedChange = { checked ->
                            runGuarded(!checked) {
                                onSetAppBlocked(targetApp, checked)
                            }
                        },
                        modifier = Modifier.testTag("insights_sheet_block_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Usage Limit", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (limitSlider.roundToInt() == 0) "Unlimited" else "${limitSlider.roundToInt()} min/day",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = limitSlider,
                        onValueChange = { limitSlider = it },
                        valueRange = 0f..180f,
                        steps = 11
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSetAppTempBlock(targetApp, 60)
                            selectedUsageForSheet = null
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Lock 1h")
                    }
                    Button(
                        onClick = {
                            val nextLimit = limitSlider.roundToInt()
                            val prevLimit = rule?.dailyLimitMinutes ?: 0
                            val relaxing = (nextLimit == 0 && prevLimit > 0) || (prevLimit > 0 && nextLimit > prevLimit)
                            runGuarded(relaxing) {
                                onSetAppDailyLimit(targetApp, nextLimit, rule?.warningThresholdPct ?: 80)
                                selectedUsageForSheet = null
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("insights_sheet_save_limit")
                    ) {
                        Text("Save Limit")
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("insights_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Usage & History",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onRefreshUsage,
                        label = { Text("Sync") },
                        modifier = Modifier.testTag("insights_sync_button")
                    )
                }
            }

            if (!uiState.permissions.usageAccessGranted) {
                item {
                    PermissionActionCard(
                        title = "Usage Access Needed",
                        description = "Android requires Usage Access permission to display authentic daily, weekly, and monthly app usage.",
                        buttonLabel = "Open Usage Settings",
                        testTag = "insights_grant_usage",
                        onAction = { PermissionChecker.openUsageAccessSettings(context) }
                    )
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    UsagePeriod.entries.forEachIndexed { idx, p ->
                        SegmentedButton(
                            selected = selectedPeriod == idx,
                            onClick = { selectedPeriod = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = UsagePeriod.entries.size),
                            modifier = Modifier.testTag("insights_period_${p.name.lowercase()}")
                        ) {
                            Text(p.label)
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = when (period) {
                                        UsagePeriod.DAILY -> "Selected Day (${activeDayKey})"
                                        UsagePeriod.WEEKLY -> "7-Day Screen Time"
                                        UsagePeriod.MONTHLY -> "30-Day Screen Time"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = OfflineAiCoachEngine.formatDuration(totalMinutes),
                                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "$totalLaunches app opens",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        UsageBarChart(
                            points = chartPoints,
                            goalMinutes = uiState.preferences.dailyScreenGoalMinutes,
                            selectedIndex = selectedDayIndex.coerceIn(0, (chartPoints.size - 1).coerceAtLeast(0)),
                            onSelectIndex = { selectedDayIndex = it }
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.testTag("insights_hourly_heatmap_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today's Hourly Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = uiState.coachBriefing.peakDistractionWindow,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        HourlyHeatmapChart(hourlyBuckets = uiState.hourlyUsage)
                    }
                }
            }

            if (categoryTotals.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Category Split", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            categoryTotals.forEach { (catName, mins) ->
                                val label = runCatching { AppCategory.valueOf(catName).label }.getOrDefault(catName)
                                val ratio = (mins.toFloat() / totalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(label, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            OfflineAiCoachEngine.formatDuration(mins),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                                    )
                                }
                            }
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
                    Column {
                        Text("App Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Tap any app for quick block or limit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = onOpenAppLimits,
                        label = { Text("Manage All") },
                        modifier = Modifier.testTag("insights_manage_limits")
                    )
                }
            }

            if (displayedApps.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(
                            text = "No usage snapshots stored for this window yet. Once Usage Access is active, daily usage accumulates automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(displayedApps, key = { it.packageName }) { item ->
                    val rule = uiState.appRules.firstOrNull { it.packageName == item.packageName }
                    val ratio = (item.totalMinutes.toFloat() / totalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedUsageForSheet = item }
                            .testTag("insights_app_row_${item.packageName}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIconBadge(item.packageName, item.appName, catalogHelper)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = buildString {
                                            append("${item.launchCount} launches")
                                            if (rule != null && rule.dailyLimitMinutes > 0) {
                                                append(" • Limit ${rule.dailyLimitMinutes}m")
                                            }
                                            if (rule?.isBlocked == true) {
                                                append(" • Blocked")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = OfflineAiCoachEngine.formatDuration(item.totalMinutes),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

private fun aggregateUsageByApp(snapshots: List<UsageSnapshotEntity>): List<UsageSnapshotEntity> {
    return snapshots.groupBy { it.packageName }.map { (pkg, entries) ->
        val first = entries.first()
        UsageSnapshotEntity(
            dateKey = "agg",
            packageName = pkg,
            appName = first.appName,
            totalMinutes = entries.sumOf { it.totalMinutes },
            launchCount = entries.sumOf { it.launchCount },
            category = first.category
        )
    }.sortedByDescending { it.totalMinutes }
}
