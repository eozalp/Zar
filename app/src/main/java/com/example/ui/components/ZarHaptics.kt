package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/**
 * Controls procedural Braun / Sony tactile mechanical sound effects across all instruments.
 * Provided at the root from ZarPreferences.tactileSoundEnabled.
 */
val LocalZarTactileSoundEnabled = staticCompositionLocalOf { true }

/**
 * Semantic Micro-Haptic + Procedural Mechanical Audio Grammar for Zar:
 * Distinct tactile + acoustic signatures let the user feel and hear watch-gear ticks,
 * Braun slide switches, tape-deck keys, cassette ejects, and safety latches without looking.
 */
@Immutable
class ZarHapticController(
    private val view: View,
    private val enabled: Boolean,
    private val soundEnabled: Boolean = true
) {
    /** Crisp watch-gear tick for radio tuner wheel, fader detents, cursor scrubbing, and band switches. */
    fun tick() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled)
    }

    /** Braun mechanical slide switch engaging ON (clack-lock). */
    fun switchOn() {
        if (enabled) {
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.TOGGLE_ON
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    HapticFeedbackConstants.CONFIRM
                else -> HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_ON, soundEnabled)
    }

    /** Braun mechanical slide switch releasing OFF. */
    fun switchOff() {
        if (enabled) {
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.TOGGLE_OFF
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP ->
                    HapticFeedbackConstants.CLOCK_TICK
                else -> HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_OFF, soundEnabled)
    }

    /** Chunky Sony tape-deck mechanical key press (numpad, action keypads, app patchbay levers). */
    fun tapeKey() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_START
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TAPE_KEY, soundEnabled)
    }

    /** Spring-loaded cassette eject pulse (folder navigate up / clear / eject). */
    fun eject() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.EJECT, soundEnabled)
    }

    /** High-security mechanical latch engage (Slide-to-Delete). */
    fun safetyLock() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SAFETY_LOCK, soundEnabled)
    }

    /** Stage-1 tactile detent when crossing a swipe threshold or snap point. */
    fun detent() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_START
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled)
    }

    /** Deep mechanical lock for Stage-2 progressive swipe, preview pinning, and background handoff. */
    fun stage2Lock() {
        if (enabled) {
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.TOGGLE_ON
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    HapticFeedbackConstants.CONFIRM
                else -> HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_ON, soundEnabled)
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
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TAPE_KEY, soundEnabled)
    }

    /** Short cautionary pulse for clearing input, errors, or destructive actions. */
    fun reject() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SAFETY_LOCK, soundEnabled)
    }

    /** Crisp watch-gear tick with velocity-scaled audio pitch (flywheel & meshed gears). */
    fun tickPitched(pitchScale: Float) {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled, pitchScale)
    }

    /** Crisp steel ball-bearing impact / magnetic dimple lock. */
    fun ballClink(pitchScale: Float = 1.0f) {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.BALL_CLINK, soundEnabled, pitchScale)
    }

    /** Heavy magnetic face-snap / Leica selector ratchet clunk. */
    fun ratchetClunk(pitchScale: Float = 1.0f) {
        if (enabled) {
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.TOGGLE_ON
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    HapticFeedbackConstants.CONFIRM
                else -> HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.RATCHET_CLUNK, soundEnabled, pitchScale)
    }

    /** Watchmaker hairspring recoil / pendulum release feedback. */
    fun springBoing() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_END
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SPRING_BOING, soundEnabled)
    }

    /** Juicy silicone pop-it bubble snap. */
    fun bubblePop(pitchScale: Float = 1.0f) {
        if (enabled) {
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.TOGGLE_ON
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    HapticFeedbackConstants.GESTURE_START
                else -> HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.BUBBLE_POP, soundEnabled, pitchScale)
    }

    /** Crisp Bakelite/acrylic die clack. */
    fun diceClack(pitchScale: Float = 1.0f) {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.DICE_CLACK, soundEnabled, pitchScale)
    }

    /** Lush 7-note C-major pentatonic Braun analog chime (indices 0..6 -> C5..D6). */
    fun synthNote(noteIndex: Int) {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_START
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
        val pentatonicRates = floatArrayOf(0.667f, 0.749f, 0.841f, 1.000f, 1.122f, 1.335f, 1.498f)
        val rate = pentatonicRates[noteIndex.coerceIn(0, pentatonicRates.lastIndex)]
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SYNTH_CHIME, soundEnabled, rate)
    }

    /** Celebratory vault-crack / Flow Overdrive harmonic shimmer. */
    fun overdriveChime() {
        if (enabled) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.OVERDRIVE_CHIME, soundEnabled)
    }

    /** Classic long-press feedback for contextual previews and hold menus. */
    fun longPress() {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun rememberZarHaptics(
    enabled: Boolean,
    soundEnabledOverride: Boolean? = null
): ZarHapticController {
    val view = LocalView.current
    val soundEnabled = soundEnabledOverride ?: LocalZarTactileSoundEnabled.current
    LaunchedEffect(soundEnabled) {
        if (soundEnabled) {
            ZarTactileAudioEngine.warmUp(view.context)
        }
    }
    return remember(view, enabled, soundEnabled) {
        ZarHapticController(view, enabled, soundEnabled)
    }
}
