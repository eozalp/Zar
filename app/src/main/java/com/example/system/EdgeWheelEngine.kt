package com.example.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import kotlin.math.abs
import kotlin.math.hypot

enum class EdgeWheelAxis { NONE, VERTICAL, HORIZONTAL }

/**
 * The 5 Master Gears of Zar's One-Thumb Analog Controller.
 * Each gear redefines the cross-meshed drum's physical feel, detent spacing, and HUD.
 */
enum class EdgeWheelGear(val label: String, val glyph: String) {
    SCROLL("KAYDIR", "↕"),
    POINTER("İMLEÇ", "⌖"),
    VOLUME("SES", "♪"),
    BRIGHTNESS("IŞIK", "☀"),
    SYSTEM("SİSTEM", "⌘")
}

enum class EdgeWheelContextKind(val tag: String) {
    MEDIA("MEDYA"),
    READING("WEB / AYAR"),
    LAUNCHER("ZAR"),
    SYSTEM("SİSTEM")
}

data class RecentWheelApp(
    val packageName: String,
    val label: String
)

sealed class EdgeWheelSystemAction(val title: String, val badge: String) {
    data object Back : EdgeWheelSystemAction("GERİ", "←")
    data object Home : EdgeWheelSystemAction("ANA EKRAN", "⌂")
    data object Recents : EdgeWheelSystemAction("SON UYG.", "▢")
    data object Notifications : EdgeWheelSystemAction("BİLDİRİM", "▾")
    data object QuickSettings : EdgeWheelSystemAction("HIZLI AYAR", "⚙")
    data object Screenshot : EdgeWheelSystemAction("EKRAN GÖR.", "⬚")
    data object LockScreen : EdgeWheelSystemAction("EKRAN KİLİT", "⏻")
    data object SplitScreen : EdgeWheelSystemAction("BÖLÜNMÜŞ", "⊞")
    data object TorchToggle : EdgeWheelSystemAction("FENER", "⚡")
    data object MediaPrev : EdgeWheelSystemAction("ÖNCEKİ PARÇA", "⏮")
    data object MediaPlayPause : EdgeWheelSystemAction("OYNAT / DUR", "⏯")
    data object MediaNext : EdgeWheelSystemAction("SONRAKİ PARÇA", "⏭")
    data class LaunchApp(val packageName: String, val appLabel: String) : EdgeWheelSystemAction(appLabel, "↗")
}

data class EdgeWheelAppContext(
    val foregroundPackage: String?,
    val foregroundLabel: String,
    val kind: EdgeWheelContextKind,
    val defaultGear: EdgeWheelGear,
    val isMusicActive: Boolean,
    val accessibilityReady: Boolean,
    val systemActions: List<EdgeWheelSystemAction>
)

data class EdgeWheelMotionStep(
    val lockedAxis: EdgeWheelAxis,
    val verticalDetents: Int,
    val horizontalDetents: Int,
    val justLockedAxis: Boolean,
    val visualOffsetXDp: Float,
    val visualOffsetYDp: Float,
    val speedDpPerSec: Float
)

data class PointerMoveResult(
    val xPx: Float,
    val yPx: Float,
    val encoderTick: Boolean,
    val edgeScrollY: Int // -1 = nudge scroll up (top edge), +1 = nudge scroll down (bottom edge), 0 = none
)

/**
 * Pure, deterministic millimetric physics for the X/Y cross-meshed analog thumb wheel.
 */
