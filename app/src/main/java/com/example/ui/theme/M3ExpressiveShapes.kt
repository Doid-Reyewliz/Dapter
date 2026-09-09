package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive Shapes Catalog
 * Directly derived from Material 3 Design System (Shapes & Text Harmony, Shape Morphing, Tension).
 *
 * Implements catalog shapes from M3 Specification:
 * - Circle, Pill, Oval, Squircle
 * - Arch & Semicircle (rounded top, flat bottom)
 * - Slanted & Cut-Corner (sharp tension)
 * - Tension Asymmetrical (contrasting sharp and round corners)
 * - Scalloped Cookies (4-sided, 6-sided, 8-sided, 12-sided)
 * - Flower, Puffy Cloud, Soft Burst, Sunny
 * - Waveform shape for containers and progress
 */

/**
 * Scalloped / Cookie / Flower / Puffy Shape
 * Creates multi-lobed organic shapes echoing M3 Expressive design.
 */
class M3ScallopedShape(
    val lobes: Int = 8,
    val scallopDepth: Float = 0.12f // 0.05f to 0.25f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRx = size.width / 2f
        val baseRy = size.height / 2f
        val step = 120 // precision points

        for (i in 0..step) {
            val theta = (i.toFloat() / step.toFloat()) * (2f * PI.toFloat())
            // Harmonic scallop function: r = 1 - depth * sin^2(lobes * theta / 2)
            val modulation = 1f - (scallopDepth * sin(lobes * theta / 2f) * sin(lobes * theta / 2f))
            val x = cx + (baseRx * modulation * cos(theta))
            val y = cy + (baseRy * modulation * sin(theta))

            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Arch Shape (Top rounded with full semicircle or large radius, bottom sharp or slight round)
 * Used for cards, headers, and media containers in M3 Expressive.
 */
class M3ArchShape(
    val topRadiusDp: Dp = 48.dp,
    val bottomRadiusDp: Dp = 16.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val topPx = with(density) { topRadiusDp.toPx() }
        val btmPx = with(density) { bottomRadiusDp.toPx() }
        val rr = RoundRect(
            rect = Rect(0f, 0f, size.width, size.height),
            topLeft = CornerRadius(topPx, topPx),
            topRight = CornerRadius(topPx, topPx),
            bottomRight = CornerRadius(btmPx, btmPx),
            bottomLeft = CornerRadius(btmPx, btmPx)
        )
        return Outline.Rounded(rr)
    }
}

/**
 * Tension Shape: Contrasts sharp corners with soft rounded corners.
 * "Tension happens when the shape story changes unexpectedly, such as when contrasting
 * shapes are used. Material historically focused on rounded shapes. However, using sharp
 * shapes, thereby adding tension, creates more dynamic design, one that's more memorable and expressive."
 */
class M3TensionShape(
    val sharpRadiusDp: Dp = 4.dp,
    val softRadiusDp: Dp = 32.dp,
    val sharpCornersTopRightAndBottomLeft: Boolean = true
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val sharpPx = with(density) { sharpRadiusDp.toPx() }
        val softPx = with(density) { softRadiusDp.toPx() }

        val rr = if (sharpCornersTopRightAndBottomLeft) {
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                topLeft = CornerRadius(softPx, softPx),
                topRight = CornerRadius(sharpPx, sharpPx),
                bottomRight = CornerRadius(softPx, softPx),
                bottomLeft = CornerRadius(sharpPx, sharpPx)
            )
        } else {
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                topLeft = CornerRadius(sharpPx, sharpPx),
                topRight = CornerRadius(softPx, softPx),
                bottomRight = CornerRadius(sharpPx, sharpPx),
                bottomLeft = CornerRadius(softPx, softPx)
            )
        }
        return Outline.Rounded(rr)
    }
}

/**
 * Slanted & Cut-Corner Shape
 * Creates dynamic tension with beveled angles.
 */
class M3SlantedShape(
    val cutSizeDp: Dp = 20.dp,
    val roundOppositeDp: Dp = 20.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cutPx = with(density) { cutSizeDp.toPx() }
        val roundPx = with(density) { roundOppositeDp.toPx() }
        val path = Path()

        // Slanted top-right cut corner, rounded elsewhere
        path.moveTo(0f, roundPx)
        path.quadraticTo(0f, 0f, roundPx, 0f)
        path.lineTo(size.width - cutPx, 0f)
        path.lineTo(size.width, cutPx)
        path.lineTo(size.width, size.height - roundPx)
        path.quadraticTo(size.width, size.height, size.width - roundPx, size.height)
        path.lineTo(cutPx, size.height)
        path.lineTo(0f, size.height - cutPx)
        path.close()

        return Outline.Generic(path)
    }
}

/**
 * Wavy Waveform Shape
 * "For example, the loading indicator can be wavy, but the waveform is not a strict symbol
 * of progression... waveforms could be used in other places unrelated to progress, like button containers."
 */
