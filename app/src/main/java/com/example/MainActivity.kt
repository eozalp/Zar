package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.preview.PinnedPreviewOverlay
import com.example.preview.UniversalFilePreviewOverlay
import com.example.system.CapabilityGrantState
import com.example.system.FileThumbnailCache
import com.example.system.WallpaperMode
import com.example.system.ZarCapability
import com.example.ui.CommandStudioScreen
import com.example.ui.CustomWallpaperCache
import com.example.ui.LauncherHomeScreen
import com.example.ui.ZarScreen
import com.example.ui.ZarUiEvent
import com.example.ui.ZarViewModel
import com.example.ui.components.AppDrawerOverlay
import com.example.ui.components.ArchiveExplorerSheet
import com.example.ui.components.GestureActionPickerSheet
import com.example.ui.components.LocalStorageQuickMountSheet
import com.example.ui.components.QuickSketchOverlay
import com.example.ui.components.WallpaperStudioSheet
import com.example.ui.components.WidgetPickerSheet
import com.example.ui.components.rememberZarSmartKeyboardController
import com.example.ui.fidget.BraunFidgetScreen
import com.example.ui.theme.ZarTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    private val homeIntentNonce = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZarAppRoot(homeIntentNonce = homeIntentNonce.intValue)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homeIntentNonce.intValue += 1
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            FileThumbnailCache.clearCache()
            CustomWallpaperCache.clear()
        }
    }
}

