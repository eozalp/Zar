package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Controls procedural Braun / Sony tactile mechanical sound effects across all instruments.
 * Provided at the root from ZarPreferences.tactileSoundEnabled.
 */
val LocalZarTactileSoundEnabled = staticCompositionLocalOf { true }

/**
 * Physical haptic actuator intensity profile.
 * Lets users tune the Braun Monolith from subtle precision watchmaker ticks up to heavy industrial relays.
 */
enum class HapticStrength(val label: String, val scale: Float, val active: Boolean) {
    OFF("TİT KAPALI", 0f, false),
    LIGHT("TİT HAFİF", 0.58f, true),
    HEAVY("TİT AĞIR", 1.00f, true),
    MAX("TİT MAKS", 1.38f, true);

    fun next(): HapticStrength = when (this) {
        OFF -> LIGHT
        LIGHT -> HEAVY
        HEAVY -> MAX
        MAX -> OFF
    }
}

/**
 * Semantic hardware vibration signatures sculpted specifically for Linear Resonant Actuators (LRA)
 * with graceful multi-stage amplitude waveform and ERM motor fallbacks.
 */
internal enum class MechanicalHapticKind {
    TICK,
    SWITCH_ON,
    SWITCH_OFF,
    TAPE_KEY,
    EJECT,
    SAFETY_LOCK,
    DETENT,
    STAGE2_LOCK,
    SOFT_BUMP,
    CONFIRM,
    REJECT,
    BALL_CLINK,
    RATCHET_CLUNK,
    SPRING_BOING,
    BUBBLE_POP,
    DICE_CLACK,
    SYNTH_NOTE,
    OVERDRIVE_CHIME,
    LONG_PRESS
}

/**
 * Direct Android Hardware Vibrator / LRA Primitive Engine.
 *
 * Why this exists:
 * `View.performHapticFeedback()` is silently ignored whenever the user disables "Touch feedback"
 * in Android System Settings, and its built-in constants (like `CLOCK_TICK`) are too tiny to
 * convey real mechanical mass. By driving `VibratorManager` / `Vibrator` directly with
 * `VibrationAttributes.USAGE_HARDWARE_FEEDBACK` (API 33+) and multi-stage `VibrationEffect.Composition`
 * primitives (API 30+), every switch, ratchet, flywheel tooth, and steel ball feels physically real.
 */
internal object ZarHardwareVibrator {
    private val lastPulseMs = AtomicLong(0L)

    @Volatile
    private var cachedVibrator: Vibrator? = null
    @Volatile
    private var initialized: Boolean = false
    @Volatile
    private var hasVibratorHw: Boolean = false
    @Volatile
    private var hasAmplitudeHw: Boolean = false
    @Volatile
    private var supportedPrimitives: Set<Int> = emptySet()

