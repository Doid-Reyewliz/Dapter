package app.dapter.finance

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.core.sensor.isShakeAcceleration
import app.dapter.finance.core.sensor.rememberShakePrivacyToggleState
import app.dapter.finance.core.ui.motion.BlurredAnimatedVisibility
import app.dapter.finance.core.ui.motion.Cookie9SidedToCircleMorphShape
import app.dapter.finance.core.ui.motion.MorphShapes
import app.dapter.finance.core.ui.motion.ParabolicOverscrollConnection
import app.dapter.finance.core.ui.motion.computeParabolicOverscroll
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.presentation.components.AnimatedKztAmount
import app.dapter.finance.presentation.components.BudgetAnimatedGradientMeshCard
import app.dapter.finance.presentation.components.CategoryDistributionDonutCard
import app.dapter.finance.presentation.components.M3ExpressiveColumnBarChart
import app.dapter.finance.presentation.components.SpotlightTutorial
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.navigation.navigationTransitionInputBlocker
import app.dapter.finance.presentation.navigation.shouldBlockNavigationInput
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowValueAnimator

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class Phase2SwarmAnimationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeLifecycleOwner(
        initialState: Lifecycle.State = Lifecycle.State.RESUMED
    ) : LifecycleOwner {
        val registry: LifecycleRegistry = LifecycleRegistry.createUnsafe(this).apply {
            currentState = initialState
        }
        override val lifecycle: Lifecycle get() = registry
    }

    private fun setAnimatorDurationScale(scale: Float) {
        try {
            val method = ValueAnimator::class.java.getDeclaredMethod(
                "setDurationScale",
                Float::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(null, scale)
        } catch (_: Throwable) {
            val shadowMethod = ShadowValueAnimator::class.java.getDeclaredMethod(
                "setDurationScale",
                Float::class.javaPrimitiveType
            )
            shadowMethod.isAccessible = true
            shadowMethod.invoke(null, scale)
        }
    }

    @After
    fun tearDown() {
        try {
            setAnimatorDurationScale(1f)
            ShadowValueAnimator.reset()
        } catch (_: Throwable) {
        }
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @Test
    fun expressiveMotionTokens_enforcesNoBouncyMoneyAndRespectsOsAnimatorToggle() {
        setAnimatorDurationScale(1f)
        assertTrue(ExpressiveMotionTokens.areSystemAnimatorsEnabled())

        val effectsSpec = ExpressiveMotionTokens.effectsSpring<Float>()
        assertTrue(effectsSpec is SpringSpec<Float>)
        assertEquals(Spring.DampingRatioNoBouncy, (effectsSpec as SpringSpec<Float>).dampingRatio, 0.0001f)

        val counterSpec = ExpressiveMotionTokens.dataCounterSpring<Float>()
        assertTrue(counterSpec is SpringSpec<Float>)
        assertEquals(Spring.DampingRatioNoBouncy, (counterSpec as SpringSpec<Float>).dampingRatio, 0.0001f)

        val spatialSpec = ExpressiveMotionTokens.spatialSpring<Float>()
        assertTrue(spatialSpec is SpringSpec<Float>)
        assertEquals(0.76f, (spatialSpec as SpringSpec<Float>).dampingRatio, 0.0001f)

        setAnimatorDurationScale(0f)
        assertFalse(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
        assertTrue(ExpressiveMotionTokens.spatialSpring<Float>() is SnapSpec<Float>)
        assertTrue(ExpressiveMotionTokens.effectsSpring<Float>() is SnapSpec<Float>)
        assertTrue(ExpressiveMotionTokens.effectsTween<Float>() is SnapSpec<Float>)

        setAnimatorDurationScale(1f)
        assertTrue(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
    }

    @Test
    fun overscroll_computeParabolicOverscroll_isMonotonicClampedAndSafe() {
        val maxPx = 150f
        assertEquals(0f, computeParabolicOverscroll(0f, maxPx), 0.001f)
        assertEquals(0f, computeParabolicOverscroll(Float.NaN, maxPx), 0.001f)
        assertEquals(0f, computeParabolicOverscroll(Float.POSITIVE_INFINITY, maxPx), 0.001f)
        assertEquals(0f, computeParabolicOverscroll(100f, 0f), 0.001f)
        assertEquals(0f, computeParabolicOverscroll(100f, maxPx, resistance = 0f), 0.001f)

        val o1 = computeParabolicOverscroll(50f, maxPx)
        val o2 = computeParabolicOverscroll(150f, maxPx)
        val o3 = computeParabolicOverscroll(500f, maxPx)
        val oHuge = computeParabolicOverscroll(100_000f, maxPx)

        assertTrue(o1 > 0f)
        assertTrue(o1 < o2)
        assertTrue(o2 < o3)
        assertTrue(oHuge <= maxPx)

        // Diminishing returns: second 100px yields strictly less stretch than first 100px
        val deltaFirst100 = computeParabolicOverscroll(100f, maxPx)
        val deltaSecond100 = computeParabolicOverscroll(200f, maxPx) - deltaFirst100
        assertTrue(deltaSecond100 in 0f..<deltaFirst100)

        // Negative direction symmetry & clamping
        val negHuge = computeParabolicOverscroll(-100_000f, maxPx)
        assertTrue(negHuge >= -maxPx && negHuge < 0f)
    }

    @Test
    fun overscroll_connectionOnPreScroll_resetsOpposingDeltaBeforeScrolling() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val connection = ParabolicOverscrollConnection(
                maxOverscrollPx = 160f,
                resistance = 0.5f,
                coroutineScope = scope
            )

            // SideEffect must not accumulate overscroll
            connection.onPostScroll(Offset.Zero, Offset(0f, 80f), NestedScrollSource.SideEffect)
            assertEquals(0f, connection.offsetPx, 0.001f)

            // UserInput accumulates positive overscroll
            val postConsumed = connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, 120f),
                source = NestedScrollSource.UserInput
            )
            assertEquals(120f, postConsumed.y, 0.001f)
            val stretched = connection.offsetPx
            assertTrue(stretched > 0f && stretched <= 160f)

            // Opposing scroll delta is consumed in onPreScroll before list scrolls
            val partialUnwind = connection.onPreScroll(Offset(0f, -15f), NestedScrollSource.UserInput)
            assertEquals(-15f, partialUnwind.y, 0.001f)
            assertEquals(stretched - 15f, connection.offsetPx, 0.001f)

            // Large opposing scroll clamps offsetPx cleanly to 0f and consumes only remaining offset
            val remainingBeforeReset = connection.offsetPx
            val fullUnwind = connection.onPreScroll(Offset(0f, -500f), NestedScrollSource.UserInput)
            assertEquals(-remainingBeforeReset, fullUnwind.y, 0.001f)
            assertEquals(0f, connection.offsetPx, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun morphShapes_cookie9SidedToCircle_producesValidClosedNonNaNOutlines() {
        val density = Density(1f)
        val size = Size(120f, 120f)

        val cookieShape = Cookie9SidedToCircleMorphShape(0f)
        val midShape = Cookie9SidedToCircleMorphShape(0.5f)
        val circleShape = Cookie9SidedToCircleMorphShape(1f)
        val nanShape = MorphShapes.cookie9ToCircle(Float.NaN)

        assertNotEquals(cookieShape, circleShape)

        listOf(cookieShape, midShape, circleShape, nanShape).forEach { shape ->
            val outline = shape.createOutline(size, LayoutDirection.Ltr, density)
            assertTrue(outline is Outline.Generic)
            val path = (outline as Outline.Generic).path
            val bounds = path.getBounds()
            assertFalse(bounds.left.isNaN())
            assertFalse(bounds.top.isNaN())
            assertFalse(bounds.right.isNaN())
            assertFalse(bounds.bottom.isNaN())
            assertTrue(bounds.width > 0f)
            assertTrue(bounds.height > 0f)

            val measure = PathMeasure()
            measure.setPath(path, forceClosed = false)
            assertTrue(measure.length > 0f)
        }
    }

    @Test
    fun shakeDetector_and_privacyMode_masksAmountWithZeroDelay() {
        // Rest gravity (~1g) must NOT trigger shake
        assertFalse(isShakeAcceleration(0f, 0f, SensorManager.GRAVITY_EARTH))
        assertFalse(isShakeAcceleration(0f, SensorManager.GRAVITY_EARTH, 0f))
        assertFalse(isShakeAcceleration(Float.NaN, 0f, 0f))
        assertFalse(isShakeAcceleration(30f, 0f, 0f, thresholdG = 0f))

        // Strong shake above 2.4g MUST trigger
        assertTrue(isShakeAcceleration(26f, 0f, 0f, thresholdG = 2.4f))

        var isPrivate by mutableStateOf(false)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalPrivacyModeEnabled provides isPrivate) {
                    AnimatedKztAmount(
                        amount = 125_000.0,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("privacy_amount")
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("125 000 ₸").assertIsDisplayed()

        // Toggling privacy mode masks immediately with zero delay
        composeTestRule.runOnIdle { isPrivate = true }
        composeTestRule.onNodeWithText("•••• ₸").assertIsDisplayed()
    }

    @Test
    fun navigationTransitionInputBlocker_blocksBelowResumedAndDuringTransitions() {
        assertTrue(shouldBlockNavigationInput(Lifecycle.State.INITIALIZED, isTransitionRunning = false))
        assertTrue(shouldBlockNavigationInput(Lifecycle.State.CREATED, isTransitionRunning = false))
        assertTrue(shouldBlockNavigationInput(Lifecycle.State.STARTED, isTransitionRunning = false))
        assertTrue(shouldBlockNavigationInput(Lifecycle.State.RESUMED, isTransitionRunning = true))
        assertFalse(shouldBlockNavigationInput(Lifecycle.State.RESUMED, isTransitionRunning = false))

        var isTransitionRunning by mutableStateOf(true)
        var clickCount = 0
        val fakeLifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides fakeLifecycleOwner) {
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .navigationTransitionInputBlocker(isTransitionRunning = isTransitionRunning)
                    ) {
                        Button(
                            onClick = { clickCount++ },
                            modifier = Modifier.testTag("blocker_target_btn")
                        ) {
                            Text("Action")
                        }
                    }
                }
            }
        }

        // While transition is running, pointer input is intercepted and blocked
        composeTestRule.onNodeWithTag("blocker_target_btn").performClick()
        assertEquals(0, clickCount)

        // Once transition settles, clicks pass through
        composeTestRule.runOnIdle { isTransitionRunning = false }
        composeTestRule.onNodeWithTag("blocker_target_btn").performClick()
        assertEquals(1, clickCount)
    }

    @Test
    fun blurredAnimatedVisibility_budgetMeshCard_and_charts_renderCleanly() {
        var showBlurred by mutableStateOf(true)
        val sampleDays = listOf(
            CashFlowDay("01.11", 1, 0.0, 12_000.0, -12_000.0),
            CashFlowDay("02.11", 2, 0.0, 28_000.0, -28_000.0),
            CashFlowDay("03.11", 3, 50_000.0, 9_500.0, 40_500.0),
            CashFlowDay("04.11", 4, 0.0, 15_000.0, -15_000.0)
        )
        val donutItems = listOf(
            CategoryDistributionItem(1L, "Продукты", "#3B76EF", "shopping_cart", 60_000.0, 60f, 5, 12_000.0),
            CategoryDistributionItem(2L, "Транспорт", "#10B981", "directions_car", 40_000.0, 40f, 4, 10_000.0)
        )

        composeTestRule.setContent {
            DapterTheme {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    BlurredAnimatedVisibility(visible = showBlurred) {
                        Text(
                            text = "Blurred Badge",
                            modifier = Modifier.testTag("blurred_child_text")
                        )
                    }

                    BudgetAnimatedGradientMeshCard {
                        Text(
                            text = "Mesh Hero Content",
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("mesh_inner_text")
                        )
                    }

                    M3ExpressiveColumnBarChart(days = sampleDays)

                    CategoryDistributionDonutCard(
                        items = donutItems,
                        totalExpense = 100_000.0,
                        monthLabel = "Ноябрь"
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("blurred_child_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mesh_inner_text", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("column_chart_canvas").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("home_category_donut_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_donut_canvas").performScrollTo().assertExists()

        // Toggle donut legend & blurred visibility cleanly
        composeTestRule.onNodeWithTag("home_donut_legend_item_1").performScrollTo().performClick()
        composeTestRule.runOnIdle { showBlurred = false }
        composeTestRule.waitForIdle()
    }

    @Test
    fun spotlightTutorial_cutoutTargetClick_and_scrimDismiss() {
        var targetClicks = 0
        var dismissCount = 0
        var backgroundClicks = 0

        composeTestRule.setContent {
            DapterTheme {
                Box(modifier = Modifier.size(400.dp)) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clickable { backgroundClicks++ }
                            .testTag("covered_bg_target")
                    )

                    SpotlightTutorial(
                        visible = true,
                        targetBoundsInRoot = Rect(140f, 140f, 260f, 220f),
                        title = "Быстрое добавление",
                        description = "Нажмите на выделенную область",
                        onTargetClick = { targetClicks++ },
                        onDismiss = { dismissCount++ }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("spotlight_tutorial_overlay").assertIsDisplayed()

        // Click inside cutout invokes onTargetClick
        composeTestRule.onNodeWithTag("spotlight_tutorial_overlay").performTouchInput {
            click(Offset(200f, 180f))
        }
        assertEquals(1, targetClicks)
        assertEquals(0, dismissCount)

        // Click outside cutout over covered background button invokes onDismiss and consumes tap
        composeTestRule.onNodeWithTag("spotlight_tutorial_overlay").performTouchInput {
            click(Offset(20f, 20f))
        }
        assertEquals(1, dismissCount)
        assertEquals(0, backgroundClicks)

        // Dismiss button click also invokes onDismiss
        composeTestRule.onNodeWithTag("spotlight_dismiss_btn").performClick()
        assertEquals(2, dismissCount)
    }

    @Test
    fun shakeDetector_registersOnResumeAndUnregistersOnPauseAndDispose() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val shadowSensorManager = Shadows.shadowOf(sensorManager)
        val accelerometer = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)
        shadowSensorManager.addSensor(Sensor.TYPE_ACCELEROMETER, accelerometer)

        val baselineListeners = shadowSensorManager.listeners.size
        val fakeLifecycleOwner = FakeLifecycleOwner(Lifecycle.State.CREATED)
        var showDetector by mutableStateOf(true)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides fakeLifecycleOwner) {
                    if (showDetector) {
                        val isHidden by rememberShakePrivacyToggleState()
                        Text(text = if (isHidden) "hidden" else "visible")
                    }
                }
            }
        }

        // CREATED -> not registered
        assertEquals(baselineListeners, shadowSensorManager.listeners.size)

        // ON_RESUME -> registered
        composeTestRule.runOnIdle {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeTestRule.waitForIdle()
        assertEquals(baselineListeners + 1, shadowSensorManager.listeners.size)

        // ON_PAUSE -> unregistered
        composeTestRule.runOnIdle {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        composeTestRule.waitForIdle()
        assertEquals(baselineListeners, shadowSensorManager.listeners.size)

        // Re-resume -> registered again, then onDispose -> unregistered
        composeTestRule.runOnIdle {
            fakeLifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeTestRule.waitForIdle()
        assertEquals(baselineListeners + 1, shadowSensorManager.listeners.size)

        composeTestRule.runOnIdle { showDetector = false }
        composeTestRule.waitForIdle()
        assertEquals(baselineListeners, shadowSensorManager.listeners.size)
    }

    @Test
    fun budgetMeshCard_animatorsDisabled_and_barChartPeriodSwitch_renderCleanly() {
        setAnimatorDurationScale(0f)
        val days = (1..28).map { idx ->
            CashFlowDay(
                dateString = String.format(java.util.Locale.US, "%02d.11", idx),
                dayOfMonth = idx,
                income = if (idx % 7 == 0) 40_000.0 else 0.0,
                expense = (idx * 2_500.0),
                netFlow = -idx * 2_500.0
            )
        }
        val strings = AppStrings(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        BudgetAnimatedGradientMeshCard {
                            Text(
                                text = "Static Mesh",
                                modifier = Modifier
                                    .padding(16.dp)
                                    .testTag("static_mesh_text")
                            )
                        }
                        M3ExpressiveColumnBarChart(days = days)
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("budget_animated_gradient_mesh_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("static_mesh_text", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.days14).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.days28).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("column_chart_canvas").assertExists()
    }
}
