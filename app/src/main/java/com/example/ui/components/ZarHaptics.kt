package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Semantic tactile feedback language for Zar:
 * Distinct haptic signatures let the user feel token locks, swipe detents, confirmations,
 * and destructive/error feedback without even looking at the screen.
 */
@Immutable
class ZarHapticController(
    private val view: View,
    private val enabled: Boolean
) {
    /** Crisp mechanical tick for cursor scrubbing, dot menu chips, and token snaps. */
    fun tick() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }

    /** Tactile detent when crossing a swipe-to-action threshold or snap point. */
    fun detent() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Satisfying confirmation pulse for ghost completion lock-in or completed action. */
    fun confirm() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    /** Short cautionary pulse for clearing input, errors, or destructive actions. */
    fun reject() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    /** Classic long-press feedback for contextual previews and hold menus. */
    fun longPress() {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun rememberZarHaptics(enabled: Boolean): ZarHapticController {
    val view = LocalView.current
    return remember(view, enabled) { ZarHapticController(view, enabled) }
}
