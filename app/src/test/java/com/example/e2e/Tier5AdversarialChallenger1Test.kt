package com.example.e2e

import android.content.Context
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasClickAction
import androidx.glance.testing.unit.hasText
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationExtractor
import com.example.data.notification.ParsedNotificationResult
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.DailyAllowanceCalculator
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
import com.example.widget.DailyBudgetGlanceWidget
import com.example.widget.DailyBudgetWidgetCalculator
import com.example.widget.DailyBudgetWidgetContent
import com.example.widget.DailyBudgetWidgetSnapshot
import com.example.widget.RefreshDailyBudgetWidgetAction
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier5AdversarialChallenger1Test {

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

    private fun baseNotification(
        amount: Double = 5_000.0,
        merchant: String = "Magnum",
        rawText: String = "Покупка 5 000 ₸ Magnum",
        timestamp: Long = System.currentTimeMillis()
    ) = ParsedNotificationResult(
        bankBrand = BankBrand.KASPI,
        amount = amount,
        currency = "KZT",
        type = TransactionType.EXPENSE,
        merchant = merchant,
        cardLastFour = "4412",
        suggestedCategoryId = 1L,
        rawText = rawText,
        timestamp = timestamp
    )

    @Test
    fun tier5_f1_priorityTieBreakingAndEmptyConditionsOrActions() {
        val notification = baseNotification()

        val rule5 = SmartRule(
            id = 5L,
            name = "Rule 5",
            priority = 7,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "100")),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 50L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Note5")
            )
        )
        val rule2 = SmartRule(
            id = 2L,
            name = "Rule 2",
            priority = 7,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "100")),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 20L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Note2")
            )
        )
        val emptyConditionsRule = SmartRule(
            id = 99L,
            name = "Empty conditions",
            priority = 100,
            conditions = emptyList(),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )
        val emptyActionsRule = SmartRule(
            id = 100L,
            name = "Empty actions",
            priority = 100,
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "0")),
            actions = emptyList()
        )

        val tieResult = SmartRulesEngine.evaluate(
            notification,
            listOf(rule5, rule2, emptyConditionsRule, emptyActionsRule)
        )
        assertFalse(tieResult.isBlocked)
        assertEquals(20L, tieResult.overrideCategoryId)
        assertEquals(listOf(2L, 5L), tieResult.matchedRuleIds)
        assertEquals(listOf("Note2", "Note5"), tieResult.appendedNotes)

        val rule9 = SmartRule(
            id = 9L,
            name = "High Priority Rule 9",
            priority = 10,
            matchMode = MatchMode.ALL,
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "100")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 90L))
        )
        val overrideResult = SmartRulesEngine.evaluate(
            notification,
            listOf(rule5, rule2, rule9, emptyConditionsRule, emptyActionsRule)
        )
        assertEquals(90L, overrideResult.overrideCategoryId)
        assertEquals(listOf(9L, 2L, 5L), overrideResult.matchedRuleIds)
    }

    @Test
    fun tier5_f1_timeExactEndpoints_dayOfWeekWrapAndContains_andAmountNaN() {
        val timeRule = SmartRule(
            id = 1L,
            name = "Night Window",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.BETWEEN, "22:00..06:00")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 7L))
        )

        fun tsAt(hour: Int, minute: Int, dayOfWeek: Int = Calendar.WEDNESDAY): Long =
            Calendar.getInstance().apply {
                set(2026, Calendar.NOVEMBER, 11, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
                set(Calendar.DAY_OF_WEEK, dayOfWeek)
            }.timeInMillis

        assertEquals(listOf(1L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(22, 0)), listOf(timeRule)).matchedRuleIds)
        assertEquals(listOf(1L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(0, 0)), listOf(timeRule)).matchedRuleIds)
        assertEquals(listOf(1L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(6, 0)), listOf(timeRule)).matchedRuleIds)
        assertTrue(SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(21, 59)), listOf(timeRule)).matchedRuleIds.isEmpty())
        assertTrue(SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(6, 1)), listOf(timeRule)).matchedRuleIds.isEmpty())

        val weekendWrapRule = SmartRule(
            id = 2L,
            name = "Fri..Mon",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.BETWEEN, "FRI..MON")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 7L))
        )
        assertEquals(listOf(2L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.FRIDAY)), listOf(weekendWrapRule)).matchedRuleIds)
        assertEquals(listOf(2L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.SUNDAY)), listOf(weekendWrapRule)).matchedRuleIds)
        assertEquals(listOf(2L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.MONDAY)), listOf(weekendWrapRule)).matchedRuleIds)
        assertTrue(SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.WEDNESDAY)), listOf(weekendWrapRule)).matchedRuleIds.isEmpty())

        val ruDaysRule = SmartRule(
            id = 3L,
            name = "MWF Russian",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.CONTAINS, "ПН, СР, ПТ")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 8L))
        )
        assertEquals(listOf(3L), SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.MONDAY)), listOf(ruDaysRule)).matchedRuleIds)
        assertTrue(SmartRulesEngine.evaluate(baseNotification(timestamp = tsAt(12, 0, Calendar.TUESDAY)), listOf(ruDaysRule)).matchedRuleIds.isEmpty())

        val nanNotif = baseNotification(amount = Double.NaN)
        val numericOps = listOf(
            ConditionOperator.EQUALS,
            ConditionOperator.NOT_EQUALS,
            ConditionOperator.GREATER_THAN,
            ConditionOperator.LESS_THAN,
            ConditionOperator.BETWEEN
        )
        for ((idx, op) in numericOps.withIndex()) {
            val value = if (op == ConditionOperator.BETWEEN) "0..10000" else "5000"
            val r = SmartRule(
                id = 10L + idx,
                name = "NaN $op",
                conditions = listOf(RuleCondition(ConditionType.AMOUNT, op, value)),
                actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
            )
            val res = SmartRulesEngine.evaluate(nanNotif, listOf(r))
            assertFalse("NaN amount must not match $op", res.isBlocked)
            assertTrue("NaN amount must not match $op", res.matchedRuleIds.isEmpty())
        }
    }

    @Test
    fun tier5_f1_commaDecimalRangeHugeAmounts_andBlankNoteIgnored() {
        val rangeRule = SmartRule(
            id = 1L,
            name = "Comma Decimal Range",
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.BETWEEN, "1000,50..2500,75")),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 3L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "   ")
            )
        )
        val rangeRes = SmartRulesEngine.evaluate(baseNotification(amount = 1000.50), listOf(rangeRule))
        assertEquals(listOf(1L), rangeRes.matchedRuleIds)
        assertEquals(3L, rangeRes.overrideCategoryId)
        assertTrue(rangeRes.appendedNotes.isEmpty())

        val hugeRule = SmartRule(
            id = 2L,
            name = "Huge Amount",
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_OR_EQUAL, "999 999 999,99")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )
        assertTrue(SmartRulesEngine.evaluate(baseNotification(amount = 999_999_999.99), listOf(hugeRule)).isBlocked)
        assertFalse(SmartRulesEngine.evaluate(baseNotification(amount = 999_999_999.98), listOf(hugeRule)).isBlocked)
    }

    @Test
    fun tier5_f3_multiLineSms_nbspAndSpacedNegativeBalance_andCreditKeywordProbe() {
        val multiLineSms = "Покупка 1 250,50 ₸\nMagnum *4412\nДоступно: 98 749,50 ₸"
        val multiParsed = BankNotificationExtractor.parseNotificationText(multiLineSms, BankBrand.KASPI)
        assertNotNull(multiParsed)
        assertEquals(1250.50, multiParsed!!.amount, 0.01)
        assertEquals(98749.50, multiParsed.accountBalance!!, 0.01)

        val nbspText = "Оплата 500 ₸. Доступно:1\u00A0250\u00A0000,75 ₸"
        assertEquals(1_250_000.75, BankNotificationExtractor.extractAvailableBalance(nbspText)!!, 0.01)

        val negSpaced = "Комиссия 1 250,50 ₸. Остаток: - 1 250,50 ₸"
        assertEquals(-1250.50, BankNotificationExtractor.extractAvailableBalance(negSpaced)!!, 0.01)

        val homeCreditMerchant = "Покупка: 5 000 ₸, Home Credit Market. Доступно: 120 000 ₸"
        assertEquals(120_000.0, BankNotificationExtractor.extractAvailableBalance(homeCreditMerchant)!!, 0.01)
    }

    @Test
    fun tier5_f3_concurrentBalanceSnapshots_andDeleteAccountCascade() = runBlocking {
        val acc1 = repository.insertAccount(
            Account(name = "Card 1", type = AccountType.DEBIT_CARD, balance = 1000.0, bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        )
        val acc2 = repository.insertAccount(
            Account(name = "Card 2", type = AccountType.DEBIT_CARD, balance = 2000.0, bankBrand = BankBrand.HALYK, colorHex = "#00897B")
        )

        val jobs = (0 until 20).map { idx ->
            async(Dispatchers.IO) {
                val targetAcc = if (idx % 2 == 0) acc1 else acc2
                repository.recordBalanceSnapshot(
                    accountId = targetAcc,
                    balance = 10_000.0 + idx,
                    currency = "   ",
                    source = "test",
                    timestamp = 1_760_000_000_000L + idx * 1_000L
                )
            }
        }
        jobs.awaitAll()

        val allSnapshots = repository.getBalanceHistorySync()
        assertEquals(20, allSnapshots.size)
        assertTrue(allSnapshots.all { it.currency == "KZT" })
        for (i in 0 until allSnapshots.size - 1) {
            assertTrue(allSnapshots[i].timestamp <= allSnapshots[i + 1].timestamp)
        }

        repository.deleteAccount(acc1)
        val remaining = repository.getBalanceHistorySync()
        assertEquals(10, remaining.size)
        assertTrue(remaining.all { it.accountId == acc2 })
    }

    @Test
    fun tier5_f3_migration8To9_createsBalanceSnapshotsSchemaAndSupportsInsertQuery() {
        val dbName = "migration_8_9_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        FinDatabase.MIGRATION_8_9.migrate(sqliteDb)

        val cols = mutableSetOf<String>()
        sqliteDb.query("PRAGMA table_info(balance_snapshots)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                cols.add(cursor.getString(nameIdx))
            }
        }
        assertTrue(cols.containsAll(setOf("id", "accountId", "balance", "currency", "timestamp", "source")))

        sqliteDb.execSQL(
            "INSERT INTO balance_snapshots (accountId, balance, currency, timestamp, source) VALUES (1, 55000.5, 'KZT', 1760000000000, 'sms')"
        )
        sqliteDb.query("SELECT accountId, balance, currency, timestamp, source FROM balance_snapshots").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals(55000.5, cursor.getDouble(1), 0.01)
            assertEquals("KZT", cursor.getString(2))
            assertEquals(1760000000000L, cursor.getLong(3))
            assertEquals("sms", cursor.getString(4))
        }
        sqliteDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun tier5_f5_monthBoundsExclusion_incomeTransferIgnored_andMultiCategoryBudget() {
        val novCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val (monthStart, monthEnd) = DailyBudgetWidgetCalculator.monthBounds(novCal)

        val account = Account(
            id = 1L,
            name = "Kaspi",
            type = AccountType.DEBIT_CARD,
            balance = 100_000.0,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635"
        )
        val budgets = listOf(
            Budget(id = 1L, categoryId = 1L, amountLimit = 10_000.0, monthKey = "2026-10", budgetType = BudgetType.LIMIT),
            Budget(id = 2L, categoryId = 1L, amountLimit = 30_000.0, monthKey = "", budgetType = BudgetType.LIMIT),
            Budget(id = 3L, categoryId = 1L, amountLimit = 20_000.0, monthKey = "2026-11", budgetType = BudgetType.LIMIT, categoryIds = listOf(1L, 2L))
        )
        val transactions = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 5_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Before", timestamp = monthStart - 1),
            Transaction(id = 2L, accountId = 1L, amount = 1_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Start", timestamp = monthStart),
            Transaction(id = 3L, accountId = 1L, amount = 2_000.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "End", timestamp = monthEnd),
            Transaction(id = 4L, accountId = 1L, amount = 5_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "After", timestamp = monthEnd + 1),
            Transaction(id = 5L, accountId = 1L, amount = 9_000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Salary", timestamp = monthStart + 10_000),
            Transaction(id = 6L, accountId = 1L, amount = 9_000.0, type = TransactionType.TRANSFER, categoryId = 1L, merchant = "Transfer", timestamp = monthStart + 20_000)
        )

        val snapshot = DailyBudgetWidgetCalculator.compute(
            accounts = listOf(account),
            budgets = budgets,
            transactions = transactions,
            calendar = novCal
        )
        assertEquals(50_000.0, snapshot.totalLimitBudget, 0.01)
        // Budget 2 (blank monthKey, category 1L) spent 1_000 + Budget 3 (2026-11, categories [1L, 2L]) spent (1_000 + 2_000) = 4_000
        assertEquals(4_000.0, snapshot.totalSpentOnLimits, 0.01)
        assertEquals(46_000.0, snapshot.remainingBudget, 0.01)
    }

    @Test
    fun tier5_f5_leapYearFebruary_negativeZeroFormatting_andOverspentWidgetRender() = runGlanceAppWidgetUnitTest {
        val leapFeb28 = Calendar.getInstance().apply { set(2024, Calendar.FEBRUARY, 28, 10, 0, 0) }
        val leapFeb29 = Calendar.getInstance().apply { set(2024, Calendar.FEBRUARY, 29, 10, 0, 0) }
        val nonLeapFeb28 = Calendar.getInstance().apply { set(2026, Calendar.FEBRUARY, 28, 10, 0, 0) }

        assertEquals(2, DailyAllowanceCalculator.calculateMonthlySummary(emptyList(), { 0.0 }, leapFeb28).remainingDaysInMonth)
        assertEquals(1, DailyAllowanceCalculator.calculateMonthlySummary(emptyList(), { 0.0 }, leapFeb29).remainingDaysInMonth)
        assertEquals(1, DailyAllowanceCalculator.calculateMonthlySummary(emptyList(), { 0.0 }, nonLeapFeb28).remainingDaysInMonth)

        assertEquals("0 ₸", DailyBudgetWidgetCalculator.formatAmount(-0.001, "KZT"))
        assertEquals("-5 000 ₸", DailyBudgetWidgetCalculator.formatAmount(-5000.0, "KZT"))

        val overspentSnapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = 0.0,
            remainingBudget = -5_000.0,
            totalLimitBudget = 20_000.0,
            totalSpentOnLimits = 25_000.0,
            remainingDaysInMonth = 1,
            activeLimitBudgetsCount = 1,
            currency = "KZT",
            hasBudgets = true
        )
        provideComposable {
            DailyBudgetWidgetContent(
                snapshot = overspentSnapshot,
                onQuickAdd = actionStartActivity(DailyBudgetGlanceWidget.createQuickAddIntent(context)),
                onRefresh = actionRunCallback<RefreshDailyBudgetWidgetAction>()
            )
        }
        onAllNodes(hasText("0 ₸")).assertCountEquals(2)
        onNode(hasText("Остаток: -5 000 ₸ • 1 дн.")).assertExists()
        onNode(hasText("+ Расход") and hasClickAction()).assertExists()
    }
}
