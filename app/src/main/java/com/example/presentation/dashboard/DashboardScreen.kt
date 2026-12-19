package com.example.presentation.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.ProviderConsent
import com.example.domain.model.ProviderDevice
import com.example.domain.model.ProviderNotification
import com.example.domain.model.SharingConfig
import com.example.domain.model.SharingSessionStatus
import com.example.domain.model.UiState
import com.example.domain.model.UsageSession
import com.example.domain.model.WalletSummary
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.MetricTile
import com.example.presentation.components.SectionCard
import com.example.presentation.components.SharingStatusBadge
import com.example.service.ProviderGatewayService

@Composable
fun DashboardScreen(
    sharingConfigState: UiState<SharingConfig?>,
    consentsState: UiState<List<ProviderConsent>>,
    devicesState: UiState<List<ProviderDevice>>,
    usageSessionsState: UiState<List<UsageSession>>,
    walletState: UiState<WalletSummary?>,
    notificationsState: UiState<List<ProviderNotification>>,
    currentDeviceId: String,
    busy: Boolean,
    onStartSharing: () -> Unit,
    onPauseSharing: () -> Unit,
    onEmergencyStop: () -> Unit,
    onRecordTestPulse: () -> Unit,
    onOpenConsent: () -> Unit,
    onOpenSharingSettings: () -> Unit,
    onOpenDeviceStatus: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenWallet: () -> Unit,
) {
    val context = LocalContext.current
    var notificationDeniedNote by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationDeniedNote = !granted
        onStartSharing()
    }

    val config = (sharingConfigState as? UiState.Success)?.data ?: SharingConfig()
    val consents = (consentsState as? UiState.Success)?.data.orEmpty()
    val hasExplicitConsent = consents.any { it.sharingConsentAccepted && !it.revoked }
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val currentDevice = devices.firstOrNull { it.id == currentDeviceId }
    val sessions = (usageSessionsState as? UiState.Success)?.data.orEmpty()
    val wallet = (walletState as? UiState.Success)?.data ?: WalletSummary()
    val unreadCount = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0

    val sessionStatus = SharingSessionStatus.fromRaw(config.sessionStatus)
    val isActive = sessionStatus == SharingSessionStatus.ACTIVE || sessionStatus == SharingSessionStatus.STARTING

    val todayBytes = currentDevice?.todayBytes ?: 0L
    val totalVerifiedBytes = sessions.sumOf { it.totalBytes }.coerceAtLeast(currentDevice?.totalBytes ?: 0L)
    val estimatedCredits = sessions.sumOf { it.estimatedCredits }
    val capBytes = config.dailyCapMb * 1024L * 1024L
    val remainingBytes = (capBytes - todayBytes).coerceAtLeast(0L)
    val networkType = remember(isActive) { ProviderGatewayService.detectNetworkType(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        BandwidthHubTopBar(
            title = "BandwidthHub",
            actions = {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("dashboard_notifications_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = if (unreadCount > 0) "$unreadCount unread notifications" else "Notifications"
                    )
                }
            }
        )

        when (sharingConfigState) {
            is UiState.Loading -> LoadingStateBox("Syncing node state…")
            is UiState.Error -> ErrorStateBox(sharingConfigState.message)
            is UiState.Success -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Node Sharing Hero Control Card
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Provider Node Status", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (hasExplicitConsent) "Consent ${config.consentVersion.ifBlank { "v1.0.0" }} active"
                                    else "Sharing OFF by default • Consent required",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SharingStatusBadge(
                                status = sessionStatus,
                                modifier = Modifier.testTag("dashboard_status_badge")
                            )
                        }

                        if (!hasExplicitConsent) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Explicit Opt-In Required",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Review what traffic is allowed and grant revocable consent.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenConsent,
                                        modifier = Modifier.testTag("dashboard_review_consent_button")
                                    ) {
                                        Text("Review")
                                    }
                                }
                            }
                        }

                        if (notificationDeniedNote) {
                            Text(
                                text = "Notification permission denied. Persistent sharing indicator may be hidden by Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        Button(
                            onClick = {
                                if (isActive) {
                                    onPauseSharing()
                                } else {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onStartSharing()
                                    }
                                }
                            },
                            enabled = !busy,
                            colors = if (isActive) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("dashboard_toggle_sharing_button")
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isActive) "Pause Sharing" else "Start Sharing")
                        }

                        if (isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRecordTestPulse,
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_prototype_pulse_button")
                                ) {
                                    Text("Meter Pulse (Proto)")
                                }
                                OutlinedButton(
                                    onClick = onEmergencyStop,
                                    enabled = !busy,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_emergency_stop_button")
                                ) {
                                    Text("Emergency Stop")
                                }
                            }
                        }

                        Text(
                            text = "Note: Controlled Gateway Prototype — routes only allowlisted business test jobs. Earnings are variable and not guaranteed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Key Metrics Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Today Shared",
                            value = SharingPolicyEngine.formatBytes(todayBytes),
                            subtitle = "Cap left: ${SharingPolicyEngine.formatBytes(remainingBytes)}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Total Verified",
                            value = SharingPolicyEngine.formatBytes(totalVerifiedBytes),
                            subtitle = "Across ${devices.size} node(s)",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Available Credits",
                            value = "${wallet.creditsBalance}",
                            subtitle = "Est. pending: +$estimatedCredits",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Cash Balance",
                            value = SharingPolicyEngine.formatMinorCurrency(wallet.cashBalanceMinorUnits, wallet.currency),
                            subtitle = "Separate from credits",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Active Device & Network Health Card
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Node & Network Health", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onOpenDeviceStatus) {
                                Text("Details")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                label = "Device",
                                value = currentDevice?.deviceName ?: "Android Node",
                                subtitle = currentDevice?.connectionState ?: "OFFLINE",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Network",
                                value = networkType,
                                subtitle = if (config.wifiOnly) "Wi-Fi Only ON" else "Mobile Allowed",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Quick Controls Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSharingSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_sharing_settings_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Caps & Rules")
                        }
                        OutlinedButton(
                            onClick = onOpenWallet,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_wallet_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wallet")
                        }
                    }

                    // Recent Activity
                    Text("Recent Node Activity", style = MaterialTheme.typography.titleMedium)
                    val recentNotifs = (notificationsState as? UiState.Success)?.data.orEmpty().take(3)
                    if (recentNotifs.isEmpty()) {
                        EmptyStateBox(
                            title = "No recent events",
                            description = "Consent records, device heartbeats, and settlements appear here.",
                            icon = Icons.Default.VerifiedUser
                        )
                    } else {
                        recentNotifs.forEach { n ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                                    Text(n.category, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = n.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
