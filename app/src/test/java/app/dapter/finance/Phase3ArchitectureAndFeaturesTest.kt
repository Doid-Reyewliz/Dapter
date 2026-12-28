package app.dapter.finance

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.coach.AffordabilityReport
import app.dapter.finance.core.ai.coach.AffordabilityVerdict
import app.dapter.finance.core.ai.coach.SavingsPlanReport
import app.dapter.finance.core.ai.coach.SavingsPlanVerdict
import app.dapter.finance.core.ai.coach.SavingsTrimSuggestion
import app.dapter.finance.core.ai.facts.GroundedSourceChip
import app.dapter.finance.core.ai.query.HistoryQueryIntent
import app.dapter.finance.core.ai.query.HistoryQueryMatchItem
import app.dapter.finance.core.ai.query.HistoryQueryResult
import app.dapter.finance.core.ai.query.HistoryQueryTopGroup
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.tools.DapterFinanceToolExecutor
import app.dapter.finance.core.ai.tools.TurnToolLedger
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.ChatMessageEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.backup.BackupManager
import app.dapter.finance.domain.heuristics.CashbackAutoGrouper
import app.dapter.finance.domain.heuristics.ConscienceInsightType
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.CashflowForecaster
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.InstallmentProvider
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.NaturalLanguageExpenseParser
import app.dapter.finance.domain.parser.ParsedNlExpense
import app.dapter.finance.domain.usecase.BudgetAlertTier
import app.dapter.finance.domain.usecase.BudgetAndAnomalyAlertEvaluator
import app.dapter.finance.domain.usecase.InMemoryBudgetAlertDedupStore
import app.dapter.finance.domain.usecase.SmartFinanceAlert
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatCardMetadataCodec
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.DashboardQuickNlInputCard
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w412dp-h915dp")
class Phase3ArchitectureAndFeaturesTest {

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
            chatMessageDao = database.chatMessageDao(),
            installmentDao = database.installmentDao()
        )
        profileManager = UserProfileManager(context)
    }

    @After
    fun tearDown() {
        database.close()
        stopKoin()
    }

    // 1. Cross-currency transaction grouping (USD parent + KZT refund)
    @Test
    fun crossCurrencyGrouping_usdExpenseWithKztRefund_computesAccurateNetInParentAndKzt() {
        val rates = mapOf("KZT" to 1.0, "USD" to 500.0, "EUR" to 550.0)
        val parent = Transaction(
            id = 100L,
            accountId = 1L,
            amount = 100.0,
            currency = "USD",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Amazon",
            timestamp = System.currentTimeMillis()
        )
        val kztRefund = Transaction(
            id = 101L,
            accountId = 1L,
            amount = 25_000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            categoryId = 1L,
            merchant = "Friend split",
            timestamp = System.currentTimeMillis(),
            splitParentId = 100L
        )

        assertTrue(TransactionGroup.hasMixedCurrencies(parent, listOf(kztRefund)))
        // $100 USD - (25,000 KZT / 500 = $50 USD) = $50 USD
        val netUsd = TransactionGroup.calculateNetAmount(parent, listOf(kztRefund), rates)
        assertEquals(50.0, netUsd, 0.01)

        // In KZT: 50,000 KZT - 25,000 KZT = 25,000 KZT
        val netKzt = TransactionGroup.calculateNetAmountInCurrency(parent, listOf(kztRefund), "KZT", rates)
        assertEquals(25_000.0, netKzt, 0.01)

        val effectiveKzt = MainUiStateCalculations.effectiveTxAmountInKzt(
            tx = parent,
            groupedChildrenMap = mapOf(100L to listOf(kztRefund)),
            exchangeRates = rates
        )
        assertEquals(25_000.0, effectiveKzt, 0.01)
    }

    // 2. Cross-currency transaction grouping (KZT parent + EUR additional expense)
    @Test
    fun crossCurrencyGrouping_kztExpenseWithEurAdditionalCharge_addsConvertedAmount() {
        val rates = mapOf("KZT" to 1.0, "EUR" to 550.0)
        val parent = Transaction(
            id = 200L,
            accountId = 1L,
            amount = 10_000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "Hotel Booking",
            timestamp = System.currentTimeMillis()
        )
        val eurFee = Transaction(
            id = 201L,
            accountId = 1L,
            amount = 10.0,
            currency = "EUR",
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "City Tax",
            timestamp = System.currentTimeMillis(),
            splitParentId = 200L
        )

        val netKzt = TransactionGroup.calculateNetAmount(parent, listOf(eurFee), rates)
        assertEquals(15_500.0, netKzt, 0.01)
        val effectiveKzt = MainUiStateCalculations.effectiveTxAmountInKzt(
            tx = parent,
            groupedChildrenMap = mapOf(200L to listOf(eurFee)),
            exchangeRates = rates
        )
        assertEquals(15_500.0, effectiveKzt, 0.01)
    }

    // 3. AnalyticsScreen Subcategory Checkboxes live recalculation
    @Test
    fun analyticsSubcategoryCheckboxes_toggleUpdatesLiveTotalAndSelectAllClear() {
        val now = System.currentTimeMillis()
        val foodCat = Category(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = TransactionType.EXPENSE)
        val subCoffee = Subcategory(id = 101L, categoryId = 1L, name = "Кофе", iconName = "coffee")
        val subMarket = Subcategory(id = 102L, categoryId = 1L, name = "Супермаркет", iconName = "shopping_cart")
        val account = Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 200_000.0, bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 15_000.0, type = TransactionType.EXPENSE, categoryId = 1L, subcategoryId = 101L, merchant = "Starbucks", timestamp = now),
            Transaction(id = 2L, accountId = 1L, amount = 45_000.0, type = TransactionType.EXPENSE, categoryId = 1L, subcategoryId = 102L, merchant = "Magnum", timestamp = now)
        )
        val uiState = MainUiState(
            accounts = listOf(account),
            categories = listOf(foodCat),
            subcategories = listOf(subCoffee, subMarket),
            transactions = txs,
            userProfile = UserProfile(appLanguage = "ru")
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    AnalyticsScreen(state = uiState)
                }
            }
        }

        // Scroll to the distribution card and switch to Subcategories mode
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("distribution_mode_subcategories"))
        composeTestRule.onNodeWithTag("distribution_mode_subcategories").performClick()
        composeTestRule.waitForIdle()

        // Initially both subcategories checked -> 60 000 ₸ (100% / 2 опер.)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subcategory_checkbox_total_amount").assertTextContains("60", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("100%", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("2 опер.", substring = true)

        // Uncheck Кофе (15,000 ₸) -> remaining 45 000 ₸ (75% / 1 опер.)
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("subcategory_checkbox_1_101"))
        composeTestRule.onNodeWithTag("subcategory_checkbox_1_101").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(hasTestTag("subcategory_checkbox_total_amount"))
        composeTestRule.onNodeWithTag("subcategory_checkbox_total_amount").assertTextContains("45", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("75%", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("1 опер.", substring = true)

        // Clear all -> 0 ₸ (0 опер.)
        composeTestRule.onNodeWithTag("subcategory_clear_all_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("0 опер.", substring = true)

        // Select all -> back to 60 000 ₸ (100% / 2 опер.)
        composeTestRule.onNodeWithTag("subcategory_select_all_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subcategory_checkbox_total_amount").assertTextContains("60", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("100%", substring = true)
        composeTestRule.onNodeWithTag("subcategory_checkbox_stats_details").assertTextContains("2 опер.", substring = true)
    }

    // 4. Room v12 Installments persistence + atomic payment recording
    @Test
    fun installmentPersistence_recordPaymentAdvancesScheduleDeductsAccountAndClosesOnFinalMonth() = runBlocking {
        database.categoryDao().insertCategory(CategoryEntity(id = 1L, name = "Покупки", iconName = "shopping_bag", colorHex = "#5C6BC0", type = "EXPENSE"))
        val accId = database.accountDao().insertAccount(
            AccountEntity(name = "Kaspi Gold", type = "DEBIT_CARD", balance = 100_000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635")
        )
        val instId = repository.insertInstallment(
            Installment(
                title = "AirPods Pro",
                provider = InstallmentProvider.KASPI_RED,
                totalAmount = 60_000.0,
                totalMonths = 3,
                paidMonths = 0,
                monthlyPayment = 20_000.0,
                billingDayOfMonth = 15,
                linkedAccountId = accId,
                categoryId = 1L
            )
        )

        val p1 = repository.recordInstallmentPayment(instId, recordAsTransaction = true)
        assertNotNull(p1)
        assertEquals(1, p1!!.paidMonths)
        assertFalse(p1.isClosed)
        assertEquals(40_000.0, p1.remainingAmount, 0.01)
        assertEquals(80_000.0, repository.getAccountById(accId)!!.balance, 0.01)

        repository.recordInstallmentPayment(instId, recordAsTransaction = true)
        val p3 = repository.recordInstallmentPayment(instId, recordAsTransaction = true)
        assertNotNull(p3)
        assertEquals(3, p3!!.paidMonths)
        assertTrue(p3.isClosed)
        assertEquals(0.0, p3.remainingAmount, 0.01)
        assertEquals(40_000.0, repository.getAccountById(accId)!!.balance, 0.01)
        assertEquals(3, repository.getAllTransactionsSync().size)
    }

    // 5. CashflowForecaster BNPL deduction
    @Test
    fun cashflowForecaster_deductsPendingInstallmentsFromProjectedEndOfMonthBalance() {
        val now = System.currentTimeMillis()
        val dueSoon = now + 60_000L // within current month
        val activeBnpl = Installment(
            id = 1L,
            title = "MacBook",
            provider = InstallmentProvider.KASPI_0_0_12,
            totalAmount = 600_000.0,
            totalMonths = 12,
            paidMonths = 2,
            monthlyPayment = 50_000.0,
            nextDueDateMillis = dueSoon,
            isClosed = false
        )
        val closedBnpl = Installment(
            id = 2L,
            title = "Old Phone",
            provider = InstallmentProvider.KASPI_RED,
            totalAmount = 90_000.0,
            totalMonths = 3,
            paidMonths = 3,
            monthlyPayment = 30_000.0,
            nextDueDateMillis = dueSoon,
            isClosed = true
        )

        val baseline = CashflowForecaster.calculate(
            totalBalance = 300_000.0,
            transactions = emptyList(),
            recurringRules = emptyList()
        )
        val withBnpl = CashflowForecaster.calculate(
            totalBalance = 300_000.0,
            transactions = emptyList(),
            recurringRules = emptyList(),
            installments = listOf(activeBnpl, closedBnpl)
        )

        assertEquals(50_000.0, withBnpl.pendingInstallmentsAmount, 0.01)
        assertEquals(baseline.projectedEndOfMonthBalance - 50_000.0, withBnpl.projectedEndOfMonthBalance, 0.01)
    }

    // 6. Backup v4 round-trip preserves Installments and ChatCardMetadata
    @Test
    fun backupV4RoundTrip_preservesInstallmentsAndChatCardMetadata() = runBlocking {
        database.categoryDao().insertCategory(CategoryEntity(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = "EXPENSE"))
        database.accountDao().insertAccount(AccountEntity(id = 1L, name = "Kaspi Gold", type = "DEBIT_CARD", balance = 50_000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635"))
        repository.insertInstallment(
            Installment(
                title = "Dyson",
                provider = InstallmentProvider.KASPI_0_0_24,
                totalAmount = 240_000.0,
                totalMonths = 24,
                paidMonths = 4,
                monthlyPayment = 10_000.0
            )
        )
        val richMsg = ChatMessage(
            id = "msg-rich-1",
            author = ChatAuthor.ASSISTANT,
            text = "Оценка покупки iPhone",
            timestampMillis = 1_750_000_000_000L,
            backendMode = BackendMode.CLOUD_HYDROGEN,
            groundedSources = listOf(GroundedSourceChip("Kaspi Gold", "50 000 ₸", "Kaspi")),
            affordabilityReport = AffordabilityReport(
                itemTitle = "iPhone",
                priceKzt = 500_000.0,
                currency = "KZT",
                installmentMonths = 12,
                monthlyPaymentKzt = 41_667.0,
                currentBalanceKzt = 50_000.0,
                balanceAfterKzt = 8_333.0,
                safeToSpendDaysEquivalent = 10,
                runwayBeforeDays = 30,
                runwayAfterDays = 5,
                workHoursCost = 100.0,
                verdict = AffordabilityVerdict.RISKY,
                summaryText = "Высокая нагрузка"
            )
        )
        database.chatMessageDao().upsertMessage(
            ChatMessageEntity(
                id = richMsg.id,
                author = richMsg.author.name,
                text = richMsg.text,
                timestampMillis = richMsg.timestampMillis,
                isConfirmation = false,
                backendMode = richMsg.backendMode?.name,
                metadataJson = ChatCardMetadataCodec.encode(richMsg)
            )
        )

        val payloadResult = BackupManager.buildBackupPayload(context, database, UserProfile(name = "BackupUser"))
        assertTrue(payloadResult.isSuccess)
        val payloadBytes = payloadResult.getOrThrow()

        // Wipe DB completely
        repository.deleteAllData()
        assertEquals(0, repository.getAllInstallmentsSync().size)
        assertEquals(0, database.chatMessageDao().getRecentMessages(limit = 100).size)

        // Restore backup
        val restoreRes = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = profileManager,
            stream = ByteArrayInputStream(payloadBytes)
        )
        assertTrue(restoreRes.isSuccess)
        val summary = restoreRes.getOrThrow()
        assertEquals(1, summary.installmentsRestored)

        val restoredInst = repository.getAllInstallmentsSync().single()
        assertEquals("Dyson", restoredInst.title)
        assertEquals(InstallmentProvider.KASPI_0_0_24, restoredInst.provider)
        assertEquals(4, restoredInst.paidMonths)

        val restoredChat = database.chatMessageDao().getRecentMessages(limit = 100).single()
        val decoded = ChatCardMetadataCodec.decode(restoredChat.metadataJson)
        assertEquals(1, decoded.groundedSources.size)
        assertEquals("Kaspi Gold", decoded.groundedSources.first().label)
        assertNotNull(decoded.affordabilityReport)
        assertEquals("iPhone", decoded.affordabilityReport!!.itemTitle)
        assertEquals(AffordabilityVerdict.RISKY, decoded.affordabilityReport!!.verdict)
    }

    // 7. DapterFinanceToolSet analytics parity & installments tool
    @Test
    fun dapterFinanceToolSet_excludesAnalyticsHiddenTxsAndUsesGroupedNetAmount() {
        val now = System.currentTimeMillis()
        val rates = mapOf("KZT" to 1.0, "USD" to 500.0)
        val foodCat = Category(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = TransactionType.EXPENSE)
        val parentExpense = Transaction(id = 10L, accountId = 1L, amount = 100.0, currency = "USD", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Wolt", timestamp = now)
        val kztRefund = Transaction(id = 11L, accountId = 1L, amount = 25_000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 1L, merchant = "Wolt refund", timestamp = now, splitParentId = 10L)
        val excludedTx = Transaction(id = 12L, accountId = 1L, amount = 99_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Wolt internal", timestamp = now, isExcludedFromAnalytics = true)
        val activeBnpl = Installment(id = 5L, title = "Laptop", provider = InstallmentProvider.KASPI_0_0_12, totalAmount = 120_000.0, totalMonths = 12, paidMonths = 2, monthlyPayment = 10_000.0)

        val txs = listOf(parentExpense, kztRefund, excludedTx)
        val state = MainUiState(
            categories = listOf(foodCat),
            transactions = txs,
            installments = listOf(activeBnpl),
            exchangeRates = rates
        )
        val ledger = TurnToolLedger()
        val toolSet = DapterFinanceToolExecutor(state = state, allTransactions = txs, ledger = ledger, nowMillis = now)

        val spendingJson = JSONObject(toolSet.executeToolByName("querySpending", JSONObject().put("query", "Wolt").put("daysBack", 30)))
        assertEquals(1, spendingJson.getInt("matchCount"))
        assertEquals(25_000L, spendingJson.getLong("totalKzt"))

        val breakdownJson = JSONObject(toolSet.executeToolByName("getCategoryBreakdown", JSONObject().put("monthsAgo", 0)))
        assertEquals(25_000L, breakdownJson.getLong("totalExpenseKzt"))

        val instJson = JSONObject(toolSet.executeToolByName("getInstallments", JSONObject()))
        assertEquals(1, instJson.getInt("activeCount"))
        assertEquals(10_000L, instJson.getLong("totalMonthlyKzt"))
        assertEquals(100_000L, instJson.getLong("totalRemainingKzt"))
    }

    // 8. Air-Gapped kill-switch + Cloud Gemini Tools & Vision payload builder
    @Test
    fun googleHydrogenClient_airGappedBlocksNetwork_andBuildsToolsAndVisionPayloads() = runBlocking {
        val airGappedClient = GoogleHydrogenClient(isAirGappedProvider = { true })
        val connResult = airGappedClient.testConnection("dummy-key", AppLanguage.RUSSIAN)
        assertTrue(connResult.isFailure)
        assertTrue(connResult.exceptionOrNull()?.message?.contains("Air-Gapped") == true)

        var threwAirGap = false
        try {
            airGappedClient.generateResponseStream("dummy-key", "sys", emptyList(), "hi").toList()
        } catch (e: IllegalStateException) {
            threwAirGap = e.message?.contains("Air-Gapped") == true
        }
        assertTrue(threwAirGap)

        val airGappedRates = CurrencyRateService(context, isAirGappedProvider = { true })
        assertFalse(airGappedRates.refreshRates())

        // Verify Gemini tools + inlineData Vision payload structure
        val openClient = GoogleHydrogenClient(isAirGappedProvider = { false })
        val payload = openClient.buildRequestPayload(
            systemPrompt = "Finance helper",
            history = emptyList(),
            userMessage = "Check this receipt",
            thinkingLevel = "medium",
            tools = openClient.buildToolDeclarations(),
            imageBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04),
            imageMimeType = "image/jpeg"
        )
        assertTrue(payload.has("tools"))
        val decls = payload.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        assertTrue(decls.length() >= 7)

        val userParts = payload.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        val inlineData = userParts.getJSONObject(0).getJSONObject("inlineData")
        assertEquals("image/jpeg", inlineData.getString("mimeType"))
        assertEquals("AQIDBA==", inlineData.getString("data"))
    }

    // 9. ChatCardMetadataCodec full round-trip (SavingsPlan + HistoryQuery)
    @Test
    fun chatCardMetadataCodec_roundTripsAllRichCardTypes() {
        val msg = ChatMessage(
            author = ChatAuthor.ASSISTANT,
            text = "План накоплений готов",
            timestampMillis = 1_750_000_000_000L,
            hasLiveAiCommentary = true,
            hasGroundingWarning = true,
            groundedSources = listOf(GroundedSourceChip("Еда", "45 000 ₸", "Еда")),
            savingsPlanReport = SavingsPlanReport(
                goalTitle = "Отпуск",
                targetAmountKzt = 600_000.0,
                currency = "KZT",
                horizonDays = 180,
                horizonLabel = "6 мес.",
                requiredPerDayKzt = 3333.0,
                requiredPerWeekKzt = 23_333.0,
                requiredPerMonthKzt = 100_000.0,
                recentMonthlyExpenseKzt = 250_000.0,
                recentMonthlyIncomeKzt = 400_000.0,
                currentMonthlySurplusKzt = 150_000.0,
                trimSuggestions = listOf(SavingsTrimSuggestion("Кафе", 40_000.0, 10_000.0, 25)),
                verdict = SavingsPlanVerdict.ACHIEVABLE,
                summaryText = "Достижимо"
            ),
            queryResult = HistoryQueryResult(
                intent = HistoryQueryIntent.SUM_AND_COUNT,
                title = "Magnum",
                periodLabel = "За месяц",
                totalAmountKzt = 45_000.0,
                matchCount = 3,
                averageAmountKzt = 15_000.0,
                transactionType = TransactionType.EXPENSE,
                topItems = listOf(HistoryQueryMatchItem(1L, "Magnum", "Еда", 15_000.0, "KZT", 15_000.0, TransactionType.EXPENSE, 1_750_000_000_000L)),
                topGroups = listOf(HistoryQueryTopGroup("Magnum", 45_000.0, 3, 50_000.0, "90%", false)),
                filterQueryHint = "Magnum",
                summaryText = "45 000 ₸"
            )
        )

        val encoded = ChatCardMetadataCodec.encode(msg)
        assertNotNull(encoded)
        val decoded = ChatCardMetadataCodec.decode(encoded)
        assertTrue(decoded.hasLiveAiCommentary)
        assertTrue(decoded.hasGroundingWarning)
        assertEquals("Отпуск", decoded.savingsPlanReport?.goalTitle)
        assertEquals(1, decoded.savingsPlanReport?.trimSuggestions?.size)
        assertEquals(HistoryQueryIntent.SUM_AND_COUNT, decoded.queryResult?.intent)
        assertEquals(45_000.0, decoded.queryResult?.totalAmountKzt ?: 0.0, 0.01)
    }

    // 10. Smart Budget 80%/100% deduplication + Anomaly alerts
    @Test
    fun budgetAndAnomalyAlertEvaluator_fires80And100OnceWithoutSpam_andDetectsAnomalies() {
        val evaluator = BudgetAndAnomalyAlertEvaluator(InMemoryBudgetAlertDedupStore())
        val tz = TimeZone.getTimeZone("Asia/Almaty")
        val cal = Calendar.getInstance(tz).apply {
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val baseTime = cal.timeInMillis
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = tz }.format(Date(baseTime))
        val cat = Category(id = 1L, name = "Кофе", iconName = "coffee", colorHex = "#795548", type = TransactionType.EXPENSE)
        val budget = Budget(id = 1L, categoryId = 1L, amountLimit = 10_000.0, monthKey = monthKey)

        // First expense reaches 80% -> WARNING_80 fires
        val tx1 = Transaction(id = 1L, accountId = 1L, amount = 8_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "CoffeeBoom", timestamp = baseTime)
        val alerts1 = evaluator.evaluate(tx1, listOf(tx1), listOf(budget), listOf(cat), timeZone = tz)
        val warn = alerts1.filterIsInstance<SmartFinanceAlert.BudgetThreshold>().single()
        assertEquals(BudgetAlertTier.WARNING_80, warn.tier)

        // Second expense reaches 90% -> WARNING_80 already fired, no duplicate spam
        val tx2 = Transaction(id = 2L, accountId = 1L, amount = 1_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "CoffeeBoom", timestamp = baseTime + 40 * 60_000L)
        val alerts2 = evaluator.evaluate(tx2, listOf(tx1, tx2), listOf(budget), listOf(cat), timeZone = tz)
        assertTrue(alerts2.filterIsInstance<SmartFinanceAlert.BudgetThreshold>().isEmpty())

        // Third expense crosses 100% AND is 3rd CoffeeBoom purchase in 6h -> EXCEEDED_100 + REPEAT_PURCHASE
        val tx3 = Transaction(id = 3L, accountId = 1L, amount = 2_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "CoffeeBoom", timestamp = baseTime + 80 * 60_000L)
        val alerts3 = evaluator.evaluate(tx3, listOf(tx1, tx2, tx3), listOf(budget), listOf(cat), timeZone = tz)
        val exceeded = alerts3.filterIsInstance<SmartFinanceAlert.BudgetThreshold>().single()
        assertEquals(BudgetAlertTier.EXCEEDED_100, exceeded.tier)
        assertTrue(alerts3.filterIsInstance<SmartFinanceAlert.BehavioralAnomaly>().any { it.insight.type == ConscienceInsightType.REPEAT_PURCHASE })

        // Late-night impulse at 01:30 AM
        val nightCal = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 30)
        }
        val nightTx = Transaction(id = 4L, accountId = 1L, amount = 12_000.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Wildberries", timestamp = nightCal.timeInMillis)
        val nightAlerts = evaluator.evaluate(nightTx, listOf(nightTx), emptyList(), listOf(cat), timeZone = tz)
        assertTrue(nightAlerts.filterIsInstance<SmartFinanceAlert.BehavioralAnomaly>().any { it.insight.type == ConscienceInsightType.LATE_NIGHT_IMPULSE })
    }

    // 11. NaturalLanguageExpenseParser RU/KK/EN + currencies + banks
    @Test
    fun naturalLanguageExpenseParser_parsesRuKkEnCurrenciesAccountsAndIncome() {
        val kaspi = Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 100_000.0, bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        val freedom = Account(id = 2L, name = "Freedom SuperCard", type = AccountType.DEBIT_CARD, balance = 50_000.0, bankBrand = BankBrand.FREEDOM, colorHex = "#00A859")
        val halyk = Account(id = 3L, name = "Halyk Black", type = AccountType.DEBIT_CARD, balance = 70_000.0, bankBrand = BankBrand.HALYK, colorHex = "#00805F")
        val categories = listOf(
            Category(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = TransactionType.EXPENSE, keywords = listOf("кофе", "magnum")),
            Category(id = 2L, name = "Транспорт", iconName = "directions_car", colorHex = "#42A5F5", type = TransactionType.EXPENSE, keywords = listOf("такси")),
            Category(id = 3L, name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE, keywords = listOf("openai")),
            Category(id = 9L, name = "Зарплата", iconName = "payments", colorHex = "#4CAF50", type = TransactionType.INCOME, keywords = listOf("зарплата"))
        )
        val accounts = listOf(kaspi, freedom, halyk)

        val p1 = NaturalLanguageExpenseParser.parse("Кофе 1800 с Каспи", accounts, categories)!!
        assertEquals("Кофе", p1.merchant)
        assertEquals(1800.0, p1.amount, 0.01)
        assertEquals("KZT", p1.currency)
        assertEquals(TransactionType.EXPENSE, p1.type)
        assertEquals(1L, p1.accountId)

        val p2 = NaturalLanguageExpenseParser.parse("25,5 usd openai freedom", accounts, categories)!!
        assertEquals(25.5, p2.amount, 0.01)
        assertEquals("USD", p2.currency)
        assertEquals(2L, p2.accountId)
        assertTrue(p2.merchant.equals("Openai", ignoreCase = true))

        val p3 = NaturalLanguageExpenseParser.parse("+150000 зарплата халык", accounts, categories)!!
        assertEquals(150_000.0, p3.amount, 0.01)
        assertEquals(TransactionType.INCOME, p3.type)
        assertEquals(3L, p3.accountId)

        val p4 = NaturalLanguageExpenseParser.parse("Такси 2.5к", accounts, categories)!!
        assertEquals(2500.0, p4.amount, 0.01)
        assertEquals(2L, p4.categoryId)

        val p5 = NaturalLanguageExpenseParser.parse("Magnum 12 500", accounts, categories)!!
        assertEquals(12_500.0, p5.amount, 0.01)
        assertEquals("Magnum", p5.merchant)
    }

    // 12. DashboardQuickNlInputCard interactive UI test
    @Test
    fun dashboardQuickNlInputCard_uiTypeAndOneTapSaveTriggersCallback() {
        val kaspi = Account(id = 7L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 100_000.0, bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        val food = Category(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = TransactionType.EXPENSE, keywords = listOf("кофе"))
        var saved: ParsedNlExpense? = null

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    DashboardQuickNlInputCard(
                        accounts = listOf(kaspi),
                        categories = listOf(food),
                        subcategories = emptyList(),
                        transactions = emptyList(),
                        defaultAccountId = 7L,
                        onConfirmSave = { saved = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("dashboard_nl_input").performTextInput("Кофе 1800 с Каспи")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_nl_confirm_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_nl_save_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(saved)
        assertEquals("Кофе", saved!!.merchant)
        assertEquals(1800.0, saved!!.amount, 0.01)
        assertEquals(7L, saved!!.accountId)
    }

    // 13. FinanceRepository.saveUserSettings full field parity (no silent wipe)
    @Test
    fun userProfileRepositorySave_preservesAllHeaderTimeCostAndRoundUpFields() = runBlocking {
        val richProfile = UserProfile(
            name = "Aigerim",
            themeMode = "DARK",
            headerConfig = HeaderTypographyConfig(
                weight = 700,
                presetName = "Editorial",
                fontChoice = "PLAYFAIR",
                isItalic = true,
                isUppercase = true,
                letterSpacingSp = 0.5f
            ),
            hourlyRate = 7500.0,
            monthlyIncome = 1_200_000.0,
            workingHoursPerWeek = 35,
            enableTimeCostLens = true,
            enableSmartRoundUp = true,
            roundUpStep = 1000,
            roundUpTargetGoalId = 42L,
            virtualRoundUpSaved = 14_500.0,
            totalImpulseSaved = 85_000.0,
            lastCashReconciledTime = 1_750_000_000_000L
        )

        repository.saveUserSettings(richProfile)
        val loaded = repository.getUserSettings()
        assertEquals("Aigerim", loaded.name)
        assertEquals("Editorial", loaded.headerConfig.presetName)
        assertEquals("PLAYFAIR", loaded.headerConfig.fontChoice)
        assertTrue(loaded.headerConfig.isItalic)
        assertTrue(loaded.headerConfig.isUppercase)
        assertEquals(7500.0, loaded.hourlyRate, 0.01)
        assertEquals(1_200_000.0, loaded.monthlyIncome, 0.01)
        assertEquals(35, loaded.workingHoursPerWeek)
        assertTrue(loaded.enableSmartRoundUp)
        assertEquals(1000, loaded.roundUpStep)
        assertEquals(42L, loaded.roundUpTargetGoalId)
        assertEquals(14_500.0, loaded.virtualRoundUpSaved, 0.01)
        assertEquals(85_000.0, loaded.totalImpulseSaved, 0.01)
    }

    // 14. BudgetsScreen Installments tab displays cards and triggers 1-tap Pay callback
    @Test
    fun budgetsScreen_installmentsTabDisplaysCardsAndTriggersPayCallback() {
        val inst = Installment(
            id = 10L,
            title = "iPhone 17 Pro",
            provider = InstallmentProvider.KASPI_0_0_12,
            totalAmount = 600_000.0,
            totalMonths = 12,
            paidMonths = 3,
            monthlyPayment = 50_000.0
        )
        var paidId: Long? = null
        val uiState = MainUiState(
            installments = listOf(inst),
            userProfile = UserProfile(appLanguage = "ru")
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    BudgetsScreen(
                        state = uiState,
                        onAddBudgetClick = {},
                        onDeleteBudget = {},
                        onAddRecurringClick = {},
                        onExecuteRecurring = {},
                        onDeleteRecurring = {},
                        onRecordInstallmentPayment = { paidId = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("budgets_tab_installments").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("installments_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("installment_card_10").assertIsDisplayed()
        composeTestRule.onNodeWithTag("installment_pay_btn_10").performClick()
        composeTestRule.waitForIdle()

        assertEquals(10L, paidId)
    }

    // 15. CategoryVisualRegistry deduplication, expanded icons & HSV palette conversion
    @Test
    fun categoryVisualRegistry_hasNoDuplicateIcons_expandedCatalog_andValidHsvRoundTrip() {
        val icons = CategoryVisualRegistry.icons
        assertTrue("Expected >= 50 unique icons, got ${icons.size}", icons.size >= 50)
        val distinctVectors = icons.map { it.icon }.distinct()
        assertEquals("Duplicate visual icon glyphs detected!", icons.size, distinctVectors.size)
        val distinctKeys = icons.map { it.key }.distinct()
        assertEquals("Duplicate icon keys detected!", icons.size, distinctKeys.size)
        // Legacy alias still resolves
        assertEquals(CategoryVisualRegistry.getIcon("shopping_cart"), CategoryVisualRegistry.getIcon("local_grocery_store"))
        // Custom HSV <-> Hex conversion
        val hex = CategoryVisualRegistry.hsvToHex(200f, 0.8f, 0.9f)
        assertTrue(hex.startsWith("#") && hex.length == 7)
        val hsv = CategoryVisualRegistry.hexToHsv(hex)
        assertEquals(200f, hsv[0], 3f)
    }

    // 16. CashbackAutoGrouper (time + text) and end-to-end auto-grouping on bank push
    @Test
    fun cashbackAutoGrouper_matchesByTextAndTime_andAutoGroupsInNotificationIngestion() = runBlocking {
        val t0 = 1_750_000_000_000L
        val magnumExpense = Transaction(
            id = 1L, accountId = 10L, amount = 10_000.0, type = TransactionType.EXPENSE,
            categoryId = 1L, merchant = "Magnum Cash & Carry", timestamp = t0
        )
        val coffeeExpense = Transaction(
            id = 2L, accountId = 10L, amount = 2_000.0, type = TransactionType.EXPENSE,
            categoryId = 1L, merchant = "Starbucks", timestamp = t0 + 30 * 60_000L
        )
        // Cashback arrives 3 hours later mentioning Magnum -> text+time match picks Magnum (not closer Starbucks)
        val magnumCashback = Transaction(
            id = 3L, accountId = 10L, amount = 500.0, type = TransactionType.INCOME,
            categoryId = 9L, merchant = "Кэшбэк Magnum", note = "Бонус за покупку в Magnum",
            timestamp = t0 + 3 * 3600_000L
        )
        val matchedByText = CashbackAutoGrouper.findMatchingParentExpense(
            cashbackTx = magnumCashback,
            candidates = listOf(magnumExpense, coffeeExpense)
        )
        assertEquals(1L, matchedByText?.id)

        // Generic cashback ("Кэшбэк") 40s after Starbucks on same account -> time proximity match picks Starbucks
        val genericCashback = Transaction(
            id = 4L, accountId = 10L, amount = 100.0, type = TransactionType.INCOME,
            categoryId = 9L, merchant = "Кэшбэк", timestamp = coffeeExpense.timestamp + 40_000L
        )
        val matchedByTime = CashbackAutoGrouper.findMatchingParentExpense(
            cashbackTx = genericCashback,
            candidates = listOf(magnumExpense, coffeeExpense)
        )
        assertEquals(2L, matchedByTime?.id)

        // End-to-end auto-grouping inside BankNotificationIngestionUseCase
        database.categoryDao().insertCategory(CategoryEntity(id = 1L, name = "Еда", iconName = "restaurant", colorHex = "#FF7043", type = "EXPENSE"))
        database.categoryDao().insertCategory(CategoryEntity(id = 9L, name = "Доход", iconName = "payments", colorHex = "#4CAF50", type = "INCOME"))
        database.accountDao().insertAccount(
            AccountEntity(id = 10L, name = "Freedom", type = "DEBIT_CARD", balance = 100_000.0, currency = "KZT", bankBrand = "FREEDOM", colorHex = "#00A859")
        )
        val useCase = app.dapter.finance.domain.usecase.BankNotificationIngestionUseCase(repository = repository)
        useCase.ingest(
            app.dapter.finance.data.notification.ParsedNotificationResult(
                bankBrand = BankBrand.FREEDOM,
                amount = 12_000.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                merchant = "Zara",
                cardLastFour = null,
                timestamp = t0,
                rawText = "Покупка 12 000 ₸ Zara",
                suggestedCategoryId = 1L
            )
        )
        useCase.ingest(
            app.dapter.finance.data.notification.ParsedNotificationResult(
                bankBrand = BankBrand.FREEDOM,
                amount = 600.0,
                currency = "KZT",
                type = TransactionType.INCOME,
                merchant = "Кэшбэк",
                cardLastFour = null,
                timestamp = t0 + 35_000L,
                rawText = "Начислен кэшбэк 600 ₸ за покупку Zara",
                suggestedCategoryId = 9L
            )
        )
        val stored = repository.getAllTransactionsSync().sortedBy { it.timestamp }
        assertEquals(2, stored.size)
        val expStored = stored.first { it.type == TransactionType.EXPENSE }
        val cbStored = stored.first { it.type == TransactionType.INCOME }
        assertEquals(expStored.id, cbStored.splitParentId)
    }

    // 17. TransactionDetailView omits redundant "КАТЕГОРИЯ" and "СЧЁТ" eyebrow labels
    @Test
    fun transactionDetailView_hidesRedundantCategoryAndAccountHeaderLabels() {
        val cat = Category(id = 4L, name = "Шопинг", iconName = "checkroom", colorHex = "#E91E63", type = TransactionType.EXPENSE)
        val acc = Account(id = 2L, name = "Freedom", type = AccountType.DEBIT_CARD, balance = 134_969.1, bankBrand = BankBrand.FREEDOM, colorHex = "#00A859")
        val tx = Transaction(id = 99L, accountId = 2L, amount = 15_000.0, type = TransactionType.EXPENSE, categoryId = 4L, merchant = "Zara", timestamp = System.currentTimeMillis())

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    TransactionDetailView(
                        transaction = tx,
                        category = cat,
                        account = acc,
                        toAccount = null,
                        onBack = {},
                        onDelete = {}
                    )
                }
            }
        }

        composeTestRule.onNode(androidx.compose.ui.test.hasText("Шопинг")).assertIsDisplayed()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Freedom")).assertIsDisplayed()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("КАТЕГОРИЯ")).assertDoesNotExist()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("СЧЁТ")).assertDoesNotExist()
    }

    // 18. Regression: updating a category (e.g., color/icon/name) must NOT cascade-delete its subcategories
    @Test
    fun updateCategory_preservesSubcategories_withoutCascadeDelete() = runBlocking {
        val categoryId = repository.insertCategory(
            Category(
                id = 0L,
                name = "Шопинг",
                iconName = "checkroom",
                colorHex = "#E91E63",
                type = TransactionType.EXPENSE,
                keywords = listOf("zara", "hm")
            )
        )
        val sub1Id = repository.insertSubcategory(
            Subcategory(id = 0L, categoryId = categoryId, name = "Одежда", iconName = "checkroom", keywords = listOf("zara"))
        )
        val sub2Id = repository.insertSubcategory(
            Subcategory(id = 0L, categoryId = categoryId, name = "Обувь", iconName = "shopping_bag", keywords = listOf("nike"))
        )

        val beforeUpdate = repository.getAllSubcategoriesSync().filter { it.categoryId == categoryId }
        assertEquals(2, beforeUpdate.size)

        val original = repository.getAllCategoriesSync().first { it.id == categoryId }
        repository.updateCategory(original.copy(colorHex = "#2196F3"))

        val updatedCat = repository.getAllCategoriesSync().first { it.id == categoryId }
        assertEquals("#2196F3", updatedCat.colorHex)
        assertEquals(listOf("zara", "hm"), updatedCat.keywords)

        val afterUpdate = database.subcategoryDao().getSubcategoriesForCategorySync(categoryId)
        assertEquals(
            "Subcategories must not be cascade-deleted when updating category color!",
            setOf(sub1Id, sub2Id),
            afterUpdate.map { it.id }.toSet()
        )
    }

    // 19. Bulk subcategory assignment updates matching transactions (including ones already in same category) & escapes SQL LIKE wildcards
    @Test
    fun bulkUpdateSubcategoryForTransactions_assignsSubcategory_andEscapesLikeWildcards() = runBlocking {
        val catId = repository.insertCategory(
            Category(id = 0L, name = "Развлечения", iconName = "movie", colorHex = "#FBC02D", type = TransactionType.EXPENSE)
        )
        val subId = repository.insertSubcategory(
            Subcategory(id = 0L, categoryId = catId, name = "Игры", iconName = "sports_esports", keywords = listOf("steam"))
        )
        val accId = database.accountDao().insertAccount(
            AccountEntity(id = 0L, name = "Kaspi", type = "DEBIT_CARD", balance = 100_000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635")
        )
        val txInCat = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = catId, subcategoryId = null, merchant = "Steam_Store 100%", timestamp = 1_000L)
        )
        val txUnrelated = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 2000.0, type = TransactionType.EXPENSE, categoryId = catId, subcategoryId = null, merchant = "SteamStore", timestamp = 2_000L)
        )

        val updatedCount = repository.bulkUpdateSubcategoryForTransactions(catId, subId, "Steam_Store 100%")
        assertEquals(1, updatedCount)
        assertEquals(subId, database.transactionDao().getTransactionById(txInCat)?.subcategoryId)
        assertEquals(null, database.transactionDao().getTransactionById(txUnrelated)?.subcategoryId)
    }

    // 20. Smart recategorization reassigns missing & orphaned subcategoryIds and matches keywords across full text despite null history
    @Test
    fun smartRecategorization_assignsOrphanedAndUnassignedTransactions_intoNewSubcategories() = runBlocking {
        val otherCatId = repository.insertCategory(
            Category(id = 0L, name = "Другое", iconName = "category", colorHex = "#9E9E9E", type = TransactionType.EXPENSE)
        )
        val entCatId = repository.insertCategory(
            Category(id = 0L, name = "Развлечения", iconName = "movie", colorHex = "#FBC02D", type = TransactionType.EXPENSE, keywords = listOf("steam", "netflix"))
        )
        val gamesSubId = repository.insertSubcategory(
            Subcategory(id = 0L, categoryId = entCatId, name = "Игры", iconName = "sports_esports", keywords = listOf("steam"))
        )
        val subsSubId = repository.insertSubcategory(
            Subcategory(id = 0L, categoryId = entCatId, name = "Подписки и стриминг", iconName = "subscriptions", keywords = listOf("netflix"))
        )
        val accId = database.accountDao().insertAccount(
            AccountEntity(id = 0L, name = "Kaspi", type = "DEBIT_CARD", balance = 100_000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635")
        )

        val steamOld1 = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 3000.0, type = TransactionType.EXPENSE, categoryId = entCatId, subcategoryId = null, merchant = "Steam", timestamp = 1_000L)
        )
        val steamOld2 = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 4000.0, type = TransactionType.EXPENSE, categoryId = entCatId, subcategoryId = null, merchant = "Steam", timestamp = 2_000L)
        )
        val steamOrphan = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = entCatId, subcategoryId = 999L, merchant = "Steam", timestamp = 3_000L)
        )
        val netflixOther = repository.insertTransaction(
            Transaction(id = 0L, accountId = accId, amount = 6000.0, type = TransactionType.EXPENSE, categoryId = otherCatId, subcategoryId = null, merchant = "Оплата сервиса", rawNotificationText = "Покупка 6000 KZT", note = "netflix monthly", timestamp = 4_000L)
        )

        val beforeCount = app.dapter.finance.presentation.viewmodel.MainUiStateCalculations.computeUnassignedTransactionsCount(
            repository.getAllTransactionsSync(),
            repository.getAllCategoriesSync(),
            repository.getAllSubcategoriesSync()
        )
        assertEquals(4, beforeCount)

        val outcome = app.dapter.finance.domain.usecase.TransactionRecategorizationCoordinator(repository).execute()
        assertEquals(4, outcome.updatedCount)
        assertEquals(gamesSubId, database.transactionDao().getTransactionById(steamOld1)?.subcategoryId)
        assertEquals(gamesSubId, database.transactionDao().getTransactionById(steamOld2)?.subcategoryId)
        assertEquals(gamesSubId, database.transactionDao().getTransactionById(steamOrphan)?.subcategoryId)
        val updatedNetflix = database.transactionDao().getTransactionById(netflixOther)
        assertEquals(entCatId, updatedNetflix?.categoryId)
        assertEquals(subsSubId, updatedNetflix?.subcategoryId)

        val afterCount = app.dapter.finance.presentation.viewmodel.MainUiStateCalculations.computeUnassignedTransactionsCount(
            repository.getAllTransactionsSync(),
            repository.getAllCategoriesSync(),
            repository.getAllSubcategoriesSync()
        )
        assertEquals(0, afterCount)
    }
}
