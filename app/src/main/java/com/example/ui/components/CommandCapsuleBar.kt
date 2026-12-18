package com.example.ui.components

import android.os.PowerManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    hasCalcResult: Boolean = false,
    hasBangMatch: Boolean = false,
    onInputChange: (String) -> Unit,
    onChipClick: (TokenChip) -> Unit,
    onQuickDotCommand: (String, Boolean) -> Unit = { text, _ -> onInputChange(text) },
    onAcceptGhost: () -> Boolean,
    onExecute: () -> Unit,
    onClear: () -> Unit,
    onOpenStudio: () -> Unit,
    onHistoryPrev: () -> Boolean = { false },
    onHistoryNext: () -> Boolean = { false },
    onRecallLastCommand: () -> Boolean = { false },
    onDismissKeyboard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val zarColors = LocalZarColors.current
    val visualStyle = LocalZarVisualStyle.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val density = LocalDensity.current
    var isFocused by remember { mutableStateOf(false) }
    var dragDx by remember { mutableFloatStateOf(0f) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubCarryPx by remember { mutableFloatStateOf(0f) }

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

    // #6 Contextual color-morphing + breathing aura border (zero GPU cost when idle/unfocused)
    val targetAuraPrimary = when {
        hasCalcResult -> zarColors.success
        hasBangMatch -> MaterialTheme.colorScheme.tertiary
        isCommandMode -> zarColors.domainToken
        else -> zarColors.focusRingStart
    }
    val targetAuraSecondary = when {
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
    val capsuleContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isPowerSaveMode by remember(capsuleContext) {
        mutableStateOf(
            capsuleContext.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        )
    }
    DisposableEffect(lifecycleOwner, capsuleContext) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    isPowerSaveMode = capsuleContext
                        .getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
                }
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showLiveAura = capsuleAuraEnabled && isFocused && liveText.isNotEmpty() && isResumed && !isPowerSaveMode
    val animatedFocusBrush: Brush = if (showLiveAura) {
        val infiniteTransition = rememberInfiniteTransition(label = "capsule_aura_spin")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "capsule_aura_phase"
        )
        val cx = 420f
        val cy = 70f
        val rx = 380f
        val ry = 90f
        Brush.linearGradient(
            colors = listOf(auraPrimary, auraSecondary, zarColors.focusRingEnd, auraPrimary),
            start = Offset(cx + cos(phase) * rx, cy + sin(phase) * ry),
            end = Offset(cx - cos(phase) * rx, cy - sin(phase) * ry)
        )
    } else {
        remember(auraPrimary, auraSecondary, zarColors) {
            Brush.horizontalGradient(listOf(auraPrimary, auraSecondary, zarColors.focusRingEnd))
        }
    }

    val targetShadow by animateDpAsState(
        targetValue = if (isFocused) 8.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "capsule_shadow"
    )

    val springEnter = if (visualStyle.springAnimationsEnabled) {
        fadeIn(tween(150)) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) { it / 2 }
    } else {
        fadeIn(tween(100))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.testTag("live_token_pills_strip")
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
                    Surface(
                        onClick = {
                            zarHaptics.reject()
                            val updated = removeTokenRange(liveText, pill.startIndex, pill.endIndex)
                            textFieldState.setTextAndPlaceCursorAtEnd(updated)
                            onInputChange(updated)
                            runCatching { focusRequester.requestFocus() }
                        },
                        shape = CircleShape,
                        color = accent.copy(alpha = if (visualStyle.isDark) 0.22f else 0.13f),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = accent.copy(alpha = 0.42f)
                        ),
                        modifier = Modifier
                            .animateItem()
                            .testTag("live_token_pill_${pill.raw}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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
                                tint = accent.copy(alpha = 0.78f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1b. Whisper-quiet single-line Intent Mirror (ONLY when 2+ facets are composed)
        AnimatedVisibility(
            visible = prediction.intentBadges.size >= 2,
            enter = springEnter,
            exit = fadeOut(tween(120))
        ) {
            val summary = remember(prediction.intentBadges) {
                prediction.intentBadges.joinToString("  ·  ") { it.label }
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .testTag("live_intent_mirror")
            )
        }

        // 2a. #3 Instant Dot Quick Domain Strip (ONLY when user types single `.`)
        val showDotQuickMenu = dotQuickMenuEnabled && liveText == "."
        AnimatedVisibility(
            visible = showDotQuickMenu,
            enter = springEnter,
            exit = fadeOut(tween(110)) + slideOutVertically { it / 3 }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.testTag("dot_quick_domain_strip")
            ) {
                items(QUICK_DOT_ITEMS, key = { it.token }) { item ->
                    Surface(
                        onClick = {
                            zarHaptics.tick()
                            onQuickDotCommand(item.fillText, item.executeImmediately)
                            if (!item.executeImmediately) {
                                runCatching { focusRequester.requestFocus() }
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
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.testTag("proactive_token_ribbon")
            ) {
                items(prediction.nextTokenChips, key = { "${it.insertText}_${it.displayLabel}" }) { chip ->
                    val containerColor = if (chip.isPipe) {
                        zarColors.pipeChipContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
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
                            runCatching { focusRequester.requestFocus() }
                        },
                        shape = CircleShape,
                        color = containerColor.copy(alpha = visualStyle.pillAlpha()),
                        border = visualStyle.glassSpecularBorder(),
                        modifier = Modifier.testTag("token_chip_${chip.displayLabel}")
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

        // 3. Serene Floating Wallpaper-Adaptive Capsule with Frosted Glass Rim & Live Aura
        val capsuleShape = RoundedCornerShape(30.dp)
        val capsuleSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
            alpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.84f)
        )
        val idleSpecularBorder = visualStyle.glassSpecularBorder()
        val borderModifier = when {
            isFocused && liveText.isNotEmpty() -> Modifier.border(
                width = if (capsuleAuraEnabled) 1.75.dp else 1.5.dp,
                brush = animatedFocusBrush,
                shape = capsuleShape
            )
            idleSpecularBorder != null -> Modifier.border(border = idleSpecularBorder, shape = capsuleShape)
            visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop -> Modifier.border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = capsuleShape
            )
            else -> Modifier
        }

        Surface(
            shape = capsuleShape,
            color = capsuleSurfaceColor,
            tonalElevation = if (visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop) 0.dp else 1.dp,
            shadowElevation = targetShadow,
            modifier = Modifier
                .fillMaxWidth()
                .then(borderModifier)
                .pointerInput(prediction.acceptCompletionText, liveText, capsuleGesturesEnabled) {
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
                                // Horizontal gesture on capsule
                                when {
                                    dragDx > 56f -> {
                                        val acceptedGhost = prediction.acceptCompletionText != null && onAcceptGhost()
                                        if (acceptedGhost) {
                                            zarHaptics.confirm()
                                            runCatching { focusRequester.requestFocus() }
                                        } else if (capsuleGesturesEnabled && onHistoryPrev()) {
                                            zarHaptics.tick()
                                            runCatching { focusRequester.requestFocus() }
                                        }
                                    }
                                    dragDx < -64f -> {
                                        val cycledNext = capsuleGesturesEnabled && onHistoryNext()
                                        if (cycledNext) {
                                            zarHaptics.tick()
                                        } else if (liveText.isNotEmpty()) {
                                            zarHaptics.reject()
                                            onClear()
                                        }
                                    }
                                }
                            } else if (capsuleGesturesEnabled) {
                                // Vertical terminal-like gesture on capsule
                                when {
                                    dragDy > 48f -> {
                                        zarHaptics.tick()
                                        onDismissKeyboard()
                                    }
                                    dragDy < -48f && liveText.isEmpty() -> {
                                        if (onRecallLastCommand()) {
                                            zarHaptics.confirm()
                                            runCatching { focusRequester.requestFocus() }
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 5.dp, bottom = if (cursorScrubberEnabled && liveText.length >= 2) 0.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCommandMode) {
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
                            contentDescription = null,
                            tint = if (hasCalcResult || hasBangMatch) auraPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    val sharedTextStyle = TextStyle(
                        fontFamily = if (isCommandMode) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    BasicTextField(
                        state = textFieldState,
                        scrollState = textScrollState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = sharedTextStyle.copy(color = Color.Transparent),
                        cursorBrush = SolidColor(auraPrimary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        onKeyboardAction = { onExecute() },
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
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Visible,
                                        modifier = Modifier.graphicsLayer {
                                            translationX = -textScrollState.value.toFloat()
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

                    if (prediction.ghostSuffix.isNotEmpty() && prediction.acceptCompletionText != null) {
                        IconButton(
                            onClick = {
                                if (onAcceptGhost()) {
                                    zarHaptics.confirm()
                                }
                                runCatching { focusRequester.requestFocus() }
                            },
                            modifier = Modifier.testTag("complete_ghost_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardTab,
                                contentDescription = stringResource(R.string.complete_content_desc),
                                tint = auraPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (liveText.isEmpty()) {
                        IconButton(
                            onClick = onOpenStudio,
                            modifier = Modifier.testTag("open_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.settings_content_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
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
                        Surface(
                            onClick = {
                                zarHaptics.confirm()
                                onExecute()
                            },
                            shape = CircleShape,
                            color = auraPrimary,
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .testTag("run_command_button")
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = stringResource(R.string.run_content_desc),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // #2 Precision Cursor Scrubber rail along the bottom edge of the capsule
                if (cursorScrubberEnabled && liveText.length >= 2) {
                    val stepPx = remember(density) { with(density) { 12.dp.toPx() } }
                    val cursorFraction = if (liveText.isNotEmpty()) {
                        (textFieldState.selection.end.toFloat() / liveText.length.toFloat()).coerceIn(0f, 1f)
                    } else 1f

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
                                        runCatching { focusRequester.requestFocus() }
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
                                .fillMaxWidth(if (isScrubbing) 0.92f else 0.24f)
                                .height(if (isScrubbing) 3.dp else 2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isScrubbing) auraPrimary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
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
