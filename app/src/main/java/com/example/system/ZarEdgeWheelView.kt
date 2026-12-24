package com.example.system

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.example.ui.components.TactileSoundKind
import com.example.ui.components.ZarTactileAudioEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Callbacks from the hardware-accelerated 5-Gear Ergonomic Analog Edge Wheel View to ZarEdgeWheelService.
 */
internal interface EdgeWheelHostCallback {
    fun onEngagementChanged(engaged: Boolean)
    fun onResolveContext(): EdgeWheelAppContext
    fun onReadGearValuePercent(gear: EdgeWheelGear): Int
    fun onStepVolume(deltaDetents: Int): Pair<Int, Boolean>
    fun onToggleMute(): Pair<Boolean, Int> // (isMutedNow, percentNow)
    fun onCycleRingerMode(): String
    fun onReadRingerGlyph(): String
    fun onStepBrightness(deltaDetents: Int): Pair<Int, Boolean>
    fun onApplyBrightnessPreset(percent: Int): Int
    fun onToggleAutoBrightness(): Boolean
    fun onReadAutoBrightness(): Boolean
    fun onToggleTorch(): Boolean
    fun onReadTorchState(): Boolean
    fun onDispatchMediaKey(direction: Int) // -1 = prev, 0 = play/pause, +1 = next
    fun onScrollScreen(dxPx: Float, dyPx: Float): Boolean
    fun onFastFling(scrollDown: Boolean): Boolean
    fun onUpdatePointer(
        visible: Boolean,
        xPx: Float,
        yPx: Float,
        dragArmed: Boolean = false,
        dragAnchorX: Float = 0f,
        dragAnchorY: Float = 0f
    )
    fun onPointerClick(xPx: Float, yPx: Float, longPress: Boolean): Boolean
    fun onPointerDrag(startX: Float, startY: Float, endX: Float, endY: Float): Boolean
    fun onPointerPinchZoom(centerX: Float, centerY: Float, zoomIn: Boolean): Boolean
    fun onExecuteSystemAction(action: EdgeWheelSystemAction): String
    fun onQuickBack(): Boolean
    fun onLongPressHome()
    fun onDragVerticalAnchor(fraction: Float, commit: Boolean)
    fun onToggleHandedness(): Boolean // returns new leftEdge state
    fun onRequestAccessibilityPermission()
}

/**
 * Pure Hardware-Accelerated Canvas View for Zar's System-Wide 5-Gear Ergonomic Analog Thumb Controller.
 *
 * Features & Ergonomics:
 * - Auto-dimming dormant bezel jewel (`24dp` invisible touch cushion, `4.5dp` visible metal edge strip).
 * - Live on-the-fly vertical repositioning by dragging the HUD header + 1-tap Left/Right edge flip (`⇄`)
 *   + 1-tap instant Back (`←`) right on the HUD header.
 * - SCROLL (`↕`): Velocity-adaptive V/H scrolling + Top/Bottom rapid jump (`⤒`/`⤓`) + Hands-free Reading Auto-Cruise (`▶`).
 * - POINTER (`⌖`): Ballistic optical trackpad + 0ms tap click + long-press + 2-finger Pinch-Zoom (`−`/`+`)
 *   + Drag/Swipe Clutch (`✋`) with live orange vector tether!
 * - VOLUME (`♪`): Millimetric 0–100% volume + Media transport + Instant Mute (`🔇`) + Ringer Cycler (`🔔`/`📳`).
 * - BRIGHTNESS (`☀`): Perceptual Leica dimming + Optical presets + Auto-Brightness toggle + Flashlight Torch (`⚡`).
 * - SYSTEM (`⌘`): One-thumb OS Utility Belt (Back, Home, Recents, Notifications, Quick Settings, Screenshot, Lock, Split, Torch, Recent Apps).
 */
