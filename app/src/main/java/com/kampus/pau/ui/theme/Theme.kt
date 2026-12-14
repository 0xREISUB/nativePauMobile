package com.kampus.pau.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val Brand = Color(0xFF1A5075)
val BrandLight = Color(0xFF2FA9F0)
val Success = Color(0xFF1E9E5A)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E6F7),
    onPrimaryContainer = Color(0xFF07263B),
    secondary = BrandLight,
    secondaryContainer = Color(0xFFDDF0FD),
    onSecondaryContainer = Color(0xFF00344F),
    tertiary = Color(0xFFE07A1F),
    tertiaryContainer = Color(0xFFFFE3CC),
    onTertiaryContainer = Color(0xFF4A2300),
    background = Color(0xFFF6F8FC),
    surface = Color(0xFFF6F8FC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F3F8),
    surfaceContainer = Color(0xFFEAEFF5),
    surfaceContainerHigh = Color(0xFFE4EAF1),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FC8F2),
    onPrimary = Color(0xFF00324F),
    primaryContainer = Color(0xFF15476A),
    onPrimaryContainer = Color(0xFFD2E6F7),
    secondary = BrandLight,
    secondaryContainer = Color(0xFF0E3B57),
    onSecondaryContainer = Color(0xFFDDF0FD),
    tertiary = Color(0xFFFFB77A),
    tertiaryContainer = Color(0xFF6A3800),
    onTertiaryContainer = Color(0xFFFFE3CC),
    background = Color(0xFF0E141B),
    surface = Color(0xFF0E141B),
    surfaceContainerLowest = Color(0xFF0A0F14),
    surfaceContainerLow = Color(0xFF151C24),
    surfaceContainer = Color(0xFF19212A),
    surfaceContainerHigh = Color(0xFF212A34),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun KampusTheme(dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = AppShapes, content = content)
}
