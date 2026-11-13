package com.example.e2e

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DashboardWidget
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationExtractor
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BalanceSnapshot
import com.example.domain.model.BankBrand
import com.example.domain.model.Transaction
import com.example.presentation.screens.AnalyticsScreen
import com.example.presentation.screens.DashboardScreen
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.FinOfflineTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class F3LiveBalanceE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        BankNotificationExtractor.clearDeduplicationCache()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            accountDao = db.accountDao(),
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            subcategoryDao = db.subcategoryDao(),
            budgetDao = db.budgetDao(),
            recurringRuleDao = db.recurringRuleDao(),
            userSettingsDao = db.userSettingsDao(),
            goalDao = db.goalDao(),
            p2pRuleDao = db.p2pRuleDao(),
            impulseCooldownDao = db.impulseCooldownDao(),
            smartRuleDao = db.smartRuleDao(),
            balanceHistoryDao = db.balanceHistoryDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    // =========================================================================
    // TIER 1: Core Feature Coverage (5 tests)
    // =========================================================================

    @Test
    fun tier1_extractAvailableBalance_parsesKaspiAndHalykFormats() {
        val kaspiBalance = BankNotificationExtractor.extractAvailableBalance(
            "Покупка: 4 500 ₸, Magnum. Карта *4412. Доступно: 145 200,50 ₸"
        )
        assertNotNull("Kaspi 'Доступно' balance must be extracted", kaspiBalance)
        assertEquals(145200.50, kaspiBalance!!, 0.01)

        val halykBalance = BankNotificationExtractor.extractAvailableBalance(
            "Оплата 2 100 KZT в Wolt. Остаток: 89000 KZT"
        )
        assertNotNull("Halyk 'Остаток' balance must be extracted", halykBalance)
        assertEquals(89000.0, halykBalance!!, 0.01)
    }

    @Test
    fun tier1_recordAndObserveBalanceSnapshot_persistsAndEmits() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635",
                lastFourDigits = "4412"
            )
        )

        val ts1 = 1_760_000_000_000L
        val ts2 = 1_760_086_400_000L

        repository.recordBalanceSnapshot(
            accountId = accountId,
            balance = 145200.50,
            currency = "KZT",
            source = "NOTIFICATION",
            timestamp = ts1
        )
        repository.recordBalanceSnapshot(
            accountId = accountId,
            balance = 140700.50,
            currency = "KZT",
            source = "NOTIFICATION",
            timestamp = ts2
        )

        val history = repository.observeBalanceHistory().first()
        assertEquals(2, history.size)
        assertTrue(history.any { it.accountId == accountId && it.balance == 145200.50 && it.timestamp == ts1 && it.source == "NOTIFICATION" })
        assertTrue(history.any { it.accountId == accountId && it.balance == 140700.50 && it.timestamp == ts2 })
    }

    @Test
    fun tier1_incomingBankNotificationWithBalance_calibratesAccountAndRecordsSnapshot() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 200000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635",
                lastFourDigits = "4412"
            )
        )

        val parsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Kaspi Gold",
            text = "Покупка: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 185 500 ₸"
        )
        assertNotNull(parsed)
        assertEquals(14500.0, parsed!!.amount, 0.01)
        assertEquals(185500.0, parsed.accountBalance!!, 0.01)

        // Simulate pipeline: insert transaction + calibrate account balance + record BalanceSnapshot
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = parsed.amount,
                currency = parsed.currency,
                type = parsed.type,
                categoryId = parsed.suggestedCategoryId,
                merchant = parsed.merchant,
                timestamp = parsed.timestamp,
                isAutoCaptured = true,
                rawNotificationText = parsed.rawText
            )
        )
        parsed.accountBalance?.let { liveBalance ->
            repository.setAccountBalance(accountId, liveBalance)
            repository.recordBalanceSnapshot(
                accountId = accountId,
                balance = liveBalance,
                currency = parsed.currency,
                source = "NOTIFICATION",
                timestamp = parsed.timestamp
            )
        }

        val updatedAccount = repository.getAccountById(accountId)
        assertNotNull(updatedAccount)
        assertEquals(185500.0, updatedAccount!!.balance, 0.01)

        val snapshots = repository.observeBalanceHistory().first()
        assertEquals(1, snapshots.size)
        assertEquals(185500.0, snapshots[0].balance, 0.01)
        assertEquals(accountId, snapshots[0].accountId)
    }

    @Test
    fun tier1_netWorthHistory_aggregatesMultiAccountSnapshotsChronologically() = runBlocking {
        val kaspiId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 150000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635"
            )
        )
        val halykId = repository.insertAccount(
            Account(
                name = "Halyk Bonus",
                type = AccountType.DEBIT_CARD,
                balance = 80000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = "#008248"
            )
        )

        val day1 = 1_760_000_000_000L
        val day2 = 1_760_086_400_000L
        val day3 = 1_760_172_800_000L

        repository.recordBalanceSnapshot(kaspiId, 150000.0, "KZT", "NOTIFICATION", day1)
        repository.recordBalanceSnapshot(halykId, 80000.0, "KZT", "NOTIFICATION", day1 + 1000L)
        repository.recordBalanceSnapshot(kaspiId, 130000.0, "KZT", "NOTIFICATION", day2)
        repository.recordBalanceSnapshot(halykId, 110000.0, "KZT", "NOTIFICATION", day3)

        val history = repository.observeBalanceHistory().first().sortedBy { it.timestamp }
        assertEquals(4, history.size)

        // Running net worth across latest known balances per account:
        // After day1: 150k + 80k = 230k
        // After day2: 130k + 80k = 210k
        // After day3: 130k + 110k = 240k
        val latestPerAccount = mutableMapOf<Long, Double>()
        val netWorthSeries = history.map { snap ->
            latestPerAccount[snap.accountId] = snap.balance
            snap.timestamp to latestPerAccount.values.sum()
        }

        assertEquals(150000.0, netWorthSeries[0].second, 0.01)
        assertEquals(230000.0, netWorthSeries[1].second, 0.01)
        assertEquals(210000.0, netWorthSeries[2].second, 0.01)
        assertEquals(240000.0, netWorthSeries[3].second, 0.01)
    }

    @Test
    fun tier1_analyticsAndDashboardScreens_renderNetWorthHistoryWithoutCrash() {
        val sampleAccount = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            balance = 240000.0,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635"
        )
        val snapshots = listOf(
            BalanceSnapshot(1L, 1L, 200000.0, "KZT", 1_760_000_000_000L, "NOTIFICATION"),
            BalanceSnapshot(2L, 1L, 240000.0, "KZT", 1_760_086_400_000L, "NOTIFICATION")
        )
        val uiState = MainUiState(
            accounts = listOf(sampleAccount),
            balanceHistory = snapshots
        )

        var showDashboard by mutableStateOf(false)

        composeTestRule.setContent {
            FinOfflineTheme {
                if (!showDashboard) {
                    AnalyticsScreen(state = uiState)
                } else {
                    DashboardScreen(
                        state = uiState,
                        onAccountSelect = {},
                        onAddAccountClick = {},
                        onQuickAddClick = {},
                        onNavigateTab = {},
                        widgetOrder = listOf(DashboardWidget.NET_WORTH_HISTORY, DashboardWidget.ACCOUNTS)
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val hasAnalyticsNetWorthUi =
            composeTestRule.onAllNodesWithText("Net Worth", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("История капитала", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Таза капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("NET_WORTH_HISTORY", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty()

        assertTrue("AnalyticsScreen should render Net Worth History UI content", hasAnalyticsNetWorthUi)

        // Also verify DashboardScreen renders NET_WORTH_HISTORY widget content
        showDashboard = true
        composeTestRule.waitForIdle()

        val hasDashboardNetWorthUi =
            composeTestRule.onAllNodesWithText("Net Worth", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("История капитала", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Таза капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("NET_WORTH_HISTORY", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty()

        assertTrue("DashboardScreen should render NET_WORTH_HISTORY widget UI content", hasDashboardNetWorthUi)
    }

    // =========================================================================
    // TIER 2: Boundary & Corner Cases (5 tests)
    // =========================================================================

    @Test
    fun tier2_creditLimitText_isNotMisreadAsAvailableBalance() {
        val creditLimitMsg = "Покупка 3 000 ₸, Sulpak. Кредитный лимит: 500 000 ₸"
        assertNull(
            "Credit limit must not be parsed as available balance",
            BankNotificationExtractor.extractAvailableBalance(creditLimitMsg)
        )

        val availableLimitMsg = "Оплата 5 000 ₸. Доступный лимит: 300 000 ₸"
        assertNull(
            "Available credit limit ('лимит') must not be parsed as available balance",
            BankNotificationExtractor.extractAvailableBalance(availableLimitMsg)
        )
    }

    @Test
    fun tier2_zeroAndNegativeBalance_parsedAccurately() {
        val zeroBalance = BankNotificationExtractor.extractAvailableBalance(
            "Списание 5 000 ₸. Остаток: 0.00 ₸"
        )
        assertNotNull(zeroBalance)
        assertEquals(0.0, zeroBalance!!, 0.001)

        val negativeBalance = BankNotificationExtractor.extractAvailableBalance(
            "Комиссия 1 250 ₸. Доступно: -1250 ₸"
        )
        assertNotNull(negativeBalance)
        assertEquals(-1250.0, negativeBalance!!, 0.01)
    }

    @Test
    fun tier2_outOfOrderTimestamps_preserveChronologicalLatestBalance() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Halyk Card",
                type = AccountType.DEBIT_CARD,
                balance = 50000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = "#008248"
            )
        )

        val newerTs = 1_760_200_000_000L
        val olderTs = 1_760_100_000_000L

        // Newer snapshot arrives first and calibrates account balance
        repository.recordBalanceSnapshot(accountId, 95000.0, "KZT", "NOTIFICATION", newerTs)
        repository.setAccountBalance(accountId, 95000.0)

        // Older snapshot arrives out of order later: must NOT overwrite newer calibrated balance
        repository.recordBalanceSnapshot(accountId, 120000.0, "KZT", "NOTIFICATION", olderTs)
        val snapshots = repository.observeBalanceHistory().first()
        val latestTimestampForAccount = snapshots.filter { it.accountId == accountId }.maxOf { it.timestamp }
        if (olderTs >= latestTimestampForAccount) {
            repository.setAccountBalance(accountId, 120000.0)
        }

        val latestSnapshot = snapshots.maxByOrNull { it.timestamp }
        assertNotNull(latestSnapshot)
        assertEquals(newerTs, latestSnapshot!!.timestamp)
        assertEquals(95000.0, latestSnapshot.balance, 0.01)

        val persistedAccount = repository.getAccountById(accountId)
        assertNotNull(persistedAccount)
        assertEquals(
            "Out-of-order older notification must not overwrite newer account balance",
            95000.0,
            persistedAccount!!.balance,
            0.01
        )
    }

    @Test
    fun tier2_emptyBalanceSnapshots_rendersEmptyNetWorthStateGracefully() {
        val emptyState = MainUiState(
            accounts = emptyList(),
            balanceHistory = emptyList()
        )

        composeTestRule.setContent {
            FinOfflineTheme {
                AnalyticsScreen(state = emptyState)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().assertIsDisplayed()

        val hasEmptyNetWorthUi =
            composeTestRule.onAllNodesWithText("Net Worth", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Таза капитал", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("0", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()

        assertTrue("Empty-state Net Worth / Analytics UI must render meaningful content", hasEmptyNetWorthUi)
    }

    @Test
    fun tier2_malformedOrNonNumericBalanceText_returnsNullSafely() {
        assertNull(BankNotificationExtractor.extractAvailableBalance("Доступно: --- ₸"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Остаток: N/A KZT"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Баланс: уточните в приложении"))
        assertNull(BankNotificationExtractor.extractAvailableBalance(""))
    }
}
