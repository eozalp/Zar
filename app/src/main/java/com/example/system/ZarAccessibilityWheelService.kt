package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Clean process-local bridge between ZarAccessibilityWheelService (motor + optical reticle)
 * and ZarEdgeWheelService (hardware-canvas analog drum UI).
 */
object ZarAccessibilityBridge {
    @Volatile
    private var serviceRef: WeakReference<ZarAccessibilityWheelService>? = null

    @Volatile
    var latestForegroundPackage: String? = null
        internal set

    val isConnected: Boolean
        get() = serviceRef?.get() != null

    internal fun attach(service: ZarAccessibilityWheelService) {
        serviceRef = WeakReference(service)
    }

    internal fun detach(service: ZarAccessibilityWheelService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
        }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun scroll(dxPx: Float, dyPx: Float): Boolean =
        serviceRef?.get()?.enqueueScroll(dxPx, dyPx) ?: false

    fun fastFling(scrollDown: Boolean): Boolean =
        serviceRef?.get()?.dispatchFastFling(scrollDown) ?: false

    fun updatePointer(
        visible: Boolean,
        xPx: Float,
        yPx: Float,
        dragArmed: Boolean = false,
        dragAnchorX: Float = 0f,
        dragAnchorY: Float = 0f
    ) {
        serviceRef?.get()?.updateReticle(visible, xPx, yPx, dragArmed, dragAnchorX, dragAnchorY)
    }

    fun clickAt(xPx: Float, yPx: Float, longPress: Boolean = false): Boolean =
        serviceRef?.get()?.dispatchPointerTap(xPx, yPx, longPress) ?: false

    fun dragFromTo(startX: Float, startY: Float, endX: Float, endY: Float): Boolean =
        serviceRef?.get()?.dispatchPointerDrag(startX, startY, endX, endY) ?: false

    fun pinchZoomAt(centerX: Float, centerY: Float, zoomIn: Boolean): Boolean =
        serviceRef?.get()?.dispatchPinchZoom(centerX, centerY, zoomIn) ?: false

    fun performBack(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false

    fun performHome(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false

    fun performRecents(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) ?: false

    fun performNotifications(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) ?: false

    fun performQuickSettings(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) ?: false

    fun performSplitScreen(): Boolean =
        serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) ?: false

    fun performScreenshot(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) ?: false
        } else {
            false
        }

    fun performLockScreen(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            serviceRef?.get()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) ?: false
        } else {
            false
        }
}

/**
 * Personal-use Accessibility motor powering Zar's One-Thumb Analog Wheel:
 * - Smooth, coalesced vertical & horizontal scroll gestures + rapid page-jump flings.
 * - Full-screen Braun/Leica Optical Crosshair Reticle (`TYPE_ACCESSIBILITY_OVERLAY`) supporting
 *   exact pixel taps, long-presses, drag-and-drop swipes, and two-finger pinch-to-zoom right at
 *   the crosshair coordinates!
 * - Instant OS actions: Back, Home, Recents, Notifications, Quick Settings, Screenshot, Lock, Split.
 */
