package app.dapter.finance.enhancements

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.components.getAccessibleBankBrandTextColor
import app.dapter.finance.presentation.theme.GlassTokens
import app.dapter.finance.ui.theme.BackgroundDark
import app.dapter.finance.ui.theme.BackgroundLight
import app.dapter.finance.ui.theme.DapterBlue
import app.dapter.finance.ui.theme.DapterCyan
import app.dapter.finance.ui.theme.DapterIceBlue
import app.dapter.finance.ui.theme.DapterIris
import app.dapter.finance.ui.theme.DapterViolet
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.DeepNavyDark
import app.dapter.finance.ui.theme.DeepPurple
import app.dapter.finance.ui.theme.DeepPurpleDark
import app.dapter.finance.ui.theme.FrostBg
import app.dapter.finance.ui.theme.FrostSurface
import app.dapter.finance.ui.theme.LavenderHero
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.LuminousIceBlue
import app.dapter.finance.ui.theme.ObsidianBg
import app.dapter.finance.ui.theme.ObsidianSurface
import app.dapter.finance.ui.theme.OnPrimaryContainerDark
import app.dapter.finance.ui.theme.OnPrimaryContainerLight
import app.dapter.finance.ui.theme.OnSurfaceDark
import app.dapter.finance.ui.theme.OnSurfaceLight
import app.dapter.finance.ui.theme.PrimaryContainerDark
import app.dapter.finance.ui.theme.PrimaryContainerLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M2ChallengerEmpiricalTest {

    // =========================================================================
    // WCAG 2.1 Contrast Ratio Mathematics
    // =========================================================================

    private fun channelToLinear(channel: Float): Double {
        return if (channel <= 0.04045) {
            channel / 12.92
        } else {
            ((channel + 0.055) / 1.055).toDouble().pow(2.4)
        }
    }

    private fun relativeLuminance(color: Color): Double {
        val r = channelToLinear(color.red)
        val g = channelToLinear(color.green)
        val b = channelToLinear(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(colorA: Color, colorB: Color): Double {
        val l1 = relativeLuminance(colorA)
        val l2 = relativeLuminance(colorB)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    // =========================================================================
    // 1. WCAG 2.1 AA/AAA CONTRAST EMPIRICAL VERIFICATION
    // =========================================================================

    @Test
    fun testCoreSurfacesContrastRatio_WCAG_AAA() {
        // Light Scheme text on background (Target: >= 7.0 for AAA)
        val lightContrast = contrastRatio(OnSurfaceLight, BackgroundLight)
        assertTrue("Light OnSurface must achieve WCAG AAA (>= 7.0), actual: $lightContrast", lightContrast >= 7.0)

        // Dark Scheme text on background (Target: >= 7.0 for AAA)
        val darkContrast = contrastRatio(OnSurfaceDark, BackgroundDark)
        assertTrue("Dark OnSurface must achieve WCAG AAA (>= 7.0), actual: $darkContrast", darkContrast >= 7.0)

        // Light Primary Container contrast (DeepNavyDark on PrimaryContainerLight)
        val lightContainerContrast = contrastRatio(OnPrimaryContainerLight, PrimaryContainerLight)
        assertTrue("Light Container must achieve WCAG AAA (>= 7.0), actual: $lightContainerContrast", lightContainerContrast >= 7.0)

        // Dark Primary Container contrast (LuminousIceBlue on PrimaryContainerDark)
        val darkContainerContrast = contrastRatio(OnPrimaryContainerDark, PrimaryContainerDark)
        assertTrue("Dark Container must achieve WCAG AAA (>= 7.0), actual: $darkContainerContrast", darkContainerContrast >= 7.0)
    }

    @Test
    fun testBankBrandTextContrast_WCAG_AA() {
        val brands = listOf(BankBrand.KASPI, BankBrand.HALYK, BankBrand.FREEDOM, BankBrand.BCC, null)

        for (brand in brands) {
            val lightTextColor = getAccessibleBankBrandTextColor(brand, isDark = false)
            val darkTextColor = getAccessibleBankBrandTextColor(brand, isDark = true)

            // Bank text against light surface
            val lightRatio = contrastRatio(lightTextColor, FrostSurface)
            assertTrue("Bank $brand on Light surface must achieve WCAG AA (>= 4.5:1), actual: $lightRatio", lightRatio >= 4.5)

            // Bank text against dark surface
            val darkRatio = contrastRatio(darkTextColor, ObsidianSurface)
            assertTrue("Bank $brand on Dark surface must achieve WCAG AA (>= 4.5:1), actual: $darkRatio", darkRatio >= 4.5)
        }
    }

    // =========================================================================
    // 2. SPECULAR BORDER DYNAMICS AND MATHEMATICAL PROPERTIES
    // =========================================================================

    @Test
    fun testSpecularBorderScalingProperties() {
        val testAlphas = listOf(0.0f, 0.15f, 0.35f, 0.70f, 1.0f)
        for (alpha in testAlphas) {
            val darkBorder = GlassTokens.specularBorderDark(alpha)
            val lightBorder = GlassTokens.specularBorderLight(alpha)

            assertEquals(1.dp, darkBorder.width)
            assertEquals(1.dp, lightBorder.width)
            assertNotNull(darkBorder.brush)
            assertNotNull(lightBorder.brush)
        }
    }

    // =========================================================================
    // 3. ZERO FACADE & REAL PALETTE INTEGRITY
    // =========================================================================

    @Test
    fun testBrandTokensColorValuesExact() {
        assertEquals(0xFF3B76EF.toInt(), DapterBlue.toArgb())
        assertEquals(0xFF7C8CF8.toInt(), DapterViolet.toArgb())
        assertEquals(0xFF8FA3F9.toInt(), DapterIris.toArgb())
        assertEquals(0xFF38BDF8.toInt(), DapterCyan.toArgb())
        assertEquals(0xFFC4E4FC.toInt(), DapterIceBlue.toArgb())
        assertEquals(0xFF0B0F19.toInt(), ObsidianBg.toArgb())
        assertEquals(0xFFF4F7FC.toInt(), FrostBg.toArgb())
    }

    @Test
    fun testBackwardCompatibilityIntegrity() {
        // Must match exact references
        assertEquals(LavenderHero, PrimaryContainerLight)
        assertEquals(DeepPurple, LightColorScheme.primary)
        assertEquals(DeepPurpleDark, OnPrimaryContainerLight)
        assertEquals(DeepNavyDark, OnPrimaryContainerLight)
    }
}
