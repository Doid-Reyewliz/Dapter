package app.dapter.finance.domain.usecase

import android.util.Log
import app.dapter.finance.core.domain.deduplication.DeduplicationCandidate
import app.dapter.finance.core.domain.deduplication.TransactionChannel
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.core.domain.deduplication.toDeduplicationSnapshot
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.notification.ParsedNotificationResult
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.heuristics.CashbackAutoGrouper
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Outcome of processing a live or simulated bank notification through [BankNotificationIngestionUseCase].
 */
sealed class NotificationIngestionOutcome {
    data class Recorded(
        val transaction: Transaction,
        val calibratedBalance: Double?,
        val candidateCategories: List<Category>,
        val p2pContactName: String?
    ) : NotificationIngestionOutcome()

    data class CashWithdrawalRecorded(
        val transaction: Transaction,
        val cashBalance: Double
    ) : NotificationIngestionOutcome()

    data object SkippedTombstone : NotificationIngestionOutcome()

    data class SkippedDuplicate(
        val enrichedAccountBalance: Double? = null
    ) : NotificationIngestionOutcome()

    data object SkippedNoAccount : NotificationIngestionOutcome()
}

/**
 * Dedicated, thread-safe ingestion pipeline for live bank push notifications and simulated pushes.
 *
 * Responsibilities:
 * - Serializes concurrent pushes via a [Mutex] to eliminate duplicate race windows.
 * - Enforces cross-channel deduplication and user-deleted tombstone suppression via [TransactionDeduplicator].
 * - Resolves or auto-creates matching Kazakhstan bank accounts (by brand + cardLastFour -> brand -> aliases).
 * - Handles ATM cash buffer diversion, P2P learned rules, Smart Round-Up, and out-of-order balance calibration.
 */
