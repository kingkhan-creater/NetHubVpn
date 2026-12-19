package com.example.presentation.notifications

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
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ads.AdPlacementScreen
import com.example.ads.BandwidthHubAds
import com.example.domain.model.ProviderNotification
import com.example.domain.model.UiState
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.SectionCard

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<ProviderNotification>>,
    adConsentGranted: Boolean,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Notifications", onBack = onBack) }
    ) { innerPadding ->
        when (notificationsState) {
            is UiState.Loading -> LoadingStateBox("Loading notifications…")
            is UiState.Error -> ErrorStateBox(notificationsState.message)
            is UiState.Success -> {
                val items = notificationsState.data
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (items.isEmpty()) {
                        EmptyStateBox(
                            title = "All caught up",
                            description = "Sharing alerts, cap notices, reward settlements, and security events appear here.",
                            icon = Icons.Default.NotificationsNone
                        )
                    } else {
                        items.forEach { n ->
                            SectionCard(
                                modifier = Modifier.clickable {
                                    if (!n.read) onMarkRead(n.id)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                                    if (!n.read) {
                                        Badge { Text("NEW") }
                                    }
                                }
                                Text(n.body, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = n.category + if (!n.read) " • Tap to mark read" else " • Read",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    BandwidthHubAds.BannerSlot(
                        screen = AdPlacementScreen.NOTIFICATIONS_FEED,
                        personalizedConsent = adConsentGranted
                    )
                }
            }
        }
    }
}
