package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Continuous spring-damped financial counter (`AnimatedKztAmount`) that smoothly interpolates
 * numeric balance and transaction amounts when values change, while immediately rendering the
 * initial value on first composition (preventing UI test race conditions).
 */
@Composable
fun AnimatedKztAmount(
    amount: Double,
    style: TextStyle,
    color: Color = Color.Unspecified,
    prefix: String = "",
    suffix: String = "",
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val animatable = remember { Animatable(amount.toFloat()) }
    var previousTarget by remember { mutableDoubleStateOf(amount) }

    LaunchedEffect(amount) {
        if (abs(amount - previousTarget) > 0.5) {
            previousTarget = amount
            animatable.animateTo(
                targetValue = amount.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            animatable.snapTo(amount.toFloat())
        }
    }

    val currentVal = animatable.value.toDouble()
    // Snap to exact target when within 1 KZT so final readout is 100% exact
    val displayVal = if (abs(currentVal - amount) < 1.0) amount else currentVal.roundToLong().toDouble()
    val formatted = "$prefix${formatKzt(displayVal)}$suffix"

    Text(
        text = formatted,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Directional vertical rolling counter badge (`AnimatedCounterBadge`) for transaction counts,
 * filter counts, and percentage pills.
 */
@Composable
fun AnimatedCounterBadge(
    count: Int,
    style: TextStyle,
    color: Color = Color.Unspecified,
    prefix: String = "",
    suffix: String = "",
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val movingUp = targetState > initialState
            val dir = if (movingUp) 1 else -1
            (slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                initialOffsetY = { fullHeight -> (fullHeight * 0.7f * dir).toInt() }
            ) + fadeIn(tween(150)))
                .togetherWith(
                    slideOutVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        targetOffsetY = { fullHeight -> (-fullHeight * 0.7f * dir).toInt() }
                    ) + fadeOut(tween(120))
                )
        },
        label = "animated_counter_badge"
    ) { targetCount ->
        Text(
            text = "$prefix$targetCount$suffix",
            style = style,
            color = color,
            maxLines = 1,
            modifier = modifier
        )
    }
}
