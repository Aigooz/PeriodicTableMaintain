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
    primary = Color(0xFFFFB600),
    onPrimary = Color(0xFF2B1B00),
    primaryContainer = Color(0xFF3B3220),
    onPrimaryContainer = Color(0xFFFFD98A),
    inversePrimary = Color(0xFF8A5A12),
    secondary = Color(0xFF38B8E8),
    onSecondary = Color(0xFF001F2A),
    secondaryContainer = Color(0xFF164A5D),
    onSecondaryContainer = Color(0xFFBCEBFA),
    tertiary = Color(0xFF62C983),
    onTertiary = Color(0xFF00210B),
    tertiaryContainer = Color(0xFF174D29),
    onTertiaryContainer = Color(0xFFB7F1C2),
    background = Color(0xFF20242B),
    onBackground = Color(0xFFF7F7F8),
    surface = Color(0xFF16191E),
    onSurface = Color(0xFFF7F7F8),
    surfaceVariant = Color(0xFF292D33),
    onSurfaceVariant = Color(0xFFB8BDC5),
    surfaceTint = Color(0xFFFFB600),
    inverseSurface = Color(0xFFE5E6E8),
    inverseOnSurface = Color(0xFF25282C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF6F7887),
    outlineVariant = Color(0xFF2E2E3A),
    scrim = Color.Black,
    surfaceBright = Color(0xFF41444C),
    surfaceDim = Color(0xFF14171B),
    surfaceContainer = Color(0xFF1C2026),
    surfaceContainerHigh = Color(0xFF292D35),
    surfaceContainerHighest = Color(0xFF31343D),
    surfaceContainerLow = Color(0xFF191C22),
    surfaceContainerLowest = Color(0xFF13161A),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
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
    val NavigationRadius = 18.dp
    val PanelRadius = 8.dp
    val CellRadius = 2.dp
    val PageGutter = 16.dp
}

private val AppTypography = Typography().run {
    copy(
        displayLarge = TextStyle(
            fontSize = 52.sp,
            lineHeight = 54.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.sp,
        ),
        displayMedium = TextStyle(
            fontSize = 40.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.sp,
        ),
        headlineLarge = TextStyle(
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        headlineMedium = TextStyle(
            fontSize = 28.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        headlineSmall = TextStyle(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        titleLarge = TextStyle(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
        ),
        titleMedium = TextStyle(
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        titleSmall = TextStyle(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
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
            fontWeight = FontWeight.SemiBold,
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
