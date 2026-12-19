package com.example.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.presentation.components.PolicyDocumentDialog
import com.example.presentation.components.PolicyDocuments
import com.example.presentation.components.SectionCard

@Composable
fun OnboardingScreen(
    onCompleteOnboarding: () -> Unit,
    onOpenSignUp: () -> Unit,
) {
    var acknowledgedDisclosures by remember { mutableStateOf(false) }
    var dialogDoc by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Welcome to BandwidthHub",
            style = MaterialTheme.typography.headlineLarge
        )
        Text(
            text = "Share unused internet capacity voluntarily on your own schedule. Sharing starts OFF by default and is never a consumer VPN.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OnboardingPointCard(
            icon = Icons.Default.Router,
            title = "What Traffic Is Processed",
            body = "Only vetted business requests (public web research, price checks, ad verification, regional QA) approved by our policy engine."
        )
        OnboardingPointCard(
            icon = Icons.Default.Lock,
            title = "What Is Never Accessed",
            body = "BandwidthHub never accesses your personal files, photos, contacts, messages, or unrelated apps on your device."
        )
        OnboardingPointCard(
            icon = Icons.Default.VerifiedUser,
            title = "Variable, Non-Guaranteed Rewards",
            body = "Credits and eligible cash rewards depend on verified usage, regional business demand, and fraud checks. Earnings are not guaranteed."
        )
        OnboardingPointCard(
            icon = Icons.Default.BatteryChargingFull,
            title = "Battery & Data Controls",
            body = "Configure Wi-Fi-only mode, daily/weekly/monthly MB caps, charging-only mode, and low-battery auto-pause at any time."
        )

        SectionCard {
            Text(
                text = "Legal & Policy Disclosures",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { dialogDoc = PolicyDocuments.TERMS_TITLE to PolicyDocuments.TERMS_BODY },
                    modifier = Modifier.testTag("onboarding_terms_link")
                ) {
                    Text("Terms")
                }
                TextButton(
                    onClick = { dialogDoc = PolicyDocuments.PRIVACY_TITLE to PolicyDocuments.PRIVACY_BODY },
                    modifier = Modifier.testTag("onboarding_privacy_link")
                ) {
                    Text("Privacy")
                }
                TextButton(
                    onClick = { dialogDoc = PolicyDocuments.AUP_TITLE to PolicyDocuments.AUP_BODY },
                    modifier = Modifier.testTag("onboarding_aup_link")
                ) {
                    Text("Acceptable Use")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = acknowledgedDisclosures,
                    onCheckedChange = { acknowledgedDisclosures = it },
                    modifier = Modifier.testTag("onboarding_consent_checkbox")
                )
                Text(
                    text = "I understand sharing is optional, starts OFF by default, and earnings are variable and not guaranteed.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }

        Button(
            onClick = onCompleteOnboarding,
            enabled = acknowledgedDisclosures,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_continue_signin_button")
        ) {
            Text("Continue to Sign In")
        }

        OutlinedButton(
            onClick = onOpenSignUp,
            enabled = acknowledgedDisclosures,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_create_account_button")
        ) {
            Text("Create Provider Account")
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    dialogDoc?.let { (title, body) ->
        PolicyDocumentDialog(title = title, content = body, onDismiss = { dialogDoc = null })
    }
}

@Composable
private fun OnboardingPointCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    SectionCard {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
