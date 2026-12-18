package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.system.FilePowerTools
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private data class SketchStroke(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float
)

/**
 * Full-screen minimalist Quick Sketch Pad (.çiz / Home Gesture / Home Menu) with Ink-to-Pill minimize:
 * Draw a quick diagram, note, or phone number, minimize into a floating corner pill while checking
 * Home search/contacts, then restore with all strokes intact — or save as PNG / 1-tap share directly.
 */
@Composable
fun QuickSketchOverlay(
    isMinimized: Boolean = false,
    onMinimize: () -> Unit = {},
    onRestore: () -> Unit = {},
    onStatusMessage: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    // Only intercept Back when full-screen so minimizing never hijacks Home navigation
    BackHandler(enabled = !isMinimized) { onDismiss() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visualStyle = LocalZarVisualStyle.current
    var darkPaper by remember { mutableStateOf(false) }
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    val palette = remember(darkPaper) {
        listOf(
            if (darkPaper) Color(0xFFF5F7FA) else Color(0xFF151922),
            Color(0xFF1A73E8),
            Color(0xFFE53935),
            Color(0xFF1E8E3E),
            Color(0xFFF9AB00),
            Color(0xFF8E24AA)
        )
    }
    var selectedColorIdx by remember { mutableIntStateOf(0) }
    val strokeWidths = remember { listOf(6f, 13f, 24f) }
    var selectedWidthIdx by remember { mutableIntStateOf(1) }

    val activeColor = palette.getOrElse(selectedColorIdx) { palette.first() }
    val activeWidth = strokeWidths.getOrElse(selectedWidthIdx) { 13f }
    val paperColor = if (darkPaper) Color(0xFF12151C) else Color(0xFFFAFBFD)
    val inkOnPaper = if (darkPaper) Color(0xFFF2F4F8) else Color(0xFF1A1E26)

    if (isMinimized) {
        // Ink-to-Pill floating minimized dock anchored above the command capsule
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 104.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            val pillInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onRestore,
                interactionSource = pillInteraction,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = visualStyle.surfaceAlpha(0.96f, 0.90f)
                ),
                border = visualStyle.glassSpecularBorder()
                    ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .tactilePressScale(interactionSource = pillInteraction, pressedScale = 0.96f)
                    .testTag("quick_sketch_minimized_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    // Live scaled-down vector thumbnail of current strokes
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(paperColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sx = size.width / canvasSize.width.coerceAtLeast(1).toFloat()
                            val sy = size.height / canvasSize.height.coerceAtLeast(1).toFloat()
                            val strokeScale = minOf(sx, sy)
                            strokes.forEach { s ->
                                if (s.points.size == 1) {
                                    val p = s.points.first()
                                    drawCircle(
                                        color = s.color,
                                        radius = (s.widthPx * strokeScale).coerceAtLeast(1.5f),
                                        center = Offset(p.x * sx, p.y * sy)
                                    )
                                } else if (s.points.size > 1) {
                                    val path = Path().apply {
                                        moveTo(s.points.first().x * sx, s.points.first().y * sy)
                                        for (i in 1 until s.points.size) {
                                            lineTo(s.points[i].x * sx, s.points[i].y * sy)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = s.color,
                                        style = Stroke(
                                            width = (s.widthPx * strokeScale).coerceAtLeast(1.4f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(end = 2.dp)) {
                        Text(
                            text = "Çizim",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (strokes.isEmpty()) "Devam et" else "${strokes.size} çizgi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sketch_pill_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Çizimi kapat",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        return
    }

    AnimatedContent(
        targetState = Unit,
        transitionSpec = {
            (fadeIn(tween(150)) + scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f))
        },
        label = "quick_sketch_fullscreen"
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(paperColor)
                .testTag("quick_sketch_overlay")
        ) {
            // Drawing Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { if (it.width > 0 && it.height > 0) canvasSize = it }
                    .pointerInput(activeColor, activeWidth) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints = listOf(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    strokes.add(SketchStroke(activePoints, activeColor, activeWidth))
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = {
                                activePoints = emptyList()
                            }
                        )
                    }
            ) {
                fun drawStroke(pts: List<Offset>, color: Color, width: Float) {
                    if (pts.isEmpty()) return
                    if (pts.size == 1) {
                        drawCircle(color = color, radius = width / 2f, center = pts.first())
                        return
                    }
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val curr = pts[i]
                            val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                            quadraticTo(prev.x, prev.y, mid.x, mid.y)
                        }
                        lineTo(pts.last().x, pts.last().y)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                strokes.forEach { s -> drawStroke(s.points, s.color, s.widthPx) }
                if (activePoints.isNotEmpty()) {
                    drawStroke(activePoints, activeColor, activeWidth)
                }
            }

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("sketch_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Çizimi kapat")
                        }
                        Text(
                            text = "Karalama",
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("sketch_minimize_btn")
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Köşeye küçült")
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { darkPaper = !darkPaper },
                            modifier = Modifier.testTag("sketch_paper_toggle")
                        ) {
                            Icon(Icons.Default.Contrast, contentDescription = "Kağıt rengini değiştir")
                        }
                        IconButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier.testTag("sketch_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Geri al")
                        }
                        IconButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier.testTag("sketch_clear_btn")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Temizle")
                        }
                    }
                }
            }

            if (strokes.isEmpty() && activePoints.isEmpty()) {
                Text(
                    text = "Çizmeye başla — köşeye küçült, kaydet veya paylaş",
                    style = MaterialTheme.typography.bodyMedium,
                    color = inkOnPaper.copy(alpha = 0.36f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Bottom Floating Thumb Toolbar
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Ink color dots
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            palette.forEachIndexed { idx, col ->
                                val selected = idx == selectedColorIdx
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColorIdx = idx }
                                ) {}
                            }
                        }

                        // Stroke thickness selectors
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            strokeWidths.forEachIndexed { idx, _ ->
                                val selected = idx == selectedWidthIdx
                                Surface(
                                    onClick = { selectedWidthIdx = idx },
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Box(
                                            modifier = Modifier
                                                .size((6 + idx * 5).dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (strokes.isEmpty()) {
                                    onStatusMessage("Kaydetmek için önce bir şeyler çizin", true)
                                    return@FilledTonalButton
                                }
                                val snapshot = strokes.toList()
                                scope.launch {
                                    val res = saveSketchPngToGallery(context, snapshot, canvasSize, paperColor)
                                    res.onSuccess { label ->
                                        onStatusMessage("Çizim kaydedildi: $label", false)
                                        onDismiss()
                                    }.onFailure { err ->
                                        onStatusMessage(err.message ?: "Çizim kaydedilemedi", true)
                                    }
                                }
                            },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sketch_save_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kaydet (PNG)")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (strokes.isEmpty()) {
                                    onStatusMessage("Paylaşmak için önce bir şeyler çizin", true)
                                    return@FilledTonalButton
                                }
                                val snapshot = strokes.toList()
                                scope.launch {
                                    val fileRes = renderSketchToCacheFile(context, snapshot, canvasSize, paperColor)
                                    fileRes.onSuccess { file ->
                                        FilePowerTools.shareCachedFile(context, file, "image/png", "Çizimi Paylaş")
                                        onDismiss()
                                    }.onFailure { err ->
                                        onStatusMessage(err.message ?: "Paylaşım başarısız", true)
                                    }
                                }
                            },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sketch_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Paylaş")
                        }
                    }
                }
            }
        }
    }
}

