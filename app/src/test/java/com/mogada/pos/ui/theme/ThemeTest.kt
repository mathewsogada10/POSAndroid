package com.mogada.pos.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun lightAndDarkSchemesKeepTextReadableOnTheirSurfaces() {
        for (dark in listOf(false, true)) {
            val colors = posColorScheme(dark)
            for ((foreground, background) in
                listOf(
                    colors.onBackground to colors.background,
                    colors.onSurface to colors.surface,
                    colors.onSurface to colors.surfaceContainer,
                    colors.onSurfaceVariant to colors.surfaceVariant,
                    colors.onPrimary to colors.primary,
                    colors.onPrimaryContainer to colors.primaryContainer,
                    colors.onErrorContainer to colors.errorContainer,
                    colors.secondary to colors.surface,
                )) {
                assertTrue(
                    "Unreadable ${if (dark) "dark" else "light"} theme color pair",
                    contrast(foreground, background) >= 4.5f,
                )
            }
        }
    }

    private fun contrast(first: Color, second: Color): Float {
        val firstLuminance = first.luminance()
        val secondLuminance = second.luminance()
        return (maxOf(firstLuminance, secondLuminance) + 0.05f) /
            (minOf(firstLuminance, secondLuminance) + 0.05f)
    }
}
