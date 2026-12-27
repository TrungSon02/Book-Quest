package com.example.bookquest.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.bookquest.R

fun skinArtwork(image: String): Int = when (image) {
    "skin_forest" -> R.drawable.skin_forest
    "skin_vintage" -> R.drawable.skin_vintage
    "skin_sakura" -> R.drawable.skin_sakura
    "skin_galaxy" -> R.drawable.skin_galaxy
    else -> R.drawable.skin_default
}

private fun palette(
    primary: Color, paper: Color, tint: Color, ink: Color, muted: Color,
    card: Color, edge: Color, dark: Boolean = false
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val onAccent = if (dark) Color(0xFF282041) else Color.White
    return base.copy(
        primary = primary, onPrimary = onAccent,
        secondary = primary, onSecondary = onAccent,
        tertiary = primary, onTertiary = onAccent,
        primaryContainer = tint, onPrimaryContainer = ink,
        secondaryContainer = lerp(tint, primary, .18f), onSecondaryContainer = ink,
        tertiaryContainer = tint, onTertiaryContainer = ink,
        surface = paper, onSurface = ink, surfaceTint = primary,
        background = paper, onBackground = ink,
        surfaceVariant = tint, onSurfaceVariant = muted,
        surfaceContainerLowest = card, surfaceContainerLow = card,
        surfaceContainer = lerp(paper, tint, .58f),
        surfaceContainerHigh = lerp(paper, tint, .8f), surfaceContainerHighest = tint,
        surfaceBright = if (dark) tint else card, surfaceDim = if (dark) paper else tint,
        outline = muted, outlineVariant = edge,
        inverseSurface = ink, inverseOnSurface = paper, inversePrimary = tint
    )
}

private val skins = mapOf(
    "skin_forest" to palette(Color(0xFF21664B), Color(0xFFF4F8EF), Color(0xFFDFEDE1),
        Color(0xFF142F25), Color(0xFF4C6256), Color.White, Color(0xFFC3D7C5)),
    "skin_vintage" to palette(Color(0xFF854727), Color(0xFFFFF6E4), Color(0xFFF6E4C9),
        Color(0xFF3A251B), Color(0xFF73553B), Color(0xFFFFFDF5), Color(0xFFDDC8A7)),
    "skin_sakura" to palette(Color(0xFF993C61), Color(0xFFFFF6F8), Color(0xFFF9DFE8),
        Color(0xFF3C1C2B), Color(0xFF785163), Color(0xFFFFFCFC), Color(0xFFE9C6D3)),
    "skin_galaxy" to palette(Color(0xFFCEBCFF), Color(0xFF171631), Color(0xFF343055),
        Color(0xFFF5F0FF), Color(0xFFCCC4E5), Color(0xFF242241), Color(0xFF544E78), dark = true)
)

internal fun skinScheme(image: String?): ColorScheme? = skins[image]
