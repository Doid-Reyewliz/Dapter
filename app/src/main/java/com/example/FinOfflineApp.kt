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
            database.goalDao(),
            database.p2pRuleDao(),
            database.impulseCooldownDao()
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

        // Schedule periodic auto-execution of recurring rules
        try {
            com.example.data.worker.RecurringPaymentWorker.schedulePeriodicWork(this)
        } catch (e: Throwable) {
            Log.e("FinFlowApp", "Failed to schedule RecurringPaymentWorker", e)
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
                        val currentTxs = repository.getAllTransactionsSync()

                        // Feature 4: Virtual Cash Buffer (ATM withdrawal)
                        if (notification.isAtmWithdrawal) {
                            var cashAccount = accounts.find {
                                it.type == AccountType.CASH || it.name.contains("Наличные", ignoreCase = true)
                            }
                            if (cashAccount == null) {
                                val cashAccId = repository.insertAccount(
                                    com.example.domain.model.Account(
                                        name = "Наличные в кармане",
                                        type = AccountType.CASH,
                                        balance = 0.0,
                                        currency = notification.currency,
                                        bankBrand = com.example.domain.model.BankBrand.OTHER,
                                        colorHex = "#4CAF50"
                                    )
                                )
                                cashAccount = repository.getAccountById(cashAccId)
                            }

                            val transferTx = Transaction(
                                accountId = targetAccount.id,
                                toAccountId = cashAccount?.id,
                                amount = notification.amount,
                                currency = notification.currency,
                                type = com.example.domain.model.TransactionType.TRANSFER,
                                categoryId = currentCats.find { it.name.contains("Перевод", ignoreCase = true) || it.name.contains("Финансы", ignoreCase = true) }?.id ?: 9L,
                                merchant = "Снятие наличных в банкомате",
                                timestamp = notification.timestamp,
                                note = "Авто-перевод в буфер наличных",
                                tags = listOf("cash_buffer", "atm", notification.bankBrand.name.lowercase(), "auto_captured"),
                                isAutoCaptured = true,
                                rawNotificationText = notification.rawText
                            )
                            val insertedId = repository.insertTransaction(transferTx)
                            Log.d("FinFlowNotification", "ATM cash withdrawal diverted to 'Наличные в кармане', txId=$insertedId")

                            val updatedCashAcc = cashAccount?.id?.let { repository.getAccountById(it) }
                            NotificationHelper.showCashWithdrawalCapturedNotification(
                                context = this@FinOfflineApp,
                                amount = notification.amount,
                                currency = notification.currency,
                                bankBrand = notification.bankBrand,
                                cashBalance = updatedCashAcc?.balance ?: notification.amount
                            )
                            return@collect
                        }

                        // Feature 8: Check P2P Contact Rule
                        val p2pContact = notification.p2pContactName
                        val matchedP2PRule = if (!p2pContact.isNullOrBlank()) {
                            repository.findP2PRuleForContact(p2pContact)
                        } else null

                        val finalCategoryId: Long
                        val finalSubcategoryId: Long?
                        val finalMerchant: String

                        if (matchedP2PRule != null) {
                            finalCategoryId = matchedP2PRule.categoryId
                            finalSubcategoryId = matchedP2PRule.subcategoryId
                            finalMerchant = if (matchedP2PRule.merchantOverride.isNotBlank()) matchedP2PRule.merchantOverride else notification.merchant
                            repository.incrementP2PMatchCount(matchedP2PRule.id)
                            Log.d("FinFlowNotification", "Applied P2P learned rule for '$p2pContact': cat=$finalCategoryId, merchant='$finalMerchant'")
                        } else {
                            val classRes = CategoryClassifier.classifyWithSubcategories(
                                notification.merchant,
                                notification.rawText,
                                notification.type,
                                currentCats,
                                currentSubs,
                                currentTxs
                            )
                            finalCategoryId = classRes.categoryId ?: notification.suggestedCategoryId
                            finalSubcategoryId = classRes.subcategoryId
                            finalMerchant = notification.merchant
                        }

                        val newTx = Transaction(
                            accountId = targetAccount.id,
                            amount = notification.amount,
                            currency = notification.currency,
                            type = notification.type,
                            categoryId = finalCategoryId,
                            subcategoryId = finalSubcategoryId,
                            merchant = finalMerchant,
                            timestamp = notification.timestamp,
                            note = "Auto-captured from ${notification.bankBrand.displayName}",
                            tags = listOf(notification.bankBrand.name.lowercase(), "auto_captured"),
                            isAutoCaptured = true,
                            rawNotificationText = notification.rawText
                        )
                        val insertedId = repository.insertTransaction(newTx)
                        Log.d("FinFlowNotification", "Auto-recorded transaction id=$insertedId for ${notification.bankBrand.displayName}, amount=${notification.amount}")

                        // Feature 10: Virtual Smart Round-Up calculation
                        val profile = userProfileManager.profileFlow.value
                        if (profile.enableSmartRoundUp && notification.type == com.example.domain.model.TransactionType.EXPENSE) {
                            val step = profile.roundUpStep.coerceAtLeast(10)
                            val remainder = notification.amount % step
                            val delta = if (remainder > 0.01) step - remainder else 0.0
                            if (delta > 0.0) {
                                userProfileManager.addVirtualRoundUpSaved(delta)
                                Log.d("FinFlowNotification", "Smart Round-Up added virtual savings: +$delta (step=$step)")
                            }
                        }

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

                        // Feature 1: Predict top 2 categories for quick notification actions
                        val candidateCategories = CategoryClassifier.predictTopCategories(
                            merchant = notification.merchant,
                            rawDetails = notification.rawText,
                            type = notification.type,
                            availableCategories = currentCats,
                            limit = 2
                        )

                        // Post local user notification with sound/vibration & quick action buttons
                        NotificationHelper.showTransactionCapturedNotification(
                            context = this@FinOfflineApp,
                            tx = newTx.copy(id = insertedId),
                            bankBrand = notification.bankBrand,
                            calibratedBalance = calibratedBalance,
                            candidateCategories = candidateCategories,
                            p2pContactName = p2pContact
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
