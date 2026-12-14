package app.dapter.finance.presentation.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.dapter.finance.ui.theme.FrostBg
import app.dapter.finance.ui.theme.ObsidianBg

/**
 * High-performance atmospheric background glow mesh for Dapter.
 * 
 * Uses Skia hardware-accelerated radial gradients cached by viewport size
 * to eliminate per-frame allocations during 120 FPS list scrolling.
 */
fun Modifier.atmosphericBackgroundGlow(isDark: Boolean): Modifier = this.drawWithCache {
    val width = size.width
    val height = size.height

    val baseBgColor = if (isDark) ObsidianBg else FrostBg

    // Orb 1: Top-Right Brand Glow (Header & Balance Hero illumination)
    val orb1Brush = if (isDark) {
        Brush.radialGradient(
            colors = listOf(
                Color(0x2E3B76EF), // 18% Electric Azure Blue
                Color(0x1038BDF8), // 6% Neon Cyan
                Color.Transparent
            ),
            center = Offset(width * 0.85f, height * 0.12f),
            radius = width * 0.85f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                Color(0x28C4E4FC), // 16% Frosted Ice Blue
                Color(0x10DEE9FD), // 6% Soft Lavender Blue
                Color.Transparent
            ),
            center = Offset(width * 0.85f, height * 0.12f),
            radius = width * 0.85f
        )
    }

    // Orb 2: Mid-Left Iris Refraction (Bento Cards & Charts)
    val orb2Brush = if (isDark) {
        Brush.radialGradient(
            colors = listOf(
                Color(0x267C8CF8), // 15% Luminous Blue-Violet
                Color(0x0DC084FC), // 5% Soft Purple Violet
                Color.Transparent
            ),
            center = Offset(width * 0.10f, height * 0.52f),
            radius = width * 0.80f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                Color(0x1EE0E7FF), // 12% Periwinkle Tint
                Color.Transparent
            ),
            center = Offset(width * 0.10f, height * 0.52f),
            radius = width * 0.80f
        )
    }

    // Orb 3: Bottom-Center Navigation Halo (Backing for ExpressiveBottomNav)
    val orb3Brush = if (isDark) {
        Brush.radialGradient(
            colors = listOf(
                Color(0x333B76EF), // 20% Cobalt Electric Blue
                Color(0x148FA3F9), // 8% Iris Glow
                Color.Transparent
            ),
            center = Offset(width * 0.50f, height * 0.94f),
            radius = width * 0.70f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                Color(0x2BC4E4FC), // 17% Crisp Ice Blue
                Color.Transparent
            ),
            center = Offset(width * 0.50f, height * 0.94f),
            radius = width * 0.70f
        )
    }

    onDrawBehind {
        // Base canvas color
        drawRect(color = baseBgColor)
        // Atmospheric gradient orbs
        drawRect(brush = orb1Brush)
        drawRect(brush = orb2Brush)
        drawRect(brush = orb3Brush)
    }
}
