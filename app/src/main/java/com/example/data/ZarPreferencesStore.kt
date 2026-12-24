package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.grammar.BangEngine
import com.example.grammar.BangEntry
import com.example.system.CustomQuickAction
import com.example.system.GestureBinding
import com.example.system.HomeGestureAction
import com.example.system.HomeGestureConfig
import com.example.system.HomeGestureTrigger
import com.example.system.HomeWidgetEntry
import com.example.system.QuickActionTarget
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
    val dynamicColorEnabled: Boolean = true,
    val translucentSurfaces: Boolean = true,
    val showFileThumbnails: Boolean = true,
    val highlightMatchText: Boolean = true,
    val fuzzySearchEnabled: Boolean = true,
    val dismissKeyboardOnScroll: Boolean = true,
    val autoFocusKeyboard: Boolean = false,
    val autoLaunchSingleApp: Boolean = false,
    val showFavoriteAppsRow: Boolean = false,
    val showQuickCommandStrip: Boolean = false,
    val showClipboardPill: Boolean = false,
    val bangsEnabled: Boolean = true,
    val clipboardHistoryEnabled: Boolean = true,
    val capsuleGesturesEnabled: Boolean = true,
    val workspacesEnabled: Boolean = true,
    val thumbFirstResults: Boolean = true,
    val cursorScrubberEnabled: Boolean = true,
    val dotQuickMenuEnabled: Boolean = true,
    val springAnimationsEnabled: Boolean = true,
    val capsuleAuraEnabled: Boolean = true,
    val frostedGlassBlurEnabled: Boolean = true,
    val dynamicStatusPillEnabled: Boolean = true,
    val liveTokenPillsEnabled: Boolean = true,
    val swipeRowActionsEnabled: Boolean = true,
    val autoWallpaperContrastEnabled: Boolean = true,
    val leftHandedMode: Boolean = false,
    val eyecandyEffectsEnabled: Boolean = true,
    val hapticFeedback: Boolean = true,
    val tactileSoundEnabled: Boolean = true,
    val edgeWheelEnabled: Boolean = false,
    val edgeWheelVerticalPosition: Float = 0.66f,
    val edgeWheelSensitivity: Float = 1.0f,
    val wifiPreferHttps: Boolean = true,
    val wifiRequirePin: Boolean = false,
    val contactsPermissionAskedBefore: Boolean = false,
    val doubleTapToLock: Boolean = true,
    val gestureConfig: HomeGestureConfig = HomeGestureConfig(),
    val wallpaperConfig: WallpaperConfig = WallpaperConfig(),
    val homeWidgets: List<HomeWidgetEntry> = emptyList(),
    val clipboardHistory: List<ClipboardVaultEntry> = emptyList(),
    val snippets: List<SnippetEntry> = emptyList(),
    val customBangs: List<BangEntry> = emptyList(),
    val workspaces: List<WorkspaceSpace> = WorkspaceSpace.defaultSpaces(),
    val activeSpaceId: String = WorkspaceSpace.DEFAULT_HOME_ID,
    val quickActions: List<CustomQuickAction> = CustomQuickAction.defaultActions(),
    val contactDefaultChannels: Map<String, String> = emptyMap()
) {
    val activeSpace: WorkspaceSpace
        get() = workspaces.firstOrNull { it.id == activeSpaceId } ?: workspaces.first()

    fun enabledActionsFor(target: QuickActionTarget): List<CustomQuickAction> =
        quickActions.filter { it.target == target && it.enabled }
}

class ZarPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val TRANSLUCENT_SURFACES = booleanPreferencesKey("translucent_surfaces")
        val FILE_THUMBNAILS = booleanPreferencesKey("show_file_thumbnails")
        val HIGHLIGHT_MATCH = booleanPreferencesKey("highlight_match_text")
        val FUZZY_SEARCH = booleanPreferencesKey("fuzzy_search_enabled")
        val DISMISS_IME_SCROLL = booleanPreferencesKey("dismiss_keyboard_on_scroll")
        val AUTO_FOCUS = booleanPreferencesKey("auto_focus_keyboard")
        val AUTO_LAUNCH_SINGLE = booleanPreferencesKey("auto_launch_single_app")
        val FAVORITE_APPS_ROW = booleanPreferencesKey("show_favorite_apps_row")
        val QUICK_COMMAND_STRIP = booleanPreferencesKey("show_quick_command_strip")
        val CLIPBOARD_PILL = booleanPreferencesKey("show_clipboard_pill")
        val BANGS_ENABLED = booleanPreferencesKey("bangs_enabled")
        val CLIPBOARD_HISTORY_ENABLED = booleanPreferencesKey("clipboard_history_enabled")
        val CAPSULE_GESTURES_ENABLED = booleanPreferencesKey("capsule_gestures_enabled")
        val WORKSPACES_ENABLED = booleanPreferencesKey("workspaces_enabled")
        val THUMB_FIRST_RESULTS = booleanPreferencesKey("thumb_first_results")
        val CURSOR_SCRUBBER_ENABLED = booleanPreferencesKey("cursor_scrubber_enabled")
        val DOT_QUICK_MENU_ENABLED = booleanPreferencesKey("dot_quick_menu_enabled")
        val SPRING_ANIMATIONS_ENABLED = booleanPreferencesKey("spring_animations_enabled")
        val CAPSULE_AURA_ENABLED = booleanPreferencesKey("capsule_aura_enabled")
        val FROSTED_GLASS_BLUR_ENABLED = booleanPreferencesKey("frosted_glass_blur_enabled")
        val DYNAMIC_STATUS_PILL_ENABLED = booleanPreferencesKey("dynamic_status_pill_enabled")
        val LIVE_TOKEN_PILLS_ENABLED = booleanPreferencesKey("live_token_pills_enabled")
        val SWIPE_ROW_ACTIONS_ENABLED = booleanPreferencesKey("swipe_row_actions_enabled")
        val AUTO_WALLPAPER_CONTRAST_ENABLED = booleanPreferencesKey("auto_wallpaper_contrast_enabled")
        val LEFT_HANDED_MODE = booleanPreferencesKey("left_handed_mode")
        val EYECANDY_EFFECTS_ENABLED = booleanPreferencesKey("eyecandy_effects_enabled")
        val HAPTIC = booleanPreferencesKey("haptic_feedback")
        val TACTILE_SOUND = booleanPreferencesKey("tactile_sound_enabled")
        val EDGE_WHEEL_ENABLED = booleanPreferencesKey("edge_wheel_enabled")
        val EDGE_WHEEL_VERTICAL_POS = floatPreferencesKey("edge_wheel_vertical_pos")
        val EDGE_WHEEL_SENSITIVITY = floatPreferencesKey("edge_wheel_sensitivity")
        val CONTACT_DEFAULT_CHANNELS = stringPreferencesKey("contact_default_channels_v1")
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
        val CLIPBOARD_HISTORY = stringPreferencesKey("clipboard_history_v1")
        val SNIPPETS = stringPreferencesKey("snippets_v1")
        val CUSTOM_BANGS = stringPreferencesKey("custom_bangs_v1")
        val WORKSPACES = stringPreferencesKey("workspaces_v1")
        val ACTIVE_SPACE_ID = stringPreferencesKey("active_space_id_v1")
        val QUICK_ACTIONS = stringPreferencesKey("quick_actions_v1")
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
        val wpConfig = WallpaperConfig(
            mode = wpMode,
            preset = wpPreset,
            customImagePath = wpCustomPath,
            scrimAlpha = wpScrim
        )
        val widgets = HomeWidgetEntry.decodeList(prefs[Keys.HOME_WIDGETS])
        val spaces = WorkspaceSpace.decodeList(prefs[Keys.WORKSPACES], wpConfig, widgets)
        val activeSpaceId = prefs[Keys.ACTIVE_SPACE_ID]?.takeIf { id -> spaces.any { it.id == id } }
            ?: spaces.first().id

        ZarPreferences(
            themeMode = mode,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
            translucentSurfaces = prefs[Keys.TRANSLUCENT_SURFACES] ?: true,
            showFileThumbnails = prefs[Keys.FILE_THUMBNAILS] ?: true,
            highlightMatchText = prefs[Keys.HIGHLIGHT_MATCH] ?: true,
            fuzzySearchEnabled = prefs[Keys.FUZZY_SEARCH] ?: true,
            dismissKeyboardOnScroll = prefs[Keys.DISMISS_IME_SCROLL] ?: true,
            autoFocusKeyboard = prefs[Keys.AUTO_FOCUS] ?: false,
            autoLaunchSingleApp = prefs[Keys.AUTO_LAUNCH_SINGLE] ?: false,
            showFavoriteAppsRow = prefs[Keys.FAVORITE_APPS_ROW] ?: false,
            showQuickCommandStrip = prefs[Keys.QUICK_COMMAND_STRIP] ?: false,
            showClipboardPill = prefs[Keys.CLIPBOARD_PILL] ?: false,
            bangsEnabled = prefs[Keys.BANGS_ENABLED] ?: true,
            clipboardHistoryEnabled = prefs[Keys.CLIPBOARD_HISTORY_ENABLED] ?: true,
            capsuleGesturesEnabled = prefs[Keys.CAPSULE_GESTURES_ENABLED] ?: true,
            workspacesEnabled = prefs[Keys.WORKSPACES_ENABLED] ?: true,
            thumbFirstResults = prefs[Keys.THUMB_FIRST_RESULTS] ?: true,
            cursorScrubberEnabled = prefs[Keys.CURSOR_SCRUBBER_ENABLED] ?: true,
            dotQuickMenuEnabled = prefs[Keys.DOT_QUICK_MENU_ENABLED] ?: true,
            springAnimationsEnabled = prefs[Keys.SPRING_ANIMATIONS_ENABLED] ?: true,
            capsuleAuraEnabled = prefs[Keys.CAPSULE_AURA_ENABLED] ?: true,
            frostedGlassBlurEnabled = prefs[Keys.FROSTED_GLASS_BLUR_ENABLED] ?: true,
            dynamicStatusPillEnabled = prefs[Keys.DYNAMIC_STATUS_PILL_ENABLED] ?: true,
            liveTokenPillsEnabled = prefs[Keys.LIVE_TOKEN_PILLS_ENABLED] ?: true,
            swipeRowActionsEnabled = prefs[Keys.SWIPE_ROW_ACTIONS_ENABLED] ?: true,
            autoWallpaperContrastEnabled = prefs[Keys.AUTO_WALLPAPER_CONTRAST_ENABLED] ?: true,
            leftHandedMode = prefs[Keys.LEFT_HANDED_MODE] ?: false,
            eyecandyEffectsEnabled = prefs[Keys.EYECANDY_EFFECTS_ENABLED] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC] ?: true,
            tactileSoundEnabled = prefs[Keys.TACTILE_SOUND] ?: true,
            edgeWheelEnabled = prefs[Keys.EDGE_WHEEL_ENABLED] ?: false,
            edgeWheelVerticalPosition = (prefs[Keys.EDGE_WHEEL_VERTICAL_POS] ?: 0.66f).coerceIn(0.20f, 0.86f),
            edgeWheelSensitivity = (prefs[Keys.EDGE_WHEEL_SENSITIVITY] ?: 1.0f).coerceIn(0.65f, 1.50f),
            wifiPreferHttps = prefs[Keys.WIFI_HTTPS] ?: true,
            wifiRequirePin = prefs[Keys.WIFI_PIN] ?: false,
            contactsPermissionAskedBefore = prefs[Keys.CONTACTS_ASKED] ?: false,
            doubleTapToLock = doubleTapEnabled,
            gestureConfig = gestures,
            wallpaperConfig = wpConfig,
            homeWidgets = widgets,
            clipboardHistory = ClipboardVaultEntry.decodeList(prefs[Keys.CLIPBOARD_HISTORY]),
            snippets = SnippetEntry.decodeList(prefs[Keys.SNIPPETS]),
            customBangs = BangEngine.decodeCustomList(prefs[Keys.CUSTOM_BANGS]),
            workspaces = spaces,
            activeSpaceId = activeSpaceId,
            quickActions = CustomQuickAction.decodeList(prefs[Keys.QUICK_ACTIONS]),
            contactDefaultChannels = decodeStringMap(prefs[Keys.CONTACT_DEFAULT_CHANNELS])
        )
    }

    suspend fun getOnce(): ZarPreferences = preferences.first()

    suspend fun setThemeMode(mode: ZarThemeMode) {
        context.zarDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setTranslucentSurfaces(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.TRANSLUCENT_SURFACES] = enabled }
    }

    suspend fun setShowFileThumbnails(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.FILE_THUMBNAILS] = enabled }
    }

    suspend fun setHighlightMatchText(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.HIGHLIGHT_MATCH] = enabled }
    }

    suspend fun setFuzzySearchEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.FUZZY_SEARCH] = enabled }
    }

    suspend fun setDismissKeyboardOnScroll(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.DISMISS_IME_SCROLL] = enabled }
    }

    suspend fun setAutoFocusKeyboard(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.AUTO_FOCUS] = enabled }
    }

    suspend fun setAutoLaunchSingleApp(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.AUTO_LAUNCH_SINGLE] = enabled }
    }

    suspend fun setShowFavoriteAppsRow(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.FAVORITE_APPS_ROW] = enabled }
    }

    suspend fun setShowQuickCommandStrip(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.QUICK_COMMAND_STRIP] = enabled }
    }

    suspend fun setShowClipboardPill(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.CLIPBOARD_PILL] = enabled }
    }

    suspend fun setBangsEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.BANGS_ENABLED] = enabled }
    }

    suspend fun setClipboardHistoryEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.CLIPBOARD_HISTORY_ENABLED] = enabled }
    }

    suspend fun setCapsuleGesturesEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.CAPSULE_GESTURES_ENABLED] = enabled }
    }

    suspend fun setWorkspacesEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.WORKSPACES_ENABLED] = enabled }
    }

    suspend fun setThumbFirstResults(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.THUMB_FIRST_RESULTS] = enabled }
    }

    suspend fun setCursorScrubberEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.CURSOR_SCRUBBER_ENABLED] = enabled }
    }

    suspend fun setDotQuickMenuEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.DOT_QUICK_MENU_ENABLED] = enabled }
    }

    suspend fun setSpringAnimationsEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.SPRING_ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setCapsuleAuraEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.CAPSULE_AURA_ENABLED] = enabled }
    }

    suspend fun setFrostedGlassBlurEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.FROSTED_GLASS_BLUR_ENABLED] = enabled }
    }

    suspend fun setDynamicStatusPillEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.DYNAMIC_STATUS_PILL_ENABLED] = enabled }
    }

    suspend fun setLiveTokenPillsEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.LIVE_TOKEN_PILLS_ENABLED] = enabled }
    }

    suspend fun setSwipeRowActionsEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.SWIPE_ROW_ACTIONS_ENABLED] = enabled }
    }

    suspend fun setAutoWallpaperContrastEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.AUTO_WALLPAPER_CONTRAST_ENABLED] = enabled }
    }

    suspend fun setLeftHandedMode(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.LEFT_HANDED_MODE] = enabled }
    }

    suspend fun setEyecandyEffectsEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.EYECANDY_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.HAPTIC] = enabled }
    }

    suspend fun setTactileSoundEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.TACTILE_SOUND] = enabled }
    }

    suspend fun setEdgeWheelEnabled(enabled: Boolean) {
        context.zarDataStore.edit { it[Keys.EDGE_WHEEL_ENABLED] = enabled }
    }

    suspend fun setEdgeWheelVerticalPosition(position: Float) {
        context.zarDataStore.edit { it[Keys.EDGE_WHEEL_VERTICAL_POS] = position.coerceIn(0.20f, 0.86f) }
    }

    suspend fun setEdgeWheelSensitivity(sensitivity: Float) {
        context.zarDataStore.edit { it[Keys.EDGE_WHEEL_SENSITIVITY] = sensitivity.coerceIn(0.65f, 1.50f) }
    }

    suspend fun setContactDefaultChannel(contactId: String, actionId: String?) {
        context.zarDataStore.edit { prefs ->
            val current = decodeStringMap(prefs[Keys.CONTACT_DEFAULT_CHANNELS]).toMutableMap()
            if (actionId.isNullOrBlank()) current.remove(contactId) else current[contactId] = actionId
            prefs[Keys.CONTACT_DEFAULT_CHANNELS] = encodeStringMap(current)
        }
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("\n")
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0 || idx >= line.lastIndex) null
                else line.substring(0, idx) to line.substring(idx + 1)
            }
            .toMap()
    }

    private fun encodeStringMap(map: Map<String, String>): String =
        map.entries.joinToString("\n") { (k, v) -> "${k.replace("\n", "")}=${v.replace("\n", "")}" }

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
            // Keep active workspace space synced
            val widgets = HomeWidgetEntry.decodeList(prefs[Keys.HOME_WIDGETS])
            val spaces = WorkspaceSpace.decodeList(prefs[Keys.WORKSPACES], config, widgets)
            val activeId = prefs[Keys.ACTIVE_SPACE_ID] ?: spaces.first().id
            val updatedSpaces = spaces.map { sp ->
                if (sp.id == activeId) sp.copy(wallpaperConfig = config) else sp
            }
            prefs[Keys.WORKSPACES] = WorkspaceSpace.encodeList(updatedSpaces)
        }
    }

    suspend fun setHomeWidgets(widgets: List<HomeWidgetEntry>) {
        context.zarDataStore.edit { prefs ->
            prefs[Keys.HOME_WIDGETS] = HomeWidgetEntry.encodeList(widgets)
            val wpMode = runCatching {
                WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.CLEAN_CANVAS.name)
            }.getOrDefault(WallpaperMode.CLEAN_CANVAS)
            val wpPreset = runCatching {
                WallpaperPreset.valueOf(prefs[Keys.WALLPAPER_PRESET] ?: WallpaperPreset.NIGHT_OCEAN.name)
            }.getOrDefault(WallpaperPreset.NIGHT_OCEAN)
            val wp = WallpaperConfig(
                mode = wpMode,
                preset = wpPreset,
                customImagePath = prefs[Keys.WALLPAPER_CUSTOM_PATH]?.takeIf { it.isNotBlank() },
                scrimAlpha = (prefs[Keys.WALLPAPER_SCRIM] ?: 0.28f).coerceIn(0f, 0.75f)
            )
            val spaces = WorkspaceSpace.decodeList(prefs[Keys.WORKSPACES], wp, widgets)
            val activeId = prefs[Keys.ACTIVE_SPACE_ID] ?: spaces.first().id
            val updatedSpaces = spaces.map { sp ->
                if (sp.id == activeId) sp.copy(homeWidgets = widgets) else sp
            }
            prefs[Keys.WORKSPACES] = WorkspaceSpace.encodeList(updatedSpaces)
        }
    }

    // ---- #2 Clipboard History & Snippets ----

    suspend fun recordClipboardText(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank() || cleaned.length > 2000) return
        context.zarDataStore.edit { prefs ->
            if (prefs[Keys.CLIPBOARD_HISTORY_ENABLED] == false) return@edit
            val current = ClipboardVaultEntry.decodeList(prefs[Keys.CLIPBOARD_HISTORY])
            val filtered = current.filterNot { it.text == cleaned }
            val entry = ClipboardVaultEntry(
                id = "${System.currentTimeMillis()}_${cleaned.hashCode().toUInt()}",
                text = cleaned,
                timestampMs = System.currentTimeMillis()
            )
            prefs[Keys.CLIPBOARD_HISTORY] = ClipboardVaultEntry.encodeList(listOf(entry) + filtered)
        }
    }

    suspend fun deleteClipboardEntry(id: String) {
        context.zarDataStore.edit { prefs ->
            val updated = ClipboardVaultEntry.decodeList(prefs[Keys.CLIPBOARD_HISTORY]).filterNot { it.id == id }
            prefs[Keys.CLIPBOARD_HISTORY] = ClipboardVaultEntry.encodeList(updated)
        }
    }

    suspend fun clearClipboardHistory() {
        context.zarDataStore.edit { it[Keys.CLIPBOARD_HISTORY] = "" }
    }

    suspend fun saveSnippet(entry: SnippetEntry) {
        val trig = entry.trigger.trim()
        val content = entry.content.trim()
        if (trig.isBlank() || content.isBlank()) return
        context.zarDataStore.edit { prefs ->
            val current = SnippetEntry.decodeList(prefs[Keys.SNIPPETS])
            val updated = listOf(entry.copy(trigger = trig, title = entry.title.trim().ifBlank { trig }, content = content)) +
                current.filterNot { it.normalizedTrigger == entry.normalizedTrigger }
            prefs[Keys.SNIPPETS] = SnippetEntry.encodeList(updated)
        }
    }

    suspend fun deleteSnippet(trigger: String) {
        val norm = com.example.grammar.ZarTokenizer.normalize(trigger)
        context.zarDataStore.edit { prefs ->
            val updated = SnippetEntry.decodeList(prefs[Keys.SNIPPETS]).filterNot { it.normalizedTrigger == norm }
            prefs[Keys.SNIPPETS] = SnippetEntry.encodeList(updated)
        }
    }

    // ---- #4 Custom Bangs ----

    suspend fun saveCustomBang(entry: BangEntry) {
        val norm = BangEngine.normalizeTrigger(entry.trigger)
        if (norm.isBlank() || entry.urlTemplate.isBlank()) return
        context.zarDataStore.edit { prefs ->
            val current = BangEngine.decodeCustomList(prefs[Keys.CUSTOM_BANGS])
            val clean = entry.copy(trigger = norm, label = entry.label.trim().ifBlank { norm.uppercase() }, isBuiltIn = false)
            val updated = listOf(clean) + current.filterNot { BangEngine.normalizeTrigger(it.trigger) == norm }
            prefs[Keys.CUSTOM_BANGS] = BangEngine.encodeCustomList(updated)
        }
    }

    suspend fun deleteCustomBang(trigger: String) {
        val norm = BangEngine.normalizeTrigger(trigger)
        context.zarDataStore.edit { prefs ->
            val updated = BangEngine.decodeCustomList(prefs[Keys.CUSTOM_BANGS])
                .filterNot { BangEngine.normalizeTrigger(it.trigger) == norm }
            prefs[Keys.CUSTOM_BANGS] = BangEngine.encodeCustomList(updated)
        }
    }

    // ---- #5 Workspaces / Spaces ----

    suspend fun switchWorkspace(targetSpaceId: String): WorkspaceSpace? {
        var switched: WorkspaceSpace? = null
        context.zarDataStore.edit { prefs ->
            val currentWidgets = HomeWidgetEntry.decodeList(prefs[Keys.HOME_WIDGETS])
            val currentWp = WallpaperConfig(
                mode = runCatching { WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.CLEAN_CANVAS.name) }.getOrDefault(WallpaperMode.CLEAN_CANVAS),
                preset = runCatching { WallpaperPreset.valueOf(prefs[Keys.WALLPAPER_PRESET] ?: WallpaperPreset.NIGHT_OCEAN.name) }.getOrDefault(WallpaperPreset.NIGHT_OCEAN),
                customImagePath = prefs[Keys.WALLPAPER_CUSTOM_PATH]?.takeIf { it.isNotBlank() },
                scrimAlpha = (prefs[Keys.WALLPAPER_SCRIM] ?: 0.28f).coerceIn(0f, 0.75f)
            )
            val spaces = WorkspaceSpace.decodeList(prefs[Keys.WORKSPACES], currentWp, currentWidgets)
            val currentId = prefs[Keys.ACTIVE_SPACE_ID] ?: spaces.first().id
            // Save current live state back into currentId before switching
            val savedSpaces = spaces.map { sp ->
                if (sp.id == currentId) sp.copy(wallpaperConfig = currentWp, homeWidgets = currentWidgets) else sp
            }
            val target = savedSpaces.firstOrNull { it.id == targetSpaceId } ?: return@edit
            switched = target
            prefs[Keys.WORKSPACES] = WorkspaceSpace.encodeList(savedSpaces)
            prefs[Keys.ACTIVE_SPACE_ID] = target.id
            prefs[Keys.HOME_WIDGETS] = HomeWidgetEntry.encodeList(target.homeWidgets)
            prefs[Keys.WALLPAPER_MODE] = target.wallpaperConfig.mode.name
            prefs[Keys.WALLPAPER_PRESET] = target.wallpaperConfig.preset.name
            prefs[Keys.WALLPAPER_CUSTOM_PATH] = target.wallpaperConfig.customImagePath.orEmpty()
            prefs[Keys.WALLPAPER_SCRIM] = target.wallpaperConfig.scrimAlpha
        }
        return switched
    }

    suspend fun cycleWorkspace(step: Int = 1): WorkspaceSpace? {
        val current = getOnce()
        val spaces = current.workspaces
        if (spaces.size <= 1) return spaces.firstOrNull()
        val idx = spaces.indexOfFirst { it.id == current.activeSpaceId }.coerceAtLeast(0)
        val nextIdx = (idx + step + spaces.size) % spaces.size
        return switchWorkspace(spaces[nextIdx].id)
    }

    suspend fun markContactsPermissionAsked() {
        context.zarDataStore.edit { it[Keys.CONTACTS_ASKED] = true }
    }

    suspend fun toggleQuickAction(id: String, enabled: Boolean) {
        context.zarDataStore.edit { prefs ->
            val current = CustomQuickAction.decodeList(prefs[Keys.QUICK_ACTIONS])
            val updated = current.map { if (it.id == id) it.copy(enabled = enabled) else it }
            prefs[Keys.QUICK_ACTIONS] = CustomQuickAction.encodeList(updated)
        }
    }

    suspend fun addCustomQuickAction(
        target: QuickActionTarget,
        label: String,
        uriTemplate: String,
        iconKey: String
    ) {
        val cleanLabel = label.trim()
        val cleanUri = uriTemplate.trim()
        if (cleanLabel.isEmpty() || cleanUri.isEmpty()) return
        context.zarDataStore.edit { prefs ->
            val current = CustomQuickAction.decodeList(prefs[Keys.QUICK_ACTIONS])
            val next = CustomQuickAction(
                id = "custom_${System.currentTimeMillis()}",
                target = target,
                label = cleanLabel,
                iconKey = iconKey.ifBlank { "bolt" },
                uriTemplate = cleanUri,
                enabled = true,
                isBuiltIn = false
            )
            prefs[Keys.QUICK_ACTIONS] = CustomQuickAction.encodeList(current + next)
        }
    }

    suspend fun deleteCustomQuickAction(id: String) {
        context.zarDataStore.edit { prefs ->
            val current = CustomQuickAction.decodeList(prefs[Keys.QUICK_ACTIONS])
            val updated = current.filterNot { it.id == id && !it.isBuiltIn }
            prefs[Keys.QUICK_ACTIONS] = CustomQuickAction.encodeList(updated)
        }
    }

    suspend fun applyAll(prefs: ZarPreferences) {
        context.zarDataStore.edit {
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.DYNAMIC_COLOR] = prefs.dynamicColorEnabled
            it[Keys.TRANSLUCENT_SURFACES] = prefs.translucentSurfaces
            it[Keys.FILE_THUMBNAILS] = prefs.showFileThumbnails
            it[Keys.HIGHLIGHT_MATCH] = prefs.highlightMatchText
            it[Keys.FUZZY_SEARCH] = prefs.fuzzySearchEnabled
            it[Keys.DISMISS_IME_SCROLL] = prefs.dismissKeyboardOnScroll
            it[Keys.AUTO_FOCUS] = prefs.autoFocusKeyboard
            it[Keys.AUTO_LAUNCH_SINGLE] = prefs.autoLaunchSingleApp
            it[Keys.FAVORITE_APPS_ROW] = prefs.showFavoriteAppsRow
            it[Keys.QUICK_COMMAND_STRIP] = prefs.showQuickCommandStrip
            it[Keys.CLIPBOARD_PILL] = prefs.showClipboardPill
            it[Keys.BANGS_ENABLED] = prefs.bangsEnabled
            it[Keys.CLIPBOARD_HISTORY_ENABLED] = prefs.clipboardHistoryEnabled
            it[Keys.CAPSULE_GESTURES_ENABLED] = prefs.capsuleGesturesEnabled
            it[Keys.WORKSPACES_ENABLED] = prefs.workspacesEnabled
            it[Keys.THUMB_FIRST_RESULTS] = prefs.thumbFirstResults
            it[Keys.CURSOR_SCRUBBER_ENABLED] = prefs.cursorScrubberEnabled
            it[Keys.DOT_QUICK_MENU_ENABLED] = prefs.dotQuickMenuEnabled
            it[Keys.SPRING_ANIMATIONS_ENABLED] = prefs.springAnimationsEnabled
            it[Keys.CAPSULE_AURA_ENABLED] = prefs.capsuleAuraEnabled
            it[Keys.FROSTED_GLASS_BLUR_ENABLED] = prefs.frostedGlassBlurEnabled
            it[Keys.DYNAMIC_STATUS_PILL_ENABLED] = prefs.dynamicStatusPillEnabled
            it[Keys.HAPTIC] = prefs.hapticFeedback
            it[Keys.WIFI_HTTPS] = prefs.wifiPreferHttps
            it[Keys.WIFI_PIN] = prefs.wifiRequirePin
            it[Keys.DOUBLE_TAP_LOCK] = prefs.doubleTapToLock
            it[Keys.GESTURE_BINDINGS] = prefs.gestureConfig.encode()
            it[Keys.WALLPAPER_MODE] = prefs.wallpaperConfig.mode.name
            it[Keys.WALLPAPER_PRESET] = prefs.wallpaperConfig.preset.name
            it[Keys.WALLPAPER_SCRIM] = prefs.wallpaperConfig.scrimAlpha
            it[Keys.SNIPPETS] = SnippetEntry.encodeList(prefs.snippets)
            it[Keys.CUSTOM_BANGS] = BangEngine.encodeCustomList(prefs.customBangs)
        }
    }
}
