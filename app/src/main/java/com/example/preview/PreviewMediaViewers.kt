package com.example.preview

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.ui.components.AnalogFrequencyScrubBar
import com.example.ui.components.BraunIndicatorLed
import com.example.ui.components.ZarKinematics
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.rememberZarHaptics
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private val PDF_INVERT_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

@Composable
internal fun ZoomableImagePreview(
    content: FilePreviewContent.ImageContent,
    isFullScreen: Boolean,
    hapticEnabled: Boolean,
    hasPrevSibling: Boolean,
    hasNextSibling: Boolean,
    onPrevSibling: () -> Unit,
    onNextSibling: () -> Unit,
    onHorizontalDragChanged: (Float) -> Unit,
    onPullDismissChanged: (Float) -> Unit,
    onSingleTap: () -> Unit,
    onSwipeDownDismiss: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 114.dp.toPx() } }
    val siblingSwipePx = remember(density) { with(density) { 72.dp.toPx() } }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var targetScale by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var offset by remember(content.file.documentUri) { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember(content.file.documentUri) { mutableFloatStateOf(0f) }
    var showExifCard by remember(content.file.documentUri) { mutableStateOf(false) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "img_scale"
    )
    val animatedRotation by animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = ZarKinematics.weightedReturn(),
        label = "img_rotation"
    )
    val animatedOffsetX by animateFloatAsState(
        targetValue = offset.x,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "img_offset_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = offset.y,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "img_offset_y"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .previewViewportGestures(
                key = content.file.documentUri,
                getScale = { targetScale },
                getOffset = { offset },
                onTransform = { newScale, newOffset ->
                    targetScale = newScale
                    offset = newOffset
                },
                onPanFling = { velocity ->
                    val projected = ZarKinematics.projectCoastOffset(
                        position = offset,
                        velocityPxPerSec = velocity,
                        friction = 5.4f,
                        maxThrowPx = 540f
                    )
                    offset = PreviewTransformMath.clampPanOffset(
                        offset = projected,
                        scale = targetScale,
                        containerWidth = viewportSize.width.toFloat(),
                        containerHeight = viewportSize.height.toFloat()
                    )
                },
                hasPrev = hasPrevSibling,
                hasNext = hasNextSibling,
                allowPullDismiss = true,
                swipeThresholdPx = siblingSwipePx,
                dismissThresholdPx = dismissThresholdPx,
                onHorizontalDragChanged = onHorizontalDragChanged,
                onPullDismissChanged = onPullDismissChanged,
                onSwipeDetent = { zarHaptics.tick() },
                onSwipePrev = onPrevSibling,
                onSwipeNext = onNextSibling,
                onPullDismiss = onSwipeDownDismiss
            )
            .pointerInput(content.file.documentUri, viewportSize) {
                detectTapGestures(
                    onTap = {
                        if (showExifCard) {
                            showExifCard = false
                        } else {
                            onSingleTap()
                        }
                    },
                    onDoubleTap = { tapOffset ->
                        zarHaptics.tick()
                        val (nextScale, nextOffset) = PreviewTransformMath.doubleTapZoomTarget(
                            tapOffset = tapOffset,
                            containerWidth = viewportSize.width.toFloat(),
                            containerHeight = viewportSize.height.toFloat(),
                            currentScale = targetScale,
                            targetZoom = 2.6f
                        )
                        targetScale = nextScale
                        offset = nextOffset
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val context = LocalContext.current
        val imageData: Any = remember(content.file.documentUri, content.file.localPath) {
            content.file.localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
                ?.takeIf { it.exists() && it.canRead() }
                ?: content.file.documentUri
        }
        val imageRequest = remember(imageData) {
            ImageRequest.Builder(context)
                .data(imageData)
                .size(2048, 2048)
                .crossfade(120)
                .build()
        }
        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = content.file.name,
            contentScale = ContentScale.Fit,
            loading = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            error = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Görsel yüklenemedi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = onOpenExternal) {
                        Text("Dış Uygulamada Aç")
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = animatedScale,
                    scaleY = animatedScale,
                    rotationZ = animatedRotation,
                    translationX = animatedOffsetX,
                    translationY = animatedOffsetY
                )
        )

        // Optional EXIF Inspector card floating cleanly above bottom toolbar
        AnimatedVisibility(
            visible = showExifCard && !isFullScreen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 68.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f),
                tonalElevation = 4.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Görsel & EXIF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val exif = content.exif
                    val resText = if (content.widthPx > 0) "${content.widthPx} × ${content.heightPx} px" else "Bilinmiyor"
                    Text("$resText · ${content.file.formattedSize}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                    exif.cameraModel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    exif.dateTaken?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    val shotParams = listOfNotNull(exif.focalLength, exif.aperture, exif.exposure, exif.iso).joinToString(" · ")
                    if (shotParams.isNotBlank()) {
                        Text(
                            text = shotParams,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = braunSignalOrange()
                        )
                    }
                    if (!exif.hasAny) {
                        Text(
                            text = "Gömülü EXIF kamera verisi yok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Compact thumb-zone Image tools pill (hidden in Fullscreen so it NEVER overlaps the exit pill)
        if (!isFullScreen) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    IconButton(
                        onClick = {
                            zarHaptics.tick()
                            rotationDegrees += 90f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.testTag("preview_rotate_image_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = "90 derece döndür",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    val isZoomed = targetScale > 1.05f
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = isZoomed) {
                                zarHaptics.tick()
                                targetScale = 1f
                                offset = Offset.Zero
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = buildString {
                                if (content.widthPx > 0) append("${content.widthPx}×${content.heightPx} · ")
                                append("${String.format(Locale.US, "%.1f", animatedScale)}×")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (isZoomed) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isZoomed) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            zarHaptics.tick()
                            showExifCard = !showExifCard
                        },
                        modifier = Modifier.testTag("preview_exif_info_btn")
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "EXIF ve görsel bilgisi",
                            tint = if (showExifCard) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ZoomablePdfPreview(
    content: FilePreviewContent.PdfContent,
    isFullScreen: Boolean,
    hapticEnabled: Boolean,
    hasPrevSibling: Boolean,
    hasNextSibling: Boolean,
    onPrevSibling: () -> Unit,
    onNextSibling: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onSingleTap: () -> Unit
) {
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val pageSwipePx = remember(density) { with(density) { 72.dp.toPx() } }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var targetScale by remember(content.file.documentUri, content.currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(content.file.documentUri, content.currentPage) { mutableStateOf(Offset.Zero) }
    var nightInvert by remember { mutableStateOf(false) }
    var showQuickJump by remember(content.file.documentUri) { mutableStateOf(false) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "pdf_scale"
    )
    val animatedOffsetX by animateFloatAsState(
        targetValue = offset.x,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "pdf_offset_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = offset.y,
        animationSpec = ZarKinematics.oiledFlywheel(),
        label = "pdf_offset_y"
    )

    val canSwipePrev = content.currentPage > 0 || hasPrevSibling
    val canSwipeNext = content.currentPage < content.pageCount - 1 || hasNextSibling

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewportSize = it }
                .previewViewportGestures(
                    key = "${content.file.documentUri}|${content.currentPage}",
                    getScale = { targetScale },
                    getOffset = { offset },
                    onTransform = { newScale, newOffset ->
                        targetScale = newScale
                        offset = newOffset
                    },
                    onPanFling = { velocity ->
                        val projected = ZarKinematics.projectCoastOffset(
                            position = offset,
                            velocityPxPerSec = velocity,
                            friction = 5.4f,
                            maxThrowPx = 540f
                        )
                        offset = PreviewTransformMath.clampPanOffset(
                            offset = projected,
                            scale = targetScale,
                            containerWidth = viewportSize.width.toFloat(),
                            containerHeight = viewportSize.height.toFloat()
                        )
                    },
                    hasPrev = canSwipePrev,
                    hasNext = canSwipeNext,
                    allowPullDismiss = false,
                    swipeThresholdPx = pageSwipePx,
                    dismissThresholdPx = 120f,
                    maxScale = 4.5f,
                    onSwipeDetent = { zarHaptics.tick() },
                    onSwipePrev = {
                        if (content.currentPage > 0) {
                            zarHaptics.tick()
                            onSelectPage(content.currentPage - 1)
                        } else if (hasPrevSibling) {
                            onPrevSibling()
                        }
                    },
                    onSwipeNext = {
                        if (content.currentPage < content.pageCount - 1) {
                            zarHaptics.tick()
                            onSelectPage(content.currentPage + 1)
                        } else if (hasNextSibling) {
                            onNextSibling()
                        }
                    }
                )
                .pointerInput(content.currentPage, viewportSize) {
                    detectTapGestures(
                        onTap = {
                            if (showQuickJump) showQuickJump = false else onSingleTap()
                        },
                        onDoubleTap = { tapOffset ->
                            zarHaptics.tick()
                            val (nextScale, nextOffset) = PreviewTransformMath.doubleTapZoomTarget(
                                tapOffset = tapOffset,
                                containerWidth = viewportSize.width.toFloat(),
                                containerHeight = viewportSize.height.toFloat(),
                                currentScale = targetScale,
                                targetZoom = 2.3f
                            )
                            targetScale = nextScale
                            offset = nextOffset
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = content.pageBitmap,
                contentDescription = "PDF sayfa ${content.currentPage + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = if (nightInvert) ColorFilter.colorMatrix(PDF_INVERT_COLOR_MATRIX) else null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .graphicsLayer(
                        scaleX = animatedScale,
                        scaleY = animatedScale,
                        translationX = animatedOffsetX,
                        translationY = animatedOffsetY
                    )
            )
        }

        // Braun Analog Red-Needle PDF Page Scrubber + Night Reading Pill (hidden cleanly in Fullscreen!)
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                tonalElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Quick jump strip for long documents (toggled by tapping page counter)
                    AnimatedVisibility(visible = showQuickJump && content.pageCount > 4) {
                        Row(
                            modifier = Modifier.padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PdfJumpChip("1") { zarHaptics.tick(); onSelectPage(0) }
                            PdfJumpChip("-10") { zarHaptics.tick(); onSelectPage((content.currentPage - 10).coerceAtLeast(0)) }
                            PdfJumpChip("+10") { zarHaptics.tick(); onSelectPage((content.currentPage + 10).coerceAtMost(content.pageCount - 1)) }
                            PdfJumpChip("${content.pageCount}") { zarHaptics.tick(); onSelectPage(content.pageCount - 1) }
                        }
                    }

                    if (content.pageCount >= 2) {
                        val pageProgress = content.currentPage.toFloat() / (content.pageCount - 1).toFloat()
                        AnalogFrequencyScrubBar(
                            progress = pageProgress,
                            hapticEnabled = hapticEnabled,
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
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (nightInvert) {
                                    BraunIndicatorLed(isOn = true, activeColor = braunSignalOrange(), size = 5.dp)
                                }
                                Icon(
                                    imageVector = if (nightInvert) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Gece okuma modu",
                                    tint = if (nightInvert) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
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
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = content.pageCount > 4) {
                                        zarHaptics.tick()
                                        showQuickJump = !showQuickJump
                                    }
                                    .testTag("pdf_page_counter_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "%02d / %02d".format(content.currentPage + 1, content.pageCount),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showQuickJump) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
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
}

@Composable
private fun PdfJumpChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun VideoPreviewPlayer(
    content: FilePreviewContent.VideoContent,
    isFullScreen: Boolean,
    hapticEnabled: Boolean,
    onSingleTap: () -> Unit,
    onOpenExternal: () -> Unit,
    onPlaybackProgress: (Int, Float, Boolean) -> Unit = { _, _, _ -> }
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(content.file.documentUri) { mutableStateOf(false) }
    var isMuted by remember(content.file.documentUri) { mutableStateOf(false) }
    var isLooping by remember(content.file.documentUri) { mutableStateOf(false) }
    var playbackSpeed by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var positionMs by remember(content.file.documentUri) { mutableIntStateOf(0) }
    var durationMs by remember(content.file.documentUri) { mutableIntStateOf(content.durationMs.toInt().coerceAtLeast(1)) }
    var isScrubbing by remember(content.file.documentUri) { mutableStateOf(false) }
    var hasError by remember(content.file.documentUri) { mutableStateOf(false) }
    var seekBadgeText by remember(content.file.documentUri) { mutableStateOf<String?>(null) }

    LaunchedEffect(positionMs, playbackSpeed, isPlaying) {
        onPlaybackProgress(positionMs, playbackSpeed, isPlaying)
    }

    LaunchedEffect(seekBadgeText) {
        if (seekBadgeText != null) {
            delay(650L)
            seekBadgeText = null
        }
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

    // Battery-friendly progress ticker: pauses cleanly while user drags the timeline
    LaunchedEffect(isPlaying, isScrubbing, videoViewRef, lifecycleOwner) {
        if (!isPlaying || isScrubbing) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isPlaying && !isScrubbing) {
                val vv = videoViewRef ?: break
                positionMs = runCatching { vv.currentPosition }.getOrDefault(positionMs)
                if (runCatching { !vv.isPlaying }.getOrDefault(false)) {
                    isPlaying = false
                }
                delay(350L)
            }
        }
    }

    fun applySpeed(speed: Float) {
        playbackSpeed = speed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mediaPlayerRef?.let { mp ->
                    val wasPlaying = isPlaying
                    val params = runCatching { mp.playbackParams }.getOrDefault(PlaybackParams())
                    params.speed = speed
                    mp.playbackParams = params
                    if (!wasPlaying && mp.isPlaying) {
                        mp.pause()
                    }
                }
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        val vv = videoViewRef ?: return
        val base = runCatching { vv.currentPosition }.getOrDefault(positionMs)
        val next = (base + deltaMs).coerceIn(0, durationMs)
        positionMs = next
        runCatching { vv.seekTo(next) }
        zarHaptics.tick()
        seekBadgeText = if (deltaMs < 0) "−10s" else "+10s"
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
        if (hasError) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = "Bu video biçimi dahili oynatıcıda desteklenmiyor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                FilledTonalButton(onClick = onOpenExternal) {
                    Text("Dış Uygulamada Aç")
                }
            }
        } else {
            key(content.file.documentUri) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val localFile = content.file.localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
                                ?.takeIf { it.exists() && it.canRead() }
                            if (localFile != null) {
                                setVideoPath(localFile.absolutePath)
                            } else {
                                setVideoURI(content.file.documentUri)
                            }
                            setOnPreparedListener { mp ->
                                // Pause background audio so two tracks never play simultaneously
                                if (BackgroundMediaEngine.state.value.isPlaying) {
                                    BackgroundMediaEngine.pause()
                                }
                                mediaPlayerRef = mp
                                mp.isLooping = isLooping
                                val vol = if (isMuted) 0f else 1f
                                runCatching { mp.setVolume(vol, vol) }
                                durationMs = mp.duration.coerceAtLeast(1)
                                start()
                                isPlaying = true
                            }
                            setOnCompletionListener {
                                if (!isLooping) isPlaying = false
                            }
                            setOnErrorListener { _, _, _ ->
                                hasError = true
                                isPlaying = false
                                true
                            }
                            videoViewRef = this
                        }
                    },
                    onRelease = { view ->
                        runCatching { view.stopPlayback() }
                        if (videoViewRef === view) videoViewRef = null
                        mediaPlayerRef = null
                    },
                    modifier = Modifier.wrapContentSize()
                )
            }
        }

        // Tactile ±10s double-tap seek indicator
        AnimatedVisibility(
            visible = seekBadgeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = seekBadgeText.orEmpty(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        if (!isFullScreen && !hasError && (content.resolution.isNotBlank() || content.durationMs > 0L)) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = listOfNotNull(
                        content.resolution.ifBlank { null },
                        formatDuration(content.durationMs).takeIf { content.durationMs > 0L },
                        "${content.bitrateKbps} kbps".takeIf { content.bitrateKbps > 0 }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Ergonomic Thumb-Zone Video Controls Overlay — hides cleanly during Fullscreen!
        AnimatedVisibility(
            visible = !isFullScreen && !hasError,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration(positionMs.toLong()),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Text(
                            text = formatDuration(durationMs.toLong()),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color.White.copy(alpha = 0.66f)
                        )
                    }
                    Slider(
                        value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = { v ->
                            isScrubbing = true
                            positionMs = v.toInt()
                        },
                        onValueChangeFinished = {
                            runCatching { videoViewRef?.seekTo(positionMs) }
                            isScrubbing = false
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = braunSignalOrange(),
                            activeTrackColor = braunSignalOrange(),
                            inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = { seekBy(-10_000) }) {
                            Icon(Icons.Default.Replay10, contentDescription = "10 sn geri", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                        IconButton(onClick = {
                            val vv = videoViewRef ?: return@IconButton
                            zarHaptics.tick()
                            if (isPlaying) {
                                runCatching { vv.pause() }
                                isPlaying = false
                            } else {
                                if (BackgroundMediaEngine.state.value.isPlaying) {
                                    BackgroundMediaEngine.pause()
                                }
                                runCatching { vv.start() }
                                isPlaying = true
                            }
                        }) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(onClick = { seekBy(10_000) }) {
                            Icon(Icons.Default.Forward10, contentDescription = "10 sn ileri", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                        IconButton(onClick = {
                            zarHaptics.tick()
                            isMuted = !isMuted
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                        }) {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Sesi aç" else "Sessize al",
                                tint = if (isMuted) braunSignalOrange() else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                zarHaptics.tick()
                                val nextSpeed = when (playbackSpeed) {
                                    1f -> 1.25f
                                    1.25f -> 1.5f
                                    1.5f -> 2f
                                    2f -> 0.5f
                                    else -> 1f
                                }
                                applySpeed(nextSpeed)
                            },
                            shape = CircleShape,
                            color = if (playbackSpeed != 1f) braunSignalOrange().copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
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
                            zarHaptics.tick()
                            isLooping = !isLooping
                            runCatching { mediaPlayerRef?.isLooping = isLooping }
                        }) {
                            Icon(
                                Icons.Default.Repeat,
                                contentDescription = "Döngü",
                                tint = if (isLooping) braunSignalOrange() else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AudioPreviewPlayer(
    content: FilePreviewContent.AudioContent,
    hapticEnabled: Boolean,
    hasPrevSibling: Boolean,
    hasNextSibling: Boolean,
    onPrevSibling: () -> Unit,
    onNextSibling: () -> Unit,
    onOpenExternal: () -> Unit,
    onPlaybackProgress: (Int, Float, Boolean) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    var isPrepared by remember(content.file.documentUri) { mutableStateOf(false) }
    var isPlaying by remember(content.file.documentUri) { mutableStateOf(false) }
    var isLooping by remember(content.file.documentUri) { mutableStateOf(false) }
    var playbackSpeed by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var positionMs by remember(content.file.documentUri) { mutableIntStateOf(0) }
    var durationMs by remember(content.file.documentUri) { mutableIntStateOf(content.durationMs.toInt().coerceAtLeast(1)) }
    var mediaPlayer by remember(content.file.documentUri) { mutableStateOf<MediaPlayer?>(null) }
    var hasError by remember(content.file.documentUri) { mutableStateOf(false) }

    LaunchedEffect(positionMs, playbackSpeed, isPlaying) {
        onPlaybackProgress(positionMs, playbackSpeed, isPlaying)
    }

    DisposableEffect(content.file.documentUri, lifecycleOwner) {
        val mp = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val localFile = content.file.localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
                    ?.takeIf { it.exists() && it.canRead() }
                if (localFile != null) {
                    setDataSource(localFile.absolutePath)
                } else {
                    setDataSource(context, content.file.documentUri)
                }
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
                setOnErrorListener { _, _, _ ->
                    hasError = true
                    isPlaying = false
                    true
                }
                prepareAsync()
            }
        }.getOrNull()
        if (mp == null) hasError = true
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

    LaunchedEffect(isPlaying, mediaPlayer, lifecycleOwner) {
        if (!isPlaying || mediaPlayer == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isPlaying && mediaPlayer != null) {
                positionMs = runCatching { mediaPlayer?.currentPosition ?: positionMs }.getOrDefault(positionMs)
                if (runCatching { mediaPlayer?.isPlaying != true }.getOrDefault(true)) {
                    isPlaying = false
                }
                delay(350L)
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        if (!isPrepared) return
        val next = (positionMs + deltaMs).coerceIn(0, durationMs)
        positionMs = next
        runCatching { mediaPlayer?.seekTo(next) }
        zarHaptics.tick()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.size(136.dp)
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
                        modifier = Modifier.size(50.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = content.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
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

        if (hasError) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Ses dosyası dahili oynatıcıda açılamadı",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onOpenExternal) {
                Text("Dış Uygulamada Aç")
            }
            return
        }

        Spacer(Modifier.height(24.dp))

        // Braun Analog Precision Scrubber (matches the Living Dynamic Island media player!)
        val audioProgress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        AnalogFrequencyScrubBar(
            progress = audioProgress,
            hapticEnabled = hapticEnabled,
            onSeekToFraction = { frac ->
                if (isPrepared) {
                    val target = (frac * durationMs).roundToInt().coerceIn(0, durationMs)
                    positionMs = target
                    runCatching { mediaPlayer?.seekTo(target) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("audio_analog_scrubber")
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                formatDuration(positionMs.toLong()),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                formatDuration(durationMs.toLong()),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    zarHaptics.tick()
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
                color = if (playbackSpeed != 1f) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                    .testTag("audio_speed_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 9.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = "Oynatma hızı", modifier = Modifier.size(14.dp))
                    Text(
                        text = "${if (playbackSpeed == playbackSpeed.toInt().toFloat()) playbackSpeed.toInt() else playbackSpeed}×",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (hasPrevSibling) {
                IconButton(onClick = onPrevSibling) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Önceki dosya")
                }
            }
            IconButton(onClick = { seekBy(-10_000) }, enabled = isPrepared) {
                Icon(Icons.Default.Replay10, contentDescription = "10 saniye geri")
            }
            FilledTonalIconButton(
                onClick = {
                    if (!isPrepared) return@FilledTonalIconButton
                    zarHaptics.tick()
                    mediaPlayer?.let { mp ->
                        if (isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            if (BackgroundMediaEngine.state.value.isPlaying) {
                                BackgroundMediaEngine.pause()
                            }
                            mp.start()
                            isPlaying = true
                        }
                    }
                },
                enabled = isPrepared,
                modifier = Modifier.size(62.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = { seekBy(10_000) }, enabled = isPrepared) {
                Icon(Icons.Default.Forward10, contentDescription = "10 saniye ileri")
            }
            if (hasNextSibling) {
                IconButton(onClick = onNextSibling) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Sonraki dosya")
                }
            }
            IconButton(
                onClick = {
                    zarHaptics.tick()
                    isLooping = !isLooping
                    runCatching { mediaPlayer?.isLooping = isLooping }
                },
                modifier = Modifier.testTag("audio_loop_btn")
            ) {
                Icon(
                    Icons.Default.Repeat,
                    contentDescription = "Tekrarla",
                    tint = if (isLooping) braunSignalOrange() else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}
