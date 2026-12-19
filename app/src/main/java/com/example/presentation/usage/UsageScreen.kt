package com.example.presentation.usage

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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ads.AdPlacementScreen
import com.example.ads.BandwidthHubAds
import com.example.domain.model.UiState
import com.example.domain.model.UsageSession
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.DailyUsageBarPoint
import com.example.presentation.components.EmptyStateBox
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.MetricTile
import com.example.presentation.components.SectionCard
import com.example.presentation.components.UsageBarChart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UsageFilterRange(val label: String, val days: Int) {
    TODAY("Today", 1),
    DAYS_7("7 Days", 7),
    DAYS_30("30 Days", 30),
    ALL("All Time", 3650)
}

@Composable
fun UsageScreen(
    usageState: UiState<List<UsageSession>>,
    adConsentGranted: Boolean,
) {
    val context = LocalContext.current
    var selectedRange by remember { mutableStateOf(UsageFilterRange.DAYS_7) }
    val todayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        BandwidthHubTopBar(title = "Usage & Metering")

        when (usageState) {
            is UiState.Loading -> LoadingStateBox("Loading verified usage ledger…")
            is UiState.Error -> ErrorStateBox(usageState.message)
            is UiState.Success -> {
                val allSessions = usageState.data
                val cutoffMillis = System.currentTimeMillis() - (selectedRange.days.toLong() * 86_400_000L)
                val todayStr = todayFmt.format(Date())
                val filtered = allSessions.filter { s ->
                    when (selectedRange) {
                        UsageFilterRange.TODAY -> s.dayKey == todayStr
                        UsageFilterRange.ALL -> true
                        else -> (s.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= cutoffMillis
                    }
                }

                val totalIngress = filtered.sumOf { it.ingressBytes }
                val totalEgress = filtered.sumOf { it.egressBytes }
                val estimatedTotal = filtered.filter { it.settlementStatus == "ESTIMATED" }.sumOf { it.totalBytes }
                val settledTotal = filtered.filter { it.settlementStatus == "SETTLED" }.sumOf { it.totalBytes }

                val chartPoints = filtered
                    .groupBy { it.dayKey.takeLast(5) }
                    .entries
                    .take(7)
                    .map { (day, list) ->
                        DailyUsageBarPoint(
                            dayLabel = day.ifBlank { "Day" },
                            totalMb = list.sumOf { it.totalBytes } / (1024f * 1024f)
                        )
                    }
                    .reversed()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UsageFilterRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(range.label) },
                                modifier = Modifier.testTag("usage_filter_${range.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Ingress (Down)",
                            value = SharingPolicyEngine.formatBytes(totalIngress),
                            subtitle = "Request payload bytes",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Egress (Up)",
                            value = SharingPolicyEngine.formatBytes(totalEgress),
                            subtitle = "Forwarded response bytes",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Estimated Usage",
                            value = SharingPolicyEngine.formatBytes(estimatedTotal),
                            subtitle = "Pending gateway settlement",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Settled Usage",
                            value = SharingPolicyEngine.formatBytes(settledTotal),
                            subtitle = "Final audited total",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SectionCard {
                        Text("Daily Shared Data (MB)", style = MaterialTheme.typography.titleMedium)
                        UsageBarChart(points = chartPoints)
                        Text(
                            text = "Last refreshed: ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val csv = buildString {
                                appendLine("dayKey,deviceId,ingressBytes,egressBytes,totalBytes,settlementStatus,networkType")
                                filtered.forEach { s ->
                                    appendLine("${s.dayKey},${s.deviceId},${s.ingressBytes},${s.egressBytes},${s.totalBytes},${s.settlementStatus},${s.networkType}")
                                }
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "BandwidthHub Usage Statement")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Usage CSV"))
                        },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_usage_csv_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Text("  Export Usage Statement (CSV)")
                    }

                    Text("Session History", style = MaterialTheme.typography.titleMedium)
                    if (filtered.isEmpty()) {
                        EmptyStateBox(
                            title = "No usage sessions yet",
                            description = "Start sharing from Home after accepting consent to record metered sessions.",
                            icon = Icons.Default.BarChart
                        )
                    } else {
                        filtered.forEach { s ->
                            SectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(s.dayKey, style = MaterialTheme.typography.titleSmall)
                                    Text(s.settlementStatus, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(
                                    text = "Total: ${SharingPolicyEngine.formatBytes(s.totalBytes)} (In: ${SharingPolicyEngine.formatBytes(s.ingressBytes)} / Out: ${SharingPolicyEngine.formatBytes(s.egressBytes)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Network: ${s.networkType} • Est. Credits: ${s.estimatedCredits} • Settled: ${s.settledCredits}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    BandwidthHubAds.BannerSlot(
                        screen = AdPlacementScreen.USAGE_ANALYTICS,
                        personalizedConsent = adConsentGranted
                    )
                }
            }
        }
    }
}