    private fun ensureInit(context: Context): Vibrator? {
        if (initialized) return cachedVibrator
        synchronized(this) {
            if (initialized) return cachedVibrator
            val appCtx = context.applicationContext ?: context
            val vib: Vibrator? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()

            cachedVibrator = vib
            hasVibratorHw = runCatching { vib?.hasVibrator() == true }.getOrDefault(false)
            hasAmplitudeHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasVibratorHw) {
                runCatching { vib?.hasAmplitudeControl() == true }.getOrDefault(false)
            } else false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vib != null && hasVibratorHw) {
                val candidates = mutableListOf(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                    VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    candidates.add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                    candidates.add(VibrationEffect.Composition.PRIMITIVE_THUD)
                    candidates.add(VibrationEffect.Composition.PRIMITIVE_SPIN)
                }
                val supported = mutableSetOf<Int>()
                runCatching {
                    val results = vib.arePrimitivesSupported(*candidates.toIntArray())
                    for (i in candidates.indices) {
                        if (i < results.size && results[i]) supported.add(candidates[i])
                    }
                }
                supportedPrimitives = supported
            }
            initialized = true
            return cachedVibrator
        }
    }

    fun hasHardwareVibrator(context: Context): Boolean {
        ensureInit(context)
        return hasVibratorHw
    }

    fun play(
        view: View,
        kind: MechanicalHapticKind,
        strength: HapticStrength,
        velocityScale: Float = 1.0f
    ) {
        if (!strength.active) return

        // Micro-throttle only ultra-rapid repeating ticks so the LRA actuator never muddies together
        val now = System.currentTimeMillis()
        val minGapMs = when (kind) {
            MechanicalHapticKind.TICK, MechanicalHapticKind.BALL_CLINK -> 16L
            MechanicalHapticKind.DICE_CLACK, MechanicalHapticKind.BUBBLE_POP -> 18L
            else -> 10L
        }
        val prev = lastPulseMs.get()
        if (now - prev < minGapMs) return
        lastPulseMs.set(now)

        val vib = ensureInit(view.context)
        if (vib == null || !hasVibratorHw) {
            // Fallback to View haptic constant if Vibrator service is unavailable
            @Suppress("DEPRECATION")
            view.performHapticFeedback(
                fallbackViewConstant(kind),
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            return
        }

        val gain = (strength.scale * velocityScale.coerceIn(0.65f, 1.40f)).coerceIn(0.35f, 1.65f)
        val effect = buildVibrationEffect(kind, gain)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && effect != null) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK)
                    .build()
                vib.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && effect != null) {
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(legacyDurationMs(kind, gain))
            }
        }
    }

    private fun buildVibrationEffect(kind: MechanicalHapticKind, gain: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null

        // Tier 1: Hardware LRA Primitive Compositions (Android 11+ / API 30+) — crisp, zero-buzz, real metal feel!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportedPrimitives.isNotEmpty()) {
            val comp = buildPrimitiveComposition(kind, gain)
            if (comp != null) return comp
        }

        // Tier 2: Sculpted Multi-Stage Amplitude Waveforms (Android 8+ with amplitude control)
        if (hasAmplitudeHw) {
            return buildAmplitudeWaveform(kind, gain)
        }

        // Tier 3: Crisp ERM / Fixed-Amplitude Waveform fallback (durations tuned so ERM motors physically kick)
        return buildErmWaveform(kind, gain)
    }

    private fun buildPrimitiveComposition(kind: MechanicalHapticKind, gain: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null

        val hasClick = VibrationEffect.Composition.PRIMITIVE_CLICK in supportedPrimitives
        val hasTick = VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives
        val hasQuickRise = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE in supportedPrimitives
        val hasQuickFall = VibrationEffect.Composition.PRIMITIVE_QUICK_FALL in supportedPrimitives
        val hasLowTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK in supportedPrimitives
        val hasThud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            VibrationEffect.Composition.PRIMITIVE_THUD in supportedPrimitives

        if (!hasClick && !hasTick) return null

        fun s(base: Float): Float = (base * gain).coerceIn(0.18f, 1.0f)
        val tickP = if (hasTick) VibrationEffect.Composition.PRIMITIVE_TICK else VibrationEffect.Composition.PRIMITIVE_CLICK
        val clickP = if (hasClick) VibrationEffect.Composition.PRIMITIVE_CLICK else VibrationEffect.Composition.PRIMITIVE_TICK
        val lowP = if (hasLowTick) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else tickP
        val thudP = if (hasThud) VibrationEffect.Composition.PRIMITIVE_THUD else clickP

        val c = VibrationEffect.startComposition()
        when (kind) {
            MechanicalHapticKind.TICK -> {
                // Crisp watch-gear / flywheel brass tooth detent
                c.addPrimitive(tickP, s(0.72f))
                if (gain > 1.18f && hasClick) {
                    c.addPrimitive(lowP, s(0.42f), 4)
                }
            }
            MechanicalHapticKind.SWITCH_ON -> {
                // Authentic 2-stage Braun toggle snap-over: spring flex -> copper leaf CLACK!
                c.addPrimitive(lowP, s(0.55f), 0)
                c.addPrimitive(clickP, s(0.95f), 14)
                if (hasThud) c.addPrimitive(thudP, s(0.68f), 6)
            }
            MechanicalHapticKind.SWITCH_OFF -> {
                // Drier mechanical unlatch ("çat!")
                c.addPrimitive(tickP, s(0.68f), 0)
                c.addPrimitive(lowP, s(0.85f), 10)
            }
            MechanicalHapticKind.TAPE_KEY -> {
                // Chunky Sony / Braun ET66 keycap press + bottom-out thock
                c.addPrimitive(clickP, s(0.88f), 0)
                c.addPrimitive(thudP, s(0.62f), 11)
            }
            MechanicalHapticKind.EJECT -> {
                // 3-stage spring-loaded cassette latch release ("kır-çıt-tok!")
                c.addPrimitive(clickP, s(0.86f), 0)
                if (hasQuickRise) c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, s(0.78f), 12)
                c.addPrimitive(thudP, s(0.96f), 20)
            }
            MechanicalHapticKind.SAFETY_LOCK, MechanicalHapticKind.REJECT -> {
                // Heavy twin steel bolt engage
                c.addPrimitive(clickP, s(0.92f), 0)
                c.addPrimitive(thudP, s(1.0f), 22)
            }
            MechanicalHapticKind.DETENT -> {
                c.addPrimitive(clickP, s(0.76f), 0)
            }
            MechanicalHapticKind.STAGE2_LOCK, MechanicalHapticKind.CONFIRM -> {
                c.addPrimitive(tickP, s(0.62f), 0)
                c.addPrimitive(clickP, s(0.95f), 14)
            }
            MechanicalHapticKind.SOFT_BUMP -> {
                c.addPrimitive(lowP, s(0.58f), 0)
            }
            MechanicalHapticKind.BALL_CLINK -> {
                // High-Q sharp metallic chrome steel collision
                c.addPrimitive(tickP, s(0.92f), 0)
            }
            MechanicalHapticKind.RATCHET_CLUNK -> {
                // Heavy magnetic 90-degree face lock / Leica selector stop ("kı-tok!")
                c.addPrimitive(tickP, s(0.72f), 0)
                c.addPrimitive(thudP, s(0.98f), 9)
            }
            MechanicalHapticKind.SPRING_BOING -> {
                // Damped watchmaker hairspring recoil oscillation
                if (hasQuickRise && hasQuickFall) {
                    c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, s(0.78f), 0)
                    c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, s(0.62f), 16)
                    c.addPrimitive(lowP, s(0.40f), 18)
                } else {
                    c.addPrimitive(clickP, s(0.82f), 0)
                    c.addPrimitive(lowP, s(0.54f), 22)
                    c.addPrimitive(tickP, s(0.32f), 24)
                }
            }
            MechanicalHapticKind.BUBBLE_POP -> {
                // Juicy silicone cavity inversion ("bloop-POP!")
                if (hasQuickRise) {
                    c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, s(0.76f), 0)
                    c.addPrimitive(clickP, s(1.0f), 8)
                } else {
                    c.addPrimitive(lowP, s(0.65f), 0)
                    c.addPrimitive(clickP, s(1.0f), 8)
                }
            }
            MechanicalHapticKind.DICE_CLACK -> {
                // Crisp double-bounce acrylic die impact
                c.addPrimitive(clickP, s(0.84f), 0)
                c.addPrimitive(tickP, s(0.52f), 16)
            }
            MechanicalHapticKind.SYNTH_NOTE -> {
                // Warm mallet strike on metallic tine
                c.addPrimitive(lowP, s(0.68f), 0)
                c.addPrimitive(tickP, s(0.45f), 8)
            }
            MechanicalHapticKind.OVERDRIVE_CHIME -> {
                // Celebratory ascending 3-pulse vault unlock / dead-level chord
                c.addPrimitive(lowP, s(0.62f), 0)
                c.addPrimitive(clickP, s(0.86f), 32)
                c.addPrimitive(thudP, s(1.0f), 36)
            }
            MechanicalHapticKind.LONG_PRESS -> {
                c.addPrimitive(thudP, s(0.85f), 0)
            }
        }
        return c.compose()
    }

    private fun buildAmplitudeWaveform(kind: MechanicalHapticKind, gain: Float): VibrationEffect {
        fun a(base: Int): Int = (base * gain).roundToInt().coerceIn(36, 255)
        val (timings, amps) = when (kind) {
            MechanicalHapticKind.TICK ->
                longArrayOf(0, 11) to intArrayOf(0, a(168))
            MechanicalHapticKind.SWITCH_ON ->
                longArrayOf(0, 9, 13, 22) to intArrayOf(0, a(125), 0, a(245))
            MechanicalHapticKind.SWITCH_OFF ->
                longArrayOf(0, 11, 10, 16) to intArrayOf(0, a(155), 0, a(195))
            MechanicalHapticKind.TAPE_KEY ->
                longArrayOf(0, 14, 10, 16) to intArrayOf(0, a(215), 0, a(165))
            MechanicalHapticKind.EJECT ->
                longArrayOf(0, 12, 12, 18, 16, 26) to intArrayOf(0, a(190), 0, a(150), 0, a(255))
            MechanicalHapticKind.SAFETY_LOCK, MechanicalHapticKind.REJECT ->
                longArrayOf(0, 18, 22, 28) to intArrayOf(0, a(230), 0, a(255))
            MechanicalHapticKind.DETENT ->
                longArrayOf(0, 14) to intArrayOf(0, a(185))
            MechanicalHapticKind.STAGE2_LOCK, MechanicalHapticKind.CONFIRM ->
                longArrayOf(0, 10, 14, 20) to intArrayOf(0, a(145), 0, a(235))
            MechanicalHapticKind.SOFT_BUMP ->
                longArrayOf(0, 12) to intArrayOf(0, a(120))
            MechanicalHapticKind.BALL_CLINK ->
                longArrayOf(0, 12) to intArrayOf(0, a(210))
            MechanicalHapticKind.RATCHET_CLUNK ->
                longArrayOf(0, 10, 9, 26) to intArrayOf(0, a(170), 0, a(255))
            MechanicalHapticKind.SPRING_BOING ->
                longArrayOf(0, 18, 18, 14, 20, 10) to intArrayOf(0, a(205), 0, a(145), 0, a(95))
            MechanicalHapticKind.BUBBLE_POP ->
                longArrayOf(0, 9, 7, 19) to intArrayOf(0, a(145), 0, a(250))
            MechanicalHapticKind.DICE_CLACK ->
                longArrayOf(0, 13, 15, 10) to intArrayOf(0, a(205), 0, a(130))
            MechanicalHapticKind.SYNTH_NOTE ->
                longArrayOf(0, 15) to intArrayOf(0, a(165))
            MechanicalHapticKind.OVERDRIVE_CHIME ->
                longArrayOf(0, 16, 28, 22, 32, 30) to intArrayOf(0, a(160), 0, a(215), 0, a(255))
            MechanicalHapticKind.LONG_PRESS ->
                longArrayOf(0, 24) to intArrayOf(0, a(220))
        }
        return VibrationEffect.createWaveform(timings, amps, -1)
    }

    private fun buildErmWaveform(kind: MechanicalHapticKind, gain: Float): VibrationEffect {
        fun d(ms: Long): Long = (ms * gain.coerceIn(0.75f, 1.35f)).roundToInt().toLong().coerceIn(12L, 65L)
        val timings = when (kind) {
            MechanicalHapticKind.TICK, MechanicalHapticKind.BALL_CLINK -> longArrayOf(0, d(14))
            MechanicalHapticKind.SWITCH_ON -> longArrayOf(0, d(14), 16, d(24))
            MechanicalHapticKind.SWITCH_OFF -> longArrayOf(0, d(16))
            MechanicalHapticKind.TAPE_KEY, MechanicalHapticKind.DETENT -> longArrayOf(0, d(18))
            MechanicalHapticKind.EJECT -> longArrayOf(0, d(16), 18, d(28))
            MechanicalHapticKind.SAFETY_LOCK, MechanicalHapticKind.REJECT -> longArrayOf(0, d(20), 22, d(28))
            MechanicalHapticKind.RATCHET_CLUNK -> longArrayOf(0, d(14), 12, d(26))
            MechanicalHapticKind.SPRING_BOING -> longArrayOf(0, d(18), 20, d(14))
            MechanicalHapticKind.BUBBLE_POP -> longArrayOf(0, d(12), 10, d(22))
            MechanicalHapticKind.DICE_CLACK -> longArrayOf(0, d(14), 16, d(12))
            MechanicalHapticKind.OVERDRIVE_CHIME -> longArrayOf(0, d(18), 26, d(22), 26, d(30))
            else -> longArrayOf(0, d(18))
        }
        return VibrationEffect.createWaveform(timings, -1)
    }

    private fun legacyDurationMs(kind: MechanicalHapticKind, gain: Float): Long {
        val base = when (kind) {
            MechanicalHapticKind.TICK, MechanicalHapticKind.BALL_CLINK -> 14L
            MechanicalHapticKind.RATCHET_CLUNK, MechanicalHapticKind.EJECT, MechanicalHapticKind.SAFETY_LOCK -> 28L
            MechanicalHapticKind.OVERDRIVE_CHIME -> 36L
            else -> 20L
        }
        return (base * gain).roundToInt().toLong().coerceIn(12L, 55L)
    }

    private fun fallbackViewConstant(kind: MechanicalHapticKind): Int = when (kind) {
        MechanicalHapticKind.TICK, MechanicalHapticKind.BALL_CLINK, MechanicalHapticKind.DICE_CLACK ->
            HapticFeedbackConstants.CLOCK_TICK
        MechanicalHapticKind.SAFETY_LOCK, MechanicalHapticKind.REJECT, MechanicalHapticKind.LONG_PRESS ->
            HapticFeedbackConstants.LONG_PRESS
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
}

