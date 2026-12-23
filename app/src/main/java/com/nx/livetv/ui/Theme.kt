package com.nx.livetv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandRed = Color(0xFFE50914)

private val Colors = darkColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    secondary = Color(0xFFFF5A5F),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF18181B),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF26262B),
    onSurfaceVariant = Color(0xFFB4B4BC),
)

@Composable
fun LiveTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
