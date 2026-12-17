package com.example.ui

import android.app.Activity
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.grammar.CommandDomain
import com.example.system.CapabilityGrantState
import com.example.system.HomeGestureTrigger
import com.example.system.SafFileItem
import com.example.system.WallpaperMode
import com.example.system.ZarCapability
import com.example.ui.components.CalculatorLiveCard
import com.example.ui.components.CommandCapsuleBar
import com.example.ui.components.ContactCommandRow
import com.example.ui.components.FolderNavigationBar
import com.example.ui.components.GraduatedFileRow
import com.example.ui.components.GraduatedFolderRow
import com.example.ui.components.HomeLongPressMenuSheet
import com.example.ui.components.HomeWidgetSection
import com.example.ui.components.InlineFeedbackCardView
import com.example.ui.components.OsCreaturePreviewSheet
import com.example.ui.components.OsCreatureRow
import com.example.ui.components.SmartContextCard
import com.example.ui.components.UniversalMatchRow
import com.example.ui.components.WifiShareLiveCard
import com.example.ui.components.ZarOutlinedTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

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

    val isZeroState = state.inputText.isBlank() &&
        state.feedbackCard == null &&
        !state.wifiSession.isRunning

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

    val customWallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, wp.mode, wp.customImagePath) {
        value = if (wp.mode == WallpaperMode.CUSTOM_PHOTO && !wp.customImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(wp.customImagePath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        } else null
    }

    val batteryPercent = state.telemetry?.batteryPercent

    Box(modifier = Modifier.fillMaxSize()) {
        // Optional Wallpaper Layer (Sade Tuval / Canlı Sistem Duvar Kağıdı / Gradyan / Özel Fotoğraf)
        when (wp.mode) {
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
                        .background(Color.Black.copy(alpha = wp.scrimAlpha))
                )
            }
            WallpaperMode.PRESET_GRADIENT -> {
                val presetBrush = remember(wp.preset) {
                    Brush.verticalGradient(wp.preset.composeColors())
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(presetBrush)
                )
                if (wp.scrimAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = wp.scrimAlpha))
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
                    if (wp.scrimAlpha > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = wp.scrimAlpha))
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 820.dp

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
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
                            HomeWidgetSection(
                                widgets = state.preferences.homeWidgets,
                                widgetController = viewModel.widgetController,
                                batteryPercent = batteryPercent,
                                onDarkWallpaper = wp.mode != WallpaperMode.CLEAN_CANVAS,
                                isEditMode = state.isWidgetEditMode,
                                editingWidgetId = state.editingWidgetId,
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
                        ActiveContentArea(
                            state = state,
                            isZeroState = isZeroState,
                            showWidgetsInline = false,
                            viewModel = viewModel,
                            focusRequester = focusRequester,
                            modifier = Modifier.weight(1f)
                        )
                        CommandCapsuleBar(
                            inputText = state.inputText,
                            prediction = state.prediction,
                            focusRequester = focusRequester,
                            hapticEnabled = state.preferences.hapticFeedback,
                            onInputChange = viewModel::onInputChanged,
                            onChipClick = viewModel::applyTokenChip,
                            onAcceptGhost = viewModel::acceptGhostCompletion,
                            onExecute = viewModel::executePrimary,
                            onClear = viewModel::clearInput,
                            onOpenStudio = viewModel::openStudio
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .align(Alignment.Center)
                ) {
                    // Pure open top canvas — optional widgets (including configurable Clock) live here when added
                    ActiveContentArea(
                        state = state,
                        isZeroState = isZeroState,
                        showWidgetsInline = true,
                        viewModel = viewModel,
                        focusRequester = focusRequester,
                        modifier = Modifier.weight(1f)
                    )

                    CommandCapsuleBar(
                        inputText = state.inputText,
                        prediction = state.prediction,
                        focusRequester = focusRequester,
                        hapticEnabled = state.preferences.hapticFeedback,
                        onInputChange = viewModel::onInputChanged,
                        onChipClick = viewModel::applyTokenChip,
                        onAcceptGhost = viewModel::acceptGhostCompletion,
                        onExecute = viewModel::executePrimary,
                        onClear = viewModel::clearInput,
                        onOpenStudio = viewModel::openStudio
                    )
                }
            }
        }
    }
    }

    // Home Long-Press Quick Customization Sheet (Widgets, Wallpaper, Gestures, SD Storage, Studio)
    if (state.showHomeLongPressMenu) {
        HomeLongPressMenuSheet(
            hasWidgets = state.preferences.homeWidgets.isNotEmpty(),
            isWidgetEditMode = state.isWidgetEditMode,
            onDismiss = viewModel::dismissHomeLongPressMenu,
            onAddWidget = viewModel::openWidgetPicker,
            onToggleWidgetEditMode = viewModel::toggleWidgetEditMode,
            onOpenWallpaper = viewModel::openWallpaperSheet,
            onOpenGestures = viewModel::openStudio,
            onOpenStorageMount = viewModel::openStorageMountSheet,
            onOpenStudio = viewModel::openStudio
        )
    }

    // OS Creature Preview Sheet (Intents, System Settings, App Packages, Contacts)
    state.activeCreaturePreview?.let { creature ->
        OsCreaturePreviewSheet(
            item = creature,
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

    // Hold (Long-Press) Ergonomic Bottom Sheet for Files (most frequent actions closest to thumb)
    state.fileActionMenuTarget?.let { file ->
        FileHoldActionSheet(
            file = file,
            hasMountedFolders = state.mountedFolders.isNotEmpty(),
            onDismiss = viewModel::dismissFileHoldMenu,
            onPreview = { viewModel.openFilePreview(file) },
            onWifiServe = { viewModel.serveSingleFileWifi(file) },
            onShare = { viewModel.dismissFileHoldMenu(); viewModel.shareFile(file) },
            onCopy = { viewModel.dismissFileHoldMenu(); viewModel.copyFileToBuffer(file) },
            onRename = { viewModel.openRenameFileDialog(file) },
            onMove = { viewModel.requestMoveFile(file) },
            onOpenExternal = { viewModel.dismissFileHoldMenu(); viewModel.openFileExternal(file) },
            onDelete = { viewModel.requestDeleteFile(file) }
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
                    .navigationBarsPadding()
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
    showWidgetsInline: Boolean,
    viewModel: ZarViewModel,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val activity = LocalContext.current as? Activity
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 58.dp.toPx() } }
    val hasWallpaperBackdrop = state.preferences.wallpaperConfig.mode != WallpaperMode.CLEAN_CANVAS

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

        Column(
            modifier = modifier
                .fillMaxWidth()
                .pointerInput(
                    state.preferences.gestureConfig,
                    state.preferences.hapticFeedback,
                    state.isWidgetEditMode,
                    activity
                ) {
                    detectTapGestures(
                        onTap = {
                            if (state.isWidgetEditMode) viewModel.exitWidgetEditMode()
                            else runCatching { focusRequester.requestFocus() }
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
                        var lastPositions = mutableMapOf(down.id to down.position)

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
                        }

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
                                    if (avgDy > 0f) triggerGesture(HomeGestureTrigger.SWIPE_DOWN)
                                    else triggerGesture(HomeGestureTrigger.SWIPE_UP)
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 18.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HomeWidgetSection(
                        widgets = widgets,
                        widgetController = viewModel.widgetController,
                        batteryPercent = state.telemetry?.batteryPercent,
                        onDarkWallpaper = hasWallpaperBackdrop,
                        isEditMode = state.isWidgetEditMode,
                        editingWidgetId = state.editingWidgetId,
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
                                alpha = if (hasWallpaperBackdrop) 0.85f else 1f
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
        return
    }

    // PROGRESSIVE DISCLOSURE + THUMB-FIRST ERGONOMICS:
    // reverseLayout = true anchors the MOST RELEVANT item (#0) directly above the Command Capsule
    // so one-handed thumb reach hits the #1 match effortlessly every time.
    val intent = state.commandPlan?.primary
    val listState = rememberLazyListState()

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

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        reverseLayout = true,
        contentPadding = PaddingValues(top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)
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

        // 3. Scenario 1: Universal search — #1 best match sits at the VERY BOTTOM closest to thumb
        if (state.inputText.isNotBlank() && state.universalMatches.isNotEmpty()) {
            val topMatches = state.universalMatches.take(10)
            item(key = "universal_unified_sheet") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        for (idx in topMatches.lastIndex downTo 0) {
                            val match = topMatches[idx]
                            UniversalMatchRow(
                                match = match,
                                isSelected = idx == state.selectedIndex,
                                hardwareToggleStates = state.hardwareToggleStates,
                                hapticEnabled = state.preferences.hapticFeedback,
                                onSelect = { viewModel.launchUniversalMatch(match) },
                                onQuickContactAction = { c, kind -> viewModel.quickContactAction(c, kind) },
                                onAppShortcutClick = viewModel::launchAppShortcut,
                                onHardwareToggle = { id, next -> viewModel.toggleHardwareAction(id, next, activity) },
                                onLongPressPreview = when (match) {
                                    is UniversalMatch.AppMatch -> ({ viewModel.previewApp(match.app) })
                                    is UniversalMatch.ContactMatch -> ({ viewModel.previewContact(match.contact) })
                                    else -> null
                                }
                            )
                            if (idx > 0) {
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

        // 3b. OS Creatures (Android Intents & System Settings) — #1 match sits closest to thumb
        if (state.osCreatureMatches.isNotEmpty()) {
            val topCreatures = state.osCreatureMatches.take(10)
            item(key = "os_creatures_unified_sheet") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("os_creatures_sheet")
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        for (idx in topCreatures.lastIndex downTo 0) {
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
                            if (idx > 0) {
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

        // 4. Scenario 3: Contact action sheet — #1 matching contact sits at the VERY BOTTOM closest to thumb
        if (state.contactActionMatches.isNotEmpty() && intent != null) {
            val activeDomain = when {
                intent.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL) -> intent.domain
                else -> CommandDomain.SMS
            }
            val msgBody = intent.calcResult?.formattedValue ?: intent.messageBody
            val topContacts = state.contactActionMatches.take(8)
            item(key = "contacts_unified_sheet") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        for (idx in topContacts.lastIndex downTo 0) {
                            val contact = topContacts[idx]
                            ContactCommandRow(
                                contact = contact,
                                domain = activeDomain,
                                messagePreview = msgBody,
                                isSelected = idx == state.selectedIndex,
                                onTapContact = { c, phone -> viewModel.executeContactTap(c, phone) },
                                onLongPressPreview = { viewModel.previewContact(contact) }
                            )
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
                // Thumb-zone Folder Navigation Bar (Back + Breadcrumbs + New Folder + Wi-Fi + Paste)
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
                            onTapEnter = { viewModel.enterFolder(folder) },
                            onActionShare = { viewModel.shareFolder(folder) },
                            onActionCopy = { viewModel.copyFolderToBuffer(folder) },
                            onActionWifiServe = { viewModel.serveFolderWifi(folder) },
                            onActionRename = { viewModel.openRenameFolderDialog(folder) },
                            onConfirmedDelete = { viewModel.deleteFolderDirectly(folder) }
                        )
                    }
                }

                // Files with 5-stage graduated left-swipe (Paylaş -> Kopyala -> Wi-Fi -> Taşı/Ad -> Sil with small-icon confirm)
                itemsIndexed(state.fileMatches, key = { _, f -> f.documentUri.toString() }) { idx, file ->
                    GraduatedFileRow(
                        file = file,
                        isSelected = idx == state.selectedIndex,
                        hapticEnabled = state.preferences.hapticFeedback,
                        onTapPreview = { viewModel.openFilePreview(file) },
                        onDoubleTapOpen = { viewModel.openFileExternal(file) },
                        onLongPressMenu = { viewModel.openFileHoldMenu(file) },
                        onActionShare = { viewModel.shareFile(file) },
                        onActionCopy = { viewModel.copyFileToBuffer(file) },
                        onActionWifiServe = { viewModel.serveSingleFileWifi(file) },
                        onActionMoveOrRename = { viewModel.openFileHoldMenu(file) },
                        onConfirmedDelete = { viewModel.deleteFileDirectly(file) }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = viewModel::openStorageMountSheet,
                                modifier = Modifier.testTag("open_sd_storage_bar_btn")
                            ) {
                                Icon(Icons.Default.SdStorage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("SD / Klasör")
                            }
                            if (state.fileMatches.isNotEmpty()) {
                                TextButton(
                                    onClick = viewModel::serveFilteredFilesWifi,
                                    modifier = Modifier.testTag("serve_filtered_wifi_btn")
                                ) {
                                    Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Wi-Fi")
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

        // 6. Inline Feedback Card (Permissions, History, Notes, QR, Telemetry, Help, Status)
        state.feedbackCard?.let { card ->
            item(key = "feedback_card") {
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
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onWifiServe: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${file.formattedSize} · ${file.folderLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            // Destructive & secondary actions higher up (prevent accidental taps),
            // primary frequent actions at the BOTTOM closest to thumb!
            HoldActionRow(Icons.Default.DeleteOutline, "Sil", tint = MaterialTheme.colorScheme.error, onClick = onDelete)
            HoldActionRow(Icons.Default.Edit, "Yeniden Adlandır", onClick = onRename)
            if (hasMountedFolders) {
                HoldActionRow(Icons.Default.DriveFileMove, "Taşı", onClick = onMove)
            }
            HoldActionRow(Icons.Default.ContentCopy, "Kopyala", onClick = onCopy)
            HoldActionRow(Icons.AutoMirrored.Filled.OpenInNew, "Dış Uygulamada Aç", onClick = onOpenExternal)
            HoldActionRow(Icons.Default.Share, "Paylaş", onClick = onShare)
            HoldActionRow(Icons.Default.WifiTethering, "Wi-Fi HTTPS ile Paylaş (QR)", tint = MaterialTheme.colorScheme.primary, onClick = onWifiServe)
            HoldActionRow(Icons.Default.Preview, "Önizle", tint = MaterialTheme.colorScheme.primary, onClick = onPreview)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun HoldActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
        }
    }
}
