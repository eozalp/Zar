package com.example.ui

import android.app.Activity
import android.app.ActivityOptions
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.PowerManager
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.grammar.CommandDomain
import com.example.grammar.SmartContextSuggestion
import com.example.grammar.SmartSuggestedAction
import com.example.system.CapabilityGrantState
import com.example.system.FilePowerTools
import com.example.system.HardwareToggleId
import com.example.system.HomeGestureTrigger
import com.example.system.InstalledApp
import com.example.system.QuickActionTarget
import com.example.system.SafFileItem
import com.example.system.WallpaperMode
import com.example.system.ZarCapability
import com.example.ui.components.AnalogSlidingSelectorCanvas
import com.example.ui.components.AnalogSystemConsoleCard
import com.example.ui.components.BangLiveCard
import com.example.ui.components.BraunBandSelector
import com.example.ui.components.BraunIndicatorLed
import com.example.ui.components.BraunSafetySlideToDelete
import com.example.ui.components.BraunTapeActionKey
import com.example.ui.components.CalculatorLiveCard
import com.example.ui.components.CapsulePrimaryAction
import com.example.ui.components.ClipboardVaultCardView
import com.example.ui.components.CommandCapsuleBar
import com.example.ui.components.ContactCommandRow
import com.example.ui.components.ContextualScreenRimOverlay
import com.example.ui.components.DuplicateFilesCardView
import com.example.ui.components.DynamicStatusPill
import com.example.ui.components.FolderNavigationBar
import com.example.ui.components.GraduatedFileRow
import com.example.ui.components.GraduatedFolderRow
import com.example.ui.components.HomeLongPressMenuSheet
import com.example.ui.components.HomeWidgetSection
import com.example.ui.components.InlineFeedbackCardView
import com.example.ui.components.NetworkDiagnosticsCardView
import com.example.ui.components.OsCreaturePreviewSheet
import com.example.ui.components.OsCreatureRow
import com.example.ui.components.PingReportCardView
import com.example.ui.components.SmartContextCard
import com.example.ui.components.UniversalMatchRow
import com.example.ui.components.WifiShareLiveCard
import com.example.ui.components.WorkspaceSwitcherCardView
import com.example.ui.components.ZarNumpadPanel
import com.example.ui.components.cascadeRevealItem
import com.example.ui.components.frostedMicroGrain
import com.example.ui.components.glassGlossSheen
import com.example.ui.components.ZarOutlinedTextField
import com.example.ui.components.fadingVerticalEdges
import com.example.ui.components.isSoftKeyboardOpen
import com.example.ui.components.LocalZarTactileSoundEnabled
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.rememberDismissImeOnScrollConnection
import com.example.ui.components.rememberZarHaptics
import com.example.ui.components.rememberZarSmartKeyboardController
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class CachedWallpaper(
    val bitmap: ImageBitmap,
    val baseLuminance: Float,
    val dominantAccent: Color?
)

/**
 * Memory-safe LRU cache for custom home wallpapers:
 * Decodes via inJustDecodeBounds + inSampleSize capped at 1920px in RGB_565
 * (saving ~75-90% RAM vs raw BitmapFactory.decodeFile on 12-48MP photos)
 * and samples a 16x16 grid off-main-thread for automatic light/dark text contrast.
 */
internal object CustomWallpaperCache {
    private const val MAX_DIM_PX = 1920
    private val cache = object : LruCache<String, CachedWallpaper>(3) {}

    fun clear() {
        cache.evictAll()
    }

    fun decodeCached(path: String): CachedWallpaper? {
        val file = File(path)
        if (!file.exists()) return null
        val key = "${file.absolutePath}|${file.lastModified()}"
        cache.get(key)?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_DIM_PX ||
            bounds.outHeight / (sample * 2) >= MAX_DIM_PX
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val (lum, accent) = sampleLuminanceAndAccent(raw)
        val entry = CachedWallpaper(raw.asImageBitmap(), lum, accent)
        cache.put(key, entry)
        return entry
    }

