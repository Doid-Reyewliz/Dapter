package app.dapter.finance.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Material 3 Expressive 4-Point Star Shape.
 * Astroid/Hypocycloid with smooth concave arches between 4 cardinal points.
 */
class Star4Shape(private val innerRatio: Float = 0.35f) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val outerR = min(w, h) / 2f
        val ctrlR = outerR * innerRatio

        path.moveTo(cx, cy - outerR)
        path.quadraticTo(cx + ctrlR, cy - ctrlR, cx + outerR, cy)
        path.quadraticTo(cx + ctrlR, cy + ctrlR, cx, cy + outerR)
        path.quadraticTo(cx - ctrlR, cy + ctrlR, cx - outerR, cy)
        path.quadraticTo(cx - ctrlR, cy - ctrlR, cx, cy - outerR)
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Material 3 Expressive 4-Petal Clover Shape.
 * Smooth 4-lobed organic flower/clover geometry.
 */
class CloverShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) / 2f
        val innerR = r * 0.74f

        for (i in 0 until 8) {
            val angle = (i * Math.PI / 4.0) - Math.PI / 2.0
            val curR = if (i % 2 == 0) r else innerR
            val x = (cx + curR * cos(angle)).toFloat()
            val y = (cy + curR * sin(angle)).toFloat()
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                val prevAngle = ((i - 1) * Math.PI / 4.0) - Math.PI / 2.0
                val midAngle = (angle + prevAngle) / 2.0
                val ctrlR = r * 0.96f
                val ctrlX = (cx + ctrlR * cos(midAngle)).toFloat()
                val ctrlY = (cy + ctrlR * sin(midAngle)).toFloat()
                path.quadraticTo(ctrlX, ctrlY, x, y)
            }
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Material 3 Expressive Ticket Shape.
 * Card shape with decorative concave circular notches on left and right borders.
 */
class TicketShape(private val notchRadiusDp: Float = 8f) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val w = size.width
        val h = size.height
        val notchR = with(density) { notchRadiusDp.dp.toPx() }
        val cornerR = with(density) { 14.dp.toPx() }
        val cy = h / 2f

        path.moveTo(cornerR, 0f)
        path.lineTo(w - cornerR, 0f)
        path.quadraticTo(w, 0f, w, cornerR)
        path.lineTo(w, cy - notchR)
        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(w - notchR, cy - notchR, w + notchR, cy + notchR),
            startAngleDegrees = -90f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        path.lineTo(w, h - cornerR)
        path.quadraticTo(w, h, w - cornerR, h)
        path.lineTo(cornerR, h)
        path.quadraticTo(0f, h, 0f, h - cornerR)
        path.lineTo(0f, cy + notchR)
        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(-notchR, cy - notchR, notchR, cy + notchR),
            startAngleDegrees = 90f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        path.lineTo(0f, cornerR)
        path.quadraticTo(0f, 0f, cornerR, 0f)
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Material 3 Expressive Shapes
 * Adheres strictly to: https://m3.material.io/styles/shape/overview-principles
 *
 * M3 Expressive Shape Scale:
 * - None (0.dp): Full bleed edges
 * - Extra-small (4.dp): Badges, tooltips, tiny indicators
 * - Small (8.dp): Filter chips, snackbars, small control pills
 * - Medium (12.dp): Menus, small cards, input fields
 * - Large (16.dp): Standard cards, text fields, floating action components
 * - Extra-large (28.dp): Dialogs, bottom sheets, large bento cards
 * - Full (50% / Circle): Pills, avatars, circular action buttons
 */
object M3ExpressiveShapes {
    // Official M3 Shape Scale
    val None: Shape = RoundedCornerShape(0.dp)
    val ExtraSmall: Shape = RoundedCornerShape(4.dp)
    val Small: Shape = RoundedCornerShape(8.dp)
    val Medium: Shape = RoundedCornerShape(12.dp)
    val Large: Shape = RoundedCornerShape(16.dp)
    val ExtraLarge: Shape = RoundedCornerShape(28.dp)
    val Full: Shape = CircleShape

    // Semantic Component Shapes
    val Button: Shape = CircleShape
    val Chip: Shape = RoundedCornerShape(8.dp)
    val SmallCard: Shape = RoundedCornerShape(12.dp)
    val Card: Shape = RoundedCornerShape(16.dp)
    val BentoCard: Shape = RoundedCornerShape(24.dp)
    val HeroCard: Shape = RoundedCornerShape(28.dp)
    val Dialog: Shape = RoundedCornerShape(28.dp)
    val BottomSheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Avatar: Shape = CircleShape

    // --- M3 Expressive Shape Families ---

    // 1. Cut-Corner Family (Chamfered/Angled Geometric)
    val CutCornerSmall: Shape = CutCornerShape(6.dp)
    val CutCornerMedium: Shape = CutCornerShape(12.dp)
    val CutCornerLarge: Shape = CutCornerShape(18.dp)
    val CutCornerExtraLarge: Shape = CutCornerShape(24.dp)

    // 2. Asymmetric & Organic Family
    val AsymmetricLeaf: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
    val AsymmetricArch: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
    val AsymmetricPill: Shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp)
    val SlantedCard: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomEnd = 24.dp, bottomStart = 8.dp)

    // 3. Superellipse / Squircle
    val Squircle: Shape = RoundedCornerShape(percent = 35)

    // 4. Expressive Custom Geometry
    val Clover: Shape = CloverShape()
    val Star4: Shape = Star4Shape()
    val Diamond: Shape = CutCornerShape(percent = 50)
    val Octagon: Shape = CutCornerShape(percent = 30)
    val Ticket: Shape = TicketShape()
}
