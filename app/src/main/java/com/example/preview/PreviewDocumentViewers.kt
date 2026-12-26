package com.example.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.SafFileItem
import com.example.ui.components.ZarOutlinedTextField
import com.example.ui.components.braunSignalOrange
import com.example.ui.components.rememberZarHaptics
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun ZoomableTextCodePreview(
    content: FilePreviewContent.TextCodeContent,
    hapticEnabled: Boolean,
    onCopy: () -> Unit
) {
    val zarColors = LocalZarColors.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val csvListState = rememberLazyListState()
    val hScroll = rememberScrollState()

    var fontSizeSp by remember { mutableFloatStateOf(13f) }
    var wordWrap by remember(content.file.documentUri) {
        mutableStateOf(content.isMarkdown || !PreviewSyntaxHighlighter.isCodeExtension(content.file.extension))
    }
    var renderMarkdown by remember(content.file.documentUri) { mutableStateOf(content.isMarkdown) }
    var showSearch by remember(content.file.documentUri) { mutableStateOf(false) }
    var searchQuery by remember(content.file.documentUri) { mutableStateOf("") }
    var activeMatchIdx by remember(content.file.documentUri) { mutableIntStateOf(0) }

    val isCsv = content.csvRows.isNotEmpty()
    val lines = remember(content.text) { content.text.lines() }

    val matchingIndices = remember(isCsv, lines, content.csvRows, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else {
            val q = searchQuery.lowercase()
            if (isCsv) {
                content.csvRows.mapIndexedNotNull { idx, row ->
                    if (row.any { it.lowercase().contains(q) }) idx else null
                }
            } else {
                lines.mapIndexedNotNull { idx, line ->
                    if (line.lowercase().contains(q)) idx else null
                }
            }
        }
    }

    LaunchedEffect(matchingIndices, isCsv) {
        activeMatchIdx = 0
        matchingIndices.firstOrNull()?.let { firstIdx ->
            if (isCsv) csvListState.animateScrollToItem(firstIdx)
            else listState.animateScrollToItem(firstIdx)
        }
    }

    val keywordColor = zarColors.domainToken
    val stringColor = zarColors.success
    val commentColor = MaterialTheme.colorScheme.outline
    val numberColor = zarColors.pipeToken
    val matchBgColor = MaterialTheme.colorScheme.tertiaryContainer
    val matchFgColor = MaterialTheme.colorScheme.onTertiaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pinchOnlyZoom { zoom ->
                fontSizeSp = (fontSizeSp * zoom).coerceIn(10f, 26f)
            }
            .padding(horizontal = 12.dp)
    ) {
        if (content.truncated) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Text(
                    text = "Büyük dosya · ilk 256 KB önizleniyor",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (isCsv) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                LazyColumn(
                    state = csvListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(hScroll)
                        .padding(10.dp)
                ) {
                    itemsIndexed(content.csvRows) { rowIdx, row ->
                        val isCurrentSearchRow = matchingIndices.getOrNull(activeMatchIdx) == rowIdx
                        val isAnySearchRow = searchQuery.isNotBlank() && rowIdx in matchingIndices
                        Row(
                            modifier = Modifier
                                .background(
                                    when {
                                        isCurrentSearchRow -> braunSignalOrange().copy(alpha = 0.22f)
                                        isAnySearchRow -> matchBgColor.copy(alpha = 0.45f)
                                        rowIdx == 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        rowIdx % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                                        else -> Color.Transparent
                                    },
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(vertical = 5.dp, horizontal = 8.dp)
                        ) {
                            row.forEach { cell ->
                                Text(
                                    text = highlightInlineMatches(cell, searchQuery, matchBgColor, matchFgColor),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    fontWeight = if (rowIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier
                                        .width(124.dp)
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
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (wordWrap || renderMarkdown) Modifier else Modifier.horizontalScroll(hScroll))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (renderMarkdown) 4.dp else 1.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isCurrentSearchLine = matchingIndices.getOrNull(activeMatchIdx) == index
                        if (renderMarkdown) {
                            MarkdownLineView(
                                line = line,
                                baseFontSp = fontSizeSp,
                                searchQuery = searchQuery,
                                matchBgColor = matchBgColor,
                                matchFgColor = matchFgColor,
                                isHighlightedLine = isCurrentSearchLine
                            )
                        } else {
                            val highlighted = remember(line, searchQuery, content.file.extension) {
                                PreviewSyntaxHighlighter.highlightLine(
                                    line = line,
                                    extension = content.file.extension,
                                    searchQuery = searchQuery,
                                    keywordColor = keywordColor,
                                    stringColor = stringColor,
                                    commentColor = commentColor,
                                    numberColor = numberColor,
                                    matchBgColor = matchBgColor,
                                    matchFgColor = matchFgColor
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .then(if (wordWrap) Modifier.fillMaxWidth() else Modifier)
                                    .background(
                                        if (isCurrentSearchLine) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                        else Color.Transparent,
                                        RoundedCornerShape(5.dp)
                                    )
                                    .padding(vertical = 1.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%4d", index + 1),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = (fontSizeSp - 1.5f).coerceAtLeast(9.5f).sp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(end = 9.dp)
                                )
                                Text(
                                    text = highlighted,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = wordWrap
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable Thumb-Zone In-File Search Bar
        AnimatedVisibility(visible = showSearch) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ZarOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    labelText = "Dosya içinde ara...",
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_text_search_input")
                )
                if (matchingIndices.isNotEmpty()) {
                    Text(
                        text = "${activeMatchIdx + 1}/${matchingIndices.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    IconButton(onClick = {
                        zarHaptics.tick()
                        activeMatchIdx = (activeMatchIdx - 1 + matchingIndices.size) % matchingIndices.size
                        scope.launch {
                            if (isCsv) csvListState.animateScrollToItem(matchingIndices[activeMatchIdx])
                            else listState.animateScrollToItem(matchingIndices[activeMatchIdx])
                        }
                    }) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Önceki eşleşme", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = {
                        zarHaptics.tick()
                        activeMatchIdx = (activeMatchIdx + 1) % matchingIndices.size
                        scope.launch {
                            if (isCsv) csvListState.animateScrollToItem(matchingIndices[activeMatchIdx])
                            else listState.animateScrollToItem(matchingIndices[activeMatchIdx])
                        }
                    }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Sonraki eşleşme", modifier = Modifier.size(19.dp))
                    }
                }
            }
        }

        // Minimalist Icon-Only Thumb-Zone Text Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    zarHaptics.tick()
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                },
                modifier = Modifier.testTag("preview_toggle_search_btn")
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Dosya içinde ara",
                    tint = if (showSearch) braunSignalOrange() else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            if (content.isMarkdown) {
                IconButton(
                    onClick = {
                        zarHaptics.tick()
                        renderMarkdown = !renderMarkdown
                    },
                    modifier = Modifier.testTag("preview_toggle_markdown_btn")
                ) {
                    Icon(
                        if (renderMarkdown) Icons.Default.Code else Icons.AutoMirrored.Filled.Article,
                        contentDescription = if (renderMarkdown) "Ham kaynak" else "Markdown görünümü",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            } else if (!isCsv) {
                IconButton(
                    onClick = {
                        zarHaptics.tick()
                        wordWrap = !wordWrap
                    },
                    modifier = Modifier.testTag("preview_toggle_wrap_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.WrapText,
                        contentDescription = "Satır kaydırma",
                        tint = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(onClick = {
                zarHaptics.tick()
                fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(10f)
            }) {
                Icon(Icons.Default.Remove, contentDescription = "Yazıyı küçült", modifier = Modifier.size(18.dp))
            }
            Text(
                text = "${fontSizeSp.toInt()}sp",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = {
                zarHaptics.tick()
                fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(26f)
            }) {
                Icon(Icons.Default.Add, contentDescription = "Yazıyı büyüt", modifier = Modifier.size(18.dp))
            }
            Text(
                text = if (isCsv) "${content.csvRows.size} satır" else "${content.lineCount} satır",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            IconButton(
                onClick = {
                    zarHaptics.tick()
                    onCopy()
                },
                modifier = Modifier.testTag("preview_copy_text_btn")
            ) {
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "Tüm metni kopyala",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun highlightInlineMatches(
    text: String,
    query: String,
    bgColor: Color,
    fgColor: Color
) = buildAnnotatedString {
    if (query.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    val lower = text.lowercase()
    val q = query.lowercase()
    var cursor = 0
    while (cursor < text.length) {
        val hit = lower.indexOf(q, cursor)
        if (hit < 0) {
            append(text.substring(cursor))
            break
        }
        if (hit > cursor) append(text.substring(cursor, hit))
        withStyle(SpanStyle(background = bgColor, color = fgColor, fontWeight = FontWeight.Bold)) {
            append(text.substring(hit, (hit + q.length).coerceAtMost(text.length)))
        }
        cursor = hit + q.length
    }
}

@Composable
private fun MarkdownLineView(
    line: String,
    baseFontSp: Float,
    searchQuery: String,
    matchBgColor: Color,
    matchFgColor: Color,
    isHighlightedLine: Boolean
) {
    val trimmed = line.trimStart()
    val rowBg = if (isHighlightedLine) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent
    when {
        trimmed.startsWith("### ") -> Text(
            text = highlightInlineMatches(trimmed.removePrefix("### "), searchQuery, matchBgColor, matchFgColor),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.background(rowBg, RoundedCornerShape(4.dp))
        )
        trimmed.startsWith("## ") -> Text(
            text = highlightInlineMatches(trimmed.removePrefix("## "), searchQuery, matchBgColor, matchFgColor),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.background(rowBg, RoundedCornerShape(4.dp))
        )
        trimmed.startsWith("# ") -> Text(
            text = highlightInlineMatches(trimmed.removePrefix("# "), searchQuery, matchBgColor, matchFgColor),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.background(rowBg, RoundedCornerShape(4.dp))
        )
        trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .background(rowBg, RoundedCornerShape(4.dp))
                .padding(start = 6.dp)
        ) {
            Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(
                text = highlightInlineMatches(trimmed.drop(2), searchQuery, matchBgColor, matchFgColor),
                fontSize = baseFontSp.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        trimmed.startsWith("> ") -> Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = highlightInlineMatches(trimmed.removePrefix("> "), searchQuery, matchBgColor, matchFgColor),
                fontSize = baseFontSp.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        trimmed.startsWith("```") -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        else -> Text(
            text = highlightInlineMatches(line, searchQuery, matchBgColor, matchFgColor),
            fontSize = baseFontSp.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.background(rowBg, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
internal fun ZipArchivePreview(
    content: FilePreviewContent.ArchiveContent,
    onInspectArchive: (() -> Unit)?
) {
    var filterQuery by remember(content.file.documentUri) { mutableStateOf("") }
    val filteredEntries = remember(content.entries, filterQuery) {
        if (filterQuery.isBlank()) content.entries
        else {
            val q = filterQuery.trim().lowercase()
            content.entries.filter { it.name.lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.FolderZip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${filteredEntries.size}/${content.totalEntries} öğe",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier.weight(1f)
                )
                if (onInspectArchive != null) {
                    IconButton(
                        onClick = onInspectArchive,
                        modifier = Modifier.testTag("preview_extract_archive_btn")
                    ) {
                        Icon(
                            Icons.Default.Unarchive,
                            contentDescription = "Arşivi çıkart ve incele",
                            tint = braunSignalOrange(),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (content.entries.size > 6) {
            ZarOutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                labelText = "Arşiv içinde ara...",
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(filteredEntries, key = { it.name }) { entry ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = if (entry.isDirectory) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!entry.isDirectory) {
                            Text(
                                text = SafFileItem.formatBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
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
internal fun BinaryMetaPreview(
    content: FilePreviewContent.BinaryContent,
    onCopyHash: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Dosya Meta Verileri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("MIME: ${content.file.mimeType}", style = MaterialTheme.typography.bodySmall)
                Text("Boyut: ${content.file.formattedSize}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SHA-256: ${content.sha256Short}…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onCopyHash,
                        modifier = Modifier.testTag("preview_copy_sha_btn")
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "SHA-256 özetini kopyala",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (content.hexRows.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("Hex | ASCII", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(2.dp))
                    content.hexRows.forEach { (hex, ascii) ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hex,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                softWrap = false
                            )
                            Text(
                                text = ascii,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
