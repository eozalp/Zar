package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Semantic mechanical foley sounds inspired by Dieter Rams' Braun T3, Leica dials,
 * and Sony cassette tape decks.
 */
enum class TactileSoundKind {
    /** Crisp watch-gear / knurled radio wheel notch (12ms). */
    TICK,
    /** Braun slide switch clack-lock ON (28ms). */
    SWITCH_ON,
    /** Braun slide switch softer release OFF (24ms). */
    SWITCH_OFF,
    /** Chunky Sony tape-deck mechanical key depression (30ms). */
    TAPE_KEY,
    /** Spring-loaded cassette eject "chk-THOK" (46ms). */
    EJECT,
    /** High-security double-click latch for Slide-to-Delete (38ms). */
    SAFETY_LOCK
}

/**
 * Procedural 24kHz 16-bit PCM Mechanical Sound Synthesizer.
 *
 * - 0 bundled audio files (zero APK bloat)
 * - 0 Android permissions required
 * - 0 idle CPU/battery (waves synthesized lazily once and played on demand)
 * - Respects Android Ringer Mode (stays completely silent in Silent / Vibrate modes)
 */
object ZarTactileAudioEngine {
    private const val SAMPLE_RATE = 24_000
    private val cache = EnumMap<TactileSoundKind, ShortArray>(TactileSoundKind::class.java)
    private val lastPlayedMs = AtomicLong(0L)
    private val executor by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "zar-tactile-audio").apply { isDaemon = true }
        }
    }

    fun play(context: Context?, kind: TactileSoundKind, enabled: Boolean) {
        if (!enabled || context == null) return
        val now = System.currentTimeMillis()
        val minGap = if (kind == TactileSoundKind.TICK) 22L else 12L
        val prev = lastPlayedMs.get()
        if (now - prev < minGap) return
        lastPlayedMs.set(now)

        val appCtx = context.applicationContext ?: context
        executor.execute {
            runCatching {
                val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@execute
                if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@execute
                val pcm = getOrBuildPcm(kind)
                playStaticPcm(pcm)
            }
        }
    }

    private fun getOrBuildPcm(kind: TactileSoundKind): ShortArray {
        synchronized(cache) {
            cache[kind]?.let { return it }
            val built = synthesize(kind)
            cache[kind] = built
            return built
        }
    }

    private fun synthesize(kind: TactileSoundKind): ShortArray = when (kind) {
        TactileSoundKind.TICK -> {
            // 13ms precision watch-gear / knurled wheel notch
            buildWave(durationMs = 13, masterGain = 0.24) { t ->
                val snap = exp(-t * 540.0) * sin(2.0 * PI * 3150.0 * t)
                val body = exp(-t * 280.0) * sin(2.0 * PI * 1120.0 * t) * 0.55
                val click = exp(-t * 1400.0) * sin(2.0 * PI * 5400.0 * t) * 0.35
                snap + body + click
            }
        }
        TactileSoundKind.SWITCH_ON -> {
            // 28ms two-stage Braun mechanical slide latch: release click + resonant lock thud
            buildWave(durationMs = 28, masterGain = 0.32) { t ->
                val first = exp(-t * 620.0) * sin(2.0 * PI * 2450.0 * t) * 0.65
                val t2 = (t - 0.009).coerceAtLeast(0.0)
                val second = if (t >= 0.009) {
                    val lockBody = exp(-t2 * 220.0) * sin(2.0 * PI * 860.0 * t2)
                    val lockSnap = exp(-t2 * 780.0) * sin(2.0 * PI * 3400.0 * t2) * 0.55
                    lockBody + lockSnap
                } else 0.0
                first + second
            }
        }
        TactileSoundKind.SWITCH_OFF -> {
            // 24ms crisp lower-pitched release click
            buildWave(durationMs = 24, masterGain = 0.27) { t ->
                val release = exp(-t * 500.0) * sin(2.0 * PI * 1850.0 * t) * 0.7
                val t2 = (t - 0.007).coerceAtLeast(0.0)
                val settle = if (t >= 0.007) {
                    exp(-t2 * 260.0) * sin(2.0 * PI * 610.0 * t2) * 0.85
                } else 0.0
                release + settle
            }
        }
        TactileSoundKind.TAPE_KEY -> {
            // 30ms chunky Sony tape-deck mechanical key press
            buildWave(durationMs = 30, masterGain = 0.30) { t ->
                val cap = exp(-t * 700.0) * sin(2.0 * PI * 2600.0 * t) * 0.55
                val thump = exp(-t * 165.0) * sin(2.0 * PI * 310.0 * t) * 0.95
                val harmonic = exp(-t * 320.0) * sin(2.0 * PI * 940.0 * t) * 0.35
                cap + thump + harmonic
            }
        }
        TactileSoundKind.EJECT -> {
            // 46ms spring-loaded cassette eject "chk-THOK"
            buildWave(durationMs = 46, masterGain = 0.34) { t ->
                val latch = exp(-t * 680.0) * sin(2.0 * PI * 3600.0 * t) * 0.65
                val t2 = (t - 0.014).coerceAtLeast(0.0)
                val springPop = if (t >= 0.014) {
                    val body = exp(-t2 * 140.0) * sin(2.0 * PI * (420.0 + 380.0 * t2 * 30.0) * t2) * 0.85
                    val metal = exp(-t2 * 240.0) * sin(2.0 * PI * 1920.0 * t2) * 0.45
                    body + metal
                } else 0.0
                latch + springPop
            }
        }
        TactileSoundKind.SAFETY_LOCK -> {
            // 38ms distinct double-click mechanical safety bolt engage
            buildWave(durationMs = 38, masterGain = 0.34) { t ->
                val bolt1 = exp(-t * 520.0) * sin(2.0 * PI * 2100.0 * t) * 0.7
                val t2 = (t - 0.015).coerceAtLeast(0.0)
                val bolt2 = if (t >= 0.015) {
                    exp(-t2 * 260.0) * sin(2.0 * PI * 1240.0 * t2) * 0.95 +
                        exp(-t2 * 700.0) * sin(2.0 * PI * 3200.0 * t2) * 0.5
                } else 0.0
                bolt1 + bolt2
            }
        }
    }

    private fun buildWave(
        durationMs: Int,
        masterGain: Double,
        sampleFn: (Double) -> Double
    ): ShortArray {
        val numSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            // Gentle 0.5ms fade-in/fade-out prevents speaker pop artifacts
            val envIn = (i / 12.0).coerceAtMost(1.0)
            val envOut = ((numSamples - 1 - i) / 24.0).coerceAtMost(1.0)
            val v = (sampleFn(t) * masterGain * envIn * envOut).coerceIn(-0.98, 0.98)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun playStaticPcm(pcm: ShortArray) {
        val byteLen = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteLen)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.write(pcm, 0, pcm.size)
            track.play()
            // Sleep only for the tiny clip length so the static buffer finishes cleanly before release
            val durationMs = ((pcm.size * 1000L) / SAMPLE_RATE).coerceAtLeast(15L) + 18L
            Thread.sleep(durationMs)
        } finally {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.release()
            }
        }
    }
}
