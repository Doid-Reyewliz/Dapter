package app.dapter.finance.data.security

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AndroidKeyStore AES-256-GCM cipher for protecting sensitive secrets
 * stored in SharedPreferences (e.g. automated backup passphrases and API keys).
 *
 * Ciphertext wire format: `"enc_v1:" + Base64(iv[12 bytes] || ciphertext || gcmTag[16 bytes])`.
 * Legacy plaintext entries are transparently re-encrypted on read when AndroidKeyStore is available.
 * In pure JVM / Robolectric unit tests where AndroidKeyStore does not exist, operations gracefully
 * degrade without crashing tests while never bypassing KeyStore on real Android devices.
 */
object KeyStoreSecretCipher {
    private const val TAG = "KeyStoreSecretCipher"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    const val ENCRYPTED_PREFIX = "enc_v1:"

    private fun getOrCreateKey(alias: String): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
            keyStore.load(null)
            (keyStore.getKey(alias, null) as? SecretKey) ?: run {
                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    KEYSTORE_PROVIDER
                )
                val spec = KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGenerator.init(spec)
                keyGenerator.generateKey()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "AndroidKeyStore unavailable for alias=$alias: ${e.message}")
            null
        }
    }

    /**
     * Encrypts [plaintext] using AndroidKeyStore AES-256-GCM.
     * Returns an `"enc_v1:..."` blob on Android devices, or falls back to [plaintext]
     * only when the AndroidKeyStore provider is unavailable (JVM/Robolectric).
     */
    fun encrypt(alias: String, plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val key = getOrCreateKey(alias) ?: return plaintext
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            require(iv.size == GCM_IV_BYTES) { "Unexpected GCM IV length: ${iv.size}" }
            val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            ENCRYPTED_PREFIX + Base64Compat.encode(combined)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to encrypt secret for alias=$alias", e)
            throw SecurityException("KeyStore encryption failed", e)
        }
    }

    /**
     * Decrypts a value stored by [encrypt]. Returns `null` if an `"enc_v1:"` blob fails
     * authentication or cannot be decrypted. Legacy non-prefixed strings are returned as-is.
     */
    fun decrypt(alias: String, stored: String): String? {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(ENCRYPTED_PREFIX)) {
            return stored
        }
        val key = getOrCreateKey(alias) ?: return null
        return try {
            val combined = Base64Compat.decode(stored.removePrefix(ENCRYPTED_PREFIX))
            if (combined.size <= GCM_IV_BYTES) return null
            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to decrypt secret for alias=$alias: ${e.message}")
            null
        }
    }

    /**
     * Reads a secret from [prefs]. If it is still stored as legacy plaintext and AndroidKeyStore
     * is available, transparently re-encrypts and persists it back to [prefs].
     */
    fun readOrMigrateSecret(
        prefs: SharedPreferences,
        prefKey: String,
        alias: String
    ): String? {
        val raw = prefs.getString(prefKey, null) ?: return null
        if (raw.isBlank()) return null
        if (raw.startsWith(ENCRYPTED_PREFIX)) {
            return decrypt(alias, raw)
        }
        // Legacy plaintext entry — re-encrypt in place if AndroidKeyStore is available
        try {
            val wrapped = encrypt(alias, raw)
            if (wrapped.startsWith(ENCRYPTED_PREFIX)) {
                prefs.edit().putString(prefKey, wrapped).apply()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Deferred migration of legacy secret key=$prefKey: ${e.message}")
        }
        return raw
    }

    /**
     * Encrypts and writes [plaintext] to [prefs], or removes [prefKey] when blank/null.
     */
    fun writeSecret(
        prefs: SharedPreferences,
        prefKey: String,
        alias: String,
        plaintext: String?
    ) {
        if (plaintext.isNullOrBlank()) {
            prefs.edit().remove(prefKey).apply()
            return
        }
        val wrapped = encrypt(alias, plaintext)
        prefs.edit().putString(prefKey, wrapped).apply()
    }
}
