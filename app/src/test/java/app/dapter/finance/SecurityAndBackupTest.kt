package app.dapter.finance

import app.dapter.finance.data.security.Base64Compat
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.domain.backup.BackupManager
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

/**
 * Unit tests for AES-256-GCM backup encryption/decryption, wrong password handling,
 * payload structure, PIN hashing with salt, and Base64/hex conversions.
 */
class SecurityAndBackupTest {

    @Test
    fun testAesGcmEncryptionAndDecryptionSuccess() {
        val originalText = "{\"accounts\":[{\"name\":\"Kaspi Gold\",\"balance\":250000.0,\"currency\":\"KZT\"}]}"
        val plaintextBytes = originalText.toByteArray(StandardCharsets.UTF_8)
        val password = "StrongMasterPassword#2026!"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }

        val ciphertext = BackupManager.encryptAesGcm(plaintextBytes, password, salt, iv)
        assertTrue("Ciphertext should not be empty", ciphertext.isNotEmpty())
        assertNotEquals("Ciphertext should differ from plaintext", originalText, String(ciphertext, StandardCharsets.UTF_8))

        val decryptedBytes = BackupManager.decryptAesGcm(ciphertext, password, salt, iv)
        val decryptedText = String(decryptedBytes, StandardCharsets.UTF_8)
        assertEquals("Decrypted text must match original plaintext", originalText, decryptedText)
    }

    @Test
    fun testAesGcmDecryptionWithWrongPasswordFails() {
        val originalText = "Secret transaction: 50,000 KZT to Magnum"
        val plaintextBytes = originalText.toByteArray(StandardCharsets.UTF_8)
        val correctPassword = "CorrectPassword123"
        val wrongPassword = "WrongPassword456"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }

        val ciphertext = BackupManager.encryptAesGcm(plaintextBytes, correctPassword, salt, iv)

        try {
            BackupManager.decryptAesGcm(ciphertext, wrongPassword, salt, iv)
            fail("Decryption with wrong password must throw an exception (AEADBadTagException / GeneralSecurityException)")
        } catch (e: Exception) {
            assertTrue(
                "Exception must indicate authentication tag or security failure: ${e.javaClass.simpleName}",
                e is AEADBadTagException || e is GeneralSecurityException
            )
        }
    }

    @Test
    fun testAesGcmTamperedCiphertextFails() {
        val originalText = "Financial goals and budgets"
        val plaintextBytes = originalText.toByteArray(StandardCharsets.UTF_8)
        val password = "GoalPassword999"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }

        val ciphertext = BackupManager.encryptAesGcm(plaintextBytes, password, salt, iv)
        // Corrupt one byte of the ciphertext (including GCM auth tag at the end)
        ciphertext[0] = (ciphertext[0].toInt() xor 0x55).toByte()

        try {
            BackupManager.decryptAesGcm(ciphertext, password, salt, iv)
            fail("Decryption of tampered ciphertext must fail authentication")
        } catch (e: Exception) {
            assertTrue(
                "Exception must be security/tag failure: ${e.javaClass.simpleName}",
                e is AEADBadTagException || e is GeneralSecurityException
            )
        }
    }

    @Test
    fun testAesGcmTamperedIvFails() {
        val originalText = "User Profile: Alihan"
        val plaintextBytes = originalText.toByteArray(StandardCharsets.UTF_8)
        val password = "ProfilePassword"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }

        val ciphertext = BackupManager.encryptAesGcm(plaintextBytes, password, salt, iv)
        // Tamper with IV
        val corruptedIv = iv.clone()
        corruptedIv[0] = (corruptedIv[0].toInt() xor 0x01).toByte()

        try {
            BackupManager.decryptAesGcm(ciphertext, password, salt, corruptedIv)
            fail("Decryption with modified IV must fail GCM verification")
        } catch (e: Exception) {
            assertTrue(e is AEADBadTagException || e is GeneralSecurityException)
        }
    }

    @Test
    fun testCreateEncryptedPayloadVersion2Format() {
        val rawJson = """
            {
                "version": 1,
                "appName": "Dapter",
                "user": {"name": "Alihan", "themeMode": "SYSTEM"},
                "accounts": [{"id": 1, "name": "Kaspi Gold", "balance": 150000.0}]
            }
        """.trimIndent()
        val password = "BackupV2Password"

        val payloadString = BackupManager.createEncryptedPayload(rawJson, password)
        val payload = JSONObject(payloadString)

        // Verify version 2 encrypted payload schema
        assertEquals("Payload version must be 2", 2, payload.getInt("version"))
        assertTrue("encrypted flag must be true", payload.getBoolean("encrypted"))
        assertTrue("Payload must contain base64 salt", payload.has("salt") && payload.getString("salt").isNotEmpty())
        assertTrue("Payload must contain base64 iv", payload.has("iv") && payload.getString("iv").isNotEmpty())
        assertTrue("Payload must contain base64 ciphertext", payload.has("ciphertext") && payload.getString("ciphertext").isNotEmpty())

        // Verify salt length is 16 bytes when decoded
        val saltBytes = Base64Compat.decode(payload.getString("salt"))
        assertEquals(16, saltBytes.size)

        // Verify IV length is 12 bytes when decoded
        val ivBytes = Base64Compat.decode(payload.getString("iv"))
        assertEquals(12, ivBytes.size)

        // Decrypt payload and verify content matches
        val decryptedString = BackupManager.decryptPayload(payloadString, password)
        val decryptedJson = JSONObject(decryptedString)
        assertEquals("Alihan", decryptedJson.getJSONObject("user").getString("name"))
        assertEquals("Kaspi Gold", decryptedJson.getJSONArray("accounts").getJSONObject(0).getString("name"))
        assertEquals(150000.0, decryptedJson.getJSONArray("accounts").getJSONObject(0).getDouble("balance"), 0.01)
    }

    @Test
    fun testDecryptPayloadWithWrongPasswordFails() {
        val rawJson = "{\"appName\":\"Dapter\",\"version\":1}"
        val correctPassword = "CorrectPassword"
        val wrongPassword = "IncorrectPassword"

        val payload = BackupManager.createEncryptedPayload(rawJson, correctPassword)

        try {
            BackupManager.decryptPayload(payload, wrongPassword)
            fail("decryptPayload with incorrect password must fail")
        } catch (e: Exception) {
            assertTrue(
                "Exception should indicate bad tag or security failure",
                e is AEADBadTagException || e is GeneralSecurityException
            )
        }
    }

    @Test
    fun testPinHashingSha256WithSalt() {
        val salt1 = BiometricAuthManager.generateSalt(16)
        assertEquals(16, salt1.size)

        val pin = "1234"
        val hash1 = BiometricAuthManager.hashPin(pin, salt1)

        // SHA-256 hex string is 64 characters (256 bits = 32 bytes = 64 hex chars)
        assertEquals("SHA-256 hex string should be 64 chars", 64, hash1.length)
        assertTrue("Hash must be hexadecimal", hash1.matches(Regex("^[0-9a-f]{64}$")))

        // Deterministic: same PIN and same salt produce identical hash
        val hash2 = BiometricAuthManager.hashPin(pin, salt1)
        assertEquals("Same PIN and salt must yield identical hash", hash1, hash2)

        // Different PIN with same salt produces different hash
        val hashDifferentPin = BiometricAuthManager.hashPin("4321", salt1)
        assertNotEquals("Different PIN must produce different hash", hash1, hashDifferentPin)

        // Same PIN with different salt produces different hash (salt protection against rainbow tables)
        val salt2 = BiometricAuthManager.generateSalt(16)
        val hashDifferentSalt = BiometricAuthManager.hashPin(pin, salt2)
        assertNotEquals("Different salt must produce different hash", hash1, hashDifferentSalt)
    }

    @Test
    fun testHexConversions() {
        val randomBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val hexString = BiometricAuthManager.toHexString(randomBytes)
        assertEquals(64, hexString.length)

        val restoredBytes = BiometricAuthManager.fromHexString(hexString)
        assertArrayEquals("Restored bytes from hex must match original", randomBytes, restoredBytes)
    }

    @Test
    fun testBase64Compatibility() {
        val originalData = "Dapter Secure Storage - Теңге: 100 000 ₸ - EUR: 250 €".toByteArray(StandardCharsets.UTF_8)
        val encoded = Base64Compat.encode(originalData)
        assertTrue("Encoded string should not be empty", encoded.isNotEmpty())

        val decoded = Base64Compat.decode(encoded)
        assertArrayEquals("Decoded bytes must match original", originalData, decoded)
        assertEquals(
            "Decoded string must match original text",
            "Dapter Secure Storage - Теңге: 100 000 ₸ - EUR: 250 €",
            String(decoded, StandardCharsets.UTF_8)
        )
    }

    @Test
    fun testAutoLockTimeoutCalculation() {
        val timeoutMs = 30_000L // 30 seconds
        val lastActivityTime = 100_000L

        // Scenario 1: Only 10 seconds elapsed (within timeout) -> should NOT auto-lock
        val currentTimeBeforeTimeout = 110_000L
        val elapsedBefore = currentTimeBeforeTimeout - lastActivityTime
        val shouldLockBefore = elapsedBefore > timeoutMs
        assertFalse("Should not lock before timeout expiration", shouldLockBefore)

        // Scenario 2: Exactly 30 seconds elapsed -> should NOT lock
        val currentTimeAtTimeout = 130_000L
        val elapsedAt = currentTimeAtTimeout - lastActivityTime
        val shouldLockAt = elapsedAt > timeoutMs
        assertFalse("Should not lock exactly at timeout", shouldLockAt)

        // Scenario 3: 31 seconds elapsed (timeout expired) -> SHOULD auto-lock
        val currentTimeAfterTimeout = 131_000L
        val elapsedAfter = currentTimeAfterTimeout - lastActivityTime
        val shouldLockAfter = elapsedAfter > timeoutMs
        assertTrue("Should auto-lock when elapsed time exceeds timeout", shouldLockAfter)
    }
}
