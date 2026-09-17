package com.example.domain.backup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.example.data.local.FinDatabase
import com.example.data.local.UserProfile
import com.example.data.local.UserProfileManager
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.SubcategoryEntity
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupRestoreSummary(
    val accountsRestored: Int,
    val categoriesRestored: Int,
    val transactionsRestored: Int,
    val goalsRestored: Int,
    val budgetsRestored: Int,
    val userName: String,
    val photoRestored: Boolean
)

object BackupManager {

    suspend fun createBackup(
        context: Context,
        database: FinDatabase,
        profile: UserProfile
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject()
            root.put("version", 1)
            root.put("appName", "Dapter")
            root.put("createdAt", System.currentTimeMillis())

            // 1. User profile
            val userObj = JSONObject()
            userObj.put("name", profile.name)
            userObj.put("avatarPreset", profile.avatarPreset)
            userObj.put("useDynamicColor", profile.useDynamicColor)
            userObj.put("themeMode", profile.themeMode)

            // Encode photo to Base64 if present
            if (!profile.photoUri.isNullOrBlank()) {
                try {
                    val uri = Uri.parse(profile.photoUri)
                    val photoStream = if (uri.scheme == "content") {
                        context.contentResolver.openInputStream(uri)
                    } else {
                        File(uri.path ?: profile.photoUri).inputStream()
                    }
                    photoStream?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.isNotEmpty()) {
                            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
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
                obj.put("note", tx.note)
                obj.put("tagsString", tx.tagsString)
                obj.put("isAutoCaptured", tx.isAutoCaptured)
                obj.put("rawNotificationText", tx.rawNotificationText ?: "")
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

            val jsonString = root.toString(2)
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "Dapter_Backup_$timeStamp.json"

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
                        os.write(jsonString.toByteArray(StandardCharsets.UTF_8))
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
                    fos.write(jsonString.toByteArray(StandardCharsets.UTF_8))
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
        stream: InputStream
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val jsonString = stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val root = JSONObject(jsonString)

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
                        val avatarFile = File(context.filesDir, "restored_avatar_${System.currentTimeMillis()}.jpg")
                        avatarFile.writeBytes(bytes)
                        val localUri = Uri.fromFile(avatarFile).toString()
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

            Result.success(
                BackupRestoreSummary(
                    accountsRestored = accountsList.size,
                    categoriesRestored = categoriesList.size,
                    transactionsRestored = transactionsList.size,
                    goalsRestored = goalsCount,
                    budgetsRestored = budgetsCount,
                    userName = restoredName,
                    photoRestored = photoRestored
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
