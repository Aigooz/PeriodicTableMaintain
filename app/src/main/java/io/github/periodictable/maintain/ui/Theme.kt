package io.github.periodictable.maintain.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.periodictable.maintain.R

/**
 * Faces reproduced from the reference build: Open Sans carries body and UI text,
 * Nunito SemiBold is reserved for element symbols.
 */
internal val OpenSans = FontFamily(
    Font(R.font.opensans_regular, FontWeight.Normal),
    Font(R.font.opensans_medium, FontWeight.Medium),
    Font(R.font.opensans_semi_bold, FontWeight.SemiBold),
    Font(R.font.opensans_bold, FontWeight.Bold),
)

internal val NunitoSymbol = FontFamily(
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
)

/**
 * Neutral, near-monochrome schemes that mirror the reference app's dark-first
 * language: a charcoal canvas, layered grey surfaces and a single near-white
 * (dark) / near-ink (light) accent. Saturated colour is reserved for element
 * category identification elsewhere in the UI.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF424A56),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFE3E9),
    onPrimaryContainer = Color(0xFF24272E),
    inversePrimary = Color(0xFFC9D0DA),
    secondary = Color(0xFF5A636F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7EAEE),
    onSecondaryContainer = Color(0xFF24272E),
    tertiary = Color(0xFF5A636F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE7EAEE),
    onTertiaryContainer = Color(0xFF24272E),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF24272E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF24272E),
    surfaceVariant = Color(0xFFE7E7E7),
    onSurfaceVariant = Color(0xFF5A636F),
    surfaceTint = Color(0xFF424A56),
    inverseSurface = Color(0xFF31343D),
    inverseOnSurface = Color(0xFFEDEFF2),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF8A929C),
    outlineVariant = Color(0xFFE0E2E6),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDDFE3),
    surfaceContainer = Color(0xFFF3F4F6),
    surfaceContainerHigh = Color(0xFFECEDF0),
    surfaceContainerHighest = Color(0xFFE4E6EA),
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF4F6F8),
    onPrimary = Color(0xFF20242B),
    primaryContainer = Color(0xFF383C46),
    onPrimaryContainer = Color(0xFFEDEFF2),
    inversePrimary = Color(0xFF424A56),
    secondary = Color(0xFFC7CDD6),
    onSecondary = Color(0xFF24272E),
    secondaryContainer = Color(0xFF383C46),
    onSecondaryContainer = Color(0xFFE4E7EC),
    tertiary = Color(0xFFC7CDD6),
    onTertiary = Color(0xFF24272E),
    tertiaryContainer = Color(0xFF383C46),
    onTertiaryContainer = Color(0xFFE4E7EC),
    background = Color(0xFF20242B),
    onBackground = Color(0xFFF4F6F8),
    surface = Color(0xFF2A2E36),
    onSurface = Color(0xFFF4F6F8),
    surfaceVariant = Color(0xFF31343D),
    onSurfaceVariant = Color(0xFFAEB6C2),
    surfaceTint = Color(0xFFF4F6F8),
    inverseSurface = Color(0xFFE4E7EC),
    inverseOnSurface = Color(0xFF20242B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF6F7887),
    outlineVariant = Color(0xFF3B404A),
    scrim = Color.Black,
    surfaceBright = Color(0xFF383C46),
    surfaceDim = Color(0xFF191C21),
    surfaceContainer = Color(0xFF2A2E36),
    surfaceContainerHigh = Color(0xFF31343D),
    surfaceContainerHighest = Color(0xFF383C46),
    surfaceContainerLow = Color(0xFF24272E),
    surfaceContainerLowest = Color(0xFF1A1D22),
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

private fun baseText(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = OpenSans,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum",
)

private val AppTypography = Typography().run {
    copy(
        displayLarge = baseText(52, 54, FontWeight.Bold),
        displayMedium = baseText(40, 44, FontWeight.Bold),
        headlineLarge = baseText(34, 38, FontWeight.SemiBold),
        headlineMedium = baseText(28, 32, FontWeight.SemiBold),
        headlineSmall = baseText(24, 30, FontWeight.SemiBold),
        titleLarge = baseText(22, 28, FontWeight.SemiBold),
        titleMedium = baseText(18, 24, FontWeight.Medium),
        titleSmall = baseText(15, 20, FontWeight.Medium),
        bodyLarge = baseText(16, 24, FontWeight.Normal),
        bodyMedium = baseText(14, 20, FontWeight.Normal),
        bodySmall = baseText(12, 17, FontWeight.Normal),
        labelLarge = baseText(14, 18, FontWeight.Medium),
        labelMedium = baseText(12, 16, FontWeight.Medium),
        labelSmall = baseText(11, 15, FontWeight.Medium),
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
