package app.dapter.finance.enhancements

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.ui.theme.AdaptiveDynamicDarkColorScheme
import app.dapter.finance.ui.theme.AdaptiveDynamicLightColorScheme
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.OnPrimaryContainerDark
import app.dapter.finance.ui.theme.OnPrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryAccessibleLight
import app.dapter.finance.ui.theme.PrimaryContainerDark
import app.dapter.finance.ui.theme.PrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M1ChallengerEmpiricalTest {

    // =========================================================================
    // 1. ALL DEFAULT CATEGORIES VERIFICATION
    // =========================================================================

    @Test
    fun testAllDefaultCategories_colorAndIconParsing() {
        val defaultCategories = FinDatabase.DEFAULT_CATEGORIES
        assertEquals(15, defaultCategories.size)

        for (cat in defaultCategories) {
            assertTrue("Category ${cat.name} hex must start with #", cat.colorHex.startsWith("#"))
            assertEquals(7, cat.colorHex.length)

            val resolvedColor = CategoryVisualRegistry.getColor(cat.colorHex)
            assertNotEquals("Color for ${cat.name} must not be transparent", Color.Transparent, resolvedColor)
            assertTrue("Alpha must be 1.0", resolvedColor.alpha >= 0.99f)

            val resolvedIcon = CategoryVisualRegistry.getIcon(cat.iconName)
            assertNotNull("Icon for ${cat.name} (${cat.iconName}) must resolve", resolvedIcon)
        }
    }

    // =========================================================================
    // 2. CATEGORY COLOR EDGE CASES
    // =========================================================================

    @Test
    fun testCategoryColorEdgeCases_nullEmptyBlank() {
        val defaultEmerald = Color(0xFF00A887)
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor(null))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor(""))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("   "))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("\t\n"))
    }

    @Test
    fun testCategoryColorEdgeCases_malformedAndCorruptHex() {
        val defaultEmerald = Color(0xFF00A887)
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("not_a_color"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#GG0000"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#ZZZZZZ"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("###"))

        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#12"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#123"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1234"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#12345"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1234567"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#123456789"))
    }

    @Test
    fun testCategoryColorEdgeCases_caseInsensitiveAndNoHashPrefix() {
        val upperEmerald = CategoryVisualRegistry.getColor("#00A887")
        val lowerEmerald = CategoryVisualRegistry.getColor("#00a887")
        val mixedEmerald = CategoryVisualRegistry.getColor("#00A887")
        val noHashEmerald = CategoryVisualRegistry.getColor("00A887")
        val noHashLowerEmerald = CategoryVisualRegistry.getColor("00a887")

        assertEquals(upperEmerald, lowerEmerald)
        assertEquals(upperEmerald, mixedEmerald)
        assertEquals(upperEmerald, noHashEmerald)
        assertEquals(upperEmerald, noHashLowerEmerald)
    }

    @Test
    fun testCategoryColorEdgeCases_domainCategoryModelIntegration() {
        val nullCategory: Category? = null
        val nullColor = CategoryVisualRegistry.getColor(nullCategory?.colorHex)
        assertEquals(Color(0xFF00A887), nullColor)

        val emptyColorCat = Category(id = 99L, name = "Test", iconName = "star", colorHex = "", type = TransactionType.EXPENSE)
        val emptyColor = CategoryVisualRegistry.getColor(emptyColorCat.colorHex)
        assertEquals(Color(0xFF00A887), emptyColor)

        val invalidColorCat = Category(id = 99L, name = "Test", iconName = "star", colorHex = "#BADHEX", type = TransactionType.EXPENSE)
        val invalidColor = CategoryVisualRegistry.getColor(invalidColorCat.colorHex)
        assertEquals(Color(0xFF00A887), invalidColor)
    }

    // =========================================================================
    // 3. HERO CONTAINER & ON-CONTAINER RESOLUTION
    // =========================================================================

    private fun contrast(c1: Color, c2: Color): Double {
        val l1 = c1.luminance().toDouble() + 0.05
        val l2 = c2.luminance().toDouble() + 0.05
        return max(l1, l2) / min(l1, l2)
    }

    @Test
    fun testHeroTokens_defaultStaticTheme() {
        assertEquals(PrimaryAccessibleLight, LightColorScheme.primary)
        assertEquals(PrimaryContainerLight, LightColorScheme.primaryContainer)
        assertEquals(OnPrimaryContainerLight, LightColorScheme.onPrimaryContainer)
        assertTrue(
            "Light hero container pair must achieve >= 4.5:1",
            contrast(LightColorScheme.onPrimaryContainer, LightColorScheme.primaryContainer) >= 4.5
        )

        assertEquals(PrimaryDark, DarkColorScheme.primary)
        assertEquals(PrimaryContainerDark, DarkColorScheme.primaryContainer)
        assertEquals(OnPrimaryContainerDark, DarkColorScheme.onPrimaryContainer)
        assertTrue(
            "Dark hero container pair must achieve >= 4.5:1",
            contrast(DarkColorScheme.onPrimaryContainer, DarkColorScheme.primaryContainer) >= 4.5
        )
    }

    @Test
    fun testHeroTokens_adaptiveDynamicTheme() {
        assertNotNull(AdaptiveDynamicLightColorScheme.primaryContainer)
        assertNotNull(AdaptiveDynamicLightColorScheme.onPrimaryContainer)
        assertNotEquals(AdaptiveDynamicLightColorScheme.primaryContainer, AdaptiveDynamicLightColorScheme.onPrimaryContainer)
        assertTrue(
            "Adaptive dynamic light container pair must achieve >= 4.5:1",
            contrast(AdaptiveDynamicLightColorScheme.onPrimaryContainer, AdaptiveDynamicLightColorScheme.primaryContainer) >= 4.5
        )

        assertNotNull(AdaptiveDynamicDarkColorScheme.primaryContainer)
        assertNotNull(AdaptiveDynamicDarkColorScheme.onPrimaryContainer)
        assertNotEquals(AdaptiveDynamicDarkColorScheme.primaryContainer, AdaptiveDynamicDarkColorScheme.onPrimaryContainer)
        assertTrue(
            "Adaptive dynamic dark container pair must achieve >= 4.5:1",
            contrast(AdaptiveDynamicDarkColorScheme.onPrimaryContainer, AdaptiveDynamicDarkColorScheme.primaryContainer) >= 4.5
        )

        assertEquals(PrimaryAccessibleLight.toArgb(), AdaptiveDynamicLightColorScheme.primary.toArgb())
        assertEquals(PrimaryContainerLight, AdaptiveDynamicLightColorScheme.primaryContainer)
        assertEquals(OnPrimaryContainerLight, AdaptiveDynamicLightColorScheme.onPrimaryContainer)
    }

    // =========================================================================
    // 4. DISCREPANCY & DEFECT AUDIT: Bank Color Mapping Discrepancy
    // =========================================================================

    @Test
    fun testAudit_bankColorHexDiscrepancy() {
        val kaspiAccount = Account(name = "Kaspi", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val resolvedBankColor = CategoryVisualRegistry.getBankColor(kaspiAccount)

        val expectedFromBrand = Color(android.graphics.Color.parseColor(BankBrand.KASPI.defaultColorHex))
        assertEquals(expectedFromBrand, resolvedBankColor)
        assertNotEquals(KaspiRed, resolvedBankColor)
    }
}
