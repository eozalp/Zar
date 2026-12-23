package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.grammar.SmartSearchMatcher
import com.example.system.CustomQuickAction
import com.example.system.FileCategory
import com.example.system.FileThumbnailCache
import com.example.system.FolderEntry
import com.example.system.SafFileItem
import com.example.system.quickActionIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 5-stage graduated left-swipe action ladder for Files & Folders:
 * Drag further left -> Share -> Copy -> Wi-Fi Serve -> Move/Rename -> Delete (requires small-icon permission!).
 */
enum class GraduatedSwipeStage(
    val stepIndex: Int,
    val label: String,
    val isDangerous: Boolean = false
) {
    NONE(0, ""),
    SHARE(1, "Paylaş"),
    COPY(2, "Kopyala"),
    WIFI_SERVE(3, "Wi-Fi"),
    MOVE_OR_RENAME(4, "Taşı / Adlandır"),
    DELETE(5, "Sil", isDangerous = true);

    companion object {
        fun fromLeftDragDp(leftDragDp: Float): GraduatedSwipeStage = when {
            leftDragDp >= 248f -> DELETE
            leftDragDp >= 194f -> MOVE_OR_RENAME
            leftDragDp >= 142f -> WIFI_SERVE
            leftDragDp >= 90f -> COPY
            leftDragDp >= 40f -> SHARE
            else -> NONE
        }
    }
}

private val graduatedDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("d MMM", Locale.getDefault())
}

/**
 * Unified Graduated Left-Swipe Row for Files:
 * - Tap: Preview
 * - Double-Tap: Open External
 * - Hold: Full Action Sheet
 * - Swipe Left (graduated): Paylaş -> Kopyala -> Wi-Fi -> Taşı/Adlandır -> Sil (small-icon ✓/✕ confirmation)
 */
