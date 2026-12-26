package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.grammar.FileFilterFacet
import com.example.grammar.SortFacet
import com.example.system.FolderEntry
import com.example.system.SafFileItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle

private enum class FileDockDrawer { NONE, SORT, FILTER }

private data class SortOptionSpec(
    val facet: SortFacet,
    val shortLabel: String,
    val pillLabel: String
)

private val FILE_SORT_OPTIONS = listOf(
    SortOptionSpec(SortFacet.NEWEST, "↓ YENİ", "Yeni ↓"),
    SortOptionSpec(SortFacet.OLDEST, "↑ ESKİ", "Eski ↑"),
    SortOptionSpec(SortFacet.SIZE_DESC, "↓ BOYUT", "Büyük ↓"),
    SortOptionSpec(SortFacet.SIZE_ASC, "↑ BOYUT", "Küçük ↑"),
    SortOptionSpec(SortFacet.AZ, "A→Z", "A→Z"),
    SortOptionSpec(SortFacet.ZA, "Z→A", "Z→A"),
    SortOptionSpec(SortFacet.TYPE, "TÜR", "Tür")
)

private data class FilterOptionSpec(
    val facet: FileFilterFacet,
    val label: String
)

private val SECONDARY_FILTER_OPTIONS = listOf(
    FilterOptionSpec(FileFilterFacet.TODAY, "Bugün"),
    FilterOptionSpec(FileFilterFacet.WEEK, "7 Gün"),
    FilterOptionSpec(FileFilterFacet.MONTH, "30 Gün"),
    FilterOptionSpec(FileFilterFacet.BIG, ">5 MB"),
    FilterOptionSpec(FileFilterFacet.HUGE, ">50 MB"),
    FilterOptionSpec(FileFilterFacet.SMALL, "<1 MB"),
    FilterOptionSpec(FileFilterFacet.AUDIO, "Ses"),
    FilterOptionSpec(FileFilterFacet.DUPLICATES, "Yinelenen")
)

private val BAND_CATEGORIES: List<Pair<String, FileFilterFacet?>> = listOf(
    "TÜM" to null,
    "IMG" to FileFilterFacet.IMAGE,
    "VID" to FileFilterFacet.VIDEO,
    "DOC" to FileFilterFacet.DOCUMENT,
    "KOD" to FileFilterFacet.CODE,
    "ZIP" to FileFilterFacet.ARCHIVE
)

/**
 * Unified, Braun/Dieter Rams–inspired thumb-zone File Control Dock.
 * Consolidates breadcrumbs/status, 7-way sorting, multi-dimensional filtering,
 * quick utility icons (SD, Wi-Fi, New Folder, ZIP), and the 6-band mechanical category selector
 * into one tight, low-profile instrument right above the Command Capsule.
 */
