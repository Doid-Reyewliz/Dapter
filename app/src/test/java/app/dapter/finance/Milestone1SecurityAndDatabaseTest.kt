package app.dapter.finance

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.data.worker.AutoBackupKeyManager
import app.dapter.finance.data.worker.EncryptedBackupWorker
import app.dapter.finance.di.appModule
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Milestone1SecurityAndDatabaseTest {

    private lateinit var context: Context
    private lateinit var database: FinDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        stopKoin()
    }

    @After
    fun tearDown() {
        database.close()
        stopKoin()
    }

    @Test
    fun testPbkdf2PinHashingFormatAndDeterminism() {
        val salt = BiometricAuthManager.generateSalt(16)
        val pin = "5821"

        val hash1 = BiometricAuthManager.hashPin(pin, salt)
        val hash2 = BiometricAuthManager.hashPin(pin, salt)

        assertEquals("Hash must be exactly 64 hex characters (256-bit)", 64, hash1.length)
        assertTrue("Hash must be lowercase hexadecimal", hash1.matches(Regex("^[0-9a-f]{64}$")))
        assertEquals("Hash must be deterministic", hash1, hash2)

        val diffPinHash = BiometricAuthManager.hashPin("5822", salt)
        assertNotEquals("Different PIN must produce different hash", hash1, diffPinHash)

        val salt2 = BiometricAuthManager.generateSalt(16)
        val diffSaltHash = BiometricAuthManager.hashPin(pin, salt2)
        assertNotEquals("Different salt must produce different hash", hash1, diffSaltHash)
    }

    @Test
    fun testLegacySha256FallbackAndTransparentMigration() {
        val manager = BiometricAuthManager(context)
        val salt = BiometricAuthManager.generateSalt(16)
        val pin = "9944"

        // Store legacy SHA-256 hash in preferences
        val legacySha256Hash = BiometricAuthManager.hashPinSha256(pin, salt)
        val saltHex = BiometricAuthManager.toHexString(salt)

        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(BiometricAuthManager.KEY_PIN_HASH, legacySha256Hash)
            .putString(BiometricAuthManager.KEY_PIN_SALT, saltHex)
            .putBoolean(BiometricAuthManager.KEY_SECURITY_ENABLED, true)
            .commit()

        // Verify that checkPin succeeds using fallback
        val unlocked = manager.checkPin(pin)
        assertTrue("Legacy SHA-256 PIN must successfully unlock", unlocked)

        // Verify transparent migration to PBKDF2 hash
        val migratedHash = prefs.getString(BiometricAuthManager.KEY_PIN_HASH, null)
        val expectedPbkdf2Hash = BiometricAuthManager.hashPin(pin, salt)
        assertNotNull("Migrated hash must exist", migratedHash)
        assertEquals("Migrated hash must match PBKDF2", expectedPbkdf2Hash, migratedHash)
        assertNotEquals("Migrated hash must no longer be legacy SHA-256", legacySha256Hash, migratedHash)

        // Subsequent checkPin should use PBKDF2 directly
        assertTrue("Subsequent PIN check with PBKDF2 must succeed", manager.checkPin(pin))
    }

    @Test
    fun testAutoBackupKeyManagerSecretGenerationAndPersistence() {
        val prefs = context.getSharedPreferences(EncryptedBackupWorker.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val secret1 = AutoBackupKeyManager.getOrCreateSecret(context)
        assertEquals("Secret must be 64 hex characters (256-bit)", 64, secret1.length)
        assertTrue("Secret must be hexadecimal", secret1.matches(Regex("^[0-9a-f]{64}$")))
        assertNotEquals("Must not be the old hardcoded fallback", "DapterOfflineSafe", secret1)

        val secret2 = AutoBackupKeyManager.getOrCreateSecret(context)
        assertEquals("Secret must persist and be consistent across calls", secret1, secret2)

        // Verify user-configured override takes precedence
        prefs.edit().putString(EncryptedBackupWorker.KEY_BACKUP_PASSWORD, "UserCustomPassword123").commit()
        val userSecret = AutoBackupKeyManager.getOrCreateSecret(context)
        assertEquals("User configured password must take precedence", "UserCustomPassword123", userSecret)
    }

    @Test
    fun testDebtDaoCrudAndDomainMapping() = runBlocking {
        val debtDao = database.debtDao()

        val debtDomain = Debt(
            id = 101L,
            personName = "Алексей Смирнов",
            initialAmount = 50000.0,
            currentAmount = 50000.0,
            type = DebtType.LENT,
            currency = "KZT",
            dueDateMillis = 1750000000000L,
            note = "На покупку оборудования"
        )

        val entity = DebtEntity.fromDomain(debtDomain)
        val insertedId = debtDao.insertDebt(entity)
        assertTrue(insertedId > 0)

        val fetched = debtDao.getDebtById(debtDomain.id)
        assertNotNull(fetched)
        assertEquals("Алексей Смирнов", fetched!!.counterpartyName)
        assertEquals(50000.0, fetched.principalAmount, 0.001)
        assertEquals(0.0, fetched.paidAmount, 0.001)

        val domainRestored = fetched.toDomain()
        assertEquals(debtDomain.id, domainRestored.id)
        assertEquals(debtDomain.personName, domainRestored.personName)
        assertEquals(debtDomain.currentAmount, domainRestored.currentAmount, 0.001)
        assertFalse(domainRestored.isSettled)

        // Partial repayment
        val updatedEntity = fetched.copy(paidAmount = 20000.0)
        debtDao.updateDebt(updatedEntity)
        val afterRepay = debtDao.getDebtById(debtDomain.id)!!.toDomain()
        assertEquals(30000.0, afterRepay.currentAmount, 0.001)
        assertFalse(afterRepay.isSettled)

        // Full settlement
        val settledEntity = fetched.copy(paidAmount = 50000.0, isClosed = true)
        debtDao.updateDebt(settledEntity)
        val afterSettle = debtDao.getDebtById(debtDomain.id)!!.toDomain()
        assertEquals(0.0, afterSettle.currentAmount, 0.001)
        assertTrue(afterSettle.isSettled)

        val allDebts = debtDao.getAllDebts().first()
        assertEquals(1, allDebts.size)

        debtDao.deleteDebtById(debtDomain.id)
        val emptyList = debtDao.getAllDebts().first()
        assertTrue(emptyList.isEmpty())
    }

    @Test
    fun testCustomParserRuleDaoCrudAndActiveFiltering() = runBlocking {
        val ruleDao = database.customParserRuleDao()

        val rule1 = CustomParserRuleEntity(
            id = 1L,
            name = "Kaspi QR Supermarket",
            sourceFilter = "kz.kaspi.bank",
            pattern = "Покупка на {amount} ₸ в {merchant}",
            transactionType = "EXPENSE",
            isEnabled = true,
            priority = 10
        )

        val rule2 = CustomParserRuleEntity(
            id = 2L,
            name = "Halyk Transfer In",
            sourceFilter = "kz.halykbank",
            pattern = "(?<amount>[0-9]+) KZT (?<merchant>.*)",
            transactionType = "INCOME",
            isEnabled = false,
            priority = 5
        )

        ruleDao.insertRules(listOf(rule1, rule2))

        val allRules = ruleDao.getAllRules().first()
        assertEquals(2, allRules.size)
        assertEquals("Kaspi QR Supermarket", allRules[0].name) // Priority 10 first

        val activeRules = ruleDao.getActiveRules().first()
        assertEquals(1, activeRules.size)
        assertEquals(1L, activeRules[0].id)
        assertFalse(activeRules[0].isRegexMode)

        ruleDao.incrementMatchCount(1L)
        val updatedRule = ruleDao.getRuleById(1L)
        assertNotNull(updatedRule)
        assertEquals(1, updatedRule!!.matchCount)

        ruleDao.deleteRuleById(1L)
        assertEquals(1, ruleDao.getAllRules().first().size)
    }

    @Test
    fun testBackupManagerExportAndRestoreDebtsAndRules() = runBlocking {
        val debtDao = database.debtDao()
        val ruleDao = database.customParserRuleDao()

        debtDao.insertDebt(
            DebtEntity(
                id = 55L,
                counterpartyName = "Елена",
                direction = "BORROWED",
                principalAmount = 15000.0,
                paidAmount = 5000.0,
                currency = "KZT",
                note = "Заем на ремонт"
            )
        )

        ruleDao.insertRule(
            CustomParserRuleEntity(
                id = 77L,
                name = "BCC Coffee",
                sourceFilter = "kz.bcc",
                pattern = "Кофе {amount} {merchant}",
                transactionType = "EXPENSE",
                isEnabled = true,
                priority = 8
            )
        )

        val profile = app.dapter.finance.data.local.UserProfile(name = "Tester")
        val exportResult = BackupManager.createBackup(
            context = context,
            database = database,
            profile = profile
        )

        assertTrue(exportResult.isSuccess)
        val cursor = context.contentResolver.query(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, null, null, null, null)
        assertNotNull(cursor)
        assertTrue(cursor!!.moveToLast())
        val idCol = cursor.getColumnIndexOrThrow(android.provider.BaseColumns._ID)
        val contentId = cursor.getLong(idCol)
        val contentUri = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentId)
        val jsonContent = context.contentResolver.openInputStream(contentUri)!!.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        cursor.close()
        val root = JSONObject(jsonContent)

        assertTrue("Backup must have debts array", root.has("debts"))
        assertEquals(1, root.getJSONArray("debts").length())
        assertEquals("Елена", root.getJSONArray("debts").getJSONObject(0).getString("counterpartyName"))

        assertTrue("Backup must have custom_parser_rules array", root.has("custom_parser_rules"))
        assertEquals(1, root.getJSONArray("custom_parser_rules").length())
        assertEquals("BCC Coffee", root.getJSONArray("custom_parser_rules").getJSONObject(0).getString("name"))

        // Clear database
        debtDao.deleteAllDebts()
        ruleDao.deleteAllRules()
        assertTrue(debtDao.getAllDebtsSync().isEmpty())
        assertTrue(ruleDao.getAllRulesSync().isEmpty())

        // Restore
        val userProfileManager = app.dapter.finance.data.local.UserProfileManager(
            context = context,
            userSettingsDao = database.userSettingsDao(),
            coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        )
        val restoreResult = BackupManager.restoreBackup(
            context = context,
            database = database,
            userProfileManager = userProfileManager,
            stream = jsonContent.byteInputStream(StandardCharsets.UTF_8)
        )
        assertTrue(restoreResult.isSuccess)
        val summary = restoreResult.getOrThrow()
        assertEquals(1, summary.debtsRestored)
        assertEquals(1, summary.rulesRestored)

        val restoredDebts = debtDao.getAllDebtsSync()
        assertEquals(1, restoredDebts.size)
        assertEquals("Елена", restoredDebts[0].counterpartyName)
        assertEquals(10000.0, (restoredDebts[0].principalAmount - restoredDebts[0].paidAmount), 0.001)

        val restoredRules = ruleDao.getAllRulesSync()
        assertEquals(1, restoredRules.size)
        assertEquals("BCC Coffee", restoredRules[0].name)
        assertEquals(8, restoredRules[0].priority)
    }

    @Test
    fun testKoinDiRegistersDebtAndRuleDaos() {
        startKoin {
            androidContext(context)
            modules(appModule)
        }

        val koin = GlobalContext.get()
        val db = koin.get<FinDatabase>()
        assertNotNull("debtDao must resolve from FinDatabase", db.debtDao())
        assertNotNull("customParserRuleDao must resolve from FinDatabase", db.customParserRuleDao())

        val debtDao = koin.get<app.dapter.finance.data.local.dao.DebtDao>()
        val ruleDao = koin.get<app.dapter.finance.data.local.dao.CustomParserRuleDao>()
        assertNotNull("DebtDao must resolve directly from Koin", debtDao)
        assertNotNull("CustomParserRuleDao must resolve directly from Koin", ruleDao)
    }
}
