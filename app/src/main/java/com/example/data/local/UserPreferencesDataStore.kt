package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.service.RelayWebSocketClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bandwidthHubPrefs: DataStore<Preferences> by preferencesDataStore(name = "bandwidthhub_prefs")

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromRaw(raw: String?): AppThemeMode = entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class UserAppPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val languageCode: String = "en",
    val pushAlertsEnabled: Boolean = true,
    val adPersonalizationConsent: Boolean = false,
    val diagnosticsSharingEnabled: Boolean = false,
    val relayServerUrl: String = RelayWebSocketClient.DEFAULT_RELAY_URL,
)

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val PUSH_ALERTS_ENABLED = booleanPreferencesKey("push_alerts_enabled")
        val AD_PERSONALIZATION_CONSENT = booleanPreferencesKey("ad_personalization_consent")
        val DIAGNOSTICS_SHARING_ENABLED = booleanPreferencesKey("diagnostics_sharing_enabled")
        val RELAY_SERVER_URL = stringPreferencesKey("relay_server_url")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.bandwidthHubPrefs.data.map { prefs ->
        UserAppPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = AppThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            pushAlertsEnabled = prefs[Keys.PUSH_ALERTS_ENABLED] ?: true,
            adPersonalizationConsent = prefs[Keys.AD_PERSONALIZATION_CONSENT] ?: false,
            diagnosticsSharingEnabled = prefs[Keys.DIAGNOSTICS_SHARING_ENABLED] ?: false,
            relayServerUrl = prefs[Keys.RELAY_SERVER_URL]?.takeIf { it.isNotBlank() } ?: RelayWebSocketClient.DEFAULT_RELAY_URL,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.bandwidthHubPrefs.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.bandwidthHubPrefs.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguageCode(code: String) {
        context.bandwidthHubPrefs.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.bandwidthHubPrefs.edit { it[Keys.PUSH_ALERTS_ENABLED] = enabled }
    }

    suspend fun setAdPersonalizationConsent(granted: Boolean) {
        context.bandwidthHubPrefs.edit { it[Keys.AD_PERSONALIZATION_CONSENT] = granted }
    }

    suspend fun setDiagnosticsSharingEnabled(enabled: Boolean) {
        context.bandwidthHubPrefs.edit { it[Keys.DIAGNOSTICS_SHARING_ENABLED] = enabled }
    }

    suspend fun setRelayServerUrl(url: String) {
        context.bandwidthHubPrefs.edit { it[Keys.RELAY_SERVER_URL] = url.trim() }
    }
}
