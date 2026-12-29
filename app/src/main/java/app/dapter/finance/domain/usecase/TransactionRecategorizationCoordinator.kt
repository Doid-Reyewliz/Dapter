package app.dapter.finance.domain.usecase

import app.dapter.finance.core.ai.categorization.AiCategorySuggestion
import app.dapter.finance.core.ai.categorization.AiMerchantCategorizer
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.P2PRule
import app.dapter.finance.domain.parser.CategoryClassifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RecategorizationBatchOutcome(
    val updatedCount: Int,
    val updatedCategoriesCount: Int,
    val updatedSubcategoriesCount: Int,
    val learnedAiRulesCount: Int,
    val evaluatedCandidatesCount: Int
)

/**
 * Domain coordinator extracted from `MainViewModel` encapsulating batch recategorization of
 * unassigned / "Other" transactions using history indexing, dictionary matching, AI POS fallback,
 * and automatic persistent merchant rule learning.
 */
class TransactionRecategorizationCoordinator(
    private val repository: FinanceRepository,
    private val aiCategorizer: AiMerchantCategorizer? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    suspend fun execute(): RecategorizationBatchOutcome = withContext(computeDispatcher) {
        val currentCats = repository.getAllCategoriesSync()
        val currentSubs = repository.getAllSubcategoriesSync()
        val allUserTxs = repository.getAllTransactionsSync()

        val otherCatIds = currentCats.filter {
            it.name.contains("Другое", ignoreCase = true) ||
                it.name.contains("Other", ignoreCase = true) ||
                it.name.contains("Басқа", ignoreCase = true) ||
                it.name.contains("Прочее", ignoreCase = true) ||
                it.id == 15L
        }.map { it.id }.toSet()

        val validSubIds = currentSubs.map { it.id }.toSet()
        val hasMissingOrOrphanedSub: (app.dapter.finance.domain.model.Transaction) -> Boolean = { tx ->
            tx.subcategoryId == null || (validSubIds.isNotEmpty() && tx.subcategoryId !in validSubIds)
        }

        val validHistory = allUserTxs.filter { it.categoryId !in otherCatIds && it.merchant.isNotBlank() }
        val historyIndex = CategoryClassifier.buildHistoryIndex(validHistory, currentCats, currentSubs)

        val candidates = allUserTxs.filter { tx ->
            hasMissingOrOrphanedSub(tx) || tx.categoryId in otherCatIds
        }

        var catCount = 0
        var subCount = 0
        var learnedAiRulesCount = 0
        val updateList = mutableListOf<Triple<Long, Long, Long?>>()
        val categorizer = aiCategorizer ?: AiMerchantCategorizer()
        val aiMemoByMerchant = mutableMapOf<String, AiCategorySuggestion?>()
        val learnedMerchants = mutableSetOf<String>()

        for (tx in candidates) {
            val combinedDetails = listOfNotNull(
                tx.rawNotificationText?.takeIf { it.isNotBlank() },
                tx.note.takeIf { it.isNotBlank() }
            ).joinToString(" ")
            val rawText = combinedDetails.ifBlank { tx.merchant }
            val subSearchText = "${tx.merchant} $combinedDetails".trim()

            val classRes = CategoryClassifier.classifyWithSubcategories(
                merchant = tx.merchant,
                rawDetails = rawText,
                type = tx.type,
                availableCategories = currentCats,
                availableSubcategories = currentSubs,
                historyIndex = historyIndex
            )

            var newCatId = tx.categoryId
            var newSubId = tx.subcategoryId

            if (tx.categoryId in otherCatIds) {
                if (classRes.subcategoryId != null) {
                    val parentCatId = currentSubs.find { it.id == classRes.subcategoryId }?.categoryId
                    if (parentCatId != null && parentCatId !in otherCatIds) {
                        newCatId = parentCatId
                    } else if (classRes.categoryId != null && classRes.categoryId !in otherCatIds) {
                        newCatId = classRes.categoryId
                    }
                    newSubId = classRes.subcategoryId
                } else if (tx.subcategoryId != null && tx.subcategoryId in validSubIds) {
                    val parentCatId = currentSubs.find { it.id == tx.subcategoryId }?.categoryId
                    if (parentCatId != null && parentCatId !in otherCatIds) {
                        newCatId = parentCatId
                    }
                } else if (classRes.categoryId != null && classRes.categoryId !in otherCatIds) {
                    newCatId = classRes.categoryId
                    newSubId = classRes.subcategoryId
                }

                if (newCatId !in otherCatIds && (newSubId == null || (validSubIds.isNotEmpty() && newSubId !in validSubIds))) {
                    val matchedSub = categorizer.matchBestSubcategory(subSearchText, newCatId, currentSubs)
                    if (matchedSub != null) {
                        newSubId = matchedSub.id
                    }
                }

                if (newCatId in otherCatIds && tx.merchant.trim().length >= 2) {
                    val normKey = LearnCategoryUseCase.normalizeMerchant(tx.merchant)
                    val aiSuggestion = if (aiMemoByMerchant.containsKey(normKey)) {
                        aiMemoByMerchant[normKey]
                    } else {
                        val computed = categorizer.suggestCategory(
                            transaction = tx,
                            categories = currentCats,
                            subcategories = currentSubs,
                            userHistory = validHistory,
                            allowLlmFallback = aiMemoByMerchant.size < 12,
                        )
                        aiMemoByMerchant[normKey] = computed
                        computed
                    }
                    if (aiSuggestion != null && aiSuggestion.suggestedCategory.id !in otherCatIds) {
                        newCatId = aiSuggestion.suggestedCategory.id
                        newSubId = aiSuggestion.suggestedSubcategory?.id
                            ?: categorizer.matchBestSubcategory(subSearchText, newCatId, currentSubs)?.id
                            ?: newSubId
                        if (aiSuggestion.canLearnRule && normKey !in learnedMerchants) {
                            learnedMerchants += normKey
                            val existing = repository.findP2PRuleForContact(tx.merchant.trim())
                            if (existing == null) {
                                repository.insertP2PRule(
                                    P2PRule(
                                        contactPattern = tx.merchant.trim(),
                                        categoryId = newCatId,
                                        subcategoryId = newSubId,
                                        merchantOverride = tx.merchant.trim(),
                                        matchCount = 1,
                                        lastUsedTimestamp = System.currentTimeMillis(),
                                    )
                                )
                                learnedAiRulesCount++
                            }
                        }
                    }
                }
            } else if (hasMissingOrOrphanedSub(tx)) {
                val resolvedParentCatId = if (classRes.subcategoryId != null) {
                    currentSubs.find { it.id == classRes.subcategoryId }?.categoryId ?: classRes.categoryId
                } else {
                    classRes.categoryId
                }
                if (resolvedParentCatId == tx.categoryId && classRes.subcategoryId != null && classRes.subcategoryId in validSubIds) {
                    newSubId = classRes.subcategoryId
                } else {
                    val matchedSub = categorizer.matchBestSubcategory(subSearchText, tx.categoryId, currentSubs)
                    if (matchedSub != null) {
                        newSubId = matchedSub.id
                    }
                }
            }

            if (newCatId != tx.categoryId || newSubId != tx.subcategoryId) {
                if (newCatId != tx.categoryId) catCount++
                if (newSubId != tx.subcategoryId) subCount++
                updateList.add(Triple(tx.id, newCatId, newSubId))
            }
        }

        if (updateList.isNotEmpty()) {
            repository.updateTransactionsCategoryAndSubcategoryBatch(updateList)
        }

        RecategorizationBatchOutcome(
            updatedCount = updateList.size,
            updatedCategoriesCount = catCount,
            updatedSubcategoriesCount = subCount,
            learnedAiRulesCount = learnedAiRulesCount,
            evaluatedCandidatesCount = candidates.size
        )
    }
}
