package com.example.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.remote.BandwidthHubRepository
import com.example.domain.policy.SharingPolicyEngine
import com.example.presentation.components.BandwidthHubTopBar
import com.example.presentation.components.PolicyDocumentDialog
import com.example.presentation.components.PolicyDocuments
import com.example.presentation.components.SectionCard
import kotlinx.coroutines.launch

@Composable
fun SignUpScreen(
    onSignUpComplete: () -> Unit,
    onNavigateToSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var fullName by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Pakistan") }
    var ageEligible by remember { mutableStateOf(false) }
    var acceptPolicies by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var policyDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(
        topBar = {
            BandwidthHubTopBar(
                title = "Create Provider Account",
                onBack = onNavigateToSignIn
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Register as a Verified Provider",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Your account uses Google Sign-In for verified identity and initializes with sharing OFF by default.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionCard {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_name_input")
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country / Region") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_country_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = ageEligible,
                        onCheckedChange = { ageEligible = it },
                        modifier = Modifier.testTag("signup_age_checkbox")
                    )
                    Text(
                        text = "I confirm I am at least 18 years old and authorized to share my network.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = acceptPolicies,
                        onCheckedChange = { acceptPolicies = it },
                        modifier = Modifier.testTag("signup_terms_checkbox")
                    )
                    Text(
                        text = "I accept Terms, Privacy Policy, and Acceptable Use Policy (${SharingPolicyEngine.POLICY_VERSION}).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { policyDialog = PolicyDocuments.TERMS_TITLE to PolicyDocuments.TERMS_BODY }) {
                        Text("Read Terms")
                    }
                    TextButton(onClick = { policyDialog = PolicyDocuments.AUP_TITLE to PolicyDocuments.AUP_BODY }) {
                        Text("Read AUP")
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    if (fullName.trim().length < 2) {
                        errorMessage = "Please enter your full name."
                        return@Button
                    }
                    if (country.trim().length < 2) {
                        errorMessage = "Please enter your country or region."
                        return@Button
                    }
                    if (!ageEligible || !acceptPolicies) {
                        errorMessage = "Age confirmation and policy acceptance are required."
                        return@Button
                    }
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            scope.launch {
                                val repo = BandwidthHubRepository(context)
                                val res = repo.bootstrapProviderAccount(
                                    displayNameOverride = fullName.trim(),
                                    country = country.trim(),
                                    ageConfirmed = ageEligible
                                )
                                isLoading = false
                                res.onSuccess { onSignUpComplete() }
                                    .onFailure { errorMessage = it.message ?: "Account initialization failed." }
                            }
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false }
                    )
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("signup_submit_google_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Continue & Verify with Google")
                }
            }

            TextButton(
                onClick = onNavigateToSignIn,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Already registered? Sign In")
            }
        }
    }

    policyDialog?.let { (title, body) ->
        PolicyDocumentDialog(title = title, content = body, onDismiss = { policyDialog = null })
    }
}
