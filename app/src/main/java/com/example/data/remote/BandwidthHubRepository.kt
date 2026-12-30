package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.data.local.BandwidthHubDatabase
import com.example.data.local.CachedSharingSettingsEntity
import com.example.data.local.LocalTelemetryCacheEntity
import com.example.domain.model.DeviceConnectionState
import com.example.domain.model.DeviceHealthStatus
import com.example.domain.model.LedgerTransaction
import com.example.domain.model.PayoutRequest
import com.example.domain.model.PayoutStatus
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
import com.example.domain.model.UsageSession
import com.example.domain.model.WalletSummary
import com.example.domain.policy.SharingPolicyEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BandwidthHubRepository(
    private val db: FirebaseFirestore,
    private val localDb: BandwidthHubDatabase,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = BandwidthHubDatabase.getInstance(context.applicationContext)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun currentDeviceId(): String {
        val raw = "${Build.MANUFACTURER}_${Build.MODEL}_${Build.DEVICE}"
        val sanitized = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(48)
        return if (sanitized.isBlank()) "android_device_1" else "android_$sanitized"
    }

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun <T> safeSnapshotFlow(path: String, inner: () -> Flow<T>): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            inner().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeProfile(userId: String): Flow<ProviderProfile?> =
        safeSnapshotFlow("users/$userId") {
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(ProviderProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeConsents(userId: String): Flow<List<ProviderConsent>> =
        safeSnapshotFlow("users/$userId/consents") {
            db.collection("users").document(userId).collection("consents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProviderConsent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeSharingConfig(userId: String): Flow<SharingConfig?> =
        safeSnapshotFlow("users/$userId/sharingConfigs/current") {
            db.collection("users").document(userId)
                .collection("sharingConfigs").document("current")
                .snapshots()
                .map { snap -> snap.toObject(SharingConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeCachedSharingSettings(userId: String): Flow<CachedSharingSettingsEntity?> =
        localDb.sharingSettingsDao().observeByUser(userId)

    fun observeLocalTelemetry(userId: String): Flow<List<LocalTelemetryCacheEntity>> =
        localDb.localTelemetryDao().observeByUser(userId)

    fun observeDevices(userId: String): Flow<List<ProviderDevice>> =
        safeSnapshotFlow("users/$userId/devices") {
            db.collection("users").document(userId).collection("devices")
                .snapshots()
                .map { snap -> snap.toObjects(ProviderDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeUsageSessions(userId: String): Flow<List<UsageSession>> =
        safeSnapshotFlow("users/$userId/usageSessions") {
            db.collection("users").document(userId).collection("usageSessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(UsageSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeWalletSummary(userId: String): Flow<WalletSummary?> =
        safeSnapshotFlow("users/$userId/wallets/summary") {
            db.collection("users").document(userId).collection("wallets").document("summary")
                .snapshots()
                .map { snap -> snap.toObject(WalletSummary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeLedger(userId: String): Flow<List<LedgerTransaction>> =
        safeSnapshotFlow("users/$userId/ledger") {
            db.collection("users").document(userId).collection("ledger")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(LedgerTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observePayoutRequests(userId: String): Flow<List<PayoutRequest>> =
        safeSnapshotFlow("users/$userId/payoutRequests") {
            db.collection("users").document(userId).collection("payoutRequests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(PayoutRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeNotifications(userId: String): Flow<List<ProviderNotification>> =
        safeSnapshotFlow("users/$userId/notifications") {
            db.collection("users").document(userId).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProviderNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeSupportTickets(userId: String): Flow<List<SupportTicket>> =
        safeSnapshotFlow("users/$userId/supportTickets") {
            db.collection("users").document(userId).collection("supportTickets")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeSecurityEvents(userId: String): Flow<List<SecurityEvent>> =
        safeSnapshotFlow("users/$userId/securityEvents") {
            db.collection("users").document(userId).collection("securityEvents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(SecurityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeReferrals(userId: String): Flow<List<ReferralRecord>> =
        safeSnapshotFlow("users/$userId/referrals") {
            db.collection("users").document(userId).collection("referrals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    fun observeSystemConfig(): Flow<SystemPlatformConfig?> =
        safeSnapshotFlow("systemConfig/public") {
            db.collection("systemConfig").document("public")
                .snapshots()
                .map { snap -> snap.toObject(SystemPlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }

    suspend fun bootstrapProviderAccount(
        displayNameOverride: String? = null,
        country: String = "Global",
        ageConfirmed: Boolean = true,
    ): Result<Unit> {
        val current = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = current.uid
        val deviceId = currentDeviceId()
        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val safeName = (displayNameOverride?.takeIf { it.isNotBlank() }
                    ?: current.displayName?.takeIf { it.isNotBlank() }
                    ?: "Bandwidth Provider").take(100)
                val email = (current.email ?: "provider@bandwidthhub.local").take(200)
                val referralCode = "BH-${uid.take(6).uppercase(Locale.US)}"
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "email" to email,
                        "country" to country.take(80),
                        "role" to "PROVIDER",
                        "accountStatus" to "ACTIVE",
                        "referralCode" to referralCode,
                        "ageConfirmed" to ageConfirmed,
                        "emailVerified" to current.isEmailVerified,
                        "deletionRequested" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val configRef = userRef.collection("sharingConfigs").document("current")
            if (!configRef.get().await().exists()) {
                configRef.set(
                    mapOf(
                        "userId" to uid,
                        "sharingEnabled" to false,
                        "dailyCapMb" to 2048L,
                        "weeklyCapMb" to 10240L,
                        "monthlyCapMb" to 40960L,
                        "maxBandwidthMbps" to 25L,
                        "wifiOnly" to true,
                        "mobileDataAllowed" to false,
                        "chargingOnly" to false,
                        "pauseOnLowBattery" to true,
                        "pauseOnCapReached" to true,
                        "allowedStartHour" to 0L,
                        "allowedEndHour" to 23L,
                        "sessionStatus" to SharingSessionStatus.OFF.name,
                        "consentVersion" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                localDb.sharingSettingsDao().upsert(CachedSharingSettingsEntity(userId = uid))
            }

            val walletRef = userRef.collection("wallets").document("summary")
            if (!walletRef.get().await().exists()) {
                walletRef.set(
                    mapOf(
                        "userId" to uid,
                        "creditsBalance" to 0L,
                        "pendingCredits" to 0L,
                        "cashBalanceMinorUnits" to 0L,
                        "currency" to "USD",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val deviceRef = userRef.collection("devices").document(deviceId)
            val currentAppVersion = BuildConfig.VERSION_NAME
            val currentAgentVersion = "${BuildConfig.VERSION_NAME}-proto"
            val currentOsVersion = "Android ${Build.VERSION.RELEASE}"
            val deviceSnap = deviceRef.get().await()
            if (!deviceSnap.exists()) {
                val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100)
                deviceRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to deviceName.ifBlank { "Android Device" },
                        "connectionState" to DeviceConnectionState.OFFLINE.name,
                        "agentVersion" to currentAgentVersion,
                        "osVersion" to currentOsVersion,
                        "appVersion" to currentAppVersion,
                        "networkType" to "Wi-Fi",
                        "healthStatus" to DeviceHealthStatus.HEALTHY.name,
                        "deviceCapMb" to 2048L,
                        "todayBytes" to 0L,
                        "totalBytes" to 0L,
                        "revoked" to false,
                        "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                recordSecurityEventInternal(uid, "DEVICE_REGISTERED", "Registered device node $deviceName", deviceId)
                createNotificationInternal(
                    uid = uid,
                    category = "SECURITY",
                    title = "Device Node Registered",
                    body = "$deviceName was registered with sharing OFF by default."
                )
            } else if (deviceSnap.getBoolean("revoked") != true) {
                val storedApp = deviceSnap.getString("appVersion")
                val storedAgent = deviceSnap.getString("agentVersion")
                val storedOs = deviceSnap.getString("osVersion")
                if (storedApp != currentAppVersion || storedAgent != currentAgentVersion || storedOs != currentOsVersion) {
                    deviceRef.update(
                        mapOf(
                            "agentVersion" to currentAgentVersion,
                            "appVersion" to currentAppVersion,
                            "osVersion" to currentOsVersion,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun recordExplicitConsent(
        termsAccepted: Boolean,
        privacyAccepted: Boolean,
        aupAccepted: Boolean,
        sharingConsentAccepted: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/consents"
        return try {
            val uid = requireUserId()
            require(termsAccepted && privacyAccepted && aupAccepted && sharingConsentAccepted) {
                "All required policy disclosures and sharing consent checkboxes must be checked."
            }
            val deviceId = currentDeviceId()
            val consentId = "consent_${System.currentTimeMillis()}"
            path = "users/$uid/consents/$consentId"
            db.collection("users").document(uid).collection("consents").document(consentId).set(
                mapOf(
                    "userId" to uid,
                    "deviceId" to deviceId,
                    "policyVersion" to SharingPolicyEngine.POLICY_VERSION,
                    "termsAccepted" to true,
                    "privacyAccepted" to true,
                    "aupAccepted" to true,
                    "sharingConsentAccepted" to true,
                    "revoked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("users").document(uid).collection("sharingConfigs").document("current")
                .update(
                    mapOf(
                        "consentVersion" to SharingPolicyEngine.POLICY_VERSION,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            recordSecurityEventInternal(uid, "CONSENT_RECORDED", "Explicit sharing consent accepted (${SharingPolicyEngine.POLICY_VERSION})", deviceId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeConsentAndStopSharing(consentId: String): Result<Unit> {
        var path = "users/unknown/consents/$consentId"
        return try {
            val uid = requireUserId()
            val deviceId = currentDeviceId()
            if (consentId.isNotBlank()) {
                path = "users/$uid/consents/$consentId"
                db.collection("users").document(uid).collection("consents").document(consentId)
                    .update(mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
            updateSharingState(enabled = false, status = SharingSessionStatus.OFF)
            recordSecurityEventInternal(uid, "CONSENT_REVOKED", "Sharing consent revoked and forwarding stopped.", deviceId)
            createNotificationInternal(uid, "SHARING", "Sharing Stopped", "Consent revoked; node forwarding disabled immediately.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSharingSettings(config: SharingConfig): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cached = CachedSharingSettingsEntity(
            userId = uid,
            sharingEnabled = config.sharingEnabled,
            dailyCapMb = config.dailyCapMb.coerceIn(50L, 100_000L),
            weeklyCapMb = config.weeklyCapMb.coerceIn(100L, 500_000L),
            monthlyCapMb = config.monthlyCapMb.coerceIn(200L, 2_000_000L),
            maxBandwidthMbps = config.maxBandwidthMbps.coerceIn(1L, 500L),
            wifiOnly = config.wifiOnly,
            mobileDataAllowed = config.mobileDataAllowed,
            chargingOnly = config.chargingOnly,
            pauseOnLowBattery = config.pauseOnLowBattery,
            pauseOnCapReached = config.pauseOnCapReached,
            allowedStartHour = config.allowedStartHour.coerceIn(0L, 23L),
            allowedEndHour = config.allowedEndHour.coerceIn(0L, 23L),
            sessionStatus = config.sessionStatus,
            consentVersion = config.consentVersion,
            pendingSync = true,
            updatedAtMillis = System.currentTimeMillis()
        )
        localDb.sharingSettingsDao().upsert(cached)
        val path = "users/$uid/sharingConfigs/current"
        return try {
            db.collection("users").document(uid).collection("sharingConfigs").document("current")
                .update(
                    mapOf(
                        "sharingEnabled" to cached.sharingEnabled,
                        "dailyCapMb" to cached.dailyCapMb,
                        "weeklyCapMb" to cached.weeklyCapMb,
                        "monthlyCapMb" to cached.monthlyCapMb,
                        "maxBandwidthMbps" to cached.maxBandwidthMbps,
                        "wifiOnly" to cached.wifiOnly,
                        "mobileDataAllowed" to cached.mobileDataAllowed,
                        "chargingOnly" to cached.chargingOnly,
                        "pauseOnLowBattery" to cached.pauseOnLowBattery,
                        "pauseOnCapReached" to cached.pauseOnCapReached,
                        "allowedStartHour" to cached.allowedStartHour,
                        "allowedEndHour" to cached.allowedEndHour,
                        "sessionStatus" to cached.sessionStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            localDb.sharingSettingsDao().setPendingSync(uid, false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharingState(
        enabled: Boolean,
        status: SharingSessionStatus,
        networkType: String = "Wi-Fi",
    ): Result<Unit> {
        var path = "users/unknown/sharingConfigs/current"
        return try {
            val uid = requireUserId()
            val deviceId = currentDeviceId()
            path = "users/$uid/sharingConfigs/current"
            db.collection("users").document(uid).collection("sharingConfigs").document("current")
                .update(
                    mapOf(
                        "sharingEnabled" to enabled,
                        "sessionStatus" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val deviceConnection = when (status) {
                SharingSessionStatus.ACTIVE, SharingSessionStatus.STARTING -> DeviceConnectionState.ONLINE.name
                SharingSessionStatus.PAUSED -> DeviceConnectionState.PAUSED.name
                else -> DeviceConnectionState.OFFLINE.name
            }
            db.collection("users").document(uid).collection("devices").document(deviceId)
                .update(
                    mapOf(
                        "connectionState" to deviceConnection,
                        "networkType" to networkType,
                        "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val existingLocal = localDb.sharingSettingsDao().getByUser(uid)
            if (existingLocal != null) {
                localDb.sharingSettingsDao().upsert(
                    existingLocal.copy(
                        sharingEnabled = enabled,
                        sessionStatus = status.name,
                        pendingSync = false,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordHeartbeatAndUsage(
        ingressBytesDelta: Long,
        egressBytesDelta: Long,
        networkType: String,
    ): Result<Unit> {
        var path = "users/unknown/usageSessions"
        return try {
            val uid = requireUserId()
            val deviceId = currentDeviceId()
            val day = todayKey()
            val sessionId = "day_${day}_$deviceId"
            path = "users/$uid/usageSessions/$sessionId"

            val deltaTotal = ingressBytesDelta + egressBytesDelta
            val docRef = db.collection("users").document(uid).collection("usageSessions").document(sessionId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val estCredits = SharingPolicyEngine.calculateEstimatedCredits(deltaTotal)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceId" to deviceId,
                        "ingressBytes" to ingressBytesDelta,
                        "egressBytes" to egressBytesDelta,
                        "totalBytes" to deltaTotal,
                        "estimatedCredits" to estCredits,
                        "settledCredits" to 0L,
                        "settlementStatus" to "ESTIMATED",
                        "networkType" to networkType,
                        "dayKey" to day,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val prevIngress = snap.getLong("ingressBytes") ?: 0L
                val prevEgress = snap.getLong("egressBytes") ?: 0L
                val newIngress = prevIngress + ingressBytesDelta
                val newEgress = prevEgress + egressBytesDelta
                val newTotal = newIngress + newEgress
                val estCredits = SharingPolicyEngine.calculateEstimatedCredits(newTotal)
                docRef.update(
                    mapOf(
                        "ingressBytes" to newIngress,
                        "egressBytes" to newEgress,
                        "totalBytes" to newTotal,
                        "estimatedCredits" to estCredits,
                        "networkType" to networkType,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val devRef = db.collection("users").document(uid).collection("devices").document(deviceId)
            devRef.update(
                mapOf(
                    "todayBytes" to FieldValue.increment(deltaTotal),
                    "totalBytes" to FieldValue.increment(deltaTotal),
                    "networkType" to networkType,
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            localDb.localTelemetryDao().upsert(
                LocalTelemetryCacheEntity(
                    dayKey = day,
                    userId = uid,
                    ingressBytes = ingressBytesDelta,
                    egressBytes = egressBytesDelta,
                    totalBytes = deltaTotal,
                    estimatedCredits = SharingPolicyEngine.calculateEstimatedCredits(deltaTotal),
                    pendingSync = false
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDeviceCap(deviceId: String, capMb: Long): Result<Unit> {
        var path = "users/unknown/devices/$deviceId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/devices/$deviceId"
            db.collection("users").document(uid).collection("devices").document(deviceId)
                .update(
                    mapOf(
                        "deviceCapMb" to capMb.coerceIn(50L, 2_000_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeDevice(deviceId: String): Result<Unit> {
        var path = "users/unknown/devices/$deviceId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/devices/$deviceId"
            db.collection("users").document(uid).collection("devices").document(deviceId)
                .update(
                    mapOf(
                        "revoked" to true,
                        "connectionState" to DeviceConnectionState.REVOKED.name,
                        "healthStatus" to DeviceHealthStatus.REVOKED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (deviceId == currentDeviceId()) {
                updateSharingState(enabled = false, status = SharingSessionStatus.OFF)
            }
            recordSecurityEventInternal(uid, "DEVICE_REVOKED", "Revoked provider node $deviceId", deviceId)
            createNotificationInternal(uid, "SECURITY", "Device Revoked", "Device $deviceId was revoked and disconnected.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitPayoutRequest(
        methodType: String,
        rawDestination: String,
        amountMinorUnits: Long,
        feeMinorUnits: Long,
        currency: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): Result<Unit> {
        var path = "users/unknown/payoutRequests"
        return try {
            val uid = requireUserId()
            require(amountMinorUnits > feeMinorUnits) { "Withdrawal amount must exceed fee." }
            val masked = SharingPolicyEngine.maskDestination(rawDestination)
            val safeId = "pay_${idempotencyKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)}"
            path = "users/$uid/payoutRequests/$safeId"
            val docRef = db.collection("users").document(uid).collection("payoutRequests").document(safeId)
            if (docRef.get().await().exists()) {
                return Result.success(Unit) // Idempotent duplicate safely ignored
            }
            val net = amountMinorUnits - feeMinorUnits
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "idempotencyKey" to idempotencyKey.take(120),
                    "methodType" to methodType.take(50),
                    "maskedDestination" to masked,
                    "amountMinorUnits" to amountMinorUnits,
                    "feeMinorUnits" to feeMinorUnits,
                    "netAmountMinorUnits" to net,
                    "currency" to currency.take(3),
                    "status" to PayoutStatus.PENDING_REVIEW.name,
                    "mode" to "MANUAL_REVIEW_SANDBOX",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotificationInternal(
                uid,
                "PAYOUT",
                "Withdrawal Submitted (Manual Review)",
                "Request for ${SharingPolicyEngine.formatMinorCurrency(amountMinorUnits, currency)} submitted to manual review queue."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createSupportTicket(
        category: String,
        subject: String,
        description: String,
        attachmentLabel: String?,
        abuseReport: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/supportTickets"
        return try {
            val uid = requireUserId()
            require(subject.trim().length >= 3) { "Subject must be at least 3 characters." }
            require(description.trim().length >= 5) { "Description must be at least 5 characters." }
            val ticketId = "tkt_${System.currentTimeMillis()}"
            path = "users/$uid/supportTickets/$ticketId"
            val payload = mapOf(
                "userId" to uid,
                "category" to category.take(60),
                "subject" to subject.trim().take(140),
                "description" to description.trim().take(2000),
                "attachmentLabel" to attachmentLabel?.take(200),
                "status" to "OPEN",
                "abuseReport" to abuseReport,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid).collection("supportTickets").document(ticketId)
                .set(payload)
                .await()
            if (abuseReport) {
                recordSecurityEventInternal(uid, "ABUSE_REPORTED", "Abuse report submitted: ${subject.take(80)}", currentDeviceId())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(displayName: String, country: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            require(displayName.trim().isNotEmpty()) { "Display name cannot be empty." }
            require(country.trim().length >= 2) { "Country/region must be at least 2 characters." }
            path = "users/$uid"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "displayName" to displayName.trim().take(100),
                        "country" to country.trim().take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestAccountDeletion(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            updateSharingState(enabled = false, status = SharingSessionStatus.OFF)
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "deletionRequested" to true,
                        "accountStatus" to "DELETION_REQUESTED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            recordSecurityEventInternal(uid, "DELETION_REQUESTED", "Account deletion requested by provider.", currentDeviceId())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSecurityAction(eventType: String, summary: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            recordSecurityEventInternal(uid, eventType, summary, currentDeviceId())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/securityEvents")
            Result.failure(e)
        }
    }

    private suspend fun recordSecurityEventInternal(
        uid: String,
        eventType: String,
        summary: String,
        deviceId: String,
    ) {
        val eventId = "sec_${System.currentTimeMillis()}_${(100..999).random()}"
        db.collection("users").document(uid).collection("securityEvents").document(eventId)
            .set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType.take(60),
                    "summary" to summary.take(300),
                    "deviceId" to deviceId.take(128),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    private suspend fun createNotificationInternal(
        uid: String,
        category: String,
        title: String,
        body: String,
    ) {
        val notifId = "ntf_${System.currentTimeMillis()}_${(100..999).random()}"
        db.collection("users").document(uid).collection("notifications").document(notifId)
            .set(
                mapOf(
                    "userId" to uid,
                    "category" to category.take(50),
                    "title" to title.take(120),
                    "body" to body.take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }
}
