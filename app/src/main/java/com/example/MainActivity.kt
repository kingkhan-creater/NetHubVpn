package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.local.AppThemeMode
import com.example.data.local.BandwidthHubDatabase
import com.example.data.local.UserAppPreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.remote.BandwidthHubRepository
import com.example.domain.model.SharingConfig
import com.example.domain.model.SystemPlatformConfig
import com.example.domain.model.UiState
import com.example.domain.model.WalletSummary
import com.example.presentation.auth.EmailVerificationScreen
import com.example.presentation.auth.SignInScreen
import com.example.presentation.auth.SignUpScreen
import com.example.presentation.components.BandwidthHubBottomBar
import com.example.presentation.dashboard.DashboardScreen
import com.example.presentation.device.DeviceStatusScreen
import com.example.presentation.earnings.EarningsScreen
import com.example.presentation.notifications.NotificationsScreen
import com.example.presentation.onboarding.OnboardingScreen
import com.example.presentation.profile.ProfileScreen
import com.example.presentation.referral.ReferralScreen
import com.example.presentation.security.SecurityScreen
import com.example.presentation.settings.SettingsScreen
import com.example.presentation.sharing.SharingConsentScreen
import com.example.presentation.sharing.SharingSettingsScreen
import com.example.presentation.splash.SplashScreen
import com.example.presentation.support.SupportScreen
import com.example.presentation.usage.UsageScreen
import com.example.presentation.viewmodel.ProviderViewModel
import com.example.presentation.wallet.WalletScreen
import com.example.presentation.wallet.WithdrawScreen
import com.example.service.ProviderGatewayService
import com.example.ui.theme.BandwidthHubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsStore = remember(context) { UserPreferencesDataStore(context.applicationContext) }
            val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserAppPreferences())
            val darkTheme = when (prefs.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            BandwidthHubTheme(darkTheme = darkTheme) {
                BandwidthHubAppRoot(prefsStore = prefsStore, prefs = prefs)
            }
        }
    }
}

private object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val SIGN_IN = "sign_in"
    const val SIGN_UP = "sign_up"
    const val EMAIL_VERIFICATION = "email_verification"
    const val DASHBOARD = "dashboard"
    const val USAGE = "usage"
    const val EARNINGS = "earnings"
    const val PROFILE = "profile"
    const val SHARING_CONSENT = "sharing_consent"
    const val SHARING_SETTINGS = "sharing_settings"
    const val DEVICE_STATUS = "device_status"
    const val WALLET = "wallet"
    const val WITHDRAW = "withdraw"
    const val REFERRAL = "referral"
    const val NOTIFICATIONS = "notifications"
    const val SUPPORT = "support"
    const val SECURITY = "security"
    const val SETTINGS = "settings"
}

@Composable
private fun BandwidthHubAppRoot(
    prefsStore: UserPreferencesDataStore,
    prefs: UserAppPreferences,
    auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        UnauthenticatedFlow(prefsStore = prefsStore, prefs = prefs)
    } else {
        key(user.uid) {
            AuthenticatedFlow(
                currentUserId = user.uid,
                emailVerified = user.isEmailVerified,
                prefsStore = prefsStore,
                prefs = prefs
            )
        }
    }
}

