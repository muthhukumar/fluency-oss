package com.muthukumar.fluency.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muthukumar.fluency.R

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_regular, FontWeight.Medium),
    Font(R.font.inter_bold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_bold, FontWeight.ExtraBold),
    Font(R.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.inter_bold_italic, FontWeight.Bold, FontStyle.Italic),
)

private fun TextStyle.inter(weight: FontWeight? = null) =
    copy(fontFamily = Inter, fontWeight = weight ?: fontWeight)

private val base = Typography()

val SefiraTypography = Typography(
    displayLarge = base.displayLarge.inter(FontWeight.Light),
    displayMedium = base.displayMedium.inter(FontWeight.Bold),
    displaySmall = base.displaySmall.inter(FontWeight.Bold),
    headlineLarge = base.headlineLarge.inter(FontWeight.Bold),
    headlineMedium = base.headlineMedium.inter(FontWeight.Bold),
    headlineSmall = base.headlineSmall.inter(FontWeight.SemiBold),
    titleLarge = base.titleLarge.inter(FontWeight.SemiBold),
    titleMedium = base.titleMedium.inter(FontWeight.SemiBold),
    titleSmall = base.titleSmall.inter(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.inter(),
    bodyMedium = base.bodyMedium.inter(),
    bodySmall = base.bodySmall.inter(),
    labelLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    labelMedium = base.labelMedium.inter(FontWeight.Medium),
    labelSmall = base.labelSmall.inter(FontWeight.Medium),
)

val SefiraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Dark ink or white, whichever reads better on [c]. */
fun readableOn(c: Color): Color = if (c.luminance() > 0.4f) Color(0xFF111218) else Color.White

/** The Sefira colour scheme, optionally tinted with a module's accent as primary. */
fun sefiraColorScheme(primary: Color = Sefira.Primary): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = readableOn(primary),
    primaryContainer = primary.copy(alpha = 0.22f).compositeOn(Sefira.Surface),
    onPrimaryContainer = Sefira.Text,
    secondary = Sefira.Teal,
    onSecondary = Color(0xFF062520),
    secondaryContainer = Sefira.SurfaceHighest,
    onSecondaryContainer = Sefira.Text,
    tertiary = Sefira.Amber,
    onTertiary = Color(0xFF2B1A00),
    tertiaryContainer = Sefira.Amber.copy(alpha = 0.2f).compositeOn(Sefira.Surface),
    onTertiaryContainer = Sefira.Text,
    background = Sefira.Bg,
    onBackground = Sefira.Text,
    surface = Sefira.Bg,
    onSurface = Sefira.Text,
    surfaceVariant = Sefira.SurfaceHigh,
    onSurfaceVariant = Sefira.TextDim,
    surfaceTint = primary,
    surfaceBright = Sefira.SurfaceHighest,
    surfaceDim = Sefira.Bg,
    surfaceContainerLowest = Sefira.Bg,
    surfaceContainerLow = Sefira.Surface,
    surfaceContainer = Sefira.Surface,
    surfaceContainerHigh = Sefira.SurfaceHigh,
    surfaceContainerHighest = Sefira.SurfaceHighest,
    inverseSurface = Sefira.Text,
    inverseOnSurface = Sefira.Bg,
    inversePrimary = primary,
    outline = Sefira.OutlineStrong,
    outlineVariant = Sefira.Outline,
    error = Sefira.Danger,
    onError = Color.White,
    errorContainer = Sefira.Danger.copy(alpha = 0.2f).compositeOn(Sefira.Surface),
    onErrorContainer = Sefira.Text,
    scrim = Color.Black,
)

private fun Color.compositeOn(bg: Color): Color {
    val a = alpha
    return Color(
        red = red * a + bg.red * (1 - a),
        green = green * a + bg.green * (1 - a),
        blue = blue * a + bg.blue * (1 - a),
        alpha = 1f,
    )
}

/**
 * The single app theme. Modules pass their [accent] so primary actions pick up the
 * module colour while every surface, text style and shape stays the same.
 */
@Composable
fun SefiraTheme(accent: Color = Sefira.Primary, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = sefiraColorScheme(accent),
        typography = SefiraTypography,
        shapes = SefiraShapes,
        content = content,
    )
}
