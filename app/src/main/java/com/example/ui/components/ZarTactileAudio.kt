package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Semantic mechanical foley sounds inspired by Dieter Rams' Braun T3, Leica dials,
 * and Sony cassette tape decks.
 */
enum class TactileSoundKind {
    /** Crisp vintage radio knurled dial tooth click ("tik"). */
    TICK,
    /** Braun mechanical toggle/relay snap-action engage ("çıt-TAK"). */
    SWITCH_ON,
    /** Braun mechanical toggle/relay drier release ("çat"). */
    SWITCH_OFF,
    /** Vintage tape-deck tactile micro-switch press ("tık-tok"). */
    TAPE_KEY,
    /** Spring-loaded cassette eject latch ("kır-çıt-tok"). */
    EJECT,
    /** Authoritative twin steel safety-bolt latch ("kı-çıt"). */
    SAFETY_LOCK,
    /** High-Q chrome steel ball-bearing impact / magnetic dimple lock ("tink!"). */
    BALL_CLINK,
    /** Heavy brass gear / 90-degree monolith face-snap magnetic lock ("kı-tok!"). */
    RATCHET_CLUNK,
    /** Watchmaker hairspring recoil / damped pendulum release ("vıın-tık"). */
    SPRING_BOING,
    /** Juicy silicone/Bakelite pop-it bubble invert ("pöp!"). */
    BUBBLE_POP,
    /** Crisp acrylic/Bakelite die tumble impact ("tık-tak!"). */
    DICE_CLACK,
    /** Warm Braun/Rhodes metallic tine chime centered at G5 (784Hz) for pentatonic scaling. */
    SYNTH_CHIME,
    /** Celebratory harmonic vault-unlock / Overdrive shimmer chord. */
    OVERDRIVE_CHIME
}

/**
 * Zero-Latency Hardware-Mixed Mechanical Sound Synthesizer (SoundPool + 44.1kHz Physical-Modeling WAV).
 *
 * - Generates 6 authentic acoustic-modeled mechanical foley WAV clips once into cacheDir (0 APK bloat).
 * - Uses Android's native SoundPool (USAGE_MEDIA / CONTENT_TYPE_SONIFICATION) for <5ms polyphonic
 *   playback that works reliably across Samsung OneUI, Pixel, Xiaomi, and AOSP devices without
 *   being silently muted by STREAM_SYSTEM or truncated by MODE_STATIC buffer drains.
 * - Zero Android permissions, zero idle CPU/battery, stays completely silent when the device is in
 *   RINGER_MODE_SILENT or Media volume is 0 or user toggles off Mekanik Sesler in Studio.
 */
object ZarTactileAudioEngine {
    private const val SAMPLE_RATE = 44_100
    private const val CACHE_VERSION = "v5"

    private val initialized = AtomicBoolean(false)
    private val initializing = AtomicBoolean(false)
    private val lastPlayedMs = AtomicLong(0L)

    @Volatile
    private var soundPool: SoundPool? = null
    private val soundIds = EnumMap<TactileSoundKind, Int>(TactileSoundKind::class.java)
    private val loadedIds = mutableSetOf<Int>()

