package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sada_prefs")

data class AppSettings(
    val isDarkTheme: Boolean = true,
    val safeVolumeThreshold: Int = 80,
    val autoApplyOnConnect: Boolean = true,
    val hearingWarningEnabled: Boolean = true
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SAFE_VOLUME_THRESHOLD = intPreferencesKey("safe_volume_threshold")
        val AUTO_APPLY_ON_CONNECT = booleanPreferencesKey("auto_apply_on_connect")
        val HEARING_WARNING_ENABLED = booleanPreferencesKey("hearing_warning_enabled")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            safeVolumeThreshold = prefs[Keys.SAFE_VOLUME_THRESHOLD] ?: 80,
            autoApplyOnConnect = prefs[Keys.AUTO_APPLY_ON_CONNECT] ?: true,
            hearingWarningEnabled = prefs[Keys.HEARING_WARNING_ENABLED] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setSafeVolumeThreshold(threshold: Int) {
        context.dataStore.edit { it[Keys.SAFE_VOLUME_THRESHOLD] = threshold.coerceIn(50, 95) }
    }

    suspend fun setAutoApplyOnConnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_APPLY_ON_CONNECT] = enabled }
    }

    suspend fun setHearingWarningEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HEARING_WARNING_ENABLED] = enabled }
    }
}
