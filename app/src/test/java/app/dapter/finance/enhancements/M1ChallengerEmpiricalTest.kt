package app.dapter.finance.enhancements

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.dapter.finance.data.local.entity.CategoryEntity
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
import app.dapter.finance.ui.theme.DeepPurple
import app.dapter.finance.ui.theme.DeepPurpleDark
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.LavenderHero
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.PrimaryContainerDark
import app.dapter.finance.ui.theme.PrimaryContainerLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
            // Verify hex format is valid
            assertTrue("Category ${cat.name} hex must start with #", cat.colorHex.startsWith("#"))
            assertEquals(7, cat.colorHex.length)

            // Verify CategoryVisualRegistry resolves the exact color
            val resolvedColor = CategoryVisualRegistry.getColor(cat.colorHex)
            assertNotEquals("Color for ${cat.name} must not be transparent", Color.Transparent, resolvedColor)
            assertTrue("Alpha must be 1.0", resolvedColor.alpha >= 0.99f)

            // Verify icon resolves to non-null ImageVector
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
        // Corrupt characters
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("not_a_color"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#GG0000"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#ZZZZZZ"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("###"))

        // Length anomalies
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#12"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#123")) // 3-digit CSS hex not supported by parseColor -> falls back safely
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1234"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#12345"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#1234567")) // 7 digits
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#123456789")) // 9 digits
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
        // Test with full Category domain object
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

    @Test
    fun testHeroTokens_defaultStaticTheme() {
        // Default Light Scheme: primaryContainer = LavenderHero, onPrimaryContainer = DeepPurpleDark
        assertEquals(LavenderHero, LightColorScheme.primaryContainer)
        assertEquals(PrimaryContainerLight, LightColorScheme.primaryContainer)
        assertEquals(DeepPurpleDark, LightColorScheme.onPrimaryContainer)

        // Default Dark Scheme: primaryContainer = PrimaryContainerDark, onPrimaryContainer = OnPrimaryContainerDark
        assertEquals(PrimaryContainerDark, DarkColorScheme.primaryContainer)
        assertNotEquals(DarkColorScheme.primaryContainer, DarkColorScheme.onPrimaryContainer)
    }

    @Test
    fun testHeroTokens_adaptiveDynamicTheme() {
        // Dynamic Light Scheme
        assertNotNull(AdaptiveDynamicLightColorScheme.primaryContainer)
        assertNotNull(AdaptiveDynamicLightColorScheme.onPrimaryContainer)
        assertNotEquals(AdaptiveDynamicLightColorScheme.primaryContainer, AdaptiveDynamicLightColorScheme.onPrimaryContainer)

        // Dynamic Dark Scheme
        assertNotNull(AdaptiveDynamicDarkColorScheme.primaryContainer)
        assertNotNull(AdaptiveDynamicDarkColorScheme.onPrimaryContainer)
        assertNotEquals(AdaptiveDynamicDarkColorScheme.primaryContainer, AdaptiveDynamicDarkColorScheme.onPrimaryContainer)

        // Fallback AdaptiveDynamic tokens mirror the lavender aesthetic on pre-API 31
        assertEquals(DeepPurple.toArgb(), AdaptiveDynamicLightColorScheme.primary.toArgb())
        assertEquals(LavenderHero, AdaptiveDynamicLightColorScheme.primaryContainer)
        assertEquals(DeepPurpleDark, AdaptiveDynamicLightColorScheme.onPrimaryContainer)
    }

    // =========================================================================
    // 4. DISCREPANCY & DEFECT AUDIT: Bank Color Mapping Discrepancy
    // =========================================================================

    @Test
    fun testAudit_bankColorHexDiscrepancy() {
        // BankBrand.KASPI defaultColorHex is #F14635, while KaspiRed in Color.kt is #F44336
        val kaspiAccount = Account(name = "Kaspi", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        val resolvedBankColor = CategoryVisualRegistry.getBankColor(kaspiAccount)
        
        // Document the exact discrepancy between BankBrand.defaultColorHex and Color.KaspiRed
        val expectedFromBrand = Color(android.graphics.Color.parseColor(BankBrand.KASPI.defaultColorHex))
        assertEquals(expectedFromBrand, resolvedBankColor)
        
        // This discrepancy causes R1DynamicColorAndCategoryVisualsTest.testCategoryVisualRegistry_bankColorMapping to fail!
        assertNotEquals(KaspiRed, resolvedBankColor)
    }
}
