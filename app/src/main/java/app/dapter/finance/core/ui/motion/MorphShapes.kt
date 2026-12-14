package app.dapter.finance.core.ui.motion

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.RoundedPolygon
import app.dapter.finance.ui.theme.Cookie9ToCircleMorphShape
import app.dapter.finance.ui.theme.RoundedPolygonShape

/**
 * Material 3 Expressive 9-lobe rounded Cookie (`morphProgress = 0f`) that morphs smoothly
 * and linearly into a Circle (`morphProgress = 1f`), consolidated onto the official
 * [MaterialShapes.Cookie9Sided] -> [MaterialShapes.Circle] morph via [Cookie9ToCircleMorphShape].
 */
@Deprecated("Replaced by CircleShape spring reveal per R2.", level = DeprecationLevel.WARNING)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class Cookie9SidedToCircleMorphShape(
    morphProgress: Float
) : Shape {
    private val progress: Float = if (morphProgress.isNaN()) {
        0f
    } else {
        morphProgress.coerceIn(0f, 1f)
    }

    @Suppress("DEPRECATION")
    private val delegate = Cookie9ToCircleMorphShape(progress)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = delegate.createOutline(size, layoutDirection, density)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Cookie9SidedToCircleMorphShape) return false
        return progress == other.progress
    }

    override fun hashCode(): Int = progress.hashCode()

    override fun toString(): String = "Cookie9SidedToCircleMorphShape(progress=$progress)"
}

/**
 * Factory entry points for expressive morphing and official [MaterialShapes] instances.
 */
object MorphShapes {
    @Deprecated("Replaced by CircleShape spring reveal per R2.", level = DeprecationLevel.WARNING)
    @Suppress("DEPRECATION")
    fun cookie9ToCircle(progress: Float): Shape = Cookie9SidedToCircleMorphShape(progress)

    fun materialShape(polygon: RoundedPolygon): Shape = RoundedPolygonShape(polygon)
}
