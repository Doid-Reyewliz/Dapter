package app.dapter.finance.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import app.dapter.finance.presentation.components.MaterialMotionTokens

/**
 * Material 3 Expressive screen transition specifications for Dapter navigation.
 *
 * Implements:
 * - Direction-aware lateral peer tab transitions (Home ↔ Activity ↔ Analytics ↔ Budgets)
 *   using bouncy M3 Expressive spring physics (`dampingRatio = 0.78f`, `stiffness = 380f`).
 * - Hierarchical forward/backward drill-down transitions (Settings, Categories, Banks, Debts, etc.).
 * - Full-screen modal sheet transitions (AddTransaction).
 * - Seamless Predictive Back compatibility with Jetpack Compose Navigation 2.8+ `SeekableTransitionState`.
 */
object M3ExpressiveTransitions {

    private val spatialSpringIntOffset = spring<IntOffset>(
        dampingRatio = 0.80f,
        stiffness = 380f,
        visibilityThreshold = IntOffset(1, 1)
    )

    private val spatialSpringFloat = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 400f
    )

    /**
     * Lateral peer tab enter transition (`direction` = +1 when moving right, -1 when moving left).
     */
    fun peerTabEnter(direction: Int): EnterTransition {
        val sign = if (direction >= 0) 1 else -1
        return slideInHorizontally(
            animationSpec = spatialSpringIntOffset,
            initialOffsetX = { fullWidth -> (fullWidth * 0.22f * sign).toInt() }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = spatialSpringFloat,
            initialScale = 0.96f
        )
    }

    /**
     * Lateral peer tab exit transition (`direction` = +1 when moving right, -1 when moving left).
     */
    fun peerTabExit(direction: Int): ExitTransition {
        val sign = if (direction >= 0) 1 else -1
        return slideOutHorizontally(
            animationSpec = spatialSpringIntOffset,
            targetOffsetX = { fullWidth -> (-fullWidth * 0.22f * sign).toInt() }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 160, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing)
        ) + scaleOut(
            animationSpec = spatialSpringFloat,
            targetScale = 0.96f
        )
    }

    /**
     * Hierarchical forward drill-down enter transition (e.g., Dashboard -> Settings -> Categories).
     */
    fun hierarchicalEnter(): EnterTransition {
        return slideInHorizontally(
            animationSpec = spatialSpringIntOffset,
            initialOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 240, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = spatialSpringFloat,
            initialScale = 0.94f
        )
    }

    /**
     * Hierarchical forward drill-down exit transition for the backgrounded parent screen.
     */
    fun hierarchicalExit(): ExitTransition {
        return slideOutHorizontally(
            animationSpec = spatialSpringIntOffset,
            targetOffsetX = { fullWidth -> (-fullWidth * 0.15f).toInt() }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 180, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing)
        ) + scaleOut(
            animationSpec = spatialSpringFloat,
            targetScale = 0.95f
        )
    }

    /**
     * Hierarchical pop/back enter transition (restoring parent screen during Predictive Back or back press).
     */
    fun hierarchicalPopEnter(): EnterTransition {
        return slideInHorizontally(
            animationSpec = spatialSpringIntOffset,
            initialOffsetX = { fullWidth -> (-fullWidth * 0.15f).toInt() }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = spatialSpringFloat,
            initialScale = 0.95f
        )
    }

    /**
     * Hierarchical pop/back exit transition (dismissing child screen during Predictive Back or back press).
     */
    fun hierarchicalPopExit(): ExitTransition {
        return slideOutHorizontally(
            animationSpec = spatialSpringIntOffset,
            targetOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 190, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing)
        ) + scaleOut(
            animationSpec = spatialSpringFloat,
            targetScale = 0.92f
        )
    }

    /**
     * Full-screen modal enter transition (e.g., AddTransaction).
     */
    fun modalEnter(): EnterTransition {
        return slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = IntOffset(1, 1)
            ),
            initialOffsetY = { fullHeight -> (fullHeight * 0.28f).toInt() }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)
        ) + scaleIn(
            animationSpec = spatialSpringFloat,
            initialScale = 0.93f
        )
    }

    /**
     * Full-screen modal exit transition.
     */
    fun modalExit(): ExitTransition {
        return slideOutVertically(
            animationSpec = spatialSpringIntOffset,
            targetOffsetY = { fullHeight -> (fullHeight * 0.28f).toInt() }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 180, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing)
        ) + scaleOut(
            animationSpec = spatialSpringFloat,
            targetScale = 0.93f
        )
    }

    /**
     * Resolves the appropriate [EnterTransition] between two routes in a `NavHost` or `AnimatedContent`.
     */
    fun resolveEnterTransition(fromRoute: String?, toRoute: String?): EnterTransition {
        return when {
            NavRoutes.isModal(toRoute) -> modalEnter()
            NavRoutes.isPeerTab(fromRoute) && NavRoutes.isPeerTab(toRoute) -> {
                val dir = NavRoutes.getPeerDirection(fromRoute, toRoute)
                peerTabEnter(if (dir == 0) 1 else dir)
            }
            NavRoutes.isHierarchical(fromRoute) && NavRoutes.isPeerTab(toRoute) -> hierarchicalPopEnter()
            NavRoutes.isModal(fromRoute) -> hierarchicalPopEnter()
            else -> hierarchicalEnter()
        }
    }

    /**
     * Resolves the appropriate [ExitTransition] between two routes in a `NavHost` or `AnimatedContent`.
     */
    fun resolveExitTransition(fromRoute: String?, toRoute: String?): ExitTransition {
        return when {
            NavRoutes.isModal(fromRoute) -> modalExit()
            NavRoutes.isPeerTab(fromRoute) && NavRoutes.isPeerTab(toRoute) -> {
                val dir = NavRoutes.getPeerDirection(fromRoute, toRoute)
                peerTabExit(if (dir == 0) 1 else dir)
            }
            NavRoutes.isHierarchical(fromRoute) && NavRoutes.isPeerTab(toRoute) -> hierarchicalPopExit()
            else -> hierarchicalExit()
        }
    }
}
