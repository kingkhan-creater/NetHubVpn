package com.example.presentation.wallet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LedgerTransaction
import com.example.domain.model.UiState
import com.example.domain.model.WalletSummary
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
fun WalletScreen(
    walletState: UiState<WalletSummary?>,
    ledgerState: UiState<List<LedgerTransaction>>,
    onOpenWithdraw: () -> Unit,
    onBack: () -> Unit,
) {
    var selectedTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Wallet & Append-Only Ledger", onBack = onBack) }
    ) { innerPadding ->
        when (walletState) {
            is UiState.Loading -> LoadingStateBox("Loading wallet ledger…")
            is UiState.Error -> ErrorStateBox(walletState.message)
            is UiState.Success -> {
                val wallet = walletState.data ?: WalletSummary()
                val ledger = (ledgerState as? UiState.Success)?.data.orEmpty()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Credits Balance",
                            value = "${wallet.creditsBalance}",
                            subtitle = "Platform reward credits",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Cash Balance (${wallet.currency})",
                            value = SharingPolicyEngine.formatMinorCurrency(wallet.cashBalanceMinorUnits, wallet.currency),
                            subtitle = "Minor-unit precision",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SectionCard {
                        Text("Currency & Accounting Rules", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Credits and cash are separate balances. Credits are non-cash unless an explicit platform conversion rule is published. All ledger entries are append-only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenWithdraw,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_go_withdraw_button")
                        ) {
                            Text("Request Cash Withdrawal")
                        }
                    }

                    Text("Ledger Transactions", style = MaterialTheme.typography.titleMedium)
                    if (ledger.isEmpty()) {
                        EmptyStateBox(
                            title = "No ledger entries",
                            description = "Settled credits, cash settlements, and payout debits are immutably recorded here.",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong
                        )
                    } else {
                        ledger.forEach { tx ->
                            SectionCard(
                                modifier = Modifier.clickable { selectedTx = tx }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(tx.entryType, style = MaterialTheme.typography.titleSmall)
                                    Text(tx.status, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(tx.reason, style = MaterialTheme.typography.bodySmall)
                                val amt = if (tx.assetType == "CASH") {
                                    SharingPolicyEngine.formatMinorCurrency(tx.amountUnits, wallet.currency)
                                } else {
                                    "${tx.amountUnits} credits"
                                }
                                Text(
                                    text = "$amt • Tap for details",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTx?.let { tx ->
        val created = tx.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending timestamp"
        AlertDialog(
            onDismissRequest = { selectedTx = null },
            title = { Text("Transaction Details") },
            text = {
                Text(
                    "Entry ID: ${tx.id}\nType: ${tx.entryType}\nAsset: ${tx.assetType}\nAmount Units: ${tx.amountUnits}\nStatus: ${tx.status}\nReference: ${tx.referenceId}\nReason: ${tx.reason}\nTimestamp: $created"
                )
            },
            confirmButton = {
                TextButton(onClick = { selectedTx = null }) { Text("Close") }
            }
        )
    }
}
