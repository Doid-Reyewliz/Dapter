package app.dapter.finance.e2e.expressive.tier1

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.ui.theme.ActionFabShape
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.BottomNavItemPillShape
import app.dapter.finance.ui.theme.BottomNavPillShape
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.ButtonShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.CircleAvatarShape
import app.dapter.finance.ui.theme.DialogShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.GoogleSansFlexRoundedFontFamily
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SmallCardShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.createRoundedNumberTextStyle
import app.dapter.finance.ui.theme.tabularMoney
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Tier1TypographyAndShapesMotionE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Test
    fun t1_typography_all30BaselineAndEmphasizedStylesPopulatedWithTnum() {
        var typography: Typography? = null
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer {
                typography = MaterialTheme.typography
            }
        }
        val t = requireNotNull(typography)
        val all30 = listOf(
            "displayLarge" to t.displayLarge,
            "displayMedium" to t.displayMedium,
            "displaySmall" to t.displaySmall,
            "headlineLarge" to t.headlineLarge,
            "headlineMedium" to t.headlineMedium,
            "headlineSmall" to t.headlineSmall,
            "titleLarge" to t.titleLarge,
            "titleMedium" to t.titleMedium,
            "titleSmall" to t.titleSmall,
            "bodyLarge" to t.bodyLarge,
            "bodyMedium" to t.bodyMedium,
            "bodySmall" to t.bodySmall,
            "labelLarge" to t.labelLarge,
            "labelMedium" to t.labelMedium,
            "labelSmall" to t.labelSmall,
            "displayLargeEmphasized" to t.displayLargeEmphasized,
            "displayMediumEmphasized" to t.displayMediumEmphasized,
            "displaySmallEmphasized" to t.displaySmallEmphasized,
            "headlineLargeEmphasized" to t.headlineLargeEmphasized,
            "headlineMediumEmphasized" to t.headlineMediumEmphasized,
            "headlineSmallEmphasized" to t.headlineSmallEmphasized,
            "titleLargeEmphasized" to t.titleLargeEmphasized,
            "titleMediumEmphasized" to t.titleMediumEmphasized,
            "titleSmallEmphasized" to t.titleSmallEmphasized,
            "bodyLargeEmphasized" to t.bodyLargeEmphasized,
            "bodyMediumEmphasized" to t.bodyMediumEmphasized,
            "bodySmallEmphasized" to t.bodySmallEmphasized,
            "labelLargeEmphasized" to t.labelLargeEmphasized,
            "labelMediumEmphasized" to t.labelMediumEmphasized,
            "labelSmallEmphasized" to t.labelSmallEmphasized
        )

        assertEquals(30, all30.size)
        all30.forEach { (name, style) ->
            assertTrue("$name fontSize > 0", style.fontSize.value > 0f)
            assertTrue("$name lineHeight >= fontSize", style.lineHeight.value >= style.fontSize.value)
            assertNotNull("$name fontFamily must be set", style.fontFamily)
            assertTrue(
                "$name must include tabular numerals 'tnum' (was '${style.fontFeatureSettings}')",
                style.fontFeatureSettings?.contains("tnum") == true
            )
        }
    }

    @Test
    fun t2_typography_scaleHierarchyAndEmphasizedWeightContrast() {
        var typography: Typography? = null
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer {
                typography = MaterialTheme.typography
            }
        }
        val t = requireNotNull(typography)

        // Monotonic descending size within each family
        assertTrue(t.displayLarge.fontSize > t.displayMedium.fontSize)
        assertTrue(t.displayMedium.fontSize > t.displaySmall.fontSize)
        assertTrue(t.headlineLarge.fontSize > t.headlineMedium.fontSize)
        assertTrue(t.headlineMedium.fontSize > t.headlineSmall.fontSize)
        assertTrue(t.titleLarge.fontSize > t.titleMedium.fontSize)
        assertTrue(t.titleMedium.fontSize > t.titleSmall.fontSize)
        assertTrue(t.bodyLarge.fontSize > t.bodyMedium.fontSize)
        assertTrue(t.bodyMedium.fontSize > t.bodySmall.fontSize)
        assertTrue(t.labelLarge.fontSize > t.labelMedium.fontSize)
        assertTrue(t.labelMedium.fontSize > t.labelSmall.fontSize)

        // Emphasized variants maintain weight >= baseline
        val baselineEmphasizedPairs = listOf(
            "displayLarge" to (t.displayLarge to t.displayLargeEmphasized),
            "displayMedium" to (t.displayMedium to t.displayMediumEmphasized),
            "displaySmall" to (t.displaySmall to t.displaySmallEmphasized),
            "headlineLarge" to (t.headlineLarge to t.headlineLargeEmphasized),
            "headlineMedium" to (t.headlineMedium to t.headlineMediumEmphasized),
            "headlineSmall" to (t.headlineSmall to t.headlineSmallEmphasized),
            "titleLarge" to (t.titleLarge to t.titleLargeEmphasized),
            "titleMedium" to (t.titleMedium to t.titleMediumEmphasized),
            "titleSmall" to (t.titleSmall to t.titleSmallEmphasized),
            "bodyLarge" to (t.bodyLarge to t.bodyLargeEmphasized),
            "bodyMedium" to (t.bodyMedium to t.bodyMediumEmphasized),
            "bodySmall" to (t.bodySmall to t.bodySmallEmphasized),
            "labelLarge" to (t.labelLarge to t.labelLargeEmphasized),
            "labelMedium" to (t.labelMedium to t.labelMediumEmphasized),
            "labelSmall" to (t.labelSmall to t.labelSmallEmphasized)
        )
        baselineEmphasizedPairs.forEach { (name, pair) ->
            val baseW = pair.first.fontWeight?.weight ?: 400
            val empW = pair.second.fontWeight?.weight ?: 0
            assertTrue("$name emphasized weight ($empW) >= baseline ($baseW)", empW >= baseW)
        }
    }

    @Test
    fun t3_typography_all9HeaderPresetsRenderAndPropagate() {
        assertEquals(9, HeaderTypographyConfig.ALL_PRESETS.size)

        var activePreset by mutableStateOf(HeaderTypographyConfig.ALL_PRESETS.first())
        var resolvedDisplayLargeWeight = 0

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(headerConfig = activePreset) {
                resolvedDisplayLargeWeight = MaterialTheme.typography.displayLarge.fontWeight?.weight ?: 0
                Text(
                    text = activePreset.formatText("Dapter Finance"),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        HeaderTypographyConfig.ALL_PRESETS.forEach { preset ->
            composeTestRule.runOnIdle { activePreset = preset }
            composeTestRule.waitForIdle()
            val expectedText = if (preset.isUppercase) "DAPTER FINANCE" else "Dapter Finance"
            assertEquals(expectedText, preset.formatText("Dapter Finance"))
            composeTestRule.onNodeWithText(expectedText).assertIsDisplayed()
            assertEquals(
                "Preset ${preset.presetName} displayLarge weight must propagate",
                preset.weight.coerceIn(100, 1000),
                resolvedDisplayLargeWeight
            )
        }
    }

    @Test
    fun t4_typography_googleSansFlexAndTabularMoneyHelpers() {
        assertNotNull(GoogleSansFlexFontFamily)
        assertNotNull(GoogleSansFlexRoundedFontFamily)

        val tabular = TextStyle.Default.tabularMoney()
        assertEquals("tnum", tabular.fontFeatureSettings)

        val roundedNum = createRoundedNumberTextStyle()
        assertEquals("tnum", roundedNum.fontFeatureSettings)
        assertEquals(GoogleSansFlexFontFamily, roundedNum.fontFamily)
    }

    @Test
    fun t5_shapes_all8Material3ExpressiveTokensMonotonicAndValid() {
        var shapes: Shapes? = null
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer {
                shapes = MaterialTheme.shapes
            }
        }
        val s = requireNotNull(shapes)
        val density = Density(1f)
        val size = Size(400f, 200f)

        fun radiusPx(shape: CornerBasedShape): Float {
            val outline = shape.createOutline(size, LayoutDirection.Ltr, density)
            assertTrue("Shape must produce non-empty outline", outline.bounds.width > 0f && outline.bounds.height > 0f)
            return shape.topStart.toPx(size, density)
        }

        val radii = listOf(
            radiusPx(s.extraSmall),
            radiusPx(s.small),
            radiusPx(s.medium),
            radiusPx(s.large),
            radiusPx(s.largeIncreased),
            radiusPx(s.extraLarge),
            radiusPx(s.extraLargeIncreased),
            radiusPx(s.extraExtraLarge)
        )

        for (i in 0 until radii.lastIndex) {
            assertTrue(
                "Shape token #$i (${radii[i]}) must be <= token #${i + 1} (${radii[i + 1]})",
                radii[i] <= radii[i + 1]
            )
        }
        assertTrue("extraExtraLarge must exceed extraSmall", radii.last() > radii.first())
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun t6_shapes_semanticAliasesAndMaterialShapesPresetsValidOutlines() {
        val density = Density(1f)
        val size = Size(200f, 100f)

        val aliases: List<Pair<String, Shape>> = listOf(
            "HeroCardShape" to HeroCardShape,
            "BentoCardShape" to BentoCardShape,
            "CardShape" to CardShape,
            "SubCardShape" to SubCardShape,
            "SmallCardShape" to SmallCardShape,
            "ChipShape" to ChipShape,
            "BottomNavPillShape" to BottomNavPillShape,
            "BottomNavItemPillShape" to BottomNavItemPillShape,
            "BottomSheetShape" to BottomSheetShape,
            "DialogShape" to DialogShape,
            "ActionFabShape" to ActionFabShape,
            "CircleAvatarShape" to CircleAvatarShape,
            "PillShape" to PillShape,
            "ButtonShape" to ButtonShape
        )
        aliases.forEach { (name, shape) ->
            val outline = shape.createOutline(size, LayoutDirection.Ltr, density)
            val bounds = outline.bounds
            assertFalse("$name bounds must not contain NaN", bounds.width.isNaN() || bounds.height.isNaN())
            assertTrue("$name outline must have positive dimensions", bounds.width > 0f && bounds.height > 0f)
        }

        val resolvedPolygonShapes = mutableListOf<Pair<String, Shape>>()
        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer {
                resolvedPolygonShapes.clear()
                resolvedPolygonShapes.add("Circle" to MaterialShapes.Circle.toShape())
                resolvedPolygonShapes.add("Cookie9Sided" to MaterialShapes.Cookie9Sided.toShape())
                resolvedPolygonShapes.add("Clover4Leaf" to MaterialShapes.Clover4Leaf.toShape())
                resolvedPolygonShapes.add("SoftBurst" to MaterialShapes.SoftBurst.toShape())
                resolvedPolygonShapes.add("Pill" to MaterialShapes.Pill.toShape())
                resolvedPolygonShapes.add("Heart" to MaterialShapes.Heart.toShape())
            }
        }

        assertEquals(6, resolvedPolygonShapes.size)
        resolvedPolygonShapes.forEach { (name, shape) ->
            val outline = shape.createOutline(Size(120f, 120f), LayoutDirection.Ltr, density)
            assertTrue("$name should produce Outline.Generic", outline is Outline.Generic)
            val bounds = outline.bounds
            assertFalse("$name bounds must be finite", bounds.width.isNaN() || bounds.height.isNaN())
            assertTrue("$name outline must be non-empty", bounds.width > 0f && bounds.height > 0f)
        }
    }

    @Test
    fun t7_motion_materialThemeMotionSchemeExpressiveSpatialAndEffects() {
        var fastSpatial: Any? = null
        var defaultSpatial: Any? = null
        var slowSpatial: Any? = null
        var fastEffects: Any? = null
        var defaultEffects: Any? = null
        var slowEffects: Any? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer {
                val scheme = MaterialTheme.motionScheme
                fastSpatial = scheme.fastSpatialSpec<Float>()
                defaultSpatial = scheme.defaultSpatialSpec<Float>()
                slowSpatial = scheme.slowSpatialSpec<Float>()
                fastEffects = scheme.fastEffectsSpec<Float>()
                defaultEffects = scheme.defaultEffectsSpec<Float>()
                slowEffects = scheme.slowEffectsSpec<Float>()
            }
        }

        listOf(fastSpatial, defaultSpatial, slowSpatial).forEach { spec ->
            assertTrue("Spatial spec must be SpringSpec, was $spec", spec is SpringSpec<*>)
            assertTrue(
                "Expressive spatial spring must allow bounce (dampingRatio < 1.0f)",
                (spec as SpringSpec<*>).dampingRatio < 1.0f
            )
        }

        listOf(fastEffects, defaultEffects, slowEffects).forEach { spec ->
            assertTrue("Effects spec must be SpringSpec, was $spec", spec is SpringSpec<*>)
            assertEquals(
                "Effects spring must be critically damped (no overshoot)",
                Spring.DampingRatioNoBouncy,
                (spec as SpringSpec<*>).dampingRatio,
                0.001f
            )
        }
    }

    @Test
    fun t8_motion_expressiveMotionTokensChromeMovesMoneySettlesAndReducedMotionSnap() {
        // Scale 1f: animators enabled
        ExpressiveE2ETestHarness.setAnimatorDurationScale(1f)
        assertTrue(ExpressiveMotionTokens.areSystemAnimatorsEnabled())

        val counterSpring = ExpressiveMotionTokens.dataCounterSpring<Float>()
        val effectsSpring = ExpressiveMotionTokens.effectsSpring<Float>()
        assertTrue(counterSpring is SpringSpec<*>)
        assertTrue(effectsSpring is SpringSpec<*>)
        assertEquals(Spring.DampingRatioNoBouncy, (counterSpring as SpringSpec<*>).dampingRatio, 0.001f)
        assertEquals(Spring.DampingRatioNoBouncy, (effectsSpring as SpringSpec<*>).dampingRatio, 0.001f)

        listOf(
            ExpressiveMotionTokens.bouncyPressSpring<Float>(),
            ExpressiveMotionTokens.surfaceSpring<Float>(),
            ExpressiveMotionTokens.spatialSpring<Float>()
        ).forEach { spec ->
            assertTrue(spec is SpringSpec<*>)
            assertTrue((spec as SpringSpec<*>).dampingRatio < 1.0f)
        }

        // Scale 0f: reduced motion forces SnapSpec everywhere
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        assertFalse(ExpressiveMotionTokens.areSystemAnimatorsEnabled())

        val reducedSpecs = listOf(
            ExpressiveMotionTokens.bouncyPressSpring<Float>(),
            ExpressiveMotionTokens.surfaceSpring<Float>(),
            ExpressiveMotionTokens.spatialSpring<Float>(),
            ExpressiveMotionTokens.dockPillSpring<Float>(),
            ExpressiveMotionTokens.shapeMorphSpring<Float>(),
            ExpressiveMotionTokens.effectsSpring<Float>(),
            ExpressiveMotionTokens.dataCounterSpring<Float>(),
            ExpressiveMotionTokens.effectsTween<Float>()
        )
        reducedSpecs.forEach { spec ->
            assertTrue("Reduced motion must return SnapSpec, was $spec", spec is SnapSpec<*>)
        }

        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        assertTrue(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
    }
}
