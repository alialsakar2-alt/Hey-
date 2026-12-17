package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ChatWallpaper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zynkDataStore by preferencesDataStore(name = "zynk_settings")

enum class AppLanguage(val code: String) {
    AR("ar"),
    EN("en")
}

data class ZynkLocalSettings(
    val darkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.AR,
    val wallpaper: ChatWallpaper = ChatWallpaper.MIDNIGHT_SLATE,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val biometricEnabled: Boolean = false,
    val autoTranslateEnabled: Boolean = false,
    val autoTranslateTarget: String = "Arabic",
    val dataSaverEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val currentSessionId: String = ""
)

class ZynkPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val WALLPAPER = stringPreferencesKey("wallpaper")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_TRANSLATE_ENABLED = booleanPreferencesKey("auto_translate_enabled")
        val AUTO_TRANSLATE_TARGET = stringPreferencesKey("auto_translate_target")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val SESSION_ID = stringPreferencesKey("current_session_id")
    }

    val settingsFlow: Flow<ZynkLocalSettings> = context.zynkDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.AR.code
        val wallpaperId = prefs[Keys.WALLPAPER] ?: ChatWallpaper.MIDNIGHT_SLATE.id
        ZynkLocalSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.AR,
            wallpaper = ChatWallpaper.entries.firstOrNull { it.id == wallpaperId }
                ?: ChatWallpaper.MIDNIGHT_SLATE,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoTranslateEnabled = prefs[Keys.AUTO_TRANSLATE_ENABLED] ?: false,
            autoTranslateTarget = prefs[Keys.AUTO_TRANSLATE_TARGET] ?: "Arabic",
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            currentSessionId = prefs[Keys.SESSION_ID] ?: ""
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.zynkDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.zynkDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setWallpaper(wallpaper: ChatWallpaper) {
        context.zynkDataStore.edit { it[Keys.WALLPAPER] = wallpaper.id }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String? = null, biometric: Boolean? = null) {
        context.zynkDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            if (pinHash != null) prefs[Keys.APP_LOCK_PIN_HASH] = pinHash
            if (biometric != null) prefs[Keys.BIOMETRIC_ENABLED] = biometric
        }
    }

    suspend fun setAutoTranslate(enabled: Boolean, target: String? = null) {
        context.zynkDataStore.edit { prefs ->
            prefs[Keys.AUTO_TRANSLATE_ENABLED] = enabled
            if (target != null) prefs[Keys.AUTO_TRANSLATE_TARGET] = target
        }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.zynkDataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.zynkDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setCurrentSessionId(sessionId: String) {
        context.zynkDataStore.edit { it[Keys.SESSION_ID] = sessionId }
    }
}