@Composable
fun FileControlDock(
    fileCount: Int,
    folderCount: Int,
    totalBytes: Long,
    activeFilters: Set<FileFilterFacet>,
    activeSort: SortFacet?,
    hasSearchQuery: Boolean,
    folderStack: List<FolderEntry>,
    copiedItemLabel: String?,
    hapticEnabled: Boolean,
    onSelectCategory: (FileFilterFacet?) -> Unit,
    onSelectSort: (SortFacet) -> Unit,
    onToggleSecondaryFilter: (FileFilterFacet) -> Unit,
    onRemoveFilter: (FileFilterFacet) -> Unit,
    onClearAllFilters: () -> Unit,
    onNavigateBack: () -> Unit,
    onJumpToFolderIndex: (Int) -> Unit,
    onExitToRoot: () -> Unit,
    onPasteCopied: () -> Unit,
    onClearCopied: () -> Unit,
    onCreateSubfolder: () -> Unit,
    onZipCurrentFolder: () -> Unit,
    onServeWifi: () -> Unit,
    onMountFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zarHaptics = rememberZarHaptics(enabled = hapticEnabled)
    val visualStyle = LocalZarVisualStyle.current
    val signalOrange = braunSignalOrange()
    var activeDrawer by remember { mutableStateOf(FileDockDrawer.NONE) }

    val activeSecondaryFilters = remember(activeFilters) {
        SECONDARY_FILTER_OPTIONS.filter { it.facet in activeFilters }
    }
    val hasActiveModifiers = activeSecondaryFilters.isNotEmpty()
    val hasAnyFilterOrSort = activeFilters.isNotEmpty() || activeSort != null || hasSearchQuery

    val activeBandIndex = remember(activeFilters) {
        when {
            FileFilterFacet.IMAGE in activeFilters -> 1
            FileFilterFacet.VIDEO in activeFilters -> 2
            FileFilterFacet.DOCUMENT in activeFilters -> 3
            FileFilterFacet.CODE in activeFilters -> 4
            FileFilterFacet.ARCHIVE in activeFilters -> 5
            else -> 0
        }
    }

    val effectiveSort = activeSort ?: SortFacet.NEWEST
    val activeSortSpec = remember(effectiveSort) {
        FILE_SORT_OPTIONS.firstOrNull { it.facet == effectiveSort } ?: FILE_SORT_OPTIONS.first()
    }
    val isNonDefaultSort = activeSort != null && activeSort != SortFacet.NEWEST

    val dockBg = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
        alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.88f)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = dockBg,
        tonalElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("file_control_dock")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Optional Paste Strip when inside a folder with a copied item
            if (folderStack.isNotEmpty() && copiedItemLabel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = {
                            zarHaptics.tick()
                            onPasteCopied()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("folder_paste_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Yapıştır: $copiedItemLabel",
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

            // 2. Collapsible 7-Way Sort Drawer
            AnimatedVisibility(
                visible = activeDrawer == FileDockDrawer.SORT,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("file_sort_drawer"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(FILE_SORT_OPTIONS, key = { it.facet.name }) { opt ->
                        val selected = opt.facet == effectiveSort
                        DockChoiceChip(
                            label = opt.pillLabel,
                            selected = selected,
                            accentColor = signalOrange,
                            testTag = "file_sort_opt_${opt.facet.name.lowercase()}",
                            onClick = {
                                zarHaptics.tick()
                                onSelectSort(opt.facet)
                                activeDrawer = FileDockDrawer.NONE
                            }
                        )
                    }
                }
            }

            // 3. Collapsible Multi-Dimensional Filter Drawer
            AnimatedVisibility(
                visible = activeDrawer == FileDockDrawer.FILTER,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("file_filter_drawer"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(SECONDARY_FILTER_OPTIONS, key = { it.facet.name }) { opt ->
                        val selected = opt.facet in activeFilters
                        DockChoiceChip(
                            label = opt.label,
                            selected = selected,
                            accentColor = signalOrange,
                            testTag = "file_filter_opt_${opt.facet.name.lowercase()}",
                            onClick = {
                                zarHaptics.tick()
                                onToggleSecondaryFilter(opt.facet)
                            }
                        )
                    }
                    if (hasAnyFilterOrSort) {
                        item(key = "clear_all") {
                            DockChoiceChip(
                                label = "Temizle",
                                selected = false,
                                isReset = true,
                                accentColor = signalOrange,
                                testTag = "file_filter_clear_all",
                                onClick = {
                                    zarHaptics.eject()
                                    onClearAllFilters()
                                    activeDrawer = FileDockDrawer.NONE
                                }
                            )
                        }
                    }
                }
            }

            // 4. Primary Compact Status / Breadcrumb + Sort + Filter + Utility Icon Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (folderStack.isNotEmpty()) {
                    // Inside folder: Back button + scrollable compact breadcrumbs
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
                            tint = signalOrange,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    LazyRow(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        item(key = "crumb_root") {
                            BreadcrumbChip(
                                label = "Kök",
                                isCurrent = false,
                                onClick = {
                                    zarHaptics.eject()
                                    onExitToRoot()
                                }
                            )
                        }
                        itemsIndexed(folderStack, key = { idx, f -> "${idx}_${f.id}" }) { idx, folder ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(14.dp)
                                )
                                val isCurrent = idx == folderStack.lastIndex
                                BreadcrumbChip(
                                    label = folder.name,
                                    isCurrent = isCurrent,
                                    onClick = {
                                        if (!isCurrent) {
                                            zarHaptics.tick()
                                            onJumpToFolderIndex(idx)
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // At root: compact mono telemetry + inline removable active secondary filter tags
                    val summaryLabel = remember(fileCount, folderCount, totalBytes) {
                        buildString {
                            append(fileCount)
                            if (totalBytes > 0L) {
                                append(" · ")
                                append(SafFileItem.formatBytes(totalBytes))
                            } else if (folderCount > 0) {
                                append(" · ")
                                append("$folderCount kl.")
                            }
                        }
                    }
                    LazyRow(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        item(key = "summary_metric") {
                            Text(
                                text = summaryLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        items(activeSecondaryFilters, key = { "active_${it.facet.name}" }) { activeOpt ->
                            RemovableFilterTag(
                                label = activeOpt.label,
                                onRemove = {
                                    zarHaptics.tick()
                                    onRemoveFilter(activeOpt.facet)
                                }
                            )
                        }
                    }
                }

                // Compact Sort Trigger Pill (48dp touch height via minimumInteractiveComponentSize)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) {
                            zarHaptics.tick()
                            activeDrawer = if (activeDrawer == FileDockDrawer.SORT) FileDockDrawer.NONE else FileDockDrawer.SORT
                        }
                        .semantics { contentDescription = "Sıralama: ${activeSortSpec.pillLabel}" }
                        .testTag("file_sort_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (activeDrawer == FileDockDrawer.SORT || isNonDefaultSort) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = if (isNonDefaultSort || activeDrawer == FileDockDrawer.SORT) signalOrange
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = activeSortSpec.shortLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNonDefaultSort || activeDrawer == FileDockDrawer.SORT) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }

                // Compact Multi-Filter Toggle IconButton (with Signal Orange LED when filters active)
                IconButton(
                    onClick = {
                        zarHaptics.tick()
                        activeDrawer = if (activeDrawer == FileDockDrawer.FILTER) FileDockDrawer.NONE else FileDockDrawer.FILTER
                    },
                    modifier = Modifier.testTag("file_filter_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Gelişmiş filtreler",
                            tint = if (activeDrawer == FileDockDrawer.FILTER || hasActiveModifiers) signalOrange
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        if (hasActiveModifiers) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(signalOrange)
                            )
                        }
                    }
                }

                // Context Utility Icons (minimalist icons only — zero verbose labels!)
                if (folderStack.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            zarHaptics.tick()
                            onCreateSubfolder()
                        },
                        modifier = Modifier.testTag("folder_new_btn")
                    ) {
                        Icon(
                            Icons.Default.CreateNewFolder,
                            contentDescription = "Yeni klasör oluştur",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            zarHaptics.tick()
                            onZipCurrentFolder()
                        },
                        modifier = Modifier.testTag("folder_zip_btn")
                    ) {
                        Icon(
                            Icons.Default.FolderZip,
                            contentDescription = "Klasörü ZIP yap ve paylaş",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            zarHaptics.tick()
                            onMountFolder()
                        },
                        modifier = Modifier.testTag("mount_folder_btn")
                    ) {
                        Icon(
                            Icons.Default.SdStorage,
                            contentDescription = "SD Kart veya klasör bağla",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        zarHaptics.tick()
                        onServeWifi()
                    },
                    modifier = Modifier.testTag(if (folderStack.isNotEmpty()) "folder_wifi_btn" else "serve_wifi_btn")
                ) {
                    Icon(
                        Icons.Default.WifiTethering,
                        contentDescription = "Wi-Fi ile paylaş",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 5. Compact 6-Band Mechanical Category Rail (TÜM · IMG · VID · DOC · KOD · ZIP)
            BraunBandSelector(
                labels = remember { BAND_CATEGORIES.map { it.first } },
                selectedIndex = activeBandIndex,
                onSelectIndex = { idx ->
                    val target = BAND_CATEGORIES.getOrNull(idx)?.second
                    onSelectCategory(target)
                },
                hapticEnabled = hapticEnabled,
                modifier = Modifier.fillMaxWidth(),
                testTag = "file_band_selector"
            )
        }
    }
}

/**
 * Clean, compact empty state shown when filters or search yield 0 files and 0 folders,
 * providing a 1-tap escape hatch to clear filters instead of a blank screen.
 */
@Composable
fun FileEmptyStateCard(
    hasFiltersOrSearch: Boolean,
    inFolderName: String?,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("file_empty_state")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FilterAltOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (inFolderName != null) {
                        "$inFolderName içinde eşleşen öğe yok"
                    } else {
                        "Eşleşen dosya bulunamadı"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasFiltersOrSearch) {
                    Text(
                        text = "Aktif filtre veya aramayı sıfırlayabilirsin",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (hasFiltersOrSearch) {
                Surface(
                    onClick = onClearFilters,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("file_empty_clear_btn")
                ) {
                    Text(
                        text = "Temizle",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockChoiceChip(
    label: String,
    selected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    isReset: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = when {
                selected -> MaterialTheme.colorScheme.primaryContainer
                isReset -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)) else null
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        selected -> MaterialTheme.colorScheme.onPrimaryContainer
                        isReset -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BreadcrumbChip(
    label: String,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !isCurrent, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun RemovableFilterTag(
    label: String,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onRemove)
            .semantics { contentDescription = "$label filtresini kaldır" },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}
