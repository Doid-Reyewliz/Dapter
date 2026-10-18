package app.dapter.finance

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.di.appModule
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.InternalTransferSuggestionBanner
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w600dp-h1400dp")
class ChallengerO7M4BannerAndDiStressTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    // =========================================================================
    // 1. TRANSFER BANNER BOUNDARIES: 0 PAIRS, NEGATIVE DELTA, 50 PAIRS
    // =========================================================================

    @Test
    fun testTransferBanner_zeroCandidates_rendersNoBanner() {
        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = MainUiState(
                        accounts = emptyList(),
                        transactions = emptyList(),
                        internalTransferCandidates = emptyList()
                    ),
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onConfirmInternalTransfer = {},
                    onDismissInternalTransfer = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("internal_transfer_banner").assertDoesNotExist()
    }

    @Test
    fun testTransferBanner_negativeTimeDelta_formatsSafely() {
        val expenseTx = Transaction(id = 10L, accountId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Merchant", timestamp = 1700000005000L)
        val incomeTx = Transaction(id = 20L, accountId = 2L, amount = 10000.0, type = TransactionType.INCOME, categoryId = 1L, merchant = "Merchant", timestamp = 1700000000000L) // 5s earlier
        val negativeDeltaPair = InternalTransferPair(
            expenseTransaction = expenseTx,
            incomeTransaction = incomeTx,
            timeDifferenceMillis = -5000L
        )

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = negativeDeltaPair,
                    sourceAccountName = "Src",
                    destinationAccountName = "Dst",
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Списание 10 000 ₸ со счёта «Src» и зачисление на «Dst». Разница во времени: 0 сек.").assertIsDisplayed()
    }

    @Test
    fun testTransferBanner_fiftyCandidatePairs_rendersAndInteractsWithoutCrash() {
        val pairs = (1..50).map { i ->
            val exp = Transaction(id = 1000L + i, accountId = 1L, amount = 1000.0 * i, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Exp $i", timestamp = 1700000000000L)
            val inc = Transaction(id = 2000L + i, accountId = 2L, amount = 1000.0 * i, type = TransactionType.INCOME, categoryId = 1L, merchant = "Inc $i", timestamp = 1700000060000L)
            InternalTransferPair(exp, inc, 60000L)
        }

        val clickedMerges = Collections.synchronizedList(mutableListOf<Long>())

        val state = MainUiState(
            accounts = listOf(
                Account(id = 1L, name = "Account 1", type = AccountType.DEBIT_CARD, balance = 100000.0, bankBrand = BankBrand.KASPI, colorHex = "#F00"),
                Account(id = 2L, name = "Account 2", type = AccountType.SAVINGS, balance = 200000.0, bankBrand = BankBrand.FREEDOM, colorHex = "#0FA")
            ),
            transactions = emptyList(),
            internalTransferCandidates = pairs
        )

        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = state,
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onConfirmInternalTransfer = { clickedMerges.add(it.expenseTransaction.id) },
                    onDismissInternalTransfer = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("internal_transfer_banner_1001").assertIsDisplayed()
        composeTestRule.onNodeWithTag("internal_transfer_merge_btn_1001").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, clickedMerges.size)
        assertEquals(1001L, clickedMerges[0])
    }

    // =========================================================================
    // 2. KOIN DI SINGLETON RESOLUTION UNDER 50-THREAD CONCURRENCY & REPEAT STRESS
    // =========================================================================

    @Test
    fun testKoinDi_concurrencyStress_fiftyThreadsResolveSingletons() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()

        startKoin {
            androidContext(appContext)
            modules(appModule)
        }

        val koin = GlobalContext.get()
        val numThreads = 50
        val executor = Executors.newFixedThreadPool(numThreads)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(numThreads)
        val errorCount = AtomicInteger(0)

        val resolvedDbs = Collections.synchronizedList(mutableListOf<FinDatabase>())
        val resolvedRepos = Collections.synchronizedList(mutableListOf<FinanceRepository>())
        val resolvedProfiles = Collections.synchronizedList(mutableListOf<UserProfileManager>())
        val resolvedRates = Collections.synchronizedList(mutableListOf<CurrencyRateService>())

        for (i in 0 until numThreads) {
            executor.submit {
                try {
                    startLatch.await()
                    resolvedDbs.add(koin.get<FinDatabase>())
                    resolvedRepos.add(koin.get<FinanceRepository>())
                    resolvedProfiles.add(koin.get<UserProfileManager>())
                    resolvedRates.add(koin.get<CurrencyRateService>())
                } catch (e: Throwable) {
                    errorCount.incrementAndGet()
                    e.printStackTrace()
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        assertTrue("All 50 threads must finish within 10 seconds", doneLatch.await(10, TimeUnit.SECONDS))
        executor.shutdown()

        assertEquals("Zero errors during 50-thread concurrent resolution", 0, errorCount.get())
        assertEquals(numThreads, resolvedDbs.size)

        val firstDb = resolvedDbs.first()
        val firstRepo = resolvedRepos.first()
        val firstProfile = resolvedProfiles.first()
        val firstRate = resolvedRates.first()

        for (i in 1 until numThreads) {
            assertSame("FinDatabase must be identical singleton instance across threads", firstDb, resolvedDbs[i])
            assertSame("FinanceRepository must be identical singleton instance across threads", firstRepo, resolvedRepos[i])
            assertSame("UserProfileManager must be identical singleton instance across threads", firstProfile, resolvedProfiles[i])
            assertSame("CurrencyRateService must be identical singleton instance across threads", firstRate, resolvedRates[i])
        }

        assertNotNull(firstDb.accountDao())
        assertNotNull(firstDb.transactionDao())
        assertNotNull(firstDb.categoryDao())
        assertNotNull(firstDb.subcategoryDao())
        assertNotNull(firstDb.budgetDao())
        assertNotNull(firstDb.recurringRuleDao())
        assertNotNull(firstDb.userSettingsDao())
        assertNotNull(firstDb.goalDao())
        assertNotNull(firstDb.p2pRuleDao())
        assertNotNull(firstDb.impulseCooldownDao())
    }

    @Test
    fun testKoinDi_repeatedStartStopCycles_noMemoryOrStateLeaks() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()

        for (cycle in 1..10) {
            startKoin {
                androidContext(appContext)
                modules(appModule)
            }

            val koin = GlobalContext.get()
            val db = koin.get<FinDatabase>()
            val repo = koin.get<FinanceRepository>()
            val profile = koin.get<UserProfileManager>()
            val rates = koin.get<CurrencyRateService>()

            assertNotNull("Cycle $cycle: DB must resolve", db)
            assertNotNull("Cycle $cycle: Repo must resolve", repo)
            assertNotNull("Cycle $cycle: Profile must resolve", profile)
            assertNotNull("Cycle $cycle: Rates must resolve", rates)

            stopKoin()
            assertNull("Koin must be stopped cleanly", GlobalContext.getOrNull())
        }
    }
}
