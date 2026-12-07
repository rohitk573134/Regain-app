package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.FocusFlowApplication
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.BlockReason
import com.example.data.local.entity.ScheduleEntity
import com.example.data.preferences.UserPreferencesState
import com.example.domain.FrictionChallengeHelper
import com.example.domain.ScheduleEvaluator
import com.example.domain.ShortFormFeedDetector
import com.example.ui.blocker.BlockInterstitialActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BlockerAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedRules: Map<String, AppRuleEntity> = emptyMap()

    @Volatile
    private var cachedSchedules: List<ScheduleEntity> = emptyList()

    @Volatile
    private var cachedPrefs: UserPreferencesState = UserPreferencesState()

    @Volatile
    private var lastBlockedPkg: String = ""

    @Volatile
    private var lastBlockedAtMs: Long = 0L

    @Volatile
    private var lastShortScanAtMs: Long = 0L

    @Volatile
    private var lastShortBlockedAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as FocusFlowApplication
        scope.launch {
            app.repository.appRules.collectLatest { list ->
                cachedRules = list.associateBy { it.packageName }
            }
        }
        scope.launch {
            app.repository.schedules.collectLatest { list ->
                cachedSchedules = list
            }
        }
        scope.launch {
            app.repository.preferences.collectLatest { prefs ->
                cachedPrefs = prefs
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventType = event?.eventType ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.isBlank() || pkg == packageName || isSystemExemptPackage(pkg)) return

        val prefs = cachedPrefs

        // Check granular YouTube Shorts / Instagram Reels feed shields
        if (ShortFormFeedDetector.isSupportedTargetPackage(pkg) &&
            (prefs.blockYoutubeShorts || prefs.blockInstagramReels) &&
            (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        ) {
            val now = System.currentTimeMillis()
            if (now - lastShortScanAtMs >= 500L) {
                lastShortScanAtMs = now
                val detected = ShortFormFeedDetector.detectInAccessibilityTree(
                    packageName = pkg,
                    rootNode = rootInActiveWindow,
                    blockYoutubeShorts = prefs.blockYoutubeShorts,
                    blockInstagramReels = prefs.blockInstagramReels
                )
                if (detected != null && now - lastShortBlockedAtMs >= 2000L) {
                    lastShortBlockedAtMs = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    val app = application as FocusFlowApplication
                    scope.launch {
                        app.repository.recordDistraction(
                            packageName = pkg,
                            appName = detected.label,
                            reason = BlockReason.SHORT_FORM_FEED.name
                        )
                        FocusTimerStateHolder.incrementDistractionAttempt()
                    }
                    val intent = Intent(this@BlockerAccessibilityService, BlockInterstitialActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(BlockInterstitialActivity.EXTRA_APP_NAME, detected.label)
                        putExtra(BlockInterstitialActivity.EXTRA_PACKAGE_NAME, "$pkg.shortform")
                        putExtra(BlockInterstitialActivity.EXTRA_REASON_TITLE, BlockReason.SHORT_FORM_FEED.label)
                        putExtra(
                            BlockInterstitialActivity.EXTRA_REASON_DETAIL,
                            "${detected.label} is shielded so you can use ${if (pkg.contains("youtube")) "YouTube" else "Instagram"} without doomscrolling."
                        )
                        putExtra(BlockInterstitialActivity.EXTRA_STRICT_MODE, false)
                        putExtra(BlockInterstitialActivity.EXTRA_COOLDOWN_SEC, 5)
                        putExtra(BlockInterstitialActivity.EXTRA_FRICTION_MODE, prefs.frictionMode.name)
                    }
                    startActivity(intent)
                    return
                }
            }
        }

        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val app = application as FocusFlowApplication
        val rule = cachedRules[pkg]
        val schedules = cachedSchedules
        val isFocusActive = FocusTimerStateHolder.isFocusBlockingActive()

        scope.launch {
            val todayMin = if (rule != null && rule.dailyLimitMinutes > 0) {
                app.usageStatsTracker.getTodayUsageMinutesForApp(pkg)
            } else {
                0
            }

            val eval = ScheduleEvaluator.evaluateAppAccess(
                packageName = pkg,
                rule = rule,
                schedules = schedules,
                todayUsageMinutes = todayMin,
                isFocusActive = isFocusActive,
                isProductiveModeActive = prefs.productiveModeEnabled
            )

            if (eval.shouldBlock) {
                if (FrictionChallengeHelper.hasActiveGracePass(pkg) && !prefs.strictModeEnabled) {
                    return@launch
                }
                val now = System.currentTimeMillis()
                val isDuplicateBounce = (pkg == lastBlockedPkg && now - lastBlockedAtMs < 2000L)
                lastBlockedPkg = pkg
                lastBlockedAtMs = now

                val appLabel = rule?.appName ?: app.appCatalogHelper.getAppNameOrPackage(pkg)
                if (!isDuplicateBounce) {
                    app.repository.recordDistraction(
                        packageName = pkg,
                        appName = appLabel,
                        reason = eval.reason?.name ?: "BLOCKED"
                    )
                    FocusTimerStateHolder.incrementDistractionAttempt()
                }

                val intent = Intent(this@BlockerAccessibilityService, BlockInterstitialActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(BlockInterstitialActivity.EXTRA_APP_NAME, appLabel)
                    putExtra(BlockInterstitialActivity.EXTRA_PACKAGE_NAME, pkg)
                    putExtra(BlockInterstitialActivity.EXTRA_REASON_TITLE, eval.reason?.label ?: "Paused by FocusFlow")
                    putExtra(BlockInterstitialActivity.EXTRA_REASON_DETAIL, eval.detailLabel)
                    putExtra(BlockInterstitialActivity.EXTRA_STRICT_MODE, prefs.strictModeEnabled)
                    putExtra(BlockInterstitialActivity.EXTRA_COOLDOWN_SEC, prefs.strictModeCooldownSeconds)
                    putExtra(BlockInterstitialActivity.EXTRA_FRICTION_MODE, prefs.frictionMode.name)
                }
                startActivity(intent)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun isSystemExemptPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "com.android.settings" ||
            pkg == "com.google.android.inputmethod.latin" ||
            pkg.contains("launcher") ||
            pkg == "android"
    }
}