@Composable
private fun UnauthenticatedFlow(
    prefsStore: UserPreferencesDataStore,
    prefs: UserAppPreferences,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var splashChecked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        splashChecked = true
    }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                isCheckingAuth = !splashChecked,
                maintenanceMode = false,
                onContinue = {
                    val dest = if (prefs.onboardingCompleted) Routes.SIGN_IN else Routes.ONBOARDING
                    navController.navigate(dest) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onRetryConfig = { splashChecked = true }
            )
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onCompleteOnboarding = {
                    scope.launch {
                        prefsStore.setOnboardingCompleted(true)
                        navController.navigate(Routes.SIGN_IN)
                    }
                },
                onOpenSignUp = {
                    scope.launch {
                        prefsStore.setOnboardingCompleted(true)
                        navController.navigate(Routes.SIGN_UP)
                    }
                }
            )
        }
        composable(Routes.SIGN_IN) {
            SignInScreen(
                onAuthSuccess = { /* AuthStateListener transitions automatically */ },
                onNavigateToSignUp = { navController.navigate(Routes.SIGN_UP) },
                onNavigateBackToOnboarding = { navController.navigate(Routes.ONBOARDING) }
            )
        }
        composable(Routes.SIGN_UP) {
            SignUpScreen(
                onSignUpComplete = { /* AuthStateListener transitions automatically */ },
                onNavigateToSignIn = {
                    navController.navigate(Routes.SIGN_IN) {
                        popUpTo(Routes.SIGN_IN) { inclusive = true }
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedFlow(
    currentUserId: String,
    emailVerified: Boolean,
    prefsStore: UserPreferencesDataStore,
    prefs: UserAppPreferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ProviderViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(dbId)
                val localDb = BandwidthHubDatabase.getInstance(app)
                val repo = BandwidthHubRepository(firestore, localDb)
                ProviderViewModel(
                    repository = repo,
                    prefsStore = UserPreferencesDataStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val consentsState by viewModel.consentsState.collectAsStateWithLifecycle()
    val sharingConfigState by viewModel.sharingConfigState.collectAsStateWithLifecycle()
    val cachedSettings by viewModel.cachedSharingSettings.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val usageState by viewModel.usageSessionsState.collectAsStateWithLifecycle()
    val walletState by viewModel.walletSummaryState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val payoutState by viewModel.payoutRequestsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val ticketsState by viewModel.supportTicketsState.collectAsStateWithLifecycle()
    val securityEventsState by viewModel.securityEventsState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val systemConfigState by viewModel.systemConfigState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it.message)
            viewModel.clearFeedback()
        }
    }

    val topLevelTabs = setOf(Routes.DASHBOARD, Routes.USAGE, Routes.EARNINGS, Routes.PROFILE)
    val sharingConfig = (sharingConfigState as? UiState.Success)?.data ?: SharingConfig(userId = currentUserId)
    val consents = (consentsState as? UiState.Success)?.data.orEmpty()
    val hasExplicitConsent = consents.any { it.sharingConsentAccepted && !it.revoked }
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val currentDevice = devices.firstOrNull { it.id == viewModel.currentDeviceId() }
    val wallet = (walletState as? UiState.Success)?.data ?: WalletSummary(userId = currentUserId)
    val systemConfig = (systemConfigState as? UiState.Success)?.data ?: SystemPlatformConfig()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute in topLevelTabs) {
                BandwidthHubBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { target ->
                        navController.navigate(target) {
                            popUpTo(Routes.DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = if (emailVerified) Routes.DASHBOARD else Routes.EMAIL_VERIFICATION
            ) {
                composable(Routes.EMAIL_VERIFICATION) {
                    EmailVerificationScreen(
                        onVerifiedContinue = {
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.EMAIL_VERIFICATION) { inclusive = true }
                            }
                        },
                        onChangeAccount = {
                            ProviderGatewayService.stop(context)
                            signOutUser(credentialManager, scope)
                        }
                    )
                }

                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        sharingConfigState = sharingConfigState,
                        consentsState = consentsState,
                        devicesState = devicesState,
                        usageSessionsState = usageState,
                        walletState = walletState,
                        notificationsState = notificationsState,
                        currentDeviceId = viewModel.currentDeviceId(),
                        busy = busy,
                        onStartSharing = {
                            viewModel.startSharing(
                                context = context,
                                config = sharingConfig,
                                hasExplicitConsent = hasExplicitConsent,
                                currentDevice = currentDevice,
                                onNeedConsent = { navController.navigate(Routes.SHARING_CONSENT) }
                            )
                        },
                        onPauseSharing = { viewModel.pauseOrStopSharing(context, pauseOnly = true) },
                        onEmergencyStop = { viewModel.pauseOrStopSharing(context, pauseOnly = false) },
                        onRecordTestPulse = { viewModel.recordVerifiedTestPulse(context) },
                        onOpenConsent = { navController.navigate(Routes.SHARING_CONSENT) },
                        onOpenSharingSettings = { navController.navigate(Routes.SHARING_SETTINGS) },
                        onOpenDeviceStatus = { navController.navigate(Routes.DEVICE_STATUS) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                        onOpenWallet = { navController.navigate(Routes.WALLET) }
                    )
                }

                composable(Routes.USAGE) {
                    UsageScreen(
                        usageState = usageState,
                        adConsentGranted = prefs.adPersonalizationConsent
                    )
                }

                composable(Routes.EARNINGS) {
                    EarningsScreen(
                        walletState = walletState,
                        ledgerState = ledgerState,
                        systemConfig = systemConfig,
                        onOpenWallet = { navController.navigate(Routes.WALLET) },
                        onOpenWithdraw = { navController.navigate(Routes.WITHDRAW) },
                        onOpenReferral = { navController.navigate(Routes.REFERRAL) }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        profileState = profileState,
                        busy = busy,
                        onUpdateProfile = { name, country -> viewModel.updateProfile(name, country) },
                        onOpenDeviceStatus = { navController.navigate(Routes.DEVICE_STATUS) },
                        onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenSupport = { navController.navigate(Routes.SUPPORT) },
                        onOpenReferral = { navController.navigate(Routes.REFERRAL) },
                        onOpenEmailVerification = { navController.navigate(Routes.EMAIL_VERIFICATION) },
                        onLogout = {
                            ProviderGatewayService.stop(context)
                            signOutUser(credentialManager, scope)
                        },
                        onRequestDeletion = { viewModel.requestDeletion(context) }
                    )
                }

                composable(Routes.SHARING_CONSENT) {
                    SharingConsentScreen(
                        consents = consents,
                        sharingConfig = sharingConfig,
                        busy = busy,
                        onAcceptConsent = {
                            viewModel.recordExplicitConsent(
                                termsAccepted = true,
                                privacyAccepted = true,
                                aupAccepted = true,
                                sharingConsentAccepted = true,
                                onSuccess = { navController.popBackStack() }
                            )
                        },
                        onRevokeConsent = { cid -> viewModel.revokeConsent(context, cid) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SHARING_SETTINGS) {
                    SharingSettingsScreen(
                        config = sharingConfig,
                        cachedEntity = cachedSettings,
                        relayServerUrl = prefs.relayServerUrl,
                        busy = busy,
                        onSaveSettings = { updated -> viewModel.saveSharingSettings(updated) },
                        onSaveRelayServerUrl = { url -> viewModel.saveRelayServerUrl(url) },
                        onEmergencyStop = { viewModel.pauseOrStopSharing(context, pauseOnly = false) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.DEVICE_STATUS) {
                    DeviceStatusScreen(
                        devicesState = devicesState,
                        currentDeviceId = viewModel.currentDeviceId(),
                        busy = busy,
                        onUpdateDeviceCap = { id, cap -> viewModel.updateDeviceCap(id, cap) },
                        onRevokeDevice = { id -> viewModel.revokeDevice(context, id) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.WALLET) {
                    WalletScreen(
                        walletState = walletState,
                        ledgerState = ledgerState,
                        onOpenWithdraw = { navController.navigate(Routes.WITHDRAW) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.WITHDRAW) {
                    WithdrawScreen(
                        wallet = wallet,
                        systemConfig = systemConfig,
                        payoutRequestsState = payoutState,
                        emailVerified = emailVerified,
                        busy = busy,
                        onSubmitPayout = { method, dest, amt, fee, cur, idem ->
                            viewModel.submitPayoutRequest(method, dest, amt, fee, cur, idem)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REFERRAL) {
                    ReferralScreen(
                        profile = (profileState as? UiState.Success)?.data,
                        referralsState = referralsState,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notificationsState = notificationsState,
                        adConsentGranted = prefs.adPersonalizationConsent,
                        onMarkRead = { id -> viewModel.markNotificationRead(id) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SUPPORT) {
                    SupportScreen(
                        ticketsState = ticketsState,
                        busy = busy,
                        onCreateTicket = { cat, sub, desc, att, abuse ->
                            viewModel.createSupportTicket(cat, sub, desc, att, abuse)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SECURITY) {
                    SecurityScreen(
                        devicesState = devicesState,
                        securityEventsState = securityEventsState,
                        busy = busy,
                        onRevokeDevice = { id -> viewModel.revokeDevice(context, id) },
                        onSignOutOtherSessions = {
                            viewModel.recordSecurityAction("REVOKE_OTHER_SESSIONS", "Requested invalidation of all other active sessions.")
                        },
                        onReportCompromise = {
                            viewModel.pauseOrStopSharing(context, pauseOnly = false)
                            viewModel.recordSecurityAction("COMPROMISE_REPORTED", "Account compromise reported; sharing paused.")
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        prefs = prefs,
                        onSetThemeMode = { mode -> scope.launch { prefsStore.setThemeMode(mode) } },
                        onSetLanguage = { lang -> scope.launch { prefsStore.setLanguageCode(lang) } },
                        onSetPushAlerts = { enabled -> scope.launch { prefsStore.setPushAlertsEnabled(enabled) } },
                        onSetAdConsent = { granted -> scope.launch { prefsStore.setAdPersonalizationConsent(granted) } },
                        onSetDiagnostics = { enabled -> scope.launch { prefsStore.setDiagnosticsSharingEnabled(enabled) } },
                        onOpenSharingSettings = { navController.navigate(Routes.SHARING_SETTINGS) },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
