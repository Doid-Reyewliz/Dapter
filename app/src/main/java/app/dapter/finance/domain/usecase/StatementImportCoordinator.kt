package app.dapter.finance.domain.usecase

import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.heuristics.CashbackAutoGrouper
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.stripDefaultBankWord
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.parser.RawTransactionDto
import app.dapter.finance.domain.parser.UnifiedStatementParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StatementParseOutcome(
    val classifiedTransactions: List<RawTransactionDto>,
    val detectedBankName: String,
    val targetAccountId: Long
)

data class StatementImportOutcome(
    val insertedCount: Int,
    val mergedDuplicateCount: Int
)

/**
 * Domain coordinator extracted from `MainViewModel` (Strangler Fig decomposition) encapsulating
 * bank statement parsing (CSV/PDF/text), history-aware classification, bank account resolution,
 * and 2-level fuzzy hold/statement deduplication on import.
 */
class StatementImportCoordinator(
    private val repository: FinanceRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun parseText(text: String, isKaspi: Boolean): StatementParseOutcome {
        val stream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))
        val filename = if (isKaspi) "kaspi.csv" else "statement.csv"
        return parseStream(stream, filename)
    }

    suspend fun parseStream(inputStream: InputStream, filename: String): StatementParseOutcome =
        withContext(computeDispatcher) {
            val (results, detectedBank) = withContext(ioDispatcher) {
                UnifiedStatementParser.parse(inputStream, filename)
            }

            val currentCats = repository.getAllCategoriesSync()
            val currentSubs = repository.getAllSubcategoriesSync()
            val userHistory = repository.getAllTransactionsSync()
            val historyIndex = CategoryClassifier.buildHistoryIndex(userHistory, currentCats, currentSubs)
            val mapped = results.map { dto ->
                val res = CategoryClassifier.classifyWithSubcategories(
                    merchant = dto.merchant,
                    rawDetails = dto.rawDetails,
                    type = dto.type,
                    availableCategories = currentCats,
                    availableSubcategories = currentSubs,
                    userHistory = userHistory,
                    historyIndex = historyIndex
                )
                val label = if (res.subcategoryName != null) "${res.categoryName} • ${res.subcategoryName}" else res.categoryName
                dto.copy(categorySuggestion = label, suggestedCategoryId = res.categoryId)
            }

            val targetAccount = getOrCreateAccountForBank(detectedBank)
            StatementParseOutcome(
                classifiedTransactions = mapped,
                detectedBankName = detectedBank,
                targetAccountId = targetAccount.id
            )
        }

    suspend fun importTransactions(
        accountId: Long,
        dtos: List<RawTransactionDto>
    ): StatementImportOutcome = withContext(computeDispatcher) {
        if (dtos.isEmpty()) return@withContext StatementImportOutcome(0, 0)

        val currentCats = repository.getAllCategoriesSync()
        val currentSubs = repository.getAllSubcategoriesSync()
        val validCategoryIds = currentCats.map { it.id }.toSet()
        val otherCatId = currentCats.find { it.name.contains("Другое", ignoreCase = true) }?.id
            ?: currentCats.firstOrNull()?.id
            ?: 1L

        val importTags = listOf("statement_import")
        val allUserTxs = repository.getAllTransactionsSync()
        val existingTxs = allUserTxs.filter { it.accountId == accountId }
        val historyIndex = CategoryClassifier.buildHistoryIndex(allUserTxs, currentCats, currentSubs)

        val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
        fun clean(text: String): String = text.lowercase().replace(Regex("[^a-zа-яё0-9]"), "").trim()

        val matchedExistingIds = mutableSetOf<Long>()
        val candidates = mutableListOf<Transaction>()
        val toUpdate = mutableListOf<Transaction>()
        var dupCount = 0

        for (dto in dtos) {
            val classRes = CategoryClassifier.classifyWithSubcategories(
                merchant = dto.merchant,
                rawDetails = dto.rawDetails,
                type = dto.type,
                availableCategories = currentCats,
                availableSubcategories = currentSubs,
                userHistory = allUserTxs,
                historyIndex = historyIndex
            )
            val candidateId = dto.suggestedCategoryId
            val resolvedCatId = if (classRes.subcategoryId != null) {
                classRes.categoryId
                    ?: currentSubs.find { it.id == classRes.subcategoryId }?.categoryId
                    ?: (if (candidateId != null && candidateId in validCategoryIds) candidateId else otherCatId)
            } else if (candidateId != null && candidateId in validCategoryIds) {
                candidateId
            } else {
                classRes.categoryId ?: otherCatId
            }

            val mccRegex = Regex("""(?i)\b(?:mcc[:\s]*|код мсс[:\s]*)(\d{4})\b""")
            val extractedMcc = mccRegex.find(dto.rawDetails)?.groupValues?.get(1)
                ?: mccRegex.find(dto.merchant)?.groupValues?.get(1)

            val candidate = Transaction(
                accountId = accountId,
                amount = dto.amount,
                currency = dto.currency,
                type = dto.type,
                categoryId = resolvedCatId,
                subcategoryId = if (resolvedCatId == classRes.categoryId) classRes.subcategoryId else null,
                merchant = dto.merchant,
                timestamp = dto.timestamp,
                note = if (dto.rawDetails.isNotBlank()) dto.rawDetails else dto.merchant,
                tags = importTags,
                isAutoCaptured = false,
                isVerifiedFromStatement = true,
                mccCode = extractedMcc
            )

            val candidateDay = dayFormat.format(Date(candidate.timestamp))
            val candidateMerchantClean = clean(candidate.merchant)
            val candidateNoteClean = clean(candidate.note)

            val duplicate = existingTxs.firstOrNull { ex ->
                if (ex.id in matchedExistingIds) return@firstOrNull false
                if (ex.accountId != accountId) return@firstOrNull false
                if (ex.type != candidate.type) return@firstOrNull false

                val timeDiffMs = kotlin.math.abs(ex.timestamp - candidate.timestamp)
                val exDay = dayFormat.format(Date(ex.timestamp))
                val isWithinTimeWindow = timeDiffMs <= 72 * 3600 * 1000L || exDay == candidateDay
                if (!isWithinTimeWindow) return@firstOrNull false

                val amountDiff = kotlin.math.abs(ex.amount - candidate.amount)
                val isAmountMatch = amountDiff < 0.01 || (candidate.amount > 0 && (amountDiff / candidate.amount) <= 0.015)
                if (!isAmountMatch) return@firstOrNull false

                val exMerchantClean = clean(ex.merchant)
                val exNoteClean = clean(ex.note)
                exMerchantClean == candidateMerchantClean ||
                    (exMerchantClean.isNotEmpty() && candidateMerchantClean.isNotEmpty() &&
                        (exMerchantClean.contains(candidateMerchantClean) || candidateMerchantClean.contains(exMerchantClean))) ||
                    (exNoteClean.isNotEmpty() && candidateNoteClean.isNotEmpty() &&
                        (exNoteClean.contains(candidateNoteClean) || candidateNoteClean.contains(exNoteClean)))
            }

            if (duplicate != null) {
                matchedExistingIds.add(duplicate.id)
                dupCount++
                val mergedTags = (duplicate.tags + importTags).distinct()
                val updatedTx = duplicate.copy(
                    isVerifiedFromStatement = true,
                    mccCode = duplicate.mccCode ?: extractedMcc,
                    note = if (duplicate.note.isBlank() || duplicate.note == duplicate.merchant) candidate.note else duplicate.note,
                    tags = mergedTags
                )
                toUpdate.add(updatedTx)
            } else {
                candidates.add(candidate)
            }
        }

        withContext(ioDispatcher) {
            for (tx in toUpdate) {
                repository.updateTransaction(tx)
            }
            if (candidates.isNotEmpty()) {
                repository.insertTransactionsBatch(candidates)
                // Auto-group any newly imported expense + cashback pairs on this account
                runCatching {
                    val updatedAccountTxs = repository.getAllTransactionsSync()
                        .filter { it.accountId == accountId }
                    val pairs = CashbackAutoGrouper.findAutoGroupPairs(updatedAccountTxs)
                    for ((parentId, childId) in pairs) {
                        repository.groupTransactions(parentId, listOf(childId))
                    }
                }
            }
        }

        StatementImportOutcome(
            insertedCount = candidates.size,
            mergedDuplicateCount = dupCount
        )
    }

    suspend fun getOrCreateAccountForBank(bankName: String): Account {
        val accounts = repository.getAllAccountsSync()
        val lower = bankName.lowercase()
        val existing = accounts.find { acc ->
            val accNameLower = acc.name.lowercase()
            when {
                lower.contains("kaspi") || lower.contains("каспи") -> acc.bankBrand == BankBrand.KASPI || accNameLower.contains("kaspi") || accNameLower.contains("каспи")
                lower.contains("freedom") || lower.contains("фридом") -> acc.bankBrand == BankBrand.FREEDOM || accNameLower.contains("freedom") || accNameLower.contains("фридом")
                lower.contains("bereke") || lower.contains("береке") -> acc.bankBrand == BankBrand.BEREKE || accNameLower.contains("bereke") || accNameLower.contains("береке")
                lower.contains("halyk") || lower.contains("халык") -> acc.bankBrand == BankBrand.HALYK || accNameLower.contains("halyk") || accNameLower.contains("халык")
                lower.contains("forte") || lower.contains("форте") -> acc.bankBrand == BankBrand.FORTE || accNameLower.contains("forte") || accNameLower.contains("форте")
                lower.contains("jusan") || lower.contains("жусан") -> acc.bankBrand == BankBrand.JUSAN || accNameLower.contains("jusan") || accNameLower.contains("жусан")
                lower.contains("centercredit") || lower.contains("bcc") || lower.contains("бцк") -> acc.bankBrand == BankBrand.BCC || accNameLower.contains("bcc") || accNameLower.contains("бцк")
                lower.contains("smartbank") || lower.contains("eubank") || lower.contains("евразий") -> acc.bankBrand == BankBrand.EUBANK || accNameLower.contains("smartbank") || accNameLower.contains("eubank") || accNameLower.contains("евразий")
                lower.contains("home credit") || lower.contains("homecredit") || lower.contains("хоум") -> acc.bankBrand == BankBrand.HCB || accNameLower.contains("home credit") || accNameLower.contains("homecredit") || accNameLower.contains("хоум")
                lower.contains("simply") || lower.contains("симпл") -> acc.bankBrand == BankBrand.SIMPLY || accNameLower.contains("simply") || accNameLower.contains("симпл")
                else -> accNameLower.contains(lower)
            }
        }
        if (existing != null) return existing

        val (brand, defaultName, colorHex) = when {
            lower.contains("kaspi") || lower.contains("каспи") -> Triple(BankBrand.KASPI, "Kaspi Gold", BankBrand.KASPI.defaultColorHex)
            lower.contains("freedom") || lower.contains("фридом") -> Triple(BankBrand.FREEDOM, "Freedom", BankBrand.FREEDOM.defaultColorHex)
            lower.contains("bereke") || lower.contains("береке") -> Triple(BankBrand.BEREKE, "Bereke", BankBrand.BEREKE.defaultColorHex)
            lower.contains("halyk") || lower.contains("халык") -> Triple(BankBrand.HALYK, "Halyk", BankBrand.HALYK.defaultColorHex)
            lower.contains("forte") || lower.contains("форте") -> Triple(BankBrand.FORTE, "Forte", BankBrand.FORTE.defaultColorHex)
            lower.contains("jusan") || lower.contains("жусан") -> Triple(BankBrand.JUSAN, "Jusan", BankBrand.JUSAN.defaultColorHex)
            lower.contains("centercredit") || lower.contains("bcc") || lower.contains("бцк") -> Triple(BankBrand.BCC, "ЦентрКредит", BankBrand.BCC.defaultColorHex)
            lower.contains("smartbank") || lower.contains("eubank") || lower.contains("евразий") -> Triple(BankBrand.EUBANK, "Eurasian", BankBrand.EUBANK.defaultColorHex)
            lower.contains("home credit") || lower.contains("homecredit") || lower.contains("хоум") -> Triple(BankBrand.HCB, "Home Credit", BankBrand.HCB.defaultColorHex)
            lower.contains("simply") || lower.contains("симпл") -> Triple(BankBrand.SIMPLY, "Simply", BankBrand.SIMPLY.defaultColorHex)
            else -> Triple(BankBrand.OTHER, stripDefaultBankWord(bankName).ifBlank { "Account" }, "#00897B")
        }

        val newAcc = Account(
            name = defaultName,
            type = AccountType.DEBIT_CARD,
            balance = 0.0,
            currency = "KZT",
            bankBrand = brand,
            colorHex = colorHex,
            lastFourDigits = null
        )
        val createdId = repository.insertAccount(newAcc)
        return newAcc.copy(id = createdId)
    }
}
