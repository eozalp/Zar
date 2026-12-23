package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZarVisualStyle
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tactile micro-compression spring for interactive cards, pills, and buttons.
 * Runs purely on GPU via graphicsLayer — zero layout passes and zero idle cost.
 */
fun Modifier.tactilePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "tactile_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Optical vertical edge fade for scrollable lists so results dissolve smoothly
 * instead of clipping sharply against the top/bottom bounds.
 */
fun Modifier.fadingVerticalEdges(
    topFadeHeight: Dp = 18.dp,
    bottomFadeHeight: Dp = 14.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val heightPx = size.height
        if (heightPx <= 0f) return@drawWithContent
        val topPx = topFadeHeight.toPx().coerceAtMost(heightPx * 0.25f)
        val bottomPx = bottomFadeHeight.toPx().coerceAtMost(heightPx * 0.25f)
        if (topPx > 1f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx
                ),
                blendMode = BlendMode.DstIn
            )
        }
        if (bottomPx > 1f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = heightPx - bottomPx,
                    endY = heightPx
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }

/**
 * Rolling odometer-style numeric text where each changing character slides
 * vertically with crisp spring-like ease. Zero idle CPU (animates only on value change).
 */
@Composable
fun RollingOdometerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    animate: Boolean = true
) {
    val resolvedStyle = remember(style, fontFamily, fontWeight) {
        style.copy(
            fontFamily = fontFamily ?: style.fontFamily,
            fontWeight = fontWeight ?: style.fontWeight,
            fontFeatureSettings = "tnum"
        )
    }
    if (!animate || text.length > 26) {
        Text(
            text = text,
            modifier = modifier,
            style = resolvedStyle,
            color = color,
            maxLines = 1
        )
        return
    }
    Row(modifier = modifier) {
        text.forEachIndexed { index, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    val isGoingUp = targetState > initialState
                    (slideInVertically(tween(150)) { if (isGoingUp) it / 2 else -it / 2 } + fadeIn(tween(110))) togetherWith
                        (slideOutVertically(tween(130)) { if (isGoingUp) -it / 2 else it / 2 } + fadeOut(tween(90))) using
                        SizeTransform(clip = false)
                },
                label = "odometer_char_$index"
            ) { charState ->
                Text(
                    text = charState.toString(),
                    style = resolvedStyle,
                    color = color,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Thin morphic shimmer hairline used only during active loading states (e.g. file preview load).
 * Unmounts immediately when loading finishes -> zero idle battery cost.
 */
@Composable
fun MorphicShimmerHairline(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 2.5.dp
) {
    val transition = rememberInfiniteTransition(label = "morphic_shimmer_line")
    val phase by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_phase"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        (phase - 0.35f).coerceIn(0f, 1f) to Color.Transparent,
                        phase.coerceIn(0f, 1f) to color.copy(alpha = 0.85f),
                        (phase + 0.35f).coerceIn(0f, 1f) to Color.Transparent
                    )
                )
            )
    )
}

/**
 * Subtle circadian tint (warm amber glow late at night 22:00..06:00, neutral during daytime).
 * Uses local system clock only — zero sensors, zero permissions, zero polling.
 */
@Composable
fun rememberCircadianGlassTint(isDarkTheme: Boolean): Color {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val isNightHours = hour >= 22 || hour < 6
    return when {
        isNightHours && isDarkTheme -> Color(0xFFFFB76B).copy(alpha = 0.045f)
        isNightHours && !isDarkTheme -> Color(0xFFFF9800).copy(alpha = 0.03f)
        else -> Color.Transparent
    }
}

/**
 * Refractive Glass Touch Specular Glint:
 * Passively tracks local touch coordinates (without consuming gestures) and illuminates
 * a soft radial light reflection along the card/capsule rim right under the user's thumb.
 * Zero idle CPU/GPU cost — draws only while pressed or fading out (~220ms).
 */
