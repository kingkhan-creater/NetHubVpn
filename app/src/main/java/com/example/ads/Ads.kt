package com.example.ads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig

/**
 * Isolated Ad Integration Module (Ads.kt)
 *
 * Owner replacement guide:
 * 1. Debug builds automatically inject Google's official test banner unit ID via BuildConfig.AD_BANNER_UNIT_ID.
 * 2. Release builds read BANDWIDTHHUB_PROD_BANNER_AD_ID from the build environment / Secrets panel.
 * 3. Do NOT hardcode live production ad unit IDs in Kotlin source files.
 * 4. To bind a live AdMob / mediated SDK AdView, wire the SDK initialization inside initialize() and
 *    render the native AdView inside BannerSlot() when config.isConfigured && consentGranted.
 */

enum class AdPlacementScreen(val allowed: Boolean) {
    USAGE_ANALYTICS(allowed = true),
    NOTIFICATIONS_FEED(allowed = true),
    SPLASH(allowed = false),
    ONBOARDING(allowed = false),
    AUTHENTICATION(allowed = false),
    SHARING_CONSENT(allowed = false),
    DASHBOARD_SHARING_CONTROL(allowed = false),
    PAYOUT_WITHDRAW(allowed = false),
    SECURITY_SETTINGS(allowed = false),
    ERROR_DIALOG(allowed = false),
}

data class AdConfiguration(
    val bannerUnitId: String = BuildConfig.AD_BANNER_UNIT_ID,
    val isTestMode: Boolean = BuildConfig.IS_TEST_AD_MODE,
    val personalizedAdsConsent: Boolean = false,
) {
    val isConfigured: Boolean
        get() = bannerUnitId.isNotBlank()
}

sealed interface AdLoadState {
    data object Idle : AdLoadState
    data object TestModeReady : AdLoadState
    data object NoOpUnconfigured : AdLoadState
    data class Error(val reason: String) : AdLoadState
}

interface BandwidthHubAdService {
    fun initialize(consentGranted: Boolean): AdLoadState
    fun isPlacementAllowed(screen: AdPlacementScreen): Boolean
    fun currentConfig(): AdConfiguration
}

object BandwidthHubAds : BandwidthHubAdService {
    private var consentGranted: Boolean = false
    private var initialized: Boolean = false

    override fun initialize(consentGranted: Boolean): AdLoadState {
        this.consentGranted = consentGranted
        this.initialized = true
        val cfg = currentConfig()
        return when {
            !cfg.isConfigured -> AdLoadState.NoOpUnconfigured
            cfg.isTestMode -> AdLoadState.TestModeReady
            else -> AdLoadState.Idle
        }
    }

    override fun isPlacementAllowed(screen: AdPlacementScreen): Boolean = screen.allowed

    override fun currentConfig(): AdConfiguration = AdConfiguration(
        bannerUnitId = BuildConfig.AD_BANNER_UNIT_ID,
        isTestMode = BuildConfig.IS_TEST_AD_MODE,
        personalizedAdsConsent = consentGranted
    )

    /**
     * Non-intrusive, policy-compliant banner slot.
     * Never blocks core functionality if unconfigured or no-fill occurs.
     */
    @Composable
    fun BannerSlot(
        screen: AdPlacementScreen,
        personalizedConsent: Boolean,
        modifier: Modifier = Modifier,
    ) {
        if (!isPlacementAllowed(screen)) return
        val state = initialize(personalizedConsent)
        val config = currentConfig()

        // In release builds without a wired ad network ID, degrade cleanly to no-op (zero space).
        if (!config.isConfigured && !config.isTestMode) return

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("ad_banner_slot_${screen.name.lowercase()}"),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (config.isTestMode) "Sponsored Slot (Debug Test Ad)" else "Sponsored",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (state) {
                            AdLoadState.TestModeReady -> "Test Unit: ${config.bannerUnitId} • Non-intrusive mode"
                            AdLoadState.NoOpUnconfigured -> "Ad adapter idle until production unit configured"
                            else -> "Ad consent: ${if (personalizedConsent) "Personalized" else "Non-personalized"}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
