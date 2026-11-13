package com.example.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalGlassmorphismEnabled = compositionLocalOf { true }

fun Modifier.dapterHazeSource(hazeState: HazeState? = null): Modifier = composed {
    val activeState = hazeState ?: LocalHazeState.current
    val enabled = LocalGlassmorphismEnabled.current
    if (enabled && activeState != null) {
        this.hazeSource(state = activeState)
    } else {
        this
    }
}

@Composable
fun Modifier.dapterGlass(
    shape: Shape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    tintAlpha: Float = 0.72f,
    blurRadius: Dp = 20.dp,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    borderWidth: Dp = 1.dp,
    hazeState: HazeState? = LocalHazeState.current,
    enabled: Boolean = LocalGlassmorphismEnabled.current
): Modifier {
    return if (enabled && hazeState != null) {
        this
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = containerColor,
                    tint = HazeTint(containerColor.copy(alpha = tintAlpha)),
                    blurRadius = blurRadius,
                    noiseFactor = 0.04f
                )
            )
            .border(width = borderWidth, color = borderColor, shape = shape)
    } else {
        this
            .background(color = containerColor.copy(alpha = 0.96f), shape = shape)
            .border(width = borderWidth, color = borderColor, shape = shape)
    }
}
