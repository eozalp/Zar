package com.example

import android.Manifest
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.preview.UniversalFilePreviewOverlay
import com.example.system.CapabilityGrantState
import com.example.ui.CommandStudioScreen
import com.example.ui.LauncherHomeScreen
import com.example.ui.ZarScreen
import com.example.ui.ZarUiEvent
import com.example.ui.ZarViewModel
import com.example.ui.theme.ZarTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZarAppRoot()
        }
    }
}

@Composable
private fun ZarAppRoot(viewModel: ZarViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto re-audit Android permissions whenever returning from Settings, Role dialog, or SAF picker
    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activity != null) {
                viewModel.onHostResumed(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onContactsPermissionResult(granted, activity) }
    )

    val roleHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { viewModel.refreshPermissions(activity) }
    )

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { viewModel.refreshPermissions(activity) }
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
                ZarUiEvent.LaunchExportJsonPicker -> {
                    exportJsonLauncher.launch("zar-yedek.json")
                }
                ZarUiEvent.LaunchImportJsonPicker -> {
                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            }
        }
    }

    ZarTheme(themeMode = state.preferences.themeMode) {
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
                            runCatching { focusRequester.requestFocus() }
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
            when (state.currentScreen) {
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
            }

            // Full-Screen Zoomable Universal File Previewer Overlay
            state.activePreviewFile?.let { file ->
                UniversalFilePreviewOverlay(
                    file = file,
                    content = state.previewContent,
                    isFullScreen = state.isPreviewFullScreen,
                    onToggleFullScreen = viewModel::togglePreviewFullScreen,
                    onSelectPdfPage = viewModel::selectPdfPage,
                    onServeWifi = viewModel::serveSingleFileWifi,
                    onShare = viewModel::shareFile,
                    onOpenExternal = viewModel::openFileExternal,
                    onRequestMove = viewModel::requestMoveFile,
                    onDelete = viewModel::requestDeleteFile,
                    onCopyText = { viewModel.copyText(it, "İçerik panoya kopyalandı") },
                    onClose = viewModel::closeFilePreview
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
