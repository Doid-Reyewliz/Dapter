package app.dapter.finance.domain.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.room.withTransaction
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.ChatMessageEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.local.entity.GoalEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.InstallmentEntity
import app.dapter.finance.data.local.entity.P2PRuleEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.SubcategoryEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.data.security.Base64Compat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class EncryptedBackupPasswordException(
    message: String,
    cause: Throwable? = null
) : IllegalArgumentException(message, cause)

data class BackupRestoreSummary(
    val accountsRestored: Int,
    val categoriesRestored: Int,
    val transactionsRestored: Int,
    val goalsRestored: Int,
    val budgetsRestored: Int,
    val userName: String,
    val photoRestored: Boolean,
    val debtsRestored: Int = 0,
    val rulesRestored: Int = 0,
    val recurringRulesRestored: Int = 0,
    val p2pRulesRestored: Int = 0,
    val impulseCooldownsRestored: Int = 0,
    val chatMessagesRestored: Int = 0,
    val installmentsRestored: Int = 0
)

object BackupManager {

    const val PBKDF2_ITERATIONS = 65536
    const val KEY_LENGTH_BITS = 256
    const val GCM_TAG_LENGTH_BITS = 128
    const val SALT_LENGTH_BYTES = 16
    const val IV_LENGTH_BYTES = 12

