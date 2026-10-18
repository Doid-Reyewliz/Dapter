package app.dapter.finance.data.worker

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.dapter.finance.DapterApp
import app.dapter.finance.domain.backup.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EncryptedBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? DapterApp ?: return@withContext Result.failure()
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val targetFolderUriStr = prefs.getString(KEY_BACKUP_FOLDER_URI, null)
        val backupPassword = prefs.getString(KEY_BACKUP_PASSWORD, "DapterOfflineSafe") ?: "DapterOfflineSafe"

        if (targetFolderUriStr.isNullOrBlank()) {
            Log.d(TAG, "No SAF backup folder configured, skipping auto-backup")
            return@withContext Result.success()
        }

        try {
            val folderUri = Uri.parse(targetFolderUriStr)
            val pickedDir = DocumentFile.fromTreeUri(app, folderUri)
            if (pickedDir == null || !pickedDir.canWrite()) {
                Log.e(TAG, "Cannot write to target SAF backup folder: $targetFolderUriStr")
                return@withContext Result.failure()
            }

            // 1. Create encrypted backup JSON payload
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "Dapter_AutoBackup_$timeStamp.json"

            val profile = app.userProfileManager.profileFlow.value
            val exportRes = BackupManager.createBackup(
                context = app,
                database = app.database,
                profile = profile,
                password = backupPassword
            )

            if (exportRes.isFailure) {
                Log.e(TAG, "Failed to create encrypted backup payload", exportRes.exceptionOrNull())
                return@withContext Result.retry()
            }

            // Write into SAF directory
            val newFile = pickedDir.createFile("application/json", fileName)
            if (newFile != null) {
                app.contentResolver.openOutputStream(newFile.uri)?.use { os ->
                    val path = exportRes.getOrNull() ?: ""
                    val fileObj = File(path)
                    val bytes = if (fileObj.exists()) fileObj.readBytes() else "{}".toByteArray(StandardCharsets.UTF_8)
                    os.write(bytes)
                    os.flush()
                }
            }

            // 2. Rotate to keep only the last MAX_COPIES
            val backupFiles = pickedDir.listFiles()
                .filter { it.name?.startsWith("Dapter_AutoBackup_") == true && it.name?.endsWith(".json") == true }
                .sortedByDescending { it.name ?: "" }

            if (backupFiles.size > MAX_COPIES) {
                val filesToDelete = backupFiles.drop(MAX_COPIES)
                for (oldFile in filesToDelete) {
                    oldFile.delete()
                    Log.d(TAG, "Rotated old backup copy: ${oldFile.name}")
                }
            }

            Log.d(TAG, "Auto backup completed successfully: $fileName, total copies: ${minOf(backupFiles.size, MAX_COPIES)}")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error performing auto backup", e)
            Result.retry()
        }
    }

    companion object {
        const val TAG = "EncryptedBackupWorker"
        const val PREFS_NAME = "dapter_backup_prefs"
        const val KEY_BACKUP_FOLDER_URI = "saf_backup_folder_uri"
        const val KEY_BACKUP_PASSWORD = "saf_backup_password"
        const val MAX_COPIES = 5
    }
}
