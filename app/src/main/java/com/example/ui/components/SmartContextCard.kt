package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.grammar.SmartActionIcon
import com.example.grammar.SmartContextSuggestion
import com.example.grammar.SmartEntityKind
import com.example.grammar.SmartSuggestedAction
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle

@Composable
fun SmartContextCard(
    suggestion: SmartContextSuggestion,
    hapticEnabled: Boolean,
    onActionClick: (SmartSuggestedAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val useMonoTitle = suggestion.kind in setOf(
        SmartEntityKind.PHONE_NUMBER,
        SmartEntityKind.IBAN,
        SmartEntityKind.LOCAL_IP,
        SmartEntityKind.COORDINATES,
        SmartEntityKind.COLOR_CODE,
        SmartEntityKind.SOCIAL_HANDLE,
        SmartEntityKind.ANDROID_PACKAGE
    )

    val visualStyle = LocalZarVisualStyle.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
            alpha = visualStyle.surfaceAlpha(defaultAlpha = 1f, glassAlpha = 0.88f)
        ),
        border = visualStyle.glassSpecularBorder(MaterialTheme.colorScheme.primary)
            ?: BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        tonalElevation = if (visualStyle.translucentSurfaces) 0.dp else 1.dp,
        shadowElevation = if (visualStyle.translucentSurfaces && visualStyle.isWallpaperBackdrop) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .glassGlossSheen(
                cornerRadius = 24.dp,
                intensity = 0.95f,
                accentTint = MaterialTheme.colorScheme.primary
            )
            .frostedMicroGrain(cornerRadius = 24.dp)
            .testTag("smart_context_card_${suggestion.kind.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: entity badge / live color swatch + understood value + validation chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (suggestion.previewColorArgb != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(suggestion.previewColorArgb))
                            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = entityKindIcon(suggestion.kind),
                                contentDescription = suggestion.kind.badgeLabel,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = suggestion.title,
                        fontFamily = if (useMonoTitle) JetBrainsMonoFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                        fontSize = if (useMonoTitle) 15.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = suggestion.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                suggestion.statusChip?.let { chip ->
                    val bg = if (suggestion.isWarningStatus) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                    val fg = if (suggestion.isWarningStatus) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Surface(shape = CircleShape, color = bg) {
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Thumb-zone horizontal action strip (Primary pill first, all >= 48dp accessible height)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.testTag("smart_actions_row")
            ) {
                items(suggestion.actions, key = { it.id }) { action ->
                    val icon = actionIconVector(action.icon)
                    if (action.isPrimary) {
                        Button(
                            onClick = {
                                if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onActionClick(action)
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("smart_action_${action.id}")
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(action.label, maxLines = 1)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onActionClick(action)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("smart_action_${action.id}")
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(action.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private fun entityKindIcon(kind: SmartEntityKind): ImageVector = when (kind) {
    SmartEntityKind.PHONE_NUMBER -> Icons.Default.Call
    SmartEntityKind.EMAIL_ADDRESS -> Icons.Default.Email
    SmartEntityKind.URL_OR_DOMAIN -> Icons.Default.Language
    SmartEntityKind.LOCAL_IP -> Icons.Default.Router
    SmartEntityKind.IBAN -> Icons.Default.AccountBalance
    SmartEntityKind.COORDINATES -> Icons.Default.LocationOn
    SmartEntityKind.TIME_ALARM -> Icons.Default.Alarm
    SmartEntityKind.DURATION_TIMER -> Icons.Default.Timer
    SmartEntityKind.COLOR_CODE -> Icons.Default.Palette
    SmartEntityKind.SOCIAL_HANDLE -> Icons.Default.AlternateEmail
    SmartEntityKind.ANDROID_PACKAGE -> Icons.Default.Apps
    SmartEntityKind.TRANSLATE_INTENT -> Icons.Default.Translate
    SmartEntityKind.MAP_NAVIGATION -> Icons.Default.Directions
    SmartEntityKind.QUICK_NOTE -> Icons.AutoMirrored.Filled.StickyNote2
}

private fun actionIconVector(icon: SmartActionIcon): ImageVector = when (icon) {
    SmartActionIcon.CALL -> Icons.Default.Call
    SmartActionIcon.SMS -> Icons.Default.Sms
    SmartActionIcon.WHATSAPP -> Icons.AutoMirrored.Filled.Chat
    SmartActionIcon.TELEGRAM -> Icons.AutoMirrored.Filled.Send
    SmartActionIcon.ADD_CONTACT -> Icons.Default.PersonAdd
    SmartActionIcon.CONTACT_CARD -> Icons.Default.Person
    SmartActionIcon.EMAIL -> Icons.Default.Email
    SmartActionIcon.OPEN_URL -> Icons.AutoMirrored.Filled.OpenInNew
    SmartActionIcon.MAP -> Icons.Default.LocationOn
    SmartActionIcon.NAVIGATE -> Icons.Default.Directions
    SmartActionIcon.ALARM -> Icons.Default.Alarm
    SmartActionIcon.TIMER -> Icons.Default.Timer
    SmartActionIcon.CALENDAR -> Icons.Default.Event
    SmartActionIcon.COPY -> Icons.Default.ContentCopy
    SmartActionIcon.SHARE -> Icons.Default.Share
    SmartActionIcon.QR -> Icons.Default.QrCode2
    SmartActionIcon.SAVE_NOTE -> Icons.Default.BookmarkAdd
    SmartActionIcon.TRANSLATE -> Icons.Default.Translate
    SmartActionIcon.SEARCH -> Icons.Default.Search
    SmartActionIcon.APP_OPEN -> Icons.Default.Apps
    SmartActionIcon.APP_INFO -> Icons.Default.Info
    SmartActionIcon.PLAY_STORE -> Icons.Default.Shop
}
