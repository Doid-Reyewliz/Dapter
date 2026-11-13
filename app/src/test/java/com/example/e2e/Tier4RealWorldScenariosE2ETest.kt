package com.example.e2e

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import com.example.FinOfflineApp
import com.example.MainActivity
import com.example.data.ai.MediaPipeLlmEngine
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationExtractor
import com.example.data.notification.NotificationHelper
import com.example.data.repository.FinanceRepository
import com.example.data.worker.RecurringPaymentWorker
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LocalLlmEngine
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.Category
import com.example.domain.model.DailyAllowanceCalculator
import com.example.domain.model.PaceStatus
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import com.example.domain.rules.SmartRulesEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tier 4 Opaque-Box Real-World End-to-End Scenarios.
 * Exercises complete multi-step user journeys across the full Dapter stack.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier4RealWorldScenariosE2ETest {

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var llmEngine: LocalLlmEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BankNotificationExtractor.clearDeduplicationCache()
        NotificationHelper.createNotificationChannels(context)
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
        llmEngine = MediaPipeLlmEngine(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun currentMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    @Test
    fun scenario1_kaspiAndHalykMultiBankDayInTheLife() = runBlocking {
        val kaspiId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 200_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val halykId = repository.insertAccount(
            Account(
                name = "Halyk Bank",
                type = AccountType.DEBIT_CARD,
                balance = 150_000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = BankBrand.HALYK.defaultColorHex
            )
        )
        val groceriesCatId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        val financeCatId = repository.insertCategory(
            Category(name = "Переводы и Финансы", iconName = "swap_horiz", colorHex = "#2196F3", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = groceriesCatId,
            categoryIds = listOf(groceriesCatId, financeCatId),
            amountLimit = 120_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT,
            title = "Дневные расходы"
        )
        repository.insertBudget(budget)

        repository.insertSmartRule(
            SmartRule(
                name = "Block Credit Spam",
                isEnabled = true,
                matchMode = MatchMode.ANY,
                conditions = listOf(
                    RuleCondition(
                        type = ConditionType.SMS_TEXT,
                        operator = ConditionOperator.CONTAINS,
                        value = "Кредит под 0%"
                    )
                ),
                actions = listOf(RuleAction(type = ActionType.BLOCK_TRANSACTION))
            )
        )
        val rules = repository.observeSmartRules().first()
        val now = System.currentTimeMillis()

        data class IncomingPush(val pkg: String, val title: String, val text: String, val accId: Long, val catId: Long, val ts: Long)
        val dayEvents = listOf(
            IncomingPush("kz.kaspi.mobile", "Покупка: 12 500 ₸", "Magnum. Доступно: 187 500 ₸", kaspiId, groceriesCatId, now - 7_200_000L),
            IncomingPush("kz.halykbank.mobile", "Перевод: 25 000 ₸", "Перевод клиенту. Остаток: 125 000 KZT", halykId, financeCatId, now - 3_600_000L),
            IncomingPush("kz.kaspi.mobile", "Снятие наличных: 20 000 ₸", "Банкомат. Доступно: 167 500 ₸", kaspiId, financeCatId, now - 1_800_000L),
            IncomingPush("kz.kaspi.mobile", "Оплата: 500 000 ₸", "Кредит под 0% только сегодня!", kaspiId, financeCatId, now - 600_000L)
        )

        for (event in dayEvents) {
            BankNotificationExtractor.clearDeduplicationCache()
            val parsed = BankNotificationExtractor.parseNotification(event.pkg, event.title, event.text)
            assertNotNull("Expected notification to parse: ${event.title}", parsed)
            val eval = SmartRulesEngine.evaluate(parsed!!, rules)
            if (eval.isBlocked) continue

            repository.insertTransaction(
                Transaction(
                    accountId = event.accId,
                    amount = parsed.amount,
                    currency = parsed.currency,
                    type = parsed.type,
                    categoryId = eval.overrideCategoryId ?: event.catId,
                    merchant = parsed.merchant,
                    timestamp = event.ts,
                    isAutoCaptured = true,
                    rawNotificationText = parsed.rawText
                )
            )
            parsed.accountBalance?.let { bal ->
                repository.setAccountBalance(event.accId, bal)
                repository.recordBalanceSnapshot(event.accId, bal, parsed.currency, parsed.bankBrand.name, event.ts)
            }
        }

        val txs = repository.getAllTransactionsSync()
        val kaspiAcc = repository.getAccountById(kaspiId)!!
        val halykAcc = repository.getAccountById(halykId)!!
        val snapshots = repository.observeBalanceHistory().first()

        assertEquals("Spam SMS must be blocked, leaving 3 transactions", 3, txs.size)
        assertEquals(167_500.0, kaspiAcc.balance, 0.01)
        assertEquals(125_000.0, halykAcc.balance, 0.01)
        assertEquals(292_500.0, kaspiAcc.balance + halykAcc.balance, 0.01)
        assertEquals(3, snapshots.size)

        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 15) }
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                txs.filter { it.categoryId in b.effectiveCategoryIds }.sumOf { it.amount }
            },
            calendar = cal
        )
        assertEquals(57_500.0, summary.totalSpentOnLimits, 0.01)
        assertEquals(62_500.0, summary.remainingBudget, 0.01)
        assertTrue(summary.dailyAllowance > 0.0)
    }

    @Test
    fun scenario2_subscriptionDiscoveryPromotionAdvanceAlertAndAiQuery() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 150_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val subsCatId = repository.insertCategory(
            Category(name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE)
        )

        val now = System.currentTimeMillis()
        // 3 monthly charges ending 29 days ago -> next charge due in ~1 day
        for (daysAgo in listOf(89L, 59L, 29L)) {
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = 6_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = subsCatId,
                    merchant = "Netflix",
                    timestamp = now - daysAgo * 86_400_000L
                )
            )
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = 2_900.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = subsCatId,
                    merchant = "Spotify",
                    timestamp = now - daysAgo * 86_400_000L
                )
            )
        }

        val txs = repository.getAllTransactionsSync()
        val report = LeakHunterEngine.analyze(txs)
        val netflix = report.subscriptions.firstOrNull { it.merchant.equals("Netflix", ignoreCase = true) }
        val spotify = report.subscriptions.firstOrNull { it.merchant.equals("Spotify", ignoreCase = true) }
        assertNotNull(netflix)
        assertNotNull(spotify)
        assertEquals(3, netflix!!.occurrenceCount)
        assertEquals(30, netflix.cycleDays)
        assertTrue(netflix.confidence > 0.7f)

        // User promotes Netflix to a RecurringRule
        val promotedRule = RecurringRule(
            accountId = accountId,
            title = netflix.merchant,
            amount = netflix.averageAmount,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = netflix.nextPaymentTimestamp,
            categoryId = subsCatId,
            isAutoRecord = true
        )
        repository.insertRecurringRule(promotedRule)
        val savedRules = repository.allRecurringRules.first()
        assertEquals(1, savedRules.size)

        (context as? FinOfflineApp)?.let { app ->
            val appAccId = app.repository.insertAccount(
                Account(
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    balance = 150_000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = BankBrand.KASPI.defaultColorHex
                )
            )
            app.repository.insertRecurringRule(
                promotedRule.copy(
                    accountId = appAccId,
                    nextDueDate = now + 24 * 3_600_000L,
                    isAutoRecord = false
                )
            )
        }

        // Calendar projection shows upcoming Netflix charge within 1-2 day advance alert window
        val upcoming = LeakHunterEngine.projectCalendarEvents(
            subscriptions = listOf(spotify!!),
            rules = savedRules,
            fromTimestamp = now,
            toTimestamp = now + 7 * 86_400_000L
        )
        assertTrue(upcoming.any { it.title.equals("Netflix", ignoreCase = true) })

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        val workerResult = RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp)
        assertEquals(ListenableWorker.Result.success(), workerResult)
        assertTrue(
            "Expected 1-2 day advance push notification for Netflix",
            shadowNm.allNotifications.any { notif ->
                val title = notif.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = notif.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                (title + text).contains("Netflix", ignoreCase = true)
            }
        )

        val finContext = FinancialContextBuilder.build(
            transactions = txs,
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = report.subscriptions,
            budgets = emptyList(),
            nowMillis = now
        )
        val aiAnswer = llmEngine.generateAnswer("Какая самая крупная подписка?", finContext)
        assertTrue(aiAnswer.answer.contains("Netflix", ignoreCase = true))
        assertTrue(aiAnswer.answer.contains("6500") || aiAnswer.answer.contains("6 500"))
    }

    @Test
    fun scenario3_smartRulesBuilderSandboxToLivePipelineAndAi() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 90_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val fastFoodId = repository.insertCategory(
            Category(name = "Фастфуд", iconName = "fastfood", colorHex = "#FF7043", type = TransactionType.EXPENSE)
        )

        // 1. User builds rule: MERCHANT CONTAINS 'Glovo' AND AMOUNT > 3000 -> SET_CATEGORY 'Фастфуд' + APPEND_NOTE 'Доставка'
        val glovoRule = SmartRule(
            name = "Glovo Delivery",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(type = ConditionType.MERCHANT, operator = ConditionOperator.CONTAINS, value = "Glovo"),
                RuleCondition(type = ConditionType.AMOUNT, operator = ConditionOperator.GREATER_THAN, value = "3000")
            ),
            actions = listOf(
                RuleAction(type = ActionType.SET_CATEGORY, targetCategoryId = fastFoodId),
                RuleAction(type = ActionType.APPEND_NOTE, noteText = "Доставка")
            )
        )
        repository.insertSmartRule(glovoRule)
        val persistedRules = repository.observeSmartRules().first()
        assertEquals(1, persistedRules.size)

        // 2. Sandbox test with matching amount (> 3000) and non-matching amount (<= 3000)
        val sandboxSmall = BankNotificationExtractor.parseNotificationText("Покупка: 2 500 ₸ Glovo", BankBrand.KASPI)!!
        val sandboxSmallEval = SmartRulesEngine.evaluate(sandboxSmall, persistedRules)
        assertTrue(sandboxSmallEval.matchedRuleIds.isEmpty())

        val sandboxLarge = BankNotificationExtractor.parseNotificationText("Покупка: 4 200 ₸ Glovo", BankBrand.KASPI)!!
        val sandboxLargeEval = SmartRulesEngine.evaluate(sandboxLarge, persistedRules)
        assertEquals(fastFoodId, sandboxLargeEval.overrideCategoryId)
        assertTrue(sandboxLargeEval.appendedNotes.contains("Доставка"))

        // 3. Live notification triggers rule and inserts transaction
        BankNotificationExtractor.clearDeduplicationCache()
        val liveParsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 4 200 ₸",
            text = "Glovo. Доступно: 85 800 ₸"
        )!!
        val liveEval = SmartRulesEngine.evaluate(liveParsed, persistedRules)
        assertFalse(liveEval.isBlocked)
        assertEquals(fastFoodId, liveEval.overrideCategoryId)

        val now = System.currentTimeMillis()
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = liveParsed.amount,
                type = liveParsed.type,
                categoryId = liveEval.overrideCategoryId!!,
                merchant = liveParsed.merchant,
                timestamp = now - 86_400_000L,
                note = liveEval.appendedNotes.joinToString("; ")
            )
        )

        val finContext = FinancialContextBuilder.build(
            transactions = repository.getAllTransactionsSync(),
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )
        val aiAnswer = llmEngine.generateAnswer("Сколько ушло на фастфуд на прошлой неделе?", finContext)
        assertTrue(aiAnswer.answer.contains("4200") || aiAnswer.answer.contains("4 200"))
    }

    @Test
    fun scenario4_monthEndBudgetCrunchAndGlanceQuickAdd() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 50_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Еда", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = catId,
            amountLimit = 60_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT,
            title = "Месячный лимит"
        )
        repository.insertBudget(budget)
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = 48_000.0,
                type = TransactionType.EXPENSE,
                categoryId = catId,
                merchant = "Supermarket"
            )
        )

        // Day 28 of a 30-day month -> 3 remaining days
        val monthEndCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.APRIL) // 30 days
            set(Calendar.DAY_OF_MONTH, 28)
        }
        val initialPace = DailyAllowanceCalculator.calculateBudgetPace(
            budget = budget,
            spentAmount = 48_000.0,
            dayOfMonth = 28,
            totalDaysInMonth = 30
        )
        val initialSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 48_000.0 },
            calendar = monthEndCal
        )
        assertEquals(3, initialSummary.remainingDaysInMonth)
        assertEquals(12_000.0, initialSummary.remainingBudget, 0.01)
        assertEquals(4_000.0, initialSummary.dailyAllowance, 0.01)
        assertEquals(PaceStatus.ON_TRACK, initialPace.status)

        // User taps Glance widget quick-add button -> Intent shortcut_action = "quick_expense"
        val quickAddIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("shortcut_action", "quick_expense")
        }
        assertEquals("quick_expense", quickAddIntent.getStringExtra("shortcut_action"))

        // User records 15 000 KZT expense via quick-add
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = 15_000.0,
                type = TransactionType.EXPENSE,
                categoryId = catId,
                merchant = "Quick Expense"
            )
        )
        val totalSpent = repository.getAllTransactionsSync().sumOf { it.amount }
        val updatedPace = DailyAllowanceCalculator.calculateBudgetPace(
            budget = budget,
            spentAmount = totalSpent,
            dayOfMonth = 28,
            totalDaysInMonth = 30
        )
        val updatedSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { totalSpent },
            calendar = monthEndCal
        )

        assertEquals(PaceStatus.EXCEEDED, updatedPace.status)
        assertEquals(-3_000.0, updatedSummary.remainingBudget, 0.01)
        assertEquals(0.0, updatedSummary.dailyAllowance, 0.01)
    }

    @Test
    fun scenario5_offlinePrivacyFirstFinancialAudit() = runBlocking {
        val kaspiId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 240_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val halykId = repository.insertAccount(
            Account(
                name = "Halyk Deposit",
                type = AccountType.SAVINGS,
                balance = 500_000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = BankBrand.HALYK.defaultColorHex
            )
        )
        val groceriesId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        val subsId = repository.insertCategory(
            Category(name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE)
        )

        val now = System.currentTimeMillis()
        repository.insertTransaction(
            Transaction(accountId = kaspiId, amount = 32_000.0, type = TransactionType.EXPENSE, categoryId = groceriesId, merchant = "Magnum", timestamp = now - 2 * 86_400_000L)
        )
        repository.insertTransaction(
            Transaction(accountId = kaspiId, amount = 4_900.0, type = TransactionType.EXPENSE, categoryId = subsId, merchant = "YouTube Premium", timestamp = now - 86_400_000L)
        )
        repository.recordBalanceSnapshot(kaspiId, 240_000.0, "KZT", "KASPI_PUSH", now - 3_600_000L)
        repository.recordBalanceSnapshot(halykId, 500_000.0, "KZT", "MANUAL", now)

        repository.insertRecurringRule(
            RecurringRule(
                accountId = kaspiId,
                title = "Home Internet",
                amount = 7_500.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 2 * 86_400_000L,
                categoryId = subsId,
                isAutoRecord = true
            )
        )

        val finContext = FinancialContextBuilder.build(
            transactions = repository.getAllTransactionsSync(),
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        val spendAnswer = llmEngine.generateAnswer("Сколько ушло на продукты?", finContext)
        val balanceAnswer = llmEngine.generateAnswer("Какой текущий баланс на счетах?", finContext)
        val history = repository.observeBalanceHistory().first()

        assertTrue(spendAnswer.answer.isNotBlank())
        assertTrue(spendAnswer.answer.contains("32") || spendAnswer.answer.contains("Продукты", ignoreCase = true))
        assertTrue(balanceAnswer.answer.isNotBlank())
        assertTrue(balanceAnswer.answer.contains("740") || balanceAnswer.answer.contains("240") || balanceAnswer.answer.contains("500"))
        assertEquals(2, history.size)
        assertTrue(history[0].timestamp <= history[1].timestamp)
    }
}
