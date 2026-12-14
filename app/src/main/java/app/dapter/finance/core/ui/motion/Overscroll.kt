package app.dapter.finance.core.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Pure parabolic/hyperbolic resistance curve with monotonic diminishing returns,
 * safely clamped to `[-maxOverscrollPx, +maxOverscrollPx]`.
 * Returns `0f` if [maxOverscrollPx] <= 0, [resistance] <= 0, or any input is non-finite.
 */
fun computeParabolicOverscroll(
    rawOverscrollPx: Float,
    maxOverscrollPx: Float,
    resistance: Float = 0.45f
): Float {
    if (!rawOverscrollPx.isFinite() ||
        !maxOverscrollPx.isFinite() ||
        !resistance.isFinite() ||
        maxOverscrollPx <= 0f ||
        resistance <= 0f ||
        rawOverscrollPx == 0f
    ) {
        return 0f
    }

    val absRaw = abs(rawOverscrollPx)
    val scaled = absRaw * resistance
    val magnitude = maxOverscrollPx * (scaled / (scaled + maxOverscrollPx))
    val signed = sign(rawOverscrollPx) * magnitude
    return signed.coerceIn(-maxOverscrollPx, maxOverscrollPx)
}

private fun inverseParabolicOverscroll(
    offsetPx: Float,
    maxOverscrollPx: Float,
    resistance: Float
): Float {
    if (!offsetPx.isFinite() ||
        !maxOverscrollPx.isFinite() ||
        !resistance.isFinite() ||
        maxOverscrollPx <= 0f ||
        resistance <= 0f ||
        offsetPx == 0f
    ) {
        return 0f
    }
    val absOffset = abs(offsetPx).coerceAtMost(maxOverscrollPx * 0.999f)
    val denominator = resistance * (maxOverscrollPx - absOffset)
    if (denominator <= 0f) return 0f
    val rawMagnitude = (absOffset * maxOverscrollPx) / denominator
    return sign(offsetPx) * rawMagnitude
}

/**
 * [NestedScrollConnection] providing smooth iOS/PennyWise-style parabolic vertical overscroll
 * with immediate unwind in [onPreScroll] (zero list scroll jump) and critically-damped
 * [ExpressiveMotionTokens.effectsSpring] settle on fling release.
 */
class ParabolicOverscrollConnection(
    val maxOverscrollPx: Float = 180f,
    val resistance: Float = 0.45f,
    private val coroutineScope: CoroutineScope,
    private val settleSpec: FiniteAnimationSpec<Float>? = null
) : NestedScrollConnection {

    var offsetPx: Float by mutableFloatStateOf(0f)

    private var rawAccumulatedOverscrollPx: Float = 0f
    private val settleAnimatable = Animatable(0f)
    private var settleJob: Job? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!available.y.isFinite()) return Offset.Zero

        if (source == NestedScrollSource.UserInput && available.y != 0f && settleJob?.isActive == true) {
            settleJob?.cancel()
            settleJob = null
            rawAccumulatedOverscrollPx = inverseParabolicOverscroll(offsetPx, maxOverscrollPx, resistance)
        }

        val currentOffset = offsetPx
        if (currentOffset != 0f && available.y * currentOffset < 0f) {
            val newOffset = if (currentOffset > 0f) {
                (currentOffset + available.y).coerceAtLeast(0f)
            } else {
                (currentOffset + available.y).coerceAtMost(0f)
            }
            val consumedY = newOffset - currentOffset
            offsetPx = newOffset
            rawAccumulatedOverscrollPx = if (newOffset == 0f) {
                0f
            } else {
                inverseParabolicOverscroll(newOffset, maxOverscrollPx, resistance)
            }
            return Offset(x = 0f, y = consumedY)
        }

        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (source != NestedScrollSource.UserInput || !available.y.isFinite() || abs(available.y) <= 0f) {
            return Offset.Zero
        }

        if (settleJob?.isActive == true) {
            settleJob?.cancel()
            settleJob = null
            rawAccumulatedOverscrollPx = inverseParabolicOverscroll(offsetPx, maxOverscrollPx, resistance)
        }

        rawAccumulatedOverscrollPx += available.y
        offsetPx = computeParabolicOverscroll(
            rawOverscrollPx = rawAccumulatedOverscrollPx,
            maxOverscrollPx = maxOverscrollPx,
            resistance = resistance
        )
        return available.copy(x = 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (offsetPx != 0f) {
            val velocityY = if (available.y.isFinite()) available.y else 0f
            launchSettle(initialVelocityY = velocityY)
            return Velocity(x = 0f, y = velocityY)
        }
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (offsetPx != 0f) {
            val velocityY = if (available.y.isFinite()) available.y else 0f
            if (settleJob?.isActive != true || velocityY != 0f) {
                launchSettle(initialVelocityY = velocityY)
            }
            return Velocity(x = 0f, y = velocityY)
        }
        return Velocity.Zero
    }

    private fun launchSettle(initialVelocityY: Float) {
        settleJob?.cancel()
        settleJob = null
        rawAccumulatedOverscrollPx = 0f

        val startOffset = offsetPx
        if (startOffset == 0f) return

        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
            offsetPx = 0f
            return
        }

        val maxLimit = maxOverscrollPx.coerceAtLeast(0f)
        settleJob = coroutineScope.launch {
            try {
                settleAnimatable.snapTo(startOffset)
                settleAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = settleSpec ?: ExpressiveMotionTokens.effectsSpring(),
                    initialVelocity = initialVelocityY
                ) {
                    offsetPx = if (maxLimit > 0f) value.coerceIn(-maxLimit, maxLimit) else 0f
                }
                offsetPx = 0f
            } finally {
                if (offsetPx == 0f) {
                    rawAccumulatedOverscrollPx = 0f
                }
            }
        }
    }
}

/**
 * Remembers a [ParabolicOverscrollConnection] scoped to the current composition.
 */
@Composable
fun rememberParabolicOverscrollConnection(
    maxOverscrollPx: Float = 180f,
    resistance: Float = 0.45f
): ParabolicOverscrollConnection {
    val coroutineScope = rememberCoroutineScope()
    val settleSpec = ExpressiveMotionTokens.defaultEffects<Float>()
    return remember(maxOverscrollPx, resistance, coroutineScope, settleSpec) {
        ParabolicOverscrollConnection(
            maxOverscrollPx = maxOverscrollPx,
            resistance = resistance,
            coroutineScope = coroutineScope,
            settleSpec = settleSpec
        )
    }
}
