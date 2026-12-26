package app.dapter.finance

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.notification.BankNotificationBus
import app.dapter.finance.data.notification.FinFlowForegroundService
import app.dapter.finance.data.notification.NotificationHelper
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.parser.CategoryClassifier
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class DapterApp : Application(), ImageLoaderFactory {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            // All app images (user avatar) are local files; disable Coil's 250 MB default disk cache
            .diskCache(null)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.08)
                    .build()
            }
            .build()

    // Injected singletons from Koin — single source of truth
    val database: FinDatabase by inject()
    val repository: FinanceRepository by inject()
    val userProfileManager: app.dapter.finance.data.local.UserProfileManager by inject()

    private val lastCalibratedTimestamps = ConcurrentHashMap<Long, Long>()

    override fun onCreate() {
        super.onCreate()

        // Initialize Koin Dependency Injection
        if (org.koin.core.context.GlobalContext.getOrNull() == null) {
            startKoin {
                androidLogger(Level.ERROR)
                androidContext(this@DapterApp)
                modules(app.dapter.finance.di.appModule)
            }
        }

        // Create notification channels for banking integration & foreground service
        NotificationHelper.createNotificationChannels(this)

        // Offload heavy cold-start initialization (FGS check, PDFBox assets, WorkManager, avatar compaction) off the main thread
        applicationScope.launch(Dispatchers.IO) {
            try {
                // Clean up legacy pre-rebrand SharedPreferences once migrated by FinFlowForegroundService
                if (FinFlowForegroundService.isEnabled(this@DapterApp)) {
                    FinFlowForegroundService.start(this@DapterApp)
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    deleteSharedPreferences("finflow_bank_sync")
                }
            } catch (_: Throwable) {}
            try {
                userProfileManager.compactExistingAvatarIfNeeded()
            } catch (_: Throwable) {}

            try {
                com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)
            } catch (_: Throwable) {
                // Ignored if running in non-Android environment
            }

            try {
                app.dapter.finance.data.worker.RecurringPaymentWorker.schedulePeriodicWork(this@DapterApp)
            } catch (e: Throwable) {
                Log.e("DapterApp", "Failed to schedule RecurringPaymentWorker", e)
            }

            try {
                app.dapter.finance.data.worker.EncryptedBackupWorker.schedulePeriodicWork(this@DapterApp)
            } catch (e: Throwable) {
                Log.e("DapterApp", "Failed to schedule EncryptedBackupWorker", e)
            }
        }

        // Auto-reconcile existing transactions whose bank tag doesn't match their assigned account
        applicationScope.launch {
            try {
                val allTx = repository.getAllTransactionsSync()
                val allAcc = repository.allAccounts.first().toMutableList()
                val defaultBankNamesToClean = setOf(
                    "kaspi bank", "halyk bank", "freedom bank", "forte bank", "fortebank",
                    "bereke bank", "jusan bank", "eurasian bank", "home credit bank",
                    "банк центркредит", "other bank"
                )
                allAcc.forEachIndexed { idx, acc ->
                    if (acc.name.trim().lowercase() in defaultBankNamesToClean) {
                        val cleaned = app.dapter.finance.domain.model.stripDefaultBankWord(acc.name)
                        if (cleaned != acc.name) {
                            val updatedAcc = acc.copy(name = cleaned)
                            repository.updateAccount(updatedAcc)
                            allAcc[idx] = updatedAcc
                        }
                    }
                }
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
                Log.e("DapterApp", "Failed to auto-reconcile bank accounts for transactions", e)
            }
        }

        // Background listener to auto-record transactions from live bank notifications
        applicationScope.launch {
            BankNotificationBus.incomingNotifications.collect { notification ->
                try {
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
                        Log.d("DapterNotification", "Auto-created account '${newAccount.name}' for brand ${notification.bankBrand}")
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
                                    app.dapter.finance.domain.model.Account(
                                        name = "Наличные в кармане",
                                        type = AccountType.CASH,
                                        balance = 0.0,
                                        currency = notification.currency,
                                        bankBrand = app.dapter.finance.domain.model.BankBrand.OTHER,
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
                                type = app.dapter.finance.domain.model.TransactionType.TRANSFER,
                                categoryId = currentCats.find { it.name.contains("Перевод", ignoreCase = true) || it.name.contains("Финансы", ignoreCase = true) }?.id ?: 9L,
                                merchant = "Снятие наличных в банкомате",
                                timestamp = notification.timestamp,
                                note = "auto captured",
                                tags = listOf("cash_buffer", "atm"),
                                isAutoCaptured = true,
                                rawNotificationText = notification.rawText
                            )
                            val insertedId = repository.insertTransaction(transferTx)
                            Log.d("DapterNotification", "ATM cash withdrawal diverted to 'Наличные в кармане', txId=$insertedId")

                            val updatedCashAcc = cashAccount?.id?.let { repository.getAccountById(it) }
                            NotificationHelper.showCashWithdrawalCapturedNotification(
                                context = this@DapterApp,
                                amount = notification.amount,
                                currency = notification.currency,
                                bankBrand = notification.bankBrand,
                                cashBalance = updatedCashAcc?.balance ?: notification.amount
                            )
                            return@collect
                        }

                        // Feature 8: Check P2P Contact or Learned Merchant Rule
                        val p2pContact = notification.p2pContactName
                        val matchedP2PRule = if (!p2pContact.isNullOrBlank()) {
                            repository.findP2PRuleForContact(p2pContact)
                        } else if (notification.merchant.isNotBlank()) {
                            repository.findP2PRuleForContact(notification.merchant)
                        } else null

                        val finalCategoryId: Long
                        val finalSubcategoryId: Long?
                        val finalMerchant: String

                        if (matchedP2PRule != null) {
                            finalCategoryId = matchedP2PRule.categoryId
                            finalSubcategoryId = matchedP2PRule.subcategoryId
                            finalMerchant = if (matchedP2PRule.merchantOverride.isNotBlank()) matchedP2PRule.merchantOverride else notification.merchant
                            repository.incrementP2PMatchCount(matchedP2PRule.id)
                            Log.d("DapterNotification", "Applied P2P learned rule for '$p2pContact': cat=$finalCategoryId, merchant='$finalMerchant'")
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
                            note = "auto captured",
                            tags = emptyList(),
                            isAutoCaptured = true,
                            rawNotificationText = notification.rawText
                        )
                        val insertedId = repository.insertTransaction(newTx)
                        Log.d("DapterNotification", "Auto-recorded transaction id=$insertedId for ${notification.bankBrand.displayName}, amount=${notification.amount}")

                        // Feature 10: Virtual Smart Round-Up calculation
                        val profile = userProfileManager.profileFlow.value
                        if (profile.enableSmartRoundUp && notification.type == app.dapter.finance.domain.model.TransactionType.EXPENSE) {
                            val step = profile.roundUpStep.coerceAtLeast(10)
                            val remainder = notification.amount % step
                            val delta = if (remainder > 0.01) step - remainder else 0.0
                            if (delta > 0.0) {
                                userProfileManager.addVirtualRoundUpSaved(delta)
                                Log.d("DapterNotification", "Smart Round-Up added virtual savings: +$delta (step=$step)")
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
                                    Log.d("DapterNotification", "Calibrated account '${targetAccount.name}' balance to $notificationBalance ${targetAccount.currency}")
                                } else {
                                    Log.d("DapterNotification", "Skipped balance calibration for '${targetAccount.name}': push timestamp ${notification.timestamp} is older than last calibrated $lastTimestamp")
                                }
                            } else {
                                Log.d("DapterNotification", "Skipped balance calibration for credit card '${targetAccount.name}'")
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
                            context = this@DapterApp,
                            tx = newTx.copy(id = insertedId),
                            bankBrand = notification.bankBrand,
                            calibratedBalance = calibratedBalance,
                            candidateCategories = candidateCategories,
                            p2pContactName = p2pContact
                        )
                    } else {
                        Log.w("DapterNotification", "No matching account found for bank ${notification.bankBrand}")
                    }
                } catch (e: Exception) {
                    Log.e("DapterNotification", "Error auto-recording notification transaction", e)
                }
            }
        }
    }
}
