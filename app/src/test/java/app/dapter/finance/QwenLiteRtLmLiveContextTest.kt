package app.dapter.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalSandboxLlmDelegate
import app.dapter.finance.di.appModule
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class QwenLiteRtLmLiveContextTest {

    @Before
    fun setUp() {
        stopKoin()
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun samplePopulatedUiState(): MainUiState {
        val acc1 = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            balance = 250_000.0,
            currency = "KZT",
            colorHex = "#F44336",
            bankBrand = BankBrand.KASPI,
            lastFourDigits = "4301"
        )
        val acc2 = Account(
            id = 2L,
            name = "Halyk Deposit",
            type = AccountType.SAVINGS,
            balance = 120_000.0,
            currency = "KZT",
            colorHex = "#4CAF50",
            bankBrand = BankBrand.HALYK,
            lastFourDigits = "8899"
        )
        val catFood = Category(
            id = 10L,
            name = "Продукты",
            iconName = "restaurant",
            colorHex = "#FF9800",
            type = TransactionType.EXPENSE
        )
        val tx1 = Transaction(
            id = 100L,
            accountId = 1L,
            amount = 15_000.0,
            type = TransactionType.EXPENSE,
            categoryId = 10L,
            merchant = "Magnum",
            currency = "KZT",
            timestamp = System.currentTimeMillis() - 3600_000L
        )
        val budget = Budget(
            id = 1L,
            categoryId = 10L,
            amountLimit = 80_000.0,
            monthKey = "2026-11"
        )

        return MainUiState(
            accounts = listOf(acc1, acc2),
            transactions = listOf(tx1),
            categories = listOf(catFood),
            budgets = listOf(budget),
            precomputedTotalBalance = 370_000.0,
            precomputedMonthlyTransactions = listOf(tx1),
            precomputedMonthlyExpense = 15_000.0,
            precomputedCategorySpendingMap = mapOf(10L to 15_000.0)
        )
    }

    @Test
    fun mainUiStateHolder_updatesAndProvidesLiveFinancialStateToChatViewModel() = runTest {
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        val stateHolder = MainUiStateHolder()
        val populatedState = samplePopulatedUiState()

        val chatViewModel = ChatViewModel(
            uiStateProvider = { stateHolder.current() },
            coroutineScopeOverride = kotlinx.coroutines.CoroutineScope(testDispatcher)
        )

        // Initial default state is empty
        chatViewModel.refreshContext().join()
        assertEquals(0.0, chatViewModel.latestContext.value?.accountsSummary?.totalBalanceKzt ?: -1.0, 0.01)

        // Live state update flows to ChatViewModel
        stateHolder.update(populatedState)
        chatViewModel.refreshContext().join()

        val context = chatViewModel.latestContext.value
        assertNotNull(context)
        assertEquals(370_000.0, context!!.accountsSummary.totalBalanceKzt, 0.01)
        assertEquals(2, context.accountsSummary.activeAccountsCount)
        assertEquals("Kaspi Gold", context.accountsSummary.accounts[0].name)
        assertEquals("4301", context.accountsSummary.accounts[0].lastFourDigits)
        assertEquals(1, context.monthlyBudgetStatus.budgets.size)
    }

    @Test
    fun aiContextRepository_systemPromptIncludesToolCallProhibitionAndNaturalLanguageInstruction() = runTest {
        val repo = AiContextRepository()
        val populatedState = samplePopulatedUiState()

        val enContext = repo.buildContext(populatedState, language = "en")
        val enPrompt = enContext.toSystemPrompt()

        // Natural conversational prompt in requested language without "100% offline" or TOOL_CALL directives
        assertTrue(enPrompt.contains("Dapter's helpful and accurate financial assistant"))
        assertTrue(enPrompt.contains("370 000 KZT"))
        assertTrue(enPrompt.contains("Kaspi Gold: 250 000 KZT (card *4301)"))
        assertTrue(enPrompt.contains("Halyk Deposit: 120 000 KZT (card *8899)"))
        assertFalse(enPrompt.contains("100% offline", ignoreCase = true))
        assertFalse(enPrompt.contains("TOOL_CALL", ignoreCase = true))

        // Default MainUiState language ("kk") produces Kazakh natural conversational prompt
        val kkContext = repo.buildContext(populatedState)
        val kkPrompt = kkContext.toSystemPrompt()
        assertTrue(kkPrompt.contains("Dapter"))
        assertTrue(kkPrompt.contains("370 000 KZT"))
        assertFalse(kkPrompt.contains("TOOL_CALL", ignoreCase = true))
    }

    @Test
    fun chatViewModel_runtimeRebinding_switchesFromEmptyToLiveContext() = runTest {
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        val populatedState = samplePopulatedUiState()

        val chatViewModel = ChatViewModel(
            coroutineScopeOverride = kotlinx.coroutines.CoroutineScope(testDispatcher)
        )

        chatViewModel.refreshContext().join()
        assertEquals(0, chatViewModel.latestContext.value?.accountsSummary?.activeAccountsCount)

        // Rebinding dynamically (e.g. from MainActivity onCreate)
        chatViewModel.uiStateProvider = { populatedState }
        chatViewModel.refreshContext().join()

        assertEquals(2, chatViewModel.latestContext.value?.accountsSummary?.activeAccountsCount)
        assertEquals(370_000.0, chatViewModel.latestContext.value?.accountsSummary?.totalBalanceKzt ?: 0.0, 0.01)
    }

    @Test
    fun koinAppModule_resolvesMainUiStateHolderAndBridgesToChatViewModel() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val koinApp = startKoin {
            androidContext(context)
            modules(appModule)
        }

        val stateHolder = koinApp.koin.get<MainUiStateHolder>()
        assertNotNull(stateHolder)

        val chatViewModel = koinApp.koin.get<ChatViewModel>()
        assertNotNull(chatViewModel)

        val liveState = samplePopulatedUiState().copy(precomputedTotalBalance = 500_000.0)
        stateHolder.update(liveState)

        // uiStateProvider injected by Koin returns the live updated state
        assertEquals(500_000.0, chatViewModel.uiStateProvider().totalBalance, 0.01)

        val llm = koinApp.koin.get<LiteRtLmServiceImpl>()
        llm.close()
    }

    @Test
    fun liteRtLmServiceImpl_fallbackToLocalSandboxWhenNativeFails() = runTest(timeout = 3.minutes) {
        val context: Context = ApplicationProvider.getApplicationContext()
        val nativeDelegate = LiteRtLmBackendDelegate(context = context)
        val sandboxFallback = LocalSandboxLlmDelegate()

        val service = LiteRtLmServiceImpl(
            backendDelegate = nativeDelegate,
            fallbackDelegate = sandboxFallback
        )

        // On host JVM test environment, native library loader cannot load C++ symbols,
        // so loadModel automatically falls back to sandboxFallback on CPU
        val loadedMode = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.CPU, loadedMode)
        assertTrue(service.isModelLoadedInRam.value)

        val reply = service.generateResponse(
            systemPrompt = "SAFE_TO_SPEND: 5000 KZT",
            userMessage = "Сколько я могу потратить сегодня?"
        )

        assertTrue(reply.isNotBlank())
        assertFalse(reply.contains("TOOL_CALL"))
        service.unloadModelNow()
        assertFalse(service.isModelLoadedInRam.value)
    }
}