fun Modifier.touchSpecularGlint(
    cornerRadius: Dp = 24.dp,
    glintColor: Color = Color.White,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var isTouching by remember { mutableStateOf(false) }
    val glintAlpha by animateFloatAsState(
        targetValue = if (isTouching) 1f else 0f,
        animationSpec = tween(durationMillis = if (isTouching) 70 else 240),
        label = "touch_specular_glint_alpha"
    )

    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touchPos = down.position
                isTouching = true
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active == null) {
                        isTouching = false
                        break
                    }
                    touchPos = active.position
                }
            }
        }
        .drawWithContent {
            drawContent()
            val pos = touchPos
            if (glintAlpha > 0.01f && pos != null && size.width > 0f && size.height > 0f) {
                val radiusPx = (size.minDimension * 1.45f).coerceAtLeast(120f)
                val cr = cornerRadius.toPx()
                // Soft inner glass sheen under thumb
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glintColor.copy(alpha = 0.14f * glintAlpha),
                            Color.Transparent
                        ),
                        center = pos,
                        radius = radiusPx
                    ),
                    cornerRadius = CornerRadius(cr, cr)
                )
                // Crisp specular rim illumination along the glass edge nearest the thumb
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glintColor.copy(alpha = 0.55f * glintAlpha),
                            glintColor.copy(alpha = 0.12f * glintAlpha),
                            Color.Transparent
                        ),
                        center = pos,
                        radius = radiusPx * 0.85f
                    ),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
        }
}

// =================================================================================================
// GOLDEN EYECANDY PACK — Zero-idle-battery optical & kinetic GPU primitives
// =================================================================================================

/**
 * Process-level singleton generating a tiny 96×96 deterministic monochrome frosted-glass grain tile ONCE.
 * Zero per-frame allocations, zero animation cost — gives translucent glass surfaces real sapphire texture.
 */
private object FrostedGrainCache {
    val tile: ImageBitmap by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x5A2E91C3L
        for (i in pixels.indices) {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val v = ((seed ushr 24) and 0xFFL).toInt()
            // High-contrast micro-speckle: alpha encodes grain intensity on pure white/black pixels
            val lum = if (v > 128) 255 else 0
            val a = ((kotlin.math.abs(v - 128) * 2).coerceIn(0, 255) * 0.42f).toInt()
            pixels[i] = AndroidColor.argb(a, lum, lum, lum)
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        bmp.asImageBitmap()
    }
}

/**
 * Frosted Micro-Grain Glass Overlay:
 * Stamps a subtle static sapphire-glass grain texture across translucent capsules, pills, and cards.
 * Automatically respects the global Studio eyecandy toggle.
 */
fun Modifier.frostedMicroGrain(
    cornerRadius: Dp = 24.dp,
    alpha: Float = 0.055f,
    enabled: Boolean = true
): Modifier = composed {
    val style = LocalZarVisualStyle.current
    if (!enabled || !style.eyecandyEnabled || !style.translucentSurfaces) return@composed this
    val tile = remember { FrostedGrainCache.tile }
    val resolvedAlpha = if (style.isDark) alpha * 1.15f else alpha * 0.85f
    this.drawWithContent {
        drawContent()
        if (size.width <= 0f || size.height <= 0f) return@drawWithContent
        val cr = cornerRadius.toPx()
        val path = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(cr, cr)))
        }
        clipPath(path) {
            val tileW = tile.width
            val tileH = tile.height
            var y = 0
            while (y < size.height.toInt()) {
                var x = 0
                while (x < size.width.toInt()) {
                    drawImage(
                        image = tile,
                        dstOffset = IntOffset(x, y),
                        dstSize = IntSize(tileW, tileH),
                        alpha = resolvedAlpha
                    )
                    x += tileW
                }
                y += tileH
            }
        }
    }
}

/**
 * Kinetic Execute Shockwave:
 * Emits a silky single-shot specular light ring expanding outward from a capsule or card whenever
 * [triggerNonce] increments. Runs for 420ms then sleeps with zero idle battery draw.
 */
fun Modifier.executeShockwave(
    triggerNonce: Int,
    waveColor: Color,
    cornerRadius: Dp = 24.dp,
    enabled: Boolean = true
): Modifier = composed {
    val style = LocalZarVisualStyle.current
    if (!enabled || !style.eyecandyEnabled) return@composed this
    val progress = remember { Animatable(1f) }
    LaunchedEffect(triggerNonce) {
        if (triggerNonce > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
            )
        }
    }
    this.drawWithContent {
        drawContent()
        val p = progress.value
        if (p < 0.99f && size.width > 0f && size.height > 0f) {
            val spreadPx = 18.dp.toPx() * p
            val alpha = (1f - p) * (1f - p) * 0.72f
            val cr = (cornerRadius.toPx() + spreadPx * 0.65f)
            drawRoundRect(
                color = waveColor.copy(alpha = alpha),
                topLeft = Offset(-spreadPx, -spreadPx),
                size = Size(size.width + spreadPx * 2f, size.height + spreadPx * 2f),
                cornerRadius = CornerRadius(cr, cr),
                style = Stroke(width = (2.6.dp.toPx() * (1f - p * 0.65f)).coerceAtLeast(0.8f))
            )
        }
    }
}

