package com.example.presentation.support

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.SupportTicket
import com.example.domain.model.UiState
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.SectionCard

@Composable
fun SupportScreen(
    ticketsState: UiState<List<SupportTicket>>,
    busy: Boolean,
    onCreateTicket: (category: String, subject: String, description: String, attachmentLabel: String?, abuseReport: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val categories = listOf("GENERAL", "PAYOUT", "TECHNICAL", "ABUSE_REPORT")
    var selectedCategory by remember { mutableStateOf("GENERAL") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var abuseReport by remember { mutableStateOf(false) }
    var attachmentLabel by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachmentLabel = "Screenshot attached (${uri.lastPathSegment ?: "image"})"
        }
    }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Support & Abuse Reporting", onBack = onBack) }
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
                Text("Quick FAQ", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "• Is BandwidthHub a VPN? No. It is a strictly opt-in residential bandwidth marketplace.\n" +
                        "• Why is sharing paused? Check Wi-Fi-only, battery threshold, schedule hours, or daily cap.\n" +
                        "• How are payouts handled? Requests enter Manual Review / Sandbox until payment gateways are enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Create Support / Abuse Ticket", style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                abuseReport = cat == "ABUSE_REPORT"
                            },
                            label = { Text(cat.replace("_", " ")) }
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_subject_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (never paste sensitive traffic payloads)") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_description_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = abuseReport,
                        onCheckedChange = { abuseReport = it }
                    )
                    Text("Mark as Urgent Abuse / Suspicious Activity Report", style = MaterialTheme.typography.bodySmall)
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(attachmentLabel ?: "Attach Screenshot (Zero-Permission Photo Picker)")
                }

                if (formError != null) {
                    Text(formError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        if (subject.trim().length < 3 || description.trim().length < 5) {
                            formError = "Enter a valid subject and description."
                            return@Button
                        }
                        formError = null
                        onCreateTicket(selectedCategory, subject, description, attachmentLabel, abuseReport)
                        subject = ""
                        description = ""
                        attachmentLabel = null
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("support_submit_button")
                ) {
                    Text("Submit Ticket")
                }
            }

            Text("Ticket History", style = MaterialTheme.typography.titleMedium)
            when (ticketsState) {
                is UiState.Loading -> LoadingStateBox("Loading tickets…")
                is UiState.Error -> ErrorStateBox(ticketsState.message)
                is UiState.Success -> {
                    val tickets = ticketsState.data
                    if (tickets.isEmpty()) {
                        EmptyStateBox(
                            title = "No support tickets",
                            description = "Your submitted support and abuse report tickets appear here.",
                            icon = Icons.Default.SupportAgent
                        )
                    } else {
                        tickets.forEach { t ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(t.subject, style = MaterialTheme.typography.titleSmall)
                                    Text(t.status, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(t.description, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${t.category}${if (t.abuseReport) " • ABUSE PRIORITY" else ""}",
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
}
