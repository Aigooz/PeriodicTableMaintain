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
    primary = Color(0xFF006C67),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F2EA),
    onPrimaryContainer = Color(0xFF00201E),
    inversePrimary = Color(0xFF74E0D2),
    secondary = Color(0xFF9A5B00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2B7),
    onSecondaryContainer = Color(0xFF2B1600),
    tertiary = Color(0xFF285D99),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7E7FF),
    onTertiaryContainer = Color(0xFF001B3A),
    background = Color(0xFFF2F6F5),
    onBackground = Color(0xFF111819),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111819),
    surfaceVariant = Color(0xFFE4ECEA),
    onSurfaceVariant = Color(0xFF536363),
    surfaceTint = Color(0xFF006C67),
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
    surfaceDim = Color(0xFFD7E0DE),
    surfaceContainer = Color(0xFFF1F6F5),
    surfaceContainerHigh = Color(0xFFEBF1EF),
    surfaceContainerHighest = Color(0xFFE4ECEA),
    surfaceContainerLow = Color(0xFFF8FBFA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF74E0D2),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF0D554E),
    onPrimaryContainer = Color(0xFFBFF4EC),
    inversePrimary = Color(0xFF006C67),
    secondary = Color(0xFFFFC46B),
    onSecondary = Color(0xFF452B00),
    secondaryContainer = Color(0xFF633F00),
    onSecondaryContainer = Color(0xFFFFE2B5),
    tertiary = Color(0xFFA6C8FF),
    onTertiary = Color(0xFF00315E),
    tertiaryContainer = Color(0xFF174878),
    onTertiaryContainer = Color(0xFFD7E7FF),
    background = Color(0xFF0C1115),
    onBackground = Color(0xFFF3F7F7),
    surface = Color(0xFF131A20),
    onSurface = Color(0xFFF3F7F7),
    surfaceVariant = Color(0xFF202B33),
    onSurfaceVariant = Color(0xFFB3C0C5),
    surfaceTint = Color(0xFF74E0D2),
    inverseSurface = Color(0xFFE4ECEA),
    inverseOnSurface = Color(0xFF26302F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF849198),
    outlineVariant = Color(0xFF35434B),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2A343C),
    surfaceDim = Color(0xFF0C1115),
    surfaceContainer = Color(0xFF151C22),
    surfaceContainerHigh = Color(0xFF1D252D),
    surfaceContainerHighest = Color(0xFF273139),
    surfaceContainerLow = Color(0xFF10171C),
    surfaceContainerLowest = Color(0xFF080C10),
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