class EdgeWheelPhysics(
    sensitivity: Float = 1.0f
) {
    private val clampedSensitivity = sensitivity.coerceIn(0.65f, 1.50f)

    private val axisLockThresholdDp = 6.5f
    private val verticalBaseStepDp = 7.5f / clampedSensitivity
    private val horizontalStepDp = 24.0f / clampedSensitivity

    var lockedAxis: EdgeWheelAxis = EdgeWheelAxis.NONE
        private set

    private var totalDxDp = 0f
    private var totalDyDp = 0f
    private var remainderYDp = 0f
    private var remainderXDp = 0f

    var visualScrollXDp = 0f
        private set
    var visualScrollYDp = 0f
        private set

    fun reset() {
        lockedAxis = EdgeWheelAxis.NONE
        totalDxDp = 0f
        totalDyDp = 0f
        remainderYDp = 0f
        remainderXDp = 0f
    }

    /**
     * Feeds incremental pointer travel in dp and returns exact detent steps emitted on this frame.
     * Note: upward thumb roll (`dyDp < 0`) yields POSITIVE `verticalDetents`.
     */
    fun onMove(inwardDxDp: Float, dyDp: Float, dtMs: Long): EdgeWheelMotionStep {
        totalDxDp += inwardDxDp
        totalDyDp += dyDp

        var justLocked = false
        if (lockedAxis == EdgeWheelAxis.NONE) {
            val absX = abs(totalDxDp)
            val absY = abs(totalDyDp)
            if (maxOf(absX, absY) >= axisLockThresholdDp) {
                lockedAxis = if (absX > absY * 1.15f) {
                    EdgeWheelAxis.HORIZONTAL
                } else {
                    EdgeWheelAxis.VERTICAL
                }
                justLocked = true
                remainderXDp = if (lockedAxis == EdgeWheelAxis.HORIZONTAL) totalDxDp else 0f
                remainderYDp = if (lockedAxis == EdgeWheelAxis.VERTICAL) totalDyDp else 0f
            }
        } else {
            if (lockedAxis == EdgeWheelAxis.VERTICAL) {
                remainderYDp += dyDp
            } else {
                remainderXDp += inwardDxDp
            }
        }

        val safeDt = dtMs.coerceIn(4L, 120L).toFloat()
        var vSteps = 0
        var hSteps = 0
        var speedDpPerSec = 0f

        if (lockedAxis == EdgeWheelAxis.VERTICAL) {
            visualScrollYDp += dyDp
            speedDpPerSec = (abs(dyDp) / safeDt) * 1000f
            val dynamicStep = when {
                speedDpPerSec > 420f -> verticalBaseStepDp * 0.66f
                speedDpPerSec > 240f -> verticalBaseStepDp * 0.82f
                else -> verticalBaseStepDp
            }
            while (abs(remainderYDp) >= dynamicStep) {
                if (remainderYDp < 0f) {
                    vSteps += 1
                    remainderYDp += dynamicStep
                } else {
                    vSteps -= 1
                    remainderYDp -= dynamicStep
                }
            }
        } else if (lockedAxis == EdgeWheelAxis.HORIZONTAL) {
            visualScrollXDp += inwardDxDp
            speedDpPerSec = (abs(inwardDxDp) / safeDt) * 1000f
            while (abs(remainderXDp) >= horizontalStepDp) {
                if (remainderXDp > 0f) {
                    hSteps += 1
                    remainderXDp -= horizontalStepDp
                } else {
                    hSteps -= 1
                    remainderXDp += horizontalStepDp
                }
            }
        }

        return EdgeWheelMotionStep(
            lockedAxis = lockedAxis,
            verticalDetents = vSteps,
            horizontalDetents = hSteps,
            justLockedAxis = justLocked,
            visualOffsetXDp = visualScrollXDp,
            visualOffsetYDp = visualScrollYDp,
            speedDpPerSec = speedDpPerSec
        )
    }

    companion object {
        /**
         * Maps vertical thumb velocity to adaptive scroll distance per detent (dp):
         * slow surgical roll = 72dp (line-by-line), brisk glide = 150dp, fast sweep = 275dp.
         */
        fun adaptiveScrollStepDp(speedDpPerSec: Float): Float = when {
            speedDpPerSec > 420f -> 275f
            speedDpPerSec > 210f -> 160f
            speedDpPerSec > 95f -> 108f
            else -> 72f
        }
    }
}

/**
 * Pure ballistic optical trackpad math so one comfortable thumb sweep on the edge drum reaches
 * 100% of a large screen (even the top-left corner) while slow thumb motion gives sub-millimeter
 * surgical precision over tiny links and checkboxes.
 */
