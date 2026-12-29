package io.github.periodictable.maintain.ui

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A12),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4B4),
    onPrimaryContainer = Color(0xFF321C00),
    inversePrimary = Color(0xFFE2A83C),
    secondary = Color(0xFF176D87),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE9F3),
    onSecondaryContainer = Color(0xFF00323F),
    tertiary = Color(0xFF2F6B3F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC9EFCF),
    onTertiaryContainer = Color(0xFF06210F),
    background = Color(0xFFF6F6F4),
    onBackground = Color(0xFF111819),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111819),
    surfaceVariant = Color(0xFFE7E7E3),
    onSurfaceVariant = Color(0xFF4B5A5C),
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
    primary = Color(0xFFFFC24B),
    onPrimary = Color(0xFF2A1E00),
    primaryContainer = Color(0xFF3B301A),
    onPrimaryContainer = Color(0xFFFFE1A6),
    inversePrimary = Color(0xFF8A5A12),
    secondary = Color(0xFF4FC3E8),
    onSecondary = Color(0xFF00202B),
    secondaryContainer = Color(0xFF11485C),
    onSecondaryContainer = Color(0xFFBFE9F7),
    tertiary = Color(0xFF6FD08E),
    onTertiary = Color(0xFF00210F),
    tertiaryContainer = Color(0xFF1C4B2C),
    onTertiaryContainer = Color(0xFFBEF2C8),
    background = Color(0xFF0F1216),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF14181D),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF20262D),
    onSurfaceVariant = Color(0xFFAEB7C2),
    surfaceTint = Color(0xFFFFC24B),
    inverseSurface = Color(0xFFE4E7EC),
    inverseOnSurface = Color(0xFF23282E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF7C8794),
    outlineVariant = Color(0xFF333C46),
    scrim = Color.Black,
    surfaceBright = Color(0xFF3A434D),
    surfaceDim = Color(0xFF0C0F13),
    surfaceContainer = Color(0xFF171C22),
    surfaceContainerHigh = Color(0xFF1E242B),
    surfaceContainerHighest = Color(0xFF262D35),
    surfaceContainerLow = Color(0xFF12161B),
    surfaceContainerLowest = Color(0xFF0C0F13),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/**
 * Shared geometry for the dense, data-first visual language observed in the
 * reference app. Pages should use these values instead of creating parallel
 * header, navigation or panel spacing systems.
 */
internal object AppVisualTokens {
    val HeaderHeight = 70.dp
    val CompactHeaderHeight = 58.dp
    val NavigationHeight = 80.dp
    val NavigationInset = 8.dp
    val NavigationRadius = 16.dp
    val PanelRadius = 8.dp
    val CellRadius = 2.dp
    val PageGutter = 16.dp
}

private val AppTypography = Typography().run {
    copy(
        displayLarge = TextStyle(
            fontSize = 52.sp,
            lineHeight = 54.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        displayMedium = TextStyle(
            fontSize = 40.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        headlineMedium = TextStyle(
            fontSize = 28.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        headlineSmall = TextStyle(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
        titleSmall = TextStyle(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
        bodyLarge = TextStyle(
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp,
        ),
        bodyMedium = TextStyle(
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp,
        ),
        bodySmall = TextStyle(
            fontSize = 12.sp,
            lineHeight = 17.sp,
            letterSpacing = 0.sp,
        ),
        labelLarge = TextStyle(
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
        labelMedium = TextStyle(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
        labelSmall = TextStyle(
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
    )
}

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
        typography = AppTypography,
        content = content,
    )
}
