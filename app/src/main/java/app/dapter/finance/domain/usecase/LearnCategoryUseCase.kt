package app.dapter.finance.domain.usecase

import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.LearnedCategoryMove
import app.dapter.finance.domain.model.P2PRule
import app.dapter.finance.domain.model.PreviousTxCategoryState
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.parser.CategoryClassifier

/**
 * Persistence abstraction for [LearnCategoryUseCase], backed by [FinanceRepository] in production
 * or [InMemoryCategoryLearningGateway] in unit tests.
 */
interface CategoryLearningGateway {
    suspend fun getAllCategories(): List<Category>
    suspend fun getAllTransactions(): List<Transaction>
    suspend fun findP2PRuleForContact(contact: String): P2PRule?
    suspend fun saveP2PRule(rule: P2PRule): Long
    suspend fun deleteP2PRule(ruleId: Long)
    suspend fun updateTransactionsCategoryAndSubcategoryBatch(
        updates: List<Triple<Long, Long, Long?>>
    )
}

class RepositoryCategoryLearningGateway(
    private val repository: FinanceRepository
) : CategoryLearningGateway {
    override suspend fun getAllCategories(): List<Category> =
        repository.getAllCategoriesSync()

    override suspend fun getAllTransactions(): List<Transaction> =
        repository.getAllTransactionsSync()

    override suspend fun findP2PRuleForContact(contact: String): P2PRule? =
        repository.findP2PRuleForContact(contact)

    override suspend fun saveP2PRule(rule: P2PRule): Long =
        repository.insertP2PRule(rule)

    override suspend fun deleteP2PRule(ruleId: Long) {
        repository.deleteP2PRule(ruleId)
    }

    override suspend fun updateTransactionsCategoryAndSubcategoryBatch(
        updates: List<Triple<Long, Long, Long?>>
    ) = repository.updateTransactionsCategoryAndSubcategoryBatch(updates)
}

/**
 * Lightweight in-memory store for deterministic JVM testing without Room/Android dependencies.
 */
class InMemoryCategoryLearningGateway(
    categories: List<Category> = emptyList(),
    transactions: List<Transaction> = emptyList(),
    rules: List<P2PRule> = emptyList()
) : CategoryLearningGateway {
    private val categoryList = categories.toMutableList()
    private val transactionList = transactions.toMutableList()
    private val ruleList = rules.toMutableList()
    private var nextRuleId: Long = (rules.maxOfOrNull { it.id } ?: 0L) + 1L

    override suspend fun getAllCategories(): List<Category> = categoryList.toList()

    override suspend fun getAllTransactions(): List<Transaction> = transactionList.toList()

    override suspend fun findP2PRuleForContact(contact: String): P2PRule? {
        val needle = contact.trim()
        return ruleList.firstOrNull { it.contactPattern.equals(needle, ignoreCase = true) }
    }

    override suspend fun saveP2PRule(rule: P2PRule): Long {
        val existingIdx = if (rule.id > 0L) {
            ruleList.indexOfFirst { it.id == rule.id }
        } else {
            ruleList.indexOfFirst { it.contactPattern.equals(rule.contactPattern, ignoreCase = true) }
        }
        return if (existingIdx >= 0) {
            val assignedId = ruleList[existingIdx].id
            ruleList[existingIdx] = rule.copy(id = assignedId)
            assignedId
        } else {
            val assignedId = if (rule.id > 0L) rule.id else nextRuleId++
            ruleList.add(rule.copy(id = assignedId))
            assignedId
        }
    }

    override suspend fun deleteP2PRule(ruleId: Long) {
        ruleList.removeAll { it.id == ruleId }
    }

    override suspend fun updateTransactionsCategoryAndSubcategoryBatch(
        updates: List<Triple<Long, Long, Long?>>
    ) {
        val map = updates.associateBy({ it.first }, { it.second to it.third })
        for (i in transactionList.indices) {
            val tx = transactionList[i]
            val target = map[tx.id] ?: continue
            transactionList[i] = tx.copy(categoryId = target.first, subcategoryId = target.second)
        }
    }

    fun snapshotTransactions(): List<Transaction> = transactionList.toList()
    fun snapshotRules(): List<P2PRule> = ruleList.toList()
}

