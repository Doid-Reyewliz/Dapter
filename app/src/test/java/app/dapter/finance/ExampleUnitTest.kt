package app.dapter.finance

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.M3ExpressiveShapes
import app.dapter.finance.ui.theme.Typography
import app.dapter.finance.ui.theme.createAppTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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

        assertEquals(6, sixMonths.size)
        assertTrue(sixMonths.last().isCurrentMonth)

        for (i in 0 until 5) {
            assertFalse(sixMonths[i].isCurrentMonth)
        }

        sixMonths.forEach { item ->
            assertTrue(item.monthLabel.isNotBlank())
            assertTrue(item.monthKey.matches(Regex("\\d{4}-\\d{2}")))
        }
    }

    @Test
    fun testM3ExpressiveShapes() {
        // Verify 8-token DapterShapes scale
        assertEquals(RoundedCornerShape(4.dp), DapterShapes.extraSmall)
        assertEquals(RoundedCornerShape(8.dp), DapterShapes.small)
        assertEquals(RoundedCornerShape(12.dp), DapterShapes.medium)
        assertEquals(RoundedCornerShape(16.dp), DapterShapes.large)
        assertEquals(RoundedCornerShape(20.dp), DapterShapes.largeIncreased)
        assertEquals(RoundedCornerShape(28.dp), DapterShapes.extraLarge)
        assertEquals(RoundedCornerShape(32.dp), DapterShapes.extraLargeIncreased)
        assertEquals(RoundedCornerShape(48.dp), DapterShapes.extraExtraLarge)

        // Verify M3ExpressiveShapes scale + MaterialShapes-backed polygons
        assertNotNull(M3ExpressiveShapes.None)
        assertNotNull(M3ExpressiveShapes.ExtraSmall)
        assertNotNull(M3ExpressiveShapes.Small)
        assertNotNull(M3ExpressiveShapes.Medium)
        assertNotNull(M3ExpressiveShapes.Large)
        assertNotNull(M3ExpressiveShapes.LargeIncreased)
        assertNotNull(M3ExpressiveShapes.ExtraLarge)
        assertNotNull(M3ExpressiveShapes.ExtraLargeIncreased)
        assertNotNull(M3ExpressiveShapes.ExtraExtraLarge)
        assertNotNull(M3ExpressiveShapes.Full)
        assertNotNull(M3ExpressiveShapes.BentoCard)
        assertNotNull(M3ExpressiveShapes.HeroCard)
        assertNotNull(M3ExpressiveShapes.Cookie9Sided)
        assertNotNull(M3ExpressiveShapes.Clover4Leaf)
        assertNotNull(M3ExpressiveShapes.Clover8Leaf)
        assertNotNull(M3ExpressiveShapes.Sunny)
        assertNotNull(M3ExpressiveShapes.VerySunny)
        assertNotNull(M3ExpressiveShapes.Heart)
        assertNotNull(M3ExpressiveShapes.Flower)
        assertNotNull(M3ExpressiveShapes.Gem)
    }

    @Test
    fun testM3TypographyHarmonyPresets() {
        val presets = HeaderTypographyConfig.ALL_PRESETS
        assertEquals(9, presets.size)

        val serafina = presets.first { it.presetName == "Serafina" }
        assertEquals("SERAFINA_SERIF", serafina.fontChoice)
        assertTrue(serafina.isItalic)

        val condensed = presets.first { it.presetName == "Condensed Tension" }
        assertEquals("CONDENSED_PUNCH", condensed.fontChoice)
        assertTrue(condensed.isUppercase)

        // Verify all 30 styles on static Typography & every preset-generated Typography
        val typographies = listOf(Typography) + presets.map { createAppTypography(it) }
        typographies.forEach { t ->
            val pairs = listOf(
                t.displayLarge to t.displayLargeEmphasized,
                t.displayMedium to t.displayMediumEmphasized,
                t.displaySmall to t.displaySmallEmphasized,
                t.headlineLarge to t.headlineLargeEmphasized,
                t.headlineMedium to t.headlineMediumEmphasized,
                t.headlineSmall to t.headlineSmallEmphasized,
                t.titleLarge to t.titleLargeEmphasized,
                t.titleMedium to t.titleMediumEmphasized,
                t.titleSmall to t.titleSmallEmphasized,
                t.bodyLarge to t.bodyLargeEmphasized,
                t.bodyMedium to t.bodyMediumEmphasized,
                t.bodySmall to t.bodySmallEmphasized,
                t.labelLarge to t.labelLargeEmphasized,
                t.labelMedium to t.labelMediumEmphasized,
                t.labelSmall to t.labelSmallEmphasized
            )
            pairs.forEach { (base, emph) ->
                assertEquals("tnum", base.fontFeatureSettings)
                assertEquals("tnum", emph.fontFeatureSettings)
                assertNotEquals(base, emph)
            }
        }
    }
}
