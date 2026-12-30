package com.example.presentation.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedSharingSettingsEntity
import com.example.domain.model.SharingConfig
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.SectionCard
import kotlin.math.roundToLong

@Composable
fun SharingSettingsScreen(
    config: SharingConfig,
    cachedEntity: CachedSharingSettingsEntity?,
    relayServerUrl: String,
    busy: Boolean,
    onSaveSettings: (SharingConfig) -> Unit,
    onSaveRelayServerUrl: (String) -> Unit,
    onEmergencyStop: () -> Unit,
    onBack: () -> Unit,
) {
    var relayUrlInput by remember(relayServerUrl) { mutableStateOf(relayServerUrl) }
    var sharingEnabled by remember(config) { mutableStateOf(config.sharingEnabled) }
    var dailyCapMb by remember(config) { mutableFloatStateOf(config.dailyCapMb.toFloat().coerceIn(100f, 20000f)) }
    var weeklyCapMb by remember(config) { mutableFloatStateOf(config.weeklyCapMb.toFloat().coerceIn(500f, 100000f)) }
    var monthlyCapMb by remember(config) { mutableFloatStateOf(config.monthlyCapMb.toFloat().coerceIn(1000f, 300000f)) }
    var maxBandwidthMbps by remember(config) { mutableFloatStateOf(config.maxBandwidthMbps.toFloat().coerceIn(1f, 200f)) }
    var startHour by remember(config) { mutableFloatStateOf(config.allowedStartHour.toFloat().coerceIn(0f, 23f)) }
    var endHour by remember(config) { mutableFloatStateOf(config.allowedEndHour.toFloat().coerceIn(0f, 23f)) }

    var wifiOnly by remember(config) { mutableStateOf(config.wifiOnly) }
    var mobileDataAllowed by remember(config) { mutableStateOf(config.mobileDataAllowed) }
    var chargingOnly by remember(config) { mutableStateOf(config.chargingOnly) }
    var pauseOnLowBattery by remember(config) { mutableStateOf(config.pauseOnLowBattery) }
    var pauseOnCapReached by remember(config) { mutableStateOf(config.pauseOnCapReached) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Sharing Controls & Caps", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (cachedEntity?.pendingSync == true) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Offline changes pending server sync.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            SectionCard {
                Text("Session & Master Toggle", style = MaterialTheme.typography.titleMedium)
                SettingToggleRow(
                    title = "Enable Sharing",
                    subtitle = "Session state: ${config.sessionStatus}",
                    checked = sharingEnabled,
                    onCheckedChange = { sharingEnabled = it },
                    tag = "settings_enable_sharing_switch"
                )
                OutlinedButton(
                    onClick = onEmergencyStop,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_emergency_stop_button")
                ) {
                    Text("Emergency Stop Immediately")
                }
            }

            SectionCard {
                Text("Data & Bandwidth Caps", style = MaterialTheme.typography.titleMedium)

                Text("Daily Cap: ${dailyCapMb.roundToLong()} MB", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = dailyCapMb,
                    onValueChange = { dailyCapMb = it },
                    valueRange = 100f..20000f
                )

                Text("Weekly Cap: ${weeklyCapMb.roundToLong()} MB", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = weeklyCapMb,
                    onValueChange = { weeklyCapMb = it },
                    valueRange = 500f..100000f
                )

                Text("Monthly Cap: ${monthlyCapMb.roundToLong()} MB", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = monthlyCapMb,
                    onValueChange = { monthlyCapMb = it },
                    valueRange = 1000f..300000f
                )

                Text("Max Bandwidth: ${maxBandwidthMbps.roundToLong()} Mbps", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = maxBandwidthMbps,
                    onValueChange = { maxBandwidthMbps = it },
                    valueRange = 1f..200f
                )
            }

            SectionCard {
                Text("Schedule & Device Constraints", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Allowed Hours: ${startHour.toInt()}:00 – ${endHour.toInt()}:59",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f)
                Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f)

                SettingToggleRow(
                    title = "Wi-Fi Only",
                    subtitle = "Pause sharing when disconnected from Wi-Fi",
                    checked = wifiOnly,
                    onCheckedChange = {
                        wifiOnly = it
                        if (it) mobileDataAllowed = false
                    },
                    tag = "settings_wifi_only_switch"
                )
                SettingToggleRow(
                    title = "Allow Mobile Data",
                    subtitle = "Default OFF to prevent cellular overages",
                    checked = mobileDataAllowed,
                    onCheckedChange = {
                        mobileDataAllowed = it
                        if (it) wifiOnly = false
                    },
                    tag = "settings_mobile_data_switch"
                )
                SettingToggleRow(
                    title = "Charging Only",
                    subtitle = "Share only while connected to power",
                    checked = chargingOnly,
                    onCheckedChange = { chargingOnly = it },
                    tag = "settings_charging_only_switch"
                )
                SettingToggleRow(
                    title = "Auto-Pause on Low Battery",
                    subtitle = "Pause below 20% battery when unplugged",
                    checked = pauseOnLowBattery,
                    onCheckedChange = { pauseOnLowBattery = it },
                    tag = "settings_low_battery_switch"
                )
                SettingToggleRow(
                    title = "Auto-Pause on Data Cap",
                    subtitle = "Stop forwarding when daily MB cap is reached",
                    checked = pauseOnCapReached,
                    onCheckedChange = { pauseOnCapReached = it },
                    tag = "settings_cap_pause_switch"
                )
            }

            SectionCard {
                Text("Live Relay Gateway (Auto-Connected)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Automatic setup: users do not need to type anything. When consent is accepted and sharing is ON, the app connects automatically to the BandwidthHub relay (allowlist-only HTTPS: example.com, httpbin.org, jsonplaceholder.typicode.com).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = relayUrlInput,
                    onValueChange = { relayUrlInput = it },
                    label = { Text("Relay WebSocket URL (Optional Override)") },
                    placeholder = { Text(com.example.service.RelayWebSocketClient.DEFAULT_RELAY_URL) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relay_server_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            relayUrlInput = com.example.service.RelayWebSocketClient.DEFAULT_RELAY_URL
                            onSaveRelayServerUrl("")
                        },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_relay_url_button")
                    ) {
                        Text("Reset Default")
                    }
                    Button(
                        onClick = { onSaveRelayServerUrl(relayUrlInput) },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_relay_url_button")
                    ) {
                        Text("Save URL")
                    }
                }
            }

            Button(
                onClick = {
                    onSaveSettings(
                        config.copy(
                            sharingEnabled = sharingEnabled,
                            dailyCapMb = dailyCapMb.roundToLong(),
                            weeklyCapMb = weeklyCapMb.roundToLong(),
                            monthlyCapMb = monthlyCapMb.roundToLong(),
                            maxBandwidthMbps = maxBandwidthMbps.roundToLong(),
                            wifiOnly = wifiOnly,
                            mobileDataAllowed = mobileDataAllowed,
                            chargingOnly = chargingOnly,
                            pauseOnLowBattery = pauseOnLowBattery,
                            pauseOnCapReached = pauseOnCapReached,
                            allowedStartHour = startHour.roundToLong(),
                            allowedEndHour = endHour.roundToLong()
                        )
                    )
                },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_sharing_settings_button")
            ) {
                Text("Save & Sync Settings")
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
