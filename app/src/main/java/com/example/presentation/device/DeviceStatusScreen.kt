package com.example.presentation.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProviderDevice
import com.example.domain.model.UiState
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.MetricTile
import com.example.presentation.components.SectionCard
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DeviceStatusScreen(
    devicesState: UiState<List<ProviderDevice>>,
    currentDeviceId: String,
    busy: Boolean,
    onUpdateDeviceCap: (String, Long) -> Unit,
    onRevokeDevice: (String) -> Unit,
    onBack: () -> Unit,
) {
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Device & Node Status", onBack = onBack) }
    ) { innerPadding ->
        when (devicesState) {
            is UiState.Loading -> LoadingStateBox("Loading registered nodes…")
            is UiState.Error -> ErrorStateBox(devicesState.message)
            is UiState.Success -> {
                val devices = devicesState.data
                val unknownDevices = devices.filter { it.id != currentDeviceId && !it.revoked }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (unknownDevices.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "${unknownDevices.size} other active node(s) detected on this account. Revoke any unrecognized device below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (devices.isEmpty()) {
                        EmptyStateBox(
                            title = "No devices registered",
                            description = "Sign in to register this device node.",
                            icon = Icons.Default.Devices
                        )
                    } else {
                        devices.forEach { device ->
                            var capInput by remember(device.id, device.deviceCapMb) {
                                mutableStateOf(device.deviceCapMb.toString())
                            }
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = device.deviceName + if (device.id == currentDeviceId) " (This Device)" else "",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "State: ${device.connectionState} • Health: ${device.healthStatus}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricTile(
                                        label = "Agent / App",
                                        value = device.agentVersion,
                                        subtitle = "App ${device.appVersion}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricTile(
                                        label = "OS / Network",
                                        value = device.osVersion,
                                        subtitle = device.networkType,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                val hb = device.lastHeartbeatAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending"
                                Text(
                                    text = "Last Heartbeat: $hb • Today: ${SharingPolicyEngine.formatBytes(device.todayBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = capInput,
                                        onValueChange = { capInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Device Cap (MB)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            capInput.toLongOrNull()?.let { onUpdateDeviceCap(device.id, it) }
                                        },
                                        enabled = !busy
                                    ) {
                                        Text("Set Cap")
                                    }
                                }

                                if (!device.revoked) {
                                    OutlinedButton(
                                        onClick = { onRevokeDevice(device.id) },
                                        enabled = !busy,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("revoke_device_${device.id}")
                                    ) {
                                        Text("Revoke Device Access")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
