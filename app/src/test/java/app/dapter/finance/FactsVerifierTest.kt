package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.mcp.BlindMcpRelayService
import app.dapter.finance.core.ai.mcp.RelaySessionTtl
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.IDLE_UNLOAD_TIMEOUT_MS
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LocalSandboxLlmDelegate
import app.dapter.finance.domain.export.RecapImageExporter
import app.dapter.finance.domain.heuristics.ConscienceInsightType
import app.dapter.finance.domain.heuristics.LateNightImpulseDetector
import app.dapter.finance.domain.heuristics.PositiveReinforcementDetector
import app.dapter.finance.domain.heuristics.RepeatPurchaseDetector
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.OutlookStatus
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.SpendOutlookCalculator
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.recap.TopCategoryRecapItem
import app.dapter.finance.domain.usecase.InMemoryCategoryLearningGateway
import app.dapter.finance.domain.usecase.LearnCategoryUseCase
import app.dapter.finance.presentation.chat.ChatMutationExecutor
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.chat.components.AddReviewCard
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import app.dapter.finance.presentation.components.ShareCard
import app.dapter.finance.presentation.components.maskCurrencyForPrivateMode
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.widget.SafeToSpendGlanceWidget
import app.dapter.finance.presentation.widget.WidgetLayoutTier
import app.dapter.finance.presentation.widget.resolveWidgetLayoutTier
import app.dapter.finance.ui.theme.DapterTheme
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class FactsVerifierTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @Test
    fun chatMessageFacts_detectsHallucinatedAmountsNonPaymentAndUnapprovedClaims() {
        // Amount mismatch
        val wrongAmount = ChatMessageFacts.verifyToolCall(
            userMessage = "Купил кофе в Starbucks за 1 500 ₸",
            toolName = "add_transaction",
            toolAmount = 2_500.0
        )
        assertFalse(wrongAmount.isValid)
        assertTrue(FactViolation.AMOUNT_NOT_IN_MESSAGE in wrongAmount.violations)

        // Matching formatted numbers ("1 000,50", "1000.50", "15к", "15 000 ₸")
        assertTrue(
            ChatMessageFacts.verifyToolCall("Обед 1 000,50", "add_transaction", 1000.50).isValid
        )
        assertTrue(
            ChatMessageFacts.verifyToolCall("Кофе 1000.50 тг", "add_transaction", 1000.50).isValid
        )
        assertTrue(
            ChatMessageFacts.verifyToolCall("Потратил 15к на продукты", "add_transaction", 15_000.0).isValid
        )
        assertTrue(
            ChatMessageFacts.verifyToolCall("Оплатил такси 15 000 ₸", "add_transaction", 15_000.0).isValid
        )

        // Non-payment greetings / questions / OTPs
        val greeting = ChatMessageFacts.verifyToolCall("Привет, как дела?", "add_transaction", 500.0)
        assertFalse(greeting.isValid)
        assertTrue(FactViolation.NOT_A_PAYMENT in greeting.violations)

        val question = ChatMessageFacts.verifyToolCall("Сколько я потратил на кофе за 1500 ₸?", "add_transaction", 1500.0)
        assertFalse(question.isValid)
        assertTrue(FactViolation.NOT_A_PAYMENT in question.violations)

        val otp = ChatMessageFacts.verifyToolCall("Код подтверждения 4829 никому не сообщайте", "add_transaction", 4829.0)
        assertFalse(otp.isValid)
        assertTrue(FactViolation.NOT_A_PAYMENT in otp.violations)

        listOf(
            "Сіздің растау кодыңыз: 5910" to 5910.0,
            "5910 - сіздің растау коды" to 5910.0,
            "Ваш код: 4829" to 4829.0,
            "4829 - ваш код подтверждения" to 4829.0,
            "4829 ваш код подтверждения" to 4829.0,
            "Код подтверждения оплаты: 4829" to 4829.0,
        ).forEach { (msg, amount) ->
            assertFalse("OTP message '$msg' must not be treated as payment intent", ChatMessageFacts.isPaymentOrMutationIntent(msg))
            val res = ChatMessageFacts.verifyToolCall(msg, "add_transaction", amount)
            assertFalse(res.isValid)
            assertTrue(FactViolation.NOT_A_PAYMENT in res.violations)
        }

        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("Добавить расход кофе 1800 тг"))
        assertTrue(ChatMessageFacts.verifyToolCall("Добавить расход кофе 1800 тг", "add_transaction", 1800.0).isValid)
        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("Spent 12 500 ₸ on 2026-11-19 via Kaspi (*4301)"))
        assertTrue(
            ChatMessageFacts.verifyToolCall("Spent 12 500 ₸ on 2026-11-19 via Kaspi (*4301)", "add_transaction", 12_500.0).isValid
        )

        // Unapproved state-change claims
        assertTrue(ChatMessageFacts.claimsAChange("Я добавил транзакцию в базу.", executedMutationCount = 0))
        assertTrue(ChatMessageFacts.claimsAChange("Транзакция успешно удалена.", executedMutationCount = 0))
        assertFalse(ChatMessageFacts.claimsAChange("Я добавил транзакцию в базу.", executedMutationCount = 1))
        assertFalse(ChatMessageFacts.claimsAChange("Ожидает подтверждения, транзакция ещё не добавлена.", executedMutationCount = 0))
    }

    @Test
    fun aiContextRepository_buildsEightSlicesFastAndSanitizesPanAndRawSms() = runTest {
        val now = System.currentTimeMillis()
        val rawSms = "Kaspi Gold 4400 4301 2345 6789 Покупка 3 200 ₸ Magnum. Доступно: 95 000 ₸"
        val uiState = MainUiState(
            accounts = listOf(
                Account(
                    id = 1L,
                    name = "Kaspi Gold 4400-4301-2345-6789",
                    type = AccountType.DEBIT_CARD,
                    balance = 95_000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = "#E53935",
                    lastFourDigits = "6789"
                )
            ),
            categories = listOf(
                Category(1L, "Продукты", "shopping_cart", "#3B76EF", TransactionType.EXPENSE),
                Category(15L, "Другое", "category", "#64748B", TransactionType.EXPENSE)
            ),
            budgets = listOf(
                Budget(id = 1L, categoryId = 1L, amountLimit = 100_000.0, monthKey = "2026-11")
            ),
            transactions = List(50) { idx ->
                Transaction(
                    id = idx + 1L,
                    accountId = 1L,
                    amount = 2_500.0 + idx,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = if (idx == 0) "Magnum 4400 4301 2345 6789" else "Magnum #$idx",
                    timestamp = now - idx * 3_600_000L,
                    note = if (idx == 0) rawSms else "Покупка $idx",
                    rawNotificationText = if (idx == 0) rawSms else "SMS: Оплата $idx доступно: 90 000 ₸"
                )
            },
            recurringRules = listOf(
                RecurringRule(
                    id = 1L,
                    accountId = 1L,
                    title = "Yandex Plus",
                    amount = 1_499.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = now + 5 * 86_400_000L,
                    categoryId = 1L
                )
            ),
            debts = listOf(
                Debt(
                    id = 1L,
                    personName = "Арман",
                    initialAmount = 20_000.0,
                    currentAmount = 10_000.0,
                    type = DebtType.LENT
                )
            )
        )

        val repo = AiContextRepository()
        // Warm up JIT/coroutines once so classloading doesn't distort build time
        repo.buildContext(uiState)

        val startNanos = System.nanoTime()
        val ctx = repo.buildContext(uiState)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L

        assertTrue("Expected < 80ms context build, took ${elapsedMs}ms", elapsedMs < 80L)
        assertTrue("Reported buildDurationMs=${ctx.buildDurationMs} >= 80", ctx.buildDurationMs < 80L)
        assertEquals(1, ctx.accountsSummary.activeAccountsCount)
        assertEquals(1, ctx.monthlyBudgetStatus.budgets.size)
        assertTrue(ctx.topCategories.isNotEmpty())
        assertTrue(ctx.recentTransactionsSanitized.isNotEmpty())
        assertEquals(1, ctx.activeSubscriptions.size)
        assertEquals(1, ctx.debtsOverview.activeDebtsCount)
        assertTrue(ctx.safeToSpendSnapshot.daysRemainingInMonth >= 1)
        assertNotNull(ctx.anomaliesAndPace)

        val prompt = ctx.toSystemPrompt()
        assertFalse(prompt.contains("4400 4301 2345 6789"))
        assertFalse(prompt.contains("4400-4301-2345-6789"))
        assertFalse(prompt.contains("Доступно: 95 000"))
        assertTrue(prompt.contains(AiContextRepository.PAN_MASK))
        assertFalse(ctx.recentTransactionsSanitized.any { it.note.contains("Доступно: 95 000") })

        val directSmsCleaned = AiContextRepository.sanitizeText(rawSms)
        assertFalse("95 000 leaked in '$directSmsCleaned'", directSmsCleaned.contains("95 000"))
        assertFalse("Доступно leaked in '$directSmsCleaned'", directSmsCleaned.contains("Доступно"))
        assertFalse("PAN leaked in '$directSmsCleaned'", directSmsCleaned.contains("4400 4301 2345 6789"))
        assertTrue(directSmsCleaned.contains(AiContextRepository.PAN_MASK))
    }

    @Test
    fun liteRtLmServiceImpl_gpuFallbackToCpuAndIdleRamUnloadAfter30s() = runTest {
        assertEquals(30_000L, IDLE_UNLOAD_TIMEOUT_MS)

        val delegate = LocalSandboxLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            failGpuWithException = IllegalStateException("GPU Vulkan delegate unavailable")
        )
        val serviceScope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(
            backendDelegate = delegate,
            idleTimeoutMs = IDLE_UNLOAD_TIMEOUT_MS,
            scope = serviceScope
        )

        val mode = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.CPU, mode)
        assertEquals(BackendMode.CPU, service.activeBackend.value)
        assertEquals(1, service.fallbackCount.value)
        assertTrue(service.isModelLoadedInRam.value)
        assertTrue(service.allocatedRamBytes.value > 0L)

        // Screen goes inactive -> stays resident until 30s passes
        service.onScreenInactive()
        advanceTimeBy(29_999L)
        runCurrent()
        assertTrue(service.isModelLoadedInRam.value)

        // User interaction resets countdown
        service.onUserInteraction()
        advanceTimeBy(15_000L)
        runCurrent()
        assertTrue(service.isModelLoadedInRam.value)

        // Advance remaining time to pass 30_000L after reset -> auto-unloaded from RAM
        advanceTimeBy(15_001L)
        runCurrent()
        assertFalse(service.isModelLoadedInRam.value)
        assertEquals(0L, service.allocatedRamBytes.value)
        assertEquals(BackendMode.UNLOADED, service.activeBackend.value)

        service.close()
    }

    @Test
    fun liteRtLmServiceImpl_inFlightInferenceBlocksConcurrentUnloadUntilComplete() = runTest {
        val slowDelegate = object : LlmBackendDelegate {
            var unloaded = false
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String {
                kotlinx.coroutines.delay(1_000L) // Simulate 1s in-flight native inference
                check(!unloaded) { "Race condition detected: Model was unloaded during active inference!" }
                return "Safe reply"
            }
            override suspend fun unload() {
                unloaded = true
            }
        }

        val serviceScope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = slowDelegate, scope = serviceScope)
        service.loadModel()

        // 1. Launch in-flight inference in background
        val generateDeferred = async {
            service.generateResponse("prompt", "user")
        }

        // Advance 500ms into generation
        advanceTimeBy(500L)
        runCurrent()
        assertTrue(service.isGenerating.value)
        assertEquals(1, service.activeInferenceCount.value)

        // 2. Concurrently attempt immediate model unload (e.g. from screen dispose or memory trim)
        val unloadJob = launch {
            service.unloadModelNow()
        }
        runCurrent()

        // 3. Unload MUST be suspended waiting on mutex — model remains loaded and not disposed
        assertFalse("Delegate must not be unloaded while inference is running", slowDelegate.unloaded)
        assertTrue(service.isModelLoadedInRam.value)

        // 4. Advance remaining generation time (600ms)
        advanceTimeBy(600L)
        runCurrent()

        // 5. Inference succeeds without crash
        val result = generateDeferred.await()
        assertEquals("Safe reply", result)

        // 6. Unload completes cleanly immediately after inference finishes
        unloadJob.join()
        assertTrue(slowDelegate.unloaded)
        assertFalse(service.isModelLoadedInRam.value)
        assertEquals(BackendMode.UNLOADED, service.activeBackend.value)

        service.close()
    }

    @Test
    fun chatViewModel_pausesMutatingToolsInPendingReviewUntilConfirmedOrRejected() = runTest {
        val executions = AtomicInteger(0)
        val fakeExecutor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long? {
                executions.incrementAndGet()
                return call.targetTransactionId ?: 42L
            }
        }
        val service = LiteRtLmServiceImpl(scope = CoroutineScope(coroutineContext + SupervisorJob()))
        val viewModel = ChatViewModel(
            llmService = service,
            mutationExecutor = fakeExecutor,
            coroutineScopeOverride = CoroutineScope(coroutineContext + SupervisorJob())
        )

        val pending = viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Запиши кофе за 1 800 ₸ в Coffee Boom",
            amount = 1_800.0,
            merchant = "Coffee Boom",
            categoryName = "Кофе"
        )

        // Halted in pendingReview: DB/executor NOT touched yet
        assertNotNull(viewModel.pendingReview.value)
        assertEquals(pending.id, viewModel.pendingReview.value?.id)
        assertEquals(0, executions.get())
        assertEquals(0, viewModel.executedMutationCount.value)

        // Explicit confirmation executes mutation and clears pendingReview
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, executions.get())
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)

        // Reject discards without mutation
        viewModel.proposeToolCall(
            toolName = "delete_transaction",
            userMessage = "Удали последнюю операцию на 500 ₸",
            amount = 500.0,
            targetTransactionId = 99L
        )
        assertNotNull(viewModel.pendingReview.value)
        viewModel.rejectPendingReview()
        assertNull(viewModel.pendingReview.value)
        assertEquals(1, executions.get())

        service.close()
    }

    @Test
    fun addReviewCard_rendersButtonsAndDispatchesConfirmAndReject() {
        var confirmed = 0
        var rejected = 0
        val call = PendingToolCall(
            toolName = "add_transaction",
            amount = 2_400.0,
            merchant = "Zebra Coffee",
            categoryName = "Кофе",
            userMessage = "Кофе 2400 ₸"
        )

        composeTestRule.setContent {
            DapterTheme {
                AddReviewCard(
                    pendingToolCall = call,
                    onConfirm = { confirmed++ },
                    onReject = { rejected++ }
                )
            }
        }

        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AddReviewCardTags.CONFIRM_BUTTON).performClick()
        composeTestRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON).performClick()
        assertEquals(1, confirmed)
        assertEquals(1, rejected)
    }

    @Test
    fun conscienceDetectors_repeatGapLateNightAndPositiveReinforcement() {
        val t0 = 1_700_000_000_000L
        val splitReceipts = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Magnum", timestamp = t0),
            Transaction(id = 2L, accountId = 1L, amount = 600.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Magnum", timestamp = t0 + 5 * 60_000L),
            Transaction(id = 3L, accountId = 1L, amount = 700.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Magnum", timestamp = t0 + 12 * 60_000L)
        )
        assertTrue(RepeatPurchaseDetector.detect(splitReceipts).isEmpty())

        val realRepeatBurst = listOf(
            Transaction(id = 4L, accountId = 1L, amount = 1200.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Coffee", timestamp = t0),
            Transaction(id = 5L, accountId = 1L, amount = 1200.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Coffee", timestamp = t0 + 40 * 60_000L),
            Transaction(id = 6L, accountId = 1L, amount = 1200.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Coffee", timestamp = t0 + 90 * 60_000L)
        )
        val repeatInsights = RepeatPurchaseDetector.detect(realRepeatBurst)
        assertTrue(repeatInsights.any { it.type == ConscienceInsightType.REPEAT_PURCHASE })

        // Late-night detector: 02:30 AM local triggers impulse unless scheduled renewal / subscription
        val tz = TimeZone.getTimeZone("Asia/Almaty")
        val lateNightCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 14, 2, 30, 0)
        }
        val lateNightTx = Transaction(
            id = 7L,
            accountId = 1L,
            amount = 9_500.0,
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "Wolt Delivery",
            timestamp = lateNightCal.timeInMillis
        )
        assertNotNull(LateNightImpulseDetector.evaluate(lateNightTx, timeZone = tz))
        assertNull(LateNightImpulseDetector.evaluate(lateNightTx, isScheduledRenewal = true, timeZone = tz))
        assertNull(LateNightImpulseDetector.evaluate(lateNightTx, isSubscription = true, timeZone = tz))

        // Positive reinforcement: <= 80% (-20% or lower) of 4-week rolling median
        val positive = PositiveReinforcementDetector.evaluate(
            currentWeekSpend = 40_000.0,
            previousFourWeekSpends = listOf(50_000.0, 60_000.0, 50_000.0, 70_000.0) // median = 55_000, ratio ~0.727
        )
        assertNotNull(positive)
        assertEquals(ConscienceInsightType.POSITIVE_REINFORCEMENT, positive!!.type)
        assertNull(
            PositiveReinforcementDetector.evaluate(
                currentWeekSpend = 48_000.0, // > 80% of 55_000
                previousFourWeekSpends = listOf(50_000.0, 60_000.0, 50_000.0, 70_000.0)
            )
        )
    }

    @Test
    fun spendOutlookCalculator_andLearnCategoryUseCase_contracts() = runTest {
        assertEquals(7, SpendOutlookCalculator.MIN_DAYS)
        assertFalse(SpendOutlookCalculator.isStabilized(6))
        assertTrue(SpendOutlookCalculator.isStabilized(7))

        val day3 = SpendOutlookCalculator.calculate(
            spentSoFar = 90_000.0,
            monthlyBudget = 120_000.0,
            dayOfMonth = 3,
            daysInMonth = 30
        )
        assertEquals(OutlookStatus.COLLECTING_DATA, day3.status)
        assertTrue(day3.isCollectingData)

        val day15Over = SpendOutlookCalculator.calculate(
            spentSoFar = 90_000.0,
            monthlyBudget = 120_000.0,
            dayOfMonth = 15,
            daysInMonth = 30
        )
        assertEquals(OutlookStatus.OVER_BUDGET, day15Over.status)

        // LearnCategoryUseCase blacklists generic "Перевод Kaspi" and supports rollback
        val categories = listOf(
            Category(1L, "Кофе", "coffee", "#3B76EF", TransactionType.EXPENSE),
            Category(15L, "Другое", "category", "#64748B", TransactionType.EXPENSE)
        )
        val initialTxs = listOf(
            Transaction(id = 10L, accountId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 15L, merchant = "Перевод Kaspi"),
            Transaction(id = 11L, accountId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, categoryId = 15L, merchant = "Перевод Kaspi"),
            Transaction(id = 12L, accountId = 1L, amount = 1500.0, type = TransactionType.EXPENSE, categoryId = 15L, merchant = "Coffee Boom"),
            Transaction(id = 13L, accountId = 1L, amount = 1700.0, type = TransactionType.EXPENSE, categoryId = 15L, merchant = "Coffee Boom")
        )
        val gateway = InMemoryCategoryLearningGateway(categories = categories, transactions = initialTxs)
        val useCase = LearnCategoryUseCase(gateway)

        // Blacklisted generic transfer -> returns null, no rule, tx #11 stays in 15L
        val genericMove = useCase.applyLearning(initialTxs[0], targetCategoryId = 1L)
        assertNull(genericMove)
        assertTrue(gateway.snapshotRules().isEmpty())
        assertEquals(1L, gateway.snapshotTransactions().first { it.id == 10L }.categoryId)
        assertEquals(15L, gateway.snapshotTransactions().first { it.id == 11L }.categoryId)

        // Specific merchant -> learns rule & retroactively moves matching unassigned tx #13
        val move = useCase.applyLearning(initialTxs[2], targetCategoryId = 1L)
        assertNotNull(move)
        assertEquals(1, gateway.snapshotRules().size)
        assertEquals(1L, gateway.snapshotTransactions().first { it.id == 12L }.categoryId)
        assertEquals(1L, gateway.snapshotTransactions().first { it.id == 13L }.categoryId)

        // "Только для этой" keeps tx #12 in 1L and restores tx #13 + deletes learned rule
        useCase.revertToSingleTransaction(move!!)
        assertEquals(1L, gateway.snapshotTransactions().first { it.id == 12L }.categoryId)
        assertEquals(15L, gateway.snapshotTransactions().first { it.id == 13L }.categoryId)
        assertTrue(gateway.snapshotRules().isEmpty())
    }

    @Test
    fun safeToSpendGlanceWidget_andRecapPrivateMode_maskCurrencyPreservePercentages() {
        assertEquals(6, SafeToSpendGlanceWidget.RESPONSIVE_SIZES.size)
        assertEquals(WidgetLayoutTier.MICRO_PILL, resolveWidgetLayoutTier(DpSize(110.dp, 50.dp)))
        assertEquals(WidgetLayoutTier.SMALL_SQUARE, resolveWidgetLayoutTier(DpSize(110.dp, 110.dp)))
        assertEquals(WidgetLayoutTier.WIDE_BAR, resolveWidgetLayoutTier(DpSize(220.dp, 60.dp)))
        assertEquals(WidgetLayoutTier.MEDIUM_CARD, resolveWidgetLayoutTier(DpSize(220.dp, 110.dp)))
        assertEquals(WidgetLayoutTier.LARGE_CARD, resolveWidgetLayoutTier(DpSize(250.dp, 180.dp)))
        assertEquals(WidgetLayoutTier.EXPANDED_DASHBOARD, resolveWidgetLayoutTier(DpSize(320.dp, 220.dp)))

        assertEquals("•••• ₸", maskCurrencyForPrivateMode("+530 000 ₸", isPrivateMode = true))
        assertEquals("42%", maskCurrencyForPrivateMode("42%", isPrivateMode = true))
        assertEquals("•••• ₸ (43.8%)", maskCurrencyForPrivateMode("140,000 ₸ (43.8%)", isPrivateMode = true))

        val sampleRecap = MonthlyRecapData(
            monthKey = "2026-11",
            monthDisplayName = "November 2026",
            totalIncome = 850_000.0,
            totalExpenses = 320_000.0,
            netBalance = 530_000.0,
            savingsRate = 62.4,
            topCategories = listOf(
                TopCategoryRecapItem(1L, "Супермаркеты", "shopping_cart", "#3B76EF", 140_000.0, 43.8)
            ),
            totalTransactionCount = 42,
            dailyAverageSpending = 10_666.0,
            largestExpense = null
        )

        val snapshot = RecapImageExporter.buildPosterTextSnapshot(sampleRecap, isPrivateMode = true)
        assertEquals("•••• ₸", snapshot.netBalanceText)
        assertEquals("•••• ₸", snapshot.totalIncomeText)
        assertEquals("•••• ₸", snapshot.totalExpensesText)
        assertTrue(snapshot.savingsRateText.contains("62.4%"))
        assertTrue(snapshot.transactionCountText.contains("42"))
        assertTrue(snapshot.categoryRows.first().amountAndShare.contains("•••• ₸"))
        assertTrue(snapshot.categoryRows.first().amountAndShare.contains("43.8%"))

        val bitmap = RecapImageExporter.renderRecapPosterBitmap(sampleRecap, width = 360, height = 640, isPrivateMode = true)
        assertEquals(360, bitmap.width)
        assertEquals(640, bitmap.height)
        bitmap.recycle()

        composeTestRule.setContent {
            DapterTheme {
                ShareCard(
                    recapData = sampleRecap,
                    isPrivateMode = true,
                    streakDays = 14
                )
            }
        }
        composeTestRule.onNodeWithTag("recap_share_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_card_net_balance").assertTextEquals("•••• ₸")
        composeTestRule.onNodeWithTag("share_card_income").assertTextEquals("•••• ₸")
        composeTestRule.onNodeWithTag("share_card_expenses").assertTextEquals("•••• ₸")
        composeTestRule.onNodeWithText("62.4%", substring = true).assertExists()
    }

    @Test
    fun blindMcpRelayService_enforcesLoopbackTtlPairingAndInstantRevoke() {
        var now = 1_700_000_000_000L
        val relay = BlindMcpRelayService(defaultTtl = RelaySessionTtl.MINUTES_15, clock = { now })
        assertFalse(relay.directInternetAccessAllowed)

        val ticket = relay.generatePairingCode(RelaySessionTtl.MINUTES_60)
        assertEquals(6, ticket.code.length)
        assertTrue(relay.isWellFormedPairingCode(ticket.code))

        val paired = relay.pairWithCode(ticket.code)
        assertTrue(paired.isValid)
        assertTrue(relay.isSessionActive())
        assertEquals(60, relay.tileState.value.ttlMinutes)

        // Single-use ticket cannot be reused
        assertFalse(relay.validatePairingCode(ticket.code).isValid)

        relay.revokeSession()
        assertFalse(relay.isSessionActive())
    }
}
