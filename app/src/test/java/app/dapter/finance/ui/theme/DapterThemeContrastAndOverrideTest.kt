package app.dapter.finance.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DapterThemeContrastAndOverrideTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun assertSchemeContrast(name: String, scheme: ColorScheme) {
        val pairs = listOf(
            "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
            "onPrimaryContainer on primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondary on secondary" to (scheme.onSecondary to scheme.secondary),
            "onSecondaryContainer on secondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "onTertiary on tertiary" to (scheme.onTertiary to scheme.tertiary),
            "onTertiaryContainer on tertiaryContainer" to (scheme.onTertiaryContainer to scheme.tertiaryContainer),
            "onBackground on background" to (scheme.onBackground to scheme.background),
            "onSurface on surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onSurface on surfaceContainer" to (scheme.onSurface to scheme.surfaceContainer),
            "onSurfaceVariant on surfaceContainer" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
            "onSurface on surfaceContainerHigh" to (scheme.onSurface to scheme.surfaceContainerHigh),
            "onError on error" to (scheme.onError to scheme.error),
            "onErrorContainer on errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "primary on surface" to (scheme.primary to scheme.surface)
        )
        pairs.forEach { (label, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "$name [$label] must meet WCAG AA >= 4.5:1 (was ${String.format("%.2f", ratio)}:1)",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun dapterTheme_darkOverride_propagatesAcrossLocalAndSemanticColors() {
        var darkFlag: Boolean? = null
        var resolvedIncome: Color? = null
        var resolvedExpense: Color? = null
        var resolvedMintBg: Color? = null
        var resolvedOnMint: Color? = null
        var resolvedPeachBg: Color? = null
        var resolvedOnPeach: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = true) {
                darkFlag = isDapterDarkTheme()
                resolvedIncome = MaterialTheme.incomeColor
                resolvedExpense = MaterialTheme.expenseColor
                resolvedMintBg = MaterialTheme.mintBadgeColor
                resolvedOnMint = MaterialTheme.onMintBadgeColor
                resolvedPeachBg = MaterialTheme.peachBadgeColor
                resolvedOnPeach = MaterialTheme.onPeachBadgeColor
            }
        }

        assertEquals(true, darkFlag)
        assertEquals(IncomeEmeraldDark, resolvedIncome)
        assertEquals(ExpenseRoseDark, resolvedExpense)
        assertEquals(LightMintDark, resolvedMintBg)
        assertEquals(LightMint, resolvedOnMint)
        assertEquals(SoftPeachDark, resolvedPeachBg)
        assertEquals(SoftPeach, resolvedOnPeach)
    }

    @Test
    fun dapterTheme_lightOverride_propagatesAcrossLocalAndSemanticColors() {
        var darkFlag: Boolean? = null
        var resolvedIncome: Color? = null
        var resolvedExpense: Color? = null
        var resolvedMintBg: Color? = null
        var resolvedOnMint: Color? = null
        var resolvedPeachBg: Color? = null
        var resolvedOnPeach: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = false) {
                darkFlag = isDapterDarkTheme()
                resolvedIncome = MaterialTheme.incomeColor
                resolvedExpense = MaterialTheme.expenseColor
                resolvedMintBg = MaterialTheme.mintBadgeColor
                resolvedOnMint = MaterialTheme.onMintBadgeColor
                resolvedPeachBg = MaterialTheme.peachBadgeColor
                resolvedOnPeach = MaterialTheme.onPeachBadgeColor
            }
        }

        assertFalse(darkFlag ?: true)
        assertEquals(IncomeEmerald, resolvedIncome)
        assertEquals(ExpenseRose, resolvedExpense)
        assertEquals(LightMint, resolvedMintBg)
        assertEquals(OnMintText, resolvedOnMint)
        assertEquals(SoftPeach, resolvedPeachBg)
        assertEquals(OnPeachText, resolvedOnPeach)
    }

    @Test
    fun allColorSchemes_andSemanticFinancialColors_satisfyWcagAaContrast() {
        assertSchemeContrast("LightColorScheme", LightColorScheme)
        assertSchemeContrast("DarkColorScheme", DarkColorScheme)
        assertSchemeContrast("AdaptiveDynamicLightColorScheme", AdaptiveDynamicLightColorScheme)
        assertSchemeContrast("AdaptiveDynamicDarkColorScheme", AdaptiveDynamicDarkColorScheme)

        // Semantic income/expense text on primary surfaces
        assertTrue(
            "Light IncomeEmerald on FrostSurface must be >= 4.5:1",
            contrastRatio(IncomeEmerald, FrostSurface) >= 4.5
        )
        assertTrue(
            "Light ExpenseRose on FrostSurface must be >= 4.5:1",
            contrastRatio(ExpenseRose, FrostSurface) >= 4.5
        )
        assertTrue(
            "Dark IncomeEmeraldDark on ObsidianSurfaceContainerHigh must be >= 4.5:1",
            contrastRatio(IncomeEmeraldDark, ObsidianSurfaceContainerHigh) >= 4.5
        )
        assertTrue(
            "Dark ExpenseRoseDark on ObsidianSurfaceContainerHigh must be >= 4.5:1",
            contrastRatio(ExpenseRoseDark, ObsidianSurfaceContainerHigh) >= 4.5
        )

        // Badge containers (light & dark)
        assertTrue(contrastRatio(OnMintText, LightMint) >= 4.5)
        assertTrue(contrastRatio(LightMint, LightMintDark) >= 4.5)
        assertTrue(contrastRatio(OnPeachText, SoftPeach) >= 4.5)
        assertTrue(contrastRatio(SoftPeach, SoftPeachDark) >= 4.5)

        // Active nav pill & poster gradient stops with Color.White
        assertTrue(contrastRatio(Color.White, Color(0xFF2563EB)) >= 4.5)
        assertTrue(contrastRatio(Color.White, Color(0xFF5562F2)) >= 4.5)

        // Heatmap strong gain / spend tiles with Color.White
        assertTrue(contrastRatio(Color.White, Color(0xFF047857)) >= 4.5)
        assertTrue(contrastRatio(Color.White, Color(0xFFDC2626)) >= 4.5)
    }
}
