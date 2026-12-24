package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ZarPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * System-wide persistent 5-Gear Ergonomic Analog Meshed Edge Wheel Service.
 */
class ZarEdgeWheelService : Service(), EdgeWheelHostCallback {

    companion object {
        private const val CHANNEL_ID = "zar_edge_wheel_channel"
        private const val NOTIFICATION_ID = 4091
        const val ACTION_STOP = "com.example.action.STOP_EDGE_WHEEL"
        const val ACTION_PREVIEW = "com.example.action.PREVIEW_EDGE_WHEEL"

        fun canDrawOverlays(context: Context): Boolean =
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

        fun openOverlayPermissionSettings(context: Context) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (!launched) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }

        fun syncServiceState(context: Context, enabled: Boolean, previewAfterStart: Boolean = false) {
            val appCtx = context.applicationContext
            if (!enabled || !canDrawOverlays(appCtx)) {
                runCatching { appCtx.stopService(Intent(appCtx, ZarEdgeWheelService::class.java)) }
                return
            }
            val intent = Intent(appCtx, ZarEdgeWheelService::class.java).apply {
                if (previewAfterStart) action = ACTION_PREVIEW
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var preferencesStore: ZarPreferencesStore
    private var wheelView: ZarEdgeWheelView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var audioManager: AudioManager? = null
    private var cameraManager: CameraManager? = null

    private var verticalPositionFraction: Float = 0.66f
    private var leftHanded: Boolean = false
    private var isOverlayEngaged: Boolean = false

    private var volumeFinePercent: Float = 50f
    private var preMuteVolumePercent: Float = 50f
    private var brightnessFinePercent: Float = 50f
    private var torchEnabled: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        preferencesStore = ZarPreferencesStore(applicationContext)

        if (!canDrawOverlays(this)) {
            stopSelf()
            return
        }

        startMinimalForeground()
        attachOverlayView()
        observePreferences()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                runCatching { preferencesStore.setEdgeWheelEnabled(false) }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (wheelView == null) {
            attachOverlayView()
        }
        if (intent?.action == ACTION_PREVIEW) {
            wheelView?.showBriefPreview("TEKERLEK AKTİF")
        }
        return START_STICKY
    }

    override fun onDestroy() {
        ZarAccessibilityBridge.updatePointer(false, 0f, 0f)
        wheelView?.let { v ->
            v.cleanup()
            runCatching { windowManager.removeViewImmediate(v) }
        }
        wheelView = null
        layoutParams = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startMinimalForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zar Analog Tekerlek",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Sistem geneli 5 dişli ergonomik analog kenar tekerleği"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ZarEdgeWheelService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Zar Analog Tekerlek")
            .setContentText("Tek başparmakla kaydır, optik imleç, zoom, ses, ışık ve sistem kontrolü")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openAppIntent)
            .addAction(0, "Kapat", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlayView() {
        val view = ZarEdgeWheelView(this, this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            view.dormantWidthPx,
            view.dormantHeightPx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 0
            y = computeAnchorY(view.dormantHeightPx)
        }

        wheelView = view
        layoutParams = params
        runCatching { windowManager.addView(view, params) }
    }

    private fun observePreferences() {
        serviceScope.launch {
            preferencesStore.preferences.collectLatest { prefs ->
                if (!prefs.edgeWheelEnabled) {
                    stopSelf()
                    return@collectLatest
                }
                leftHanded = prefs.leftHandedMode
                verticalPositionFraction = prefs.edgeWheelVerticalPosition
                wheelView?.let { v ->
                    v.leftEdge = prefs.leftHandedMode
                    v.hapticsEnabled = prefs.hapticFeedback
                    v.soundEnabled = prefs.tactileSoundEnabled
                    v.sensitivity = prefs.edgeWheelSensitivity
                }
                updateWindowBounds(isOverlayEngaged)
            }
        }
    }

    private fun computeAnchorY(windowHeightPx: Int): Int {
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(800)
        val center = (screenH * verticalPositionFraction).roundToInt()
        return (center - windowHeightPx / 2).coerceIn(0, (screenH - windowHeightPx).coerceAtLeast(0))
    }

    private fun updateWindowBounds(engaged: Boolean) {
        val v = wheelView ?: return
        val lp = layoutParams ?: return
        val targetW = if (engaged) v.expandedWidthPx else v.dormantWidthPx
        val targetH = if (engaged) v.expandedHeightPx else v.dormantHeightPx
        val targetGravity = Gravity.TOP or if (leftHanded) Gravity.START else Gravity.END
        val targetY = computeAnchorY(targetH)

        if (lp.width != targetW || lp.height != targetH || lp.gravity != targetGravity || lp.y != targetY) {
            lp.width = targetW
            lp.height = targetH
            lp.gravity = targetGravity
            lp.y = targetY
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
    }

    // ---- EdgeWheelHostCallback ----

    override fun onEngagementChanged(engaged: Boolean) {
        isOverlayEngaged = engaged
        updateWindowBounds(engaged)
    }

    override fun onResolveContext(): EdgeWheelAppContext {
        volumeFinePercent = readCurrentMediaVolumePercent().toFloat()
        if (volumeFinePercent > 4f) preMuteVolumePercent = volumeFinePercent
        brightnessFinePercent = readCurrentBrightnessPercent().toFloat()
        return EdgeWheelContextResolver.resolveNow(this)
    }

    override fun onReadGearValuePercent(gear: EdgeWheelGear): Int = when (gear) {
        EdgeWheelGear.VOLUME -> volumeFinePercent.roundToInt().coerceIn(0, 100)
        EdgeWheelGear.BRIGHTNESS -> brightnessFinePercent.roundToInt().coerceIn(0, 100)
        else -> 50
    }

    override fun onStepVolume(deltaDetents: Int): Pair<Int, Boolean> =
        stepMediaVolume(deltaDetents)

    override fun onToggleMute(): Pair<Boolean, Int> {
        val am = audioManager ?: return false to 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (cur > 0) {
            preMuteVolumePercent = ((cur.toFloat() / max.toFloat()) * 100f).coerceAtLeast(25f)
            volumeFinePercent = 0f
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0) }
            true to 0
        } else {
            val restorePct = preMuteVolumePercent.coerceIn(20f, 100f)
            volumeFinePercent = restorePct
            val targetIdx = ((restorePct / 100f) * max).roundToInt().coerceIn(1, max)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0) }
            false to restorePct.roundToInt()
        }
    }

    override fun onCycleRingerMode(): String {
        val am = audioManager ?: return "🔔 SESLİ"
        val cur = runCatching { am.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        val next = when (cur) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        val applied = runCatching {
            am.ringerMode = next
            am.ringerMode
        }.getOrElse {
            // If DND restricts SILENT, cycle directly back to NORMAL
            runCatching {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                AudioManager.RINGER_MODE_NORMAL
            }.getOrDefault(cur)
        }
        return when (applied) {
            AudioManager.RINGER_MODE_SILENT -> "🔕 SESSİZ ZİL"
            AudioManager.RINGER_MODE_VIBRATE -> "📳 TİTREŞİM"
            else -> "🔔 SESLİ ZİL"
        }
    }

    override fun onReadRingerGlyph(): String {
        val cur = runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }
            .getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        return when (cur) {
            AudioManager.RINGER_MODE_SILENT -> "🔕 ZİL"
            AudioManager.RINGER_MODE_VIBRATE -> "📳 TİT."
            else -> "🔔 ZİL"
        }
    }

    override fun onStepBrightness(deltaDetents: Int): Pair<Int, Boolean> =
        stepPerceptualBrightness(deltaDetents)

    override fun onApplyBrightnessPreset(percent: Int): Int {
        val clamped = percent.coerceIn(1, 100)
        brightnessFinePercent = clamped.toFloat()
        if (Settings.System.canWrite(this)) {
            writePerceptualBrightness(clamped.toFloat())
        }
        return clamped
    }

    override fun onToggleAutoBrightness(): Boolean {
        if (!Settings.System.canWrite(this)) return false
        val currentlyAuto = onReadAutoBrightness()
        val nextMode = if (currentlyAuto) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        runCatching {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, nextMode)
        }
        return !currentlyAuto
    }

    override fun onReadAutoBrightness(): Boolean = runCatching {
        Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    override fun onToggleTorch(): Boolean {
        val cm = cameraManager ?: return false
        val next = !torchEnabled
        val toggled = runCatching {
            val backCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facingBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && facingBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (backCameraId != null) {
                cm.setTorchMode(backCameraId, next)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (toggled) {
            torchEnabled = next
        }
        return torchEnabled
    }

    override fun onReadTorchState(): Boolean = torchEnabled

    override fun onDispatchMediaKey(direction: Int) {
        val code = when {
            direction < 0 -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            direction > 0 -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        dispatchMediaKey(code)
    }

    override fun onScrollScreen(dxPx: Float, dyPx: Float): Boolean =
        ZarAccessibilityBridge.scroll(dxPx, dyPx)

    override fun onFastFling(scrollDown: Boolean): Boolean =
        ZarAccessibilityBridge.fastFling(scrollDown)

    override fun onUpdatePointer(
        visible: Boolean,
        xPx: Float,
        yPx: Float,
        dragArmed: Boolean,
        dragAnchorX: Float,
        dragAnchorY: Float
    ) {
        ZarAccessibilityBridge.updatePointer(visible, xPx, yPx, dragArmed, dragAnchorX, dragAnchorY)
    }

    override fun onPointerClick(xPx: Float, yPx: Float, longPress: Boolean): Boolean =
        ZarAccessibilityBridge.clickAt(xPx, yPx, longPress)

    override fun onPointerDrag(startX: Float, startY: Float, endX: Float, endY: Float): Boolean =
        ZarAccessibilityBridge.dragFromTo(startX, startY, endX, endY)

    override fun onPointerPinchZoom(centerX: Float, centerY: Float, zoomIn: Boolean): Boolean =
        ZarAccessibilityBridge.pinchZoomAt(centerX, centerY, zoomIn)

    override fun onExecuteSystemAction(action: EdgeWheelSystemAction): String {
        return when (action) {
            EdgeWheelSystemAction.Back -> {
                if (ZarAccessibilityBridge.performBack()) "← GERİ"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.Home -> {
                if (!ZarAccessibilityBridge.performHome()) EdgeWheelContextResolver.launchZarHome(this)
                "⌂ ANA EKRAN"
            }
            EdgeWheelSystemAction.Recents -> {
                if (ZarAccessibilityBridge.performRecents()) "▢ SON UYG."
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.Notifications -> {
                if (ZarAccessibilityBridge.performNotifications()) "▾ BİLDİRİM"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.QuickSettings -> {
                if (ZarAccessibilityBridge.performQuickSettings()) "⚙ HIZLI AYAR"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.Screenshot -> {
                if (ZarAccessibilityBridge.performScreenshot()) "⬚ EKRAN GÖRÜNTÜSÜ"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.LockScreen -> {
                if (ZarAccessibilityBridge.performLockScreen()) "⏻ KİLİTLENDİ"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.SplitScreen -> {
                if (ZarAccessibilityBridge.performSplitScreen()) "⊞ BÖLÜNMÜŞ EKRAN"
                else {
                    ZarAccessibilityBridge.openAccessibilitySettings(this)
                    "ERİŞİLEBİLİRLİK AÇ"
                }
            }
            EdgeWheelSystemAction.TorchToggle -> {
                val on = onToggleTorch()
                if (on) "⚡ FENER AÇIK" else "⚡ FENER KAPALI"
            }
            EdgeWheelSystemAction.MediaPrev -> {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                "⏮ ÖNCEKİ PARÇA"
            }
            EdgeWheelSystemAction.MediaPlayPause -> {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                "⏯ OYNAT / DUR"
            }
            EdgeWheelSystemAction.MediaNext -> {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                "⏭ SONRAKİ PARÇA"
            }
            is EdgeWheelSystemAction.LaunchApp -> {
                EdgeWheelContextResolver.launchApp(this, action.packageName)
                "↗ ${action.appLabel.uppercase()}"
            }
        }
    }

    override fun onQuickBack(): Boolean {
        if (ZarAccessibilityBridge.performBack()) return true
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        return false
    }

    override fun onLongPressHome() {
        if (!ZarAccessibilityBridge.performHome()) {
            EdgeWheelContextResolver.launchZarHome(this)
        }
    }

    override fun onDragVerticalAnchor(fraction: Float, commit: Boolean) {
        val clamped = fraction.coerceIn(0.20f, 0.86f)
        verticalPositionFraction = clamped
        updateWindowBounds(isOverlayEngaged)
        if (commit) {
            serviceScope.launch {
                runCatching { preferencesStore.setEdgeWheelVerticalPosition(clamped) }
            }
        }
    }

    override fun onToggleHandedness(): Boolean {
        val nextLeft = !leftHanded
        leftHanded = nextLeft
        updateWindowBounds(isOverlayEngaged)
        serviceScope.launch {
            runCatching { preferencesStore.setLeftHandedMode(nextLeft) }
        }
        return nextLeft
    }

    override fun onRequestAccessibilityPermission() {
        ZarAccessibilityBridge.openAccessibilitySettings(this)
    }

    // ---- Real Hardware Controllers ----

    private fun readCurrentMediaVolumePercent(): Int {
        val am = audioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return ((cur.toFloat() / max.toFloat()) * 100f).roundToInt()
    }

    private fun stepMediaVolume(deltaDetents: Int): Pair<Int, Boolean> {
        val am = audioManager ?: return 50 to false
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val stepSize = (100f / max.toFloat()).coerceIn(3f, 6.5f) * 0.72f
        val prev = volumeFinePercent
        val next = (prev + deltaDetents * stepSize).coerceIn(0f, 100f)
        val hitBoundary = (next == 0f && deltaDetents < 0) || (next == 100f && deltaDetents > 0)
        volumeFinePercent = next
        if (next > 4f) preMuteVolumePercent = next

        val targetIndex = ((next / 100f) * max).roundToInt().coerceIn(0, max)
        val currentIndex = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (targetIndex != currentIndex) {
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0) }
        }
        return next.roundToInt() to hitBoundary
    }

    private fun readCurrentBrightnessPercent(): Int {
        val raw = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(1, 255)
        val linear = (raw / 255f).pow(1f / 2.0f)
        return (linear * 100f).roundToInt().coerceIn(1, 100)
    }

    private fun stepPerceptualBrightness(deltaDetents: Int): Pair<Int, Boolean> {
        if (!Settings.System.canWrite(this)) {
            return stepMediaVolume(deltaDetents)
        }
        val prev = brightnessFinePercent
        val next = (prev + deltaDetents * 2.5f).coerceIn(1f, 100f)
        val hitBoundary = (next <= 1f && deltaDetents < 0) || (next >= 100f && deltaDetents > 0)
        brightnessFinePercent = next
        writePerceptualBrightness(next)
        return next.roundToInt() to hitBoundary
    }

    private fun writePerceptualBrightness(percent: Float) {
        val curvedRaw = ((percent / 100f).pow(2.0f) * 255f).roundToInt().coerceIn(2, 255)
        runCatching {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, curvedRaw)
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }
}
