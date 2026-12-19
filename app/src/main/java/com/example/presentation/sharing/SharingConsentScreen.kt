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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import com.example.domain.model.ProviderConsent
import com.example.domain.model.SharingConfig
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.PolicyDocumentDialog
import com.example.presentation.components.PolicyDocuments
import com.example.presentation.components.SectionCard

@Composable
fun SharingConsentScreen(
    consents: List<ProviderConsent>,
    sharingConfig: SharingConfig,
    busy: Boolean,
    onAcceptConsent: () -> Unit,
    onRevokeConsent: (String) -> Unit,
    onBack: () -> Unit,
) {
    val activeConsent = consents.firstOrNull { it.sharingConsentAccepted && !it.revoked }

    var acceptTerms by remember { mutableStateOf(false) }
    var acceptPrivacy by remember { mutableStateOf(false) }
    var acceptAup by remember { mutableStateOf(false) }
    var acceptSharing by remember { mutableStateOf(false) }
    var policyDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Sharing Consent", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Informed Bandwidth Sharing Consent",
                style = MaterialTheme.typography.headlineMedium
            )

            SectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("What IS Shared", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "• Only policy-approved business requests routed through the BandwidthHub node agent.\n• Bounded by your caps: ${sharingConfig.dailyCapMb} MB/day, ${sharingConfig.maxBandwidthMbps} Mbps max, Wi-Fi Only = ${sharingConfig.wifiOnly}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.DoNotDisturb, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text("What Is NEVER Shared", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "• Your personal files, photos, contacts, SMS, or private app activity.\n• BandwidthHub is NOT a consumer VPN and never opens an unrestricted anonymous proxy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeConsent != null) {
                SectionCard {
                    Text("Active Consent Recorded", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Policy Version: ${activeConsent.policyVersion}\nDevice: ${activeConsent.deviceId}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = { onRevokeConsent(activeConsent.id) },
                        enabled = !busy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("revoke_consent_button")
                    ) {
                        Text("Revoke Consent & Stop Sharing")
                    }
                }
            } else {
                SectionCard {
                    Text("Confirm All Disclosures (${SharingPolicyEngine.POLICY_VERSION})", style = MaterialTheme.typography.titleSmall)

                    ConsentCheckRow(
                        checked = acceptTerms,
                        onCheckedChange = { acceptTerms = it },
                        label = "I accept the Terms of Service and confirm my ISP allows sharing.",
                        tag = "consent_terms_checkbox"
                    )
                    ConsentCheckRow(
                        checked = acceptPrivacy,
                        onCheckedChange = { acceptPrivacy = it },
                        label = "I accept the Privacy Policy and data minimization rules.",
                        tag = "consent_privacy_checkbox"
                    )
                    ConsentCheckRow(
                        checked = acceptAup,
                        onCheckedChange = { acceptAup = it },
                        label = "I accept the Acceptable Use Policy (approved business traffic only).",
                        tag = "consent_aup_checkbox"
                    )
                    ConsentCheckRow(
                        checked = acceptSharing,
                        onCheckedChange = { acceptSharing = it },
                        label = "I give explicit revocable consent to share unused capacity and know I can pause or stop anytime.",
                        tag = "consent_sharing_checkbox"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { policyDialog = PolicyDocuments.TERMS_TITLE to PolicyDocuments.TERMS_BODY }) { Text("Terms") }
                        TextButton(onClick = { policyDialog = PolicyDocuments.PRIVACY_TITLE to PolicyDocuments.PRIVACY_BODY }) { Text("Privacy") }
                        TextButton(onClick = { policyDialog = PolicyDocuments.AUP_TITLE to PolicyDocuments.AUP_BODY }) { Text("AUP") }
                    }
                }

                Button(
                    onClick = onAcceptConsent,
                    enabled = !busy && acceptTerms && acceptPrivacy && acceptAup && acceptSharing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("accept_sharing_consent_button")
                ) {
                    Text("Record Explicit Consent")
                }
            }
        }
    }

    policyDialog?.let { (t, b) ->
        PolicyDocumentDialog(title = t, content = b, onDismiss = { policyDialog = null })
    }
}

@Composable
private fun ConsentCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
