package com.example.presentation.referral

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProviderProfile
import com.example.domain.model.ReferralRecord
import com.example.domain.model.UiState
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.SectionCard

@Composable
fun ReferralScreen(
    profile: ProviderProfile?,
    referralsState: UiState<List<ReferralRecord>>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val code = profile?.referralCode?.ifBlank { "BH-PENDING" } ?: "BH-PENDING"
    val inviteLink = "https://bandwidthhub.app/invite/$code"

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Referrals", onBack = onBack) }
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
                Text("Your Provider Referral Code", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = code,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = inviteLink,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join BandwidthHub as an opt-in residential bandwidth provider using code $code: $inviteLink"
                            )
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Referral Code"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("referral_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Text("  Share Invite Link")
                }
            }

            SectionCard {
                Text("Anti-Fraud & Qualification Rules", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "• Self-referrals, duplicate devices, or automated sign-ups receive zero rewards.\n• Rewards credit only after server-side eligibility and verified usage checks complete.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text("Referral Status", style = MaterialTheme.typography.titleMedium)
            when (referralsState) {
                is UiState.Loading -> LoadingStateBox("Loading referrals…")
                is UiState.Error -> ErrorStateBox(referralsState.message)
                is UiState.Success -> {
                    val list = referralsState.data
                    if (list.isEmpty()) {
                        EmptyStateBox(
                            title = "No referrals yet",
                            description = "Qualified referrals verified by the backend appear here.",
                            icon = Icons.Default.GroupAdd
                        )
                    } else {
                        list.forEach { rec ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(rec.referredLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(rec.status, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(
                                    text = "Reward: ${rec.rewardCredits} credits",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