class ZarAccessibilityWheelService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var reticleView: ZarPointerReticleView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val gestureInFlight = AtomicBoolean(false)
    private var pendingScrollDx = 0f
    private var pendingScrollDy = 0f

    override fun onServiceConnected() {
        super.onServiceConnected()
        ZarAccessibilityBridge.attach(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        attachReticleOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank() && pkg != "com.android.systemui") {
                ZarAccessibilityBridge.latestForegroundPackage = pkg
            }
        }
    }

    override fun onInterrupt() {
        pendingScrollDx = 0f
        pendingScrollDy = 0f
        gestureInFlight.set(false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        detachReticleOverlay()
        ZarAccessibilityBridge.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detachReticleOverlay()
        ZarAccessibilityBridge.detach(this)
        super.onDestroy()
    }

    private fun attachReticleOverlay() {
        if (reticleView != null) return
        val wm = windowManager ?: return
        val view = ZarPointerReticleView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        reticleView = view
        runCatching { wm.addView(view, params) }
    }

    private fun detachReticleOverlay() {
        val v = reticleView ?: return
        reticleView = null
        v.cleanup()
        runCatching { windowManager?.removeViewImmediate(v) }
    }

    internal fun updateReticle(
        visible: Boolean,
        xPx: Float,
        yPx: Float,
        dragArmed: Boolean,
        dragAnchorX: Float,
        dragAnchorY: Float
    ) {
        mainHandler.post {
            reticleView?.updatePosition(visible, xPx, yPx, dragArmed, dragAnchorX, dragAnchorY)
        }
    }

    internal fun enqueueScroll(dxPx: Float, dyPx: Float): Boolean {
        mainHandler.post {
            pendingScrollDx += dxPx
            pendingScrollDy += dyPx
            if (gestureInFlight.compareAndSet(false, true)) {
                pumpNextScrollStroke()
            }
        }
        return true
    }

    private fun pumpNextScrollStroke() {
        val dx = pendingScrollDx
        val dy = pendingScrollDy
        pendingScrollDx = 0f
        pendingScrollDy = 0f

        if (abs(dx) < 6f && abs(dy) < 6f) {
            gestureInFlight.set(false)
            return
        }

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.toFloat().coerceAtLeast(360f)
        val screenH = dm.heightPixels.toFloat().coerceAtLeast(640f)

        val centerX = screenW * 0.46f
        val centerY = screenH * 0.50f
        val maxStrokeX = screenW * 0.40f
        val maxStrokeY = screenH * 0.42f

        val fingerDx = (-dx).coerceIn(-maxStrokeX, maxStrokeX)
        val fingerDy = (-dy).coerceIn(-maxStrokeY, maxStrokeY)

        val startX = (centerX - fingerDx * 0.5f).coerceIn(screenW * 0.10f, screenW * 0.86f)
        val startY = (centerY - fingerDy * 0.5f).coerceIn(screenH * 0.14f, screenH * 0.86f)
        val endX = (startX + fingerDx).coerceIn(screenW * 0.08f, screenW * 0.88f)
        val endY = (startY + fingerDy).coerceIn(screenH * 0.10f, screenH * 0.90f)

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val magnitude = maxOf(abs(endX - startX), abs(endY - startY))
        val durationMs = (62L + (magnitude / dm.density * 0.20f).toLong()).coerceIn(62L, 140L)

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()

        val dispatched = runCatching {
            dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        mainHandler.post { pumpNextScrollStroke() }
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        pendingScrollDx = 0f
                        pendingScrollDy = 0f
                        gestureInFlight.set(false)
                    }
                },
                null
            )
        }.getOrDefault(false)

        if (!dispatched) {
            gestureInFlight.set(false)
        }
    }

    /**
     * Rapid ballistic page-jump fling (top/bottom quick leap).
     */
    internal fun dispatchFastFling(scrollDown: Boolean): Boolean {
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.toFloat().coerceAtLeast(360f)
        val screenH = dm.heightPixels.toFloat().coerceAtLeast(640f)
        val x = screenW * 0.46f
        val startY = if (scrollDown) screenH * 0.78f else screenH * 0.22f
        val endY = if (scrollDown) screenH * 0.18f else screenH * 0.82f

        mainHandler.post {
            pendingScrollDx = 0f
            pendingScrollDy = 0f
            val path = Path().apply {
                moveTo(x, startY)
                lineTo(x, endY)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 85L))
                .build()
            runCatching { dispatchGesture(gesture, null, null) }
        }
        return true
    }

    internal fun dispatchPointerTap(xPx: Float, yPx: Float, longPress: Boolean): Boolean {
        val dm = resources.displayMetrics
        val safeX = xPx.coerceIn(2f, dm.widthPixels.toFloat() - 2f)
        val safeY = yPx.coerceIn(2f, dm.heightPixels.toFloat() - 2f)

        mainHandler.post {
            reticleView?.triggerClickFlash(safeX, safeY)
            val path = Path().apply { moveTo(safeX, safeY) }
            val duration = if (longPress) 540L else 36L
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
                .build()
            runCatching { dispatchGesture(gesture, null, null) }
        }
        return true
    }

    /**
     * Smooth real finger drag/swipe from anchor (startX, startY) to (endX, endY) —
     * lets one thumb scrub video timelines, move sliders, pan maps, or swipe cards!
     */
    internal fun dispatchPointerDrag(startX: Float, startY: Float, endX: Float, endY: Float): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(360f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(640f)
        val sx = startX.coerceIn(4f, w - 4f)
        val sy = startY.coerceIn(4f, h - 4f)
        val ex = endX.coerceIn(4f, w - 4f)
        val ey = endY.coerceIn(4f, h - 4f)

        mainHandler.post {
            reticleView?.triggerClickFlash(ex, ey)
            val path = Path().apply {
                moveTo(sx, sy)
                lineTo(ex, ey)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 260L))
                .build()
            runCatching { dispatchGesture(gesture, null, null) }
        }
        return true
    }

    /**
     * True two-finger multi-stroke Pinch-In / Pinch-Out centered directly on the optical crosshair!
     */
    internal fun dispatchPinchZoom(centerX: Float, centerY: Float, zoomIn: Boolean): Boolean {
        val dm = resources.displayMetrics
        val density = dm.density
        val w = dm.widthPixels.toFloat().coerceAtLeast(360f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(640f)

        val margin = 120f * density
        val cx = centerX.coerceIn(margin.coerceAtMost(w * 0.45f), (w - margin).coerceAtLeast(w * 0.55f))
        val cy = centerY.coerceIn(margin.coerceAtMost(h * 0.45f), (h - margin).coerceAtLeast(h * 0.55f))

        val rNear = 24f * density
        val rFar = 104f * density
        val rStart = if (zoomIn) rNear else rFar
        val rEnd = if (zoomIn) rFar else rNear

        mainHandler.post {
            reticleView?.triggerClickFlash(cx, cy)
            val path1 = Path().apply {
                moveTo(cx - rStart, cy - rStart)
                lineTo(cx - rEnd, cy - rEnd)
            }
            val path2 = Path().apply {
                moveTo(cx + rStart, cy + rStart)
                lineTo(cx + rEnd, cy + rEnd)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path1, 0L, 210L))
                .addStroke(GestureDescription.StrokeDescription(path2, 0L, 210L))
                .build()
            runCatching { dispatchGesture(gesture, null, null) }
        }
        return true
    }
}

