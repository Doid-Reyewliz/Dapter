package app.dapter.finance.core.ui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.ExpressiveMotionTokens

/**
 * Pure tonal Material 3 Expressive visibility container driven by [ExpressiveMotionTokens]
 * (`fastEffects` alpha + subtle `fastSpatial` scale reveal), respecting system reduced-motion
 * (`snap()`) without GPU RenderEffect blur flicker.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun BlurredAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    maxBlurRadius: Dp = 12.dp,
    durationMillis: Int = 220,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val enterFade = ExpressiveMotionTokens.fastEffects<Float>()
    val enterScale = ExpressiveMotionTokens.fastSpatial<Float>()
    val exitFade = ExpressiveMotionTokens.fastEffects<Float>()
    val exitScale = ExpressiveMotionTokens.fastEffects<Float>()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = enterFade) +
            scaleIn(initialScale = 0.94f, animationSpec = enterScale),
        exit = fadeOut(animationSpec = exitFade) +
            scaleOut(targetScale = 0.96f, animationSpec = exitScale),
        modifier = modifier,
        content = content
    )
}
