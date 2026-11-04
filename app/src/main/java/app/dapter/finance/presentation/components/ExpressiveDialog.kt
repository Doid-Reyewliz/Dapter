package app.dapter.finance.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Wraps dialog or sheet content in a Material 3 Expressive spring-physics entrance
 * (`scale` from 0.90f -> 1.0f with natural under-damped bounce + alpha fade).
 */
@Composable
fun ExpressiveDialogEntrance(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            val scale = 0.90f + (0.10f * p)
            scaleX = scale
            scaleY = scale
            alpha = p.coerceIn(0f, 1f)
        }
    ) {
        content()
    }
}