/**
 * Optical Liquid Glass Gloss Sheen:
 * Adds subtle multi-layer specular sheen (top glass dome highlight, diagonal gloss sweep,
 * and crisp inner specular top-lip) to any rounded Surface/Box.
 * Pure static draw-pass — zero offscreen layers, zero allocations, zero idle battery cost.
 */
fun Modifier.glassGlossSheen(
    cornerRadius: Dp = 24.dp,
    intensity: Float = 1f,
    accentTint: Color? = null,
    enabled: Boolean = true
): Modifier = composed {
    val style = LocalZarVisualStyle.current
    if (!enabled || !style.eyecandyEnabled) return@composed this
    val k = intensity.coerceIn(0.25f, 1.5f)
    val isDark = style.isDark
    val resolvedAccent = accentTint ?: style.wallpaperAccentTint

    this.drawWithContent {
        drawContent()
        if (size.width <= 0f || size.height <= 0f) return@drawWithContent
        val cr = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
        val corner = CornerRadius(cr, cr)

        // 1. Soft upper glass cushion reflection (gives sculpted curved-acrylic depth)
        val topSheenAlpha = (if (isDark) 0.11f else 0.34f) * k
        val midSheenAlpha = (if (isDark) 0.025f else 0.06f) * k
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = topSheenAlpha),
                    0.34f to Color.White.copy(alpha = midSheenAlpha),
                    0.56f to Color.Transparent
                ),
                startY = 0f,
                endY = size.height
            ),
            cornerRadius = corner
        )

        // 2. Subtle angled specular gloss sweep from top-left toward center
        val diagAlpha = (if (isDark) 0.075f else 0.20f) * k
        val diagColor = if (resolvedAccent != null) {
            Color(
                red = (Color.White.red * 0.78f + resolvedAccent.red * 0.22f).coerceIn(0f, 1f),
                green = (Color.White.green * 0.78f + resolvedAccent.green * 0.22f).coerceIn(0f, 1f),
                blue = (Color.White.blue * 0.78f + resolvedAccent.blue * 0.22f).coerceIn(0f, 1f),
                alpha = diagAlpha
            )
        } else {
            Color.White.copy(alpha = diagAlpha)
        }
        drawRoundRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to diagColor,
                    0.28f to Color.White.copy(alpha = diagAlpha * 0.35f),
                    0.58f to Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.72f, size.height * 0.85f)
            ),
            cornerRadius = corner
        )

        // 3. Razor-crisp inner top-lip specular rim + subtle bottom glass thickness shade
        val rimWidthPx = 0.85.dp.toPx()
        val inset = rimWidthPx * 0.5f
        val innerSize = Size(
            width = (size.width - rimWidthPx).coerceAtLeast(0f),
            height = (size.height - rimWidthPx).coerceAtLeast(0f)
        )
        val innerCorner = CornerRadius((cr - inset).coerceAtLeast(0f), (cr - inset).coerceAtLeast(0f))
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = (if (isDark) 0.30f else 0.72f) * k),
                    0.38f to Color.Transparent,
                    0.78f to Color.Transparent,
                    1.0f to (if (isDark) Color.Black.copy(alpha = 0.24f * k) else Color(0xFF475569).copy(alpha = 0.08f * k))
                ),
                startY = 0f,
                endY = size.height
            ),
            topLeft = Offset(inset, inset),
            size = innerSize,
            cornerRadius = innerCorner,
            style = Stroke(width = rimWidthPx)
        )
    }
}

/**
 * Zero-Lag Instant-Frame Micro-Settle for Search Result Lists:
 * Rows are 100% visible (alpha = 1f) on frame 0 with ZERO stagger delay so typing speed
 * is never blocked; only a crisp 3.dp high-stiffness micro-settle runs on GPU.
 */
fun Modifier.cascadeRevealItem(
    index: Int,
    revealKey: Any?,
    enabled: Boolean = true
): Modifier = composed {
    val style = LocalZarVisualStyle.current
    if (!enabled || !style.eyecandyEnabled || !style.springAnimationsEnabled || index >= 6) {
        return@composed this
    }
    val progress = remember(revealKey) { Animatable(0f) }
    LaunchedEffect(revealKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }
    graphicsLayer {
        val p = progress.value
        translationY = (1f - p) * 3.dp.toPx()
    }
}

