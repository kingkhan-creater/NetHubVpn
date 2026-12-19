package com.example.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.SectionCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun EmailVerificationScreen(
    onVerifiedContinue: () -> Unit,
    onChangeAccount: () -> Unit,
) {
    val user = Firebase.auth.currentUser
    val scope = rememberCoroutineScope()
    var isVerified by remember { mutableStateOf(user?.isEmailVerified == true) }
    var cooldownSeconds by remember { mutableIntStateOf(0) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { BandwidthHubTopBar(title = "Email Verification") }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard {
                Icon(
                    imageVector = if (isVerified) Icons.Default.MarkEmailRead else Icons.Default.MarkEmailUnread,
                    contentDescription = "Email verification status",
                    tint = if (isVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = if (isVerified) "Email Verified" else "Verification Required",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Account: ${user?.email ?: "Not signed in"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = if (isVerified) {
                        "Your email is verified via Google Identity. You can proceed to your Provider Dashboard."
                    } else {
                        "Please verify your email address before requesting payouts or enabling node sharing."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (statusNote != null) {
                    Text(
                        text = statusNote!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isVerified) {
                Button(
                    onClick = onVerifiedContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("email_verified_continue_button")
                ) {
                    Text("Continue to Dashboard")
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                user?.sendEmailVerification()?.await()
                                statusNote = "Verification email sent. Check your inbox."
                                cooldownSeconds = 60
                                while (cooldownSeconds > 0) {
                                    delay(1000)
                                    cooldownSeconds--
                                }
                            } catch (e: Exception) {
                                statusNote = e.localizedMessage ?: "Failed to send verification email."
                            }
                        }
                    },
                    enabled = cooldownSeconds == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("resend_verification_button")
                ) {
                    Text(if (cooldownSeconds > 0) "Resend in ${cooldownSeconds}s" else "Send Verification Email")
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                user?.reload()?.await()
                                isVerified = Firebase.auth.currentUser?.isEmailVerified == true
                                statusNote = if (isVerified) "Email verified!" else "Still pending verification."
                            } catch (e: Exception) {
                                statusNote = e.localizedMessage ?: "Refresh failed."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Refresh Verification Status")
                }
            }

            OutlinedButton(
                onClick = onChangeAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_account_button")
            ) {
                Text("Switch / Change Account")
            }
        }
    }
}
