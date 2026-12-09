package app.dapter.finance.ui.theme

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Wraps an [androidx.graphics.shapes.RoundedPolygon] into a Compose [Shape],
 * scaling its bounds to fill the target [Size].
 */
class RoundedPolygonShape(
    private val polygon: RoundedPolygon
) : Shape {
    private val bounds = FloatArray(4).also { polygon.calculateBounds(it) }

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (size.width <= 0f || size.height <= 0f || size.width.isNaN() || size.height.isNaN()) {
            return Outline.Generic(Path())
        }
        val androidPath = polygon.toPath(AndroidPath())
        val bw = (bounds[2] - bounds[0]).coerceAtLeast(1e-4f)
        val bh = (bounds[3] - bounds[1]).coerceAtLeast(1e-4f)
        val matrix = Matrix().apply {
            postTranslate(-bounds[0], -bounds[1])
            postScale(size.width / bw, size.height / bh)
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Morphs smoothly between two [RoundedPolygon]s using [Morph] and [progress] in `[0f, 1f]`.
 */
class MorphPolygonShape(
    private val morph: Morph,
    progress: Float
) : Shape {
    private val clamped = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (size.width <= 0f || size.height <= 0f || size.width.isNaN() || size.height.isNaN()) {
            return Outline.Generic(Path())
        }
        val androidPath = morph.toPath(progress = clamped, path = AndroidPath())
        val rect = android.graphics.RectF()
        androidPath.computeBounds(rect, true)
        val bw = rect.width().coerceAtLeast(1e-4f)
        val bh = rect.height().coerceAtLeast(1e-4f)
        val matrix = Matrix().apply {
            postTranslate(-rect.left, -rect.top)
            postScale(size.width / bw, size.height / bh)
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Material 3 Expressive 4-Point Star Shape (backed by `graphics-shapes`).
 */
@Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
class Star4Shape(private val innerRatio: Float = 0.35f) : Shape {
    private val delegate = RoundedPolygonShape(
        RoundedPolygon.star(
            numVerticesPerRadius = 4,
            innerRadius = innerRatio,
            rounding = CornerRounding(radius = 0.18f, smoothing = 0.8f),
            innerRounding = CornerRounding(radius = 0.24f, smoothing = 0.8f)
        )
    )

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = delegate.createOutline(size, layoutDirection, density)
}

/**
 * Material 3 Expressive 4-Petal Clover Shape.
 * Smooth 4-lobed organic flower/clover geometry.
 */
@Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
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
@Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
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
 * Material 3 Expressive Shapes (`material3:1.5.0` [MaterialShapes] + `androidx.graphics:graphics-shapes`).
 * Adheres strictly to: https://m3.material.io/styles/shape/overview-principles
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object M3ExpressiveShapes {
    // Official 8-Token M3 Expressive Shape Scale
    val None: Shape = RoundedCornerShape(0.dp)
    val ExtraSmall: Shape = DapterShapes.extraSmall
    val Small: Shape = DapterShapes.small
    val Medium: Shape = DapterShapes.medium
    val Large: Shape = DapterShapes.large
    val LargeIncreased: Shape = DapterShapes.largeIncreased
    val ExtraLarge: Shape = DapterShapes.extraLarge
    val ExtraLargeIncreased: Shape = DapterShapes.extraLargeIncreased
    val ExtraExtraLarge: Shape = DapterShapes.extraExtraLarge
    val Full: Shape = CircleShape

    // Semantic Component Shapes
    val Button: Shape = ButtonShape
    val Chip: Shape = ChipShape
    val SmallCard: Shape = SmallCardShape
    val Card: Shape = CardShape
    val BentoCard: Shape = BentoCardShape
    val HeroCard: Shape = HeroCardShape
    val Dialog: Shape = DialogShape
    val BottomSheet: Shape = BottomSheetShape
    val Avatar: Shape = CircleAvatarShape

    // 1. Cut-Corner Family (Chamfered/Angled Geometric)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val CutCornerSmall: Shape = CutCornerShape(6.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val CutCornerMedium: Shape = CutCornerShape(12.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val CutCornerLarge: Shape = CutCornerShape(18.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val CutCornerExtraLarge: Shape = CutCornerShape(24.dp)

    // 2. Asymmetric & Organic Family
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val AsymmetricLeaf: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val AsymmetricArch: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val AsymmetricPill: Shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 8.dp, bottomEnd = 8.dp)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val SlantedCard: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomEnd = 24.dp, bottomStart = 8.dp)

    // 3. Official MaterialShapes & Graphics-Shapes Polygons
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val SquirclePolygon: RoundedPolygon = RoundedPolygon.rectangle(
        width = 2f,
        height = 2f,
        rounding = CornerRounding(radius = 0.56f, smoothing = 1.0f)
    )
    val PillPolygon: RoundedPolygon = MaterialShapes.Pill
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val ScallopPolygon: RoundedPolygon = MaterialShapes.Cookie9Sided
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Star4Polygon: RoundedPolygon = RoundedPolygon.star(
        numVerticesPerRadius = 4,
        innerRadius = 0.35f,
        rounding = CornerRounding(radius = 0.18f, smoothing = 0.8f),
        innerRounding = CornerRounding(radius = 0.24f, smoothing = 0.8f)
    )
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val SoftBurstPolygon: RoundedPolygon = MaterialShapes.SoftBurst
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Cookie9SidedPolygon: RoundedPolygon = MaterialShapes.Cookie9Sided
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Clover4LeafPolygon: RoundedPolygon = MaterialShapes.Clover4Leaf
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Clover8LeafPolygon: RoundedPolygon = MaterialShapes.Clover8Leaf
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val SunnyPolygon: RoundedPolygon = MaterialShapes.Sunny
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val VerySunnyPolygon: RoundedPolygon = MaterialShapes.VerySunny
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val HeartPolygon: RoundedPolygon = MaterialShapes.Heart
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val FlowerPolygon: RoundedPolygon = MaterialShapes.Flower
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val GemPolygon: RoundedPolygon = MaterialShapes.Gem

    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    val Squircle: Shape = RoundedPolygonShape(SquirclePolygon)
    val Pill: Shape = RoundedPolygonShape(PillPolygon)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    val Scallop: Shape = RoundedPolygonShape(ScallopPolygon)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    val Star4: Shape = RoundedPolygonShape(Star4Polygon)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    val SoftBurst: Shape = RoundedPolygonShape(SoftBurstPolygon)

    // 4. Official MaterialShapes & Expressive Custom Geometry
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Clover: Shape = RoundedPolygonShape(MaterialShapes.Clover4Leaf)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Cookie9Sided: Shape = RoundedPolygonShape(MaterialShapes.Cookie9Sided)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Clover4Leaf: Shape = RoundedPolygonShape(MaterialShapes.Clover4Leaf)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Clover8Leaf: Shape = RoundedPolygonShape(MaterialShapes.Clover8Leaf)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Sunny: Shape = RoundedPolygonShape(MaterialShapes.Sunny)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val VerySunny: Shape = RoundedPolygonShape(MaterialShapes.VerySunny)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Heart: Shape = RoundedPolygonShape(MaterialShapes.Heart)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Flower: Shape = RoundedPolygonShape(MaterialShapes.Flower)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Gem: Shape = RoundedPolygonShape(MaterialShapes.Gem)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Diamond: Shape = CutCornerShape(percent = 50)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    val Octagon: Shape = CutCornerShape(percent = 30)
    @Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    val Ticket: Shape = TicketShape()
}

/**
 * Positional rounding for grouped list cards (Cashiro / M3 Expressive pattern):
 * outer corners stay soft (24.dp) while inner abutting corners tighten (6.dp).
 */
enum class ListItemPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

fun resolveListItemPosition(index: Int, count: Int): ListItemPosition = when {
    count <= 1 -> ListItemPosition.SINGLE
    index <= 0 -> ListItemPosition.TOP
    index >= count - 1 -> ListItemPosition.BOTTOM
    else -> ListItemPosition.MIDDLE
}

fun listItemPositionShape(
    position: ListItemPosition,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp
): RoundedCornerShape = when (position) {
    ListItemPosition.SINGLE -> RoundedCornerShape(outerRadius)
    ListItemPosition.TOP -> RoundedCornerShape(
        topStart = outerRadius,
        topEnd = outerRadius,
        bottomStart = innerRadius,
        bottomEnd = innerRadius
    )
    ListItemPosition.MIDDLE -> RoundedCornerShape(innerRadius)
    ListItemPosition.BOTTOM -> RoundedCornerShape(
        topStart = innerRadius,
        topEnd = innerRadius,
        bottomStart = outerRadius,
        bottomEnd = outerRadius
    )
}

/**
 * 9-scalloped Expressive Cookie shape (`morphProgress = 0f`) that morphs cleanly
 * into a true Circle (`morphProgress = 1f`) backed by official [MaterialShapes.Cookie9Sided]
 * and [MaterialShapes.Circle], used for settled confirmation badges.
 */
@Deprecated("Replaced by CircleShape / M3 rounded corners per R2.", level = DeprecationLevel.WARNING)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class Cookie9ToCircleMorphShape(
    morphProgress: Float
) : Shape {
    private val progress = if (morphProgress.isNaN()) 0f else morphProgress.coerceIn(0f, 1f)
    private val delegate = MorphPolygonShape(
        morph = Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Circle),
        progress = progress
    )

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = delegate.createOutline(size, layoutDirection, density)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Cookie9ToCircleMorphShape) return false
        return progress == other.progress
    }

    override fun hashCode(): Int = progress.hashCode()
}
