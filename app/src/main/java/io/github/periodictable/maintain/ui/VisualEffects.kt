package io.github.periodictable.maintain.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * A restrained technical atmosphere for the periodic-table header. The static
 * geometry preserves the light effect without keeping a canvas invalidating
 * continuously while the user reads the table.
 */
@Composable
internal fun PeriodicHeaderBackdrop(
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFFFC857),
) {
    val ink = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color.White
    } else {
        Color.Black
    }
    Canvas(modifier) {
        val drift = 0.35f
        val gridAlpha = if (ink == Color.White) 0.045f else 0.055f
        val stepX = size.width / 18f
        val stepY = size.height / 7f
        for (index in 0..18) {
            val x = index * stepX
            drawLine(
                color = ink.copy(alpha = gridAlpha),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
        }
        for (index in 0..7) {
            val y = index * stepY
            drawLine(
                color = ink.copy(alpha = gridAlpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }
        repeat(16) { index ->
            val angle = index * 0.73f + drift * 0.6f
            val x = size.width * (0.08f + ((index * 0.137f + drift * 0.035f) % 0.84f))
            val y = size.height * (0.12f + ((index * 0.183f) % 0.72f))
            drawCircle(
                color = ink.copy(alpha = 0.18f),
                radius = (1.2f + (index % 3) * 0.45f).dp.toPx(),
                center = Offset(
                    x + cos(angle).toFloat() * 3.dp.toPx(),
                    y + sin(angle).toFloat() * 2.dp.toPx(),
                ),
            )
        }
        repeat(7) { index ->
            val startX = size.width * ((index * 0.173f + drift * 0.06f) % 1f)
            val startY = size.height * (0.16f + index * 0.105f)
            val length = (26.dp.toPx() + (index % 3) * 14.dp.toPx())
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        ink.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(startX, startY),
                end = Offset(startX + length, startY),
                strokeWidth = 0.8.dp.toPx(),
            )
        }
        val scanY = size.height * (0.12f + drift * 0.76f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accent.copy(alpha = 0.0f),
                    accent.copy(alpha = 0.34f),
                    accent.copy(alpha = 0.0f),
                    Color.Transparent,
                ),
            ),
            start = Offset(0f, scanY),
            end = Offset(size.width, scanY),
            strokeWidth = 1.2.dp.toPx(),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    accent.copy(alpha = 0.10f),
                    Color.Transparent,
                    Color.Transparent,
                ),
            ),
            topLeft = Offset(0f, scanY - 18.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, 36.dp.toPx()),
        )
    }
}

@Composable
internal fun Modifier.revealOnEntry(
    delayMillis: Int = 0,
    travelPx: Float = 14f,
): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * travelPx
    }
}

@Composable
internal fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "press-scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
internal fun AccentDot(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(7.dp)
            .background(color, CircleShape),
    )
}