    private val executor by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "zar-tactile-foley").apply { isDaemon = true }
        }
    }

    /** Pre-warms SoundPool and synthesizes WAV clips on a background thread so the first click has 0ms lag. */
    fun warmUp(context: Context?) {
        val appCtx = context?.applicationContext ?: return
        if (initialized.get() || !initializing.compareAndSet(false, true)) return
        executor.execute {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        synchronized(loadedIds) { loadedIds.add(sampleId) }
                    }
                }
                val dir = File(appCtx.cacheDir, "zar_foley_$CACHE_VERSION").apply { mkdirs() }
                val map = EnumMap<TactileSoundKind, Int>(TactileSoundKind::class.java)
                TactileSoundKind.entries.forEach { kind ->
                    val wavFile = File(dir, "${kind.name.lowercase()}.wav")
                    if (!wavFile.exists() || wavFile.length() < 64L) {
                        val pcm = synthesize(kind)
                        writeWavFile(wavFile, pcm)
                    }
                    val sid = pool.load(wavFile.absolutePath, 1)
                    if (sid > 0) map[kind] = sid
                }
                soundPool = pool
                synchronized(soundIds) {
                    soundIds.clear()
                    soundIds.putAll(map)
                }
                initialized.set(true)
            }.onFailure {
                initializing.set(false)
            }
        }
    }

    fun play(
        context: Context?,
        kind: TactileSoundKind,
        enabled: Boolean,
        pitchScale: Float = 1.0f
    ) {
        if (!enabled || context == null) return
        val now = System.currentTimeMillis()
        val minGap = when (kind) {
            TactileSoundKind.TICK -> 18L
            TactileSoundKind.BALL_CLINK, TactileSoundKind.BUBBLE_POP, TactileSoundKind.SYNTH_CHIME -> 16L
            else -> 14L
        }
        val prev = lastPlayedMs.get()
        if (now - prev < minGap) return
        lastPlayedMs.set(now)

        val appCtx = context.applicationContext ?: context
        if (!initialized.get()) {
            warmUp(appCtx)
            return
        }

        val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode == AudioManager.RINGER_MODE_SILENT) return
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0) return

        val pool = soundPool ?: return
        val sid = synchronized(soundIds) { soundIds[kind] } ?: return
        val isReady = synchronized(loadedIds) { sid in loadedIds }
        if (!isReady) return

        val clampedPitch = pitchScale.coerceIn(0.55f, 1.95f)
        val (vol, baseRate) = when (kind) {
            // Subtle organic micro-variation in pitch (+/- 2%) makes rapid wheel ticks feel truly analog!
            TactileSoundKind.TICK -> 0.72f to (0.985f + ((now % 7L) * 0.005f))
            TactileSoundKind.SWITCH_ON -> 0.88f to 1.0f
            TactileSoundKind.SWITCH_OFF -> 0.82f to 1.0f
            TactileSoundKind.TAPE_KEY -> 0.78f to 1.0f
            TactileSoundKind.EJECT -> 0.90f to 1.0f
            TactileSoundKind.SAFETY_LOCK -> 0.92f to 1.0f
            TactileSoundKind.BALL_CLINK -> 0.74f to (0.96f + ((now % 9L) * 0.01f))
            TactileSoundKind.RATCHET_CLUNK -> 0.90f to 1.0f
            TactileSoundKind.SPRING_BOING -> 0.76f to 1.0f
            TactileSoundKind.BUBBLE_POP -> 0.88f to (0.95f + ((now % 5L) * 0.025f))
            TactileSoundKind.DICE_CLACK -> 0.84f to (0.92f + ((now % 8L) * 0.02f))
            TactileSoundKind.SYNTH_CHIME -> 0.82f to 1.0f
            TactileSoundKind.OVERDRIVE_CHIME -> 0.90f to 1.0f
        }
        val finalRate = (baseRate * clampedPitch).coerceIn(0.5f, 2.0f)
        runCatching {
            pool.play(sid, vol, vol, 1, 0, finalRate)
        }
    }

    /**
     * Physical-modeling mechanical foley synthesis (44.1kHz):
     * Combines deterministic broadband contact transients (plastic/metal impact cracks)
     * with damped cavity & chassis modal resonances (Bakelite, brass escapement, phenolic housing).
     */
    private fun synthesize(kind: TactileSoundKind): ShortArray = when (kind) {
        TactileSoundKind.TICK -> {
            // 24ms Braun T3 / Leica knurled rotary wheel tooth detent ("tik!")
            buildWave(durationMs = 24, masterGain = 0.88) { t, noise ->
                val impulse = exp(-t * 1650.0) * noise * 0.95
                val brass = exp(-t * 480.0) * sin(2.0 * PI * 2850.0 * t) * 0.72
                val crisp = exp(-t * 820.0) * sin(2.0 * PI * 5150.0 * t) * 0.42
                val bakelite = exp(-t * 260.0) * sin(2.0 * PI * 720.0 * t) * 0.58
                impulse + brass + crisp + bakelite
            }
        }
        TactileSoundKind.SWITCH_ON -> {
            // 58ms two-stage vintage toggle switch snap-over ("çıt-TAK!")
            buildWave(durationMs = 58, masterGain = 0.95) { t, noise ->
                // Stage 1: initial spring tension flick (0ms)
                val preFlick = exp(-t * 1100.0) * (noise * 0.55 + sin(2.0 * PI * 3200.0 * t) * 0.48)
                // Stage 2: copper leaf contact snap-in + chassis resonance (12ms)
                val t2 = t - 0.012
                val mainSnap = if (t2 >= 0.0) {
                    val crack = exp(-t2 * 1400.0) * noise * 1.05
                    val leaf = exp(-t2 * 420.0) * sin(2.0 * PI * 3950.0 * t2) * 0.62
                    val housing = exp(-t2 * 175.0) * sin(2.0 * PI * 1180.0 * t2) * 0.78
                    val thump = exp(-t2 * 130.0) * sin(2.0 * PI * 310.0 * t2) * 0.65
                    crack + leaf + housing + thump
                } else 0.0
                preFlick + mainSnap
            }
        }
        TactileSoundKind.SWITCH_OFF -> {
            // 48ms drier, slightly deeper mechanical release ("çat!")
            buildWave(durationMs = 48, masterGain = 0.90) { t, noise ->
                val unlatch = exp(-t * 1200.0) * (noise * 0.60 + sin(2.0 * PI * 2350.0 * t) * 0.45)
                val t2 = t - 0.009
                val settle = if (t2 >= 0.0) {
                    val crack = exp(-t2 * 1300.0) * noise * 0.85
                    val body = exp(-t2 * 195.0) * sin(2.0 * PI * 760.0 * t2) * 0.82
                    val low = exp(-t2 * 140.0) * sin(2.0 * PI * 245.0 * t2) * 0.52
                    crack + body + low
                } else 0.0
                unlatch + settle
            }
        }
        TactileSoundKind.TAPE_KEY -> {
            // 42ms Sony Walkman / Braun cassette deck pushbutton ("tık-tok")
            buildWave(durationMs = 42, masterGain = 0.86) { t, noise ->
                val keycap = exp(-t * 1350.0) * (noise * 0.78 + sin(2.0 * PI * 2950.0 * t) * 0.45)
                val thock = exp(-t * 145.0) * sin(2.0 * PI * 365.0 * t) * 0.82
                val mid = exp(-t * 280.0) * sin(2.0 * PI * 1020.0 * t) * 0.45
                keycap + thock + mid
            }
        }
        TactileSoundKind.EJECT -> {
            // 82ms spring-loaded cassette latch release ("kır-çıt-tok!")
            buildWave(durationMs = 82, masterGain = 0.94) { t, noise ->
                val latch = exp(-t * 1150.0) * (noise * 0.85 + sin(2.0 * PI * 3650.0 * t) * 0.55)
                val t2 = t - 0.017
                val springSlide = if (t2 >= 0.0) {
                    val whir = exp(-t2 * 105.0) * sin(2.0 * PI * (480.0 + 950.0 * t2 * 14.0) * t2) * 0.58
                    val metal = exp(-t2 * 220.0) * sin(2.0 * PI * 2150.0 * t2) * 0.46
                    val grit = exp(-t2 * 180.0) * noise * 0.30
                    whir + metal + grit
                } else 0.0
                val t3 = t - 0.044
                val stopThud = if (t3 >= 0.0) {
                    exp(-t3 * 160.0) * (sin(2.0 * PI * 320.0 * t3) * 0.72 + noise * exp(-t3 * 700.0) * 0.55)
                } else 0.0
                latch + springSlide + stopThud
            }
        }
        TactileSoundKind.SAFETY_LOCK -> {
            // 68ms authoritative double-bolt steel lock ("kı-çıt!")
            buildWave(durationMs = 68, masterGain = 0.96) { t, noise ->
                val bolt1 = exp(-t * 980.0) * (noise * 0.85 + sin(2.0 * PI * 2400.0 * t) * 0.58) +
                    exp(-t * 240.0) * sin(2.0 * PI * 890.0 * t) * 0.55
                val t2 = t - 0.019
                val bolt2 = if (t2 >= 0.0) {
                    val steel = exp(-t2 * 1150.0) * (noise * 1.0 + sin(2.0 * PI * 4250.0 * t2) * 0.65)
                    val lockBody = exp(-t2 * 185.0) * sin(2.0 * PI * 1340.0 * t2) * 0.82
                    val low = exp(-t2 * 135.0) * sin(2.0 * PI * 390.0 * t2) * 0.55
                    steel + lockBody + low
                } else 0.0
                bolt1 + bolt2
            }
        }
        TactileSoundKind.BALL_CLINK -> {
            // 38ms chrome steel ball-bearing impact / magnetic dimple snap ("tink!")
            buildWave(durationMs = 38, masterGain = 0.86) { t, noise ->
                val contact = exp(-t * 2100.0) * noise * 0.82
                val steel1 = exp(-t * 165.0) * sin(2.0 * PI * 4420.0 * t) * 0.78
                val steel2 = exp(-t * 240.0) * sin(2.0 * PI * 7180.0 * t) * 0.48
                val brassDish = exp(-t * 290.0) * sin(2.0 * PI * 1920.0 * t) * 0.36
                contact + steel1 + steel2 + brassDish
            }
        }
        TactileSoundKind.RATCHET_CLUNK -> {
            // 54ms heavy magnetic face-snap / Leica selector detent ("kı-tok!")
            buildWave(durationMs = 54, masterGain = 0.94) { t, noise ->
                val tooth = exp(-t * 1300.0) * (noise * 0.85 + sin(2.0 * PI * 2700.0 * t) * 0.55)
                val t2 = t - 0.008
                val magnetSeat = if (t2 >= 0.0) {
                    val body = exp(-t2 * 165.0) * sin(2.0 * PI * 540.0 * t2) * 0.88
                    val sub = exp(-t2 * 120.0) * sin(2.0 * PI * 215.0 * t2) * 0.76
                    val ring = exp(-t2 * 410.0) * sin(2.0 * PI * 3380.0 * t2) * 0.44
                    body + sub + ring
                } else 0.0
                tooth + magnetSeat
            }
        }
        TactileSoundKind.SPRING_BOING -> {
            // 76ms subtle damped watchmaker hairspring recoil / pendulum release
            buildWave(durationMs = 76, masterGain = 0.82) { t, noise ->
                val release = exp(-t * 1400.0) * noise * 0.55
                val sweep = 620.0 + 380.0 * exp(-t * 28.0)
                val coil = exp(-t * 58.0) * sin(2.0 * PI * sweep * t) * 0.75
                val harmonic = exp(-t * 95.0) * sin(2.0 * PI * (sweep * 2.02) * t) * 0.34
                val chassis = exp(-t * 180.0) * sin(2.0 * PI * 290.0 * t) * 0.45
                release + coil + harmonic + chassis
            }
        }
        TactileSoundKind.BUBBLE_POP -> {
            // 46ms juicy silicone pop-it cavity inversion (rapid upward pitch chirp + soft thump)
            buildWave(durationMs = 46, masterGain = 0.94) { t, noise ->
                val freq = 260.0 + 780.0 * (1.0 - exp(-t * 95.0))
                val cavity = exp(-t * 92.0) * sin(2.0 * PI * freq * t) * 0.95
                val snap = exp(-t * 680.0) * noise * 0.48
                val rim = exp(-t * 210.0) * sin(2.0 * PI * 1450.0 * t) * 0.30
                cavity + snap + rim
            }
        }
        TactileSoundKind.DICE_CLACK -> {
            // 42ms crisp acrylic/Bakelite die impact on felt-lined wood tray
            buildWave(durationMs = 42, masterGain = 0.92) { t, noise ->
                val hit1 = exp(-t * 1500.0) * noise * 0.95 +
                    exp(-t * 320.0) * sin(2.0 * PI * 1820.0 * t) * 0.72 +
                    exp(-t * 210.0) * sin(2.0 * PI * 640.0 * t) * 0.58
                val t2 = t - 0.013
                val bounce = if (t2 >= 0.0) {
                    exp(-t2 * 1650.0) * noise * 0.45 +
                        exp(-t2 * 380.0) * sin(2.0 * PI * 2150.0 * t2) * 0.42
                } else 0.0
                hit1 + bounce
            }
        }
        TactileSoundKind.SYNTH_CHIME -> {
            // 260ms warm Rhodes/Braun analog electric-tine chime centered at G5 (784 Hz)
            buildWave(durationMs = 260, masterGain = 0.88) { t, noise ->
                val mallet = exp(-t * 1400.0) * noise * 0.35
                val fund = exp(-t * 11.5) * sin(2.0 * PI * 784.0 * t) * 0.88
                val over2 = exp(-t * 26.0) * sin(2.0 * PI * 1568.0 * t) * 0.38
                val tine = exp(-t * 55.0) * sin(2.0 * PI * 3136.0 * t) * 0.20
                val warmth = exp(-t * 14.0) * sin(2.0 * PI * 392.0 * t) * 0.18
                mallet + fund + over2 + tine + warmth
            }
        }
        TactileSoundKind.OVERDRIVE_CHIME -> {
            // 320ms celebratory C-major-9 analog harmonic shimmer (vault crack / flow overdrive)
            buildWave(durationMs = 320, masterGain = 0.92) { t, _ ->
                val n1 = exp(-t * 8.5) * sin(2.0 * PI * 523.25 * t) * 0.55
                val t2 = (t - 0.035).coerceAtLeast(0.0)
                val n2 = if (t >= 0.035) exp(-t2 * 9.0) * sin(2.0 * PI * 659.25 * t2) * 0.52 else 0.0
                val t3 = (t - 0.070).coerceAtLeast(0.0)
                val n3 = if (t >= 0.070) exp(-t3 * 9.5) * sin(2.0 * PI * 783.99 * t3) * 0.50 else 0.0
                val t4 = (t - 0.105).coerceAtLeast(0.0)
                val n4 = if (t >= 0.105) exp(-t4 * 10.5) * sin(2.0 * PI * 1174.66 * t4) * 0.45 else 0.0
                n1 + n2 + n3 + n4
            }
        }
    }

    private fun buildWave(
        durationMs: Int,
        masterGain: Double,
        sampleFn: (t: Double, noise: Double) -> Double
    ): ShortArray {
        val numSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(numSamples)
        // Deterministic LCG pseudo-random generator for reproducible acoustic micro-transients
        var rng = 0x5A17_C391L
        var peak = 0.001
        val raw = DoubleArray(numSamples)
        for (i in 0 until numSamples) {
            rng = (rng * 1664525L + 1013904223L) and 0xFFFF_FFFFL
            val noise = ((rng.toDouble() / 0xFFFF_FFFFL.toDouble()) * 2.0) - 1.0
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val envIn = (i / 10.0).coerceAtMost(1.0)
            val envOut = ((numSamples - 1 - i) / 48.0).coerceAtMost(1.0)
            val v = sampleFn(t, noise) * envIn * envOut
            raw[i] = v
            val av = kotlin.math.abs(v)
            if (av > peak) peak = av
        }
        // Peak-normalize cleanly to masterGain so every click hits with crisp, consistent analog presence
        val scale = (masterGain / peak).coerceAtMost(1.6)
        for (i in 0 until numSamples) {
            val v = (raw[i] * scale).coerceIn(-0.98, 0.98)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) body.putShort(s)

        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(body.array())
        }
    }
}
