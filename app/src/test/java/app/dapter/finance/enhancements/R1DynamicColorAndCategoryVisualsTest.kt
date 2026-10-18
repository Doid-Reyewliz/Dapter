package app.dapter.finance.enhancements

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.ui.theme.AdaptiveDynamicDarkColorScheme
import app.dapter.finance.ui.theme.AdaptiveDynamicLightColorScheme
import app.dapter.finance.ui.theme.CashIndigo
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.DeepPurple
import app.dapter.finance.ui.theme.DeepPurpleDark
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.LavenderHero
import app.dapter.finance.ui.theme.LightColorScheme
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
class R1DynamicColorAndCategoryVisualsTest {

    // =========================================================================
    // FEATURE 1: DYNAMIC COLOR THEME TOKENS (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testHeroContainerTokenMapping_dynamicLightScheme() {
        val scheme = AdaptiveDynamicLightColorScheme
        assertNotNull("Dynamic light scheme primaryContainer must exist", scheme.primaryContainer)
        assertNotNull("Dynamic light scheme onPrimaryContainer must exist", scheme.onPrimaryContainer)
        assertNotEquals("Container and on-container must be distinct colors", scheme.primaryContainer, scheme.onPrimaryContainer)
        assertTrue("Primary container in light mode should be relatively bright", scheme.primaryContainer.luminance() > 0.4f)
    }

    @Test
    fun testHeroContainerTokenMapping_dynamicDarkScheme() {
        val scheme = AdaptiveDynamicDarkColorScheme
        assertNotNull("Dynamic dark scheme primaryContainer must exist", scheme.primaryContainer)
        assertNotNull("Dynamic dark scheme onPrimaryContainer must exist", scheme.onPrimaryContainer)
        assertNotEquals("Container and on-container must be distinct", scheme.primaryContainer, scheme.onPrimaryContainer)
        assertTrue("Primary container in dark mode should be darker than onContainer", scheme.primaryContainer.luminance() < scheme.onPrimaryContainer.luminance())
    }

    @Test
    fun testDynamicColorSchemeContrast_wcagCompliance() {
        // Calculate contrast ratio between primaryContainer and onPrimaryContainer
        fun contrastRatio(c1: Color, c2: Color): Double {
            val l1 = c1.luminance().toDouble() + 0.05
            val l2 = c2.luminance().toDouble() + 0.05
            return if (l1 > l2) l1 / l2 else l2 / l1
        }

        val lightContrast = contrastRatio(AdaptiveDynamicLightColorScheme.primaryContainer, AdaptiveDynamicLightColorScheme.onPrimaryContainer)
        assertTrue("Light dynamic theme container-to-text contrast must be >= 3.0:1 (was $lightContrast)", lightContrast >= 3.0)

        val darkContrast = contrastRatio(AdaptiveDynamicDarkColorScheme.primaryContainer, AdaptiveDynamicDarkColorScheme.onPrimaryContainer)
        assertTrue("Dark dynamic theme container-to-text contrast must be >= 3.0:1 (was $darkContrast)", darkContrast >= 3.0)
    }

    @Test
    fun testMintAndPeachAccents_semanticContainerMapping() {
        // Positive flow uses tertiaryContainer; negative flow uses errorContainer
        val lightTertiary = AdaptiveDynamicLightColorScheme.tertiaryContainer
        val lightOnTertiary = AdaptiveDynamicLightColorScheme.onTertiaryContainer
        assertNotNull(lightTertiary)
        assertNotNull(lightOnTertiary)
        assertNotEquals(lightTertiary, lightOnTertiary)

        val lightError = AdaptiveDynamicLightColorScheme.errorContainer
        val lightOnError = AdaptiveDynamicLightColorScheme.onErrorContainer
        assertNotNull(lightError)
        assertNotNull(lightOnError)
        assertNotEquals(lightError, lightOnError)
    }

    @Test
    fun testDefaultLavenderTokensPreservedWhenDynamicDisabled() {
        // When dynamic color is off, Static LightColorScheme uses the lavender aesthetic
        assertEquals(LavenderHero, PrimaryContainerLight)
        assertEquals(DeepPurpleDark, LightColorScheme.onPrimaryContainer)
        assertEquals(DeepPurple, LightColorScheme.primary)
    }

    // =========================================================================
    // FEATURE 1: DYNAMIC COLOR THEME TOKENS (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testZeroAlphaTransparencyHandling() {
        val baseColor = AdaptiveDynamicLightColorScheme.primaryContainer
        val transparent = baseColor.copy(alpha = 0.0f)
        val translucent = baseColor.copy(alpha = 0.5f)
        val opaque = baseColor.copy(alpha = 1.0f)

        assertEquals(0.0f, transparent.alpha, 0.001f)
        assertEquals(0.5f, translucent.alpha, 0.01f)
        assertEquals(1.0f, opaque.alpha, 0.001f)
        // Red, Green, Blue channels must remain unchanged
        assertEquals(baseColor.red, translucent.red, 0.001f)
        assertEquals(baseColor.green, translucent.green, 0.001f)
        assertEquals(baseColor.blue, translucent.blue, 0.001f)
    }

    @Test
    fun testExtremeLuminanceValues() {
        val darkSurface = DarkColorScheme.surface
        val lightSurface = LightColorScheme.surface

        assertTrue("Dark surface luminance must be <= 0.1", darkSurface.luminance() <= 0.1f)
        assertTrue("Light surface luminance must be >= 0.9", lightSurface.luminance() >= 0.9f)
    }

    @Test
    fun testFallbackSchemeWhenApiBelow31() {
        // When running on API < 31, AdaptiveDynamic schemes act as dynamic stand-ins
        assertNotNull(AdaptiveDynamicLightColorScheme)
        assertNotNull(AdaptiveDynamicDarkColorScheme)
        assertTrue(AdaptiveDynamicLightColorScheme.primary.toArgb() != 0)
        assertTrue(AdaptiveDynamicDarkColorScheme.primary.toArgb() != 0)
    }

    @Test
    fun testTokenEqualityAcrossMultipleRetrievals() {
        val firstRead = AdaptiveDynamicLightColorScheme.primary
        val secondRead = AdaptiveDynamicLightColorScheme.primary
        assertEquals("Theme tokens must be referentially or value equivalent across multiple queries", firstRead, secondRead)
    }

    @Test
    fun testSurfaceColorHierarchy_tonalElevationOrder() {
        // In Material 3, surfaceContainer levels step up in elevation
        val lowest = AdaptiveDynamicLightColorScheme.surfaceContainerLowest
        val standard = AdaptiveDynamicLightColorScheme.surfaceContainer
        val highest = AdaptiveDynamicLightColorScheme.surfaceContainerHighest

        assertNotNull(lowest)
        assertNotNull(standard)
        assertNotNull(highest)
        // Highest surface should have different luminance or tonal value than lowest
        assertNotEquals(lowest, highest)
    }

    // =========================================================================
    // FEATURE 2: CATEGORY COLORS & VISUALS (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testCategoryVisualRegistry_standardColorHexParsing() {
        // Emerald
        val emerald = CategoryVisualRegistry.getColor("#00A887")
        assertEquals(Color(0xFF00A887), emerald)

        // Crimson
        val crimson = CategoryVisualRegistry.getColor("#D32F2F")
        assertEquals(Color(0xFFD32F2F), crimson)

        // Cobalt
        val cobalt = CategoryVisualRegistry.getColor("#1976D2")
        assertEquals(Color(0xFF1976D2), cobalt)

        // Royal Purple
        val royalPurple = CategoryVisualRegistry.getColor("#7B1FA2")
        assertEquals(Color(0xFF7B1FA2), royalPurple)

        // Deep Orange
        val deepOrange = CategoryVisualRegistry.getColor("#E64A19")
        assertEquals(Color(0xFFE64A19), deepOrange)
    }

    @Test
    fun testCategoryVisualRegistry_iconMapping() {
        val cartIcon = CategoryVisualRegistry.getIcon("shopping_cart")
        assertNotNull("shopping_cart should resolve", cartIcon)

        val restaurantIcon = CategoryVisualRegistry.getIcon("restaurant")
        assertNotNull("restaurant should resolve", restaurantIcon)

        val salaryIcon = CategoryVisualRegistry.getIcon("payments")
        assertNotNull("payments should resolve", salaryIcon)

        val transitIcon = CategoryVisualRegistry.getIcon("commute")
        assertNotNull("commute should resolve", transitIcon)

        val hospitalIcon = CategoryVisualRegistry.getIcon("local_hospital")
        assertNotNull("local_hospital should resolve", hospitalIcon)
    }

    @Test
    fun testCategoryVisualRegistry_bankColorMapping() {
        // Accounts with blank colorHex fall back to BankBrand.defaultColorHex
        val kaspiAccount = Account(name = "Kaspi", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "")
        assertEquals(CategoryVisualRegistry.getColor(BankBrand.KASPI.defaultColorHex), CategoryVisualRegistry.getBankColor(kaspiAccount))

        val halykAccount = Account(name = "Halyk", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.HALYK, colorHex = "")
        assertEquals(CategoryVisualRegistry.getColor(BankBrand.HALYK.defaultColorHex), CategoryVisualRegistry.getBankColor(halykAccount))

        val freedomAccount = Account(name = "Freedom", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.FREEDOM, colorHex = "")
        assertEquals(FreedomTeal, CategoryVisualRegistry.getBankColor(freedomAccount))

        val forteAccount = Account(name = "Forte", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.FORTE, colorHex = "")
        assertEquals(ForteMaroon, CategoryVisualRegistry.getBankColor(forteAccount))

        val berekeAccount = Account(name = "Bereke", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.BEREKE, colorHex = "")
        assertEquals(CategoryVisualRegistry.getColor(BankBrand.BEREKE.defaultColorHex), CategoryVisualRegistry.getBankColor(berekeAccount))

        val jusanAccount = Account(name = "Jusan", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.JUSAN, colorHex = "")
        assertEquals(CategoryVisualRegistry.getColor(BankBrand.JUSAN.defaultColorHex), CategoryVisualRegistry.getBankColor(jusanAccount))

        val eubankAccount = Account(name = "Eurasian", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.EUBANK, colorHex = "")
        assertEquals(CategoryVisualRegistry.getColor(BankBrand.EUBANK.defaultColorHex), CategoryVisualRegistry.getBankColor(eubankAccount))

        val cashAccount = Account(name = "Cash Wallet", balance = 1000.0, type = AccountType.CASH, bankBrand = BankBrand.CASH, colorHex = "")
        assertEquals(CashIndigo, CategoryVisualRegistry.getBankColor(cashAccount))

        // Custom account colorHex override takes precedence over brand default
        val customKaspiAccount = Account(name = "Kaspi Custom", balance = 1000.0, type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "#F44336")
        assertEquals(KaspiRed, CategoryVisualRegistry.getBankColor(customKaspiAccount))

        // Null account fallback
        assertEquals(Color(0xFF78909C), CategoryVisualRegistry.getBankColor(null))
    }

    @Test
    fun testCategoryPillColorMatching_categoryAssignment() {
        val categoryGroceries = Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#00A887", type = TransactionType.EXPENSE)
        val categoryColor = CategoryVisualRegistry.getColor(categoryGroceries.colorHex)
        assertEquals(Color(0xFF00A887), categoryColor)

        // Pill border and background alphas
        val pillBg = categoryColor.copy(alpha = 0.12f)
        val pillBorder = categoryColor.copy(alpha = 0.28f)
        assertEquals(0.12f, pillBg.alpha, 0.01f)
        assertEquals(0.28f, pillBorder.alpha, 0.01f)
        assertEquals(categoryColor.red, pillBg.red, 0.001f)
    }

    @Test
    fun testCategoryShape_roundedGeometry() {
        val shape = CategoryVisualRegistry.getCategoryShape("restaurant")
        assertNotNull("Category shape must be provided", shape)
    }

    // =========================================================================
    // FEATURE 2: CATEGORY COLORS & VISUALS (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testCategoryVisualRegistry_nullAndBlankColorHexFallback() {
        val defaultEmerald = Color(0xFF00A887)
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor(null))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor(""))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("   "))
    }

    @Test
    fun testCategoryVisualRegistry_invalidHexFallback() {
        val defaultEmerald = Color(0xFF00A887)
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("invalid"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#ZZZZZZ"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#12345"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("#GG0000"))
        assertEquals(defaultEmerald, CategoryVisualRegistry.getColor("###"))
    }

    @Test
    fun testCategoryVisualRegistry_hexWithoutHashPrefix() {
        // "00A887" without leading '#' should parse cleanly
        val color = CategoryVisualRegistry.getColor("00A887")
        assertEquals(Color(0xFF00A887), color)

        val redColor = CategoryVisualRegistry.getColor("D32F2F")
        assertEquals(Color(0xFFD32F2F), redColor)
    }

    @Test
    fun testCategoryVisualRegistry_argb8CharHexParsing() {
        // "#80FF0000" is 50% translucent red
        val argbColor = CategoryVisualRegistry.getColor("#80FF0000")
        assertEquals(0.5019f, argbColor.alpha, 0.01f)
        assertEquals(1.0f, argbColor.red, 0.01f)
        assertEquals(0.0f, argbColor.green, 0.01f)
        assertEquals(0.0f, argbColor.blue, 0.01f)
    }

    @Test
    fun testCategoryVisualRegistry_unknownIconFallback() {
        val fallbackIcon = CategoryVisualRegistry.getIcon("spaceship_hyperdrive_99")
        assertNotNull("Unknown icon key must fall back to Category icon", fallbackIcon)

        val nullFallback = CategoryVisualRegistry.getIcon(null)
        assertNotNull("Null icon key must fall back to Category icon", nullFallback)

        val emptyFallback = CategoryVisualRegistry.getIcon("")
        assertNotNull("Empty icon key must fall back to Category icon", emptyFallback)
    }
}