private fun renderSketchBitmap(
    strokes: List<SketchStroke>,
    size: IntSize,
    paperColor: Color
): Bitmap {
    val w = size.width.coerceIn(480, 2160)
    val h = size.height.coerceIn(480, 2880)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(paperColor.toArgb())

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    for (s in strokes) {
        paint.color = s.color.toArgb()
        paint.strokeWidth = s.widthPx
        val pts = s.points
        if (pts.isEmpty()) continue
        if (pts.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pts.first().x, pts.first().y, s.widthPx / 2f, paint)
            paint.style = Paint.Style.STROKE
        } else {
            val path = android.graphics.Path()
            path.moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                path.quadTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
            }
            path.lineTo(pts.last().x, pts.last().y)
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}

private suspend fun renderSketchToCacheFile(
    context: Context,
    strokes: List<SketchStroke>,
    size: IntSize,
    paperColor: Color
): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = renderSketchBitmap(strokes, size, paperColor)
        val dir = File(context.cacheDir, "shared_sketches").apply { mkdirs() }
        val file = File(dir, "zar_cizim_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        file
    }
}

private suspend fun saveSketchPngToGallery(
    context: Context,
    strokes: List<SketchStroke>,
    size: IntSize,
    paperColor: Color
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = renderSketchBitmap(strokes, size, paperColor)
        val fileName = "Zar_Cizim_${System.currentTimeMillis()}.png"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Zar")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Medya deposu açılamadı")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                } ?: error("Görsel yazılamadı")
                "Pictures/Zar/$fileName"
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Zar").apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                outFile.name
            }
        } finally {
            bmp.recycle()
        }
    }
}
