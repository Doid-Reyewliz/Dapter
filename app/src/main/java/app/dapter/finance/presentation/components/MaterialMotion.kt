package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Material Motion principles for transaction list animations and shared element transitions:
 * 1. Emphasized Deceleration: Entering elements slow into place using low-bouncy springs or FastOutSlowInEasing.
 * 2. Cascaded Stagger: List items reveal with a subtle index-based delay (25-30ms per item, capped at 8 items).
 * 3. Spatial Transformation: Coordinated alpha fade (0 -> 1), vertical slide (24dp -> 0dp), and scale (0.95 -> 1.0).
 * 4. Placement Continuity: Reordering and shifting items animate fluidly via Compose placementSpec.
 * 5. Material 3 Container Transform: Seamless morphing of list card into detailed transaction sheet.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
object MaterialMotionTokens {
    // Material 3 Emphasized Easings
    val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val M3EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val M3EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    // Shared Bounds Container Transform Spec following M3 guidelines
    val ContainerBoundsTransform = BoundsTransform { _, _ ->
        spring(
            dampingRatio = 0.82f,
            stiffness = 380f
        )
    }

    // Shared Element (avatar, merchant, amount, category) Transform Spec
    val SharedElementBoundsTransform = BoundsTransform { _, _ ->
        spring(
            dampingRatio = 0.82f,
            stiffness = 380f
        )
    }

    val ItemFadeInSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    val ItemFadeOutSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 140,
        easing = FastOutLinearInEasing
    )

    val ItemPlacementSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = IntOffset(1, 1)
    )
}

/**
 * Applies 120Hz-optimized Material Motion entrance transforms in the DRAW phase
 * (zero recompositions on animated ticks) and animated placement transitions within a [LazyItemScope].
 */
@Composable
fun LazyItemScope.materialItemMotion(
    triggerKey: Any?,
    staggerIndex: Int = 0,
    isNewItem: Boolean = false,
    modifier: Modifier = Modifier
): Modifier {
    val isCapped = staggerIndex > 7
    val animatable = remember(triggerKey) { Animatable(if (isCapped) 1f else 0f) }

    LaunchedEffect(triggerKey) {
        if (!isCapped) {
            val delayMs = (staggerIndex * 16L) // 16ms = ~2 frames at 120Hz
            if (delayMs > 0) delay(delayMs)
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = if (isNewItem) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    return modifier
        .animateItem(
            fadeInSpec = MaterialMotionTokens.ItemFadeInSpec,
            fadeOutSpec = MaterialMotionTokens.ItemFadeOutSpec,
            placementSpec = MaterialMotionTokens.ItemPlacementSpec
        )
        .graphicsLayer {
            val progress = animatable.value
            alpha = progress
            translationY = (1f - progress) * 16.dp.toPx()
            val scale = 0.97f + (0.03f * progress)
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Modifier extension for item entrance animation operating purely in the draw phase.
 */
@Composable
fun Modifier.materialItemMotion(
    triggerKey: Any? = null,
    staggerIndex: Int = 0,
    isNewItem: Boolean = false
): Modifier {
    val isCapped = staggerIndex > 7
    val animatable = remember(triggerKey) { Animatable(if (isCapped) 1f else 0f) }

    LaunchedEffect(triggerKey) {
        if (!isCapped) {
            val delayMs = (staggerIndex * 16L)
            if (delayMs > 0) delay(delayMs)
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = if (isNewItem) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    return this.graphicsLayer {
        val progress = animatable.value
        alpha = progress
        translationY = (1f - progress) * 16.dp.toPx()
        val scale = 0.97f + (0.03f * progress)
        scaleX = scale
        scaleY = scale
    }
}
