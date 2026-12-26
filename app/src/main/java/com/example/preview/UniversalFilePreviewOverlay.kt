package com.example.preview

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.FileCategory
import com.example.system.SafFileItem
import com.example.ui.components.AmbientColorExtractor
import com.example.ui.components.BraunIndicatorLed
import com.example.ui.components.MorphicShimmerHairline
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.rememberZarHaptics
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val previewHeaderDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM · HH:mm", Locale.getDefault())
}

@Composable
fun UniversalFilePreviewOverlay(
    file: SafFileItem,
    content: FilePreviewContent,
    isFullScreen: Boolean,
    siblingFiles: List<SafFileItem> = emptyList(),
    pinnedFile: SafFileItem? = null,
    pinnedContent: FilePreviewContent? = null,
    hapticEnabled: Boolean = true,
    onNavigateSibling: (SafFileItem) -> Unit = {},
    onPinPreview: () -> Unit = {},
    onSelectPinnedPdfPage: (Int) -> Unit = {},
    onStartBackgroundPlay: ((SafFileItem, Int, Float) -> Unit)? = null,
    onToggleFullScreen: () -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onServeWifi: (SafFileItem) -> Unit,
    onShare: (SafFileItem) -> Unit,
    onOpenExternal: (SafFileItem) -> Unit,
    onRequestMove: (SafFileItem) -> Unit,
    onDelete: (SafFileItem) -> Unit,
    onCopyText: (String) -> Unit,
    onInspectArchive: ((SafFileItem) -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val visualStyle = LocalZarVisualStyle.current
    val density = LocalDensity.current
    val signalOrange = braunSignalOrange()

    val swipeThresholdPx = remember(density) { with(density) { 74.dp.toPx() } }
    val dismissThresholdPx = remember(density) { with(density) { 114.dp.toPx() } }

    // QR / Ticket Brightness Boost (auto-restores system brightness on exit)
    var isBrightnessBoosted by remember { mutableStateOf(false) }
    DisposableEffect(isBrightnessBoosted, activity) {
        val win = activity?.window
        if (win != null && isBrightnessBoosted) {
            val lp = win.attributes
            lp.screenBrightness = 1.0f
            win.attributes = lp
        }
        onDispose {
            if (win != null && isBrightnessBoosted) {
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    // Split-Peek Compare Mode when another file is already pinned
    val canSplitCompare = pinnedFile != null &&
        pinnedContent != null &&
        pinnedFile.documentUri != file.documentUri
    var isSplitCompare by remember(canSplitCompare) { mutableStateOf(false) }

    // Expandable secondary tool strip + inline delete confirmation
    var showMoreTools by remember(file.documentUri) { mutableStateOf(false) }
    var confirmDeletePending by remember(file.documentUri) { mutableStateOf(false) }

    // Live audio/video playback handoff snapshot
    var liveMediaPositionMs by remember(file.documentUri) { mutableIntStateOf(0) }
    var liveMediaSpeed by remember(file.documentUri) { mutableFloatStateOf(1f) }
    var liveMediaPlaying by remember(file.documentUri) { mutableStateOf(false) }
    val isPlayableMedia = file.category == FileCategory.AUDIO || file.category == FileCategory.VIDEO

    fun handleSmartDismiss() {
        if (isPlayableMedia && liveMediaPlaying && onStartBackgroundPlay != null) {
            zarHaptics.stage2Lock()
            onStartBackgroundPlay(file, liveMediaPositionMs, liveMediaSpeed)
        } else {
            onClose()
        }
    }

    // Single authoritative BackHandler: exits fullscreen first, otherwise smart-dismisses with audio handoff
    BackHandler(enabled = true) {
        if (isFullScreen) {
            zarHaptics.tick()
            onToggleFullScreen()
        } else {
            handleSmartDismiss()
        }
    }

    val siblingIndex = remember(siblingFiles, file.documentUri) {
        siblingFiles.indexOfFirst { it.documentUri == file.documentUri }
    }
    val prevSibling = siblingFiles.getOrNull(siblingIndex - 1)
    val nextSibling = siblingFiles.getOrNull(siblingIndex + 1)

    var navDirection by remember { mutableIntStateOf(1) }
    var horizontalDragPx by remember(file.documentUri) { mutableFloatStateOf(0f) }
    var swipeDetentFired by remember(file.documentUri) { mutableStateOf(false) }
    var pullDismissY by remember(file.documentUri) { mutableFloatStateOf(0f) }

    fun navigateToSibling(target: SafFileItem) {
        val targetIdx = siblingFiles.indexOfFirst { it.documentUri == target.documentUri }
        navDirection = if (targetIdx >= siblingIndex) 1 else -1
        zarHaptics.tick()
        onNavigateSibling(target)
    }

    fun navigatePrev() {
        val target = prevSibling ?: return
        navDirection = -1
        zarHaptics.tick()
        onNavigateSibling(target)
    }

    fun navigateNext() {
        val target = nextSibling ?: return
        navDirection = 1
        zarHaptics.tick()
        onNavigateSibling(target)
    }

    val animatedHorizontalDrag by animateFloatAsState(
        targetValue = horizontalDragPx,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "preview_sibling_drag_x"
    )
    val animatedPullDismissY by animateFloatAsState(
        targetValue = pullDismissY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "preview_pull_dismiss_y"
    )
    val dismissProgress = (animatedPullDismissY / (dismissThresholdPx * 1.4f)).coerceIn(0f, 1f)
    val morphCornerRadius by animateDpAsState(
        targetValue = (dismissProgress * 28f).dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "preview_dismiss_corner"
    )
    val morphScale = (1f - dismissProgress * 0.14f).coerceIn(0.84f, 1f)

    val isMediaCanvas = file.category == FileCategory.IMAGE ||
        file.category == FileCategory.VIDEO ||
        file.category == FileCategory.PDF

    val containerBg = if (isFullScreen && isMediaCanvas) {
        Color(0xFF0E0E0F)
    } else {
        MaterialTheme.colorScheme.background
    }
    val headerFg = if (isFullScreen && isMediaCanvas) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    // Preview Ambilight: extracts dominant color atmosphere (prefers fast direct localPath I/O)
    val defaultCategoryPair = remember(file.category) {
        when (file.category) {
            FileCategory.IMAGE -> Color(0xFF4F86F7) to Color(0xFF7B61FF)
            FileCategory.VIDEO -> Color(0xFFE056FD) to Color(0xFF4834D4)
            FileCategory.AUDIO -> Color(0xFF00C9A7) to Color(0xFF4E54C8)
            FileCategory.PDF -> Color(0xFFFF6B6B) to Color(0xFF5C6BC0)
            FileCategory.ARCHIVE -> Color(0xFFF59E0B) to Color(0xFFEF4444)
            FileCategory.TEXT_CODE -> Color(0xFF38BDF8) to Color(0xFF6366F1)
            else -> Color(0xFF64748B) to Color(0xFF3B82F6)
        }
    }
    val ambilightPair by produceState(
        initialValue = defaultCategoryPair,
        key1 = file.documentUri,
        key2 = content,
        key3 = visualStyle.eyecandyEnabled
    ) {
        if (!visualStyle.eyecandyEnabled) {
            value = defaultCategoryPair
            return@produceState
        }
        val extracted = when (content) {
            is FilePreviewContent.AudioContent -> content.albumArt?.let { AmbientColorExtractor.extractPair(it) }
            is FilePreviewContent.PdfContent -> AmbientColorExtractor.extractPair(content.pageBitmap)
            is FilePreviewContent.ImageContent -> withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
                    val localFile = file.localPath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
                    val bmp = if (localFile != null) {
                        BitmapFactory.decodeFile(localFile.absolutePath, opts)
                    } else {
                        context.contentResolver.openInputStream(file.documentUri)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, opts)
                        }
                    }
                    bmp?.let { decoded ->
                        val pair = AmbientColorExtractor.extractPair(decoded.asImageBitmap())
                        decoded.recycle()
                        pair
                    }
                }.getOrNull()
            }
            else -> null
        }
        value = extracted ?: defaultCategoryPair
    }
    val ambilightPrimary by animateColorAsState(
        targetValue = ambilightPair.first,
        animationSpec = tween(420),
        label = "preview_ambilight_primary"
    )
    val ambilightSecondary by animateColorAsState(
        targetValue = ambilightPair.second,
        animationSpec = tween(420),
        label = "preview_ambilight_secondary"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.72f * (1f - dismissProgress * 0.75f)).coerceIn(0.12f, 0.72f)))
    ) {
        Surface(
            color = containerBg,
            shape = RoundedCornerShape(morphCornerRadius),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = animatedPullDismissY
                    scaleX = morphScale
                    scaleY = morphScale
                }
                .testTag("universal_file_preview_overlay")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Atmospheric Ambilight wash behind preview stage
                if (visualStyle.eyecandyEnabled && !isFullScreen) {
                    val topAlpha = if (visualStyle.isDark) 0.20f else 0.12f
                    val botAlpha = if (visualStyle.isDark) 0.14f else 0.08f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(ambilightPrimary.copy(alpha = topAlpha), Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.16f),
                                radius = size.minDimension * 0.76f
                            ),
                            radius = size.minDimension * 0.76f,
                            center = Offset(size.width * 0.22f, size.height * 0.16f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(ambilightSecondary.copy(alpha = botAlpha), Color.Transparent),
                                center = Offset(size.width * 0.80f, size.height * 0.82f),
                                radius = size.minDimension * 0.72f
                            ),
                            radius = size.minDimension * 0.72f,
                            center = Offset(size.width * 0.80f, size.height * 0.82f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!isFullScreen) Modifier.statusBarsPadding() else Modifier)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                ) {
                    // Compact Top Header Bar with pull-to-dismiss gesture & interactive sibling stepper
                    AnimatedVisibility(visible = !isFullScreen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(file.documentUri) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { change, dragAmount ->
                                            if (dragAmount > 0f || pullDismissY > 0f) {
                                                change.consume()
                                                pullDismissY = (pullDismissY + dragAmount * 0.85f).coerceAtLeast(0f)
                                            }
                                        },
                                        onDragEnd = {
                                            if (pullDismissY >= dismissThresholdPx) {
                                                zarHaptics.confirm()
                                                pullDismissY = 0f
                                                handleSmartDismiss()
                                            } else {
                                                pullDismissY = 0f
                                            }
                                        },
                                        onDragCancel = { pullDismissY = 0f }
                                    )
                                }
                        ) {
                            // Subtle Braun drag handle pill
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(3.5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = headerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val dateStr = remember(file.lastModified) {
                                        if (file.lastModified > 0L) {
                                            previewHeaderDateFormatter.get()?.format(Date(file.lastModified)) ?: ""
                                        } else ""
                                    }
                                    val metaLine = buildString {
                                        append(file.formattedSize)
                                        if (file.folderLabel.isNotBlank()) append(" · ").append(file.folderLabel)
                                        if (dateStr.isNotBlank()) append(" · ").append(dateStr)
                                    }
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Interactive sibling stepper (< 3/12 >) with accessible 48dp touch targets
                                if (siblingFiles.size > 1 && siblingIndex >= 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.testTag("preview_sibling_stepper")
                                    ) {
                                        IconButton(
                                            onClick = { navigatePrev() },
                                            enabled = prevSibling != null,
                                            modifier = Modifier.testTag("preview_prev_sibling_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "Önceki dosya",
                                                tint = if (prevSibling != null) headerFg else MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "${siblingIndex + 1}/${siblingFiles.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            color = signalOrange
                                        )
                                        IconButton(
                                            onClick = { navigateNext() },
                                            enabled = nextSibling != null,
                                            modifier = Modifier.testTag("preview_next_sibling_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Sonraki dosya",
                                                tint = if (nextSibling != null) headerFg else MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (visualStyle.eyecandyEnabled) {
                                MorphicShimmerHairline(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = ambilightPrimary,
                                    height = 1.5.dp
                                )
                            } else {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }

                    // Split-Peek Pinned Reference Pane
                    if (isSplitCompare && pinnedFile != null && pinnedContent != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.42f)
                                .testTag("preview_split_compare_pane")
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                        .padding(start = 12.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = null,
                                        tint = signalOrange,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = pinnedFile.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        zarHaptics.tick()
                                        isSplitCompare = false
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Karşılaştırmayı kapat",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    PinnedPreviewBody(
                                        file = pinnedFile,
                                        content = pinnedContent,
                                        hapticEnabled = hapticEnabled,
                                        onSelectPdfPage = onSelectPinnedPdfPage
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.5.dp, color = signalOrange.copy(alpha = 0.45f))
                    }

                    // Main Content Viewport
                    val nonZoomableHorizontalSwipe = Modifier.pointerInput(file.documentUri, siblingFiles.size, siblingIndex) {
                        if (siblingFiles.size <= 1) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { swipeDetentFired = false },
                            onHorizontalDrag = { _, dragAmount ->
                                val raw = horizontalDragPx + dragAmount
                                val damped = PreviewTransformMath.applyElasticEdgeDamping(
                                    rawX = raw,
                                    hasPrev = prevSibling != null,
                                    hasNext = nextSibling != null
                                )
                                horizontalDragPx = damped
                                if (!swipeDetentFired && abs(damped) >= swipeThresholdPx) {
                                    swipeDetentFired = true
                                    zarHaptics.detent()
                                }
                            },
                            onDragCancel = {
                                horizontalDragPx = 0f
                                swipeDetentFired = false
                            },
                            onDragEnd = {
                                val delta = horizontalDragPx
                                horizontalDragPx = 0f
                                swipeDetentFired = false
                                when {
                                    delta <= -swipeThresholdPx && nextSibling != null -> navigateNext()
                                    delta >= swipeThresholdPx && prevSibling != null -> navigatePrev()
                                }
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(if (isSplitCompare) 0.58f else 1f)
                            .fillMaxWidth()
                            .then(
                                if (content is FilePreviewContent.ImageContent || content is FilePreviewContent.PdfContent) {
                                    Modifier
                                } else {
                                    nonZoomableHorizontalSwipe
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = file.documentUri to content,
                            contentKey = { it.first },
                            transitionSpec = {
                                val dir = navDirection
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { width -> (width * 0.28f * dir).roundToInt() } + fadeIn(tween(150)))
                                    .togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) { width -> (-width * 0.22f * dir).roundToInt() } + fadeOut(tween(110))
                                    )
                            },
                            label = "preview_sibling_transition",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = animatedHorizontalDrag
                                    val dragFrac = (abs(animatedHorizontalDrag) / (swipeThresholdPx * 3.2f)).coerceIn(0f, 1f)
                                    scaleX = 1f - dragFrac * 0.035f
                                    scaleY = 1f - dragFrac * 0.035f
                                    rotationZ = (animatedHorizontalDrag / (swipeThresholdPx * 5.5f)).coerceIn(-1.6f, 1.6f)
                                }
                        ) { (_, activeContent) ->
                            when (activeContent) {
                                is FilePreviewContent.Loading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                                    }
                                }
                                is FilePreviewContent.ErrorContent -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        content = {
                                            Spacer(Modifier.weight(1f))
                                            Text(
                                                text = activeContent.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            FilledTonalButton(onClick = { onOpenExternal(file) }) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Harici Aç")
                                            }
                                            Spacer(Modifier.weight(1f))
                                        }
                                    )
                                }
                                is FilePreviewContent.ImageContent -> {
                                    ZoomableImagePreview(
                                        content = activeContent,
                                        isFullScreen = isFullScreen,
                                        hapticEnabled = hapticEnabled,
                                        hasPrevSibling = prevSibling != null,
                                        hasNextSibling = nextSibling != null,
                                        onPrevSibling = { navigatePrev() },
                                        onNextSibling = { navigateNext() },
                                        onHorizontalDragChanged = { delta ->
                                            horizontalDragPx = delta
                                            if (delta == 0f) {
                                                swipeDetentFired = false
                                            } else if (!swipeDetentFired && abs(delta) >= swipeThresholdPx) {
                                                swipeDetentFired = true
                                                zarHaptics.detent()
                                            }
                                        },
                                        onPullDismissChanged = { pullY ->
                                            pullDismissY = pullY
                                        },
                                        onSingleTap = onToggleFullScreen,
                                        onSwipeDownDismiss = ::handleSmartDismiss,
                                        onOpenExternal = { onOpenExternal(file) }
                                    )
                                }
                                is FilePreviewContent.PdfContent -> {
                                    ZoomablePdfPreview(
                                        content = activeContent,
                                        isFullScreen = isFullScreen,
                                        hapticEnabled = hapticEnabled,
                                        hasPrevSibling = prevSibling != null,
                                        hasNextSibling = nextSibling != null,
                                        onPrevSibling = { navigatePrev() },
                                        onNextSibling = { navigateNext() },
                                        onSelectPage = onSelectPdfPage,
                                        onSingleTap = onToggleFullScreen
                                    )
                                }
                                is FilePreviewContent.VideoContent -> {
                                    VideoPreviewPlayer(
                                        content = activeContent,
                                        isFullScreen = isFullScreen,
                                        hapticEnabled = hapticEnabled,
                                        onSingleTap = onToggleFullScreen,
                                        onOpenExternal = { onOpenExternal(file) },
                                        onPlaybackProgress = { pos, spd, playing ->
                                            liveMediaPositionMs = pos
                                            liveMediaSpeed = spd
                                            liveMediaPlaying = playing
                                        }
                                    )
                                }
                                is FilePreviewContent.AudioContent -> {
                                    AudioPreviewPlayer(
                                        content = activeContent,
                                        hapticEnabled = hapticEnabled,
                                        hasPrevSibling = prevSibling != null,
                                        hasNextSibling = nextSibling != null,
                                        onPrevSibling = { navigatePrev() },
                                        onNextSibling = { navigateNext() },
                                        onOpenExternal = { onOpenExternal(file) },
                                        onPlaybackProgress = { pos, spd, playing ->
                                            liveMediaPositionMs = pos
                                            liveMediaSpeed = spd
                                            liveMediaPlaying = playing
                                        }
                                    )
                                }
                                is FilePreviewContent.TextCodeContent -> {
                                    ZoomableTextCodePreview(
                                        content = activeContent,
                                        hapticEnabled = hapticEnabled,
                                        onCopy = { onCopyText(activeContent.text) }
                                    )
                                }
                                is FilePreviewContent.ArchiveContent -> {
                                    ZipArchivePreview(
                                        content = activeContent,
                                        onInspectArchive = onInspectArchive?.let { cb -> { cb(file) } }
                                    )
                                }
                                is FilePreviewContent.BinaryContent -> {
                                    BinaryMetaPreview(
                                        content = activeContent,
                                        onCopyHash = { onCopyText(activeContent.sha256Short) }
                                    )
                                }
                            }
                        }

                        // Clean non-overlapping floating fullscreen exit pill (bottom-end)
                        if (isFullScreen) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            zarHaptics.tick()
                                            onToggleFullScreen()
                                        },
                                        modifier = Modifier.testTag("preview_exit_fullscreen_btn")
                                    ) {
                                        Icon(
                                            Icons.Default.FullscreenExit,
                                            contentDescription = "Tam ekrandan çık",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            zarHaptics.tick()
                                            handleSmartDismiss()
                                        },
                                        modifier = Modifier.testTag("preview_fullscreen_close_btn")
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Kapat",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Braun Ergonomic Thumb Dock (Filmstrip Scrubber + Expandable Tools + Primary Icon Rail)
                    AnimatedVisibility(visible = !isFullScreen) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Tap + Drag Braun Filmstrip Scrubber when 2+ siblings exist
                            if (siblingFiles.size > 1 && siblingIndex >= 0) {
                                PreviewFilmstripScrubber(
                                    siblingCount = siblingFiles.size,
                                    currentIndex = siblingIndex,
                                    hapticEnabled = hapticEnabled,
                                    onScrubToIndex = { idx ->
                                        val target = siblingFiles.getOrNull(idx)
                                        if (target != null && target.documentUri != file.documentUri) {
                                            navigateToSibling(target)
                                        }
                                    }
                                )
                            }

                            // Expandable Secondary Tool Strip (Brightness Boost, Split Compare, Wi-Fi, Move, Delete)
                            AnimatedVisibility(
                                visible = showMoreTools,
                                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(tween(130)),
                                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(tween(110))
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("preview_secondary_tools_strip")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        if (confirmDeletePending) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Dosya kalıcı silinsin mi?",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        zarHaptics.tick()
                                                        confirmDeletePending = false
                                                    },
                                                    modifier = Modifier.testTag("preview_delete_cancel_btn")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = "İptal",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        zarHaptics.confirm()
                                                        confirmDeletePending = false
                                                        showMoreTools = false
                                                        onDelete(file)
                                                    },
                                                    modifier = Modifier.testTag("preview_delete_confirm_btn")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = "Silmeyi onayla",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Brightness Boost (QR / Ticket Max Lux)
                                                BraunDockIconButton(
                                                    icon = Icons.Default.LightMode,
                                                    contentDescription = if (isBrightnessBoosted) "Parlaklık artırımı kapat" else "Maksimum parlaklık",
                                                    tint = if (isBrightnessBoosted) signalOrange else MaterialTheme.colorScheme.onSurface,
                                                    showLed = isBrightnessBoosted,
                                                    testTag = "preview_action_brightness",
                                                    onClick = {
                                                        zarHaptics.tick()
                                                        isBrightnessBoosted = !isBrightnessBoosted
                                                    }
                                                )

                                                // Split Compare (only if another file is pinned)
                                                if (canSplitCompare) {
                                                    BraunDockIconButton(
                                                        icon = Icons.Default.VerticalSplit,
                                                        contentDescription = if (isSplitCompare) "Bölünmüş karşılaştırmayı kapat" else "Sabitlenenle karşılaştır",
                                                        tint = if (isSplitCompare) signalOrange else MaterialTheme.colorScheme.onSurface,
                                                        showLed = isSplitCompare,
                                                        testTag = "preview_action_split",
                                                        onClick = {
                                                            zarHaptics.tick()
                                                            isSplitCompare = !isSplitCompare
                                                        }
                                                    )
                                                }

                                                // Wi-Fi Serve
                                                BraunDockIconButton(
                                                    icon = Icons.Default.WifiTethering,
                                                    contentDescription = "Wi-Fi ile paylaş",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    testTag = "preview_action_wifi",
                                                    onClick = {
                                                        zarHaptics.tick()
                                                        showMoreTools = false
                                                        onServeWifi(file)
                                                    }
                                                )

                                                // Move File
                                                BraunDockIconButton(
                                                    icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                                    contentDescription = "Dosyayı taşı",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    testTag = "preview_action_move",
                                                    onClick = {
                                                        zarHaptics.tick()
                                                        showMoreTools = false
                                                        onRequestMove(file)
                                                    }
                                                )

                                                // Delete File (opens inline safety confirm)
                                                BraunDockIconButton(
                                                    icon = Icons.Default.DeleteOutline,
                                                    contentDescription = "Dosyayı sil",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    testTag = "preview_action_delete",
                                                    onClick = {
                                                        zarHaptics.detent()
                                                        confirmDeletePending = true
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Primary Icon-Only Braun Bottom Thumb Rail (all 48dp accessible touch targets)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BraunDockIconButton(
                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Önizlemeyi kapat",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            testTag = "preview_close_btn",
                                            onClick = {
                                                zarHaptics.tick()
                                                handleSmartDismiss()
                                            }
                                        )

                                        BraunDockIconButton(
                                            icon = Icons.Default.PushPin,
                                            contentDescription = "Yüzer pencereye sabitle",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            testTag = "preview_action_pin",
                                            onClick = {
                                                zarHaptics.confirm()
                                                onPinPreview()
                                            }
                                        )

                                        if (isPlayableMedia && onStartBackgroundPlay != null) {
                                            BraunDockIconButton(
                                                icon = Icons.Default.Headphones,
                                                contentDescription = "Arka planda çal",
                                                tint = signalOrange,
                                                showLed = liveMediaPlaying,
                                                testTag = "preview_action_background_play",
                                                onClick = {
                                                    zarHaptics.stage2Lock()
                                                    onStartBackgroundPlay(file, liveMediaPositionMs, liveMediaSpeed)
                                                }
                                            )
                                        }

                                        BraunDockIconButton(
                                            icon = Icons.Default.Fullscreen,
                                            contentDescription = "Tam ekran",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            testTag = "preview_action_fullscreen",
                                            onClick = {
                                                zarHaptics.tick()
                                                onToggleFullScreen()
                                            }
                                        )

                                        BraunDockIconButton(
                                            icon = Icons.Default.Share,
                                            contentDescription = "Paylaş",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            testTag = "preview_action_share",
                                            onClick = {
                                                zarHaptics.tick()
                                                onShare(file)
                                            }
                                        )

                                        BraunDockIconButton(
                                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Harici uygulamada aç",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            testTag = "preview_action_external",
                                            onClick = {
                                                zarHaptics.tick()
                                                onOpenExternal(file)
                                            }
                                        )

                                        val hasActiveSecondaryTool = isBrightnessBoosted || isSplitCompare
                                        BraunDockIconButton(
                                            icon = Icons.Default.MoreHoriz,
                                            contentDescription = if (showMoreTools) "Ek araçları gizle" else "Daha fazla araç",
                                            tint = if (showMoreTools || hasActiveSecondaryTool) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                            showLed = hasActiveSecondaryTool,
                                            testTag = "preview_action_more",
                                            onClick = {
                                                zarHaptics.tick()
                                                confirmDeletePending = false
                                                showMoreTools = !showMoreTools
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean 48dp icon-only dock button with optional Braun jewel status LED.
 */
@Composable
private fun BraunDockIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    showLed: Boolean = false,
    onClick: () -> Unit
) {
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        if (showLed) {
            BraunIndicatorLed(
                isOn = true,
                size = 5.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
            )
        }
    }
}

/**
 * Tactile Braun-style Filmstrip Scrubber supporting BOTH 1-tap instant jump and continuous drag scrubbing.
 */
@Composable
private fun PreviewFilmstripScrubber(
    siblingCount: Int,
    currentIndex: Int,
    hapticEnabled: Boolean,
    onScrubToIndex: (Int) -> Unit
) {
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val signalOrange = braunSignalOrange()
    val latestCount by rememberUpdatedState(siblingCount)
    val latestOnScrub by rememberUpdatedState(onScrubToIndex)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var lastEmittedIndex by remember(siblingCount) { mutableIntStateOf(currentIndex) }

    val clampedIdx = currentIndex.coerceIn(0, (siblingCount - 1).coerceAtLeast(0))
    val fraction = if (siblingCount > 1) clampedIdx.toFloat() / (siblingCount - 1).toFloat() else 0f

    val inactiveColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val activeTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .padding(horizontal = 18.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(siblingCount, hapticEnabled) {
                detectTapGestures { offset ->
                    val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    val idx = (frac * (latestCount - 1)).roundToInt().coerceIn(0, latestCount - 1)
                    if (idx != lastEmittedIndex) {
                        lastEmittedIndex = idx
                        zarHaptics.tick()
                        latestOnScrub(idx)
                    }
                }
            }
            .pointerInput(siblingCount, hapticEnabled) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isScrubbing = true
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        val idx = (frac * (latestCount - 1)).roundToInt().coerceIn(0, latestCount - 1)
                        lastEmittedIndex = idx
                        latestOnScrub(idx)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        val idx = (frac * (latestCount - 1)).roundToInt().coerceIn(0, latestCount - 1)
                        if (idx != lastEmittedIndex) {
                            lastEmittedIndex = idx
                            zarHaptics.tick()
                            latestOnScrub(idx)
                        }
                    },
                    onDragEnd = { isScrubbing = false },
                    onDragCancel = { isScrubbing = false }
                )
            }
            .testTag("preview_filmstrip_scrubber"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            val padX = 4.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val needleX = padX + usableW * fraction

            // Hairline track
            drawLine(
                color = inactiveColor,
                start = Offset(padX, midY),
                end = Offset(w - padX, midY),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = activeTrackColor,
                start = Offset(padX, midY),
                end = Offset(needleX, midY),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Crisp sibling tick notches (capped at 36 ticks for visual clarity)
            val tickSlots = siblingCount.coerceAtMost(36)
            if (tickSlots > 1) {
                for (i in 0 until tickSlots) {
                    val tFrac = i.toFloat() / (tickSlots - 1).toFloat()
                    val x = padX + usableW * tFrac
                    val isNear = abs(tFrac - fraction) < (0.6f / tickSlots)
                    val tickHalfH = if (isNear) 5.dp.toPx() else 2.8.dp.toPx()
                    drawLine(
                        color = if (isNear) signalOrange else inactiveColor,
                        start = Offset(x, midY - tickHalfH),
                        end = Offset(x, midY + tickHalfH),
                        strokeWidth = (if (isNear) 1.8.dp else 1.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Braun Signal Orange vertical indicator capsule
            val capW = (if (isScrubbing) 10.dp else 7.dp).toPx()
            val capH = (if (isScrubbing) 14.dp else 10.dp).toPx()
            drawRoundRect(
                color = signalOrange,
                topLeft = Offset(needleX - capW / 2f, midY - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(capW / 2f, capW / 2f)
            )
        }
    }
}

private fun Modifier.wrapContentVerticalCenter(): Modifier = this
