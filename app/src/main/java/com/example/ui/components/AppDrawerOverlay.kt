package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * Minimalist A-Z Quick App Drawer overlay:
 * - Zero home-screen clutter: opens only via gesture or menu with clean parked focus (no unwanted IME pop).
 * - Morphic Wave-Dock A-Z scrubber: letters ripple & bulge smoothly leftward around the user's thumb via GPU graphicsLayer.
 * - Instant fuzzy filter bar at thumb level (bottom) + Back dismissal.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    apps: List<InstalledApp>,
    fuzzyEnabled: Boolean,
    highlightEnabled: Boolean,
    hapticEnabled: Boolean,
    leftHandedMode: Boolean = false,
    onLaunchApp: (InstalledApp) -> Unit,
    onPreviewApp: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }

    val visualStyle = LocalZarVisualStyle.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val parkFocusRequester = remember { FocusRequester() }
    val smartIme = rememberZarSmartKeyboardController()

    var query by remember { mutableStateOf("") }
    var activeScrubLetter by remember { mutableStateOf<String?>(null) }
    var activeScrubFloatIdx by remember { mutableFloatStateOf(-10f) }

    // Keep keyboard tucked away until user explicitly taps the bottom filter field
    LaunchedEffect(Unit) {
        smartIme.hide(parkOn = parkFocusRequester)
    }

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
        FocusParkingNode(parkFocusRequester)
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
                val dismissImeScroll = rememberDismissImeOnScrollConnection()
                val hasScrubber = letters.size > 4 && query.isBlank()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(dismissImeScroll)
                        .fadingVerticalEdges(topFadeHeight = 18.dp, bottomFadeHeight = 14.dp)
                        .padding(
                            start = if (hasScrubber && leftHandedMode) 46.dp else 14.dp,
                            end = if (hasScrubber && !leftHandedMode) 46.dp else 14.dp
                        ),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tactilePressScale(interactionSource = rowInteraction, pressedScale = 0.985f)
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    interactionSource = rowInteraction,
                                    indication = ripple(),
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

                // Morphic Wave-Dock A-Z scrubber (GPU-only graphicsLayer ripple)
                if (letters.size > 4 && query.isBlank()) {
                    var railHeightPx by remember { mutableIntStateOf(1) }
                    val maxBulgePx = with(density) { 20.dp.toPx() }
                    Column(
                        modifier = Modifier
                            .align(if (leftHandedMode) Alignment.CenterStart else Alignment.CenterEnd)
                            .fillMaxHeight(0.86f)
                            .width(40.dp)
                            .padding(
                                start = if (leftHandedMode) 4.dp else 0.dp,
                                end = if (leftHandedMode) 0.dp else 4.dp
                            )
                            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
                            .pointerInput(letters, sectionHeaders) {
                                fun updateScrub(yPos: Float) {
                                    val frac = (yPos / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
                                    val floatIdx = frac * letters.lastIndex.coerceAtLeast(1)
                                    activeScrubFloatIdx = floatIdx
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
                                detectVerticalDragGestures(
                                    onDragStart = { start -> updateScrub(start.y) },
                                    onDragEnd = {
                                        activeScrubLetter = null
                                        activeScrubFloatIdx = -10f
                                    },
                                    onDragCancel = {
                                        activeScrubLetter = null
                                        activeScrubFloatIdx = -10f
                                    },
                                    onVerticalDrag = { change, _ ->
                                        change.consume()
                                        updateScrub(change.position.y)
                                    }
                                )
                            },
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        letters.forEachIndexed { idx, letter ->
                            val isSelected = activeScrubLetter == letter
                            val targetWave = if (activeScrubLetter != null) {
                                val dist = abs(idx - activeScrubFloatIdx)
                                if (dist < 2.6f) ((1f + cos(PI.toFloat() * dist / 2.6f)) * 0.5f).coerceIn(0f, 1f) else 0f
                            } else 0f
                            val wave by animateFloatAsState(
                                targetValue = targetWave,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "az_wave_$idx"
                            )
                            Text(
                                text = letter,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected || wave > 0.55f) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f + wave * 0.28f)
                                },
                                modifier = Modifier.graphicsLayer {
                                    translationX = if (leftHandedMode) wave * maxBulgePx else -wave * maxBulgePx
                                    val scale = 1f + wave * 0.52f
                                    scaleX = scale
                                    scaleY = scale
                                }
                            )
                        }
                    }
                }

                // Floating glass letter bubble while scrubbing
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeScrubLetter != null,
                    enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.78f, animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.82f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = activeScrubLetter.orEmpty(),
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
