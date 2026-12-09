package app.dapter.finance.domain.usecase

import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType

/**
 * Persistence gateway for converting transactions to loans/debts and rolling them back.
 */
interface LoanTransactionGateway {
    suspend fun insertDebt(debt: Debt): Long
    suspend fun getDebtById(debtId: Long): Debt?
    suspend fun updateDebt(debt: Debt)
    suspend fun deleteDebtById(debtId: Long)
    suspend fun getTransactionById(txId: Long): Transaction?
    suspend fun getAllTransactions(): List<Transaction>
    suspend fun updateTransaction(tx: Transaction)
}

class RepositoryLoanTransactionGateway(
    private val repository: FinanceRepository
) : LoanTransactionGateway {
    override suspend fun insertDebt(debt: Debt): Long = repository.addDebt(debt)
    override suspend fun getDebtById(debtId: Long): Debt? = repository.getDebtById(debtId)
    override suspend fun updateDebt(debt: Debt) = repository.updateDebt(debt)
    override suspend fun deleteDebtById(debtId: Long) = repository.deleteDebtById(debtId)
    override suspend fun getTransactionById(txId: Long): Transaction? = repository.getTransactionById(txId)
    override suspend fun getAllTransactions(): List<Transaction> = repository.getAllTransactionsSync()
    override suspend fun updateTransaction(tx: Transaction) = repository.updateTransaction(tx)
}

/**
 * Lightweight in-memory gateway for fast deterministic JVM tests without Room/Android.
 */
class InMemoryLoanTransactionGateway(
    transactions: List<Transaction> = emptyList(),
    debts: List<Debt> = emptyList()
) : LoanTransactionGateway {
    private val txList = transactions.toMutableList()
    private val debtList = debts.toMutableList()
    private var nextDebtId: Long = (debts.maxOfOrNull { it.id } ?: 0L) + 1L

    override suspend fun insertDebt(debt: Debt): Long {
        val assignedId = if (debt.id > 0L) debt.id else nextDebtId++
        val stored = debt.copy(id = assignedId)
        val idx = debtList.indexOfFirst { it.id == assignedId }
        if (idx >= 0) debtList[idx] = stored else debtList.add(stored)
        return assignedId
    }

    override suspend fun getDebtById(debtId: Long): Debt? =
        debtList.firstOrNull { it.id == debtId }

    override suspend fun updateDebt(debt: Debt) {
        val idx = debtList.indexOfFirst { it.id == debt.id }
        if (idx >= 0) debtList[idx] = debt
    }

    override suspend fun deleteDebtById(debtId: Long) {
        debtList.removeAll { it.id == debtId }
    }

    override suspend fun getTransactionById(txId: Long): Transaction? =
        txList.firstOrNull { it.id == txId }

    override suspend fun getAllTransactions(): List<Transaction> = txList.toList()

    override suspend fun updateTransaction(tx: Transaction) {
        val idx = txList.indexOfFirst { it.id == tx.id }
        if (idx >= 0) txList[idx] = tx else txList.add(tx)
    }

    fun snapshotTransactions(): List<Transaction> = txList.toList()
    fun snapshotDebts(): List<Debt> = debtList.toList()
}

/**
 * Captures a reversible loan-conversion link between one or more [Transaction]s and a [Debt].
 */
data class LinkedLoanResult(
    val debt: Debt,
    val debtEntity: DebtEntity,
    val linkedTransactions: List<Transaction>,
    val previousTransactions: List<Transaction>
)

/**
 * Result of unlinking a loan conversion.
 */
data class UnlinkLoanResult(
    val unlinkedTransactions: List<Transaction>,
    val deletedDebtId: Long?,
    val updatedDebt: Debt?
)

/**
 * Converts expenses or transfers into trackable [Debt] / [DebtEntity] records (with auto-filled
 * amount, counterparty extracted from merchant, and timestamp) and supports full transactional
 * rollback via [unlinkLoan].
 */
