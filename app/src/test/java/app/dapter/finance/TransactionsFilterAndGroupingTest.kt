package app.dapter.finance

import androidx.compose.ui.graphics.Color
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.detectCashbackAmount
import app.dapter.finance.presentation.components.formatRelativeDateTitle
import app.dapter.finance.presentation.components.getBankBrandColor
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.BerekeGreen
import app.dapter.finance.ui.theme.CashIndigo
import app.dapter.finance.ui.theme.EurasianBlue
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.JusanOrange
import app.dapter.finance.ui.theme.KaspiRed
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

class TransactionsFilterAndGroupingTest {

    private val stringsRu = AppStrings(AppLanguage.RUSSIAN)
    private val stringsEn = AppStrings(AppLanguage.ENGLISH)
    private val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    @Test
    fun testFormatRelativeDateTitle_todayAndYesterday() {
        val now = Date()
        val todayKey = dayKeyFormat.format(now)

        val calYesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayDate = calYesterday.time
        val yesterdayKey = dayKeyFormat.format(yesterdayDate)

        // Today
        val todayTitleEn = formatRelativeDateTitle(
            firstDate = now,
            dayKey = todayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsEn
        )
        assertTrue("Today title should start with Today", todayTitleEn.startsWith("Today"))

        val todayTitleRu = formatRelativeDateTitle(
            firstDate = now,
            dayKey = todayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsRu
        )
        assertTrue("Today title in Russian should start with Сегодня", todayTitleRu.startsWith("Сегодня"))

        // Yesterday
        val yesterdayTitleEn = formatRelativeDateTitle(
            firstDate = yesterdayDate,
            dayKey = yesterdayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsEn
        )
        assertEquals("Yesterday", yesterdayTitleEn)

        val yesterdayTitleRu = formatRelativeDateTitle(
            firstDate = yesterdayDate,
            dayKey = yesterdayKey,
            todayKey = todayKey,
            yesterdayKey = yesterdayKey,
            strings = stringsRu
        )
        assertEquals("Вчера", yesterdayTitleRu)
    }

    @Test
    fun testDetectCashbackAmount_fromChildrenAndNotes() {
        val parentTx = Transaction(
            id = 1L,
            accountId = 10L,
            categoryId = 1L,
            amount = 5000.0,
            type = TransactionType.EXPENSE,
            merchant = "Magnum",
            timestamp = System.currentTimeMillis()
        )

        // 1. With explicit cashback child
        val cashbackChild = Transaction(
            id = 2L,
            accountId = 10L,
            categoryId = 1L,
            amount = 150.0,
            type = TransactionType.INCOME,
            merchant = "Кэшбэк за покупку",
            timestamp = System.currentTimeMillis()
        )
        val detectedFromChild = detectCashbackAmount(parentTx, listOf(cashbackChild))
        assertEquals(150.0, detectedFromChild ?: 0.0, 0.001)

        // 2. From note with regex
        val txWithNote = parentTx.copy(note = "Покупка продуктов, +250 ₸ кэшбэк")
        val detectedFromNote = detectCashbackAmount(txWithNote, emptyList())
        assertEquals(250.0, detectedFromNote ?: 0.0, 0.001)

        // 3. From tags
        val txWithTag = parentTx.copy(tags = listOf("cashback"))
        val detectedFromTag = detectCashbackAmount(txWithTag, emptyList())
        assertNotNull(detectedFromTag)

        // 4. Without cashback
        val plainTx = parentTx.copy(note = "Обычная покупка", tags = emptyList())
        val detectedPlain = detectCashbackAmount(plainTx, emptyList())
        assertNull(detectedPlain)
    }

    @Test
    fun testGetBankBrandColor_matchesBrandTokens() {
        assertEquals(KaspiRed, getBankBrandColor(BankBrand.KASPI))
        assertEquals(HalykGreen, getBankBrandColor(BankBrand.HALYK))
        assertEquals(FreedomTeal, getBankBrandColor(BankBrand.FREEDOM))
        assertEquals(ForteMaroon, getBankBrandColor(BankBrand.FORTE))
        assertEquals(JusanOrange, getBankBrandColor(BankBrand.JUSAN))
        assertEquals(BerekeGreen, getBankBrandColor(BankBrand.BEREKE))
        assertEquals(EurasianBlue, getBankBrandColor(BankBrand.EUBANK))
        assertEquals(CashIndigo, getBankBrandColor(BankBrand.CASH))
    }

