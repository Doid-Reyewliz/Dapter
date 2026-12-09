package app.dapter.finance.presentation.navigation

import app.dapter.finance.presentation.viewmodel.NavTab
import java.util.Locale

/**
 * Standardized navigation routes and destination catalog for Dapter Material 3 Expressive Navigation.
 *
 * Encapsulates:
 * - Route key definitions and bidirectional mappings with [NavTab].
 * - Tab ordering and indexing for lateral peer tab directional slide transitions.
 * - Screen archetype classification: Primary Tabs, Modal Screens, and Hierarchical Subscreens.
 * - Floating bottom navigation bar visibility policy.
 */
sealed class NavRoutes(
    val route: String,
    val tab: NavTab? = null,
    val isPrimaryTab: Boolean = false,
    val tabIndex: Int? = null,
    val showsBottomBar: Boolean = false,
    val isModal: Boolean = false,
    val isHierarchical: Boolean = false
) {
    // -------------------------------------------------------------------------
    // 1. Primary Bottom Navigation Tabs (Ordered Peer Index 0..3)
    // -------------------------------------------------------------------------

    data object Home : NavRoutes(
        route = ROUTE_HOME,
        tab = NavTab.DASHBOARD,
        isPrimaryTab = true,
        tabIndex = 0,
        showsBottomBar = true
    )

    data object Transactions : NavRoutes(
        route = ROUTE_TRANSACTIONS,
        tab = NavTab.TRANSACTIONS,
        isPrimaryTab = true,
        tabIndex = 1,
        showsBottomBar = true
    )

    data object Analytics : NavRoutes(
        route = ROUTE_ANALYTICS,
        tab = NavTab.ANALYTICS,
        isPrimaryTab = true,
        tabIndex = 2,
        showsBottomBar = true
    )

    data object Budgets : NavRoutes(
        route = ROUTE_BUDGETS,
        tab = NavTab.BUDGETS,
        isPrimaryTab = true,
        tabIndex = 3,
        showsBottomBar = true
    )

    // -------------------------------------------------------------------------
    // 2. Full-Screen Modal & Drill-Down Destinations
    // -------------------------------------------------------------------------

    data object Settings : NavRoutes(
        route = ROUTE_SETTINGS,
        tab = NavTab.SETTINGS,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object AddTransaction : NavRoutes(
        route = ROUTE_ADD_TRANSACTION,
        tab = NavTab.ADD_TRANSACTION,
        showsBottomBar = false,
        isModal = true
    )

    // -------------------------------------------------------------------------
    // 3. Hierarchical Feature Sub-Screens
    // -------------------------------------------------------------------------

    data object Categories : NavRoutes(
        route = ROUTE_CATEGORIES,
        tab = NavTab.CATEGORIES,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object Banks : NavRoutes(
        route = ROUTE_BANKS,
        tab = NavTab.BANKS,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object ParserRules : NavRoutes(
        route = ROUTE_PARSER_RULES,
        tab = NavTab.PARSER_RULES,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object Debts : NavRoutes(
        route = ROUTE_DEBTS,
        tab = NavTab.DEBTS,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object ReceiptScanner : NavRoutes(
        route = ROUTE_RECEIPT_SCANNER,
        tab = NavTab.RECEIPT_SCANNER,
        showsBottomBar = false,
        isHierarchical = true
    )

    data object MonthlyRecap : NavRoutes(
        route = ROUTE_MONTHLY_RECAP,
        tab = NavTab.MONTHLY_RECAP,
        showsBottomBar = false,
        isModal = true
    )

    data object AiChat : NavRoutes(
        route = ROUTE_AI_CHAT,
        tab = NavTab.AI_CHAT,
        showsBottomBar = false,
        isHierarchical = true
    )

    companion object {
        const val ROUTE_HOME = "home"
        const val ROUTE_DASHBOARD = "home"
        const val ROUTE_TRANSACTIONS = "transactions"
        const val ROUTE_ANALYTICS = "analytics"
        const val ROUTE_BUDGETS = "budgets"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_ADD_TRANSACTION = "add_transaction"
        const val ROUTE_CATEGORIES = "categories"
        const val ROUTE_BANKS = "banks"
        const val ROUTE_PARSER_RULES = "parser_rules"
        const val ROUTE_DEBTS = "debts"
        const val ROUTE_RECEIPT_SCANNER = "receipt_scanner"
        const val ROUTE_MONTHLY_RECAP = "monthly_recap"
        const val ROUTE_AI_CHAT = "ai_chat"

        /**
         * Alias for Dashboard destination pointing to Home.
         */
        val Dashboard: NavRoutes get() = Home

        /**
         * Primary peer tabs rendered on the bottom navigation bar.
         */
        val primaryTabs: List<NavRoutes>
            get() = listOf(
                Home,
                Transactions,
                Analytics,
                Budgets
            )

        val primaryTabRoutes: List<String>
            get() = primaryTabs.map { it.route }

        /**
         * Complete list of all destination routes in the app.
         */
        val allRoutes: List<NavRoutes>
            get() = listOf(
                Home,
                Transactions,
                Analytics,
                Budgets,
                Settings,
                AddTransaction,
                Categories,
                Banks,
                ParserRules,
                Debts,
                ReceiptScanner,
                MonthlyRecap,
                AiChat
            )

        /**
         * Resolves a route string (or URL pattern) to its matching [NavRoutes] instance.
         */
        fun fromRoute(route: String?): NavRoutes {
            if (route == null) return Home
            val baseRoute = route.substringBefore("?").lowercase(Locale.ROOT)
            return when (baseRoute) {
                "home", "dashboard" -> Home
                "transactions" -> Transactions
                "analytics", "summary" -> Analytics
                "budgets" -> Budgets
                "settings" -> Settings
                "add_transaction" -> AddTransaction
                "categories" -> Categories
                "banks" -> Banks
                "parser_rules" -> ParserRules
                "debts" -> Debts
                "receipt_scanner" -> ReceiptScanner
                "monthly_recap" -> MonthlyRecap
                "ai_chat" -> AiChat
                else -> Home
            }
        }

        /**
         * Bidirectional converter from legacy [NavTab] enum to [NavRoutes].
         */
        fun fromNavTab(tab: NavTab): NavRoutes = when (tab) {
            NavTab.DASHBOARD -> Home
            NavTab.TRANSACTIONS -> Transactions
            NavTab.SUMMARY, NavTab.ANALYTICS -> Analytics
            NavTab.BUDGETS -> Budgets
            NavTab.SETTINGS -> Settings
            NavTab.ADD_TRANSACTION -> AddTransaction
            NavTab.CATEGORIES -> Categories
            NavTab.BANKS -> Banks
            NavTab.PARSER_RULES -> ParserRules
            NavTab.DEBTS -> Debts
            NavTab.RECEIPT_SCANNER -> ReceiptScanner
            NavTab.MONTHLY_RECAP -> MonthlyRecap
            NavTab.AI_CHAT -> AiChat
        }

        fun toNavTab(route: String?): NavTab = fromRoute(route).tab ?: NavTab.DASHBOARD

        fun isPeerTab(route: String?): Boolean = fromRoute(route).isPrimaryTab

        fun isModal(route: String?): Boolean = fromRoute(route).isModal

        fun isHierarchical(route: String?): Boolean = fromRoute(route).isHierarchical

        /**
         * Calculates relative peer direction between two routes.
         * Returns -1 if moving left (lower tab index), +1 if moving right (higher tab index), 0 if non-peer.
         */
        fun getPeerDirection(fromRoute: String?, toRoute: String?): Int {
            val fromIndex = fromRoute(fromRoute).tabIndex ?: return 0
            val toIndex = fromRoute(toRoute).tabIndex ?: return 0
            return (toIndex - fromIndex).coerceIn(-1, 1)
        }
    }
}
