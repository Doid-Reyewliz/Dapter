package app.dapter.finance

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.dialogs.BatchTransactionEditRequest
import app.dapter.finance.presentation.dialogs.OnboardingSetupDialog
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterTheme
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w412dp-h915dp")
class Phase2FlowAndNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var profileManager: UserProfileManager

    @Before
    fun setUp() {
        stopKoin()
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            accountDao = database.accountDao(),
            transactionDao = database.transactionDao(),
            categoryDao = database.categoryDao(),
            subcategoryDao = database.subcategoryDao(),
            budgetDao = database.budgetDao(),
            recurringRuleDao = database.recurringRuleDao(),
            userSettingsDao = database.userSettingsDao(),
            goalDao = database.goalDao(),
            p2pRuleDao = database.p2pRuleDao(),
            impulseCooldownDao = database.impulseCooldownDao(),
            debtDao = database.debtDao(),
            customParserRuleDao = database.customParserRuleDao(),
            database = database,
            chatMessageDao = database.chatMessageDao()
        )
        profileManager = UserProfileManager(context, database.userSettingsDao(), null)
    }

    @After
    fun tearDown() {
        database.close()
        stopKoin()
    }

    @Test
    fun navigationBackStack_preservesMultiDepthHistoryAcrossSecondaryScreens() = runBlocking {
        val vm = MainViewModel(
            repository = repository,
            userProfileManager = profileManager,
            database = database,
            computeDispatcher = Dispatchers.Unconfined
        )
        // Activate WhileSubscribed uiState flow
        val collector = launch(Dispatchers.Unconfined) { vm.uiState.collect {} }
        try {
            suspend fun awaitTab(expected: NavTab) {
                val deadline = System.currentTimeMillis() + 3_000L
                while (vm.uiState.value.currentTab != expected && System.currentTimeMillis() < deadline) {
                    ShadowLooper.idleMainLooper()
                    kotlinx.coroutines.delay(15)
                }
                assertEquals(expected, vm.uiState.value.currentTab)
            }

            // 1. DASHBOARD -> ADD_TRANSACTION -> CATEGORIES -> Back -> ADD_TRANSACTION -> Back -> DASHBOARD
            assertEquals(NavTab.DASHBOARD, vm.uiState.value.currentTab)
            vm.openAddTransaction()
            awaitTab(NavTab.ADD_TRANSACTION)

            vm.selectTab(NavTab.CATEGORIES)
            awaitTab(NavTab.CATEGORIES)

            vm.navigateBack()
            awaitTab(NavTab.ADD_TRANSACTION)

            vm.navigateBack()
            awaitTab(NavTab.DASHBOARD)

            // 2. BUDGETS -> DEBTS -> Back -> BUDGETS (NOT Settings!)
            vm.selectTab(NavTab.BUDGETS)
            awaitTab(NavTab.BUDGETS)
            vm.openDebts()
            awaitTab(NavTab.DEBTS)

            vm.navigateBack()
            awaitTab(NavTab.BUDGETS)

            // 3. DASHBOARD -> SETTINGS -> PARSER_RULES -> Back -> SETTINGS -> Back -> DASHBOARD
            vm.selectTab(NavTab.DASHBOARD)
            awaitTab(NavTab.DASHBOARD)
            vm.openSettings()
            awaitTab(NavTab.SETTINGS)
            vm.selectTab(NavTab.PARSER_RULES)
            awaitTab(NavTab.PARSER_RULES)

            vm.navigateBack()
            awaitTab(NavTab.SETTINGS)

            vm.navigateBack()
            awaitTab(NavTab.DASHBOARD)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun dashboardDrillDownHelpers_applyCategoryAndDayFiltersOnTransactionsTab() = runBlocking {
        val vm = MainViewModel(
            repository = repository,
            userProfileManager = profileManager,
            database = database,
            computeDispatcher = Dispatchers.Unconfined
        )
        val collector = launch(Dispatchers.Unconfined) { vm.uiState.collect {} }
        try {
            vm.openTransactionsForCategory(42L)
            val deadline1 = System.currentTimeMillis() + 3_000L
            while ((vm.uiState.value.currentTab != NavTab.TRANSACTIONS || vm.uiState.value.selectedCategoryId != 42L) && System.currentTimeMillis() < deadline1) {
                ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(15)
            }
            assertEquals(NavTab.TRANSACTIONS, vm.uiState.value.currentTab)
            assertEquals(42L, vm.uiState.value.selectedCategoryId)
            assertEquals(DateRangeFilter.THIS_MONTH, vm.uiState.value.selectedDateRange)

            vm.openTransactionsForDay(CashFlowDay("15.10", 15, 0.0, 12_000.0, -12_000.0))
            val deadline2 = System.currentTimeMillis() + 3_000L
            while (vm.uiState.value.selectedDateRange != DateRangeFilter.CUSTOM && System.currentTimeMillis() < deadline2) {
                ShadowLooper.idleMainLooper()
                kotlinx.coroutines.delay(15)
            }
            assertEquals(NavTab.TRANSACTIONS, vm.uiState.value.currentTab)
            assertEquals(DateRangeFilter.CUSTOM, vm.uiState.value.selectedDateRange)
            val startMs = vm.uiState.value.customDateRangeStart
            val endMs = vm.uiState.value.customDateRangeEnd
            assertNotNull(startMs)
            assertNotNull(endMs)
            val cal = Calendar.getInstance().apply { timeInMillis = startMs!! }
            assertEquals(Calendar.OCTOBER, cal.get(Calendar.MONTH))
            assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
            assertTrue(endMs!! > startMs!!)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun batchEditAndMarkAsLoan_persistChangesAndCreateLinkedDebt() = runBlocking {
        database.accountDao().insertAccount(
            AccountEntity(id = 1L, name = "Kaspi Gold", type = "DEBIT_CARD", balance = 100_000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635")
        )
        database.categoryDao().insertCategories(
            listOf(
                CategoryEntity(id = 1L, name = "Прочее", iconName = "category", colorHex = "#888", type = "EXPENSE", keywords = ""),
                CategoryEntity(id = 2L, name = "Кафе", iconName = "restaurant", colorHex = "#FF9800", type = "EXPENSE", keywords = "")
            )
        )
        val tx1Id = repository.insertTransaction(
            Transaction(accountId = 1L, amount = 5_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Arman Dinner", timestamp = 1_750_000_000_000L)
        )
        val tx2Id = repository.insertTransaction(
            Transaction(accountId = 1L, amount = 3_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Arman Taxi", timestamp = 1_750_000_100_000L)
        )

        val vm = MainViewModel(
            repository = repository,
            userProfileManager = profileManager,
            database = database,
            computeDispatcher = Dispatchers.Unconfined
        )

        vm.applyBatchEdit(
            BatchTransactionEditRequest(
                transactionIds = listOf(tx1Id, tx2Id),
                categoryId = 2L,
                excludeFromBudget = true,
                tagsToAdd = listOf("командировка"),
                markAsLoan = true,
                loanType = DebtType.LENT,
                loanCounterpartyName = "Арман"
            )
        )

        // Pump Robolectric main looper until both Debt creation and transaction tag linking complete
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            val hasDebt = repository.allDebts.first().isNotEmpty()
            val txsLinked = repository.getAllTransactionsSync().let { list ->
                list.size == 2 && list.all { "debt" in it.tags }
            }
            if (hasDebt && txsLinked) break
            kotlinx.coroutines.delay(20)
        }

        val updatedTxs = repository.getAllTransactionsSync().associateBy { it.id }
        assertEquals(2L, updatedTxs[tx1Id]!!.categoryId)
        assertEquals(2L, updatedTxs[tx2Id]!!.categoryId)
        assertTrue(updatedTxs[tx1Id]!!.isExcludedFromAnalytics)
        assertTrue("командировка" in updatedTxs[tx1Id]!!.tags)
        assertTrue("debt" in updatedTxs[tx1Id]!!.tags)

        val debts = repository.allDebts.first()
        assertEquals(1, debts.size)
        assertEquals("Арман", debts.single().personName)
        assertEquals(8_000.0, debts.single().initialAmount, 0.01)
    }

    @Test
    fun addTransactionScreen_acceptsCommaDecimalAndUsesForeignCurrencyQuickIncrements() {
        val usdAccount = Account(
            id = 10L,
            name = "Freedom USD",
            type = AccountType.DEBIT_CARD,
            balance = 500.0,
            currency = "USD",
            bankBrand = BankBrand.FREEDOM,
            colorHex = "#00A859"
        )
        val foodCat = Category(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE)

        var savedAmount: Double? = null
        var scannerOpened = false
        var aiOpened = false

        composeTestRule.setContent {
            DapterTheme {
                AddTransactionScreen(
                    accounts = listOf(usdAccount),
                    categories = listOf(foodCat),
                    initialAccountId = 10L,
                    onBackClick = {},
                    onProfileAvatarClick = {},
                    onOpenReceiptScanner = { scannerOpened = true },
                    onOpenAiChat = { aiOpened = true },
                    onSaveTransaction = { _, _, amt, _, _, _, _, _, _, _ -> savedAmount = amt }
                )
            }
        }

        // Quick action shortcuts in top header
        composeTestRule.onNodeWithTag("add_tx_receipt_scanner_btn").assertIsDisplayed().performClick()
        assertTrue(scannerOpened)
        composeTestRule.onNodeWithTag("add_tx_ai_chat_btn").assertIsDisplayed().performClick()
        assertTrue(aiOpened)

        // Foreign currency USD increments (+$5 / +$10 instead of +500 ₸)
        composeTestRule.onNodeWithText("+$5").assertIsDisplayed()
        composeTestRule.onNodeWithText("+$10").assertIsDisplayed()

        // Comma decimal input ("12,5") + quick increment (+$10 -> 22.5)
        composeTestRule.onNodeWithTag("add_tx_amount_input").performTextInput("12,5")
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performClick()
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsEnabled().performClick()

        assertEquals(22.5, savedAmount ?: 0.0, 0.01)
    }

    @Test
    fun transactionDetailView_exposesMarkAsLoanAndTeachParserForPushTransactions() {
        val tx = Transaction(
            id = 77L,
            accountId = 1L,
            amount = 9_500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Coffee Boom",
            timestamp = 1_750_000_000_000L,
            isAutoCaptured = true,
            rawNotificationText = "Покупка: 9 500 ₸, Coffee Boom. Карта *4412"
        )
        var loanTriggered = false

        composeTestRule.setContent {
            DapterTheme {
                TransactionDetailView(
                    transaction = tx,
                    category = Category(id = 1L, name = "Кафе", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
                    account = Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 50_000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F14635"),
                    toAccount = null,
                    onBack = {},
                    onDelete = {},
                    onMarkAsLoan = { loanTriggered = true },
                    onTeachParser = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("detail_mark_as_loan_btn").performScrollTo().assertIsDisplayed().performClick()
        assertTrue("Mark as Loan button must invoke callback", loanTriggered)
        composeTestRule.onNodeWithTag("detail_teach_parser_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dashboardScreen_drillsDownOnDonutAndBarClicksAndShowsActiveDebtsCard() {
        var drilledCategoryId: Long? = null
        var drilledDay: CashFlowDay? = null
        var debtsOpened = false

        val uiState = MainUiState(
            userProfile = UserProfile(name = "Alihan"),
            accounts = listOf(
                Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 300_000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F14635")
            ),
            budgets = listOf(
                Budget(id = 1L, categoryId = 101L, amountLimit = 100_000.0, rolloverAmount = 0.0, monthKey = "2026-12")
            ),
            debts = listOf(
                Debt(id = 1L, personName = "Timur", initialAmount = 25_000.0, currentAmount = 25_000.0, type = DebtType.LENT)
            ),
            precomputedMonthlyExpense = 40_000.0,
            precomputedCategorySpendingMap = mapOf(101L to 40_000.0),
            precomputedCurrentMonthDistribution = listOf(
                CategoryDistributionItem(101L, "Продукты", "#4CAF50", "shopping_cart", 40_000.0, 100f, 4, 10_000.0)
            ),
            precomputedCurrentWeekDays = listOf(
                CashFlowDay("10.12", 10, 0.0, 5_000.0, -5_000.0),
                CashFlowDay("11.12", 11, 0.0, 12_000.0, -12_000.0),
                CashFlowDay("12.12", 12, 0.0, 0.0, 0.0),
                CashFlowDay("13.12", 13, 0.0, 8_000.0, -8_000.0),
                CashFlowDay("14.12", 14, 0.0, 15_000.0, -15_000.0),
                CashFlowDay("15.12", 15, 0.0, 3_000.0, -3_000.0),
                CashFlowDay("16.12", 16, 0.0, 2_000.0, -2_000.0)
            )
        )

        composeTestRule.setContent {
            DapterTheme {
                DashboardScreen(
                    state = uiState,
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {},
                    onCategoryDrillDown = { drilledCategoryId = it },
                    onDayDrillDown = { drilledDay = it },
                    onOpenDebtsClick = { debtsOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("dashboard_lazy_column").performScrollToNode(hasTestTag("home_donut_legend_item_101"))
        composeTestRule.onNodeWithTag("home_donut_legend_item_101").performClick()
        assertEquals(101L, drilledCategoryId)

        composeTestRule.onNodeWithTag("dashboard_lazy_column").performScrollToNode(hasTestTag("home_weekly_rhythm_bar_1"))
        composeTestRule.onNodeWithTag("home_weekly_rhythm_bar_1").performClick()
        assertEquals("11.12", drilledDay?.dateString)

        composeTestRule.onNodeWithTag("dashboard_lazy_column").performScrollToNode(hasTestTag("dashboard_active_debts_card"))
        composeTestRule.onNodeWithTag("dashboard_active_debts_card").assertIsDisplayed().performClick()
        assertTrue("Active debts summary card must invoke onOpenDebtsClick", debtsOpened)
    }

    @Test
    fun onboardingSetupDialog_stepsThroughAndCompletesCleanly() {
        var selectedLang = AppLanguage.KAZAKH
        var finished = false

        composeTestRule.setContent {
            DapterTheme {
                OnboardingSetupDialog(
                    currentLanguage = selectedLang,
                    isNotificationListenerEnabled = false,
                    onSelectLanguage = { selectedLang = it },
                    onOpenBankImport = {},
                    onOpenAddTransaction = {},
                    onFinish = { finished = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("onboarding_setup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_lang_ru").performClick()
        assertEquals(AppLanguage.RUSSIAN, selectedLang)

        composeTestRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeTestRule.onNodeWithTag("onboarding_notif_perm_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeTestRule.onNodeWithTag("onboarding_import_statement_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_next_btn").performClick()
        assertTrue(finished)
    }
}
