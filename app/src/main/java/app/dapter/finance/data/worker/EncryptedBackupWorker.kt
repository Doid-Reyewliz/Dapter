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
import app.dapter.finance.data.security.KeyStoreSecretCipher
import app.dapter.finance.domain.backup.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AutoBackupKeyManager {
    private const val KEYSTORE_ALIAS = "dapter_auto_backup_key"
    private const val PREFS_KEY_DYNAMIC_SECRET = "auto_backup_dynamic_secret"

    fun saveUserPassword(context: Context, password: String?) {
        val prefs = context.applicationContext.getSharedPreferences(EncryptedBackupWorker.PREFS_NAME, Context.MODE_PRIVATE)
        KeyStoreSecretCipher.writeSecret(
            prefs = prefs,
            prefKey = EncryptedBackupWorker.KEY_BACKUP_PASSWORD,
            alias = KEYSTORE_ALIAS,
            plaintext = password?.trim()
        )
    }

    fun getUserPassword(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(EncryptedBackupWorker.PREFS_NAME, Context.MODE_PRIVATE)
        return KeyStoreSecretCipher.readOrMigrateSecret(
            prefs = prefs,
            prefKey = EncryptedBackupWorker.KEY_BACKUP_PASSWORD,
            alias = KEYSTORE_ALIAS
        )?.takeIf { it.isNotBlank() }
    }

    fun hasUserPassword(context: Context): Boolean = !getUserPassword(context).isNullOrBlank()

    fun isUsingDeviceOnlyKeyForSaf(context: Context): Boolean {
        val config = EncryptedBackupWorker.loadConfig(context)
        return config.enabled && !config.folderUri.isNullOrBlank() && !hasUserPassword(context)
    }

    fun getOrCreateSecret(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(EncryptedBackupWorker.PREFS_NAME, Context.MODE_PRIVATE)
        val userConfigured = KeyStoreSecretCipher.readOrMigrateSecret(
            prefs = prefs,
            prefKey = EncryptedBackupWorker.KEY_BACKUP_PASSWORD,
            alias = KEYSTORE_ALIAS
        )
        if (!userConfigured.isNullOrBlank()) {
            return userConfigured
        }

        val cachedSecret = KeyStoreSecretCipher.readOrMigrateSecret(
            prefs = prefs,
            prefKey = PREFS_KEY_DYNAMIC_SECRET,
            alias = KEYSTORE_ALIAS
        )
        if (!cachedSecret.isNullOrBlank()) {
            return cachedSecret
        }

        // Generate dynamic 256-bit secret token (32 bytes = 64 lowercase hex characters)
        val secretBytes = ByteArray(32)
        SecureRandom().nextBytes(secretBytes)
        val generatedSecret = secretBytes.joinToString("") { "%02x".format(it) }

        KeyStoreSecretCipher.writeSecret(
            prefs = prefs,
            prefKey = PREFS_KEY_DYNAMIC_SECRET,
            alias = KEYSTORE_ALIAS,
            plaintext = generatedSecret
        )
        return generatedSecret
    }
}

class EncryptedBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? DapterApp ?: return@withContext Result.failure()
        val config = loadConfig(app)
        if (!config.enabled && !inputData.getBoolean(KEY_FORCE_RUN, false)) {
            Log.d(TAG, "Auto-backup disabled by user settings, skipping")
            return@withContext Result.success()
        }
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val targetFolderUriStr = config.folderUri
        val maxCopiesToKeep = config.maxCopies.coerceIn(1, 30)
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
                    Log.e(TAG, "Cannot write to configured SAF backup folder (permission revoked or missing)")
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

                // Rotate to keep only the last maxCopiesToKeep
                val backupFiles = pickedDir.listFiles()
                    .filter { it.name?.startsWith("Dapter_AutoBackup_") == true && it.name?.endsWith(".json") == true }
                    .sortedByDescending { it.name ?: "" }

                if (backupFiles.size > maxCopiesToKeep) {
                    for (oldFile in backupFiles.drop(maxCopiesToKeep)) {
                        oldFile.delete()
                        Log.d(TAG, "Rotated old SAF backup copy: ${oldFile.name}")
                    }
                }
                Log.d(TAG, "Auto backup completed to SAF: $fileName, total copies: ${minOf(backupFiles.size, maxCopiesToKeep)}")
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

                if (localBackups.size > maxCopiesToKeep) {
                    for (oldFile in localBackups.drop(maxCopiesToKeep)) {
                        oldFile.delete()
                        Log.d(TAG, "Rotated old local backup copy: ${oldFile.name}")
                    }
                }
                Log.d(TAG, "Auto backup completed locally: ${localCopy.absolutePath}, size=${bytes.size}B, copies=${minOf(localBackups.size, maxCopiesToKeep)}")
            }

            prefs.edit().putLong(KEY_LAST_BACKUP_TIMESTAMP, System.currentTimeMillis()).apply()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error performing auto backup", e)
            Result.retry()
        }
    }

    data class AutoBackupConfig(
        val enabled: Boolean = true,
        val intervalHours: Long = 24L,
        val maxCopies: Int = MAX_COPIES,
        val requireCharging: Boolean = false,
        val folderUri: String? = null,
        val lastBackupTimestamp: Long = 0L,
    )

    companion object {
        const val TAG = "EncryptedBackupWorker"
        const val WORK_NAME = "dapter_daily_encrypted_auto_backup"
        const val PREFS_NAME = "dapter_backup_prefs"
        const val KEY_BACKUP_FOLDER_URI = "saf_backup_folder_uri"
        const val KEY_BACKUP_PASSWORD = "saf_backup_password"
        const val KEY_LAST_BACKUP_TIMESTAMP = "last_auto_backup_timestamp"
        const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        const val KEY_INTERVAL_HOURS = "auto_backup_interval_hours"
        const val KEY_MAX_COPIES = "auto_backup_max_copies"
        const val KEY_REQUIRE_CHARGING = "auto_backup_require_charging"
        const val KEY_FORCE_RUN = "force_run_now"
        const val MAX_COPIES = 5

        fun loadConfig(context: Context): AutoBackupConfig {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AutoBackupConfig(
                enabled = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, true),
                intervalHours = prefs.getLong(KEY_INTERVAL_HOURS, 24L).coerceIn(12L, 720L),
                maxCopies = prefs.getInt(KEY_MAX_COPIES, MAX_COPIES).coerceIn(1, 30),
                requireCharging = prefs.getBoolean(KEY_REQUIRE_CHARGING, false),
                folderUri = prefs.getString(KEY_BACKUP_FOLDER_URI, null)?.takeIf { it.isNotBlank() },
                lastBackupTimestamp = prefs.getLong(KEY_LAST_BACKUP_TIMESTAMP, 0L),
            )
        }

        fun saveConfig(context: Context, config: AutoBackupConfig) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean(KEY_AUTO_BACKUP_ENABLED, config.enabled)
                putLong(KEY_INTERVAL_HOURS, config.intervalHours.coerceIn(12L, 720L))
                putInt(KEY_MAX_COPIES, config.maxCopies.coerceIn(1, 30))
                putBoolean(KEY_REQUIRE_CHARGING, config.requireCharging)
                if (config.folderUri.isNullOrBlank()) {
                    remove(KEY_BACKUP_FOLDER_URI)
                } else {
                    putString(KEY_BACKUP_FOLDER_URI, config.folderUri)
                }
            }.apply()
            schedulePeriodicWork(context, replaceExisting = true)
        }

        fun runBackupNow(context: Context) {
            val request = androidx.work.OneTimeWorkRequestBuilder<EncryptedBackupWorker>()
                .setInputData(androidx.work.workDataOf(KEY_FORCE_RUN to true))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(request)
            Log.d(TAG, "Enqueued immediate one-time EncryptedBackupWorker")
        }

        fun schedulePeriodicWork(context: Context, replaceExisting: Boolean = false) {
            val config = loadConfig(context)
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!config.enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                Log.d(TAG, "Cancelled periodic EncryptedBackupWorker (disabled)")
                return
            }

            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .setRequiresCharging(config.requireCharging)
                .build()

            val request = PeriodicWorkRequestBuilder<EncryptedBackupWorker>(
                config.intervalHours.coerceAtLeast(12L),
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.d(TAG, "Scheduled EncryptedBackupWorker ($WORK_NAME, every ${config.intervalHours}h, keep=${config.maxCopies}, charging=${config.requireCharging})")
        }
    }
}
