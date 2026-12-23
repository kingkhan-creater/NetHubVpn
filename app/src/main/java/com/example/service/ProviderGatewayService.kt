package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.UserPreferencesDataStore
import com.example.data.remote.BandwidthHubRepository
import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingSessionStatus
import com.example.domain.policy.SharingPolicyEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Compliant Android Foreground Service (foregroundServiceType="dataSync") for the
 * BandwidthHub Provider Gateway Prototype.
 *
 * - NOT a VpnService. Never creates a VPN interface or consumer VPN tunnel.
 * - Starts ONLY after explicit user opt-in consent and manual Start action.
 * - Displays a persistent, transparent notification with an instant Pause/Stop button.
 * - Enforces Wi-Fi only, battery threshold, charging-only, schedule, and daily data cap checks.
 */
class ProviderGatewayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    private var relayClient: RelayWebSocketClient? = null
    @Volatile
    private var latestRelayLabel: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSharingImmediately()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, buildNotification("Starting gateway heartbeat…"))
                startHeartbeatLoop()
            }
        }
        return START_STICKY
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        val repo = BandwidthHubRepository(applicationContext)
        val prefsStore = UserPreferencesDataStore(applicationContext)
        if (relayClient == null) {
            relayClient = RelayWebSocketClient(
                scope = serviceScope,
                onStatusChanged = { _, label ->
                    latestRelayLabel = label
                    updateNotification("$label • Tap Stop to pause")
                },
                onBytesForwarded = { ingress, egress, networkType ->
                    serviceScope.launch {
                        repo.recordHeartbeatAndUsage(ingress, egress, networkType)
                    }
                }
            )
        }
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                val uid = Firebase.auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    relayClient?.disconnect()
                    stopSelf()
                    break
                }
                val config = repo.observeSharingConfig(uid).firstOrNull() ?: SharingConfig(userId = uid)
                val consents = repo.observeConsents(uid).firstOrNull().orEmpty()
                val hasConsent = consents.any { it.sharingConsentAccepted && !it.revoked }
                val devices = repo.observeDevices(uid).firstOrNull().orEmpty()
                val currentDevice = devices.firstOrNull { it.id == repo.currentDeviceId() }
                val profile = repo.observeProfile(uid).firstOrNull()
                val prefs = prefsStore.preferencesFlow.firstOrNull()

                val netType = detectNetworkType(applicationContext)
                val (batteryPct, charging) = readBatteryState(applicationContext)
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val todayUsedBytes = currentDevice?.todayBytes ?: 0L

                val eval = SharingPolicyEngine.evaluateCanShare(
                    explicitConsentAccepted = hasConsent,
                    deviceRevoked = currentDevice?.revoked == true,
                    config = config,
                    networkType = netType,
                    batteryPercent = batteryPct,
                    charging = charging,
                    currentHour24 = hour,
                    todayUsedBytes = todayUsedBytes
                )

                if (!config.sharingEnabled || !eval.allowed) {
                    relayClient?.disconnect()
                    latestRelayLabel = null
                    val status = if (!hasConsent || currentDevice?.revoked == true) {
                        SharingSessionStatus.OFF
                    } else {
                        SharingSessionStatus.PAUSED
                    }
                    repo.updateSharingState(enabled = status == SharingSessionStatus.PAUSED, status = status, networkType = netType)
                    updateNotification(eval.blockingReason ?: "Sharing paused by provider policy.")
                    delay(HEARTBEAT_INTERVAL_MS)
                    continue
                }

                repo.updateSharingState(enabled = true, status = SharingSessionStatus.ACTIVE, networkType = netType)
                val relayUrl = prefs?.relayServerUrl.orEmpty()
                if (relayUrl.isNotBlank()) {
                    relayClient?.sync(
                        rawRelayUrl = relayUrl,
                        snapshot = RelayNodeSnapshot(
                            nodeId = repo.currentDeviceId(),
                            userId = uid,
                            consentActive = hasConsent,
                            sharingEnabled = config.sharingEnabled,
                            revoked = currentDevice?.revoked == true,
                            networkType = netType,
                            region = profile?.country?.ifBlank { "Global" } ?: "Global",
                            dailyCapBytes = config.dailyCapMb * 1024L * 1024L,
                            todayBytes = todayUsedBytes,
                        )
                    )
                    updateNotification(
                        "${latestRelayLabel ?: "Connecting to relay…"} • $netType • Tap Stop to pause"
                    )
                } else {
                    relayClient?.disconnect()
                    latestRelayLabel = null
                    updateNotification("Node ACTIVE on $netType • Set Relay URL in Sharing Settings for live tests")
                }
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private fun stopSharingImmediately() {
        heartbeatJob?.cancel()
        relayClient?.disconnect()
        latestRelayLabel = null
        serviceScope.launch {
            val repo = BandwidthHubRepository(applicationContext)
            repo.updateSharingState(
                enabled = false,
                status = SharingSessionStatus.OFF,
                networkType = detectNetworkType(applicationContext)
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        heartbeatJob?.cancel()
        relayClient?.disconnect()
        latestRelayLabel = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BandwidthHub Node Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active provider bandwidth sharing status with instant stop control."
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(statusText: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("BandwidthHub Node Sharing")
        .setContentText(statusText)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .addAction(
            android.R.drawable.ic_media_pause,
            "Stop Sharing",
            PendingIntent.getService(
                this,
                1,
                Intent(this, ProviderGatewayService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .build()

    companion object {
        const val CHANNEL_ID = "bandwidthhub_gateway_channel"
        const val NOTIFICATION_ID = 4091
        const val ACTION_START = "com.example.action.START_SHARING"
        const val ACTION_STOP = "com.example.action.STOP_SHARING"
        private const val HEARTBEAT_INTERVAL_MS = 15_000L

        fun start(context: Context) {
            val intent = Intent(context, ProviderGatewayService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ProviderGatewayService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun detectNetworkType(context: Context): String {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "Unknown"
            val network = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                else -> "Other"
            }
        }

        fun readBatteryState(context: Context): Pair<Int, Boolean> {
            val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 100
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (scale > 0 && level >= 0) (level * 100) / scale else 100
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return pct to charging
        }
    }
}
