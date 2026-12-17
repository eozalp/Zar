package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.system.GestureBinding
import com.example.system.HomeGestureAction
import com.example.system.HomeGestureConfig
import com.example.system.HomeGestureTrigger
import com.example.system.HomeWidgetEntry
import com.example.system.WallpaperConfig
import com.example.system.WallpaperMode
import com.example.system.WallpaperPreset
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
    val doubleTapToLock: Boolean = true,
    val gestureConfig: HomeGestureConfig = HomeGestureConfig(),
    val wallpaperConfig: WallpaperConfig = WallpaperConfig(),
    val homeWidgets: List<HomeWidgetEntry> = emptyList()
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
        val GESTURE_BINDINGS = stringPreferencesKey("home_gesture_bindings")
        val WALLPAPER_MODE = stringPreferencesKey("wallpaper_mode")
        val WALLPAPER_PRESET = stringPreferencesKey("wallpaper_preset")
        val WALLPAPER_CUSTOM_PATH = stringPreferencesKey("wallpaper_custom_path")
        val WALLPAPER_SCRIM = floatPreferencesKey("wallpaper_scrim_alpha")
        val HOME_WIDGETS = stringPreferencesKey("home_widgets_v1")
    }

    val preferences: Flow<ZarPreferences> = context.zarDataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ZarThemeMode.LIGHT.name
        val mode = runCatching { ZarThemeMode.valueOf(modeName) }.getOrDefault(ZarThemeMode.LIGHT)
        val legacyDoubleTap = prefs[Keys.DOUBLE_TAP_LOCK] ?: true
        val gestures = HomeGestureConfig.decode(prefs[Keys.GESTURE_BINDINGS], legacyDoubleTap)
        val doubleTapEnabled = gestures.bindingFor(HomeGestureTrigger.DOUBLE_TAP).action == HomeGestureAction.LOCK_SCREEN

        val wpMode = runCatching {
            WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.CLEAN_CANVAS.name)
        }.getOrDefault(WallpaperMode.CLEAN_CANVAS)
        val wpPreset = runCatching {
            WallpaperPreset.valueOf(prefs[Keys.WALLPAPER_PRESET] ?: WallpaperPreset.NIGHT_OCEAN.name)
        }.getOrDefault(WallpaperPreset.NIGHT_OCEAN)
        val wpCustomPath = prefs[Keys.WALLPAPER_CUSTOM_PATH]?.takeIf { it.isNotBlank() }
        val wpScrim = (prefs[Keys.WALLPAPER_SCRIM] ?: 0.28f).coerceIn(0f, 0.75f)
        val widgets = HomeWidgetEntry.decodeList(prefs[Keys.HOME_WIDGETS])

        ZarPreferences(
            themeMode = mode,
            autoFocusKeyboard = prefs[Keys.AUTO_FOCUS] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
            wifiPreferHttps = prefs[Keys.WIFI_HTTPS] ?: true,
            wifiRequirePin = prefs[Keys.WIFI_PIN] ?: false,
            contactsPermissionAskedBefore = prefs[Keys.CONTACTS_ASKED] ?: false,
            doubleTapToLock = doubleTapEnabled,
            gestureConfig = gestures,
            wallpaperConfig = WallpaperConfig(
                mode = wpMode,
                preset = wpPreset,
                customImagePath = wpCustomPath,
                scrimAlpha = wpScrim
            ),
            homeWidgets = widgets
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
        context.zarDataStore.edit { prefs ->
            prefs[Keys.DOUBLE_TAP_LOCK] = enabled
            val current = HomeGestureConfig.decode(prefs[Keys.GESTURE_BINDINGS], enabled)
            val updated = current.withBinding(
                HomeGestureTrigger.DOUBLE_TAP,
                GestureBinding(if (enabled) HomeGestureAction.LOCK_SCREEN else HomeGestureAction.NONE)
            )
            prefs[Keys.GESTURE_BINDINGS] = updated.encode()
        }
    }

    suspend fun setGestureBinding(trigger: HomeGestureTrigger, binding: GestureBinding) {
        context.zarDataStore.edit { prefs ->
            val current = HomeGestureConfig.decode(
                prefs[Keys.GESTURE_BINDINGS],
                prefs[Keys.DOUBLE_TAP_LOCK] ?: true
            )
            val updated = current.withBinding(trigger, binding)
            prefs[Keys.GESTURE_BINDINGS] = updated.encode()
            if (trigger == HomeGestureTrigger.DOUBLE_TAP) {
                prefs[Keys.DOUBLE_TAP_LOCK] = binding.action == HomeGestureAction.LOCK_SCREEN
            }
        }
    }

    suspend fun resetGesturesToDefault() {
        context.zarDataStore.edit { prefs ->
            val defaults = HomeGestureConfig()
            prefs[Keys.GESTURE_BINDINGS] = defaults.encode()
            prefs[Keys.DOUBLE_TAP_LOCK] = true
        }
    }

    suspend fun setWallpaperConfig(config: WallpaperConfig) {
        context.zarDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_MODE] = config.mode.name
            prefs[Keys.WALLPAPER_PRESET] = config.preset.name
            prefs[Keys.WALLPAPER_CUSTOM_PATH] = config.customImagePath.orEmpty()
            prefs[Keys.WALLPAPER_SCRIM] = config.scrimAlpha.coerceIn(0f, 0.75f)
        }
    }

    suspend fun setHomeWidgets(widgets: List<HomeWidgetEntry>) {
        context.zarDataStore.edit { prefs ->
            prefs[Keys.HOME_WIDGETS] = HomeWidgetEntry.encodeList(widgets)
        }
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
            it[Keys.GESTURE_BINDINGS] = prefs.gestureConfig.encode()
            it[Keys.WALLPAPER_MODE] = prefs.wallpaperConfig.mode.name
            it[Keys.WALLPAPER_PRESET] = prefs.wallpaperConfig.preset.name
            it[Keys.WALLPAPER_SCRIM] = prefs.wallpaperConfig.scrimAlpha
        }
    }
}