class MarkTransactionAsLoanUseCase(
    private val gateway: LoanTransactionGateway
) {
    constructor(repository: FinanceRepository) : this(RepositoryLoanTransactionGateway(repository))

    /**
     * Converts a single expense/transfer/income [transaction] into a [Debt] record and links the
     * transaction via deterministic debt tags. Automatically rolls back the created debt if
     * updating the transaction fails.
     */
    suspend fun markAsLoan(
        transaction: Transaction,
        debtType: DebtType = defaultDebtTypeFor(transaction),
        counterpartyName: String? = null,
        dueDateMillis: Long? = null,
        note: String? = null,
        excludeFromAnalytics: Boolean = true
    ): LinkedLoanResult {
        return markTransactionsAsLoan(
            transactions = listOf(transaction),
            debtType = debtType,
            counterpartyName = counterpartyName,
            dueDateMillis = dueDateMillis,
            note = note,
            excludeFromAnalytics = excludeFromAnalytics,
            groupIntoSingleDebt = true
        ).first()
    }

    /**
     * Converts one or many selected [transactions] into [Debt] record(s).
     *
     * When [groupIntoSingleDebt] is `true`, all selected transactions are summed into a single
     * [Debt] entry (using the earliest timestamp and first/override counterparty). When `false`,
     * a separate [Debt] is created per transaction.
     */
    suspend fun markTransactionsAsLoan(
        transactions: List<Transaction>,
        debtType: DebtType = DebtType.LENT,
        counterpartyName: String? = null,
        dueDateMillis: Long? = null,
        note: String? = null,
        excludeFromAnalytics: Boolean = true,
        groupIntoSingleDebt: Boolean = false
    ): List<LinkedLoanResult> {
        require(transactions.isNotEmpty()) { "Cannot mark an empty transaction list as a loan" }

        return if (groupIntoSingleDebt) {
            listOf(
                createAndLinkSingleDebtGroup(
                    transactions = transactions,
                    debtType = debtType,
                    counterpartyName = counterpartyName,
                    dueDateMillis = dueDateMillis,
                    note = note,
                    excludeFromAnalytics = excludeFromAnalytics
                )
            )
        } else {
            val createdResults = mutableListOf<LinkedLoanResult>()
            try {
                for (tx in transactions) {
                    val txDebtType = debtType
                    createdResults.add(
                        createAndLinkSingleDebtGroup(
                            transactions = listOf(tx),
                            debtType = txDebtType,
                            counterpartyName = counterpartyName,
                            dueDateMillis = dueDateMillis,
                            note = note,
                            excludeFromAnalytics = excludeFromAnalytics
                        )
                    )
                }
                createdResults
            } catch (t: Throwable) {
                for (result in createdResults.asReversed()) {
                    runCatching { unlinkLoan(result) }
                }
                throw t
            }
        }
    }

    private suspend fun createAndLinkSingleDebtGroup(
        transactions: List<Transaction>,
        debtType: DebtType,
        counterpartyName: String?,
        dueDateMillis: Long?,
        note: String?,
        excludeFromAnalytics: Boolean
    ): LinkedLoanResult {
        val draft = buildDebtDraft(
            transactions = transactions,
            debtType = debtType,
            counterpartyName = counterpartyName,
            dueDateMillis = dueDateMillis,
            note = note
        )
        val createdDebtId = gateway.insertDebt(draft.copy(id = 0L))
        val persistedDebt = draft.copy(id = createdDebtId)
        val updatedTxs = mutableListOf<Transaction>()

        try {
            for (original in transactions) {
                val cleanTags = stripDebtTags(original.tags)
                val updatedTags = (cleanTags + listOf(
                    TAG_DEBT,
                    debtType.name.lowercase(),
                    "$TAG_DEBT_ID_PREFIX$createdDebtId"
                )).distinct()
                val updatedTx = original.copy(
                    tags = updatedTags,
                    isExcludedFromAnalytics = excludeFromAnalytics
                )
                gateway.updateTransaction(updatedTx)
                updatedTxs.add(updatedTx)
            }
        } catch (t: Throwable) {
            // Transactional rollback: restore any already-modified transactions and remove created debt
            for (prev in transactions.take(updatedTxs.size)) {
                runCatching { gateway.updateTransaction(prev) }
            }
            if (createdDebtId > 0L) {
                runCatching { gateway.deleteDebtById(createdDebtId) }
            }
            throw t
        }

        return LinkedLoanResult(
            debt = persistedDebt,
            debtEntity = DebtEntity.fromDomain(persistedDebt),
            linkedTransactions = updatedTxs,
            previousTransactions = transactions
        )
    }

    /**
     * Transactionally reverts a previously created [LinkedLoanResult], restoring every
     * linked transaction to its exact prior tags and `isExcludedFromAnalytics` state and
     * removing the created [Debt].
     */
    suspend fun unlinkLoan(record: LinkedLoanResult): UnlinkLoanResult {
        val restored = mutableListOf<Transaction>()
        for (prev in record.previousTransactions) {
            val clean = prev.copy(tags = stripDebtTags(prev.tags))
            gateway.updateTransaction(clean)
            restored.add(clean)
        }
        val debtId = record.debt.id
        if (debtId > 0L) {
            gateway.deleteDebtById(debtId)
        }
        return UnlinkLoanResult(
            unlinkedTransactions = restored,
            deletedDebtId = debtId.takeIf { it > 0L },
            updatedDebt = null
        )
    }

    /**
     * Unlinks a transaction by [transactionId] using its persisted `"debt_id:<id>"` tag,
     * cleaning debt metadata from the transaction and removing/reducing the associated [Debt].
     */
    suspend fun unlinkLoan(
        transactionId: Long,
        deleteDebtIfOrphaned: Boolean = true
    ): UnlinkLoanResult {
        val tx = gateway.getTransactionById(transactionId)
            ?: return UnlinkLoanResult(emptyList(), null, null)

        val debtId = extractDebtId(tx)
        val restoredTx = tx.copy(
            tags = stripDebtTags(tx.tags),
            isExcludedFromAnalytics = false
        )
        gateway.updateTransaction(restoredTx)

        if (debtId == null) {
            return UnlinkLoanResult(
                unlinkedTransactions = listOf(restoredTx),
                deletedDebtId = null,
                updatedDebt = null
            )
        }

        val remainingLinked = gateway.getAllTransactions().filter {
            it.id != transactionId && extractDebtId(it) == debtId
        }
        val existingDebt = gateway.getDebtById(debtId)

        var deletedId: Long? = null
        var updatedDebt: Debt? = null

        if (existingDebt != null) {
            if (remainingLinked.isEmpty() && deleteDebtIfOrphaned) {
                gateway.deleteDebtById(debtId)
                deletedId = debtId
            } else if (remainingLinked.isNotEmpty()) {
                val newInitial = (existingDebt.initialAmount - tx.amount).coerceAtLeast(0.0)
                val newCurrent = (existingDebt.currentAmount - tx.amount).coerceAtLeast(0.0)
                val adjusted = existingDebt.copy(
                    initialAmount = newInitial,
                    currentAmount = newCurrent,
                    isSettled = newCurrent <= 0.001
                )
                gateway.updateDebt(adjusted)
                updatedDebt = adjusted
            }
        }

        return UnlinkLoanResult(
            unlinkedTransactions = listOf(restoredTx),
            deletedDebtId = deletedId,
            updatedDebt = updatedDebt
        )
    }

    companion object {
        const val TAG_DEBT = "debt"
        const val TAG_DEBT_ID_PREFIX = "debt_id:"

        private val TRANSFER_PREFIX_REGEX = Regex(
            """^(?:перевод(?:\s+kaspi|\s+halyk|\s+на\s+карту|\s+клиенту)?|kaspi\s+перевод|halyk\s+transfer|transfer|кому)\s*[:\-–]?\s*""",
            RegexOption.IGNORE_CASE
        )

        fun defaultDebtTypeFor(transaction: Transaction): DebtType =
            when (transaction.type) {
                TransactionType.INCOME -> DebtType.BORROWED
                TransactionType.EXPENSE, TransactionType.TRANSFER -> DebtType.LENT
            }

        fun extractCounterpartyFromMerchant(merchant: String): String {
            val cleaned = merchant
                .trim()
                .replace(TRANSFER_PREFIX_REGEX, "")
                .trim()
            return cleaned.ifBlank { merchant.trim() }.ifBlank { "Контакт" }
        }

        fun buildDebtDraft(
            transaction: Transaction,
            debtType: DebtType = defaultDebtTypeFor(transaction),
            counterpartyName: String? = null,
            dueDateMillis: Long? = null,
            note: String? = null
        ): Debt = buildDebtDraft(
            transactions = listOf(transaction),
            debtType = debtType,
            counterpartyName = counterpartyName,
            dueDateMillis = dueDateMillis,
            note = note
        )

        fun buildDebtDraft(
            transactions: List<Transaction>,
            debtType: DebtType = transactions.firstOrNull()?.let { defaultDebtTypeFor(it) } ?: DebtType.LENT,
            counterpartyName: String? = null,
            dueDateMillis: Long? = null,
            note: String? = null
        ): Debt {
            val anchor = transactions.minByOrNull { it.timestamp } ?: transactions.first()
            val totalAmount = transactions.sumOf { it.amount }.coerceAtLeast(0.0)
            val resolvedName = counterpartyName?.trim()?.takeIf { it.isNotEmpty() }
                ?: extractCounterpartyFromMerchant(anchor.merchant)
            val resolvedNote = note?.trim()?.takeIf { it.isNotEmpty() }
                ?: anchor.note.trim().takeIf { it.isNotEmpty() }
                ?: if (debtType == DebtType.LENT) "Конвертировано из операции: ${anchor.merchant}"
                else "Заём из операции: ${anchor.merchant}"

            return Debt(
                id = 0L,
                personName = resolvedName,
                initialAmount = totalAmount,
                currentAmount = totalAmount,
                type = debtType,
                currency = anchor.currency.ifBlank { "KZT" },
                dueDateMillis = dueDateMillis,
                createdAt = anchor.timestamp,
                isSettled = false,
                note = resolvedNote,
                linkedAccountId = anchor.accountId
            )
        }

        fun toDebtEntity(debt: Debt): DebtEntity = DebtEntity.fromDomain(debt)

        fun extractDebtId(transaction: Transaction): Long? =
            transaction.tags
                .firstOrNull { it.startsWith(TAG_DEBT_ID_PREFIX) }
                ?.removePrefix(TAG_DEBT_ID_PREFIX)
                ?.toLongOrNull()

        fun isLinkedToDebt(transaction: Transaction): Boolean =
            extractDebtId(transaction) != null || transaction.tags.any { it.equals(TAG_DEBT, ignoreCase = true) }

        internal fun stripDebtTags(tags: List<String>): List<String> =
            tags.filterNot { tag ->
                val lower = tag.trim().lowercase()
                lower == TAG_DEBT ||
                    lower == DebtType.LENT.name.lowercase() ||
                    lower == DebtType.BORROWED.name.lowercase() ||
                    lower.startsWith(TAG_DEBT_ID_PREFIX)
            }
    }
}
