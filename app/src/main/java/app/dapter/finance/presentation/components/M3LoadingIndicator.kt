package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.DialogShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlin.math.sin

/**
 * Material 3 Expressive Morphing Loading Indicator backed by official M3 `1.5.0`
 * [ContainedLoadingIndicator] and [LoadingIndicatorDefaults.IndeterminateIndicatorPolygons].
 *
 * When system animators are disabled, delegates to the determinate [ContainedLoadingIndicator]
 * overload so Compose test synchronization (`waitForIdle()`) settles immediately.
 */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3ExpressiveMorphLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val indicatorModifier = modifier
        .size(size)
        .testTag("m3_expressive_morph_loading_indicator")
    val containerColor = MaterialTheme.colorScheme.primaryContainer

    if (animatorsEnabled) {
        ContainedLoadingIndicator(
            modifier = indicatorModifier,
            containerColor = containerColor,
            indicatorColor = primaryColor,
            polygons = LoadingIndicatorDefaults.IndeterminateIndicatorPolygons
        )
    } else {
        ContainedLoadingIndicator(
            progress = { 0.42f },
            modifier = indicatorModifier,
            containerColor = containerColor,
            indicatorColor = primaryColor,
            polygons = LoadingIndicatorDefaults.DeterminateIndicatorPolygons
        )
    }
}

/**
 * Material 3 Expressive Linear Wave Loading Indicator backed by official M3 `1.5.0`
 * [LinearWavyProgressIndicator].
 *
 * Routes to a static determinate wave when system animators are disabled to prevent
 * `waitForIdle()` stalls under reduced motion.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun M3ExpressiveWaveLoadingIndicator(
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    wavePrimaryColor: Color = MaterialTheme.colorScheme.primary,
    waveTertiaryColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val waveModifier = modifier
        .fillMaxWidth()
        .heightIn(min = height)
        .testTag("m3_expressive_wave_loading_indicator")

    if (animatorsEnabled) {
        LinearWavyProgressIndicator(
            modifier = waveModifier,
            color = wavePrimaryColor,
            trackColor = trackColor
        )
    } else {
        LinearWavyProgressIndicator(
            progress = { 0.45f },
            modifier = waveModifier,
            color = wavePrimaryColor,
            trackColor = trackColor
        )
    }
}

/**
 * Determinate Material 3 Expressive [LinearWavyProgressIndicator] wrapper for budget/goal cards.
 */
@Composable
fun M3LinearWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    LinearWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor
    )
}

/**
 * Determinate Material 3 Expressive [CircularWavyProgressIndicator] wrapper for ring progress cards.
 */
@Composable
fun M3CircularWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    CircularWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor
    )
}

/**
 * Material 3 Mini Loading Indicator (3-dot wavy bounce).
 *
 * Ultra-compact loading animation designed specifically for buttons, chips,
 * and small action pills (14dp - 24dp).
 */
@Composable
fun M3MiniLoadingIndicator(
    modifier: Modifier = Modifier,
    dotSize: Dp = 5.dp,
    dotColor: Color = MaterialTheme.colorScheme.primary
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val phaseState: State<Float> = if (animatorsEnabled) {
        val transition = rememberInfiniteTransition(label = "m3_mini_dots")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * Math.PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Row(
        modifier = modifier.testTag("m3_mini_loading_indicator"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0..2) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        val dotPhase = phaseState.value + i * (Math.PI.toFloat() * 2f / 3f)
                        val wave = sin(dotPhase.toDouble())
                        translationY = (wave * 3.dp.toPx()).toFloat()
                        val dotScale = (0.75f + 0.35f * ((wave + 1.0) / 2.0)).toFloat()
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = (0.5f + 0.5f * ((wave + 1.0) / 2.0)).toFloat()
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

/**
 * Material 3 Linear Loading Indicator.
 * Conforms to M3 Expressive loading specification.
 * Directly replaces standard flat linear progress indicators across headers and screen tops.
 */
@Composable
fun M3LinearLoadingIndicator(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fadeSpec),
        exit = fadeOut(fadeSpec),
        modifier = modifier
    ) {
        M3ExpressiveWaveLoadingIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Loading progress" }
        )
    }
}

/**
 * Material 3 Circular Loading Indicator.
 * Displays an expressive morphing indicator with optional contextual label.
 */
@Composable
fun M3CircularLoadingIndicator(
    modifier: Modifier = Modifier,
    label: String? = null,
    size: Dp = 48.dp
) {
    Column(
        modifier = modifier
            .padding(16.dp)
            .semantics { contentDescription = label ?: "Loading" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        M3ExpressiveMorphLoadingIndicator(size = size)

        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Centered modal/card loading overlay with M3 Expressive morphing indicator.
 */
@Composable
fun M3LoadingOverlay(
    label: String = "Loading...",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.38f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = DialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            shadowElevation = 12.dp
        ) {
            M3CircularLoadingIndicator(
                label = label,
                modifier = Modifier.padding(28.dp),
                size = 56.dp
            )
        }
    }
}

/**
 * Material 3 Expressive Loading Overlay.
 *
 * Full modal dialog used for heavy background tasks (bank statement parsing, database importing).
 * Houses [M3ExpressiveMorphLoadingIndicator], live status title, and [M3ExpressiveWaveLoadingIndicator].
 */
@Composable
fun M3ExpressiveLoadingOverlay(
    title: String = "Обработка выписки...",
    subtitle: String? = "Классификация категорий и дедупликация",
    visible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val scaleEnterSpec = ExpressiveMotionTokens.defaultSpatial<Float>()
    val scaleExitSpec = ExpressiveMotionTokens.fastEffects<Float>()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fadeSpec) + scaleIn(initialScale = 0.88f, animationSpec = scaleEnterSpec),
        exit = fadeOut(fadeSpec) + scaleOut(targetScale = 0.88f, animationSpec = scaleExitSpec),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f))
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLargeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 10.dp,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .widthIn(max = 340.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    M3ExpressiveMorphLoadingIndicator(size = 72.dp)

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    M3ExpressiveWaveLoadingIndicator(
                        height = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
