package com.example

import android.app.Application
import android.util.Log
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationBus
import com.example.data.notification.FinFlowForegroundService
import com.example.data.notification.NotificationHelper
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Transaction
import com.example.domain.parser.CategoryClassifier
import com.example.domain.rules.SmartRulesEngine
import com.example.widget.DailyBudgetGlanceWidget
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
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
            database.impulseCooldownDao(),
            database.smartRuleDao(),
            database.balanceHistoryDao()
        )
    }

    val userProfileManager by lazy {
        com.example.data.local.UserProfileManager(
            context = this,
            userSettingsDao = database.userSettingsDao(),
            coroutineScope = applicationScope
        )
    }

    val llmEngine: com.example.domain.ai.LocalLlmEngine by lazy {
        com.example.data.ai.MediaPipeLlmEngine(this)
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

        // Refresh Glance home screen widget whenever transactions or budgets change
        applicationScope.launch {
            combine(repository.allTransactions, repository.allBudgets) { _, _ -> }
                .drop(1)
                .conflate()
                .collect {
                    try {
                        DailyBudgetGlanceWidget.refreshAll(this@FinOfflineApp)
                    } catch (e: Throwable) {
                        Log.e("FinFlowApp", "Failed to refresh DailyBudgetGlanceWidget", e)
                    }
                }
        }

        // Auto-reconcile existing transactions whose bank tag doesn't match their assigned account
        applicationScope.launch {
            try {
                val allTx = repository.getAllTransactionsSync()
                val allAcc = repository.allAccounts.first().toMutableList()
                val tagToBrand = mapOf(
                    "kaspi" to BankBrand.KASPI,
                    "halyk" to BankBrand.HALYK,
                    "freedom" to BankBrand.FREEDOM,
                    "forte" to BankBrand.FORTE,
                    "bcc" to BankBrand.BCC,
                    "jusan" to BankBrand.JUSAN,
                    "bereke" to BankBrand.BEREKE,
                    "eubank" to BankBrand.EUBANK,
                    "hcb" to BankBrand.HCB,
                    "simply" to BankBrand.SIMPLY
                )

                for (tx in allTx) {
                    val matchingBrandEntry = tagToBrand.entries.firstOrNull { (tagKey, _) ->
                        tx.tags.any { it.equals(tagKey, ignoreCase = true) || it.equals("#$tagKey", ignoreCase = true) }
                    }
                    if (matchingBrandEntry != null) {
                        val expectedBrand = matchingBrandEntry.value
                        val currentAcc = allAcc.firstOrNull { it.id == tx.accountId }
                        if (currentAcc == null || currentAcc.bankBrand != expectedBrand) {
                            var brandAcc = allAcc.firstOrNull { it.bankBrand == expectedBrand }
                            if (brandAcc == null) {
                                val newAcc = Account(
                                    name = expectedBrand.displayName,
                                    type = AccountType.DEBIT_CARD,
                                    balance = 0.0,
                                    currency = tx.currency.ifEmpty { "KZT" },
                                    bankBrand = expectedBrand,
                                    colorHex = expectedBrand.defaultColorHex
                                )
                                val insertedId = repository.insertAccount(newAcc)
                                brandAcc = newAcc.copy(id = insertedId)
                                allAcc.add(brandAcc)
                            }
                            if (tx.accountId != brandAcc.id) {
                                repository.updateTransaction(tx.copy(accountId = brandAcc.id))
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("FinFlowApp", "Failed to auto-reconcile bank accounts for transactions", e)
            }
        }

        // Background listener to auto-record transactions from live bank notifications
        applicationScope.launch {
            BankNotificationBus.incomingNotifications.collect { notification ->
                try {
                    val enabledRules = repository.getEnabledSmartRulesSync()
                    val ruleResult = SmartRulesEngine.evaluate(notification, enabledRules)
                    for (ruleId in ruleResult.matchedRuleIds) {
                        repository.incrementSmartRuleMatchCount(ruleId)
                    }
                    if (ruleResult.isBlocked) {
                        Log.d("FinFlowNotification", "Notification blocked by SmartRulesEngine (rules=${ruleResult.matchedRuleIds})")
                        return@collect
                    }

                    val accounts = repository.allAccounts.first()
                    // 1. Try to find existing account with matching bankBrand and matching card digits
                    var targetAccount = if (notification.cardLastFour != null) {
                        accounts.firstOrNull { acc ->
                            acc.bankBrand == notification.bankBrand && acc.lastFourDigits == notification.cardLastFour
                        }
                    } else null

                    // 2. Try to find existing account with matching bankBrand
                    if (targetAccount == null) {
                        targetAccount = accounts.firstOrNull { it.bankBrand == notification.bankBrand }
                    }

                    // 3. Try to find existing account by matching bank name / aliases in account name
                    if (targetAccount == null) {
                        val brandDisplayName = notification.bankBrand.displayName.lowercase()
                        val brandName = notification.bankBrand.name.lowercase()
                        targetAccount = accounts.firstOrNull { acc ->
                            val accNameLower = acc.name.lowercase()
                            accNameLower.contains(brandDisplayName) ||
                                    accNameLower.contains(brandName) ||
                                    when (notification.bankBrand) {
                                        BankBrand.KASPI -> accNameLower.contains("kaspi") || accNameLower.contains("каспи")
                                        BankBrand.HALYK -> accNameLower.contains("halyk") || accNameLower.contains("халык") || accNameLower.contains("народный")
                                        BankBrand.FREEDOM -> accNameLower.contains("freedom") || accNameLower.contains("фридом")
                                        BankBrand.FORTE -> accNameLower.contains("forte") || accNameLower.contains("форте")
                                        BankBrand.BEREKE -> accNameLower.contains("bereke") || accNameLower.contains("береке")
                                        BankBrand.BCC -> accNameLower.contains("bcc") || accNameLower.contains("бцк") || accNameLower.contains("центркредит") || accNameLower.contains("centercredit")
                                        BankBrand.JUSAN -> accNameLower.contains("jusan") || accNameLower.contains("жусан")
                                        BankBrand.EUBANK -> accNameLower.contains("eubank") || accNameLower.contains("евразий") || accNameLower.contains("smartbank")
                                        BankBrand.HCB -> accNameLower.contains("home credit") || accNameLower.contains("хоум") || accNameLower.contains("homecredit")
                                        BankBrand.SIMPLY -> accNameLower.contains("simply") || accNameLower.contains("симпл")
                                        else -> false
                                    }
                        }
                        if (targetAccount != null && targetAccount.bankBrand == BankBrand.OTHER) {
                            val updated = targetAccount.copy(bankBrand = notification.bankBrand, colorHex = notification.bankBrand.defaultColorHex)
                            repository.updateAccount(updated)
                            targetAccount = updated
                        }
                    }

                    // 4. If account doesn't exist for this bank brand (and not OTHER/CASH), auto-create it!
                    var autoCreatedWithBalance = false
                    if (targetAccount == null && notification.bankBrand != BankBrand.OTHER && notification.bankBrand != BankBrand.CASH) {
                        val newAccount = Account(
                            name = notification.bankBrand.displayName,
                            type = AccountType.DEBIT_CARD,
                            balance = notification.accountBalance ?: 0.0,
                            currency = notification.currency,
                            bankBrand = notification.bankBrand,
                            colorHex = notification.bankBrand.defaultColorHex,
                            lastFourDigits = notification.cardLastFour
                        )
                        val insertedId = repository.insertAccount(newAccount)
                        targetAccount = newAccount.copy(id = insertedId)
                        if (notification.accountBalance != null) {
                            repository.recordBalanceSnapshot(
                                accountId = insertedId,
                                balance = notification.accountBalance,
                                currency = notification.currency,
                                source = "notification",
                                timestamp = notification.timestamp
                            )
                            lastCalibratedTimestamps[insertedId] = notification.timestamp
                            autoCreatedWithBalance = true
                        }
                        Log.d("FinFlowNotification", "Auto-created account '${newAccount.name}' for brand ${notification.bankBrand}")
                    }

                    // 5. Fallback if still null
                    if (targetAccount == null) {
                        targetAccount = accounts.firstOrNull()
                    }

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

                            val atmDefaultCategoryId = currentCats.find {
                                it.name.contains("Перевод", ignoreCase = true) || it.name.contains("Финансы", ignoreCase = true)
                            }?.id ?: 9L
                            val atmCategoryId = ruleResult.overrideCategoryId ?: atmDefaultCategoryId
                            val atmSubcategoryId = if (ruleResult.overrideCategoryId != null) ruleResult.overrideSubcategoryId else null
                            val atmBaseNote = "Авто-перевод в буфер наличных"
                            val atmNote = if (ruleResult.appendedNotes.isNotEmpty()) {
                                "$atmBaseNote | ${ruleResult.appendedNotes.joinToString("; ")}"
                            } else {
                                atmBaseNote
                            }

                            val transferTx = Transaction(
                                accountId = targetAccount.id,
                                toAccountId = cashAccount?.id,
                                amount = notification.amount,
                                currency = notification.currency,
                                type = com.example.domain.model.TransactionType.TRANSFER,
                                categoryId = atmCategoryId,
                                subcategoryId = atmSubcategoryId,
                                merchant = "Снятие наличных в банкомате",
                                timestamp = notification.timestamp,
                                note = atmNote,
                                tags = listOf("cash_buffer", "atm", notification.bankBrand.name.lowercase(), "auto_captured"),
                                isAutoCaptured = true,
                                rawNotificationText = notification.rawText
                            )
                            val insertedId = repository.insertTransaction(transferTx)
                            Log.d("FinFlowNotification", "ATM cash withdrawal diverted to 'Наличные в кармане', txId=$insertedId")

                            val atmBalance = notification.accountBalance
                            if (atmBalance != null && targetAccount.type != AccountType.CREDIT_CARD) {
                                if (autoCreatedWithBalance) {
                                    repository.setAccountBalance(targetAccount.id, atmBalance)
                                } else {
                                    val lastTimestamp = lastCalibratedTimestamps[targetAccount.id] ?: 0L
                                    if (notification.timestamp >= lastTimestamp) {
                                        repository.setAccountBalance(targetAccount.id, atmBalance)
                                        repository.recordBalanceSnapshot(
                                            accountId = targetAccount.id,
                                            balance = atmBalance,
                                            currency = notification.currency,
                                            source = "notification",
                                            timestamp = notification.timestamp
                                        )
                                        lastCalibratedTimestamps[targetAccount.id] = notification.timestamp
                                    }
                                }
                            }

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

                        val classifiedCategoryId: Long
                        val classifiedSubcategoryId: Long?
                        val finalMerchant: String

                        if (matchedP2PRule != null) {
                            classifiedCategoryId = matchedP2PRule.categoryId
                            classifiedSubcategoryId = matchedP2PRule.subcategoryId
                            finalMerchant = if (matchedP2PRule.merchantOverride.isNotBlank()) matchedP2PRule.merchantOverride else notification.merchant
                            if (ruleResult.overrideCategoryId == null) {
                                repository.incrementP2PMatchCount(matchedP2PRule.id)
                            }
                            Log.d("FinFlowNotification", "Applied P2P learned rule for '$p2pContact': cat=$classifiedCategoryId, merchant='$finalMerchant'")
                        } else {
                            val classRes = CategoryClassifier.classifyWithSubcategories(
                                notification.merchant,
                                notification.rawText,
                                notification.type,
                                currentCats,
                                currentSubs,
                                currentTxs
                            )
                            classifiedCategoryId = classRes.categoryId ?: notification.suggestedCategoryId
                            classifiedSubcategoryId = classRes.subcategoryId
                            finalMerchant = notification.merchant
                        }

                        val finalCategoryId = ruleResult.overrideCategoryId ?: classifiedCategoryId
                        val finalSubcategoryId = if (ruleResult.overrideCategoryId != null) {
                            ruleResult.overrideSubcategoryId
                        } else {
                            classifiedSubcategoryId
                        }
                        val baseNote = "Auto-captured from ${notification.bankBrand.displayName}"
                        val finalNote = if (ruleResult.appendedNotes.isNotEmpty()) {
                            "$baseNote | ${ruleResult.appendedNotes.joinToString("; ")}"
                        } else {
                            baseNote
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
                            note = finalNote,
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
                                if (autoCreatedWithBalance) {
                                    repository.setAccountBalance(targetAccount.id, notificationBalance)
                                    calibratedBalance = notificationBalance
                                } else {
                                    // 2. Guard against out-of-order / delayed pushes
                                    val lastTimestamp = lastCalibratedTimestamps[targetAccount.id] ?: 0L
                                    if (notification.timestamp >= lastTimestamp) {
                                        repository.setAccountBalance(targetAccount.id, notificationBalance)
                                        repository.recordBalanceSnapshot(
                                            accountId = targetAccount.id,
                                            balance = notificationBalance,
                                            currency = notification.currency,
                                            source = "notification",
                                            timestamp = notification.timestamp
                                        )
                                        lastCalibratedTimestamps[targetAccount.id] = notification.timestamp
                                        calibratedBalance = notificationBalance
                                        Log.d("FinFlowNotification", "Calibrated account '${targetAccount.name}' balance to $notificationBalance ${targetAccount.currency}")
                                    } else {
                                        Log.d("FinFlowNotification", "Skipped balance calibration for '${targetAccount.name}': push timestamp ${notification.timestamp} is older than last calibrated $lastTimestamp")
                                    }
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
