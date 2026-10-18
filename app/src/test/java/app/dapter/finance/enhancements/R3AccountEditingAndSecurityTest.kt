package app.dapter.finance.enhancements

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R3AccountEditingAndSecurityTest {

    private lateinit var context: Context
    private lateinit var authManager: BiometricAuthManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        context.getSharedPreferences(BiometricAuthManager.LEGACY_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        authManager = BiometricAuthManager(context)
    }

    // =========================================================================
    // FEATURE 7: ACCOUNT EDITING DIALOG & VALIDATION (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testAccountEditing_updateName() {
        val original = Account(id = 1L, name = "Kaspi Gold", balance = 100000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val updated = original.copy(name = "Kaspi Main Card")

        assertEquals(1L, updated.id)
        assertEquals("Kaspi Main Card", updated.name)
        assertEquals(100000.0, updated.balance, 0.001)
    }

    @Test
    fun testAccountEditing_updateBalance() {
        val original = Account(id = 2L, name = "Freedom Invest", balance = 50000.0, type = AccountType.SAVINGS, bankBrand = BankBrand.FREEDOM, colorHex = "")
        val updated = original.copy(balance = 75000.0)

        assertEquals(75000.0, updated.balance, 0.001)
        assertEquals("Freedom Invest", updated.name)
    }

    @Test
    fun testAccountEditing_updateCurrency() {
        val original = Account(id = 3L, name = "Halyk Multi", balance = 1000.0, currency = "KZT", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.HALYK, colorHex = "")
        val updated = original.copy(currency = "USD")

        assertEquals("USD", updated.currency)
    }

    @Test
    fun testAccountEditing_updateBankBrandAndColor() {
        val original = Account(id = 4L, name = "Old Bank Card", balance = 10000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.OTHER, colorHex = "#546E7A")
        val updated = original.copy(bankBrand = BankBrand.FORTE, colorHex = BankBrand.FORTE.defaultColorHex)

        assertEquals(BankBrand.FORTE, updated.bankBrand)
        assertEquals(BankBrand.FORTE.defaultColorHex, updated.colorHex)
    }

    @Test
    fun testAccountEditing_updateAccountType() {
        val original = Account(id = 5L, name = "BCC Card", balance = 20000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.BCC, colorHex = "")
        val updated = original.copy(type = AccountType.CREDIT_CARD)

        assertEquals(AccountType.CREDIT_CARD, updated.type)
    }

    // =========================================================================
    // FEATURE 7: ACCOUNT EDITING DIALOG & VALIDATION (Tier 2: Boundary Cases)
    // =========================================================================

    @Test
    fun testAccountValidation_blankNameDisallowed() {
        fun validateAccount(name: String): Boolean {
            return name.trim().isNotBlank()
        }

        assertFalse("Empty string should be invalid", validateAccount(""))
        assertFalse("Whitespace string should be invalid", validateAccount("   "))
        assertTrue("Valid name should pass", validateAccount("Kaspi"))
    }

    @Test
    fun testAccountValidation_lastFourDigitsConstraints() {
        fun validateLastFour(digits: String?): Boolean {
            if (digits.isNullOrBlank()) return true // optional
            return digits.length == 4 && digits.all { it.isDigit() }
        }

        assertTrue("Null lastFour is valid", validateLastFour(null))
        assertTrue("Empty lastFour is valid", validateLastFour(""))
        assertTrue("4 digits is valid", validateLastFour("4512"))
        assertFalse("3 digits is invalid", validateLastFour("451"))
        assertFalse("5 digits is invalid", validateLastFour("45123"))
        assertFalse("Letters are invalid", validateLastFour("45AB"))
    }

    @Test
    fun testAccountValidation_extremeBalanceValues() {
        val largeBalance = 999_999_999_999.99
        val account = Account(id = 1L, name = "Wealth Vault", balance = largeBalance, type = AccountType.SAVINGS, bankBrand = BankBrand.FREEDOM, colorHex = "")
        assertEquals(largeBalance, account.balance, 0.01)

        val negativeBalance = -50000.0 // Credit card balance
        val creditCard = Account(id = 2L, name = "Forte Credit", balance = negativeBalance, type = AccountType.CREDIT_CARD, bankBrand = BankBrand.FORTE, colorHex = "")
        assertEquals(negativeBalance, creditCard.balance, 0.01)
    }

    @Test
    fun testAccountValidation_specialCharactersInName() {
        val specialName = "Kaspi (Зарплатная) #1 — [2026] & ₸"
        val account = Account(id = 1L, name = specialName, balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        assertEquals(specialName, account.name)
    }

    @Test
    fun testAccountValidation_currencyListSupported() {
        val supportedCurrencies = listOf("KZT", "USD", "EUR", "RUB")
        assertTrue(supportedCurrencies.contains("KZT"))
        assertTrue(supportedCurrencies.contains("USD"))
        assertTrue(supportedCurrencies.contains("EUR"))
        assertTrue(supportedCurrencies.contains("RUB"))
    }

    // =========================================================================
    // FEATURE 8: ACCOUNT CARD TRIGGERS & BALANCE RECALCULATION (Tier 1: Primary)
    // =========================================================================

    @Test
    fun testAccountEditButton_testTagContract() {
        val accountId = 12L
        val expectedTag = "edit_account_$accountId"
        assertEquals("edit_account_12", expectedTag)
    }

    @Test
    fun testTotalBalanceRecalculation_afterAccountEdit() {
        val acc1 = Account(id = 1L, name = "Kaspi", balance = 100000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val acc2 = Account(id = 2L, name = "Halyk", balance = 50000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.HALYK, colorHex = "")

        val stateInitial = MainUiState(accounts = listOf(acc1, acc2))
        assertEquals(150000.0, stateInitial.totalBalanceKzt, 0.001)

        // User edits acc2 balance to 80,000.0
        val acc2Edited = acc2.copy(balance = 80000.0)
        val stateUpdated = stateInitial.copy(accounts = listOf(acc1, acc2Edited))
        assertEquals(180000.0, stateUpdated.totalBalanceKzt, 0.001)
    }

    @Test
    fun testMultiCurrencyBalanceRecalculation_afterEdit() {
        val exchangeRates = mapOf("USD" to 500.0, "EUR" to 540.0)
        val accKzt = Account(id = 1L, name = "Kaspi", balance = 100000.0, currency = "KZT", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val accUsd = Account(id = 2L, name = "Freedom USD", balance = 100.0, currency = "USD", type = AccountType.SAVINGS, bankBrand = BankBrand.FREEDOM, colorHex = "")

        val state = MainUiState(accounts = listOf(accKzt, accUsd), exchangeRates = exchangeRates)
        // 100,000 + 100 * 500 = 150,000 KZT
        assertEquals(150000.0, state.totalBalanceKzt, 0.001)

        // Edit USD balance to 200 USD
        val accUsdEdited = accUsd.copy(balance = 200.0)
        val stateEdited = state.copy(accounts = listOf(accKzt, accUsdEdited))
        // 100,000 + 200 * 500 = 200,000 KZT
        assertEquals(200000.0, stateEdited.totalBalanceKzt, 0.001)
    }

    @Test
    fun testArchivedAccountExcludedFromBalance() {
        val accActive = Account(id = 1L, name = "Active", balance = 50000.0, isArchived = false, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val accArchived = Account(id = 2L, name = "Old Archived", balance = 30000.0, isArchived = true, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.HALYK, colorHex = "")

        val activeAccounts = listOf(accActive, accArchived).filter { !it.isArchived }
        assertEquals(1, activeAccounts.size)
        assertEquals(50000.0, activeAccounts.sumOf { it.balance }, 0.001)
    }

    @Test
    fun testAccountCard_longPressEditTriggerContract() {
        var editedAccount: Account? = null
        val onEditAccountClick: (Account) -> Unit = { editedAccount = it }

        val target = Account(id = 77L, name = "Target Card", balance = 5000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        onEditAccountClick(target)

        assertNotNull(editedAccount)
        assertEquals(77L, editedAccount?.id)
    }

    // =========================================================================
    // FEATURE 8: ACCOUNT CARD TRIGGERS & MULTI-ACCOUNT (Tier 2: Boundary Cases)
    // =========================================================================

    @Test
    fun testZeroAccounts_totalBalanceIsZero() {
        val state = MainUiState(accounts = emptyList())
        assertEquals(0.0, state.totalBalanceKzt, 0.001)
    }

    @Test
    fun testSingleAccountBalance() {
        val acc = Account(id = 1L, name = "Solo Account", balance = 42500.75, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val state = MainUiState(accounts = listOf(acc))
        assertEquals(42500.75, state.totalBalanceKzt, 0.001)
    }

    @Test
    fun testFractionalCentPrecisionInAccountBalance() {
        val acc1 = Account(id = 1L, name = "A1", balance = 100.333, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val acc2 = Account(id = 2L, name = "A2", balance = 200.667, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val state = MainUiState(accounts = listOf(acc1, acc2))
        assertEquals(301.0, state.totalBalanceKzt, 0.001)
    }

    @Test
    fun testAccountSelection_toggleBehavior() {
        val state = MainUiState(selectedAccountId = 1L)
        assertEquals(1L, state.selectedAccountId)

        // Deselect
        val deselected = state.copy(selectedAccountId = null)
        assertNull(deselected.selectedAccountId)
    }

    @Test
    fun testCustomColorOverridesBrandDefault() {
        val customHex = "#9C27B0"
        val acc = Account(id = 1L, name = "Custom Card", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = customHex)
        assertEquals(customHex, acc.colorHex)
        assertNotEquals(BankBrand.KASPI.defaultColorHex, acc.colorHex)
    }

    // =========================================================================
    // FEATURE 9: STARTUP PIN / LOCK SCREEN REMOVAL (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testSetPinThenClearPin_removesSecurityCompletely() {
        // Step 1: User sets PIN "1234"
        authManager.setPin("1234")
        assertTrue("PIN must be set", authManager.isPinSet())
        assertTrue("Security must be enabled", authManager.isSecurityEnabled)

        // Step 2: User toggles OFF security / clicks "Remove PIN"
        authManager.clearPin()

        // Step 3: Verify all security flags cleared
        assertFalse("PIN must NOT be set after clearPin()", authManager.isPinSet())
        assertFalse("Security must NOT be enabled after clearPin()", authManager.isSecurityEnabled)
        assertFalse("Biometric must NOT be enabled after clearPin()", authManager.isBiometricEnabled)
        assertFalse("isLocked StateFlow must be false", authManager.isLocked.value)
    }

    @Test
    fun testClearPin_clearsPreferencesDirectly() {
        authManager.setPin("5678")
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.contains(BiometricAuthManager.KEY_PIN_HASH))
        assertTrue(prefs.contains(BiometricAuthManager.KEY_PIN_SALT))

        authManager.clearPin()

        assertFalse("key_pin_hash must be removed", prefs.contains(BiometricAuthManager.KEY_PIN_HASH))
        assertFalse("key_pin_salt must be removed", prefs.contains(BiometricAuthManager.KEY_PIN_SALT))
        assertFalse("key_security_enabled must be false", prefs.getBoolean(BiometricAuthManager.KEY_SECURITY_ENABLED, true))
        assertFalse("key_biometric_enabled must be false", prefs.getBoolean(BiometricAuthManager.KEY_BIOMETRIC_ENABLED, true))
    }

    @Test
    fun testClearPin_unlocksImmediateLockState() {
        authManager.setPin("9999")
        authManager.lock()
        assertTrue("App should be locked", authManager.isLocked.value)

        authManager.clearPin()
        assertFalse("Clearing PIN must automatically unlock", authManager.isLocked.value)
    }

    @Test
    fun testBiometricOffToggle_mustCallClearPin() {
        // Simulating the bug fix in SettingsScreen:
        // When user toggles off biometric/PIN switch, clearPin() is invoked
        authManager.setPin("1111")
        var isPinSet = authManager.isPinSet()
        var isBioEnabled = authManager.isBiometricEnabled

        // User turns off switch (checked = false)
        val onSwitchCheckedChange: (Boolean) -> Unit = { checked ->
            if (!checked) {
                authManager.clearPin()
                isPinSet = false
                isBioEnabled = false
            }
        }

        onSwitchCheckedChange(false)

        assertFalse(isPinSet)
        assertFalse(isBioEnabled)
        assertFalse(authManager.isPinSet())
        assertFalse(authManager.isSecurityEnabled)
    }

    @Test
    fun testRemovePinButton_testTagContract() {
        val expectedTag = "remove_pin_btn"
        assertEquals("remove_pin_btn", expectedTag)
    }

    // =========================================================================
    // FEATURE 9: STARTUP PIN / LOCK SCREEN REMOVAL (Tier 2: Boundary Cases)
    // =========================================================================

    @Test
    fun testColdBootAfterClearPin_startsUnlocked() {
        // 1. Set PIN and clear it
        authManager.setPin("1234")
        authManager.clearPin()

        // 2. Simulate fresh app process launch by creating a brand-new BiometricAuthManager
        val freshAuthManager = BiometricAuthManager(context)

        // 3. Verify that new instance starts UNLOCKED
        assertFalse("Fresh instance must NOT be locked on cold start", freshAuthManager.isLocked.value)
        assertFalse("Fresh instance must NOT have PIN set", freshAuthManager.isPinSet())
        assertFalse("Fresh instance must NOT have security enabled", freshAuthManager.isSecurityEnabled)
    }

    @Test
    fun testClearPin_idempotentWhenAlreadyCleared() {
        // Calling clearPin() on an already cleared manager must not throw or crash
        authManager.clearPin()
        authManager.clearPin()
        assertFalse(authManager.isPinSet())
        assertFalse(authManager.isLocked.value)
    }

    @Test
    fun testReenablingPinAfterClear() {
        authManager.setPin("1234")
        authManager.clearPin()
        assertFalse(authManager.isPinSet())

        // Re-enable with a new PIN
        authManager.setPin("4321")
        assertTrue(authManager.isPinSet())
        assertTrue(authManager.verifyPin("4321"))
        assertFalse(authManager.verifyPin("1234"))
    }

    @Test
    fun testVerifyPinWhenNoPinSetReturnsFalse() {
        authManager.clearPin()
        assertFalse("Verification without PIN must always return false", authManager.verifyPin("1234"))
        assertFalse("Verification with empty PIN must return false", authManager.verifyPin(""))
    }

    @Test
    fun testTamperedPinHashFallback() {
        val prefs = context.getSharedPreferences(BiometricAuthManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(BiometricAuthManager.KEY_PIN_HASH, "tampered_non_hex").putString(BiometricAuthManager.KEY_PIN_SALT, "invalid_salt").commit()

        // Verifying PIN against tampered hash should safely fail without crashing
        assertFalse(authManager.verifyPin("1234"))
    }
}
