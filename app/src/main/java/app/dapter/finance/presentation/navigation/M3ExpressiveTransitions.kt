package app.dapter.finance.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens

/**
 * Material 3 Expressive screen transition specifications for Dapter navigation.
 *
 * Implements:
 * - Direction-aware lateral peer tab transitions (Home ↔ Activity ↔ Analytics ↔ Budgets)
 *   backed by Material 3 [MotionScheme.expressive] spatial & effects springs.
 * - Hierarchical forward/backward drill-down transitions (Settings, Categories, Banks, Debts, etc.).
 * - Full-screen modal sheet transitions (AddTransaction, MonthlyRecap).
 * - Dynamic reduced-motion determinism via [ExpressiveMotionTokens.areSystemAnimatorsEnabled].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object M3ExpressiveTransitions {

    private val expressiveMotionScheme = MotionScheme.expressive()

    /**
     * Lateral peer tab enter transition (`direction` = +1 when moving right, -1 when moving left).
     */
    fun peerTabEnter(direction: Int): EnterTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return EnterTransition.None
        val sign = if (direction >= 0) 1 else -1
        return slideInHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            initialOffsetX = { fullWidth -> (fullWidth * 0.22f * sign).toInt() }
        ) + fadeIn(
            animationSpec = expressiveMotionScheme.defaultEffectsSpec()
        ) + scaleIn(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            initialScale = 0.96f
        )
    }

    /**
     * Lateral peer tab exit transition (`direction` = +1 when moving right, -1 when moving left).
     */
    fun peerTabExit(direction: Int): ExitTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return ExitTransition.None
        val sign = if (direction >= 0) 1 else -1
        return slideOutHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            targetOffsetX = { fullWidth -> (-fullWidth * 0.22f * sign).toInt() }
        ) + fadeOut(
            animationSpec = expressiveMotionScheme.fastEffectsSpec()
        ) + scaleOut(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            targetScale = 0.96f
        )
    }

    /**
     * Hierarchical forward drill-down enter transition (e.g., Dashboard -> Settings -> Categories).
     */
    fun hierarchicalEnter(): EnterTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return EnterTransition.None
        return slideInHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            initialOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() }
        ) + fadeIn(
            animationSpec = expressiveMotionScheme.defaultEffectsSpec()
        ) + scaleIn(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            initialScale = 0.94f
        )
    }

    /**
     * Hierarchical forward drill-down exit transition for the backgrounded parent screen.
     */
    fun hierarchicalExit(): ExitTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return ExitTransition.None
        return slideOutHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            targetOffsetX = { fullWidth -> (-fullWidth * 0.15f).toInt() }
        ) + fadeOut(
            animationSpec = expressiveMotionScheme.fastEffectsSpec()
        ) + scaleOut(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            targetScale = 0.95f
        )
    }

    /**
     * Hierarchical pop/back enter transition (restoring parent screen during Predictive Back or back press).
     */
    fun hierarchicalPopEnter(): EnterTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return EnterTransition.None
        return slideInHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            initialOffsetX = { fullWidth -> (-fullWidth * 0.15f).toInt() }
        ) + fadeIn(
            animationSpec = expressiveMotionScheme.defaultEffectsSpec()
        ) + scaleIn(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            initialScale = 0.95f
        )
    }

    /**
     * Hierarchical pop/back exit transition (dismissing child screen during Predictive Back or back press).
     */
    fun hierarchicalPopExit(): ExitTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return ExitTransition.None
        return slideOutHorizontally(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            targetOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() }
        ) + fadeOut(
            animationSpec = expressiveMotionScheme.fastEffectsSpec()
        ) + scaleOut(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            targetScale = 0.92f
        )
    }

    /**
     * Full-screen modal enter transition (e.g., AddTransaction).
     */
    fun modalEnter(): EnterTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return EnterTransition.None
        return slideInVertically(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            initialOffsetY = { fullHeight -> (fullHeight * 0.28f).toInt() }
        ) + fadeIn(
            animationSpec = expressiveMotionScheme.defaultEffectsSpec()
        ) + scaleIn(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            initialScale = 0.93f
        )
    }

    /**
     * Full-screen modal exit transition.
     */
    fun modalExit(): ExitTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return ExitTransition.None
        return slideOutVertically(
            animationSpec = expressiveMotionScheme.defaultSpatialSpec(),
            targetOffsetY = { fullHeight -> (fullHeight * 0.28f).toInt() }
        ) + fadeOut(
            animationSpec = expressiveMotionScheme.fastEffectsSpec()
        ) + scaleOut(
            animationSpec = expressiveMotionScheme.fastSpatialSpec(),
            targetScale = 0.93f
        )
    }

    /**
     * Resolves the appropriate [EnterTransition] between two routes in a `NavHost` or `AnimatedContent`.
     */
    fun resolveEnterTransition(fromRoute: String?, toRoute: String?): EnterTransition {
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return EnterTransition.None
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
        if (!ExpressiveMotionTokens.areSystemAnimatorsEnabled()) return ExitTransition.None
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
