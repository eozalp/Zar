package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.grammar.FileSearchEngine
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
 * Compact, high-density Graduated Left-Swipe Row for Files:
 * - Natural full-width filename (no artificial 23-char clipping)
 * - Compact single-line metadata: EXT · Size · Date (plus Folder context in global search)
 * - Tap: Preview · Double-Tap: Open External · Hold: Action Sheet · Swipe Left: 5-stage ladder
 */
@Composable
fun GraduatedFileRow(
    file: SafFileItem,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    showThumbnails: Boolean = true,
    showFolderContext: Boolean = false,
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
    // Plain non-state ref: prevents onGloballyPositioned from triggering Compose recompositions on every scroll frame!
    val rowOriginYRef = remember(file.documentUri) { floatArrayOf(0.5f) }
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
            rowOriginYRef[0] = (centerY / rootH).coerceIn(0.08f, 0.92f)
        },
        stage4Label = "Taşı / Ad",
        stage4Icon = Icons.AutoMirrored.Filled.DriveFileMove,
        dangerPromptLabel = "Sil?",
        rowTestTag = "file_row_${file.name}",
        onTap = {
            if (onTapPreviewWithOrigin != null) onTapPreviewWithOrigin(rowOriginYRef[0])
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
                    .size(32.dp)
                    .clip(RoundedCornerShape(7.dp)),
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
                        color = Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier.size(16.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val badgeTint = fileCategoryBadgeTint(file)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(badgeTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = graduatedFileIcon(file),
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(Modifier.width(9.dp))

        val extBadge = remember(file.extension) {
            file.extension.uppercase(Locale.US).takeIf { it.length in 1..5 }
        }
        val metaSummary = remember(file.formattedSize, dateStr, file.folderLabel, showFolderContext) {
            buildString {
                append(file.formattedSize)
                if (dateStr.isNotBlank()) {
                    append(" · ")
                    append(dateStr)
                }
                if (showFolderContext && file.folderLabel.isNotBlank()) {
                    append(" · ")
                    append(file.folderLabel)
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = remember(file.name, highlightQuery, highlightEnabled, highlightColor) {
                    SmartSearchMatcher.highlightText(file.name, highlightQuery, highlightColor, highlightEnabled)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (extBadge != null) {
                    Text(
                        text = extBadge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        maxLines = 1
                    )
                }
                Text(
                    text = metaSummary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontFeatureSettings = "tnum"
                    ),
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
                        modifier = Modifier.size(17.dp)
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

/**
 * Compact, high-density Graduated Left-Swipe Row for Folders:
 * - Tap: Navigate into folder (active sort & filters are preserved!)
 * - Swipe Left (graduated): Paylaş -> Kopyala -> Wi-Fi -> Adlandır -> Sil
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
    val badgeTint = if (folder.isRemovableSd) braunSignalOrange() else MaterialTheme.colorScheme.tertiary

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
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(badgeTint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (folder.isRemovableSd) Icons.Default.SdStorage else Icons.Default.Folder,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = remember(folder.name, highlightQuery, highlightEnabled, highlightColor) {
                SmartSearchMatcher.highlightText(folder.name, highlightQuery, highlightColor, highlightEnabled)
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        val compactCount = remember(folder.itemCount, folder.subtitle) {
            when {
                folder.itemCount >= 0 -> "${folder.itemCount}"
                folder.subtitle.isNotBlank() -> folder.subtitle
                else -> ""
            }
        }
        if (compactCount.isNotEmpty()) {
            Text(
                text = compactCount,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.width(4.dp))
        }
        if (isSelected) {
            PhysicalKeycapBadge(
                label = "↵",
                accentColor = MaterialTheme.colorScheme.primary
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Klasöre gir",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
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
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(itemKey) { Animatable(0f) }
    var lastHapticStage by remember(itemKey) { mutableStateOf(GraduatedSwipeStage.NONE) }
    var pendingDangerConfirm by remember(itemKey) { mutableStateOf(false) }

    val maxDragPx = remember(density) { with(density) { 276.dp.toPx() } }
    val currentOffsetPx = offsetX.value
    val leftDragDp = with(density) { (-currentOffsetPx).coerceAtLeast(0f).toDp().value }
    val activeStage = if (pendingDangerConfirm) GraduatedSwipeStage.DELETE
    else GraduatedSwipeStage.fromLeftDragDp(leftDragDp)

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
            .clip(RoundedCornerShape(12.dp))
    ) {
        // Graduated Left-Swipe Reveal Backdrop
        if (currentOffsetPx < -6f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(stageBg)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (dotIdx in 1..5) {
                            val active = activeStage.stepIndex >= dotIdx
                            Box(
                                modifier = Modifier
                                    .size(if (dotIdx == activeStage.stepIndex) 6.dp else 4.dp)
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
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = stageFg
                        )
                    }
                    Icon(
                        imageVector = stageIcon,
                        contentDescription = stageLabel,
                        tint = stageFg,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Foreground Content Row — pure GPU graphicsLayer translation (zero layout passes during drag!)
        val visualStyle = LocalZarVisualStyle.current
        val rowAlpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.92f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .background(
                    when {
                        pendingDangerConfirm -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        isSelected -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = rowAlpha)
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = rowAlpha)
                    }
                )
                .glassGlossSheen(
                    cornerRadius = 12.dp,
                    intensity = if (isSelected) 0.78f else 0.45f
                )
        ) {
            if (isSelected && !pendingDangerConfirm) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 2.dp)
                        .width(3.dp)
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pointerInput(itemKey, pendingDangerConfirm) {
                        if (pendingDangerConfirm) return@pointerInput
                        val velocityTracker = VelocityTracker()
                        var rawDragPx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                rawDragPx = offsetX.value
                                velocityTracker.resetTracking()
                                lastHapticStage = GraduatedSwipeStage.NONE
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                rawDragPx = (rawDragPx + dragAmount).coerceAtMost(0f)
                                val damped = ZarKinematics.rubberBandRange(
                                    rawValue = rawDragPx,
                                    minLimit = -maxDragPx,
                                    maxLimit = 0f,
                                    overshootPx = 40f
                                )
                                scope.launch { offsetX.snapTo(damped) }
                                val dragDp = with(density) { abs(damped).toDp().value }
                                val currentStage = GraduatedSwipeStage.fromLeftDragDp(dragDp)
                                if (currentStage != lastHapticStage) {
                                    lastHapticStage = currentStage
                                    if (currentStage != GraduatedSwipeStage.NONE) {
                                        if (currentStage.isDangerous) zarHaptics.stage2Lock()
                                        else zarHaptics.detent()
                                    }
                                }
                            },
                            onDragEnd = {
                                val vx = velocityTracker.calculateVelocity().x.coerceIn(-2200f, 2200f)
                                val finalDragDp = with(density) { abs(offsetX.value).toDp().value }
                                val finalStage = GraduatedSwipeStage.fromLeftDragDp(finalDragDp)
                                rawDragPx = 0f
                                lastHapticStage = GraduatedSwipeStage.NONE
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = vx * 0.30f,
                                        animationSpec = ZarKinematics.weightedReturn()
                                    )
                                }
                                if (finalStage.isDangerous) {
                                    pendingDangerConfirm = true
                                } else if (finalStage != GraduatedSwipeStage.NONE) {
                                    zarHaptics.confirm()
                                    onStageTrigger(finalStage)
                                }
                            },
                            onDragCancel = {
                                rawDragPx = 0f
                                lastHapticStage = GraduatedSwipeStage.NONE
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = ZarKinematics.weightedReturn()
                                    )
                                }
                            }
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            if (pendingDangerConfirm) pendingDangerConfirm = false else onTap()
                        },
                        onDoubleClick = {
                            if (!pendingDangerConfirm) {
                                zarHaptics.tick()
                                onDoubleTap()
                            }
                        },
                        onLongClick = {
                            if (!pendingDangerConfirm) {
                                zarHaptics.detent()
                                onLongPress()
                            }
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag(rowTestTag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowContent()

                AnimatedVisibility(
                    visible = pendingDangerConfirm,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 4.dp)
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
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
                                zarHaptics.confirm()
                                onStageTrigger(GraduatedSwipeStage.DELETE)
                            },
                            modifier = Modifier.testTag("danger_confirm_$itemKey")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Silmeyi onayla",
                                    tint = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun graduatedFileIcon(file: SafFileItem): ImageVector = when {
    FileSearchEngine.isOfficeDocument(file.extension) -> Icons.Default.Description
    else -> when (file.category) {
        FileCategory.IMAGE -> Icons.Default.Image
        FileCategory.VIDEO -> Icons.Default.Movie
        FileCategory.AUDIO -> Icons.Default.AudioFile
        FileCategory.PDF -> Icons.Default.PictureAsPdf
        FileCategory.TEXT_CODE -> Icons.Default.Code
        FileCategory.ARCHIVE -> Icons.Default.FolderZip
        FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

@Composable
private fun fileCategoryBadgeTint(file: SafFileItem): Color = when {
    FileSearchEngine.isOfficeDocument(file.extension) -> MaterialTheme.colorScheme.primary
    else -> when (file.category) {
        FileCategory.IMAGE -> MaterialTheme.colorScheme.primary
        FileCategory.VIDEO -> braunSignalOrange()
        FileCategory.AUDIO -> MaterialTheme.colorScheme.tertiary
        FileCategory.PDF -> MaterialTheme.colorScheme.error
        FileCategory.TEXT_CODE -> MaterialTheme.colorScheme.secondary
        FileCategory.ARCHIVE -> MaterialTheme.colorScheme.tertiary
        FileCategory.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
