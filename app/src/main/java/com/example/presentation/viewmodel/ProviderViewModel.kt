package com.example.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedSharingSettingsEntity
import com.example.data.local.UserAppPreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.remote.BandwidthHubRepository
import com.example.domain.model.LedgerTransaction
import com.example.domain.model.PayoutRequest
import com.example.domain.model.ProviderConsent
import com.example.domain.model.ProviderDevice
import com.example.domain.model.ProviderNotification
import com.example.domain.model.ProviderProfile
import com.example.domain.model.ReferralRecord
import com.example.domain.model.SecurityEvent
import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingSessionStatus
import com.example.domain.model.SupportTicket
import com.example.domain.model.SystemPlatformConfig
import com.example.domain.model.UiState
import com.example.domain.model.UsageSession
import com.example.domain.model.WalletSummary
import com.example.domain.policy.SharingPolicyEngine
import com.example.service.ProviderGatewayService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class ActionFeedback(
    val message: String,
    val isError: Boolean = false,
)

class ProviderViewModel(
    private val repository: BandwidthHubRepository,
    private val prefsStore: UserPreferencesDataStore,
    val currentUserId: String,
) : ViewModel() {

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.bootstrapProviderAccount()
        }
    }

    private fun <T> Flow<T>.toUiState(errorLabel: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<ProviderProfile?>> =
        repository.observeProfile(currentUserId).toUiState("Failed to load profile")

    val consentsState: StateFlow<UiState<List<ProviderConsent>>> =
        repository.observeConsents(currentUserId).toUiState("Failed to load consent history")

    val sharingConfigState: StateFlow<UiState<SharingConfig?>> =
        repository.observeSharingConfig(currentUserId).toUiState("Failed to load sharing config")

    val cachedSharingSettings: StateFlow<CachedSharingSettingsEntity?> =
        repository.observeCachedSharingSettings(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val devicesState: StateFlow<UiState<List<ProviderDevice>>> =
        repository.observeDevices(currentUserId).toUiState("Failed to load devices")

    val usageSessionsState: StateFlow<UiState<List<UsageSession>>> =
        repository.observeUsageSessions(currentUserId).toUiState("Failed to load usage")

    val walletSummaryState: StateFlow<UiState<WalletSummary?>> =
        repository.observeWalletSummary(currentUserId).toUiState("Failed to load wallet")

    val ledgerState: StateFlow<UiState<List<LedgerTransaction>>> =
        repository.observeLedger(currentUserId).toUiState("Failed to load ledger")

    val payoutRequestsState: StateFlow<UiState<List<PayoutRequest>>> =
        repository.observePayoutRequests(currentUserId).toUiState("Failed to load payouts")

    val notificationsState: StateFlow<UiState<List<ProviderNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("Failed to load notifications")

    val supportTicketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeSupportTickets(currentUserId).toUiState("Failed to load tickets")

    val securityEventsState: StateFlow<UiState<List<SecurityEvent>>> =
        repository.observeSecurityEvents(currentUserId).toUiState("Failed to load security events")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeReferrals(currentUserId).toUiState("Failed to load referrals")

    val systemConfigState: StateFlow<UiState<SystemPlatformConfig?>> =
        repository.observeSystemConfig().toUiState("Failed to load platform config")

    val appPreferences: StateFlow<UserAppPreferences> =
        prefsStore.preferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserAppPreferences()
        )

    fun currentDeviceId(): String = repository.currentDeviceId()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun recordExplicitConsent(
        termsAccepted: Boolean,
        privacyAccepted: Boolean,
        aupAccepted: Boolean,
        sharingConsentAccepted: Boolean,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.recordExplicitConsent(
                termsAccepted, privacyAccepted, aupAccepted, sharingConsentAccepted
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Consent recorded (${SharingPolicyEngine.POLICY_VERSION}). You may now start sharing.")
                onSuccess()
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to record consent", isError = true)
            }
        }
    }

    fun revokeConsent(context: Context, consentId: String) {
        viewModelScope.launch {
            _busy.value = true
            ProviderGatewayService.stop(context)
            val res = repository.revokeConsentAndStopSharing(consentId)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Consent revoked and sharing stopped.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to revoke consent", isError = true)
            }
        }
    }

    fun startSharing(
        context: Context,
        config: SharingConfig,
        hasExplicitConsent: Boolean,
        currentDevice: ProviderDevice?,
        onNeedConsent: () -> Unit,
    ) {
        if (!hasExplicitConsent) {
            onNeedConsent()
            return
        }
        val netType = ProviderGatewayService.detectNetworkType(context)
        val (batteryPct, charging) = ProviderGatewayService.readBatteryState(context)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val eval = SharingPolicyEngine.evaluateCanShare(
            explicitConsentAccepted = true,
            deviceRevoked = currentDevice?.revoked == true,
            config = config,
            networkType = netType,
            batteryPercent = batteryPct,
            charging = charging,
            currentHour24 = hour,
            todayUsedBytes = currentDevice?.todayBytes ?: 0L
        )
        if (!eval.allowed) {
            _feedback.value = ActionFeedback(eval.blockingReason ?: "Sharing blocked by policy.", isError = true)
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateSharingState(
                enabled = true,
                status = SharingSessionStatus.ACTIVE,
                networkType = netType
            )
            _busy.value = false
            res.onSuccess {
                ProviderGatewayService.start(context)
                _feedback.value = ActionFeedback("Node sharing active on $netType (Prototype controlled mode).")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to start sharing", isError = true)
            }
        }
    }

    fun pauseOrStopSharing(context: Context, pauseOnly: Boolean = true) {
        viewModelScope.launch {
            _busy.value = true
            ProviderGatewayService.stop(context)
            val targetStatus = if (pauseOnly) SharingSessionStatus.PAUSED else SharingSessionStatus.OFF
            val netType = ProviderGatewayService.detectNetworkType(context)
            val res = repository.updateSharingState(
                enabled = false,
                status = targetStatus,
                networkType = netType
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback(if (pauseOnly) "Sharing paused immediately." else "Emergency stop complete. Forwarding disabled.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to stop sharing", isError = true)
            }
        }
    }

    fun saveSharingSettings(config: SharingConfig) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveSharingSettings(config)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Sharing settings saved and synced.")
            }.onFailure {
                _feedback.value = ActionFeedback(
                    "Saved locally (sync pending while offline): ${it.message ?: "Network unavailable"}",
                    isError = true
                )
            }
        }
    }

    fun saveRelayServerUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            val defaultUrl = com.example.service.RelayWebSocketClient.DEFAULT_RELAY_URL
            viewModelScope.launch {
                prefsStore.setRelayServerUrl(defaultUrl)
                _feedback.value = ActionFeedback("Relay reset to default: $defaultUrl")
            }
            return
        }
        val normalized = com.example.service.RelayWebSocketClient.normalizeRelayUrl(trimmed)
        if (normalized == null) {
            _feedback.value = ActionFeedback("Invalid relay URL. Use wss://your-host/ws/node (or ws:// on local debug).", isError = true)
            return
        }
        viewModelScope.launch {
            prefsStore.setRelayServerUrl(normalized)
            _feedback.value = ActionFeedback("Relay URL saved: $normalized")
        }
    }

    fun recordVerifiedTestPulse(context: Context) {
        viewModelScope.launch {
            _busy.value = true
            val netType = ProviderGatewayService.detectNetworkType(context)
            val res = repository.recordHeartbeatAndUsage(
                ingressBytesDelta = 512L * 1024L,
                egressBytesDelta = 1536L * 1024L,
                networkType = netType
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Prototype metering pulse (2.00 MB) recorded as ESTIMATED.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to record pulse", isError = true)
            }
        }
    }

    fun updateDeviceCap(deviceId: String, capMb: Long) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateDeviceCap(deviceId, capMb)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Device cap updated to $capMb MB.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to update device cap", isError = true)
            }
        }
    }

    fun revokeDevice(context: Context, deviceId: String) {
        viewModelScope.launch {
            _busy.value = true
            if (deviceId == repository.currentDeviceId()) {
                ProviderGatewayService.stop(context)
            }
            val res = repository.revokeDevice(deviceId)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Device revoked and disconnected.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to revoke device", isError = true)
            }
        }
    }

    fun submitPayoutRequest(
        methodType: String,
        rawDestination: String,
        amountMinorUnits: Long,
        feeMinorUnits: Long,
        currency: String,
        idempotencyKey: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.submitPayoutRequest(
                methodType, rawDestination, amountMinorUnits, feeMinorUnits, currency, idempotencyKey
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Withdrawal request submitted (Manual Review / Sandbox Mode).")
                onSuccess()
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Withdrawal submission failed", isError = true)
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun createSupportTicket(
        category: String,
        subject: String,
        description: String,
        attachmentLabel: String?,
        abuseReport: Boolean,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.createSupportTicket(category, subject, description, attachmentLabel, abuseReport)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Ticket submitted. Reference saved in your history.")
                onSuccess()
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to submit ticket", isError = true)
            }
        }
    }

    fun updateProfile(displayName: String, country: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateProfileFields(displayName, country)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Profile updated.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Profile update failed", isError = true)
            }
        }
    }

    fun requestDeletion(context: Context) {
        viewModelScope.launch {
            _busy.value = true
            ProviderGatewayService.stop(context)
            val res = repository.requestAccountDeletion()
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Account deletion request recorded; sharing disabled.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to submit deletion request", isError = true)
            }
        }
    }

    fun recordSecurityAction(eventType: String, summary: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.recordSecurityAction(eventType, summary)
            _busy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Security event logged.")
            }.onFailure {
                _feedback.value = ActionFeedback(it.message ?: "Failed to record security event", isError = true)
            }
        }
    }
}
