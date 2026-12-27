package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.system.AvailableWidgetInfo
import com.example.system.GestureActionCategory
import com.example.system.GestureBinding
import com.example.system.HomeGestureAction
import com.example.system.HomeGestureTrigger
import com.example.system.HomeWidgetEntry
import com.example.system.StorageMountOption
import com.example.system.SystemWallpaperTarget
import com.example.system.WallpaperConfig
import com.example.system.WallpaperMode
import com.example.system.WallpaperPreset
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeLongPressMenuSheet(
    hasWidgets: Boolean,
    isWidgetEditMode: Boolean,
    workspacesEnabled: Boolean = true,
    activeSpaceName: String = "Ev",
    onDismiss: () -> Unit,
    onAddWidget: () -> Unit,
    onToggleWidgetEditMode: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onOpenGestures: () -> Unit,
    onOpenStorageMount: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onOpenQuickSketch: () -> Unit = {},
    onOpenFidget: () -> Unit = {},
    onCycleWorkspace: () -> Unit = {},
    onOpenStudio: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Ana Ekranı Özelleştir", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Widget ekleyin, duvar kağıdını değiştirin veya ana ekran hareketlerini ayarlayın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))

            if (workspacesEnabled) {
                MenuActionCard(
                    icon = Icons.Default.Layers,
                    title = "Çalışma Alanı: $activeSpaceName",
                    subtitle = "Ev / İş / Odak arasında dokunarak anında geç (.alan)",
                    tag = "home_menu_workspace",
                    onClick = { onDismiss(); onCycleWorkspace() }
                )
            }
            MenuActionCard(
                icon = Icons.Default.Brush,
                title = "Karalama Tahtası (.çiz)",
                subtitle = "Hızlı çizim yap, PNG kaydet veya tek tıkla paylaş",
                tag = "home_menu_quick_sketch",
                onClick = { onDismiss(); onOpenQuickSketch() }
            )
            MenuActionCard(
                icon = Icons.Default.Layers,
                title = "Braun 3B Fidget (ZAR M-01)",
                subtitle = "6 yüzlü yekpare 3B mekanik enstrüman (Sola Kaydır / .fidget)",
                tag = "home_menu_fidget",
                onClick = { onDismiss(); onOpenFidget() }
            )
            MenuActionCard(
                icon = Icons.Default.Apps,
                title = "A–Z Uygulama Çekmecesi",
                subtitle = "Tüm uygulamalar ve sağ kenar alfabe kaydırıcısı",
                tag = "home_menu_app_drawer",
                onClick = { onDismiss(); onOpenAppDrawer() }
            )
            MenuActionCard(
                icon = Icons.Default.Settings,
                title = "Komut Stüdyosu & Tercihler",
                subtitle = "Görünüm, arama, makrolar, gramer ve izin denetimi",
                tag = "home_menu_studio",
                onClick = { onDismiss(); onOpenStudio() }
            )
            MenuActionCard(
                icon = Icons.Default.SdStorage,
                title = "Depolama, Download & SD Kart",
                subtitle = "Dahili hafıza, Download ve SD kartı doğrudan bağla",
                tag = "home_menu_storage",
                onClick = { onDismiss(); onOpenStorageMount() }
            )
            MenuActionCard(
                icon = Icons.Default.Swipe,
                title = "Hareketler (Gestures)",
                subtitle = "Çift dokunuş, uzun basma ve tüm kaydırma aksiyonları",
                tag = "home_menu_gestures",
                onClick = { onDismiss(); onOpenGestures() }
            )
            MenuActionCard(
                icon = Icons.Default.Wallpaper,
                title = "Duvar Kağıdı & Atmosfer",
                subtitle = "Canlı sistem duvar kağıdı, gradyan veya özel fotoğraf",
                tag = "home_menu_wallpaper",
                onClick = { onDismiss(); onOpenWallpaper() }
            )
            if (hasWidgets) {
                MenuActionCard(
                    icon = Icons.Default.Tune,
                    title = if (isWidgetEditMode) "Widget Düzenlemeyi Bitir" else "Widget Boyutlandır & Çerçeve",
                    subtitle = "Çerçevesiz / İnce / Kart seç, saat ayarları ve boyut",
                    tag = "home_menu_edit_widgets",
                    onClick = { onDismiss(); onToggleWidgetEditMode() }
                )
            }
            MenuActionCard(
                icon = Icons.Default.Widgets,
                title = "Widget Ekle",
                subtitle = "Ayarlanabilir Saat widget'ı ve tüm Android widget'ları",
                tag = "home_menu_add_widget",
                isPrimary = true,
                onClick = { onDismiss(); onAddWidget() }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MenuActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isPrimary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPrimary) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestureActionPickerSheet(
    trigger: HomeGestureTrigger,
    currentBinding: GestureBinding,
    onDismiss: () -> Unit,
    onSelectBinding: (GestureBinding) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customCmd by remember(trigger, currentBinding) {
        mutableStateOf(currentBinding.customCommand)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${trigger.title} Aksiyonu",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = trigger.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val gestureDismissScroll = rememberDismissImeOnScrollConnection()
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .nestedScroll(gestureDismissScroll),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                GestureActionCategory.entries.forEach { category ->
                    val actions = HomeGestureAction.entries.filter { it.category == category }
                    if (actions.isNotEmpty()) {
                        item(key = "cat_${category.name}") {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(actions, key = { it.name }) { action ->
                            val selected = currentBinding.action == action
                            if (action == HomeGestureAction.CUSTOM_COMMAND) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(action.title, style = MaterialTheme.typography.titleSmall)
                                        ZarOutlinedTextField(
                                            value = customCmd,
                                            onValueChange = { customCmd = it },
                                            labelText = "Zar komutu (ör. .d.new.pdf veya .f.on)",
                                            singleLine = true,
                                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
                                                autoCorrectEnabled = false,
                                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                if (customCmd.isNotBlank()) {
                                                    onSelectBinding(GestureBinding(HomeGestureAction.CUSTOM_COMMAND, customCmd.trim()))
                                                }
                                            },
                                            enabled = customCmd.isNotBlank(),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Özel Komutu Ata")
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    onClick = { onSelectBinding(GestureBinding(action)) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gesture_action_${action.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = action.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = action.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Seçili",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    availableWidgets: List<AvailableWidgetInfo>,
    onDismiss: () -> Unit,
    onSelectWidget: (AvailableWidgetInfo) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(availableWidgets, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) availableWidgets
        else availableWidgets.filter {
            it.appLabel.lowercase().contains(q) || it.widgetLabel.lowercase().contains(q)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Widget Ekle (${filtered.size})", style = MaterialTheme.typography.titleMedium)
            ZarOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                labelText = "Uygulama veya widget ara...",
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_picker_search")
            )
            if (filtered.isEmpty()) {
                Text(
                    text = "Eşleşen Android widget bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                val widgetDismissScroll = rememberDismissImeOnScrollConnection()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .nestedScroll(widgetDismissScroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(filtered, key = { it.providerFlatName }) { info ->
                        val builtInIcon = when (info.providerFlatName) {
                            HomeWidgetEntry.BUILTIN_CLOCK_PROVIDER -> Icons.Default.Schedule
                            HomeWidgetEntry.BUILTIN_TOGGLES_PROVIDER -> Icons.Default.Tune
                            HomeWidgetEntry.BUILTIN_WELLBEING_PROVIDER -> Icons.Default.BarChart
                            else -> Icons.Default.Widgets
                        }
                        val builtInTag = when (info.providerFlatName) {
                            HomeWidgetEntry.BUILTIN_CLOCK_PROVIDER -> "widget_picker_builtin_clock"
                            HomeWidgetEntry.BUILTIN_TOGGLES_PROVIDER -> "widget_picker_builtin_toggles"
                            HomeWidgetEntry.BUILTIN_WELLBEING_PROVIDER -> "widget_picker_builtin_wellbeing"
                            else -> "widget_picker_item"
                        }
                        val builtInSubtitle = when (info.providerFlatName) {
                            HomeWidgetEntry.BUILTIN_CLOCK_PROVIDER ->
                                "Zar Yerleşik · Tarih, pil, saniye, hiza ve boyut ayarlanabilir"
                            HomeWidgetEntry.BUILTIN_TOGGLES_PROVIDER ->
                                "Zar Yerleşik · Fener, sessiz, DND, döndürme ve ekran kilidi"
                            HomeWidgetEntry.BUILTIN_WELLBEING_PROVIDER ->
                                "Zar Yerleşik · 24 saatlik ekran tüketimi ısı haritası"
                            else -> "${info.appLabel} · ${info.defaultHeightDp}dp" +
                                if (info.isResizable) " · Boyutlandırılabilir" else ""
                        }
                        Surface(
                            onClick = { onSelectWidget(info) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (info.isBuiltIn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(builtInTag)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = builtInIcon,
                                    contentDescription = null,
                                    tint = if (info.isBuiltIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = info.widgetLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (info.isBuiltIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = builtInSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (info.isBuiltIn) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Ekle",
                                    tint = if (info.isBuiltIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperStudioSheet(
    config: WallpaperConfig,
    onDismiss: () -> Unit,
    onSelectMode: (WallpaperMode) -> Unit,
    onSelectPreset: (WallpaperPreset) -> Unit,
    onScrimChange: (Float) -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onApplyToSystemWallpaper: (SystemWallpaperTarget) -> Unit,
    onOpenSystemWallpaperChooser: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
        ) {
            item(key = "wp_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Duvar Kağıdı & Atmosfer", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "İsterseniz Android'in canlı sistem duvar kağıdını şeffaf kullanın, isterseniz kendi fotoğrafınızı veya minimal gradyanı uygulayın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "wp_modes") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WallpaperMode.entries.forEach { mode ->
                        val selected = config.mode == mode
                        Surface(
                            onClick = {
                                if (mode == WallpaperMode.CUSTOM_PHOTO && config.customImagePath == null) {
                                    onPickGalleryPhoto()
                                } else {
                                    onSelectMode(mode)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wp_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = "Aktif", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "wp_presets") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Atmosferik Gradyanlar", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(WallpaperPreset.entries, key = { it.name }) { preset ->
                            val isSelected = config.mode == WallpaperMode.PRESET_GRADIENT && config.preset == preset
                            Surface(
                                onClick = { onSelectPreset(preset) },
                                shape = RoundedCornerShape(18.dp),
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .width(106.dp)
                                    .height(74.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Brush.verticalGradient(preset.composeColors()))
                                        .padding(8.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (config.mode != WallpaperMode.CLEAN_CANVAS) {
                item(key = "wp_scrim") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Okunabilirlik Karartması", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "%${(config.scrimAlpha * 100).toInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                        Slider(
                            value = config.scrimAlpha,
                            onValueChange = onScrimChange,
                            valueRange = 0f..0.72f
                        )
                    }
                }
            }

            item(key = "wp_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onPickGalleryPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wp_pick_photo_btn")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Galeriden Seç", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenSystemWallpaperChooser,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wp_system_chooser_btn")
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sistem Seçici", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (config.mode == WallpaperMode.CUSTOM_PHOTO || config.mode == WallpaperMode.PRESET_GRADIENT) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Text(
                            text = "Android Sistem Duvar Kağıdı Olarak Uygula",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SystemWallpaperTarget.entries.forEach { target ->
                                OutlinedButton(
                                    onClick = { onApplyToSystemWallpaper(target) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(target.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalStorageQuickMountSheet(
    hasAllFilesAccess: Boolean,
    mountedUris: Set<String>,
    quickOptions: List<StorageMountOption>,
    onDismiss: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onMountLocalOption: (StorageMountOption) -> Unit,
    onLaunchSafFolderPicker: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Tam Depolama, Download & SD Kart", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Android'in SAF seçicisi Download ve SD kart kök dizinini engeller. Tam Depolama izni verildiğinde Zar bu klasörlerin tamamını doğrudan indeksler ve eklemenize izin verir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!hasAllFilesAccess) {
                Button(
                    onClick = { onDismiss(); onRequestAllFilesAccess() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storage_sheet_grant_all_btn")
                ) {
                    Icon(Icons.Default.SdStorage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tüm Dosyalara ve SD Karta İzin Ver")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickOptions, key = { it.path }) { option ->
                        val isMounted = option.mountUri in mountedUris
                        Surface(
                            onClick = { onMountLocalOption(option) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isMounted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_mount_${option.label.lowercase().replace(' ', '_')}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (option.isRemovableSd) Icons.Default.SdStorage else Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (isMounted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isMounted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (isMounted) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = if (isMounted) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = if (isMounted) "Bağlı" else "Ekle",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onDismiss(); onLaunchSafFolderPicker() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Android Klasör Seçici (SAF) ile Özel Klasör Seç")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
