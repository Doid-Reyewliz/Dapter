package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val SETTLED_CHECK_HOLD_MS = 900L

/**
 * Expressive Settled confirmation badge with unified [CircleShape] container
 * and spring scale reveal, holding briefly for visual confirmation.
 */
@Composable
fun SettledCheckBadge(
    settled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    onSettledFinished: (() -> Unit)? = null
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val scale = remember { Animatable(if (settled && !animatorsEnabled) 1f else 0.65f) }
    val checkScale = remember { Animatable(if (settled && !animatorsEnabled) 1f else 0.4f) }
    val tactile = rememberTactileFeedback()
    val spatialSpec = ExpressiveMotionTokens.fastSpatial<Float>()
    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()

    LaunchedEffect(settled, animatorsEnabled) {
        if (settled) {
            tactile.onSuccess()
            if (!animatorsEnabled) {
                scale.snapTo(1f)
                checkScale.snapTo(1f)
                onSettledFinished?.invoke()
            } else {
                scale.snapTo(0.65f)
                checkScale.snapTo(0.4f)
                coroutineScope {
                    launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spatialSpec
                        )
                    }
                    launch {
                        checkScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spatialSpec
                        )
                    }
                }
                if (onSettledFinished != null) {
                    delay(SETTLED_CHECK_HOLD_MS)
                    onSettledFinished()
                }
            }
        } else {
            scale.snapTo(0.65f)
            checkScale.snapTo(0.4f)
        }
    }

    AnimatedVisibility(
        visible = settled,
        enter = scaleIn(animationSpec = spatialSpec) + fadeIn(animationSpec = fadeSpec),
        exit = scaleOut(animationSpec = fadeSpec) + fadeOut(animationSpec = fadeSpec),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(CircleShape)
                .background(containerColor)
                .testTag("settled_check_badge"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .size(size * 0.58f)
                    .graphicsLayer {
                        scaleX = checkScale.value
                        scaleY = checkScale.value
                    }
            )
        }
    }
}

/**
 * Centered modal completion check used in quick entry sheets and Inbox Zero cards.
 */
@Composable
fun SettledCheckOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    onFinished: (() -> Unit)? = null
) {
    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fadeSpec),
        exit = fadeOut(fadeSpec),
        modifier = modifier.testTag("settled_check_overlay")
    ) {
        SettledCheckBadge(
            settled = visible,
            size = size,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            onSettledFinished = onFinished
        )
    }
}
