package app.dapter.finance.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
 * Material 3 Expressive spring physics tokens.
 *
 * Uses natural under-damped and critically-damped springs for spatial transformations,
 * interactive press bounce, and fluid numeric/chart interpolations.
 */
object ExpressiveMotionTokens {
    /** Snappy, bouncy spring for interactive button/FAB press-and-release (`dampingRatio = 0.56f`, `stiffness = 700f`). */
    fun <T> bouncyPressSpring() = spring<T>(
        dampingRatio = 0.56f,
        stiffness = 700f
    )

    /** Expressive card & surface spring (`dampingRatio = 0.65f`, `stiffness = 500f`). */
    fun <T> surfaceSpring() = spring<T>(
        dampingRatio = 0.65f,
        stiffness = 500f
    )

    /** Smooth spatial spring for dialogs, sheets, and calendar grids (`dampingRatio = 0.76f`, `stiffness = 380f`). */
    fun <T> spatialSpring() = spring<T>(
        dampingRatio = 0.76f,
        stiffness = 380f
    )

    /** Continuous fluid spring for financial counters and chart sweeps (`dampingRatio = 0.82f`, `stiffness = 260f`). */
    fun <T> dataCounterSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessLow
    )
}

/**
 * Applies a 120Hz draw-phase spring scale bounce (`graphicsLayer`) when the element is pressed.
 * Does not trigger layout or composition recompositions on animation ticks.
 */
fun Modifier.expressiveBounce(
    scaleDown: Float = 0.95f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by actualInteractionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.bouncyPressSpring(),
        label = "expressive_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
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
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.bouncyPressSpring(),
        label = "expressive_clickable_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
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
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = ExpressiveMotionTokens.surfaceSpring(),
        label = "expressive_combined_clickable_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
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
