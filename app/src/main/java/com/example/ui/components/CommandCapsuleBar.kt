package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.grammar.ProactivePrediction
import com.example.grammar.RawTokenKind
import com.example.grammar.TokenChip
import com.example.grammar.ZarTokenizer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle
import com.example.ui.theme.ZarSemanticColors

private data class QuickDotItem(
    val token: String,
    val label: String,
    val icon: ImageVector,
    val fillText: String,
    val executeImmediately: Boolean
)

private val QUICK_DOT_ITEMS = listOf(
    QuickDotItem(".d", "Dosyalar", Icons.Default.Folder, ".d ", false),
    QuickDotItem(".m", "Mesaj", Icons.AutoMirrored.Filled.Message, ".m ", false),
    QuickDotItem(".fl", "Fener", Icons.Default.FlashlightOn, ".fl", true),
    QuickDotItem(".net", "Ağ", Icons.Default.Wifi, ".net", true),
    QuickDotItem(".pano", "Pano", Icons.Default.ContentPaste, ".pano", true),
    QuickDotItem(".çiz", "Çizim", Icons.Default.Brush, ".çiz", true)
)

enum class CapsulePrimaryAction { RUN, CALL, PREVIEW, WEB }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CommandCapsuleBar(
    inputText: String,
    prediction: ProactivePrediction,
    focusRequester: FocusRequester,
    hapticEnabled: Boolean,
    capsuleGesturesEnabled: Boolean = true,
    cursorScrubberEnabled: Boolean = true,
    dotQuickMenuEnabled: Boolean = true,
    capsuleAuraEnabled: Boolean = true,
    liveTokenPillsEnabled: Boolean = true,
    leftHandedMode: Boolean = false,
    isKeyboardOpen: Boolean = false,
    hasCalcResult: Boolean = false,
    calcValueText: String? = null,
    hasBangMatch: Boolean = false,
    primaryActionHint: CapsulePrimaryAction = CapsulePrimaryAction.RUN,
    onCopyCalcValue: (() -> Unit)? = null,
    onCopyHexColor: ((String) -> Unit)? = null,
    onInputChange: (String) -> Unit,
    onChipClick: (TokenChip) -> Unit,
    onQuickDotCommand: (String, Boolean) -> Unit = { text, _ -> onInputChange(text) },
    onAcceptGhost: () -> Boolean,
    onExecute: () -> Unit,
    onClear: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenNumpad: (() -> Unit)? = null,
    onHistoryPrev: () -> Boolean = { false },
    onHistoryNext: () -> Boolean = { false },
    onRecallLastCommand: () -> Boolean = { false },
    onCycleWorkspace: ((Int) -> Unit)? = null,
    onOpenAppDrawer: (() -> Unit)? = null,
    onTriggerIslandReach: (() -> Unit)? = null,
    onDismissKeyboard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val zarColors = LocalZarColors.current
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    val smartIme = rememberZarSmartKeyboardController()
    val activateInput: () -> Unit = {
        smartIme.openOn(focusRequester)
    }
    var isFocused by remember { mutableStateOf(false) }
    var dragDx by remember { mutableFloatStateOf(0f) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubCarryPx by remember { mutableFloatStateOf(0f) }
    var executePulseNonce by remember { mutableStateOf(0) }
    var executePulseActive by remember { mutableStateOf(false) }
    var lastClearedText by remember { mutableStateOf<String?>(null) }
    var showCommandFan by remember { mutableStateOf(false) }

    LaunchedEffect(executePulseNonce) {
        if (executePulseNonce > 0) {
            executePulseActive = true
            kotlinx.coroutines.delay(140L)
            executePulseActive = false
        }
    }

    // Modern Compose 1.7 TextFieldState — completely avoids CoreTextField /
    // LegacyCursorAnchorInfoController (fixes AOSP #343638941 NPE on Android 14/15).
    val textFieldState = rememberTextFieldState(initialText = inputText)
    val textScrollState = rememberScrollState()
    val pendingDispatched = remember { ArrayDeque<String>() }
    val latestInputText by rememberUpdatedState(inputText)
    val latestOnInputChange by rememberUpdatedState(onInputChange)

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            if (typed != latestInputText) {
                if (pendingDispatched.size >= 12) pendingDispatched.removeFirst()
                pendingDispatched.addLast(typed)
                latestOnInputChange(typed)
            }
        }
    }

    LaunchedEffect(inputText) {
        val idx = pendingDispatched.indexOf(inputText)
        if (idx >= 0) {
            repeat(idx + 1) { pendingDispatched.removeFirst() }
        } else if (textFieldState.text.toString() != inputText) {
            textFieldState.setTextAndPlaceCursorAtEnd(inputText)
        }
    }

    val liveText = textFieldState.text.toString()
    val isCommandMode = liveText.startsWith(".")
    val styledCommandText = remember(liveText, prediction.ghostSuffix, zarColors) {
        buildSyntaxAnnotatedString(liveText, prediction.ghostSuffix, zarColors)
    }
    // Inline Hex Color Swatch & Live Glass Color Wash detector (e.g. #FF5733 or #0af)
    val detectedHexColor = remember(liveText) { parseInlineHexColor(liveText) }

    // #6 Contextual color-morphing + breathing aura border (zero GPU cost when idle/unfocused)
    val targetAuraPrimary = when {
        detectedHexColor != null && visualStyle.eyecandyEnabled -> detectedHexColor.second
        hasCalcResult -> zarColors.success
        hasBangMatch -> MaterialTheme.colorScheme.tertiary
        isCommandMode -> zarColors.domainToken
        else -> zarColors.focusRingStart
    }
    val targetAuraSecondary = when {
        detectedHexColor != null && visualStyle.eyecandyEnabled -> detectedHexColor.second.copy(alpha = 0.72f)
        hasCalcResult -> zarColors.modifierToken
        hasBangMatch -> zarColors.pipeToken
        isCommandMode -> zarColors.focusRingMid
        else -> zarColors.focusRingEnd
    }
    val auraPrimary by animateColorAsState(
        targetValue = targetAuraPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "capsule_aura_primary"
    )
    val auraSecondary by animateColorAsState(
        targetValue = targetAuraSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "capsule_aura_secondary"
    )
    // Zero-idle-battery crystal hairline rim: smoothly morphs hue on state changes, 0 FPS at idle!
    val animatedFocusBrush: Brush = remember(auraPrimary, auraSecondary, zarColors, visualStyle.isDark, capsuleAuraEnabled) {
        if (capsuleAuraEnabled) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = if (visualStyle.isDark) 0.34f else 0.78f),
                    0.28f to auraPrimary.copy(alpha = if (visualStyle.isDark) 0.72f else 0.62f),
                    0.72f to auraSecondary.copy(alpha = if (visualStyle.isDark) 0.45f else 0.38f),
                    1.0f to zarColors.focusRingEnd.copy(alpha = if (visualStyle.isDark) 0.55f else 0.44f)
                )
            )
        } else {
            Brush.horizontalGradient(
                listOf(
                    auraPrimary.copy(alpha = 0.52f),
                    auraSecondary.copy(alpha = 0.30f),
                    zarColors.focusRingEnd.copy(alpha = 0.40f)
                )
            )
        }
    }

    val targetShadow by animateDpAsState(
        targetValue = if (isFocused) 4.dp else 1.5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "capsule_shadow"
    )

    val springEnter = if (visualStyle.springAnimationsEnabled) {
        fadeIn(tween(90)) + slideInVertically(
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessHigh
            )
        ) { it / 3 }
    } else {
        fadeIn(tween(70))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Live Morphing Token Pills (Lego-style removable command facets when composing .tokens)
        val composedDotTokens = remember(liveText, liveTokenPillsEnabled) {
            if (!liveTokenPillsEnabled || !liveText.startsWith(".") || liveText.length <= 2) {
                emptyList()
            } else {
                extractLiveTokenPills(liveText)
            }
        }
        val showLiveTokenPills = composedDotTokens.size >= 2 ||
            (composedDotTokens.size == 1 && (liveText.contains(' ') || liveText.endsWith('.')))

        AnimatedVisibility(
            visible = showLiveTokenPills,
            enter = springEnter,
            exit = fadeOut(tween(120))
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_token_pills_strip")
            ) {
                items(
                    items = composedDotTokens,
                    key = { "${it.startIndex}_${it.raw}" }
                ) { pill ->
                    val accent = when (pill.role) {
                        TokenPillRole.DOMAIN -> zarColors.domainToken
                        TokenPillRole.PIPE -> zarColors.pipeToken
                        TokenPillRole.MODIFIER -> zarColors.modifierToken
                    }
                    val pillBirthScale = remember {
                        Animatable(if (visualStyle.eyecandyEnabled && visualStyle.springAnimationsEnabled) 0.68f else 1f)
                    }
                    LaunchedEffect(pill.startIndex, pill.raw) {
                        if (visualStyle.eyecandyEnabled && visualStyle.springAnimationsEnabled) {
                            pillBirthScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessHigh
                                )
                            )
                        } else {
                            pillBirthScale.snapTo(1f)
                        }
                    }
                    val pillInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            zarHaptics.reject()
                            val updated = removeTokenRange(liveText, pill.startIndex, pill.endIndex)
                            textFieldState.setTextAndPlaceCursorAtEnd(updated)
                            onInputChange(updated)
                            activateInput()
                        },
                        interactionSource = pillInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.97f, glassAlpha = 0.92f)
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = accent.copy(alpha = if (visualStyle.isDark) 0.62f else 0.50f)
                        ),
                        modifier = Modifier
                            .animateItem(
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                            .graphicsLayer {
                                val s = pillBirthScale.value
                                scaleX = s
                                scaleY = s
                                alpha = s.coerceIn(0f, 1f)
                            }
                            .glassGlossSheen(
                                cornerRadius = 20.dp,
                                intensity = 0.85f,
                                accentTint = accent
                            )
                            .tactilePressScale(interactionSource = pillInteraction, pressedScale = 0.92f)
                            .testTag("live_token_pill_${pill.raw}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = pill.raw,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "${pill.raw} kaldır",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1b. Frosted Precision Instrument Intent & Fish-Shell Syntax Whisper Badge
        val dotSyntaxWhisper = remember(liveText, prediction.intentBadges.size) {
            if (prediction.intentBadges.size >= 2 || !liveText.startsWith(".") || liveText.length < 2) null
            else resolveDotSyntaxWhisper(liveText)
        }
        val showIntentBadge = prediction.intentBadges.size >= 2 || dotSyntaxWhisper != null
        AnimatedVisibility(
            visible = showIntentBadge,
            enter = springEnter,
            exit = fadeOut(tween(120))
        ) {
            val isSyntaxMode = prediction.intentBadges.size < 2 && dotSyntaxWhisper != null
            val summary = remember(prediction.intentBadges, dotSyntaxWhisper) {
                if (prediction.intentBadges.size >= 2) {
                    prediction.intentBadges.joinToString("  ·  ") { it.label }
                } else {
                    dotSyntaxWhisper.orEmpty()
                }
            }
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                        alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.90f)
                    ),
                    border = visualStyle.glassSpecularBorder()
                        ?: BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .glassGlossSheen(cornerRadius = 16.dp, intensity = 0.70f, accentTint = auraPrimary)
                        .testTag("live_intent_mirror")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(auraPrimary)
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = if (isSyntaxMode) JetBrainsMonoFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                            fontWeight = FontWeight.Medium,
                            color = if (isSyntaxMode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2a-0. Dot-Hold Command Fan (long-pressing the capsule leading icon opens 1-tap ergonomic fan)
        LaunchedEffect(liveText) {
            if (liveText.isNotEmpty() && showCommandFan) showCommandFan = false
        }
        AnimatedVisibility(
            visible = showCommandFan,
            enter = springEnter,
            exit = fadeOut(tween(110)) + slideOutVertically { it / 3 }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dot_hold_command_fan")
            ) {
                item(key = "fan_files") {
                    CommandFanChip(
                        token = ".d",
                        label = "Dosya",
                        icon = Icons.Default.Folder,
                        onClick = {
                            zarHaptics.tick()
                            showCommandFan = false
                            onQuickDotCommand(".d ", false)
                            activateInput()
                        }
                    )
                }
                item(key = "fan_cmd") {
                    CommandFanChip(
                        token = ".k",
                        label = "Komut",
                        icon = Icons.Default.Bolt,
                        onClick = {
                            zarHaptics.tick()
                            showCommandFan = false
                            onQuickDotCommand(".k ", false)
                            activateInput()
                        }
                    )
                }
                item(key = "fan_sketch") {
                    CommandFanChip(
                        token = ".çiz",
                        label = "Çizim",
                        icon = Icons.Default.Brush,
                        onClick = {
                            zarHaptics.confirm()
                            showCommandFan = false
                            onQuickDotCommand(".çiz", true)
                        }
                    )
                }
                if (onCycleWorkspace != null) {
                    item(key = "fan_space") {
                        CommandFanChip(
                            token = ".alan",
                            label = "Alan",
                            icon = Icons.Default.Layers,
                            onClick = {
                                zarHaptics.stage2Lock()
                                showCommandFan = false
                                onCycleWorkspace.invoke(1)
                            }
                        )
                    }
                }
                item(key = "fan_studio") {
                    CommandFanChip(
                        token = "Stüdyo",
                        label = "",
                        icon = Icons.Default.Tune,
                        onClick = {
                            zarHaptics.tick()
                            showCommandFan = false
                            onOpenStudio()
                        }
                    )
                }
            }
        }

        // 2a. #3 Instant Dot Quick Domain Strip (ONLY when user types single `.`)
        val showDotQuickMenu = dotQuickMenuEnabled && liveText == "." && !showCommandFan
        AnimatedVisibility(
            visible = showDotQuickMenu,
            enter = springEnter,
            exit = fadeOut(tween(110)) + slideOutVertically { it / 3 }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dot_quick_domain_strip")
            ) {
                items(QUICK_DOT_ITEMS, key = { it.token }) { item ->
                    Surface(
                        onClick = {
                            zarHaptics.tick()
                            onQuickDotCommand(item.fillText, item.executeImmediately)
                            if (!item.executeImmediately) {
                                activateInput()
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.84f)
                        ),
                        border = visualStyle.glassSpecularBorder(),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dot_quick_${item.token}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.token,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2b. Calm Proactive Next-Token Strip (when typing a command/pipe beyond single `.`)
        AnimatedVisibility(
            visible = !showDotQuickMenu && prediction.nextTokenChips.isNotEmpty(),
            enter = springEnter,
            exit = fadeOut(tween(120))
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("proactive_token_ribbon")
            ) {
                items(prediction.nextTokenChips, key = { "${it.insertText}_${it.displayLabel}" }) { chip ->
                    val containerColor = if (chip.isPipe) {
                        zarColors.pipeChipContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                    val labelColor = if (chip.isPipe) {
                        zarColors.pipeChipContent
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        onClick = {
                            zarHaptics.tick()
                            onChipClick(chip)
                            activateInput()
                        },
                        shape = CircleShape,
                        color = containerColor.copy(
                            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.91f)
                        ),
                        border = visualStyle.glassSpecularBorder(),
                        modifier = Modifier
                            .glassGlossSheen(cornerRadius = 20.dp, intensity = 0.78f)
                            .testTag("token_chip_${chip.displayLabel}")
                    ) {
                        Text(
                            text = chip.displayLabel,
                            fontFamily = if (chip.displayLabel.startsWith(".")) JetBrainsMonoFontFamily else MaterialTheme.typography.labelLarge.fontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // 3. Concentric Pill Wallpaper-Adaptive Capsule with Frosted Glass Rim & Subtle Live Aura
        val isMultiLineCandidate = liveText.length > 34 || liveText.contains('\n')
        val targetCornerDp = when {
            isMultiLineCandidate -> 24.dp
            hasCalcResult -> 26.dp
            isCommandMode -> 26.dp
            else -> 30.dp
        }
        val animatedCornerDp by animateDpAsState(
            targetValue = targetCornerDp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            ),
            label = "capsule_corner_morph"
        )
        val capsulePulseScale by animateFloatAsState(
            targetValue = if (executePulseActive) 1.015f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "capsule_execute_pulse"
        )
        val capsuleShape = RoundedCornerShape(animatedCornerDp)
        val circadianTint = rememberCircadianGlassTint(visualStyle.isDark)
        val baseCapsuleColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.98f, glassAlpha = 0.86f)
        )
        val hexWashTint = if (detectedHexColor != null && visualStyle.eyecandyEnabled) {
            detectedHexColor.second.copy(alpha = if (visualStyle.isDark) 0.16f else 0.12f)
        } else {
            Color.Transparent
        }
        val activeTint = if (hexWashTint.alpha > 0f) hexWashTint else circadianTint
        val targetCapsuleColor = if (activeTint.alpha > 0f) {
            Color(
                red = (baseCapsuleColor.red * (1f - activeTint.alpha) + activeTint.red * activeTint.alpha).coerceIn(0f, 1f),
                green = (baseCapsuleColor.green * (1f - activeTint.alpha) + activeTint.green * activeTint.alpha).coerceIn(0f, 1f),
                blue = (baseCapsuleColor.blue * (1f - activeTint.alpha) + activeTint.blue * activeTint.alpha).coerceIn(0f, 1f),
                alpha = baseCapsuleColor.alpha
            )
        } else {
            baseCapsuleColor
        }
        val capsuleSurfaceColor by animateColorAsState(
            targetValue = targetCapsuleColor,
            animationSpec = tween(220),
            label = "capsule_hex_wash_surface"
        )
        val idleSpecularBorder = visualStyle.glassSpecularBorder()
        val capsuleBorder: BorderStroke? = when {
            isFocused && liveText.isNotEmpty() -> BorderStroke(
                width = 1.25.dp,
                brush = animatedFocusBrush
            )
            idleSpecularBorder != null -> idleSpecularBorder
            visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop -> BorderStroke(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            else -> BorderStroke(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        }

        val isTranslucentGlass = visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop
        Surface(
            shape = capsuleShape,
            color = capsuleSurfaceColor,
            border = capsuleBorder,
            tonalElevation = if (isTranslucentGlass) 0.dp else 1.dp,
            // Zero shadowElevation on translucent glass avoids Android outline-shadow bleed-through band
            shadowElevation = if (isTranslucentGlass) 0.dp else targetShadow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    scaleX = capsulePulseScale
                    scaleY = capsulePulseScale
                }
                .executeShockwave(
                    triggerNonce = executePulseNonce,
                    waveColor = auraPrimary,
                    cornerRadius = animatedCornerDp
                )
                .glassGlossSheen(
                    cornerRadius = animatedCornerDp,
                    intensity = 1.05f,
                    accentTint = if (isFocused && liveText.isNotEmpty()) auraPrimary else null
                )
                .frostedMicroGrain(cornerRadius = animatedCornerDp)
                .touchSpecularGlint(
                    cornerRadius = animatedCornerDp,
                    glintColor = auraPrimary,
                    enabled = true
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = activateInput
                )
                .pointerInput(
                    prediction.acceptCompletionText,
                    liveText,
                    capsuleGesturesEnabled,
                    isKeyboardOpen,
                    isFocused,
                    lastClearedText
                ) {
                    detectDragGestures(
                        onDragStart = {
                            dragDx = 0f
                            dragDy = 0f
                        },
                        onDrag = { _, dragAmount ->
                            dragDx += dragAmount.x
                            dragDy += dragAmount.y
                        },
                        onDragEnd = {
                            val absX = kotlin.math.abs(dragDx)
                            val absY = kotlin.math.abs(dragDy)
                            if (absX >= absY) {
                                // Horizontal gesture on capsule: Ghost accept · 1-Step Undo · Workspace Switch · Flick-Clear
                                when {
                                    dragDx > 56f -> {
                                        val acceptedGhost = prediction.acceptCompletionText != null && onAcceptGhost()
                                        if (acceptedGhost) {
                                            zarHaptics.confirm()
                                            activateInput()
                                        } else if (liveText.isEmpty() && !lastClearedText.isNullOrEmpty()) {
                                            // Kinetic 1-Step Undo after flick-clear!
                                            val restored = lastClearedText.orEmpty()
                                            lastClearedText = null
                                            textFieldState.setTextAndPlaceCursorAtEnd(restored)
                                            onInputChange(restored)
                                            zarHaptics.confirm()
                                            activateInput()
                                        } else if (capsuleGesturesEnabled && liveText.isNotEmpty() && onHistoryPrev()) {
                                            zarHaptics.tick()
                                            activateInput()
                                        } else if (capsuleGesturesEnabled && liveText.isEmpty() && onCycleWorkspace != null) {
                                            zarHaptics.stage2Lock()
                                            onCycleWorkspace.invoke(-1)
                                        } else if (capsuleGesturesEnabled && onHistoryPrev()) {
                                            zarHaptics.tick()
                                            activateInput()
                                        }
                                    }
                                    dragDx < -64f -> {
                                        val cycledNext = capsuleGesturesEnabled && liveText.isNotEmpty() && onHistoryNext()
                                        if (cycledNext) {
                                            zarHaptics.tick()
                                        } else if (liveText.isNotEmpty()) {
                                            // Kinetic Flick-Clear (saved for 1-Step Undo via flick right)
                                            lastClearedText = liveText
                                            zarHaptics.reject()
                                            onClear()
                                        } else if (capsuleGesturesEnabled && onCycleWorkspace != null) {
                                            zarHaptics.stage2Lock()
                                            onCycleWorkspace.invoke(1)
                                        }
                                    }
                                }
                            } else if (capsuleGesturesEnabled) {
                                // Vertical liquid-capsule gestures: Pull down -> Dismiss IME or Reach Island · Pull up -> Recall / App Drawer
                                when {
                                    dragDy > 48f -> {
                                        if (isKeyboardOpen || isFocused) {
                                            zarHaptics.tick()
                                            onDismissKeyboard()
                                        } else if (onTriggerIslandReach != null) {
                                            zarHaptics.stage2Lock()
                                            onTriggerIslandReach.invoke()
                                        } else {
                                            zarHaptics.tick()
                                            onDismissKeyboard()
                                        }
                                    }
                                    dragDy < -52f && liveText.isEmpty() -> {
                                        if (dragDy < -120f && onOpenAppDrawer != null) {
                                            zarHaptics.stage2Lock()
                                            onOpenAppDrawer.invoke()
                                        } else if (onRecallLastCommand()) {
                                            zarHaptics.confirm()
                                            activateInput()
                                        } else if (onOpenAppDrawer != null) {
                                            zarHaptics.stage2Lock()
                                            onOpenAppDrawer.invoke()
                                        }
                                    }
                                }
                            }
                            dragDx = 0f
                            dragDy = 0f
                        },
                        onDragCancel = {
                            dragDx = 0f
                            dragDy = 0f
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessHigh
                        )
                    )
            ) {
                val leadingPrefixBadge: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = activateInput,
                                onLongClick = {
                                    zarHaptics.stage2Lock()
                                    showCommandFan = !showCommandFan
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("capsule_prefix_fan_trigger"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = isCommandMode,
                            transitionSpec = {
                                fadeIn(tween(130)) togetherWith fadeOut(tween(90))
                            },
                            label = "capsule_prefix_mode"
                        ) { cmdMode ->
                            if (cmdMode) {
                                Text(
                                    text = ".",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = auraPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Ara veya basılı tutarak hızlı menüyü aç",
                                    tint = if (showCommandFan || hasCalcResult || hasBangMatch) auraPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }

                val primaryActionCluster: @Composable () -> Unit = {
                    if (liveText.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onOpenNumpad != null) {
                                IconButton(
                                    onClick = {
                                        zarHaptics.tick()
                                        onDismissKeyboard()
                                        onOpenNumpad()
                                    },
                                    modifier = Modifier.testTag("open_numpad_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dialpad,
                                        contentDescription = stringResource(R.string.numpad_content_desc),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenStudio,
                                modifier = Modifier.testTag("open_studio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = stringResource(R.string.settings_content_desc),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        val clearBtn: @Composable () -> Unit = {
                            IconButton(
                                onClick = {
                                    lastClearedText = liveText
                                    zarHaptics.reject()
                                    onClear()
                                },
                                modifier = Modifier.testTag("clear_input_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.clear_content_desc),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        val ctaBtn: @Composable () -> Unit = {
                            val runInteraction = remember { MutableInteractionSource() }
                            if (!calcValueText.isNullOrBlank() && onCopyCalcValue != null) {
                                Surface(
                                    onClick = {
                                        zarHaptics.confirm()
                                        executePulseNonce += 1
                                        onCopyCalcValue()
                                    },
                                    interactionSource = runInteraction,
                                    shape = CircleShape,
                                    color = zarColors.success,
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .tactilePressScale(runInteraction, pressedScale = 0.94f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("run_command_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
                                    ) {
                                        RollingOdometerText(
                                            text = "= $calcValueText",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Sonucu kopyala",
                                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else {
                                val actionIcon = when {
                                    hasBangMatch -> Icons.Default.Public
                                    primaryActionHint == CapsulePrimaryAction.CALL -> Icons.Default.Call
                                    primaryActionHint == CapsulePrimaryAction.PREVIEW -> Icons.Default.Visibility
                                    primaryActionHint == CapsulePrimaryAction.WEB -> Icons.Default.Public
                                    else -> Icons.AutoMirrored.Filled.ArrowForward
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .tactilePressScale(runInteraction, pressedScale = 0.90f)
                                        .clickable(
                                            interactionSource = runInteraction,
                                            indication = androidx.compose.material3.ripple(bounded = true),
                                            onClick = {
                                                zarHaptics.confirm()
                                                executePulseNonce += 1
                                                onExecute()
                                            }
                                        )
                                        .testTag("run_command_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (primaryActionHint == CapsulePrimaryAction.CALL) zarColors.success else auraPrimary,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .glassGlossSheen(
                                                cornerRadius = 20.dp,
                                                intensity = 0.95f
                                            )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AnimatedContent(
                                                targetState = actionIcon,
                                                transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                                                label = "capsule_cta_icon"
                                            ) { icon ->
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = stringResource(R.string.run_content_desc),
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (leftHandedMode) {
                            ctaBtn()
                            clearBtn()
                        } else {
                            clearBtn()
                            ctaBtn()
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (leftHandedMode) 6.dp else 10.dp,
                            end = if (leftHandedMode) 10.dp else 6.dp,
                            top = 5.dp,
                            bottom = if (cursorScrubberEnabled && liveText.length >= 2) 0.dp else 5.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leftHandedMode) {
                        primaryActionCluster()
                        Spacer(Modifier.width(6.dp))
                    } else {
                        leadingPrefixBadge()
                        Spacer(Modifier.width(6.dp))
                    }

                    val sharedTextStyle = TextStyle(
                        fontFamily = if (isCommandMode) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    BasicTextField(
                        state = textFieldState,
                        scrollState = textScrollState,
                        lineLimits = if (isMultiLineCandidate) {
                            TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3)
                        } else {
                            TextFieldLineLimits.SingleLine
                        },
                        textStyle = sharedTextStyle.copy(color = Color.Transparent),
                        cursorBrush = SolidColor(auraPrimary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        onKeyboardAction = {
                            executePulseNonce += 1
                            onExecute()
                        },
                        decorator = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp)
                                    .clipToBounds(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (liveText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.command_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    // GPU-translated syntax-highlighted + ghost text layer synced to BasicTextField scrollState
                                    Text(
                                        text = styledCommandText,
                                        style = sharedTextStyle,
                                        maxLines = if (isMultiLineCandidate) 3 else 1,
                                        softWrap = isMultiLineCandidate,
                                        overflow = if (isMultiLineCandidate) TextOverflow.Clip else TextOverflow.Visible,
                                        modifier = Modifier.graphicsLayer {
                                            if (!isMultiLineCandidate) {
                                                translationX = -textScrollState.value.toFloat()
                                            }
                                        }
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("command_input_field")
                    )

                    // Inline Hex Color Swatch Pill (#RRGGBB)
                    if (detectedHexColor != null) {
                        val (hexLabel, hexColor) = detectedHexColor
                        Surface(
                            onClick = {
                                zarHaptics.confirm()
                                executePulseNonce += 1
                                onCopyHexColor?.invoke(hexLabel)
                            },
                            shape = CircleShape,
                            color = hexColor,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .defaultMinSize(minWidth = 32.dp, minHeight = 32.dp)
                                .testTag("capsule_hex_swatch")
                        ) {
                            Box(modifier = Modifier.size(28.dp))
                        }
                    }

                    // Show Tab-complete icon only in command mode (plain search already shows #1 match right above & supports swipe-right)
                    if (isCommandMode && prediction.ghostSuffix.isNotEmpty() && prediction.acceptCompletionText != null) {
                        IconButton(
                            onClick = {
                                if (onAcceptGhost()) {
                                    zarHaptics.confirm()
                                }
                                activateInput()
                            },
                            modifier = Modifier.testTag("complete_ghost_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardTab,
                                contentDescription = stringResource(R.string.complete_content_desc),
                                tint = auraPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    if (leftHandedMode) {
                        Spacer(Modifier.width(6.dp))
                        leadingPrefixBadge()
                    } else {
                        primaryActionCluster()
                    }
                }

                // #2 Precision Cursor Scrubber rail along the bottom edge of the capsule (smooth expand/collapse)
                AnimatedVisibility(
                    visible = cursorScrubberEnabled && liveText.length >= 2,
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(tween(130)),
                    exit = shrinkVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut(tween(100))
                ) {
                    val stepPx = remember(density) { with(density) { 12.dp.toPx() } }
                    val cursorFraction = if (liveText.isNotEmpty()) {
                        (textFieldState.selection.end.toFloat() / liveText.length.toFloat()).coerceIn(0f, 1f)
                    } else 1f
                    val railWidthFraction by animateFloatAsState(
                        targetValue = if (isScrubbing) 0.92f else 0.24f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "scrubber_rail_width"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .padding(horizontal = 28.dp)
                            .pointerInput(liveText.length, hapticEnabled) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        isScrubbing = true
                                        scrubCarryPx = 0f
                                        activateInput()
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        scrubCarryPx += dragAmount
                                        val steps = (scrubCarryPx / stepPx).toInt()
                                        if (steps != 0) {
                                            scrubCarryPx -= steps * stepPx
                                            val maxLen = textFieldState.text.length
                                            val currentPos = textFieldState.selection.end
                                            val nextPos = (currentPos + steps).coerceIn(0, maxLen)
                                            if (nextPos != currentPos) {
                                                textFieldState.edit {
                                                    selection = TextRange(nextPos)
                                                }
                                                zarHaptics.tick()
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        isScrubbing = false
                                        scrubCarryPx = 0f
                                    },
                                    onDragCancel = {
                                        isScrubbing = false
                                        scrubCarryPx = 0f
                                    }
                                )
                            }
                            .testTag("capsule_cursor_scrubber"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(railWidthFraction)
                                .height(if (isScrubbing) 3.dp else 2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isScrubbing) auraPrimary.copy(alpha = 0.24f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
                                )
                        ) {
                            if (isScrubbing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(cursorFraction.coerceAtLeast(0.06f))
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(auraPrimary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandFanChip(
    token: String,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
            alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.96f, glassAlpha = 0.86f)
        ),
        border = visualStyle.glassSpecularBorder(),
        shadowElevation = 2.dp,
        modifier = Modifier
            .tactilePressScale(interaction, pressedScale = 0.94f)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("command_fan_$token")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = token,
                fontFamily = if (token.startsWith(".")) JetBrainsMonoFontFamily else MaterialTheme.typography.labelLarge.fontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun buildSyntaxAnnotatedString(
    raw: String,
    ghostSuffix: String,
    semantics: ZarSemanticColors
): AnnotatedString {
    val tokenized = ZarTokenizer.tokenize(raw)
    return buildAnnotatedString {
        append(raw)
        var seenFirstDot = false
        for (tok in tokenized.tokens) {
            val start = tok.startIndex.coerceIn(0, raw.length)
            val end = tok.endIndex.coerceIn(start, raw.length)
            if (start >= end) continue
            when (tok.kind) {
                RawTokenKind.DOT_TOKEN -> {
                    val color = when {
                        tok.normalized in PIPE_HIGHLIGHT_TOKENS -> semantics.pipeToken
                        !seenFirstDot -> {
                            seenFirstDot = true
                            semantics.domainToken
                        }
                        else -> semantics.modifierToken
                    }
                    addStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold), start, end)
                }
                RawTokenKind.PIPE_SEPARATOR, RawTokenKind.CHAIN_SEPARATOR -> {
                    addStyle(SpanStyle(color = semantics.pipeToken, fontWeight = FontWeight.SemiBold), start, end)
                }
                RawTokenKind.QUOTED_TEXT -> {
                    addStyle(SpanStyle(color = semantics.pipeToken), start, end)
                }
                RawTokenKind.GLOB_PATTERN -> {
                    addStyle(SpanStyle(color = semantics.modifierToken, fontWeight = FontWeight.Medium), start, end)
                }
                RawTokenKind.WORD -> Unit
            }
        }
        if (ghostSuffix.isNotEmpty()) {
            val ghostStart = raw.length
            append(ghostSuffix)
            addStyle(SpanStyle(color = semantics.ghostText), ghostStart, ghostStart + ghostSuffix.length)
        }
    }
}

private val PIPE_HIGHLIGHT_TOKENS = setOf(
    ".sun", ".serve", ".yayin", ".qr", ".karekod", ".paylas", ".share",
    ".kopyala", ".copy", ".bagla", ".mount", ".onizle", ".preview",
    ".tasi", ".move", ".sil", ".delete", ".rm", ".yeniden", ".rename",
    ".duzenle", ".edit", ".ac", ".open", ".ext", ".goster", ".view", ".card",
    ".zipla", ".net", ".ping", ".apk", ".alan", ".ciz", ".sablon"
)

internal enum class TokenPillRole { DOMAIN, MODIFIER, PIPE }

internal data class LiveTokenPill(
    val raw: String,
    val role: TokenPillRole,
    val startIndex: Int,
    val endIndex: Int
)

internal fun extractLiveTokenPills(raw: String): List<LiveTokenPill> {
    val tokenized = ZarTokenizer.tokenize(raw)
    val result = mutableListOf<LiveTokenPill>()
    var seenDomain = false
    for (tok in tokenized.tokens) {
        if (tok.kind != RawTokenKind.DOT_TOKEN) continue
        val start = tok.startIndex.coerceIn(0, raw.length)
        val end = tok.endIndex.coerceIn(start, raw.length)
        if (end - start < 2) continue
        val role = when {
            tok.normalized in PIPE_HIGHLIGHT_TOKENS -> TokenPillRole.PIPE
            !seenDomain -> {
                seenDomain = true
                TokenPillRole.DOMAIN
            }
            else -> TokenPillRole.MODIFIER
        }
        result += LiveTokenPill(
            raw = raw.substring(start, end),
            role = role,
            startIndex = start,
            endIndex = end
        )
    }
    return result
}

internal fun removeTokenRange(raw: String, startIndex: Int, endIndex: Int): String {
    val safeStart = startIndex.coerceIn(0, raw.length)
    val safeEnd = endIndex.coerceIn(safeStart, raw.length)
    val before = raw.substring(0, safeStart)
    val after = raw.substring(safeEnd)
    return (before + after).replace(Regex(" {2,}"), " ").trimStart()
}

private val HEX_COLOR_REGEX = Regex("""#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{3})\b""")

private fun parseInlineHexColor(raw: String): Pair<String, Color>? {
    val match = HEX_COLOR_REGEX.find(raw) ?: return null
    val hexDigits = match.groupValues[1]
    val expanded = if (hexDigits.length == 3) {
        hexDigits.map { "$it$it" }.joinToString("")
    } else hexDigits
    val rgb = expanded.toLongOrNull(16) ?: return null
    val color = Color(0xFF000000L or rgb)
    return "#${expanded.uppercase()}" to color
}

/**
 * Deterministic zero-cost Fish-Shell / Raycast live syntax whisper for dot-commands.
 */
private fun resolveDotSyntaxWhisper(raw: String): String? {
    val firstTok = raw.trimStart().substringBefore(' ').lowercase()
    return when (firstTok) {
        ".d", ".dosya", ".f" -> ".d [.img · .vid · .big] [kelime] | .sun"
        ".m", ".sms", ".mesaj" -> ".m [kişi] \"mesaj\" · özel aksiyonlar"
        ".c", ".kisi", ".kişi", ".rehber" -> ".c [kişi] [.fav · .kart · .qr]"
        ".wp", ".wa" -> ".wp [kişi] \"mesaj\""
        ".tg", ".telegram" -> ".tg [kişi] \"mesaj\""
        ".ara", ".call" -> ".ara [kişi veya numara]"
        ".a", ".app", ".uyg" -> ".a [uygulama] [.apk · .info]"
        ".k", ".komut" -> ".k [.durum · .net · .pano · .çiz]"
        ".w", ".web" -> ".w [arama veya adres]"
        ".i", ".intent" -> ".i [sistem ayarı veya intent]"
        ".apk" -> ".apk [uygulama adı]"
        ".net", ".ping" -> ".net [ip veya alan adı]"
        ".qr", ".karekod" -> ".qr \"metin veya bağlantı\""
        else -> null
    }
}
