package app.dapter.finance.e2e

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.ui.theme.DapterBlue
import app.dapter.finance.ui.theme.DapterCyan
import app.dapter.finance.ui.theme.DapterIceBlue
import app.dapter.finance.ui.theme.DapterIris
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.DapterViolet
import app.dapter.finance.ui.theme.DeepNavyDark
import app.dapter.finance.ui.theme.FrostBg
import app.dapter.finance.ui.theme.FrostSurface
import app.dapter.finance.ui.theme.FrostSurfaceContainer
import app.dapter.finance.ui.theme.FrostSurfaceContainerHigh
import app.dapter.finance.ui.theme.FrostSurfaceContainerHighest
import app.dapter.finance.ui.theme.FrostSurfaceContainerLow
import app.dapter.finance.ui.theme.FrostSurfaceContainerLowest
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.LuminousIceBlue
import app.dapter.finance.ui.theme.M3ExpressiveShapes
import app.dapter.finance.ui.theme.ObsidianBg
import app.dapter.finance.ui.theme.ObsidianSurface
import app.dapter.finance.ui.theme.ObsidianSurfaceContainer
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerHigh
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerHighest
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerLow
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerLowest
import app.dapter.finance.ui.theme.OnMintText
import app.dapter.finance.ui.theme.OnPeachText
import app.dapter.finance.ui.theme.OnPrimaryContainerLight
import app.dapter.finance.ui.theme.OnPrimaryLight
import app.dapter.finance.ui.theme.PrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryLight
import app.dapter.finance.ui.theme.SoftPeach
import app.dapter.finance.ui.theme.Typography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Comprehensive opaque-box E2E test suite for Material 3 Expressive Design System:
 * Pure Solid Tonal Surface Hygiene, DapterBlue Electric-Cobalt Identity,
 * 30-Style Typography, 8-Token Shapes, MaterialShapes, and WCAG AA/AAA Contrast Compliance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DesignSystemTokensE2ETest {

    private fun resolveModuleFile(relFromApp: String): File {
        val fromApp = File(relFromApp)
        if (fromApp.exists()) return fromApp
        val fromRoot = File("app/$relFromApp")
        if (fromRoot.exists()) return fromRoot
        return fromApp
    }

    // =========================================================================
    // WCAG Contrast Calculation Helpers (Opaque-box standard mathematical formulas)
    // =========================================================================

    private fun relativeLuminance(color: Color): Double {
        fun channelLuminance(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = channelLuminance(color.red)
        val g = channelLuminance(color.green)
        val b = channelLuminance(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    // =========================================================================
    // TIER 1: FEATURE COVERAGE (Isolated Functional Contracts, >=5 Tests)
    // =========================================================================

    @Test
    fun testDesign_dapterBlueCoreBrandToken() {
        assertEquals("DapterBlue core token must be #3B76EF", Color(0xFF3B76EF), DapterBlue)
    }

    @Test
    fun testDesign_bluePaletteSecondaryBrandTokens() {
        assertEquals("DapterViolet token must be #7C8CF8", Color(0xFF7C8CF8), DapterViolet)
        assertEquals("DapterIris token must be #8FA3F9", Color(0xFF8FA3F9), DapterIris)
        assertEquals("DapterCyan token must be #38BDF8", Color(0xFF38BDF8), DapterCyan)
        assertEquals("DapterIceBlue token must be #C4E4FC", Color(0xFFC4E4FC), DapterIceBlue)
    }

    @Test
    fun testDesign_primaryLightAndContainers() {
        assertEquals("PrimaryLight royal electric blue must be #2563EB", Color(0xFF2563EB), PrimaryLight)
        assertEquals("PrimaryContainerLight ice-blue container must be #DEE9FD", Color(0xFFDEE9FD), PrimaryContainerLight)
        assertEquals("OnPrimaryContainerLight deep navy text must be #072054", Color(0xFF072054), OnPrimaryContainerLight)
        assertEquals("DeepNavyDark constant must equal #072054", Color(0xFF072054), DeepNavyDark)
    }

    @Test
    fun testDesign_absenceOfAtmosphericGlowMesh() {
        // Verify M1/M2 Pure Tonal Surface policy in ui/theme/AtmosphericBackground.kt and MainActivity.kt
        val bgFile = resolveModuleFile("src/main/java/app/dapter/finance/ui/theme/AtmosphericBackground.kt")
        assertTrue("AtmosphericBackground.kt must exist", bgFile.exists())
        val content = bgFile.readText()
        assertFalse(
            "AtmosphericBackground.kt must NOT render radialGradient glow orbs",
            content.contains("radialGradient")
        )
        assertFalse(
            "AtmosphericBackground.kt must NOT use drawWithCache glow mesh",
            content.contains("drawWithCache")
        )

        val mainActivityFile = resolveModuleFile("src/main/java/app/dapter/finance/MainActivity.kt")
        assertTrue("MainActivity.kt must exist", mainActivityFile.exists())
        val mainContent = mainActivityFile.readText()
        assertFalse(
            "MainActivity.kt must NOT use .atmosphericBackgroundGlow",
            mainContent.contains(".atmosphericBackgroundGlow")
        )
        assertFalse(
            "MainActivity.kt must NOT use LocalHazeState",
            mainContent.contains("LocalHazeState")
        )
        assertFalse(
            "MainActivity.kt must NOT use rememberHazeState",
            mainContent.contains("rememberHazeState")
        )
        assertFalse(
            "MainActivity.kt must NOT use .hazeSource(",
            mainContent.contains(".hazeSource(")
        )
    }

    @Test
    fun testDesign_cleanSurfacesInThemeFoundation() {
        // Verify M1/M2 Pure Tonal Surface policy in ui/theme/GlassTokens.kt, Theme.kt, and HomeBalanceHeroCard.kt
        val glassFile = resolveModuleFile("src/main/java/app/dapter/finance/ui/theme/GlassTokens.kt")
        assertTrue("GlassTokens.kt must exist", glassFile.exists())
        val glassContent = glassFile.readText()
        assertFalse("GlassTokens.kt must NOT invoke hazeEffect blur", glassContent.contains(".hazeEffect("))
        assertFalse("GlassTokens.kt must NOT retain legacy lavender 0xDFD2C2F9", glassContent.contains("0xDFD2C2F9"))
        assertFalse("GlassTokens.kt must NOT retain legacy violet-obsidian 0xDC241C3D", glassContent.contains("0xDC241C3D"))
        assertFalse("GlassTokens.kt must NOT retain legacy lavender dock tint 0xE8F5F2FC", glassContent.contains("0xE8F5F2FC"))

        val themeFile = resolveModuleFile("src/main/java/app/dapter/finance/ui/theme/Theme.kt")
        assertTrue("Theme.kt must exist", themeFile.exists())
        val themeContent = themeFile.readText()
        assertTrue("Theme.kt must wire MaterialExpressiveTheme", themeContent.contains("MaterialExpressiveTheme("))
        assertTrue("Theme.kt must wire MotionScheme.expressive()", themeContent.contains("MotionScheme.expressive()"))

        val heroFile = resolveModuleFile("src/main/java/app/dapter/finance/presentation/components/HomeBalanceHeroCard.kt")
        assertTrue("HomeBalanceHeroCard.kt must exist", heroFile.exists())
        val heroContent = heroFile.readText()
        assertFalse("HomeBalanceHeroCard.kt must NOT use .glassmorphicHero", heroContent.contains(".glassmorphicHero"))
        assertFalse("HomeBalanceHeroCard.kt must NOT use .glassmorphic(", heroContent.contains(".glassmorphic("))
        assertFalse("HomeBalanceHeroCard.kt must NOT reference GlassTokens", heroContent.contains("GlassTokens"))
        assertFalse("HomeBalanceHeroCard.kt must NOT use .hazeEffect(", heroContent.contains(".hazeEffect("))
    }

    @Test
    fun testDesign_expressiveTypographyAnd8TokenShapes() {
        assertEquals("tnum", Typography.displayLarge.fontFeatureSettings)
        assertEquals("tnum", Typography.displayLargeEmphasized.fontFeatureSettings)
        assertEquals("tnum", Typography.bodyMedium.fontFeatureSettings)
        assertEquals("tnum", Typography.bodyMediumEmphasized.fontFeatureSettings)
        assertEquals("tnum", Typography.labelLargeEmphasized.fontFeatureSettings)

        assertEquals(RoundedCornerShape(4.dp), DapterShapes.extraSmall)
        assertEquals(RoundedCornerShape(8.dp), DapterShapes.small)
        assertEquals(RoundedCornerShape(12.dp), DapterShapes.medium)
        assertEquals(RoundedCornerShape(16.dp), DapterShapes.large)
        assertEquals(RoundedCornerShape(20.dp), DapterShapes.largeIncreased)
        assertEquals(RoundedCornerShape(28.dp), DapterShapes.extraLarge)
        assertEquals(RoundedCornerShape(32.dp), DapterShapes.extraLargeIncreased)
        assertEquals(RoundedCornerShape(48.dp), DapterShapes.extraExtraLarge)

        assertNotNull(M3ExpressiveShapes.Cookie9Sided)
        assertNotNull(M3ExpressiveShapes.Clover4Leaf)
        assertNotNull(M3ExpressiveShapes.Sunny)
    }

    @Test
    fun testDesign_tonalHierarchyLevels() {
        val lumLowest = relativeLuminance(ObsidianSurfaceContainerLowest)
        val lumLow = relativeLuminance(ObsidianSurfaceContainerLow)
        val lumContainer = relativeLuminance(ObsidianSurfaceContainer)
        val lumHigh = relativeLuminance(ObsidianSurfaceContainerHigh)
        val lumHighest = relativeLuminance(ObsidianSurfaceContainerHighest)

        assertTrue(lumLow >= lumLowest)
        assertTrue(lumContainer >= lumLow)
        assertTrue(lumHigh >= lumContainer)
        assertTrue(lumHighest >= lumHigh)
    }

    @Test
    fun testDesign_frostTonalHierarchyLevels() {
        val lumLowest = relativeLuminance(FrostSurfaceContainerLowest)
        val lumHighest = relativeLuminance(FrostSurfaceContainerHighest)

        assertTrue("Lowest container (pure white) must have higher luminance than highest container tint", lumLowest > lumHighest)
    }

    // =========================================================================
    // TIER 2: BOUNDARY & CORNER CASES (>=5 Tests)
    // =========================================================================

    @Test
    fun testDesign_wcagContrastOnPrimaryButton() {
        val contrast = contrastRatio(OnPrimaryLight, PrimaryLight)
        assertTrue("Primary button contrast must satisfy WCAG AA >= 4.5:1 (actual=$contrast)", contrast >= 4.5)
    }

    @Test
    fun testDesign_wcagContrastOnIceBlueContainer() {
        val contrast = contrastRatio(OnPrimaryContainerLight, PrimaryContainerLight)
        assertTrue("Ice-blue container contrast must satisfy WCAG AAA >= 7.0:1 (actual=$contrast)", contrast >= 7.0)
    }

    @Test
    fun testDesign_wcagContrastDarkSurfaceText() {
        val contrast = contrastRatio(LuminousIceBlue, ObsidianSurface)
        assertTrue("Obsidian surface text contrast must satisfy WCAG AAA >= 7.0:1 (actual=$contrast)", contrast >= 7.0)
    }

    @Test
    fun testDesign_semanticBadgeTextContrast() {
        val incomeContrast = contrastRatio(OnMintText, LightMint)
        assertTrue("Income badge contrast must satisfy WCAG AA >= 4.5:1 (actual=$incomeContrast)", incomeContrast >= 4.5)

        val expenseContrast = contrastRatio(OnPeachText, SoftPeach)
        assertTrue("Expense badge contrast must satisfy WCAG AA >= 4.5:1 (actual=$expenseContrast)", expenseContrast >= 4.5)
    }

    @Test
    fun testDesign_alphaCompositionsSafety() {
        val baseColor = DapterBlue
        val halfAlpha = baseColor.copy(alpha = 0.5f)
        val quarterAlpha = baseColor.copy(alpha = 0.25f)

        assertEquals(0.5f, halfAlpha.alpha, 0.01f)
        assertEquals(0.25f, quarterAlpha.alpha, 0.01f)
        assertEquals(baseColor.red, halfAlpha.red, 0.01f)
        assertEquals(baseColor.green, halfAlpha.green, 0.01f)
        assertEquals(baseColor.blue, halfAlpha.blue, 0.01f)
    }

    // =========================================================================
    // TIER 3: CROSS-FEATURE INTERACTIONS (Pairwise Integrations)
    // =========================================================================

    @Test
    fun testDesign_interactionWithCategoryColors() {
        val testCategories = listOf(
            "#10B981", "#F59E0B", "#3B82F6", "#8B5CF6", "#EC4899", "#64748B"
        )
        for (hex in testCategories) {
            val resolved = CategoryVisualRegistry.getColor(hex)
            assertNotNull(resolved)
            assertTrue("Resolved category color must not be transparent", resolved.alpha > 0.99f)
        }
    }

    @Test
    fun testDesign_interactionWithRecapExportHeader() {
        val headerColor = DapterBlue
        val androidHeaderInt = headerColor.toArgb()
        val expectedInt = android.graphics.Color.parseColor("#3B76EF")
        assertEquals("Compose DapterBlue must match Android Graphics Color #3B76EF", expectedInt, androidHeaderInt)
    }

    @Test
    fun testDesign_interactionWithBottomNavPill() {
        val startColor = DapterBlue
        val endColor = DapterViolet

        assertTrue(startColor != endColor)
        assertEquals(Color(0xFF3B76EF), startColor)
        assertEquals(Color(0xFF7C8CF8), endColor)
    }

    // =========================================================================
    // TIER 4: REAL-WORLD APPLICATION SCENARIOS
    // =========================================================================

    @Test
    fun testDesign_fullDesignSystemAudit() {
        val brandColors = listOf(DapterBlue, DapterViolet, DapterIris, DapterCyan, DapterIceBlue)
        for (c in brandColors) {
            assertEquals("All brand colors must be fully opaque", 1.0f, c.alpha, 0.001f)
        }

        assertEquals(Color(0xFF0B0F19), ObsidianBg)
        assertEquals(Color(0xFF111827), ObsidianSurface)
        assertEquals(Color(0xFFF4F7FC), FrostBg)
        assertEquals(Color(0xFFFFFFFF), FrostSurface)

        assertTrue(contrastRatio(OnPrimaryLight, PrimaryLight) >= 4.5)
        assertTrue(contrastRatio(OnPrimaryContainerLight, PrimaryContainerLight) >= 7.0)
        assertTrue(contrastRatio(LuminousIceBlue, ObsidianSurface) >= 7.0)
        assertTrue(contrastRatio(OnMintText, LightMint) >= 4.5)
        assertTrue(contrastRatio(OnPeachText, SoftPeach) >= 4.5)
    }
}