@Composable
private fun ZarAppRoot(
    homeIntentNonce: Int = 0,
    viewModel: ZarViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val smartIme = rememberZarSmartKeyboardController()
    val windowInfo = LocalWindowInfo.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var pendingBindWidgetId by remember { mutableIntStateOf(-1) }
    var pendingConfigureWidgetId by remember { mutableIntStateOf(-1) }
    var pendingHomeFocusToken by remember { mutableIntStateOf(0) }

    // Android Home button re-entry while singleTask MainActivity is already alive
    LaunchedEffect(homeIntentNonce) {
        if (homeIntentNonce > 0) {
            viewModel.onHomeButtonPressed()
        }
    }

    // Deterministically hide IME & clear focus whenever leaving Home (Studio / Drawer / Sketch / Preview)
    // so stale focus can NEVER summon the keyboard unexpectedly on Settings or overlays.
    LaunchedEffect(
        state.currentScreen,
        state.showAppDrawer,
        state.showQuickSketch && !state.isQuickSketchMinimized,
        state.activePreviewFile != null,
        state.activeArchiveFile != null
    ) {
        if (state.currentScreen != ZarScreen.HOME ||
            state.showAppDrawer ||
            (state.showQuickSketch && !state.isQuickSketchMinimized) ||
            state.activePreviewFile != null ||
            state.activeArchiveFile != null
        ) {
            pendingHomeFocusToken = 0
            smartIme.hide()
        }
    }

    // Window-focus-aware Home keyboard launcher: waits until the Android Window genuinely has focus
    // and Home is unobstructed, then uses frame-synced ZarSmartKeyboardController.openOn()
    // so InputMethodManager never drops shows due to TextInputSession startup races.
    LaunchedEffect(
        pendingHomeFocusToken,
        windowInfo.isWindowFocused,
        state.currentScreen,
        state.showAppDrawer,
        state.showQuickSketch && !state.isQuickSketchMinimized,
        state.activePreviewFile == null,
        state.activeArchiveFile == null,
        state.isWidgetEditMode
    ) {
        if (pendingHomeFocusToken > 0 &&
            windowInfo.isWindowFocused &&
            state.currentScreen == ZarScreen.HOME &&
            !state.showAppDrawer &&
            !(state.showQuickSketch && !state.isQuickSketchMinimized) &&
            state.activePreviewFile == null &&
            state.activeArchiveFile == null &&
            !state.isWidgetEditMode
        ) {
            delay(40L)
            smartIme.openOn(focusRequester)
            pendingHomeFocusToken = 0
        }
    }

    // Toggle Android Live System Wallpaper transparency flag reactively when user chooses it
    LaunchedEffect(state.preferences.wallpaperConfig.mode, activity) {
        val win = activity?.window ?: return@LaunchedEffect
        if (state.preferences.wallpaperConfig.mode == WallpaperMode.LIVE_SYSTEM_WALLPAPER) {
            win.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            win.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        }
    }

    // Lifecycle observer: manage AppWidgetHost listening (ON_START/ON_STOP), IME focus safety (ON_PAUSE), & permission re-audit (ON_RESUME)
    DisposableEffect(lifecycleOwner, activity, focusManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.widgetController.startListening()
                Lifecycle.Event.ON_PAUSE -> runCatching { focusManager.clearFocus(force = true) }
                Lifecycle.Event.ON_STOP -> viewModel.widgetController.stopListening()
                Lifecycle.Event.ON_RESUME -> if (activity != null) viewModel.onHostResumed(activity)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.widgetController.startListening()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.widgetController.stopListening()
        }
    }

    // Evict transient preview & thumbnail caches when Android signals memory pressure
    DisposableEffect(context, viewModel) {
        val appCtx = context.applicationContext
        val memCallback = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                    viewModel.onTrimMemory()
                    CustomWallpaperCache.clear()
                }
            }
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            @Deprecated("Deprecated in Android API 34")
            override fun onLowMemory() {
                viewModel.onTrimMemory()
                CustomWallpaperCache.clear()
            }
        }
        appCtx.registerComponentCallbacks(memCallback)
        onDispose {
            appCtx.unregisterComponentCallbacks(memCallback)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onContactsPermissionResult(granted, activity) }
    )

    val callPhonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onCallPhonePermissionResult(granted) }
    )

    val roleHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { viewModel.refreshPermissions(activity) }
    )

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { viewModel.refreshPermissions(activity) }
    )

    val widgetBindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingBindWidgetId)
                ?: pendingBindWidgetId
            viewModel.onWidgetBindResult(result.resultCode, id)
            pendingBindWidgetId = -1
        }
    )

    val widgetConfigureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingConfigureWidgetId)
                ?: pendingConfigureWidgetId
            viewModel.onWidgetConfigureResult(result.resultCode, id)
            pendingConfigureWidgetId = -1
        }
    )

    val mountFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let(viewModel::onFolderMounted)
            viewModel.refreshPermissions(activity)
        }
    )

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(viewModel::onExternalFilePicked) }
    )

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(viewModel::onExternalFilePicked) }
    )

    val pickWallpaperPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(viewModel::onWallpaperPhotoPicked) }
    )

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(viewModel::onExportUriSelected) }
    )

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(viewModel::onImportUriSelected) }
    )

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                ZarUiEvent.RequestContactsPermission -> {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
                ZarUiEvent.RequestCallPhonePermission -> {
                    callPhonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                }
                ZarUiEvent.RequestRoleHome -> {
                    val roleIntent = viewModel.createRoleHomeIntent()
                    if (roleIntent != null) {
                        runCatching { roleHomeLauncher.launch(roleIntent) }
                            .onFailure {
                                runCatching { context.startActivity(viewModel.createHomeSettingsIntent()) }
                            }
                    } else {
                        runCatching { context.startActivity(viewModel.createHomeSettingsIntent()) }
                    }
                }
                ZarUiEvent.OpenAppPermissionSettings -> {
                    runCatching { context.startActivity(viewModel.createAppDetailsSettingsIntent()) }
                }
                ZarUiEvent.OpenDndPolicySettings -> {
                    runCatching { context.startActivity(viewModel.createDndPolicySettingsIntent()) }
                }
                ZarUiEvent.RequestAllFilesAccess -> {
                    runCatching { context.startActivity(viewModel.createAllFilesAccessIntent()) }
                        .onFailure {
                            runCatching { context.startActivity(viewModel.createAllFilesAccessFallbackIntent()) }
                        }
                }
                ZarUiEvent.RequestDeviceAdminLock -> {
                    runCatching { deviceAdminLauncher.launch(viewModel.createDeviceAdminLockIntent()) }
                        .onFailure {
                            runCatching { context.startActivity(viewModel.createAppDetailsSettingsIntent()) }
                        }
                }
                ZarUiEvent.RequestWriteSettings -> {
                    runCatching { context.startActivity(viewModel.createWriteSettingsIntent()) }
                        .onFailure {
                            runCatching { context.startActivity(viewModel.createAppDetailsSettingsIntent()) }
                        }
                }
                ZarUiEvent.LaunchMountFolderPicker -> {
                    mountFolderLauncher.launch(null)
                }
                ZarUiEvent.LaunchFilePicker -> {
                    pickFileLauncher.launch(arrayOf("*/*"))
                }
                ZarUiEvent.LaunchPhotoPicker -> {
                    pickPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                ZarUiEvent.LaunchWallpaperPhotoPicker -> {
                    pickWallpaperPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                ZarUiEvent.LaunchExportJsonPicker -> {
                    exportJsonLauncher.launch("zar-yedek.json")
                }
                ZarUiEvent.LaunchImportJsonPicker -> {
                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
                ZarUiEvent.FocusCommandCapsule -> {
                    pendingHomeFocusToken += 1
                }
                is ZarUiEvent.LaunchWidgetBind -> {
                    pendingBindWidgetId = event.appWidgetId
                    runCatching { widgetBindLauncher.launch(event.bindIntent) }
                        .onFailure { viewModel.onWidgetBindResult(Activity.RESULT_CANCELED, event.appWidgetId) }
                }
                is ZarUiEvent.LaunchWidgetConfigure -> {
                    val info = viewModel.widgetController.getProviderInfo(event.appWidgetId)
                    val cfg = info?.configure
                    if (cfg != null) {
                        pendingConfigureWidgetId = event.appWidgetId
                        val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                            component = cfg
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, event.appWidgetId)
                        }
                        runCatching { widgetConfigureLauncher.launch(cfgIntent) }
                            .onFailure { viewModel.onWidgetConfigureResult(Activity.RESULT_OK, event.appWidgetId) }
                    } else {
                        viewModel.onWidgetConfigureResult(Activity.RESULT_OK, event.appWidgetId)
                    }
                }
            }
        }
    }

    ZarTheme(
        themeMode = state.preferences.themeMode,
        dynamicColorEnabled = state.preferences.dynamicColorEnabled,
        translucentSurfaces = state.preferences.translucentSurfaces,
        frostedGlassBlurEnabled = state.preferences.frostedGlassBlurEnabled,
        springAnimationsEnabled = state.preferences.springAnimationsEnabled,
        eyecandyEnabled = state.preferences.eyecandyEffectsEnabled,
        isWallpaperBackdrop = state.preferences.wallpaperConfig.mode != WallpaperMode.CLEAN_CANVAS
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        keyEvent.key == Key.Escape -> {
                            viewModel.handleEscape()
                            true
                        }
                        keyEvent.key == Key.Tab -> {
                            viewModel.acceptGhostCompletion()
                        }
                        keyEvent.key == Key.DirectionDown -> {
                            viewModel.moveSelection(-1)
                            true
                        }
                        keyEvent.key == Key.DirectionUp -> {
                            viewModel.moveSelection(+1)
                            true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Comma -> {
                            if (state.currentScreen == ZarScreen.STUDIO) viewModel.closeStudio()
                            else viewModel.openStudio()
                            true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.K -> {
                            smartIme.openOn(focusRequester)
                            true
                        }
                        keyEvent.isAltPressed -> {
                            val slot = when (keyEvent.key) {
                                Key.One -> 0
                                Key.Two -> 1
                                Key.Three -> 2
                                Key.Four -> 3
                                Key.Five -> 4
                                Key.Six -> 5
                                Key.Seven -> 6
                                Key.Eight -> 7
                                Key.Nine -> 8
                                else -> -1
                            }
                            if (slot >= 0) {
                                viewModel.executePinnedSlot(slot)
                                true
                            } else false
                        }
                        else -> false
                    }
                }
        ) {
            val useSpring = state.preferences.springAnimationsEnabled
            AnimatedContent(
                targetState = state.currentScreen,
                transitionSpec = {
                    if (!useSpring) {
                        fadeIn(tween(90)) togetherWith fadeOut(tween(90))
                    } else if (targetState == ZarScreen.FIDGET) {
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) { -it / 4 } + fadeOut(tween(150)))
                    } else if (initialState == ZarScreen.FIDGET && targetState == ZarScreen.HOME) {
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { -it / 4 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) { it } + fadeOut(tween(150)))
                    } else if (targetState == ZarScreen.STUDIO) {
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it / 5 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) { -it / 8 } + fadeOut(tween(140)))
                    } else {
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { -it / 5 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) { it / 8 } + fadeOut(tween(140)))
                    }
                },
                label = "zar_screen_transition"
            ) { screen ->
                when (screen) {
                    ZarScreen.HOME -> {
                        LauncherHomeScreen(
                            state = state,
                            focusRequester = focusRequester,
                            viewModel = viewModel
                        )
                    }
                    ZarScreen.STUDIO -> {
                        CommandStudioScreen(
                            state = state,
                            viewModel = viewModel
                        )
                    }
                    ZarScreen.FIDGET -> {
                        BraunFidgetScreen(
                            initialHapticEnabled = state.preferences.hapticFeedback,
                            initialSoundEnabled = state.preferences.tactileSoundEnabled,
                            onClose = viewModel::closeFidget
                        )
                    }
                }
            }

            // Optional A–Z Quick App Drawer Overlay (triggered by gesture or Home menu; zero Home clutter)
            AnimatedVisibility(
                visible = state.showAppDrawer,
                enter = if (useSpring) {
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 6 } + fadeIn(tween(160))
                } else fadeIn(tween(100)),
                exit = if (useSpring) {
                    slideOutVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) { it / 8 } + fadeOut(tween(130))
                } else fadeOut(tween(100))
            ) {
                AppDrawerOverlay(
                    apps = state.allInstalledApps,
                    fuzzyEnabled = state.preferences.fuzzySearchEnabled,
                    highlightEnabled = state.preferences.highlightMatchText,
                    hapticEnabled = state.preferences.hapticFeedback,
                    leftHandedMode = state.preferences.leftHandedMode,
                    onLaunchApp = { app ->
                        viewModel.dismissAppDrawer()
                        viewModel.launchApp(app)
                    },
                    onPreviewApp = { app ->
                        viewModel.dismissAppDrawer()
                        viewModel.previewApp(app)
                    },
                    onDismiss = viewModel::dismissAppDrawer
                )
            }

            // Full-Screen Quick Sketch Pad Overlay with Ink-to-Pill minimize (.çiz / Home Gesture / Home Menu)
            AnimatedVisibility(
                visible = state.showQuickSketch,
                enter = if (useSpring) {
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 5 } + fadeIn(tween(170))
                } else fadeIn(tween(100)),
                exit = if (useSpring) {
                    slideOutVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) { it / 6 } + fadeOut(tween(130))
                } else fadeOut(tween(100))
            ) {
                QuickSketchOverlay(
                    isMinimized = state.isQuickSketchMinimized,
                    onMinimize = viewModel::minimizeQuickSketch,
                    onRestore = viewModel::restoreQuickSketch,
                    onStatusMessage = viewModel::reportStatusFromOverlay,
                    onDismiss = viewModel::dismissQuickSketch
                )
            }

            // Archive Explorer Modal Sheet (peek & extract .zip / .jar / .apk / .epub / .cbz)
            state.activeArchiveFile?.let { archiveFile ->
                ArchiveExplorerSheet(
                    archiveFile = archiveFile,
                    entries = state.archiveEntries,
                    isLoading = state.isLoadingArchive,
                    onExtractEntry = viewModel::extractArchiveEntry,
                    onExtractAll = viewModel::extractAllArchive,
                    onShareArchive = {
                        viewModel.dismissArchiveExplorer()
                        viewModel.shareFile(archiveFile)
                    },
                    onDismiss = viewModel::dismissArchiveExplorer
                )
            }

            // Full-Screen Zoomable Universal File Previewer Overlay with elastic scale+fade continuity
            var lastPreviewFile by remember { mutableStateOf<com.example.system.SafFileItem?>(null) }
            if (state.activePreviewFile != null) {
                lastPreviewFile = state.activePreviewFile
            }
            val previewOrigin = TransformOrigin(0.5f, state.previewOriginYFraction.coerceIn(0.08f, 0.92f))
            AnimatedVisibility(
                visible = state.activePreviewFile != null,
                enter = if (useSpring) {
                    scaleIn(
                        initialScale = if (state.preferences.eyecandyEffectsEnabled) 0.78f else 0.92f,
                        transformOrigin = previewOrigin,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(170))
                } else fadeIn(tween(90)),
                exit = if (useSpring) {
                    scaleOut(
                        targetScale = if (state.preferences.eyecandyEffectsEnabled) 0.84f else 0.94f,
                        transformOrigin = previewOrigin,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut(tween(140))
                } else fadeOut(tween(90))
            ) {
                val file = state.activePreviewFile ?: lastPreviewFile
                if (file != null) {
                    UniversalFilePreviewOverlay(
                        file = file,
                        content = state.previewContent,
                        isFullScreen = state.isPreviewFullScreen,
                        siblingFiles = state.previewSiblings,
                        pinnedFile = state.pinnedPreviewFile,
                        pinnedContent = state.pinnedPreviewContent,
                        hapticEnabled = state.preferences.hapticFeedback,
                        onNavigateSibling = viewModel::openSiblingPreview,
                        onPinPreview = viewModel::pinActivePreview,
                        onSelectPinnedPdfPage = viewModel::selectPinnedPdfPage,
                        onStartBackgroundPlay = { targetFile, posMs, speed ->
                            viewModel.startBackgroundMedia(targetFile, posMs, speed, closePreview = true)
                        },
                        onToggleFullScreen = viewModel::togglePreviewFullScreen,
                        onSelectPdfPage = viewModel::selectPdfPage,
                        onServeWifi = viewModel::serveSingleFileWifi,
                        onShare = viewModel::shareFile,
                        onOpenExternal = viewModel::openFileExternal,
                        onInspectArchive = { archive ->
                            viewModel.closeFilePreview()
                            viewModel.openArchiveExplorer(archive)
                        },
                        onRequestMove = viewModel::requestMoveFile,
                        onDelete = viewModel::requestDeleteFile,
                        onCopyText = { viewModel.copyText(it, "İçerik panoya kopyalandı") },
                        onClose = viewModel::closeFilePreview
                    )
                }
            }

            // Floating Ghost-Glass Pinned Preview PiP (draggable + edge-dockable while using Zar)
            val pinnedFile = state.pinnedPreviewFile
            val pinnedContent = state.pinnedPreviewContent
            if (pinnedFile != null &&
                pinnedContent != null &&
                state.activePreviewFile == null &&
                !state.showAppDrawer &&
                !(state.showQuickSketch && !state.isQuickSketchMinimized)
            ) {
                PinnedPreviewOverlay(
                    file = pinnedFile,
                    content = pinnedContent,
                    hapticEnabled = state.preferences.hapticFeedback,
                    onSelectPdfPage = viewModel::selectPinnedPdfPage,
                    onExpand = viewModel::restorePinnedPreview,
                    onUnpin = viewModel::unpinPreview
                )
            }

            // Shared Customization Modals (reachable from both Home and Studio)
            state.editingGestureTrigger?.let { trigger ->
                GestureActionPickerSheet(
                    trigger = trigger,
                    currentBinding = state.preferences.gestureConfig.bindingFor(trigger),
                    onDismiss = viewModel::dismissGestureEditor,
                    onSelectBinding = { binding -> viewModel.setGestureBinding(trigger, binding, activity) }
                )
            }

            if (state.showWidgetPickerSheet) {
                WidgetPickerSheet(
                    availableWidgets = state.availableWidgets,
                    onDismiss = viewModel::dismissWidgetPicker,
                    onSelectWidget = viewModel::requestAddWidget
                )
            }

            if (state.showWallpaperSheet) {
                WallpaperStudioSheet(
                    config = state.preferences.wallpaperConfig,
                    onDismiss = viewModel::dismissWallpaperSheet,
                    onSelectMode = viewModel::setWallpaperMode,
                    onSelectPreset = viewModel::setWallpaperPreset,
                    onScrimChange = viewModel::setWallpaperScrim,
                    onPickGalleryPhoto = viewModel::triggerPickWallpaperPhoto,
                    onApplyToSystemWallpaper = viewModel::applyWallpaperToSystem,
                    onOpenSystemWallpaperChooser = viewModel::openSystemWallpaperChooser
                )
            }

            if (state.showStorageMountSheet) {
                val mountedUris = remember(state.mountedFolders) { state.mountedFolders.map { it.uri }.toSet() }
                LocalStorageQuickMountSheet(
                    hasAllFilesAccess = state.hasAllFilesAccess,
                    mountedUris = mountedUris,
                    quickOptions = state.storageMountOptions,
                    onDismiss = viewModel::dismissStorageMountSheet,
                    onRequestAllFilesAccess = { viewModel.requestCapability(ZarCapability.ALL_FILES_STORAGE, activity) },
                    onMountLocalOption = viewModel::mountLocalStorageOption,
                    onLaunchSafFolderPicker = viewModel::triggerMountFolder
                )
            }

            // Rationale / Settings Redirect Dialog for Android Permissions
            state.pendingPermissionDialog?.let { permItem ->
                val isSettingsRedirect = permItem.state == CapabilityGrantState.PERMANENTLY_DENIED ||
                    permItem.state == CapabilityGrantState.SETTINGS_REQUIRED
                AlertDialog(
                    onDismissRequest = viewModel::dismissPermissionDialog,
                    title = { Text(permItem.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = permItem.rationale,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (permItem.state == CapabilityGrantState.PERMANENTLY_DENIED) {
                                Text(
                                    text = "Bu izin daha önce kalıcı olarak reddedildiği için Android Uygulama Ayarları → İzinler ekranından etkinleştirmeniz gerekir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = viewModel::confirmPermissionDialog) {
                            Text(if (isSettingsRedirect) "Ayarları Aç" else "İzin Ver")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissPermissionDialog) {
                            Text("Şimdi Değil")
                        }
                    }
                )
            }
        }
    }
}
