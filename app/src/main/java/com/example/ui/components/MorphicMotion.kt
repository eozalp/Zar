package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Calendar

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
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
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