@Composable
fun GraduatedFileRow(
    file: SafFileItem,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    showThumbnails: Boolean = true,
    highlightQuery: String = "",
    highlightEnabled: Boolean = true,
    fileQuickActions: List<CustomQuickAction> = emptyList(),
    onFileCustomAction: ((SafFileItem, CustomQuickAction) -> Unit)? = null,
    onTapPreview: () -> Unit,
    onTapPreviewWithOrigin: ((Float) -> Unit)? = null,
    onDoubleTapOpen: () -> Unit,
    onLongPressMenu: () -> Unit,
    onActionShare: () -> Unit,
    onActionCopy: () -> Unit,
    onActionWifiServe: () -> Unit,
    onActionMoveOrRename: () -> Unit,
    onConfirmedDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    var rowOriginYFraction by remember(file.documentUri) { mutableFloatStateOf(0.5f) }
    val highlightColor = MaterialTheme.colorScheme.primary
    val dateStr = remember(file.lastModified) {
        graduatedDateFormatter.get()?.format(Date(file.lastModified)).orEmpty()
    }
    val thumbKey = "${file.documentUri}|${file.lastModified}"
    val thumbnail by produceState<ImageBitmap?>(
        initialValue = if (showThumbnails) FileThumbnailCache.getCached(thumbKey) else null,
        key1 = thumbKey,
        key2 = showThumbnails
    ) {
        if (showThumbnails && value == null && FileThumbnailCache.supportsThumbnail(file)) {
            value = FileThumbnailCache.loadThumbnail(context, file)
        } else if (!showThumbnails) {
            value = null
        }
    }

    GraduatedSwipeContainer(
        itemKey = file.documentUri.toString(),
        isSelected = isSelected,
        hapticEnabled = hapticEnabled,
        modifier = modifier.onGloballyPositioned { coords ->
            val rootH = hostView.height.toFloat().coerceAtLeast(1f)
            val centerY = coords.positionInRoot().y + coords.size.height * 0.5f
            rowOriginYFraction = (centerY / rootH).coerceIn(0.08f, 0.92f)
        },
        stage4Label = "Taşı / Ad",
        stage4Icon = Icons.AutoMirrored.Filled.DriveFileMove,
        dangerPromptLabel = "Sil?",
        rowTestTag = "file_row_${file.name}",
        onTap = {
            if (onTapPreviewWithOrigin != null) onTapPreviewWithOrigin(rowOriginYFraction)
            else onTapPreview()
        },
        onDoubleTap = onDoubleTapOpen,
        onLongPress = onLongPressMenu,
        onStageTrigger = { stage ->
            when (stage) {
                GraduatedSwipeStage.SHARE -> onActionShare()
                GraduatedSwipeStage.COPY -> onActionCopy()
                GraduatedSwipeStage.WIFI_SERVE -> onActionWifiServe()
                GraduatedSwipeStage.MOVE_OR_RENAME -> onActionMoveOrRename()
                GraduatedSwipeStage.DELETE -> onConfirmedDelete()
                GraduatedSwipeStage.NONE -> Unit
            }
        }
    ) {
        val loadedThumb = thumbnail
        if (loadedThumb != null) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = loadedThumb,
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                if (file.category == FileCategory.VIDEO) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Icon(
                imageVector = graduatedFileIcon(file.category),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        val displayFileName = remember(file.name) { middleEllipsizeFilename(file.name, maxChars = 23) }
        val extBadge = remember(file.name) {
            file.name.substringAfterLast('.', "").uppercase(Locale.US).takeIf { it.length in 1..5 }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = remember(displayFileName, highlightQuery, highlightEnabled, highlightColor) {
                    SmartSearchMatcher.highlightText(displayFileName, highlightQuery, highlightColor, highlightEnabled)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (extBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    ) {
                        Text(
                            text = extBadge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${file.formattedSize} · $dateStr",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onFileCustomAction != null && fileQuickActions.isNotEmpty()) {
            fileQuickActions.take(2).forEach { qa ->
                IconButton(
                    onClick = { onFileCustomAction(file, qa) },
                    modifier = Modifier.testTag("file_qa_${qa.id}")
                ) {
                    Icon(
                        imageVector = quickActionIcon(qa.iconKey),
                        contentDescription = qa.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (isSelected) {
            PhysicalKeycapBadge(
                label = "↵",
                accentColor = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun middleEllipsizeFilename(name: String, maxChars: Int = 28): String {
    if (name.length <= maxChars) return name
    val dotIdx = name.lastIndexOf('.')
    val hasValidExt = dotIdx > 0 && dotIdx < name.lastIndex && (name.length - dotIdx) <= 6
    val tail = if (hasValidExt) {
        val ext = name.substring(dotIdx)
        val stemEnd = name.substring((dotIdx - 4).coerceAtLeast(0), dotIdx)
        "$stemEnd$ext"
    } else {
        name.takeLast(8)
    }
    val headLen = (maxChars - tail.length - 1).coerceAtLeast(6)
    return "${name.take(headLen)}…$tail"
}

/**
 * Unified Graduated Left-Swipe Row for Folders:
 * - Tap: Navigate into folder (keep typing below to search/filter inside!)
 * - Swipe Left (graduated): Paylaş -> Kopyala -> Wi-Fi -> Adlandır -> Sil (small-icon ✓/✕ confirmation)
 */
@Composable
fun GraduatedFolderRow(
    folder: FolderEntry,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    highlightQuery: String = "",
    highlightEnabled: Boolean = true,
    onTapEnter: () -> Unit,
    onActionShare: () -> Unit,
    onActionCopy: () -> Unit,
    onActionWifiServe: () -> Unit,
    onActionRename: () -> Unit,
    onConfirmedDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val highlightColor = MaterialTheme.colorScheme.primary
    GraduatedSwipeContainer(
        itemKey = folder.id,
        isSelected = isSelected,
        hapticEnabled = hapticEnabled,
        modifier = modifier,
        stage4Label = "Adlandır",
        stage4Icon = Icons.Default.Edit,
        dangerPromptLabel = "Klasörü sil?",
        rowTestTag = "folder_row_${folder.name}",
        onTap = onTapEnter,
        onDoubleTap = onTapEnter,
        onLongPress = onActionRename,
        onStageTrigger = { stage ->
            when (stage) {
                GraduatedSwipeStage.SHARE -> onActionShare()
                GraduatedSwipeStage.COPY -> onActionCopy()
                GraduatedSwipeStage.WIFI_SERVE -> onActionWifiServe()
                GraduatedSwipeStage.MOVE_OR_RENAME -> onActionRename()
                GraduatedSwipeStage.DELETE -> onConfirmedDelete()
                GraduatedSwipeStage.NONE -> Unit
            }
        }
    ) {
        Icon(
            imageVector = if (folder.isRemovableSd) Icons.Default.SdStorage else Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = remember(folder.name, highlightQuery, highlightEnabled, highlightColor) {
                    SmartSearchMatcher.highlightText(folder.name, highlightQuery, highlightColor, highlightEnabled)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = if (folder.itemCount >= 0) "${folder.itemCount} öğe" else folder.subtitle
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Klasöre gir",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GraduatedSwipeContainer(
    itemKey: String,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    stage4Label: String,
    stage4Icon: ImageVector,
    dangerPromptLabel: String,
    rowTestTag: String,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onStageTrigger: (GraduatedSwipeStage) -> Unit,
    modifier: Modifier = Modifier,
    rowContent: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var rawDragPx by remember(itemKey) { mutableFloatStateOf(0f) }
    var isDragging by remember(itemKey) { mutableStateOf(false) }
    var lastHapticStage by remember(itemKey) { mutableStateOf(GraduatedSwipeStage.NONE) }
    var pendingDangerConfirm by remember(itemKey) { mutableStateOf(false) }

    val maxDragPx = remember(density) { with(density) { 315.dp.toPx() } }
    val leftDragDp = with(density) { (-rawDragPx).coerceAtLeast(0f).toDp().value }
    val activeStage = if (pendingDangerConfirm) GraduatedSwipeStage.DELETE
    else GraduatedSwipeStage.fromLeftDragDp(leftDragDp)

    val animatedOffsetPx by animateFloatAsState(
        targetValue = if (isDragging) rawDragPx else 0f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.82f),
        label = "graduated_swipe_offset"
    )

    val stageBgTarget = when (activeStage) {
        GraduatedSwipeStage.SHARE -> MaterialTheme.colorScheme.primaryContainer
        GraduatedSwipeStage.COPY -> MaterialTheme.colorScheme.secondaryContainer
        GraduatedSwipeStage.WIFI_SERVE -> MaterialTheme.colorScheme.tertiaryContainer
        GraduatedSwipeStage.MOVE_OR_RENAME -> MaterialTheme.colorScheme.surfaceContainerHighest
        GraduatedSwipeStage.DELETE -> MaterialTheme.colorScheme.errorContainer
        GraduatedSwipeStage.NONE -> MaterialTheme.colorScheme.surfaceContainer
    }
    val stageFgTarget = when (activeStage) {
        GraduatedSwipeStage.SHARE -> MaterialTheme.colorScheme.onPrimaryContainer
        GraduatedSwipeStage.COPY -> MaterialTheme.colorScheme.onSecondaryContainer
        GraduatedSwipeStage.WIFI_SERVE -> MaterialTheme.colorScheme.onTertiaryContainer
        GraduatedSwipeStage.MOVE_OR_RENAME -> MaterialTheme.colorScheme.onSurface
        GraduatedSwipeStage.DELETE -> MaterialTheme.colorScheme.onErrorContainer
        GraduatedSwipeStage.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stageBg by animateColorAsState(stageBgTarget, label = "stage_bg")
    val stageFg by animateColorAsState(stageFgTarget, label = "stage_fg")

    val stageIcon = when (activeStage) {
        GraduatedSwipeStage.SHARE -> Icons.Default.Share
        GraduatedSwipeStage.COPY -> Icons.Default.ContentCopy
        GraduatedSwipeStage.WIFI_SERVE -> Icons.Default.WifiTethering
        GraduatedSwipeStage.MOVE_OR_RENAME -> stage4Icon
        GraduatedSwipeStage.DELETE -> Icons.Default.DeleteOutline
        GraduatedSwipeStage.NONE -> Icons.Default.Share
    }
    val stageLabel = when (activeStage) {
        GraduatedSwipeStage.MOVE_OR_RENAME -> stage4Label
        else -> activeStage.label
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        // Graduated Left-Swipe Reveal Backdrop
        if (animatedOffsetPx < -6f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(stageBg)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 5-dot graduation gauge so user feels exactly which depth they reached
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (dotIdx in 1..5) {
                            val active = activeStage.stepIndex >= dotIdx
                            Box(
                                modifier = Modifier
                                    .size(if (dotIdx == activeStage.stepIndex) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) stageFg else stageFg.copy(alpha = 0.24f)
                                    )
                            )
                        }
                    }
                    if (stageLabel.isNotBlank()) {
                        Text(
                            text = stageLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = stageFg
                        )
                    }
                    Icon(
                        imageVector = stageIcon,
                        contentDescription = stageLabel,
                        tint = stageFg,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Foreground Content Row + Swiss-grid #1 focus rail + Inline Small-Icon Danger Permission
        val visualStyle = LocalZarVisualStyle.current
        val rowAlpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.91f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                .background(
                    when {
                        pendingDangerConfirm -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        isSelected -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = rowAlpha)
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = rowAlpha)
                    }
                )
                .glassGlossSheen(
                    cornerRadius = 18.dp,
                    intensity = if (isSelected) 0.85f else 0.58f
                )
        ) {
            if (isSelected && !pendingDangerConfirm) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 3.dp)
                        .width(3.dp)
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(itemKey, pendingDangerConfirm) {
                    if (pendingDangerConfirm) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            lastHapticStage = GraduatedSwipeStage.NONE
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rawDragPx = (rawDragPx + dragAmount).coerceIn(-maxDragPx, 0f)
                            val dragDp = with(density) { abs(rawDragPx).toDp().value }
                            val currentStage = GraduatedSwipeStage.fromLeftDragDp(dragDp)
                            if (currentStage != lastHapticStage) {
                                lastHapticStage = currentStage
                                if (hapticEnabled && currentStage != GraduatedSwipeStage.NONE) {
                                    haptics.performHapticFeedback(
                                        if (currentStage.isDangerous) HapticFeedbackType.LongPress
                                        else HapticFeedbackType.TextHandleMove
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            val finalDragDp = with(density) { abs(rawDragPx).toDp().value }
                            val finalStage = GraduatedSwipeStage.fromLeftDragDp(finalDragDp)
                            isDragging = false
                            rawDragPx = 0f
                            lastHapticStage = GraduatedSwipeStage.NONE
                            if (finalStage.isDangerous) {
                                // Dangerous action -> ask permission via compact inline small icons!
                                pendingDangerConfirm = true
                            } else if (finalStage != GraduatedSwipeStage.NONE) {
                                onStageTrigger(finalStage)
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            rawDragPx = 0f
                            lastHapticStage = GraduatedSwipeStage.NONE
                        }
                    )
                }
                .combinedClickable(
                    onClick = {
                        if (pendingDangerConfirm) pendingDangerConfirm = false else onTap()
                    },
                    onDoubleClick = {
                        if (!pendingDangerConfirm) {
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDoubleTap()
                        }
                    },
                    onLongClick = {
                        if (!pendingDangerConfirm) {
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag(rowTestTag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            rowContent()

            // Compact Inline Small-Icon Permission Controls for Dangerous Actions (Delete)
            AnimatedVisibility(
                visible = pendingDangerConfirm,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = dangerPromptLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { pendingDangerConfirm = false },
                        modifier = Modifier.testTag("danger_cancel_$itemKey")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "İptal",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            pendingDangerConfirm = false
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onStageTrigger(GraduatedSwipeStage.DELETE)
                        },
                        modifier = Modifier.testTag("danger_confirm_$itemKey")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Silmeyi onayla",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Thumb-zone Folder Navigation Bar: sits right above the Command Capsule while browsing inside a folder.
 * Provides 1-tap Back, interactive breadcrumbs, Paste (if a file/folder was copied), New Folder, and Folder Wi-Fi Serve.
 */
@Composable
fun FolderNavigationBar(
    folderStack: List<FolderEntry>,
    copiedItemLabel: String?,
    onNavigateBack: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onExitToRoot: () -> Unit,
    onPasteCopied: () -> Unit,
    onClearCopied: () -> Unit,
    onCreateSubfolder: () -> Unit,
    onZipCurrentFolder: () -> Unit = {},
    onServeCurrentFolderWifi: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (folderStack.isEmpty()) return
    val zarHaptics = rememberZarHaptics(enabled = true)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_nav_bar")
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        zarHaptics.eject()
                        onNavigateBack()
                    },
                    modifier = Modifier.testTag("folder_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Üst klasöre dön",
                        tint = braunSignalOrange(),
                        modifier = Modifier.size(20.dp)
                    )
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(end = 6.dp)
                ) {
                    item(key = "crumb_root") {
                        Surface(
                            onClick = {
                                zarHaptics.eject()
                                onExitToRoot()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Text(
                                text = "Kök",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    itemsIndexed(folderStack, key = { idx, f -> "${idx}_${f.id}" }) { idx, folder ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.animateItem()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(16.dp)
                            )
                            val isCurrent = idx == folderStack.lastIndex
                            Surface(
                                onClick = { if (!isCurrent) onJumpToIndex(idx) },
                                shape = CircleShape,
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onCreateSubfolder,
                    modifier = Modifier.testTag("folder_new_btn")
                ) {
                    Icon(
                        Icons.Default.CreateNewFolder,
                        contentDescription = "Yeni klasör oluştur",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onZipCurrentFolder,
                    modifier = Modifier.testTag("folder_zip_btn")
                ) {
                    Icon(
                        Icons.Default.FolderZip,
                        contentDescription = "Klasörü ZIP yap ve paylaş",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onServeCurrentFolderWifi,
                    modifier = Modifier.testTag("folder_wifi_btn")
                ) {
                    Icon(
                        Icons.Default.WifiTethering,
                        contentDescription = "Bu klasörü Wi-Fi'a aç",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (copiedItemLabel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onPasteCopied,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("folder_paste_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Buraya Yapıştır: $copiedItemLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onClearCopied) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Kopyalamayı iptal et",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun graduatedFileIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGE -> Icons.Default.Image
    FileCategory.VIDEO -> Icons.Default.Movie
    FileCategory.AUDIO -> Icons.Default.AudioFile
    FileCategory.PDF -> Icons.Default.PictureAsPdf
    FileCategory.TEXT_CODE -> Icons.Default.Code
    FileCategory.ARCHIVE -> Icons.Default.FolderZip
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
}
