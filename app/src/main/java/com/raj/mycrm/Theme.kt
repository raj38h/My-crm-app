package com.raj.mycrm

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Colours and type from the Susegify PMS design tokens (globals.css), so both apps feel like one family.

val Jakarta = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
    Font(R.font.jakarta_800, FontWeight.ExtraBold),
)

@Immutable
data class ExtraColors(
    val primarySoft: Color,
    val navy: Color,
    val sand: Color,
    val border: Color,
    val muted: Color,
    val sunset: Color,
    val sun: Color,
    val success: Color,
    val successSoft: Color,
    val heroStart: Color,
    val heroEnd: Color,
)

private val LightExtra = ExtraColors(
    primarySoft = Color(0xFFE4F1F0),
    navy = Color(0xFF0F1E3D),
    sand = Color(0xFFEFE6D6),
    border = Color(0xFFE7E1D6),
    muted = Color(0xFF5B6478),
    sunset = Color(0xFFF28C28),
    sun = Color(0xFFFFC23D),
    success = Color(0xFF2F7D4F),
    successSoft = Color(0xFFE6F2EA),
    heroStart = Color(0xFF0B7A7C),
    heroEnd = Color(0xFF0F1E3D),
)

private val DarkExtra = ExtraColors(
    primarySoft = Color(0xFF113A3C),
    navy = Color(0xFFDFE6F3),
    sand = Color(0xFF2B2A26),
    border = Color(0xFF27324A),
    muted = Color(0xFFA4AEC2),
    sunset = Color(0xFFF28C28),
    sun = Color(0xFFFFC23D),
    success = Color(0xFF5CC58A),
    successSoft = Color(0xFF12301F),
    heroStart = Color(0xFF0F9496),
    heroEnd = Color(0xFF141D2F),
)

val LocalExtra = staticCompositionLocalOf { LightExtra }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A7C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4F1F0),
    onPrimaryContainer = Color(0xFF08686A),
    secondary = Color(0xFF0F1E3D),
    onSecondary = Color.White,
    tertiary = Color(0xFFF28C28),
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF0F1E3D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1E3D),
    surfaceVariant = Color(0xFFF4EFE7),
    onSurfaceVariant = Color(0xFF5B6478),
    surfaceContainer = Color(0xFFF4EFE7),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFF4EFE7),
    surfaceContainerLow = Color(0xFFFFFFFF),
    outline = Color(0xFFD8CFBF),
    outlineVariant = Color(0xFFE7E1D6),
    error = Color(0xFFB42318),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0F9496),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF113A3C),
    onPrimaryContainer = Color(0xFFBFE6E5),
    secondary = Color(0xFFDFE6F3),
    tertiary = Color(0xFFF28C28),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE7ECF5),
    surface = Color(0xFF141D2F),
    onSurface = Color(0xFFE7ECF5),
    surfaceVariant = Color(0xFF1B2539),
    onSurfaceVariant = Color(0xFFA4AEC2),
    surfaceContainer = Color(0xFF1B2539),
    surfaceContainerHigh = Color(0xFF141D2F),
    surfaceContainerHighest = Color(0xFF1B2539),
    surfaceContainerLow = Color(0xFF141D2F),
    outline = Color(0xFF36425D),
    outlineVariant = Color(0xFF27324A),
    error = Color(0xFFF17A6A),
)

private fun t(size: Int, weight: FontWeight, line: Int = size + 6, spacing: Double = 0.0) =
    TextStyle(fontFamily = Jakarta, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

private val AppTypography = Typography(
    displaySmall = t(32, FontWeight.ExtraBold, 38, -0.5),
    headlineMedium = t(26, FontWeight.ExtraBold, 32, -0.4),
    headlineSmall = t(22, FontWeight.Bold, 28, -0.2),
    titleLarge = t(20, FontWeight.Bold, 26),
    titleMedium = t(16, FontWeight.SemiBold, 22),
    titleSmall = t(14, FontWeight.SemiBold, 20),
    bodyLarge = t(16, FontWeight.Normal, 24),
    bodyMedium = t(14, FontWeight.Normal, 20),
    bodySmall = t(12, FontWeight.Medium, 16),
    labelLarge = t(14, FontWeight.SemiBold, 20),
    labelMedium = t(12, FontWeight.SemiBold, 16),
    labelSmall = t(11, FontWeight.SemiBold, 16, 0.4),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VisitPlanTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