class BankNotificationIngestionUseCase(
    private val repository: FinanceRepository,
    private val userProfileManager: UserProfileManager? = null,
    private val deduplicator: TransactionDeduplicator = TransactionDeduplicator(),
    private val onTransactionCaptured: ((Transaction, ParsedNotificationResult, Double?, List<Category>, String?) -> Unit)? = null,
    private val onCashWithdrawalCaptured: ((Double, String, BankBrand, Double) -> Unit)? = null,
    private val onDataMutated: (() -> Unit)? = null,
    private val budgetAlertEvaluator: BudgetAndAnomalyAlertEvaluator? = null,
    private val exchangeRatesProvider: () -> Map<String, Double> = {
        app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES
    },
    private val onSmartAlertsTriggered: ((List<SmartFinanceAlert>) -> Unit)? = null
) {
    private val ingestionMutex = Mutex()
    private val lastCalibratedTimestamps = ConcurrentHashMap<Long, Long>()

    suspend fun ingest(notification: ParsedNotificationResult): NotificationIngestionOutcome =
        ingestionMutex.withLock {
            // 1. Tombstone check: never re-capture a transaction the user explicitly deleted
            if (deduplicator.isDeletedTombstone(
                    amount = notification.amount,
                    merchant = notification.merchant,
                    timestampMillis = notification.timestamp
                )
            ) {
                Log.d(TAG, "Skipped notification suppressed by tombstone: ${notification.merchant} ${notification.amount}")
                return@withLock NotificationIngestionOutcome.SkippedTombstone
            }

            val accounts = repository.allAccounts.first()
            val targetAccount = resolveOrCreateAccount(accounts, notification)
                ?: run {
                    Log.w(TAG, "No matching account found for bank ${notification.bankBrand}")
                    return@withLock NotificationIngestionOutcome.SkippedNoAccount
                }

            val currentTxs = repository.getAllTransactionsSync()

            // 2. Cross-channel & repeat-push deduplication via TransactionDeduplicator
            val recentWindowStart = notification.timestamp - RECENT_DEDUP_LOOKBACK_MS
            val recentWindowEnd = notification.timestamp + RECENT_DEDUP_LOOKBACK_MS
            val accountById = accounts.associateBy { it.id }
            val existingSnapshots = currentTxs
                .asSequence()
                .filter { it.timestamp in recentWindowStart..recentWindowEnd }
                .map { tx ->
                    tx.toDeduplicationSnapshot(
                        cardLastFour = accountById[tx.accountId]?.lastFourDigits,
                        channel = if (tx.isAutoCaptured) TransactionChannel.PUSH else TransactionChannel.MANUAL
                    )
                }
                .toList()

            val candidate = DeduplicationCandidate(
                amount = notification.amount,
                currency = notification.currency,
                merchant = if (notification.isAtmWithdrawal) "Снятие наличных в банкомате" else notification.merchant,
                timestampMillis = notification.timestamp,
                type = if (notification.isAtmWithdrawal) TransactionType.TRANSFER else notification.type,
                accountId = targetAccount.id,
                cardLastFour = notification.cardLastFour,
                balanceAfter = notification.accountBalance,
                channel = TransactionChannel.PUSH,
                rawText = notification.rawText,
                suggestedCategoryId = notification.suggestedCategoryId
            )

            val dedupResult = deduplicator.deduplicateAndFilter(
                candidates = listOf(candidate),
                existingTransactions = existingSnapshots
            )
            if (dedupResult.skippedAsDeletedTombstone.isNotEmpty()) {
                return@withLock NotificationIngestionOutcome.SkippedTombstone
            }
            if (dedupResult.skippedAsDuplicate.isNotEmpty()) {
                val enrichedBalance = dedupResult.balanceEnrichments.firstOrNull()?.newBalanceAfter
                    ?: notification.accountBalance
                val calibrated = maybeCalibrateBalance(targetAccount, enrichedBalance, notification.timestamp)
                if (calibrated != null) {
                    onDataMutated?.invoke()
                }
                Log.d(TAG, "Skipped duplicate bank notification: ${notification.merchant} (${notification.amount} ${notification.currency})")
                return@withLock NotificationIngestionOutcome.SkippedDuplicate(calibrated)
            }

            val currentCats = repository.getAllCategoriesSync()
            val currentSubs = repository.getAllSubcategoriesSync()

            // 3. ATM Withdrawal -> Virtual Cash Buffer Transfer
            if (notification.isAtmWithdrawal) {
                var cashAccount = accounts.find {
                    it.type == AccountType.CASH || it.name.contains("Наличные", ignoreCase = true)
                }
                if (cashAccount == null) {
                    val cashAccId = repository.insertAccount(
                        Account(
                            name = "Наличные в кармане",
                            type = AccountType.CASH,
                            balance = 0.0,
                            currency = notification.currency,
                            bankBrand = BankBrand.CASH,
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
                    type = TransactionType.TRANSFER,
                    categoryId = currentCats.find {
                        it.name.contains("Перевод", ignoreCase = true) ||
                            it.name.contains("Финансы", ignoreCase = true)
                    }?.id ?: 9L,
                    merchant = "Снятие наличных в банкомате",
                    timestamp = notification.timestamp,
                    note = "auto captured",
                    tags = listOf("cash_buffer", "atm"),
                    isAutoCaptured = true,
                    rawNotificationText = notification.rawText
                )
                val insertedId = repository.insertTransaction(transferTx)
                maybeCalibrateBalance(targetAccount, notification.accountBalance, notification.timestamp)
                val updatedCashAcc = cashAccount?.id?.let { repository.getAccountById(it) }
                val cashBalance = updatedCashAcc?.balance ?: notification.amount

                onCashWithdrawalCaptured?.invoke(
                    notification.amount,
                    notification.currency,
                    notification.bankBrand,
                    cashBalance
                )
                onDataMutated?.invoke()
                return@withLock NotificationIngestionOutcome.CashWithdrawalRecorded(
                    transaction = transferTx.copy(id = insertedId),
                    cashBalance = cashBalance
                )
            }

            // 4. P2P Contact or Learned Merchant Rule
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
                finalMerchant = if (matchedP2PRule.merchantOverride.isNotBlank()) {
                    matchedP2PRule.merchantOverride
                } else {
                    notification.merchant
                }
                repository.incrementP2PMatchCount(matchedP2PRule.id)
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
            val persistedTx = newTx.copy(id = insertedId)

            // 4b. Auto-group primary expense + cashback by timestamp proximity and merchant text
            runCatching {
                val rates = exchangeRatesProvider()
                if (CashbackAutoGrouper.isCashbackTransaction(persistedTx)) {
                    val parentExpense = CashbackAutoGrouper.findMatchingParentExpense(
                        cashbackTx = persistedTx,
                        candidates = currentTxs,
                        exchangeRates = rates
                    )
                    if (parentExpense != null) {
                        repository.groupTransactions(parentExpense.id, listOf(persistedTx.id))
                        Log.d(TAG, "Auto-grouped cashback #${persistedTx.id} under expense #${parentExpense.id} (${parentExpense.merchant})")
                    }
                } else if (persistedTx.type == TransactionType.EXPENSE) {
                    val waitingCashback = CashbackAutoGrouper.findMatchingCashbackChild(
                        expenseTx = persistedTx,
                        candidates = currentTxs,
                        exchangeRates = rates
                    )
                    if (waitingCashback != null) {
                        repository.groupTransactions(persistedTx.id, listOf(waitingCashback.id))
                        Log.d(TAG, "Auto-grouped prior cashback #${waitingCashback.id} under expense #${persistedTx.id}")
                    }
                }
            }

            // 5. Smart Round-Up virtual savings
            val profile = userProfileManager?.profileFlow?.value
            if (profile != null && profile.enableSmartRoundUp && notification.type == TransactionType.EXPENSE) {
                val step = profile.roundUpStep.coerceAtLeast(10)
                val remainder = notification.amount % step
                val delta = if (remainder > 0.01) step - remainder else 0.0
                if (delta > 0.0) {
                    userProfileManager.addVirtualRoundUpSaved(delta)
                }
            }

            // 6. Out-of-order guarded balance calibration
            val calibratedBalance = maybeCalibrateBalance(targetAccount, notification.accountBalance, notification.timestamp)

            // 7. Top-2 candidate categories for notification quick-action buttons
            val candidateCategories = CategoryClassifier.predictTopCategories(
                merchant = notification.merchant,
                rawDetails = notification.rawText,
                type = notification.type,
                availableCategories = currentCats,
                limit = 2
            )

            onTransactionCaptured?.invoke(
                persistedTx,
                notification,
                calibratedBalance,
                candidateCategories,
                p2pContact
            )

            // 8. Smart background budget (80%/100%) & behavioral anomaly alerts
            val evaluator = budgetAlertEvaluator
            if (evaluator != null && persistedTx.type == TransactionType.EXPENSE) {
                runCatching {
                    val budgets = repository.getAllBudgetsSync()
                    val recurring = repository.getAllRecurringRulesSync()
                    val alerts = evaluator.evaluate(
                        newTransaction = persistedTx,
                        allTransactions = currentTxs + persistedTx,
                        budgets = budgets,
                        categories = currentCats,
                        recurringRules = recurring,
                        exchangeRates = exchangeRatesProvider()
                    )
                    if (alerts.isNotEmpty()) {
                        onSmartAlertsTriggered?.invoke(alerts)
                    }
                }
            }

            onDataMutated?.invoke()

            NotificationIngestionOutcome.Recorded(
                transaction = persistedTx,
                calibratedBalance = calibratedBalance,
                candidateCategories = candidateCategories,
                p2pContactName = p2pContact
            )
        }

    private suspend fun resolveOrCreateAccount(
        accounts: List<Account>,
        notification: ParsedNotificationResult
    ): Account? {
        // 1. Exact bankBrand + cardLastFour
        if (notification.cardLastFour != null) {
            accounts.firstOrNull { acc ->
                acc.bankBrand == notification.bankBrand && acc.lastFourDigits == notification.cardLastFour
            }?.let { return it }
        }

        // 2. Exact bankBrand
        accounts.firstOrNull { it.bankBrand == notification.bankBrand }?.let { return it }

        // 3. Name / alias match
        val brandDisplayName = notification.bankBrand.displayName.lowercase()
        val brandName = notification.bankBrand.name.lowercase()
        val aliasMatch = accounts.firstOrNull { acc ->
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
        if (aliasMatch != null) {
            return if (aliasMatch.bankBrand == BankBrand.OTHER) {
                val updated = aliasMatch.copy(
                    bankBrand = notification.bankBrand,
                    colorHex = notification.bankBrand.defaultColorHex
                )
                repository.updateAccount(updated)
                updated
            } else {
                aliasMatch
            }
        }

        // 4. Auto-create account for recognized bank brand
        if (notification.bankBrand != BankBrand.OTHER && notification.bankBrand != BankBrand.CASH) {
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
            return newAccount.copy(id = insertedId)
        }

        // 5. Fallback
        return accounts.firstOrNull()
    }

    private suspend fun maybeCalibrateBalance(
        targetAccount: Account,
        notificationBalance: Double?,
        timestamp: Long
    ): Double? {
        if (notificationBalance == null) return null
        if (targetAccount.type == AccountType.CREDIT_CARD) return null
        val lastTimestamp = lastCalibratedTimestamps[targetAccount.id] ?: 0L
        if (timestamp < lastTimestamp) return null
        repository.setAccountBalance(targetAccount.id, notificationBalance)
        lastCalibratedTimestamps[targetAccount.id] = timestamp
        return notificationBalance
    }

    companion object {
        private const val TAG = "BankNotifIngestion"
        private const val RECENT_DEDUP_LOOKBACK_MS = 30L * 60_000L
    }
}
