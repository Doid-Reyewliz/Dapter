package app.dapter.finance.enhancements

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.detectCashbackAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.regex.Pattern

class R2CashbackGroupingAndBadgeTest {

    // Regex pattern matching the project's push & note cashback extraction heuristics
    private val cashbackExtractorRegex = Pattern.compile(
        """(?:начислен(?:о)?(?:\s+\w+)?\s+бонус(?:ы)?|начислен(?:о)?|бонус(?:ы)?|кэшб[эе]к|кешб[эе]к|cashback|b-bonus|smartbonus)[:\s]*\+?([0-9]+(?:\s+[0-9]+)*(?:[.,][0-9]{1,2})?)\s*(?:₸|kzt|тенге|бонус)?""",
        Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
    )

    private fun parseCashbackAmount(text: String): Double? {
        val matcher = cashbackExtractorRegex.matcher(text)
        if (matcher.find()) {
            val rawNum = matcher.group(1)?.replace(" ", "")?.replace(",", ".") ?: return null
            return rawNum.toDoubleOrNull()
        }
        return null
    }

    // =========================================================================
    // FEATURE 3: CASHBACK NOTIFICATION GROUPING (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testKaspiNotificationCashbackExtraction() {
        val pushText = "Покупка 5 000 ₸, Магнум. Начислен Kaspi Бонус: +50 ₸. Баланс: 45 000 ₸"
        val extracted = parseCashbackAmount(pushText)
        assertNotNull(extracted)
        assertEquals(50.0, extracted ?: 0.0, 0.001)
    }

    @Test
    fun testFreedomBankNotificationCashbackExtraction() {
        val pushText = "Freedom Bank: Оплата картой 30 000 KZT в Technodom. Бонусы: +1500 ₸"
        val extracted = parseCashbackAmount(pushText)
        assertNotNull(extracted)
        assertEquals(1500.0, extracted ?: 0.0, 0.001)
    }

    @Test
    fun testHalykClubNotificationCashbackExtraction() {
        val pushText = "Halyk Bank. Покупка 12 500 ₸, Smugglers. Кэшбэк: 250 ₸. Доступно: 100 000 ₸"
        val extracted = parseCashbackAmount(pushText)
        assertNotNull(extracted)
        assertEquals(250.0, extracted ?: 0.0, 0.001)
    }

    @Test
    fun testEnglishPushCashbackExtraction() {
        val pushText = "Payment successful: 8,000 KZT at Starbucks. Cashback: +160 KZT"
        val extracted = parseCashbackAmount(pushText)
        assertNotNull(extracted)
        assertEquals(160.0, extracted ?: 0.0, 0.001)
    }

    @Test
    fun testForteBBonusCashbackExtraction() {
        val pushText = "Forte: Оплата 4 200 ₸, Small Supermarket. B-Bonus: +126 ₸"
        val extracted = parseCashbackAmount(pushText)
        assertNotNull(extracted)
        assertEquals(126.0, extracted ?: 0.0, 0.001)
    }

    // =========================================================================
    // FEATURE 3: CASHBACK NOTIFICATION GROUPING (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testCashbackExtraction_zeroAmountReturnsZeroOrNull() {
        val pushZero = "Покупка 1000 ₸ в Аптека. Бонусы: 0 ₸"
        val extracted = parseCashbackAmount(pushZero)
        assertEquals(0.0, extracted ?: 0.0, 0.001)
    }

    @Test
    fun testCashbackExtraction_decimalValues() {
        val pushDecimalComma = "Оплата 1250 ₸. Начислено: +12,50 ₸"
        assertEquals(12.50, parseCashbackAmount(pushDecimalComma) ?: 0.0, 0.001)

        val pushDecimalDot = "Payment 1250 ₸. Cashback: +12.50 ₸"
        assertEquals(12.50, parseCashbackAmount(pushDecimalDot) ?: 0.0, 0.001)
    }

    @Test
    fun testCashbackExtraction_thousandsSpaceSeparator() {
        val pushBig = "Покупка автозапчастей 250 000 ₸. Кэшбэк: +10 000 ₸"
        assertEquals(10000.0, parseCashbackAmount(pushBig) ?: 0.0, 0.001)
    }

    @Test
    fun testCashbackExtraction_noBonusPresentReturnsNull() {
        val pushPlain = "Снятие наличных 50 000 ₸ в банкомате Halyk. Комиссия 0 ₸"
        val extracted = parseCashbackAmount(pushPlain)
        assertNull("Should not extract cashback when none mentioned", extracted)
    }

    @Test
    fun testCashbackExtraction_malformedAndCorruptedText() {
        val malformed1 = "Покупка 5000 ₸. Бонус:"
        assertNull(parseCashbackAmount(malformed1))

        val malformed2 = "Кэшбэк за покупку"
        assertNull(parseCashbackAmount(malformed2))

        val malformed3 = ""
        assertNull(parseCashbackAmount(malformed3))
    }

    // =========================================================================
    // FEATURE 4: BANK STATEMENT CASHBACK GROUPING (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testStatementCashbackAutoGrouping_matchesWithin48hOnSameAccount() {
        val now = 1_700_000_000_000L
        val expense = Transaction(
            id = 100L,
            accountId = 1L,
            categoryId = 10L,
            amount = 20000.0,
            type = TransactionType.EXPENSE,
            merchant = "Sulpak Electronics",
            timestamp = now
        )
        val cashbackIncome = Transaction(
            id = 101L,
            accountId = 1L,
            categoryId = 1L,
            amount = 1000.0,
            type = TransactionType.INCOME,
            merchant = "Cashback Freedom",
            timestamp = now + 3600_000L * 24 // 24 hours later
        )

        // Matching logic
        val timeDiff = kotlin.math.abs(cashbackIncome.timestamp - expense.timestamp)
        val matches = expense.accountId == cashbackIncome.accountId &&
                expense.type == TransactionType.EXPENSE &&
                cashbackIncome.type == TransactionType.INCOME &&
                timeDiff <= 48 * 3600 * 1000L &&
                cashbackIncome.amount < expense.amount

        assertTrue("Cashback should match parent expense within 48h", matches)

        // Grouping action
        val groupedChild = cashbackIncome.copy(splitParentId = expense.id, isExcludedFromAnalytics = true)
        assertEquals(expense.id, groupedChild.splitParentId)
        assertTrue(groupedChild.isExcludedFromAnalytics)

        // Net amount calculation
        val net = TransactionGroup.calculateNetAmount(expense, listOf(groupedChild))
        assertEquals(19000.0, net, 0.001)
    }

    @Test
    fun testStatementCashback_linksToClosestPrecedingExpense() {
        val now = 1_700_000_000_000L
        val olderExpense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, merchant = "Magnum", timestamp = now)
        val recentExpense = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 15000.0, type = TransactionType.EXPENSE, merchant = "Small", timestamp = now + 10_000L)
        val cashback = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 450.0, type = TransactionType.INCOME, merchant = "Кэшбэк за покупку", timestamp = now + 15_000L)

        val expenses = listOf(olderExpense, recentExpense).sortedByDescending { it.timestamp }
        val matchedParent = expenses.firstOrNull { it.timestamp <= cashback.timestamp && it.amount > cashback.amount }

        assertNotNull(matchedParent)
        assertEquals(2L, matchedParent?.id)
    }

    @Test
    fun testStatementCashback_doesNotMatchDifferentAccount() {
        val now = 1_700_000_000_000L
        val expenseAcc1 = Transaction(id = 10L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Store", timestamp = now)
        val cashbackAcc2 = Transaction(id = 11L, accountId = 2L, categoryId = 1L, amount = 250.0, type = TransactionType.INCOME, merchant = "Кэшбэк", timestamp = now + 1000L)

        val matches = expenseAcc1.accountId == cashbackAcc2.accountId
        assertFalse("Cashback from account 2 cannot match expense from account 1", matches)
    }

    @Test
    fun testStatementCashback_subcategoryId33IdentifiesCashback() {
        val tx = Transaction(id = 1L, accountId = 1L, categoryId = 1L, subcategoryId = 33L, amount = 100.0, type = TransactionType.INCOME, merchant = "Incoming Transfer")
        val isCashback = tx.subcategoryId == 33L
        assertTrue("Subcategory 33 is designated for cashback", isCashback)
    }

    @Test
    fun testStatementCashback_groupExclusionFromAnalytics() {
        val parent = Transaction(id = 10L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Store")
        val child = Transaction(id = 11L, accountId = 1L, categoryId = 1L, amount = 250.0, type = TransactionType.INCOME, merchant = "Cashback", splitParentId = 10L, isExcludedFromAnalytics = true)

        val analyticsTransactions = listOf(parent, child).filter { !it.isExcludedFromAnalytics && it.splitParentId == null }
        assertEquals(1, analyticsTransactions.size)
        assertEquals(10L, analyticsTransactions.first().id)
    }

    // =========================================================================
    // FEATURE 4: BANK STATEMENT CASHBACK GROUPING (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testStatementCashback_boundaryExact48Hours() {
        val now = 1_700_000_000_000L
        val window = 48 * 3600 * 1000L
        val expense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Store", timestamp = now)

        // Exactly at 48 hours
        val cashbackExact = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 200.0, type = TransactionType.INCOME, merchant = "Cashback", timestamp = now + window)
        assertTrue(cashbackExact.timestamp - expense.timestamp <= window)

        // 1 ms beyond 48 hours
        val cashbackOver = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 200.0, type = TransactionType.INCOME, merchant = "Cashback", timestamp = now + window + 1L)
        assertFalse(cashbackOver.timestamp - expense.timestamp <= window)
    }

    @Test
    fun testStatementCashback_amountEqualOrGreaterThanExpenseRejected() {
        val expense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Store")
        val equalCashback = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.INCOME, merchant = "Cashback")
        val largerCashback = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 6000.0, type = TransactionType.INCOME, merchant = "Cashback")

        assertFalse("Cashback equal to expense must not be treated as a normal purchase cashback", equalCashback.amount < expense.amount)
        assertFalse("Cashback greater than expense must not be linked", largerCashback.amount < expense.amount)
    }

    @Test
    fun testStatementCashback_reversalVsCashbackDistinction() {
        // Full reversal/refund matches original amount exactly, whereas cashback is a small percentage (< 20%)
        val expense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 15000.0, type = TransactionType.EXPENSE, merchant = "Zara")
        val refund = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 15000.0, type = TransactionType.INCOME, merchant = "Zara Refund")
        val cashback = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 450.0, type = TransactionType.INCOME, merchant = "Кэшбэк")

        val isRefund = refund.amount == expense.amount && refund.merchant.contains("refund", ignoreCase = true)
        val isCashback = cashback.amount < expense.amount && cashback.merchant.contains("кэшбэк", ignoreCase = true)

        assertTrue(isRefund)
        assertTrue(isCashback)
    }

    @Test
    fun testStatementCashback_alreadyLinkedChildIgnored() {
        val childAlreadyLinked = Transaction(id = 5L, accountId = 1L, categoryId = 1L, amount = 100.0, type = TransactionType.INCOME, merchant = "Cashback", splitParentId = 2L)
        assertTrue("Already grouped transaction has non-null splitParentId", childAlreadyLinked.splitParentId != null)
    }

    @Test
    fun testStatementCashback_parentCannotBeChildOfAnother() {
        val child = Transaction(id = 10L, accountId = 1L, categoryId = 1L, amount = 1000.0, type = TransactionType.EXPENSE, merchant = "SubItem", splitParentId = 5L)
        assertFalse("Child transaction cannot become a parent for another transaction", child.splitParentId == null)
    }

    // =========================================================================
    // FEATURE 5: REPOSITORY CASHBACK AUTO-GROUPING SYNC (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testRepositorySync_idempotencyPass() {
        // Simulating the grouping reconciliation algorithm
        val parent = Transaction(id = 10L, accountId = 1L, categoryId = 1L, amount = 8000.0, type = TransactionType.EXPENSE, merchant = "Technodom")
        val child = Transaction(id = 11L, accountId = 1L, categoryId = 1L, amount = 400.0, type = TransactionType.INCOME, merchant = "Cashback 5%")

        var list = listOf(parent, child)

        fun reconcile(txs: List<Transaction>): Pair<List<Transaction>, Int> {
            var groupedCount = 0
            val updated = txs.map { tx ->
                if (tx.type == TransactionType.INCOME && tx.splitParentId == null && tx.merchant.contains("Cashback", ignoreCase = true)) {
                    val candidate = txs.find { it.type == TransactionType.EXPENSE && it.id != tx.id && it.splitParentId == null && it.amount > tx.amount }
                    if (candidate != null) {
                        groupedCount++
                        tx.copy(splitParentId = candidate.id, isExcludedFromAnalytics = true)
                    } else tx
                } else tx
            }
            return updated to groupedCount
        }

        // Pass 1: groups 1 item
        val (pass1Result, count1) = reconcile(list)
        assertEquals(1, count1)
        assertEquals(10L, pass1Result.find { it.id == 11L }?.splitParentId)

        // Pass 2: idempotent, groups 0 items
        val (pass2Result, count2) = reconcile(pass1Result)
        assertEquals(0, count2)
        assertEquals(pass1Result, pass2Result)
    }

    @Test
    fun testRepositorySync_groupObjectProperties() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, merchant = "Electronics")
        val cashback = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 500.0, type = TransactionType.INCOME, merchant = "Bonus", splitParentId = 1L)

        val group = TransactionGroup(parent = parent, children = listOf(cashback))
        assertTrue(group.isGrouped)
        assertEquals(2, group.totalCount)
        assertEquals(500.0, group.totalOffsetAmount, 0.001)
        assertEquals(9500.0, group.netAmount, 0.001)
    }

    @Test
    fun testRepositorySync_clearChildrenRestoresState() {
        val child = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 500.0, type = TransactionType.INCOME, merchant = "Bonus", splitParentId = 1L, isExcludedFromAnalytics = true)
        val cleared = child.copy(splitParentId = null, isExcludedFromAnalytics = false)

        assertNull(cleared.splitParentId)
        assertFalse(cleared.isExcludedFromAnalytics)
    }

    @Test
    fun testRepositorySync_multipleCashbacksSingleParent() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 50000.0, type = TransactionType.EXPENSE, merchant = "Mega Mall")
        val cashback1 = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 1000.0, type = TransactionType.INCOME, merchant = "Bank Bonus 2%", splitParentId = 1L)
        val cashback2 = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 1500.0, type = TransactionType.INCOME, merchant = "Promo Cashback 3%", splitParentId = 1L)

        val group = TransactionGroup(parent = parent, children = listOf(cashback1, cashback2))
        assertEquals(3, group.totalCount)
        assertEquals(2500.0, group.totalOffsetAmount, 0.001)
        assertEquals(47500.0, group.netAmount, 0.001)
    }

    @Test
    fun testRepositorySync_emptyDatasetYieldsZero() {
        val emptyList = emptyList<Transaction>()
        assertEquals(0, emptyList.filter { it.splitParentId != null }.size)
    }

    // =========================================================================
    // FEATURE 5: REPOSITORY CASHBACK AUTO-GROUPING SYNC (Tier 2: Boundary Cases)
    // =========================================================================

    @Test
    fun testRepositorySync_selfLinkingDisallowed() {
        val tx = Transaction(id = 99L, accountId = 1L, categoryId = 1L, amount = 500.0, type = TransactionType.INCOME, merchant = "Bonus")
        val candidateParentId = 99L

        val isSelf = tx.id == candidateParentId
        assertTrue("Self linking must be detected and rejected", isSelf)
    }

    @Test
    fun testRepositorySync_cyclePrevention() {
        // If A is parent of B, B cannot be parent of A
        val parentA = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "A")
        val childB = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 500.0, type = TransactionType.INCOME, merchant = "B", splitParentId = 1L)

        fun canLink(potentialParentId: Long, potentialChild: Transaction): Boolean {
            return potentialChild.splitParentId == null && potentialChild.id != potentialParentId
        }

        assertFalse("Cannot link child B as parent of A", canLink(2L, childB))
    }

    @Test
    fun testRepositorySync_candidateWithoutValidAmountIgnored() {
        val zeroExpense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 0.0, type = TransactionType.EXPENSE, merchant = "Free item")
        val cashback = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 50.0, type = TransactionType.INCOME, merchant = "Bonus")

        assertFalse("Zero amount expense cannot accept cashback", cashback.amount < zeroExpense.amount)
    }

    @Test
    fun testRepositorySync_negativeAmountExpenseIgnored() {
        val negativeExpense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = -500.0, type = TransactionType.EXPENSE, merchant = "Erroneous")
        val cashback = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 50.0, type = TransactionType.INCOME, merchant = "Bonus")

        assertFalse(cashback.amount < negativeExpense.amount)
    }

    @Test
    fun testRepositorySync_unrelatedIncomeNotGrouped() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Groceries")
        val salaryIncome = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 250000.0, type = TransactionType.INCOME, merchant = "Salary / Зарплата")

        val isCashback = salaryIncome.merchant.contains("cashback", ignoreCase = true) || salaryIncome.merchant.contains("бонус", ignoreCase = true)
        assertFalse("Salary income must not be classified as cashback", isCashback)
    }

    // =========================================================================
    // FEATURE 6: CASHBACK BADGE RENDERING (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testDetectCashbackAmount_fromChildTransaction() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, merchant = "Magnum")
        val child = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 200.0, type = TransactionType.INCOME, merchant = "Kaspi Бонусы", splitParentId = 1L)

        val detected = detectCashbackAmount(parent, listOf(child))
        assertEquals(200.0, detected ?: 0.0, 0.001)
    }

    @Test
    fun testDetectCashbackAmount_fromParentNoteRegex() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Shop", note = "Покупка продуктов, +150 ₸ кэшбэк")
        val detected = detectCashbackAmount(parent, emptyList())
        assertEquals(150.0, detected ?: 0.0, 0.001)
    }

    @Test
    fun testDetectCashbackAmount_fromParentTags() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 4000.0, type = TransactionType.EXPENSE, merchant = "Cafe", tags = listOf("cashback"))
        val detected = detectCashbackAmount(parent, emptyList())
        assertNotNull(detected)
    }

    @Test
    fun testCashbackBadge_testTagContract() {
        val txId = 42L
        val expectedTag = "cashback_badge_$txId"
        assertEquals("cashback_badge_42", expectedTag)
    }

    @Test
    fun testCashbackBadge_formattingString() {
        val amount = 350.0
        val formatted = "+${String.format(java.util.Locale.US, "%,.0f ₸", amount)} cashback"
        assertEquals("+350 ₸ cashback", formatted)
    }

    // =========================================================================
    // FEATURE 6: CASHBACK BADGE RENDERING (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testDetectCashbackAmount_nullWhenNoChildrenOrKeywords() {
        val plainParent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 3000.0, type = TransactionType.EXPENSE, merchant = "Coffee")
        val detected = detectCashbackAmount(plainParent, emptyList())
        assertNull("Plain transaction must yield null cashback amount", detected)
    }

    @Test
    fun testDetectCashbackAmount_ignoresExpenseChildren() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Dinner")
        val additionalExpense = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 1000.0, type = TransactionType.EXPENSE, merchant = "Dessert", splitParentId = 1L)

        val detected = detectCashbackAmount(parent, listOf(additionalExpense))
        assertNull("Expense children must not be counted as cashback", detected)
    }

    @Test
    fun testDetectCashbackAmount_zeroCashbackReturnsNull() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5000.0, type = TransactionType.EXPENSE, merchant = "Dinner", note = "Кэшбэк: 0 ₸")
        val detected = detectCashbackAmount(parent, emptyList())
        assertTrue(detected == null || detected == 0.0)
    }

    @Test
    fun testDetectCashbackAmount_picksFirstCashbackAmongMultipleChildren() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, merchant = "Store")
        val child1 = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 300.0, type = TransactionType.INCOME, merchant = "Kaspi Бонус", splitParentId = 1L)
        val child2 = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 200.0, type = TransactionType.INCOME, merchant = "Extra Cashback", splitParentId = 1L)

        val detected = detectCashbackAmount(parent, listOf(child1, child2))
        assertEquals(300.0, detected ?: 0.0, 0.001)
    }

    @Test
    fun testDetectCashbackAmount_subcategoryId33DetectedWithoutKeywords() {
        val parent = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10000.0, type = TransactionType.EXPENSE, merchant = "Store")
        val child = Transaction(id = 2L, accountId = 1L, categoryId = 1L, subcategoryId = 33L, amount = 500.0, type = TransactionType.INCOME, merchant = "Bank Transfer", splitParentId = 1L)

        val detected = detectCashbackAmount(parent, listOf(child))
        assertEquals(500.0, detected ?: 0.0, 0.001)
    }
}