    fun encryptAesGcm(plaintext: ByteArray, password: String, salt: ByteArray, iv: ByteArray): ByteArray {
        val keySpec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = keyFactory.generateSecret(keySpec).encoded
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)
        return cipher.doFinal(plaintext)
    }

    fun decryptAesGcm(ciphertext: ByteArray, password: String, salt: ByteArray, iv: ByteArray): ByteArray {
        val keySpec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = keyFactory.generateSecret(keySpec).encoded
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)
        return cipher.doFinal(ciphertext)
    }

    private fun gzipCompress(data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream(data.size / 3 + 64)
        GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    private fun gzipDecompress(data: ByteArray): ByteArray {
        return GZIPInputStream(ByteArrayInputStream(data)).use { it.readBytes() }
    }

    private fun isGzipBytes(data: ByteArray): Boolean =
        data.size >= 2 && data[0] == 0x1f.toByte() && data[1] == 0x8b.toByte()

    fun createEncryptedPayload(rawJsonString: String, password: String): String {
        val salt = ByteArray(SALT_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
        val compressedPlaintext = gzipCompress(rawJsonString.toByteArray(StandardCharsets.UTF_8))
        val ciphertext = encryptAesGcm(compressedPlaintext, password, salt, iv)

        val payload = JSONObject()
        payload.put("version", 2)
        payload.put("encrypted", true)
        payload.put("compression", "gzip")
        payload.put("salt", Base64Compat.encode(salt))
        payload.put("iv", Base64Compat.encode(iv))
        payload.put("ciphertext", Base64Compat.encode(ciphertext))
        return payload.toString()
    }

    fun decryptPayload(encryptedJsonString: String, password: String): String {
        val json = JSONObject(encryptedJsonString)
        val salt = Base64Compat.decode(json.getString("salt"))
        val iv = Base64Compat.decode(json.getString("iv"))
        val ciphertext = Base64Compat.decode(json.getString("ciphertext"))
        val decryptedBytes = decryptAesGcm(ciphertext, password, salt, iv)
        val plainBytes = if (json.optString("compression").equals("gzip", ignoreCase = true) || isGzipBytes(decryptedBytes)) {
            gzipDecompress(decryptedBytes)
        } else {
            decryptedBytes
        }
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    /**
     * Builds the compact (and GZIP + AES-GCM encrypted when [password] is provided) backup JSON
     * payload in memory without writing a duplicate file into the public Downloads directory.
     */
    suspend fun buildBackupPayload(
        context: Context,
        database: FinDatabase,
        profile: UserProfile,
        password: String? = null
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val contentToWrite = serializeBackupContent(context, database, profile, password)
            Result.success(contentToWrite.toByteArray(StandardCharsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun serializeBackupContent(
        context: Context,
        database: FinDatabase,
        profile: UserProfile,
        password: String?
    ): String {
        val root = JSONObject()
        root.put("version", if (!password.isNullOrBlank()) 2 else 1)
        root.put("schemaVersion", 3)
        root.put("appName", "Dapter")
        root.put("createdAt", System.currentTimeMillis())

        // 1. User profile (never serialize API secrets into portable backups)
        val userObj = JSONObject()
        userObj.put("name", profile.name)
        userObj.put("avatarPreset", profile.avatarPreset)
        userObj.put("useDynamicColor", profile.useDynamicColor)
        userObj.put("themeMode", profile.themeMode)
        userObj.put("appLanguage", profile.appLanguage)
        userObj.put("showNavLabels", profile.showNavLabels)
        userObj.put("aiMascot", profile.aiMascot)
        userObj.put("aiEngineMode", profile.aiEngineMode)
        userObj.put("cloudAiModel", profile.cloudAiModel)
        userObj.put("aiEnableThinking", profile.aiEnableThinking)
        userObj.put("hourlyRate", profile.hourlyRate)
        userObj.put("monthlyIncome", profile.monthlyIncome)
        userObj.put("workingHoursPerWeek", profile.workingHoursPerWeek)
        userObj.put("enableTimeCostLens", profile.enableTimeCostLens)
        userObj.put("enableSmartRoundUp", profile.enableSmartRoundUp)
        userObj.put("roundUpStep", profile.roundUpStep)
        if (profile.roundUpTargetGoalId != null) {
            userObj.put("roundUpTargetGoalId", profile.roundUpTargetGoalId)
        }
        userObj.put("virtualRoundUpSaved", profile.virtualRoundUpSaved)
        userObj.put("totalImpulseSaved", profile.totalImpulseSaved)
        userObj.put("lastCashReconciledTime", profile.lastCashReconciledTime)

        // Encode compressed avatar photo to Base64 if present
        if (!profile.photoUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(profile.photoUri)
                val photoStream = if (uri.scheme == "content") {
                    context.contentResolver.openInputStream(uri)
                } else {
                    File(uri.path ?: profile.photoUri).inputStream()
                }
                photoStream?.use { stream ->
                    val rawBytes = stream.readBytes()
                    if (rawBytes.isNotEmpty()) {
                        val compactBytes = UserProfileManager.compressAvatarBytes(rawBytes)
                        val base64 = Base64.encodeToString(compactBytes, Base64.NO_WRAP)
                        userObj.put("photoBase64", base64)
                    }
                }
            } catch (e: Exception) {
                // Ignore photo read failure and proceed with data
            }
        }
        root.put("user", userObj)

        // 2. Accounts
        val accounts = database.accountDao().getAllAccountsSync()
        val accountsArray = JSONArray()
        for (acc in accounts) {
            val obj = JSONObject()
            obj.put("id", acc.id)
            obj.put("name", acc.name)
            obj.put("type", acc.type)
            obj.put("bankBrand", acc.bankBrand)
            obj.put("balance", acc.balance)
            obj.put("currency", acc.currency)
            obj.put("colorHex", acc.colorHex)
            obj.put("lastFourDigits", acc.lastFourDigits ?: "")
            obj.put("isArchived", acc.isArchived)
            accountsArray.put(obj)
        }
        root.put("accounts", accountsArray)

        // 3. Categories
        val categories = database.categoryDao().getAllCategoriesSync()
        val categoriesArray = JSONArray()
        for (cat in categories) {
            val obj = JSONObject()
            obj.put("id", cat.id)
            obj.put("name", cat.name)
            obj.put("iconName", cat.iconName)
            obj.put("colorHex", cat.colorHex)
            obj.put("type", cat.type)
            obj.put("keywords", cat.keywords)
            categoriesArray.put(obj)
        }
        root.put("categories", categoriesArray)

        // 4. Subcategories
        val subcategories = database.subcategoryDao().getAllSubcategoriesSync()
        val subcategoriesArray = JSONArray()
        for (sub in subcategories) {
            val obj = JSONObject()
            obj.put("id", sub.id)
            obj.put("categoryId", sub.categoryId)
            obj.put("name", sub.name)
            obj.put("iconName", sub.iconName)
            obj.put("keywords", sub.keywords)
            subcategoriesArray.put(obj)
        }
        root.put("subcategories", subcategoriesArray)

        // 5. Transactions
        val transactions = database.transactionDao().getAllTransactionsSync()
        val transactionsArray = JSONArray()
        for (tx in transactions) {
            val obj = JSONObject()
            obj.put("id", tx.id)
            obj.put("accountId", tx.accountId)
            if (tx.toAccountId != null) obj.put("toAccountId", tx.toAccountId)
            obj.put("amount", tx.amount)
            obj.put("currency", tx.currency)
            obj.put("type", tx.type)
            obj.put("categoryId", tx.categoryId)
            if (tx.subcategoryId != null) obj.put("subcategoryId", tx.subcategoryId)
            obj.put("merchant", tx.merchant)
            obj.put("timestamp", tx.timestamp)
            if (tx.note.isNotEmpty()) obj.put("note", tx.note)
            if (tx.tagsString.isNotEmpty()) obj.put("tagsString", tx.tagsString)
            obj.put("isAutoCaptured", tx.isAutoCaptured)
            if (!tx.rawNotificationText.isNullOrEmpty()) obj.put("rawNotificationText", tx.rawNotificationText)
            if (tx.splitParentId != null) obj.put("splitParentId", tx.splitParentId)
            obj.put("isVerifiedFromStatement", tx.isVerifiedFromStatement)
            obj.put("isExcludedFromAnalytics", tx.isExcludedFromAnalytics)
            if (!tx.mccCode.isNullOrBlank()) obj.put("mccCode", tx.mccCode)
            transactionsArray.put(obj)
        }
        root.put("transactions", transactionsArray)

        // 6. Goals
        val goals = database.goalDao().getAllGoalsSync()
        val goalsArray = JSONArray()
        for (g in goals) {
            val obj = JSONObject()
            obj.put("id", g.id)
            obj.put("title", g.title)
            obj.put("targetAmount", g.targetAmount)
            obj.put("currentAmount", g.currentAmount)
            obj.put("currency", g.currency)
            if (g.deadlineMillis != null) obj.put("deadlineMillis", g.deadlineMillis)
            obj.put("colorHex", g.colorHex)
            obj.put("iconName", g.iconName)
            obj.put("isCompleted", g.isCompleted)
            goalsArray.put(obj)
        }
        root.put("goals", goalsArray)

        // 7. Budgets
        val budgets = database.budgetDao().getAllBudgetsSync()
        val budgetsArray = JSONArray()
        for (b in budgets) {
            val obj = JSONObject()
            obj.put("id", b.id)
            obj.put("categoryId", b.categoryId)
            obj.put("amountLimit", b.amountLimit)
            obj.put("rolloverAmount", b.rolloverAmount)
            obj.put("monthKey", b.monthKey)
            budgetsArray.put(obj)
        }
        root.put("budgets", budgetsArray)

        // 8. Debts
        val debts = database.debtDao().getAllDebtsSync()
        val debtsArray = JSONArray()
        for (d in debts) {
            val obj = JSONObject()
            obj.put("id", d.id)
            obj.put("counterpartyName", d.counterpartyName)
            if (d.counterpartyPhone != null) obj.put("counterpartyPhone", d.counterpartyPhone)
            obj.put("direction", d.direction)
            obj.put("principalAmount", d.principalAmount)
            obj.put("paidAmount", d.paidAmount)
            obj.put("currency", d.currency)
            obj.put("createdAt", d.createdAt)
            if (d.dueDateMillis != null) obj.put("dueDateMillis", d.dueDateMillis)
            if (d.note.isNotEmpty()) obj.put("note", d.note)
            if (d.linkedAccountId != null) obj.put("linkedAccountId", d.linkedAccountId)
            obj.put("isClosed", d.isClosed)
            obj.put("reminderEnabled", d.reminderEnabled)
            debtsArray.put(obj)
        }
        root.put("debts", debtsArray)

        // 9. Custom Parser Rules
        val customRules = database.customParserRuleDao().getAllRulesSync()
        val rulesArray = JSONArray()
        for (r in customRules) {
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("name", r.name)
            obj.put("sourceFilter", r.sourceFilter)
            obj.put("pattern", r.pattern)
            obj.put("transactionType", r.transactionType)
            if (r.targetAccountId != null) obj.put("targetAccountId", r.targetAccountId)
            if (r.defaultCategoryId != null) obj.put("defaultCategoryId", r.defaultCategoryId)
            obj.put("isEnabled", r.isEnabled)
            obj.put("priority", r.priority)
            obj.put("matchCount", r.matchCount)
            obj.put("createdAt", r.createdAt)
            rulesArray.put(obj)
        }
        root.put("custom_parser_rules", rulesArray)

        // 10. Recurring Rules (Subscriptions & Scheduled Bills)
        val recurringRules = database.recurringRuleDao().getAllRulesSync()
        val recurringArray = JSONArray()
        for (rule in recurringRules) {
            val obj = JSONObject()
            obj.put("id", rule.id)
            obj.put("accountId", rule.accountId)
            obj.put("title", rule.title)
            obj.put("amount", rule.amount)
            obj.put("frequency", rule.frequency)
            obj.put("nextDueDate", rule.nextDueDate)
            obj.put("categoryId", rule.categoryId)
            obj.put("isAutoRecord", rule.isAutoRecord)
            recurringArray.put(obj)
        }
        root.put("recurring_rules", recurringArray)

        // 11. P2P Contact / Learned Merchant Rules
        val p2pRules = database.p2pRuleDao().getAllRulesSync()
        val p2pArray = JSONArray()
        for (rule in p2pRules) {
            val obj = JSONObject()
            obj.put("id", rule.id)
            obj.put("contactPattern", rule.contactPattern)
            obj.put("categoryId", rule.categoryId)
            if (rule.subcategoryId != null) obj.put("subcategoryId", rule.subcategoryId)
            if (rule.merchantOverride.isNotEmpty()) obj.put("merchantOverride", rule.merchantOverride)
            obj.put("matchCount", rule.matchCount)
            obj.put("lastUsedTimestamp", rule.lastUsedTimestamp)
            p2pArray.put(obj)
        }
        root.put("p2p_rules", p2pArray)

        // 12. Impulse Cooldowns
        val cooldowns = database.impulseCooldownDao().getAllCooldownsSync()
        val cooldownsArray = JSONArray()
        for (cd in cooldowns) {
            val obj = JSONObject()
            obj.put("id", cd.id)
            obj.put("title", cd.title)
            obj.put("targetAmount", cd.targetAmount)
            obj.put("currency", cd.currency)
            obj.put("createdAt", cd.createdAt)
            obj.put("durationHours", cd.durationHours)
            obj.put("status", cd.status)
            if (cd.note.isNotEmpty()) obj.put("note", cd.note)
            cooldownsArray.put(obj)
        }
        root.put("impulse_cooldowns", cooldownsArray)

        // 13. AI Chat History (bounded to recent 200 messages)
        val chatMessages = database.chatMessageDao().getRecentMessages(limit = 200)
        val chatArray = JSONArray()
        for (msg in chatMessages) {
            val obj = JSONObject()
            obj.put("id", msg.id)
            obj.put("author", msg.author)
            obj.put("text", msg.text)
            obj.put("timestampMillis", msg.timestampMillis)
            obj.put("isConfirmation", msg.isConfirmation)
            if (!msg.backendMode.isNullOrBlank()) obj.put("backendMode", msg.backendMode)
            if (!msg.metadataJson.isNullOrBlank()) obj.put("metadataJson", msg.metadataJson)
            chatArray.put(obj)
        }
        root.put("chat_messages", chatArray)

        // 14. Installments / BNPL
        val installments = database.installmentDao().getAllInstallmentsSync()
        val installmentsArray = JSONArray()
        for (inst in installments) {
            val obj = JSONObject()
            obj.put("id", inst.id)
            obj.put("title", inst.title)
            obj.put("provider", inst.provider)
            obj.put("totalAmount", inst.totalAmount)
            obj.put("currency", inst.currency)
            obj.put("totalMonths", inst.totalMonths)
            obj.put("paidMonths", inst.paidMonths)
            obj.put("monthlyPayment", inst.monthlyPayment)
            obj.put("billingDayOfMonth", inst.billingDayOfMonth)
            obj.put("startDateMillis", inst.startDateMillis)
            obj.put("nextDueDateMillis", inst.nextDueDateMillis)
            if (inst.linkedAccountId != null) obj.put("linkedAccountId", inst.linkedAccountId)
            if (inst.categoryId != null) obj.put("categoryId", inst.categoryId)
            if (inst.note.isNotEmpty()) obj.put("note", inst.note)
            obj.put("isClosed", inst.isClosed)
            installmentsArray.put(obj)
        }
        root.put("installments", installmentsArray)

        // Compact JSON (no pretty-print whitespace) + GZIP before AES-GCM encryption (~75-85% smaller)
        val jsonString = root.toString()
        return if (!password.isNullOrBlank()) {
            createEncryptedPayload(jsonString, password)
        } else {
            jsonString
        }
    }

    suspend fun createBackup(
        context: Context,
        database: FinDatabase,
        profile: UserProfile,
        password: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val contentToWrite = serializeBackupContent(context, database, profile, password)
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = if (!password.isNullOrBlank()) {
                "Dapter_Backup_Encrypted_$timeStamp.json"
            } else {
                "Dapter_Backup_$timeStamp.json"
            }

            var savedPath = ""

            // Write to Downloads folder
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(contentToWrite.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    }
                    savedPath = "Downloads/$fileName"
                }
            }

            // Fallback or duplicate in standard Downloads directory
            if (savedPath.isEmpty()) {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val targetFile = File(downloadsDir, fileName)
                FileOutputStream(targetFile).use { fos ->
                    fos.write(contentToWrite.toByteArray(StandardCharsets.UTF_8))
                    fos.flush()
                }
                savedPath = targetFile.absolutePath
            }

            Result.success(savedPath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackup(
        context: Context,
        database: FinDatabase,
        userProfileManager: UserProfileManager,
        stream: InputStream,
        password: String? = null
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val rawInputBytes = stream.use { it.readBytes() }
            val fileContent = if (isGzipBytes(rawInputBytes)) {
                String(gzipDecompress(rawInputBytes), StandardCharsets.UTF_8)
            } else {
                String(rawInputBytes, StandardCharsets.UTF_8)
            }
            val rawRoot = JSONObject(fileContent)

            val isEncrypted = rawRoot.optBoolean("encrypted", false)
            val root = if (isEncrypted) {
                if (password.isNullOrBlank()) {
                    return@withContext Result.failure(
                        EncryptedBackupPasswordException("Бэкап зашифрован. Требуется пароль.")
                    )
                }
                try {
                    val decryptedJsonString = decryptPayload(fileContent, password)
                    JSONObject(decryptedJsonString)
                } catch (e: Exception) {
                    return@withContext Result.failure(
                        EncryptedBackupPasswordException("Неверный пароль или повреждённые данные бэкапа", e)
                    )
                }
            } else {
                rawRoot
            }

            // Validate format
            if (!root.has("version") && !root.has("accounts")) {
                return@withContext Result.failure(IllegalArgumentException("Неверный формат файла бэкапа Dapter"))
            }

            var restoredName = ""
            var photoRestored = false

            // 1. Restore User Profile
            if (root.has("user")) {
                val userObj = root.getJSONObject("user")
                if (userObj.has("name")) {
                    restoredName = userObj.getString("name")
                    userProfileManager.updateName(restoredName)
                }
                if (userObj.has("avatarPreset")) {
                    userProfileManager.updateAvatarPreset(userObj.getString("avatarPreset"))
                }
                if (userObj.has("useDynamicColor")) {
                    userProfileManager.setDynamicColor(userObj.optBoolean("useDynamicColor", false))
                }
                if (userObj.has("themeMode")) {
                    userProfileManager.setThemeMode(userObj.optString("themeMode", "SYSTEM"))
                }
                if (userObj.has("appLanguage")) {
                    userProfileManager.setAppLanguage(userObj.optString("appLanguage", "kk"))
                }
                if (userObj.has("showNavLabels")) {
                    userProfileManager.setShowNavLabels(userObj.optBoolean("showNavLabels", true))
                }
                if (userObj.has("aiMascot")) {
                    userProfileManager.setAiMascot(userObj.optString("aiMascot", "dapy"))
                }
                if (userObj.has("aiEngineMode")) {
                    userProfileManager.setAiEngineMode(userObj.optString("aiEngineMode", "LOCAL"))
                }
                if (userObj.has("cloudAiModel")) {
                    userProfileManager.setCloudAiModel(userObj.optString("cloudAiModel", ""))
                }
                if (userObj.has("aiEnableThinking")) {
                    userProfileManager.setAiEnableThinking(userObj.optBoolean("aiEnableThinking", false))
                }
                if (userObj.has("hourlyRate") || userObj.has("monthlyIncome") || userObj.has("enableTimeCostLens")) {
                    val current = userProfileManager.profileFlow.value
                    userProfileManager.updateTimeCostSettings(
                        hourlyRate = userObj.optDouble("hourlyRate", current.hourlyRate),
                        monthlyIncome = userObj.optDouble("monthlyIncome", current.monthlyIncome),
                        workingHoursPerWeek = userObj.optInt("workingHoursPerWeek", current.workingHoursPerWeek),
                        enabled = userObj.optBoolean("enableTimeCostLens", current.enableTimeCostLens)
                    )
                }
                if (userObj.has("enableSmartRoundUp") || userObj.has("roundUpStep")) {
                    val current = userProfileManager.profileFlow.value
                    val goalId = if (userObj.has("roundUpTargetGoalId") && !userObj.isNull("roundUpTargetGoalId")) {
                        userObj.optLong("roundUpTargetGoalId").takeIf { it > 0L }
                    } else null
                    userProfileManager.updateSmartRoundUpSettings(
                        enabled = userObj.optBoolean("enableSmartRoundUp", current.enableSmartRoundUp),
                        step = userObj.optInt("roundUpStep", current.roundUpStep),
                        targetGoalId = goalId
                    )
                }
                if (userObj.has("lastCashReconciledTime")) {
                    val ts = userObj.optLong("lastCashReconciledTime", 0L)
                    if (ts > 0L) userProfileManager.setLastCashReconciledTime(ts)
                }
                if (userObj.has("photoBase64")) {
                    val base64 = userObj.getString("photoBase64")
                    if (base64.isNotBlank()) {
                        val bytes = Base64.decode(base64, Base64.DEFAULT)
                        val avatarFile = File(context.filesDir, "user_avatar.jpg")
                        avatarFile.writeBytes(bytes)
                        val localUri = Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                        userProfileManager.updatePhotoUri(localUri)
                        photoRestored = true
                    }
                }
            }

            // Parse all Room tables before opening the atomic transaction so malformed JSON never leaves a partial DB
            val accountsList = mutableListOf<AccountEntity>()
            if (root.has("accounts")) {
                val arr = root.getJSONArray("accounts")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    accountsList.add(
                        AccountEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            type = obj.optString("type", "DEBIT_CARD"),
                            balance = obj.optDouble("balance", 0.0),
                            currency = obj.optString("currency", "KZT"),
                            bankBrand = obj.optString("bankBrand", "OTHER"),
                            colorHex = obj.optString("colorHex", "#00639B"),
                            lastFourDigits = obj.optString("lastFourDigits").ifBlank { null },
                            isArchived = obj.optBoolean("isArchived", false)
                        )
                    )
                }
            }

            val categoriesList = mutableListOf<CategoryEntity>()
            if (root.has("categories")) {
                val arr = root.getJSONArray("categories")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    categoriesList.add(
                        CategoryEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            iconName = obj.optString("iconName", "category"),
                            colorHex = obj.optString("colorHex", "#00639B"),
                            type = obj.optString("type", "EXPENSE"),
                            keywords = obj.optString("keywords", "")
                        )
                    )
                }
            }

            val subcategoriesList = mutableListOf<SubcategoryEntity>()
            if (root.has("subcategories")) {
                val arr = root.getJSONArray("subcategories")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    subcategoriesList.add(
                        SubcategoryEntity(
                            id = obj.optLong("id", 0L),
                            categoryId = obj.getLong("categoryId"),
                            name = obj.getString("name"),
                            iconName = obj.optString("iconName", ""),
                            keywords = obj.optString("keywords", "")
                        )
                    )
                }
            }

            val transactionsList = mutableListOf<TransactionEntity>()
            if (root.has("transactions")) {
                val arr = root.getJSONArray("transactions")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    transactionsList.add(
                        TransactionEntity(
                            id = obj.optLong("id", 0L),
                            accountId = obj.getLong("accountId"),
                            toAccountId = if (obj.has("toAccountId") && !obj.isNull("toAccountId")) obj.getLong("toAccountId") else null,
                            amount = obj.getDouble("amount"),
                            currency = obj.optString("currency", "KZT"),
                            type = obj.optString("type", "EXPENSE"),
                            categoryId = obj.getLong("categoryId"),
                            subcategoryId = if (obj.has("subcategoryId") && !obj.isNull("subcategoryId")) obj.getLong("subcategoryId") else null,
                            merchant = obj.optString("merchant", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            note = obj.optString("note", ""),
                            tagsString = obj.optString("tagsString", obj.optString("tags", "")),
                            isAutoCaptured = obj.optBoolean("isAutoCaptured", obj.optBoolean("isAutoParsed", false)),
                            rawNotificationText = obj.optString("rawNotificationText").ifBlank { null },
                            splitParentId = if (obj.has("splitParentId") && !obj.isNull("splitParentId")) obj.getLong("splitParentId") else null,
                            isVerifiedFromStatement = obj.optBoolean("isVerifiedFromStatement", false),
                            isExcludedFromAnalytics = obj.optBoolean("isExcludedFromAnalytics", false),
                            mccCode = obj.optString("mccCode").ifBlank { null }
                        )
                    )
                }
            }

            val goalsList = mutableListOf<GoalEntity>()
            if (root.has("goals")) {
                val arr = root.getJSONArray("goals")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    goalsList.add(
                        GoalEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            targetAmount = obj.getDouble("targetAmount"),
                            currentAmount = obj.optDouble("currentAmount", 0.0),
                            currency = obj.optString("currency", "KZT"),
                            deadlineMillis = if (obj.has("deadlineMillis") && !obj.isNull("deadlineMillis")) obj.getLong("deadlineMillis") else null,
                            colorHex = obj.optString("colorHex", "#00A887"),
                            iconName = obj.optString("iconName", "savings"),
                            isCompleted = obj.optBoolean("isCompleted", false)
                        )
                    )
                }
            }

            val budgetsList = mutableListOf<BudgetEntity>()
            if (root.has("budgets")) {
                val arr = root.getJSONArray("budgets")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    budgetsList.add(
                        BudgetEntity(
                            id = obj.optLong("id", 0L),
                            categoryId = obj.getLong("categoryId"),
                            amountLimit = obj.getDouble("amountLimit"),
                            rolloverAmount = obj.optDouble("rolloverAmount", 0.0),
                            monthKey = obj.getString("monthKey")
                        )
                    )
                }
            }

            val debtsList = mutableListOf<DebtEntity>()
            if (root.has("debts")) {
                val arr = root.getJSONArray("debts")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    debtsList.add(
                        DebtEntity(
                            id = obj.optLong("id", 0L),
                            counterpartyName = obj.getString("counterpartyName"),
                            counterpartyPhone = if (obj.has("counterpartyPhone") && !obj.isNull("counterpartyPhone")) obj.getString("counterpartyPhone") else null,
                            direction = obj.getString("direction"),
                            principalAmount = obj.getDouble("principalAmount"),
                            paidAmount = obj.optDouble("paidAmount", 0.0),
                            currency = obj.optString("currency", "KZT"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            dueDateMillis = if (obj.has("dueDateMillis") && !obj.isNull("dueDateMillis")) obj.getLong("dueDateMillis") else null,
                            note = obj.optString("note", ""),
                            linkedAccountId = if (obj.has("linkedAccountId") && !obj.isNull("linkedAccountId")) obj.getLong("linkedAccountId") else null,
                            isClosed = obj.optBoolean("isClosed", false),
                            reminderEnabled = obj.optBoolean("reminderEnabled", false)
                        )
                    )
                }
            }

            val rulesList = mutableListOf<CustomParserRuleEntity>()
            if (root.has("custom_parser_rules")) {
                val arr = root.getJSONArray("custom_parser_rules")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    rulesList.add(
                        CustomParserRuleEntity(
                            id = obj.optLong("id", 0L),
                            name = obj.getString("name"),
                            sourceFilter = obj.optString("sourceFilter", obj.optString("packageFilter", "")),
                            pattern = obj.getString("pattern"),
                            transactionType = obj.optString("transactionType", obj.optString("defaultTransactionType", "EXPENSE")),
                            targetAccountId = if (obj.has("targetAccountId") && !obj.isNull("targetAccountId")) obj.getLong("targetAccountId") else null,
                            defaultCategoryId = if (obj.has("defaultCategoryId") && !obj.isNull("defaultCategoryId")) obj.getLong("defaultCategoryId") else null,
                            isEnabled = obj.optBoolean("isEnabled", true),
                            priority = obj.optInt("priority", 0),
                            matchCount = obj.optInt("matchCount", 0),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val recurringList = mutableListOf<RecurringRuleEntity>()
            if (root.has("recurring_rules")) {
                val arr = root.getJSONArray("recurring_rules")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    recurringList.add(
                        RecurringRuleEntity(
                            id = obj.optLong("id", 0L),
                            accountId = obj.getLong("accountId"),
                            title = obj.getString("title"),
                            amount = obj.getDouble("amount"),
                            frequency = obj.optString("frequency", "MONTHLY"),
                            nextDueDate = obj.optLong("nextDueDate", System.currentTimeMillis()),
                            categoryId = obj.getLong("categoryId"),
                            isAutoRecord = obj.optBoolean("isAutoRecord", false)
                        )
                    )
                }
            }

            val p2pList = mutableListOf<P2PRuleEntity>()
            if (root.has("p2p_rules")) {
                val arr = root.getJSONArray("p2p_rules")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    p2pList.add(
                        P2PRuleEntity(
                            id = obj.optLong("id", 0L),
                            contactPattern = obj.getString("contactPattern"),
                            categoryId = obj.getLong("categoryId"),
                            subcategoryId = if (obj.has("subcategoryId") && !obj.isNull("subcategoryId")) obj.getLong("subcategoryId") else null,
                            merchantOverride = obj.optString("merchantOverride", ""),
                            matchCount = obj.optInt("matchCount", 1),
                            lastUsedTimestamp = obj.optLong("lastUsedTimestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            val cooldownsList = mutableListOf<ImpulseCooldownEntity>()
            if (root.has("impulse_cooldowns")) {
                val arr = root.getJSONArray("impulse_cooldowns")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    cooldownsList.add(
                        ImpulseCooldownEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            targetAmount = obj.getDouble("targetAmount"),
                            currency = obj.optString("currency", "KZT"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            durationHours = obj.optInt("durationHours", 48),
                            status = obj.optString("status", "PENDING"),
                            note = obj.optString("note", "")
                        )
                    )
                }
            }

            val chatList = mutableListOf<ChatMessageEntity>()
            if (root.has("chat_messages")) {
                val arr = root.getJSONArray("chat_messages")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    chatList.add(
                        ChatMessageEntity(
                            id = obj.getString("id"),
                            author = obj.getString("author"),
                            text = obj.getString("text"),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                            isConfirmation = obj.optBoolean("isConfirmation", false),
                            backendMode = obj.optString("backendMode").ifBlank { null },
                            metadataJson = obj.optString("metadataJson").ifBlank { null }
                        )
                    )
                }
            }

            // 14. Restore Installments / BNPL
            val installmentsList = mutableListOf<InstallmentEntity>()
            if (root.has("installments")) {
                val arr = root.getJSONArray("installments")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    installmentsList.add(
                        InstallmentEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.getString("title"),
                            provider = obj.optString("provider", "KASPI_0_0_12"),
                            totalAmount = obj.optDouble("totalAmount", 0.0),
                            currency = obj.optString("currency", "KZT"),
                            totalMonths = obj.optInt("totalMonths", 12),
                            paidMonths = obj.optInt("paidMonths", 0),
                            monthlyPayment = obj.optDouble("monthlyPayment", 0.0),
                            billingDayOfMonth = obj.optInt("billingDayOfMonth", 15),
                            startDateMillis = obj.optLong("startDateMillis", System.currentTimeMillis()),
                            nextDueDateMillis = obj.optLong("nextDueDateMillis", System.currentTimeMillis()),
                            linkedAccountId = if (obj.has("linkedAccountId") && !obj.isNull("linkedAccountId")) obj.getLong("linkedAccountId") else null,
                            categoryId = if (obj.has("categoryId") && !obj.isNull("categoryId")) obj.getLong("categoryId") else null,
                            note = obj.optString("note", ""),
                            isClosed = obj.optBoolean("isClosed", false)
                        )
                    )
                }
            }

            // Persist all tables atomically inside a single Room transaction
            database.withTransaction {
                for (acc in accountsList) {
                    database.accountDao().insertAccount(acc)
                }
                if (categoriesList.isNotEmpty()) {
                    database.categoryDao().insertCategories(categoriesList)
                }
                if (subcategoriesList.isNotEmpty()) {
                    database.subcategoryDao().insertSubcategories(subcategoriesList)
                }
                if (transactionsList.isNotEmpty()) {
                    database.transactionDao().insertTransactions(transactionsList)
                }
                if (goalsList.isNotEmpty()) {
                    database.goalDao().insertGoals(goalsList)
                }
                if (budgetsList.isNotEmpty()) {
                    database.budgetDao().insertBudgets(budgetsList)
                }
                if (debtsList.isNotEmpty()) {
                    database.debtDao().insertDebts(debtsList)
                }
                if (rulesList.isNotEmpty()) {
                    database.customParserRuleDao().insertRules(rulesList)
                }
                for (rule in recurringList) {
                    database.recurringRuleDao().insertRule(rule)
                }
                for (p2p in p2pList) {
                    database.p2pRuleDao().insertRule(p2p)
                }
                for (cd in cooldownsList) {
                    database.impulseCooldownDao().insertCooldown(cd)
                }
                for (msg in chatList) {
                    database.chatMessageDao().upsertMessage(msg)
                }
                if (installmentsList.isNotEmpty()) {
                    database.installmentDao().insertInstallments(installmentsList)
                }
            }

            Result.success(
                BackupRestoreSummary(
                    accountsRestored = accountsList.size,
                    categoriesRestored = categoriesList.size,
                    transactionsRestored = transactionsList.size,
                    goalsRestored = goalsList.size,
                    budgetsRestored = budgetsList.size,
                    userName = restoredName,
                    photoRestored = photoRestored,
                    debtsRestored = debtsList.size,
                    rulesRestored = rulesList.size,
                    recurringRulesRestored = recurringList.size,
                    p2pRulesRestored = p2pList.size,
                    impulseCooldownsRestored = cooldownsList.size,
                    chatMessagesRestored = chatList.size,
                    installmentsRestored = installmentsList.size
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
