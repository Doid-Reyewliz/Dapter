package com.example

import android.app.Application
import android.util.Log
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationBus
import com.example.data.notification.FinFlowForegroundService
import com.example.data.notification.NotificationHelper
import com.example.data.repository.FinanceRepository
import com.example.domain.model.AccountType
import com.example.domain.model.Transaction
import com.example.domain.parser.CategoryClassifier
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FinOfflineApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { FinDatabase.getDatabase(this, applicationScope) }

    val repository by lazy {
        FinanceRepository(
            database.accountDao(),
            database.transactionDao(),
            database.categoryDao(),
            database.subcategoryDao(),
            database.budgetDao(),
            database.recurringRuleDao(),
            database.userSettingsDao(),
            database.goalDao()
        )
    }

    val userProfileManager by lazy {
        com.example.data.local.UserProfileManager(
            context = this,
            userSettingsDao = database.userSettingsDao(),
            coroutineScope = applicationScope
        )
    }

    private val lastCalibratedTimestamps = ConcurrentHashMap<Long, Long>()

    override fun onCreate() {
        super.onCreate()

        // Create notification channels for banking integration & foreground service
        NotificationHelper.createNotificationChannels(this)

        // Initialize 24/7 background monitoring service if enabled in preferences
        val prefs = getSharedPreferences("finflow_bank_sync", MODE_PRIVATE)
        val isServiceEnabled = prefs.getBoolean("foreground_service_enabled", true)
        if (isServiceEnabled) {
            FinFlowForegroundService.start(this)
        }

        // Initialize offline PDF parser resource loader
        try {
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)
        } catch (_: Throwable) {
            // Ignored if running in non-Android environment
        }

        // Background listener to auto-record transactions from live bank notifications
        applicationScope.launch {
            BankNotificationBus.incomingNotifications.collect { notification ->
                try {
                    val accounts = repository.allAccounts.first()
                    // Match account by bankBrand and optional card last 4
                    val targetAccount = accounts.firstOrNull { acc ->
                        acc.bankBrand == notification.bankBrand &&
                                (notification.cardLastFour == null || acc.lastFourDigits == notification.cardLastFour)
                    } ?: accounts.firstOrNull { it.bankBrand == notification.bankBrand }
                    ?: accounts.firstOrNull()

                    if (targetAccount != null) {
                        val currentCats = repository.getAllCategoriesSync()
                        val currentSubs = repository.getAllSubcategoriesSync()
                        val classRes = CategoryClassifier.classifyWithSubcategories(
                            notification.merchant,
                            notification.rawText,
                            notification.type,
                            currentCats,
                            currentSubs
                        )
                        val newTx = Transaction(
                            accountId = targetAccount.id,
                            amount = notification.amount,
                            currency = notification.currency,
                            type = notification.type,
                            categoryId = classRes.categoryId ?: notification.suggestedCategoryId,
                            subcategoryId = classRes.subcategoryId,
                            merchant = notification.merchant,
                            timestamp = notification.timestamp,
                            note = "Auto-captured from ${notification.bankBrand.displayName}",
                            tags = listOf(notification.bankBrand.name.lowercase(), "auto_captured"),
                            isAutoCaptured = true,
                            rawNotificationText = notification.rawText
                        )
                        val insertedId = repository.insertTransaction(newTx)
                        Log.d("FinFlowNotification", "Auto-recorded transaction id=$insertedId for ${notification.bankBrand.displayName}, amount=${notification.amount}")

                        // Calibrate account balance if present in notification
                        var calibratedBalance: Double? = null
                        val notificationBalance = notification.accountBalance
                        if (notificationBalance != null) {
                            // 1. Guard against Credit Cards / Loans (where "Доступно" is credit limit)
                            if (targetAccount.type != AccountType.CREDIT_CARD) {
                                // 2. Guard against out-of-order / delayed pushes
                                val lastTimestamp = lastCalibratedTimestamps[targetAccount.id] ?: 0L
                                if (notification.timestamp >= lastTimestamp) {
                                    repository.setAccountBalance(targetAccount.id, notificationBalance)
                                    lastCalibratedTimestamps[targetAccount.id] = notification.timestamp
                                    calibratedBalance = notificationBalance
                                    Log.d("FinFlowNotification", "Calibrated account '${targetAccount.name}' balance to $notificationBalance ${targetAccount.currency}")
                                } else {
                                    Log.d("FinFlowNotification", "Skipped balance calibration for '${targetAccount.name}': push timestamp ${notification.timestamp} is older than last calibrated $lastTimestamp")
                                }
                            } else {
                                Log.d("FinFlowNotification", "Skipped balance calibration for credit card '${targetAccount.name}'")
                            }
                        }

                        // Post local user notification with sound/vibration
                        NotificationHelper.showTransactionCapturedNotification(
                            this@FinOfflineApp,
                            newTx.copy(id = insertedId),
                            notification.bankBrand,
                            calibratedBalance
                        )
                    } else {
                        Log.w("FinFlowNotification", "No matching account found for bank ${notification.bankBrand}")
                    }
                } catch (e: Exception) {
                    Log.e("FinFlowNotification", "Error auto-recording notification transaction", e)
                }
            }
        }
    }
}