/**
 * Semantic Hardware-Actuator Micro-Haptic + Procedural Mechanical Audio Grammar for Zar:
 * Drives the phone's physical LRA/Vibrator motor directly with multi-stage mechanical waveforms
 * synchronized 1:1 with 44.1kHz physical-modeling foley sounds.
 */
@Immutable
class ZarHapticController(
    private val view: View,
    private val enabled: Boolean,
    private val soundEnabled: Boolean = true,
    private val strength: HapticStrength = if (enabled) HapticStrength.HEAVY else HapticStrength.OFF
) {
    private val effectiveStrength: HapticStrength
        get() = if (!enabled) HapticStrength.OFF else strength

    /** Crisp watch-gear tick for radio tuner wheel, fader detents, cursor scrubbing, and band switches. */
    fun tick() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.TICK, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled)
    }

    /** Braun mechanical slide switch engaging ON (2-stage spring flex + copper leaf clack). */
    fun switchOn() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SWITCH_ON, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_ON, soundEnabled)
    }

    /** Braun mechanical slide switch releasing OFF. */
    fun switchOff() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SWITCH_OFF, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_OFF, soundEnabled)
    }

    /** Chunky Sony tape-deck / Braun ET66 mechanical key press + bottom-out thock. */
    fun tapeKey() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.TAPE_KEY, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TAPE_KEY, soundEnabled)
    }

    /** Spring-loaded 3-stage cassette eject pulse (folder navigate up / clear / unwind). */
    fun eject() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.EJECT, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.EJECT, soundEnabled)
    }

    /** High-security twin steel bolt mechanical latch engage. */
    fun safetyLock() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SAFETY_LOCK, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SAFETY_LOCK, soundEnabled)
    }

    /** Stage-1 tactile detent when crossing a swipe threshold or snap point. */
    fun detent() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.DETENT, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled)
    }

    /** Deep mechanical lock for Stage-2 progressive swipe, preview pinning, and background handoff. */
    fun stage2Lock() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.STAGE2_LOCK, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SWITCH_ON, soundEnabled)
    }

    /** Subtle rubber-band bump at list edges or unavailable boundary directions. */
    fun softBump() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SOFT_BUMP, effectiveStrength)
    }

    /** Satisfying confirmation pulse for ghost completion lock-in or completed action. */
    fun confirm() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.CONFIRM, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TAPE_KEY, soundEnabled)
    }

    /** Short cautionary pulse for clearing input, errors, or destructive actions. */
    fun reject() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.REJECT, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SAFETY_LOCK, soundEnabled)
    }

    /** Crisp watch-gear tick with velocity-scaled actuator kick & audio pitch (flywheel, rotor & gears). */
    fun tickPitched(pitchScale: Float) {
        val velScale = (0.82f + (pitchScale - 0.85f) * 0.45f).coerceIn(0.75f, 1.35f)
        ZarHardwareVibrator.play(view, MechanicalHapticKind.TICK, effectiveStrength, velScale)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.TICK, soundEnabled, pitchScale)
    }

    /** Crisp steel ball-bearing impact / magnetic dimple lock. */
    fun ballClink(pitchScale: Float = 1.0f) {
        val velScale = (0.88f + (pitchScale - 0.9f) * 0.40f).coerceIn(0.80f, 1.35f)
        ZarHardwareVibrator.play(view, MechanicalHapticKind.BALL_CLINK, effectiveStrength, velScale)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.BALL_CLINK, soundEnabled, pitchScale)
    }

    /** Heavy magnetic face-snap / Leica selector ratchet clunk. */
    fun ratchetClunk(pitchScale: Float = 1.0f) {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.RATCHET_CLUNK, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.RATCHET_CLUNK, soundEnabled, pitchScale)
    }

    /** Watchmaker hairspring recoil / pendulum release feedback. */
    fun springBoing() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SPRING_BOING, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SPRING_BOING, soundEnabled)
    }

    /** Juicy silicone pop-it bubble snap. */
    fun bubblePop(pitchScale: Float = 1.0f) {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.BUBBLE_POP, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.BUBBLE_POP, soundEnabled, pitchScale)
    }

    /** Crisp Bakelite/acrylic die clack. */
    fun diceClack(pitchScale: Float = 1.0f) {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.DICE_CLACK, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.DICE_CLACK, soundEnabled, pitchScale)
    }

    /** Lush 7-note C-major pentatonic Braun analog chime (indices 0..6 -> C5..D6). */
    fun synthNote(noteIndex: Int) {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.SYNTH_NOTE, effectiveStrength)
        val pentatonicRates = floatArrayOf(0.667f, 0.749f, 0.841f, 1.000f, 1.122f, 1.335f, 1.498f)
        val rate = pentatonicRates[noteIndex.coerceIn(0, pentatonicRates.lastIndex)]
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.SYNTH_CHIME, soundEnabled, rate)
    }

    /** Celebratory vault-crack / Flow Overdrive / Dead-Level harmonic shimmer. */
    fun overdriveChime() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.OVERDRIVE_CHIME, effectiveStrength)
        ZarTactileAudioEngine.play(view.context, TactileSoundKind.OVERDRIVE_CHIME, soundEnabled)
    }

    /** Classic long-press feedback for contextual previews and hold menus. */
    fun longPress() {
        ZarHardwareVibrator.play(view, MechanicalHapticKind.LONG_PRESS, effectiveStrength)
    }

    /** Reports whether this device exposes a physical vibrator motor (false on web streaming emulators). */
    fun hasHardwareVibrator(): Boolean = ZarHardwareVibrator.hasHardwareVibrator(view.context)
}

@Composable
fun rememberZarHaptics(
    enabled: Boolean,
    soundEnabledOverride: Boolean? = null,
    strengthOverride: HapticStrength? = null
): ZarHapticController {
    val view = LocalView.current
    val soundEnabled = soundEnabledOverride ?: LocalZarTactileSoundEnabled.current
    val resolvedStrength = strengthOverride ?: if (enabled) HapticStrength.HEAVY else HapticStrength.OFF
    LaunchedEffect(soundEnabled) {
        if (soundEnabled) {
            ZarTactileAudioEngine.warmUp(view.context)
        }
    }
    return remember(view, enabled, soundEnabled, resolvedStrength) {
        ZarHapticController(view, enabled, soundEnabled, resolvedStrength)
    }
}
