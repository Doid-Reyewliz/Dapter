package app.dapter.finance

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.domain.backup.BackupManager
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Milestone1AdversarialChallengeTest {

    private lateinit var context: Context
    private lateinit var database: FinDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    // =========================================================================
    // 1. PIN HASHING & PBKDF2 EMPIRICAL TESTS
    // =========================================================================

    @Test
    fun testHashPinFormatExact64LowercaseHexChars() {
        val testPins = listOf("0", "0000", "1234", "987654321", "p@ssw0rd!#$%", "казахстан_тенге_2026")
        val salt = BiometricAuthManager.generateSalt(16)

        for (pin in testPins) {
            val hash = BiometricAuthManager.hashPin(pin, salt)
            assertEquals("Hash length must be exactly 64 characters for pin: $pin", 64, hash.length)
            assertTrue("Hash must be strictly lowercase hex [0-9a-f] for pin: $pin", hash.matches(Regex("^[0-9a-f]{64}$")))
        }
    }

    @Test
    fun testPbkdf2DeterminismAndCollisionResistance() {
        val pin1 = "4491"
        val pin2 = "4492"
        val saltA = BiometricAuthManager.generateSalt(16)
        val saltB = BiometricAuthManager.generateSalt(16)

        val hashA1_run1 = BiometricAuthManager.hashPin(pin1, saltA)
        val hashA1_run2 = BiometricAuthManager.hashPin(pin1, saltA)
        assertEquals("PBKDF2 must be strictly deterministic for identical PIN and salt", hashA1_run1, hashA1_run2)

        val hashA2 = BiometricAuthManager.hashPin(pin2, saltA)
        assertNotEquals("Different PIN with same salt must yield different hashes", hashA1_run1, hashA2)

        val hashB1 = BiometricAuthManager.hashPin(pin1, saltB)
        assertNotEquals("Same PIN with different salts must yield different hashes", hashA1_run1, hashB1)
    }

    @Test
    fun testAdversarialPinExtremes() {
        val salt = BiometricAuthManager.generateSalt(16)

        // 1. Empty string PIN
        val emptyPinHash = BiometricAuthManager.hashPin("", salt)
        assertEquals(64, emptyPinHash.length)
        assertTrue(emptyPinHash.matches(Regex("^[0-9a-f]{64}$")))

        // 2. Huge PIN (5000 chars)
        val hugePin = "A".repeat(5000)
        val hugePinHash = BiometricAuthManager.hashPin(hugePin, salt)
        assertEquals(64, hugePinHash.length)
        assertTrue(hugePinHash.matches(Regex("^[0-9a-f]{64}$")))

        // 3. Whitespace sensitivity
        val hashWithSpaces = BiometricAuthManager.hashPin(" 1234 ", salt)
        val hashNoSpaces = BiometricAuthManager.hashPin("1234", salt)
        assertNotEquals("PIN hashing must not implicitly strip whitespace unless explicitly specified", hashWithSpaces, hashNoSpaces)

        // 4. Large salt (256 bytes)
        val largeSalt = ByteArray(256) { it.toByte() }
        val largeSaltHash = BiometricAuthManager.hashPin("1234", largeSalt)
        assertEquals(64, largeSaltHash.length)
        assertTrue(largeSaltHash.matches(Regex("^[0-9a-f]{64}$")))
    }

    @Test
    fun testLegacySha256UnlockAndTransparentMigration() {
        val manager = BiometricAuthManager(context)
        val salt = BiometricAuthManager.generateSalt(16)
        val pin = "7382"

        // Set up legacy SHA-256 credentials in SharedPreferences
        val legacySha256Hash = BiometricAuthManager.hashPinSha256(pin, salt)
        val saltHex = BiometricAuthManager.toHexString(salt)
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(BiometricAuthManager.KEY_PIN_HASH, legacySha256Hash)
            .putString(BiometricAuthManager.KEY_PIN_SALT, saltHex)
            .putBoolean(BiometricAuthManager.KEY_SECURITY_ENABLED, true)
            .commit()

        manager.lock()
        assertTrue("Manager should be locked initially", manager.isLocked.value)

        // 1. Successful legacy check unlocks and migrates
        val checkResult = manager.checkPin(pin)
        assertTrue("Legacy SHA-256 PIN must successfully unlock", checkResult)
        assertFalse("Manager must be unlocked after valid PIN check", manager.isLocked.value)

        val updatedHash = prefs.getString(BiometricAuthManager.KEY_PIN_HASH, null)
        val expectedPbkdf2Hash = BiometricAuthManager.hashPin(pin, salt)
        assertEquals("Stored hash must be transparently upgraded to PBKDF2", expectedPbkdf2Hash, updatedHash)
        assertNotEquals("Stored hash must no longer be the legacy SHA-256 hash", legacySha256Hash, updatedHash)

        // 2. Subsequent unlock works directly via PBKDF2 path
        manager.lock()
        assertTrue(manager.isLocked.value)
        val secondCheckResult = manager.checkPin(pin)
        assertTrue("Second PIN check with migrated PBKDF2 must succeed", secondCheckResult)
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun testLegacySha256WrongPinDoesNotUnlockAndPreservesHash() {
        val manager = BiometricAuthManager(context)
        val salt = BiometricAuthManager.generateSalt(16)
        val correctPin = "8821"
        val wrongPin = "0000"

        val legacySha256Hash = BiometricAuthManager.hashPinSha256(correctPin, salt)
        val saltHex = BiometricAuthManager.toHexString(salt)
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(BiometricAuthManager.KEY_PIN_HASH, legacySha256Hash)
            .putString(BiometricAuthManager.KEY_PIN_SALT, saltHex)
            .putBoolean(BiometricAuthManager.KEY_SECURITY_ENABLED, true)
            .commit()

        manager.lock()
        assertTrue(manager.isLocked.value)

        // Attempt check with WRONG PIN
        val wrongCheckResult = manager.checkPin(wrongPin)
        assertFalse("Wrong PIN must be rejected", wrongCheckResult)
        assertTrue("Manager must remain locked on wrong PIN", manager.isLocked.value)

        // Hash in preferences MUST NOT be changed or corrupted
        val preservedHash = prefs.getString(BiometricAuthManager.KEY_PIN_HASH, null)
        assertEquals("Legacy hash must be preserved unchanged after wrong PIN attempt", legacySha256Hash, preservedHash)

        // Now attempt check with CORRECT PIN -> must succeed
        val correctCheckResult = manager.checkPin(correctPin)
        assertTrue("Correct PIN must succeed after previous failed attempts", correctCheckResult)
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun testClearPinResetsAllCredentialsAndLockState() {
        val manager = BiometricAuthManager(context)
        manager.setPin("1122")
        assertTrue(manager.isSecurityEnabled)

        manager.clearPin()
        assertFalse("Security must be disabled after clearPin", manager.isSecurityEnabled)
        assertFalse("Manager must not be locked after clearPin", manager.isLocked.value)

        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        assertNull("PIN hash must be removed", prefs.getString(BiometricAuthManager.KEY_PIN_HASH, null))
        assertNull("PIN salt must be removed", prefs.getString(BiometricAuthManager.KEY_PIN_SALT, null))

        // checkPin on cleared state must return false
        assertFalse("checkPin on cleared PIN must return false", manager.checkPin("1122"))
    }

    @Test
    fun testMalformedSaltHandling() {
        val manager = BiometricAuthManager(context)
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)

        // Case 1: Null hash or null salt
        prefs.edit().clear().commit()
        assertFalse(manager.checkPin("1234"))

        // Case 2: Odd-length corrupted hex string
        // Adversarial check: verify behavior when salt is corrupted
        prefs.edit()
            .putString(BiometricAuthManager.KEY_PIN_HASH, "a".repeat(64))
            .putString(BiometricAuthManager.KEY_PIN_SALT, "abc") // odd length
            .commit()

        try {
            val result = manager.checkPin("1234")
            assertFalse(result)
        } catch (e: Exception) {
            // Documented vulnerability / finding: fromHexString throws IndexOutOfBoundsException on odd-length hex
            assertTrue("Expected String/Array IndexOutOfBoundsException on odd-length hex: ${e.javaClass.simpleName}",
                e is IndexOutOfBoundsException || e is IllegalArgumentException)
        }
    }

    // =========================================================================
    // 2. ROOM MIGRATION_7_8 & SCHEMA EMPIRICAL TESTS
    // =========================================================================

    @Test
    fun testMigration7to8CreatesTablesNonDestructively() {
        val db: SupportSQLiteDatabase = database.openHelper.writableDatabase

        // Drop debts and custom_parser_rules to simulate SQLite state at version 7
        db.execSQL("DROP TABLE IF EXISTS `debts`")
        db.execSQL("DROP TABLE IF EXISTS `custom_parser_rules`")

        // Seed an account and transaction to verify existing data survives migration
        db.execSQL("""
            INSERT INTO `accounts` (`id`, `name`, `type`, `balance`, `currency`, `bankBrand`, `colorHex`, `lastFourDigits`, `isArchived`)
            VALUES (999, 'Test Migration Account', 'DEBIT_CARD', 123456.0, 'KZT', 'KASPI', '#FF0000', '9999', 0)
        """.trimIndent())

        db.execSQL("""
            INSERT INTO `categories` (`id`, `name`, `iconName`, `colorHex`, `type`, `keywords`)
            VALUES (888, 'Migration Cat', 'star', '#00FF00', 'EXPENSE', 'migration')
        """.trimIndent())

        db.execSQL("""
            INSERT INTO `transactions` (`id`, `accountId`, `amount`, `currency`, `type`, `categoryId`, `merchant`, `timestamp`, `note`, `tagsString`, `isAutoCaptured`, `isVerifiedFromStatement`, `isExcludedFromAnalytics`)
            VALUES (777, 999, 5000.0, 'KZT', 'EXPENSE', 888, 'Pre-Migration Merchant', 1700000000000, 'Pre-migration note', 'tag', 0, 0, 0)
        """.trimIndent())

        // Run MIGRATION_7_8
        FinDatabase.MIGRATION_7_8.migrate(db)

        // 1. Verify pre-existing data was NOT destroyed
        val accCursor = db.query("SELECT name, balance FROM accounts WHERE id = 999")
        assertTrue("Pre-existing account must survive migration", accCursor.moveToFirst())
        assertEquals("Test Migration Account", accCursor.getString(0))
        assertEquals(123456.0, accCursor.getDouble(1), 0.001)
        accCursor.close()

        val txCursor = db.query("SELECT merchant, amount FROM transactions WHERE id = 777")
        assertTrue("Pre-existing transaction must survive migration", txCursor.moveToFirst())
        assertEquals("Pre-Migration Merchant", txCursor.getString(0))
        assertEquals(5000.0, txCursor.getDouble(1), 0.001)
        txCursor.close()

        // 2. Verify table 'debts' exists and has all expected columns
        val debtsTableInfo = db.query("PRAGMA table_info(debts)")
        val debtColumns = mutableListOf<String>()
        while (debtsTableInfo.moveToNext()) {
            debtColumns.add(debtsTableInfo.getString(1)) // Column name is at index 1
        }
        debtsTableInfo.close()

        val expectedDebtColumns = listOf(
            "id", "counterpartyName", "counterpartyPhone", "direction",
            "principalAmount", "paidAmount", "currency", "createdAt",
            "dueDateMillis", "note", "linkedAccountId", "isClosed", "reminderEnabled"
        )
        for (col in expectedDebtColumns) {
            assertTrue("Table debts must contain column '$col'", debtColumns.contains(col))
        }

        // 3. Verify table 'custom_parser_rules' exists and has all expected columns
        val rulesTableInfo = db.query("PRAGMA table_info(custom_parser_rules)")
        val ruleColumns = mutableListOf<String>()
        while (rulesTableInfo.moveToNext()) {
            ruleColumns.add(rulesTableInfo.getString(1))
        }
        rulesTableInfo.close()

        val expectedRuleColumns = listOf(
            "id", "name", "sourceFilter", "pattern", "transactionType",
            "targetAccountId", "defaultCategoryId", "isEnabled",
            "priority", "matchCount", "createdAt"
        )
        for (col in expectedRuleColumns) {
            assertTrue("Table custom_parser_rules must contain column '$col'", ruleColumns.contains(col))
        }

        // 4. Verify insertion into newly migrated tables succeeds
        db.execSQL("""
            INSERT INTO `debts` (`id`, `counterpartyName`, `direction`, `principalAmount`, `paidAmount`, `currency`, `createdAt`, `note`, `isClosed`, `reminderEnabled`)
            VALUES (10, 'Иван', 'LENT', 20000.0, 0.0, 'KZT', 1700000000000, 'Долг', 0, 0)
        """.trimIndent())

        val testDebtCursor = db.query("SELECT counterpartyName, principalAmount FROM debts WHERE id = 10")
        assertTrue(testDebtCursor.moveToFirst())
        assertEquals("Иван", testDebtCursor.getString(0))
        assertEquals(20000.0, testDebtCursor.getDouble(1), 0.001)
        testDebtCursor.close()

        // 5. Test idempotency: running MIGRATION_7_8 again should not fail
        FinDatabase.MIGRATION_7_8.migrate(db)
    }

    // =========================================================================
    // 3. ROOM DAOS ADVERSARIAL & BOUNDARY TESTS
    // =========================================================================

    @Test
    fun testDebtDaoExhaustiveCrudAndBoundaryConditions() = runBlocking {
        val debtDao = database.debtDao()
        debtDao.deleteAllDebts()

        // 1. Debt with all nullable fields as null
        val debtNulls = DebtEntity(
            id = 1L,
            counterpartyName = "Анна",
            counterpartyPhone = null,
            direction = "BORROWED",
            principalAmount = 100000.0,
            paidAmount = 0.0,
            currency = "USD",
            createdAt = 1000L,
            dueDateMillis = null,
            note = "",
            linkedAccountId = null,
            isClosed = false,
            reminderEnabled = false
        )
        debtDao.insertDebt(debtNulls)

        val retrieved1 = debtDao.getDebtById(1L)
        assertNotNull(retrieved1)
        assertNull(retrieved1!!.counterpartyPhone)
        assertNull(retrieved1.dueDateMillis)
        assertNull(retrieved1.linkedAccountId)
        assertEquals("BORROWED", retrieved1.direction)

        // 2. Domain conversion edge cases
        // Overpaid debt: paidAmount > principalAmount
        val overpaidEntity = debtNulls.copy(paidAmount = 150000.0)
        val overpaidDomain = overpaidEntity.toDomain()
        assertEquals("Remaining amount must be coerced to at least 0.0", 0.0, overpaidDomain.currentAmount, 0.001)
        assertTrue("Overpaid debt must be marked as settled", overpaidDomain.isSettled)

        // Invalid direction string fallback
        val invalidDirEntity = debtNulls.copy(direction = "UNKNOWN_DIRECTION")
        val invalidDirDomain = invalidDirEntity.toDomain()
        assertEquals("Invalid direction should safely fallback to LENT", DebtType.LENT, invalidDirDomain.type)

        // 3. Ordering: open debts before closed debts, newer before older
        val openOlder = DebtEntity(id = 2L, counterpartyName = "Open Older", direction = "LENT", principalAmount = 10.0, createdAt = 100L, isClosed = false)
        val openNewer = DebtEntity(id = 3L, counterpartyName = "Open Newer", direction = "LENT", principalAmount = 10.0, createdAt = 500L, isClosed = false)
        val closedNewest = DebtEntity(id = 4L, counterpartyName = "Closed Newest", direction = "LENT", principalAmount = 10.0, createdAt = 1000L, isClosed = true)

        debtDao.insertDebts(listOf(openOlder, openNewer, closedNewest))

        val ordered = debtDao.getAllDebtsSync()
        // Expected order: Anna (id=1, createdAt=1000), Open Newer (id=3, createdAt=500), Open Older (id=2, createdAt=100), Closed Newest (id=4, isClosed=true)
        assertFalse("First element must be open", ordered[0].isClosed)
        assertEquals(1L, ordered[0].id)
        assertEquals(3L, ordered[1].id)
        assertEquals(2L, ordered[2].id)
        assertTrue("Last element must be closed", ordered.last().isClosed)
        assertEquals(4L, ordered.last().id)
    }

    @Test
    fun testCustomParserRuleDaoPriorityAndRegexModeDetection() = runBlocking {
        val ruleDao = database.customParserRuleDao()
        ruleDao.deleteAllRules()

        // 1. Placeholder rule
        val placeholderRule = CustomParserRuleEntity(
            id = 1L,
            name = "Placeholder Rule",
            packageFilter = "com.bank",
            pattern = "Списание {amount} ₸ в {merchant}",
            isRegexMode = false,
            defaultTransactionType = "EXPENSE",
            priority = 10,
            isEnabled = true
        )
        assertFalse("Should be detected as placeholder mode", placeholderRule.isRegexMode)
        assertEquals("com.bank", placeholderRule.packageFilter)
        assertEquals("com.bank", placeholderRule.sourceFilter)

        // 2. Regex rule with named groups
        val regexRule = CustomParserRuleEntity(
            id = 2L,
            name = "Regex Rule",
            packageFilter = "com.otherbank",
            pattern = "(?<amount>[0-9]+) KZT (?<merchant>.*)",
            isRegexMode = true,
            defaultTransactionType = "INCOME",
            priority = 50,
            isEnabled = true
        )
        assertTrue("Should be detected as regex mode", regexRule.isRegexMode)

        // 3. Disabled high priority rule
        val disabledRule = CustomParserRuleEntity(
            id = 3L,
            name = "Disabled Rule",
            sourceFilter = "com.disabled",
            pattern = "(?<amount>[0-9]+)",
            priority = 100,
            isEnabled = false
        )

        ruleDao.insertRules(listOf(placeholderRule, regexRule, disabledRule))

        // getAllRulesSync() returns all sorted by priority DESC
        val allRules = ruleDao.getAllRulesSync()
        assertEquals(3, allRules.size)
        assertEquals(3L, allRules[0].id) // priority 100
        assertEquals(2L, allRules[1].id) // priority 50
        assertEquals(1L, allRules[2].id) // priority 10

        // getActiveRulesSync() filters out disabled
        val activeRules = ruleDao.getActiveRulesSync()
        assertEquals(2, activeRules.size)
        assertEquals(2L, activeRules[0].id) // priority 50
        assertEquals(1L, activeRules[1].id) // priority 10

        // Test incrementMatchCount
        ruleDao.incrementMatchCount(2L)
        ruleDao.incrementMatchCount(2L)
        val updated = ruleDao.getRuleById(2L)
        assertEquals(2, updated!!.matchCount)
    }

    // =========================================================================
    // 4. BACKUP & RESTORE RETRO-COMPATIBILITY TESTS
    // =========================================================================

    @Test
    fun testBackupRestoreBackwardCompatibilityWithVersion7Format() = runBlocking {
        val debtDao = database.debtDao()
        val ruleDao = database.customParserRuleDao()
        debtDao.deleteAllDebts()
        ruleDao.deleteAllRules()

        // JSON backup from legacy schema version 7 without "debts" or "custom_parser_rules"
        val v7BackupJson = """
        {
            "version": 7,
            "exportDate": 1700000000000,
            "userProfile": { "name": "LegacyUser" },
            "accounts": [],
            "transactions": [],
            "categories": [],
            "budgets": []
        }
        """.trimIndent()

        val userProfileManager = app.dapter.finance.data.local.UserProfileManager(
            context = context,
            userSettingsDao = database.userSettingsDao(),
            coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        )

        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = v7BackupJson.byteInputStream(StandardCharsets.UTF_8)
        )

        assertTrue("Restore from version 7 backup without debts/rules must succeed", restoreResult.isSuccess)
        val summary = restoreResult.getOrThrow()
        assertEquals(0, summary.debtsRestored)
        assertEquals(0, summary.rulesRestored)
        assertTrue(debtDao.getAllDebtsSync().isEmpty())
        assertTrue(ruleDao.getAllRulesSync().isEmpty())
    }
}
