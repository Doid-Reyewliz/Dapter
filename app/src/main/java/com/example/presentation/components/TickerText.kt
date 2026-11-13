package com.example.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AnimatedCurrencyText(
    amount: Double,
    currencySymbol: String = "₸",
    prefix: String = "",
    suffix: String = "",
    decimals: Int = 0,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    var previousAmount by remember { mutableDoubleStateOf(amount) }
    val isIncreasing = amount >= previousAmount
    LaunchedEffect(amount) {
        previousAmount = amount
    }

    val formatted = remember(amount, decimals, currencySymbol, prefix, suffix) {
        val fmt = NumberFormat.getNumberInstance(Locale("ru", "RU")).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        val numStr = fmt.format(amount)
        if (currencySymbol.isNotEmpty()) "$prefix$numStr $currencySymbol$suffix" else "$prefix$numStr$suffix"
    }

    AnimatedContent(
        targetState = formatted to isIncreasing,
        contentKey = { it.first },
        transitionSpec = {
            tickerTransition(ascending = targetState.second)
        },
        modifier = modifier,
        label = "currency_ticker"
    ) { (text, _) ->
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            fontSize = fontSize,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
fun AnimatedCounterText(
    value: Int,
    prefix: String = "",
    suffix: String = "",
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            tickerTransition(ascending = targetState >= initialState)
        },
        modifier = modifier,
        label = "int_ticker"
    ) { target ->
        Text(
            text = "$prefix$target$suffix",
            style = style,
            color = color,
            fontWeight = fontWeight,
            fontSize = fontSize,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun tickerTransition(ascending: Boolean): ContentTransform {
    val duration = 320
    val enter = if (ascending) {
        slideInVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> height / 2 } +
            fadeIn(animationSpec = tween(duration))
    } else {
        slideInVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> -height / 2 } +
            fadeIn(animationSpec = tween(duration))
    }
    val exit = if (ascending) {
        slideOutVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> -height / 2 } +
            fadeOut(animationSpec = tween(duration / 2))
    } else {
        slideOutVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> height / 2 } +
            fadeOut(animationSpec = tween(duration / 2))
    }
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        sizeTransform = SizeTransform(clip = false)
    )
}
