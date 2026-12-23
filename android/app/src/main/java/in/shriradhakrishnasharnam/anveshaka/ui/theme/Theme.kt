/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import `in`.shriradhakrishnasharnam.anveshaka.model.ThemeMode

val ShriSaffron = Color(0xFFFF8F00)
val ShriVermilion = Color(0xFFD84315)
val ShriMaroon = Color(0xFF880E4F)
val ShriGold = Color(0xFFFFD54F)
val ShriIndigo = Color(0xFF1E1B4B)

private val LightPalette = lightColorScheme(
    primary = ShriVermilion,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF3E1200),
    secondary = ShriMaroon,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE4EC),
    onSecondaryContainer = Color(0xFF4A0028),
    tertiary = ShriIndigo,
    background = Color(0xFFFAF9F7),
    onBackground = Color(0xFF141218),
    surface = Color.White,
    onSurface = Color(0xFF141218),
    surfaceVariant = Color(0xFFF0EDE8),
    onSurfaceVariant = Color(0xFF3F3A36),
    outline = Color(0xFF8E857D)
)

private val DarkPalette = darkColorScheme(
    primary = Color(0xFFFFAB40),
    onPrimary = Color(0xFF2B0E00),
    primaryContainer = Color(0xFF6B1F06),
    onPrimaryContainer = Color(0xFFFFE0B2),
    secondary = Color(0xFFF48FB1),
    onSecondary = Color(0xFF3B001D),
    background = Color(0xFF0F0E13),
    onBackground = Color(0xFFF4F1EC),
    surface = Color(0xFF18161E),
    onSurface = Color(0xFFF4F1EC),
    surfaceVariant = Color(0xFF25222D),
    onSurfaceVariant = Color(0xFFD0C9C0),
    outline = Color(0xFF6E6760)
)

private val GrayscaleLightPalette = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E0E0),
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFF333333),
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color(0xFFF7F7F7),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE6E6E6),
    onSurfaceVariant = Color(0xFF222222),
    outline = Color(0xFF555555)
)

private val GrayscaleDarkPalette = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF333333),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFD0D0D0),
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFE0E0E0),
    outline = Color(0xFF9E9E9E)
)

@Composable
fun ShriAnveshakaTheme(
    themeMode: ThemeMode,
    grayscale: Boolean,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = when {
        grayscale && isDark -> GrayscaleDarkPalette
        grayscale -> GrayscaleLightPalette
        isDark -> DarkPalette
        else -> LightPalette
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
