package com.powerremote.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The entire app uses one deliberate, inky dark palette. */
object PrColors {
    val Ink = Color(0xFF05080E)
    val BackgroundTop = Color(0xFF071424)
    val BackgroundBottom = Color(0xFF04070D)
    val Surface = Color(0xFF0D1522)
    val SurfaceAlt = Color(0xFF111C2C)
    val SurfaceRaised = Color(0xFF172437)
    val Border = Color(0xFF1F2E42)
    val BorderStrong = Color(0xFF2D425E)
    val TextPrimary = Color(0xFFF2F7FF)
    val TextSecondary = Color(0xFF9BAEC5)
    val TextMuted = Color(0xFF677B93)
    val Cyan = Color(0xFF3DE1FF)
    val CyanDeep = Color(0xFF0B86A3)
    val CyanSoft = Color(0xFF0B2E3B)
    val Amber = Color(0xFFFFB454)
    val AmberSoft = Color(0xFF3A2A14)
    val Violet = Color(0xFFB39DFF)
    val VioletSoft = Color(0xFF251F42)
    val Green = Color(0xFF4ADE80)
    val GreenSoft = Color(0xFF102E22)
    val Red = Color(0xFFFF6B7A)
    val RedSoft = Color(0xFF37171D)
    val OnAccent = Color(0xFF03161E)
    val Scrim = Color(0xE6050A12)
}

private val PrDarkScheme = darkColorScheme(
    primary = PrColors.Cyan,
    onPrimary = PrColors.OnAccent,
    primaryContainer = PrColors.CyanSoft,
    onPrimaryContainer = Color(0xFFB8F1FF),
    secondary = PrColors.Amber,
    onSecondary = Color(0xFF2A1800),
    secondaryContainer = PrColors.AmberSoft,
    onSecondaryContainer = Color(0xFFFFDDB0),
    tertiary = PrColors.Violet,
    onTertiary = Color(0xFF170E36),
    tertiaryContainer = PrColors.VioletSoft,
    onTertiaryContainer = Color(0xFFE4DBFF),
    background = PrColors.Ink,
    onBackground = PrColors.TextPrimary,
    surface = PrColors.Surface,
    onSurface = PrColors.TextPrimary,
    surfaceVariant = PrColors.SurfaceAlt,
    onSurfaceVariant = PrColors.TextSecondary,
    outline = PrColors.BorderStrong,
    outlineVariant = PrColors.Border,
    error = PrColors.Red,
    onError = Color(0xFF2B060A),
    errorContainer = PrColors.RedSoft,
    onErrorContainer = Color(0xFFFFD9DD),
    scrim = PrColors.Scrim,
    surfaceContainer = PrColors.Surface,
    surfaceContainerLow = PrColors.Surface,
    surfaceContainerHigh = PrColors.SurfaceAlt,
    surfaceContainerHighest = PrColors.SurfaceRaised,
    surfaceContainerLowest = PrColors.Ink,
    inverseSurface = PrColors.TextPrimary,
    inverseOnSurface = PrColors.Ink,
)

private val PrTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.0).sp),
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
)

private val PrShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun PowerRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrDarkScheme,
        typography = PrTypography,
        shapes = PrShapes,
        content = content,
    )
}
