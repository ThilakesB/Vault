package com.example.vault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = StitchVermilion,
    onPrimary = StitchInk,
    secondary = StitchDarkMist,
    onSecondary = StitchDarkOnSurface,
    background = StitchDarkPaper,
    onBackground = StitchDarkOnSurface,
    surface = StitchDarkSurface,
    onSurface = StitchDarkOnSurface,
    surfaceVariant = StitchDarkMist,
    onSurfaceVariant = StitchDarkSlate,
    outline = StitchDarkHairline
)

private val LightColorScheme = lightColorScheme(
    primary = StitchInk,
    onPrimary = Color.White,
    secondary = StitchVermilion,
    onSecondary = StitchInk,
    background = StitchPaper,
    onBackground = StitchInk,
    surface = StitchSurface,
    onSurface = StitchInk,
    surfaceVariant = StitchMist,
    onSurfaceVariant = StitchSlate,
    outline = StitchHairline
)

// Sharp 0.dp corners matching Stitch borderRadius: '0px'
private val StitchShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun VaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = StitchShapes,
        typography = Typography,
        content = content
    )
}
