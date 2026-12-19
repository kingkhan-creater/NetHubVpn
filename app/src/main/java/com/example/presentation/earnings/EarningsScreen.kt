package com.example.presentation.earnings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LedgerTransaction
import com.example.domain.model.SystemPlatformConfig
import com.example.domain.model.UiState
import com.example.domain.model.WalletSummary
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.MetricTile
import com.example.presentation.components.SectionCard

@Composable
fun EarningsScreen(
    walletState: UiState<WalletSummary?>,
    ledgerState: UiState<List<LedgerTransaction>>,
    systemConfig: SystemPlatformConfig,
    onOpenWallet: () -> Unit,
    onOpenWithdraw: () -> Unit,
    onOpenReferral: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BandwidthHubTopBar(title = "Earnings & Rewards")

        when (walletState) {
            is UiState.Loading -> LoadingStateBox("Loading rewards & wallet…")
            is UiState.Error -> ErrorStateBox(walletState.message)
            is UiState.Success -> {
                val wallet = walletState.data ?: WalletSummary()
                val ledger = (ledgerState as? UiState.Success)?.data.orEmpty()
                val totalCreditRewards = ledger.filter { it.assetType == "CREDITS" && it.amountUnits > 0 }.sumOf { it.amountUnits }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Available Credits",
                            value = "${wallet.creditsBalance}",
                            subtitle = "Pending: ${wallet.pendingCredits}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Cash Balance",
                            value = SharingPolicyEngine.formatMinorCurrency(wallet.cashBalanceMinorUnits, wallet.currency),
                            subtitle = "Settled eligible cash",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MetricTile(
                        label = "Total Settled Credits Earned",
                        value = "$totalCreditRewards credits",
                        subtitle = "Credits and cash are tracked separately",
                        modifier = Modifier.fillMaxWidth()
                    )

                    SectionCard {
                        Text("How Rewards Are Calculated", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = systemConfig.creditRateNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Minimum withdrawal threshold: ${SharingPolicyEngine.formatMinorCurrency(systemConfig.minWithdrawalMinorUnits, systemConfig.currency)} • Fee: ${SharingPolicyEngine.formatMinorCurrency(systemConfig.payoutFeeMinorUnits, systemConfig.currency)}.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "No rates or payouts are guaranteed; final settlement requires backend verification.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenWithdraw,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("earnings_withdraw_button")
                        ) {
                            Text("Withdraw Cash")
                        }
                        OutlinedButton(
                            onClick = onOpenWallet,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("earnings_wallet_ledger_button")
                        ) {
                            Text("Full Ledger")
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenReferral,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("earnings_referral_button")
                    ) {
                        Text("Referral Program & Terms")
                    }

                    Text("Reward History", style = MaterialTheme.typography.titleMedium)
                    val rewards = ledger.filter { it.entryType == "CREDIT_REWARD" || it.entryType == "CASH_SETTLEMENT" }
                    if (rewards.isEmpty()) {
                        EmptyStateBox(
                            title = "No settled rewards yet",
                            description = "Verified eligible traffic settlements from the backend ledger appear here.",
                            icon = Icons.Default.Payments
                        )
                    } else {
                        rewards.forEach { tx ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(tx.reason, style = MaterialTheme.typography.titleSmall)
                                    Text(tx.status, style = MaterialTheme.typography.labelMedium)
                                }
                                val formatted = if (tx.assetType == "CASH") {
                                    SharingPolicyEngine.formatMinorCurrency(tx.amountUnits, wallet.currency)
                                } else {
                                    "+${tx.amountUnits} credits"
                                }
                                Text(
                                    text = "$formatted • Ref: ${tx.referenceId}",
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
