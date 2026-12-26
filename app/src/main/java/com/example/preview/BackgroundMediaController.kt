package com.example.preview

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.system.FileCategory
import com.example.system.SafFileItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@Immutable
data class BackgroundMediaState(
    val file: SafFileItem? = null,
    val siblings: List<SafFileItem> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val isBuffering: Boolean = false
) {
    val isActive: Boolean get() = file != null
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val playableSiblings: List<SafFileItem>
        get() = siblings.filter { it.category == FileCategory.AUDIO || it.category == FileCategory.VIDEO }

    val currentIndex: Int
        get() = playableSiblings.indexOfFirst { it.documentUri == file?.documentUri }

    val hasPrev: Boolean get() = currentIndex > 0
    val hasNext: Boolean get() = currentIndex >= 0 && currentIndex < playableSiblings.lastIndex
}

/**
 * Battery-conscious Background Audio/Video playback engine for Zar's Universal Previewer & Living Dynamic Island.
 * - Plays audio tracks (and audio streams of video files) reliably even when preview closes or screen turns off.
 * - Handles AudioFocus & ACTION_AUDIO_BECOMING_NOISY (headphone unplug auto-pause).
 * - Position ticker coroutine runs ONLY while actively playing (zero idle battery drain).
 * - Syncs with ZarMediaPlaybackService (foregroundServiceType="mediaPlayback") for lock-screen / shade controls.
 */
object BackgroundMediaEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(BackgroundMediaState())
    val state: StateFlow<BackgroundMediaState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var noisyReceiverRegistered = false

    private val speedSteps = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
            }
        }
    }

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            audioManager = appContext?.getSystemService(AudioManager::class.java)
        }
    }

    fun play(
        context: Context,
        file: SafFileItem,
        siblings: List<SafFileItem> = emptyList(),
        startPositionMs: Int = 0,
        speed: Float = _state.value.playbackSpeed
    ) {
        init(context)
        val ctx = appContext ?: return
        val playableList = if (siblings.any { it.documentUri == file.documentUri }) {
            siblings
        } else {
            listOf(file) + siblings
        }

        releasePlayerOnly()
        _state.value = BackgroundMediaState(
            file = file,
            siblings = playableList,
            isPlaying = false,
            positionMs = startPositionMs.coerceAtLeast(0),
            durationMs = 0,
            playbackSpeed = speed,
            isBuffering = true
        )

        val mp = MediaPlayer()
        mediaPlayer = mp
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val localFile = file.localPath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            if (localFile != null) {
                mp.setDataSource(localFile.absolutePath)
            } else {
                mp.setDataSource(ctx, file.documentUri)
            }
            mp.setOnPreparedListener { player ->
                if (mediaPlayer !== player) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                val dur = player.duration.coerceAtLeast(0)
                if (startPositionMs in 1 until dur) {
                    runCatching { player.seekTo(startPositionMs) }
                }
                applySpeed(player, speed)
                requestAudioFocus()
                registerNoisyReceiver(ctx)
                player.start()
                _state.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        durationMs = dur,
                        positionMs = runCatching { player.currentPosition }.getOrDefault(startPositionMs)
                    )
                }
                startTicker()
                syncForegroundService(ctx)
            }
            mp.setOnCompletionListener { player ->
                if (mediaPlayer !== player) return@setOnCompletionListener
                if (_state.value.hasNext) {
                    playNextSibling()
                } else {
                    stopTicker()
                    _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                    syncForegroundService(ctx)
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                if (mediaPlayer !== player) return@setOnErrorListener true
                stop()
                true
            }
            mp.prepareAsync()
        }.onFailure {
            if (mediaPlayer === mp) stop()
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: run {
            val existing = _state.value.file
            val ctx = appContext
            if (existing != null && ctx != null) {
                play(ctx, existing, _state.value.siblings, _state.value.positionMs, _state.value.playbackSpeed)
            }
            return
        }
        val ctx = appContext ?: return
        runCatching {
            if (mp.isPlaying) {
                pause()
            } else {
                requestAudioFocus()
                registerNoisyReceiver(ctx)
                mp.start()
                _state.update { it.copy(isPlaying = true) }
                startTicker()
                syncForegroundService(ctx)
            }
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        val ctx = appContext
        runCatching {
            if (mp.isPlaying) mp.pause()
        }
        stopTicker()
        _state.update {
            it.copy(
                isPlaying = false,
                positionMs = runCatching { mp.currentPosition }.getOrDefault(it.positionMs)
            )
        }
        if (ctx != null) syncForegroundService(ctx)
    }

    fun seekBy(deltaMs: Int) {
        val mp = mediaPlayer ?: return
        val dur = _state.value.durationMs
        if (dur <= 0) return
        val target = (runCatching { mp.currentPosition }.getOrDefault(_state.value.positionMs) + deltaMs)
            .coerceIn(0, dur)
        runCatching { mp.seekTo(target) }
        _state.update { it.copy(positionMs = target) }
    }

    fun seekToFraction(fraction: Float) {
        val mp = mediaPlayer ?: return
        val dur = _state.value.durationMs
        if (dur <= 0) return
        val target = (dur * fraction.coerceIn(0f, 1f)).toInt().coerceIn(0, dur)
        runCatching { mp.seekTo(target) }
        _state.update { it.copy(positionMs = target) }
    }

    fun cycleSpeed(): Float {
        val cur = _state.value.playbackSpeed
        val idx = speedSteps.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f }
        val next = speedSteps[(idx + 1) % speedSteps.size]
        mediaPlayer?.let { applySpeed(it, next) }
        _state.update { it.copy(playbackSpeed = next) }
        return next
    }

    fun playNextSibling() {
        val cur = _state.value
        val ctx = appContext ?: return
        val list = cur.playableSiblings
        val idx = cur.currentIndex
        if (idx >= 0 && idx < list.lastIndex) {
            play(ctx, list[idx + 1], cur.siblings, startPositionMs = 0, speed = cur.playbackSpeed)
        }
    }

    fun playPrevSibling() {
        val cur = _state.value
        val ctx = appContext ?: return
        if (cur.positionMs > 4000) {
            seekToFraction(0f)
            return
        }
        val list = cur.playableSiblings
        val idx = cur.currentIndex
        if (idx > 0) {
            play(ctx, list[idx - 1], cur.siblings, startPositionMs = 0, speed = cur.playbackSpeed)
        }
    }

    fun stop() {
        stopTicker()
        releasePlayerOnly()
        abandonAudioFocus()
        unregisterNoisyReceiver()
        _state.value = BackgroundMediaState()
        appContext?.let { ctx ->
            runCatching {
                ctx.stopService(Intent(ctx, ZarMediaPlaybackService::class.java))
            }
        }
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val wasPlaying = player.isPlaying
                val params = runCatching { player.playbackParams }.getOrDefault(PlaybackParams())
                params.speed = speed
                player.playbackParams = params
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp == null || !runCatching { mp.isPlaying }.getOrDefault(false)) break
                val pos = runCatching { mp.currentPosition }.getOrDefault(_state.value.positionMs)
                val dur = runCatching { mp.duration }.getOrDefault(_state.value.durationMs).coerceAtLeast(0)
                _state.update { it.copy(positionMs = pos, durationMs = dur, isPlaying = true) }
                delay(500L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun releasePlayerOnly() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            audioFocusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(focusChangeListener) }
        }
    }

    private fun registerNoisyReceiver(ctx: Context) {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                ctx,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        appContext?.let { ctx ->
            runCatching { ctx.unregisterReceiver(noisyReceiver) }
        }
        noisyReceiverRegistered = false
    }

    private fun syncForegroundService(ctx: Context) {
        val cur = _state.value
        if (!cur.isActive) return
        val intent = Intent(ctx, ZarMediaPlaybackService::class.java).apply {
            action = ZarMediaPlaybackService.ACTION_SYNC
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }
}

