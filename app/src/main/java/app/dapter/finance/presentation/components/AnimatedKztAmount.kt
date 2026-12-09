package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.GoogleSansFlexRoundedFontFamily
import app.dapter.finance.ui.theme.tabularMoney
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Step-based auto-sizing for financial numerals so large balances never ellipsize unexpectedly.
 * Respects a 14.sp minimum floor (unless the base style is already smaller).
 */
fun computeStepAutoSizeFontSize(
    baseSizeSp: Float,
    textLength: Int,
    minSizeSp: Float = 14f
): Float {
    val effectiveMin = minSizeSp.coerceAtMost(baseSizeSp)
    val reduction = when {
        textLength <= 10 -> 0f
        textLength <= 12 -> 2f
        textLength <= 14 -> 4f
        textLength <= 17 -> 6f
        textLength <= 20 -> 8f
        else -> 10f
    }
    return (baseSizeSp - reduction).coerceAtLeast(effectiveMin)
}

/**
 * Continuous critically-damped financial counter (`AnimatedKztAmount`) that smoothly interpolates
 * numeric balance and transaction amounts when values change (zero overshoot), snaps cleanly when
 * system animators are disabled, and masks immediately (`•••• ₸`) when [LocalPrivacyModeEnabled]
 * is active.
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
    val isPrivacyHidden = LocalPrivacyModeEnabled.current
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val safeAmount = if (amount.isFinite()) amount else 0.0
    val animatable = remember { Animatable(safeAmount.toFloat()) }
    var previousTarget by remember { mutableDoubleStateOf(safeAmount) }
    val settleSpec = ExpressiveMotionTokens.defaultEffects<Float>()

    LaunchedEffect(safeAmount, isPrivacyHidden, animatorsEnabled) {
        if (isPrivacyHidden || !animatorsEnabled) {
            previousTarget = safeAmount
            animatable.snapTo(safeAmount.toFloat())
        } else if (abs(safeAmount - previousTarget) > 0.5) {
            previousTarget = safeAmount
            animatable.animateTo(
                targetValue = safeAmount.toFloat(),
                animationSpec = settleSpec
            )
        } else {
            previousTarget = safeAmount
            animatable.snapTo(safeAmount.toFloat())
        }
    }

    val formatted = if (isPrivacyHidden) {
        "$prefix•••• ₸$suffix"
    } else {
        val currentVal = animatable.value.toDouble()
        // Snap to exact Double target once settled (or within 1 KZT) so final readout is 100% exact
        val isSettled = previousTarget == safeAmount && !animatable.isRunning
        val displayVal = if (isSettled || abs(currentVal - safeAmount) < 1.0) {
            safeAmount
        } else {
            currentVal.roundToLong().toDouble()
        }
        "$prefix${formatKzt(displayVal)}$suffix"
    }

    val numericFontFamily = if (style.fontFamily == GoogleSansFlexRoundedFontFamily) {
        GoogleSansFlexFontFamily
    } else {
        style.fontFamily
    }
    val resolvedStyle = if (style.fontSize != TextUnit.Unspecified) {
        val baseSp = style.fontSize.value
        val scaledSp = computeStepAutoSizeFontSize(baseSp, formatted.length, minSizeSp = 14f)
        val scaledLineHeight = if (style.lineHeight != TextUnit.Unspecified && baseSp > 0f) {
            (style.lineHeight.value * (scaledSp / baseSp)).sp
        } else {
            style.lineHeight
        }
        style.copy(
            fontFamily = numericFontFamily,
            fontSize = scaledSp.sp,
            lineHeight = scaledLineHeight
        ).tabularMoney()
    } else {
        style.copy(fontFamily = numericFontFamily).tabularMoney()
    }

    Text(
        text = formatted,
        style = resolvedStyle,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Directional vertical rolling counter badge (`AnimatedCounterBadge`) for transaction counts,
 * filter counts, and percentage pills. Uses [ExpressiveMotionTokens.fastSpatial] entrance and
 * [ExpressiveMotionTokens.fastEffects] critically-damped zero-overshoot exit with `tnum` tabular figures.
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
    val enterSlideSpec = ExpressiveMotionTokens.fastSpatial<IntOffset>()
    val enterFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val exitSlideSpec = ExpressiveMotionTokens.fastEffects<IntOffset>()
    val exitFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val tabularStyle = style.tabularMoney()

    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val movingUp = targetState > initialState
            val dir = if (movingUp) 1 else -1
            (slideInVertically(
                animationSpec = enterSlideSpec,
                initialOffsetY = { fullHeight -> (fullHeight * 0.7f * dir).toInt() }
            ) + fadeIn(enterFadeSpec))
                .togetherWith(
                    slideOutVertically(
                        animationSpec = exitSlideSpec,
                        targetOffsetY = { fullHeight -> (-fullHeight * 0.7f * dir).toInt() }
                    ) + fadeOut(exitFadeSpec)
                )
        },
        label = "animated_counter_badge"
    ) { targetCount ->
        Text(
            text = "$prefix$targetCount$suffix",
            style = tabularStyle,
            color = color,
            maxLines = 1,
            modifier = modifier
        )
    }
}
