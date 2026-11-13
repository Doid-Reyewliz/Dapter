package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FinDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinDatabaseMigrationAndRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository
    private val dbName = "test_migration_v8_v9.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)

        // Create a real v8 SQLite database
        val helper = object : SQLiteOpenHelper(context, dbName, null, 8) {
            override fun onCreate(sqliteDb: SQLiteDatabase) {
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        balance REAL NOT NULL,
                        currency TEXT NOT NULL,
                        bankBrand TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        lastFourDigits TEXT,
                        isArchived INTEGER NOT NULL,
                        coverStyle TEXT NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        accountId INTEGER NOT NULL,
                        toAccountId INTEGER,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        type TEXT NOT NULL,
                        categoryId INTEGER NOT NULL,
                        subcategoryId INTEGER,
                        merchant TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        tagsString TEXT NOT NULL,
                        isAutoCaptured INTEGER NOT NULL,
                        rawNotificationText TEXT,
                        splitParentId INTEGER,
                        isVerifiedFromStatement INTEGER NOT NULL,
                        isExcludedFromAnalytics INTEGER NOT NULL,
                        mccCode TEXT
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        iconName TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        type TEXT NOT NULL,
                        keywords TEXT NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS subcategories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        categoryId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        iconName TEXT NOT NULL,
                        keywords TEXT NOT NULL,
                        FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                sqliteDb.execSQL("CREATE INDEX IF NOT EXISTS index_subcategories_categoryId ON subcategories (categoryId)")
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS budgets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        categoryId INTEGER NOT NULL,
                        amountLimit REAL NOT NULL,
                        rolloverAmount REAL NOT NULL,
                        monthKey TEXT NOT NULL,
                        budgetType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        categoryIdsString TEXT NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS recurring_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        accountId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        amount REAL NOT NULL,
                        frequency TEXT NOT NULL,
                        nextDueDate INTEGER NOT NULL,
                        categoryId INTEGER NOT NULL,
                        isAutoRecord INTEGER NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS user_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        photoUri TEXT,
                        avatarPreset TEXT NOT NULL,
                        useDynamicColor INTEGER NOT NULL,
                        themeMode TEXT NOT NULL,
                        headerWeight INTEGER NOT NULL,
                        headerWidthScale REAL NOT NULL,
                        headerDescenderDepth REAL NOT NULL,
                        headerFontSizeSp Float NOT NULL,
                        headerLineHeightRatio REAL NOT NULL,
                        headerPresetName TEXT NOT NULL,
                        headerFontChoice TEXT NOT NULL,
                        headerIsItalic INTEGER NOT NULL,
                        headerIsUppercase INTEGER NOT NULL,
                        headerLetterSpacingSp REAL NOT NULL,
                        currency TEXT NOT NULL,
                        offlineModeEnabled INTEGER NOT NULL,
                        enableTactileHaptics INTEGER NOT NULL,
                        hourlyRate REAL NOT NULL,
                        monthlyIncome REAL NOT NULL,
                        workingHoursPerWeek INTEGER NOT NULL,
                        enableTimeCostLens INTEGER NOT NULL,
                        enableSmartRoundUp INTEGER NOT NULL,
                        roundUpStep INTEGER NOT NULL,
                        roundUpTargetGoalId INTEGER,
                        virtualRoundUpSaved REAL NOT NULL,
                        totalImpulseSaved REAL NOT NULL,
                        lastCashReconciledTime INTEGER NOT NULL,
                        lastUpdatedTimestamp INTEGER NOT NULL,
                        enableGlassmorphism INTEGER NOT NULL,
                        dashboardWidgetOrder TEXT NOT NULL,
                        hiddenDashboardWidgets TEXT NOT NULL,
                        hasCompletedSpotlightTutorial INTEGER NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        targetAmount REAL NOT NULL,
                        currentAmount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        deadlineMillis INTEGER,
                        colorHex TEXT NOT NULL,
                        iconName TEXT NOT NULL,
                        isCompleted INTEGER NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS p2p_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        contactPattern TEXT NOT NULL,
                        categoryId INTEGER NOT NULL,
                        subcategoryId INTEGER,
                        merchantOverride TEXT NOT NULL,
                        matchCount INTEGER NOT NULL,
                        lastUsedTimestamp INTEGER NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    CREATE TABLE IF NOT EXISTS impulse_cooldowns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        targetAmount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        durationHours INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        note TEXT NOT NULL
                    )
                """.trimIndent())
                sqliteDb.execSQL("""
                    INSERT INTO accounts (id, name, type, balance, currency, bankBrand, colorHex, lastFourDigits, isArchived, coverStyle)
                    VALUES (1, 'Kaspi Gold', 'DEBIT_CARD', 100000.0, 'KZT', 'KASPI', '#F14635', '4412', 0, 'AURORA')
                """.trimIndent())
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        helper.writableDatabase.close()

        db = Room.databaseBuilder(context, FinDatabase::class.java, dbName)
            .addMigrations(
                FinDatabase.MIGRATION_5_6,
                FinDatabase.MIGRATION_6_7,
                FinDatabase.MIGRATION_7_8,
                FinDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()

        repository = FinanceRepository(
            db.accountDao(),
            db.transactionDao(),
            db.categoryDao(),
            db.subcategoryDao(),
            db.budgetDao(),
            db.recurringRuleDao(),
            db.userSettingsDao(),
            db.goalDao(),
            db.p2pRuleDao(),
            db.impulseCooldownDao(),
            db.smartRuleDao(),
            db.balanceHistoryDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration 8 to 9 preserves existing v8 data and validates v9 schema`() = runBlocking {
        val accounts = repository.getAllAccountsSync()
        assertEquals(1, accounts.size)
        assertEquals("Kaspi Gold", accounts[0].name)
        assertEquals(100000.0, accounts[0].balance, 0.01)
    }

    @Test
    fun `smart rule CRUD, Flow, matchCount increment, and deleteAllData`() = runBlocking {
        val rule = SmartRule(
            name = "Magnum Rule",
            isEnabled = true,
            priority = 5,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Magnum"),
                RuleCondition(ConditionType.AMOUNT, ConditionOperator.BETWEEN, "100", "50000")
            ),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 1L, targetSubcategoryId = 1L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Groceries")
            )
        )

        val insertedId = repository.insertSmartRule(rule)
        assertTrue(insertedId > 0)

        val flowList = repository.allSmartRules.first()
        assertEquals(1, flowList.size)
        assertEquals("Magnum Rule", flowList[0].name)
        assertEquals(2, flowList[0].conditions.size)
        assertEquals("50000", flowList[0].conditions[1].secondaryValue)
        assertEquals(2, flowList[0].actions.size)

        repository.incrementSmartRuleMatchCount(insertedId)
        val enabled = repository.getEnabledSmartRulesSync()
        assertEquals(1, enabled[0].matchCount)

        repository.updateSmartRule(enabled[0].copy(isEnabled = false))
        assertTrue(repository.getEnabledSmartRulesSync().isEmpty())
        assertEquals(1, repository.getAllSmartRulesSync().size)

        repository.deleteSmartRule(insertedId)
        assertTrue(repository.getAllSmartRulesSync().isEmpty())
    }

    @Test
    fun `balance snapshot recording, Flow observation, and deleteAllData`() = runBlocking {
        val id1 = repository.recordBalanceSnapshot(1L, 120000.0, "KZT", "notification", 1000L)
        val id2 = repository.recordBalanceSnapshot(1L, 115000.0, "KZT", "notification", 2000L)
        val id3 = repository.recordBalanceSnapshot(2L, 50000.0, "KZT", "manual", 1500L)
        assertTrue(id1 > 0 && id2 > 0 && id3 > 0)

        val allHistory = repository.observeBalanceHistory().first()
        assertEquals(3, allHistory.size)
        assertEquals(1000L, allHistory[0].timestamp)
        assertEquals(1500L, allHistory[1].timestamp)
        assertEquals(2000L, allHistory[2].timestamp)

        val acc1History = repository.observeAccountBalanceHistory(1L).first()
        assertEquals(2, acc1History.size)
        assertEquals(120000.0, acc1History[0].balance, 0.01)
        assertEquals(115000.0, acc1History[1].balance, 0.01)

        repository.deleteAllData()
        assertTrue(repository.getBalanceHistorySync().isEmpty())
        assertTrue(repository.getAllSmartRulesSync().isEmpty())
    }

    @Test
    fun `deleteAllData clears non-empty smart_rules and balance_snapshots`() = runBlocking {
        repository.insertSmartRule(
            SmartRule(
                name = "Temp Rule",
                conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "100")),
                actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
            )
        )
        repository.recordBalanceSnapshot(1L, 99000.0, " ", "notification", 5000L)

        assertEquals(1, repository.getAllSmartRulesSync().size)
        val snapshots = repository.getBalanceHistorySync()
        assertEquals(1, snapshots.size)
        assertEquals("KZT", snapshots[0].currency)

        repository.deleteAllData()
        assertTrue(repository.getAllSmartRulesSync().isEmpty())
        assertTrue(repository.getBalanceHistorySync().isEmpty())
    }

    @Test
    fun `deleteAccount removes associated balance_snapshots`() = runBlocking {
        repository.recordBalanceSnapshot(1L, 100000.0, "KZT", "notification", 1000L)
        repository.recordBalanceSnapshot(1L, 95000.0, "KZT", "notification", 2000L)
        repository.recordBalanceSnapshot(2L, 50000.0, "KZT", "manual", 3000L)

        repository.deleteAccount(1L)

        assertTrue(repository.observeAccountBalanceHistory(1L).first().isEmpty())
        val remaining = repository.getBalanceHistorySync()
        assertEquals(1, remaining.size)
        assertEquals(2L, remaining[0].accountId)
    }

    @Test
    fun `SmartRuleEntity handles malformed JSON, BLOCK_TRANSACTION round-trip, and quotes or newlines`() = runBlocking {
        val malformed = com.example.data.local.entity.SmartRuleEntity(
            id = 10L,
            name = "Bad JSON",
            matchMode = "UNKNOWN_MODE",
            conditionsJson = "{not valid json",
            actionsJson = "[{broken"
        ).toDomain()
        assertEquals(MatchMode.ALL, malformed.matchMode)
        assertTrue(malformed.conditions.isEmpty())
        assertTrue(malformed.actions.isEmpty())

        val specialRule = SmartRule(
            name = "Special \"Quotes\" Rule",
            conditions = listOf(
                RuleCondition(ConditionType.SMS_TEXT, ConditionOperator.CONTAINS, "line1\nline2 \"quoted\"")
            ),
            actions = listOf(
                RuleAction(ActionType.BLOCK_TRANSACTION),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Note with \"quotes\"\nand newline")
            )
        )
        val id = repository.insertSmartRule(specialRule)
        val loaded = repository.getAllSmartRulesSync().first { it.id == id }
        assertEquals("Special \"Quotes\" Rule", loaded.name)
        assertEquals("line1\nline2 \"quoted\"", loaded.conditions[0].value)
        assertEquals(ActionType.BLOCK_TRANSACTION, loaded.actions[0].type)
        assertEquals("Note with \"quotes\"\nand newline", loaded.actions[1].noteText)
    }
}
