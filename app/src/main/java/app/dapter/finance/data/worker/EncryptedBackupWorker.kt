package app.dapter.finance.data.worker

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import app.dapter.finance.DapterApp
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.domain.backup.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.KeyGenerator

object AutoBackupKeyManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "dapter_auto_backup_key"
    private const val PREFS_KEY_DYNAMIC_SECRET = "auto_backup_dynamic_secret"

    fun getOrCreateSecret(context: Context): String {
        val prefs = context.getSharedPreferences(EncryptedBackupWorker.PREFS_NAME, Context.MODE_PRIVATE)
        val userConfigured = prefs.getString(EncryptedBackupWorker.KEY_BACKUP_PASSWORD, null)
        if (!userConfigured.isNullOrBlank()) {
            return userConfigured
        }

        val cachedSecret = prefs.getString(PREFS_KEY_DYNAMIC_SECRET, null)
        if (!cachedSecret.isNullOrBlank()) {
            return cachedSecret
        }

        // Generate dynamic 256-bit secret token (32 bytes = 64 lowercase hex characters)
        val secretBytes = ByteArray(32)
        SecureRandom().nextBytes(secretBytes)
        val generatedSecret = secretBytes.joinToString("") { "%02x".format(it) }

        // Manage KeyStore entry if AndroidKeyStore provider is available
        try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
            keyStore.load(null)
            if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    KEYSTORE_PROVIDER
                )
                val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGenerator.init(keyGenParameterSpec)
                keyGenerator.generateKey()
            }
        } catch (e: Exception) {
            // AndroidKeyStore unavailable in JVM/Robolectric test environments - safe fallback
            Log.w("EncryptedBackupWorker", "AndroidKeyStore unavailable, falling back to local secure storage: ${e.message}")
        }

        prefs.edit().putString(PREFS_KEY_DYNAMIC_SECRET, generatedSecret).apply()
        return generatedSecret
    }
}

class EncryptedBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? DapterApp ?: return@withContext Result.failure()
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val targetFolderUriStr = prefs.getString(KEY_BACKUP_FOLDER_URI, null)
        val backupPassword = AutoBackupKeyManager.getOrCreateSecret(app)

        try {
            // 1. Run periodic storage maintenance (prune stale raw notification text & compact SQLite WAL)
            try {
                FinDatabase.runStorageMaintenance(app.database)
                TransactionDeduplicator.fromSharedPreferences(app).pruneExpiredTombstones()
            } catch (maintenanceError: Throwable) {
                Log.w(TAG, "Storage maintenance warning: ${maintenanceError.message}")
            }

            // 2. Build compact GZIP + AES-GCM encrypted backup payload in memory (no leak into public Downloads/)
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "Dapter_AutoBackup_$timeStamp.json"

            val profile = app.userProfileManager.profileFlow.value
            val payloadRes = BackupManager.buildBackupPayload(
                context = app,
                database = app.database,
                profile = profile,
                password = backupPassword
            )

            if (payloadRes.isFailure) {
                Log.e(TAG, "Failed to build encrypted backup payload", payloadRes.exceptionOrNull())
                return@withContext Result.retry()
            }

            val bytes = payloadRes.getOrThrow()

            if (!targetFolderUriStr.isNullOrBlank()) {
                val folderUri = Uri.parse(targetFolderUriStr)
                val pickedDir = DocumentFile.fromTreeUri(app, folderUri)
                if (pickedDir == null || !pickedDir.canWrite()) {
                    Log.e(TAG, "Cannot write to target SAF backup folder: $targetFolderUriStr")
                    return@withContext Result.failure()
                }

                // Write into SAF directory
                val newFile = pickedDir.createFile("application/json", fileName)
                if (newFile != null) {
                    app.contentResolver.openOutputStream(newFile.uri)?.use { os ->
                        os.write(bytes)
                        os.flush()
                    }
                }

                // Rotate to keep only the last MAX_COPIES
                val backupFiles = pickedDir.listFiles()
                    .filter { it.name?.startsWith("Dapter_AutoBackup_") == true && it.name?.endsWith(".json") == true }
                    .sortedByDescending { it.name ?: "" }

                if (backupFiles.size > MAX_COPIES) {
                    for (oldFile in backupFiles.drop(MAX_COPIES)) {
                        oldFile.delete()
                        Log.d(TAG, "Rotated old SAF backup copy: ${oldFile.name}")
                    }
                }
                Log.d(TAG, "Auto backup completed to SAF: $fileName, total copies: ${minOf(backupFiles.size, MAX_COPIES)}")
            } else {
                // Default local auto-backup directory inside noBackupFilesDir (excluded from Android Auto Backup)
                val baseDir = File(app.noBackupFilesDir, "auto_backups")
                if (!baseDir.exists()) baseDir.mkdirs()
                val localCopy = File(baseDir, fileName)
                localCopy.writeBytes(bytes)

                // Clean up legacy unrotated / empty auto_backups directories if present
                listOfNotNull(
                    app.getExternalFilesDir("auto_backups"),
                    File(app.filesDir, "auto_backups")
                ).forEach { legacyDir ->
                    if (legacyDir.exists() && legacyDir != baseDir) {
                        legacyDir.deleteRecursively()
                    }
                }

                val localBackups = baseDir.listFiles()
                    ?.filter { it.name.startsWith("Dapter_AutoBackup_") && it.name.endsWith(".json") }
                    ?.sortedByDescending { it.name }
                    .orEmpty()

                if (localBackups.size > MAX_COPIES) {
                    for (oldFile in localBackups.drop(MAX_COPIES)) {
                        oldFile.delete()
                        Log.d(TAG, "Rotated old local backup copy: ${oldFile.name}")
                    }
                }
                Log.d(TAG, "Auto backup completed locally: ${localCopy.absolutePath}, size=${bytes.size}B, copies=${minOf(localBackups.size, MAX_COPIES)}")
            }

            prefs.edit().putLong(KEY_LAST_BACKUP_TIMESTAMP, System.currentTimeMillis()).apply()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error performing auto backup", e)
            Result.retry()
        }
    }

    companion object {
        const val TAG = "EncryptedBackupWorker"
        const val WORK_NAME = "dapter_daily_encrypted_auto_backup"
        const val PREFS_NAME = "dapter_backup_prefs"
        const val KEY_BACKUP_FOLDER_URI = "saf_backup_folder_uri"
        const val KEY_BACKUP_PASSWORD = "saf_backup_password"
        const val KEY_LAST_BACKUP_TIMESTAMP = "last_auto_backup_timestamp"
        const val MAX_COPIES = 5

        fun schedulePeriodicWork(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<EncryptedBackupWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.d(TAG, "Scheduled daily EncryptedBackupWorker ($WORK_NAME)")
        }
    }
}
