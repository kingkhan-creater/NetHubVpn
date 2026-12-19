package com.example.presentation.wallet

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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.PayoutRequest
import com.example.domain.model.SystemPlatformConfig
import com.example.domain.model.UiState
import com.example.domain.model.WalletSummary
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.SectionCard
import java.util.UUID

@Composable
fun WithdrawScreen(
    wallet: WalletSummary,
    systemConfig: SystemPlatformConfig,
    payoutRequestsState: UiState<List<PayoutRequest>>,
    emailVerified: Boolean,
    busy: Boolean,
    onSubmitPayout: (method: String, dest: String, amountMinor: Long, feeMinor: Long, currency: String, idemKey: String) -> Unit,
    onBack: () -> Unit,
) {
    val methods = listOf("Bank Transfer (Manual Review)", "Wise / Payoneer Tokenized")
    var selectedMethod by remember { mutableStateOf(methods.first()) }
    var destinationHint by remember { mutableStateOf("") }
    var amountMajorText by remember { mutableStateOf("10.00") }
    var showConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var idempotencyKey by remember { mutableStateOf(UUID.randomUUID().toString()) }

    val parsedAmountMinor = ((amountMajorText.toDoubleOrNull() ?: 0.0) * 100.0).toLong()
    val feeMinor = systemConfig.payoutFeeMinorUnits
    val netMinor = (parsedAmountMinor - feeMinor).coerceAtLeast(0L)

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Cash Withdrawal", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = "Manual Review / Sandbox Mode: Live third-party payment gateway integration is not active without owner approval. Requests enter the manual operations review queue and never store full card/bank credentials.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            SectionCard {
                Text(
                    text = "Available Cash Balance: ${SharingPolicyEngine.formatMinorCurrency(wallet.cashBalanceMinorUnits, wallet.currency)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Minimum: ${SharingPolicyEngine.formatMinorCurrency(systemConfig.minWithdrawalMinorUnits, systemConfig.currency)} • Fee: ${SharingPolicyEngine.formatMinorCurrency(feeMinor, systemConfig.currency)} • Processing: 2–5 business days after KYC & manual review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Select Region-Supported Method", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    methods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.substringBefore(" (")) }
                        )
                    }
                }

                OutlinedTextField(
                    value = destinationHint,
                    onValueChange = { destinationHint = it },
                    label = { Text("Tokenized / Last-4 Payout Reference") },
                    supportingText = { Text("Enter only a tokenized handle or account alias (masked automatically).") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("withdraw_destination_input")
                )

                OutlinedTextField(
                    value = amountMajorText,
                    onValueChange = { amountMajorText = it },
                    label = { Text("Amount (${systemConfig.currency})") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("withdraw_amount_input")
                )

                Text(
                    text = "Estimated Net Payout: ${SharingPolicyEngine.formatMinorCurrency(netMinor, systemConfig.currency)}",
                    style = MaterialTheme.typography.titleSmall
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        validationError = when {
                            !emailVerified -> "Email verification is required before requesting a payout."
                            destinationHint.trim().length < 4 -> "Enter a valid payout reference (minimum 4 characters)."
                            parsedAmountMinor < systemConfig.minWithdrawalMinorUnits ->
                                "Minimum withdrawal is ${SharingPolicyEngine.formatMinorCurrency(systemConfig.minWithdrawalMinorUnits, systemConfig.currency)}."
                            parsedAmountMinor > wallet.cashBalanceMinorUnits ->
                                "Insufficient settled cash balance (${SharingPolicyEngine.formatMinorCurrency(wallet.cashBalanceMinorUnits, wallet.currency)})."
                            netMinor <= 0L -> "Amount must exceed payout fee."
                            else -> null
                        }
                        if (validationError == null) {
                            showConfirm = true
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("withdraw_review_button")
                ) {
                    Text("Review Withdrawal")
                }
            }

            Text("Withdrawal History", style = MaterialTheme.typography.titleMedium)
            val requests = (payoutRequestsState as? UiState.Success)?.data.orEmpty()
            if (requests.isEmpty()) {
                EmptyStateBox(
                    title = "No withdrawal requests",
                    description = "Submitted requests and manual review statuses appear here.",
                    icon = Icons.Default.AccountBalance
                )
            } else {
                requests.forEach { req ->
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(req.methodType, style = MaterialTheme.typography.titleSmall)
                            Text(req.status, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = "Gross: ${SharingPolicyEngine.formatMinorCurrency(req.amountMinorUnits, req.currency)} • Net: ${SharingPolicyEngine.formatMinorCurrency(req.netAmountMinorUnits, req.currency)} • To: ${req.maskedDestination}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Mode: ${req.mode}" + (req.failureReason?.let { " • Reason: $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Confirm Withdrawal Request") },
            text = {
                Text(
                    "Method: $selectedMethod\n" +
                        "Destination: ${SharingPolicyEngine.maskDestination(destinationHint)}\n" +
                        "Amount: ${SharingPolicyEngine.formatMinorCurrency(parsedAmountMinor, systemConfig.currency)}\n" +
                        "Fee: ${SharingPolicyEngine.formatMinorCurrency(feeMinor, systemConfig.currency)}\n" +
                        "Net Payout: ${SharingPolicyEngine.formatMinorCurrency(netMinor, systemConfig.currency)}\n\n" +
                        "KYC verification may be required before release. Mode: Manual Review / Sandbox."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirm = false
                        onSubmitPayout(
                            selectedMethod,
                            destinationHint,
                            parsedAmountMinor,
                            feeMinor,
                            systemConfig.currency,
                            idempotencyKey
                        )
                        idempotencyKey = UUID.randomUUID().toString()
                    }
                ) {
                    Text("Confirm & Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
