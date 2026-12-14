package app.dapter.finance

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StatementDeduplicationAndKeywordTest {

    private val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
    private fun clean(text: String): String = text.lowercase().replace(Regex("[^a-zа-яё0-9]"), "").trim()

    private fun isDuplicateTransaction(
        candidate: Transaction,
        existingList: List<Transaction>,
        matchedExistingIds: MutableSet<Long>,
        bankTag: String
    ): Transaction? {
        val candidateDay = dayFormat.format(Date(candidate.timestamp))
        val candidateMerchantClean = clean(candidate.merchant)
        val candidateNoteClean = clean(candidate.note)

        val duplicate = existingList.firstOrNull { ex ->
            if (ex.id in matchedExistingIds) return@firstOrNull false
            if (ex.accountId != candidate.accountId) return@firstOrNull false
            if (ex.type != candidate.type) return@firstOrNull false
            if (kotlin.math.abs(ex.amount - candidate.amount) >= 0.01) return@firstOrNull false

            val exDay = dayFormat.format(Date(ex.timestamp))
            if (exDay != candidateDay) return@firstOrNull false

            val exMerchantClean = clean(ex.merchant)
            val exNoteClean = clean(ex.note)
            val merchantMatches = exMerchantClean == candidateMerchantClean ||
                    (exMerchantClean.isNotEmpty() && candidateMerchantClean.isNotEmpty() &&
                            (exMerchantClean.contains(candidateMerchantClean) || candidateMerchantClean.contains(exMerchantClean))) ||
                    (exNoteClean.isNotEmpty() && candidateNoteClean.isNotEmpty() &&
                            (exNoteClean.contains(candidateNoteClean) || candidateNoteClean.contains(exNoteClean)))

            if (!merchantMatches) return@firstOrNull false

            val tagMatches = ex.tags.isEmpty() || candidate.tags.isEmpty() ||
                    ex.tags.any { exTag -> candidate.tags.any { candTag -> exTag.equals(candTag, ignoreCase = true) } } ||
                    ex.tags.any { it.contains("statement", ignoreCase = true) || it.contains(bankTag, ignoreCase = true) }

            tagMatches
        }

        if (duplicate != null) {
            matchedExistingIds.add(duplicate.id)
        }
        return duplicate
    }

    @Test
    fun testExactDuplicateDetected() {
        val now = 1715760000000L // 2024-05-15
        val existing = listOf(
            Transaction(
                id = 101L,
                accountId = 1L,
                amount = 2500.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Magnum Daily",
                timestamp = now,
                tags = listOf("statement_import", "kaspi")
            )
        )

        val candidate = Transaction(
            id = 0L,
            accountId = 1L,
            amount = 2500.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Magnum Daily",
            timestamp = now + 3600000L, // same day, 1 hour later
            tags = listOf("statement_import", "kaspi")
        )

        val matched = mutableSetOf<Long>()
        val dup = isDuplicateTransaction(candidate, existing, matched, "kaspi")
        assertTrue("Should detect duplicate", dup != null)
        assertEquals(101L, dup!!.id)
    }

    @Test
    fun testDifferentAmountNotDuplicate() {
        val now = 1715760000000L
        val existing = listOf(
            Transaction(
                id = 102L,
                accountId = 1L,
                amount = 1200.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Wolt",
                timestamp = now,
                tags = listOf("statement_import", "kaspi")
            )
        )

        val candidate = Transaction(
            id = 0L,
            accountId = 1L,
            amount = 1500.0, // different amount
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Wolt",
            timestamp = now,
            tags = listOf("statement_import", "kaspi")
        )

        val matched = mutableSetOf<Long>()
        val dup = isDuplicateTransaction(candidate, existing, matched, "kaspi")
        assertTrue("Should not detect duplicate when amount is different", dup == null)
    }

    @Test
    fun testDifferentAccountNotDuplicate() {
        val now = 1715760000000L
        val existing = listOf(
            Transaction(
                id = 103L,
                accountId = 1L,
                amount = 5000.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "KFC",
                timestamp = now,
                tags = listOf("statement_import", "kaspi")
            )
        )

        val candidate = Transaction(
            id = 0L,
            accountId = 2L, // different bank account
            amount = 5000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "KFC",
            timestamp = now,
            tags = listOf("statement_import", "freedom")
        )

        val matched = mutableSetOf<Long>()
        val dup = isDuplicateTransaction(candidate, existing, matched, "freedom")
        assertTrue("Should not match different account", dup == null)
    }

    @Test
    fun testOneToOneMatchingWhenStatementHasDuplicates() {
        val now = 1715760000000L
        // Database has only 1 existing transaction of 1000 KZT at Starbucks
        val existing = listOf(
            Transaction(
                id = 201L,
                accountId = 1L,
                amount = 1000.0,
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                merchant = "Starbucks",
                timestamp = now,
                tags = listOf("statement_import", "kaspi")
            )
        )

        // Incoming statement has TWO Starbucks purchases on the same day for 1000 KZT
        val candidate1 = Transaction(
            id = 0L,
            accountId = 1L,
            amount = 1000.0,
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "Starbucks",
            timestamp = now + 1000L,
            tags = listOf("statement_import", "kaspi")
        )
        val candidate2 = Transaction(
            id = 0L,
            accountId = 1L,
            amount = 1000.0,
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "Starbucks",
            timestamp = now + 2000L,
            tags = listOf("statement_import", "kaspi")
        )

        val matched = mutableSetOf<Long>()
        val dup1 = isDuplicateTransaction(candidate1, existing, matched, "kaspi")
        val dup2 = isDuplicateTransaction(candidate2, existing, matched, "kaspi")

        assertTrue("First candidate should match the existing one", dup1 != null)
        assertTrue("Second candidate should NOT be deduplicated away because existing is already used", dup2 == null)
    }

    @Test
    fun testKeywordParsingAndDeduplication() {
        val rawInput = listOf("wolt, магнум, wolt,   яндекс  , МАГНУМ,  ")
        val parsed = rawInput
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        assertEquals(3, parsed.size)
        assertEquals(listOf("wolt", "магнум", "яндекс"), parsed)

        // Existing keywords check
        val existing = listOf("Wolt", "Додо")
        val existingLower = existing.map { it.lowercase() }.toSet()
        val toAdd = parsed.filter { it.lowercase() !in existingLower }

        assertEquals(2, toAdd.size)
        assertEquals(listOf("магнум", "яндекс"), toAdd)
    }
}
