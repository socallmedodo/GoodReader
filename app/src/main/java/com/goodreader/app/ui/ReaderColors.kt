package com.goodreader.app.ui

import androidx.compose.ui.graphics.Color
import com.goodreader.app.model.ReaderPalette
import com.goodreader.app.model.ReaderSettings

 data class ReaderColors(
    val background: Color,
    val foreground: Color,
    val secondary: Color,
    val divider: Color,
)

fun readerColors(settings: ReaderSettings): ReaderColors {
    if (settings.palette == ReaderPalette.NIGHT) {
        return ReaderColors(
            background = Color(0xFF08090B),
            foreground = Color(0xFFF1F1F1),
            secondary = Color(0xFFAAAEB6),
            divider = Color(0xFF303238),
        )
    }
    val base = when (settings.palette) {
        ReaderPalette.WHITE -> Color(0xFFFFFFFF)
        ReaderPalette.SEPIA -> Color(0xFFF1E3C9)
        ReaderPalette.PAPER -> Color(0xFFF7F5F0)
        ReaderPalette.NIGHT -> Color(0xFF08090B)
    }
    val warm = Color(0xFFFFE7BB)
    val amount = when (settings.palette) {
        ReaderPalette.WHITE -> settings.warmth * 0.35f
        ReaderPalette.SEPIA -> 0.45f + settings.warmth * 0.4f
        ReaderPalette.PAPER -> settings.warmth * 0.7f
        ReaderPalette.NIGHT -> 0f
    }.coerceIn(0f, 0.9f)
    val background = lerpColor(base, warm, amount)
    val foreground = Color(0xFF27231E)
    return ReaderColors(background, foreground, Color(0xFF766F64), Color(0xFFE1DCD2))
}

private fun lerpColor(a: Color, b: Color, fraction: Float): Color = Color(
    red = a.red + (b.red - a.red) * fraction,
    green = a.green + (b.green - a.green) * fraction,
    blue = a.blue + (b.blue - a.blue) * fraction,
    alpha = 1f,
)