    private fun sampleLuminanceAndAccent(bmp: Bitmap): Pair<Float, Color?> {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 0.25f to null
        val cols = 12
        val rows = 12
        var sum = 0f
        var count = 0
        var accentR = 0f
        var accentG = 0f
        var accentB = 0f
        var accentWeight = 0f
        for (ry in 0 until rows) {
            val y = ((ry + 0.5f) * h / rows).toInt().coerceIn(0, h - 1)
            for (rx in 0 until cols) {
                val x = ((rx + 0.5f) * w / cols).toInt().coerceIn(0, w - 1)
                val px = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(px) / 255f
                val g = android.graphics.Color.green(px) / 255f
                val b = android.graphics.Color.blue(px) / 255f
                sum += 0.299f * r + 0.587f * g + 0.114f * b
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val sat = if (maxC > 0.01f) (maxC - minC) / maxC else 0f
                if (sat > 0.18f && maxC > 0.20f) {
                    val weight = sat * sat
                    accentR += r * weight
                    accentG += g * weight
                    accentB += b * weight
                    accentWeight += weight
                }
                count++
            }
        }
        val lum = if (count > 0) (sum / count).coerceIn(0f, 1f) else 0.25f
        val accent = if (accentWeight > 0.05f) {
            Color(
                red = (accentR / accentWeight).coerceIn(0f, 1f),
                green = (accentG / accentWeight).coerceIn(0f, 1f),
                blue = (accentB / accentWeight).coerceIn(0f, 1f),
                alpha = 1f
            )
        } else null
        return lum to accent
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherHomeScreen(
    state: ZarUiState,
    focusRequester: FocusRequester,
    viewModel: ZarViewModel
) {
    // As a Home Launcher, Back always unwinds active overlays/edit/folders/input,
    // and performs NO action when already on a clean empty Home screen.
    BackHandler(enabled = true) {
        viewModel.handleHomeBack()
    }

    val floatingStatusBanner = if (state.preferences.dynamicStatusPillEnabled) {
        state.feedbackCard as? InlineFeedbackCard.StatusBanner
    } else null

    val isZeroState = state.inputText.isBlank() &&
        (state.feedbackCard == null || floatingStatusBanner != null) &&
        !state.wifiSession.isRunning
    val rootFocusManager = LocalFocusManager.current
    val smartIme = rememberZarSmartKeyboardController()
    val rootDensity = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navBarInsets = WindowInsets.navigationBars
    var lastOpenKeyboardAtMs by remember { mutableLongStateOf(0L) }
    var isHomeImeOpen by remember { mutableStateOf(false) }

    val dismissKeyboard: () -> Unit = {
        smartIme.hide()
    }
    val openKeyboard: () -> Unit = {
        lastOpenKeyboardAtMs = android.os.SystemClock.uptimeMillis()
        smartIme.openOn(focusRequester)
    }

    // Relax focus ring smoothly whenever a real software keyboard finishes closing (Back / IME arrow / swipe),
    // guarded against racing with fresh openKeyboard() taps and preserving hardware keyboards.
    LaunchedEffect(imeInsets, navBarInsets, rootDensity, rootFocusManager) {
        var wasSoftwareImeOpen = false
        snapshotFlow { imeInsets.isSoftKeyboardOpen(navBarInsets, rootDensity) }
            .distinctUntilChanged()
            .collect { isOpen ->
                isHomeImeOpen = isOpen
                if (wasSoftwareImeOpen && !isOpen) {
                    delay(90L)
                    val elapsedSinceOpen = android.os.SystemClock.uptimeMillis() - lastOpenKeyboardAtMs
                    if (elapsedSinceOpen > 400L && !imeInsets.isSoftKeyboardOpen(navBarInsets, rootDensity)) {
                        runCatching { rootFocusManager.clearFocus(force = false) }
                    }
                }
                wasSoftwareImeOpen = isOpen
            }
    }

    val wp = state.preferences.wallpaperConfig
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val backgroundColor = MaterialTheme.colorScheme.background
    val calmCanvasBrush = remember(primaryContainerColor, backgroundColor) {
        Brush.verticalGradient(
            colors = listOf(
                primaryContainerColor.copy(alpha = 0.14f),
                backgroundColor,
                backgroundColor
            )
        )
    }

    val cachedWallpaper by produceState<CachedWallpaper?>(initialValue = null, wp.mode, wp.customImagePath) {
        value = if (wp.mode == WallpaperMode.CUSTOM_PHOTO && !wp.customImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { CustomWallpaperCache.decodeCached(wp.customImagePath) }.getOrNull()
            }
        } else null
    }
    val customWallpaperBitmap = cachedWallpaper?.bitmap
    val homeVisualStyle = LocalZarVisualStyle.current
    val isDarkWallpaperBackdrop = remember(
        wp.mode,
        wp.preset,
        wp.scrimAlpha,
        cachedWallpaper?.baseLuminance,
        state.preferences.autoWallpaperContrastEnabled,
        homeVisualStyle.isDark
    ) {
        if (!state.preferences.autoWallpaperContrastEnabled) {
            wp.mode != WallpaperMode.CLEAN_CANVAS
        } else {
            when (wp.mode) {
                WallpaperMode.CLEAN_CANVAS -> homeVisualStyle.isDark
                WallpaperMode.PRESET_GRADIENT -> wp.preset.isDarkBackdrop(wp.scrimAlpha)
                WallpaperMode.CUSTOM_PHOTO -> {
                    val baseLum = cachedWallpaper?.baseLuminance ?: 0.25f
                    (baseLum * (1f - wp.scrimAlpha)) < 0.54f
                }
                WallpaperMode.LIVE_SYSTEM_WALLPAPER -> true
            }
        }
    }

    // Keep system status/nav bar icons sharp against bright daylight wallpapers
    val homeView = androidx.compose.ui.platform.LocalView.current
    if (!homeView.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (homeView.context as? Activity)?.window
            if (window != null) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, homeView)
                controller.isAppearanceLightStatusBars = !isDarkWallpaperBackdrop
                controller.isAppearanceLightNavigationBars = !isDarkWallpaperBackdrop
            }
        }
    }

    // Battery-aware blur gating: automatically skip GPU blur pass when Android Battery Saver is active
    val homeContext = LocalContext.current
    val isPowerSaveMode = remember(homeContext, state.telemetry?.batteryPercent) {
        homeContext.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }

    // #7 Android 12+ dynamic frosted backdrop blur: razor-sharp on empty Home, softly blurred when searching/reading cards or dialing
    val shouldBlurBackdrop = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !isPowerSaveMode &&
        state.preferences.frostedGlassBlurEnabled &&
        state.preferences.translucentSurfaces &&
        (!isZeroState || state.isNumpadOpen) &&
        wp.mode != WallpaperMode.CLEAN_CANVAS
    val backdropBlurRadius by animateDpAsState(
        targetValue = if (shouldBlurBackdrop) 14.dp else 0.dp,
        animationSpec = if (state.preferences.springAnimationsEnabled) {
            spring(stiffness = Spring.StiffnessLow)
        } else {
            snap()
        },
        label = "wallpaper_backdrop_blur"
    )
    val wallpaperBlurModifier = if (backdropBlurRadius > 0.dp) {
        Modifier.fillMaxSize().blur(backdropBlurRadius)
    } else {
        Modifier.fillMaxSize()
    }

    val batteryPercent = state.telemetry?.batteryPercent
    val adaptiveWallpaperAccent = remember(wp.mode, wp.preset, cachedWallpaper?.dominantAccent) {
        when (wp.mode) {
            WallpaperMode.CUSTOM_PHOTO -> cachedWallpaper?.dominantAccent
            WallpaperMode.PRESET_GRADIENT -> wp.preset.composeColors().firstOrNull()
            else -> null
        }
    }
    val chromaticVisualStyle = remember(homeVisualStyle, adaptiveWallpaperAccent) {
        homeVisualStyle.copy(wallpaperAccentTint = adaptiveWallpaperAccent)
    }

    // Morphic Primary CTA hint for Command Capsule based on #1 active match
    val capsulePrimaryHint = remember(
        state.selectedIndex,
        state.universalMatches,
        state.contactActionMatches,
        state.fileMatches,
        state.bangMatch,
        state.commandPlan?.primary?.domain
    ) {
        val domain = state.commandPlan?.primary?.domain
        val selectedUniversal = state.universalMatches.getOrNull(state.selectedIndex)
            ?: state.universalMatches.firstOrNull()
        when {
            state.bangMatch != null -> CapsulePrimaryAction.WEB
            selectedUniversal is UniversalMatch.ContactMatch -> CapsulePrimaryAction.CALL
            state.contactActionMatches.isNotEmpty() && (domain == CommandDomain.CALL || domain == CommandDomain.CONTACTS) -> CapsulePrimaryAction.CALL
            domain == CommandDomain.FILES && state.fileMatches.isNotEmpty() -> CapsulePrimaryAction.PREVIEW
            else -> CapsulePrimaryAction.RUN
        }
    }

    // Compact clock string for Living Status Island when Home keyboard opens
    val compactClockText = remember(isHomeImeOpen) {
        if (!isHomeImeOpen) null
        else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val isTorchLiveOn = state.hardwareToggleStates[HardwareToggleId.TORCH] == true

    CompositionLocalProvider(
        LocalZarVisualStyle provides chromaticVisualStyle,
        LocalZarTactileSoundEnabled provides state.preferences.tactileSoundEnabled
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Optional Wallpaper Layer with smooth Workspace crossfade, dynamic frosted blur,
        // and 3-layer GPU optical depth zoom (1.0f -> 1.035f) tied directly to IME height
        AnimatedContent(
            targetState = state.preferences.activeSpaceId to wp,
            transitionSpec = {
                if (state.preferences.springAnimationsEnabled) {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(220))
                } else {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                }
            },
            label = "workspace_wallpaper_crossfade"
        ) { (_, activeWp) ->
            Box(
                modifier = wallpaperBlurModifier.graphicsLayer {
                    val imeBottom = imeInsets.getBottom(this).toFloat()
                    if (imeBottom > 0.5f) {
                        val navBottom = navBarInsets.getBottom(this).toFloat()
                        val effectiveIme = (imeBottom - navBottom).coerceAtLeast(0f)
                        val progress = (effectiveIme / 260.dp.toPx()).coerceIn(0f, 1f)
                        val z = 1f + 0.035f * progress
                        scaleX = z
                        scaleY = z
                    }
                }
            ) {
                when (activeWp.mode) {
                    WallpaperMode.CLEAN_CANVAS -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(calmCanvasBrush)
                        )
                    }
                    WallpaperMode.LIVE_SYSTEM_WALLPAPER -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = activeWp.scrimAlpha))
                        )
                    }
                    WallpaperMode.PRESET_GRADIENT -> {
                        val presetBrush = remember(activeWp.preset) {
                            Brush.verticalGradient(activeWp.preset.composeColors())
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(presetBrush)
                        )
                        if (activeWp.scrimAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = activeWp.scrimAlpha))
                            )
                        }
                    }
                    WallpaperMode.CUSTOM_PHOTO -> {
                        val bmp = customWallpaperBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (activeWp.scrimAlpha > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = activeWp.scrimAlpha))
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(calmCanvasBrush)
                            )
                        }
                    }
                }
            }
        }

        // Frame-synced ambient focus scrim tied directly to IME height in Draw phase (zero recompositions/frame)
        val imeScrimColor = if (isDarkWallpaperBackdrop) Color.Black else MaterialTheme.colorScheme.scrim
        val maxImeScrimAlpha = if (isDarkWallpaperBackdrop) 0.14f else 0.06f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val imeBottom = imeInsets.getBottom(this).toFloat()
                    if (imeBottom > 0.5f) {
                        val navBottom = navBarInsets.getBottom(this).toFloat()
                        val effectiveIme = (imeBottom - navBottom).coerceAtLeast(0f)
                        val progress = (effectiveIme / 250.dp.toPx()).coerceIn(0f, 1f)
                        if (progress > 0.005f) {
                            drawRect(imeScrimColor.copy(alpha = maxImeScrimAlpha * progress))
                        }
                    }
                }
        )

        // BoxWithConstraints lives OUTSIDE ime WindowInsets so 120Hz IME frames never trigger subcomposition!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 820.dp
                val imeAndNavModifier = Modifier.windowInsetsPadding(imeInsets.union(navBarInsets))
                val hasLiveTopIsland = (state.preferences.dynamicStatusPillEnabled || state.backgroundMedia.isActive) &&
                    !state.isIslandReachedDown &&
                    (state.backgroundMedia.isActive || isTorchLiveOn || state.wifiSession.isRunning || floatingStatusBanner != null)

                val contactQuickActions = remember(state.preferences.quickActions) {
                    state.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
                }
                var isTunerScrubbing by remember { mutableStateOf(false) }
                val bottomCapsuleOrNumpad: @Composable () -> Unit = {
                    AnimatedContent(
                        targetState = state.isNumpadOpen,
                        transitionSpec = {
                            if (state.preferences.springAnimationsEnabled) {
                                (fadeIn(tween(130)) + slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessHigh)
                                ) { it / 5 }) togetherWith fadeOut(tween(90))
                            } else {
                                fadeIn(tween(80)) togetherWith fadeOut(tween(70))
                            }
                        },
                        label = "capsule_or_numpad"
                    ) { numpadOpen ->
                        if (numpadOpen) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                ZarNumpadPanel(
                                    digits = state.numpadDigits,
                                    lastDialedNumber = state.lastDialedNumber,
                                    matches = state.numpadMatches,
                                    contactQuickActions = contactQuickActions,
                                    hapticEnabled = state.preferences.hapticFeedback,
                                    onDigitPress = viewModel::appendNumpadDigit,
                                    onBackspace = viewModel::backspaceNumpadDigit,
                                    onClearAll = viewModel::clearNumpadDigits,
                                    onCall = viewModel::dialFromNumpad,
                                    onCallContact = viewModel::callContactFromNumpad,
                                    onContactCustomAction = { c, qa -> viewModel.executeContactCustomAction(c, qa) },
                                    onPhoneCustomAction = { num, qa ->
                                        viewModel.executePhoneCustomAction(
                                            rawPhone = num,
                                            name = "",
                                            email = "",
                                            action = qa
                                        )
                                    },
                                    onCopyNumber = { num -> viewModel.copyText(num, "Numara kopyalandı: $num") },
                                    onSaveContact = viewModel::saveNumpadContact,
                                    onSwitchToKeyboard = {
                                        val carry = state.numpadDigits
                                        viewModel.closeNumpad(clearDigits = true)
                                        if (carry.isNotBlank()) {
                                            viewModel.onInputChanged(carry)
                                        }
                                        openKeyboard()
                                    },
                                    onClose = { viewModel.closeNumpad() }
                                )
                            }
                        } else {
                            val tunableResultCount = when {
                                state.fileMatches.isNotEmpty() -> state.fileMatches.size
                                state.osCreatureMatches.isNotEmpty() -> state.osCreatureMatches.size.coerceAtMost(10)
                                state.contactActionMatches.isNotEmpty() && state.commandPlan?.primary != null -> state.contactActionMatches.size.coerceAtMost(8)
                                state.inputText.isNotBlank() && state.universalMatches.isNotEmpty() -> state.universalMatches.size.coerceAtMost(10)
                                else -> 0
                            }
                            CommandCapsuleBar(
                                inputText = state.inputText,
                                prediction = state.prediction,
                                focusRequester = focusRequester,
                                hapticEnabled = state.preferences.hapticFeedback,
                                capsuleGesturesEnabled = state.preferences.capsuleGesturesEnabled,
                                cursorScrubberEnabled = state.preferences.cursorScrubberEnabled,
                                dotQuickMenuEnabled = state.preferences.dotQuickMenuEnabled,
                                capsuleAuraEnabled = state.preferences.capsuleAuraEnabled,
                                liveTokenPillsEnabled = state.preferences.liveTokenPillsEnabled,
                                leftHandedMode = state.preferences.leftHandedMode,
                                isKeyboardOpen = isHomeImeOpen,
                                hasCalcResult = state.calcResult != null,
                                calcValueText = state.calcResult?.formattedValue,
                                hasBangMatch = state.bangMatch != null,
                                primaryActionHint = capsulePrimaryHint,
                                resultCount = tunableResultCount,
                                selectedResultIndex = state.selectedIndex,
                                onStepResultSelection = viewModel::moveSelection,
                                onCopyCalcValue = state.calcResult?.let { calc ->
                                    { viewModel.copyText(calc.formattedValue, "Kopyalandı: ${calc.formattedValue}") }
                                },
                                onCopyHexColor = { hex -> viewModel.copyText(hex, "Renk kopyalandı: $hex") },
                                onInputChange = viewModel::onInputChanged,
                                onChipClick = viewModel::applyTokenChip,
                                onQuickDotCommand = { text, exec ->
                                    if (exec) viewModel.executeRawCommand(text)
                                    else viewModel.onInputChanged(text)
                                },
                                onAcceptGhost = viewModel::acceptGhostCompletion,
                                onHistoryPrev = viewModel::cycleCommandHistoryPrev,
                                onHistoryNext = viewModel::cycleCommandHistoryNext,
                                onRecallLastCommand = viewModel::recallLastCommand,
                                onCycleWorkspace = { dir -> viewModel.cycleWorkspace(dir) },
                                onOpenAppDrawer = viewModel::openAppDrawer,
                                onTriggerIslandReach = viewModel::triggerIslandReach,
                                onDismissKeyboard = dismissKeyboard,
                                onTunerScrubbingChanged = { isTunerScrubbing = it },
                                onExecute = viewModel::executePrimary,
                                onClear = viewModel::clearInput,
                                onOpenStudio = viewModel::openStudio,
                                onOpenNumpad = {
                                    dismissKeyboard()
                                    viewModel.openNumpad()
                                }
                            )
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(imeAndNavModifier)
                            .padding(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp)
                    ) {
                        if (state.preferences.homeWidgets.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 20.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val rootActivity = LocalContext.current as? Activity
                                HomeWidgetSection(
                                    widgets = state.preferences.homeWidgets,
                                    widgetController = viewModel.widgetController,
                                    batteryPercent = batteryPercent,
                                    onDarkWallpaper = isDarkWallpaperBackdrop,
                                    isEditMode = state.isWidgetEditMode,
                                    editingWidgetId = state.editingWidgetId,
                                    hardwareToggleStates = state.hardwareToggleStates,
                                    onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, rootActivity) },
                                    onLockScreen = { viewModel.lockScreenNow(rootActivity) },
                                    onLongPressWidget = viewModel::enterWidgetEdit,
                                    onSaveAndExitEdit = viewModel::exitWidgetEditMode,
                                    onAddWidgetClick = viewModel::openWidgetPicker,
                                    onClockStatusClick = { viewModel.executeRawCommand(".k.durum") },
                                    onResizeWidgetBounds = viewModel::updateWidgetBounds,
                                    onCycleFrameStyle = viewModel::cycleWidgetFrameStyle,
                                    onUpdateClockConfig = viewModel::updateClockWidgetConfig,
                                    onRemoveWidget = viewModel::removeHomeWidget
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(if (state.preferences.homeWidgets.isNotEmpty()) 0.58f else 1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (state.isNumpadOpen) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = { viewModel.closeNumpad() })
                                        }
                                )
                            } else {
                                ActiveContentArea(
                                    state = state,
                                    isZeroState = isZeroState,
                                    isDarkWallpaperBackdrop = isDarkWallpaperBackdrop,
                                    showWidgetsInline = false,
                                    hasLiveTopIsland = hasLiveTopIsland,
                                    isTunerScrubbing = isTunerScrubbing,
                                    imeInsets = imeInsets,
                                    navBarInsets = navBarInsets,
                                    onOpenKeyboard = openKeyboard,
                                    onDismissKeyboard = dismissKeyboard,
                                    viewModel = viewModel,
                                    focusRequester = focusRequester,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            bottomCapsuleOrNumpad()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(imeAndNavModifier)
                            .widthIn(max = 600.dp)
                            .align(Alignment.Center)
                    ) {
                        if (state.isNumpadOpen) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        detectTapGestures(onTap = { viewModel.closeNumpad() })
                                    }
                            )
                        } else {
                            // Pure open top canvas — optional widgets (including configurable Clock) live here when added
                            ActiveContentArea(
                                state = state,
                                isZeroState = isZeroState,
                                isDarkWallpaperBackdrop = isDarkWallpaperBackdrop,
                                showWidgetsInline = true,
                                hasLiveTopIsland = hasLiveTopIsland,
                                isTunerScrubbing = isTunerScrubbing,
                                imeInsets = imeInsets,
                                navBarInsets = navBarInsets,
                                onOpenKeyboard = openKeyboard,
                                onDismissKeyboard = dismissKeyboard,
                                viewModel = viewModel,
                                focusRequester = focusRequester,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        bottomCapsuleOrNumpad()
                    }
                }
            }

            // #8 Living Dynamic Status Island (Background Media Player, Torch 1-tap off, Wi-Fi Share, Compact Clock+Battery, Status Toast)
            val pillActivity = LocalContext.current as? Activity
            if ((state.preferences.dynamicStatusPillEnabled || state.backgroundMedia.isActive) && !state.isIslandReachedDown) {
                DynamicStatusPill(
                    banner = floatingStatusBanner,
                    onDismiss = viewModel::dismissFeedbackCard,
                    isTorchOn = isTorchLiveOn,
                    onTurnOffTorch = { viewModel.toggleHardwareAction(HardwareToggleId.TORCH, false, pillActivity) },
                    isWifiSharing = state.wifiSession.isRunning,
                    onOpenWifiShare = { viewModel.clearInput() },
                    compactClockText = if (isZeroState && isHomeImeOpen) compactClockText else null,
                    batteryPercent = batteryPercent,
                    backgroundMedia = state.backgroundMedia,
                    onToggleMediaPlayPause = viewModel::toggleBackgroundMediaPlayPause,
                    onMediaSeekBy = viewModel::seekBackgroundMediaBy,
                    onMediaSeekToFraction = viewModel::seekBackgroundMediaToFraction,
                    onMediaCycleSpeed = viewModel::cycleBackgroundMediaSpeed,
                    onMediaNext = viewModel::nextBackgroundMedia,
                    onMediaPrev = viewModel::prevBackgroundMedia,
                    onOpenMediaPreview = viewModel::openBackgroundMediaInPreview,
                    onStopMedia = viewModel::stopBackgroundMedia,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                )
            }

            // One-Hand Island Reach Overlay (pulling down on empty capsule drops the top island straight to thumb reach)
            if (state.isIslandReachedDown) {
                BackHandler(enabled = true) { viewModel.dismissIslandReach() }
            }
            AnimatedVisibility(
                visible = state.isIslandReachedDown,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { viewModel.dismissIslandReach() })
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 104.dp)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DynamicStatusPill(
                            banner = floatingStatusBanner,
                            onDismiss = {
                                viewModel.dismissFeedbackCard()
                                viewModel.dismissIslandReach()
                            },
                            isTorchOn = isTorchLiveOn,
                            onTurnOffTorch = { viewModel.toggleHardwareAction(HardwareToggleId.TORCH, false, pillActivity) },
                            isWifiSharing = state.wifiSession.isRunning,
                            onOpenWifiShare = {
                                viewModel.dismissIslandReach()
                                viewModel.clearInput()
                            },
                            compactClockText = compactClockText,
                            batteryPercent = batteryPercent,
                            backgroundMedia = state.backgroundMedia,
                            forceExpandedMedia = true,
                            onToggleMediaPlayPause = viewModel::toggleBackgroundMediaPlayPause,
                            onMediaSeekBy = viewModel::seekBackgroundMediaBy,
                            onMediaSeekToFraction = viewModel::seekBackgroundMediaToFraction,
                            onMediaCycleSpeed = viewModel::cycleBackgroundMediaSpeed,
                            onMediaNext = viewModel::nextBackgroundMedia,
                            onMediaPrev = viewModel::prevBackgroundMedia,
                            onOpenMediaPreview = {
                                viewModel.dismissIslandReach()
                                viewModel.openBackgroundMediaInPreview()
                            },
                            onStopMedia = {
                                viewModel.stopBackgroundMedia()
                                viewModel.dismissIslandReach()
                            }
                        )
                        // Quick thumb-level utility strip inside the reached island
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.toggleHardwareAction(HardwareToggleId.TORCH, !isTorchLiveOn, pillActivity)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (isTorchLiveOn) "Feneri Kapat" else "Fener")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.cycleWorkspace(1)
                                        viewModel.dismissIslandReach()
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Alan")
                                }
                                IconButton(onClick = viewModel::dismissIslandReach) {
                                    Icon(Icons.Default.Close, contentDescription = "Adayı kapat")
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Screen Rim Overlay (Torch Golden Rim, Wi-Fi Sonar, Copy Shimmer Flash, Workspace Chromatic Wash)
            var lastActiveSpaceId by remember { mutableStateOf(state.preferences.activeSpaceId) }
            var workspaceWashNonce by remember { mutableIntStateOf(0) }
            LaunchedEffect(state.preferences.activeSpaceId) {
                if (state.preferences.activeSpaceId != lastActiveSpaceId) {
                    lastActiveSpaceId = state.preferences.activeSpaceId
                    workspaceWashNonce += 1
                }
            }
            val workspaceWashColor = remember(state.preferences.activeSpaceId) {
                when (state.preferences.activeSpaceId) {
                    "space_work" -> Color(0xFF3B82F6)
                    "space_focus" -> Color(0xFF10B981)
                    else -> Color(0xFF8B5CF6)
                }
            }
            ContextualScreenRimOverlay(
                isTorchOn = isTorchLiveOn,
                isWifiSharing = state.wifiSession.isRunning,
                copyPulseNonce = state.copyPulseNonce,
                workspaceWashNonce = workspaceWashNonce,
                workspaceWashColor = workspaceWashColor
            )
        }
    }
    }

    // Home Long-Press Quick Customization Sheet (Workspaces, Quick Sketch, Widgets, Wallpaper, Gestures, SD Storage, A-Z Drawer, Studio)
    if (state.showHomeLongPressMenu) {
        val activeSpaceName = state.preferences.workspaces
            .firstOrNull { it.id == state.preferences.activeSpaceId }?.name ?: "Ev"
        HomeLongPressMenuSheet(
            hasWidgets = state.preferences.homeWidgets.isNotEmpty(),
            isWidgetEditMode = state.isWidgetEditMode,
            workspacesEnabled = state.preferences.workspacesEnabled,
            activeSpaceName = activeSpaceName,
            onDismiss = viewModel::dismissHomeLongPressMenu,
            onAddWidget = viewModel::openWidgetPicker,
            onToggleWidgetEditMode = viewModel::toggleWidgetEditMode,
            onOpenWallpaper = viewModel::openWallpaperSheet,
            onOpenGestures = viewModel::openStudio,
            onOpenStorageMount = viewModel::openStorageMountSheet,
            onOpenAppDrawer = viewModel::openAppDrawer,
            onOpenQuickSketch = viewModel::openQuickSketch,
            onCycleWorkspace = { viewModel.cycleWorkspace(1) },
            onOpenStudio = viewModel::openStudio
        )
    }

    // OS Creature Preview Sheet / Cassette-Futurism App Patchbay
    state.activeCreaturePreview?.let { creature ->
        val previewContactActions = remember(state.preferences.quickActions) {
            state.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
        }
        val previewAppShortcuts = remember(creature.id, state.allInstalledApps) {
            if (creature.kind == com.example.system.OsCreatureKind.APP_PACKAGE) {
                state.allInstalledApps.firstOrNull { it.packageName == creature.subtitle }?.shortcuts.orEmpty()
            } else emptyList()
        }
        OsCreaturePreviewSheet(
            item = creature,
            contactQuickActions = previewContactActions,
            appShortcuts = previewAppShortcuts,
            hapticEnabled = state.preferences.hapticFeedback,
            onContactCustomAction = { qa -> viewModel.executeContactPreviewCustomAction(creature.id, qa) },
            onLaunchAppShortcut = viewModel::launchAppShortcut,
            onStatusFeedback = { msg -> viewModel.showStatusMessage(msg) },
            onDismiss = viewModel::dismissCreaturePreview,
            onExecute = { viewModel.executeCreature(creature) },
            onSecondaryCommand = { cmd ->
                viewModel.dismissCreaturePreview()
                viewModel.executeRawCommand(cmd)
            },
            onFillCommand = { cmd ->
                viewModel.dismissCreaturePreview()
                viewModel.onInputChanged(cmd)
                runCatching { focusRequester.requestFocus() }
            },
            onCopy = { txt -> viewModel.copyText(txt) },
            onShowQr = { title, content ->
                viewModel.dismissCreaturePreview()
                viewModel.showQr(title, content)
            }
        )
    }

    // Hold (Long-Press) Cassette-Futurism Tape-Deck Action Sheet for Files
    state.fileActionMenuTarget?.let { file ->
        FileHoldActionSheet(
            file = file,
            hasMountedFolders = state.mountedFolders.isNotEmpty(),
            isInspectableArchive = FilePowerTools.isInspectableArchive(file),
            hapticEnabled = state.preferences.hapticFeedback,
            onDismiss = viewModel::dismissFileHoldMenu,
            onPreview = { viewModel.openFilePreview(file) },
            onInspectArchive = { viewModel.openArchiveExplorer(file) },
            onZipShare = { viewModel.zipAndShareFile(file) },
            onWifiServe = { viewModel.serveSingleFileWifi(file) },
            onShare = { viewModel.dismissFileHoldMenu(); viewModel.shareFile(file) },
            onCopy = { viewModel.dismissFileHoldMenu(); viewModel.copyFileToBuffer(file) },
            onRename = { viewModel.openRenameFileDialog(file) },
            onMove = { viewModel.requestMoveFile(file) },
            onOpenExternal = { viewModel.dismissFileHoldMenu(); viewModel.openFileExternal(file) },
            onDeleteConfirmed = {
                viewModel.dismissFileHoldMenu()
                viewModel.deleteFileDirectly(file)
            }
        )
    }

    // Move File Target Folder Bottom Sheet (thumb-zone reachable)
    state.moveDialogFile?.let { file ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissMoveDialog,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Dosyayı Taşı", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "'${file.name}' için hedef klasörü seçin:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val targets = state.mountedFolders.filter { it.uri != file.treeUri.toString() }
                if (targets.isEmpty()) {
                    Text(
                        "Taşıma için bir başka klasör bağlayın.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = { viewModel.dismissMoveDialog(); viewModel.triggerMountFolder() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Klasör Bağla")
                    }
                } else {
                    targets.forEach { folder ->
                        Surface(
                            onClick = { viewModel.confirmMoveFile(file, folder) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(folder.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Delete File Confirmation Dialog
    state.deleteConfirmFile?.let { file ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            title = { Text("Dosyayı Sil") },
            text = { Text("'${file.name}' silinsin mi?") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDeleteFile(file) }) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDeleteDialog) { Text("İptal") } }
        )
    }

    // Create Subfolder Dialog (inside active folder)
    if (state.showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = viewModel::dismissCreateFolderDialog,
            title = { Text("Yeni Klasör") },
            text = {
                ZarOutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    labelText = "Klasör adı",
                    singleLine = true,
                    onSubmit = { if (folderName.isNotBlank()) viewModel.confirmCreateSubfolder(folderName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { if (folderName.isNotBlank()) viewModel.confirmCreateSubfolder(folderName) },
                    enabled = folderName.isNotBlank()
                ) {
                    Text("Oluştur")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCreateFolderDialog) { Text("İptal") }
            }
        )
    }

    // Rename File or Folder Dialog
    state.renameDialogTarget?.let { target ->
        val initialName = when (target) {
            is RenameDialogTarget.FileTarget -> target.file.name
            is RenameDialogTarget.FolderTarget -> target.folder.name
        }
        var updatedName by remember(target) { mutableStateOf(initialName) }
        AlertDialog(
            onDismissRequest = viewModel::dismissRenameDialog,
            title = {
                Text(
                    if (target is RenameDialogTarget.FolderTarget) "Klasörü Yeniden Adlandır"
                    else "Dosyayı Yeniden Adlandır"
                )
            },
            text = {
                ZarOutlinedTextField(
                    value = updatedName,
                    onValueChange = { updatedName = it },
                    labelText = "Yeni ad",
                    singleLine = true,
                    onSubmit = { if (updatedName.isNotBlank()) viewModel.confirmRenameTarget(updatedName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_target_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { if (updatedName.isNotBlank()) viewModel.confirmRenameTarget(updatedName) },
                    enabled = updatedName.isNotBlank() && updatedName.trim() != initialName
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRenameDialog) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun ActiveContentArea(
    state: ZarUiState,
    isZeroState: Boolean,
    isDarkWallpaperBackdrop: Boolean,
    showWidgetsInline: Boolean,
    hasLiveTopIsland: Boolean,
    isTunerScrubbing: Boolean,
    imeInsets: WindowInsets,
    navBarInsets: WindowInsets,
    onOpenKeyboard: () -> Unit,
    onDismissKeyboard: () -> Unit,
    viewModel: ZarViewModel,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val activity = LocalContext.current as? Activity
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val visualStyle = LocalZarVisualStyle.current
    val swipeThresholdPx = remember(density) { with(density) { 58.dp.toPx() } }

    if (isZeroState) {
        // ZERO-BURDEN SERENE CANVAS + CONFIGURABLE HOME GESTURES + RESIZABLE WIDGETS:
        // Supports tap, double-tap, long-press, 1-finger swipes (up/down/left/right),
        // and 2-finger swipes (up/down) — all fully customizable in Studio or Home Menu!
        val widgets = state.preferences.homeWidgets
        val triggerGesture: (HomeGestureTrigger) -> Unit = { trigger ->
            if (state.preferences.hapticFeedback) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            viewModel.executeHomeGesture(trigger, activity)
        }

        var liveGesturePreview by remember { mutableStateOf<Pair<HomeGestureTrigger, Boolean>?>(null) }
        val homeRootView = androidx.compose.ui.platform.LocalView.current

        Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(
                    state.preferences.gestureConfig,
                    state.preferences.hapticFeedback,
                    state.isWidgetEditMode,
                    activity
                ) {
                    detectTapGestures(
                        onTap = {
                            val isImeOpenNow = imeInsets.isSoftKeyboardOpen(navBarInsets, density)
                            when {
                                state.isWidgetEditMode -> viewModel.exitWidgetEditMode()
                                isImeOpenNow -> onDismissKeyboard()
                                else -> onOpenKeyboard()
                            }
                        },
                        onDoubleTap = {
                            if (!state.isWidgetEditMode) triggerGesture(HomeGestureTrigger.DOUBLE_TAP)
                        },
                        onLongPress = {
                            if (!state.isWidgetEditMode) triggerGesture(HomeGestureTrigger.LONG_PRESS)
                        }
                    )
                }
                .pointerInput(
                    state.preferences.gestureConfig,
                    state.preferences.hapticFeedback,
                    state.isWidgetEditMode,
                    activity
                ) {
                    if (state.isWidgetEditMode) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPositions = mutableMapOf(down.id to down.position)
                        var maxPointerCount = 1
                        val lastPositions = mutableMapOf(down.id to down.position)
                        var detentFired = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.size > maxPointerCount) {
                                maxPointerCount = activeChanges.size
                            }
                            event.changes.forEach { ch ->
                                if (ch.id !in startPositions) {
                                    startPositions[ch.id] = ch.position
                                }
                                lastPositions[ch.id] = ch.position
                            }
                            if (activeChanges.isEmpty()) break

                            // Compute live rubber-band gesture preview pill
                            var curDx = 0f
                            var curDy = 0f
                            var cnt = 0
                            startPositions.forEach { (id, sPos) ->
                                val ePos = lastPositions[id] ?: sPos
                                curDx += (ePos.x - sPos.x)
                                curDy += (ePos.y - sPos.y)
                                cnt++
                            }
                            if (cnt > 0) {
                                val avgX = curDx / cnt
                                val avgY = curDy / cnt
                                val absX = abs(avgX)
                                val absY = abs(avgY)
                                val previewTrigger: HomeGestureTrigger? = when {
                                    maxPointerCount >= 2 && absY > 24f && absY > absX ->
                                        if (avgY > 0f) HomeGestureTrigger.TWO_FINGER_SWIPE_DOWN else HomeGestureTrigger.TWO_FINGER_SWIPE_UP
                                    maxPointerCount == 1 && absY > 24f && absY > absX * 1.25f ->
                                        if (avgY > 0f) {
                                            if (imeInsets.isSoftKeyboardOpen(navBarInsets, density)) null else HomeGestureTrigger.SWIPE_DOWN
                                        } else HomeGestureTrigger.SWIPE_UP
                                    maxPointerCount == 1 && absX > 24f && absX > absY * 1.25f ->
                                        if (avgX > 0f) HomeGestureTrigger.SWIPE_RIGHT else HomeGestureTrigger.SWIPE_LEFT
                                    else -> null
                                }
                                val armed = maxOf(absX, absY) >= swipeThresholdPx
                                if (previewTrigger != null && state.preferences.gestureConfig.bindingFor(previewTrigger).action != com.example.system.HomeGestureAction.NONE) {
                                    if (armed && !detentFired && state.preferences.hapticFeedback) {
                                        detentFired = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!armed) {
                                        detentFired = false
                                    }
                                    liveGesturePreview = previewTrigger to armed
                                } else {
                                    liveGesturePreview = null
                                }
                            }
                        }
                        liveGesturePreview = null

                        if (startPositions.isNotEmpty()) {
                            var totalDx = 0f
                            var totalDy = 0f
                            var count = 0
                            startPositions.forEach { (id, startPos) ->
                                val endPos = lastPositions[id] ?: startPos
                                totalDx += (endPos.x - startPos.x)
                                totalDy += (endPos.y - startPos.y)
                                count++
                            }
                            val avgDx = if (count > 0) totalDx / count else 0f
                            val avgDy = if (count > 0) totalDy / count else 0f

                            if (maxPointerCount >= 2 && abs(avgDy) > swipeThresholdPx && abs(avgDy) > abs(avgDx)) {
                                if (avgDy > 0f) triggerGesture(HomeGestureTrigger.TWO_FINGER_SWIPE_DOWN)
                                else triggerGesture(HomeGestureTrigger.TWO_FINGER_SWIPE_UP)
                            } else if (maxPointerCount == 1) {
                                val absX = abs(avgDx)
                                val absY = abs(avgDy)
                                if (absY > swipeThresholdPx && absY > absX * 1.25f) {
                                    if (avgDy > 0f) {
                                        if (imeInsets.isSoftKeyboardOpen(navBarInsets, density)) {
                                            onDismissKeyboard()
                                        } else {
                                            triggerGesture(HomeGestureTrigger.SWIPE_DOWN)
                                        }
                                    } else {
                                        triggerGesture(HomeGestureTrigger.SWIPE_UP)
                                    }
                                } else if (absX > swipeThresholdPx && absX > absY * 1.25f) {
                                    if (avgDx > 0f) triggerGesture(HomeGestureTrigger.SWIPE_RIGHT)
                                    else triggerGesture(HomeGestureTrigger.SWIPE_LEFT)
                                }
                            }
                        }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (widgets.isEmpty() || !showWidgetsInline) {
                Spacer(Modifier.weight(1f))
            } else {
                val widgetTopClearance by animateDpAsState(
                    targetValue = if (hasLiveTopIsland) 82.dp else 18.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessHigh
                    ),
                    label = "island_widget_top_clearance"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val imeBottom = imeInsets.getBottom(this).toFloat()
                            if (imeBottom > 0.5f) {
                                val navBottom = navBarInsets.getBottom(this).toFloat()
                                val effectiveIme = (imeBottom - navBottom).coerceAtLeast(0f)
                                val progress = (effectiveIme / 260.dp.toPx()).coerceIn(0f, 1f)
                                // Shared-Element Clock Glide: smoothly shrinks & glides upward into the top DynamicStatusPill
                                val scale = 1f - 0.30f * progress
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - 0.84f * progress).coerceIn(0f, 1f)
                                translationY = -54.dp.toPx() * progress
                            }
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(top = widgetTopClearance, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HomeWidgetSection(
                        widgets = widgets,
                        widgetController = viewModel.widgetController,
                        batteryPercent = state.telemetry?.batteryPercent,
                        onDarkWallpaper = isDarkWallpaperBackdrop,
                        isEditMode = state.isWidgetEditMode,
                        editingWidgetId = state.editingWidgetId,
                        hardwareToggleStates = state.hardwareToggleStates,
                        onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, activity) },
                        onLockScreen = { viewModel.lockScreenNow(activity) },
                        onLongPressWidget = viewModel::enterWidgetEdit,
                        onSaveAndExitEdit = viewModel::exitWidgetEditMode,
                        onAddWidgetClick = viewModel::openWidgetPicker,
                        onClockStatusClick = { viewModel.executeRawCommand(".k.durum") },
                        onResizeWidgetBounds = viewModel::updateWidgetBounds,
                        onCycleFrameStyle = viewModel::cycleWidgetFrameStyle,
                        onUpdateClockConfig = viewModel::updateClockWidgetConfig,
                        onRemoveWidget = viewModel::removeHomeWidget
                    )
                }
            }

            // Optional Proactive Clipboard Pill (OFF by default — toggleable in Studio)
            if (state.preferences.showClipboardPill && state.clipboardSuggestion != null) {
                ClipboardSuggestionPill(
                    suggestion = state.clipboardSuggestion,
                    onExecuteAction = viewModel::executeClipboardSuggestionAction,
                    onDismiss = viewModel::dismissClipboardPill
                )
            }

            // Optional Favorite Apps Dock (OFF by default — toggleable in Studio)
            if (state.preferences.showFavoriteAppsRow && state.favoriteApps.isNotEmpty()) {
                FavoriteAppsHomeRow(
                    apps = state.favoriteApps,
                    onLaunch = { app ->
                        val opts = runCatching {
                            ActivityOptions.makeClipRevealAnimation(
                                homeRootView,
                                homeRootView.width / 2,
                                homeRootView.height * 3 / 4,
                                96,
                                96
                            ).toBundle()
                        }.getOrNull()
                        viewModel.launchApp(app, opts)
                    },
                    onPreview = viewModel::previewApp
                )
            }

            // Optional Quick Command Prefix Strip (OFF by default — toggleable in Studio)
            if (state.preferences.showQuickCommandStrip) {
                QuickCommandPrefixStrip(
                    onSelectPrefix = { prefix ->
                        viewModel.onInputChanged(prefix)
                        onOpenKeyboard()
                    }
                )
            }

            // Whisper-quiet row of at most 4 pinned shortcuts (no header, no borders, zero noise)
            val pinned = remember(state.customCommands) { state.customCommands.filter { it.isPinned }.take(4) }
            if (pinned.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    itemsIndexed(pinned) { _, macro ->
                        Surface(
                            onClick = { viewModel.executeRawCommand(macro.expansion, "macro:${macro.trigger}") },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(
                                alpha = visualStyle.pillAlpha()
                            ),
                            modifier = Modifier.testTag("pinned_macro_${macro.trigger}")
                        ) {
                            Text(
                                text = macro.trigger,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Elastic Rubber-Band Home Gesture Drop Preview Pill
        AnimatedVisibility(
            visible = liveGesturePreview != null,
            enter = scaleIn(initialScale = 0.85f) + fadeIn(tween(110)),
            exit = scaleOut(targetScale = 0.88f) + fadeOut(tween(110)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            liveGesturePreview?.let { (trigger, armed) ->
                val actionLabel = state.preferences.gestureConfig.bindingFor(trigger).action.title
                val pillScale by animateFloatAsState(
                    targetValue = if (armed) 1.12f else 0.96f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "gesture_drop_scale"
                )
                Surface(
                    shape = CircleShape,
                    color = if (armed) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f)
                    },
                    border = visualStyle.glassSpecularBorder(),
                    modifier = Modifier.graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (armed) FontWeight.Bold else FontWeight.Medium,
                        color = if (armed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
        }
        return
    }

    // PROGRESSIVE DISCLOSURE + THUMB-FIRST ERGONOMICS (toggleable in Studio):
    // When thumbFirstResults = true, reverseLayout anchors the #1 match directly above the Command Capsule.
    val thumbFirst = state.preferences.thumbFirstResults
    val useSpring = state.preferences.springAnimationsEnabled
    val intent = state.commandPlan?.primary
    val listState = rememberLazyListState()

    // One-way dismiss-only scroll connection: smoothly hides an already-open keyboard on deliberate drag,
    // and NEVER accidentally summons the keyboard when reaching list boundaries.
    val dismissImeScroll = rememberDismissImeOnScrollConnection(
        enabled = state.preferences.dismissKeyboardOnScroll,
        onDismiss = onDismissKeyboard
    )

    LaunchedEffect(
        state.inputText,
        state.folderStack.size,
        state.smartContext?.title,
        state.universalMatches.firstOrNull()?.id,
        state.folderMatches.firstOrNull()?.id,
        state.fileMatches.firstOrNull()?.documentUri,
        state.contactActionMatches.firstOrNull()?.id,
        state.osCreatureMatches.firstOrNull()?.id
    ) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    // Analog Radio Calmness: while actively rolling the tuner wheel, hold secondary row trays tucked
    // so zero rows bounce or resize mid-scrub; once thumb lifts, settle open smoothly after 110ms.
    var expandSelectedTray by remember { mutableStateOf(true) }
    LaunchedEffect(isTunerScrubbing) {
        if (isTunerScrubbing) {
            expandSelectedTray = false
        } else {
            delay(110L)
            expandSelectedTray = true
        }
    }

    // Track measured row vertical spans inside unified sheets so viewport-aware scrolling only moves
    // when a tuned row actually nears the viewport edge (never jumping when all rows already fit!).
    val universalRowBounds = remember(state.universalMatches.take(10).size, thumbFirst) {
        mutableStateMapOf<Int, Pair<Float, Float>>()
    }
    val contactRowBounds = remember(state.contactActionMatches.take(8).size, thumbFirst) {
        mutableStateMapOf<Int, Pair<Float, Float>>()
    }

    // Thumb-Never-Lifts Radio Tuner sync: keep the tuned station serenely inside the visible window
    val scrollDensity = LocalDensity.current
    LaunchedEffect(
        state.selectedIndex,
        state.fileMatches.size,
        state.osCreatureMatches.size,
        state.contactActionMatches.size,
        state.universalMatches.size,
        state.folderMatches.size,
        state.folderStack.size
    ) {
        val sel = state.selectedIndex
        val hasContactsPermBanner = !state.hasContactsPermission &&
            intent?.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL, CommandDomain.CONTACTS)
        val hasAnalogConsole = intent != null && (
            intent.domain == CommandDomain.VOLUME ||
                intent.domain == CommandDomain.CONNECTIVITY ||
                (intent.domain == CommandDomain.SYSTEM && (
                    state.inputText.trim().lowercase().startsWith(".sys") ||
                        state.inputText.trim().lowercase().startsWith(".sistem")
                    ))
            )
        val headerPrefix = (if (hasContactsPermBanner) 1 else 0) +
            (if (state.calcResult != null) 1 else 0) +
            (if (state.bangMatch != null) 1 else 0) +
            (if (state.smartContext != null) 1 else 0) +
            (if (hasAnalogConsole) 1 else 0)

        val hasUniversal = state.inputText.isNotBlank() && state.universalMatches.isNotEmpty()
        val hasCreatures = state.osCreatureMatches.isNotEmpty()
        val hasContacts = state.contactActionMatches.isNotEmpty() && intent != null

        when {
            state.fileMatches.isNotEmpty() && intent?.domain == CommandDomain.FILES -> {
                val beforeFiles = headerPrefix +
                    (if (hasUniversal) 1 else 0) +
                    (if (hasCreatures) 1 else 0) +
                    (if (state.contactActionMatches.isNotEmpty()) 1 else 0) +
                    1 + // file_band_selector
                    (if (state.folderStack.isNotEmpty()) 1 else 0) +
                    state.folderMatches.size
                val targetIndex = (beforeFiles + sel).coerceAtLeast(0)
                val visible = listState.layoutInfo.visibleItemsInfo
                val targetInfo = visible.firstOrNull { it.index == targetIndex }
                val vpStart = listState.layoutInfo.viewportStartOffset
                val vpEnd = listState.layoutInfo.viewportEndOffset
                val marginPx = with(scrollDensity) { 20.dp.toPx() }
                if (targetInfo == null) {
                    listState.animateScrollToItem(index = targetIndex, scrollOffset = 0)
                } else {
                    val itemTop = targetInfo.offset
                    val itemBottom = targetInfo.offset + targetInfo.size
                    if (itemTop < vpStart + marginPx || itemBottom > vpEnd - marginPx) {
                        listState.animateScrollToItem(index = targetIndex, scrollOffset = 0)
                    }
                }
            }
            (hasUniversal || hasCreatures || hasContacts) && sel >= 0 -> {
                val layoutInfo = listState.layoutInfo
                val vpHeight = layoutInfo.viewportSize.height.toFloat()
                val sheetItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == headerPrefix }
                if (sheetItem != null && vpHeight > 0f) {
                    // If the entire sheet already fits inside the viewport, stay 100% still — zero jump!
                    if (sheetItem.size <= vpHeight - with(scrollDensity) { 8.dp.toPx() }) {
                        if (listState.firstVisibleItemScrollOffset > 0) {
                            listState.animateScrollBy(-listState.firstVisibleItemScrollOffset.toFloat())
                        }
                    } else {
                        // Sheet overflows viewport: compute exact row position in reverseLayout coordinates
                        val boundsMap = when {
                            hasUniversal -> universalRowBounds
                            hasContacts -> contactRowBounds
                            else -> null
                        }
                        val rowBounds = boundsMap?.get(sel)
                        val padPx = with(scrollDensity) { 6.dp.toPx() }
                        val marginPx = with(scrollDensity) { 28.dp.toPx() }
                        val fallbackVisualIdx = if (thumbFirst) {
                            val total = when {
                                hasUniversal -> state.universalMatches.take(10).size
                                hasCreatures -> state.osCreatureMatches.take(10).size
                                else -> state.contactActionMatches.take(8).size
                            }
                            (total - 1 - sel).coerceAtLeast(0)
                        } else sel
                        val rowTopInSheet = (rowBounds?.first ?: (fallbackVisualIdx * with(scrollDensity) { 56.dp.toPx() })) + padPx
                        val rowHeight = rowBounds?.second ?: with(scrollDensity) { 56.dp.toPx() }
                        val rowBottomInSheet = rowTopInSheet + rowHeight

                        // In reverseLayout = true, item's visual bottom sits at (vpHeight - sheetItem.offset)
                        // and visual top sits at (vpHeight - sheetItem.offset - sheetItem.size).
                        val sheetVisualTop = if (thumbFirst) {
                            vpHeight - sheetItem.offset - sheetItem.size
                        } else {
                            sheetItem.offset.toFloat()
                        }
                        val rowScreenTop = sheetVisualTop + rowTopInSheet
                        val rowScreenBottom = sheetVisualTop + rowBottomInSheet

                        val scrollDelta = when {
                            rowScreenTop < marginPx -> {
                                val needed = marginPx - rowScreenTop
                                if (thumbFirst) needed else -needed
                            }
                            rowScreenBottom > vpHeight - marginPx -> {
                                val needed = rowScreenBottom - (vpHeight - marginPx)
                                if (thumbFirst) -needed else needed
                            }
                            else -> 0f
                        }
                        if (kotlin.math.abs(scrollDelta) > 4f) {
                            listState.animateScrollBy(
                                value = scrollDelta,
                                animationSpec = tween(durationMillis = 160)
                            )
                        }
                    }
                }
            }
        }
    }

    val sheetAlpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.92f)
    val sheetBorder = visualStyle.glassSpecularBorder()
        ?: if (visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        } else null
    val fileSearchHighlight = remember(intent?.freeWords) {
        intent?.freeWords?.joinToString(" ").orEmpty()
    }
    val contactQuickActions = remember(state.preferences.quickActions) {
        state.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
    }
    val appQuickActions = remember(state.preferences.quickActions) {
        state.preferences.enabledActionsFor(QuickActionTarget.APP)
    }
    val fileQuickActions = remember(state.preferences.quickActions) {
        state.preferences.enabledActionsFor(QuickActionTarget.FILE)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .fadingVerticalEdges(topFadeHeight = 16.dp, bottomFadeHeight = 10.dp)
            .clipToBounds()
            .nestedScroll(dismissImeScroll)
            .padding(horizontal = 16.dp),
        reverseLayout = thumbFirst,
        contentPadding = PaddingValues(top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, if (thumbFirst) Alignment.Bottom else Alignment.Top)
    ) {
        // 1. Contextual permission / folder prompts — closest to thumb when action is blocked
        if (!state.hasContactsPermission &&
            intent?.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL, CommandDomain.CONTACTS)
        ) {
            val contactsAudit = state.permissionAudit.itemFor(ZarCapability.CONTACTS)
            val isPermDenied = contactsAudit?.state == CapabilityGrantState.PERMANENTLY_DENIED
            item(key = "contacts_perm_contextual") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPermDenied) "Rehber izni Android ayarlarından kapatılmış"
                            else "Kişileri listelemek için rehber izni gerekli",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { viewModel.requestCapability(ZarCapability.CONTACTS, activity) },
                            modifier = Modifier.testTag("grant_contacts_button")
                        ) {
                            Text(contactsAudit?.actionLabel ?: stringResource(R.string.grant_permission))
                        }
                    }
                }
            }
        }

        // 2. Live calculator result right above thumb capsule
        state.calcResult?.let { calc ->
            item(key = "calc_live_card") {
                CalculatorLiveCard(
                    calc = calc,
                    onCopy = { viewModel.copyText(calc.formattedValue, "Kopyalandı: ${calc.formattedValue}") },
                    onQr = { viewModel.showQr("Hesap", calc.formattedValue) }
                )
            }
        }

        // 2a. Live Bang Search Engine Card (yt, gh, tr, map, custom {q} engines)
        state.bangMatch?.let { bang ->
            item(key = "bang_live_card") {
                BangLiveCard(
                    match = bang,
                    onLaunch = viewModel::launchBang,
                    onCopyUrl = { viewModel.copyText(it, "Bağlantı kopyalandı") }
                )
            }
        }

        // 2b. Intelligent Context Understanding & Proactive Actions (phone numbers, IBAN, GPS, URL, alarms, timers, colors, handles...)
        state.smartContext?.let { smart ->
            item(key = "smart_context_live_card") {
                SmartContextCard(
                    suggestion = smart,
                    hapticEnabled = state.preferences.hapticFeedback,
                    onActionClick = viewModel::executeSmartAction
                )
            }
        }

        // 2c. Analog System Console Card (real audio/brightness faders + Braun relay switchboard for .ses / .vol / .b / .sys)
        val showAnalogSystemConsole = intent != null && (
            intent.domain == CommandDomain.VOLUME ||
                intent.domain == CommandDomain.CONNECTIVITY ||
                (intent.domain == CommandDomain.SYSTEM && (
                    state.inputText.trim().lowercase().startsWith(".sys") ||
                        state.inputText.trim().lowercase().startsWith(".sistem")
                    ))
            )
        if (showAnalogSystemConsole) {
            item(key = "analog_system_console_card") {
                AnalogSystemConsoleCard(
                    hardwareToggleStates = state.hardwareToggleStates,
                    hapticEnabled = state.preferences.hapticFeedback,
                    onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, activity) }
                )
            }
        }

        // 3. Scenario 1: Universal search — #1 best match sits closest to thumb when thumbFirst = true
        if (state.inputText.isNotBlank() && state.universalMatches.isNotEmpty()) {
            val topMatches = state.universalMatches.take(10)
            val orderedIndices = if (thumbFirst) (topMatches.lastIndex downTo 0).toList() else (0..topMatches.lastIndex).toList()
            item(key = "universal_unified_sheet") {
                val selectedBounds = universalRowBounds[state.selectedIndex]
                val useSlidingPill = visualStyle.eyecandyEnabled && selectedBounds != null
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = sheetAlpha),
                    border = sheetBorder,
                    tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassGlossSheen(cornerRadius = 24.dp, intensity = 0.68f)
                        .frostedMicroGrain(cornerRadius = 24.dp)
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        AnalogSlidingSelectorCanvas(
                            targetY = selectedBounds?.first ?: 0f,
                            targetHeight = selectedBounds?.second ?: 0f,
                            visible = useSlidingPill,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            orderedIndices.forEachIndexed { pos, idx ->
                                val match = topMatches[idx]
                                val nextIdx = orderedIndices.getOrNull(pos + 1)
                                UniversalMatchRow(
                                    match = match,
                                    isSelected = idx == state.selectedIndex,
                                    externalSelectionHighlight = useSlidingPill,
                                    expandSecondaryTray = idx == state.selectedIndex && expandSelectedTray,
                                    hardwareToggleStates = state.hardwareToggleStates,
                                    hapticEnabled = state.preferences.hapticFeedback,
                                    swipeActionsEnabled = state.preferences.swipeRowActionsEnabled,
                                    highlightQuery = state.inputText,
                                    highlightEnabled = state.preferences.highlightMatchText,
                                    contactQuickActions = contactQuickActions,
                                    appQuickActions = appQuickActions,
                                    contactDefaultChannels = state.preferences.contactDefaultChannels,
                                    onSelect = { viewModel.launchUniversalMatch(match) },
                                    onQuickContactAction = { c, kind -> viewModel.quickContactAction(c, kind) },
                                    onContactCustomAction = viewModel::executeContactCustomAction,
                                    onLockContactDefaultChannel = viewModel::toggleContactDefaultChannel,
                                    onAppCustomAction = viewModel::executeAppCustomAction,
                                    onAppShortcutClick = viewModel::launchAppShortcut,
                                    onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, activity) },
                                    onLongPressPreview = when (match) {
                                        is UniversalMatch.AppMatch -> ({ viewModel.previewApp(match.app) })
                                        is UniversalMatch.ContactMatch -> ({ viewModel.previewContact(match.contact) })
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            val y = coords.positionInParent().y
                                            val h = coords.size.height.toFloat()
                                            val prev = universalRowBounds[idx]
                                            if (prev == null || kotlin.math.abs(prev.first - y) > 0.5f || kotlin.math.abs(prev.second - h) > 0.5f) {
                                                universalRowBounds[idx] = y to h
                                            }
                                        }
                                )
                                if (pos < orderedIndices.lastIndex) {
                                    val hideDivider = idx == state.selectedIndex || nextIdx == state.selectedIndex
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(
                                            alpha = if (hideDivider) 0f else 0.28f
                                        ),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3b. OS Creatures (Android Intents & System Settings)
        if (state.osCreatureMatches.isNotEmpty()) {
            val topCreatures = state.osCreatureMatches.take(10)
            val orderedIndices = if (thumbFirst) (topCreatures.lastIndex downTo 0).toList() else (0..topCreatures.lastIndex).toList()
            item(key = "os_creatures_unified_sheet") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = sheetAlpha),
                    border = sheetBorder,
                    tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassGlossSheen(cornerRadius = 24.dp, intensity = 0.68f)
                        .frostedMicroGrain(cornerRadius = 24.dp)
                        .testTag("os_creatures_sheet")
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        orderedIndices.forEachIndexed { pos, idx ->
                            val creature = topCreatures[idx]
                            OsCreatureRow(
                                item = creature,
                                isSelected = idx == state.selectedIndex,
                                toggleStates = state.hardwareToggleStates,
                                hapticEnabled = state.preferences.hapticFeedback,
                                onExecute = { viewModel.executeCreature(creature) },
                                onPreview = { viewModel.openCreaturePreview(creature) },
                                onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, activity) }
                            )
                            if (pos < orderedIndices.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Scenario 3: Contact action sheet
        if (state.contactActionMatches.isNotEmpty() && intent != null) {
            val activeDomain = when {
                intent.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL) -> intent.domain
                else -> CommandDomain.SMS
            }
            val msgBody = intent.calcResult?.formattedValue ?: intent.messageBody
            val topContacts = state.contactActionMatches.take(8)
            val orderedIndices = if (thumbFirst) (topContacts.lastIndex downTo 0).toList() else (0..topContacts.lastIndex).toList()
            item(key = "contacts_unified_sheet") {
                val selContactBounds = contactRowBounds[state.selectedIndex]
                val useContactSlidingPill = visualStyle.eyecandyEnabled && selContactBounds != null
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = sheetAlpha),
                    border = sheetBorder,
                    tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassGlossSheen(cornerRadius = 24.dp, intensity = 0.68f)
                        .frostedMicroGrain(cornerRadius = 24.dp)
                ) {
                    Box(modifier = Modifier.padding(6.dp)) {
                        AnalogSlidingSelectorCanvas(
                            targetY = selContactBounds?.first ?: 0f,
                            targetHeight = selContactBounds?.second ?: 0f,
                            visible = useContactSlidingPill,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            orderedIndices.forEach { idx ->
                                val contact = topContacts[idx]
                                ContactCommandRow(
                                    contact = contact,
                                    domain = activeDomain,
                                    messagePreview = msgBody,
                                    isSelected = idx == state.selectedIndex,
                                    externalSelectionHighlight = useContactSlidingPill,
                                    expandSecondaryTray = idx == state.selectedIndex && expandSelectedTray,
                                    hapticEnabled = state.preferences.hapticFeedback,
                                    swipeActionsEnabled = state.preferences.swipeRowActionsEnabled,
                                    contactQuickActions = contactQuickActions,
                                    contactDefaultChannels = state.preferences.contactDefaultChannels,
                                    onTapContact = { c, phone -> viewModel.executeContactTap(c, phone) },
                                    onQuickContactAction = { c, kind -> viewModel.quickContactAction(c, kind) },
                                    onContactCustomAction = { c, qa -> viewModel.executeContactCustomAction(c, qa, msgBody) },
                                    onLockContactDefaultChannel = viewModel::toggleContactDefaultChannel,
                                    onLongPressPreview = { viewModel.previewContact(contact) },
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val y = coords.positionInParent().y
                                        val h = coords.size.height.toFloat()
                                        val prev = contactRowBounds[idx]
                                        if (prev == null || kotlin.math.abs(prev.first - y) > 0.5f || kotlin.math.abs(prev.second - h) > 0.5f) {
                                            contactRowBounds[idx] = y to h
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Scenario 2: File matches — index 0 (#1 matched/sorted file) sits directly above the thumb!
        if (intent?.domain == CommandDomain.FILES) {
            if (state.mountedFolders.isEmpty() && !state.hasAllFilesAccess) {
                item(key = "mount_contextual") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Dahili depolama ve SD kart dosyaları için tam erişim verin veya klasör bağlayın",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { viewModel.requestCapability(ZarCapability.ALL_FILES_STORAGE, activity) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("grant_all_files_home_btn")
                                ) {
                                    Text("Tam Erişim (SD)")
                                }
                                FilledTonalButton(
                                    onClick = viewModel::triggerMountFolder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mount_folder_home_btn")
                                ) {
                                    Text("Klasör Bağla")
                                }
                            }
                        }
                    }
                }
            } else {
                // Vintage Radio Mechanical Band Selector for Files (TÜM · IMG · VID · DOC · KOD) + Sort Toggle (right at thumb edge)
                item(key = "file_band_selector") {
                    val fileBands = remember { listOf("TÜM", "IMG", "VID", "DOC", "KOD") }
                    val bandTokens = remember { listOf("", ".img", ".vid", ".doc", ".code") }
                    val activeBandIdx = when {
                        com.example.grammar.FileFilterFacet.IMAGE in intent.fileFilters -> 1
                        com.example.grammar.FileFilterFacet.VIDEO in intent.fileFilters -> 2
                        com.example.grammar.FileFilterFacet.DOCUMENT in intent.fileFilters -> 3
                        com.example.grammar.FileFilterFacet.CODE in intent.fileFilters -> 4
                        else -> 0
                    }
                    val isSizeSort = intent.sort == com.example.grammar.SortFacet.SIZE_DESC
                    val fileSortHaptics = rememberZarHaptics(state.preferences.hapticFeedback)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BraunBandSelector(
                            labels = fileBands,
                            selectedIndex = activeBandIdx,
                            hapticEnabled = state.preferences.hapticFeedback,
                            onSelectIndex = { idx ->
                                val baseParts = state.inputText
                                    .trim()
                                    .split(Regex("\\s+"))
                                    .filterNot { tok ->
                                        val lower = tok.lowercase()
                                        lower in setOf(".img", ".vid", ".doc", ".code", ".aud", ".resim", ".video", ".belge", ".kod")
                                    }
                                    .toMutableList()
                                if (baseParts.isEmpty() || !baseParts.first().startsWith(".")) {
                                    baseParts.add(0, ".d")
                                }
                                val chosenToken = bandTokens[idx]
                                if (chosenToken.isNotEmpty()) {
                                    baseParts.add(1, chosenToken)
                                }
                                viewModel.onInputChanged(baseParts.joinToString(" ") + " ")
                            },
                            testTag = "file_filter_band_selector",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    if (!isSizeSort) fileSortHaptics.switchOn() else fileSortHaptics.switchOff()
                                    val parts = state.inputText
                                        .trim()
                                        .split(Regex("\\s+"))
                                        .filterNot { it.lowercase() in setOf(".big", ".size", ".boyut", ".new", ".yeni") }
                                        .toMutableList()
                                    if (parts.isEmpty() || !parts.first().startsWith(".")) {
                                        parts.add(0, ".d")
                                    }
                                    if (!isSizeSort) parts.add(".size")
                                    viewModel.onInputChanged(parts.joinToString(" ") + " ")
                                }
                                .testTag("file_sort_toggle_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (isSizeSort) braunSignalOrange().copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.84f),
                                border = BorderStroke(
                                    0.85.dp,
                                    if (isSizeSort) braunSignalOrange().copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.size(width = 40.dp, height = 36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SwapVert,
                                        contentDescription = if (isSizeSort) "Boyuta göre sıralı" else "Tarihe göre sıralı",
                                        tint = if (isSizeSort) braunSignalOrange() else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (isSizeSort) {
                                        BraunIndicatorLed(
                                            isOn = true,
                                            size = 4.5.dp,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 4.dp, end = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Thumb-zone Folder Navigation Bar (Back + Breadcrumbs + New Folder + ZIP + Wi-Fi + Paste)
                if (state.folderStack.isNotEmpty()) {
                    item(key = "folder_nav_bar_item") {
                        FolderNavigationBar(
                            folderStack = state.folderStack,
                            copiedItemLabel = state.copiedItemLabel,
                            onNavigateBack = viewModel::navigateFolderUp,
                            onJumpToIndex = viewModel::jumpToFolderBreadcrumb,
                            onExitToRoot = viewModel::exitFolderNavigation,
                            onPasteCopied = viewModel::pasteCopiedIntoCurrentFolder,
                            onClearCopied = viewModel::clearCopiedBuffer,
                            onCreateSubfolder = viewModel::openCreateFolderDialog,
                            onZipCurrentFolder = viewModel::zipCurrentFolder,
                            onServeCurrentFolderWifi = viewModel::serveCurrentFolderWifi
                        )
                    }
                }

                // Folders right near thumb (tap to browse inside & keep typing below to filter/search)
                if (state.folderMatches.isNotEmpty()) {
                    itemsIndexed(state.folderMatches, key = { _, folder -> "dir_${folder.id}" }) { _, folder ->
                        GraduatedFolderRow(
                            folder = folder,
                            isSelected = false,
                            hapticEnabled = state.preferences.hapticFeedback,
                            highlightQuery = fileSearchHighlight,
                            highlightEnabled = state.preferences.highlightMatchText,
                            onTapEnter = { viewModel.enterFolder(folder) },
                            onActionShare = { viewModel.shareFolder(folder) },
                            onActionCopy = { viewModel.copyFolderToBuffer(folder) },
                            onActionWifiServe = { viewModel.serveFolderWifi(folder) },
                            onActionRename = { viewModel.openRenameFolderDialog(folder) },
                            onConfirmedDelete = { viewModel.deleteFolderDirectly(folder) },
                            modifier = if (useSpring) Modifier.animateItem() else Modifier
                        )
                    }
                }

                // Files with 5-stage graduated left-swipe (Paylaş -> Kopyala -> Wi-Fi -> Taşı/Ad -> Sil with small-icon confirm)
                itemsIndexed(state.fileMatches, key = { _, f -> f.documentUri.toString() }) { idx, file ->
                    GraduatedFileRow(
                        file = file,
                        isSelected = idx == state.selectedIndex,
                        hapticEnabled = state.preferences.hapticFeedback,
                        showThumbnails = state.preferences.showFileThumbnails,
                        highlightQuery = fileSearchHighlight,
                        highlightEnabled = state.preferences.highlightMatchText,
                        fileQuickActions = fileQuickActions,
                        onFileCustomAction = viewModel::executeFileCustomAction,
                        onTapPreview = { viewModel.openFilePreview(file) },
                        onTapPreviewWithOrigin = { originY -> viewModel.openFilePreview(file, originY) },
                        onDoubleTapOpen = { viewModel.openFileExternal(file) },
                        onLongPressMenu = { viewModel.openFileHoldMenu(file) },
                        onActionShare = { viewModel.shareFile(file) },
                        onActionCopy = { viewModel.copyFileToBuffer(file) },
                        onActionWifiServe = { viewModel.serveSingleFileWifi(file) },
                        onActionMoveOrRename = { viewModel.openFileHoldMenu(file) },
                        onConfirmedDelete = { viewModel.deleteFileDirectly(file) },
                        modifier = (if (useSpring) Modifier.animateItem() else Modifier)
                            .cascadeRevealItem(index = idx, revealKey = file.documentUri)
                    )
                }

                if (state.folderStack.isNotEmpty() && state.folderMatches.isEmpty() && state.fileMatches.isEmpty() && !state.isIndexingFiles) {
                    item(key = "empty_folder_hint") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Bu klasörde eşleşen dosya veya alt klasör yok.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }

                item(key = "file_bar") {
                    val fileBarHaptics = rememberZarHaptics(state.preferences.hapticFeedback)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val summary = when {
                            state.isIndexingFiles -> "Taranıyor..."
                            state.folderMatches.isNotEmpty() -> "${state.folderMatches.size} klasör · ${state.fileMatches.size} dosya"
                            else -> "${state.fileMatches.size} dosya"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    fileBarHaptics.tapeKey()
                                    viewModel.openStorageMountSheet()
                                },
                                modifier = Modifier.testTag("open_sd_storage_bar_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SdStorage,
                                    contentDescription = "SD kart ve klasörler",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (state.fileMatches.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        fileBarHaptics.tapeKey()
                                        viewModel.serveFilteredFilesWifi()
                                    },
                                    modifier = Modifier.testTag("serve_filtered_wifi_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WifiTethering,
                                        contentDescription = "Wi-Fi ile paylaş",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.permissionAudit.revokedFolderCount > 0) {
                    item(key = "revoked_folder_notice") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${state.permissionAudit.revokedFolderCount} bağlı klasörün erişim izni iptal edilmiş",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.requestCapability(ZarCapability.STORAGE_FOLDERS, activity) }) {
                                    Text("Yeniden Bağla")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Inline Feedback Card (skip StatusBanner here when floating DynamicStatusPill handles it)
        state.feedbackCard?.takeUnless {
            state.preferences.dynamicStatusPillEnabled && it is InlineFeedbackCard.StatusBanner
        }?.let { card ->
            item(key = "feedback_card") {
                when (card) {
                    is InlineFeedbackCard.ClipboardVaultCard -> {
                        ClipboardVaultCardView(
                            history = state.preferences.clipboardHistory,
                            snippets = state.preferences.snippets,
                            initialTab = card.initialTab,
                            onCopy = { viewModel.copyText(it, "Panoya kopyalandı") },
                            onShare = viewModel::shareText,
                            onQr = viewModel::showQr,
                            onPinAsSnippet = viewModel::pinTextAsSnippet,
                            onDeleteHistory = viewModel::deleteClipboardHistoryItem,
                            onClearHistory = viewModel::clearClipboardHistory,
                            onDeleteSnippet = viewModel::deleteSnippet,
                            onOpenStudioSnippets = viewModel::openStudio,
                            onDismiss = viewModel::dismissFeedbackCard
                        )
                    }
                    is InlineFeedbackCard.NetworkCard -> {
                        NetworkDiagnosticsCardView(
                            diag = card.diagnostics,
                            onCopyIp = { viewModel.copyText(it, "IP kopyalandı: $it") },
                            onRunPing = viewModel::runPing,
                            onRefresh = viewModel::openNetworkDiagnostics,
                            onDismiss = viewModel::dismissFeedbackCard
                        )
                    }
                    is InlineFeedbackCard.PingCard -> {
                        PingReportCardView(
                            host = card.host,
                            report = card.report,
                            isRunning = card.isRunning,
                            onRetest = { viewModel.runPing(card.host) },
                            onCopy = { viewModel.copyText(it, "Ping özeti kopyalandı") },
                            onDismiss = viewModel::dismissFeedbackCard
                        )
                    }
                    is InlineFeedbackCard.WorkspaceSwitcherCard -> {
                        WorkspaceSwitcherCardView(
                            spaces = state.preferences.workspaces,
                            activeSpaceId = state.preferences.activeSpaceId,
                            onSelectSpace = viewModel::switchWorkspace,
                            onDismiss = viewModel::dismissFeedbackCard
                        )
                    }
                    is InlineFeedbackCard.DuplicatesCard -> {
                        DuplicateFilesCardView(
                            groups = card.groups,
                            isScanning = card.isScanning,
                            onPreviewFile = viewModel::openFilePreview,
                            onDeleteFile = viewModel::requestDeleteFile,
                            onDismiss = viewModel::dismissFeedbackCard
                        )
                    }
                    else -> {
                        InlineFeedbackCardView(
                            card = card,
                            onDismiss = viewModel::dismissFeedbackCard,
                            onActionCommand = { cmd -> viewModel.executeRawCommand(cmd) },
                            onFillInput = { text ->
                                viewModel.onInputChanged(text)
                                runCatching { focusRequester.requestFocus() }
                            },
                            onCopyText = { viewModel.copyText(it) },
                            onShareText = { viewModel.shareText(it) },
                            onShowQr = { title, content -> viewModel.showQr(title, content) },
                            onDeleteNote = viewModel::deleteNote,
                            onDeleteGrammarRule = viewModel::deleteCustomCommand,
                            onOpenStudio = viewModel::openStudio,
                            onRequestCapability = { cap -> viewModel.requestCapability(cap, activity) },
                            onRequestMissingPermissions = { viewModel.requestNextMissingPermission(activity) },
                            onRefreshPermissions = { viewModel.refreshPermissions(activity) }
                        )
                    }
                }
            }
        }

        // 7. Live Wi-Fi Share Session Card
        if (state.wifiSession.isRunning) {
            item(key = "wifi_live_card") {
                WifiShareLiveCard(
                    session = state.wifiSession,
                    onCopyUrl = { viewModel.copyText(it, "Kısa link kopyalandı") },
                    onShareUrl = { viewModel.shareText(it) },
                    onToggleProtocol = { viewModel.toggleWifiProtocol() },
                    onStop = { viewModel.stopWifiServer() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileHoldActionSheet(
    file: SafFileItem,
    hasMountedFolders: Boolean,
    isInspectableArchive: Boolean = false,
    hapticEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onInspectArchive: () -> Unit = {},
    onZipShare: () -> Unit = {},
    onWifiServe: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onOpenExternal: () -> Unit,
    onDeleteConfirmed: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("file_tape_action_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.formattedSize} · ${file.folderLabel}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Red-Hooded Safety Slide-to-Delete Latch (zero accidental taps)
            BraunSafetySlideToDelete(
                label = "SİLMEK İÇİN KAYDIR",
                hapticEnabled = hapticEnabled,
                onConfirmedDelete = onDeleteConfirmed
            )

            // Minimal Gentle Icon-Only Transport Row (zero noisy text labels, full 48dp touch targets)
            val sheetHaptics = rememberZarHaptics(hapticEnabled)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onRename() },
                    modifier = Modifier.testTag("file_tape_rename_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Yeniden adlandır", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                }
                if (hasMountedFolders) {
                    IconButton(
                        onClick = { sheetHaptics.tapeKey(); onMove() },
                        modifier = Modifier.testTag("file_tape_move_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Taşı", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                    }
                }
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onCopy() },
                    modifier = Modifier.testTag("file_tape_copy_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                }
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); if (isInspectableArchive) onInspectArchive() else onZipShare() },
                    modifier = Modifier.testTag("file_tape_archive_btn")
                ) {
                    Icon(
                        imageVector = if (isInspectableArchive) Icons.Default.Unarchive else Icons.Default.FolderZip,
                        contentDescription = if (isInspectableArchive) "Arşivi incele" else "ZIP paylaş",
                        tint = if (isInspectableArchive) braunSignalOrange() else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onPreview() },
                    modifier = Modifier.testTag("file_tape_preview_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Preview, contentDescription = "Önizle", tint = braunSignalOrange(), modifier = Modifier.size(22.dp))
                    }
                }
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onWifiServe() },
                    modifier = Modifier.testTag("file_tape_wifi_btn")
                ) {
                    Icon(Icons.Default.WifiTethering, contentDescription = "Wi-Fi ile paylaş", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                }
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onShare() },
                    modifier = Modifier.testTag("file_tape_share_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Paylaş", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                }
                IconButton(
                    onClick = { sheetHaptics.tapeKey(); onOpenExternal() },
                    modifier = Modifier.testTag("file_tape_open_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Dış uygulamada aç", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