/**
 * Ultra-fast Ambient Color Extractor for Preview Ambilight:
 * Samples a tiny 10×10 grid directly from an ImageBitmap (~0.2ms, zero allocations)
 * to produce a harmonious primary + secondary ambient backlight pair.
 */
object AmbientColorExtractor {
    fun extractPair(bitmap: ImageBitmap): Pair<Color, Color> {
        return runCatching {
            val androidBmp = bitmap.asAndroidBitmap()
            val w = androidBmp.width
            val h = androidBmp.height
            if (w <= 0 || h <= 0) return Color(0xFF3A7BD5) to Color(0xFF2B4C7E)
            var sumR1 = 0L; var sumG1 = 0L; var sumB1 = 0L; var cnt1 = 0L
            var sumR2 = 0L; var sumG2 = 0L; var sumB2 = 0L; var cnt2 = 0L
            val stepX = (w / 10).coerceAtLeast(1)
            val stepY = (h / 10).coerceAtLeast(1)
            var y = stepY / 2
            while (y < h) {
                var x = stepX / 2
                while (x < w) {
                    val px = androidBmp.getPixel(x, y)
                    val r = AndroidColor.red(px)
                    val g = AndroidColor.green(px)
                    val b = AndroidColor.blue(px)
                    val sat = (maxOf(r, g, b) - minOf(r, g, b))
                    val weight = if (sat > 36) 3L else 1L
                    if (y < h / 2) {
                        sumR1 += r * weight; sumG1 += g * weight; sumB1 += b * weight; cnt1 += weight
                    } else {
                        sumR2 += r * weight; sumG2 += g * weight; sumB2 += b * weight; cnt2 += weight
                    }
                    x += stepX
                }
                y += stepY
            }
            val top = if (cnt1 > 0) boostVividness(
                (sumR1 / cnt1).toInt(), (sumG1 / cnt1).toInt(), (sumB1 / cnt1).toInt()
            ) else Color(0xFF3A7BD5)
            val bottom = if (cnt2 > 0) boostVividness(
                (sumR2 / cnt2).toInt(), (sumG2 / cnt2).toInt(), (sumB2 / cnt2).toInt()
            ) else top
            top to bottom
        }.getOrElse { Color(0xFF3A7BD5) to Color(0xFF2B4C7E) }
    }

    private fun boostVividness(r: Int, g: Int, b: Int): Color {
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255), hsv)
        hsv[1] = (hsv[1] * 1.25f).coerceIn(0.28f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.42f, 0.82f)
        return Color(AndroidColor.HSVToColor(hsv))
    }
}

/**
 * Organic 4-Bar Audio Visualizer for Living Dynamic Status Island:
 * Animates smoothly ONLY while [isPlaying] is true; collapses cleanly to calm dots when paused
 * so idle/paused battery draw is strictly zero.
 */
@Composable
fun OrganicAudioWaveBars(
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalZarVisualStyle.current
    val phase = if (isPlaying && style.eyecandyEnabled) {
        val inf = rememberInfiniteTransition(label = "organic_audio_wave")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "audio_wave_phase"
        )
        p
    } else {
        0f
    }

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val offsets = remember { floatArrayOf(0f, 1.35f, 2.75f, 4.1f) }
        val freq = remember { floatArrayOf(1f, 2f, 1f, 2f) }
        for (i in 0 until 4) {
            val targetFrac = if (isPlaying && style.eyecandyEnabled) {
                val wave = 0.5f + 0.5f * sin(phase * freq[i] + offsets[i])
                (0.28f + 0.72f * wave).coerceIn(0.25f, 1f)
            } else {
                0.24f
            }
            val barHeight by animateFloatAsState(
                targetValue = targetFrac,
                animationSpec = if (isPlaying) tween(90) else spring(stiffness = Spring.StiffnessMediumLow),
                label = "audio_bar_$i"
            )
            Box(
                modifier = Modifier
                    .width(2.6.dp)
                    .height((15f * barHeight).dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isPlaying) 0.92f else 0.45f))
            )
        }
    }
}

/**
 * Contextual Screen Rim Overlay (Zero touch interception, pure GPU Canvas):
 * - Torch Beacon Rim: warm golden glow bleeding softly from the top edge while flashlight is ON
 * - Wi-Fi Share Sonar: calm expanding concentric radar pulse from top center while server is active
 * - Copy Shimmer Flash: one-shot emerald light sheen rising from bottom edge on clipboard copy
 * - Workspace Chromatic Wash: one-shot silk color sweep across the viewport when switching spaces
 */
