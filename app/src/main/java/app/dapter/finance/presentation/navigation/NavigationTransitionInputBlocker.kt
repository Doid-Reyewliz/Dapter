package app.dapter.finance.presentation.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/**
 * Provides the nearest active [AnimatedVisibilityScope] from top-level navigation transitions
 * so child screens can opt into shared-element or shared-bounds animations without plumbing
 * scope arguments through intermediate hosts.
 */
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Provides the nearest active [SharedTransitionScope] from a parent `SharedTransitionLayout`
 * without propagating experimental shared-transition parameter types to public screen/card signatures.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Returns `true` when pointer input should be blocked to prevent phantom taps or double-clicks:
 * either the host lifecycle is below [Lifecycle.State.RESUMED] (e.g., mid-pause/stop/transition)
 * or an active navigation/container transition is still running.
 */
fun shouldBlockNavigationInput(
    lifecycleState: Lifecycle.State,
    isTransitionRunning: Boolean
): Boolean = !lifecycleState.isAtLeast(Lifecycle.State.RESUMED) || isTransitionRunning

/**
 * Consumes all pointer events at [PointerEventPass.Initial] whenever
 * [shouldBlockNavigationInput] evaluates to `true`, eliminating phantom clicks while
 * navigation transitions are running or the lifecycle is not yet [Lifecycle.State.RESUMED].
 */
@Composable
fun Modifier.navigationTransitionInputBlocker(
    isTransitionRunning: Boolean = false
): Modifier {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val shouldBlock = shouldBlockNavigationInput(
        lifecycleState = lifecycleState,
        isTransitionRunning = isTransitionRunning
    )
    val currentShouldBlock by rememberUpdatedState(shouldBlock)

    return this.pointerInput(shouldBlock) {
        if (!currentShouldBlock) return@pointerInput
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (currentShouldBlock) {
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }
}
