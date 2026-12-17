package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ZarThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zarDataStore by preferencesDataStore(name = "zar_preferences")

data class ZarPreferences(
    val themeMode: ZarThemeMode = ZarThemeMode.LIGHT,
    val autoFocusKeyboard: Boolean = false,
    val hapticFeedback: Boolean = true,
    val wifiPreferHttps: Boolean = true,
    val wifiRequirePin: Boolean = false,
    val contactsPermissionAskedBefore: Boolean = false,
    val doubleTapToLock: Boolean = true
)

class ZarPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_FOCUS = booleanPreferencesKey("auto_focus_keyboard")
        val HAPTIC = booleanPreferencesKey("haptic_feedback")
        val WIFI_HTTPS = booleanPreferencesKey("wifi_prefer_https")
        val WIFI_PIN = booleanPreferencesKey("wifi_require_pin")
        val CONTACTS_ASKED = booleanPreferencesKey("contacts_permission_asked")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_to_lock")
    }

    val preferences: Flow<ZarPreferences> = context.zarDataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ZarThemeMode.LIGHT.name
        val mode = runCatching { ZarThemeMode.valueOf(modeName) }.getOrDefault(ZarThemeMode.LIGHT)
        ZarPreferences(
            themeMode = mode,
            autoFocusKeyboard = prefs[Keys.AUTO_FOCUS] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
            wifiPreferHttps = prefs[Keys.WIFI_HTTPS] ?: true,
            wifiRequirePin = prefs[Keys.WIFI_PIN] ?: false,
            contactsPermissionAskedBefore = prefs[Keys.CONTACTS_ASKED] ?: false,
            doubleTapToLock = prefs[Keys.DOUBLE_TAP_LOCK] ?: true
        )
    }

    suspend fun getOnce(): ZarPreferences = preferences.first()

    suspend fun setThemeMode(mode: ZarThemeMode) {
        context.zarDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoFocusKeyboard(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.AUTO_FOCUS] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.HAPTIC] = enabled }
    }

    suspend fun setWifiPreferHttps(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.WIFI_HTTPS] = enabled }
    }

    suspend fun setWifiRequirePin(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.WIFI_PIN] = enabled }
    }

    suspend fun setDoubleTapToLock(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.DOUBLE_TAP_LOCK] = enabled }
    }

    suspend fun markContactsPermissionAsked() {
        context.zarDataStore.edit { it[Keys.CONTACTS_ASKED] = true }
    }

    suspend fun applyAll(prefs: ZarPreferences) {
        context.zarDataStore.edit {
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.AUTO_FOCUS] = prefs.autoFocusKeyboard
            it[Keys.HAPTIC] = prefs.hapticFeedback
            it[Keys.WIFI_HTTPS] = prefs.wifiPreferHttps
            it[Keys.WIFI_PIN] = prefs.wifiRequirePin
            it[Keys.DOUBLE_TAP_LOCK] = prefs.doubleTapToLock
        }
    }
}
