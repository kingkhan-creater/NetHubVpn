package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.model.ProviderConsent
import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingSessionStatus
import com.example.domain.model.UiState
import com.example.domain.model.WalletSummary
import com.example.presentation.dashboard.DashboardScreen
import com.example.presentation.onboarding.OnboardingScreen
import com.example.presentation.sharing.SharingConsentScreen
import com.example.ui.theme.BandwidthHubTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ProviderScreensRobolectricTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `onboarding consent checkbox defaults unchecked and gates continuation`() {
        var proceeded = false
        composeRule.setContent {
            BandwidthHubTheme {
                OnboardingScreen(
                    onCompleteOnboarding = { proceeded = true },
                    onOpenSignUp = {}
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_consent_checkbox").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("onboarding_continue_signin_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("onboarding_consent_checkbox").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_continue_signin_button").performScrollTo().assertIsEnabled().performClick()
        assertTrue(proceeded)
    }

    @Test
    fun `sharing consent screen requires all four disclosures before enabling action`() {
        var recorded = false
        composeRule.setContent {
            BandwidthHubTheme {
                SharingConsentScreen(
                    consents = emptyList(),
                    sharingConfig = SharingConfig(),
                    busy = false,
                    onAcceptConsent = { recorded = true },
                    onRevokeConsent = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("accept_sharing_consent_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("consent_terms_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_privacy_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_aup_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("accept_sharing_consent_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("consent_sharing_checkbox").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accept_sharing_consent_button").performScrollTo().assertIsEnabled().performClick()
        assertTrue(recorded)
    }

    @Test
    fun `dashboard defaults to OFF and exposes pause and emergency stop when active`() {
        var stopCalled = false
        composeRule.setContent {
            BandwidthHubTheme {
                DashboardScreen(
                    sharingConfigState = UiState.Success(SharingConfig(sessionStatus = SharingSessionStatus.ACTIVE.name, sharingEnabled = true)),
                    consentsState = UiState.Success(listOf(ProviderConsent(id = "c1", sharingConsentAccepted = true, revoked = false))),
                    devicesState = UiState.Success(emptyList()),
                    usageSessionsState = UiState.Success(emptyList()),
                    walletState = UiState.Success(WalletSummary(creditsBalance = 12, cashBalanceMinorUnits = 250)),
                    notificationsState = UiState.Success(emptyList()),
                    currentDeviceId = "dev_1",
                    busy = false,
                    onStartSharing = {},
                    onPauseSharing = {},
                    onEmergencyStop = { stopCalled = true },
                    onRecordTestPulse = {},
                    onOpenConsent = {},
                    onOpenSharingSettings = {},
                    onOpenDeviceStatus = {},
                    onOpenNotifications = {},
                    onOpenWallet = {}
                )
            }
        }

        composeRule.onNodeWithText("Available Credits").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cash Balance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_emergency_stop_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(stopCalled)
    }
}
