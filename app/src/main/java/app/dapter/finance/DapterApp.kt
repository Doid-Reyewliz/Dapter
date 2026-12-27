package app.dapter.finance

import android.app.Application
import android.content.Context
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.notification.BankNotificationBus
import app.dapter.finance.data.notification.FinFlowForegroundService
import app.dapter.finance.data.notification.NotificationHelper
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.usecase.BankNotificationIngestionUseCase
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
    val transactionDeduplicator: TransactionDeduplicator by inject()
    val notificationIngestionUseCase: BankNotificationIngestionUseCase by inject()

    fun refreshAllWidgets() {
        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                app.dapter.finance.presentation.widget.SafeToSpendGlanceWidget.updateAllWidgets(applicationContext)
            }
            runCatching {
                app.dapter.finance.presentation.widget.DapyMascotGlanceWidget.updateAllWidgets(applicationContext)
            }
        }
    }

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

        // Keep user-defined CustomRuleEngine rules synced 24/7 even when MainActivity/MainViewModel is closed
        CustomRuleEngine.onRuleMatchedListener = { rule ->
            applicationScope.launch(Dispatchers.IO) {
                runCatching { repository.incrementRuleMatchCount(rule.id) }
            }
        }
        applicationScope.launch(Dispatchers.IO) {
            try {
                repository.activeRules.collect { rules ->
                    CustomRuleEngine.setActiveRules(rules)
                }
            } catch (e: Throwable) {
                Log.e("DapterApp", "Failed to observe active custom parser rules", e)
            }
        }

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

        // One-time legacy migration: reconcile pre-rebrand transactions whose bank tag doesn't match their account
        applicationScope.launch(Dispatchers.IO) {
            val migrationPrefs = getSharedPreferences(MIGRATION_PREFS_NAME, Context.MODE_PRIVATE)
            if (migrationPrefs.getBoolean(KEY_LEGACY_BANK_TAG_RECONCILE_DONE, false)) {
                return@launch
            }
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
                migrationPrefs.edit().putBoolean(KEY_LEGACY_BANK_TAG_RECONCILE_DONE, true).apply()
            } catch (e: Throwable) {
                Log.e("DapterApp", "Failed to auto-reconcile bank accounts for transactions", e)
            }
        }

        // Fallback/simulator bus listener delegating to the same deduplicated ingestion pipeline
        applicationScope.launch(Dispatchers.IO) {
            BankNotificationBus.incomingNotifications.collect { notification ->
                try {
                    notificationIngestionUseCase.ingest(notification)
                } catch (e: Exception) {
                    Log.e("DapterNotification", "Error auto-recording notification transaction", e)
                }
            }
        }
    }

    companion object {
        private const val MIGRATION_PREFS_NAME = "dapter_migrations_prefs"
        private const val KEY_LEGACY_BANK_TAG_RECONCILE_DONE = "legacy_bank_tag_reconcile_v1"
    }
}
