package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.service.PermissionStatusSnapshot
import com.example.ui.blocker.BlockInterstitialScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.FocusFlowTheme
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
}
