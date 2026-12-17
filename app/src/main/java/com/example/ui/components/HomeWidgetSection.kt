package com.example.ui.components

import android.appwidget.AppWidgetHostView
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WidthFull
import androidx.compose.material.icons.filled.WidthNormal
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.system.HomeWidgetController
import com.example.system.HomeWidgetEntry
import kotlin.math.roundToInt

/**
 * Renders live, resizable Android AppWidgets on the Home canvas.
 * Supports smooth drag-to-resize height, width toggle (Full / Half), reordering,
 * and clean minimal chrome when not in edit mode.
 */
@Composable
fun HomeWidgetSection(
    widgets: List<HomeWidgetEntry>,
    widgetController: HomeWidgetController,
    isEditMode: Boolean,
    onExitEditMode: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onResizeWidget: (appWidgetId: Int, newHeightDp: Int) -> Unit,
    onToggleWidth: (appWidgetId: Int) -> Unit,
    onMoveWidget: (appWidgetId: Int, delta: Int) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (widgets.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(visible = isEditMode) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Widget Düzenleme",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onAddWidgetClick,
                        modifier = Modifier.testTag("widget_edit_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ekle")
                    }
                    FilledTonalButton(
                        onClick = onExitEditMode,
                        modifier = Modifier.testTag("widget_edit_done_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bitti")
                    }
                }
            }
        }

        widgets.forEachIndexed { idx, entry ->
            ResizableHomeWidgetCard(
                entry = entry,
                canMoveUp = idx > 0,
                canMoveDown = idx < widgets.lastIndex,
                widgetController = widgetController,
                isEditMode = isEditMode,
                onResize = { newHeight -> onResizeWidget(entry.appWidgetId, newHeight) },
                onToggleWidth = { onToggleWidth(entry.appWidgetId) },
                onMoveUp = { onMoveWidget(entry.appWidgetId, -1) },
                onMoveDown = { onMoveWidget(entry.appWidgetId, +1) },
                onRemove = { onRemoveWidget(entry.appWidgetId) }
            )
        }
    }
}

@Composable
private fun ResizableHomeWidgetCard(
    entry: HomeWidgetEntry,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    widgetController: HomeWidgetController,
    isEditMode: Boolean,
    onResize: (Int) -> Unit,
    onToggleWidth: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var liveHeightDp by remember(entry.appWidgetId, entry.heightDp) {
        mutableFloatStateOf(entry.heightDp.toFloat())
    }

    val hostView: AppWidgetHostView? = remember(entry.appWidgetId) {
        widgetController.createHostView(context, entry)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val targetWidthFraction = if (entry.fullWidth) 1f else 0.56f
        val targetWidthDp = (maxWidth.value * targetWidthFraction).roundToInt().coerceAtLeast(120)
        val clampedHeight = liveHeightDp.roundToInt()
            .coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)

        LaunchedEffect(hostView, targetWidthDp, clampedHeight) {
            if (hostView != null) {
                widgetController.updateWidgetSize(hostView, targetWidthDp, clampedHeight)
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isEditMode) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)
            },
            border = if (isEditMode) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else {
                BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            },
            modifier = Modifier
                .fillMaxWidth(targetWidthFraction)
                .testTag("home_widget_${entry.appWidgetId}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entry.label} · ${clampedHeight}dp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 6.dp)
                        )
                        IconButton(onClick = onToggleWidth) {
                            Icon(
                                imageVector = if (entry.fullWidth) Icons.Default.WidthNormal else Icons.Default.WidthFull,
                                contentDescription = if (entry.fullWidth) "Yarım genişlik" else "Tam genişlik",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (canMoveUp) {
                            IconButton(onClick = onMoveUp) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Yukarı taşı", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (canMoveDown) {
                            IconButton(onClick = onMoveDown) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Aşağı taşı", modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onRemove) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Widget'ı kaldır",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(clampedHeight.dp)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hostView != null) {
                        AndroidView(
                            factory = {
                                (hostView.parent as? ViewGroup)?.removeView(hostView)
                                hostView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "${entry.label} yüklenemedi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Interactive bottom resize bar in edit mode (drag handle + -/+ steppers)
                if (isEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val next = (clampedHeight - 28).coerceAtLeast(HomeWidgetEntry.MIN_HEIGHT_DP)
                                liveHeightDp = next.toFloat()
                                onResize(next)
                            }
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Yüksekliği azalt", modifier = Modifier.size(18.dp))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .pointerInput(entry.appWidgetId) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            onResize(
                                                liveHeightDp.roundToInt()
                                                    .coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
                                            )
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            val deltaDp = with(density) { dragAmount.toDp().value }
                                            liveHeightDp = (liveHeightDp + deltaDp)
                                                .coerceIn(
                                                    HomeWidgetEntry.MIN_HEIGHT_DP.toFloat(),
                                                    HomeWidgetEntry.MAX_HEIGHT_DP.toFloat()
                                                )
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = "Boyutlandırmak için sürükle",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Sürükle & Boyutlandır",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val next = (clampedHeight + 28).coerceAtMost(HomeWidgetEntry.MAX_HEIGHT_DP)
                                liveHeightDp = next.toFloat()
                                onResize(next)
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Yüksekliği artır", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
