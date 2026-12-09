package app.dapter.finance.core.ui.modifiers

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ui.motion.rememberParabolicOverscrollConnection
import app.dapter.finance.ui.theme.ExpressiveMotionTokens

/**
 * Attaches parabolic vertical overscroll stretch physics to a scrollable container.
 *
 * Participates strictly via vertical [androidx.compose.ui.input.nestedscroll.NestedScrollConnection]
 * callbacks so horizontal swipe-to-dismiss gestures and vertical item clicks are never intercepted.
 * Automatically becomes a no-op when [enabled] is false or system animators are disabled.
 */
@Composable
fun Modifier.parabolicOverscroll(
    enabled: Boolean = true,
    maxStretchDp: Dp = 56.dp,
    resistance: Float = 0.45f
): Modifier {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val density = LocalDensity.current
    val rawStretchPx = with(density) { maxStretchDp.toPx() }
    val maxStretchPx = if (rawStretchPx.isFinite() && rawStretchPx > 0f) rawStretchPx else 0f
    val connection = rememberParabolicOverscrollConnection(
        maxOverscrollPx = maxStretchPx,
        resistance = resistance
    )
    if (!enabled || !animatorsEnabled || maxStretchPx <= 0f) {
        return this
    }
    return this
        .nestedScroll(connection)
        .graphicsLayer {
            translationY = connection.offsetPx
        }
}
