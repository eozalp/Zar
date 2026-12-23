package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.ContactEntry
import com.example.system.CustomQuickAction
import com.example.system.quickActionAccentColor
import com.example.system.quickActionIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle

private data class DialKeySpec(
    val primary: String,
    val letters: String,
    val longPressValue: String? = null
)

private val NUMPAD_ROWS: List<List<DialKeySpec>> = listOf(
    listOf(
        DialKeySpec("1", "·"),
        DialKeySpec("2", "ABC"),
        DialKeySpec("3", "DEF")
    ),
    listOf(
        DialKeySpec("4", "GHI"),
        DialKeySpec("5", "JKL"),
        DialKeySpec("6", "MNO")
    ),
    listOf(
        DialKeySpec("7", "PQRS"),
        DialKeySpec("8", "TUV"),
        DialKeySpec("9", "WXYZ")
    ),
    listOf(
        DialKeySpec("*", ""),
        DialKeySpec("0", "+", longPressValue = "+"),
        DialKeySpec("#", "")
    )
)

/**
 * Tactile Liquid Glass T9 Numpad Panel:
 * - Zero idle GPU cost (no infinite loops, no sensors)
 * - Fixed thumb-zone keypad so T9 contact matches appear smoothly above without shifting keys
 * - Unifies phone dialing with ALL user-configured Custom Contact Actions (WhatsApp, SMS, Telegram, Signal, QR, Copy, etc.)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZarNumpadPanel(
    digits: String,
    lastDialedNumber: String,
    matches: List<ContactEntry>,
    contactQuickActions: List<CustomQuickAction>,
    hapticEnabled: Boolean,
    onDigitPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onCall: () -> Unit,
    onCallContact: (ContactEntry) -> Unit,
    onContactCustomAction: (ContactEntry, CustomQuickAction) -> Unit,
    onPhoneCustomAction: (String, CustomQuickAction) -> Unit,
    onCopyNumber: (String) -> Unit,
    onSaveContact: (String) -> Unit,
    onSwitchToKeyboard: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarColors = LocalZarColors.current
    val zarHaptics = rememberZarHaptics(hapticEnabled)
    val isTranslucentGlass = visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop
    val formattedDigits = remember(digits) { formatDialNumber(digits) }
    val nonCallCustomActions = remember(contactQuickActions) {
        contactQuickActions.filterNot { it.uriTemplate.trim().lowercase().startsWith("tel:") }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("zar_numpad_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Live T9 & Number Contact Matches (floats above keypad so thumb keys never jump)
        AnimatedVisibility(
            visible = matches.isNotEmpty(),
            enter = fadeIn(tween(110)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessHigh)
            ),
            exit = fadeOut(tween(90)) + shrinkVertically(tween(110))
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                    alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.97f, glassAlpha = 0.90f)
                ),
                border = visualStyle.glassSpecularBorder()
                    ?: BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
                shadowElevation = if (isTranslucentGlass) 0.dp else 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .glassGlossSheen(cornerRadius = 22.dp, intensity = 0.72f)
                    .frostedMicroGrain(cornerRadius = 22.dp)
                    .testTag("numpad_t9_matches")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    matches.take(3).forEachIndexed { idx, contact ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        NumpadContactMatchRow(
                            contact = contact,
                            contactQuickActions = nonCallCustomActions,
                            isFirst = idx == 0,
                            onCallContact = {
                                zarHaptics.confirm()
                                onCallContact(contact)
                            },
                            onCustomAction = { action ->
                                zarHaptics.tick()
                                onContactCustomAction(contact, action)
                            }
                        )
                    }
                }
            }
        }

        // 2. Frosted Liquid Glass Keypad Instrument Surface
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                alpha = visualStyle.surfaceAlpha(defaultAlpha = 0.98f, glassAlpha = 0.89f)
            ),
            border = visualStyle.glassSpecularBorder()
                ?: BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
            shadowElevation = if (isTranslucentGlass) 0.dp else 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .glassGlossSheen(cornerRadius = 28.dp, intensity = 0.92f)
                .frostedMicroGrain(cornerRadius = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 2a. Number Readout + Quick Utilities (Add Contact / Copy / Close)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (digits.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                zarHaptics.tick()
                                onSaveContact(digits)
                            },
                            modifier = Modifier.testTag("numpad_save_contact_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = stringResource(R.string.numpad_add_contact_desc),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (digits.isEmpty()) {
                            Text(
                                text = if (lastDialedNumber.isNotBlank()) {
                                    "Numara gir · Son: ${formatDialNumber(lastDialedNumber)}"
                                } else {
                                    stringResource(R.string.numpad_empty_hint)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            val fontSize = when {
                                formattedDigits.length > 17 -> 19.sp
                                formattedDigits.length > 13 -> 22.sp
                                else -> 26.sp
                            }
                            Text(
                                text = formattedDigits,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = fontSize,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("numpad_readout")
                            )
                        }
                    }

                    if (digits.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                zarHaptics.confirm()
                                onCopyNumber(digits)
                            },
                            modifier = Modifier.testTag("numpad_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.copy_content_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                zarHaptics.tick()
                                onClose()
                            },
                            modifier = Modifier.testTag("numpad_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close_content_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 2b. Unified Custom Contact Actions strip for the currently dialed number
                AnimatedVisibility(
                    visible = digits.count { it.isDigit() } >= 3 && nonCallCustomActions.isNotEmpty(),
                    enter = fadeIn(tween(110)) + expandVertically(tween(130)),
                    exit = fadeOut(tween(80)) + shrinkVertically(tween(100))
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("numpad_custom_actions_strip")
                    ) {
                        items(nonCallCustomActions, key = { it.id }) { action ->
                            val accent = quickActionAccentColor(
                                action = action,
                                isDark = visualStyle.isDark,
                                fallback = MaterialTheme.colorScheme.primary
                            )
                            val chipInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    zarHaptics.confirm()
                                    onPhoneCustomAction(digits, action)
                                },
                                interactionSource = chipInteraction,
                                shape = CircleShape,
                                color = accent.copy(alpha = if (visualStyle.isDark) 0.16f else 0.11f),
                                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.34f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .tactilePressScale(chipInteraction, pressedScale = 0.94f)
                                    .testTag("numpad_action_${action.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = quickActionIcon(action.iconKey),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = action.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 2c. 3x4 Swiss-Grid Tactile Keypad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NUMPAD_ROWS.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { keySpec ->
                                NumpadKeyCap(
                                    spec = keySpec,
                                    onTap = {
                                        zarHaptics.tick()
                                        onDigitPress(keySpec.primary)
                                    },
                                    onLongPress = keySpec.longPressValue?.let { lp ->
                                        {
                                            zarHaptics.confirm()
                                            onDigitPress(lp)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2d. Bottom Ergonomic Action Row: Keyboard Swap · Hero Emerald Call · Backspace
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Left: Return to Command Capsule & QWERTY Keyboard
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = {
                                zarHaptics.tick()
                                onSwitchToKeyboard()
                            },
                            modifier = Modifier.testTag("numpad_switch_keyboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Keyboard,
                                contentDescription = stringResource(R.string.numpad_switch_keyboard_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Center: Hero Tactile Call Pill
                    val callInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            zarHaptics.confirm()
                            onCall()
                        },
                        interactionSource = callInteraction,
                        shape = CircleShape,
                        color = zarColors.success,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(54.dp)
                            .tactilePressScale(callInteraction, pressedScale = 0.94f)
                            .glassGlossSheen(cornerRadius = 27.dp, intensity = 0.95f)
                            .testTag("numpad_call_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = stringResource(R.string.numpad_call_desc),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (digits.isEmpty() && lastDialedNumber.isNotBlank()) "Tekrar" else "Ara",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    // Right: Backspace (tap deletes 1 char, long-press clears all)
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        val bsInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    interactionSource = bsInteraction,
                                    indication = androidx.compose.material3.ripple(bounded = true),
                                    onClick = {
                                        if (digits.isNotEmpty()) {
                                            zarHaptics.tick()
                                            onBackspace()
                                        } else {
                                            zarHaptics.tick()
                                            onClose()
                                        }
                                    },
                                    onLongClick = {
                                        if (digits.isNotEmpty()) {
                                            zarHaptics.reject()
                                            onClearAll()
                                        }
                                    }
                                )
                                .testTag("numpad_backspace_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = stringResource(R.string.numpad_backspace_desc),
                                tint = if (digits.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumpadKeyCap(
    spec: DialKeySpec,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalZarVisualStyle.current
    val interaction = remember { MutableInteractionSource() }
    val keyBg = if (visualStyle.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.68f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
    }
    val keyBorder = if (visualStyle.isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = keyBg,
        border = BorderStroke(0.75.dp, keyBorder),
        modifier = modifier
            .height(54.dp)
            .tapeDeckPress(interaction, travelDp = 2.dp, pressedScale = 0.955f)
            .glassGlossSheen(cornerRadius = 18.dp, intensity = 0.55f)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onTap,
                onLongClick = onLongPress
            )
            .testTag("numpad_key_${spec.primary}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = spec.primary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 24.sp
            )
            if (spec.letters.isNotEmpty()) {
                Text(
                    text = spec.letters,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.2.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    lineHeight = 11.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumpadContactMatchRow(
    contact: ContactEntry,
    contactQuickActions: List<CustomQuickAction>,
    isFirst: Boolean,
    onCallContact: () -> Unit,
    onCustomAction: (CustomQuickAction) -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    val zarColors = LocalZarColors.current
    val primaryPhone = contact.primaryPhone.orEmpty()
    val initial = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("numpad_match_${contact.id}")
    ) {
        if (isFirst) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .width(3.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(zarColors.success)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onCallContact
                )
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFirst) zarColors.success.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isFirst) zarColors.success else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (contact.isStarred) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                if (primaryPhone.isNotBlank()) {
                    Text(
                        text = primaryPhone,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // Trailing semantic micro-action halos (up to 2 quick actions + direct call)
            contactQuickActions.take(2).forEach { action ->
                val accent = quickActionAccentColor(
                    action = action,
                    isDark = visualStyle.isDark,
                    fallback = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = { onCustomAction(action) },
                    modifier = Modifier.testTag("numpad_match_action_${contact.id}_${action.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (visualStyle.isDark) 0.18f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = quickActionIcon(action.iconKey),
                            contentDescription = "${contact.displayName} ${action.label}",
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onCallContact,
                modifier = Modifier.testTag("numpad_match_call_${contact.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(zarColors.success.copy(alpha = if (visualStyle.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "${contact.displayName} ara",
                        tint = zarColors.success,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Formats dialed phone numbers cleanly for tabular readability (supports Turkish 05xx / +90 5xx
 * and standard international/USSD sequences without mangling *# codes).
 */
