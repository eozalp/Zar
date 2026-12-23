package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.CustomQuickAction
import com.example.system.HardwareToggleId
import com.example.system.OsCreatureItem
import com.example.system.OsCreatureKind
import com.example.system.quickActionAccentColor
import com.example.system.quickActionIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle

@Composable
fun OsCreatureRow(
    item: OsCreatureItem,
    isSelected: Boolean,
    toggleStates: Map<HardwareToggleId, Boolean> = emptyMap(),
    hapticEnabled: Boolean = true,
    onExecute: () -> Unit,
    onPreview: () -> Unit,
    onHardwareToggle: (HardwareToggleId, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val toggleId = item.toggleId
    val isToggledOn = toggleId?.let { toggleStates[it] == true } ?: false

    val icon = if (toggleId != null) {
        hardwareToggleLeadingIcon(toggleId, isToggledOn)
    } else {
        when (item.kind) {
            OsCreatureKind.INTENT -> Icons.Default.Bolt
            OsCreatureKind.SETTING -> Icons.Default.Settings
            OsCreatureKind.APP_PACKAGE -> Icons.Default.Apps
            OsCreatureKind.CONTACT -> Icons.Default.Person
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onExecute)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("os_creature_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (toggleId != null && isToggledOn) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (toggleId != null && isToggledOn) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = CircleShape,
                    color = if (toggleId != null && isToggledOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (toggleId != null) {
                            if (isToggledOn) "Açık" else "Kapalı"
                        } else {
                            item.category
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (toggleId != null && isToggledOn) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = item.subtitle,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (toggleId != null) {
            HardwareInlineToggleIconButton(
                toggleId = toggleId,
                title = item.title,
                isOn = isToggledOn,
                hapticEnabled = hapticEnabled,
                onToggle = { next -> onHardwareToggle(toggleId, next) }
            )
        }
        IconButton(
            onClick = onPreview,
            modifier = Modifier.testTag("preview_os_creature_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = "Önizle",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OsCreaturePreviewSheet(
    item: OsCreatureItem,
    contactQuickActions: List<CustomQuickAction> = emptyList(),
    onContactCustomAction: ((CustomQuickAction) -> Unit)? = null,
    onDismiss: () -> Unit,
    onExecute: () -> Unit,
    onSecondaryCommand: (String) -> Unit,
    onFillCommand: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShowQr: (String, String) -> Unit
) {
    val visualStyle = LocalZarVisualStyle.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("os_creature_preview_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = item.kind.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.commandHint,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (item.details.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item.details.forEachIndexed { idx, (label, value) ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = value,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (idx < item.details.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }

            if (item.resolvedHandlers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cihazda Karşılayan Uygulamalar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(item.resolvedHandlers, key = { it }) { handler ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = handler,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (item.kind == OsCreatureKind.CONTACT && contactQuickActions.isNotEmpty() && onContactCustomAction != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Hızlı Kişi Aksiyonları",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("contact_preview_custom_actions")
                    ) {
                        items(contactQuickActions, key = { it.id }) { qa ->
                            val accent = quickActionAccentColor(qa, visualStyle.isDark, MaterialTheme.colorScheme.primary)
                            Surface(
                                onClick = { onContactCustomAction(qa) },
                                shape = CircleShape,
                                color = accent.copy(alpha = if (visualStyle.isDark) 0.18f else 0.11f),
                                border = BorderStroke(0.85.dp, accent.copy(alpha = 0.42f)),
                                modifier = Modifier.testTag("contact_preview_qa_${qa.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = quickActionIcon(qa.iconKey),
                                        contentDescription = qa.label,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = qa.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (item.kind == OsCreatureKind.APP_PACKAGE) {
                FilledTonalButton(
                    onClick = { onSecondaryCommand(".apk ${item.subtitle}") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("os_creature_export_apk_btn")
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("APK Yedekle & Paylaş (.apk)")
                }
            }

            // Bottom thumb-zone action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onCopy(item.androidAction ?: item.executeCommand) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala")
                }
                val qrContent = item.qrPayload ?: item.dataUri ?: item.executeCommand
                IconButton(onClick = { onShowQr(item.title, qrContent) }) {
                    Icon(Icons.Default.QrCode2, contentDescription = "QR")
                }
                if (item.secondaryActionCommand != null && item.secondaryActionLabel != null) {
                    FilledTonalButton(
                        onClick = { onSecondaryCommand(item.secondaryActionCommand) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(item.secondaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onFillCommand(item.commandHint) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Komutu Yaz", maxLines = 1)
                    }
                }
                Button(
                    onClick = onExecute,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("os_creature_preview_execute_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(item.primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
