package app.dapter.finance.data.local

import android.content.Context
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Breakdown of on-device user data footprint managed by Dapter. */
data class AppStorageBreakdown(
    val databaseBytes: Long = 0L,
    val aiModelBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val backupsBytes: Long = 0L,
    val avatarBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = databaseBytes + aiModelBytes + cacheBytes + backupsBytes + avatarBytes
}

data class StorageOptimizationReport(
    val prunedRawTexts: Int,
    val prunedTombstones: Int,
    val freedBytes: Long,
)

/**
 * Computes real disk usage across SQLite DB, on-demand AI models, caches, backups, and avatar,
 * and exposes one-tap maintenance actions for Settings.
 */
object AppStorageManager {

    suspend fun measureBreakdown(context: Context): AppStorageBreakdown = withContext(Dispatchers.IO) {
        val app = context.applicationContext

        val dbFile = app.getDatabasePath("finoffline.db")
        val dbBytes = listOf(
            dbFile,
            File(dbFile.path + "-wal"),
            File(dbFile.path + "-shm"),
            File(dbFile.path + "-journal"),
        ).sumOf { if (it.exists()) it.length() else 0L }

        val aiModelBytes = LocalAiModelManager.measureDirBytes(File(app.noBackupFilesDir, "models")) +
            LocalAiModelManager.measureDirBytes(File(app.filesDir, "models"))

        val cacheBytes = LocalAiModelManager.measureDirBytes(app.cacheDir) +
            LocalAiModelManager.measureDirBytes(app.externalCacheDir)

        val backupsBytes = LocalAiModelManager.measureDirBytes(File(app.noBackupFilesDir, "auto_backups")) +
            LocalAiModelManager.measureDirBytes(File(app.filesDir, "auto_backups")) +
            LocalAiModelManager.measureDirBytes(app.getExternalFilesDir("auto_backups"))

        val avatarFile = File(app.filesDir, "user_avatar.jpg")
        val avatarBytes = if (avatarFile.exists()) avatarFile.length() else 0L

        AppStorageBreakdown(
            databaseBytes = dbBytes,
            aiModelBytes = aiModelBytes,
            cacheBytes = cacheBytes,
            backupsBytes = backupsBytes,
            avatarBytes = avatarBytes,
        )
    }

    suspend fun clearCaches(context: Context): Long = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        var freed = 0L
        listOfNotNull(app.cacheDir, app.externalCacheDir).forEach { root ->
            root.listFiles()?.forEach { child ->
                val size = LocalAiModelManager.measureDirBytes(child)
                if (child.deleteRecursively()) {
                    freed += size
                }
            }
        }
        freed
    }

    suspend fun optimizeUserData(
        context: Context,
        database: FinDatabase,
        userProfileManager: UserProfileManager? = null,
    ): StorageOptimizationReport = withContext(Dispatchers.IO) {
        val before = measureBreakdown(context)
        val dbRes = FinDatabase.runStorageMaintenance(database)
        val prunedTombstones = try {
            TransactionDeduplicator.fromSharedPreferences(context).pruneExpiredTombstones()
        } catch (_: Throwable) {
            0
        }
        try {
            userProfileManager?.compactExistingAvatarIfNeeded()
        } catch (_: Throwable) {
        }
        val after = measureBreakdown(context)
        val freed = (before.totalBytes - after.totalBytes).coerceAtLeast(0L)
        StorageOptimizationReport(
            prunedRawTexts = dbRes.prunedRawTexts + dbRes.truncatedRawTexts,
            prunedTombstones = prunedTombstones,
            freedBytes = freed,
        )
    }

    suspend fun deleteLocalAiModel(
        modelManager: LocalAiModelManager,
        llmService: LiteRtLmServiceImpl,
    ): Long = modelManager.deleteAllModelsAndCache(llmService)

    fun formatBytes(bytes: Long, locale: Locale = Locale.US): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1_073_741_824L -> String.format(locale, "%.2f GB", safe / 1_073_741_824.0)
            safe >= 1_048_576L -> String.format(locale, "%.1f MB", safe / 1_048_576.0)
            safe >= 1_024L -> String.format(locale, "%.0f KB", safe / 1_024.0)
            else -> "$safe B"
        }
    }
}
