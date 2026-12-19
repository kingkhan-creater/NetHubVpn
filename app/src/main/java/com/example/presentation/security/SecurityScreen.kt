package com.example.presentation.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProviderDevice
import com.example.domain.model.SecurityEvent
import com.example.domain.model.UiState
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.SectionCard
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SecurityScreen(
    devicesState: UiState<List<ProviderDevice>>,
    securityEventsState: UiState<List<SecurityEvent>>,
    busy: Boolean,
    onRevokeDevice: (String) -> Unit,
    onSignOutOtherSessions: () -> Unit,
    onReportCompromise: () -> Unit,
    onBack: () -> Unit,
) {
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Account & Node Security", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                Text("Authentication & 2FA Status", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Protected by Google Identity & Android Credential Manager. Password changes and 2-Step Verification are enforced through your Google Account security settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSignOutOtherSessions,
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("security_signout_others_button")
                    ) {
                        Text("Revoke Other Sessions")
                    }
                    OutlinedButton(
                        onClick = onReportCompromise,
                        enabled = !busy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("security_report_compromise_button")
                    ) {
                        Text("Report Compromise")
                    }
                }
            }

            Text("Active Devices / Nodes", style = MaterialTheme.typography.titleMedium)
            val devices = (devicesState as? UiState.Success)?.data.orEmpty()
            devices.forEach { dev ->
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(dev.deviceName, style = MaterialTheme.typography.titleSmall)
                        Text(dev.connectionState, style = MaterialTheme.typography.labelMedium)
                    }
                    if (!dev.revoked) {
                        OutlinedButton(
                            onClick = { onRevokeDevice(dev.id) },
                            enabled = !busy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Revoke Node")
                        }
                    }
                }
            }

            Text("Recent Security Events", style = MaterialTheme.typography.titleMedium)
            when (securityEventsState) {
                is UiState.Loading -> LoadingStateBox("Loading security audit log…")
                is UiState.Error -> ErrorStateBox(securityEventsState.message)
                is UiState.Success -> {
                    val events = securityEventsState.data
                    if (events.isEmpty()) {
                        EmptyStateBox(
                            title = "No security alerts",
                            description = "Sign-ins, consent updates, and device revocations are audited here.",
                            icon = Icons.Default.Shield
                        )
                    } else {
                        events.forEach { ev ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(ev.eventType, style = MaterialTheme.typography.titleSmall)
                                    val ts = ev.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Now"
                                    Text(ts, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(ev.summary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
