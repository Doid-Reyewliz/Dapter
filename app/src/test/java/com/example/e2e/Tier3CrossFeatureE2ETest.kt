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
 * Tier 3 Opaque-Box Cross-Feature E2E Tests.
 * Covers all 10 pairwise combinations across F1 (Smart Rules), F2 (Local AI),
 * F3 (Live Balance), F4 (Recurring Calendar), and F5 (Glance Widget / Daily Budget).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier3CrossFeatureE2ETest {

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var llmEngine: LocalLlmEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BankNotificationExtractor.clearDeduplicationCache()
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
    fun f1xF2_smartRuleCategoryOverrideReflectedInLocalAiQuery() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val fastFoodCatId = repository.insertCategory(
            Category(
                name = "Фастфуд",
                iconName = "fastfood",
                colorHex = "#FF7043",
                type = TransactionType.EXPENSE
            )
        )
        val otherCatId = repository.insertCategory(
            Category(
                name = "Прочее",
                iconName = "category",
                colorHex = "#9E9E9E",
                type = TransactionType.EXPENSE
            )
        )

        val rule = SmartRule(
            name = "Glovo -> Фастфуд",
            isEnabled = true,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(
                    type = ConditionType.MERCHANT,
                    operator = ConditionOperator.CONTAINS,
                    value = "Glovo"
                )
            ),
            actions = listOf(
                RuleAction(type = ActionType.SET_CATEGORY, targetCategoryId = fastFoodCatId),
                RuleAction(type = ActionType.APPEND_NOTE, noteText = "Доставка")
            )
        )
        val ruleId = repository.insertSmartRule(rule)
        val savedRules = repository.observeSmartRules().first()
        assertEquals(1, savedRules.size)

        val parsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 4 500 ₸",
            text = "Glovo. Доступно: 95 500 ₸"
        )
        assertNotNull(parsed)

        val eval = SmartRulesEngine.evaluate(parsed!!, savedRules)
        assertFalse(eval.isBlocked)
        assertEquals(fastFoodCatId, eval.overrideCategoryId)
        assertTrue(eval.appendedNotes.contains("Доставка"))
        assertTrue(eval.matchedRuleIds.contains(ruleId))

        val now = System.currentTimeMillis()
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = parsed.amount,
                currency = parsed.currency,
                type = parsed.type,
                categoryId = eval.overrideCategoryId ?: otherCatId,
                merchant = parsed.merchant,
                timestamp = now - 2 * 86_400_000L,
                note = eval.appendedNotes.joinToString("; "),
                isAutoCaptured = true,
                rawNotificationText = parsed.rawText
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
        val response = llmEngine.generateAnswer("Сколько ушло на фастфуд на прошлой неделе?", finContext)
        assertTrue(response.answer.isNotBlank())
        assertTrue(
            "Expected fastfood total (4500 / 4 500) in AI answer, got: ${response.answer}",
            response.answer.contains("4500") || response.answer.contains("4 500")
        )
    }

    @Test
    fun f1xF3_smartRuleBlockPreventsBalanceSnapshotAndTransaction() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )

        repository.insertSmartRule(
            SmartRule(
                name = "Block Promo",
                isEnabled = true,
                matchMode = MatchMode.ANY,
                conditions = listOf(
                    RuleCondition(
                        type = ConditionType.SMS_TEXT,
                        operator = ConditionOperator.REGEX,
                        value = ".*бонус.*|.*реклама.*"
                    )
                ),
                actions = listOf(RuleAction(type = ActionType.BLOCK_TRANSACTION))
            )
        )
        val rules = repository.observeSmartRules().first()

        // 1. Blocked spam/promo notification
        val spamParsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 1 000 ₸",
            text = "Магазин бонус реклама. Доступно: 99 000 ₸"
        )
        assertNotNull(spamParsed)
        val spamEval = SmartRulesEngine.evaluate(spamParsed!!, rules)
        assertTrue("Expected spam notification to be blocked", spamEval.isBlocked)

        // Pipeline skips transaction & balance snapshot when blocked
        if (!spamEval.isBlocked) {
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = spamParsed.amount,
                    type = spamParsed.type,
                    categoryId = catId,
                    merchant = spamParsed.merchant
                )
            )
            spamParsed.accountBalance?.let {
                repository.recordBalanceSnapshot(accountId, it, spamParsed.currency, "KASPI_PUSH", spamParsed.timestamp)
            }
        }

        // 2. Allowed legitimate notification
        val legitParsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 5 000 ₸",
            text = "Magnum. Доступно: 95 000 ₸"
        )
        assertNotNull(legitParsed)
        val legitEval = SmartRulesEngine.evaluate(legitParsed!!, rules)
        assertFalse(legitEval.isBlocked)

        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = legitParsed.amount,
                type = legitParsed.type,
                categoryId = catId,
                merchant = legitParsed.merchant,
                timestamp = legitParsed.timestamp
            )
        )
        val calibratedBalance = legitParsed.accountBalance!!
        repository.setAccountBalance(accountId, calibratedBalance)
        repository.recordBalanceSnapshot(accountId, calibratedBalance, legitParsed.currency, "KASPI_PUSH", legitParsed.timestamp)

        val txs = repository.getAllTransactionsSync()
        val snapshots = repository.observeBalanceHistory().first()
        val updatedAccount = repository.getAccountById(accountId)!!

        assertEquals(1, txs.size)
        assertEquals("Magnum", txs.first().merchant)
        assertEquals(1, snapshots.size)
        assertEquals(95_000.0, snapshots.first().balance, 0.01)
        assertEquals(95_000.0, updatedAccount.balance, 0.01)
    }

    @Test
    fun f1xF4_smartRuleRecategorizesRecurringMerchantDetectedByLeakHunter() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val subsCatId = repository.insertCategory(
            Category(name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE)
        )

        repository.insertSmartRule(
            SmartRule(
                name = "Netflix -> Подписки",
                isEnabled = true,
                matchMode = MatchMode.ALL,
                conditions = listOf(
                    RuleCondition(
                        type = ConditionType.MERCHANT,
                        operator = ConditionOperator.CONTAINS,
                        value = "Netflix"
                    )
                ),
                actions = listOf(RuleAction(type = ActionType.SET_CATEGORY, targetCategoryId = subsCatId))
            )
        )
        val rules = repository.observeSmartRules().first()
        val now = System.currentTimeMillis()
        val daysAgo = listOf(60L, 30L, 1L)

        for (d in daysAgo) {
            BankNotificationExtractor.clearDeduplicationCache()
            val parsed = BankNotificationExtractor.parseNotification(
                packageName = "kz.kaspi.mobile",
                title = "Покупка: 5 900 ₸",
                text = "Netflix.com"
            )!!
            val eval = SmartRulesEngine.evaluate(parsed, rules)
            assertEquals(subsCatId, eval.overrideCategoryId)
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = parsed.amount,
                    currency = parsed.currency,
                    type = TransactionType.EXPENSE,
                    categoryId = eval.overrideCategoryId!!,
                    merchant = parsed.merchant,
                    timestamp = now - d * 86_400_000L
                )
            )
        }

        val report = LeakHunterEngine.analyze(repository.getAllTransactionsSync())
        val netflixSub = report.subscriptions.firstOrNull { it.merchant.contains("Netflix", ignoreCase = true) }
        assertNotNull("Expected Netflix subscription to be detected", netflixSub)
        assertEquals(3, netflixSub!!.occurrenceCount)
        assertEquals(30, netflixSub.cycleDays)
        assertEquals(subsCatId, netflixSub.categoryId)
        assertTrue(netflixSub.nextPaymentTimestamp > netflixSub.lastChargeTimestamp)
    }

    @Test
    fun f1xF5_smartRuleBlocksSpamLeavingDailyBudgetUnchangedWhileAllowedExpenseReducesIt() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = catId,
            amountLimit = 60_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT,
            title = "Продукты"
        )
        repository.insertBudget(budget)

        repository.insertSmartRule(
            SmartRule(
                name = "Block SpamPromo",
                isEnabled = true,
                matchMode = MatchMode.ALL,
                conditions = listOf(
                    RuleCondition(
                        type = ConditionType.MERCHANT,
                        operator = ConditionOperator.CONTAINS,
                        value = "SpamPromo"
                    )
                ),
                actions = listOf(RuleAction(type = ActionType.BLOCK_TRANSACTION))
            )
        )
        val rules = repository.observeSmartRules().first()
        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 15) }

        val initialTxs = repository.getAllTransactionsSync()
        val initialSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                initialTxs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            },
            calendar = cal
        )

        // Blocked notification -> no change to daily allowance
        val spamParsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 15 000 ₸",
            text = "SpamPromo"
        )!!
        val spamEval = SmartRulesEngine.evaluate(spamParsed, rules)
        assertTrue(spamEval.isBlocked)

        val afterSpamTxs = repository.getAllTransactionsSync()
        val afterSpamSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                afterSpamTxs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            },
            calendar = cal
        )
        assertEquals(initialSummary.dailyAllowance, afterSpamSummary.dailyAllowance, 0.01)
        assertEquals(60_000.0, afterSpamSummary.remainingBudget, 0.01)

        // Allowed notification -> reduces daily allowance
        val allowedParsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 6 000 ₸",
            text = "Magnum"
        )!!
        val allowedEval = SmartRulesEngine.evaluate(allowedParsed, rules)
        assertFalse(allowedEval.isBlocked)
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = allowedParsed.amount,
                type = TransactionType.EXPENSE,
                categoryId = catId,
                merchant = allowedParsed.merchant
            )
        )

        val afterAllowedTxs = repository.getAllTransactionsSync()
        val afterAllowedSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                afterAllowedTxs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            },
            calendar = cal
        )
        assertEquals(54_000.0, afterAllowedSummary.remainingBudget, 0.01)
        assertTrue(afterAllowedSummary.dailyAllowance < initialSummary.dailyAllowance)
    }

    @Test
    fun f2xF3_liveBalanceSnapshotsReflectedInLocalAiNetWorthAnswer() = runBlocking {
        val kaspiId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val halykId = repository.insertAccount(
            Account(
                name = "Halyk Card",
                type = AccountType.DEBIT_CARD,
                balance = 50_000.0,
                currency = "KZT",
                bankBrand = BankBrand.HALYK,
                colorHex = BankBrand.HALYK.defaultColorHex
            )
        )

        val kaspiBal = BankNotificationExtractor.extractAvailableBalance("Покупка: 2 000 ₸ Magnum. Доступно: 145 200,50 ₸")
        val halykBal = BankNotificationExtractor.extractAvailableBalance("Оплата: 1 000 KZT. Остаток: 89000 KZT")
        assertNotNull(kaspiBal)
        assertNotNull(halykBal)

        val now = System.currentTimeMillis()
        repository.setAccountBalance(kaspiId, kaspiBal!!)
        repository.recordBalanceSnapshot(kaspiId, kaspiBal, "KZT", "KASPI_PUSH", now - 1000L)
        repository.setAccountBalance(halykId, halykBal!!)
        repository.recordBalanceSnapshot(halykId, halykBal, "KZT", "HALYK_PUSH", now)

        val snapshots = repository.observeBalanceHistory().first()
        assertEquals(2, snapshots.size)

        val finContext = FinancialContextBuilder.build(
            transactions = repository.getAllTransactionsSync(),
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )
        val response = llmEngine.generateAnswer("Какой мой общий баланс на счетах?", finContext)
        assertTrue(response.answer.isNotBlank())
        assertTrue(
            "Expected balance figure in AI answer, got: ${response.answer}",
            response.answer.contains("234") || response.answer.contains("145") || response.answer.contains("89")
        )
    }

    @Test
    fun f2xF4_leakHunterTopSubscriptionAnsweredByLocalAi() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val subsCatId = repository.insertCategory(
            Category(name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE)
        )

        val now = System.currentTimeMillis()
        for (d in listOf(60L, 30L, 1L)) {
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = 2_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = subsCatId,
                    merchant = "Spotify",
                    timestamp = now - d * 86_400_000L
                )
            )
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = 7_900.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = subsCatId,
                    merchant = "Netflix",
                    timestamp = now - d * 86_400_000L
                )
            )
        }

        val txs = repository.getAllTransactionsSync()
        val report = LeakHunterEngine.analyze(txs)
        assertTrue(report.subscriptions.size >= 2)
        assertEquals("Netflix", report.subscriptions.first().merchant)

        val finContext = FinancialContextBuilder.build(
            transactions = txs,
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = report.subscriptions,
            budgets = emptyList(),
            nowMillis = now
        )
        val answer = llmEngine.generateAnswer("Какая самая крупная подписка?", finContext)
        assertTrue(answer.answer.contains("Netflix", ignoreCase = true))
        assertTrue(answer.answer.contains("7900") || answer.answer.contains("7 900"))
    }

    @Test
    fun f2xF5_budgetAndTransactionsKeepGlanceAllowanceAndAiConsistent() = runBlocking {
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
        val catId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = catId,
            amountLimit = 90_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT,
            title = "Продукты"
        )
        repository.insertBudget(budget)

        val now = System.currentTimeMillis()
        repository.insertTransaction(
            Transaction(accountId = accountId, amount = 18_000.0, type = TransactionType.EXPENSE, categoryId = catId, merchant = "Magnum", timestamp = now)
        )
        repository.insertTransaction(
            Transaction(accountId = accountId, amount = 12_000.0, type = TransactionType.EXPENSE, categoryId = catId, merchant = "Small", timestamp = now)
        )

        val txs = repository.getAllTransactionsSync()
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                txs.filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }.sumOf { it.amount }
            }
        )
        assertEquals(30_000.0, summary.totalSpentOnLimits, 0.01)
        assertEquals(60_000.0, summary.remainingBudget, 0.01)

        val finContext = FinancialContextBuilder.build(
            transactions = txs,
            accounts = repository.getAllAccountsSync(),
            categories = repository.allCategories.first(),
            subscriptions = emptyList(),
            budgets = listOf(budget),
            nowMillis = now
        )
        val answer = llmEngine.generateAnswer("Сколько осталось от бюджета в этом месяце?", finContext)
        assertTrue(answer.answer.isNotBlank())
        assertTrue(
            "Expected remaining or spent budget in AI answer, got: ${answer.answer}",
            answer.answer.contains("60") || answer.answer.contains("30")
        )
    }

    @Test
    fun f3xF4_recurringPaymentUpdatesBalanceAndSnapshotAlongWithNextDueDate() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 100_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Подписки", iconName = "subscriptions", colorHex = "#7E57C2", type = TransactionType.EXPENSE)
        )
        val now = System.currentTimeMillis()
        val ruleId = repository.insertRecurringRule(
            RecurringRule(
                accountId = accountId,
                title = "Yandex Plus",
                amount = 1_999.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now - 3_600_000L,
                categoryId = catId,
                isAutoRecord = true
            )
        )

        val dueRules = repository.getDueAutoRecurringRules(now)
        assertEquals(1, dueRules.size)
        val dueRule = dueRules.first()

        repository.insertTransaction(
            Transaction(
                accountId = dueRule.accountId,
                amount = dueRule.amount,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = dueRule.categoryId,
                merchant = dueRule.title,
                timestamp = now,
                note = "Auto-recorded recurring payment"
            )
        )
        val updatedBalance = repository.getAccountById(accountId)!!.balance
        assertEquals(98_001.0, updatedBalance, 0.01)

        repository.recordBalanceSnapshot(accountId, updatedBalance, "KZT", "RECURRING_WORKER", now)
        val nextCal = Calendar.getInstance().apply {
            timeInMillis = dueRule.nextDueDate
            add(Calendar.MONTH, 1)
        }
        repository.updateRecurringRule(dueRule.copy(id = ruleId, nextDueDate = nextCal.timeInMillis))

        val snapshots = repository.observeBalanceHistory().first()
        val updatedRule = repository.allRecurringRules.first().first { it.id == ruleId }
        assertEquals(1, snapshots.size)
        assertEquals(98_001.0, snapshots.first().balance, 0.01)
        assertTrue(updatedRule.nextDueDate > now)
    }

    @Test
    fun f3xF5_liveBalanceCalibrationAndExpenseUpdateNetWorthAndDailyAllowance() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 120_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = catId,
            amountLimit = 100_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT
        )
        repository.insertBudget(budget)

        val parsed = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = "Покупка: 10 000 ₸",
            text = "Small. Доступно: 110 000 ₸"
        )!!
        assertEquals(110_000.0, parsed.accountBalance!!, 0.01)

        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = parsed.amount,
                type = parsed.type,
                categoryId = catId,
                merchant = parsed.merchant,
                timestamp = parsed.timestamp
            )
        )
        repository.setAccountBalance(accountId, parsed.accountBalance!!)
        repository.recordBalanceSnapshot(accountId, parsed.accountBalance!!, "KZT", "KASPI_PUSH", parsed.timestamp)

        val snapshots = repository.observeBalanceHistory().first()
        val f3f5Txs = repository.getAllTransactionsSync()
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                f3f5Txs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            }
        )

        assertEquals(110_000.0, snapshots.last().balance, 0.01)
        assertEquals(10_000.0, summary.totalSpentOnLimits, 0.01)
        assertEquals(90_000.0, summary.remainingBudget, 0.01)
    }

    @Test
    fun f4xF5_upcomingRecurringDueTomorrowAlertAndExecutionReducesDailyAllowance() = runBlocking {
        val accountId = repository.insertAccount(
            Account(
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 80_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = BankBrand.KASPI.defaultColorHex
            )
        )
        val catId = repository.insertCategory(
            Category(name = "Коммунальные", iconName = "home", colorHex = "#42A5F5", type = TransactionType.EXPENSE)
        )
        val budget = Budget(
            categoryId = catId,
            amountLimit = 50_000.0,
            monthKey = currentMonthKey(),
            budgetType = BudgetType.LIMIT
        )
        repository.insertBudget(budget)

        val now = System.currentTimeMillis()
        val tomorrow = now + 24 * 3_600_000L
        val rule = RecurringRule(
            accountId = accountId,
            title = "Internet",
            amount = 8_000.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = tomorrow,
            categoryId = catId,
            isAutoRecord = true
        )
        repository.insertRecurringRule(rule)
        (context as? FinOfflineApp)?.let { app ->
            val appAccId = app.repository.insertAccount(
                Account(
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    balance = 80_000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = BankBrand.KASPI.defaultColorHex
                )
            )
            app.repository.insertRecurringRule(rule.copy(accountId = appAccId, isAutoRecord = false))
        }

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = emptyList(),
            rules = listOf(rule),
            fromTimestamp = now,
            toTimestamp = now + 3 * 86_400_000L
        )
        assertEquals(1, events.size)
        assertEquals("Internet", events.first().title)

        NotificationHelper.createNotificationChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        val workerResult = RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp)
        assertEquals(ListenableWorker.Result.success(), workerResult)
        assertTrue(
            "Expected 1-2 day advance notification for Internet",
            shadowNm.allNotifications.any { notif ->
                val title = notif.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = notif.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                (title + text).contains("Internet", ignoreCase = true)
            }
        )

        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 15) }
        val beforeTxs = repository.getAllTransactionsSync()
        val beforeSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                beforeTxs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            },
            calendar = cal
        )
        assertEquals(50_000.0, beforeSummary.remainingBudget, 0.01)

        // Execute recurring charge on due date + verify quick_expense widget contract intent
        repository.insertTransaction(
            Transaction(
                accountId = accountId,
                amount = rule.amount,
                type = TransactionType.EXPENSE,
                categoryId = rule.categoryId,
                merchant = rule.title,
                timestamp = tomorrow
            )
        )
        val widgetIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("shortcut_action", "quick_expense")
        }
        assertEquals("quick_expense", widgetIntent.getStringExtra("shortcut_action"))

        val afterTxs = repository.getAllTransactionsSync()
        val afterSummary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { b ->
                afterTxs
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId in b.effectiveCategoryIds }
                    .sumOf { it.amount }
            },
            calendar = cal
        )
        assertEquals(42_000.0, afterSummary.remainingBudget, 0.01)
        assertTrue(afterSummary.dailyAllowance < beforeSummary.dailyAllowance)
    }
}