class PointerTrackpadPhysics(
    private val screenWidthPx: Float,
    private val screenHeightPx: Float,
    private val density: Float,
    sensitivity: Float = 1.0f
) {
    private val clampedSensitivity = sensitivity.coerceIn(0.65f, 1.50f)

    var cursorX: Float = (screenWidthPx * 0.50f).coerceIn(8f, (screenWidthPx - 8f).coerceAtLeast(8f))
        private set
    var cursorY: Float = (screenHeightPx * 0.45f).coerceIn(8f, (screenHeightPx - 8f).coerceAtLeast(8f))
        private set

    private var encoderAccumDp = 0f
    private val encoderTickIntervalDp = 28f

    fun setPosition(xPx: Float, yPx: Float) {
        cursorX = xPx.coerceIn(6f, (screenWidthPx - 6f).coerceAtLeast(6f))
        cursorY = yPx.coerceIn(6f, (screenHeightPx - 6f).coerceAtLeast(6f))
    }

    fun moveBy(dxPx: Float, dyPx: Float, dtMs: Long): PointerMoveResult {
        val safeDt = dtMs.coerceIn(4L, 100L).toFloat()
        val distDp = hypot(dxPx.toDouble(), dyPx.toDouble()).toFloat() / density.coerceAtLeast(1f)
        val speedDpPerSec = (distDp / safeDt) * 1000f

        // Smooth ballistic gain curve: surgical 0.95x slow aim -> 3.65x swift full-screen reach
        val gain = when {
            speedDpPerSec < 65f -> 0.95f
            speedDpPerSec < 220f -> {
                val t = ((speedDpPerSec - 65f) / 155f).coerceIn(0f, 1f)
                0.95f + t * 1.45f
            }
            else -> {
                val t = ((speedDpPerSec - 220f) / 300f).coerceIn(0f, 1f)
                2.40f + t * 1.25f
            }
        } * clampedSensitivity

        cursorX = (cursorX + dxPx * gain).coerceIn(6f, (screenWidthPx - 6f).coerceAtLeast(6f))
        cursorY = (cursorY + dyPx * gain).coerceIn(6f, (screenHeightPx - 6f).coerceAtLeast(6f))

        encoderAccumDp += distDp * gain
        val tick = if (encoderAccumDp >= encoderTickIntervalDp) {
            encoderAccumDp %= encoderTickIntervalDp
            true
        } else {
            false
        }

        val edgeMargin = 22f * density
        val edgeScroll = when {
            cursorY <= edgeMargin && dyPx < -1f -> -1
            cursorY >= screenHeightPx - edgeMargin && dyPx > 1f -> 1
            else -> 0
        }

        return PointerMoveResult(
            xPx = cursorX,
            yPx = cursorY,
            encoderTick = tick,
            edgeScrollY = edgeScroll
        )
    }
}

/**
 * Resolves the real active foreground app context on demand (0ms via AccessibilityBridge if active,
 * falling back to UsageStatsManager) — zero idle background polling.
 */
object EdgeWheelContextResolver {

    private const val EVENT_ACTIVITY_RESUMED = 1
    private const val RECENT_WINDOW_MS = 6 * 3_600_000L
    private const val FOREGROUND_LOOKBACK_MS = 120_000L

    private val MEDIA_KEYWORDS = listOf(
        "youtube", "spotify", "netflix", "twitch", "soundcloud", "music", "podcast",
        "vlc", "mxtech", "tiktok", "musically", "vimeo", "disney",
        "primevideo", "hbo", "deezer", "tidal", "audible", "plex", "jellyfin", "mpv"
    )

    private val READING_KEYWORDS = listOf(
        "chrome", "firefox", "browser", "edge", "brave", "opera", "kindle", "epub",
        "pdf", "reader", "docs", "notion", "obsidian", "keep", "notes", "reddit",
        "medium", "substack", "pocket", "maps", "settings", "instagram", "twitter", "telegram", "whatsapp"
    )

    private val IGNORED_PACKAGES = setOf(
        "com.android.systemui",
        "android",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher"
    )

    fun classifyPackage(
        packageName: String?,
        ownPackage: String,
        isMusicActive: Boolean,
        canWriteBrightness: Boolean,
        accessibilityReady: Boolean
    ): Pair<EdgeWheelContextKind, EdgeWheelGear> {
        val pkg = packageName?.lowercase().orEmpty()
        return when {
            pkg == ownPackage.lowercase() -> {
                val gear = when {
                    isMusicActive -> EdgeWheelGear.VOLUME
                    canWriteBrightness -> EdgeWheelGear.BRIGHTNESS
                    else -> EdgeWheelGear.VOLUME
                }
                EdgeWheelContextKind.LAUNCHER to gear
            }
            isMusicActive || MEDIA_KEYWORDS.any { pkg.contains(it) } -> {
                EdgeWheelContextKind.MEDIA to EdgeWheelGear.VOLUME
            }
            READING_KEYWORDS.any { pkg.contains(it) } -> {
                val gear = when {
                    accessibilityReady -> EdgeWheelGear.SCROLL
                    canWriteBrightness -> EdgeWheelGear.BRIGHTNESS
                    else -> EdgeWheelGear.VOLUME
                }
                EdgeWheelContextKind.READING to gear
            }
            else -> {
                val gear = when {
                    accessibilityReady -> EdgeWheelGear.SCROLL
                    canWriteBrightness -> EdgeWheelGear.BRIGHTNESS
                    else -> EdgeWheelGear.VOLUME
                }
                EdgeWheelContextKind.SYSTEM to gear
            }
        }
    }

