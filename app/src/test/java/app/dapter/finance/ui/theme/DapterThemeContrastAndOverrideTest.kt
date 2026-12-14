package app.dapter.finance.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
            "onSurface on surfaceContainerHighest" to (scheme.onSurface to scheme.surfaceContainerHighest),
            "onSurfaceVariant on surfaceContainerHighest" to (scheme.onSurfaceVariant to scheme.surfaceContainerHighest),
            "onError on error" to (scheme.onError to scheme.error),
            "onErrorContainer on errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "primary on surface" to (scheme.primary to scheme.surface),
            "inverseOnSurface on inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
            "inversePrimary on inverseSurface" to (scheme.inversePrimary to scheme.inverseSurface),
            "onPrimaryFixed on primaryFixed" to (scheme.onPrimaryFixed to scheme.primaryFixed),
            "onPrimaryFixedVariant on primaryFixedDim" to (scheme.onPrimaryFixedVariant to scheme.primaryFixedDim),
            "onSecondaryFixed on secondaryFixed" to (scheme.onSecondaryFixed to scheme.secondaryFixed),
            "onSecondaryFixedVariant on secondaryFixedDim" to (scheme.onSecondaryFixedVariant to scheme.secondaryFixedDim),
            "onTertiaryFixed on tertiaryFixed" to (scheme.onTertiaryFixed to scheme.tertiaryFixed),
            "onTertiaryFixedVariant on tertiaryFixedDim" to (scheme.onTertiaryFixedVariant to scheme.tertiaryFixedDim)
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
        var resolvedSurface: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = true) {
                darkFlag = isDapterDarkTheme()
                resolvedIncome = MaterialTheme.incomeColor
                resolvedExpense = MaterialTheme.expenseColor
                resolvedMintBg = MaterialTheme.mintBadgeColor
                resolvedOnMint = MaterialTheme.onMintBadgeColor
                resolvedPeachBg = MaterialTheme.peachBadgeColor
                resolvedOnPeach = MaterialTheme.onPeachBadgeColor
                resolvedSurface = MaterialTheme.colorScheme.surface
            }
        }

        assertEquals(true, darkFlag)
        assertEquals(IncomeEmeraldDark, resolvedIncome)
        assertEquals(ExpenseRoseDark, resolvedExpense)
        assertEquals(LightMintDark, resolvedMintBg)
        assertEquals(LightMint, resolvedOnMint)
        assertEquals(SoftPeachDark, resolvedPeachBg)
        assertEquals(SoftPeach, resolvedOnPeach)
        assertEquals(SurfaceDark, resolvedSurface)
        assertTrue("Dark surface must remain low-luminance", (resolvedSurface?.luminance() ?: 1f) < 0.1f)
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
        var resolvedSurface: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = false) {
                darkFlag = isDapterDarkTheme()
                resolvedIncome = MaterialTheme.incomeColor
                resolvedExpense = MaterialTheme.expenseColor
                resolvedMintBg = MaterialTheme.mintBadgeColor
                resolvedOnMint = MaterialTheme.onMintBadgeColor
                resolvedPeachBg = MaterialTheme.peachBadgeColor
                resolvedOnPeach = MaterialTheme.onPeachBadgeColor
                resolvedSurface = MaterialTheme.colorScheme.surface
            }
        }

        assertFalse(darkFlag ?: true)
        assertEquals(IncomeEmerald, resolvedIncome)
        assertEquals(ExpenseRose, resolvedExpense)
        assertEquals(LightMint, resolvedMintBg)
        assertEquals(OnMintText, resolvedOnMint)
        assertEquals(SoftPeach, resolvedPeachBg)
        assertEquals(OnPeachText, resolvedOnPeach)
        assertEquals(SurfaceLight, resolvedSurface)
        assertTrue("Light surface must remain high-luminance", (resolvedSurface?.luminance() ?: 0f) > 0.9f)
    }

    @Test
    fun dapterTheme_materialExpressiveTheme_providesMotionScheme30TypographyAnd8Shapes() {
        var fastSpatial: SpringSpec<Float>? = null
        var defaultSpatial: SpringSpec<Float>? = null
        var fastEffects: SpringSpec<Float>? = null
        var capturedTypography: Typography? = null
        var capturedShapes: Shapes? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = false) {
                fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>() as? SpringSpec<Float>
                defaultSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>() as? SpringSpec<Float>
                fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>() as? SpringSpec<Float>
                capturedTypography = MaterialTheme.typography
                capturedShapes = MaterialTheme.shapes
            }
        }

        // Verify MotionScheme.expressive() spring tokens
        assertEquals(0.6f, fastSpatial?.dampingRatio ?: 0f, 0.01f)
        assertEquals(800f, fastSpatial?.stiffness ?: 0f, 1f)
        assertEquals(0.8f, defaultSpatial?.dampingRatio ?: 0f, 0.01f)
        assertEquals(380f, defaultSpatial?.stiffness ?: 0f, 1f)
        assertEquals(1.0f, fastEffects?.dampingRatio ?: 0f, 0.01f)
        assertEquals(3800f, fastEffects?.stiffness ?: 0f, 1f)

        // Verify all 30 Typography styles (15 baseline + 15 *Emphasized) have tnum & differentiation
        val t = capturedTypography!!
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
            assertNotEquals("Emphasized style must differ from baseline", base, emph)
        }

        // Verify all 8 M3 Expressive Shape tokens
        val s = capturedShapes!!
        assertEquals(RoundedCornerShape(4.dp), s.extraSmall)
        assertEquals(RoundedCornerShape(8.dp), s.small)
        assertEquals(RoundedCornerShape(12.dp), s.medium)
        assertEquals(RoundedCornerShape(16.dp), s.large)
        assertEquals(RoundedCornerShape(20.dp), s.largeIncreased)
        assertEquals(RoundedCornerShape(28.dp), s.extraLarge)
        assertEquals(RoundedCornerShape(32.dp), s.extraLargeIncreased)
        assertEquals(RoundedCornerShape(48.dp), s.extraExtraLarge)
    }

    @Test
    fun allColorSchemes_andSemanticFinancialColors_satisfyWcagAaContrast() {
        assertSchemeContrast("LightColorScheme", LightColorScheme)
        assertSchemeContrast("DarkColorScheme", DarkColorScheme)
        assertSchemeContrast("AdaptiveDynamicLightColorScheme", AdaptiveDynamicLightColorScheme)
        assertSchemeContrast("AdaptiveDynamicDarkColorScheme", AdaptiveDynamicDarkColorScheme)

        // Semantic income/expense text on primary and elevated container surfaces
        assertTrue(
            "Light IncomeEmerald on FrostSurface must be >= 4.5:1",
            contrastRatio(IncomeEmerald, FrostSurface) >= 4.5
        )
        assertTrue(
            "Light IncomeEmerald on FrostSurfaceContainerHigh must be >= 4.5:1",
            contrastRatio(IncomeEmerald, FrostSurfaceContainerHigh) >= 4.5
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
        assertTrue(contrastRatio(Color.White, PrimaryLight) >= 4.5)
        assertTrue(contrastRatio(Color.White, SecondaryLight) >= 4.5)

        // Heatmap strong gain / spend tiles with Color.White
        assertTrue(contrastRatio(Color.White, IncomeEmerald) >= 4.5)
        assertTrue(contrastRatio(Color.White, ExpenseRose) >= 4.5)
        assertTrue(contrastRatio(Color.White, PrimaryAccessibleLight) >= 4.5)
    }

    @Test
    fun allForegroundAndSemanticExtensions_meetWcagAaAcrossAll10SurfaceRoles() {
        fun allSurfaces(scheme: ColorScheme): List<Pair<String, Color>> = listOf(
            "background" to scheme.background,
            "surface" to scheme.surface,
            "surfaceDim" to scheme.surfaceDim,
            "surfaceBright" to scheme.surfaceBright,
            "surfaceVariant" to scheme.surfaceVariant,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest
        )

        var lightScheme: ColorScheme? = null
        var darkScheme: ColorScheme? = null
        var lightIncome: Color? = null
        var lightExpense: Color? = null
        var lightBlue: Color? = null
        var lightViolet: Color? = null
        var lightCyan: Color? = null
        var darkIncome: Color? = null
        var darkExpense: Color? = null
        var darkBlue: Color? = null
        var darkViolet: Color? = null
        var darkCyan: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = false) {
                lightScheme = MaterialTheme.colorScheme
                lightIncome = MaterialTheme.incomeColor
                lightExpense = MaterialTheme.expenseColor
                lightBlue = MaterialTheme.brandBlue
                lightViolet = MaterialTheme.brandViolet
                lightCyan = MaterialTheme.brandCyan
            }
            DapterTheme(darkTheme = true) {
                darkScheme = MaterialTheme.colorScheme
                darkIncome = MaterialTheme.incomeColor
                darkExpense = MaterialTheme.expenseColor
                darkBlue = MaterialTheme.brandBlue
                darkViolet = MaterialTheme.brandViolet
                darkCyan = MaterialTheme.brandCyan
            }
        }

        val resolvedLight = lightScheme!!
        val resolvedDark = darkScheme!!

        val lightForegrounds = listOf(
            "primary" to resolvedLight.primary,
            "secondary" to resolvedLight.secondary,
            "tertiary" to resolvedLight.tertiary,
            "error" to resolvedLight.error,
            "incomeColor" to lightIncome!!,
            "expenseColor" to lightExpense!!,
            "brandBlue" to lightBlue!!,
            "brandViolet" to lightViolet!!,
            "brandCyan" to lightCyan!!
        )
        val darkForegrounds = listOf(
            "primary" to resolvedDark.primary,
            "secondary" to resolvedDark.secondary,
            "tertiary" to resolvedDark.tertiary,
            "error" to resolvedDark.error,
            "incomeColor" to darkIncome!!,
            "expenseColor" to darkExpense!!,
            "brandBlue" to darkBlue!!,
            "brandViolet" to darkViolet!!,
            "brandCyan" to darkCyan!!
        )

        listOf(
            "Light" to (resolvedLight to lightForegrounds),
            "Dark" to (resolvedDark to darkForegrounds)
        ).forEach { (mode, pair) ->
            val (scheme, foregrounds) = pair
            allSurfaces(scheme).forEach { (surfaceName, surfaceColor) ->
                foregrounds.forEach { (fgName, fgColor) ->
                    val ratio = contrastRatio(fgColor, surfaceColor)
                    assertTrue(
                        "$mode $fgName on $surfaceName must meet WCAG AA >= 4.5:1 (was ${String.format("%.2f", ratio)}:1)",
                        ratio >= 4.5
                    )
                }
            }
        }

        // Also assert AdaptiveDynamic schemes satisfy >= 4.5:1 for primary/secondary/tertiary/error across all 10 surfaces
        listOf(
            "AdaptiveDynamicLight" to AdaptiveDynamicLightColorScheme,
            "AdaptiveDynamicDark" to AdaptiveDynamicDarkColorScheme
        ).forEach { (name, scheme) ->
            val fgRoles = listOf(
                "primary" to scheme.primary,
                "secondary" to scheme.secondary,
                "tertiary" to scheme.tertiary,
                "error" to scheme.error
            )
            allSurfaces(scheme).forEach { (surfaceName, surfaceColor) ->
                fgRoles.forEach { (fgName, fgColor) ->
                    val ratio = contrastRatio(fgColor, surfaceColor)
                    assertTrue(
                        "$name $fgName on $surfaceName must meet WCAG AA >= 4.5:1 (was ${String.format("%.2f", ratio)}:1)",
                        ratio >= 4.5
                    )
                }
            }
        }
    }

    @Test
    fun headerTypographyPresets_preserveMonotonicWeightHierarchy_andPillShapeCreatesValidOutline() {
        HeaderTypographyConfig.ALL_PRESETS.forEach { preset ->
            val typo = createAppTypography(preset)
            val hl = typo.headlineLarge.fontWeight?.weight ?: 0
            val hm = typo.headlineMedium.fontWeight?.weight ?: 0
            val hs = typo.headlineSmall.fontWeight?.weight ?: 0
            val tl = typo.titleLarge.fontWeight?.weight ?: 0
            assertTrue("${preset.presetName}: headlineLarge ($hl) >= headlineMedium ($hm)", hl >= hm)
            assertTrue("${preset.presetName}: headlineMedium ($hm) >= headlineSmall ($hs)", hm >= hs)
            assertTrue("${preset.presetName}: headlineSmall ($hs) >= titleLarge ($tl)", hs >= tl)
        }

        val pillOutline = M3ExpressiveShapes.Pill.createOutline(
            size = Size(200f, 80f),
            layoutDirection = LayoutDirection.Ltr,
            density = Density(1f)
        )
        assertTrue("M3ExpressiveShapes.Pill must produce non-empty outline", pillOutline.bounds.width > 0f && pillOutline.bounds.height > 0f)
    }
}
