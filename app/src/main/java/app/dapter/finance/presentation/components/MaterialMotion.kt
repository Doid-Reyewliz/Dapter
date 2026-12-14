package app.dapter.finance.presentation.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlinx.coroutines.delay

/**
 * Material Motion principles for transaction list animations and shared element transitions,
 * backed by [ExpressiveMotionTokens] (`MotionScheme.expressive()` + reduced-motion `snap()` fallback).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
object MaterialMotionTokens {
    // Material 3 Emphasized Easings
    val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val M3EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val M3EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    // Shared Bounds Container Transform Spec respecting reduced-motion settings
    val ContainerBoundsTransform: BoundsTransform = BoundsTransform { _, _ ->
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
            snap()
        } else {
            ExpressiveMotionTokens.spatialSpring()
        }
    }

    // Shared Element (avatar, merchant, amount, category) Transform Spec respecting reduced-motion
    val SharedElementBoundsTransform: BoundsTransform = BoundsTransform { _, _ ->
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
            snap()
        } else {
            ExpressiveMotionTokens.spatialSpring()
        }
    }

    val ItemFadeInSpec: FiniteAnimationSpec<Float>
        get() = ExpressiveMotionTokens.effectsTween(
            durationMillis = 180,
            easing = FastOutSlowInEasing
        )

    val ItemFadeOutSpec: FiniteAnimationSpec<Float>
        get() = ExpressiveMotionTokens.effectsTween(
            durationMillis = 140,
            easing = FastOutLinearInEasing
        )

    val ItemPlacementSpec: FiniteAnimationSpec<IntOffset>
        get() = ExpressiveMotionTokens.effectsSpring(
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
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var hasSettled by rememberSaveable(triggerKey) { mutableStateOf(isCapped || !animatorsEnabled) }
    val startSettled = isCapped || !animatorsEnabled || hasSettled
    val animatable = remember(triggerKey) { Animatable(if (startSettled) 1f else 0f) }
    val entranceSpec = if (isNewItem) {
        ExpressiveMotionTokens.defaultSpatial<Float>()
    } else {
        ExpressiveMotionTokens.defaultEffects<Float>()
    }
    val fadeInSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val fadeOutSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val placementSpec = ExpressiveMotionTokens.defaultEffects<IntOffset>()

    LaunchedEffect(triggerKey, startSettled) {
        if (!startSettled) {
            val delayMs = (staggerIndex * 12L)
            if (delayMs > 0) delay(delayMs)
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = entranceSpec
            )
            hasSettled = true
        } else {
            animatable.snapTo(1f)
            hasSettled = true
        }
    }

    return modifier
        .animateItem(
            fadeInSpec = fadeInSpec,
            fadeOutSpec = fadeOutSpec,
            placementSpec = placementSpec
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
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var hasSettled by rememberSaveable(triggerKey) { mutableStateOf(isCapped || !animatorsEnabled) }
    val startSettled = isCapped || !animatorsEnabled || hasSettled
    val animatable = remember(triggerKey) { Animatable(if (startSettled) 1f else 0f) }
    val entranceSpec = if (isNewItem) {
        ExpressiveMotionTokens.defaultSpatial<Float>()
    } else {
        ExpressiveMotionTokens.defaultEffects<Float>()
    }

    LaunchedEffect(triggerKey, startSettled) {
        if (!startSettled) {
            val delayMs = (staggerIndex * 12L)
            if (delayMs > 0) delay(delayMs)
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = entranceSpec
            )
            hasSettled = true
        } else {
            animatable.snapTo(1f)
            hasSettled = true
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