    @Test
    fun testDailyNetBalanceCalculation() {
        val state = MainUiState(
            exchangeRates = mapOf("USD" to 500.0, "EUR" to 540.0, "RUB" to 5.2)
        )

        val tx1 = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 15000.0, type = TransactionType.INCOME, merchant = "Salary", timestamp = 1000L)
        val tx2 = Transaction(id = 2L, accountId = 1L, categoryId = 2L, amount = 4500.0, type = TransactionType.EXPENSE, merchant = "Groceries", timestamp = 1001L)
        val tx3 = Transaction(id = 3L, accountId = 1L, categoryId = 3L, amount = 2000.0, type = TransactionType.TRANSFER, merchant = "Card to Card", timestamp = 1002L)

        val dayTxs = listOf(tx1, tx2, tx3)
        val netTotal = dayTxs.sumOf { tx ->
            val amt = state.effectiveTxAmountInKzt(tx)
            when (tx.type) {
                TransactionType.INCOME -> amt
                TransactionType.EXPENSE -> -amt
                TransactionType.TRANSFER -> 0.0
            }
        }

        // 15000 - 4500 + 0 = 10500
        assertEquals(10500.0, netTotal, 0.001)
    }

    @Test
    fun testMultiCurrencyConversion_inEffectiveAmount() {
        val state = MainUiState(
            exchangeRates = mapOf("USD" to 500.0, "EUR" to 540.0)
        )

        val foreignTx = Transaction(
            id = 10L,
            accountId = 1L,
            categoryId = 1L,
            amount = 20.0,
            currency = "USD",
            type = TransactionType.EXPENSE,
            merchant = "Amazon US",
            timestamp = 1000L
        )

        val convertedAmount = state.effectiveTxAmountInKzt(foreignTx)
        assertEquals(10000.0, convertedAmount, 0.001)
    }

    @Test
    fun testFilteringTransactions_byAccountCategoryAndSearch() {
        val tx1 = Transaction(id = 1L, accountId = 10L, categoryId = 100L, amount = 1000.0, type = TransactionType.EXPENSE, merchant = "Starbucks Coffee", note = "Latte", tags = listOf("coffee"))
        val tx2 = Transaction(id = 2L, accountId = 20L, categoryId = 200L, amount = 2000.0, type = TransactionType.EXPENSE, merchant = "Magnum Hyper", note = "Groceries", tags = listOf("food"))
        val tx3 = Transaction(id = 3L, accountId = 10L, categoryId = 200L, amount = 3000.0, type = TransactionType.EXPENSE, merchant = "Glovo Delivery", note = "Burger", tags = listOf("fastfood"))

        val allTxs = listOf(tx1, tx2, tx3)

        // Filter by account 10
        val byAccount = allTxs.filter { it.accountId == 10L }
        assertEquals(2, byAccount.size)

        // Filter by category 200
        val byCategory = allTxs.filter { it.categoryId == 200L }
        assertEquals(2, byCategory.size)

        // Search query "coffee"
        val query = "coffee"
        val searchResults = allTxs.filter { tx ->
            tx.merchant.contains(query, ignoreCase = true) ||
            tx.note.contains(query, ignoreCase = true) ||
            tx.tags.any { it.contains(query, ignoreCase = true) }
        }
        assertEquals(1, searchResults.size)
        assertEquals("Starbucks Coffee", searchResults.first().merchant)
    }

    // =========================================================================
    // EMPIRICAL CHALLENGE TESTS: BOUNDARY & ADVERSARIAL STRESS CASES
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

        val keysInOrder = grouped.keys.toList()
        assertEquals("2026-10-16", keysInOrder[0])
        assertEquals("2026-10-15", keysInOrder[1])
    }

    @Test
    fun testFormatRelativeDateTitle_crossYearBoundary() {
        val calNow = Calendar.getInstance()
        val currentYear = calNow.get(Calendar.YEAR)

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
        assertFalse("Same year title should not include year string", sameYearTitle.contains(currentYear.toString()))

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
        assertTrue("Previous year title must include year string", prevYearTitle.contains((currentYear - 1).toString()))
    }

    @Test
    fun testFormatRelativeDateTitle_kazakhLocalization() {
        val stringsKz = AppStrings(AppLanguage.KAZAKH)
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

    @Test
    fun testMultiCurrency_whitespaceAndCaseInsensitivity() {
        val state = MainUiState(
            exchangeRates = mapOf("USD" to 500.0, "EUR" to 540.0)
        )

        val txLower = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10.0, currency = "usd", type = TransactionType.EXPENSE, merchant = "Lower Usd", timestamp = 1000L)
        assertEquals(5000.0, state.effectiveTxAmountInKzt(txLower), 0.001)

        val txPadded = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 10.0, currency = "  EUR  ", type = TransactionType.EXPENSE, merchant = "Padded Eur", timestamp = 1000L)
        assertEquals(5400.0, state.effectiveTxAmountInKzt(txPadded), 0.001)

        val txEmpty = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 3000.0, currency = "", type = TransactionType.EXPENSE, merchant = "Empty Curr", timestamp = 1000L)
        assertEquals(3000.0, state.effectiveTxAmountInKzt(txEmpty), 0.001)

        val txUnknown = Transaction(id = 4L, accountId = 1L, categoryId = 1L, amount = 100.0, currency = "XYZ", type = TransactionType.EXPENSE, merchant = "Unknown Curr", timestamp = 1000L)
        assertEquals(100.0, state.effectiveTxAmountInKzt(txUnknown), 0.001)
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
            transactions = listOf(parentTx, colleagueRepaymentChild),
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        val filtered = state.filteredTransactions
        assertEquals("Filtered transactions must contain only parent, not split child", 1, filtered.size)
        assertEquals(10L, filtered.first().id)

        val effectiveAmt = state.effectiveTxAmountInKzt(parentTx)
        assertEquals(10000.0, effectiveAmt, 0.001)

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

        val stateAcc10 = MainUiState(transactions = txs, selectedAccountId = 10L, selectedDateRange = DateRangeFilter.ALL_TIME)
        assertEquals(2, stateAcc10.filteredTransactions.size)

        val stateAcc20 = MainUiState(transactions = txs, selectedAccountId = 20L, selectedDateRange = DateRangeFilter.ALL_TIME)
        assertEquals(1, stateAcc20.filteredTransactions.size)
        assertEquals(1L, stateAcc20.filteredTransactions.first().id)

        val stateAcc30 = MainUiState(transactions = txs, selectedAccountId = 30L, selectedDateRange = DateRangeFilter.ALL_TIME)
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
            searchQuery = "  [Special]  ",
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        val results = state.filteredTransactions
        assertEquals(1, results.size)
        assertEquals(1L, results.first().id)

        val statePlus = MainUiState(transactions = listOf(txSpecial), searchQuery = "+", selectedDateRange = DateRangeFilter.ALL_TIME)
        assertEquals(1, statePlus.filteredTransactions.size)

        val stateStar = MainUiState(transactions = listOf(txSpecial), searchQuery = "*", selectedDateRange = DateRangeFilter.ALL_TIME)
        assertEquals(1, stateStar.filteredTransactions.size)

        val stateNonMatch = MainUiState(transactions = listOf(txSpecial), searchQuery = "^NonExistent", selectedDateRange = DateRangeFilter.ALL_TIME)
        assertEquals(0, stateNonMatch.filteredTransactions.size)
    }

    @Test
    fun testFilter_searchQueryMatchesCategoryAndSubcategoryName() {
        val category = Category(id = 55L, name = "Здоровье и Аптека", iconName = "Med", colorHex = "#000", type = TransactionType.EXPENSE)
        val subcategory = app.dapter.finance.domain.model.Subcategory(id = 88L, categoryId = 55L, name = "Витамины")
        val tx = Transaction(
            id = 1L,
            accountId = 1L,
            categoryId = 55L,
            subcategoryId = 88L,
            amount = 3500.0,
            type = TransactionType.EXPENSE,
            merchant = "Europharma",
            timestamp = 1000L
        )

        val stateBase = MainUiState(
            transactions = listOf(tx),
            categories = listOf(category),
            subcategories = listOf(subcategory),
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        val stateCatSearch = stateBase.copy(searchQuery = "аптека")
        assertEquals(1, stateCatSearch.filteredTransactions.size)

        val stateSubSearch = stateBase.copy(searchQuery = "витамины")
        assertEquals(1, stateSubSearch.filteredTransactions.size)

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
            transactions = listOf(parentTx, childTx),
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        val stateChildMerchant = state.copy(searchQuery = "Zara")
        val results = stateChildMerchant.filteredTransactions
        assertEquals("Parent transaction should match when child transaction matches query", 1, results.size)
        assertEquals(100L, results.first().id)

        val stateChildNote = state.copy(searchQuery = "Returned")
        assertEquals(1, stateChildNote.filteredTransactions.size)

        val stateChildTag = state.copy(searchQuery = "refund")
        assertEquals(1, stateChildTag.filteredTransactions.size)
    }

    @Test
    fun testFilter_dateRangeCustomInvertedBoundary() {
        val tx = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 100.0, type = TransactionType.EXPENSE, merchant = "Test Inverted", timestamp = 1000L)

        val stateInverted = MainUiState(
            transactions = listOf(tx),
            selectedDateRange = app.dapter.finance.presentation.viewmodel.DateRangeFilter.CUSTOM,
            customDateRangeStart = 2000L,
            customDateRangeEnd = 500L
        )

        val results = stateInverted.filteredTransactions
        assertEquals(0, results.size)
    }
}

