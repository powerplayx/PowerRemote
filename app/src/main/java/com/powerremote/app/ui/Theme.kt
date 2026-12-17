package com.powerremote.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.data.AppTheme

/**
 * Every colour the UI can use. Two dark palettes share the same token names so
 * any screen adapts automatically when the user switches theme in Settings.
 */
@Immutable
data class PrPalette(
    val ink: Color,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val cyan: Color,
    val cyanDeep: Color,
    val cyanSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val violet: Color,
    val violetSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val red: Color,
    val redSoft: Color,
    val onAccent: Color,
    val scrim: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val padStart: Color,
    val padEnd: Color,
    val dpadStart: Color,
    val dpadEnd: Color,
    val navBar: Color,
    val brandEnd: Color,
)

/** Default: deep navy surfaces with an electric-blue primary accent. */
val BluePrPalette = PrPalette(
    ink = Color(0xFF030A16),
    backgroundTop = Color(0xFF071A36),
    backgroundBottom = Color(0xFF02060E),
    surface = Color(0xFF08172D),
    surfaceAlt = Color(0xFF0D2140),
    surfaceRaised = Color(0xFF14315B),
    border = Color(0xFF1C3A66),
    borderStrong = Color(0xFF2C568F),
    textPrimary = Color(0xFFF2F7FF),
    textSecondary = Color(0xFFA9C0DE),
    textMuted = Color(0xFF6F8BAF),
    cyan = Color(0xFF4E9BFF),
    cyanDeep = Color(0xFF2563EB),
    cyanSoft = Color(0xFF0E2B55),
    amber = Color(0xFFFFB454),
    amberSoft = Color(0xFF382911),
    violet = Color(0xFF9E95FF),
    violetSoft = Color(0xFF1F2047),
    green = Color(0xFF4ADE80),
    greenSoft = Color(0xFF0F2C23),
    red = Color(0xFFFF6B7A),
    redSoft = Color(0xFF37171D),
    onAccent = Color(0xFF03101F),
    scrim = Color(0xE6020710),
    heroStart = Color(0xFF0B2B5C),
    heroMid = Color(0xFF0C1C38),
    heroEnd = Color(0xFF07111F),
    padStart = Color(0xFF10284A),
    padEnd = Color(0xFF071322),
    dpadStart = Color(0xFF17325C),
    dpadEnd = Color(0xFF081426),
    navBar = Color(0xFF061224),
    brandEnd = Color(0xFF5D8BFF),
)

/** Neutral graphite-black surfaces with a cooler blue accent. */
val DarkPrPalette = PrPalette(
    ink = Color(0xFF07090D),
    backgroundTop = Color(0xFF101318),
    backgroundBottom = Color(0xFF040507),
    surface = Color(0xFF0F1218),
    surfaceAlt = Color(0xFF151A22),
    surfaceRaised = Color(0xFF1D2430),
    border = Color(0xFF272E3B),
    borderStrong = Color(0xFF3A4558),
    textPrimary = Color(0xFFF4F6FA),
    textSecondary = Color(0xFFAAB3C3),
    textMuted = Color(0xFF737D90),
    cyan = Color(0xFF6AA9FF),
    cyanDeep = Color(0xFF2F6FEB),
    cyanSoft = Color(0xFF13243F),
    amber = Color(0xFFFFB454),
    amberSoft = Color(0xFF33260F),
    violet = Color(0xFFB0A2FF),
    violetSoft = Color(0xFF211E3A),
    green = Color(0xFF55D98B),
    greenSoft = Color(0xFF102B1F),
    red = Color(0xFFFF6E7C),
    redSoft = Color(0xFF35171C),
    onAccent = Color(0xFF05101C),
    scrim = Color(0xE605070B),
    heroStart = Color(0xFF1A2333),
    heroMid = Color(0xFF131A25),
    heroEnd = Color(0xFF0C1017),
    padStart = Color(0xFF1A2230),
    padEnd = Color(0xFF080B11),
    dpadStart = Color(0xFF242E40),
    dpadEnd = Color(0xFF0B111C),
    navBar = Color(0xFF090C11),
    brandEnd = Color(0xFF6AA9FF),
)

val LocalPrColors = staticCompositionLocalOf { BluePrPalette }

fun paletteFor(theme: AppTheme): PrPalette = when (theme) {
    AppTheme.BLUE -> BluePrPalette
    AppTheme.DARK -> DarkPrPalette
}

/**
 * Palette accessors keep the existing `PrColors.Cyan`-style call sites while
 * resolving to the currently selected [AppTheme].
 */
object PrColors {
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.ink
    val BackgroundTop: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.backgroundTop
    val BackgroundBottom: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.backgroundBottom
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.surface
    val SurfaceAlt: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.surfaceAlt
    val SurfaceRaised: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.surfaceRaised
    val Border: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.border
    val BorderStrong: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.borderStrong
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.textPrimary
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.textSecondary
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.textMuted
    val Cyan: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.cyan
    val CyanDeep: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.cyanDeep
    val CyanSoft: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.cyanSoft
    val Amber: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.amber
    val AmberSoft: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.amberSoft
    val Violet: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.violet
    val VioletSoft: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.violetSoft
    val Green: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.green
    val GreenSoft: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.greenSoft
    val Red: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.red
    val RedSoft: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.redSoft
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.onAccent
    val Scrim: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.scrim
    val HeroStart: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.heroStart
    val HeroMid: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.heroMid
    val HeroEnd: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.heroEnd
    val PadStart: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.padStart
    val PadEnd: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.padEnd
    val DpadStart: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.dpadStart
    val DpadEnd: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.dpadEnd
    val NavBar: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.navBar
    val BrandEnd: Color @Composable @ReadOnlyComposable get() = LocalPrColors.current.brandEnd
}

private fun PrPalette.toColorScheme() = darkColorScheme(
    primary = cyan,
    onPrimary = onAccent,
    primaryContainer = cyanSoft,
    onPrimaryContainer = textPrimary,
    secondary = amber,
    onSecondary = Color(0xFF2A1800),
    secondaryContainer = amberSoft,
    onSecondaryContainer = textPrimary,
    tertiary = violet,
    onTertiary = Color(0xFF170E36),
    tertiaryContainer = violetSoft,
    onTertiaryContainer = textPrimary,
    background = ink,
    onBackground = textPrimary,
    surface = surface,
    onSurface = textPrimary,
    surfaceVariant = surfaceAlt,
    onSurfaceVariant = textSecondary,
    outline = borderStrong,
    outlineVariant = border,
    error = red,
    onError = Color(0xFF2B060A),
    errorContainer = redSoft,
    onErrorContainer = textPrimary,
    scrim = scrim,
    surfaceContainer = surface,
    surfaceContainerLow = surface,
    surfaceContainerHigh = surfaceAlt,
    surfaceContainerHighest = surfaceRaised,
    surfaceContainerLowest = ink,
    inverseSurface = textPrimary,
    inverseOnSurface = ink,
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
fun PowerRemoteTheme(
    theme: AppTheme,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(theme)
    CompositionLocalProvider(LocalPrColors provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = PrTypography,
            shapes = PrShapes,
            content = content,
        )
    }
}
