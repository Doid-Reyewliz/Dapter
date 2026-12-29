package app.dapter.finance

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.domain.deduplication.InMemoryDeletedHashStore
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.ChatMessageEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.P2PRuleEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.data.notification.ParsedNotificationResult
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.backup.BackupManager
import app.dapter.finance.domain.backup.EncryptedBackupPasswordException
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.usecase.BankNotificationIngestionUseCase
import app.dapter.finance.domain.usecase.NotificationIngestionOutcome
import java.io.ByteArrayInputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class Phase1DataIntegrityTest {

    private lateinit var context: Context
    private lateinit var database: FinDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var profileManager: UserProfileManager

    private val fixedRates = mapOf("KZT" to 1.0, "USD" to 500.0, "EUR" to 550.0)
    private val fixedConverter: (Double, String, String) -> Double = { amount, from, to ->
        val fromRate = fixedRates[from.uppercase()] ?: 1.0
        val toRate = fixedRates[to.uppercase()] ?: 1.0
        (amount * fromRate) / toRate
    }

    @Before
    fun setUp() {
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
            currencyConverter = fixedConverter
        )
        profileManager = UserProfileManager(context, database.userSettingsDao(), null)
        stopKoin()
    }

    @After
    fun tearDown() {
        database.close()
        stopKoin()
    }

    @Test
    fun backupV3_roundTripPreservesAllTablesAndExtendedTransactionFields() = runBlocking {
        database.accountDao().insertAccount(
            AccountEntity(id = 1L, name = "Kaspi Gold", type = "DEBIT_CARD", balance = 120000.0, currency = "KZT", bankBrand = "KASPI", colorHex = "#F14635")
        )
        database.categoryDao().insertCategories(
            listOf(CategoryEntity(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = "EXPENSE", keywords = "magnum"))
        )
        database.transactionDao().insertTransactions(
            listOf(
                TransactionEntity(
                    id = 10L, accountId = 1L, amount = 15000.0, currency = "KZT", type = "EXPENSE",
                    categoryId = 1L, merchant = "Magnum", timestamp = 1_700_000_000_000L, note = "groceries",
                    tagsString = "reviewed", isAutoCaptured = true, isVerifiedFromStatement = true,
                    isExcludedFromAnalytics = false, mccCode = "5411"
                ),
                TransactionEntity(
                    id = 11L, accountId = 1L, amount = 5000.0, currency = "KZT", type = "INCOME",
                    categoryId = 1L, merchant = "Friend Refund", timestamp = 1_700_000_100_000L, note = "split",
                    tagsString = "", isAutoCaptured = true, splitParentId = 10L, isExcludedFromAnalytics = true
                )
            )
        )
        database.recurringRuleDao().insertRule(
            RecurringRuleEntity(id = 20L, accountId = 1L, title = "Spotify", amount = 2500.0, frequency = "MONTHLY", nextDueDate = 1_800_000_000_000L, categoryId = 1L, isAutoRecord = true)
        )
        database.p2pRuleDao().insertRule(
            P2PRuleEntity(id = 30L, contactPattern = "Арман К.", categoryId = 1L, merchantOverride = "Обед с Арманом", matchCount = 4, lastUsedTimestamp = 1_700_000_000_000L)
        )
        database.impulseCooldownDao().insertCooldown(
            ImpulseCooldownEntity(id = 40L, title = "Mechanical Keyboard", targetAmount = 45000.0, currency = "KZT", createdAt = 1_700_000_000_000L, durationHours = 72, status = "PENDING", note = "Wait 3 days")
        )
        database.chatMessageDao().upsertMessage(
            ChatMessageEntity(id = "msg-1", author = "ASSISTANT", text = "Привет! Баланс в норме.", timestampMillis = 1_700_000_500_000L, isConfirmation = false, backendMode = "GPU")
        )

        val profile = UserProfile(
            name = "Daniyar",
            themeMode = "DARK",
            appLanguage = "ru",
            aiMascot = "capy",
            enableSmartRoundUp = true,
            roundUpStep = 1000,
            hourlyRate = 4500.0
        )
        val password = "StrongVaultPassword#2026"
        val payloadBytes = BackupManager.buildBackupPayload(context, database, profile, password).getOrThrow()

        // Wipe DB completely before restoring
        repository.deleteAllData()
        assertEquals(0, database.transactionDao().getAllTransactionsSync().size)
        assertEquals(0, database.recurringRuleDao().getAllRulesSync().size)

        // Wrong / missing password must fail with EncryptedBackupPasswordException
        val missingPwd = BackupManager.restoreBackup(context, database, profileManager, ByteArrayInputStream(payloadBytes), password = null)
        assertTrue(missingPwd.isFailure)
        assertTrue(missingPwd.exceptionOrNull() is EncryptedBackupPasswordException)

        // Restore with correct password
        val summary = BackupManager.restoreBackup(context, database, profileManager, ByteArrayInputStream(payloadBytes), password = password).getOrThrow()
        assertEquals(2, summary.transactionsRestored)
        assertEquals(1, summary.recurringRulesRestored)
        assertEquals(1, summary.p2pRulesRestored)
        assertEquals(1, summary.impulseCooldownsRestored)
        assertEquals(1, summary.chatMessagesRestored)

        val restoredTxs = database.transactionDao().getAllTransactionsSync().associateBy { it.id }
        assertTrue(restoredTxs[10L]!!.isVerifiedFromStatement)
        assertEquals("5411", restoredTxs[10L]!!.mccCode)
        assertEquals(10L, restoredTxs[11L]!!.splitParentId)
        assertTrue(restoredTxs[11L]!!.isExcludedFromAnalytics)

        assertEquals("Spotify", database.recurringRuleDao().getAllRulesSync().single().title)
        assertEquals("Арман К.", database.p2pRuleDao().getAllRulesSync().single().contactPattern)
        assertEquals("Mechanical Keyboard", database.impulseCooldownDao().getAllCooldownsSync().single().title)
        assertEquals("msg-1", database.chatMessageDao().getRecentMessages(10).single().id)
        assertEquals("capy", profileManager.profileFlow.value.aiMascot)
        assertEquals("DARK", profileManager.profileFlow.value.themeMode)
        assertTrue(profileManager.profileFlow.value.enableSmartRoundUp)
        assertEquals(1000, profileManager.profileFlow.value.roundUpStep)
    }

    @Test
    fun bankNotificationIngestion_deduplicatesRepeatPushesAndRespectsTombstones() = runBlocking {
        val accId = repository.insertAccount(
            Account(name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 100_000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F14635", lastFourDigits = "4412")
        )
        database.categoryDao().insertCategories(
            listOf(CategoryEntity(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = "EXPENSE", keywords = "magnum"))
        )
        val deduplicator = TransactionDeduplicator(InMemoryDeletedHashStore())
        var refreshCount = 0
        val useCase = BankNotificationIngestionUseCase(
            repository = repository,
            userProfileManager = profileManager,
            deduplicator = deduplicator,
            onDataMutated = { refreshCount++ }
        )

        val now = 1_750_000_000_000L
        val push1 = ParsedNotificationResult(
            bankBrand = BankBrand.KASPI,
            amount = 4500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Magnum Daily",
            cardLastFour = "4412",
            suggestedCategoryId = 1L,
            rawText = "Покупка: 4 500 ₸ Magnum Daily",
            timestamp = now,
            accountBalance = null
        )

        val firstOutcome = useCase.ingest(push1)
        assertTrue("First push must record transaction", firstOutcome is NotificationIngestionOutcome.Recorded)
        assertEquals(1, repository.getAllTransactionsSync().size)
        assertEquals(1, refreshCount)

        // Duplicate push 20 seconds later carrying calibrated account balance must NOT insert a 2nd tx, but should enrich balance
        val push2 = push1.copy(timestamp = now + 20_000L, accountBalance = 95_500.0)
        val secondOutcome = useCase.ingest(push2)
        assertTrue("Repeat push must be deduplicated", secondOutcome is NotificationIngestionOutcome.SkippedDuplicate)
        assertEquals(1, repository.getAllTransactionsSync().size)
        assertEquals(95_500.0, repository.getAccountById(accId)!!.balance, 0.01)

        // Tombstone suppression: deleted transaction must not be re-recorded
        val deletedTx = (firstOutcome as NotificationIngestionOutcome.Recorded).transaction
        deduplicator.markDeleted(deletedTx)
        repository.deleteTransaction(deletedTx)

        val thirdOutcome = useCase.ingest(push1.copy(timestamp = now + 10_000L))
        assertTrue("Deleted transaction must be suppressed by tombstone", thirdOutcome is NotificationIngestionOutcome.SkippedTombstone)
        assertEquals(0, repository.getAllTransactionsSync().size)
    }

    @Test
    fun financeRepository_crossCurrencyExpenseTransferAndGoalContributionConvertBalances() = runBlocking {
        val kztAccId = repository.insertAccount(
            Account(name = "Kaspi KZT", type = AccountType.DEBIT_CARD, balance = 100_000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F14635")
        )
        val usdAccId = repository.insertAccount(
            Account(name = "Freedom USD", type = AccountType.DEBIT_CARD, balance = 200.0, currency = "USD", bankBrand = BankBrand.FREEDOM, colorHex = "#00A859")
        )
        database.categoryDao().insertCategories(
            listOf(CategoryEntity(id = 1L, name = "Прочее", iconName = "category", colorHex = "#888", type = "EXPENSE", keywords = ""))
        )

        // 1. $10 USD expense charged on KZT account (rate 500) -> must deduct 5,000 KZT (not 10 KZT!)
        val usdExpense = Transaction(
            accountId = kztAccId,
            amount = 10.0,
            currency = "USD",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "OpenAI",
            timestamp = System.currentTimeMillis()
        )
        val usdExpenseId = repository.insertTransaction(usdExpense)
        assertEquals(95_000.0, repository.getAccountById(kztAccId)!!.balance, 0.01)

        // 2. Deleting the USD expense must restore +5,000 KZT
        repository.deleteTransaction(usdExpenseId)
        assertEquals(100_000.0, repository.getAccountById(kztAccId)!!.balance, 0.01)

        // 3. Cross-currency transfer: 50,000 KZT from KZT account to USD account -> -50,000 KZT and +100 USD
        val transfer = Transaction(
            accountId = kztAccId,
            toAccountId = usdAccId,
            amount = 50_000.0,
            currency = "KZT",
            type = TransactionType.TRANSFER,
            categoryId = 1L,
            merchant = "FX Transfer",
            timestamp = System.currentTimeMillis()
        )
        repository.insertTransaction(transfer)
        assertEquals(50_000.0, repository.getAccountById(kztAccId)!!.balance, 0.01)
        assertEquals(300.0, repository.getAccountById(usdAccId)!!.balance, 0.01)

        // 4. Contributing 25,000 KZT to a KZT goal from a USD account -> deducts 50 USD and excludes tx from analytics
        val goalId = repository.insertGoal(Goal(title = "MacBook", targetAmount = 500_000.0, currentAmount = 0.0, currency = "KZT"))
        repository.contributeToGoal(goalId = goalId, amount = 25_000.0, sourceAccountId = usdAccId, note = "Savings")
        assertEquals(250.0, repository.getAccountById(usdAccId)!!.balance, 0.01)
        assertEquals(25_000.0, repository.getGoalById(goalId)!!.currentAmount, 0.01)
        val goalTx = repository.getAllTransactionsSync().first { it.merchant.contains("MacBook") }
        assertTrue("Goal transfer must be excluded from analytics", goalTx.isExcludedFromAnalytics)
        assertFalse(goalTx.isAutoCaptured)
    }
}
