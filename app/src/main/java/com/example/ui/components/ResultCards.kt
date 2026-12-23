package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.grammar.CalcResult
import com.example.grammar.CommandDomain
import com.example.grammar.SmartSearchMatcher
import com.example.grammar.UserGrammarEngine
import com.example.server.LocalShareSession
import com.example.system.AppShortcutAction
import com.example.system.CapabilityAuditItem
import com.example.system.CapabilityGrantState
import com.example.system.ContactEntry
import com.example.system.CustomQuickAction
import com.example.system.FileCategory
import com.example.system.HardwareToggleId
import com.example.system.InstalledApp
import com.example.system.SafFileItem
import com.example.system.ZarCapability
import com.example.system.quickActionAccentColor
import com.example.system.quickActionIcon
import com.example.ui.InlineFeedbackCard
import com.example.ui.UniversalMatch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarColors
import com.example.ui.theme.LocalZarVisualStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val shortDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM", Locale.getDefault())
}

/**
 * Borderless, ultra-clean result row designed to sit effortlessly on an open canvas
 * without stacking heavy card boxes or redundant metadata.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UniversalMatchRow(
    match: UniversalMatch,
    isSelected: Boolean,
    hardwareToggleStates: Map<HardwareToggleId, Boolean> = emptyMap(),
    hapticEnabled: Boolean = true,
    swipeActionsEnabled: Boolean = true,
    highlightQuery: String = "",
    highlightEnabled: Boolean = true,
    externalSelectionHighlight: Boolean = false,
    expandSecondaryTray: Boolean = isSelected,
    contactQuickActions: List<CustomQuickAction> = emptyList(),
    appQuickActions: List<CustomQuickAction> = emptyList(),
    contactDefaultChannels: Map<String, String> = emptyMap(),
    onSelect: () -> Unit,
    onQuickContactAction: (ContactEntry, CommandDomain) -> Unit,
    onContactCustomAction: ((ContactEntry, CustomQuickAction) -> Unit)? = null,
    onLockContactDefaultChannel: ((ContactEntry, CustomQuickAction) -> Unit)? = null,
    onAppCustomAction: ((InstalledApp, CustomQuickAction) -> Unit)? = null,
    onAppShortcutClick: (AppShortcutAction) -> Unit,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit = { _, _ -> },
    onLongPressPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected && !externalSelectionHighlight) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        animationSpec = tween(140),
        label = "match_row_bg"
    )
    val rowInteraction = remember { MutableInteractionSource() }
    val highlightColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val onTertiaryContainer = MaterialTheme.colorScheme.onTertiaryContainer

    val primaryContactQa = contactQuickActions.getOrNull(0)
    val secondaryContactQa = contactQuickActions.getOrNull(1)
    val primaryAppQa = appQuickActions.getOrNull(0)

    val startSwipe: SwipeRowAction? = when (match) {
        is UniversalMatch.AppMatch -> when {
            primaryAppQa != null && onAppCustomAction != null -> SwipeRowAction(
                label = primaryAppQa.label.take(12),
                icon = quickActionIcon(primaryAppQa.iconKey),
                containerColor = secondaryContainer,
                contentColor = onSecondaryContainer,
                onTrigger = { onAppCustomAction(match.app, primaryAppQa) }
            )
            onLongPressPreview != null -> SwipeRowAction(
                label = "Bilgi",
                icon = Icons.Default.Info,
                containerColor = secondaryContainer,
                contentColor = onSecondaryContainer,
                onTrigger = onLongPressPreview
            )
            else -> null
        }
        is UniversalMatch.ContactMatch -> if (match.contact.primaryPhone != null) {
            SwipeRowAction(
                label = "Ara",
                icon = Icons.Default.Call,
                containerColor = primaryContainer,
                contentColor = onPrimaryContainer,
                onTrigger = { onQuickContactAction(match.contact, CommandDomain.CALL) }
            )
        } else null
        is UniversalMatch.SnippetMatch -> SwipeRowAction(
            label = "Kopyala",
            icon = Icons.Default.ContentCopy,
            containerColor = primaryContainer,
            contentColor = onPrimaryContainer,
            onTrigger = onSelect
        )
        is UniversalMatch.MacroMatch -> SwipeRowAction(
            label = "Çalıştır",
            icon = Icons.Default.Bolt,
            containerColor = primaryContainer,
            contentColor = onPrimaryContainer,
            onTrigger = onSelect
        )
        else -> null
    }
    val endSwipe: SwipeRowAction? = when (match) {
        is UniversalMatch.ContactMatch -> when {
            primaryContactQa != null && onContactCustomAction != null -> SwipeRowAction(
                label = primaryContactQa.label.take(12),
                icon = quickActionIcon(primaryContactQa.iconKey),
                containerColor = tertiaryContainer,
                contentColor = onTertiaryContainer,
                onTrigger = { onContactCustomAction(match.contact, primaryContactQa) }
            )
            match.contact.primaryPhone != null -> SwipeRowAction(
                label = "SMS",
                icon = Icons.Default.Sms,
                containerColor = tertiaryContainer,
                contentColor = onTertiaryContainer,
                onTrigger = { onQuickContactAction(match.contact, CommandDomain.SMS) }
            )
            else -> null
        }
        is UniversalMatch.AppMatch -> match.app.shortcuts.firstOrNull()?.let { sc ->
            SwipeRowAction(
                label = sc.shortLabel.take(14),
                icon = Icons.Default.Bolt,
                containerColor = tertiaryContainer,
                contentColor = onTertiaryContainer,
                onTrigger = { onAppShortcutClick(sc) }
            )
        }
        else -> null
    }

    val startSecondarySwipe: SwipeRowAction? = when (match) {
        is UniversalMatch.AppMatch -> SwipeRowAction(
            label = "Aç",
            icon = Icons.Default.Bolt,
            containerColor = primaryContainer,
            contentColor = onPrimaryContainer,
            onTrigger = onSelect
        )
        is UniversalMatch.ContactMatch -> if (primaryContactQa != null && onContactCustomAction != null) {
            SwipeRowAction(
                label = primaryContactQa.label.take(12),
                icon = quickActionIcon(primaryContactQa.iconKey),
                containerColor = tertiaryContainer,
                contentColor = onTertiaryContainer,
                onTrigger = { onContactCustomAction(match.contact, primaryContactQa) }
            )
        } else null
        else -> null
    }
    val endSecondarySwipe: SwipeRowAction? = when (match) {
        is UniversalMatch.ContactMatch -> if (secondaryContactQa != null && onContactCustomAction != null) {
            SwipeRowAction(
                label = secondaryContactQa.label.take(12),
                icon = quickActionIcon(secondaryContactQa.iconKey),
                containerColor = secondaryContainer,
                contentColor = onSecondaryContainer,
                onTrigger = { onContactCustomAction(match.contact, secondaryContactQa) }
            )
        } else null
        else -> null
    }

    val visualStyle = LocalZarVisualStyle.current
    SwipeActionRow(
        enabled = swipeActionsEnabled,
        hapticEnabled = hapticEnabled,
        startAction = startSwipe,
        startSecondaryAction = startSecondarySwipe,
        endAction = endSwipe,
        endSecondaryAction = endSecondarySwipe,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .tactilePressScale(rowInteraction, pressedScale = 0.98f)
                .clip(RoundedCornerShape(18.dp))
                .background(bgColor)
                .touchSpecularGlint(cornerRadius = 18.dp, enabled = true)
                .combinedClickable(
                    interactionSource = rowInteraction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onSelect,
                    onLongClick = onLongPressPreview
                )
                .testTag("match_row_${match.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Swiss-grid focus rail pinned strictly to the main icon row — NEVER drifts downward when trays open!
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-9).dp)
                        .width(3.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                )
            }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
        ) {
            when (match) {
                is UniversalMatch.AppMatch -> {
                    if (match.app.icon != null) {
                        Image(
                            bitmap = match.app.icon,
                            contentDescription = match.app.label,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        InitialAvatar(match.app.label.take(1), MaterialTheme.colorScheme.primaryContainer)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = remember(match.app.label, highlightQuery, highlightEnabled, highlightColor) {
                            SmartSearchMatcher.highlightText(match.app.label, highlightQuery, highlightColor, highlightEnabled)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected && onAppCustomAction != null && appQuickActions.isNotEmpty()) {
                        appQuickActions.take(2).forEach { qa ->
                            IconButton(
                                onClick = { onAppCustomAction(match.app, qa) },
                                modifier = Modifier.testTag("app_qa_${qa.id}")
                            ) {
                                Icon(
                                    imageVector = quickActionIcon(qa.iconKey),
                                    contentDescription = qa.label,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (isSelected) {
                        PhysicalKeycapBadge(
                            label = "↵",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                is UniversalMatch.ContactMatch -> {
                    InitialAvatar(match.contact.displayName.take(1).uppercase(), MaterialTheme.colorScheme.secondaryContainer)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = remember(match.contact.displayName, highlightQuery, highlightEnabled, highlightColor) {
                                SmartSearchMatcher.highlightText(match.contact.displayName, highlightQuery, highlightColor, highlightEnabled)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        match.contact.primaryPhone?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (onContactCustomAction != null && contactQuickActions.isNotEmpty()) {
                        contactQuickActions.take(3).forEach { qa ->
                            val accent = quickActionAccentColor(qa, visualStyle.isDark, MaterialTheme.colorScheme.primary)
                            IconButton(
                                onClick = { onContactCustomAction(match.contact, qa) },
                                modifier = Modifier.testTag("contact_qa_${qa.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = if (visualStyle.isDark) 0.18f else 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = quickActionIcon(qa.iconKey),
                                        contentDescription = qa.label,
                                        tint = accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        IconButton(onClick = { onQuickContactAction(match.contact, CommandDomain.SMS) }) {
                            Icon(Icons.Default.Sms, contentDescription = "Mesaj", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                is UniversalMatch.MacroMatch -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = remember(match.command.trigger, highlightQuery, highlightEnabled, highlightColor) {
                                SmartSearchMatcher.highlightText(match.command.trigger, highlightQuery, highlightColor, highlightEnabled)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = match.command.expansion,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(8.dp))
                        PhysicalKeycapBadge(
                            label = "↵",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                is UniversalMatch.ShortcutMatch -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    val scTitle = "${match.appLabel} · ${match.shortcut.shortLabel}"
                    Text(
                        text = remember(scTitle, highlightQuery, highlightEnabled, highlightColor) {
                            SmartSearchMatcher.highlightText(scTitle, highlightQuery, highlightColor, highlightEnabled)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Spacer(Modifier.width(8.dp))
                        PhysicalKeycapBadge(
                            label = "↵",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                is UniversalMatch.HardwareToggleMatch -> {
                    val liveOn = hardwareToggleStates[match.toggle.id] ?: match.toggle.isOn
                    Surface(
                        shape = CircleShape,
                        color = if (liveOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = hardwareToggleLeadingIcon(match.toggle.id, liveOn),
                                contentDescription = null,
                                tint = if (liveOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = match.toggle.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (liveOn) "Açık" else "Kapalı"} · ${match.toggle.commandHint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (liveOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HardwareInlineToggleIconButton(
                        toggleId = match.toggle.id,
                        title = match.toggle.title,
                        isOn = liveOn,
                        hapticEnabled = hapticEnabled,
                        onToggle = { next -> onHardwareToggle(match.toggle.id, next) }
                    )
                }

                is UniversalMatch.SnippetMatch -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = remember(match.snippet.trigger, highlightQuery, highlightEnabled, highlightColor) {
                                    SmartSearchMatcher.highlightText(match.snippet.trigger, highlightQuery, highlightColor, highlightEnabled)
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (match.snippet.title != match.snippet.trigger) {
                                Text(
                                    text = "· ${match.snippet.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = match.snippet.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Şablonu kopyala",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        }

        AnimatedVisibility(
            visible = match is UniversalMatch.AppMatch && (match.app.shortcuts.isNotEmpty() || onLongPressPreview != null) && expandSecondaryTray,
            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(110)),
            exit = shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)) + fadeOut(tween(75))
        ) {
            if (match is UniversalMatch.AppMatch) {
                val appHaptics = rememberZarHaptics(hapticEnabled)
                val pillFill = if (visualStyle.isDark) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f)
                }
                val pillBorder = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (visualStyle.isDark) 0.50f else 0.55f
                )
                val patchbayOrange = braunSignalOrange()
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 48.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    if (onLongPressPreview != null) {
                        item(key = "app_patchbay_${match.app.packageName}") {
                            val pbInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(
                                        interactionSource = pbInteraction,
                                        indication = null,
                                        onClick = {
                                            appHaptics.tapeKey()
                                            onLongPressPreview()
                                        }
                                    )
                                    .testTag("app_patchbay_chip_${match.app.packageName}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .tapeDeckPress(pbInteraction, travelDp = 1.5.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(patchbayOrange.copy(alpha = if (visualStyle.isDark) 0.16f else 0.10f))
                                        .border(0.85.dp, patchbayOrange.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    BraunIndicatorLed(isOn = true, size = 5.5.dp)
                                    Text(
                                        text = "Patchbay",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    items(match.app.shortcuts) { sc ->
                        val scInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    interactionSource = scInteraction,
                                    indication = null,
                                    onClick = {
                                        appHaptics.tapeKey()
                                        onAppShortcutClick(sc)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .tapeDeckPress(scInteraction, travelDp = 1.5.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pillFill)
                                    .border(0.85.dp, pillBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sc.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Braun Tape-Deck Channel Selector + A/B Multi-Line Switch for selected Contact match
        AnimatedVisibility(
            visible = match is UniversalMatch.ContactMatch &&
                (contactQuickActions.isNotEmpty() || onLongPressPreview != null) &&
                expandSecondaryTray,
            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(110)),
            exit = shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)) + fadeOut(tween(75))
        ) {
            if (match is UniversalMatch.ContactMatch) {
                val lockedActionId = contactDefaultChannels[match.contact.id]
                var selectedPhoneIdx by remember(match.contact.id) { mutableIntStateOf(0) }
                val activeContact = remember(match.contact, selectedPhoneIdx) {
                    val chosen = match.contact.phones.getOrNull(selectedPhoneIdx)
                    if (chosen != null && selectedPhoneIdx > 0) {
                        val reordered = listOf(chosen) + match.contact.phones.filterIndexed { i, _ -> i != selectedPhoneIdx }
                        match.contact.copy(phones = reordered)
                    } else match.contact
                }
                Column(
                    modifier = Modifier.padding(start = 46.dp, top = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // A/B Multi-Line Mechanical Selector when contact has 2+ numbers
                    if (match.contact.phones.size > 1) {
                        val lineLabels = remember(match.contact.phones) {
                            match.contact.phones.take(4).mapIndexed { i, p ->
                                p.typeLabel.ifBlank { "HAT ${i + 1}" }.uppercase().take(6)
                            }
                        }
                        BraunBandSelector(
                            labels = lineLabels,
                            selectedIndex = selectedPhoneIdx.coerceIn(0, lineLabels.lastIndex),
                            hapticEnabled = hapticEnabled,
                            onSelectIndex = { selectedPhoneIdx = it },
                            testTag = "contact_line_switch_${match.contact.id}",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (onContactCustomAction != null) {
                            items(contactQuickActions, key = { "uqa_${match.contact.id}_${it.id}" }) { qa ->
                                val accent = quickActionAccentColor(qa, visualStyle.isDark, MaterialTheme.colorScheme.primary)
                                val isLocked = lockedActionId == qa.id
                                BraunTapeActionKey(
                                    icon = quickActionIcon(qa.iconKey),
                                    label = qa.label,
                                    accentColor = accent,
                                    isLedOn = isLocked,
                                    ledColor = accent,
                                    hapticEnabled = hapticEnabled,
                                    onClick = { onContactCustomAction(activeContact, qa) },
                                    onLongClick = onLockContactDefaultChannel?.let { lockFn ->
                                        { lockFn(match.contact, qa) }
                                    },
                                    testTag = "contact_tape_channel_${qa.id}"
                                )
                            }
                        }
                        if (onLongPressPreview != null) {
                            item(key = "contact_card_${match.contact.id}") {
                                BraunTapeActionKey(
                                    icon = Icons.Default.Info,
                                    label = "Kart",
                                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    hapticEnabled = hapticEnabled,
                                    onClick = onLongPressPreview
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactCommandRow(
    contact: ContactEntry,
    domain: CommandDomain,
    messagePreview: String,
    isSelected: Boolean,
    hapticEnabled: Boolean = true,
    swipeActionsEnabled: Boolean = true,
    externalSelectionHighlight: Boolean = false,
    expandSecondaryTray: Boolean = isSelected,
    contactQuickActions: List<CustomQuickAction> = emptyList(),
    contactDefaultChannels: Map<String, String> = emptyMap(),
    onTapContact: (ContactEntry, String?) -> Unit,
    onQuickContactAction: ((ContactEntry, CommandDomain) -> Unit)? = null,
    onContactCustomAction: ((ContactEntry, CustomQuickAction) -> Unit)? = null,
    onLockContactDefaultChannel: ((ContactEntry, CustomQuickAction) -> Unit)? = null,
    onLongPressPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val actionIcon = when (domain) {
        CommandDomain.SMS -> Icons.AutoMirrored.Filled.Send
        CommandDomain.WHATSAPP, CommandDomain.TELEGRAM -> Icons.AutoMirrored.Filled.Chat
        CommandDomain.CALL -> Icons.Default.Call
        CommandDomain.EMAIL -> Icons.Default.Email
        else -> Icons.AutoMirrored.Filled.Send
    }
    val qa0 = contactQuickActions.getOrNull(0)
    val qa1 = contactQuickActions.getOrNull(1)

    val startSwipe = if (onQuickContactAction != null && contact.primaryPhone != null) {
        SwipeRowAction(
            label = "Ara",
            icon = Icons.Default.Call,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onTrigger = { onQuickContactAction(contact, CommandDomain.CALL) }
        )
    } else null
    val endSwipe = when {
        qa0 != null && onContactCustomAction != null -> SwipeRowAction(
            label = qa0.label.take(12),
            icon = quickActionIcon(qa0.iconKey),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            onTrigger = { onContactCustomAction(contact, qa0) }
        )
        onQuickContactAction != null && contact.primaryPhone != null -> SwipeRowAction(
            label = "SMS",
            icon = Icons.Default.Sms,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            onTrigger = { onQuickContactAction(contact, CommandDomain.SMS) }
        )
        else -> null
    }
    val startSecondarySwipe = if (qa0 != null && onContactCustomAction != null) {
        SwipeRowAction(
            label = qa0.label.take(12),
            icon = quickActionIcon(qa0.iconKey),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            onTrigger = { onContactCustomAction(contact, qa0) }
        )
    } else null
    val endSecondarySwipe = if (qa1 != null && onContactCustomAction != null) {
        SwipeRowAction(
            label = qa1.label.take(12),
            icon = quickActionIcon(qa1.iconKey),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            onTrigger = { onContactCustomAction(contact, qa1) }
        )
    } else null

    val visualStyle = LocalZarVisualStyle.current
    SwipeActionRow(
        enabled = swipeActionsEnabled,
        hapticEnabled = hapticEnabled,
        startAction = startSwipe,
        startSecondaryAction = startSecondarySwipe,
        endAction = endSwipe,
        endSecondaryAction = endSecondarySwipe,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(if (isSelected && !externalSelectionHighlight) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                .touchSpecularGlint(cornerRadius = 18.dp, enabled = true)
                .combinedClickable(
                    onClick = { onTapContact(contact, null) },
                    onLongClick = onLongPressPreview
                )
                .testTag("contact_action_row_${contact.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-9).dp)
                        .width(3.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                )
            }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
        ) {
            InitialAvatar(contact.displayName.take(1).uppercase(), MaterialTheme.colorScheme.primaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (messagePreview.isNotBlank()) "“$messagePreview”"
                    else if (domain == CommandDomain.EMAIL) contact.primaryEmail ?: "E-posta yok"
                    else contact.primaryPhone ?: "Numara yok",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (messagePreview.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onContactCustomAction != null && contactQuickActions.isNotEmpty()) {
                contactQuickActions.take(3).forEach { qa ->
                    val accent = quickActionAccentColor(qa, visualStyle.isDark, MaterialTheme.colorScheme.primary)
                    IconButton(
                        onClick = { onContactCustomAction(contact, qa) },
                        modifier = Modifier.testTag("contact_cmd_qa_${qa.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (visualStyle.isDark) 0.18f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = quickActionIcon(qa.iconKey),
                                contentDescription = qa.label,
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            } else {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        }
        // Selected Contact Command Tape-Deck Channel Rail + A/B Multi-Line Switch
        var selectedLineIdx by remember(contact.id) { mutableIntStateOf(0) }
        val activeLinePhone = contact.phones.getOrNull(selectedLineIdx)?.number
        val activeContactForLine = remember(contact, selectedLineIdx) {
            val chosen = contact.phones.getOrNull(selectedLineIdx)
            if (chosen != null && selectedLineIdx > 0) {
                val reordered = listOf(chosen) + contact.phones.filterIndexed { i, _ -> i != selectedLineIdx }
                contact.copy(phones = reordered)
            } else contact
        }
        val lockedChannelId = contactDefaultChannels[contact.id]

        if (contact.phones.size > 1 && domain != CommandDomain.EMAIL) {
            val lineLabels = remember(contact.phones) {
                contact.phones.take(4).mapIndexed { i, p ->
                    p.typeLabel.ifBlank { "HAT ${i + 1}" }.uppercase().take(6)
                }
            }
            Column(
                modifier = Modifier.padding(start = 46.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BraunBandSelector(
                    labels = lineLabels,
                    selectedIndex = selectedLineIdx.coerceIn(0, lineLabels.lastIndex),
                    hapticEnabled = hapticEnabled,
                    onSelectIndex = { idx ->
                        selectedLineIdx = idx
                    },
                    testTag = "contact_cmd_line_switch_${contact.id}",
                    modifier = Modifier.fillMaxWidth()
                )
                if (activeLinePhone != null) {
                    Text(
                        text = activeLinePhone,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = expandSecondaryTray && onContactCustomAction != null && contactQuickActions.isNotEmpty(),
            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(100)),
            exit = shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)) + fadeOut(tween(75))
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(start = 46.dp)
            ) {
                items(contactQuickActions, key = { "cqa_${contact.id}_${it.id}" }) { qa ->
                    val accent = quickActionAccentColor(qa, visualStyle.isDark, MaterialTheme.colorScheme.primary)
                    BraunTapeActionKey(
                        icon = quickActionIcon(qa.iconKey),
                        label = qa.label,
                        accentColor = accent,
                        isLedOn = lockedChannelId == qa.id,
                        ledColor = accent,
                        hapticEnabled = hapticEnabled,
                        onClick = { onContactCustomAction?.invoke(activeContactForLine, qa) },
                        onLongClick = onLockContactDefaultChannel?.let { lockFn ->
                            { lockFn(contact, qa) }
                        }
                    )
                }
                if (onLongPressPreview != null) {
                    item(key = "cqa_card_${contact.id}") {
                        BraunTapeActionKey(
                            icon = Icons.Default.Info,
                            label = "Kart",
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            hapticEnabled = hapticEnabled,
                            onClick = onLongPressPreview
                        )
                    }
                }
            }
        }
            }
        }
    }
}

/**
 * Scenario 2 Gesture-Enabled File Row (clean & quiet):
 * Tap -> Preview · Double-Tap -> External Open · Swipe-Right -> Share · Swipe-Left -> Delete · Hold -> Action Sheet
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GestureFileRow(
    file: SafFileItem,
    isSelected: Boolean,
    hapticEnabled: Boolean,
    onTapPreview: () -> Unit,
    onDoubleTapOpen: () -> Unit,
    onLongPressMenu: () -> Unit,
    onSwipeShare: () -> Unit,
    onSwipeDelete: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var dragOffsetX by remember(file.documentUri) { mutableFloatStateOf(0f) }

    val dateStr = remember(file.lastModified) {
        shortDateFormatter.get()?.format(Date(file.lastModified)).orEmpty()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        if (dragOffsetX > 12f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(modifier = Modifier.padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paylaş", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        } else if (dragOffsetX < -12f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(modifier = Modifier.padding(end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sil", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLowest)
                .pointerInput(file.documentUri) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-180f, 180f)
                        },
                        onDragEnd = {
                            when {
                                dragOffsetX > 95f -> {
                                    if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeShare()
                                }
                                dragOffsetX < -95f -> {
                                    if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeDelete()
                                }
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = { dragOffsetX = 0f }
                    )
                }
                .combinedClickable(
                    onClick = onTapPreview,
                    onDoubleClick = {
                        if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDoubleTapOpen()
                    },
                    onLongClick = {
                        if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressMenu()
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("file_row_${file.name}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = fileCategoryIcon(file.category),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.formattedSize} · $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun WifiShareLiveCard(
    session: LocalShareSession,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onToggleProtocol: () -> Unit,
    onStop: () -> Unit
) {
    val zarColors = LocalZarColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wifi_share_live_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WifiTethering, contentDescription = null, tint = zarColors.success, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wi-Fi Yayını", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${session.files.size} dosya · ${if (session.useHttps) "HTTPS" else "HTTP"} · 15 dk boşta kapanır",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onStop, modifier = Modifier.testTag("stop_wifi_server_btn")) {
                    Icon(Icons.Default.StopCircle, contentDescription = "Yayını durdur", tint = MaterialTheme.colorScheme.error)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                session.qrBitmap?.let { qr ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Image(
                            bitmap = qr,
                            contentDescription = "Yerel Wi-Fi QR Kodu",
                            modifier = Modifier
                                .size(110.dp)
                                .padding(6.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { onCopyUrl(session.shortUrl) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = session.shortUrl,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    if (session.pin != null) {
                        Text(
                            text = "PIN: ${session.pin}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = onToggleProtocol) {
                            Icon(if (session.useHttps) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (session.useHttps) "HTTP" else "HTTPS")
                        }
                        IconButton(onClick = { onShareUrl(session.shortUrl) }) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share_content_desc), modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalculatorLiveCard(
    calc: CalcResult,
    onCopy: () -> Unit,
    onQr: () -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
            alpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.88f)
        ),
        border = visualStyle.glassSpecularBorder(MaterialTheme.colorScheme.primary),
        tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .glassGlossSheen(
                cornerRadius = 22.dp,
                intensity = 0.95f,
                accentTint = MaterialTheme.colorScheme.primary
            )
            .frostedMicroGrain(cornerRadius = 22.dp)
            .testTag("calculator_live_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                RollingOdometerText(
                    text = calc.formattedValue,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = calc.expression,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onQr) {
                Icon(Icons.Default.QrCode2, contentDescription = "QR", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun InlineFeedbackCardView(
    card: InlineFeedbackCard,
    onDismiss: () -> Unit,
    onActionCommand: (String) -> Unit,
    onFillInput: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onShowQr: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onDeleteGrammarRule: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onRequestCapability: (ZarCapability) -> Unit,
    onRequestMissingPermissions: () -> Unit,
    onRefreshPermissions: () -> Unit
) {
    when (card) {
        is InlineFeedbackCard.StatusBanner -> {
            val bg = if (card.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLowest
            val fg = if (card.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bg,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(card.message, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.weight(1f))
                    if (card.actionLabel != null && card.actionCommand != null) {
                        TextButton(onClick = { onActionCommand(card.actionCommand) }) {
                            Text(card.actionLabel)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_content_desc), tint = fg, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        is InlineFeedbackCard.TelemetryCard -> {
            val t = card.telemetry
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Cihaz Durumu", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onCopyText(t.toSummaryText()) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp))
                        }
                    }
                    TelemetryMeter("Pil · ${if (t.isCharging) "Şarjda" else "Pilde"}", "%${t.batteryPercent}", t.batteryPercent / 100f)
                    val usedStorage = (t.totalStorageGb - t.freeStorageGb).coerceAtLeast(0.0)
                    TelemetryMeter(
                        "Depolama · ${String.format(Locale.US, "%.1f", t.freeStorageGb)} GB boş",
                        "${String.format(Locale.US, "%.0f", usedStorage)}/${String.format(Locale.US, "%.0f", t.totalStorageGb)} GB",
                        if (t.totalStorageGb > 0) (usedStorage / t.totalStorageGb).toFloat() else 0f
                    )
                    val usedRam = (t.totalRamGb - t.availRamGb).coerceAtLeast(0.0)
                    TelemetryMeter(
                        "RAM · ${String.format(Locale.US, "%.1f", t.availRamGb)} GB uygun",
                        "${String.format(Locale.US, "%.1f", usedRam)}/${String.format(Locale.US, "%.1f", t.totalRamGb)} GB",
                        if (t.totalRamGb > 0) (usedRam / t.totalRamGb).toFloat() else 0f
                    )
                }
            }
        }

        is InlineFeedbackCard.QrCard -> {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(card.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp)) }
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
                        Image(bitmap = card.bitmap, contentDescription = card.title, modifier = Modifier.size(200.dp).padding(10.dp))
                    }
                    Text(card.content, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onCopyText(card.content) }) { Text("Kopyala") }
                        FilledTonalButton(onClick = { onShareText(card.content) }) { Text("Paylaş") }
                    }
                }
            }
        }

        is InlineFeedbackCard.NotesCard -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Notlar", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp)) }
                    }
                    if (card.notes.isEmpty()) {
                        Text("'.n metin' ile hızlı not ekleyin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        card.notes.take(6).reversed().forEach { note ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(note.content, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onCopyText(note.content) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Sil", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        is InlineFeedbackCard.ClipboardCard -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Pano", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp)) }
                    }
                    Text(card.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onShowQr("Pano", card.text) }) { Text("QR") }
                        FilledTonalButton(onClick = { onActionCommand(".pano .g.çevir") }) { Text("Çevir") }
                        FilledTonalButton(onClick = { onActionCommand(".pano .n") }) { Text("Not") }
                    }
                }
            }
        }

        is InlineFeedbackCard.HistoryCard -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Son Komutlar", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp)) }
                    }
                    if (card.items.isEmpty()) {
                        Text("Henüz komut geçmişi yok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        card.items.take(8).reversed().forEach { entry ->
                            Surface(
                                onClick = { onFillInput(entry.commandText) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = entry.commandText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        is InlineFeedbackCard.PermissionsCard -> {
            val snap = card.snapshot
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("permissions_audit_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Android İzinleri", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (snap.allGranted) "Tüm izinler aktif (${snap.grantedCount}/${snap.totalCount})"
                                else "${snap.grantedCount}/${snap.totalCount} aktif · ${snap.missingEssentialCount} temel eksik",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefreshPermissions,
                            modifier = Modifier.testTag("refresh_permissions_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "İzinleri yenile", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_content_desc), modifier = Modifier.size(18.dp))
                        }
                    }

                    snap.items.forEach { item ->
                        PermissionCapabilityRow(
                            item = item,
                            onActionClick = { onRequestCapability(item.capability) }
                        )
                    }

                    if (snap.hasAnyMissing) {
                        FilledTonalButton(
                            onClick = onRequestMissingPermissions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_missing_permissions_btn")
                        ) {
                            Text("Eksik İzinleri İste")
                        }
                    }
                }
            }
        }

        is InlineFeedbackCard.GrammarRulesCard -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grammar_rules_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gramer Kuralları", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (card.rules.isEmpty()) "5 tutarlılık kuralıyla kendi .komut eklerinizi üretin"
                                else "${card.rules.size} özel gramer eki aktif · sıradan bağımsız çalışır",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_content_desc), modifier = Modifier.size(18.dp))
                        }
                    }

                    if (card.rules.isEmpty()) {
                        val quickExamples = listOf(
                            ".kural .film '.vid.big.size'",
                            ".kural .güvenli '.sun.https.pin'",
                            ".kural .odak '.f.off ve .s.zil.sessiz'"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            quickExamples.forEach { example ->
                                Surface(
                                    onClick = { onFillInput(example) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = example,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            card.rules.reversed().forEach { rule ->
                                val kind = UserGrammarEngine.classifyKind(rule.expansion)
                                Surface(
                                    onClick = { onFillInput(rule.trigger) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grammar_rule_row_${rule.trigger}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = rule.trigger,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = kind.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "→ ${rule.expansion}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteGrammarRule(rule.trigger) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Kuralı sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onOpenStudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_grammar_studio_btn")
                    ) {
                        Text("Stüdyo'da Tutarlılık Denetimiyle Oluştur")
                    }
                }
            }
        }

        is InlineFeedbackCard.HelpCard -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Komut Sözlüğü (dokunarak dene)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(18.dp)) }
                    }
                    val sections = listOf(
                        "Kişiler & İletişim" to listOf(
                            ".m Ahmet 'gelirken ekmek al'" to "SMS hazırla",
                            ".w Ahmet 'merhaba'" to "WhatsApp",
                            ".tg Ahmet" to "Telegram",
                            ".c.favori" to "Favori kişiler",
                            ".c.qr Ahmet" to "MECARD QR paylaş",
                            ".c.düzenle Ahmet" to "Kişiyi düzenle",
                            ".c.yeni Ali 0532..." to "Yeni kişi ekle"
                        ),
                        "Dosyalar & Wi-Fi" to listOf(
                            ".f.big.az.new *.mp4" to "Filtrele & sırala",
                            ".d.big / .d.huge" to "En büyük dosyalar",
                            ".d.dup" to "Yinelenen dosya avcısı",
                            ".d.zipla" to "ZIP oluştur & paylaş",
                            ".d.today.img .paylaş" to "Bugünkü görselleri paylaş",
                            ".d.new.pdf .sun.pin" to "PIN'li Wi-Fi HTTPS + QR",
                            ".d.code.bilgi" to "Dosya özeti & SHA-256"
                        ),
                        "Güç Araçları & Alanlar" to listOf(
                            ".pano / .şablon" to "Pano kasası & şablonlar",
                            ".net / .ping 1.1.1.1" to "Ağ röntgeni & ping testi",
                            ".apk whatsapp" to "Yüklü APK yedekle/paylaş",
                            ".alan / .alan iş" to "Çalışma alanları (Ev/İş/Odak)",
                            ".çiz" to "Hızlı karalama tahtası",
                            "yt lo-fi / gh compose" to "Bang hızlı arama motorları"
                        ),
                        "Sistem & Donanım" to listOf(
                            ".f.on / .f.off" to "El feneri",
                            ".s.medya.40 / .s.panel" to "Ses & panel",
                            ".cam.video / .cam.selfie" to "Kamera & ses kaydı",
                            ".b.wifi / .b.dnd / .b.dev" to "30+ sistem ayarı",
                            ".z.alarm 7 30 / .z.ajanda" to "Alarm, sayaç, takvim",
                            ".izin / .kilit / .k.durum" to "İzinler, ekran kilidi, durum"
                        ),
                        "Android Intents & Web" to listOf(
                            ".i.view https://example.com" to "ACTION_VIEW",
                            ".i.store spotify" to "Play Store ara",
                            ".i.music jazz" to "Müzik çal / ara",
                            ".i.appinfo chrome" to "Uygulama bilgisi",
                            ".i.pkg com.android.settings" to "Paket ID aç",
                            ".g.gh kotlin / .g.en merhaba" to "GitHub / Çeviri"
                        ),
                        "Gramer Genişletme" to listOf(
                            ".kural" to "Özel kuralları listele",
                            ".kural .film '.vid.big.size'" to "Değişimli ek tanımla",
                            ".kural .güvenli '.sun.https.pin'" to "Özel boru eki ekle",
                            ".kural.sil .film" to "Özel kuralı sil"
                        )
                    )
                    sections.forEach { (heading, rows) ->
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        rows.forEach { (cmd, desc) ->
                            val fillCmd = cmd.substringBefore(" / ").trim()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onFillInput(fillCmd) }
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cmd,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Power-user feedback cards are rendered directly in LauncherHomeScreen with rich callbacks
        is InlineFeedbackCard.ClipboardVaultCard,
        is InlineFeedbackCard.NetworkCard,
        is InlineFeedbackCard.PingCard,
        is InlineFeedbackCard.WorkspaceSwitcherCard,
        is InlineFeedbackCard.DuplicatesCard -> Unit
    }
}

@Composable
fun PermissionCapabilityRow(
    item: CapabilityAuditItem,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zarColors = LocalZarColors.current
    val (statusIcon, statusTint) = when (item.state) {
        CapabilityGrantState.GRANTED -> Icons.Default.CheckCircle to zarColors.success
        CapabilityGrantState.PERMANENTLY_DENIED,
        CapabilityGrantState.REVOKED -> Icons.Default.WarningAmber to MaterialTheme.colorScheme.error
        else -> Icons.Default.Shield to MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("perm_row_${item.capability.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = item.statusLabel,
                tint = statusTint,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${item.statusLabel} · ${item.commandsHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.state == CapabilityGrantState.PERMANENTLY_DENIED || item.state == CapabilityGrantState.REVOKED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!item.isGranted && item.actionLabel != null) {
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier.testTag("perm_action_${item.capability.name.lowercase()}")
                ) {
                    Text(item.actionLabel, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TelemetryMeter(label: String, valueText: String, progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
        )
    }
}

@Composable
private fun InitialAvatar(letter: String, bgColor: Color) {
    Surface(shape = CircleShape, color = bgColor, modifier = Modifier.size(34.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = letter.ifBlank { "?" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private fun fileCategoryIcon(category: FileCategory) = when (category) {
    FileCategory.IMAGE -> Icons.Default.Image
    FileCategory.VIDEO -> Icons.Default.Movie
    FileCategory.AUDIO -> Icons.Default.AudioFile
    FileCategory.PDF -> Icons.Default.PictureAsPdf
    FileCategory.TEXT_CODE -> Icons.Default.Code
    FileCategory.ARCHIVE -> Icons.Default.FolderZip
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
}
