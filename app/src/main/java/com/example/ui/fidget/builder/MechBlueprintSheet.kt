package com.example.ui.fidget.builder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Braun Blueprints & Contraption Library Sheet ("ŞABLON / KAYIT").
 * Allows saving the current custom montage and loading built-in or user-created contraptions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MechBlueprintSheet(
    currentBlueprintId: String,
    currentBlueprintName: String,
    userBlueprints: List<MechBlueprint>,
    signalOrange: Color,
    isDark: Boolean,
    onSaveCurrent: (String) -> Unit,
    onLoadBlueprint: (MechBlueprint) -> Unit,
    onDeleteUserBlueprint: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var saveName by remember(currentBlueprintName) {
        mutableStateOf(
            if (currentBlueprintName == "Boş Tezgah") "Özel Düzenek" else "$currentBlueprintName +"
        )
    }

    val containerBg = if (isDark) Color(0xFF16191E) else Color(0xFFF6F3EC)
    val cardBg = if (isDark) Color(0xFF20242B) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = containerBg,
        modifier = Modifier.testTag("workbench_blueprint_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text = "ZAR ATÖLYE · ŞABLON & KAYIT",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Save Current Contraption Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { if (it.length <= 28) saveName = it },
                    singleLine = true,
                    label = { Text("Düzenek Adı") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workbench_save_name_input")
                )
                Button(
                    onClick = {
                        val trimmed = saveName.trim().ifEmpty { "Özel Düzenek" }
                        onSaveCurrent(trimmed)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = signalOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("workbench_save_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = " KAYDET",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (userBlueprints.isNotEmpty()) {
                    item(key = "header_user") {
                        Text(
                            text = "KAYITLI DÜZENEKLERİN (${userBlueprints.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = signalOrange
                        )
                    }
                    items(userBlueprints, key = { it.id }) { bp ->
                        BlueprintRowCard(
                            blueprint = bp,
                            isActive = bp.id == currentBlueprintId,
                            cardBg = cardBg,
                            borderColor = borderColor,
                            signalOrange = signalOrange,
                            onSelect = { onLoadBlueprint(bp) },
                            onDelete = { onDeleteUserBlueprint(bp.id) }
                        )
                    }
                    item(key = "spacer_mid") {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                item(key = "header_builtin") {
                    Text(
                        text = "HAZIR BRAUN ŞABLONLARI",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(BuiltInContraptions.all, key = { it.id }) { bp ->
                    BlueprintRowCard(
                        blueprint = bp,
                        isActive = bp.id == currentBlueprintId,
                        cardBg = cardBg,
                        borderColor = borderColor,
                        signalOrange = signalOrange,
                        onSelect = { onLoadBlueprint(bp) },
                        onDelete = null
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun BlueprintRowCard(
    blueprint: MechBlueprint,
    isActive: Boolean,
    cardBg: Color,
    borderColor: Color,
    signalOrange: Color,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) signalOrange else borderColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .testTag("workbench_blueprint_${blueprint.id}")
            .semantics { contentDescription = "Şablonu yükle: ${blueprint.name}" }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = blueprint.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isActive) signalOrange else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${blueprint.parts.size}P · ${blueprint.links.size}B",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = blueprint.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("workbench_delete_bp_${blueprint.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Kayıtlı düzeneği sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
