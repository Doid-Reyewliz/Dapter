package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.presentation.localization.LocalStrings
import kotlin.math.roundToInt

class SpotlightTargetRegistry {
    private val rects = mutableStateMapOf<String, Rect>()

    fun register(id: String, rect: Rect) {
        if (!rect.isEmpty) {
            rects[id] = rect
        }
    }

    fun get(id: String): Rect? = rects[id]
}

val LocalSpotlightRegistry = compositionLocalOf<SpotlightTargetRegistry?> { null }

fun Modifier.spotlightTarget(id: String): Modifier = composed {
    val registry = LocalSpotlightRegistry.current
    if (registry == null) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            registry.register(id, coords.boundsInWindow())
        }
    }
}

@Composable
fun SpotlightTutorialOverlay(
    visible: Boolean,
    currentStep: Int,
    totalSteps: Int,
    targetIds: List<String>,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val registry = LocalSpotlightRegistry.current
    val strings = LocalStrings.current
    val density = LocalDensity.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(220))
    ) {
        val targetId = targetIds.getOrNull(currentStep)
        val rawRect = targetId?.let { registry?.get(it) }

        val fallbackRect = with(density) {
            Rect(
                left = 48.dp.toPx(),
                top = 200.dp.toPx(),
                right = 300.dp.toPx(),
                bottom = 290.dp.toPx()
            )
        }
        val padPx = with(density) { 8.dp.toPx() }
        val targetRect = (rawRect ?: fallbackRect).let { r ->
            Rect(
                left = (r.left - padPx).coerceAtLeast(0f),
                top = (r.top - padPx).coerceAtLeast(0f),
                right = r.right + padPx,
                bottom = r.bottom + padPx
            )
        }

        val animatedRect by animateRectAsState(
            targetValue = targetRect,
            animationSpec = tween(360, easing = FastOutSlowInEasing),
            label = "spotlight_rect"
        )

        val pulseTransition = rememberInfiniteTransition(label = "spotlight_pulse")
        val pulseAlpha by pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )

        val primaryColor = MaterialTheme.colorScheme.primary

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val cornerPx = with(density) { 20.dp.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cutoutPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addRoundRect(
                        RoundRect(
                            rect = animatedRect,
                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                        )
                    )
                }
                drawPath(
                    path = cutoutPath,
                    color = Color.Black.copy(alpha = 0.72f)
                )
                drawRoundRect(
                    color = primaryColor.copy(alpha = pulseAlpha),
                    topLeft = Offset(animatedRect.left, animatedRect.top),
                    size = Size(animatedRect.width, animatedRect.height),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // Place tooltip cleanly below or above spotlighted rect
            val showBelow = animatedRect.center.y < containerHeightPx * 0.52f
            val cardShape = RoundedCornerShape(22.dp)
            val cardYOffsetPx = if (showBelow) {
                (animatedRect.bottom + with(density) { 16.dp.toPx() })
                    .coerceAtMost(containerHeightPx - with(density) { 250.dp.toPx() })
            } else {
                (animatedRect.top - with(density) { 215.dp.toPx() })
                    .coerceAtLeast(with(density) { 48.dp.toPx() })
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, cardYOffsetPx.roundToInt()) }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = cardShape,
                    color = Color.Transparent,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                        .clip(cardShape)
                        .dapterGlass(
                            shape = cardShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tintAlpha = 0.88f
                        )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${currentStep + 1} / $totalSteps",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = onSkip) {
                                Text(strings.tutorialSkip)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = strings.spotlightStepTitle(currentStep),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.spotlightStepDescription(currentStep),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStep > 0) {
                                TextButton(onClick = onBack) {
                                    Text(strings.tutorialBack)
                                }
                            } else {
                                Spacer(modifier = Modifier.height(1.dp))
                            }

                            Button(
                                onClick = {
                                    if (currentStep >= totalSteps - 1) onFinish() else onNext()
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = if (currentStep >= totalSteps - 1) strings.tutorialFinish else strings.tutorialNext,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
