package app.dapter.finance

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionGroupingTest {

    @Test
    fun testLunchSplitNetCalculation() {
        // User pays total 15,000 KZT lunch bill for 3 colleagues
        val lunchExpense = Transaction(
            id = 1L,
            accountId = 1L,
            categoryId = 2L,
            amount = 15000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Kishlak Restaurant",
            note = "Lunch with colleagues",
            timestamp = System.currentTimeMillis()
        )

        // Colleague 1 pays back 5,000 KZT
        val repayment1 = Transaction(
            id = 2L,
            accountId = 1L,
            categoryId = 1L,
            amount = 5000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            merchant = "Kaspi Перевод",
            note = "От Аскара за обед",
            timestamp = System.currentTimeMillis() + 60000L
        )

        // Colleague 2 pays back 5,000 KZT
        val repayment2 = Transaction(
            id = 3L,
            accountId = 1L,
            categoryId = 1L,
            amount = 5000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            merchant = "Kaspi Перевод",
            note = "От Данияра за обед",
            timestamp = System.currentTimeMillis() + 120000L
        )

        val netAmount = TransactionGroup.calculateNetAmount(lunchExpense, listOf(repayment1, repayment2))
        // Net spent by the user should be exactly 5,000 KZT
        assertEquals(5000.0, netAmount, 0.001)

        val group = TransactionGroup(parent = lunchExpense, children = listOf(repayment1, repayment2))
        assertEquals(5000.0, group.netAmount, 0.001)
        assertEquals(2, group.children.size)
        assertEquals(3, group.totalCount)
        assertEquals(10000.0, group.totalOffsetAmount, 0.001)
        assertTrue(group.isGrouped)
    }

    @Test
    fun testCashbackNetCalculation() {
        // User buys electronics for 80,000 KZT
        val shoppingExpense = Transaction(
            id = 10L,
            accountId = 1L,
            categoryId = 3L,
            amount = 80000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Technodom",
            note = "Headphones",
            timestamp = System.currentTimeMillis()
        )

        // Bank returns 5% cashback: +4,000 KZT
        val cashbackIncome = Transaction(
            id = 11L,
            accountId = 1L,
            categoryId = 4L,
            amount = 4000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            merchant = "Kaspi Бонусы",
            note = "Cashback 5%",
            timestamp = System.currentTimeMillis() + 1000L
        )

        val netAmount = TransactionGroup.calculateNetAmount(shoppingExpense, listOf(cashbackIncome))
        // Net cost should be 76,000 KZT
        assertEquals(76000.0, netAmount, 0.001)

        val group = TransactionGroup(parent = shoppingExpense, children = listOf(cashbackIncome))
        assertEquals(76000.0, group.netAmount, 0.001)
        assertEquals(4000.0, group.totalOffsetAmount, 0.001)
    }

    @Test
    fun testMultipleExpensesGroupedTogether() {
        // User groups 2 small combined expenses into 1
        val parentExpense = Transaction(
            id = 20L,
            accountId = 1L,
            categoryId = 5L,
            amount = 3500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Cinema ticket",
            timestamp = System.currentTimeMillis()
        )

        val popcornExpense = Transaction(
            id = 21L,
            accountId = 1L,
            categoryId = 5L,
            amount = 2000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Popcorn & Drinks",
            timestamp = System.currentTimeMillis()
        )

        val netAmount = TransactionGroup.calculateNetAmount(parentExpense, listOf(popcornExpense))
        // Total combined cost = 3,500 + 2,000 = 5,500 KZT
        assertEquals(5500.0, netAmount, 0.001)

        val group = TransactionGroup(parent = parentExpense, children = listOf(popcornExpense))
        assertEquals(5500.0, group.netAmount, 0.001)
        assertEquals(2000.0, group.totalAdditionalExpenseAmount, 0.001)
    }

    @Test
    fun testIncomeParentWithExpenseDeduction() {
        // User receives 200,000 KZT freelance payment
        val salaryIncome = Transaction(
            id = 30L,
            accountId = 1L,
            categoryId = 6L,
            amount = 200000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            merchant = "Client payment",
            note = "Freelance project",
            timestamp = System.currentTimeMillis()
        )

        // Platform fee deducted as separate 10,000 KZT expense
        val feeExpense = Transaction(
            id = 31L,
            accountId = 1L,
            categoryId = 7L,
            amount = 10000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Platform commission",
            note = "Upwork 5% fee",
            timestamp = System.currentTimeMillis()
        )

        val netAmount = TransactionGroup.calculateNetAmount(salaryIncome, listOf(feeExpense))
        // Net income received = 190,000 KZT
        assertEquals(190000.0, netAmount, 0.001)

        val group = TransactionGroup(parent = salaryIncome, children = listOf(feeExpense))
        assertEquals(190000.0, group.netAmount, 0.001)
    }
}
