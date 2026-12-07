package com.example.ui

import android.Manifest
import android.app.Activity
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CoachScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProtectScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyModeScreen
import com.example.ui.theme.FocusAuroraBackdrop
import com.example.ui.theme.FocusFlowTheme

object FocusRoutes {
    const val DASHBOARD = "dashboard"
    const val FOCUS = "focus"
    const val PROTECT = "protect"
    const val INSIGHTS = "insights"
    const val COACH = "coach"
    const val SETTINGS = "settings"
    const val STUDY_MODE = "study_mode"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainDestinations = listOf(
    NavDestinationItem(FocusRoutes.DASHBOARD, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestinationItem(FocusRoutes.FOCUS, "Focus", Icons.Rounded.Timer, Icons.Outlined.Timer),
    NavDestinationItem(FocusRoutes.PROTECT, "Block", Icons.Rounded.Shield, Icons.Outlined.Shield),
    NavDestinationItem(FocusRoutes.INSIGHTS, "Insights", Icons.Rounded.BarChart, Icons.Outlined.BarChart)
)

@Composable
fun FocusFlowApp(
    viewModel: MainViewModel,
    requestedRoute: String? = null,
    routeRequestNonce: Int = 0
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemState()
        viewModel.postMessage(if (granted) "Notification alerts enabled." else "Notification permission denied.")
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startLocalVpnBlocker()
        } else {
            viewModel.postMessage("Local VPN permission was not granted.")
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    FocusFlowTheme(themeMode = uiState.preferences.themeMode) {
        FocusAuroraBackdrop {
            if (!uiState.preferences.onboardingCompleted) {
                OnboardingScreen(
                    permissions = uiState.permissions,
                    onFinishOnboarding = { screenMin, focusMin ->
                        viewModel.completeOnboarding(screenMin, focusMin)
                    }
                )
            } else {
                val navController = rememberNavController()
                val navBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStack?.destination?.route ?: FocusRoutes.DASHBOARD
                val showPrimaryNav = currentRoute in mainDestinations.map { it.route }

                val navigateToTab: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                LaunchedEffect(requestedRoute, routeRequestNonce) {
                    if (!requestedRoute.isNullOrBlank()) {
                        navigateToTab(requestedRoute)
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail && showPrimaryNav) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                                    modifier = Modifier.navigationBarsPadding()
                                ) {
                                    mainDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(dest.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) },
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useNavRail && showPrimaryNav) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)) {
                                    mainDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateToTab(dest.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) },
                                            modifier = Modifier.testTag("rail_${dest.route}")
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = FocusRoutes.DASHBOARD,
                                modifier = Modifier.weight(1f).fillMaxSize()
                            ) {
                                composable(FocusRoutes.DASHBOARD) {
                                    DashboardScreen(
                                        uiState = uiState,
                                        catalogHelper = viewModel.appCatalogHelper,
                                        onQuickStartFocus = { mins, breakMin, mode, label ->
                                            viewModel.startFocusSession(mins, breakMin, mode, label)
                                            navigateToTab(FocusRoutes.FOCUS)
                                        },
                                        onPauseTimer = { viewModel.pauseTimer() },
                                        onResumeTimer = { viewModel.resumeTimer() },
                                        onStopTimer = { viewModel.stopTimer() },
                                        onToggleProductiveMode = { viewModel.setProductiveMode(it) },
                                        onNavigateToInsights = { navigateToTab(FocusRoutes.INSIGHTS) },
                                        onNavigateToFocus = { navigateToTab(FocusRoutes.FOCUS) },
                                        onNavigateToProtect = { navigateToTab(FocusRoutes.PROTECT) },
                                        onNavigateToCoach = { navController.navigate(FocusRoutes.COACH) },
                                        onNavigateToSettings = { navController.navigate(FocusRoutes.SETTINGS) },
                                        onOpenStudyMode = { navController.navigate(FocusRoutes.STUDY_MODE) }
                                    )
                                }

                                composable(FocusRoutes.FOCUS) {
                                    FocusScreen(
                                        uiState = uiState,
                                        catalogHelper = viewModel.appCatalogHelper,
                                        onStartSession = { focusMin, breakMin, mode, label, rounds, longBreakMin ->
                                            viewModel.startFocusSession(focusMin, breakMin, mode, label, rounds, longBreakMin)
                                        },
                                        onPauseTimer = { viewModel.pauseTimer() },
                                        onResumeTimer = { viewModel.resumeTimer() },
                                        onStopTimer = { viewModel.stopTimer() },
                                        onSkipBreak = { viewModel.skipBreak() },
                                        onToggleAllowedInFocus = { app, allowed ->
                                            viewModel.toggleAllowedInFocus(app, allowed)
                                        },
                                        onSelectAmbientSound = { viewModel.setAmbientSoundscape(it) },
                                        onToggleAmbientPreview = { viewModel.toggleAmbientPreview(it) },
                                        onChangeAmbientVolume = { viewModel.setAmbientVolume(it) },
                                        onOpenStudyMode = { navController.navigate(FocusRoutes.STUDY_MODE) }
                                    )
                                }

                                composable(FocusRoutes.PROTECT) {
                                    ProtectScreen(
                                        uiState = uiState,
                                        catalogHelper = viewModel.appCatalogHelper,
                                        isRelaxingLocked = { viewModel.isRelaxingRuleLocked() },
                                        onVerifyStrictPin = { pin -> viewModel.verifyStrictPin(pin) },
                                        onToggleYoutubeShorts = { viewModel.setBlockYoutubeShorts(it) },
                                        onToggleInstagramReels = { viewModel.setBlockInstagramReels(it) },
                                        onToggleBlocked = { app, blocked -> viewModel.toggleAppBlocked(app, blocked) },
                                        onSetTempBlock = { app, mins -> viewModel.setTemporaryBlock(app, mins) },
                                        onSetDailyLimit = { app, limit, warn -> viewModel.setDailyLimit(app, limit, warn) },
                                        onToggleAllowedInFocus = { app, allowed -> viewModel.toggleAllowedInFocus(app, allowed) },
                                        onToggleProductive = { app, prod -> viewModel.toggleProductiveApp(app, prod) },
                                        onSaveSchedule = { viewModel.saveSchedule(it) },
                                        onToggleSchedule = { s, en -> viewModel.toggleSchedule(s, en) },
                                        onDeleteSchedule = { viewModel.deleteSchedule(it) },
                                        onRequestStartVpn = {
                                            val prepIntent = VpnService.prepare(context)
                                            if (prepIntent != null) {
                                                vpnPrepareLauncher.launch(prepIntent)
                                            } else {
                                                viewModel.startLocalVpnBlocker()
                                            }
                                        },
                                        onStopVpn = { viewModel.stopLocalVpnBlocker() },
                                        onAddWebsiteRule = { domain, listType ->
                                            viewModel.upsertWebsiteRule(domain, listType, true)
                                        },
                                        onToggleWebsiteRule = { domain, listType, en ->
                                            viewModel.upsertWebsiteRule(domain, listType, en)
                                        },
                                        onDeleteWebsiteRule = { viewModel.deleteWebsiteRule(it) },
                                        onToggleNotificationBatching = { viewModel.setNotificationBatching(it) },
                                        onClearNotifications = { viewModel.clearNotifications() }
                                    )
                                }

                                composable(FocusRoutes.INSIGHTS) {
                                    InsightsScreen(
                                        uiState = uiState,
                                        catalogHelper = viewModel.appCatalogHelper,
                                        isRelaxingLocked = { viewModel.isRelaxingRuleLocked() },
                                        onVerifyStrictPin = { pin -> viewModel.verifyStrictPin(pin) },
                                        onRefreshUsage = { viewModel.refreshSystemState() },
                                        onOpenAppLimits = { navigateToTab(FocusRoutes.PROTECT) },
                                        onSetAppBlocked = { app, blocked -> viewModel.toggleAppBlocked(app, blocked) },
                                        onSetAppTempBlock = { app, mins -> viewModel.setTemporaryBlock(app, mins) },
                                        onSetAppDailyLimit = { app, limit, warn -> viewModel.setDailyLimit(app, limit, warn) }
                                    )
                                }

                                composable(FocusRoutes.COACH) {
                                    CoachScreen(
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onNavigateFromCoachAction = { label ->
                                            when {
                                                label.contains("Timer", ignoreCase = true) || label.contains("Focus", ignoreCase = true) -> {
                                                    navController.popBackStack()
                                                    navigateToTab(FocusRoutes.FOCUS)
                                                }
                                                label.contains("Strict", ignoreCase = true) -> {
                                                    navController.navigate(FocusRoutes.SETTINGS)
                                                }
                                                label.contains("Insight", ignoreCase = true) -> {
                                                    navController.popBackStack()
                                                    navigateToTab(FocusRoutes.INSIGHTS)
                                                }
                                                else -> {
                                                    navController.popBackStack()
                                                    navigateToTab(FocusRoutes.PROTECT)
                                                }
                                            }
                                        }
                                    )
                                }

                                composable(FocusRoutes.SETTINGS) {
                                    SettingsScreen(
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onVerifyStrictPin = { pin -> viewModel.verifyStrictPin(pin) },
                                        onSetThemeMode = { viewModel.setThemeMode(it) },
                                        onUpdateGoals = { s, f, st -> viewModel.updateGoals(s, f, st) },
                                        onSetStrictMode = { en, cd, pin -> viewModel.setStrictMode(en, cd, pin) },
                                        onSetFrictionMode = { viewModel.setFrictionMode(it) },
                                        onExportBackup = { exportBackupLauncher.launch("focusflow_backup.json") },
                                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                        onRequestNotificationsPerm = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                    )
                                }

                                composable(FocusRoutes.STUDY_MODE) {
                                    StudyModeScreen(
                                        uiState = uiState,
                                        onAddChannel = { viewModel.addStudyChannel(it) },
                                        onRemoveChannel = { viewModel.removeStudyChannel(it) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
