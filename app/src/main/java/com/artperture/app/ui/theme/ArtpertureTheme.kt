package com.artperture.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ArtpertureColors {
    val CanvasBackground = Color(0xFF0E0E10)
    val SurfaceDark = Color(0xFF17171B)
    val SurfaceElevated = Color(0xFF222228)
    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFFA0A3AD)
    val AccentAmber = Color(0xFFE5A93C)
    val AccentCrimson = Color(0xFFD9483B)
    val BorderSubtle = Color(0xFF2E2F37)
}

private val DarkColorScheme = darkColorScheme(
    primary = ArtpertureColors.AccentAmber,
    onPrimary = Color(0xFF1A1407),
    secondary = ArtpertureColors.AccentCrimson,
    onSecondary = Color(0xFFFFFFFF),
    background = ArtpertureColors.CanvasBackground,
    onBackground = ArtpertureColors.TextPrimary,
    surface = ArtpertureColors.SurfaceDark,
    onSurface = ArtpertureColors.TextPrimary,
    surfaceVariant = ArtpertureColors.SurfaceElevated,
    onSurfaceVariant = ArtpertureColors.TextSecondary,
    outline = ArtpertureColors.BorderSubtle,
)

@Composable
fun ArtpertureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content,
    )
}
