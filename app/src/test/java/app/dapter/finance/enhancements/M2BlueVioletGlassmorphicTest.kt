package app.dapter.finance.enhancements

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.components.getAccessibleBankBrandTextColor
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
import app.dapter.finance.ui.theme.FrostOutlineVariant
import app.dapter.finance.ui.theme.GlassTokens
import app.dapter.finance.ui.theme.LavenderHero
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.ObsidianBg
import app.dapter.finance.ui.theme.ObsidianOutlineVariant
import app.dapter.finance.ui.theme.OnPrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryAccessibleLight
import app.dapter.finance.ui.theme.PrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryDark
import app.dapter.finance.ui.theme.PrimaryLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M2BlueVioletGlassmorphicTest {

    // =========================================================================
    // 1. BRAND COLOR PALETTE VERIFICATION
    // =========================================================================

    @Test
    fun testBlueVioletBrandTokens() {
        assertEquals(Color(0xFF3B76EF), DapterBlue)
        assertEquals(Color(0xFF7C8CF8), DapterViolet)
        assertEquals(Color(0xFF8FA3F9), DapterIris)
        assertEquals(Color(0xFF38BDF8), DapterCyan)
        assertEquals(Color(0xFFC4E4FC), DapterIceBlue)
        assertEquals(Color(0xFF0B0F19), ObsidianBg)
        assertEquals(Color(0xFFF4F7FC), FrostBg)
    }

    @Test
    fun testColorSchemePrimaryTokens() {
        assertEquals(PrimaryAccessibleLight, LightColorScheme.primary)
        assertEquals(PrimaryDark, DarkColorScheme.primary)
        assertEquals(Color(0xFF2563EB), PrimaryLight)
        assertEquals(Color(0xFF1D4ED8), PrimaryAccessibleLight)
        assertEquals(DapterIris, PrimaryDark)
    }

    // =========================================================================
    // 2. BACKWARD COMPATIBILITY ALIASES
    // =========================================================================

    @Suppress("DEPRECATION")
    @Test
    fun testBackwardCompatibilityAliases() {
        assertEquals(PrimaryContainerLight, LightColorScheme.primaryContainer)
        assertEquals(PrimaryAccessibleLight, LightColorScheme.primary)
        assertEquals(OnPrimaryContainerLight, LightColorScheme.onPrimaryContainer)
        assertEquals(DeepNavyDark, OnPrimaryContainerLight)

        // Legacy bridges resolve cleanly to M3 Expressive tokens
        assertEquals(PrimaryContainerLight, LavenderHero)
        assertEquals(PrimaryLight, DeepPurple)
        assertEquals(OnPrimaryContainerLight, DeepPurpleDark)
    }

    // =========================================================================
    // 3. PURE TONAL SURFACE TOKENS & BRIDGE VERIFICATION
    // =========================================================================

    @Suppress("DEPRECATION")
    @Test
    fun testSolidTonalSurfaceTokensAndBridges() {
        assertEquals(1.0f, LightColorScheme.surfaceContainerLow.alpha, 0.001f)
        assertEquals(1.0f, LightColorScheme.surfaceContainerHigh.alpha, 0.001f)
        assertEquals(1.0f, DarkColorScheme.surfaceContainerLow.alpha, 0.001f)
        assertEquals(1.0f, DarkColorScheme.surfaceContainerHigh.alpha, 0.001f)
        assertEquals(FrostOutlineVariant, LightColorScheme.outlineVariant)
        assertEquals(ObsidianOutlineVariant, DarkColorScheme.outlineVariant)

        assertNotNull(GlassTokens.CardFillDark)
        assertNotNull(GlassTokens.CardFillLight)
        assertNotNull(GlassTokens.HeroFillDark)
        assertNotNull(GlassTokens.HeroFillLight)
        assertNotNull(GlassTokens.DialogFillDark)
        assertNotNull(GlassTokens.DialogFillLight)
        assertNotNull(GlassTokens.NavPillFillDark)
        assertNotNull(GlassTokens.NavPillFillLight)
        assertNotNull(GlassTokens.SpecularBorderDark)
        assertNotNull(GlassTokens.SpecularBorderLight)
    }

    @Suppress("DEPRECATION")
    @Test
    fun testDynamicTonalBorders() {
        val darkBorder = GlassTokens.specularBorderDark(0.35f)
        val lightBorder = GlassTokens.specularBorderLight(0.35f)
        assertNotNull(darkBorder)
        assertNotNull(lightBorder)

        assertEquals(1.dp, darkBorder.width)
        assertEquals(1.dp, lightBorder.width)
    }

    // =========================================================================
    // 4. ACCESSIBLE BANK BRAND CONTRASTS
    // =========================================================================

    @Test
    fun testAccessibleBankBrandTextColors() {
        val kaspiDark = getAccessibleBankBrandTextColor(BankBrand.KASPI, isDark = true)
        val kaspiLight = getAccessibleBankBrandTextColor(BankBrand.KASPI, isDark = false)
        assertNotEquals(kaspiDark, kaspiLight)

        val halykDark = getAccessibleBankBrandTextColor(BankBrand.HALYK, isDark = true)
        val halykLight = getAccessibleBankBrandTextColor(BankBrand.HALYK, isDark = false)
        assertNotEquals(halykDark, halykLight)

        val freedomDark = getAccessibleBankBrandTextColor(BankBrand.FREEDOM, isDark = true)
        val freedomLight = getAccessibleBankBrandTextColor(BankBrand.FREEDOM, isDark = false)
        assertNotEquals(freedomDark, freedomLight)

        val bccDark = getAccessibleBankBrandTextColor(BankBrand.BCC, isDark = true)
        val bccLight = getAccessibleBankBrandTextColor(BankBrand.BCC, isDark = false)
        assertNotEquals(bccDark, bccLight)

        val defaultDark = getAccessibleBankBrandTextColor(null, isDark = true)
        val defaultLight = getAccessibleBankBrandTextColor(null, isDark = false)
        assertEquals(Color(0xFF94A3B8), defaultDark)
        assertEquals(Color(0xFF475569), defaultLight)
    }
}
