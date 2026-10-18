package app.dapter.finance

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.detectCashbackAmount
import app.dapter.finance.presentation.components.formatRelativeDateTitle
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class Milestone3EmpiricalChallengeTest {

    private val stringsEn = AppStrings(AppLanguage.ENGLISH)
    private val stringsRu = AppStrings(AppLanguage.RUSSIAN)
    private val stringsKz = AppStrings(AppLanguage.KAZAKH)
    private val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }

    // =========================================================================
    // 1. DATE GROUPING & RELATIVE HEADERS BOUNDARY TESTS
    // =========================================================================

    @Test
    fun testDateGrouping_midnightBoundaryPrecision() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 15, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val timestampBeforeMidnight = cal.timeInMillis

        cal.add(Calendar.MILLISECOND, 1) // 2026-10-16 00:00:00.000
        val timestampAfterMidnight = cal.timeInMillis

        val tx1 = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 100.0, type = TransactionType.EXPENSE, merchant = "Tx Pre Midnight", timestamp = timestampBeforeMidnight)
        val tx2 = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 200.0, type = TransactionType.EXPENSE, merchant = "Tx Post Midnight", timestamp = timestampAfterMidnight)

        val txList = listOf(tx1, tx2)
        val grouped = txList
            .sortedByDescending { it.timestamp }
            .groupBy { tx -> dayKeyFormat.format(Date(tx.timestamp)) }

        assertEquals("Must be grouped into exactly 2 distinct day buckets across midnight", 2, grouped.size)
        assertTrue("Contains 2026-10-15 bucket", grouped.containsKey("2026-10-15"))
        assertTrue("Contains 2026-10-16 bucket", grouped.containsKey("2026-10-16"))

        // First group in descending order should be 2026-10-16
        val keysInOrder = grouped.keys.toList()
        assertEquals("2026-10-16", keysInOrder[0])
        assertEquals("2026-10-15", keysInOrder[1])
    }

    @Test
    fun testDateGrouping_leapYearAndMonthTransition() {
        val cal = Calendar.getInstance().apply {
            set(2024, Calendar.FEBRUARY, 28, 12, 0, 0)
        }
        val tFeb28 = cal.timeInMillis

        cal.set(2024, Calendar.FEBRUARY, 29, 12, 0, 0)
        val tFeb29 = cal.timeInMillis

        cal.set(2024, Calendar.MARCH, 1, 12, 0, 0)
        val tMar1 = cal.timeInMillis

        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10.0, type = TransactionType.EXPENSE, merchant = "Feb 28", timestamp = tFeb28),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 20.0, type = TransactionType.EXPENSE, merchant = "Feb 29", timestamp = tFeb29),
            Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 30.0, type = TransactionType.EXPENSE, merchant = "Mar 1", timestamp = tMar1)
        )

        val grouped = txs
            .sortedByDescending { it.timestamp }
            .groupBy { tx -> dayKeyFormat.format(Date(tx.timestamp)) }

        assertEquals(3, grouped.size)
        assertTrue(grouped.containsKey("2024-02-28"))
        assertTrue(grouped.containsKey("2024-02-29"))
        assertTrue(grouped.containsKey("2024-03-01"))
    }

    @Test
    fun testFormatRelativeDateTitle_crossYearBoundary() {
        val calNow = Calendar.getInstance()
        val currentYear = calNow.get(Calendar.YEAR)

        // Same year date (e.g. 5 months ago)
        val calSameYear = Calendar.getInstance().apply {
            set(Calendar.MONTH, (calNow.get(Calendar.MONTH) + 6) % 12)
            set(Calendar.DAY_OF_MONTH, 10)
        }
        val sameYearTitle = formatRelativeDateTitle(
            firstDate = calSameYear.time,
            dayKey = dayKeyFormat.format(calSameYear.time),
            todayKey = "2099-01-01",
            yesterdayKey = "2099-01-02",
            strings = stringsEn
        )
        // If same year, year number should NOT be appended ("d MMMM")
        assertFalse("Same year title should not include year string", sameYearTitle.contains(currentYear.toString()))

        // Previous year date
        val calPrevYear = Calendar.getInstance().apply {
            set(currentYear - 1, Calendar.DECEMBER, 25)
        }
        val prevYearTitle = formatRelativeDateTitle(
            firstDate = calPrevYear.time,
            dayKey = dayKeyFormat.format(calPrevYear.time),
            todayKey = "2099-01-01",
            yesterdayKey = "2099-01-02",
            strings = stringsEn
        )
        // Previous year MUST include year string ("d MMMM yyyy")
        assertTrue("Previous year title must include year string", prevYearTitle.contains((currentYear - 1).toString()))
    }

    @Test
    fun testFormatRelativeDateTitle_kazakhLocalization() {
        val now = Date()
        val todayKey = dayKeyFormat.format(now)

        val calYesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayDate = calYesterday.time
        val yesterdayKey = dayKeyFormat.format(yesterdayDate)

        val yesterdayTitleKz = formatRelativeDateTitle(
            firstDate = yesterdayDate,
            dayKey = yesterdayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsKz
        )
        assertEquals("Кеше", yesterdayTitleKz)

        val todayTitleKz = formatRelativeDateTitle(
            firstDate = now,
            dayKey = todayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsKz
        )
        assertTrue(todayTitleKz.startsWith("Бүгін"))
    }

    // =========================================================================
    // 2. MULTI-CURRENCY EXCHANGE RATE & DAILY NET BALANCE CALCULATIONS
    // =========================================================================

    @Test
    fun testMultiCurrency_whitespaceAndCaseInsensitivity() {
        val state = MainUiState(
            exchangeRates = mapOf("USD" to 500.0, "EUR" to 540.0)
        )

        // Lowercase "usd"
        val txLower = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10.0, currency = "usd", type = TransactionType.EXPENSE, merchant = "Lower Usd", timestamp = 1000L)
        assertEquals(5000.0, state.effectiveTxAmountInKzt(txLower), 0.001)

        // Padded whitespace " EUR "
        val txPadded = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 10.0, currency = "  EUR  ", type = TransactionType.EXPENSE, merchant = "Padded Eur", timestamp = 1000L)
        assertEquals(5400.0, state.effectiveTxAmountInKzt(txPadded), 0.001)

        // Empty currency string -> treated as KZT
        val txEmpty = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 3000.0, currency = "", type = TransactionType.EXPENSE, merchant = "Empty Curr", timestamp = 1000L)
        assertEquals(3000.0, state.effectiveTxAmountInKzt(txEmpty), 0.001)

        // Unknown currency -> fallback to 1.0 without crashing
        val txUnknown = Transaction(id = 4L, accountId = 1L, categoryId = 1L, amount = 100.0, currency = "XYZ", type = TransactionType.EXPENSE, merchant = "Unknown Curr", timestamp = 1000L)
        assertEquals(100.0, state.effectiveTxAmountInKzt(txUnknown), 0.001)
    }

    @Test
    fun testMultiCurrency_dailyNetBalanceWithMixedTypesAndTransfers() {
        val state = MainUiState(
            exchangeRates = mapOf("USD" to 500.0, "EUR" to 550.0, "RUB" to 5.0)
        )

        val txSalary = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 200.0, currency = "EUR", type = TransactionType.INCOME, merchant = "Salary EUR", timestamp = 1000L) // +110,000 KZT
        val txExpenseUsd = Transaction(id = 2L, accountId = 1L, categoryId = 2L, amount = 100.0, currency = "USD", type = TransactionType.EXPENSE, merchant = "Expense USD", timestamp = 1001L) // -50,000 KZT
        val txExpenseKzt = Transaction(id = 3L, accountId = 1L, categoryId = 3L, amount = 15000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Expense KZT", timestamp = 1002L) // -15,000 KZT
        val txTransfer = Transaction(id = 4L, accountId = 1L, toAccountId = 2L, categoryId = 0L, amount = 500000.0, currency = "KZT", type = TransactionType.TRANSFER, merchant = "Transfer internal", timestamp = 1003L) // 0.0

        val dayTxs = listOf(txSalary, txExpenseUsd, txExpenseKzt, txTransfer)

        val dailyNet = dayTxs.sumOf { tx ->
            val amt = state.effectiveTxAmountInKzt(tx)
            when (tx.type) {
                TransactionType.INCOME -> amt
                TransactionType.EXPENSE -> -amt
                TransactionType.TRANSFER -> 0.0
            }
        }

        // Expected: +110,000 - 50,000 - 15,000 + 0 = +45,000 KZT
        assertEquals(45000.0, dailyNet, 0.001)
    }

    @Test
    fun testDailyNetBalance_compositeGroupParentWithChildNoDoubleCount() {
        val parentTx = Transaction(
            id = 10L,
            accountId = 1L,
            categoryId = 10L,
            amount = 15000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Dinner",
            timestamp = 1000L
        )
        val colleagueRepaymentChild = Transaction(
            id = 11L,
            accountId = 1L,
            categoryId = 10L,
            amount = 5000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            merchant = "Colleague Repayment",
            splitParentId = 10L,
            timestamp = 1001L
        )

        val state = MainUiState(
            transactions = listOf(parentTx, colleagueRepaymentChild)
        )

        // 1. In filteredTransactions, child transaction MUST be excluded
        val filtered = state.filteredTransactions
        assertEquals("Filtered transactions must contain only parent, not split child", 1, filtered.size)
        assertEquals(10L, filtered.first().id)

        // 2. Parent's effective amount in KZT must reflect the offset: 15,000 - 5,000 = 10,000
        val effectiveAmt = state.effectiveTxAmountInKzt(parentTx)
        assertEquals(10000.0, effectiveAmt, 0.001)

        // 3. Daily net balance for the parent group
        val dailyNet = filtered.sumOf { tx ->
            val amt = state.effectiveTxAmountInKzt(tx)
            when (tx.type) {
                TransactionType.INCOME -> amt
                TransactionType.EXPENSE -> -amt
                TransactionType.TRANSFER -> 0.0
            }
        }
        assertEquals(-10000.0, dailyNet, 0.001)
    }

    @Test
    fun testDailyNetBalance_epsilonAroundZero() {
        // Test near-zero net balance (e.g. 0.003 or -0.002)
        val posEpsilon = 0.003
        val negEpsilon = -0.002
        val zero = 0.0

        fun getPillText(netBalance: Double): String {
            val absNet = kotlin.math.abs(netBalance)
            val formattedNet = String.format(Locale.US, "%,.0f ₸", absNet)
            return when {
                netBalance > 0.005 -> "+$formattedNet"
                netBalance < -0.005 -> "-$formattedNet"
                else -> "0 ₸"
            }
        }

        assertEquals("0 ₸", getPillText(posEpsilon))
        assertEquals("0 ₸", getPillText(negEpsilon))
        assertEquals("0 ₸", getPillText(zero))
        assertTrue(getPillText(100.0).startsWith("+"))
        assertTrue(getPillText(-100.0).startsWith("-"))
    }

    // =========================================================================
    // 3. FILTERING ACROSS ACCOUNTS, CATEGORIES, AND SEARCH QUERY BOUNDARIES
    // =========================================================================

    @Test
    fun testFilter_accountSourceAndDestinationForTransfers() {
        val transferTx = Transaction(
            id = 1L,
            accountId = 10L,
            toAccountId = 20L,
            categoryId = 0L,
            amount = 50000.0,
            type = TransactionType.TRANSFER,
            merchant = "Card transfer",
            timestamp = 1000L
        )
        val regularTx = Transaction(
            id = 2L,
            accountId = 10L,
            categoryId = 1L,
            amount = 1000.0,
            type = TransactionType.EXPENSE,
            merchant = "Grocery store",
            timestamp = 1000L
        )

        val txs = listOf(transferTx, regularTx)

        // Filter for Account 10 (source) -> matches both
        val stateAcc10 = MainUiState(transactions = txs, selectedAccountId = 10L)
        assertEquals(2, stateAcc10.filteredTransactions.size)

        // Filter for Account 20 (destination) -> matches only transfer
        val stateAcc20 = MainUiState(transactions = txs, selectedAccountId = 20L)
        assertEquals(1, stateAcc20.filteredTransactions.size)
        assertEquals(1L, stateAcc20.filteredTransactions.first().id)

        // Filter for Account 30 (unrelated) -> matches neither
        val stateAcc30 = MainUiState(transactions = txs, selectedAccountId = 30L)
        assertEquals(0, stateAcc30.filteredTransactions.size)
    }

    @Test
    fun testFilter_searchQueryWithRegexSpecialCharsAndWhitespace() {
        val txSpecial = Transaction(
            id = 1L,
            accountId = 1L,
            categoryId = 1L,
            amount = 100.0,
            type = TransactionType.EXPENSE,
            merchant = "Shop [Special] (50% Off) + $ * ? ^",
            note = "C++ & Regex *.*",
            tags = listOf("item+1", "special[tag]"),
            timestamp = 1000L
        )

        val state = MainUiState(
            transactions = listOf(txSpecial),
            searchQuery = "  [Special]  " // Regex brackets + whitespace
        )

        // Must match without PatternSyntaxException or regex failure
        val results = state.filteredTransactions
        assertEquals(1, results.size)
        assertEquals(1L, results.first().id)

        // Search for "+"
        val statePlus = MainUiState(transactions = listOf(txSpecial), searchQuery = "+")
        assertEquals(1, statePlus.filteredTransactions.size)

        // Search for "*"
        val stateStar = MainUiState(transactions = listOf(txSpecial), searchQuery = "*")
        assertEquals(1, stateStar.filteredTransactions.size)

        // Search for non-matching regex character
        val stateNonMatch = MainUiState(transactions = listOf(txSpecial), searchQuery = "^NonExistent")
        assertEquals(0, stateNonMatch.filteredTransactions.size)
    }

    @Test
    fun testFilter_searchQueryMatchesCategoryAndSubcategoryName() {
        val category = Category(id = 55L, name = "Здоровье и Аптека", iconName = "Med", colorHex = "#000", type = TransactionType.EXPENSE)
        val subcategory = Subcategory(id = 88L, categoryId = 55L, name = "Витамины")
        val tx = Transaction(
            id = 1L,
            accountId = 1L,
            categoryId = 55L,
            subcategoryId = 88L,
            amount = 3500.0,
            type = TransactionType.EXPENSE,
            merchant = "Europharma", // Merchant name does not contain "Аптека" or "Витамины"
            timestamp = 1000L
        )

        val stateBase = MainUiState(
            transactions = listOf(tx),
            categories = listOf(category),
            subcategories = listOf(subcategory)
        )

        // Search by category name "аптека"
        val stateCatSearch = stateBase.copy(searchQuery = "аптека")
        assertEquals(1, stateCatSearch.filteredTransactions.size)

        // Search by subcategory name "витамины"
        val stateSubSearch = stateBase.copy(searchQuery = "витамины")
        assertEquals(1, stateSubSearch.filteredTransactions.size)

        // Search by merchant name "euro"
        val stateMerchantSearch = stateBase.copy(searchQuery = "euro")
        assertEquals(1, stateMerchantSearch.filteredTransactions.size)
    }

    @Test
    fun testFilter_searchMatchesChildTransactionFields() {
        val parentTx = Transaction(
            id = 100L,
            accountId = 1L,
            categoryId = 1L,
            amount = 20000.0,
            type = TransactionType.EXPENSE,
            merchant = "Dostyk Plaza",
            timestamp = 1000L
        )
        val childTx = Transaction(
            id = 101L,
            accountId = 1L,
            categoryId = 1L,
            amount = 10000.0,
            type = TransactionType.INCOME,
            merchant = "Zara Refund",
            note = "Returned shirt",
            tags = listOf("refund"),
            splitParentId = 100L,
            timestamp = 1001L
        )

        val state = MainUiState(
            transactions = listOf(parentTx, childTx)
        )

        // Query "Zara" - parent does NOT have "Zara", but child does
        val stateChildMerchant = state.copy(searchQuery = "Zara")
        val results = stateChildMerchant.filteredTransactions
        assertEquals("Parent transaction should match when child transaction matches query", 1, results.size)
        assertEquals(100L, results.first().id)

        // Query "Returned" - from child note
        val stateChildNote = state.copy(searchQuery = "Returned")
        assertEquals(1, stateChildNote.filteredTransactions.size)

        // Query "refund" - from child tag
        val stateChildTag = state.copy(searchQuery = "refund")
        assertEquals(1, stateChildTag.filteredTransactions.size)
    }

    @Test
    fun testFilter_dateRangeCustomInvertedBoundary() {
        val tx = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 100.0, type = TransactionType.EXPENSE, merchant = "Test Inverted", timestamp = 1000L)

        // Inverted range: start is AFTER end (e.g. start = 2000, end = 500)
        val stateInverted = MainUiState(
            transactions = listOf(tx),
            selectedDateRange = DateRangeFilter.CUSTOM,
            customDateRangeStart = 2000L,
            customDateRangeEnd = 500L
        )

        // Should cleanly return empty list without throwing exception
        val results = stateInverted.filteredTransactions
        assertEquals(0, results.size)
    }
}
