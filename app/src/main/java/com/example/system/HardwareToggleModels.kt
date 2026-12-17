package com.example.system

import androidx.compose.runtime.Immutable

enum class HardwareToggleId {
    TORCH,
    WIFI,
    BLUETOOTH,
    LOCATION,
    NFC,
    AIRPLANE,
    BATTERY_SAVER,
    DND,
    RINGER_SILENT,
    MEDIA_MUTE,
    AUTO_ROTATE,
    AUTO_BRIGHTNESS,
    DARK_THEME,
    DOUBLE_TAP_LOCK
}

@Immutable
data class HardwareToggleItem(
    val id: HardwareToggleId,
    val title: String,
    val subtitle: String,
    val commandHint: String,
    val isOn: Boolean,
    val canToggleDirectly: Boolean,
    val statusLabel: String,
    val keywords: String
)
