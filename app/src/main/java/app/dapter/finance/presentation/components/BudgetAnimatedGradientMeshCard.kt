package app.dapter.finance.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.SubCardShape

/**
 * Pure tonal Material 3 Expressive hero container for Financial Goals & Budgets.
 *
 * Renders subtle unblurred tonal washes over `primaryContainer` when animators are enabled
 * and the lifecycle is at least `STARTED`, falling back to solid `primaryContainer` with zero
 * infinite transitions under reduced motion.
 */
@Composable
fun BudgetAnimatedGradientMeshCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val shouldAnimate = animatorsEnabled && lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val phase1State: State<Float>
    val phase2State: State<Float>
    val phase3State: State<Float>

    if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "budget_mesh_blobs")
        phase1State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_blob_1_phase"
        )
        phase2State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15_500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_blob_2_phase"
        )
        phase3State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mesh_blob_3_phase"
        )
    } else {
        phase1State = remember { mutableFloatStateOf(0f) }
        phase2State = remember { mutableFloatStateOf(0f) }
        phase3State = remember { mutableFloatStateOf(0f) }
    }

    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val secondaryWash = MaterialTheme.colorScheme.secondaryContainer
    val tertiaryWash = MaterialTheme.colorScheme.tertiaryContainer

    val wash1Colors = remember(secondaryWash) {
        listOf(
            secondaryWash.copy(alpha = 0.24f),
            secondaryWash.copy(alpha = 0.08f),
            Color.Transparent
        )
    }
    val wash2Colors = remember(tertiaryWash) {
        listOf(
            tertiaryWash.copy(alpha = 0.22f),
            tertiaryWash.copy(alpha = 0.06f),
            Color.Transparent
        )
    }

    val cardShape = remember(cornerRadius) {
        when {
            cornerRadius >= 32.dp -> DapterShapes.extraLargeIncreased
            cornerRadius >= 28.dp -> HeroCardShape
            cornerRadius >= 24.dp -> BentoCardShape
            cornerRadius >= 20.dp -> DapterShapes.largeIncreased
            cornerRadius >= 16.dp -> CardShape
            else -> SubCardShape
        }
    }

    Surface(
        shape = cardShape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        modifier = modifier
            .clip(cardShape)
            .testTag("budget_animated_gradient_mesh_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (shouldAnimate) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val maxDim = size.maxDimension.coerceAtLeast(1f)
                            val r1 = (maxDim * 0.65f).coerceAtLeast(1f)
                            val r2 = (maxDim * 0.58f).coerceAtLeast(1f)
                            val r3 = (maxDim * 0.52f).coerceAtLeast(1f)

                            val brush1 = Brush.radialGradient(
                                colors = wash1Colors,
                                center = Offset.Zero,
                                radius = r1
                            )
                            val brush2 = Brush.radialGradient(
                                colors = wash2Colors,
                                center = Offset.Zero,
                                radius = r2
                            )
                            val brush3 = Brush.radialGradient(
                                colors = wash1Colors,
                                center = Offset.Zero,
                                radius = r3
                            )

                            onDrawBehind {
                                if (size.width <= 0f || size.height <= 0f) return@onDrawBehind

                                val w = size.width
                                val h = size.height
                                val p1 = phase1State.value
                                val p2 = phase2State.value
                                val p3 = phase3State.value

                                translate(
                                    left = w * (0.15f + 0.55f * p1),
                                    top = h * (0.18f + 0.45f * p1)
                                ) {
                                    drawCircle(brush = brush1, radius = r1, center = Offset.Zero)
                                }

                                translate(
                                    left = w * (0.85f - 0.55f * p2),
                                    top = h * (0.82f - 0.42f * p2)
                                ) {
                                    drawCircle(brush = brush2, radius = r2, center = Offset.Zero)
                                }

                                translate(
                                    left = w * (0.72f - 0.40f * p3),
                                    top = h * (0.20f + 0.58f * p3)
                                ) {
                                    drawCircle(brush = brush3, radius = r3, center = Offset.Zero)
                                }
                            }
                        }
                )
            }

            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}
