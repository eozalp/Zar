package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.ui.components.BraunSlideSwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.app.Activity
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.grammar.BangEngine
import com.example.grammar.UserGrammarEngine
import android.provider.Settings
import com.example.system.DigitalWellbeingMonitor
import com.example.system.HomeGestureTrigger
import com.example.system.QuickActionTarget
import com.example.system.ZarAccessibilityBridge
import com.example.system.ZarCapability
import com.example.system.ZarEdgeWheelService
import com.example.system.quickActionIcon
import com.example.ui.components.FocusParkingNode
import com.example.ui.components.PermissionCapabilityRow
import com.example.ui.components.StudioLivePreviewCard
import com.example.ui.components.ZarOutlinedTextField
import com.example.ui.components.glassGlossSheen
import com.example.ui.components.isSoftKeyboardOpen
import com.example.ui.components.rememberDismissImeOnScrollConnection
import com.example.ui.components.rememberZarSmartKeyboardController
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle
import com.example.ui.theme.ZarThemeMode

private enum class StudioWorkshopTab(val label: String) {
    APPEARANCE("Görünüm"),
    ERGONOMICS("Ergonomi"),
    COMMANDS("Komutlar"),
    SYSTEM("Sistem")
}

@Composable
fun CommandStudioScreen(
    state: ZarUiState,
    viewModel: ZarViewModel
) {
    BackHandler(onBack = viewModel::closeStudio)

    val activity = LocalContext.current as? Activity
    var newTrigger by remember { mutableStateOf("") }
    var newExpansion by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newPinned by remember { mutableStateOf(true) }

    var snipTrigger by remember { mutableStateOf("") }
    var snipTitle by remember { mutableStateOf("") }
    var snipContent by remember { mutableStateOf("") }

    var bangTrigger by remember { mutableStateOf("") }
    var bangLabel by remember { mutableStateOf("") }
    var bangUrl by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(StudioWorkshopTab.APPEARANCE) }
    var isPreviewCollapsed by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val parkFocusRequester = remember { FocusRequester() }
    val smartIme = rememberZarSmartKeyboardController()
    val imeInsets = WindowInsets.ime
    val navBarInsets = WindowInsets.navigationBars
    val isImeVisible = imeInsets.isSoftKeyboardOpen(navBarInsets, density)
    val listState = rememberLazyListState()
    val dismissImeScroll = rememberDismissImeOnScrollConnection()

    // Guarantee Studio NEVER inherits stale focus or auto-focuses an OutlinedTextField on entry or tab switch
    LaunchedEffect(Unit) {
        smartIme.hide(parkOn = parkFocusRequester)
    }
    LaunchedEffect(activeTab) {
        smartIme.hide(parkOn = parkFocusRequester)
        listState.scrollToItem(0)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        FocusParkingNode(parkFocusRequester)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(imeInsets.union(navBarInsets))
        ) {
            // Opaque top chrome (header + full-width 4-segment tabs + collapsible live preview)
            // Clips cleanly with hairline bottom divider so scrolled cards NEVER bleed behind rounded corners.
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = stringResource(R.string.studio_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${state.installedAppCount} uygulama · ${state.contactCount} kişi · ${state.indexedFileCount} dosya",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Full-width 4-Segment Workshop Bar (all 4 tabs visible, zero truncation)
                        StudioSegmentedTabBar(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it },
                            modifier = Modifier.testTag("studio_workshop_tabs")
                        )
                    }

                    // Collapsible Live Home Screen Preview while tuning Görünüm or Ergonomi
                    val showPreview = (activeTab == StudioWorkshopTab.APPEARANCE || activeTab == StudioWorkshopTab.ERGONOMICS)
                    AnimatedVisibility(
                        visible = showPreview,
                        enter = if (state.preferences.springAnimationsEnabled) {
                            expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(tween(150))
                        } else fadeIn(tween(80)),
                        exit = if (state.preferences.springAnimationsEnabled) {
                            shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeOut(tween(110))
                        } else fadeOut(tween(80))
                    ) {
                        StudioLivePreviewCard(
                            preferences = state.preferences,
                            collapsed = isPreviewCollapsed || isImeVisible,
                            onToggleCollapsed = { isPreviewCollapsed = !isPreviewCollapsed },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        thickness = 0.5.dp
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .nestedScroll(dismissImeScroll),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = if (isImeVisible) 24.dp else 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Live Android Permissions & System Capabilities Audit Card
                if (activeTab == StudioWorkshopTab.SYSTEM) {
                item(key = "launcher_setup") {
                    val audit = state.permissionAudit
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_permissions_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Android İzinleri ve Yetkiler", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (audit.allGranted) "Tüm izinler aktif (${audit.grantedCount}/${audit.totalCount})"
                                        else "${audit.grantedCount}/${audit.totalCount} aktif · ${audit.missingEssentialCount} temel eksik",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.refreshPermissions(activity) },
                                    modifier = Modifier.testTag("studio_refresh_perms_btn")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "İzinleri denetle")
                                }
                            }

                            audit.items.forEach { item ->
                                PermissionCapabilityRow(
                                    item = item,
                                    onActionClick = { viewModel.requestCapability(item.capability, activity) }
                                )
                            }

                            if (audit.hasAnyMissing) {
                                FilledTonalButton(
                                    onClick = { viewModel.requestNextMissingPermission(activity) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("studio_request_missing_perms_btn")
                                ) {
                                    Text("Eksik İzinleri İste")
                                }
                            }
                        }
                    }
                }

                // 2. JSON Export / Import Card
                item(key = "export_import") {
                    StudioCard(title = "Taşınabilir JSON Yedek (Export / Import)") {
                        Text(
                            text = "Özel kısayollarınızı, çok adımlı makrolarınızı, notlarınızı, kullanım istatistiklerinizi ve tercihlerinizi JSON dosyası olarak dışa veya içe aktarın.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = viewModel::triggerExportJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_button")
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dışa Aktar")
                            }
                            OutlinedButton(
                                onClick = viewModel::triggerImportJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_json_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("İçe Aktar")
                            }
                        }
                    }
                }

                // 3. Full Storage, Download & SD Card Access Card
                item(key = "mounted_folders") {
                    StudioCard(title = "Depolama, Download & SD Kart (${state.indexedFileCount} dosya)") {
                        Text(
                            text = if (state.hasAllFilesAccess) {
                                "Tam depolama erişimi aktif! Dahili hafıza, Download klasörü ve takılı SD kartlar otomatik indeksleniyor."
                            } else {
                                "Android SAF seçicisi Download ve SD kart kökünü engeller. Tüm SD karta ve Download klasörüne erişmek için Tam Depolama iznini etkinleştirin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (state.mountedFolders.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.mountedFolders.forEach { folder ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = folder.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { viewModel.removeMountedFolder(folder.uri) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Kaldır", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!state.hasAllFilesAccess) {
                                Button(
                                    onClick = { viewModel.requestCapability(ZarCapability.ALL_FILES_STORAGE, activity) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_grant_all_files_btn")
                                ) {
                                    Icon(Icons.Default.SdStorage, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tam SD İzni Ver", maxLines = 1)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = viewModel::openStorageMountSheet,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_quick_sd_mount_btn")
                                ) {
                                    Icon(Icons.Default.SdStorage, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download & SD Ekle", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = viewModel::triggerMountFolder,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_mount_folder_btn")
                            ) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SAF Klasör", maxLines = 1)
                            }
                        }
                    }
                }
                } // end SYSTEM

                // 3b. Configurable Home Screen Gestures Card
                if (activeTab == StudioWorkshopTab.ERGONOMICS) {
                item(key = "home_gestures_card") {
                    StudioCard(title = "Ana Ekran Hareketleri (Gestures)") {
                        Text(
                            text = "Ana ekrandaki boş alana çift dokunma, uzun basma, tek ve iki parmak kaydırmaları için 25+ hazır aksiyondan veya özel Zar komutundan dilediğinizi atayın.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeGestureTrigger.entries.forEach { trigger ->
                                val binding = state.preferences.gestureConfig.bindingFor(trigger)
                                Surface(
                                    onClick = { viewModel.openGestureEditor(trigger) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gesture_row_${trigger.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Swipe,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(trigger.title, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = binding.displayLabel(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = trigger.shortBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = viewModel::resetGesturesToDefault,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_gestures_btn")
                        ) {
                            Text("Hareketleri Varsayılanlara Sıfırla")
                        }
                    }
                }
                } // end ERGONOMICS gestures

                // 3c. Resizable Widgets & Wallpaper Studio Card
                if (activeTab == StudioWorkshopTab.APPEARANCE) {
                item(key = "widgets_wallpaper_card") {
                    StudioCard(title = "Widget & Duvar Kağıdı") {
                        Text(
                            text = "Saat isteğe bağlı ve ayarlanabilir bir widget olarak sunulur. Tüm widget'lar varsayılan olarak çerçevesizdir; düzenleme modunda Çerçevesiz / İnce / Kart seçebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = viewModel::openWidgetPicker,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_add_widget_btn")
                            ) {
                                Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Widget Ekle (${state.preferences.homeWidgets.size})", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = viewModel::openWallpaperSheet,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_wallpaper_btn")
                            ) {
                                Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Duvar Kağıdı", maxLines = 1)
                            }
                        }
                        val hasClockWidget = state.preferences.homeWidgets.any { it.isBuiltInClock }
                        if (!hasClockWidget) {
                            OutlinedButton(
                                onClick = viewModel::addBuiltInClockWidget,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_add_clock_widget_btn")
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ayarlanabilir Saat Widget'ı Ekle")
                            }
                        }
                        val hasWellbeingWidget = state.preferences.homeWidgets.any { it.isBuiltInWellbeing }
                        if (!hasWellbeingWidget) {
                            OutlinedButton(
                                onClick = viewModel::addBuiltInWellbeingWidget,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_add_wellbeing_widget_btn")
                            ) {
                                Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Digital Wellbeing Heatmap (24h) Ekle")
                            }
                        }
                        if (state.preferences.homeWidgets.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.closeStudio()
                                    viewModel.toggleWidgetEditMode()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Widget Boyutu, Çerçeve & Saat Ayarları")
                            }
                        }
                    }
                }
                } // end APPEARANCE widgets

                // 4. Consistency-Checked Grammar Rule & Macro Builder Card
                if (activeTab == StudioWorkshopTab.COMMANDS) {
                item(key = "create_macro") {
                    val isDotRule = UserGrammarEngine.isDotGrammarTrigger(newTrigger)
                    val validation = remember(newTrigger, newExpansion, state.customCommands) {
                        if (isDotRule) viewModel.validateGrammarRule(newTrigger, newExpansion) else null
                    }
                    val zarColors = LocalZarColors.current

                    StudioCard(title = "Gramer Genişlet (.kural) veya Kısayol Oluştur") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Nokta ile başlayan kurallar (örn. .film) Zar'ın değişimli gramerine eklenir ve 5 tutarlılık kuralıyla canlı doğrulanır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // 1-tap starter templates
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(UserGrammarEngine.starterTemplates, key = { it.trigger }) { tpl ->
                                    Surface(
                                        onClick = {
                                            newTrigger = tpl.trigger
                                            newExpansion = tpl.expansion
                                            newDesc = tpl.description
                                            newPinned = false
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.testTag("starter_template_${tpl.trigger}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = tpl.trigger,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            val rawCommandKeyboard = remember {
                                KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Uri
                                )
                            }
                            ZarOutlinedTextField(
                                value = newTrigger,
                                onValueChange = { newTrigger = it },
                                labelText = "Kural eki veya kısayol (örn. .film, .güvenli, gece)",
                                singleLine = true,
                                keyboardOptions = rawCommandKeyboard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("macro_trigger_input")
                            )
                            ZarOutlinedTextField(
                                value = newExpansion,
                                onValueChange = { newExpansion = it },
                                labelText = "Hedef gramer zinciri (örn. .vid.big.size veya .w Annem '\$*')",
                                singleLine = false,
                                keyboardOptions = rawCommandKeyboard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("macro_expansion_input")
                            )
                            ZarOutlinedTextField(
                                value = newDesc,
                                onValueChange = { newDesc = it },
                                labelText = "Açıklama (isteğe bağlı)",
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Live 5-Rule Consistency Checklist when authoring a `.token` grammar rule
                            if (validation != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("consistency_checklist_panel")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Tutarlılık Denetimi (${validation.checks.count { it.passed }}/5)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (validation.isValid) zarColors.success else MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = validation.kind.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }

                                        validation.checks.forEach { check ->
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (check.passed) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = if (check.passed) zarColors.success else MaterialTheme.colorScheme.error,
                                                    modifier = Modifier
                                                        .padding(top = 2.dp)
                                                        .size(16.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = check.title,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = check.detail,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        if (validation.resolvedBadges.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(validation.resolvedBadges, key = { it.label }) { badge ->
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = badge.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Ana ekrana sabitle", style = MaterialTheme.typography.bodyMedium)
                                BraunSlideSwitch(checked = newPinned, onCheckedChange = { newPinned = it })
                            }
                            val canSave = if (isDotRule) {
                                validation?.isValid == true
                            } else {
                                newTrigger.isNotBlank() && newExpansion.isNotBlank()
                            }
                            Button(
                                onClick = {
                                    val saved = viewModel.saveCustomCommand(newTrigger, newExpansion, newDesc, newPinned)
                                    if (saved) {
                                        newTrigger = ""
                                        newExpansion = ""
                                        newDesc = ""
                                    }
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_macro_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isDotRule) "Gramer Kuralını Kaydet" else "Kısayolu Kaydet")
                            }
                        }
                    }
                }

                // 5. Saved Grammar Rules & Custom Commands List
                item(key = "saved_macros_header") {
                    val ruleCount = state.customCommands.count { UserGrammarEngine.isDotGrammarTrigger(it.trigger) }
                    val macroCount = state.customCommands.size - ruleCount
                    Text(
                        text = "Kayıtlı Kurallar ($ruleCount) ve Kısayollar ($macroCount)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(state.customCommands, key = { it.trigger }) { cmd ->
                    val isGrammarRule = UserGrammarEngine.isDotGrammarTrigger(cmd.trigger)
                    val ruleKind = remember(cmd.expansion, isGrammarRule) {
                        if (isGrammarRule) UserGrammarEngine.classifyKind(cmd.expansion) else null
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isGrammarRule) Icons.Default.AutoAwesome else Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(cmd.trigger, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                                    if (ruleKind != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = ruleKind.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = cmd.expansion,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (cmd.description.isNotBlank()) {
                                    Text(
                                        text = cmd.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.togglePinCommand(cmd) }) {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = "Sabitle",
                                    tint = if (cmd.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                            IconButton(onClick = {
                                viewModel.closeStudio()
                                if (isGrammarRule && UserGrammarEngine.hasPlaceholders(cmd.expansion)) {
                                    viewModel.onInputChanged("${cmd.trigger} ")
                                } else {
                                    viewModel.executeRawCommand(cmd.trigger, "macro:${cmd.trigger}")
                                }
                            }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Çalıştır")
                            }
                            IconButton(onClick = { viewModel.deleteCustomCommand(cmd.trigger) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                } // end COMMANDS macros

                // 6. Visual & Effects Preferences Card
                if (activeTab == StudioWorkshopTab.APPEARANCE) {
                item(key = "visual_preferences_card") {
                    StudioCard(title = "Görünüm ve Efektler") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Tema Modu", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeChip("Aydınlık", state.preferences.themeMode == ZarThemeMode.LIGHT) {
                                    viewModel.setThemeMode(ZarThemeMode.LIGHT)
                                }
                                ThemeChip("Sistem", state.preferences.themeMode == ZarThemeMode.SYSTEM) {
                                    viewModel.setThemeMode(ZarThemeMode.SYSTEM)
                                }
                                ThemeChip("Koyu", state.preferences.themeMode == ZarThemeMode.DARK) {
                                    viewModel.setThemeMode(ZarThemeMode.DARK)
                                }
                            }
                            PreferenceToggleRow(
                                label = "Material You Dinamik Renk",
                                subtitle = "Android 12+ duvar kağıdına göre renk paletini uyarlar",
                                checked = state.preferences.dynamicColorEnabled,
                                onCheckedChange = viewModel::setDynamicColorEnabled
                            )
                            PreferenceToggleRow(
                                label = "Şeffaf / Duvar Kağıdı Uyumlu Yüzeyler",
                                subtitle = "Arama kutusu ve listelerde yarı saydam cam görünümü",
                                checked = state.preferences.translucentSurfaces,
                                onCheckedChange = viewModel::setTranslucentSurfaces
                            )
                            PreferenceToggleRow(
                                label = "Dosya & Fotoğraf Küçük Resimleri",
                                subtitle = ".d dosya listesinde görsel, video ve APK önizlemeleri",
                                checked = state.preferences.showFileThumbnails,
                                onCheckedChange = viewModel::setShowFileThumbnails
                            )
                            PreferenceToggleRow(
                                label = "Eşleşen Harfleri Vurgula",
                                subtitle = "Arama sonuçlarında yazdığınız harfleri kalın ve renkli gösterir",
                                checked = state.preferences.highlightMatchText,
                                onCheckedChange = viewModel::setHighlightMatchText
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            PreferenceToggleRow(
                                label = "Buzlu Cam Bulanıklığı & Işık Kenarı",
                                subtitle = "Android 12+ arama yaparken duvar kağıdını yumuşakça bulanıklaştırır ve cam kenar parıltısı ekler",
                                checked = state.preferences.frostedGlassBlurEnabled,
                                onCheckedChange = viewModel::setFrostedGlassBlurEnabled
                            )
                            PreferenceToggleRow(
                                label = "Yay Fizikli (Spring) Animasyonlar",
                                subtitle = "Liste filtreleme, çalışma alanı ve ekran geçişlerinde akıcı yay hareketi",
                                checked = state.preferences.springAnimationsEnabled,
                                onCheckedChange = viewModel::setSpringAnimationsEnabled
                            )
                            PreferenceToggleRow(
                                label = "Canlı Kapsül Aura & Renk Akışı",
                                subtitle = "Hesap, arama motoru veya komut modunda kapsül çerçevesi canlı renk akışı gösterir",
                                checked = state.preferences.capsuleAuraEnabled,
                                onCheckedChange = viewModel::setCapsuleAuraEnabled
                            )
                            PreferenceToggleRow(
                                label = "Otomatik Duvar Kağıdı Kontrastı",
                                subtitle = "Açık duvar kağıtlarında saat ve durum çubuğunu koyu mürekkebe, koyularda beyaza otomatik uyarlar",
                                checked = state.preferences.autoWallpaperContrastEnabled,
                                onCheckedChange = viewModel::setAutoWallpaperContrastEnabled
                            )
                            PreferenceToggleRow(
                                label = "Dinamik Durum Hapı (Üst Bildirim)",
                                subtitle = "Fener, kopyalama ve alan geçişlerini ana ekranı kaydırmadan üstte hap olarak gösterir",
                                checked = state.preferences.dynamicStatusPillEnabled,
                                onCheckedChange = viewModel::setDynamicStatusPillEnabled
                            )
                            PreferenceToggleRow(
                                label = "Görsel Efektler (Eyecandy Paketi)",
                                subtitle = "Önizleme Ambilight, canlı medya dalgası, buzlu cam dokusu, kenar ışıkları, ateşleme dalgası ve şelale liste açılışı",
                                checked = state.preferences.eyecandyEffectsEnabled,
                                onCheckedChange = viewModel::setEyecandyEffectsEnabled
                            )
                        }
                    }
                }
                } // end APPEARANCE visual

                // 7. System-Wide Analog Edge Wheel + Ergonomics Preferences
                if (activeTab == StudioWorkshopTab.ERGONOMICS) {
                item(key = "system_edge_wheel_card") {
                    val ctx = LocalContext.current
                    val hasOverlayPerm = remember(state.permissionAudit, state.preferences.edgeWheelEnabled) {
                        ZarEdgeWheelService.canDrawOverlays(ctx)
                    }
                    val hasAccessibilityPerm = remember(state.permissionAudit, state.preferences.edgeWheelEnabled) {
                        ZarAccessibilityBridge.isConnected
                    }
                    val hasUsagePerm = remember(state.permissionAudit) {
                        DigitalWellbeingMonitor.hasUsageAccess(ctx)
                    }
                    val hasWriteSettings = remember(state.permissionAudit) {
                        runCatching { Settings.System.canWrite(ctx) }.getOrDefault(false)
                    }

                    StudioCard(title = "Sistem Geneli Analog Tekerlek (Tik-Tik)") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PreferenceToggleRow(
                                label = "Kalıcı 5 Dişli Kenar Tekerleği",
                                subtitle = "↕ Kaydır/Oto-Okuma · ⌖ İmleç/Zoom/Sürükle · ♪ Ses/Sustur · ☀ Işık/Fener · ⌘ Sistem · Başlıktan sürükle & kenar çevir",
                                checked = state.preferences.edgeWheelEnabled && hasOverlayPerm,
                                onCheckedChange = viewModel::setEdgeWheelEnabled
                            )

                            if (!hasOverlayPerm || !hasAccessibilityPerm || !hasUsagePerm || !hasWriteSettings) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!hasOverlayPerm) {
                                        item {
                                            FilledTonalButton(
                                                onClick = viewModel::openEdgeWheelOverlaySettings,
                                                modifier = Modifier.testTag("edge_wheel_perm_overlay")
                                            ) {
                                                Text("Üstte Göster İzni")
                                            }
                                        }
                                    }
                                    if (!hasAccessibilityPerm) {
                                        item {
                                            FilledTonalButton(
                                                onClick = viewModel::openEdgeWheelAccessibilitySettings,
                                                modifier = Modifier.testTag("edge_wheel_perm_accessibility")
                                            ) {
                                                Text("Kaydır & İmleç İzni")
                                            }
                                        }
                                    }
                                    if (!hasUsagePerm) {
                                        item {
                                            OutlinedButton(
                                                onClick = viewModel::openEdgeWheelUsageAccessSettings,
                                                modifier = Modifier.testTag("edge_wheel_perm_usage")
                                            ) {
                                                Text("Uygulama Algılama")
                                            }
                                        }
                                    }
                                    if (!hasWriteSettings) {
                                        item {
                                            OutlinedButton(
                                                onClick = viewModel::openEdgeWheelWriteSettings,
                                                modifier = Modifier.testTag("edge_wheel_perm_brightness")
                                            ) {
                                                Text("Parlaklık İzni")
                                            }
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Dikey Başparmak Konumu",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "%${(state.preferences.edgeWheelVerticalPosition * 100f).toInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = state.preferences.edgeWheelVerticalPosition,
                                    onValueChange = viewModel::setEdgeWheelVerticalPosition,
                                    valueRange = 0.20f..0.86f,
                                    modifier = Modifier.testTag("edge_wheel_position_slider")
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Dişli Hassasiyeti (İnce ↔ Hızlı)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.2f×", state.preferences.edgeWheelSensitivity),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = state.preferences.edgeWheelSensitivity,
                                    onValueChange = viewModel::setEdgeWheelSensitivity,
                                    valueRange = 0.65f..1.50f,
                                    modifier = Modifier.testTag("edge_wheel_sensitivity_slider")
                                )
                            }
                        }
                    }
                }
                item(key = "home_search_preferences_card") {
                    StudioCard(title = "Ana Ekran, Arama ve Kullanılabilirlik") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PreferenceToggleRow(
                                label = "Başparmak Kuşağı (En İyi Sonuç Altta)",
                                subtitle = "1 numaralı sonucu klavye ve başparmağının hemen üstünde konumlandırır",
                                checked = state.preferences.thumbFirstResults,
                                onCheckedChange = viewModel::setThumbFirstResults
                            )
                            PreferenceToggleRow(
                                label = "Sol El Modu (Adaptif Başparmak)",
                                subtitle = "Kapsül ana düğmesini ve A–Z kaydırma şeridini sol başparmağa göre aynalar",
                                checked = state.preferences.leftHandedMode,
                                onCheckedChange = viewModel::setLeftHandedMode
                            )
                            PreferenceToggleRow(
                                label = "Canlı Token Kapsülleri (.d · .pdf · .sun)",
                                subtitle = "Komut yazarken her eki tek dokunuşla çıkarılabilen renkli kapsüllere dönüştürür",
                                checked = state.preferences.liveTokenPillsEnabled,
                                onCheckedChange = viewModel::setLiveTokenPillsEnabled
                            )
                            PreferenceToggleRow(
                                label = "Satır Kaydırma Eylemleri (Swipe-to-Action)",
                                subtitle = "Uygulama ve kişi satırlarını sağa/sola kaydırarak Bilgi, Ara veya WhatsApp açar",
                                checked = state.preferences.swipeRowActionsEnabled,
                                onCheckedChange = viewModel::setSwipeRowActionsEnabled
                            )
                            PreferenceToggleRow(
                                label = "Komut Çubuğu İmleç Sürükleme Rayı",
                                subtitle = "Kapsül alt kenarından parmağı kaydırarak uzun komutlarda hassas imleç taşıma",
                                checked = state.preferences.cursorScrubberEnabled,
                                onCheckedChange = viewModel::setCursorScrubberEnabled
                            )
                            PreferenceToggleRow(
                                label = "Nokta (.) Hızlı Komut Menüsü",
                                subtitle = "Tek nokta (.) yazınca .d, .m, .fl, .net, .pano ve .çiz ikon şeridini anında açar",
                                checked = state.preferences.dotQuickMenuEnabled,
                                onCheckedChange = viewModel::setDotQuickMenuEnabled
                            )
                            PreferenceToggleRow(
                                label = "Akıllı Bulanık & Baş Harf Arama",
                                subtitle = "\"gm\" → Google Maps, \"wa\" → WhatsApp ve 1 harf yazım hatası toleransı",
                                checked = state.preferences.fuzzySearchEnabled,
                                onCheckedChange = viewModel::setFuzzySearchEnabled
                            )
                            PreferenceToggleRow(
                                label = "Kaydırınca Klavyeyi Gizle",
                                subtitle = "Sonuç listesini kaydırırken klavyeyi otomatik kapatır",
                                checked = state.preferences.dismissKeyboardOnScroll,
                                onCheckedChange = viewModel::setDismissKeyboardOnScroll
                            )
                            PreferenceToggleRow(
                                label = "Ana Ekranda Klavyeyi Otomatik Aç",
                                subtitle = "Ana ekrana dönüldüğünde arama kutusuna anında odaklanır",
                                checked = state.preferences.autoFocusKeyboard,
                                onCheckedChange = viewModel::setAutoFocusKeyboard
                            )
                            PreferenceToggleRow(
                                label = "Tek Eşleşmede Uygulamayı Otomatik Aç",
                                subtitle = "En az 3 harfte tek bir uygulama kalırsa Enter'a basmadan açar",
                                checked = state.preferences.autoLaunchSingleApp,
                                onCheckedChange = viewModel::setAutoLaunchSingleApp
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            PreferenceToggleRow(
                                label = "Favori Uygulamalar Satırı",
                                subtitle = "Boş ana ekranda en sık kullanılan 5 uygulamayı altta gösterir",
                                checked = state.preferences.showFavoriteAppsRow,
                                onCheckedChange = viewModel::setShowFavoriteAppsRow
                            )
                            PreferenceToggleRow(
                                label = "Hızlı Komut Şeridi (.d .c .b .f)",
                                subtitle = "Boş ana ekranda komut çubuğu üstünde tek dokunuşlu kısayol çipleri",
                                checked = state.preferences.showQuickCommandStrip,
                                onCheckedChange = viewModel::setShowQuickCommandStrip
                            )
                            PreferenceToggleRow(
                                label = "Akıllı Pano Öneri Balonu",
                                subtitle = "Panodaki telefon, bağlantı, IBAN veya koordinat için tek tık öneri",
                                checked = state.preferences.showClipboardPill,
                                onCheckedChange = viewModel::setShowClipboardPill
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            PreferenceToggleRow(
                                label = "Dokunsal Geri Bildirim (Haptic)",
                                subtitle = "Tamamlama ve jestlerde hafif titreşim",
                                checked = state.preferences.hapticFeedback,
                                onCheckedChange = viewModel::setHapticFeedback
                            )
                            PreferenceToggleRow(
                                label = "Mekanik Sesler (Tık-Tık)",
                                subtitle = "Radyo tekeri, şalter ve teyp tuşlarında akustik ses (Sessiz modda çalmaz)",
                                checked = state.preferences.tactileSoundEnabled,
                                onCheckedChange = viewModel::setTactileSoundEnabled
                            )
                            PreferenceToggleRow(
                                label = "Çift Dokunuşla Ekran Kilidi",
                                subtitle = "Ana ekranda boş alana çift dokununca ekranı kilitler (Device Admin)",
                                checked = state.preferences.doubleTapToLock,
                                onCheckedChange = { enabled -> viewModel.setDoubleTapToLock(enabled, activity) }
                            )
                            PreferenceToggleRow(
                                label = "Wi-Fi Paylaşımında HTTPS Varsayılan",
                                subtitle = "Kendinden imzalı yerel TLS sertifikası kullanır",
                                checked = state.preferences.wifiPreferHttps,
                                onCheckedChange = viewModel::setWifiPreferHttps
                            )
                            PreferenceToggleRow(
                                label = "Wi-Fi Paylaşımında 4 Haneli PIN",
                                subtitle = "Aynı ağdaki erişim için tek seferlik PIN ister",
                                checked = state.preferences.wifiRequirePin,
                                onCheckedChange = viewModel::setWifiRequirePin
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            PreferenceToggleRow(
                                label = "Hızlı Arama Kısayolları (yt, gh, tr)",
                                subtitle = "İşaret gerekmeden \"yt lo-fi\" veya \".gh compose\" yazınca anında ilgili motorda açar",
                                checked = state.preferences.bangsEnabled,
                                onCheckedChange = viewModel::setBangsEnabled
                            )
                            PreferenceToggleRow(
                                label = "Kalıcı Pano Geçmişi (Son 20) & Şablonlar",
                                subtitle = ".pano ve .şablon ile son kopyalananlara ve IBAN/adres şablonlarına erişim",
                                checked = state.preferences.clipboardHistoryEnabled,
                                onCheckedChange = viewModel::setClipboardHistoryEnabled
                            )
                            PreferenceToggleRow(
                                label = "Komut Çubuğu Terminal Hareketleri",
                                subtitle = "Kapsülde sola/sağa kaydırarak geçmişte gezin, yukarı kaydırıp son komutu çağır",
                                checked = state.preferences.capsuleGesturesEnabled,
                                onCheckedChange = viewModel::setCapsuleGesturesEnabled
                            )
                            PreferenceToggleRow(
                                label = "Çoklu Çalışma Alanları (Ev / İş / Odak)",
                                subtitle = "Her alan kendi duvar kağıdını ve widget düzenini bağımsız saklar (.alan)",
                                checked = state.preferences.workspacesEnabled,
                                onCheckedChange = viewModel::setWorkspacesEnabled
                            )
                        }
                    }
                }

                // 7b. Decoupled Pluggable Quick Card Micro-Actions (Contact · File · App)
                item(key = "quick_actions_studio_card") {
                    var selectedTarget by remember { mutableStateOf(QuickActionTarget.CONTACT) }
                    var qaLabel by remember { mutableStateOf("") }
                    var qaTemplate by remember { mutableStateOf("") }
                    var qaIconKey by remember { mutableStateOf("bolt") }

                    val filteredActions = remember(state.preferences.quickActions, selectedTarget) {
                        state.preferences.quickActions.filter { it.target == selectedTarget }
                    }
                    val iconChoices = remember {
                        listOf(
                            "bolt" to "Hızlı",
                            "chat" to "Sohbet",
                            "send" to "Gönder",
                            "sms" to "SMS",
                            "call" to "Ara",
                            "email" to "E-posta",
                            "copy" to "Kopyala",
                            "link" to "Bağlantı",
                            "pin" to "Sabitle",
                            "share" to "Paylaş",
                            "qr" to "QR",
                            "open" to "Aç"
                        )
                    }
                    val templatePlaceholder = when (selectedTarget) {
                        QuickActionTarget.CONTACT -> "Örn: https://t.me/+{phone} veya viber://chat?number={e164}"
                        QuickActionTarget.FILE -> "Örn: zar://file/pin veya https://ornek.com/?f={file_name}"
                        QuickActionTarget.APP -> "Örn: https://play.google.com/store/apps/details?id={pkg}"
                    }
                    val tokenHint = when (selectedTarget) {
                        QuickActionTarget.CONTACT -> "Değişkenler: {phone} · {raw_phone} · {e164} · {name} · {email} · {message}"
                        QuickActionTarget.FILE -> "Değişkenler: {file_name} · {uri} · dahili: zar://file/pin|wifi|share|copy_name"
                        QuickActionTarget.APP -> "Değişkenler: {pkg} · {name} · dahili: zar://app/info|copy_pkg|uninstall"
                    }

                    StudioCard(title = "Hızlı Kart Aksiyonları (Kişi · Dosya · Uygulama)") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "WhatsApp, Telegram, SMS veya numara/dosya/paket kabul eden herhangi bir uygulamayı kartlara tek dokunuş ve kaydırma aksiyonu olarak bağlayın.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Target selector chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QuickActionTarget.entries, key = { it.name }) { target ->
                                    val activeCount = state.preferences.quickActions.count { it.target == target && it.enabled }
                                    ThemeChip(
                                        label = "${target.label} ($activeCount)",
                                        selected = selectedTarget == target,
                                        onClick = { selectedTarget = target }
                                    )
                                }
                            }

                            // Existing actions for selected target
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredActions.forEach { action ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = quickActionIcon(action.iconKey),
                                                contentDescription = null,
                                                tint = if (action.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = action.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = action.uriTemplate,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!action.isBuiltIn) {
                                                IconButton(
                                                    onClick = { viewModel.deleteCustomQuickAction(action.id) },
                                                    modifier = Modifier.testTag("delete_quick_action_${action.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "${action.label} aksiyonunu sil",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            BraunSlideSwitch(
                                                checked = action.enabled,
                                                onCheckedChange = { checked ->
                                                    viewModel.toggleQuickAction(action.id, checked)
                                                },
                                                modifier = Modifier.testTag("toggle_quick_action_${action.id}")
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                            Text(
                                text = "Yeni Özel Aksiyon Ekle (${selectedTarget.label})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = tokenHint,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ZarOutlinedTextField(
                                value = qaLabel,
                                onValueChange = { qaLabel = it },
                                labelText = "Etiket (Örn: Telegram, Viber, Play Store)",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_action_label_input")
                            )
                            ZarOutlinedTextField(
                                value = qaTemplate,
                                onValueChange = { qaTemplate = it },
                                labelText = templatePlaceholder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_action_template_input")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(iconChoices, key = { it.first }) { (key, title) ->
                                    ThemeChip(
                                        label = title,
                                        selected = qaIconKey == key,
                                        onClick = { qaIconKey = key }
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (qaLabel.isNotBlank() && qaTemplate.isNotBlank()) {
                                        viewModel.addCustomQuickAction(
                                            target = selectedTarget,
                                            label = qaLabel,
                                            uriTemplate = qaTemplate,
                                            iconKey = qaIconKey
                                        )
                                        qaLabel = ""
                                        qaTemplate = ""
                                    }
                                },
                                enabled = qaLabel.isNotBlank() && qaTemplate.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("add_custom_quick_action_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${selectedTarget.label} Kartına Ekle")
                            }
                        }
                    }
                }
                } // end ERGONOMICS preferences

                // 8. Workspaces / Spaces Card
                if (activeTab == StudioWorkshopTab.APPEARANCE) {
                item(key = "workspaces_studio_card") {
                    StudioCard(title = "Çalışma Alanları (.alan)") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Her çalışma alanı kendi widget düzenini ve duvar kağıdını ayrı ayrı korur. Ana ekrandan .alan iş yazarak veya jestle geçiş yapabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.preferences.workspaces, key = { it.id }) { space ->
                                    val isActive = space.id == state.preferences.activeSpaceId
                                    ThemeChip(
                                        label = "${space.name} (${space.homeWidgets.size})",
                                        selected = isActive,
                                        onClick = { viewModel.switchWorkspace(space.id) }
                                    )
                                }
                            }
                        }
                    }
                }
                } // end APPEARANCE workspaces

                // 9. Persistent Quick Snippets Card
                if (activeTab == StudioWorkshopTab.COMMANDS) {
                item(key = "snippets_studio_card") {
                    StudioCard(title = "Kalıcı Şablonlar (.şablon)") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "IBAN, adres, e-posta veya sık kullanılan metinleri kaydedin; ana aramada tetikleyiciyi yazınca tek dokunuşla kopyalanır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ZarOutlinedTextField(
                                    value = snipTrigger,
                                    onValueChange = { snipTrigger = it },
                                    labelText = "Tetikleyici (örn: iban)",
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.None,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Uri
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_snippet_trigger_input")
                                )
                                ZarOutlinedTextField(
                                    value = snipTitle,
                                    onValueChange = { snipTitle = it },
                                    labelText = "Başlık",
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_snippet_title_input")
                                )
                            }
                            ZarOutlinedTextField(
                                value = snipContent,
                                onValueChange = { snipContent = it },
                                labelText = "Metin / IBAN / Adres",
                                singleLine = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_snippet_content_input")
                            )
                            Button(
                                onClick = {
                                    if (viewModel.saveSnippet(snipTrigger, snipTitle, snipContent)) {
                                        snipTrigger = ""
                                        snipTitle = ""
                                        snipContent = ""
                                    }
                                },
                                enabled = snipTrigger.isNotBlank() && snipContent.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_snippet_save_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Şablonu Kaydet")
                            }
                            if (state.preferences.snippets.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                state.preferences.snippets.forEach { snippet ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${snippet.trigger} · ${snippet.title}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = snippet.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.copyText(snippet.content, "Kopyalandı: ${snippet.title}") },
                                            modifier = Modifier.testTag("studio_snippet_copy_${snippet.trigger}")
                                        ) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = "Şablonu kopyala",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteSnippet(snippet.trigger) },
                                            modifier = Modifier.testTag("studio_snippet_delete_${snippet.trigger}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Şablonu sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 10. Custom Quick Search Engines Card (Mobile-first: no ! symbol required)
                item(key = "bangs_studio_card") {
                    StudioCard(title = "Hızlı Arama Motorları") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Sembol tuşuna basmadan doğrudan \"yt lo-fi\", \"gh compose\" veya \".td kelime\" yazın. Kendi URL şablonunuzda arama kelimesi yerine {q} kullanın.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BangEngine.builtInBangs, key = { it.trigger }) { builtIn ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = "${builtIn.trigger} · ${builtIn.label}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ZarOutlinedTextField(
                                    value = bangTrigger,
                                    onValueChange = { bangTrigger = it },
                                    labelText = "Kısayol (örn: td)",
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.None,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Uri
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_bang_trigger_input")
                                )
                                ZarOutlinedTextField(
                                    value = bangLabel,
                                    onValueChange = { bangLabel = it },
                                    labelText = "Motor Adı",
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_bang_label_input")
                                )
                            }
                            ZarOutlinedTextField(
                                value = bangUrl,
                                onValueChange = { bangUrl = it },
                                labelText = "URL Şablonu (https://.../?q={q})",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Uri
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_bang_url_input")
                            )
                            Button(
                                onClick = {
                                    if (viewModel.saveCustomBang(bangTrigger, bangLabel, bangUrl)) {
                                        bangTrigger = ""
                                        bangLabel = ""
                                        bangUrl = ""
                                    }
                                },
                                enabled = bangTrigger.isNotBlank() && bangUrl.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_bang_save_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bang Motoru Ekle")
                            }
                            if (state.preferences.customBangs.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                state.preferences.customBangs.forEach { bang ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${bang.trigger} · ${bang.label}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = bang.urlTemplate,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteCustomBang(bang.trigger) },
                                            modifier = Modifier.testTag("studio_bang_delete_${bang.trigger}")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Bang motorunu sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                } // end COMMANDS snippets & bangs
            }

            // Bottom thumb-zone action bar (auto-hides while IME is open so focused inputs & save buttons stay clear)
            AnimatedVisibility(
                visible = !isImeVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = viewModel::closeStudio,
                            modifier = Modifier.testTag("studio_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_content_desc), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Geri")
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = viewModel::triggerMountFolder) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Klasör Bağla", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // JSON Import Merge / Replace Confirmation Dialog
    state.backupImportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImportPreview,
            title = { Text("Zar Yedeği İçe Aktar") },
            text = {
                Text(
                    "Dosyada ${preview.commandCount} kısayol/makro, ${preview.noteCount} not ve ${preview.statCount} kullanım istatistiği bulundu. Nasıl yüklemek istersiniz?"
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImportBackup(replaceExisting = false) }) {
                    Text("Birleştir")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.confirmImportBackup(replaceExisting = true) }) {
                        Text("Üzerine Yaz", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = viewModel::dismissImportPreview) {
                        Text("İptal")
                    }
                }
            }
        )
    }
}

@Composable
private fun StudioCard(
    title: String,
    content: @Composable () -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = visualStyle.glassSpecularBorder()
            ?: BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .glassGlossSheen(cornerRadius = 22.dp, intensity = 0.85f)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun StudioSegmentedTabBar(
    activeTab: StudioWorkshopTab,
    onSelectTab: (StudioWorkshopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = StudioWorkshopTab.entries
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)
    val haptics = LocalHapticFeedback.current
    val visualStyle = LocalZarVisualStyle.current

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = visualStyle.glassSpecularBorder()
            ?: BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .glassGlossSheen(cornerRadius = 26.dp, intensity = 0.65f)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val slotWidth = maxWidth / tabs.size
            val pillOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh
                ),
                label = "studio_liquid_tab_offset"
            )

            // Liquid gliding pill behind the active tab
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = activeTab == tab
                    val fgColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "studio_tab_fg_${tab.name}"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!selected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = fgColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        BraunSlideSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