/**
 * Minimal Play-policy-compliant foreground media playback service (foregroundServiceType="mediaPlayback")
 * that keeps background preview audio alive when switching apps or locking the screen,
 * with Play/Pause, Next, and Stop quick controls in the notification shade.
 */
class ZarMediaPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "zar_bg_media_channel"
        const val NOTIFICATION_ID = 4207
        const val ACTION_SYNC = "com.example.media.ACTION_SYNC"
        const val ACTION_TOGGLE = "com.example.media.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.example.media.ACTION_NEXT"
        const val ACTION_PREV = "com.example.media.ACTION_PREV"
        const val ACTION_STOP = "com.example.media.ACTION_STOP"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        BackgroundMediaEngine.init(applicationContext)
        when (intent?.action) {
            ACTION_TOGGLE -> BackgroundMediaEngine.togglePlayPause()
            ACTION_NEXT -> BackgroundMediaEngine.playNextSibling()
            ACTION_PREV -> BackgroundMediaEngine.playPrevSibling()
            ACTION_STOP -> {
                BackgroundMediaEngine.stop()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = BackgroundMediaEngine.state.value
        if (!state.isActive) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val notification = buildNotification(state)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Arka Plan Oynatıcı",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Zar dosya önizleyici arka plan ses oynatma kontrolleri"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(state: BackgroundMediaState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun serviceAction(action: String, reqCode: Int): PendingIntent {
            val i = Intent(this, ZarMediaPlaybackService::class.java).setAction(action)
            return PendingIntent.getService(
                this,
                reqCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val title = state.file?.name?.substringBeforeLast('.') ?: "Medya"
        val subtitle = buildString {
            append(if (state.isPlaying) "Çalıyor" else "Duraklatıldı")
            if (state.playbackSpeed != 1.0f) {
                append(" · ${state.playbackSpeed}x")
            }
            if (state.playableSiblings.size > 1 && state.currentIndex >= 0) {
                append(" · ${state.currentIndex + 1}/${state.playableSiblings.size}")
            }
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentPi)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)

        if (state.hasPrev) {
            builder.addAction(
                android.R.drawable.ic_media_previous,
                "Önceki",
                serviceAction(ACTION_PREV, 1)
            )
        }
        builder.addAction(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (state.isPlaying) "Duraklat" else "Oynat",
            serviceAction(ACTION_TOGGLE, 2)
        )
        if (state.hasNext) {
            builder.addAction(
                android.R.drawable.ic_media_next,
                "Sonraki",
                serviceAction(ACTION_NEXT, 3)
            )
        }
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Kapat",
            serviceAction(ACTION_STOP, 4)
        )
        return builder.build()
    }
}