internal class ZarEdgeWheelView(
    context: Context,
    private val callback: EdgeWheelHostCallback
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = v * resources.displayMetrics.scaledDensity

    val dormantWidthPx: Int = dp(24f).roundToInt()
    val dormantHeightPx: Int = dp(128f).roundToInt()
    val expandedWidthPx: Int = dp(264f).roundToInt()
    val expandedHeightPx: Int = dp(178f).roundToInt()

    var leftEdge: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }
    var hapticsEnabled: Boolean = true
    var soundEnabled: Boolean = true
    var sensitivity: Float = 1.0f
        set(value) {
            val clamped = value.coerceIn(0.65f, 1.50f)
            if (field != clamped) {
                field = clamped
                physics = EdgeWheelPhysics(clamped)
                rebuildPointerPhysics(preserveCursor = true)
            }
        }

    private var physics = EdgeWheelPhysics(1.0f)
    private var pointerPhysics: PointerTrackpadPhysics = createPointerPhysics()

    private var isEngaged: Boolean = false
    private var isHudLingering: Boolean = false
    private var isDormantDimmed: Boolean = false

    private enum class ActiveTouchMode { NONE, DRUM, HUD_BUTTON, HEADER_DRAG }
    private var activeTouchMode = ActiveTouchMode.NONE

    private var activeContext: EdgeWheelAppContext? = null
    private var activeGear: EdgeWheelGear = EdgeWheelGear.SCROLL
    private var manualGearOverride: EdgeWheelGear? = null
    private var manualGearOverridePackage: String? = null
    private var manualGearOverrideTimeMs: Long = 0L

    private var currentValuePercent: Int = 50
    private var systemActions: List<EdgeWheelSystemAction> = emptyList()
    private var selectedSystemIndex: Int = 0

    // Sub-slot selectors for Volume & Brightness horizontal pull
    private val mediaSubSlots = listOf("⏮ ÖNCEKİ", "⏯ OYNAT / DUR", "⏭ SONRAKİ")
    private val brightnessPresets = listOf(15 to "15% GECE", 50 to "50% ODA", 100 to "100% GÜNEŞ")
    private var selectedSubSlotIndex: Int = 1

    // Pointer Drag Clutch (`✋`) state
    private var pointerDragArmed: Boolean = false
    private var pointerDragAnchorX: Float = 0f
    private var pointerDragAnchorY: Float = 0f

    // Hands-free Reading Auto-Cruise (`▶`) state
    private var autoCruiseActive: Boolean = false
    private var autoCruiseLevel: Int = 1 // 1 = gentle, 2 = medium, 3 = brisk

    // Live vertical anchor drag feedback
    private var lastAnchorTickBucket: Int = -1
    private var liveAnchorPercent: Int = 66

    // Visual scroll accumulators
    private var visualDrumOffsetXDp: Float = 0f
    private var visualDrumOffsetYDp: Float = 0f
    private var lastScrollDirectionTag: String = "↕ DİKEY · ↔ YATAY"
    private var transientToast: String? = null

    private var lastRawX = 0f
    private var lastRawY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastEventTimeMs = 0L
    private var lastTapUpTimeMs = 0L
    private var lastEdgeScrollTimeMs = 0L
    private var longPressFired = false
    private var hasMovedBeyondTap = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val pointerTapSlopPx = dp(4.5f)

    // Pre-allocated layout & hit-test RectFs
    private val drumRect = RectF()
    private val hudRect = RectF()
    private val headerDragRect = RectF()
    private val headerBackRect = RectF()
    private val headerFlipRect = RectF()
    private val subActionRects = Array(3) { RectF() }
    private val systemCenterHitRect = RectF()
    private val gearHitRects = Array(EdgeWheelGear.entries.size) { RectF() }
    private val radarRect = RectF()
    private val rectScratch = RectF()
    private val exclusionRect = Rect()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val autoCruiseRunnable = object : Runnable {
        override fun run() {
            if (!autoCruiseActive) return
            val stepDp = when (autoCruiseLevel) {
                1 -> 34f
                2 -> 64f
                else -> 108f
            }
            val ok = callback.onScrollScreen(0f, dp(stepDp))
            if (!ok) {
                stopAutoCruise()
                return
            }
            visualDrumOffsetYDp += stepDp * 0.22f
            if (isEngaged || isHudLingering) invalidate()
            val intervalMs = when (autoCruiseLevel) {
                1 -> 520L
                2 -> 360L
                else -> 250L
            }
            mainHandler.postDelayed(this, intervalMs)
        }
    }

    private val dimDormantRunnable = Runnable {
        if (!isEngaged && !isHudLingering) {
            isDormantDimmed = true
            invalidate()
        }
    }

    private val longPressRunnable = Runnable {
        if (isEngaged && !hasMovedBeyondTap && activeTouchMode == ActiveTouchMode.DRUM) {
            longPressFired = true
            fireHaptic(HapticStyle.HEAVY)
            ZarTactileAudioEngine.play(context, TactileSoundKind.SAFETY_LOCK, soundEnabled)
            if (activeGear == EdgeWheelGear.POINTER) {
                val ok = callback.onPointerClick(pointerPhysics.cursorX, pointerPhysics.cursorY, longPress = true)
                transientToast = if (ok) "⌖ UZUN TIKLANDI" else "ERİŞİLEBİLİRLİK AÇ"
                if (!ok) callback.onRequestAccessibilityPermission()
                invalidate()
                scheduleCollapse(5000L)
            } else {
                stopAutoCruise()
                transientToast = "⌂ ANA EKRAN"
                invalidate()
                callback.onLongPressHome()
                scheduleCollapse(380L)
            }
        }
    }

    private val collapseRunnable = Runnable {
        isEngaged = false
        isHudLingering = false
        transientToast = null
        pointerDragArmed = false
        physics.reset()
        callback.onUpdatePointer(false, pointerPhysics.cursorX, pointerPhysics.cursorY)
        callback.onEngagementChanged(false)
        invalidate()
        mainHandler.removeCallbacks(dimDormantRunnable)
        mainHandler.postDelayed(dimDormantRunnable, 2800L)
    }

    // Pre-allocated Paints (zero allocation in onDraw for 120Hz buttery performance)
    private val signalOrangeColor = Color.parseColor("#FF5500")
    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2141518")
        style = Paint.Style.FILL
    }
    private val hudBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(74, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(36, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(0.9f)
    }
    private val dormantRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC1D1F24")
        style = Paint.Style.FILL
    }
    private val dormantStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(132, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(0.9f)
    }
    private val drumBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = signalOrangeColor
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeWidth = dp(2f)
    }
    private val ledGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 255, 85, 0)
        style = Paint.Style.FILL
    }
    private val pillActiveBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(56, 255, 85, 0)
        style = Paint.Style.FILL
    }
    private val pillActiveBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 255, 95, 20)
        style = Paint.Style.STROKE
        strokeWidth = dp(1.1f)
    }
    private val pillInactiveBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(24, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val pillGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = sp(13.2f)
        textAlign = Paint.Align.CENTER
    }
    private val subPillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = sp(10.5f)
        textAlign = Paint.Align.CENTER
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = sp(21.5f)
    }
    private val slotActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = sp(12f)
    }
    private val slotMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(122, 235, 238, 245)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textSize = sp(9.4f)
    }
    private val microTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(188, 225, 228, 235)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = sp(8.8f)
        letterSpacing = 0.06f
    }
    private val rulerTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val radarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    init {
        ZarTactileAudioEngine.warmUp(context)
        isClickable = true
        mainHandler.postDelayed(dimDormantRunnable, 3000L)
    }

    private fun createPointerPhysics(): PointerTrackpadPhysics {
        val dm = resources.displayMetrics
        return PointerTrackpadPhysics(
            screenWidthPx = dm.widthPixels.toFloat().coerceAtLeast(360f),
            screenHeightPx = dm.heightPixels.toFloat().coerceAtLeast(640f),
            density = density,
            sensitivity = sensitivity
        )
    }

    private fun rebuildPointerPhysics(preserveCursor: Boolean) {
        val prevX = pointerPhysics.cursorX
        val prevY = pointerPhysics.cursorY
        pointerPhysics = createPointerPhysics()
        if (preserveCursor) {
            pointerPhysics.setPosition(prevX, prevY)
        }
    }

    private fun startAutoCruise() {
        if (!ZarAccessibilityBridge.isConnected) {
            transientToast = "ERİŞİLEBİLİRLİK AÇ"
            callback.onRequestAccessibilityPermission()
            return
        }
        autoCruiseActive = true
        autoCruiseLevel = 1
        mainHandler.removeCallbacks(autoCruiseRunnable)
        mainHandler.postDelayed(autoCruiseRunnable, 220L)
        transientToast = "▶ OTO KAYDIR (1×)"
    }

    private fun stopAutoCruise() {
        if (!autoCruiseActive) return
        autoCruiseActive = false
        mainHandler.removeCallbacks(autoCruiseRunnable)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exclusionRect.set(0, 0, width, height)
            systemGestureExclusionRects = listOf(exclusionRect)
        }
        computeInstrumentLayout(width.toFloat(), height.toFloat())
    }

    private fun computeInstrumentLayout(w: Float, h: Float) {
        val drumW = dp(36f)
        val drumH = dp(154f).coerceAtMost((h - dp(10f)).coerceAtLeast(dp(64f)))
        val drumTop = (h - drumH) / 2f
        val marginEdge = dp(4f)
        val drumLeft = if (leftEdge) marginEdge else (w - drumW - marginEdge)
        val drumRight = drumLeft + drumW
        drumRect.set(drumLeft, drumTop, drumRight, drumTop + drumH)

        val hudW = dp(210f)
        val hudH = dp(148f)
        val hudGap = dp(10f)
        val hudLeft = if (leftEdge) drumRight + hudGap else (drumLeft - hudGap - hudW).coerceAtLeast(dp(4f))
        val hudTop = (h - hudH) / 2f
        val hudRight = hudLeft + hudW
        hudRect.set(hudLeft, hudTop, hudRight, hudTop + hudH)

        // Top Utility Header: [LED + Context (draggable height)] [← Back] [⇄ Flip]
        val btnW = dp(25f)
        val btnH = dp(22f)
        val headerY = hudTop + dp(6f)
        headerFlipRect.set(hudRight - dp(8f) - btnW, headerY, hudRight - dp(8f), headerY + btnH)
        headerBackRect.set(headerFlipRect.left - dp(5f) - btnW, headerY, headerFlipRect.left - dp(5f), headerY + btnH)
        headerDragRect.set(hudLeft, hudTop, headerBackRect.left - dp(2f), hudTop + dp(32f))

        // Contextual 3-pill Micro-Action Bar inside middle bay (y = hudTop + 82dp .. 108dp)
        val padX = dp(10f)
        val subTop = hudTop + dp(82f)
        val subBottom = hudTop + dp(107f)
        val subGap = dp(5f)
        val subPillW = ((hudW - padX * 2f - subGap * 2f) / 3f).coerceAtLeast(dp(26f))
        for (i in 0 until 3) {
            val l = hudLeft + padX + i * (subPillW + subGap)
            subActionRects[i].set(l, subTop, l + subPillW, subBottom)
        }

        // System filmstrip tappable center row
        systemCenterHitRect.set(hudLeft + padX, hudTop + dp(52f), hudRight - padX, hudTop + dp(82f))

        // Bottom Direct-Tap 5-Gear Micro-Bar (y = hudTop + 114dp .. 142dp)
        val gearTop = hudTop + dp(114f)
        val gearBottom = hudTop + dp(141f)
        val gearGap = dp(4f)
        val count = EdgeWheelGear.entries.size
        val gearPillW = ((hudW - padX * 2f - gearGap * (count - 1)) / count).coerceAtLeast(dp(20f))
        for (i in 0 until count) {
            val l = hudLeft + padX + i * (gearPillW + gearGap)
            gearHitRects[i].set(l, gearTop, l + gearPillW, gearBottom)
        }
    }

    fun showBriefPreview(message: String) {
        mainHandler.removeCallbacks(collapseRunnable)
        mainHandler.removeCallbacks(dimDormantRunnable)
        isDormantDimmed = false
        activeContext = callback.onResolveContext()
        systemActions = activeContext?.systemActions.orEmpty()
        isHudLingering = true
        transientToast = message
        callback.onEngagementChanged(true)
        invalidate()
        scheduleCollapse(1200L)
    }

    fun cleanup() {
        stopAutoCruise()
        mainHandler.removeCallbacksAndMessages(null)
        callback.onUpdatePointer(false, pointerPhysics.cursorX, pointerPhysics.cursorY)
    }

    private fun selectGear(gear: EdgeWheelGear, isManual: Boolean) {
        val prevGear = activeGear
        activeGear = gear
        if (isManual) {
            manualGearOverride = gear
            manualGearOverridePackage = activeContext?.foregroundPackage
            manualGearOverrideTimeMs = System.currentTimeMillis()
        }
        physics.reset()
        pointerDragArmed = false
        selectedSubSlotIndex = 1
        currentValuePercent = callback.onReadGearValuePercent(gear)

        if (gear != EdgeWheelGear.SCROLL) {
            stopAutoCruise()
        }

        if (gear == EdgeWheelGear.POINTER) {
            val ready = ZarAccessibilityBridge.isConnected
            if (ready) {
                rebuildPointerPhysics(preserveCursor = prevGear == EdgeWheelGear.POINTER)
                callback.onUpdatePointer(true, pointerPhysics.cursorX, pointerPhysics.cursorY)
                transientToast = null
            } else {
                callback.onUpdatePointer(false, pointerPhysics.cursorX, pointerPhysics.cursorY)
                transientToast = "ERİŞİLEBİLİRLİK AÇ"
                callback.onRequestAccessibilityPermission()
            }
        } else {
            if (prevGear == EdgeWheelGear.POINTER) {
                callback.onUpdatePointer(false, pointerPhysics.cursorX, pointerPhysics.cursorY)
            }
            if (gear == EdgeWheelGear.SCROLL && !ZarAccessibilityBridge.isConnected) {
                transientToast = "ERİŞİLEBİLİRLİK AÇ"
                callback.onRequestAccessibilityPermission()
            } else {
                transientToast = null
            }
        }
    }

    private fun hit(rect: RectF, x: Float, y: Float, padDp: Float = 3f): Boolean {
        val p = dp(padDp)
        return x >= rect.left - p && x <= rect.right + p && y >= rect.top - p && y <= rect.bottom + p
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                mainHandler.removeCallbacks(collapseRunnable)
                mainHandler.removeCallbacks(longPressRunnable)
                mainHandler.removeCallbacks(dimDormantRunnable)
                isDormantDimmed = false

                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                lastEventTimeMs = event.eventTime

                // If HUD is open & lingering, handle direct taps on Header Buttons, Header Drag, Sub-Actions, and 5-Gear Bar!
                if (isHudLingering && width >= expandedWidthPx - 4) {
                    computeInstrumentLayout(width.toFloat(), height.toFloat())
                    val tx = event.x
                    val ty = event.y

                    // 1. Direct-Tap 5-Gear Micro-Bar
                    val gearIdx = gearHitRects.indexOfFirst { hit(it, tx, ty, padDp = 2.5f) }
                    if (gearIdx >= 0) {
                        activeTouchMode = ActiveTouchMode.HUD_BUTTON
                        val chosen = EdgeWheelGear.entries[gearIdx]
                        fireHaptic(HapticStyle.CLICK)
                        ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                        selectGear(chosen, isManual = true)
                        invalidate()
                        scheduleCollapse(if (chosen == EdgeWheelGear.POINTER) 6000L else 2800L)
                        return true
                    }

                    // 2. Top Header: Instant Back (`←`)
                    if (hit(headerBackRect, tx, ty, padDp = 3f)) {
                        activeTouchMode = ActiveTouchMode.HUD_BUTTON
                        fireHaptic(HapticStyle.CLICK)
                        ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                        val usedBack = callback.onQuickBack()
                        transientToast = if (usedBack) "← GERİ" else "⏯ OYNAT / DUR"
                        invalidate()
                        scheduleCollapse(if (activeGear == EdgeWheelGear.POINTER) 5500L else 1800L)
                        return true
                    }

                    // 3. Top Header: Instant Flip Left/Right Edge (`⇄`)
                    if (hit(headerFlipRect, tx, ty, padDp = 3f)) {
                        activeTouchMode = ActiveTouchMode.HUD_BUTTON
                        fireHaptic(HapticStyle.HEAVY)
                        ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                        val nowLeft = callback.onToggleHandedness()
                        leftEdge = nowLeft
                        transientToast = if (nowLeft) "⇄ SOL KENAR" else "⇄ SAĞ KENAR"
                        invalidate()
                        scheduleCollapse(2000L)
                        return true
                    }

                    // 4. Top Header Drag Zone: Slide Wheel Height Live!
                    if (hit(headerDragRect, tx, ty, padDp = 2f)) {
                        activeTouchMode = ActiveTouchMode.HEADER_DRAG
                        isEngaged = true
                        lastAnchorTickBucket = -1
                        fireHaptic(HapticStyle.CLICK)
                        ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                        val frac = (event.rawY / resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(1f))
                            .coerceIn(0.20f, 0.86f)
                        liveAnchorPercent = (frac * 100f).roundToInt()
                        transientToast = "✥ YÜKSEKLİK %$liveAnchorPercent"
                        invalidate()
                        return true
                    }

                    // 5. Contextual Micro-Action Pills inside middle bay
                    if (activeGear == EdgeWheelGear.SYSTEM) {
                        if (hit(systemCenterHitRect, tx, ty, padDp = 2f) && systemActions.isNotEmpty()) {
                            activeTouchMode = ActiveTouchMode.HUD_BUTTON
                            val act = systemActions[selectedSystemIndex]
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            transientToast = callback.onExecuteSystemAction(act)
                            invalidate()
                            scheduleCollapse(1800L)
                            return true
                        }
                    } else {
                        val subIdx = subActionRects.indexOfFirst { hit(it, tx, ty, padDp = 2f) }
                        if (subIdx >= 0) {
                            activeTouchMode = ActiveTouchMode.HUD_BUTTON
                            handleSubActionTap(subIdx)
                            invalidate()
                            scheduleCollapse(if (activeGear == EdgeWheelGear.POINTER) 6000L else 2600L)
                            return true
                        }
                    }
                }

                // Otherwise: engaged directly on the Machined Cross-Meshed Drum!
                activeTouchMode = ActiveTouchMode.DRUM
                val wasLingering = isHudLingering
                isEngaged = true
                isHudLingering = false
                longPressFired = false
                hasMovedBeyondTap = false
                transientToast = null
                physics.reset()

                val resolved = callback.onResolveContext()
                activeContext = resolved
                systemActions = resolved.systemActions
                if (selectedSystemIndex !in systemActions.indices) {
                    selectedSystemIndex = 0
                }

                val nowWall = System.currentTimeMillis()
                val overrideValid = manualGearOverride != null &&
                    manualGearOverridePackage == resolved.foregroundPackage &&
                    (wasLingering || (nowWall - manualGearOverrideTimeMs) < 9_000L)

                val targetGear = when {
                    wasLingering -> activeGear
                    overrideValid -> manualGearOverride!!
                    else -> resolved.defaultGear
                }
                if (targetGear != activeGear || targetGear == EdgeWheelGear.POINTER) {
                    selectGear(targetGear, isManual = false)
                } else {
                    currentValuePercent = callback.onReadGearValuePercent(activeGear)
                }

                callback.onEngagementChanged(true)
                fireHaptic(HapticStyle.MICRO_TICK)
                ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
                mainHandler.postDelayed(longPressRunnable, 460L)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val rawX = event.rawX
                val rawY = event.rawY
                val dxPx = rawX - lastRawX
                val dyPx = rawY - lastRawY
                val dtMs = (event.eventTime - lastEventTimeMs).coerceAtLeast(4L)
                lastRawX = rawX
                lastRawY = rawY
                lastEventTimeMs = event.eventTime

                if (activeTouchMode == ActiveTouchMode.HEADER_DRAG) {
                    val screenH = resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(640f)
                    val frac = (rawY / screenH).coerceIn(0.20f, 0.86f)
                    liveAnchorPercent = (frac * 100f).roundToInt()
                    val bucket = liveAnchorPercent / 4
                    if (bucket != lastAnchorTickBucket) {
                        lastAnchorTickBucket = bucket
                        fireHaptic(HapticStyle.MICRO_TICK)
                        ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
                    }
                    transientToast = "✥ YÜKSEKLİK %$liveAnchorPercent"
                    callback.onDragVerticalAnchor(frac, commit = false)
                    invalidate()
                    return true
                }

                if (activeTouchMode != ActiveTouchMode.DRUM || !isEngaged || longPressFired) return true

                val activeTapSlop = if (activeGear == EdgeWheelGear.POINTER) pointerTapSlopPx else touchSlopPx
                if (!hasMovedBeyondTap) {
                    val distFromDown = abs(rawX - downRawX) + abs(rawY - downRawY)
                    if (distFromDown > activeTapSlop) {
                        hasMovedBeyondTap = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                }

                // ---- POINTER GEAR: Pure 2D Ballistic Optical Trackpad ----
                if (activeGear == EdgeWheelGear.POINTER) {
                    if (hasMovedBeyondTap) {
                        visualDrumOffsetXDp += dxPx / density
                        visualDrumOffsetYDp += dyPx / density
                        val moved = pointerPhysics.moveBy(dxPx, dyPx, dtMs)
                        callback.onUpdatePointer(
                            visible = true,
                            xPx = moved.xPx,
                            yPx = moved.yPx,
                            dragArmed = pointerDragArmed,
                            dragAnchorX = pointerDragAnchorX,
                            dragAnchorY = pointerDragAnchorY
                        )

                        if (moved.encoderTick) {
                            fireHaptic(HapticStyle.MICRO_TICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
                        }
                        if (!pointerDragArmed && moved.edgeScrollY != 0 && (event.eventTime - lastEdgeScrollTimeMs) > 160L) {
                            lastEdgeScrollTimeMs = event.eventTime
                            callback.onScrollScreen(0f, moved.edgeScrollY * dp(118f))
                        }
                        invalidate()
                    }
                    return true
                }

                // ---- AXIS-LATCHED GEARS ----
                val inwardDxDp = (if (leftEdge) dxPx else -dxPx) / density
                val dyDp = dyPx / density
                val step = physics.onMove(inwardDxDp = inwardDxDp, dyDp = dyDp, dtMs = dtMs)
                visualDrumOffsetXDp = step.visualOffsetXDp
                visualDrumOffsetYDp = step.visualOffsetYDp

                if (step.justLockedAxis && step.lockedAxis == EdgeWheelAxis.HORIZONTAL) {
                    fireHaptic(HapticStyle.CLICK)
                    ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                }

                when (activeGear) {
                    EdgeWheelGear.SCROLL -> {
                        if (step.verticalDetents != 0) {
                            if (autoCruiseActive) {
                                // Rolling while in Auto-Cruise fine-tunes cruise speed (1x / 2x / 3x)!
                                val delta = if (step.verticalDetents < 0) 1 else -1
                                autoCruiseLevel = (autoCruiseLevel + delta).coerceIn(1, 3)
                                transientToast = "▶ OTO HIZ ${autoCruiseLevel}×"
                                fireHaptic(HapticStyle.CLICK)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                            } else {
                                val adaptiveDp = EdgeWheelPhysics.adaptiveScrollStepDp(step.speedDpPerSec)
                                val dyScrollPx = -step.verticalDetents * dp(adaptiveDp)
                                val ok = callback.onScrollScreen(0f, dyScrollPx)
                                lastScrollDirectionTag = if (step.verticalDetents < 0) "↓ AŞAĞI KAYDIR" else "↑ YUKARI KAYDIR"
                                if (ok) {
                                    fireHaptic(HapticStyle.MICRO_TICK)
                                    ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
                                } else {
                                    transientToast = "ERİŞİLEBİLİRLİK AÇ"
                                }
                            }
                        }
                        if (step.horizontalDetents != 0) {
                            val dxScrollPx = step.horizontalDetents * dp(140f)
                            val ok = callback.onScrollScreen(dxScrollPx, 0f)
                            lastScrollDirectionTag = if (step.horizontalDetents > 0) "→ SAĞA KAYDIR" else "← SOLA KAYDIR"
                            if (ok) {
                                fireHaptic(HapticStyle.MICRO_TICK)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
                            } else {
                                transientToast = "ERİŞİLEBİLİRLİK AÇ"
                            }
                        }
                    }

                    EdgeWheelGear.VOLUME -> {
                        if (step.verticalDetents != 0) {
                            val (pct, hitBoundary) = callback.onStepVolume(step.verticalDetents)
                            currentValuePercent = pct
                            playStepFeedback(hitBoundary)
                        }
                        if (step.horizontalDetents != 0) {
                            stepHorizontalSubSlot(step.horizontalDetents, mediaSubSlots.lastIndex)
                        }
                    }

                    EdgeWheelGear.BRIGHTNESS -> {
                        if (step.verticalDetents != 0) {
                            val (pct, hitBoundary) = callback.onStepBrightness(step.verticalDetents)
                            currentValuePercent = pct
                            playStepFeedback(hitBoundary)
                        }
                        if (step.horizontalDetents != 0) {
                            stepHorizontalSubSlot(step.horizontalDetents, brightnessPresets.lastIndex)
                        }
                    }

                    EdgeWheelGear.SYSTEM -> {
                        if (step.verticalDetents != 0 && systemActions.isNotEmpty()) {
                            val prev = selectedSystemIndex
                            val next = (selectedSystemIndex - step.verticalDetents)
                                .coerceIn(0, systemActions.lastIndex)
                            if (next != prev) {
                                selectedSystemIndex = next
                                fireHaptic(HapticStyle.CLICK)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                            } else {
                                fireHaptic(HapticStyle.HEAVY)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.TAPE_KEY, soundEnabled)
                            }
                        }
                    }

                    EdgeWheelGear.POINTER -> Unit
                }

                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                mainHandler.removeCallbacks(longPressRunnable)

                if (activeTouchMode == ActiveTouchMode.HEADER_DRAG) {
                    activeTouchMode = ActiveTouchMode.NONE
                    isEngaged = false
                    isHudLingering = true
                    val screenH = resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(640f)
                    val frac = (event.rawY / screenH).coerceIn(0.20f, 0.86f)
                    callback.onDragVerticalAnchor(frac, commit = true)
                    fireHaptic(HapticStyle.CLICK)
                    ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                    transientToast = "✥ KAYDEDİLDİ %${(frac * 100f).roundToInt()}"
                    invalidate()
                    scheduleCollapse(1700L)
                    return true
                }

                if (activeTouchMode == ActiveTouchMode.HUD_BUTTON) {
                    activeTouchMode = ActiveTouchMode.NONE
                    return true
                }

                activeTouchMode = ActiveTouchMode.NONE
                if (!isEngaged) return true

                if (!longPressFired && event.actionMasked == MotionEvent.ACTION_UP) {
                    when {
                        // POINTER Drag Clutch release after aiming target -> dispatch smooth real drag!
                        activeGear == EdgeWheelGear.POINTER && pointerDragArmed && hasMovedBeyondTap -> {
                            val sx = pointerDragAnchorX
                            val sy = pointerDragAnchorY
                            val ex = pointerPhysics.cursorX
                            val ey = pointerPhysics.cursorY
                            pointerDragArmed = false
                            callback.onUpdatePointer(true, ex, ey, dragArmed = false)
                            fireHaptic(HapticStyle.HEAVY)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            val ok = callback.onPointerDrag(sx, sy, ex, ey)
                            transientToast = if (ok) "✋ SÜRÜKLENDİ" else "ERİŞİLEBİLİRLİK AÇ"
                        }

                        // POINTER normal tap -> instant 0ms pixel click!
                        activeGear == EdgeWheelGear.POINTER && !hasMovedBeyondTap -> {
                            pointerDragArmed = false
                            callback.onUpdatePointer(true, pointerPhysics.cursorX, pointerPhysics.cursorY, dragArmed = false)
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                            val ok = callback.onPointerClick(
                                pointerPhysics.cursorX,
                                pointerPhysics.cursorY,
                                longPress = false
                            )
                            transientToast = if (ok) "⌖ TIKLANDI" else "ERİŞİLEBİLİRLİK AÇ"
                            if (!ok) callback.onRequestAccessibilityPermission()
                        }

                        // VOLUME horizontal release -> execute Media Transport
                        activeGear == EdgeWheelGear.VOLUME && physics.lockedAxis == EdgeWheelAxis.HORIZONTAL -> {
                            val dir = selectedSubSlotIndex - 1
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            callback.onDispatchMediaKey(dir)
                            transientToast = mediaSubSlots[selectedSubSlotIndex]
                        }

                        // BRIGHTNESS horizontal release -> apply Optical Preset
                        activeGear == EdgeWheelGear.BRIGHTNESS && physics.lockedAxis == EdgeWheelAxis.HORIZONTAL -> {
                            val (presetPct, label) = brightnessPresets[selectedSubSlotIndex]
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            currentValuePercent = callback.onApplyBrightnessPreset(presetPct)
                            transientToast = "☀ $label"
                        }

                        // SYSTEM vertical release -> execute highlighted OS/App action
                        activeGear == EdgeWheelGear.SYSTEM && hasMovedBeyondTap && systemActions.isNotEmpty() -> {
                            val action = systemActions[selectedSystemIndex]
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            transientToast = callback.onExecuteSystemAction(action)
                        }

                        // Stationary tap while Auto-Cruise is running -> instant gentle stop!
                        activeGear == EdgeWheelGear.SCROLL && autoCruiseActive && !hasMovedBeyondTap -> {
                            stopAutoCruise()
                            fireHaptic(HapticStyle.CLICK)
                            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                            transientToast = "⏸ OTO DURDURULDU"
                        }

                        // Non-pointer stationary tap: double-tap = Back, single-tap = cycle next gear
                        activeGear != EdgeWheelGear.POINTER && !hasMovedBeyondTap -> {
                            val now = event.eventTime
                            if (now - lastTapUpTimeMs < 310L) {
                                lastTapUpTimeMs = 0L
                                fireHaptic(HapticStyle.CLICK)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_OFF, soundEnabled)
                                val usedBack = callback.onQuickBack()
                                transientToast = if (usedBack) "← GERİ" else "⏯ OYNAT / DUR"
                            } else {
                                lastTapUpTimeMs = now
                                val gears = EdgeWheelGear.entries
                                val nextGear = gears[(gears.indexOf(activeGear) + 1) % gears.size]
                                fireHaptic(HapticStyle.CLICK)
                                ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
                                selectGear(nextGear, isManual = true)
                            }
                        }
                    }
                }

                isEngaged = false
                isHudLingering = true
                invalidate()
                val lingerMs = when {
                    activeGear == EdgeWheelGear.POINTER -> 6000L
                    autoCruiseActive -> 1600L
                    transientToast != null -> 2100L
                    else -> 2200L
                }
                scheduleCollapse(lingerMs)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleSubActionTap(index: Int) {
        fireHaptic(HapticStyle.CLICK)
        ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)

        when (activeGear) {
            EdgeWheelGear.SCROLL -> when (index) {
                0 -> {
                    stopAutoCruise()
                    val ok = callback.onFastFling(scrollDown = false)
                    transientToast = if (ok) "⤒ YUKARI FIRLAT" else "ERİŞİLEBİLİRLİK AÇ"
                    if (!ok) callback.onRequestAccessibilityPermission()
                }
                1 -> {
                    if (autoCruiseActive) {
                        stopAutoCruise()
                        transientToast = "⏸ OTO DURDU"
                    } else {
                        startAutoCruise()
                    }
                }
                2 -> {
                    stopAutoCruise()
                    val ok = callback.onFastFling(scrollDown = true)
                    transientToast = if (ok) "⤓ AŞAĞI FIRLAT" else "ERİŞİLEBİLİRLİK AÇ"
                    if (!ok) callback.onRequestAccessibilityPermission()
                }
            }

            EdgeWheelGear.POINTER -> when (index) {
                0 -> {
                    val ok = callback.onPointerPinchZoom(pointerPhysics.cursorX, pointerPhysics.cursorY, zoomIn = false)
                    transientToast = if (ok) "− UZAKLAŞTIR" else "ERİŞİLEBİLİRLİK AÇ"
                    if (!ok) callback.onRequestAccessibilityPermission()
                }
                1 -> {
                    val ok = callback.onPointerPinchZoom(pointerPhysics.cursorX, pointerPhysics.cursorY, zoomIn = true)
                    transientToast = if (ok) "+ YAKINLAŞTIR" else "ERİŞİLEBİLİRLİK AÇ"
                    if (!ok) callback.onRequestAccessibilityPermission()
                }
                2 -> {
                    pointerDragArmed = !pointerDragArmed
                    if (pointerDragArmed) {
                        pointerDragAnchorX = pointerPhysics.cursorX
                        pointerDragAnchorY = pointerPhysics.cursorY
                        transientToast = "✋ TEKERİ SÜRÜKLE"
                    } else {
                        transientToast = "✋ SÜRÜKLE İPTAL"
                    }
                    callback.onUpdatePointer(
                        visible = true,
                        xPx = pointerPhysics.cursorX,
                        yPx = pointerPhysics.cursorY,
                        dragArmed = pointerDragArmed,
                        dragAnchorX = pointerDragAnchorX,
                        dragAnchorY = pointerDragAnchorY
                    )
                }
            }

            EdgeWheelGear.VOLUME -> when (index) {
                0 -> {
                    val (muted, pct) = callback.onToggleMute()
                    currentValuePercent = pct
                    transientToast = if (muted) "🔇 SESSİZ" else "🔊 SES %$pct"
                }
                1 -> {
                    callback.onDispatchMediaKey(0)
                    transientToast = "⏯ OYNAT / DUR"
                }
                2 -> {
                    val label = callback.onCycleRingerMode()
                    transientToast = label
                }
            }

            EdgeWheelGear.BRIGHTNESS -> when (index) {
                0 -> {
                    val isAuto = callback.onToggleAutoBrightness()
                    transientToast = if (isAuto) "☀ OTOMATİK AÇIK" else "☀ MANUEL IŞIK"
                }
                1 -> {
                    val on = callback.onToggleTorch()
                    transientToast = if (on) "⚡ FENER AÇIK" else "⚡ FENER KAPALI"
                }
                2 -> {
                    currentValuePercent = callback.onApplyBrightnessPreset(15)
                    transientToast = "☾ GECE %15"
                }
            }

            EdgeWheelGear.SYSTEM -> Unit
        }
    }

    private fun playStepFeedback(hitBoundary: Boolean) {
        if (hitBoundary) {
            fireHaptic(HapticStyle.HEAVY)
            ZarTactileAudioEngine.play(context, TactileSoundKind.TAPE_KEY, soundEnabled)
        } else {
            fireHaptic(HapticStyle.MICRO_TICK)
            ZarTactileAudioEngine.play(context, TactileSoundKind.TICK, soundEnabled)
        }
    }

    private fun stepHorizontalSubSlot(delta: Int, maxIndex: Int) {
        val prev = selectedSubSlotIndex
        val next = (selectedSubSlotIndex + delta).coerceIn(0, maxIndex)
        if (next != prev) {
            selectedSubSlotIndex = next
            fireHaptic(HapticStyle.CLICK)
            ZarTactileAudioEngine.play(context, TactileSoundKind.SWITCH_ON, soundEnabled)
        } else {
            fireHaptic(HapticStyle.HEAVY)
            ZarTactileAudioEngine.play(context, TactileSoundKind.TAPE_KEY, soundEnabled)
        }
    }

    private fun scheduleCollapse(delayMs: Long) {
        mainHandler.removeCallbacks(collapseRunnable)
        mainHandler.postDelayed(collapseRunnable, delayMs)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (!isEngaged && !isHudLingering) {
            drawDormantEdgeStrip(canvas, w, h)
            return
        }

        computeInstrumentLayout(w, h)
        drawEngagedDrum(canvas)
        drawObsidianHud(canvas)
    }

    private fun drawDormantEdgeStrip(canvas: Canvas, w: Float, h: Float) {
        val alphaFactor = if (isDormantDimmed && !autoCruiseActive) 0.58f else 1.0f
        val barW = dp(4.5f)
        val barH = dp(62f).coerceAtMost(h - dp(12f))
        val top = (h - barH) / 2f
        val left = if (leftEdge) dp(1.5f) else (w - barW - dp(1.5f))
        val radius = barW / 2f

        dormantRimPaint.alpha = (205 * alphaFactor).roundToInt()
        dormantStrokePaint.alpha = (132 * alphaFactor).roundToInt()
        rectScratch.set(left, top, left + barW, top + barH)
        canvas.drawRoundRect(rectScratch, radius, radius, dormantRimPaint)
        canvas.drawRoundRect(rectScratch, radius, radius, dormantStrokePaint)

        groovePaint.strokeWidth = dp(0.9f)
        groovePaint.color = Color.argb((122 * alphaFactor).roundToInt(), 255, 255, 255)
        val notchCount = 7
        val spacing = (barH - dp(16f)) / (notchCount - 1)
        for (i in 0 until notchCount) {
            val y = top + dp(8f) + i * spacing
            if (i == notchCount / 2) continue
            canvas.drawLine(left + dp(1.1f), y, left + barW - dp(1.1f), y, groovePaint)
        }

        val cx = left + barW / 2f
        val cy = top + barH / 2f
        if (autoCruiseActive) {
            canvas.drawCircle(cx, cy, dp(5.5f), ledGlowPaint)
        }
        needlePaint.alpha = (255 * alphaFactor).roundToInt()
        canvas.drawCircle(cx, cy, dp(2.1f), needlePaint)
        needlePaint.alpha = 255
    }

    private fun drawEngagedDrum(canvas: Canvas) {
        val drumLeft = drumRect.left
        val drumTop = drumRect.top
        val drumRight = drumRect.right
        val drumBottom = drumRect.bottom
        val drumH = drumBottom - drumTop
        val centerY = drumTop + drumH / 2f
        val isPointerMode = activeGear == EdgeWheelGear.POINTER
        val lockedAxis = physics.lockedAxis

        drumBodyPaint.shader = LinearGradient(
            drumLeft, drumTop, drumLeft, drumBottom,
            if (isPointerMode) {
                intArrayOf(
                    Color.parseColor("#1B1714"),
                    Color.parseColor("#352822"),
                    Color.parseColor("#443026"),
                    Color.parseColor("#2E231D"),
                    Color.parseColor("#161311")
                )
            } else {
                intArrayOf(
                    Color.parseColor("#18191D"),
                    Color.parseColor("#2E3138"),
                    Color.parseColor("#3B3F49"),
                    Color.parseColor("#2A2D34"),
                    Color.parseColor("#141518")
                )
            },
            floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(drumRect, dp(11f), dp(11f), drumBodyPaint)
        canvas.drawRoundRect(
            drumRect,
            dp(11f),
            dp(11f),
            if (isPointerMode || pointerDragArmed) pillActiveBorder else hudBorderPaint
        )

        val grooveSpacing = dp(7.5f)
        val scrollYMod = ((visualDrumOffsetYDp * density) % grooveSpacing + grooveSpacing) % grooveSpacing
        val grooveLeft = drumLeft + dp(5f)
        val grooveRight = drumRight - dp(5f)
        var y = drumTop + dp(7f) + scrollYMod
        while (y < drumBottom - dp(7f)) {
            val norm = ((y - centerY) / (drumH * 0.5f)).coerceIn(-1f, 1f)
            val cylShade = cos(norm * (PI.toFloat() * 0.48f)).coerceIn(0.14f, 1f)
            val alpha = (cylShade * if (lockedAxis == EdgeWheelAxis.VERTICAL || isPointerMode) 208f else 128f).roundToInt()
            groovePaint.strokeWidth = dp(1.2f)
            groovePaint.color = if (isPointerMode) {
                Color.argb(alpha, 255, 196, 155)
            } else {
                Color.argb(alpha, 232, 236, 242)
            }
            canvas.drawLine(grooveLeft, y, grooveRight, y, groovePaint)

            groovePaint.strokeWidth = dp(0.8f)
            groovePaint.color = Color.argb((cylShade * 145f).roundToInt(), 0, 0, 0)
            canvas.drawLine(grooveLeft, y + dp(1.2f), grooveRight, y + dp(1.2f), groovePaint)
            y += grooveSpacing
        }

        val xToothSpacing = dp(6f)
        val scrollXMod = ((visualDrumOffsetXDp * density) % xToothSpacing + xToothSpacing) % xToothSpacing
        val warmX = lockedAxis == EdgeWheelAxis.HORIZONTAL || isPointerMode
        groovePaint.strokeWidth = dp(1f)
        groovePaint.color = if (warmX) {
            Color.argb(175, 255, 115, 45)
        } else {
            Color.argb(46, 255, 255, 255)
        }
        var x = drumLeft + dp(4.5f) + scrollXMod
        while (x < drumRight - dp(4.5f)) {
            canvas.drawLine(x, drumTop + dp(14f), x, drumBottom - dp(14f), groovePaint)
            x += xToothSpacing
        }

        canvas.drawLine(drumLeft + dp(2f), centerY, drumRight - dp(2f), centerY, needlePaint)
    }

    private fun drawObsidianHud(canvas: Canvas) {
        val hudLeft = hudRect.left
        val hudTop = hudRect.top
        val hudRight = hudRect.right

        canvas.drawRoundRect(hudRect, dp(16f), dp(16f), hudBgPaint)
        canvas.drawRoundRect(hudRect, dp(16f), dp(16f), hudBorderPaint)

        val padX = dp(11f)
        val innerLeft = hudLeft + padX
        val innerRight = hudRight - padX

        // ---- 1. Top Draggable Utility Header ----
        val ledCx = innerLeft + dp(3.5f)
        val ledCy = hudTop + dp(17f)
        canvas.drawCircle(ledCx, ledCy, dp(5.5f), ledGlowPaint)
        canvas.drawCircle(ledCx, ledCy, dp(2.7f), needlePaint)

        val ctx = activeContext
        val headerLabel = if (activeTouchMode == ActiveTouchMode.HEADER_DRAG) {
            "✥ SÜRÜKLE %$liveAnchorPercent"
        } else if (ctx != null) {
            "${ctx.foregroundLabel.take(9)} · ${activeGear.label}"
        } else {
            "ZAR · ${activeGear.label}"
        }
        canvas.drawText(headerLabel, innerLeft + dp(10.5f), hudTop + dp(20.5f), microTagPaint)

        // Header Micro-Buttons: `←` (Back) & `⇄` (Flip Edge)
        drawMicroButton(canvas, headerBackRect, "←", active = false)
        drawMicroButton(canvas, headerFlipRect, "⇄", active = false)

        canvas.drawLine(innerLeft, hudTop + dp(32f), innerRight, hudTop + dp(32f), dividerPaint)

        // ---- 2. Center Contextual Instrument Bay ----
        val toast = transientToast
        if (toast != null) {
            slotActivePaint.color = signalOrangeColor
            canvas.drawText(toast.take(22), innerLeft, hudTop + dp(56f), slotActivePaint)
            slotActivePaint.color = Color.WHITE
            canvas.drawText("BAŞLIĞI SÜRÜKLE: YÜKSEKLİK", innerLeft, hudTop + dp(72f), slotMutedPaint)
            if (activeGear != EdgeWheelGear.SYSTEM) {
                drawContextualSubBar(canvas)
            }
        } else {
            when (activeGear) {
                EdgeWheelGear.SCROLL -> drawScrollBay(canvas, innerLeft, innerRight, hudTop)
                EdgeWheelGear.POINTER -> drawPointerBay(canvas, innerLeft, innerRight, hudTop)
                EdgeWheelGear.VOLUME -> drawVolumeBay(canvas, innerLeft, innerRight, hudTop)
                EdgeWheelGear.BRIGHTNESS -> drawBrightnessBay(canvas, innerLeft, innerRight, hudTop)
                EdgeWheelGear.SYSTEM -> drawSystemBay(canvas, innerLeft, innerRight, hudTop)
            }
        }

        // ---- 3. Bottom Direct-Tap 5-Gear Micro-Bar ----
        drawFiveGearBar(canvas)
    }

    private fun drawScrollBay(canvas: Canvas, left: Float, right: Float, hudTop: Float) {
        val ready = ZarAccessibilityBridge.isConnected
        slotActivePaint.color = if (ready) Color.WHITE else signalOrangeColor
        val title = when {
            !ready -> "ERİŞİLEBİLİRLİK KAPALI"
            autoCruiseActive -> "▶ OTO KAYDIR (${autoCruiseLevel}×)"
            else -> lastScrollDirectionTag
        }
        canvas.drawText(title, left, hudTop + dp(50f), slotActivePaint)

        val stripY = hudTop + dp(67f)
        val span = (right - left).coerceAtLeast(dp(40f))
        val tickStep = dp(9f)
        val offsetPx = (((-visualDrumOffsetYDp - visualDrumOffsetXDp) * density) % tickStep + tickStep) % tickStep
        var tx = left + offsetPx
        while (tx <= right) {
            val distFromCenter = abs(tx - (left + span * 0.5f)) / (span * 0.5f)
            val alpha = ((1f - distFromCenter * 0.7f) * 215f).roundToInt().coerceIn(45, 220)
            rulerTickPaint.strokeWidth = dp(1.2f)
            rulerTickPaint.color = Color.argb(alpha, 235, 238, 245)
            canvas.drawLine(tx, stripY - dp(3.5f), tx, stripY + dp(3.5f), rulerTickPaint)
            tx += tickStep
        }
        val midX = left + span * 0.5f
        canvas.drawLine(midX, stripY - dp(6.5f), midX, stripY + dp(6.5f), needlePaint)

        drawContextualSubBar(canvas)
    }

    private fun drawPointerBay(canvas: Canvas, left: Float, right: Float, hudTop: Float) {
        val dm = resources.displayMetrics
        val xInt = pointerPhysics.cursorX.roundToInt()
        val yInt = pointerPhysics.cursorY.roundToInt()

        slotActivePaint.color = if (pointerDragArmed) signalOrangeColor else Color.WHITE
        val coordLine = if (pointerDragArmed) "✋ SÜRÜKLEME AKTİF" else "X %04d · Y %04d".format(xInt, yInt)
        canvas.drawText(coordLine, left, hudTop + dp(51f), slotActivePaint)
        canvas.drawText(
            if (pointerDragArmed) "HEDEFİ SEÇ VE BIRAK" else "DOKUN: TIKLA · UZUN: MENÜ",
            left,
            hudTop + dp(68f),
            slotMutedPaint
        )

        // Mini screen radar map
        val radarW = dp(21f)
        val radarH = dp(38f)
        val radarLeft = right - radarW
        val radarTop = hudTop + dp(38f)
        radarRect.set(radarLeft, radarTop, radarLeft + radarW, radarTop + radarH)
        canvas.drawRoundRect(radarRect, dp(4f), dp(4f), radarBgPaint)

        val normX = (pointerPhysics.cursorX / dm.widthPixels.toFloat().coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
        val normY = (pointerPhysics.cursorY / dm.heightPixels.toFloat().coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
        canvas.drawCircle(radarLeft + radarW * normX, radarTop + radarH * normY, dp(2.4f), needlePaint)

        drawContextualSubBar(canvas)
    }

    private fun drawVolumeBay(canvas: Canvas, left: Float, right: Float, hudTop: Float) {
        if (physics.lockedAxis == EdgeWheelAxis.HORIZONTAL) {
            slotActivePaint.color = signalOrangeColor
            canvas.drawText(mediaSubSlots[selectedSubSlotIndex], left, hudTop + dp(52f), slotActivePaint)
            canvas.drawText("BIRAK VE ÇALIŞTIR", left, hudTop + dp(68f), slotMutedPaint)
            drawSlotPips(canvas, left, right, hudTop + dp(76f), mediaSubSlots.size, selectedSubSlotIndex)
        } else {
            canvas.drawText("$currentValuePercent%", left, hudTop + dp(54f), titlePaint)
            val tag = "MEDYA SESİ"
            canvas.drawText(tag, right - microTagPaint.measureText(tag), hudTop + dp(51f), microTagPaint)
            drawGraduatedRuler(canvas, left, right, hudTop + dp(70f), currentValuePercent / 100f)
        }
        drawContextualSubBar(canvas)
    }

    private fun drawBrightnessBay(canvas: Canvas, left: Float, right: Float, hudTop: Float) {
        if (physics.lockedAxis == EdgeWheelAxis.HORIZONTAL) {
            val (_, label) = brightnessPresets[selectedSubSlotIndex]
            slotActivePaint.color = signalOrangeColor
            canvas.drawText("☀ $label", left, hudTop + dp(52f), slotActivePaint)
            canvas.drawText("OPTİK ÖN AYAR", left, hudTop + dp(68f), slotMutedPaint)
            drawSlotPips(canvas, left, right, hudTop + dp(76f), brightnessPresets.size, selectedSubSlotIndex)
        } else {
            canvas.drawText("$currentValuePercent%", left, hudTop + dp(54f), titlePaint)
            val tag = "PARLAKLIK"
            canvas.drawText(tag, right - microTagPaint.measureText(tag), hudTop + dp(51f), microTagPaint)
            drawGraduatedRuler(canvas, left, right, hudTop + dp(70f), currentValuePercent / 100f)
        }
        drawContextualSubBar(canvas)
    }

    private fun drawSystemBay(canvas: Canvas, left: Float, right: Float, hudTop: Float) {
        if (systemActions.isEmpty()) {
            canvas.drawText("⌂ ANA EKRAN", left, hudTop + dp(68f), slotActivePaint)
            return
        }
        val active = systemActions[selectedSystemIndex]
        val prev = systemActions.getOrNull(selectedSystemIndex - 1)
        val next = systemActions.getOrNull(selectedSystemIndex + 1)

        if (prev != null) {
            canvas.drawText("${prev.badge} ${prev.title.take(16)}", left, hudTop + dp(49f), slotMutedPaint)
        }

        // Subtle highlight bar behind the active system action row
        canvas.drawRoundRect(systemCenterHitRect, dp(8f), dp(8f), pillActiveBg)
        slotActivePaint.color = signalOrangeColor
        canvas.drawText(active.badge, left + dp(6f), hudTop + dp(71f), slotActivePaint)
        slotActivePaint.color = Color.WHITE
        canvas.drawText(active.title.take(15), left + dp(23f), hudTop + dp(71f), slotActivePaint)

        if (next != null) {
            canvas.drawText("${next.badge} ${next.title.take(16)}", left, hudTop + dp(94f), slotMutedPaint)
        }
        drawSlotPips(canvas, left, right, hudTop + dp(104f), systemActions.size, selectedSystemIndex)
    }

    private fun drawContextualSubBar(canvas: Canvas) {
        when (activeGear) {
            EdgeWheelGear.SCROLL -> {
                drawSubPill(canvas, subActionRects[0], "⤒ BAŞA", active = false)
                drawSubPill(canvas, subActionRects[1], if (autoCruiseActive) "⏸ DUR" else "▶ OTO", active = autoCruiseActive)
                drawSubPill(canvas, subActionRects[2], "⤓ SONA", active = false)
            }
            EdgeWheelGear.POINTER -> {
                drawSubPill(canvas, subActionRects[0], "− UZAK", active = false)
                drawSubPill(canvas, subActionRects[1], "+ YAKIN", active = false)
                drawSubPill(canvas, subActionRects[2], "✋ SÜRÜK", active = pointerDragArmed)
            }
            EdgeWheelGear.VOLUME -> {
                drawSubPill(canvas, subActionRects[0], if (currentValuePercent == 0) "🔊 AÇ" else "🔇 SUS", active = currentValuePercent == 0)
                drawSubPill(canvas, subActionRects[1], "⏯ MEDYA", active = false)
                drawSubPill(canvas, subActionRects[2], callback.onReadRingerGlyph(), active = false)
            }
            EdgeWheelGear.BRIGHTNESS -> {
                val isAuto = callback.onReadAutoBrightness()
                val torchOn = callback.onReadTorchState()
                drawSubPill(canvas, subActionRects[0], "AUTO", active = isAuto)
                drawSubPill(canvas, subActionRects[1], "⚡ FENER", active = torchOn)
                drawSubPill(canvas, subActionRects[2], "☾ %15", active = currentValuePercent <= 16)
            }
            EdgeWheelGear.SYSTEM -> Unit
        }
    }

    private fun drawMicroButton(canvas: Canvas, rect: RectF, glyph: String, active: Boolean) {
        val radius = dp(7f)
        canvas.drawRoundRect(rect, radius, radius, if (active) pillActiveBg else pillInactiveBg)
        if (active) canvas.drawRoundRect(rect, radius, radius, pillActiveBorder)
        subPillTextPaint.color = if (active) signalOrangeColor else Color.argb(210, 232, 236, 244)
        val textY = rect.centerY() - (subPillTextPaint.descent() + subPillTextPaint.ascent()) * 0.5f
        canvas.drawText(glyph, rect.centerX(), textY, subPillTextPaint)
    }

    private fun drawSubPill(canvas: Canvas, rect: RectF, label: String, active: Boolean) {
        val radius = dp(8f)
        canvas.drawRoundRect(rect, radius, radius, if (active) pillActiveBg else pillInactiveBg)
        if (active) canvas.drawRoundRect(rect, radius, radius, pillActiveBorder)
        subPillTextPaint.color = if (active) signalOrangeColor else Color.argb(215, 232, 236, 244)
        val textY = rect.centerY() - (subPillTextPaint.descent() + subPillTextPaint.ascent()) * 0.5f
        canvas.drawText(label, rect.centerX(), textY, subPillTextPaint)
    }

    private fun drawFiveGearBar(canvas: Canvas) {
        val gears = EdgeWheelGear.entries
        for (i in gears.indices) {
            val gear = gears[i]
            val rect = gearHitRects[i]
            val selected = gear == activeGear
            val radius = dp(8f)

            canvas.drawRoundRect(rect, radius, radius, if (selected) pillActiveBg else pillInactiveBg)
            if (selected) {
                canvas.drawRoundRect(rect, radius, radius, pillActiveBorder)
            }

            pillGlyphPaint.color = if (selected) signalOrangeColor else Color.argb(175, 228, 232, 240)
            val textY = rect.centerY() - (pillGlyphPaint.descent() + pillGlyphPaint.ascent()) * 0.5f
            canvas.drawText(gear.glyph, rect.centerX(), textY, pillGlyphPaint)
        }
    }

    private fun drawSlotPips(
        canvas: Canvas,
        left: Float,
        right: Float,
        y: Float,
        count: Int,
        activeIdx: Int
    ) {
        val safeCount = count.coerceAtLeast(1)
        val gap = dp(3.5f)
        val pipW = (((right - left) - gap * (safeCount - 1)) / safeCount).coerceAtLeast(dp(5f))
        for (i in 0 until safeCount) {
            val px = left + i * (pipW + gap)
            rulerTickPaint.strokeWidth = dp(2.2f)
            rulerTickPaint.color = if (i == activeIdx) signalOrangeColor else Color.argb(65, 255, 255, 255)
            canvas.drawLine(px, y, px + pipW, y, rulerTickPaint)
        }
    }

    private fun drawGraduatedRuler(
        canvas: Canvas,
        left: Float,
        right: Float,
        centerY: Float,
        fraction: Float
    ) {
        val ticks = 21
        val span = (right - left).coerceAtLeast(dp(40f))
        val step = span / (ticks - 1)
        val clamped = fraction.coerceIn(0f, 1f)
        val needleX = left + span * clamped

        for (i in 0 until ticks) {
            val tx = left + i * step
            val isMajor = i % 5 == 0
            val halfH = if (isMajor) dp(5.0f) else dp(2.6f)
            val filled = tx <= needleX + 1f
            rulerTickPaint.strokeWidth = if (isMajor) dp(1.4f) else dp(1.0f)
            rulerTickPaint.color = if (filled) {
                Color.argb(235, 255, 110, 40)
            } else {
                Color.argb(72, 255, 255, 255)
            }
            canvas.drawLine(tx, centerY - halfH, tx, centerY + halfH, rulerTickPaint)
        }

        canvas.drawLine(needleX, centerY - dp(7.2f), needleX, centerY + dp(7.2f), needlePaint)
        canvas.drawCircle(needleX, centerY - dp(7.8f), dp(1.9f), needlePaint)
    }

    private enum class HapticStyle { MICRO_TICK, CLICK, HEAVY }

    private fun fireHaptic(style: HapticStyle) {
        if (!hapticsEnabled) return
        val vib = vibrator
        if (vib != null && vib.hasVibrator() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val effectId = when (style) {
                HapticStyle.MICRO_TICK -> VibrationEffect.EFFECT_TICK
                HapticStyle.CLICK -> VibrationEffect.EFFECT_CLICK
                HapticStyle.HEAVY -> VibrationEffect.EFFECT_HEAVY_CLICK
            }
            runCatching { vib.vibrate(VibrationEffect.createPredefined(effectId)) }
            return
        }
        val constant = when (style) {
            HapticStyle.MICRO_TICK -> HapticFeedbackConstants.CLOCK_TICK
            HapticStyle.CLICK -> HapticFeedbackConstants.VIRTUAL_KEY
            HapticStyle.HEAVY -> HapticFeedbackConstants.LONG_PRESS
        }
        performHapticFeedback(constant)
    }
}
