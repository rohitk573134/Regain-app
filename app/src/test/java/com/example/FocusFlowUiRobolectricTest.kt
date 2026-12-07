package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.AppCategory
import com.example.data.local.entity.FocusSessionMode
import com.example.data.local.entity.UsageSnapshotEntity
import com.example.data.repository.FocusFlowRepository
import com.example.domain.AmbientSoundscape
import com.example.domain.AppCatalogHelper
import com.example.domain.FrictionMode
import com.example.domain.HourlyUsageBucket
import com.example.domain.MathChallenge
import com.example.service.PermissionStatusSnapshot
import com.example.ui.MainUiState
import com.example.ui.blocker.BlockInterstitialScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProtectScreen
import com.example.ui.screens.StudyModeFilter
import com.example.ui.screens.StudyModeScreen
import com.example.ui.theme.FocusFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class FocusFlowUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `onboarding screen displays goals and triggers completion callback`() {
        var completed = false
        composeTestRule.setContent {
            FocusFlowTheme {
                OnboardingScreen(
                    permissions = PermissionStatusSnapshot(),
                    onFinishOnboarding = { _, _ -> completed = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome to FocusFlow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_finish_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(completed)
    }

    @Test
    fun `block interstitial screen shows blocked app name and return home action`() {
        var returnedHome = false
        composeTestRule.setContent {
            FocusFlowTheme {
                BlockInterstitialScreen(
                    blockedAppName = "VideoStream",
                    reasonTitle = "Daily Limit Reached",
                    reasonDetail = "Daily limit (30m) reached",
                    strictModeEnabled = false,
                    cooldownSeconds = 5,
                    onReturnHome = { returnedHome = true },
                    onOpenFocusFlow = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("VideoStream is paused").assertIsDisplayed()
        composeTestRule.onNodeWithTag("interstitial_return_home")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(returnedHome)
    }

    @Test
    fun `block interstitial intention typing friction enables 5-min grace pass`() {
        var graceGranted = false
        composeTestRule.setContent {
            FocusFlowTheme {
                BlockInterstitialScreen(
                    blockedAppName = "SocialGram",
                    reasonTitle = "App Blocked",
                    reasonDetail = "Paused intentionally",
                    strictModeEnabled = false,
                    cooldownSeconds = 5,
                    frictionMode = FrictionMode.TYPE_INTENTION,
                    initialIntentionPhrase = "stay mindful",
                    onReturnHome = {},
                    onOpenFocusFlow = {},
                    onGrantGracePass = { graceGranted = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("interstitial_grace_pass").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("friction_challenge_input").performTextInput("stay mindful")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("interstitial_grace_pass")
            .assertIsEnabled()
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(graceGranted)
    }

    @Test
    fun `block interstitial math friction enables grace pass on correct answer`() {
        var graceGranted = false
        composeTestRule.setContent {
            FocusFlowTheme {
                BlockInterstitialScreen(
                    blockedAppName = "VideoStream",
                    reasonTitle = "App Blocked",
                    reasonDetail = "Paused intentionally",
                    strictModeEnabled = false,
                    cooldownSeconds = 5,
                    frictionMode = FrictionMode.MATH,
                    initialMathChallenge = MathChallenge("14 + 9 = ?", 23),
                    onReturnHome = {},
                    onOpenFocusFlow = {},
                    onGrantGracePass = { graceGranted = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Mindful check: 14 + 9 = ?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("friction_challenge_input").performTextInput("23")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("interstitial_grace_pass")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(graceGranted)
    }

    @Test
    fun `insights screen displays hourly heatmap and opens inline quick-limit sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = FocusFlowRepository.todayDateKey()
        val mockState = MainUiState(
            permissions = PermissionStatusSnapshot(usageAccessGranted = true),
            todayUsage = listOf(
                UsageSnapshotEntity(today, "com.social.gram", "SocialGram", 48, 12, AppCategory.SOCIAL.name)
            ),
            weekUsage = listOf(
                UsageSnapshotEntity(today, "com.social.gram", "SocialGram", 48, 12, AppCategory.SOCIAL.name)
            ),
            hourlyUsage = listOf(HourlyUsageBucket(20, 32))
        )
        var savedLimitPkg: String? = null

        composeTestRule.setContent {
            FocusFlowTheme {
                InsightsScreen(
                    uiState = mockState,
                    catalogHelper = AppCatalogHelper(context),
                    onRefreshUsage = {},
                    onOpenAppLimits = {},
                    onSetAppDailyLimit = { app, _, _ -> savedLimitPkg = app.packageName }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("insights_hourly_heatmap_card"))
        composeTestRule.onNodeWithTag("insights_hourly_heatmap_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("insights_app_row_com.social.gram"))
        composeTestRule.onNodeWithTag("insights_app_row_com.social.gram").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("insights_quick_limit_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_sheet_save_limit").performClick()
        composeTestRule.waitForIdle()
        assertEquals("com.social.gram", savedLimitPkg)
    }

    @Test
    fun `focus screen supports multi-round pomodoro selection and ambient soundscapes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var startedRounds = 0
        var chosenSound: AmbientSoundscape? = null

        composeTestRule.setContent {
            FocusFlowTheme {
                FocusScreen(
                    uiState = MainUiState(),
                    catalogHelper = AppCatalogHelper(context),
                    onStartSession = { _, _, _, _, rounds, _ -> startedRounds = rounds },
                    onPauseTimer = {},
                    onResumeTimer = {},
                    onStopTimer = {},
                    onSkipBreak = {},
                    onToggleAllowedInFocus = { _, _ -> },
                    onSelectAmbientSound = { chosenSound = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("focus_rounds_6")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("focus_start_button")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("focus_list")
            .performScrollToNode(hasTestTag("focus_ambient_card"))
        composeTestRule.onNodeWithTag("ambient_chip_rain")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(6, startedRounds)
        assertEquals(AmbientSoundscape.RAIN, chosenSound)
    }

    @Test
    fun `focus screen supports stopwatch mode and subject tag selection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var startedMode: FocusSessionMode? = null
        var startedSubject: String? = null

        composeTestRule.setContent {
            FocusFlowTheme {
                FocusScreen(
                    uiState = MainUiState(),
                    catalogHelper = AppCatalogHelper(context),
                    onStartSession = { _, _, mode, goalLabel, _, _ ->
                        startedMode = mode
                        startedSubject = goalLabel
                    },
                    onPauseTimer = {},
                    onResumeTimer = {},
                    onStopTimer = {},
                    onSkipBreak = {},
                    onToggleAllowedInFocus = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("focus_mode_stopwatch").performClick()
        composeTestRule.onNodeWithTag("focus_subject_coding")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("focus_start_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(FocusSessionMode.STOPWATCH, startedMode)
        assertEquals("Coding", startedSubject)
    }

    @Test
    fun `protect screen renders and toggles youtube shorts and instagram reels shields`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var ytShortsToggledTo: Boolean? = null
        var igReelsToggledTo: Boolean? = null

        composeTestRule.setContent {
            FocusFlowTheme {
                ProtectScreen(
                    uiState = MainUiState(),
                    catalogHelper = AppCatalogHelper(context),
                    isRelaxingLocked = { false },
                    onVerifyStrictPin = { true },
                    onToggleYoutubeShorts = { ytShortsToggledTo = it },
                    onToggleInstagramReels = { igReelsToggledTo = it },
                    onToggleBlocked = { _, _ -> },
                    onSetTempBlock = { _, _ -> },
                    onSetDailyLimit = { _, _, _ -> },
                    onToggleAllowedInFocus = { _, _ -> },
                    onToggleProductive = { _, _ -> },
                    onSaveSchedule = {},
                    onToggleSchedule = { _, _ -> },
                    onDeleteSchedule = {},
                    onRequestStartVpn = {},
                    onStopVpn = {},
                    onAddWebsiteRule = { _, _ -> },
                    onToggleWebsiteRule = { _, _, _ -> },
                    onDeleteWebsiteRule = {},
                    onToggleNotificationBatching = {},
                    onClearNotifications = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shield_youtube_shorts")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("shield_instagram_reels")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(false, ytShortsToggledTo)
        assertEquals(false, igReelsToggledTo)
    }

    @Test
    fun `study mode screen renders channel chips and encodes youtube lecture search url`() {
        val encodedUrl = StudyModeFilter.buildYoutubeSearchUrl("MIT OpenCourseWare")
        assertTrue(encodedUrl.startsWith("https://m.youtube.com/results?search_query="))
        assertTrue(encodedUrl.contains("MIT%20OpenCourseWare"))

        var backedOut = false
        composeTestRule.setContent {
            FocusFlowTheme {
                StudyModeScreen(
                    uiState = MainUiState(),
                    onAddChannel = {},
                    onRemoveChannel = {},
                    onBack = { backedOut = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("YouTube Study Mode").assertIsDisplayed()
        composeTestRule.onNodeWithTag("study_channel_Khan Academy").performClick()
        composeTestRule.onNodeWithTag("study_mode_back").performClick()
        composeTestRule.waitForIdle()
        assertTrue(backedOut)
    }
}
