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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.WebsiteListType
import com.example.service.PermissionChecker
import com.example.ui.MainUiState
import com.example.ui.components.PermissionActionCard

@Composable
fun ProtectWebAndAlertsTab(
    uiState: MainUiState,
    onRequestStartVpn: () -> Unit,
    onStopVpn: () -> Unit,
    onAddWebsiteRule: (domain: String, listType: WebsiteListType) -> Unit,
    onToggleWebsiteRule: (domain: String, listType: WebsiteListType, enabled: Boolean) -> Unit,
    onDeleteWebsiteRule: (domain: String) -> Unit,
    onToggleNotificationBatching: (Boolean) -> Unit,
    onClearNotifications: () -> Unit
) {
    val context = LocalContext.current
    var domainInput by remember { mutableStateOf("") }
    var selectedListType by remember { mutableStateOf(WebsiteListType.BLOCK) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: Local DNS Website Blocker
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PublicOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Website Blocker (Local DNS VPN)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (uiState.vpnRunning) "Active • ${uiState.vpnBlockedCount} queries filtered locally"
                                else "On-device DNS filter — zero traffic leaves your phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.vpnRunning,
                            onCheckedChange = { wantRun ->
                                if (wantRun) onRequestStartVpn() else onStopVpn()
                            },
                            modifier = Modifier.testTag("vpn_blocker_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedListType == WebsiteListType.BLOCK,
                            onClick = { selectedListType = WebsiteListType.BLOCK },
                            label = { Text("Blocklist") }
                        )
                        FilterChip(
                            selected = selectedListType == WebsiteListType.ALLOW,
                            onClick = { selectedListType = WebsiteListType.ALLOW },
                            label = { Text("Allowlist") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = domainInput,
                            onValueChange = { domainInput = it },
                            placeholder = { Text("e.g. reddit.com") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("website_domain_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (domainInput.isNotBlank()) {
                                    onAddWebsiteRule(domainInput, selectedListType)
                                    domainInput = ""
                                }
                            },
                            modifier = Modifier.height(52.dp).testTag("website_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add domain")
                        }
                    }
                }
            }
        }

        items(uiState.websiteRules, key = { it.domain }) { rule ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.domain, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (rule.listType == WebsiteListType.ALLOW.name) "Always Allowed" else "Blocked Domain",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteWebsiteRule(rule.domain) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove ${rule.domain}")
                    }
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = { enabled ->
                            val type = runCatching { WebsiteListType.valueOf(rule.listType) }.getOrDefault(WebsiteListType.BLOCK)
                            onToggleWebsiteRule(rule.domain, type, enabled)
                        }
                    )
                }
            }
        }

        // Section 2: Notification Management & Stats
        item { Spacer(modifier = Modifier.height(6.dp)) }

        if (!uiState.permissions.notificationListenerEnabled) {
            item {
                PermissionActionCard(
                    title = "Enable Notification Insights & Focus Snooze",
                    description = "Allow FocusFlow to count notification interruptions per app and snooze distracting alerts during Focus Mode.",
                    buttonLabel = "Grant Notification Access",
                    testTag = "grant_notification_listener",
                    onAction = { PermissionChecker.openNotificationListenerSettings(context) }
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Snooze social/promo notifications while focusing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.preferences.notificationBatchingEnabled,
                            onCheckedChange = onToggleNotificationBatching,
                            modifier = Modifier.testTag("notification_batching_switch")
                        )
                    }
                }
            }
        }

        if (uiState.notificationAppStats.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Notification Stats", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onClearNotifications) { Text("Clear Log") }
                }
            }
            items(uiState.notificationAppStats.take(10), key = { it.packageName }) { stat ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stat.appName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${stat.category} • ${stat.suppressedCount} snoozed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${stat.totalCount} alerts", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(
                        text = "No notifications logged yet today. Grant Notification Access above to track app-wise alerts and categories.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
