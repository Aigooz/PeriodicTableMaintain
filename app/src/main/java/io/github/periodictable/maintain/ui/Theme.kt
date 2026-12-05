package io.github.periodictable.maintain.ui

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A12),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4B4),
    onPrimaryContainer = Color(0xFF321C00),
    inversePrimary = Color(0xFFE2A83C),
    secondary = Color(0xFF176D87),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2B7),
    onSecondaryContainer = Color(0xFF2B1600),
    tertiary = Color(0xFF397044),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7E7FF),
    onTertiaryContainer = Color(0xFF001B3A),
    background = Color(0xFFF1F1EF),
    onBackground = Color(0xFF111819),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111819),
    surfaceVariant = Color(0xFFE6E5E2),
    onSurfaceVariant = Color(0xFF536363),
    surfaceTint = Color(0xFF8A5A12),
    inverseSurface = Color(0xFF26302F),
    inverseOnSurface = Color(0xFFEDF3F1),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF7B8988),
    outlineVariant = Color(0xFFCDD8D6),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD8D7D3),
    surfaceContainer = Color(0xFFF0EFEC),
    surfaceContainerHigh = Color(0xFFE9E7E3),
    surfaceContainerHighest = Color(0xFFE3E1DC),
    surfaceContainerLow = Color(0xFFF7F6F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB21A),
    onPrimary = Color(0xFF2B1B00),
    primaryContainer = Color(0xFF5D4000),
    onPrimaryContainer = Color(0xFFFFE2A8),
    inversePrimary = Color(0xFF8A5A12),
    secondary = Color(0xFF38B8E8),
    onSecondary = Color(0xFF001F2A),
    secondaryContainer = Color(0xFF164A5D),
    onSecondaryContainer = Color(0xFFBCEBFA),
    tertiary = Color(0xFF62C983),
    onTertiary = Color(0xFF00210B),
    tertiaryContainer = Color(0xFF174D29),
    onTertiaryContainer = Color(0xFFB7F1C2),
    background = Color(0xFF1A1E23),
    onBackground = Color(0xFFF2F2F3),
    surface = Color(0xFF1E2227),
    onSurface = Color(0xFFF2F2F3),
    surfaceVariant = Color(0xFF292D33),
    onSurfaceVariant = Color(0xFFBEC2C8),
    surfaceTint = Color(0xFFFFB21A),
    inverseSurface = Color(0xFFE5E6E8),
    inverseOnSurface = Color(0xFF25282C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF92979D),
    outlineVariant = Color(0xFF3A3E45),
    scrim = Color.Black,
    surfaceBright = Color(0xFF363A40),
    surfaceDim = Color(0xFF17191D),
    surfaceContainer = Color(0xFF22262B),
    surfaceContainerHigh = Color(0xFF292D33),
    surfaceContainerHighest = Color(0xFF31353B),
    surfaceContainerLow = Color(0xFF1D2126),
    surfaceContainerLowest = Color(0xFF17191D),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun PeriodicTableTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        content = content,
    )
}
