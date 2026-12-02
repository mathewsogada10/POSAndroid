package com.mogada.pos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF147D64),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE1F2E9),
        onPrimaryContainer = Color(0xFF175A47),
        secondary = Color(0xFF536B68),
        background = Color(0xFFF5F7F8),
        surface = Color.White,
        surfaceContainer = Color(0xFFEEF3F1),
        onBackground = Color(0xFF203238),
        onSurface = Color(0xFF203238),
        outline = Color(0xFFB4C4BE),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF72DCB9),
        onPrimary = Color(0xFF00382A),
        primaryContainer = Color(0xFF0D513F),
        onPrimaryContainer = Color(0xFFB4F4DA),
        secondary = Color(0xFFB0CCC4),
        onSecondary = Color(0xFF20352F),
        background = Color(0xFF0E191D),
        onBackground = Color(0xFFE0ECE8),
        surface = Color(0xFF15252A),
        onSurface = Color(0xFFE0ECE8),
        surfaceVariant = Color(0xFF263B3D),
        onSurfaceVariant = Color(0xFFB7CCC6),
        surfaceContainerLowest = Color(0xFF0A1417),
        surfaceContainerLow = Color(0xFF112024),
        surfaceContainer = Color(0xFF1A2D31),
        surfaceContainerHigh = Color(0xFF20363A),
        surfaceContainerHighest = Color(0xFF294044),
        outline = Color(0xFF839C94),
        outlineVariant = Color(0xFF3B5550),
    )

internal fun posColorScheme(darkTheme: Boolean) = if (darkTheme) DarkColors else LightColors

@Composable
fun PosTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = posColorScheme(darkTheme), content = content)
}