/**
 * Atomic merchant category learning use case with generic-transfer blacklist protection
 * and 2-tier rollback ("Только для этой" vs "Отменить").
 */
class LearnCategoryUseCase(
    private val gateway: CategoryLearningGateway
) {
    constructor(repository: FinanceRepository) : this(RepositoryCategoryLearningGateway(repository))

    /**
     * Atomically applies [targetCategoryId] / [targetSubcategoryId] to [editedTx], learns a P2P rule
     * if [editedTx.merchant] is not blacklisted, and retroactively moves matching unassigned ("Other")
     * transactions of the same merchant.
     *
     * Generic transfer labels and placeholders (e.g. `"перевод kaspi"`, `"пополнение"`, `"unknown"`)
     * update ONLY [editedTx] and NEVER trigger rule learning or bulk re-categorization.
     */
    suspend fun applyLearning(
        editedTx: Transaction,
        targetCategoryId: Long,
        targetSubcategoryId: Long? = null,
        previousCategoryId: Long = editedTx.categoryId,
        previousSubcategoryId: Long? = editedTx.subcategoryId
    ): LearnedCategoryMove? {
        return applyLearning(
            editedTxId = editedTx.id,
            merchant = editedTx.merchant,
            targetCategoryId = targetCategoryId,
            targetSubcategoryId = targetSubcategoryId,
            previousCategoryId = previousCategoryId,
            previousSubcategoryId = previousSubcategoryId
        )
    }

    suspend fun applyLearning(
        editedTxId: Long,
        merchant: String,
        targetCategoryId: Long,
        targetSubcategoryId: Long? = null,
        previousCategoryId: Long,
        previousSubcategoryId: Long? = null
    ): LearnedCategoryMove? {
        val trimmedMerchant = merchant.trim()
        val categories = gateway.getAllCategories()
        val otherCategoryIds = categories.filter { isOtherCategory(it) }.map { it.id }.toSet() + DEFAULT_OTHER_CATEGORY_ID

        // Blacklisted / generic merchants and moves into "Other" update only the single transaction.
        if (isGenericOrBlacklistedMerchant(trimmedMerchant) || targetCategoryId in otherCategoryIds) {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(
                listOf(Triple(editedTxId, targetCategoryId, targetSubcategoryId))
            )
            return null
        }

        val targetCategoryName = categories.firstOrNull { it.id == targetCategoryId }?.name ?: "Категория"
        val existingRule = gateway.findP2PRuleForContact(trimmedMerchant)
        val now = System.currentTimeMillis()

        val savedRuleId = if (existingRule != null) {
            gateway.saveP2PRule(
                existingRule.copy(
                    categoryId = targetCategoryId,
                    subcategoryId = targetSubcategoryId,
                    matchCount = existingRule.matchCount + 1,
                    lastUsedTimestamp = now
                )
            )
        } else {
            gateway.saveP2PRule(
                P2PRule(
                    contactPattern = trimmedMerchant,
                    categoryId = targetCategoryId,
                    subcategoryId = targetSubcategoryId,
                    merchantOverride = trimmedMerchant,
                    matchCount = 1,
                    lastUsedTimestamp = now
                )
            )
        }

        val createdRuleId = if (existingRule == null && savedRuleId > 0L) savedRuleId else null

        val allTransactions = gateway.getAllTransactions()
        val matchingOtherTransactions = allTransactions.filter { candidate ->
            candidate.id != editedTxId &&
                candidate.categoryId in otherCategoryIds &&
                normalizeMerchant(candidate.merchant) == normalizeMerchant(trimmedMerchant)
        }

        val batchUpdates = buildList {
            add(Triple(editedTxId, targetCategoryId, targetSubcategoryId))
            matchingOtherTransactions.forEach { pastTx ->
                add(Triple(pastTx.id, targetCategoryId, targetSubcategoryId))
            }
        }

        try {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(batchUpdates)
        } catch (t: Throwable) {
            // Roll back P2P rule if batch update fails
            runCatching {
                revertRule(previousRule = existingRule, createdRuleId = createdRuleId)
            }
            throw t
        }

        val movedPastStates = matchingOtherTransactions.map { pastTx ->
            PreviousTxCategoryState(
                txId = pastTx.id,
                previousCategoryId = pastTx.categoryId,
                previousSubcategoryId = pastTx.subcategoryId
            )
        }

        return LearnedCategoryMove(
            editedTxId = editedTxId,
            merchant = trimmedMerchant,
            targetCategoryId = targetCategoryId,
            targetCategoryName = targetCategoryName,
            targetSubcategoryId = targetSubcategoryId,
            previousEditedState = PreviousTxCategoryState(
                txId = editedTxId,
                previousCategoryId = previousCategoryId,
                previousSubcategoryId = previousSubcategoryId
            ),
            movedPastTransactions = movedPastStates,
            previousP2PRule = existingRule,
            createdRuleId = createdRuleId,
            timestamp = now
        )
    }

    /**
     * "Только для этой" — keeps [move.editedTxId] in the newly chosen category,
     * restores all retroactively moved transactions to their `previousCategoryByTxId`,
     * and reverts the learned P2P rule.
     */
    suspend fun revertToSingleTransaction(move: LearnedCategoryMove) {
        val updates = move.movedPastTransactions.map { prev ->
            Triple(prev.txId, prev.previousCategoryId, prev.previousSubcategoryId)
        }
        if (updates.isNotEmpty()) {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(updates)
        }
        revertRule(previousRule = move.previousP2PRule, createdRuleId = move.createdRuleId)
    }

    /**
     * "Отменить" — atomically restores BOTH the edited transaction and all retroactively moved
     * transactions to their previous categories, and reverts the learned P2P rule.
     */
    suspend fun undoAll(move: LearnedCategoryMove) {
        val updates = buildList {
            move.previousEditedState?.let { prev ->
                add(Triple(prev.txId, prev.previousCategoryId, prev.previousSubcategoryId))
            }
            move.movedPastTransactions.forEach { prev ->
                add(Triple(prev.txId, prev.previousCategoryId, prev.previousSubcategoryId))
            }
        }
        if (updates.isNotEmpty()) {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(updates)
        }
        revertRule(previousRule = move.previousP2PRule, createdRuleId = move.createdRuleId)
    }

    private suspend fun revertRule(previousRule: P2PRule?, createdRuleId: Long?) {
        if (previousRule != null) {
            gateway.saveP2PRule(previousRule)
        } else if (createdRuleId != null && createdRuleId > 0L) {
            gateway.deleteP2PRule(createdRuleId)
        }
    }

    companion object {
        private const val DEFAULT_OTHER_CATEGORY_ID = 15L
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        /**
         * Generic transfer descriptions and placeholders that must NEVER trigger
         * merchant rule learning or bulk retroactive re-categorization.
         */
        val GENERIC_MERCHANT_BLACKLIST: Set<String> = setOf(
            "перевод kaspi",
            "пополнение",
            "платеж",
            "платёж",
            "перевод",
            "kaspi gold",
            "halyk transfer",
            "unknown",
            "без названия"
        )

        fun normalizeMerchant(merchant: String): String =
            merchant.trim().lowercase().replace(MULTI_SPACE_REGEX, " ")

        fun isGenericOrBlacklistedMerchant(merchant: String): Boolean {
            val normalized = normalizeMerchant(merchant)
            if (normalized.isBlank() || normalized.length <= 1) return true
            if (normalized.all { it.isDigit() }) return true
            if (normalized in GENERIC_MERCHANT_BLACKLIST) return true
            if (normalized in CategoryClassifier.STOP_WORDS) return true
            return false
        }

        fun previousCategoryByTxId(move: LearnedCategoryMove): Map<Long, Long> =
            move.movedPastTransactions.associate { it.txId to it.previousCategoryId }

        private fun isOtherCategory(cat: Category): Boolean {
            return cat.id == DEFAULT_OTHER_CATEGORY_ID ||
                cat.name.contains("Другое", ignoreCase = true) ||
                cat.name.contains("Прочее", ignoreCase = true) ||
                cat.name.contains("Other", ignoreCase = true) ||
                cat.name.contains("Басқа", ignoreCase = true)
        }
    }
}
