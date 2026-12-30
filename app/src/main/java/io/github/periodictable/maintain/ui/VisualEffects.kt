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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A flat, data-first header: no decorative grid or glow, only a single quiet
 * bottom hairline so the colourful table below stays the only focal point.
 */
@Composable
internal fun PeriodicHeaderBackdrop(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accent: Color = Color(0xFFFFC857),
) {
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val ink = if (darkSurface) Color.White else Color.Black
    val lineAlpha = if (darkSurface) 0.06f else 0.05f
    Canvas(modifier) {
        drawLine(
            color = ink.copy(alpha = lineAlpha),
            start = Offset(0f, size.height - 0.5.dp.toPx()),
            end = Offset(size.width, size.height - 0.5.dp.toPx()),
            strokeWidth = 1f,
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
