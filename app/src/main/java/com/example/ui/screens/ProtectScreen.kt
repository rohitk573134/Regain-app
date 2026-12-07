package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.WebsiteListType
import com.example.domain.AppCatalogHelper
import com.example.domain.InstalledAppInfo
import com.example.ui.MainUiState
import com.example.ui.components.StrictModeUnlockDialog

private enum class ProtectSubTab(val label: String) {
    APPS("Apps & Limits"),
    SCHEDULES("Schedules"),
    WEB_ALERTS("Web & Alerts")
}

@Composable
fun ProtectScreen(
    uiState: MainUiState,
    catalogHelper: AppCatalogHelper,
    isRelaxingLocked: () -> Boolean,
    onVerifyStrictPin: suspend (String) -> Boolean,
    onToggleYoutubeShorts: (Boolean) -> Unit = {},
    onToggleInstagramReels: (Boolean) -> Unit = {},
    onToggleBlocked: (InstalledAppInfo, Boolean) -> Unit,
    onSetTempBlock: (InstalledAppInfo, Int) -> Unit,
    onSetDailyLimit: (InstalledAppInfo, Int, Int) -> Unit,
    onToggleAllowedInFocus: (InstalledAppInfo, Boolean) -> Unit,
    onToggleProductive: (InstalledAppInfo, Boolean) -> Unit,
    onSaveSchedule: (ScheduleEntity) -> Unit,
    onToggleSchedule: (ScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onRequestStartVpn: () -> Unit,
    onStopVpn: () -> Unit,
    onAddWebsiteRule: (String, WebsiteListType) -> Unit,
    onToggleWebsiteRule: (String, WebsiteListType, Boolean) -> Unit,
    onDeleteWebsiteRule: (String) -> Unit,
    onToggleNotificationBatching: (Boolean) -> Unit,
    onClearNotifications: () -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    var pendingStrictAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val handleGuardedChange: (() -> Unit, Boolean) -> Unit = { action, isRelaxing ->
        if (isRelaxing && isRelaxingLocked()) {
            pendingStrictAction = action
        } else {
            action()
        }
    }

    pendingStrictAction?.let { action ->
        StrictModeUnlockDialog(
            hasPin = uiState.preferences.strictModePinHash.isNotEmpty(),
            cooldownSeconds = uiState.preferences.strictModeCooldownSeconds,
            onVerifyPin = onVerifyStrictPin,
            onConfirmed = {
                action()
                pendingStrictAction = null
            },
            onDismiss = { pendingStrictAction = null }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(
                    "Block & Shields",
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() }
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                ) {
                    ProtectSubTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = subTab == idx,
                            onClick = { subTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = ProtectSubTab.entries.size),
                            modifier = Modifier.testTag("protect_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, maxLines = 1)
                        }
                    }
                }
            }

            when (ProtectSubTab.entries[subTab]) {
                ProtectSubTab.APPS -> ProtectAppsTab(
                    uiState = uiState,
                    catalogHelper = catalogHelper,
                    onRequestRuleChange = handleGuardedChange,
                    onToggleYoutubeShorts = onToggleYoutubeShorts,
                    onToggleInstagramReels = onToggleInstagramReels,
                    onToggleBlocked = onToggleBlocked,
                    onSetTempBlock = onSetTempBlock,
                    onSetDailyLimit = onSetDailyLimit,
                    onToggleAllowedInFocus = onToggleAllowedInFocus,
                    onToggleProductive = onToggleProductive
                )
                ProtectSubTab.SCHEDULES -> ProtectSchedulesTab(
                    uiState = uiState,
                    onRequestRuleChange = handleGuardedChange,
                    onSaveSchedule = onSaveSchedule,
                    onToggleSchedule = onToggleSchedule,
                    onDeleteSchedule = onDeleteSchedule
                )
                ProtectSubTab.WEB_ALERTS -> ProtectWebAndAlertsTab(
                    uiState = uiState,
                    onRequestStartVpn = onRequestStartVpn,
                    onStopVpn = onStopVpn,
                    onAddWebsiteRule = onAddWebsiteRule,
                    onToggleWebsiteRule = onToggleWebsiteRule,
                    onDeleteWebsiteRule = onDeleteWebsiteRule,
                    onToggleNotificationBatching = onToggleNotificationBatching,
                    onClearNotifications = onClearNotifications
                )
            }
        }
    }
}
