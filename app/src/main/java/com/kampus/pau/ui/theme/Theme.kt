package com.kampus.pau.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kampus.pau.R

/*
 * Kimlik: Pamukkale travertenleri.
 * Traverten beyazı zemin, havuz turkuazı vurgu, petrol mavisi metin;
 * mineral okra yalnızca dikkat gerektiren yerlerde (azalan süre, düşük not).
 */
object Pal {
    val Travertine = Color(0xFFF2F5F5)
    val Chalk = Color(0xFFFFFFFF)
    val DeepPool = Color(0xFF0B6E78)
    val Pool = Color(0xFF27A9B5)
    val PoolLight = Color(0xFF8FDDE3)
    val Ink = Color(0xFF12262C)
    val Ochre = Color(0xFFB7792C)
    val Rust = Color(0xFFC2473B)
    val Night = Color(0xFF0A171B)
    val NightPool = Color(0xFF0C3F46)
}

private val Light = lightColorScheme(
    primary = Pal.DeepPool,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFF1),
    onPrimaryContainer = Color(0xFF04353A),
    secondary = Pal.Pool,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3F4),
    onSecondaryContainer = Color(0xFF07393E),
    tertiary = Pal.Ochre,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7E6CC),
    onTertiaryContainer = Color(0xFF4A2E08),
    error = Pal.Rust,
    background = Pal.Travertine,
    onBackground = Pal.Ink,
    surface = Pal.Travertine,
    onSurface = Pal.Ink,
    onSurfaceVariant = Color(0xFF5A6E73),
    surfaceContainerLowest = Pal.Chalk,
    surfaceContainerLow = Color(0xFFEBF0F0),
    surfaceContainer = Color(0xFFE4EBEC),
    surfaceContainerHigh = Color(0xFFDCE5E6),
    outline = Color(0xFF9AACB0),
    outlineVariant = Color(0xFFDCE4E5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF6FD3DC),
    onPrimary = Color(0xFF003A40),
    primaryContainer = Color(0xFF0B4E56),
    onPrimaryContainer = Color(0xFFCDEFF1),
    secondary = Pal.Pool,
    onSecondary = Color(0xFF00363B),
    secondaryContainer = Color(0xFF113D44),
    onSecondaryContainer = Color(0xFFCDEFF1),
    tertiary = Color(0xFFE0A85E),
    onTertiary = Color(0xFF3F2500),
    tertiaryContainer = Color(0xFF4E3313),
    onTertiaryContainer = Color(0xFFF7E6CC),
    error = Color(0xFFF08A7E),
    background = Pal.Night,
    onBackground = Color(0xFFE3EEEF),
    surface = Pal.Night,
    onSurface = Color(0xFFE3EEEF),
    onSurfaceVariant = Color(0xFF94AAAF),
    surfaceContainerLowest = Color(0xFF102126),
    surfaceContainerLow = Color(0xFF132830),
    surfaceContainer = Color(0xFF17303A),
    surfaceContainerHigh = Color(0xFF1D3943),
    outline = Color(0xFF4F666C),
    outlineVariant = Color(0xFF22383F),
)

private fun f(weight: Int, width: Float = 100f) = Font(
    R.font.instrument_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

/** Gövde ve başlıklar */
val Instrument = FontFamily(f(400), f(500), f(600), f(700))

/** Saatler, notlar, ortalamalar: dar kesim + tablo rakamları, tabela gibi okunur. */
val InstrumentCondensed = FontFamily(f(500, 75f), f(600, 75f), f(700, 75f))

fun numeral(size: Int, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
    fontFamily = InstrumentCondensed,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.05f).sp,
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.01).em,
)

private val Base = Typography()
private fun TextStyle.ins() = copy(fontFamily = Instrument)

private val AppType = Typography(
    displayLarge = Base.displayLarge.ins(),
    displayMedium = Base.displayMedium.ins(),
    displaySmall = Base.displaySmall.ins(),
    headlineLarge = Base.headlineLarge.ins().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em),
    headlineMedium = Base.headlineMedium.ins().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em),
    headlineSmall = Base.headlineSmall.ins().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.015).em),
    titleLarge = Base.titleLarge.ins().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.ins().copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleSmall = Base.titleSmall.ins().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.ins().copy(lineHeight = 23.sp),
    bodyMedium = Base.bodyMedium.ins().copy(lineHeight = 20.sp),
    bodySmall = Base.bodySmall.ins(),
    labelLarge = Base.labelLarge.ins().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.ins(),
    labelSmall = Base.labelSmall.ins(),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

/** Su (ilerleme) rengi ve kenarı: temaya göre */
val ColorScheme.water: Color get() = secondary
val ColorScheme.hairline: Color get() = outlineVariant

@Composable
fun KampusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppType,
        shapes = AppShapes,
        content = content,
    )
}
