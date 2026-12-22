package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Semantic Micro-Haptic Grammar for Zar:
 * Distinct tactile signatures let the user feel scrub ticks, stage-1 detents,
 * deep stage-2 / pin locks, confirmations, and boundary bumps without looking.
 */
@Immutable
class ZarHapticController(
    private val view: View,
    private val enabled: Boolean
) {
    /** Crisp watch-gear tick for cursor scrubbing, filmstrip, A-Z wave, and dot fan chips. */
    fun tick() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }

    /** Stage-1 tactile detent when crossing a swipe threshold or snap point. */
    fun detent() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Deep mechanical lock for Stage-2 progressive swipe, preview pinning, and background handoff. */
    fun stage2Lock() {
        if (!enabled) return
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                HapticFeedbackConstants.TOGGLE_ON
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                HapticFeedbackConstants.CONFIRM
            else -> HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    /** Subtle rubber-band bump at list edges or unavailable boundary directions. */
    fun softBump() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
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