    fun resolveNow(context: Context): EdgeWheelAppContext {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val isMusicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
        val canWriteBrightness = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        val accessibilityReady = ZarAccessibilityBridge.isConnected
        val ownPackage = context.packageName

        var foregroundPkg: String? = ZarAccessibilityBridge.latestForegroundPackage
            ?.takeIf { it !in IGNORED_PACKAGES }
        val recentPackages = LinkedHashMap<String, Long>()

        if (DigitalWellbeingMonitor.hasUsageAccess(context)) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            if (usm != null) {
                if (foregroundPkg == null) {
                    runCatching {
                        val events = usm.queryEvents((now - FOREGROUND_LOOKBACK_MS).coerceAtLeast(0L), now)
                        val ev = UsageEvents.Event()
                        var latestTs = -1L
                        while (events != null && events.hasNextEvent()) {
                            events.getNextEvent(ev)
                            val pkg = ev.packageName ?: continue
                            if (ev.eventType == EVENT_ACTIVITY_RESUMED && pkg !in IGNORED_PACKAGES) {
                                if (ev.timeStamp >= latestTs) {
                                    latestTs = ev.timeStamp
                                    foregroundPkg = pkg
                                }
                                recentPackages[pkg] = ev.timeStamp
                            }
                        }
                    }
                }
                runCatching {
                    val stats = usm.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY,
                        (now - RECENT_WINDOW_MS).coerceAtLeast(0L),
                        now
                    )
                    stats.orEmpty()
                        .filter { it.lastTimeUsed > 0L && it.packageName !in IGNORED_PACKAGES }
                        .sortedByDescending { it.lastTimeUsed }
                        .forEach { st ->
                            val pkg = st.packageName ?: return@forEach
                            if (pkg != ownPackage && pkg != foregroundPkg) {
                                val prev = recentPackages[pkg] ?: 0L
                                if (st.lastTimeUsed > prev) recentPackages[pkg] = st.lastTimeUsed
                            }
                        }
                }
            }
        }

        val (kind, defaultGear) = classifyPackage(
            packageName = foregroundPkg,
            ownPackage = ownPackage,
            isMusicActive = isMusicActive,
            canWriteBrightness = canWriteBrightness,
            accessibilityReady = accessibilityReady
        )
        val fgLabel = foregroundPkg?.let { resolveAppLabel(context, it) } ?: "ZAR"

        val pm = context.packageManager
        val launchableRecent = recentPackages.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .filter { pkg ->
                pkg != ownPackage &&
                    pkg != foregroundPkg &&
                    pkg !in IGNORED_PACKAGES &&
                    runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
            }
            .take(4)
            .map { pkg -> RecentWheelApp(pkg, resolveAppLabel(context, pkg)) }

        val actions = buildSystemActions(
            isMusicActive = isMusicActive,
            accessibilityReady = accessibilityReady,
            recentApps = launchableRecent
        )

        return EdgeWheelAppContext(
            foregroundPackage = foregroundPkg,
            foregroundLabel = fgLabel.uppercase(),
            kind = kind,
            defaultGear = defaultGear,
            isMusicActive = isMusicActive,
            accessibilityReady = accessibilityReady,
            systemActions = actions
        )
    }

    internal fun buildSystemActions(
        isMusicActive: Boolean,
        accessibilityReady: Boolean,
        recentApps: List<RecentWheelApp>
    ): List<EdgeWheelSystemAction> {
        val list = ArrayList<EdgeWheelSystemAction>(14)
        if (accessibilityReady) {
            list.add(EdgeWheelSystemAction.Back)
            list.add(EdgeWheelSystemAction.Home)
            list.add(EdgeWheelSystemAction.Recents)
            list.add(EdgeWheelSystemAction.Notifications)
            list.add(EdgeWheelSystemAction.QuickSettings)
            list.add(EdgeWheelSystemAction.Screenshot)
            list.add(EdgeWheelSystemAction.LockScreen)
            list.add(EdgeWheelSystemAction.SplitScreen)
        } else {
            list.add(EdgeWheelSystemAction.Home)
        }
        list.add(EdgeWheelSystemAction.TorchToggle)
        if (isMusicActive) {
            list.add(EdgeWheelSystemAction.MediaPlayPause)
            list.add(EdgeWheelSystemAction.MediaNext)
            list.add(EdgeWheelSystemAction.MediaPrev)
        }
        recentApps.forEach { app ->
            list.add(EdgeWheelSystemAction.LaunchApp(app.packageName, app.label))
        }
        return list
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    fun launchApp(context: Context, packageName: String) {
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            if (intent != null) context.startActivity(intent)
        }
    }

    fun launchZarHome(context: Context) {
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            if (intent != null) context.startActivity(intent)
        }
    }
}
