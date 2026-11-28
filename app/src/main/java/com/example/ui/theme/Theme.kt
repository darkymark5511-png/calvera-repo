package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CalveraColorScheme = darkColorScheme(
    primary = AmberAccent,
    onPrimary = BgDark,
    secondary = BorderSlate,
    onSecondary = TextPrimary,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSlate,
    error = StatusRed,
    onError = TextPrimary
)

private val CalveraShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp)
)

@Composable
fun CalveraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CalveraColorScheme,
        typography = CalveraTypography,
        shapes = CalveraShapes,
        content = content
    )
}
