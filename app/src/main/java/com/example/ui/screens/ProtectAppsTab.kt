package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AppCategory
import com.example.data.local.entity.AppRuleEntity
import com.example.domain.AppCatalogHelper
import com.example.domain.InstalledAppInfo
import com.example.service.PermissionChecker
import com.example.ui.MainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.PermissionActionCard
import kotlin.math.roundToInt

@Composable
fun ProtectAppsTab(
    uiState: MainUiState,
    catalogHelper: AppCatalogHelper,
    onRequestRuleChange: (action: () -> Unit, isRelaxing: Boolean) -> Unit,
    onToggleYoutubeShorts: (Boolean) -> Unit = {},
    onToggleInstagramReels: (Boolean) -> Unit = {},
    onToggleBlocked: (InstalledAppInfo, Boolean) -> Unit,
    onSetTempBlock: (InstalledAppInfo, Int) -> Unit,
    onSetDailyLimit: (InstalledAppInfo, Int, Int) -> Unit,
    onToggleAllowedInFocus: (InstalledAppInfo, Boolean) -> Unit,
    onToggleProductive: (InstalledAppInfo, Boolean) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AppCategory?>(null) }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    val rulesByPkg = remember(uiState.appRules) { uiState.appRules.associateBy { it.packageName } }
    val usageByPkg = remember(uiState.todayUsage) { uiState.todayUsage.associateBy { it.packageName } }

    val filteredApps = remember(uiState.installedApps, searchQuery, selectedCategory, rulesByPkg) {
        uiState.installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.appName.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == null || app.category == selectedCategory
            matchesQuery && matchesCat
        }.sortedByDescending { app ->
            val r = rulesByPkg[app.packageName]
            val active = (r?.isBlocked == true) || (r?.dailyLimitMinutes ?: 0) > 0 || (r?.blockUntilEpochMs ?: 0L) > System.currentTimeMillis()
            if (active) 1 else 0
        }
    }

    editingApp?.let { target ->
        val existingRule = rulesByPkg[target.packageName]
        AppRuleEditorDialog(
            app = target,
            rule = existingRule,
            onSetTempBlock = { mins ->
                val isRelaxing = mins == 0 && (existingRule?.blockUntilEpochMs ?: 0L) > System.currentTimeMillis()
                onRequestRuleChange({ onSetTempBlock(target, mins) }, isRelaxing)
            },
            onSaveLimit = { limitMin, warnPct ->
                val isRelaxing = (existingRule?.dailyLimitMinutes ?: 0) > 0 &&
                    (limitMin == 0 || limitMin > (existingRule?.dailyLimitMinutes ?: 0))
                onRequestRuleChange({ onSetDailyLimit(target, limitMin, warnPct) }, isRelaxing)
            },
            onToggleAllowedInFocus = { allowed ->
                onRequestRuleChange({ onToggleAllowedInFocus(target, allowed) }, allowed)
            },
            onToggleProductive = { prod ->
                onToggleProductive(target, prod)
            },
            onDismiss = { editingApp = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!uiState.permissions.accessibilityEnabled) {
            item {
                PermissionActionCard(
                    title = "Accessibility Blocker Offline",
                    description = "Enable FocusFlow Accessibility Service so blocked apps, YouTube Shorts, Instagram Reels, and daily limits are intercepted.",
                    buttonLabel = "Enable Service",
                    testTag = "protect_enable_accessibility",
                    onAction = { PermissionChecker.openAccessibilitySettings(context) }
                )
            }
        }

        // Regain-style Short-Form Feed Shields Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = cardBorder,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.testTag("short_form_shields_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.PlayDisabled,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "Short-Form Feed Shields",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Keep long-form search & messages while blocking endless vertical feeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("YouTube Shorts Blocker", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Exits YouTube Shorts automatically via Accessibility",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.preferences.blockYoutubeShorts,
                            onCheckedChange = { wantEnable ->
                                onRequestRuleChange({ onToggleYoutubeShorts(wantEnable) }, !wantEnable)
                            },
                            modifier = Modifier.testTag("shield_youtube_shorts")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Instagram Reels Blocker", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Blocks Instagram Reels while keeping DMs & posts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.preferences.blockInstagramReels,
                            onCheckedChange = { wantEnable ->
                                onRequestRuleChange({ onToggleInstagramReels(wantEnable) }, !wantEnable)
                            },
                            modifier = Modifier.testTag("shield_instagram_reels")
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_field")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${uiState.installedApps.size})") }
                    )
                }
                items(AppCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(
                        text = "No matching launchable apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val rule = rulesByPkg[app.packageName]
                val usageMin = usageByPkg[app.packageName]?.totalMinutes ?: 0
                val isTempBlocked = (rule?.blockUntilEpochMs ?: 0L) > System.currentTimeMillis()
                val isBlocked = rule?.isBlocked == true

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = cardBorder,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingApp = app }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconBadge(app.packageName, app.appName, catalogHelper)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            val statusText = buildString {
                                append(app.category.label)
                                if (usageMin > 0) append(" • ${usageMin}m today")
                                if (rule != null && rule.dailyLimitMinutes > 0) {
                                    append(" • Limit ${rule.dailyLimitMinutes}m")
                                }
                                if (isTempBlocked) append(" • Timed Lock")
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { editingApp = app },
                            modifier = Modifier.testTag("app_tune_${app.packageName}")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Configure ${app.appName} limit")
                        }
                        Switch(
                            checked = isBlocked,
                            onCheckedChange = { wantBlock ->
                                onRequestRuleChange({ onToggleBlocked(app, wantBlock) }, !wantBlock)
                            },
                            modifier = Modifier.testTag("app_block_switch_${app.packageName}")
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun AppRuleEditorDialog(
    app: InstalledAppInfo,
    rule: AppRuleEntity?,
    onSetTempBlock: (Int) -> Unit,
    onSaveLimit: (limitMinutes: Int, warningPct: Int) -> Unit,
    onToggleAllowedInFocus: (Boolean) -> Unit,
    onToggleProductive: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var limitSlider by remember(rule) { mutableFloatStateOf((rule?.dailyLimitMinutes ?: 0).toFloat()) }
    var warningSlider by remember(rule) { mutableFloatStateOf((rule?.warningThresholdPct ?: 80).toFloat()) }
    var allowedFocus by remember(rule) { mutableStateOf(rule?.isAllowedInFocus ?: false) }
    var productive by remember(rule) { mutableStateOf(rule?.isProductiveApp ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.appName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Temporary Lock", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 120).forEach { mins ->
                        OutlinedButton(onClick = { onSetTempBlock(mins) }) {
                            Icon(Icons.Rounded.HourglassBottom, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (mins >= 60) "${mins / 60}h" else "${mins}m")
                        }
                    }
                }
                if ((rule?.blockUntilEpochMs ?: 0L) > System.currentTimeMillis()) {
                    TextButton(onClick = { onSetTempBlock(0) }) { Text("Clear Timed Lock") }
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Usage Limit", style = MaterialTheme.typography.labelLarge)
                        Text(
                            if (limitSlider.roundToInt() == 0) "Off" else "${limitSlider.roundToInt()}m / day",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = limitSlider,
                        onValueChange = { limitSlider = it },
                        valueRange = 0f..240f,
                        steps = 15
                    )
                }

                if (limitSlider.roundToInt() > 0) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Warning Alert At", style = MaterialTheme.typography.bodySmall)
                            Text("${warningSlider.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = warningSlider,
                            onValueChange = { warningSlider = it },
                            valueRange = 50f..95f,
                            steps = 8
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow during Focus Timer", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = allowedFocus,
                        onCheckedChange = {
                            allowedFocus = it
                            onToggleAllowedInFocus(it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Productive App", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = productive,
                        onCheckedChange = {
                            productive = it
                            onToggleProductive(it)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSaveLimit(limitSlider.roundToInt(), warningSlider.roundToInt())
                onDismiss()
            }) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
