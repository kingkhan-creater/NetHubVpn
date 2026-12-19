package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SharingSessionStatus {
    OFF,
    STARTING,
    ACTIVE,
    PAUSED,
    ERROR;

    companion object {
        fun fromRaw(raw: String?): SharingSessionStatus =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

enum class DeviceConnectionState {
    ONLINE,
    PAUSED,
    OFFLINE,
    REVOKED;

    companion object {
        fun fromRaw(raw: String?): DeviceConnectionState =
            entries.firstOrNull { it.name == raw } ?: OFFLINE
    }
}

enum class DeviceHealthStatus {
    HEALTHY,
    CONSTRAINED,
    DEGRADED,
    REVOKED;

    companion object {
        fun fromRaw(raw: String?): DeviceHealthStatus =
            entries.firstOrNull { it.name == raw } ?: HEALTHY
    }
}

enum class PayoutStatus {
    PENDING_REVIEW,
    APPROVED,
    PAID,
    REJECTED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): PayoutStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_REVIEW
    }
}

@Keep
@IgnoreExtraProperties
data class ProviderProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val country: String = "Global",
    val role: String = "PROVIDER",
    val accountStatus: String = "ACTIVE",
    val referralCode: String = "",
    val ageConfirmed: Boolean = false,
    val emailVerified: Boolean = false,
    val deletionRequested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProviderConsent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val policyVersion: String = "v1.0.0",
    val termsAccepted: Boolean = false,
    val privacyAccepted: Boolean = false,
    val aupAccepted: Boolean = false,
    val sharingConsentAccepted: Boolean = false,
    val revoked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharingConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sharingEnabled: Boolean = false,
    val dailyCapMb: Long = 2048L,
    val weeklyCapMb: Long = 10240L,
    val monthlyCapMb: Long = 40960L,
    val maxBandwidthMbps: Long = 25L,
    val wifiOnly: Boolean = true,
    val mobileDataAllowed: Boolean = false,
    val chargingOnly: Boolean = false,
    val pauseOnLowBattery: Boolean = true,
    val pauseOnCapReached: Boolean = true,
    val allowedStartHour: Long = 0L,
    val allowedEndHour: Long = 23L,
    val sessionStatus: String = SharingSessionStatus.OFF.name,
    val consentVersion: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProviderDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val connectionState: String = DeviceConnectionState.OFFLINE.name,
    val agentVersion: String = "1.0.0-proto",
    val osVersion: String = "",
    val appVersion: String = "1.0.0",
    val networkType: String = "Unknown",
    val healthStatus: String = DeviceHealthStatus.HEALTHY.name,
    val deviceCapMb: Long = 2048L,
    val todayBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val revoked: Boolean = false,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UsageSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val ingressBytes: Long = 0L,
    val egressBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val estimatedCredits: Long = 0L,
    val settledCredits: Long = 0L,
    val settlementStatus: String = "ESTIMATED",
    val networkType: String = "Wi-Fi",
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletSummary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creditsBalance: Long = 0L,
    val pendingCredits: Long = 0L,
    val cashBalanceMinorUnits: Long = 0L,
    val currency: String = "USD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryType: String = "CREDIT_REWARD",
    val assetType: String = "CREDITS",
    val amountUnits: Long = 0L,
    val status: String = "PENDING",
    val referenceId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PayoutRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val idempotencyKey: String = "",
    val methodType: String = "",
    val maskedDestination: String = "",
    val amountMinorUnits: Long = 0L,
    val feeMinorUnits: Long = 0L,
    val netAmountMinorUnits: Long = 0L,
    val currency: String = "USD",
    val status: String = PayoutStatus.PENDING_REVIEW.name,
    val mode: String = "MANUAL_REVIEW_SANDBOX",
    val failureReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProviderNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "SYSTEM",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "GENERAL",
    val subject: String = "",
    val description: String = "",
    val attachmentLabel: String? = null,
    val status: String = "OPEN",
    val abuseReport: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val summary: String = "",
    val deviceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referredLabel: String = "",
    val status: String = "PENDING",
    val rewardCredits: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SystemPlatformConfig(
    @DocumentId val id: String = "",
    val minWithdrawalMinorUnits: Long = 1000L,
    val payoutFeeMinorUnits: Long = 50L,
    val currency: String = "USD",
    val creditRateNote: String = "Variable backend-configured rate based on verified eligible traffic, demand, and quality.",
    val latestPolicyVersion: String = "v1.0.0",
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class SharingPolicyEvaluation(
    val allowed: Boolean,
    val blockingReason: String? = null,
)
