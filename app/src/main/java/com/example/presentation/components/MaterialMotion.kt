package com.example.presentation.components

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

    val ItemFadeInSpec: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val ItemFadeOutSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = 200,
        easing = FastOutLinearInEasing
    )

    val ItemPlacementSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = IntOffset(1, 1)
    )
}

/**
 * Computes a normalized [0f..1f] entrance animation progress based on key changes
 * and staggered index for cascading list reveals.
 */
@Composable
fun rememberMaterialEntranceProgress(
    key: Any?,
    staggerIndex: Int = 0,
    isNewItem: Boolean = false
): Float {
    val animatable = remember(key) { Animatable(0f) }

    LaunchedEffect(key) {
        val delayMs = (staggerIndex.coerceIn(0, 8) * 28L)
        if (delayMs > 0) {
            delay(delayMs)
        }
        animatable.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = if (isNewItem) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                stiffness = if (isNewItem) Spring.StiffnessMediumLow else Spring.StiffnessMedium
            )
        )
    }

    return animatable.value
}

/**
 * Applies Material Motion entrance transforms (fade-in, upward translation, subtle scale-in)
 * and animated placement transitions within a [LazyItemScope].
 */
@Composable
fun LazyItemScope.materialItemMotion(
    triggerKey: Any?,
    staggerIndex: Int = 0,
    isNewItem: Boolean = false,
    modifier: Modifier = Modifier
): Modifier {
    val progress = rememberMaterialEntranceProgress(
        key = triggerKey,
        staggerIndex = staggerIndex,
        isNewItem = isNewItem
    )

    return modifier
        .animateItem(
            fadeInSpec = MaterialMotionTokens.ItemFadeInSpec,
            fadeOutSpec = MaterialMotionTokens.ItemFadeOutSpec,
            placementSpec = MaterialMotionTokens.ItemPlacementSpec
        )
        .graphicsLayer {
            val clamped = progress.coerceIn(0f, 1f)
            alpha = clamped
            translationY = (1f - clamped) * 24.dp.toPx()
            val scale = 0.95f + (0.05f * clamped)
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Modifier extension for item entrance animation.
 */
@Composable
fun Modifier.materialItemMotion(
    triggerKey: Any? = null,
    staggerIndex: Int = 0,
    isNewItem: Boolean = false
): Modifier {
    val progress = rememberMaterialEntranceProgress(
        key = triggerKey,
        staggerIndex = staggerIndex,
        isNewItem = isNewItem
    )
    return this.graphicsLayer {
        val clamped = progress.coerceIn(0f, 1f)
        alpha = clamped
        translationY = (1f - clamped) * 24.dp.toPx()
        val scale = 0.95f + (0.05f * clamped)
        scaleX = scale
        scaleY = scale
    }
}
