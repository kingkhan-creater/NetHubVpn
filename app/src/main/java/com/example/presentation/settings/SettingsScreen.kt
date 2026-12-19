package com.example.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.BuildConfig
import com.example.data.local.AppThemeMode
import com.example.data.local.UserAppPreferences
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.PolicyDocumentDialog
import com.example.presentation.components.PolicyDocuments
import com.example.presentation.components.SectionCard

@Composable
fun SettingsScreen(
    prefs: UserAppPreferences,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetPushAlerts: (Boolean) -> Unit,
    onSetAdConsent: (Boolean) -> Unit,
    onSetDiagnostics: (Boolean) -> Unit,
    onOpenSharingSettings: () -> Unit,
    onBack: () -> Unit,
) {
    var policyDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "App Settings", onBack = onBack) }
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
                Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.name) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            SectionCard {
                Text("Language", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("en" to "English", "ur-Latn" to "Roman Urdu").forEach { (code, label) ->
                        FilterChip(
                            selected = prefs.languageCode == code,
                            onClick = { onSetLanguage(code) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            SectionCard {
                Text("Notification & Privacy Preferences", style = MaterialTheme.typography.titleMedium)
                PrefsToggle(
                    title = "Sharing & Payout Alerts",
                    subtitle = "Receive cap, reward settlement, and security alerts",
                    checked = prefs.pushAlertsEnabled,
                    onCheckedChange = onSetPushAlerts
                )
                PrefsToggle(
                    title = "Personalized Ads Consent",
                    subtitle = "If OFF, non-critical ad slots use non-personalized mode only",
                    checked = prefs.adPersonalizationConsent,
                    onCheckedChange = onSetAdConsent
                )
                PrefsToggle(
                    title = "Anonymous Diagnostics",
                    subtitle = "Crash & gateway latency health without traffic payloads",
                    checked = prefs.diagnosticsSharingEnabled,
                    onCheckedChange = onSetDiagnostics
                )
                TextButton(onClick = onOpenSharingSettings) {
                    Text("Configure Data Caps & Bandwidth Rules")
                }
            }

            SectionCard {
                Text("Legal & About", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "BandwidthHub Provider App • Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { policyDialog = PolicyDocuments.TERMS_TITLE to PolicyDocuments.TERMS_BODY }) { Text("Terms") }
                    TextButton(onClick = { policyDialog = PolicyDocuments.PRIVACY_TITLE to PolicyDocuments.PRIVACY_BODY }) { Text("Privacy") }
                    TextButton(onClick = { policyDialog = PolicyDocuments.AUP_TITLE to PolicyDocuments.AUP_BODY }) { Text("AUP") }
                }
            }
        }
    }

    policyDialog?.let { (t, b) ->
        PolicyDocumentDialog(title = t, content = b, onDismiss = { policyDialog = null })
    }
}

@Composable
private fun PrefsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
