package com.example.preview

import android.app.Activity
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.view.WindowManager
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.system.FileCategory
import com.example.system.SafFileItem
import com.example.ui.components.AmbientColorExtractor
import com.example.ui.components.AnalogFrequencyScrubBar
import com.example.ui.components.BraunIndicatorLed
import com.example.ui.components.MorphicShimmerHairline
import com.example.ui.components.ZarOutlinedTextField
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.rememberZarHaptics
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val previewHeaderDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault())
}

private val INVERT_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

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
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val activity = context as? Activity
    val haptics = LocalHapticFeedback.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val visualStyle = LocalZarVisualStyle.current
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 74.dp.toPx() } }
    val dismissThresholdPx = remember(density) { with(density) { 118.dp.toPx() } }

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

    val siblingIndex = remember(siblingFiles, file.documentUri) {
        siblingFiles.indexOfFirst { it.documentUri == file.documentUri }
    }
    val prevSibling = siblingFiles.getOrNull(siblingIndex - 1)
    val nextSibling = siblingFiles.getOrNull(siblingIndex + 1)

    // Direction (+1 next, -1 prev) drives directional horizontal slide animation between siblings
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

    // Preview Ambilight: extracts dominant color atmosphere from active image/PDF/albumArt (or jewel-tone category fallback)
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
                    context.contentResolver.openInputStream(file.documentUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.let { bmp ->
                            val pair = AmbientColorExtractor.extractPair(bmp.asImageBitmap())
                            bmp.recycle()
                            pair
                        }
                    }
                }.getOrNull()
            }
            else -> null
        }
        value = extracted ?: defaultCategoryPair
    }
    val animAmbilightTop by animateColorAsState(
        targetValue = ambilightPair.first,
        animationSpec = tween(durationMillis = 520),
        label = "preview_ambilight_top"
    )
    val animAmbilightBottom by animateColorAsState(
        targetValue = ambilightPair.second,
        animationSpec = tween(durationMillis = 520),
        label = "preview_ambilight_bottom"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (1f - dismissProgress * 0.72f).coerceIn(0.12f, 1f)))
            .testTag("file_preview_overlay")
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = morphScale
                    scaleY = morphScale
                    translationY = animatedPullDismissY * 0.72f
                }
                .clip(RoundedCornerShape(morphCornerRadius)),
            color = containerBg
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Soft Ambilight radial halo behind preview content (zero idle GPU ticks; animates only on file change)
                if (visualStyle.eyecandyEnabled) {
                    val isDarkSurface = (isFullScreen && isMediaCanvas) || visualStyle.isDark
                    val topGlowAlpha = if (isDarkSurface) 0.24f else 0.13f
                    val bottomGlowAlpha = if (isDarkSurface) 0.18f else 0.09f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animAmbilightTop.copy(alpha = topGlowAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.28f, size.height * 0.24f),
                                radius = maxOf(size.width, size.height) * 0.78f
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animAmbilightBottom.copy(alpha = bottomGlowAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.76f, size.height * 0.74f),
                                radius = maxOf(size.width, size.height) * 0.74f
                            )
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                ) {
                // Calm top metadata header with Pull-to-Dismiss handle gesture
                AnimatedVisibility(
                    visible = !isFullScreen,
                    enter = fadeIn() + slideInVertically { -it / 2 },
                    exit = fadeOut() + slideOutVertically { -it / 2 }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(file.documentUri) {
                                detectVerticalDragGestures(
                                    onDragStart = { pullDismissY = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        if (dragAmount > 0f || pullDismissY > 0f) {
                                            pullDismissY = (pullDismissY + dragAmount).coerceAtLeast(0f)
                                        }
                                    },
                                    onDragEnd = {
                                        if (pullDismissY > dismissThresholdPx) {
                                            handleSmartDismiss()
                                        }
                                        pullDismissY = 0f
                                    },
                                    onDragCancel = { pullDismissY = 0f }
                                )
                            }
                    ) {
                        // Subtle pull-to-dismiss pill indicator
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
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
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = headerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dateText = remember(file.lastModified) {
                                    previewHeaderDateFormatter.get()?.format(Date(file.lastModified)).orEmpty()
                                }
                                Text(
                                    text = "${file.formattedSize} · ${file.folderLabel} · $dateText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (siblingIndex >= 0 && siblingFiles.size > 1) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${siblingIndex + 1}/${siblingFiles.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Split-Peek Top Pane: Compare pinned file side-by-side (vertically stacked) with active preview
                if (isSplitCompare && canSplitCompare && !isFullScreen) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(0.75f)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("preview_split_compare_pane")
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Sabitli · ${pinnedFile.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { isSplitCompare = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Karşılaştırmayı kapat", modifier = Modifier.size(16.dp))
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                PinnedPreviewBody(
                                    file = pinnedFile,
                                    content = pinnedContent,
                                    onSelectPdfPage = onSelectPinnedPdfPage
                                )
                            }
                        }
                    }
                }

                // Universal sibling-swipeable preview body
                // (Image & PDF handle zoom/page gestures internally and delegate sibling boundaries here;
                // Video, Audio, Text/Code, Archive, Binary, Error get direct universal horizontal swipe.)
                val bodyHandlesHorizontalSwipe = content !is FilePreviewContent.ImageContent &&
                    content !is FilePreviewContent.PdfContent &&
                    (prevSibling != null || nextSibling != null)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(
                            if (bodyHandlesHorizontalSwipe) {
                                Modifier.pointerInput(file.documentUri, prevSibling?.documentUri, nextSibling?.documentUri) {
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            horizontalDragPx = 0f
                                            swipeDetentFired = false
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            val candidate = horizontalDragPx + dragAmount
                                            // Elastic edge damping if there's no sibling in that direction
                                            val damped = when {
                                                candidate > 0f && prevSibling == null -> candidate * 0.22f
                                                candidate < 0f && nextSibling == null -> candidate * 0.22f
                                                else -> candidate
                                            }
                                            horizontalDragPx = damped.coerceIn(-220f, 220f)
                                            val crossed = (horizontalDragPx > swipeThresholdPx && prevSibling != null) ||
                                                (horizontalDragPx < -swipeThresholdPx && nextSibling != null)
                                            if (crossed && !swipeDetentFired) {
                                                swipeDetentFired = true
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (!crossed) {
                                                swipeDetentFired = false
                                            }
                                        },
                                        onDragEnd = {
                                            when {
                                                horizontalDragPx < -swipeThresholdPx && nextSibling != null -> navigateNext()
                                                horizontalDragPx > swipeThresholdPx && prevSibling != null -> navigatePrev()
                                            }
                                            horizontalDragPx = 0f
                                            swipeDetentFired = false
                                        },
                                        onDragCancel = {
                                            horizontalDragPx = 0f
                                            swipeDetentFired = false
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    AnimatedContent(
                        targetState = file.documentUri,
                        transitionSpec = {
                            val dir = if (navDirection >= 0) 1 else -1
                            if (visualStyle.eyecandyEnabled) {
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { dir * it / 2 } + scaleIn(
                                    initialScale = 0.93f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(170))) togetherWith
                                    (slideOutHorizontally(
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    ) { -dir * it / 3 } + scaleOut(
                                        targetScale = 0.90f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    ) + fadeOut(tween(130)))
                            } else {
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { dir * it / 3 } + fadeIn(tween(150))) togetherWith
                                    (slideOutHorizontally(
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    ) { -dir * it / 4 } + fadeOut(tween(110)))
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = animatedHorizontalDrag * 0.42f
                                if (visualStyle.eyecandyEnabled && animatedHorizontalDrag != 0f) {
                                    val dragNorm = (animatedHorizontalDrag / 480f).coerceIn(-1f, 1f)
                                    val absDrag = kotlin.math.abs(dragNorm)
                                    val depthScale = (1f - absDrag * 0.075f).coerceAtLeast(0.91f)
                                    scaleX = depthScale
                                    scaleY = depthScale
                                    rotationY = dragNorm * 8.5f
                                    cameraDistance = 16f * this.density
                                    alpha = (1f - absDrag * 0.16f).coerceAtLeast(0.82f)
                                }
                            },
                        label = "preview_sibling_content"
                    ) { _ ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (content) {
                                is FilePreviewContent.Loading -> {
                                    MorphicShimmerHairline(
                                        modifier = Modifier.align(Alignment.TopCenter),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
                                        modifier = Modifier.align(Alignment.Center)
                                    ) {
                                        Text(
                                            text = "Yükleniyor…",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                is FilePreviewContent.ErrorContent -> {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = content.message,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        FilledTonalButton(onClick = { onOpenExternal(file) }) {
                                            Text("Dış Uygulamada Aç")
                                        }
                                    }
                                }

                                is FilePreviewContent.ImageContent -> {
                                    ZoomableImagePreview(
                                        content = content,
                                        isFullScreen = isFullScreen,
                                        hasPrevSibling = prevSibling != null,
                                        hasNextSibling = nextSibling != null,
                                        onPrevSibling = ::navigatePrev,
                                        onNextSibling = ::navigateNext,
                                        onHorizontalDragChanged = { horizontalDragPx = it },
                                        onPullDismissChanged = { pullDismissY = it },
                                        onSingleTap = onToggleFullScreen,
                                        onSwipeDownDismiss = onClose
                                    )
                                }

                                is FilePreviewContent.PdfContent -> {
                                    ZoomablePdfPreview(
                                        content = content,
                                        hasPrevSibling = prevSibling != null,
                                        hasNextSibling = nextSibling != null,
                                        onPrevSibling = ::navigatePrev,
                                        onNextSibling = ::navigateNext,
                                        onSelectPage = onSelectPdfPage,
                                        onSingleTap = onToggleFullScreen
                                    )
                                }

                                is FilePreviewContent.VideoContent -> {
                                    VideoPreviewPlayer(
                                        content = content,
                                        onSingleTap = onToggleFullScreen,
                                        onPlaybackProgress = { pos, speed, playing ->
                                            liveMediaPositionMs = pos
                                            liveMediaSpeed = speed
                                            liveMediaPlaying = playing
                                        }
                                    )
                                }

                                is FilePreviewContent.AudioContent -> {
                                    AudioPreviewPlayer(
                                        content = content,
                                        onPlaybackProgress = { pos, speed, playing ->
                                            liveMediaPositionMs = pos
                                            liveMediaSpeed = speed
                                            liveMediaPlaying = playing
                                        }
                                    )
                                }

                                is FilePreviewContent.TextCodeContent -> {
                                    ZoomableTextCodePreview(
                                        content = content,
                                        onCopy = { onCopyText(content.text) }
                                    )
                                }

                                is FilePreviewContent.ArchiveContent -> {
                                    ZipArchivePreview(
                                        content = content,
                                        onInspectArchive = onInspectArchive?.let { cb -> { cb(file) } }
                                    )
                                }

                                is FilePreviewContent.BinaryContent -> {
                                    BinaryMetaPreview(
                                        content = content,
                                        onCopyHash = { onCopyText(content.sha256Full) }
                                    )
                                }
                            }
                        }
                    }

                    // Live floating sibling peek pill while horizontally dragging between files
                    val peekingTarget = when {
                        horizontalDragPx > 24f && prevSibling != null -> prevSibling to false
                        horizontalDragPx < -24f && nextSibling != null -> nextSibling to true
                        else -> null
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = peekingTarget != null,
                        enter = fadeIn(tween(100)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp, start = 18.dp, end = 18.dp)
                    ) {
                        peekingTarget?.let { (targetFile, isNext) ->
                            val isArmed = abs(horizontalDragPx) >= swipeThresholdPx
                            Surface(
                                shape = CircleShape,
                                color = if (isArmed) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                                },
                                border = visualStyle.glassSpecularBorder(),
                                tonalElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!isNext) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isArmed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = targetFile.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isArmed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isNext) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isArmed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Thumb-zone floating exit pill during Fullscreen mode (no reaching to top corners!)
                    if (isFullScreen) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f),
                            border = visualStyle.glassSpecularBorder(),
                            tonalElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = onToggleFullScreen,
                                    modifier = Modifier.testTag("preview_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FullscreenExit,
                                        contentDescription = stringResource(R.string.fullscreen_content_desc),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.testTag("preview_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close_content_desc),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom ergonomic thumb-zone dock (Filmstrip Scrub Strip + Pin + Background Play + Brightness Boost + File Actions)
                AnimatedVisibility(
                    visible = !isFullScreen,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (siblingFiles.size > 1 && siblingIndex >= 0) {
                            PreviewFilmstripScrubber(
                                siblings = siblingFiles,
                                currentIndex = siblingIndex,
                                hapticEnabled = hapticEnabled,
                                onSelectSibling = ::navigateToSibling
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PreviewActionChip(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "Geri",
                                tag = "preview_close_button",
                                tint = MaterialTheme.colorScheme.onSurface,
                                onClick = ::handleSmartDismiss
                            )
                            PreviewActionChip(
                                icon = Icons.Default.PushPin,
                                label = "Sabitle",
                                tag = "preview_pin_btn",
                                tint = MaterialTheme.colorScheme.primary,
                                highlighted = pinnedFile?.documentUri == file.documentUri,
                                onClick = {
                                    zarHaptics.stage2Lock()
                                    onPinPreview()
                                }
                            )
                            if (isPlayableMedia && onStartBackgroundPlay != null) {
                                PreviewActionChip(
                                    icon = Icons.Default.Headphones,
                                    label = "Arka Plan",
                                    tag = "preview_bg_play_btn",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    highlighted = true,
                                    onClick = {
                                        zarHaptics.stage2Lock()
                                        onStartBackgroundPlay(file, liveMediaPositionMs, liveMediaSpeed)
                                    }
                                )
                            }
                            if (canSplitCompare) {
                                PreviewActionChip(
                                    icon = Icons.Default.VerticalSplit,
                                    label = if (isSplitCompare) "Tek Ekran" else "Karşılaştır",
                                    tag = "preview_split_compare_btn",
                                    tint = MaterialTheme.colorScheme.primary,
                                    highlighted = isSplitCompare,
                                    onClick = {
                                        zarHaptics.detent()
                                        isSplitCompare = !isSplitCompare
                                    }
                                )
                            }
                            PreviewActionChip(
                                icon = Icons.Default.LightMode,
                                label = if (isBrightnessBoosted) "Max Işık" else "Parlaklık",
                                tag = "preview_brightness_boost_btn",
                                tint = if (isBrightnessBoosted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                                highlighted = isBrightnessBoosted,
                                onClick = {
                                    zarHaptics.tick()
                                    isBrightnessBoosted = !isBrightnessBoosted
                                }
                            )
                            PreviewActionChip(
                                icon = Icons.Default.Fullscreen,
                                label = "Tam Ekran",
                                tag = "preview_fullscreen_button",
                                tint = MaterialTheme.colorScheme.onSurface,
                                onClick = onToggleFullScreen
                            )
                            PreviewActionChip(
                                icon = Icons.Default.WifiTethering,
                                label = "Wi-Fi",
                                tag = "preview_wifi_btn",
                                onClick = { onServeWifi(file) }
                            )
                            PreviewActionChip(
                                icon = Icons.Default.Share,
                                label = "Paylaş",
                                tag = "preview_share_btn",
                                onClick = { onShare(file) }
                            )
                            PreviewActionChip(
                                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                label = "Taşı",
                                tag = "preview_move_btn",
                                onClick = { onRequestMove(file) }
                            )
                            PreviewActionChip(
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                label = "Aç",
                                tag = "preview_open_btn",
                                onClick = { onOpenExternal(file) }
                            )
                            PreviewActionChip(
                                icon = Icons.Default.DeleteOutline,
                                label = "Sil",
                                tag = "preview_delete_btn",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { onDelete(file) }
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun PreviewFilmstripScrubber(
    siblings: List<SafFileItem>,
    currentIndex: Int,
    hapticEnabled: Boolean,
    onSelectSibling: (SafFileItem) -> Unit
) {
    val haptics = rememberZarHaptics(hapticEnabled)
    var stripWidthPx by remember { mutableIntStateOf(1) }
    var scrubbingIndex by remember { mutableIntStateOf(-1) }
    val activeIdx = if (scrubbingIndex in siblings.indices) scrubbingIndex else currentIndex
    val activeFile = siblings.getOrNull(activeIdx)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = scrubbingIndex in siblings.indices && activeFile != null,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(110))
        ) {
            activeFile?.let { f ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Text(
                        text = "${activeIdx + 1}/${siblings.size} · ${f.name}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { stripWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(siblings) {
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            val frac = (start.x / stripWidthPx.toFloat()).coerceIn(0f, 0.999f)
                            val idx = (frac * siblings.size).toInt().coerceIn(0, siblings.lastIndex)
                            scrubbingIndex = idx
                            if (idx != currentIndex) {
                                haptics.tick()
                                onSelectSibling(siblings[idx])
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / stripWidthPx.toFloat()).coerceIn(0f, 0.999f)
                            val idx = (frac * siblings.size).toInt().coerceIn(0, siblings.lastIndex)
                            if (idx != scrubbingIndex) {
                                scrubbingIndex = idx
                                haptics.tick()
                                onSelectSibling(siblings[idx])
                            }
                        },
                        onDragEnd = { scrubbingIndex = -1 },
                        onDragCancel = { scrubbingIndex = -1 }
                    )
                }
                .testTag("preview_filmstrip_scrubber"),
            contentAlignment = Alignment.Center
        ) {
            val fraction = if (siblings.size > 1) {
                activeIdx.toFloat() / siblings.lastIndex.toFloat()
            } else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun PreviewActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ZoomableImagePreview(
    content: FilePreviewContent.ImageContent,
    isFullScreen: Boolean,
    hasPrevSibling: Boolean,
    hasNextSibling: Boolean,
    onPrevSibling: () -> Unit,
    onNextSibling: () -> Unit,
    onHorizontalDragChanged: (Float) -> Unit,
    onPullDismissChanged: (Float) -> Unit,
    onSingleTap: () -> Unit,
    onSwipeDownDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 118.dp.toPx() } }
    val siblingSwipePx = remember(density) { with(density) { 74.dp.toPx() } }

    var targetScale by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var offset by remember(content.file.documentUri) { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember(content.file.documentUri) { mutableFloatStateOf(0f) }
    var showExifCard by remember(content.file.documentUri) { mutableStateOf(false) }
    var dismissDragY by remember(content.file.documentUri) { mutableFloatStateOf(0f) }
    var swipeAccumX by remember(content.file.documentUri) { mutableFloatStateOf(0f) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "img_scale"
    )
    val animatedRotation by animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "img_rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(content.file.documentUri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (zoom != 1f || targetScale > 1.02f) {
                        val newScale = (targetScale * zoom).coerceIn(1f, 5f)
                        targetScale = newScale
                        if (newScale > 1.02f) {
                            val maxPanX = size.width * (newScale - 1f) * 0.55f
                            val maxPanY = size.height * (newScale - 1f) * 0.55f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                y = (offset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                            )
                        } else {
                            offset = Offset.Zero
                        }
                    }
                }
            }
            .pointerInput(content.file.documentUri, hasPrevSibling, hasNextSibling) {
                detectDragGestures(
                    onDragStart = {
                        dismissDragY = 0f
                        swipeAccumX = 0f
                    },
                    onDrag = { _, dragAmount ->
                        if (targetScale <= 1.02f) {
                            swipeAccumX += dragAmount.x
                            val isHorizontal = abs(swipeAccumX) > abs(dismissDragY) * 1.15f
                            if (isHorizontal) {
                                val damped = when {
                                    swipeAccumX > 0f && !hasPrevSibling -> swipeAccumX * 0.22f
                                    swipeAccumX < 0f && !hasNextSibling -> swipeAccumX * 0.22f
                                    else -> swipeAccumX
                                }
                                onHorizontalDragChanged(damped.coerceIn(-220f, 220f))
                            } else if (dragAmount.y > 0f || dismissDragY > 0f) {
                                dismissDragY = (dismissDragY + dragAmount.y).coerceAtLeast(0f)
                                onPullDismissChanged(dismissDragY)
                            }
                        }
                    },
                    onDragEnd = {
                        if (targetScale <= 1.02f) {
                            when {
                                dismissDragY > dismissThresholdPx && dismissDragY > abs(swipeAccumX) -> {
                                    onSwipeDownDismiss()
                                }
                                swipeAccumX < -siblingSwipePx && hasNextSibling -> {
                                    onNextSibling()
                                }
                                swipeAccumX > siblingSwipePx && hasPrevSibling -> {
                                    onPrevSibling()
                                }
                            }
                        }
                        dismissDragY = 0f
                        swipeAccumX = 0f
                        onHorizontalDragChanged(0f)
                        onPullDismissChanged(0f)
                    },
                    onDragCancel = {
                        dismissDragY = 0f
                        swipeAccumX = 0f
                        onHorizontalDragChanged(0f)
                        onPullDismissChanged(0f)
                    }
                )
            }
            .pointerInput(content.file.documentUri) {
                // One-Thumb Zoom: double-tap & hold then drag up/down to smoothly zoom 1x..4.5x!
                var lastTapUpTimeMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val now = System.currentTimeMillis()
                    val isSecondTap = (now - lastTapUpTimeMs) in 40L..340L
                    if (isSecondTap) {
                        var movedForOneThumbZoom = false
                        var lastY = down.position.y
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dy = change.position.y - lastY
                            lastY = change.position.y
                            if (abs(dy) > 3f || movedForOneThumbZoom) {
                                movedForOneThumbZoom = true
                                change.consume()
                                val nextScale = (targetScale + dy * 0.011f).coerceIn(1f, 4.5f)
                                targetScale = nextScale
                                if (nextScale <= 1.02f) offset = Offset.Zero
                            }
                        }
                        if (movedForOneThumbZoom) {
                            lastTapUpTimeMs = 0L
                        } else {
                            lastTapUpTimeMs = System.currentTimeMillis()
                        }
                    } else {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                lastTapUpTimeMs = System.currentTimeMillis()
                                break
                            }
                        }
                    }
                }
            }
            .pointerInput(content.file.documentUri) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (targetScale > 1.2f) {
                            targetScale = 1f
                            offset = Offset.Zero
                        } else {
                            targetScale = 2.6f
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val context = LocalContext.current
        val imageRequest = remember(content.file.documentUri) {
            ImageRequest.Builder(context)
                .data(content.file.documentUri)
                .size(2048, 2048)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = imageRequest,
            contentDescription = content.file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = animatedScale,
                    scaleY = animatedScale,
                    rotationZ = animatedRotation,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )

        // Optional EXIF Inspector card floating cleanly above bottom toolbar
        AnimatedVisibility(
            visible = showExifCard,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 74.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Görsel & EXIF Bilgisi", style = MaterialTheme.typography.titleSmall)
                    val exif = content.exif
                    val resText = if (content.widthPx > 0) "${content.widthPx} × ${content.heightPx} px" else "Bilinmiyor"
                    Text("Çözünürlük: $resText · ${content.file.formattedSize}", style = MaterialTheme.typography.bodySmall)
                    exif.cameraModel?.let { Text("Kamera: $it", style = MaterialTheme.typography.bodySmall) }
                    exif.dateTaken?.let { Text("Çekim: $it", style = MaterialTheme.typography.bodySmall) }
                    val shotParams = listOfNotNull(exif.focalLength, exif.aperture, exif.exposure, exif.iso).joinToString(" · ")
                    if (shotParams.isNotBlank()) {
                        Text(
                            text = shotParams,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!exif.hasAny) {
                        Text(
                            text = "Gömülü EXIF kamera verisi bulunamadı.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bottom thumb-zone Image tools pill (hidden in Fullscreen so it never overlaps the Fullscreen exit pill!)
        if (!isFullScreen) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rotationDegrees += 90f
                        },
                        modifier = Modifier.testTag("preview_rotate_image_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "90 derece döndür", modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = buildString {
                            if (content.widthPx > 0) append("${content.widthPx}×${content.heightPx} · ")
                            append("${String.format(Locale.US, "%.1f", animatedScale)}×")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = { showExifCard = !showExifCard },
                        modifier = Modifier.testTag("preview_exif_info_btn")
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "EXIF ve görsel bilgisi",
                            tint = if (showExifCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomablePdfPreview(
    content: FilePreviewContent.PdfContent,
    hasPrevSibling: Boolean,
    hasNextSibling: Boolean,
    onPrevSibling: () -> Unit,
    onNextSibling: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onSingleTap: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pageSwipePx = remember(density) { with(density) { 74.dp.toPx() } }

    var targetScale by remember(content.file.documentUri, content.currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(content.file.documentUri, content.currentPage) { mutableStateOf(Offset.Zero) }
    var nightInvert by remember { mutableStateOf(false) }
    var swipeAccumX by remember(content.file.documentUri, content.currentPage) { mutableFloatStateOf(0f) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pdf_scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(content.file.documentUri, content.currentPage) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f || targetScale > 1.02f) {
                            val newScale = (targetScale * zoom).coerceIn(1f, 4.5f)
                            targetScale = newScale
                            offset = if (newScale > 1.02f) offset + pan else Offset.Zero
                        }
                    }
                }
                .pointerInput(content.file.documentUri, content.currentPage, content.pageCount, hasPrevSibling, hasNextSibling) {
                    detectDragGestures(
                        onDragStart = { swipeAccumX = 0f },
                        onDrag = { _, dragAmount ->
                            if (targetScale <= 1.02f) swipeAccumX += dragAmount.x
                        },
                        onDragEnd = {
                            if (targetScale <= 1.02f) {
                                when {
                                    swipeAccumX < -pageSwipePx && content.currentPage < content.pageCount - 1 -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPage(content.currentPage + 1)
                                    }
                                    swipeAccumX < -pageSwipePx && content.currentPage >= content.pageCount - 1 && hasNextSibling -> {
                                        onNextSibling()
                                    }
                                    swipeAccumX > pageSwipePx && content.currentPage > 0 -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPage(content.currentPage - 1)
                                    }
                                    swipeAccumX > pageSwipePx && content.currentPage == 0 && hasPrevSibling -> {
                                        onPrevSibling()
                                    }
                                }
                            }
                            swipeAccumX = 0f
                        },
                        onDragCancel = { swipeAccumX = 0f }
                    )
                }
                .pointerInput(content.currentPage) {
                    detectTapGestures(
                        onTap = { onSingleTap() },
                        onDoubleTap = {
                            if (targetScale > 1.2f) {
                                targetScale = 1f
                                offset = Offset.Zero
                            } else {
                                targetScale = 2.2f
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = content.pageBitmap,
                contentDescription = "PDF sayfa ${content.currentPage + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = if (nightInvert) ColorFilter.colorMatrix(INVERT_COLOR_MATRIX) else null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .graphicsLayer(
                        scaleX = animatedScale,
                        scaleY = animatedScale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        }

        // Braun Analog Red-Needle PDF Page Scrubber + Night Reading Pill
        val zarHaptics = rememberZarHaptics(enabled = true)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
            tonalElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (content.pageCount >= 2) {
                    val pageProgress = if (content.pageCount > 1) {
                        content.currentPage.toFloat() / (content.pageCount - 1).toFloat()
                    } else 0f
                    AnalogFrequencyScrubBar(
                        progress = pageProgress,
                        onSeekToFraction = { frac ->
                            val targetPage = (frac * (content.pageCount - 1)).roundToInt()
                                .coerceIn(0, content.pageCount - 1)
                            if (targetPage != content.currentPage) {
                                zarHaptics.tick()
                                onSelectPage(targetPage)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_page_scrubber")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (!nightInvert) zarHaptics.switchOn() else zarHaptics.switchOff()
                            nightInvert = !nightInvert
                        },
                        modifier = Modifier.testTag("pdf_night_mode_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (nightInvert) {
                                BraunIndicatorLed(isOn = true, activeColor = braunSignalOrange(), size = 5.5.dp)
                            }
                            Icon(
                                imageVector = if (nightInvert) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Gece okuma modu",
                                tint = if (nightInvert) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (content.pageCount > 1) {
                        IconButton(
                            onClick = {
                                zarHaptics.tick()
                                onSelectPage(content.currentPage - 1)
                            },
                            enabled = content.currentPage > 0
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki sayfa")
                        }
                        Text(
                            text = "%03d / %03d".format(content.currentPage + 1, content.pageCount),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = {
                                zarHaptics.tick()
                                onSelectPage(content.currentPage + 1)
                            },
                            enabled = content.currentPage < content.pageCount - 1
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki sayfa")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPreviewPlayer(
    content: FilePreviewContent.VideoContent,
    onSingleTap: () -> Unit,
    onPlaybackProgress: (Int, Float, Boolean) -> Unit = { _, _, _ -> }
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(content.file.documentUri) { mutableStateOf(false) }
    var isMuted by remember(content.file.documentUri) { mutableStateOf(false) }
    var isLooping by remember(content.file.documentUri) { mutableStateOf(false) }
    var playbackSpeed by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var positionMs by remember(content.file.documentUri) { mutableIntStateOf(0) }
    var durationMs by remember(content.file.documentUri) { mutableIntStateOf(content.durationMs.toInt().coerceAtLeast(1)) }

    LaunchedEffect(positionMs, playbackSpeed, isPlaying) {
        onPlaybackProgress(positionMs, playbackSpeed, isPlaying)
    }

    DisposableEffect(lifecycleOwner, videoViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                runCatching { videoViewRef?.pause() }
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
        }
    }

    // Battery-friendly progress ticker: runs ONLY while playing AND lifecycle is STARTED
    LaunchedEffect(isPlaying, videoViewRef, lifecycleOwner) {
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isPlaying) {
                val vv = videoViewRef ?: break
                positionMs = runCatching { vv.currentPosition }.getOrDefault(positionMs)
                if (runCatching { !vv.isPlaying }.getOrDefault(false)) {
                    isPlaying = false
                }
                delay(400L)
            }
        }
    }

    fun applySpeed(speed: Float) {
        playbackSpeed = speed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mediaPlayerRef?.let { mp ->
                    mp.playbackParams = PlaybackParams().setSpeed(speed)
                }
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        val vv = videoViewRef ?: return
        val next = (runCatching { vv.currentPosition }.getOrDefault(positionMs) + deltaMs).coerceIn(0, durationMs)
        positionMs = next
        runCatching { vv.seekTo(next) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(content.file.documentUri) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { tapOffset ->
                        if (tapOffset.x < size.width / 2f) seekBy(-10_000) else seekBy(10_000)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        key(content.file.documentUri) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(content.file.documentUri)
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            mp.isLooping = isLooping
                            durationMs = mp.duration.coerceAtLeast(1)
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            if (!isLooping) isPlaying = false
                        }
                        videoViewRef = this
                    }
                },
                onRelease = { view ->
                    runCatching { view.stopPlayback() }
                    if (videoViewRef === view) videoViewRef = null
                    mediaPlayerRef = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (content.resolution.isNotBlank() || content.durationMs > 0L) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Text(
                    text = listOfNotNull(
                        content.resolution.ifBlank { null },
                        formatDuration(content.durationMs).takeIf { content.durationMs > 0L },
                        "${content.bitrateKbps} kbps".takeIf { content.bitrateKbps > 0 }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Ergonomic Thumb-Zone Video Controls Overlay — clean stacked layout that never crowds narrow screens
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Black.copy(alpha = 0.76f),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDuration(positionMs.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                    Text(
                        text = formatDuration(durationMs.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                    onValueChange = { v ->
                        positionMs = v.toInt()
                        runCatching { videoViewRef?.seekTo(positionMs) }
                    },
                    valueRange = 0f..durationMs.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { seekBy(-10_000) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "10 sn geri", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = {
                        val vv = videoViewRef ?: return@IconButton
                        if (isPlaying) {
                            runCatching { vv.pause() }
                            isPlaying = false
                        } else {
                            runCatching { vv.start() }
                            isPlaying = true
                        }
                    }) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = { seekBy(10_000) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "10 sn ileri", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = {
                        isMuted = !isMuted
                        val vol = if (isMuted) 0f else 1f
                        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                    }) {
                        Icon(
                            if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Sesi aç" else "Sessize al",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            val nextSpeed = when (playbackSpeed) {
                                1f -> 1.5f
                                1.5f -> 2f
                                2f -> 0.5f
                                else -> 1f
                            }
                            applySpeed(nextSpeed)
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "${if (playbackSpeed == playbackSpeed.toInt().toFloat()) playbackSpeed.toInt() else playbackSpeed}×",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = {
                        isLooping = !isLooping
                        runCatching { mediaPlayerRef?.isLooping = isLooping }
                    }) {
                        Icon(
                            Icons.Default.Repeat,
                            contentDescription = "Döngü",
                            tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPreviewPlayer(
    content: FilePreviewContent.AudioContent,
    onPlaybackProgress: (Int, Float, Boolean) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPrepared by remember(content.file.documentUri) { mutableStateOf(false) }
    var isPlaying by remember(content.file.documentUri) { mutableStateOf(false) }
    var isLooping by remember(content.file.documentUri) { mutableStateOf(false) }
    var playbackSpeed by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var positionMs by remember(content.file.documentUri) { mutableIntStateOf(0) }
    var durationMs by remember(content.file.documentUri) { mutableIntStateOf(content.durationMs.toInt().coerceAtLeast(1)) }
    var mediaPlayer by remember(content.file.documentUri) { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(positionMs, playbackSpeed, isPlaying) {
        onPlaybackProgress(positionMs, playbackSpeed, isPlaying)
    }

    DisposableEffect(content.file.documentUri, lifecycleOwner) {
        val mp = runCatching {
            MediaPlayer().apply {
                setDataSource(context, content.file.documentUri)
                setOnPreparedListener { prepared ->
                    durationMs = prepared.duration.coerceAtLeast(1)
                    isPrepared = true
                }
                setOnCompletionListener {
                    if (!isLooping) {
                        isPlaying = false
                        positionMs = 0
                    }
                }
                prepareAsync()
            }
        }.getOrNull()
        mediaPlayer = mp

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isPlaying) {
                runCatching { mp?.pause() }
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mp?.stop()
                mp?.release()
            }
            mediaPlayer = null
        }
    }

    // Lifecycle-gated ticker: zero CPU wakeups when backgrounded or paused
    LaunchedEffect(isPlaying, mediaPlayer, lifecycleOwner) {
        if (!isPlaying || mediaPlayer == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isPlaying && mediaPlayer != null) {
                positionMs = runCatching { mediaPlayer?.currentPosition ?: positionMs }.getOrDefault(positionMs)
                if (runCatching { mediaPlayer?.isPlaying != true }.getOrDefault(true)) {
                    isPlaying = false
                }
                delay(450L)
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        if (!isPrepared) return
        val next = (positionMs + deltaMs).coerceIn(0, durationMs)
        positionMs = next
        runCatching { mediaPlayer?.seekTo(next) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.size(144.dp)
        ) {
            val art = content.albumArt
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = content.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = content.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        val subtitle = listOf(content.artist, content.album).filter { it.isNotBlank() }.joinToString(" · ")
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(28.dp))
        Slider(
            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
            onValueChange = { newPos ->
                positionMs = newPos.toInt()
                runCatching { mediaPlayer?.seekTo(positionMs) }
            },
            valueRange = 0f..durationMs.toFloat(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDuration(positionMs.toLong()), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
            Text(formatDuration(durationMs.toLong()), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Surface(
                onClick = {
                    val nextSpeed = when (playbackSpeed) {
                        1f -> 1.25f
                        1.25f -> 1.5f
                        1.5f -> 2f
                        2f -> 0.75f
                        else -> 1f
                    }
                    playbackSpeed = nextSpeed
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && isPrepared) {
                        runCatching {
                            val wasPlaying = isPlaying
                            mediaPlayer?.playbackParams = PlaybackParams().setSpeed(nextSpeed)
                            if (!wasPlaying) mediaPlayer?.pause()
                        }
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                    .testTag("audio_speed_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = "Oynatma hızı", modifier = Modifier.size(15.dp))
                    Text(
                        text = "${if (playbackSpeed == playbackSpeed.toInt().toFloat()) playbackSpeed.toInt() else playbackSpeed}×",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            IconButton(onClick = { seekBy(-10_000) }, enabled = isPrepared) {
                Icon(Icons.Default.Replay10, contentDescription = "10 saniye geri")
            }
            FilledTonalIconButton(
                onClick = {
                    if (!isPrepared) return@FilledTonalIconButton
                    mediaPlayer?.let { mp ->
                        if (isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            mp.start()
                            isPlaying = true
                        }
                    }
                },
                enabled = isPrepared,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = { seekBy(10_000) }, enabled = isPrepared) {
                Icon(Icons.Default.Forward10, contentDescription = "10 saniye ileri")
            }
            IconButton(
                onClick = {
                    isLooping = !isLooping
                    runCatching { mediaPlayer?.isLooping = isLooping }
                },
                modifier = Modifier.testTag("audio_loop_btn")
            ) {
                Icon(
                    Icons.Default.Repeat,
                    contentDescription = "Tekrarla",
                    tint = if (isLooping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ZoomableTextCodePreview(
    content: FilePreviewContent.TextCodeContent,
    onCopy: () -> Unit
) {
    val zarColors = LocalZarColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val hScroll = rememberScrollState()

    var fontSizeSp by remember { mutableFloatStateOf(13.5f) }
    var wordWrap by remember { mutableStateOf(content.isMarkdown || !PreviewSyntaxHighlighter.isCodeExtension(content.file.extension)) }
    var renderMarkdown by remember(content.file.documentUri) { mutableStateOf(content.isMarkdown) }
    var showSearch by remember(content.file.documentUri) { mutableStateOf(false) }
    var searchQuery by remember(content.file.documentUri) { mutableStateOf("") }
    var activeMatchIdx by remember(content.file.documentUri) { mutableIntStateOf(0) }

    val lines = remember(content.text) { content.text.lines() }
    val matchingLineIndices = remember(lines, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else {
            val q = searchQuery.lowercase()
            lines.mapIndexedNotNull { idx, line -> if (line.lowercase().contains(q)) idx else null }
        }
    }

    LaunchedEffect(matchingLineIndices) {
        activeMatchIdx = 0
        matchingLineIndices.firstOrNull()?.let { firstLine ->
            listState.animateScrollToItem(firstLine)
        }
    }

    val keywordColor = zarColors.domainToken
    val stringColor = zarColors.success
    val commentColor = MaterialTheme.colorScheme.outline
    val numberColor = zarColors.pipeToken
    val matchBgColor = MaterialTheme.colorScheme.tertiaryContainer
    val matchFgColor = MaterialTheme.colorScheme.onTertiaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        fontSizeSp = (fontSizeSp * zoom).coerceIn(10f, 26f)
                    }
                }
            }
            .padding(horizontal = 16.dp)
    ) {
        if (content.csvRows.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(hScroll)
                        .padding(12.dp)
                ) {
                    itemsIndexed(content.csvRows) { rowIdx, row ->
                        Row(
                            modifier = Modifier
                                .background(
                                    if (rowIdx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else if (rowIdx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                                    else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(vertical = 6.dp, horizontal = 8.dp)
                        ) {
                            row.forEach { cell ->
                                Text(
                                    text = cell,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    fontWeight = if (rowIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier
                                        .width(128.dp)
                                        .padding(end = 10.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (wordWrap || renderMarkdown) Modifier else Modifier.horizontalScroll(hScroll))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (renderMarkdown) 4.dp else 1.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isCurrentSearchLine = matchingLineIndices.getOrNull(activeMatchIdx) == index
                        if (renderMarkdown) {
                            MarkdownLineView(line = line, baseFontSp = fontSizeSp)
                        } else {
                            val highlighted = remember(line, searchQuery, content.file.extension) {
                                PreviewSyntaxHighlighter.highlightLine(
                                    line = line,
                                    extension = content.file.extension,
                                    searchQuery = searchQuery,
                                    keywordColor = keywordColor,
                                    stringColor = stringColor,
                                    commentColor = commentColor,
                                    numberColor = numberColor,
                                    matchBgColor = matchBgColor,
                                    matchFgColor = matchFgColor
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .then(if (wordWrap) Modifier.fillMaxWidth() else Modifier)
                                    .background(
                                        if (isCurrentSearchLine) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                        else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(vertical = 1.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%4d", index + 1),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = (fontSizeSp - 1f).coerceAtLeast(9.5f).sp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                                Text(
                                    text = highlighted,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = wordWrap
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable Thumb-Zone In-File Search Bar
        AnimatedVisibility(visible = showSearch) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ZarOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    labelText = "Dosya içinde ara...",
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_text_search_input")
                )
                if (matchingLineIndices.isNotEmpty()) {
                    Text(
                        text = "${activeMatchIdx + 1}/${matchingLineIndices.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    IconButton(onClick = {
                        activeMatchIdx = (activeMatchIdx - 1 + matchingLineIndices.size) % matchingLineIndices.size
                        scope.launch { listState.animateScrollToItem(matchingLineIndices[activeMatchIdx]) }
                    }) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Önceki eşleşme", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        activeMatchIdx = (activeMatchIdx + 1) % matchingLineIndices.size
                        scope.launch { listState.animateScrollToItem(matchingLineIndices[activeMatchIdx]) }
                    }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Sonraki eşleşme", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Thumb-zone toolbar: Search + Wrap + Markdown toggle + Font Zoom + Metrics + Copy
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                },
                modifier = Modifier.testTag("preview_toggle_search_btn")
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Dosya içinde ara",
                    tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            if (content.isMarkdown) {
                IconButton(
                    onClick = { renderMarkdown = !renderMarkdown },
                    modifier = Modifier.testTag("preview_toggle_markdown_btn")
                ) {
                    Icon(
                        if (renderMarkdown) Icons.Default.Code else Icons.AutoMirrored.Filled.Article,
                        contentDescription = if (renderMarkdown) "Ham kaynak" else "Markdown görünümü",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = { wordWrap = !wordWrap },
                    modifier = Modifier.testTag("preview_toggle_wrap_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.WrapText,
                        contentDescription = "Satır kaydırma",
                        tint = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(10f) }) {
                Icon(Icons.Default.Remove, contentDescription = "Yazıyı küçült", modifier = Modifier.size(18.dp))
            }
            Text(
                text = "${fontSizeSp.toInt()}sp",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(26f) }) {
                Icon(Icons.Default.Add, contentDescription = "Yazıyı büyüt", modifier = Modifier.size(18.dp))
            }
            Text(
                text = "${content.lineCount} satır",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            FilledTonalButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kopyala")
            }
        }
    }
}

@Composable
private fun MarkdownLineView(line: String, baseFontSp: Float) {
    val trimmed = line.trimStart()
    when {
        trimmed.startsWith("### ") -> Text(
            text = trimmed.removePrefix("### "),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        trimmed.startsWith("## ") -> Text(
            text = trimmed.removePrefix("## "),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        trimmed.startsWith("# ") -> Text(
            text = trimmed.removePrefix("# "),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 6.dp)
        ) {
            Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(
                text = trimmed.drop(2),
                fontSize = baseFontSp.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        trimmed.startsWith("> ") -> Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = trimmed.removePrefix("> "),
                fontSize = baseFontSp.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        trimmed.startsWith("```") -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        else -> Text(
            text = line,
            fontSize = baseFontSp.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ZipArchivePreview(
    content: FilePreviewContent.ArchiveContent,
    onInspectArchive: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Arşiv içeriği · ${content.totalEntries} öğe",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (onInspectArchive != null) {
                    FilledTonalButton(onClick = onInspectArchive) {
                        Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Çıkart")
                    }
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(content.entries) { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!entry.isDirectory) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = SafFileItem.formatBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BinaryMetaPreview(
    content: FilePreviewContent.BinaryContent,
    onCopyHash: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dosya Meta Verileri", style = MaterialTheme.typography.titleMedium)
                Text("MIME: ${content.file.mimeType}", style = MaterialTheme.typography.bodyMedium)
                Text("Boyut: ${content.file.formattedSize}", style = MaterialTheme.typography.bodyMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SHA-256: ${content.sha256Short}…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = onCopyHash) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kopyala")
                    }
                }
            }
        }
        if (content.hexRows.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Başlık Önizleme (Hex | ASCII)", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    content.hexRows.forEach { (hex, ascii) ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hex,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                softWrap = false
                            )
                            Text(
                                text = ascii,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}
