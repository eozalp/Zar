package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.AirplanemodeInactive
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoNotDisturbOff
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.system.HardwareToggleId

fun hardwareToggleLeadingIcon(id: HardwareToggleId, isOn: Boolean): ImageVector = when (id) {
    HardwareToggleId.TORCH -> if (isOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff
    HardwareToggleId.WIFI -> if (isOn) Icons.Default.Wifi else Icons.Default.WifiOff
    HardwareToggleId.BLUETOOTH -> if (isOn) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled
    HardwareToggleId.LOCATION -> if (isOn) Icons.Default.LocationOn else Icons.Default.LocationOff
    HardwareToggleId.NFC -> Icons.Default.Nfc
    HardwareToggleId.AIRPLANE -> if (isOn) Icons.Default.AirplanemodeActive else Icons.Default.AirplanemodeInactive
    HardwareToggleId.BATTERY_SAVER -> Icons.Default.BatterySaver
    HardwareToggleId.DND -> if (isOn) Icons.Default.DoNotDisturbOn else Icons.Default.DoNotDisturbOff
    HardwareToggleId.RINGER_SILENT -> if (isOn) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive
    HardwareToggleId.MEDIA_MUTE -> if (isOn) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
    HardwareToggleId.AUTO_ROTATE -> if (isOn) Icons.Default.ScreenRotation else Icons.Default.ScreenLockRotation
    HardwareToggleId.AUTO_BRIGHTNESS -> if (isOn) Icons.Default.BrightnessAuto else Icons.Default.BrightnessMedium
    HardwareToggleId.DARK_THEME -> if (isOn) Icons.Default.DarkMode else Icons.Default.LightMode
    HardwareToggleId.DOUBLE_TAP_LOCK -> Icons.Default.ScreenLockPortrait
}

/**
 * Tactile inline ON/OFF toggle icon button placed right next to toggleable hardware actions.
 * Guarantees 48dp minimum touch target via IconButton while rendering a crisp animated toggle glyph.
 */
@Composable
fun HardwareInlineToggleIconButton(
    toggleId: HardwareToggleId,
    title: String,
    isOn: Boolean,
    hapticEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val tint by animateColorAsState(
        targetValue = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(durationMillis = 180),
        label = "hwToggleTint"
    )

    IconButton(
        onClick = {
            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggle(!isOn)
        },
        modifier = modifier.testTag("hw_toggle_btn_${toggleId.name}")
    ) {
        Icon(
            imageVector = if (isOn) Icons.Default.ToggleOn else Icons.Default.ToggleOff,
            contentDescription = if (isOn) "$title açık, kapatmak için dokun" else "$title kapalı, açmak için dokun",
            tint = tint,
            modifier = Modifier.size(34.dp)
        )
    }
}
