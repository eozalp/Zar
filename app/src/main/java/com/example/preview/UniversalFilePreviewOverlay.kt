package com.example.preview

import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.system.FileCategory
import com.example.system.SafFileItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val previewHeaderDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault())
}

@Composable
fun UniversalFilePreviewOverlay(
    file: SafFileItem,
    content: FilePreviewContent,
    isFullScreen: Boolean,
    onToggleFullScreen: () -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onServeWifi: (SafFileItem) -> Unit,
    onShare: (SafFileItem) -> Unit,
    onOpenExternal: (SafFileItem) -> Unit,
    onRequestMove: (SafFileItem) -> Unit,
    onDelete: (SafFileItem) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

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

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("file_preview_overlay"),
        color = containerBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Calm top metadata header (purely informational — all interactive controls live in bottom thumb zone!)
            if (!isFullScreen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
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
            }

            // Main preview body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (content) {
                    is FilePreviewContent.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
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
                        ZoomableImagePreview(content)
                    }

                    is FilePreviewContent.PdfContent -> {
                        ZoomablePdfPreview(
                            content = content,
                            onSelectPage = onSelectPdfPage
                        )
                    }

                    is FilePreviewContent.VideoContent -> {
                        VideoPreviewPlayer(content)
                    }

                    is FilePreviewContent.AudioContent -> {
                        AudioPreviewPlayer(content)
                    }

                    is FilePreviewContent.TextCodeContent -> {
                        ZoomableTextCodePreview(
                            content = content,
                            onCopy = { onCopyText(content.text) }
                        )
                    }

                    is FilePreviewContent.ArchiveContent -> {
                        ZipArchivePreview(content)
                    }

                    is FilePreviewContent.BinaryContent -> {
                        BinaryMetaPreview(content)
                    }
                }

                // Thumb-zone floating exit pill during Fullscreen mode (no reaching to top corners!)
                if (isFullScreen) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f),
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

            // Bottom ergonomic thumb-zone action bar (Back + Fullscreen + File Actions all within one-thumb reach!)
            if (!isFullScreen) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        onClick = onClose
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
                        icon = Icons.Default.DriveFileMove,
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

@Composable
private fun PreviewActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ZoomableImagePreview(content: FilePreviewContent.ImageContent) {
    var scale by remember(content.file.documentUri) { mutableFloatStateOf(1f) }
    var offset by remember(content.file.documentUri) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(content.file.documentUri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale > 1f) offset + pan else Offset.Zero
                }
            }
            .pointerInput(content.file.documentUri) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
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
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
        if (content.widthPx > 0 || scale > 1.05f) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
            ) {
                Text(
                    text = buildString {
                        if (content.widthPx > 0) append("${content.widthPx}×${content.heightPx}  ·  ")
                        append("${String.format(Locale.US, "%.1f", scale)}×")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ZoomablePdfPreview(
    content: FilePreviewContent.PdfContent,
    onSelectPage: (Int) -> Unit
) {
    var scale by remember(content.currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(content.currentPage) { mutableStateOf(Offset.Zero) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(content.currentPage) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(content.currentPage) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.2f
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        }

        // Page switcher pill
        if (content.pageCount > 1) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = { onSelectPage(content.currentPage - 1) },
                        enabled = content.currentPage > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki sayfa")
                    }
                    Text(
                        text = "${content.currentPage + 1} / ${content.pageCount}",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IconButton(
                        onClick = { onSelectPage(content.currentPage + 1) },
                        enabled = content.currentPage < content.pageCount - 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki sayfa")
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPreviewPlayer(content: FilePreviewContent.VideoContent) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(lifecycleOwner, videoViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                runCatching { videoViewRef?.pause() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoURI(content.file.documentUri)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                    videoViewRef = this
                }
            },
            onRelease = { view ->
                runCatching { view.stopPlayback() }
                if (videoViewRef === view) videoViewRef = null
            },
            modifier = Modifier.fillMaxSize()
        )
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
                        formatDuration(content.durationMs).takeIf { content.durationMs > 0L }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioPreviewPlayer(content: FilePreviewContent.AudioContent) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPrepared by remember(content.file.documentUri) { mutableStateOf(false) }
    var isPlaying by remember(content.file.documentUri) { mutableStateOf(false) }
    var positionMs by remember(content.file.documentUri) { mutableIntStateOf(0) }
    var durationMs by remember(content.file.documentUri) { mutableIntStateOf(content.durationMs.toInt().coerceAtLeast(1)) }
    var mediaPlayer by remember(content.file.documentUri) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(content.file.documentUri, lifecycleOwner) {
        val mp = runCatching {
            MediaPlayer().apply {
                setDataSource(context, content.file.documentUri)
                setOnPreparedListener { prepared ->
                    durationMs = prepared.duration.coerceAtLeast(1)
                    isPrepared = true
                }
                setOnCompletionListener {
                    isPlaying = false
                    positionMs = 0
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

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isPlaying && mediaPlayer != null) {
            positionMs = runCatching { mediaPlayer?.currentPosition ?: positionMs }.getOrDefault(positionMs)
            if (runCatching { mediaPlayer?.isPlaying != true }.getOrDefault(true)) {
                isPlaying = false
            }
            delay(500)
        }
    }

    // Thumb-zone layout: artwork & title rest in upper-center eye zone,
    // while seek slider and play/pause rest comfortably in the lower thumb arc.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = content.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = content.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1.2f))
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
            Text(formatDuration(positionMs.toLong()), style = MaterialTheme.typography.labelSmall)
            Text(formatDuration(durationMs.toLong()), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(16.dp))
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
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ZoomableTextCodePreview(
    content: FilePreviewContent.TextCodeContent,
    onCopy: () -> Unit
) {
    var fontSizeSp by remember { mutableFloatStateOf(13.5f) }
    val hScroll = rememberScrollState()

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
                val lines = remember(content.text) { content.text.lines() }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(hScroll)
                        .padding(14.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        Row {
                            Text(
                                text = String.format(Locale.US, "%3d ", index + 1),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = fontSizeSp.sp,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = fontSizeSp.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Thumb-zone one-handed font zoom & Copy toolbar at the bottom of code preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(10f) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Yazıyı küçült", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${fontSizeSp.toInt()}sp",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(26f) }) {
                    Icon(Icons.Default.Add, contentDescription = "Yazıyı büyüt", modifier = Modifier.size(18.dp))
                }
            }
            FilledTonalButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kopyala")
            }
        }
    }
}

@Composable
private fun ZipArchivePreview(content: FilePreviewContent.ArchiveContent) {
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
                    style = MaterialTheme.typography.titleSmall
                )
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
private fun BinaryMetaPreview(content: FilePreviewContent.BinaryContent) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dosya Meta Verileri", style = MaterialTheme.typography.titleMedium)
                Text("MIME: ${content.file.mimeType}", style = MaterialTheme.typography.bodyMedium)
                Text("Boyut: ${content.file.formattedSize}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "SHA-256 (kısa): ${content.sha256Short}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (content.hexHeader.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Başlık Önizleme (Hex)", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = content.hexHeader,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
