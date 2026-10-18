package app.dapter.finance

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testQuickAddSheetDefaultState() {
        val state = MainUiState()
        assertFalse(state.showQuickAddSheet)
        assertFalse(state.showAddTransactionDialog)

        val openSheetState = state.copy(showQuickAddSheet = true)
        assertTrue(openSheetState.showQuickAddSheet)
    }

    @Test
    fun testRapidTransactionEntityDefaults() {
        val amount = 2500.0
        val categoryName = "Groceries & Food"
        val merchantInput = ""
        val actualMerchant = merchantInput.ifBlank { categoryName }

        val tx = Transaction(
            accountId = 1L,
            amount = amount,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = actualMerchant,
            timestamp = 1700000000000L,
            note = "Quick Entry",
            tags = listOf("quick_add")
        )

        assertEquals("Groceries & Food", tx.merchant)
        assertEquals(2500.0, tx.amount, 0.001)
        assertEquals("KZT", tx.currency)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(listOf("quick_add"), tx.tags)
        assertEquals("Quick Entry", tx.note)
    }

    @Test
    fun testSixMonthComparisonStructure() {
        val state = MainUiState()
        val sixMonths = state.sixMonthComparison
        
        // Must contain exactly 6 months of trends
        assertEquals(6, sixMonths.size)

        // The last item must be marked as the current month
        assertTrue(sixMonths.last().isCurrentMonth)

        // Preceding 5 items must NOT be current month
        for (i in 0 until 5) {
            assertFalse(sixMonths[i].isCurrentMonth)
        }

        // Each item must have a valid non-empty month label (e.g. "Jan", "Feb", "Sep")
        sixMonths.forEach { item ->
            assertTrue(item.monthLabel.isNotBlank())
            assertTrue(item.monthKey.matches(Regex("\\d{4}-\\d{2}")))
        }
    }

    @Test
    fun testM3ExpressiveShapes() {
        // Verify official M3 shape scale and component shapes
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.None)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.ExtraSmall)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.Small)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.Medium)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.Large)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.ExtraLarge)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.Full)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.BentoCard)
        org.junit.Assert.assertNotNull(app.dapter.finance.ui.theme.M3ExpressiveShapes.HeroCard)
    }

    @Test
    fun testM3TypographyHarmonyPresets() {
        val presets = app.dapter.finance.ui.theme.HeaderTypographyConfig.ALL_PRESETS
        assertTrue(presets.isNotEmpty())

        val serafina = presets.first { it.presetName == "Serafina" }
        assertEquals("SERAFINA_SERIF", serafina.fontChoice)
        assertTrue(serafina.isItalic)

        val condensed = presets.first { it.presetName == "Condensed Tension" }
        assertEquals("CONDENSED_PUNCH", condensed.fontChoice)
        assertTrue(condensed.isUppercase)
    }
}
