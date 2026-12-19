package com.example.domain.policy

import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingPolicyEvaluation
import java.util.Locale

object SharingPolicyEngine {

    const val POLICY_VERSION = "v1.0.0"

    fun evaluateCanShare(
        explicitConsentAccepted: Boolean,
        deviceRevoked: Boolean,
        config: SharingConfig,
        networkType: String,
        batteryPercent: Int,
        charging: Boolean,
        currentHour24: Int,
        todayUsedBytes: Long,
    ): SharingPolicyEvaluation {
        if (!explicitConsentAccepted) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Explicit sharing consent is required before enabling node sharing."
            )
        }
        if (deviceRevoked) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "This device has been revoked. Re-authorize it from Device Status."
            )
        }
        if (networkType == "Offline" || networkType == "Unknown") {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "No active internet connection detected."
            )
        }
        if (config.wifiOnly && networkType != "Wi-Fi") {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Wi-Fi only mode is enabled."
            )
        }
        if (!config.mobileDataAllowed && networkType == "Cellular") {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Mobile data sharing is disabled."
            )
        }
        if (config.chargingOnly && !charging) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Charging-only constraint is enabled."
            )
        }
        if (config.pauseOnLowBattery && batteryPercent in 1..19 && !charging) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Battery below 20% threshold."
            )
        }
        if (!isWithinAllowedHours(currentHour24, config.allowedStartHour.toInt(), config.allowedEndHour.toInt())) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Outside allowed sharing schedule (${config.allowedStartHour}:00–${config.allowedEndHour}:59)."
            )
        }
        val capBytes = config.dailyCapMb * 1024L * 1024L
        if (config.pauseOnCapReached && capBytes > 0L && todayUsedBytes >= capBytes) {
            return SharingPolicyEvaluation(
                allowed = false,
                blockingReason = "Paused: Daily data cap (${config.dailyCapMb} MB) reached."
            )
        }
        return SharingPolicyEvaluation(allowed = true)
    }

    fun isWithinAllowedHours(hour: Int, startHour: Int, endHour: Int): Boolean {
        val h = hour.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        return if (start <= end) {
            h in start..end
        } else {
            h >= start || h <= end
        }
    }

    fun calculateEstimatedCredits(totalBytes: Long): Long {
        if (totalBytes <= 0L) return 0L
        // Prototype estimate: 1 credit per 10 MB of verified traffic; final rate settled server-side
        val tenMb = 10L * 1024L * 1024L
        return (totalBytes / tenMb).coerceAtLeast(if (totalBytes >= 1024L * 1024L) 1L else 0L)
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatMinorCurrency(minorUnits: Long, currency: String = "USD"): String {
        val whole = minorUnits / 100
        val cents = kotlin.math.abs(minorUnits % 100)
        val symbol = if (currency.uppercase(Locale.US) == "USD") "$" else "$currency "
        return String.format(Locale.US, "%s%d.%02d", symbol, whole, cents)
    }

    fun maskDestination(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length <= 4) return "****"
        return "****" + trimmed.takeLast(4)
    }
}
