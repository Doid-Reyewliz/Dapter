package app.dapter.finance.data.security

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Manages biometric authentication, PIN protection, and auto-lock behavior for Dapter.
 */
class BiometricAuthManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyPreferences()
    }

    private fun migrateLegacyPreferences() {
        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_PIN_HASH) && legacyPrefs.contains(KEY_PIN_HASH)) {
            val editor = prefs.edit()
            legacyPrefs.all.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Long -> editor.putLong(key, value)
                    is Int -> editor.putInt(key, value)
                    is Float -> editor.putFloat(key, value)
                }
            }
            editor.apply()
        }
    }

    private val _isLocked = MutableStateFlow(isSecurityEnabled)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _failedPinAttempts = MutableStateFlow(prefs.getInt(KEY_FAILED_PIN_ATTEMPTS, 0))
    val failedPinAttempts: StateFlow<Int> = _failedPinAttempts.asStateFlow()

    private var lastActivityElapsedMs: Long = monotonicNowMs()
    private var lockoutUntilElapsedMs: Long = computeRestoredLockoutElapsedMs()

    private fun monotonicNowMs(): Long {
        return try {
            val elapsed = SystemClock.elapsedRealtime()
            if (elapsed > 0L) elapsed else System.currentTimeMillis()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
    }

    private fun computeRestoredLockoutElapsedMs(): Long {
        val persistedWallUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_WALL_MS, 0L)
        val remaining = persistedWallUntil - System.currentTimeMillis()
        return if (remaining > 0L) {
            monotonicNowMs() + remaining.coerceAtMost(MAX_LOCKOUT_DURATION_MS)
        } else {
            0L
        }
    }

    fun getRemainingLockoutMs(): Long {
        val remaining = lockoutUntilElapsedMs - monotonicNowMs()
        return if (remaining > 0L) remaining else 0L
    }

    fun isLockedOut(): Boolean = getRemainingLockoutMs() > 0L

    private fun recordFailedPinAttempt() {
        val attempts = (_failedPinAttempts.value + 1).coerceAtMost(100)
        _failedPinAttempts.value = attempts
        val editor = prefs.edit().putInt(KEY_FAILED_PIN_ATTEMPTS, attempts)
        if (attempts >= MAX_FAILED_PIN_ATTEMPTS) {
            val exponent = (attempts - MAX_FAILED_PIN_ATTEMPTS).coerceAtMost(4)
            val lockoutMs = (BASE_LOCKOUT_DURATION_MS shl exponent).coerceAtMost(MAX_LOCKOUT_DURATION_MS)
            lockoutUntilElapsedMs = monotonicNowMs() + lockoutMs
            editor.putLong(KEY_LOCKOUT_UNTIL_WALL_MS, System.currentTimeMillis() + lockoutMs)
        }
        editor.apply()
    }

    private fun clearPinFailureState() {
        _failedPinAttempts.value = 0
        lockoutUntilElapsedMs = 0L
        prefs.edit()
            .remove(KEY_FAILED_PIN_ATTEMPTS)
            .remove(KEY_LOCKOUT_UNTIL_WALL_MS)
            .apply()
    }

    val isBiometricAvailable: Boolean
        get() {
            return try {
                val biometricManager = BiometricManager.from(context)
                biometricManager.canAuthenticate(
                    Authenticators.BIOMETRIC_STRONG
                ) == BiometricManager.BIOMETRIC_SUCCESS
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to check biometric availability: ${e.message}")
                false
            }
        }

    val isSecurityEnabled: Boolean
        get() = isPinSet()

    val isBiometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun verifyPin(pin: String): Boolean = checkPin(pin)

    var autoLockTimeoutMs: Long
        get() = prefs.getLong(KEY_AUTO_LOCK_TIMEOUT, DEFAULT_AUTO_LOCK_TIMEOUT_MS)
        set(value) = prefs.edit().putLong(KEY_AUTO_LOCK_TIMEOUT, value).apply()

    fun isPinSet(): Boolean {
        val hash = prefs.getString(KEY_PIN_HASH, null)
        val salt = prefs.getString(KEY_PIN_SALT, null)
        return !hash.isNullOrBlank() && !salt.isNullOrBlank()
    }

    fun setPin(pin: String) {
        val salt = generateSalt()
        val hash = hashPin(pin, salt)
        val saltHex = toHexString(salt)

        prefs.edit()
            .putString(KEY_PIN_HASH, hash)
            .putString(KEY_PIN_SALT, saltHex)
            .putBoolean(KEY_SECURITY_ENABLED, true)
            .apply()

        _isLocked.value = false
        clearPinFailureState()
        recordUserActivity()
        Log.d(TAG, "PIN set successfully, security enabled")
    }

    /**
     * Verifies [pin] against the stored hash (respecting brute-force lockout) without changing
     * the app's lock state. Useful for re-authentication before sensitive security actions.
     */
    fun verifyPinOnly(pin: String): Boolean {
        if (isLockedOut()) {
            Log.w(TAG, "PIN verification blocked by active lockout (${getRemainingLockoutMs()}ms remaining)")
            return false
        }
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val storedSaltHex = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val salt = fromHexString(storedSaltHex)
        val pbkdf2Hash = hashPin(pin, salt)

        var matches = MessageDigest.isEqual(
            pbkdf2Hash.toByteArray(StandardCharsets.UTF_8),
            storedHash.toByteArray(StandardCharsets.UTF_8)
        )

        if (!matches) {
            val legacySha256Hash = hashPinSha256(pin, salt)
            if (MessageDigest.isEqual(
                legacySha256Hash.toByteArray(StandardCharsets.UTF_8),
                storedHash.toByteArray(StandardCharsets.UTF_8)
            )) {
                matches = true
                prefs.edit().putString(KEY_PIN_HASH, pbkdf2Hash).apply()
                Log.d(TAG, "Transparently migrated legacy SHA-256 PIN hash to PBKDF2WithHmacSHA256")
            }
        }

        if (matches) {
            clearPinFailureState()
        } else {
            recordFailedPinAttempt()
            Log.d(TAG, "PIN check failed (attempts=${_failedPinAttempts.value})")
        }
        return matches
    }

    fun checkPin(pin: String): Boolean {
        val matches = verifyPinOnly(pin)
        if (matches) {
            unlock()
            Log.d(TAG, "PIN check successful, unlocked")
        }
        return matches
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_SALT)
            .putBoolean(KEY_SECURITY_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .apply()

        // Also clean up legacy file to avoid resurrecting stale PIN
        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (legacyPrefs.contains(KEY_PIN_HASH)) {
            legacyPrefs.edit().clear().apply()
        }

        _isLocked.value = false
        clearPinFailureState()
        Log.d(TAG, "PIN cleared and security disabled")
    }

    fun lock() {
        if (isSecurityEnabled) {
            _isLocked.value = true
            Log.d(TAG, "App locked")
        }
    }

    fun unlock() {
        _isLocked.value = false
        clearPinFailureState()
        recordUserActivity()
        Log.d(TAG, "App unlocked")
    }

    fun recordUserActivity() {
        lastActivityElapsedMs = monotonicNowMs()
    }

    fun checkAutoLock(): Boolean {
        if (isSecurityEnabled && !_isLocked.value) {
            val elapsed = monotonicNowMs() - lastActivityElapsedMs
            if (elapsed > autoLockTimeoutMs) {
                lock()
                return true
            }
        }
        return false
    }

    fun onAppBackgrounded() {
        recordUserActivity()
    }

    fun onAppForegrounded(): Boolean {
        return checkAutoLock()
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Разблокировка Dapter",
        subtitle: String? = "Используйте отпечаток пальца или лицо",
        negativeButtonText: String = "Ввести PIN",
        onSuccess: () -> Unit = {},
        onError: (errorCode: Int, errString: CharSequence) -> Unit = { _, _ -> },
        onFailed: () -> Unit = {}
    ) {
        if (!isBiometricAvailable) {
            onError(-1, "Биометрия не поддерживается на данном устройстве")
            return
        }
        if (!isBiometricEnabled) {
            onError(-2, "Биометрическая разблокировка отключена в настройках")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)

        subtitle?.let { promptInfoBuilder.setSubtitle(it) }

        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    unlock()
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errorCode, errString)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            }
        )

        biometricPrompt.authenticate(promptInfoBuilder.build())
    }

    fun showBiometricPrompt(
        context: Context,
        title: String = "Разблокировка Dapter",
        subtitle: String? = "Используйте отпечаток пальца или лицо",
        negativeButtonText: String = "Ввести PIN",
        onSuccess: () -> Unit = {},
        onError: (errorCode: Int, errString: CharSequence) -> Unit = { _, _ -> },
        onFailed: () -> Unit = {}
    ) {
        val activity = findFragmentActivity(context)
        if (activity != null) {
            showBiometricPrompt(
                activity = activity,
                title = title,
                subtitle = subtitle,
                negativeButtonText = negativeButtonText,
                onSuccess = onSuccess,
                onError = onError,
                onFailed = onFailed
            )
        } else {
            onError(-3, "Не удалось получить FragmentActivity для биометрической аутентификации")
        }
    }

    companion object {
        const val TAG = "BiometricAuthManager"
        const val PREFS_NAME = "dapter_security_prefs"
        const val LEGACY_PREFS_NAME = "finflow_security_prefs"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_SECURITY_ENABLED = "security_enabled"
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        const val KEY_AUTO_LOCK_TIMEOUT = "auto_lock_timeout_ms"
        const val KEY_FAILED_PIN_ATTEMPTS = "failed_pin_attempts"
        const val KEY_LOCKOUT_UNTIL_WALL_MS = "lockout_until_wall_ms"
        const val DEFAULT_AUTO_LOCK_TIMEOUT_MS = 30_000L
        const val MAX_FAILED_PIN_ATTEMPTS = 5
        const val BASE_LOCKOUT_DURATION_MS = 30_000L
        const val MAX_LOCKOUT_DURATION_MS = 300_000L

        @Volatile
        private var INSTANCE: BiometricAuthManager? = null

        fun getInstance(context: Context): BiometricAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BiometricAuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        const val PBKDF2_ITERATIONS = 65536
        const val PBKDF2_KEY_LENGTH = 256

        fun hashPin(pin: String, salt: ByteArray): String {
            val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_LENGTH)
            return try {
                val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                val hashBytes = factory.generateSecret(spec).encoded
                toHexString(hashBytes)
            } finally {
                spec.clearPassword()
            }
        }

        fun hashPinSha256(pin: String, salt: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            val hashBytes = digest.digest(pin.toByteArray(StandardCharsets.UTF_8))
            return toHexString(hashBytes)
        }

        fun generateSalt(size: Int = 16): ByteArray {
            val bytes = ByteArray(size)
            SecureRandom().nextBytes(bytes)
            return bytes
        }

        fun toHexString(bytes: ByteArray): String {
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun fromHexString(hex: String): ByteArray {
            val cleanHex = hex.trim()
            val len = cleanHex.length
            val data = ByteArray(len / 2)
            var i = 0
            while (i < len) {
                data[i / 2] = ((Character.digit(cleanHex[i], 16) shl 4) +
                        Character.digit(cleanHex[i + 1], 16)).toByte()
                i += 2
            }
            return data
        }

        fun findFragmentActivity(context: Context): FragmentActivity? {
            var ctx = context
            while (ctx is ContextWrapper) {
                if (ctx is FragmentActivity) return ctx
                ctx = ctx.baseContext
            }
            return null
        }
    }
}
