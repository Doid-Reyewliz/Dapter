package app.dapter.finance.domain.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.local.entity.GoalEntity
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

data class BackupRestoreSummary(
    val accountsRestored: Int,
    val categoriesRestored: Int,
    val transactionsRestored: Int,
    val goalsRestored: Int,
    val budgetsRestored: Int,
    val userName: String,
    val photoRestored: Boolean,
    val debtsRestored: Int = 0,
    val rulesRestored: Int = 0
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
        root.put("appName", "Dapter")
        root.put("createdAt", System.currentTimeMillis())

        // 1. User profile
        val userObj = JSONObject()
        userObj.put("name", profile.name)
        userObj.put("avatarPreset", profile.avatarPreset)
        userObj.put("useDynamicColor", profile.useDynamicColor)
        userObj.put("themeMode", profile.themeMode)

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
                    return@withContext Result.failure(IllegalArgumentException("Бэкап зашифрован. Требуется пароль."))
                }
                try {
                    val decryptedJsonString = decryptPayload(fileContent, password)
                    JSONObject(decryptedJsonString)
                } catch (e: Exception) {
                    return@withContext Result.failure(IllegalArgumentException("Неверный пароль или повреждённые данные бэкапа", e))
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

            // 2. Restore Accounts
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
                for (acc in accountsList) {
                    database.accountDao().insertAccount(acc)
                }
            }

            // 3. Restore Categories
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
                if (categoriesList.isNotEmpty()) {
                    database.categoryDao().insertCategories(categoriesList)
                }
            }

            // 4. Restore Subcategories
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
                if (subcategoriesList.isNotEmpty()) {
                    database.subcategoryDao().insertSubcategories(subcategoriesList)
                }
            }

            // 5. Restore Transactions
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
                            rawNotificationText = obj.optString("rawNotificationText").ifBlank { null }
                        )
                    )
                }
                if (transactionsList.isNotEmpty()) {
                    database.transactionDao().insertTransactions(transactionsList)
                }
            }

            // 6. Restore Goals
            var goalsCount = 0
            if (root.has("goals")) {
                val arr = root.getJSONArray("goals")
                val goalsList = mutableListOf<GoalEntity>()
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
                if (goalsList.isNotEmpty()) {
                    database.goalDao().insertGoals(goalsList)
                    goalsCount = goalsList.size
                }
            }

            // 7. Restore Budgets
            var budgetsCount = 0
            if (root.has("budgets")) {
                val arr = root.getJSONArray("budgets")
                val budgetsList = mutableListOf<BudgetEntity>()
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
                if (budgetsList.isNotEmpty()) {
                    database.budgetDao().insertBudgets(budgetsList)
                    budgetsCount = budgetsList.size
                }
            }

            // 8. Restore Debts
            var debtsCount = 0
            if (root.has("debts")) {
                val arr = root.getJSONArray("debts")
                val debtsList = mutableListOf<DebtEntity>()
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
                if (debtsList.isNotEmpty()) {
                    database.debtDao().insertDebts(debtsList)
                    debtsCount = debtsList.size
                }
            }

            // 9. Restore Custom Parser Rules
            var rulesCount = 0
            if (root.has("custom_parser_rules")) {
                val arr = root.getJSONArray("custom_parser_rules")
                val rulesList = mutableListOf<CustomParserRuleEntity>()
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
                if (rulesList.isNotEmpty()) {
                    database.customParserRuleDao().insertRules(rulesList)
                    rulesCount = rulesList.size
                }
            }

            Result.success(
                BackupRestoreSummary(
                    accountsRestored = accountsList.size,
                    categoriesRestored = categoriesList.size,
                    transactionsRestored = transactionsList.size,
                    goalsRestored = goalsCount,
                    budgetsRestored = budgetsCount,
                    userName = restoredName,
                    photoRestored = photoRestored,
                    debtsRestored = debtsCount,
                    rulesRestored = rulesCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
