package app.dapter.finance

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.detectCashbackAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsSubcategoryDistributionTest {

    private val categories = listOf(
        Category(id = 1L, name = "Food", iconName = "restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Transport", iconName = "directions_car", colorHex = "#2196F3", type = TransactionType.EXPENSE)
    )

    private val subcategories = listOf(
        Subcategory(id = 10L, categoryId = 1L, name = "Groceries", iconName = "shopping_cart"),
        Subcategory(id = 11L, categoryId = 1L, name = "Dining Out", iconName = "restaurant"),
        Subcategory(id = 20L, categoryId = 2L, name = "Taxi", iconName = "local_taxi")
    )

    @Test
    fun testSubcategoryDistributionCalculation_drilldownCategory() {
        val txs = listOf(
            Transaction(id = 1, amount = 6000.0, categoryId = 1L, subcategoryId = 10L, merchant = "Magnum", type = TransactionType.EXPENSE, accountId = 1L, timestamp = 1000L),
            Transaction(id = 2, amount = 4000.0, categoryId = 1L, subcategoryId = 11L, merchant = "Del Papa", type = TransactionType.EXPENSE, accountId = 1L, timestamp = 2000L),
            Transaction(id = 3, amount = 5000.0, categoryId = 2L, subcategoryId = 20L, merchant = "Yandex Go", type = TransactionType.EXPENSE, accountId = 1L, timestamp = 3000L)
        )

        val foodTxs = txs.filter { it.categoryId == 1L }
        val foodTotal = foodTxs.sumOf { it.amount }
        assertEquals(10000.0, foodTotal, 0.001)

        val subcategoryMap = subcategories.associateBy { it.id }
        val foodSubItems = foodTxs.groupBy { it.subcategoryId }
            .map { (subId, list) ->
                val sum = list.sumOf { it.amount }
                val pct = ((sum / foodTotal) * 100.0).toFloat()
                Pair(subcategoryMap[subId]?.name ?: "None", Pair(sum, pct))
            }
            .sortedByDescending { it.second.first }

        assertEquals(2, foodSubItems.size)
        assertEquals("Groceries", foodSubItems[0].first)
        assertEquals(6000.0, foodSubItems[0].second.first, 0.001)
        assertEquals(60f, foodSubItems[0].second.second, 0.01f)

        assertEquals("Dining Out", foodSubItems[1].first)
        assertEquals(4000.0, foodSubItems[1].second.first, 0.001)
        assertEquals(40f, foodSubItems[1].second.second, 0.01f)
    }

    @Test
    fun testSubcategoryDistributionCalculation_unassignedSubcategory() {
        val txs = listOf(
            Transaction(id = 1, amount = 7000.0, categoryId = 1L, subcategoryId = 10L, merchant = "Magnum", type = TransactionType.EXPENSE, accountId = 1L, timestamp = 1000L),
            Transaction(id = 2, amount = 3000.0, categoryId = 1L, subcategoryId = null, merchant = "Bazar", type = TransactionType.EXPENSE, accountId = 1L, timestamp = 2000L)
        )

        val foodTxs = txs.filter { it.categoryId == 1L }
        val foodTotal = foodTxs.sumOf { it.amount }
        assertEquals(10000.0, foodTotal, 0.001)

        val subcategoryMap = subcategories.associateBy { it.id }
        val foodSubItems = foodTxs.groupBy { it.subcategoryId }
            .map { (subId, list) ->
                val name = subId?.let { subcategoryMap[it]?.name } ?: "Без подкатегории"
                val sum = list.sumOf { it.amount }
                val pct = ((sum / foodTotal) * 100.0).toFloat()
                Pair(name, Pair(sum, pct))
            }
            .sortedByDescending { it.second.first }

        assertEquals(2, foodSubItems.size)
        assertEquals("Groceries", foodSubItems[0].first)
        assertEquals(7000.0, foodSubItems[0].second.first, 0.001)
        assertEquals(70f, foodSubItems[0].second.second, 0.01f)

        assertEquals("Без подкатегории", foodSubItems[1].first)
        assertEquals(3000.0, foodSubItems[1].second.first, 0.001)
        assertEquals(30f, foodSubItems[1].second.second, 0.01f)
    }

    @Test
    fun testCashbackGuard_rejectsGenericIncomeChildren() {
        val parentExpense = Transaction(
            id = 100L,
            amount = 15000.0,
            merchant = "Magnum",
            categoryId = 1L,
            type = TransactionType.EXPENSE,
            accountId = 1L,
            timestamp = 1000L
        )

        // Case 1: Generic reimbursement child (no cashback keywords) -> should NOT be detected as cashback
        val reimbursementChild = Transaction(
            id = 101L,
            amount = 5000.0,
            merchant = "Перевод от Данияра",
            categoryId = 1L,
            note = "Возврат за обед",
            type = TransactionType.INCOME,
            splitParentId = 100L,
            accountId = 1L,
            timestamp = 1005L
        )
        val result1 = detectCashbackAmount(parentExpense, listOf(reimbursementChild))
        assertNull("Generic income without cashback keywords must not be treated as cashback", result1)

        // Case 2: Child with explicit "кэшбэк" in note -> must be detected as cashback
        val cashbackChildRu = Transaction(
            id = 102L,
            amount = 750.0,
            merchant = "Magnum",
            categoryId = 1L,
            note = "Начислен кэшбэк 5%",
            type = TransactionType.INCOME,
            splitParentId = 100L,
            accountId = 1L,
            timestamp = 1005L
        )
        val result2 = detectCashbackAmount(parentExpense, listOf(cashbackChildRu))
        assertEquals(750.0, result2 ?: 0.0, 0.001)

        // Case 3: Child with "Kaspi Бонус" in rawNotificationText -> must be detected as cashback
        val bonusChild = Transaction(
            id = 103L,
            amount = 300.0,
            merchant = "Kaspi",
            categoryId = 1L,
            rawNotificationText = "Покупка Magnum: Бонус 300 ₸",
            type = TransactionType.INCOME,
            splitParentId = 100L,
            accountId = 1L,
            timestamp = 1005L
        )
        val result3 = detectCashbackAmount(parentExpense, listOf(bonusChild))
        assertEquals(300.0, result3 ?: 0.0, 0.001)

        // Case 4: Parent note with "cashback" -> must be detected as cashback
        val parentWithCashbackNote = parentExpense.copy(note = "Получен cashback 10%")
        val child = Transaction(
            id = 104L,
            amount = 1500.0,
            merchant = "Magnum",
            categoryId = 1L,
            type = TransactionType.INCOME,
            splitParentId = 100L,
            accountId = 1L,
            timestamp = 1005L
        )
        val result4 = detectCashbackAmount(parentWithCashbackNote, listOf(child))
        assertEquals(1500.0, result4 ?: 0.0, 0.001)
    }
}
