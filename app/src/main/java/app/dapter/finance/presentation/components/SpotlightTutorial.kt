package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlin.math.roundToInt

/**
 * Full-screen coachmark spotlight tutorial overlay with an [PathFillType.EvenOdd] rounded-rect
 * cutout around [targetBoundsInRoot].
 *
 * - Taps inside the cutout invoke [onTargetClick].
 * - Taps on the scrim outside the cutout and callout card invoke [onDismiss] and are consumed
 *   so underlying UI controls cannot be triggered accidentally.
 * - Tapping `"Понятно"` (`spotlight_dismiss_btn`) invokes [onDismiss].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpotlightTutorial(
    visible: Boolean,
    targetBoundsInRoot: Rect?,
    title: String,
    description: String,
    onTargetClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cutoutPadding: Dp = 8.dp,
    cornerRadius: Dp = 16.dp
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    AnimatedVisibility(
        visible = visible,
        enter = if (animatorsEnabled) fadeIn(animationSpec = ExpressiveMotionTokens.fastEffects()) else EnterTransition.None,
        exit = if (animatorsEnabled) fadeOut(animationSpec = ExpressiveMotionTokens.fastEffects()) else ExitTransition.None,
        modifier = modifier.fillMaxSize()
    ) {
        val density = LocalDensity.current
        val paddingPx = with(density) { cutoutPadding.toPx() }
        val cornerPx = with(density) { cornerRadius.toPx() }
        val calloutMarginPx = with(density) { 20.dp.toPx() }
        val calloutGapPx = with(density) { 14.dp.toPx() }

        var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
        val expandedRect = remember(targetBoundsInRoot, overlayRootOffset, paddingPx) {
            targetBoundsInRoot
                ?.takeIf { !it.isEmpty }
                ?.translate(-overlayRootOffset)
                ?.let { localRect ->
                    Rect(
                        left = localRect.left - paddingPx,
                        top = localRect.top - paddingPx,
                        right = localRect.right + paddingPx,
                        bottom = localRect.bottom + paddingPx
                    )
                }
        }

        val currentOnTargetClick by rememberUpdatedState(onTargetClick)
        val currentOnDismiss by rememberUpdatedState(onDismiss)
        val currentExpandedRect by rememberUpdatedState(expandedRect)

        // Pre-allocated DrawScope resources (zero allocations per draw frame)
        val scrimPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
        val scrimBase = MaterialTheme.colorScheme.scrim
        val scrimColor = remember(scrimBase) { scrimBase.copy(alpha = 0.68f) }
        val ringBaseColor = MaterialTheme.colorScheme.primary
        val ringStrokeColor = remember(ringBaseColor) { ringBaseColor.copy(alpha = 0.92f) }
        val ringGlowColor = remember(ringBaseColor) { ringBaseColor.copy(alpha = 0.34f) }
        val ringStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }
        val ringGlowStroke = remember(density) { Stroke(width = with(density) { 6.dp.toPx() }) }
        val cutoutCornerRadius = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    overlayRootOffset = coords.positionInRoot()
                }
                .testTag("spotlight_tutorial_overlay")
        ) {
            // Scrim with EvenOdd rounded-rect cutout & tap pass-through/dismiss hit-testing
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(targetBoundsInRoot, paddingPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val up = waitForUpOrCancellation()
                            if (up != null) {
                                up.consume()
                                val targetRect = currentExpandedRect
                                if (targetRect != null && targetRect.contains(up.position)) {
                                    currentOnTargetClick()
                                } else {
                                    currentOnDismiss()
                                }
                            }
                        }
                    }
            ) {
                scrimPath.reset()
                scrimPath.fillType = PathFillType.EvenOdd
                scrimPath.addRect(Rect(0f, 0f, size.width, size.height))
                if (expandedRect != null) {
                    scrimPath.addRoundRect(
                        RoundRect(
                            left = expandedRect.left,
                            top = expandedRect.top,
                            right = expandedRect.right,
                            bottom = expandedRect.bottom,
                            radiusX = cornerPx,
                            radiusY = cornerPx
                        )
                    )
                }
                drawPath(path = scrimPath, color = scrimColor)

                if (expandedRect != null) {
                    drawRoundRect(
                        color = ringGlowColor,
                        topLeft = expandedRect.topLeft,
                        size = expandedRect.size,
                        cornerRadius = cutoutCornerRadius,
                        style = ringGlowStroke
                    )
                    drawRoundRect(
                        color = ringStrokeColor,
                        topLeft = expandedRect.topLeft,
                        size = expandedRect.size,
                        cornerRadius = cutoutCornerRadius,
                        style = ringStroke
                    )
                }
            }

            // Positioned M3 Tooltip / Callout Surface (above/below target, or centered if targetBoundsInRoot == null)
            Layout(
                content = {
                    Surface(
                        shape = DapterShapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .pointerInput(Unit) {
                                // Absorb background taps on callout card itself without dismissing
                                detectTapGestures { }
                            }
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = currentOnDismiss,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("spotlight_dismiss_btn")
                                ) {
                                    Text(
                                        text = "Понятно",
                                        style = MaterialTheme.typography.labelLargeEmphasized
                                    )
                                }
                            }
                        }
                    }
                }
            ) { measurables, constraints ->
                val marginPx = calloutMarginPx.roundToInt()
                val gapPx = calloutGapPx.roundToInt()
                val containerWidth = if (constraints.hasBoundedWidth) {
                    constraints.maxWidth
                } else {
                    with(density) { 360.dp.roundToPx() }
                }
                val containerHeight = if (constraints.hasBoundedHeight) {
                    constraints.maxHeight
                } else {
                    with(density) { 640.dp.roundToPx() }
                }

                val maxCalloutWidth = (containerWidth - marginPx * 2).coerceAtLeast(1)
                val placeable = measurables.first().measure(
                    constraints.copy(
                        minWidth = 0,
                        minHeight = 0,
                        maxWidth = maxCalloutWidth
                    )
                )

                layout(containerWidth, containerHeight) {
                    val rect = expandedRect
                    if (rect == null) {
                        val x = ((containerWidth - placeable.width) / 2).coerceAtLeast(0)
                        val y = ((containerHeight - placeable.height) / 2).coerceAtLeast(0)
                        placeable.placeRelative(x, y)
                    } else {
                        val spaceAbove = rect.top
                        val spaceBelow = containerHeight - rect.bottom
                        val placeBelow = spaceBelow >= placeable.height + gapPx + marginPx ||
                            spaceBelow >= spaceAbove

                        val rawX = (rect.center.x - placeable.width / 2f).roundToInt()
                        val maxX = (containerWidth - placeable.width - marginPx).coerceAtLeast(marginPx)
                        val x = rawX.coerceIn(marginPx, maxX)

                        val rawY = if (placeBelow) {
                            (rect.bottom + gapPx).roundToInt()
                        } else {
                            (rect.top - gapPx - placeable.height).roundToInt()
                        }
                        val maxY = (containerHeight - placeable.height - marginPx).coerceAtLeast(marginPx)
                        val y = rawY.coerceIn(marginPx, maxY)
                        placeable.placeRelative(x, y)
                    }
                }
            }
        }
    }
}
