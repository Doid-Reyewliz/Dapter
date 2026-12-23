package app.dapter.finance.e2e.expressive.tier1

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.ui.theme.AdaptiveDynamicDarkColorScheme
import app.dapter.finance.ui.theme.AdaptiveDynamicLightColorScheme
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.LocalDapterDarkTheme
import app.dapter.finance.ui.theme.brandBlue
import app.dapter.finance.ui.theme.brandCyan
import app.dapter.finance.ui.theme.brandViolet
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.heroContainerColor
import app.dapter.finance.ui.theme.heroOnContainerColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class Tier1ThemeAndPaletteE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Test
    fun t1_theme_explicitLightAndDarkColorSchemesPropagateAllRoles() {
        var lightScheme: ColorScheme? = null
        var darkScheme: ColorScheme? = null
        var lightDarkFlag: Boolean? = null
        var darkDarkFlag: Boolean? = null
        var lightLocalFlag: Boolean? = null
        var darkLocalFlag: Boolean? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false) {
                lightScheme = MaterialTheme.colorScheme
                lightDarkFlag = isDapterDarkTheme()
                lightLocalFlag = LocalDapterDarkTheme.current
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true) {
                darkScheme = MaterialTheme.colorScheme
                darkDarkFlag = isDapterDarkTheme()
                darkLocalFlag = LocalDapterDarkTheme.current
            }
        }

        val resolvedLight = requireNotNull(lightScheme)
        val resolvedDark = requireNotNull(darkScheme)

        assertEquals(false, lightDarkFlag)
        assertEquals(false, lightLocalFlag)
        assertEquals(true, darkDarkFlag)
        assertEquals(true, darkLocalFlag)

        assertTrue(
            "Light background must have high luminance",
            ExpressiveE2ETestHarness.relativeLuminance(resolvedLight.background) > 0.7
        )
        assertTrue(
            "Dark background must have low luminance",
            ExpressiveE2ETestHarness.relativeLuminance(resolvedDark.background) < 0.1
        )
        assertNotEquals(resolvedLight.primary, resolvedDark.primary)
        assertNotEquals(resolvedLight.surfaceContainer, resolvedDark.surfaceContainer)

        listOf("Light" to resolvedLight, "Dark" to resolvedDark).forEach { (name, scheme) ->
            val roles = listOf(
                scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer,
                scheme.inversePrimary, scheme.secondary, scheme.onSecondary, scheme.secondaryContainer,
                scheme.onSecondaryContainer, scheme.tertiary, scheme.onTertiary, scheme.tertiaryContainer,
                scheme.onTertiaryContainer, scheme.background, scheme.onBackground, scheme.surface,
                scheme.onSurface, scheme.surfaceVariant, scheme.onSurfaceVariant, scheme.surfaceTint,
                scheme.inverseSurface, scheme.inverseOnSurface, scheme.error, scheme.onError,
                scheme.errorContainer, scheme.onErrorContainer, scheme.outline, scheme.outlineVariant,
                scheme.scrim, scheme.surfaceBright, scheme.surfaceDim, scheme.surfaceContainerLowest,
                scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest, scheme.primaryFixed, scheme.primaryFixedDim,
                scheme.onPrimaryFixed, scheme.onPrimaryFixedVariant, scheme.secondaryFixed,
                scheme.secondaryFixedDim, scheme.onSecondaryFixed, scheme.onSecondaryFixedVariant,
                scheme.tertiaryFixed, scheme.tertiaryFixedDim, scheme.onTertiaryFixed,
                scheme.onTertiaryFixedVariant
            )
            roles.forEachIndexed { idx, color ->
                assertNotEquals("$name role #$idx must not be Unspecified", Color.Unspecified, color)
                assertEquals("$name role #$idx must be opaque", 1f, color.alpha, 0.001f)
            }
        }
    }

    @Test
    fun t2_theme_tonalSurfaceElevationHierarchyMonotonicInLightAndDark() {
        var lightScheme: ColorScheme? = null
        var darkScheme: ColorScheme? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false) {
                lightScheme = MaterialTheme.colorScheme
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true) {
                darkScheme = MaterialTheme.colorScheme
            }
        }

        val light = requireNotNull(lightScheme)
        val dark = requireNotNull(darkScheme)

        fun lum(c: Color) = ExpressiveE2ETestHarness.relativeLuminance(c)

        // Light mode: lowest is brightest, highest is deepest
        assertTrue(lum(light.surfaceContainerLowest) >= lum(light.surfaceContainerLow))
        assertTrue(lum(light.surfaceContainerLow) >= lum(light.surfaceContainer))
        assertTrue(lum(light.surfaceContainer) >= lum(light.surfaceContainerHigh))
        assertTrue(lum(light.surfaceContainerHigh) >= lum(light.surfaceContainerHighest))
        assertTrue(
            "Light mode tonal surfaceContainerLowest must be brighter than surfaceContainerHighest",
            lum(light.surfaceContainerLowest) > lum(light.surfaceContainerHighest)
        )
        assertTrue(lum(light.surfaceBright) >= lum(light.surface))
        assertTrue(lum(light.surface) >= lum(light.surfaceDim))

        // Dark mode: lowest is darkest, highest is lightest
        assertTrue(lum(dark.surfaceContainerLowest) <= lum(dark.surfaceContainerLow))
        assertTrue(lum(dark.surfaceContainerLow) <= lum(dark.surfaceContainer))
        assertTrue(lum(dark.surfaceContainer) <= lum(dark.surfaceContainerHigh))
        assertTrue(lum(dark.surfaceContainerHigh) <= lum(dark.surfaceContainerHighest))
        assertTrue(
            "Dark mode tonal surfaceContainerHighest must be lighter than surfaceContainerLowest",
            lum(dark.surfaceContainerHighest) > lum(dark.surfaceContainerLowest)
        )
        assertTrue(lum(dark.surfaceBright) >= lum(dark.surface))
        assertTrue(lum(dark.surface) >= lum(dark.surfaceDim))
    }

    @Test
    fun t3_theme_lightAndDarkColorSchemesSatisfyWcagContrast() {
        var lightScheme: ColorScheme? = null
        var darkScheme: ColorScheme? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false) {
                lightScheme = MaterialTheme.colorScheme
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true) {
                darkScheme = MaterialTheme.colorScheme
            }
        }

        val light = requireNotNull(lightScheme)
        val dark = requireNotNull(darkScheme)

        ExpressiveE2ETestHarness.assertSchemeContrast("Light", light)
        ExpressiveE2ETestHarness.assertSchemeContrast("Dark", dark)

        // Core reading surfaces enforce WCAG AAA >= 7.0:1
        listOf("Light" to light, "Dark" to dark).forEach { (name, s) ->
            ExpressiveE2ETestHarness.assertWcagAA("$name onBackground/background AAA", s.onBackground, s.background, 7.0)
            ExpressiveE2ETestHarness.assertWcagAA("$name onSurface/surface AAA", s.onSurface, s.surface, 7.0)
            ExpressiveE2ETestHarness.assertWcagAA("$name onPrimaryContainer/primaryContainer AAA", s.onPrimaryContainer, s.primaryContainer, 7.0)
        }
    }

    @Test
    fun t4_theme_all11SemanticExtensionsContrastAndDistinctness() {
        data class SemanticSnapshot(
            val surface: Color,
            val surfaceHigh: Color,
            val income: Color,
            val expense: Color,
            val mintBg: Color,
            val onMint: Color,
            val peachBg: Color,
            val onPeach: Color,
            val heroBg: Color,
            val onHero: Color,
            val blue: Color,
            val violet: Color,
            val cyan: Color
        )

        @Composable
        fun captureSemantics(): SemanticSnapshot = SemanticSnapshot(
            surface = MaterialTheme.colorScheme.surface,
            surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh,
            income = MaterialTheme.incomeColor,
            expense = MaterialTheme.expenseColor,
            mintBg = MaterialTheme.mintBadgeColor,
            onMint = MaterialTheme.onMintBadgeColor,
            peachBg = MaterialTheme.peachBadgeColor,
            onPeach = MaterialTheme.onPeachBadgeColor,
            heroBg = MaterialTheme.heroContainerColor,
            onHero = MaterialTheme.heroOnContainerColor,
            blue = MaterialTheme.brandBlue,
            violet = MaterialTheme.brandViolet,
            cyan = MaterialTheme.brandCyan
        )

        var lightSnap: SemanticSnapshot? = null
        var darkSnap: SemanticSnapshot? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false) {
                lightSnap = captureSemantics()
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true) {
                darkSnap = captureSemantics()
            }
        }

        listOf("Light" to requireNotNull(lightSnap), "Dark" to requireNotNull(darkSnap)).forEach { (name, snap) ->
            assertNotEquals("$name income != expense", snap.income, snap.expense)
            assertNotEquals("$name brandBlue != brandViolet", snap.blue, snap.violet)
            assertNotEquals("$name brandViolet != brandCyan", snap.violet, snap.cyan)
            assertEquals(1f, snap.income.alpha, 0.001f)
            assertEquals(1f, snap.expense.alpha, 0.001f)

            ExpressiveE2ETestHarness.assertWcagAA("$name income on surface", snap.income, snap.surface)
            ExpressiveE2ETestHarness.assertWcagAA("$name expense on surface", snap.expense, snap.surface)
            ExpressiveE2ETestHarness.assertWcagAA("$name income on surfaceContainerHigh", snap.income, snap.surfaceHigh)
            ExpressiveE2ETestHarness.assertWcagAA("$name expense on surfaceContainerHigh", snap.expense, snap.surfaceHigh)
            ExpressiveE2ETestHarness.assertWcagAA("$name onMintBadge on mintBadge", snap.onMint, snap.mintBg)
            ExpressiveE2ETestHarness.assertWcagAA("$name onPeachBadge on peachBadge", snap.onPeach, snap.peachBg)
            ExpressiveE2ETestHarness.assertWcagAA("$name heroOnContainer on heroContainer", snap.onHero, snap.heroBg)
        }
    }

    @Test
    fun t5_theme_dynamicColorLightAndDarkFallbackAndContrastOnSdk36() {
        var dynLight: ColorScheme? = null
        var dynDark: ColorScheme? = null
        var dynLightDarkFlag: Boolean? = null
        var dynDarkDarkFlag: Boolean? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false, dynamicColor = true) {
                dynLight = MaterialTheme.colorScheme
                dynLightDarkFlag = isDapterDarkTheme()
            }
            ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true, dynamicColor = true) {
                dynDark = MaterialTheme.colorScheme
                dynDarkDarkFlag = isDapterDarkTheme()
            }
        }

        val resolvedLight = requireNotNull(dynLight)
        val resolvedDark = requireNotNull(dynDark)
        assertEquals(false, dynLightDarkFlag)
        assertEquals(true, dynDarkDarkFlag)
        assertTrue(
            ExpressiveE2ETestHarness.relativeLuminance(resolvedLight.background) >
                ExpressiveE2ETestHarness.relativeLuminance(resolvedDark.background)
        )
        ExpressiveE2ETestHarness.assertSchemeContrast("DynamicLightSdk36", resolvedLight)
        ExpressiveE2ETestHarness.assertSchemeContrast("DynamicDarkSdk36", resolvedDark)
    }

    @Test
    fun t6_theme_nestedDapterThemeOverrideIsolatesScope() {
        var outerDarkBefore: Boolean? = null
        var innerDark: Boolean? = null
        var outerDarkAfter: Boolean? = null
        var innerIncome: Color? = null
        var outerIncome: Color? = null

        composeTestRule.setContent {
            DapterTheme(darkTheme = true) {
                outerDarkBefore = isDapterDarkTheme()
                outerIncome = MaterialTheme.incomeColor
                DapterTheme(darkTheme = false) {
                    innerDark = isDapterDarkTheme()
                    innerIncome = MaterialTheme.incomeColor
                }
                outerDarkAfter = isDapterDarkTheme()
            }
        }

        assertEquals(true, outerDarkBefore)
        assertFalse(innerDark ?: true)
        assertEquals(true, outerDarkAfter)
        assertNotNull(innerIncome)
        assertNotNull(outerIncome)
        assertNotEquals(innerIncome, outerIncome)

        ExpressiveE2ETestHarness.assertSchemeContrast("LightColorScheme", LightColorScheme)
        ExpressiveE2ETestHarness.assertSchemeContrast("DarkColorScheme", DarkColorScheme)
        ExpressiveE2ETestHarness.assertSchemeContrast("AdaptiveDynamicLightColorScheme", AdaptiveDynamicLightColorScheme)
        ExpressiveE2ETestHarness.assertSchemeContrast("AdaptiveDynamicDarkColorScheme", AdaptiveDynamicDarkColorScheme)
    }

    @Test
    fun t7_theme_solidTonalCardsRenderWithReadableTextInLightAndDark() {
        composeTestRule.setContent {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Light Tonal Card 125 000 ₸",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                ExpressiveE2ETestHarness.DapterTestContainer(darkTheme = true) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Dark Tonal Card 125 000 ₸",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Light Tonal Card 125 000 ₸").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dark Tonal Card 125 000 ₸").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }
}
