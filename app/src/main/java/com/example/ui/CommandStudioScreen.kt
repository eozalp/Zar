package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.app.Activity
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.grammar.UserGrammarEngine
import com.example.system.HomeGestureTrigger
import com.example.system.ZarCapability
import com.example.ui.components.PermissionCapabilityRow
import com.example.ui.components.ZarOutlinedTextField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.ZarThemeMode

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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Calm top header (navigation lives in the bottom thumb bar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(stringResource(R.string.studio_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${state.installedAppCount} uygulama · ${state.contactCount} kişi · ${state.indexedFileCount} dosya",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Live Android Permissions & System Capabilities Audit Card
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

                // 3b. Configurable Home Screen Gestures Card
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

                // 3c. Resizable Widgets & Wallpaper Studio Card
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

                // 4. Consistency-Checked Grammar Rule & Macro Builder Card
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

                            ZarOutlinedTextField(
                                value = newTrigger,
                                onValueChange = { newTrigger = it },
                                labelText = "Kural eki veya kısayol (örn. .film, .güvenli, gece)",
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("macro_trigger_input")
                            )
                            ZarOutlinedTextField(
                                value = newExpansion,
                                onValueChange = { newExpansion = it },
                                labelText = "Hedef gramer zinciri (örn. .vid.big.size veya .w Annem '\$*')",
                                singleLine = false,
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
                                Switch(checked = newPinned, onCheckedChange = { newPinned = it })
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

                // 6. Theme & Wi-Fi Preferences Card
                item(key = "preferences_card") {
                    StudioCard(title = "Görünüm ve Wi-Fi Tercihleri") {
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
                            PreferenceToggleRow(
                                label = "Dokunsal Geri Bildirim (Haptic)",
                                subtitle = "Tamamlama ve jestlerde hafif titreşim",
                                checked = state.preferences.hapticFeedback,
                                onCheckedChange = viewModel::setHapticFeedback
                            )
                            PreferenceToggleRow(
                                label = "Çift Dokunuşla Ekran Kilidi",
                                subtitle = "Ana ekranda boş alana çift dokununca ekranı kilitler (Device Admin)",
                                checked = state.preferences.doubleTapToLock,
                                onCheckedChange = { enabled -> viewModel.setDoubleTapToLock(enabled, activity) }
                            )
                        }
                    }
                }
            }

            // Bottom thumb-zone action bar (one-handed Back + quick actions)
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
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