@Composable
fun ContextualScreenRimOverlay(
    isTorchOn: Boolean,
    isWifiSharing: Boolean,
    copyPulseNonce: Int,
    workspaceWashNonce: Int,
    workspaceWashColor: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalZarVisualStyle.current
    if (!style.eyecandyEnabled) return

    // One-shot copy flash
    val copyProgress = remember { Animatable(1f) }
    LaunchedEffect(copyPulseNonce) {
        if (copyPulseNonce > 0) {
            copyProgress.snapTo(0f)
            copyProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    // One-shot workspace chromatic wash
    val washProgress = remember { Animatable(1f) }
    LaunchedEffect(workspaceWashNonce) {
        if (workspaceWashNonce > 0) {
            washProgress.snapTo(0f)
            washProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
        }
    }

    // Active-only ambient beacon animation (mounts ONLY while torch or Wi-Fi share is genuinely ON)
    val beaconPhase = if (isTorchOn || isWifiSharing) {
        val inf = rememberInfiniteTransition(label = "contextual_rim_beacon")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "beacon_phase"
        )
        p
    } else {
        0f
    }

    val hasAnythingToDraw = isTorchOn || isWifiSharing || copyProgress.value < 0.99f || washProgress.value < 0.99f
    if (!hasAnythingToDraw) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // 1. Torch Beacon Rim (warm golden top glow)
        if (isTorchOn) {
            val breath = 0.72f + 0.28f * sin(beaconPhase * 2.0 * PI).toFloat()
            val torchRadius = w * 0.62f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFCA58).copy(alpha = 0.28f * breath),
                        Color(0xFFFF9800).copy(alpha = 0.10f * breath),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, -torchRadius * 0.12f),
                    radius = torchRadius
                ),
                size = Size(w, h * 0.34f)
            )
        }

        // 2. Wi-Fi Share Sonar Pulse (two staggered calm expanding rings from top center)
        if (isWifiSharing) {
            val origin = Offset(w * 0.5f, 34.dp.toPx())
            val maxR = w * 0.55f
            for (ringIdx in 0..1) {
                val p = (beaconPhase + ringIdx * 0.5f) % 1f
                val alpha = (1f - p) * (1f - p) * 0.30f
                drawCircle(
                    color = Color(0xFF2ECC71).copy(alpha = alpha),
                    radius = 24.dp.toPx() + maxR * p,
                    center = origin,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }

        // 3. Copy Shimmer Flash (one-shot emerald sheen gliding up from bottom edge)
        val cp = copyProgress.value
        if (cp < 0.99f) {
            val flashAlpha = sin(cp * PI).toFloat().coerceIn(0f, 1f) * 0.32f
            val bandHeight = h * (0.14f + 0.10f * cp)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF10B981).copy(alpha = flashAlpha)
                    ),
                    startY = h - bandHeight,
                    endY = h
                ),
                topLeft = Offset(0f, h - bandHeight),
                size = Size(w, bandHeight)
            )
        }

        // 4. Workspace Chromatic Wash (one-shot diagonal silk color wave)
        val wp = washProgress.value
        if (wp < 0.99f) {
            val washAlpha = sin(wp * PI).toFloat().coerceIn(0f, 1f) * 0.24f
            val center = Offset(x = w * (0.15f + 0.70f * wp), y = h * (0.88f - 0.55f * wp))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        workspaceWashColor.copy(alpha = washAlpha),
                        workspaceWashColor.copy(alpha = washAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxOf(w, h) * 0.72f
                ),
                radius = maxOf(w, h) * 0.72f,
                center = center
            )
        }
    }
}

/**
 * Tactile Mechanical CLI Keycap Badge (e.g. "↵", "⇥"):
 * Pure static composition with top-lit 0.75dp rim & tabular mono glyph — zero animations,
 * zero idle GPU/CPU cost, giving CLI keyboard precision with Apple/Dieter Rams restraint.
 */
@Composable
fun PhysicalKeycapBadge(
    label: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    val visualStyle = LocalZarVisualStyle.current
    val fg = accentColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val bg = if (accentColor != null) {
        accentColor.copy(alpha = if (visualStyle.isDark) 0.16f else 0.10f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (visualStyle.isDark) 0.85f else 0.90f)
    }
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (visualStyle.isDark) 0.24f else 0.82f),
            (accentColor ?: MaterialTheme.colorScheme.outlineVariant).copy(alpha = if (visualStyle.isDark) 0.35f else 0.45f)
        )
    )
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(0.75.dp, borderBrush),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}


