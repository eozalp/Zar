package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.ZarSemanticColors

@Composable
fun CommandCapsuleBar(
    inputText: String,
    prediction: ProactivePrediction,
    focusRequester: FocusRequester,
    hapticEnabled: Boolean,
    onInputChange: (String) -> Unit,
    onChipClick: (TokenChip) -> Unit,
    onAcceptGhost: () -> Boolean,
    onExecute: () -> Unit,
    onClear: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zarColors = LocalZarColors.current
    val haptics = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }
    var swipeAccumulator by remember { mutableFloatStateOf(0f) }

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

    val focusBrush = remember(zarColors) {
        Brush.horizontalGradient(
            listOf(
                zarColors.focusRingStart,
                zarColors.focusRingMid,
                zarColors.focusRingEnd
            )
        )
    }

    val liveText = textFieldState.text.toString()
    val isCommandMode = liveText.startsWith(".")
    val styledCommandText = remember(liveText, prediction.ghostSuffix, zarColors) {
        buildSyntaxAnnotatedString(liveText, prediction.ghostSuffix, zarColors)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Whisper-quiet single-line Intent Mirror (ONLY when 2+ facets are composed)
        AnimatedVisibility(
            visible = prediction.intentBadges.size >= 2,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut()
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

        // 2. Calm Proactive Next-Token Strip (ONLY visible when typing a command/pipe)
        AnimatedVisibility(
            visible = prediction.nextTokenChips.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut()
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
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChipClick(chip)
                            runCatching { focusRequester.requestFocus() }
                        },
                        shape = CircleShape,
                        color = containerColor,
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

        // 3. Serene Floating Google-AI Capsule
        val capsuleShape = RoundedCornerShape(30.dp)
        val borderModifier = if (isFocused && liveText.isNotEmpty()) {
            Modifier.border(width = 1.5.dp, brush = focusBrush, shape = capsuleShape)
        } else {
            Modifier
        }

        Surface(
            shape = capsuleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            shadowElevation = if (isFocused) 6.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .then(borderModifier)
                .pointerInput(prediction.acceptCompletionText, liveText) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeAccumulator = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            swipeAccumulator += dragAmount
                        },
                        onDragEnd = {
                            when {
                                swipeAccumulator > 56f -> {
                                    if (onAcceptGhost() && hapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    runCatching { focusRequester.requestFocus() }
                                }
                                swipeAccumulator < -64f && liveText.isNotEmpty() -> {
                                    if (hapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onClear()
                                }
                            }
                            swipeAccumulator = 0f
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCommandMode) {
                    Text(
                        text = ".",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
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
                            if (onAcceptGhost() && hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            runCatching { focusRequester.requestFocus() }
                        },
                        modifier = Modifier.testTag("complete_ghost_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardTab,
                            contentDescription = stringResource(R.string.complete_content_desc),
                            tint = MaterialTheme.colorScheme.primary,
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
                        onClick = onClear,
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
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExecute()
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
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
    ".duzenle", ".edit", ".ac", ".open", ".ext", ".goster", ".view", ".card"
)