internal fun formatDialNumber(raw: String): String {
    if (raw.isEmpty()) return ""
    if (raw.contains('*') || raw.contains('#')) return raw
    val hasPlus = raw.startsWith("+")
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return raw

    return when {
        hasPlus && digits.startsWith("90") && digits.length <= 12 -> {
            val rest = digits.drop(2)
            buildString {
                append("+90")
                if (rest.isNotEmpty()) append(' ').append(rest.take(3))
                if (rest.length > 3) append(' ').append(rest.drop(3).take(3))
                if (rest.length > 6) append(' ').append(rest.drop(6).take(2))
                if (rest.length > 8) append(' ').append(rest.drop(8))
            }
        }
        !hasPlus && digits.startsWith("0") && digits.length <= 11 -> {
            buildString {
                append(digits.take(4))
                if (digits.length > 4) append(' ').append(digits.drop(4).take(3))
                if (digits.length > 7) append(' ').append(digits.drop(7).take(2))
                if (digits.length > 9) append(' ').append(digits.drop(9))
            }
        }
        !hasPlus && digits.length in 7..10 -> {
            buildString {
                append(digits.take(3))
                if (digits.length > 3) append(' ').append(digits.drop(3).take(3))
                if (digits.length > 6) append(' ').append(digits.drop(6).take(2))
                if (digits.length > 8) append(' ').append(digits.drop(8))
            }
        }
        else -> raw
    }
}
