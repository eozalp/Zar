package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeNestedScroll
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.grammar.SmartSearchMatcher
import com.example.grammar.ZarTokenizer
import com.example.system.InstalledApp
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.launch

/**
 * Minimalist A-Z Quick App Drawer overlay:
 * - Zero home-screen clutter: opens only via gesture (e.g. Swipe Up/Left) or menu.
 * - Right-edge alphabetical thumb scrubber for instant 1-handed jumping.
 * - Instant fuzzy filter bar at thumb level (bottom) + Back dismissal.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    apps: List<InstalledApp>,
    fuzzyEnabled: Boolean,
    highlightEnabled: Boolean,
    hapticEnabled: Boolean,
    onLaunchApp: (InstalledApp) -> Unit,
    onPreviewApp: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }

    val visualStyle = LocalZarVisualStyle.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    var activeScrubLetter by remember { mutableStateOf<String?>(null) }

    val filteredApps = remember(apps, query, fuzzyEnabled) {
        val sorted = apps.sortedBy { it.normalizedLabel }
        val normQ = ZarTokenizer.normalize(query.trim())
        if (normQ.isBlank()) sorted
        else sorted.mapNotNull { app ->
            val kind = SmartSearchMatcher.match(app.label, app.normalizedLabel, normQ, fuzzyEnabled)
            if (kind == SmartSearchMatcher.MatchKind.NONE) null else app to kind.baseScore
        }.sortedByDescending { it.second }.map { it.first }
    }

    val sectionHeaders = remember(filteredApps) {
        val map = LinkedHashMap<String, Int>()
        filteredApps.forEachIndexed { idx, app ->
            val first = app.label.trim().firstOrNull()?.uppercaseChar()
            val key = if (first != null && first.isLetter()) first.toString() else "#"
            if (key !in map) map[key] = idx
        }
        map
    }
    val letters = remember(sectionHeaders) { sectionHeaders.keys.toList() }

    val backdropColor = MaterialTheme.colorScheme.background.copy(
        alpha = if (visualStyle.translucentSurfaces) 0.94f else 1.0f
    )
    val highlightColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("az_app_drawer_overlay"),
        color = backdropColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("app_drawer_close_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kapat")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Uygulamalar (${filteredApps.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (query.isNotBlank()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Temizle")
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .imeNestedScroll()
                        .padding(start = 14.dp, end = if (letters.size > 4 && query.isBlank()) 44.dp else 14.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { onPreviewApp(app) }
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("drawer_app_${app.packageName}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = app.label.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = remember(app.label, query, highlightEnabled, highlightColor) {
                                    SmartSearchMatcher.highlightText(app.label, query, highlightColor, highlightEnabled)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right-edge alphabetical fast thumb scrubber
                if (letters.size > 4 && query.isBlank()) {
                    var railHeightPx by remember { mutableStateOf(1) }
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(0.86f)
                            .width(36.dp)
                            .padding(end = 4.dp)
                            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
                            .pointerInput(letters, sectionHeaders) {
                                detectVerticalDragGestures(
                                    onDragEnd = { activeScrubLetter = null },
                                    onDragCancel = { activeScrubLetter = null },
                                    onVerticalDrag = { change, _ ->
                                        change.consume()
                                        val frac = (change.position.y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
                                        val idx = (frac * letters.size).toInt().coerceIn(0, letters.lastIndex)
                                        val letter = letters[idx]
                                        if (letter != activeScrubLetter) {
                                            activeScrubLetter = letter
                                            if (hapticEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            sectionHeaders[letter]?.let { targetIdx ->
                                                scope.launch { listState.scrollToItem(targetIdx) }
                                            }
                                        }
                                    }
                                )
                            },
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        letters.forEach { letter ->
                            val isSelected = activeScrubLetter == letter
                            Text(
                                text = letter,
                                fontSize = if (isSelected) 13.sp else 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Floating big letter indicator while scrubbing
                activeScrubLetter?.let { letter ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Bottom thumb-zone filter field
            ZarOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                labelText = "Uygulama filtrele...",
                singleLine = true,
                onSubmit = {
                    filteredApps.firstOrNull()?.let { first ->
                        onDismiss()
                        onLaunchApp(first)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("app_drawer_search_input")
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
