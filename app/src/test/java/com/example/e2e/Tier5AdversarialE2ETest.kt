package com.example.e2e

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.data.ai.MediaPipeLlmEngine
import com.example.data.local.FinDatabase
import com.example.data.repository.FinanceRepository
import com.example.data.worker.RecurringAlertDispatcher
import com.example.domain.ai.DeterministicFinancialQaEngine
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LlmModelStatus
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Category
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier5AdversarialE2ETest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var modelsDir: File
    private lateinit var tempSourceDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(RecurringAlertDispatcher.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        modelsDir = File(context.filesDir, "llm_models").apply { deleteRecursively() }
        tempSourceDir = File(context.cacheDir, "tier5_models").apply {
            deleteRecursively()
            mkdirs()
        }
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
        modelsDir.deleteRecursively()
        tempSourceDir.deleteRecursively()
    }

    @Test
    fun tier5_mediaPipeEngine_emptyCorruptedUnsupportedModelAndConcurrentCalls_fallsBackSafely() = runBlocking {
        val engine = MediaPipeLlmEngine(context)

        val txtFile = File(tempSourceDir, "notes.txt").apply { writeText("not a model") }
        val emptyTask = File(tempSourceDir, "empty.task").apply { writeBytes(ByteArray(0)) }
        val corruptTask = File(tempSourceDir, "corrupt.task").apply { writeText("corrupted-binary-payload") }

        assertTrue(engine.loadModelFromUri(Uri.fromFile(txtFile).toString()).isFailure)
        assertNotEquals(LlmModelStatus.READY, engine.modelStatus.value)

        assertTrue(engine.loadModelFromUri(Uri.fromFile(emptyTask).toString()).isFailure)
        assertNotEquals(LlmModelStatus.READY, engine.modelStatus.value)

        assertTrue(engine.loadModelFromUri(Uri.fromFile(corruptTask).toString()).isFailure)
        assertNotEquals(LlmModelStatus.READY, engine.modelStatus.value)

        val ctx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList()
        )

        val loadJob = async(Dispatchers.IO) {
            engine.loadModelFromUri(Uri.fromFile(corruptTask).toString())
        }
        val queryJobs = (1..3).map { idx ->
            async(Dispatchers.IO) {
                engine.generateAnswer("Сколько я потратил #$idx?", ctx)
            }
        }

        loadJob.await()
        val responses = queryJobs.awaitAll()
        for (resp in responses) {
            assertTrue(resp.isFallback)
            assertTrue(resp.answer.isNotBlank())
        }
        engine.close()
    }

    @Test
    fun tier5_financialContextBuilder_futureZeroExcludedArchivedAndNonPrimaryCurrency_isolatedProperly() {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val activeKzt = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            balance = 50_000.0,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635",
            isArchived = false
        )
        val archivedAcc = Account(
            id = 2L,
            name = "Old Vault",
            type = AccountType.SAVINGS,
            balance = 900_000.0,
            currency = "KZT",
            bankBrand = BankBrand.HALYK,
            colorHex = "#00897B",
            isArchived = true
        )
        val usdAcc = Account(
            id = 3L,
            name = "USD Card",
            type = AccountType.DEBIT_CARD,
            balance = 200.0,
            currency = "USD",
            bankBrand = BankBrand.FORTE,
            colorHex = "#1E88E5",
            isArchived = false
        )
        val cat = Category(
            id = 1L,
            name = "Продукты",
            iconName = "shopping_cart",
            colorHex = "#4CAF50",
            type = TransactionType.EXPENSE
        )
        val transactions = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 120.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Small", timestamp = now - dayMs),
            Transaction(id = 2L, accountId = 1L, amount = 50_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "FutureTx", timestamp = now + 10 * dayMs),
            Transaction(id = 3L, accountId = 1L, amount = 99_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "ExcludedTx", timestamp = now - 2 * dayMs, isExcludedFromAnalytics = true),
            Transaction(id = 4L, accountId = 1L, amount = 0.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "ZeroTx", timestamp = now - 2 * dayMs),
            Transaction(id = 5L, accountId = 3L, amount = 75.0, currency = "USD", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Amazon", timestamp = now - 2 * dayMs)
        )

        val ctx = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = listOf(activeKzt, archivedAcc, usdAcc),
            categories = listOf(cat),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        assertTrue(ctx.totalBalance < 900_000.0)
        val answer = DeterministicFinancialQaEngine.answer("Сколько всего потрачено в этом месяце?", ctx)
        assertTrue("Expected 120 in answer: $answer", answer.contains("120"))
        assertFalse("Future 50000 must be excluded: $answer", answer.contains("50 000") || answer.contains("50000"))
        assertFalse("Excluded 99000 must be excluded: $answer", answer.contains("99 000") || answer.contains("99000"))
    }

    @Test
    fun tier5_deterministicQaEngine_adversarialRegexInjectionEmojiAndEmptyDb_neverCrashes() {
        val emptyCtx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList()
        )
        val adversarialInputs = listOf(
            "(.*)+[a-z]{1,999999}'; DROP TABLE transactions; -- \\d+\\s*",
            "💸🔥🚀💎",
            "    \n\t   ",
            "Какая самая крупная подписка?",
            "Какой общий баланс?",
            "Какой статус бюджета?"
        )
        for (query in adversarialInputs) {
            val answer = DeterministicFinancialQaEngine.answer(query, emptyCtx)
            assertTrue("Answer must be non-blank for '$query'", answer.isNotBlank())
        }
    }

    @Test
    fun tier5_leakHunterEngine_twoChargeSameDayAndCycleDaysZeroAndExactBoundary_handledSafely() {
        val now = 1_760_000_000_000L
        val dayMs = 86_400_000L

        val sameDayTxs = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 1_500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "SameDayCoffee", timestamp = now - 3_600_000L),
            Transaction(id = 2L, accountId = 1L, amount = 1_500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "SameDayCoffee", timestamp = now)
        )
        val monthlyTxs = listOf(
            Transaction(id = 3L, accountId = 1L, amount = 4_990.0, type = TransactionType.EXPENSE, categoryId = 8L, merchant = "Spotify", timestamp = now - 30 * dayMs),
            Transaction(id = 4L, accountId = 1L, amount = 4_990.0, type = TransactionType.EXPENSE, categoryId = 8L, merchant = "Spotify", timestamp = now)
        )

        val report = LeakHunterEngine.analyze(sameDayTxs + monthlyTxs)
        assertTrue(report.subscriptions.none { it.merchant.equals("SameDayCoffee", ignoreCase = true) })
        val spotify = report.subscriptions.firstOrNull { it.merchant.equals("Spotify", ignoreCase = true) }
        assertTrue(spotify != null)
        assertEquals(30, spotify!!.cycleDays)
        assertEquals(2, spotify.occurrenceCount)

        val zeroCycleSub = DetectedSubscription(
            merchant = "ZeroCycle",
            averageAmount = 1000.0,
            currency = "KZT",
            cycleDays = 0,
            cycleDescription = "Test",
            occurrenceCount = 2,
            lastChargeTimestamp = now,
            nextPaymentTimestamp = now
        )
        val exactBoundaryRule = RecurringRule(
            id = 10L,
            accountId = 1L,
            title = "ExactRent",
            amount = 100_000.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = now,
            categoryId = 5L
        )
        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = listOf(zeroCycleSub),
            rules = listOf(exactBoundaryRule),
            fromTimestamp = now,
            toTimestamp = now
        )
        assertTrue("Zero cycleDays must not infinite-loop", events.size <= 5)
        assertTrue("Exact boundary rule must be included when from == to", events.any { it.title == "ExactRent" })
    }

    @Test
    fun tier5_leakHunterEngine_bimodal3dAnd57dIntervals_exposesLowConfidenceClassificationGap() {
        val now = 1_760_000_000_000L
        val dayMs = 86_400_000L
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 3_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "BimodalMerchant", timestamp = now - 60 * dayMs),
            Transaction(id = 2L, accountId = 1L, amount = 3_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "BimodalMerchant", timestamp = now - 57 * dayMs),
            Transaction(id = 3L, accountId = 1L, amount = 3_000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "BimodalMerchant", timestamp = now)
        )
        val report = LeakHunterEngine.analyze(txs)
        val detected = report.subscriptions.firstOrNull { it.merchant.equals("BimodalMerchant", ignoreCase = true) }
        if (detected != null) {
            assertTrue("Bimodal [3d, 57d] confidence must be < 0.3f, was ${detected.confidence}", detected.confidence < 0.3f)
        }
    }

    @Test
    fun tier5_recurringAlertDispatcher_deduplicatesAcrossMidnightDayBoundaryAndFiresNextCycle() {
        fun cal(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
            Calendar.getInstance().apply {
                set(year, month, day, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        val nov15Due = cal(2026, Calendar.NOVEMBER, 15, 12, 0)
        val rule = RecurringRule(
            id = 42L,
            accountId = 1L,
            title = "Internet",
            amount = 7_500.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = nov15Due,
            categoryId = 5L
        )

        val nov13Night = cal(2026, Calendar.NOVEMBER, 13, 23, 50)
        val firstCount = RecurringAlertDispatcher.dispatchUpcomingAlerts(
            context = context,
            subscriptions = emptyList(),
            rules = listOf(rule),
            nowMillis = nov13Night
        )
        assertEquals(1, firstCount)

        val nov14AfterMidnight = cal(2026, Calendar.NOVEMBER, 14, 0, 10)
        val secondCount = RecurringAlertDispatcher.dispatchUpcomingAlerts(
            context = context,
            subscriptions = emptyList(),
            rules = listOf(rule),
            nowMillis = nov14AfterMidnight
        )
        assertEquals(0, secondCount)

        val dec14AfterMidnight = cal(2026, Calendar.DECEMBER, 14, 0, 10)
        val thirdCount = RecurringAlertDispatcher.dispatchUpcomingAlerts(
            context = context,
            subscriptions = emptyList(),
            rules = listOf(rule),
            nowMillis = dec14AfterMidnight
        )
        assertEquals(1, thirdCount)
        assertEquals(2, firstCount + secondCount + thirdCount)
    }

    @Test
    fun tier5_promoteSubscriptionToRecurringRule_caseInsensitiveIdempotent() = runBlocking {
        val accId = repository.insertAccount(
            Account(name = "Kaspi", type = AccountType.DEBIT_CARD, balance = 50_000.0, bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        )
        val sub1 = DetectedSubscription(
            merchant = "Netflix",
            averageAmount = 5_990.0,
            currency = "KZT",
            cycleDays = 30,
            cycleDescription = "Ежемесячно",
            occurrenceCount = 3
        )
        val sub2 = DetectedSubscription(
            merchant = "nEtFlIx",
            averageAmount = 5_990.0,
            currency = "KZT",
            cycleDays = 30,
            cycleDescription = "Ежемесячно",
            occurrenceCount = 3
        )

        val id1 = repository.promoteSubscriptionToRecurringRule(sub1, accountId = accId)
        val id2 = repository.promoteSubscriptionToRecurringRule(sub2, accountId = accId)

        assertEquals(id1, id2)
        val allRules = repository.getAllRecurringRulesSync()
        assertEquals(1, allRules.size)
    }

    @Test
    fun tier5_mainActivity_invalidAndLowercaseNavigateTabExtras_handledGracefully() {
        val invalidIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("NAVIGATE_TAB", "NON_EXISTENT_TAB_XYZ")
        }
        ActivityScenario.launch<MainActivity>(invalidIntent).use {
            composeRule.waitForIdle()
        }

        val lowercaseAiIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("NAVIGATE_TAB", "ai_assistant")
        }
        ActivityScenario.launch<MainActivity>(lowercaseAiIntent).use {
            composeRule.waitForIdle()
            val hasAiScreen =
                composeRule.onAllNodesWithText("AI", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("ассистент", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty()
            assertTrue("NAVIGATE_TAB=ai_assistant must open AI Assistant screen", hasAiScreen)
        }
    }
}
