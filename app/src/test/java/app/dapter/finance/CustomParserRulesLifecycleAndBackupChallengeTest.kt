package app.dapter.finance

import android.content.ContentUris
import android.content.Context
import android.provider.BaseColumns
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.dao.CustomParserRuleDao
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.backup.BackupManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomParserRulesLifecycleAndBackupChallengeTest {

    private lateinit var context: Context
    private lateinit var database: FinDatabase
    private lateinit var ruleDao: CustomParserRuleDao
    private lateinit var repository: FinanceRepository
    private lateinit var userProfileManager: UserProfileManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ruleDao = database.customParserRuleDao()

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
            customParserRuleDao = database.customParserRuleDao()
        )

        userProfileManager = UserProfileManager(
            context = context
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    // =========================================================================
    // 1. FULL ROOM CRUD & LIFECYCLE VIA DAO AND FINANCE REPOSITORY
    // =========================================================================

    @Test
    fun testFullCrudLifecycleViaRepositoryAndDao() = runBlocking {
        // Initial state: empty
        assertTrue("Initially rules must be empty in repository", repository.getAllRulesSync().isEmpty())
        assertTrue("Initially rules flow must be empty", repository.allRules.first().isEmpty())

        // 1. Single insertion via repository
        val rule1 = CustomParserRuleEntity(
            name = "Kaspi Grocery",
            sourceFilter = "kz.kaspi.mobile",
            pattern = "Списание: {amount} {currency}, {merchant}",
            transactionType = "EXPENSE",
            targetAccountId = 1L,
            defaultCategoryId = 2L,
            isEnabled = true,
            priority = 10,
            matchCount = 0
        )
        val generatedId1 = repository.insertRule(rule1)
        assertTrue("Generated ID must be > 0", generatedId1 > 0)

        val retrieved1 = repository.getRuleById(generatedId1)
        assertNotNull("Rule must be retrieved by ID", retrieved1)
        assertEquals("Kaspi Grocery", retrieved1!!.name)
        assertEquals("kz.kaspi.mobile", retrieved1.sourceFilter)
        assertEquals("kz.kaspi.mobile", retrieved1.packageFilter)
        assertEquals("EXPENSE", retrieved1.transactionType)
        assertEquals(1L, retrieved1.targetAccountId)
        assertEquals(2L, retrieved1.defaultCategoryId)
        assertTrue(retrieved1.isEnabled)
        assertEquals(10, retrieved1.priority)
        assertEquals(0, retrieved1.matchCount)

        // 2. Bulk insertion via repository
        val rule2 = CustomParserRuleEntity(
            name = "Halyk Salary",
            sourceFilter = "kz.halykbank",
            pattern = "(?<amount>[0-9]+) KZT (?<merchant>.*)",
            transactionType = "INCOME",
            targetAccountId = null,
            defaultCategoryId = 5L,
            isEnabled = true,
            priority = 25,
            matchCount = 3
        )
        val rule3 = CustomParserRuleEntity(
            name = "Freedom Transfer",
            sourceFilter = "kz.ffin.bank",
            pattern = "Perevod: {amount} {currency} na {merchant}",
            transactionType = "TRANSFER",
            targetAccountId = 2L,
            defaultCategoryId = null,
            isEnabled = false,
            priority = 5,
            matchCount = 0
        )
        val insertedIds = repository.insertRules(listOf(rule2, rule3))
        assertEquals(2, insertedIds.size)

        assertEquals(3, repository.getAllRulesSync().size)
        assertEquals(3, repository.allRules.first().size)

        // 3. Update via repository
        val updatedRule1 = retrieved1.copy(
            name = "Kaspi Magnum Daily",
            priority = 50,
            isEnabled = false,
            pattern = "Списание: {amount} ₸, Magnum Daily.*"
        )
        repository.updateRule(updatedRule1)

        val refetched1 = repository.getRuleById(generatedId1)
        assertNotNull(refetched1)
        assertEquals("Kaspi Magnum Daily", refetched1!!.name)
        assertEquals(50, refetched1.priority)
        assertFalse(refetched1.isEnabled)
        assertEquals("Списание: {amount} ₸, Magnum Daily.*", refetched1.pattern)

        // 4. Delete single rule by ID
        repository.deleteRuleById(insertedIds[0])
        assertEquals(2, repository.getAllRulesSync().size)
        assertNull(repository.getRuleById(insertedIds[0]))

        // 5. Delete all rules via repository
        repository.deleteAllRules()
        assertTrue("All rules must be deleted", repository.getAllRulesSync().isEmpty())
        assertTrue("All rules flow must be empty after deleteAllRules", repository.allRules.first().isEmpty())
    }

    @Test
    fun testActiveFilteringAndPrioritySortingViaRepository() = runBlocking {
        // Insert rules with different priorities and enabled flags
        val rules = listOf(
            CustomParserRuleEntity(id = 101L, name = "Rule Low Active", pattern = "A", priority = 5, isEnabled = true),
            CustomParserRuleEntity(id = 102L, name = "Rule Top Active", pattern = "B", priority = 100, isEnabled = true),
            CustomParserRuleEntity(id = 103L, name = "Rule Disabled High", pattern = "C", priority = 999, isEnabled = false),
            CustomParserRuleEntity(id = 104L, name = "Rule Mid Active", pattern = "D", priority = 50, isEnabled = true),
            CustomParserRuleEntity(id = 105L, name = "Rule Disabled Low", pattern = "E", priority = 1, isEnabled = false),
            CustomParserRuleEntity(id = 106L, name = "Rule Top Active Tie 1", pattern = "F", priority = 100, isEnabled = true),
            CustomParserRuleEntity(id = 107L, name = "Rule Top Active Tie 2", pattern = "G", priority = 100, isEnabled = true)
        )
        repository.insertRules(rules)

        // Verify getAllRulesSync: all 7 rules, sorted by priority DESC, then id ASC
        val allRules = repository.getAllRulesSync()
        assertEquals(7, allRules.size)
        assertEquals(103L, allRules[0].id) // priority 999
        assertEquals(102L, allRules[1].id) // priority 100, id 102
        assertEquals(106L, allRules[2].id) // priority 100, id 106
        assertEquals(107L, allRules[3].id) // priority 100, id 107
        assertEquals(104L, allRules[4].id) // priority 50
        assertEquals(101L, allRules[5].id) // priority 5
        assertEquals(105L, allRules[6].id) // priority 1

        // Verify allRules Flow matches getAllRulesSync
        val allRulesFromFlow = repository.allRules.first()
        assertEquals(allRules.map { it.id }, allRulesFromFlow.map { it.id })

        // Verify getActiveRulesSync: only enabled rules (5 of 7), sorted by priority DESC, then id ASC
        val activeRules = repository.getActiveRulesSync()
        assertEquals(5, activeRules.size)
        assertEquals(listOf(102L, 106L, 107L, 104L, 101L), activeRules.map { it.id })
        assertTrue("Active rules must only contain enabled rules", activeRules.all { it.isEnabled })

        // Verify activeRules Flow matches getActiveRulesSync
        val activeRulesFromFlow = repository.activeRules.first()
        assertEquals(activeRules.map { it.id }, activeRulesFromFlow.map { it.id })
    }

    // =========================================================================
    // 2. ATOMIC MATCH COUNT INCREMENTATION UNDER HIGH CONCURRENCY
    // =========================================================================

    @Test
    fun testAtomicIncrementMatchCountHighConcurrencySingleRule() = runBlocking {
        val rule = CustomParserRuleEntity(
            id = 200L,
            name = "Concurrency Stress Rule",
            pattern = "Test {amount}",
            matchCount = 0
        )
        repository.insertRule(rule)

        val concurrentWorkers = 100
        val deferredList = (1..concurrentWorkers).map {
            async(Dispatchers.Default) {
                repository.incrementRuleMatchCount(200L)
            }
        }
        deferredList.awaitAll()

        val updated = repository.getRuleById(200L)
        assertNotNull(updated)
        assertEquals(
            "Atomic incrementMatchCount must equal exact count of parallel operations without lost updates",
            concurrentWorkers,
            updated!!.matchCount
        )
    }

    @Test
    fun testAtomicIncrementMatchCountInterleavedMultipleRulesConcurrency() = runBlocking {
        val ruleA = CustomParserRuleEntity(id = 301L, name = "Rule A", pattern = "A {amount}", matchCount = 0)
        val ruleB = CustomParserRuleEntity(id = 302L, name = "Rule B", pattern = "B {amount}", matchCount = 0)
        val ruleC = CustomParserRuleEntity(id = 303L, name = "Rule C", pattern = "C {amount}", matchCount = 0)
        repository.insertRules(listOf(ruleA, ruleB, ruleC))

        val incrementsPerRule = 50
        val tasks = mutableListOf<suspend () -> Unit>()

        repeat(incrementsPerRule) {
            tasks.add { repository.incrementRuleMatchCount(301L) }
            tasks.add { repository.incrementRuleMatchCount(302L) }
            tasks.add { repository.incrementRuleMatchCount(303L) }
        }
        tasks.shuffle()

        val deferreds = tasks.map { task ->
            async(Dispatchers.Default) {
                task()
            }
        }
        deferreds.awaitAll()

        val refetchedA = repository.getRuleById(301L)
        val refetchedB = repository.getRuleById(302L)
        val refetchedC = repository.getRuleById(303L)

        assertNotNull(refetchedA)
        assertNotNull(refetchedB)
        assertNotNull(refetchedC)

        assertEquals("Rule A matchCount must be exactly 50", incrementsPerRule, refetchedA!!.matchCount)
        assertEquals("Rule B matchCount must be exactly 50", incrementsPerRule, refetchedB!!.matchCount)
        assertEquals("Rule C matchCount must be exactly 50", incrementsPerRule, refetchedC!!.matchCount)
    }

    @Test
    fun testIncrementMatchCountOnNonExistentRuleIsGracefulNoOp() = runBlocking {
        // Calling increment on a non-existent rule must not crash or throw SQL exceptions
        repository.incrementRuleMatchCount(999999L)
        assertNull(repository.getRuleById(999999L))
    }

    // =========================================================================
    // 3. BACKUP & RESTORE ROUNDTRIP: FULL FIELD PRESERVATION
    // =========================================================================

    @Test
    fun testBackupAndRestorePreservesAllCustomRuleFields() = runBlocking {
        repository.deleteAllRules()

        // Rule 1: Non-null values for all possible fields, isEnabled = false
        val fullRule = CustomParserRuleEntity(
            id = 501L,
            name = "Comprehensive Custom Expense Rule",
            sourceFilter = "kz.special.bank",
            pattern = "Списание {amount} {currency} в {merchant}. Карта *{card}. Баланс: {balance}",
            transactionType = "EXPENSE",
            targetAccountId = 777L,
            defaultCategoryId = 888L,
            isEnabled = false,
            priority = 42,
            matchCount = 1337,
            createdAt = 1712345678901L
        )

        // Rule 2: Regex mode, INCOME, null target/category, isEnabled = true
        val regexRule = CustomParserRuleEntity(
            id = 502L,
            name = "Advanced Regex Income Rule",
            sourceFilter = "kz.another.bank",
            pattern = """(?<amount>[0-9]+)\s*(?<currency>KZT)\s*ot\s*(?<merchant>.*)""",
            transactionType = "INCOME",
            targetAccountId = null,
            defaultCategoryId = null,
            isEnabled = true,
            priority = 99,
            matchCount = 7,
            createdAt = 1712345699999L
        )

        repository.insertRules(listOf(fullRule, regexRule))

        // Create backup
        val profile = UserProfile(name = "EmpiricalChallenger")
        val exportResult = BackupManager.createBackup(
            context = context,
            database = database,
            profile = profile
        )
        assertTrue("createBackup must succeed", exportResult.isSuccess)

        // Read exported JSON from Downloads
        val cursor = context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            null, null, null, null
        )
        assertNotNull(cursor)
        assertTrue(cursor!!.moveToLast())
        val idCol = cursor.getColumnIndexOrThrow(BaseColumns._ID)
        val contentId = cursor.getLong(idCol)
        val contentUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentId)
        val jsonContent = context.contentResolver.openInputStream(contentUri)!!.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        cursor.close()

        val root = JSONObject(jsonContent)
        assertTrue("JSON must contain 'custom_parser_rules'", root.has("custom_parser_rules"))
        val jsonArray = root.getJSONArray("custom_parser_rules")
        assertEquals(2, jsonArray.length())

        // Verify JSON fields directly
        val jsonObj1 = (0 until jsonArray.length()).map { jsonArray.getJSONObject(it) }.first { it.getLong("id") == 501L }
        assertEquals("Comprehensive Custom Expense Rule", jsonObj1.getString("name"))
        assertEquals("kz.special.bank", jsonObj1.getString("sourceFilter"))
        assertEquals("Списание {amount} {currency} в {merchant}. Карта *{card}. Баланс: {balance}", jsonObj1.getString("pattern"))
        assertEquals("EXPENSE", jsonObj1.getString("transactionType"))
        assertEquals(777L, jsonObj1.getLong("targetAccountId"))
        assertEquals(888L, jsonObj1.getLong("defaultCategoryId"))
        assertFalse("isEnabled=false must serialize as false", jsonObj1.getBoolean("isEnabled"))
        assertEquals(42, jsonObj1.getInt("priority"))
        assertEquals(1337, jsonObj1.getInt("matchCount"))
        assertEquals(1712345678901L, jsonObj1.getLong("createdAt"))

        // Wipe DB completely
        repository.deleteAllRules()
        assertTrue("Database rules must be wiped before restore", repository.getAllRulesSync().isEmpty())

        // Restore backup
        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = jsonContent.byteInputStream(StandardCharsets.UTF_8)
        )
        assertTrue("restoreBackup must succeed", restoreResult.isSuccess)
        val summary = restoreResult.getOrThrow()
        assertEquals("Summary must report 2 rules restored", 2, summary.rulesRestored)

        // Verify all fields survived roundtrip in Room DB
        val restoredRules = repository.getAllRulesSync()
        assertEquals(2, restoredRules.size)

        val restored1 = repository.getRuleById(501L)
        assertNotNull("Rule 501 must be restored", restored1)
        assertEquals("Comprehensive Custom Expense Rule", restored1!!.name)
        assertEquals("kz.special.bank", restored1.sourceFilter)
        assertEquals("kz.special.bank", restored1.packageFilter)
        assertEquals("Списание {amount} {currency} в {merchant}. Карта *{card}. Баланс: {balance}", restored1.pattern)
        assertEquals("EXPENSE", restored1.transactionType)
        assertEquals("EXPENSE", restored1.defaultTransactionType)
        assertEquals(777L, restored1.targetAccountId)
        assertEquals(888L, restored1.defaultCategoryId)
        assertFalse("isEnabled=false must survive restore", restored1.isEnabled)
        assertEquals(42, restored1.priority)
        assertEquals(1337, restored1.matchCount)
        assertEquals(1712345678901L, restored1.createdAt)

        val restored2 = repository.getRuleById(502L)
        assertNotNull("Rule 502 must be restored", restored2)
        assertEquals("Advanced Regex Income Rule", restored2!!.name)
        assertEquals("kz.another.bank", restored2.sourceFilter)
        assertEquals("""(?<amount>[0-9]+)\s*(?<currency>KZT)\s*ot\s*(?<merchant>.*)""", restored2.pattern)
        assertEquals("INCOME", restored2.transactionType)
        assertNull(restored2.targetAccountId)
        assertNull(restored2.defaultCategoryId)
        assertTrue(restored2.isEnabled)
        assertEquals(99, restored2.priority)
        assertEquals(7, restored2.matchCount)
        assertEquals(1712345699999L, restored2.createdAt)
    }

    @Test
    fun testEncryptedBackupAndRestorePreservesCustomRules() = runBlocking {
        repository.deleteAllRules()

        val rule = CustomParserRuleEntity(
            id = 601L,
            name = "Encrypted Vault Rule",
            sourceFilter = "kz.vault.bank",
            pattern = "Vault {amount} {currency} {merchant}",
            transactionType = "EXPENSE",
            priority = 15,
            matchCount = 42,
            isEnabled = true
        )
        repository.insertRule(rule)

        val masterPassword = "SecurePassphrase#2026!"
        val profile = UserProfile(name = "CipherTester")
        val exportResult = BackupManager.createBackup(
            context = context,
            database = database,
            profile = profile,
            password = masterPassword
        )
        assertTrue(exportResult.isSuccess)

        val cursor = context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            null, null, null, null
        )
        assertNotNull(cursor)
        assertTrue(cursor!!.moveToLast())
        val idCol = cursor.getColumnIndexOrThrow(BaseColumns._ID)
        val contentId = cursor.getLong(idCol)
        val contentUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentId)
        val encryptedJson = context.contentResolver.openInputStream(contentUri)!!.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        cursor.close()

        val encRoot = JSONObject(encryptedJson)
        assertTrue("Encrypted backup root must have encrypted=true", encRoot.getBoolean("encrypted"))
        assertTrue("Encrypted backup root must have 'ciphertext'", encRoot.has("ciphertext"))
        assertFalse("Ciphertext must not expose plaintext rule name", encryptedJson.contains("Encrypted Vault Rule"))

        // Wipe DB
        repository.deleteAllRules()
        assertTrue(repository.getAllRulesSync().isEmpty())

        // Restore with wrong password must fail
        val wrongPasswordResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = encryptedJson.byteInputStream(StandardCharsets.UTF_8),
            password = "WrongPassword123"
        )
        assertTrue("Restore with wrong password must fail", wrongPasswordResult.isFailure)

        // Restore with correct password must succeed
        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = encryptedJson.byteInputStream(StandardCharsets.UTF_8),
            password = masterPassword
        )
        assertTrue("Restore with correct password must succeed", restoreResult.isSuccess)
        assertEquals(1, restoreResult.getOrThrow().rulesRestored)

        val restored = repository.getRuleById(601L)
        assertNotNull(restored)
        assertEquals("Encrypted Vault Rule", restored!!.name)
        assertEquals("kz.vault.bank", restored.sourceFilter)
        assertEquals(15, restored.priority)
        assertEquals(42, restored.matchCount)
    }

    // =========================================================================
    // 4. RETRO-COMPATIBILITY & RESILIENCE CORNER CASES
    // =========================================================================

    @Test
    fun testBackupRestoreWithLegacyKeysInJson() = runBlocking {
        repository.deleteAllRules()

        // Construct JSON using legacy key names: "packageFilter" and "defaultTransactionType"
        val legacyJson = """
        {
            "version": 8,
            "exportDate": 1700000000000,
            "userProfile": { "name": "LegacyUser" },
            "accounts": [],
            "transactions": [],
            "categories": [],
            "budgets": [],
            "custom_parser_rules": [
                {
                    "id": 701,
                    "name": "Legacy Key Rule",
                    "packageFilter": "kz.legacy.bank",
                    "pattern": "Legacy {amount} {merchant}",
                    "defaultTransactionType": "INCOME",
                    "priority": 77
                }
            ]
        }
        """.trimIndent()

        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = legacyJson.byteInputStream(StandardCharsets.UTF_8)
        )
        assertTrue(restoreResult.isSuccess)
        assertEquals(1, restoreResult.getOrThrow().rulesRestored)

        val restored = repository.getRuleById(701L)
        assertNotNull(restored)
        assertEquals("Legacy Key Rule", restored!!.name)
        assertEquals("kz.legacy.bank", restored.sourceFilter)
        assertEquals("kz.legacy.bank", restored.packageFilter)
        assertEquals("INCOME", restored.transactionType)
        assertEquals(77, restored.priority)
        assertEquals(0, restored.matchCount) // Defaulted
        assertTrue(restored.isEnabled) // Defaulted
    }

    @Test
    fun testBackupRestoreWithMissingOptionalFieldsDoesNotCrash() = runBlocking {
        repository.deleteAllRules()

        // Minimal JSON rule with only required fields (name and pattern)
        val minimalJson = """
        {
            "version": 8,
            "exportDate": 1700000000000,
            "userProfile": { "name": "MinimalUser" },
            "accounts": [],
            "transactions": [],
            "categories": [],
            "budgets": [],
            "custom_parser_rules": [
                {
                    "name": "Bare Minimal Rule",
                    "pattern": "Bare {amount}"
                }
            ]
        }
        """.trimIndent()

        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = minimalJson.byteInputStream(StandardCharsets.UTF_8)
        )
        assertTrue("Restore with minimal rule fields must succeed", restoreResult.isSuccess)
        assertEquals(1, restoreResult.getOrThrow().rulesRestored)

        val allRules = repository.getAllRulesSync()
        assertEquals(1, allRules.size)
        val rule = allRules[0]
        assertEquals("Bare Minimal Rule", rule.name)
        assertEquals("Bare {amount}", rule.pattern)
        assertEquals("", rule.sourceFilter)
        assertEquals("EXPENSE", rule.transactionType)
        assertTrue(rule.isEnabled)
        assertEquals(0, rule.priority)
        assertEquals(0, rule.matchCount)
    }
}
