package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.ui.theme.M3ExpressiveShapes
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive Morphing Loading Indicator.
 *
 * Implements the new M3 Expressive loading specification:
 * - Fluidly morphs between rounded geometric shapes (Squircle, Clover, Circle, Diamond)
 * - Sweeping rotating gradient aura (Primary -> Tertiary -> Secondary)
 * - Concentric breathing core with soft spring pulse
 * - Orbiting micro-particles for enhanced depth
 */
@Composable
fun M3ExpressiveMorphLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary
) {
    val transition = rememberInfiniteTransition(label = "m3_morph_loader")

    // Smooth continuous rotation
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Breathing scale oscillation
    val scale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    // Shape morphing corner radius factor (Circle <-> Squircle <-> Soft Diamond)
    val morphPercent by transition.animateFloat(
        initialValue = 48f,
        targetValue = 26f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "morphPercent"
    )

    // Orbiting satellite angle
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .testTag("m3_expressive_morph_loading_indicator"),
        contentAlignment = Alignment.Center
    ) {
        // Outer rotating sweep gradient border
        val sweepBrush = Brush.sweepGradient(
            listOf(
                primaryColor,
                tertiaryColor,
                secondaryColor,
                primaryColor.copy(alpha = 0.15f),
                primaryColor
            )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation)
                .border(
                    width = 2.5.dp,
                    brush = sweepBrush,
                    shape = RoundedCornerShape(percent = morphPercent.toInt())
                )
        )

        // Inner breathing core container
        val innerSize = size * 0.65f
        Box(
            modifier = Modifier
                .size(innerSize)
                .rotate(-rotation * 0.5f)
                .clip(RoundedCornerShape(percent = (74 - morphPercent).toInt()))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(innerSize * 0.55f)
            )
        }

        // Orbiting satellite dot 1
        val rad1 = Math.toRadians(orbitAngle.toDouble())
        val orbitR = (size.value * 0.46f)
        val satX = (orbitR * cos(rad1)).dp
        val satY = (orbitR * sin(rad1)).dp

        Box(
            modifier = Modifier
                .offset(x = satX, y = satY)
                .size(6.dp)
                .clip(CircleShape)
                .background(tertiaryColor)
        )

        // Orbiting satellite dot 2 (opposite phase)
        val rad2 = Math.toRadians((orbitAngle + 180f).toDouble())
        val satX2 = (orbitR * cos(rad2)).dp
        val satY2 = (orbitR * sin(rad2)).dp

        Box(
            modifier = Modifier
                .offset(x = satX2, y = satY2)
                .size(4.5.dp)
                .clip(CircleShape)
                .background(primaryColor)
        )
    }
}

/**
 * Material 3 Expressive Linear Wave Loading Indicator.
 *
 * Replaces the plain flat bar with an organic, multi-segment gliding wave.
 * Glides smoothly across a rounded capsule track with gradient luminescence.
 */
@Composable
fun M3ExpressiveWaveLoadingIndicator(
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    wavePrimaryColor: Color = MaterialTheme.colorScheme.primary,
    waveTertiaryColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val transition = rememberInfiniteTransition(label = "m3_wave_loader")

    // Phase 1 wave: Main gliding segment
    val waveOffsetFraction by transition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveOffset"
    )

    // Phase 2 wave: Trailing secondary pulse
    val wave2OffsetFraction by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2Offset"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
            .testTag("m3_expressive_wave_loading_indicator")
    ) {
        val fullWidthPx = constraints.maxWidth.toFloat()
        if (fullWidthPx > 0) {
            val waveWidth = fullWidthPx * 0.38f
            val wave2Width = fullWidthPx * 0.24f

            val waveX = (fullWidthPx * waveOffsetFraction)
            val wave2X = (fullWidthPx * wave2OffsetFraction)

            // Trailing wave
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(x = (wave2X / fullWidthPx * maxWidth.value).dp)
                    .width((wave2Width / fullWidthPx * maxWidth.value).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                waveTertiaryColor.copy(alpha = 0.3f),
                                waveTertiaryColor,
                                waveTertiaryColor.copy(alpha = 0.5f)
                            )
                        )
                    )
            )

            // Primary leading wave
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(x = (waveX / fullWidthPx * maxWidth.value).dp)
                    .width((waveWidth / fullWidthPx * maxWidth.value).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                wavePrimaryColor.copy(alpha = 0.4f),
                                wavePrimaryColor,
                                waveTertiaryColor
                            )
                        )
                    )
            )
        }
    }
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
    val transition = rememberInfiniteTransition(label = "m3_mini_dots")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Row(
        modifier = modifier.testTag("m3_mini_loading_indicator"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0..2) {
            val dotPhase = phase + i * (Math.PI.toFloat() * 2f / 3f)
            val verticalOffset = (sin(dotPhase.toDouble()) * 3.0).dp
            val scale = (0.75f + 0.35f * ((sin(dotPhase.toDouble()) + 1.0) / 2.0)).toFloat()
            val alpha = (0.5f + 0.5f * ((sin(dotPhase.toDouble()) + 1.0) / 2.0)).toFloat()

            Box(
                modifier = Modifier
                    .offset(y = verticalOffset)
                    .size(dotSize)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = alpha))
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
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220)),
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
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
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
 * Houses the M3ExpressiveMorphLoadingIndicator with orbiting particles, live status title,
 * and the M3ExpressiveWaveLoadingIndicator at the bottom.
 */
@Composable
fun M3ExpressiveLoadingOverlay(
    title: String = "Обработка выписки...",
    subtitle: String? = "Классификация категорий и дедупликация",
    visible: Boolean = true,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.88f, animationSpec = tween(250)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.88f, animationSpec = tween(200)),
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
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 10.dp,
                shadowElevation = 24.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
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
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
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