/**
 * Full-screen, non-touchable Braun / Leica Optical Crosshair Reticle overlay.
 * Also renders a crisp orange tether line when Pointer Drag Clutch (`✋`) is armed!
 */
private class ZarPointerReticleView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private var reticleVisible = false
    private var posX = 0f
    private var posY = 0f
    private var dragArmed = false
    private var dragAnchorX = 0f
    private var dragAnchorY = 0f
    private var flashProgress = 0f
    private var flashStartMs = 0L
    private val flashDurationMs = 180L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val flashTicker = object : Runnable {
        override fun run() {
            val elapsed = System.currentTimeMillis() - flashStartMs
            if (elapsed >= flashDurationMs) {
                flashProgress = 0f
                invalidate()
            } else {
                flashProgress = (elapsed.toFloat() / flashDurationMs.toFloat()).coerceIn(0f, 1f)
                invalidate()
                mainHandler.postDelayed(this, 16L)
            }
        }
    }

    private val shadowRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(175, 10, 12, 16)
        style = Paint.Style.STROKE
        strokeWidth = dp(3.4f)
    }
    private val whiteRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(240, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val orangeCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5500")
        style = Paint.Style.FILL
    }
    private val dragLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 255, 100, 30)
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
        strokeCap = Paint.Cap.ROUND
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5500")
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
    }

    fun updatePosition(
        visible: Boolean,
        xPx: Float,
        yPx: Float,
        dragArmed: Boolean,
        dragAnchorX: Float,
        dragAnchorY: Float
    ) {
        reticleVisible = visible
        posX = xPx
        posY = yPx
        this.dragArmed = dragArmed
        this.dragAnchorX = dragAnchorX
        this.dragAnchorY = dragAnchorY
        invalidate()
    }

    fun triggerClickFlash(xPx: Float, yPx: Float) {
        posX = xPx
        posY = yPx
        flashStartMs = System.currentTimeMillis()
        flashProgress = 0.01f
        mainHandler.removeCallbacks(flashTicker)
        mainHandler.post(flashTicker)
    }

    fun cleanup() {
        mainHandler.removeCallbacks(flashTicker)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!reticleVisible && flashProgress <= 0f) return

        val outerR = dp(11.5f)
        val tickInner = dp(13.5f)
        val tickOuter = dp(17.5f)

        if (flashProgress > 0f) {
            val rippleR = outerR + dp(18f) * flashProgress
            flashPaint.alpha = ((1f - flashProgress) * 230f).toInt().coerceIn(0, 255)
            canvas.drawCircle(posX, posY, rippleR, flashPaint)
        }

        if (!reticleVisible) return

        // If Drag Clutch is armed, draw anchor pip + crisp orange vector tether to current target!
        if (dragArmed && dragAnchorX > 0f && dragAnchorY > 0f) {
            canvas.drawLine(dragAnchorX, dragAnchorY, posX, posY, shadowRingPaint)
            canvas.drawLine(dragAnchorX, dragAnchorY, posX, posY, dragLinePaint)
            canvas.drawCircle(dragAnchorX, dragAnchorY, dp(5.5f), shadowRingPaint)
            canvas.drawCircle(dragAnchorX, dragAnchorY, dp(4.0f), orangeCenterPaint)
        }

        canvas.drawCircle(posX, posY, outerR, shadowRingPaint)
        canvas.drawCircle(posX, posY, outerR, if (dragArmed) dragLinePaint else whiteRingPaint)

        for (paint in arrayOf(shadowRingPaint, whiteRingPaint)) {
            canvas.drawLine(posX, posY - tickInner, posX, posY - tickOuter, paint)
            canvas.drawLine(posX, posY + tickInner, posX, posY + tickOuter, paint)
            canvas.drawLine(posX - tickInner, posY, posX - tickOuter, posY, paint)
            canvas.drawLine(posX + tickInner, posY, posX + tickOuter, posY, paint)
        }

        canvas.drawCircle(posX, posY, dp(2.8f), orangeCenterPaint)
    }
}
