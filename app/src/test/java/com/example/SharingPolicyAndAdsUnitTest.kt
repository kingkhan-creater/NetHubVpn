package com.example

import com.example.ads.AdLoadState
import com.example.ads.AdPlacementScreen
import com.example.ads.BandwidthHubAds
import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingSessionStatus
import com.example.domain.policy.SharingPolicyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharingPolicyAndAdsUnitTest {

    @Test
    fun `new sharing config defaults to OFF and mobile data disallowed`() {
        val defaults = SharingConfig()
        assertFalse(defaults.sharingEnabled)
        assertFalse(defaults.mobileDataAllowed)
        assertTrue(defaults.wifiOnly)
        assertEquals(SharingSessionStatus.OFF.name, defaults.sessionStatus)
    }

    @Test
    fun `policy engine blocks sharing when explicit consent is missing`() {
        val result = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = false,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true),
            networkType = "Wi-Fi",
            batteryPercent = 90,
            charging = true,
            currentHour24 = 12,
            todayUsedBytes = 0L
        )
        assertFalse(result.allowed)
        assertTrue(result.blockingReason?.contains("consent", ignoreCase = true) == true)
    }

    @Test
    fun `policy engine blocks sharing immediately when device is revoked or cap reached`() {
        val revokedResult = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = true,
            config = SharingConfig(sharingEnabled = true),
            networkType = "Wi-Fi",
            batteryPercent = 90,
            charging = true,
            currentHour24 = 12,
            todayUsedBytes = 0L
        )
        assertFalse(revokedResult.allowed)

        val capMb = 512L
        val capBytes = capMb * 1024L * 1024L
        val capResult = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true, dailyCapMb = capMb, pauseOnCapReached = true),
            networkType = "Wi-Fi",
            batteryPercent = 90,
            charging = true,
            currentHour24 = 12,
            todayUsedBytes = capBytes
        )
        assertFalse(capResult.allowed)
        assertTrue(capResult.blockingReason?.contains("cap", ignoreCase = true) == true)
    }

    @Test
    fun `policy engine enforces wifi-only, mobile data off, charging-only, and schedule bounds`() {
        val cellularBlocked = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true, wifiOnly = false, mobileDataAllowed = false),
            networkType = "Cellular",
            batteryPercent = 80,
            charging = false,
            currentHour24 = 14,
            todayUsedBytes = 0L
        )
        assertFalse(cellularBlocked.allowed)

        val lowBatteryBlocked = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true, pauseOnLowBattery = true),
            networkType = "Wi-Fi",
            batteryPercent = 15,
            charging = false,
            currentHour24 = 14,
            todayUsedBytes = 0L
        )
        assertFalse(lowBatteryBlocked.allowed)

        val outsideScheduleBlocked = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true, allowedStartHour = 9L, allowedEndHour = 17L),
            networkType = "Wi-Fi",
            batteryPercent = 90,
            charging = true,
            currentHour24 = 22,
            todayUsedBytes = 0L
        )
        assertFalse(outsideScheduleBlocked.allowed)

        val allowed = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = false,
            config = SharingConfig(sharingEnabled = true, allowedStartHour = 9L, allowedEndHour = 17L),
            networkType = "Wi-Fi",
            batteryPercent = 90,
            charging = true,
            currentHour24 = 12,
            todayUsedBytes = 1024L
        )
        assertTrue(allowed.allowed)
    }

    @Test
    fun `formatting and masking helpers protect payout destination and format minor units accurately`() {
        assertEquals("$12.05", SharingPolicyEngine.formatMinorCurrency(1205L, "USD"))
        assertEquals("****7890", SharingPolicyEngine.maskDestination("acct-1234-7890"))
        assertEquals("1.00 MB", SharingPolicyEngine.formatBytes(1024L * 1024L))
    }

    @Test
    fun `ads module enforces test mode in debug and blocks critical screens`() {
        val state = BandwidthHubAds.initialize(consentGranted = false)
        assertTrue(state is AdLoadState.TestModeReady)
        assertTrue(BandwidthHubAds.currentConfig().isTestMode)

        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.SHARING_CONSENT))
        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.DASHBOARD_SHARING_CONTROL))
        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.PAYOUT_WITHDRAW))
        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.AUTHENTICATION))
        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.SECURITY_SETTINGS))
        assertFalse(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.ERROR_DIALOG))

        assertTrue(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.USAGE_ANALYTICS))
        assertTrue(BandwidthHubAds.isPlacementAllowed(AdPlacementScreen.NOTIFICATIONS_FEED))
    }
}