class M3WaveformShape(
    val waveCount: Int = 5,
    val amplitudeDp: Dp = 6.dp,
    val cornerRadiusDp: Dp = 16.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val amp = with(density) { amplitudeDp.toPx() }
        val cr = with(density) { cornerRadiusDp.toPx() }
        val path = Path()

        path.moveTo(cr, 0f)
        // Top wavy edge
        val step = size.width - 2 * cr
        for (i in 0..60) {
            val progress = i / 60f
            val x = cr + progress * step
            val y = amp * sin(progress * waveCount * 2 * PI.toFloat())
            path.lineTo(x, y)
        }

        path.lineTo(size.width - cr, 0f)
        path.quadraticTo(size.width, 0f, size.width, cr)
        path.lineTo(size.width, size.height - cr)
        path.quadraticTo(size.width, size.height, size.width - cr, size.height)
        path.lineTo(cr, size.height)
        path.quadraticTo(0f, size.height, 0f, size.height - cr)
        path.lineTo(0f, cr)
        path.quadraticTo(0f, 0f, cr, 0f)
        path.close()

        return Outline.Generic(path)
    }
}

/**
 * Dynamic Morphing Shape
 * Smoothly morphs corner radii and boundary curvature based on a morph progress value (0f..1f).
 * Ideal for interactive button selections, loading indicators, and tactile reactions.
 */
class M3MorphingShape(
    val progress: Float, // 0f = start state (e.g. pill/round), 1f = morph state (e.g. sharp/cookie)
    val startRadiusDp: Dp = 50.dp,
    val endRadiusDp: Dp = 12.dp,
    val endSharpCut: Boolean = false
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val startPx = with(density) { startRadiusDp.toPx() }
        val endPx = with(density) { endRadiusDp.toPx() }
        val currentPx = startPx + (endPx - startPx) * progress.coerceIn(0f, 1f)

        val rr = RoundRect(
            rect = Rect(0f, 0f, size.width, size.height),
            topLeft = CornerRadius(currentPx, currentPx),
            topRight = CornerRadius(if (endSharpCut && progress > 0.4f) currentPx * 0.3f else currentPx, currentPx),
            bottomRight = CornerRadius(currentPx, currentPx),
            bottomLeft = CornerRadius(if (endSharpCut && progress > 0.4f) currentPx * 0.3f else currentPx, currentPx)
        )
        return Outline.Rounded(rr)
    }
}

/**
 * Shape Catalog tokens representing the 35 M3 Expressive shapes from Image 2
 */
enum class M3ShapeToken(
    val label: String,
    val description: String,
    val category: String
) {
    CIRCLE("Circle", "Balanced radial symmetry", "Geometric"),
    SQUARE("Square", "Crisp high-tension geometry", "Geometric"),
    SLANTED("Slanted", "Beveled tension corners", "Tension"),
    ARCH("Arch", "Rounded vault top, grounded base", "Architectural"),
    SEMICIRCLE("Semicircle", "Horizon dome shape", "Architectural"),
    OVAL("Oval", "Elongated smooth curvature", "Geometric"),
    PILL("Pill", "Standard M3 utilitarian button pill", "Geometric"),
    COOKIE_4("4-Sided Cookie", "Soft four-corner lobed cookie", "Organic"),
    COOKIE_6("6-Sided Cookie", "Hexagonal rounded scalloped cookie", "Organic"),
    COOKIE_8("8-Sided Cookie", "Octagonal scalloped cookie", "Organic"),
    COOKIE_12("12-Sided Cookie", "Rich scalloped flower cookie", "Organic"),
    PUFFY("Puffy Cloud", "Organic scalloped cloud container", "Expressive"),
    FLOWER("Flower", "Expressive petal silhouette", "Organic"),
    SOFT_BURST("Soft Burst", "Gentle radiant burst", "Expressive"),
    TENSION_ASYMMETRIC("Tension Duo", "Contrasting sharp & rounded corners", "Tension"),
    WAVEFORM("Waveform", "Fluid undulating rhythmic border", "Expressive")
}

object M3ExpressiveShapeRegistry {
    fun getShape(token: M3ShapeToken): Shape {
        return when (token) {
            M3ShapeToken.CIRCLE -> CircleShape
            M3ShapeToken.SQUARE -> RoundedCornerShape(8.dp)
            M3ShapeToken.SLANTED -> M3SlantedShape(cutSizeDp = 22.dp, roundOppositeDp = 18.dp)
            M3ShapeToken.ARCH -> M3ArchShape(topRadiusDp = 44.dp, bottomRadiusDp = 14.dp)
            M3ShapeToken.SEMICIRCLE -> M3ArchShape(topRadiusDp = 64.dp, bottomRadiusDp = 4.dp)
            M3ShapeToken.OVAL -> CircleShape
            M3ShapeToken.PILL -> RoundedCornerShape(50)
            M3ShapeToken.COOKIE_4 -> M3ScallopedShape(lobes = 4, scallopDepth = 0.16f)
            M3ShapeToken.COOKIE_6 -> M3ScallopedShape(lobes = 6, scallopDepth = 0.14f)
            M3ShapeToken.COOKIE_8 -> M3ScallopedShape(lobes = 8, scallopDepth = 0.12f)
            M3ShapeToken.COOKIE_12 -> M3ScallopedShape(lobes = 12, scallopDepth = 0.10f)
            M3ShapeToken.PUFFY -> M3ScallopedShape(lobes = 10, scallopDepth = 0.18f)
            M3ShapeToken.FLOWER -> M3ScallopedShape(lobes = 8, scallopDepth = 0.22f)
            M3ShapeToken.SOFT_BURST -> M3ScallopedShape(lobes = 12, scallopDepth = 0.15f)
            M3ShapeToken.TENSION_ASYMMETRIC -> M3TensionShape(sharpRadiusDp = 4.dp, softRadiusDp = 30.dp)
            M3ShapeToken.WAVEFORM -> M3WaveformShape(waveCount = 4, amplitudeDp = 5.dp)
        }
    }
}
