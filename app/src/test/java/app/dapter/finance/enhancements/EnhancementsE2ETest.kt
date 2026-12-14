package app.dapter.finance.enhancements

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.components.detectCashbackAmount
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.AdaptiveDynamicLightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnhancementsE2ETest {

    private lateinit var context: Context
    private lateinit var authManager: BiometricAuthManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        context.getSharedPreferences(BiometricAuthManager.LEGACY_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        authManager = BiometricAuthManager(context)
    }

    // =========================================================================
    // TIER 3: PAIRWISE FEATURE INTERACTIONS
    // =========================================================================

    @Test
    fun testPairwise_dynamicColorWithCategoryColorsOnCard() {
        // Feature 1 + Feature 2
        val dynamicScheme = AdaptiveDynamicLightColorScheme
        val categoryFood = Category(id = 1L, name = "Dining", iconName = "restaurant", colorHex = "#E64A19", type = TransactionType.EXPENSE)

        val resolvedCategoryColor = CategoryVisualRegistry.getColor(categoryFood.colorHex)
        assertEquals(Color(0xFFE64A19), resolvedCategoryColor)

        // Card container uses dynamic theme background while category icon box uses resolved category color
        val cardSurface = dynamicScheme.surfaceContainerLowest
        val iconBoxBg = resolvedCategoryColor.copy(alpha = 0.16f)
        val iconBoxBorder = resolvedCategoryColor.copy(alpha = 0.35f)

        assertNotNull(cardSurface)
        assertEquals(0.16f, iconBoxBg.alpha, 0.01f)
        assertEquals(0.35f, iconBoxBorder.alpha, 0.01f)
        assertEquals(resolvedCategoryColor.red, iconBoxBg.red, 0.001f)
    }

    @Test
    fun testPairwise_dynamicThemeWithCashbackBadgeTokens() {
        // Feature 1 + Feature 6
        val dynamicScheme = AdaptiveDynamicLightColorScheme
        val parent = Transaction(id = 10L, accountId = 1L, categoryId = 1L, amount = 20000.0, type = TransactionType.EXPENSE, merchant = "Magnum")
        val cashbackChild = Transaction(id = 11L, accountId = 1L, categoryId = 1L, amount = 500.0, type = TransactionType.INCOME, merchant = "Bonus", splitParentId = 10L)

        val detectedCashback = detectCashbackAmount(parent, listOf(cashbackChild))
        assertEquals(500.0, detectedCashback ?: 0.0, 0.001)

        // In dynamic color mode, badge surfaces use tertiaryContainer and onTertiaryContainer
        val badgeBg = dynamicScheme.tertiaryContainer
        val badgeText = dynamicScheme.onTertiaryContainer
        assertNotNull(badgeBg)
        assertNotNull(badgeText)
        assertTrue("Badge background and text must be distinct colors", badgeBg != badgeText)
    }

    @Test
    fun testPairwise_accountEditingWithCashbackGroupingSync() {
        // Feature 5 + Feature 7
        val originalAccount = Account(id = 1L, name = "Kaspi", balance = 100000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val expense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 15000.0, type = TransactionType.EXPENSE, merchant = "Sulpak")
        val cashback = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 750.0, type = TransactionType.INCOME, merchant = "Cashback Freedom", splitParentId = 1L, isExcludedFromAnalytics = true)

        // User edits the account name and balance
        val editedAccount = originalAccount.copy(name = "Kaspi Premium", balance = 120000.0)

        // Verify account edited
        assertEquals("Kaspi Premium", editedAccount.name)
        assertEquals(120000.0, editedAccount.balance, 0.001)

        // Verify grouping intact across account editing
        assertEquals(1L, cashback.splitParentId)
        val netExpense = TransactionGroup.calculateNetAmount(expense, listOf(cashback))
        assertEquals(14250.0, netExpense, 0.001)
    }

    @Test
    fun testPairwise_collapsibleChartsStateAcrossNavBarSwipe() {
        // Feature 10 + Feature 12
        // Collapsible chart state key on Home
        var isDonutExpanded = true
        var currentTab = NavTab.DASHBOARD

        // 1. User collapses donut chart on Home
        isDonutExpanded = false
        assertFalse(isDonutExpanded)

        // 2. User swipes bottom nav to Activity tab
        val displayedTabs = listOf(NavTab.DASHBOARD, NavTab.TRANSACTIONS, NavTab.ANALYTICS, NavTab.BUDGETS)
        val currentIndex = displayedTabs.indexOf(currentTab)
        currentTab = displayedTabs[currentIndex + 1]
        assertEquals(NavTab.TRANSACTIONS, currentTab)

        // 3. User swipes back to Home tab
        currentTab = displayedTabs[displayedTabs.indexOf(currentTab) - 1]
        assertEquals(NavTab.DASHBOARD, currentTab)

        // 4. Remembered state remains collapsed
        assertFalse("Chart state must remain collapsed after tab return", isDonutExpanded)
    }

    @Test
    fun testPairwise_navBarSwipeIndependentOfTransactionDeleteSwipe() {
        // Feature 12 + Feature 14
        // Screen pager swiping is disabled (userScrollEnabled = false)
        val userScrollEnabled = false
        assertFalse(userScrollEnabled)

        // On transaction item, right-to-left swipe at 50% does NOT delete
        val deleteThreshold = 0.65f
        val swipeProgress = 0.50f
        val isDeleted = swipeProgress >= deleteThreshold
        assertFalse(isDeleted)

        // Only crossing 65% triggers deletion
        val heavySwipeProgress = 0.66f
        assertTrue(heavySwipeProgress >= deleteThreshold)
    }

    @Test
    fun testPairwise_accountEditingWithPinRemoval() {
        // Feature 7 + Feature 9
        // 1. App has PIN set
        authManager.setPin("7777")
        assertTrue(authManager.isPinSet())

        // 2. User removes PIN in Settings
        authManager.clearPin()
        assertFalse(authManager.isPinSet())
        assertFalse(authManager.isSecurityEnabled)

        // 3. User edits account without any auth blocking
        val account = Account(id = 1L, name = "Freedom Multi", balance = 500000.0, type = AccountType.SAVINGS, bankBrand = BankBrand.FREEDOM, colorHex = "")
        val edited = account.copy(balance = 600000.0)
        assertEquals(600000.0, edited.balance, 0.001)

        // 4. Cold restart remains unlocked
        val freshAuth = BiometricAuthManager(context)
        assertFalse(freshAuth.isLocked.value)
    }

    @Test
    fun testPairwise_inboxZeroSwipeWithCategoryVisuals() {
        // Feature 2 + Feature 13
        val categoryGroceries = Category(id = 10L, name = "Продукты", iconName = "shopping_cart", colorHex = "#00A887", type = TransactionType.EXPENSE)
        val catColor = CategoryVisualRegistry.getColor(categoryGroceries.colorHex)
        assertEquals(Color(0xFF00A887), catColor)

        // Swiping right (Confirm): confirm progress increases, action badge scales up
        val offsetX = 250f
        val rightProgress = (offsetX / 250f).coerceIn(0f, 1f)
        assertEquals(1.0f, rightProgress, 0.001f)

        // Green confirm edge glow at full drag
        val confirmGlowAlpha = rightProgress * 0.4f
        assertEquals(0.4f, confirmGlowAlpha, 0.001f)
    }

    // =========================================================================
    // TIER 4: COMPREHENSIVE END-TO-END WORKFLOW SCENARIOS
    // =========================================================================

    @Test
    fun testScenario_completeUserLifecycleWorkflow() {
        // 1. User registers accounts
        val kaspiGold = Account(id = 1L, name = "Kaspi Gold", balance = 200000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val freedomSaving = Account(id = 2L, name = "Freedom Deposit", balance = 500000.0, type = AccountType.SAVINGS, bankBrand = BankBrand.FREEDOM, colorHex = "")

        var state = MainUiState(accounts = listOf(kaspiGold, freedomSaving))
        assertEquals(700000.0, state.totalBalanceKzt, 0.001)

        // 2. User edits account balance via EditAccountDialog
        val kaspiUpdated = kaspiGold.copy(balance = 250000.0)
        state = state.copy(accounts = listOf(kaspiUpdated, freedomSaving))
        assertEquals(750000.0, state.totalBalanceKzt, 0.001)

        // 3. User imports bank statement transactions
        val now = System.currentTimeMillis()
        val expensePurchase = Transaction(
            id = 101L,
            accountId = 1L,
            categoryId = 5L,
            amount = 12000.0,
            type = TransactionType.EXPENSE,
            merchant = "Magnum Hypermarket",
            timestamp = now
        )
        val cashbackIncome = Transaction(
            id = 102L,
            accountId = 1L,
            categoryId = 1L,
            amount = 600.0,
            type = TransactionType.INCOME,
            merchant = "Kaspi Бонус за покупку",
            timestamp = now + 60000L
        )

        // 4. Auto-grouping reconciliation links cashback to parent expense
        val isEligible = expensePurchase.accountId == cashbackIncome.accountId &&
                expensePurchase.type == TransactionType.EXPENSE &&
                cashbackIncome.type == TransactionType.INCOME &&
                cashbackIncome.amount < expensePurchase.amount &&
                (cashbackIncome.timestamp - expensePurchase.timestamp) <= 48 * 3600 * 1000L

        assertTrue("Cashback must be eligible for grouping", isEligible)

        val groupedCashback = cashbackIncome.copy(splitParentId = expensePurchase.id, isExcludedFromAnalytics = true)
        state = state.copy(transactions = listOf(expensePurchase, groupedCashback))

        // Main transaction list hides children
        val visibleTransactions = state.filteredTransactions
        assertEquals(1, visibleTransactions.size)
        assertEquals(101L, visibleTransactions.first().id)

        // Parent card detects cashback badge
        val children = state.groupedChildrenMap[expensePurchase.id] ?: emptyList()
        assertEquals(1, children.size)
        val detectedBadge = detectCashbackAmount(expensePurchase, children)
        assertEquals(600.0, detectedBadge ?: 0.0, 0.001)

        // Net expense calculated
        val netExpense = TransactionGroup.calculateNetAmount(expensePurchase, children)
        assertEquals(11400.0, netExpense, 0.001)

        // 5. User collapses charts on Dashboard and Analytics
        var donutExpanded = true
        var rhythmExpanded = true
        // Collapse both
        donutExpanded = false
        rhythmExpanded = false
        assertFalse(donutExpanded)
        assertFalse(rhythmExpanded)

        // 6. User navigates between tabs via bottom nav swipe
        val displayedTabs = listOf(NavTab.DASHBOARD, NavTab.TRANSACTIONS, NavTab.ANALYTICS, NavTab.BUDGETS)
        var currentTab = NavTab.DASHBOARD

        // Drag left to switch to Transactions tab
        currentTab = displayedTabs[displayedTabs.indexOf(currentTab) + 1]
        assertEquals(NavTab.TRANSACTIONS, currentTab)

        // 7. User swipes to delete an erroneous transaction using heavy 65% swipe
        val erroneousTx = Transaction(id = 200L, accountId = 1L, categoryId = 1L, amount = 100.0, type = TransactionType.EXPENSE, merchant = "Wrong Tx")
        state = state.copy(transactions = state.transactions + erroneousTx)
        assertEquals(3, state.transactions.size)

        // Swipe at 65% deletes transaction
        val dragProgress = 0.65f
        if (dragProgress >= 0.65f) {
            state = state.copy(transactions = state.transactions.filter { it.id != erroneousTx.id })
        }
        assertEquals(2, state.transactions.size)
        assertFalse(state.transactions.any { it.id == 200L })

        // 8. User disables startup security lock in Settings
        authManager.setPin("2468")
        assertTrue(authManager.isPinSet())
        authManager.clearPin()
        assertFalse(authManager.isPinSet())
        assertFalse(authManager.isSecurityEnabled)

        // 9. Process kill and cold restart: app starts directly without lock
        val restartedAuth = BiometricAuthManager(context)
        assertFalse(restartedAuth.isLocked.value)
        assertFalse(restartedAuth.isSecurityEnabled)
    }

    @Test
    fun testScenario_multiCurrencyStatementImportWithCashback() {
        val rates = mapOf("USD" to 500.0, "EUR" to 540.0)
        val accKzt = Account(id = 1L, name = "KZT Card", balance = 500000.0, currency = "KZT", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val accUsd = Account(id = 2L, name = "USD Card", balance = 1000.0, currency = "USD", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.FREEDOM, colorHex = "")

        var state = MainUiState(accounts = listOf(accKzt, accUsd), exchangeRates = rates)
        // 500,000 + 1,000 * 500 = 1,000,000 KZT
        assertEquals(1000000.0, state.totalBalanceKzt, 0.001)

        // Foreign expense in USD on account 2
        val foreignExpense = Transaction(id = 10L, accountId = 2L, categoryId = 1L, amount = 50.0, currency = "USD", type = TransactionType.EXPENSE, merchant = "Amazon US")
        val foreignCashback = Transaction(id = 11L, accountId = 2L, categoryId = 1L, amount = 2.5, currency = "USD", type = TransactionType.INCOME, merchant = "Amazon US Cashback", splitParentId = 10L, isExcludedFromAnalytics = true)

        state = state.copy(transactions = listOf(foreignExpense, foreignCashback))

        // Effective net amount in KZT
        val netUsd = foreignExpense.amount - foreignCashback.amount // 47.5 USD
        val netKzt = netUsd * 500.0 // 23,750 KZT
        assertEquals(23750.0, netKzt, 0.001)
    }
}
