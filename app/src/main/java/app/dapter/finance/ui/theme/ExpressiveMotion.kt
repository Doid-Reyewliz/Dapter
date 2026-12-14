package app.dapter.finance.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import app.dapter.finance.presentation.components.TactileFeedback
import app.dapter.finance.presentation.components.rememberTactileFeedback

/**
 * Checks whether system-level animations are enabled (respecting Accessibility "Remove animations"
 * and Developer Options animator duration scale). Falls back safely to `true` on older APIs
 * or test environments where [ValueAnimator.areAnimatorsEnabled] is unavailable.
 */
fun areSystemAnimatorsEnabled(): Boolean = ExpressiveMotionTokens.areSystemAnimatorsEnabled()

/**
 * Tactile feedback categories for Material 3 Expressive interactions.
 */
enum class TactileFeedbackType {
    LIGHT_TICK,
    STANDARD_CLICK,
    LONG_PRESS,
    SUCCESS_PULSE,
    DELETE_WARNING
}

/**
 * Triggers the specified [TactileFeedbackType] on a [TactileFeedback] instance.
 */
fun TactileFeedback.perform(type: TactileFeedbackType) {
    when (type) {
        TactileFeedbackType.LIGHT_TICK -> onToggle()
        TactileFeedbackType.STANDARD_CLICK -> onClick()
        TactileFeedbackType.LONG_PRESS -> onLongPress()
        TactileFeedbackType.SUCCESS_PULSE -> onSuccess()
        TactileFeedbackType.DELETE_WARNING -> onDelete()
    }
}

/**
 * Material 3 Expressive motion tokens enforcing "Chrome Moves, Money Settles":
 * - **Spatial (`Chrome Moves`)**: Underdamped springs reserved exclusively for UI chrome,
 *   button presses, surfaces, and shape morphs.
 * - **Effects (`Money Settles`)**: Critically-damped springs ([Spring.DampingRatioNoBouncy] = 1.0f)
 *   and smooth tweens with ZERO overshoot for financial metrics, balances, counters, alphas,
 *   chart Y-axes, and overscroll settle.
 *
 * Exposes both official [MaterialTheme.motionScheme]-delegating `@Composable` specs and
 * non-`@Composable` specs for ViewModel/unit-test/draw contexts.
 * All specs return [snap] when [areSystemAnimatorsEnabled] is `false`.
 */
object ExpressiveMotionTokens {
    fun areSystemAnimatorsEnabled(): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    } catch (_: Throwable) {
        true
    }

    // --- Official MaterialTheme.motionScheme Delegators (M3 1.5.0) ---

    @Composable
    fun <T> fastSpatial(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.fastSpatialSpec()

    @Composable
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.defaultSpatialSpec()

    @Composable
    fun <T> slowSpatial(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.slowSpatialSpec()

    @Composable
    fun <T> fastEffects(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.fastEffectsSpec()

    @Composable
    fun <T> defaultEffects(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.defaultEffectsSpec()

    @Composable
    fun <T> slowEffects(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) snap() else MaterialTheme.motionScheme.slowEffectsSpec()

    // --- Non-@Composable Spatial ("Chrome Moves") ---

    /** Snappy, bouncy spring for interactive button/FAB press-and-release (`dampingRatio = 0.56f`, `stiffness = 700f`). */
    fun <T> bouncyPressSpring(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = 0.56f,
                stiffness = 700f
            )
        }

    /** Expressive card & surface spring (`dampingRatio = 0.65f`, `stiffness = 500f`). */
    fun <T> surfaceSpring(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = 0.65f,
                stiffness = 500f
            )
        }

    /** Smooth spatial spring for dialogs, sheets, shape morphs, and calendar grids (`dampingRatio = 0.76f`, `stiffness = 380f`). */
    fun <T> spatialSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = 0.76f,
                stiffness = 380f,
                visibilityThreshold = visibilityThreshold
            )
        }

    /** Floating dock pill spring (`dampingRatio = 0.72f`, `stiffness = 460f`). */
    fun <T> dockPillSpring(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = 0.72f,
                stiffness = 460f
            )
        }

    /** M3 Expressive shape morph spring (`dampingRatio = 0.68f`, `stiffness = 420f`). */
    fun <T> shapeMorphSpring(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = 0.68f,
                stiffness = 420f
            )
        }

    // --- Non-@Composable Effects ("Money Settles" — ZERO overshoot) ---

    /** Critically-damped spring (zero overshoot) for financial metrics, chart scales, and overscroll settle. */
    fun <T> effectsSpring(
        stiffness: Float = Spring.StiffnessMediumLow,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = stiffness,
                visibilityThreshold = visibilityThreshold
            )
        }

    /** Critically-damped continuous spring (zero overshoot) for financial counters and chart sweeps. */
    fun <T> dataCounterSpring(): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            )
        }

    /** Smooth deterministic tween for alpha fades and state crossfades. */
    fun <T> effectsTween(
        durationMillis: Int = 220,
        easing: Easing = FastOutSlowInEasing
    ): FiniteAnimationSpec<T> =
        if (!areSystemAnimatorsEnabled()) {
            snap()
        } else {
            tween(
                durationMillis = durationMillis.coerceAtLeast(0),
                easing = easing
            )
        }
}

/**
 * Applies a 120Hz draw-phase spring scale bounce (`graphicsLayer`) when the element is pressed,
 * driven by [MaterialTheme.motionScheme] fast spatial spring with reduced-motion fallback.
 */
fun Modifier.expressiveBounce(
    scaleDown: Float = 0.95f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by actualInteractionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "expressive_press_scale"
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Combines M3 Expressive press-bounce spring physics with automatic hardware [TactileFeedback]
 * and standard click semantics.
 */
fun Modifier.expressiveClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.95f,
    hapticType: TactileFeedbackType? = TactileFeedbackType.STANDARD_CLICK,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val tactile = rememberTactileFeedback()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "expressive_clickable_scale"
    )

    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = {
                if (hapticType != null) {
                    tactile.perform(hapticType)
                }
                onClick()
            }
        )
}

/**
 * Combines M3 Expressive press-bounce spring physics with long-press and click support
 * plus automatic hardware [TactileFeedback].
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.expressiveCombinedClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    clickHaptic: TactileFeedbackType? = TactileFeedbackType.STANDARD_CLICK,
    longClickHaptic: TactileFeedbackType? = TactileFeedbackType.LONG_PRESS,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val tactile = rememberTactileFeedback()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.defaultSpatial(),
        label = "expressive_combined_clickable_scale"
    )

    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (clickHaptic != null) {
                    tactile.perform(clickHaptic)
                }
                onClick()
            },
            onLongClick = if (onLongClick != null) {
                {
                    if (longClickHaptic != null) {
                        tactile.perform(longClickHaptic)
                    }
                    onLongClick()
                }
            } else null
        )
}
