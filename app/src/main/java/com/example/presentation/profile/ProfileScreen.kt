package com.example.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.model.ProviderProfile
import com.example.domain.model.UiState
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.ErrorStateBox
import com.example.presentation.components.LoadingStateBox
import com.example.presentation.components.SectionCard

@Composable
fun ProfileScreen(
    profileState: UiState<ProviderProfile?>,
    busy: Boolean,
    onUpdateProfile: (String, String) -> Unit,
    onOpenDeviceStatus: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenReferral: () -> Unit,
    onOpenEmailVerification: () -> Unit,
    onLogout: () -> Unit,
    onRequestDeletion: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        BandwidthHubTopBar(title = "Provider Profile")

        when (profileState) {
            is UiState.Loading -> LoadingStateBox("Loading profile…")
            is UiState.Error -> ErrorStateBox(profileState.message)
            is UiState.Success -> {
                val profile = profileState.data ?: ProviderProfile()
                var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
                var country by remember(profile.country) { mutableStateOf(profile.country) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionCard {
                        Text(profile.displayName.ifBlank { "Bandwidth Provider" }, style = MaterialTheme.typography.titleLarge)
                        Text(profile.email, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Status: ${profile.accountStatus} • Role: ${profile.role} • Email Verified: ${profile.emailVerified}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!profile.emailVerified) {
                            TextButton(onClick = onOpenEmailVerification) {
                                Text("Verify Email Address")
                            }
                        }
                    }

                    SectionCard {
                        Text("Edit Profile Fields", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it },
                            label = { Text("Country / Region") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onUpdateProfile(displayName, country) },
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_save_button")
                        ) {
                            Text("Save Profile")
                        }
                    }

                    SectionCard {
                        Text("Account & Operations", style = MaterialTheme.typography.titleMedium)
                        ProfileNavButton("Devices & Node Status", Icons.Default.Devices, onOpenDeviceStatus, "profile_devices_nav")
                        ProfileNavButton("Security & Active Sessions", Icons.Default.Security, onOpenSecurity, "profile_security_nav")
                        ProfileNavButton("App Settings & Privacy", Icons.Default.Settings, onOpenSettings, "profile_settings_nav")
                        ProfileNavButton("Support & Abuse Reporting", Icons.AutoMirrored.Filled.HelpOutline, onOpenSupport, "profile_support_nav")
                        OutlinedButton(
                            onClick = onOpenReferral,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Referrals (${profile.referralCode})")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_logout_button")
                        ) {
                            Text("Sign Out")
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = !profile.deletionRequested && !busy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_delete_account_button")
                        ) {
                            Text(if (profile.deletionRequested) "Deletion Pending" else "Delete Account")
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Request Account Deletion?") },
            text = {
                Text(
                    "This immediately stops bandwidth sharing and queues your account for permanent deletion. Financial ledger records may be retained strictly as required by tax/compliance law."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onRequestDeletion()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Deletion Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileNavButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tag: String,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = null)
        Text("  $label")
    }
}
