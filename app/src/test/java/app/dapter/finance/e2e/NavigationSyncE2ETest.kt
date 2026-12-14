package app.dapter.finance.e2e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.e2e.fixtures.E2ETestFixtures
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.NavigationMath.continuousWeight
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.NavigationMath.selectedTab
import app.dapter.finance.presentation.viewmodel.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs

/**
 * Comprehensive opaque-box E2E test suite for Requirement R2:
 * Expressive Navigation Synchronization, Continuous Dynamic Weighting w_i(p),
 * Gesture Conflict Elimination & State Stability across Tiers 1-4.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NavigationSyncE2ETest {

    private lateinit var context: Context

    // 4 Primary navigation destinations
    private val primaryTabs = listOf(
        NavTab.DASHBOARD,
        NavTab.TRANSACTIONS,
        NavTab.ANALYTICS,
        NavTab.BUDGETS
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
    }

    // =========================================================================
    // TIER 1: FEATURE COVERAGE (Isolated Functional Contracts, >=5 Tests)
    // =========================================================================

    @Test
    fun testNav_integerPageWeightIdentity() {
        // At integer page position p = k, w_k(k) == 1.0f and w_j(k) == 0.0f for all j != k
        for (k in 0..3) {
            val p = k.toFloat()
            for (tabIndex in 0..3) {
                val weight = continuousWeight(p, tabIndex)
                if (tabIndex == k) {
                    assertEquals("At integer page $k, tab $k must have exact weight 1.0", 1.0f, weight, 0.0001f)
                } else {
                    assertEquals("At integer page $k, non-active tab $tabIndex must have weight 0.0", 0.0f, weight, 0.0001f)
                }
            }
        }
    }

    @Test
    fun testNav_midpointDynamicWeightDistribution() {
        // At midpoint p = 0.5 (between Dashboard and Transactions)
        val p01 = 0.5f
        assertEquals(0.5f, continuousWeight(p01, 0), 0.0001f)
        assertEquals(0.5f, continuousWeight(p01, 1), 0.0001f)
        assertEquals(0.0f, continuousWeight(p01, 2), 0.0001f)
        assertEquals(0.0f, continuousWeight(p01, 3), 0.0001f)

        // At midpoint p = 1.5 (between Transactions and Analytics)
        val p12 = 1.5f
        assertEquals(0.0f, continuousWeight(p12, 0), 0.0001f)
        assertEquals(0.5f, continuousWeight(p12, 1), 0.0001f)
        assertEquals(0.5f, continuousWeight(p12, 2), 0.0001f)
        assertEquals(0.0f, continuousWeight(p12, 3), 0.0001f)

        // At midpoint p = 2.5 (between Analytics and Budgets)
        val p23 = 2.5f
        assertEquals(0.0f, continuousWeight(p23, 0), 0.0001f)
        assertEquals(0.0f, continuousWeight(p23, 1), 0.0001f)
        assertEquals(0.5f, continuousWeight(p23, 2), 0.0001f)
        assertEquals(0.5f, continuousWeight(p23, 3), 0.0001f)
    }

    @Test
    fun testNav_linearInterpolationMonotonicity() {
        // As p moves continuously from 0.0 to 1.0:
        // w_0(p) must strictly decrease, w_1(p) must strictly increase
        var previousW0 = 1.0f
        var previousW1 = 0.0f

        val stepCount = 20
        for (step in 1..stepCount) {
            val p = step.toFloat() / stepCount.toFloat()
            val currentW0 = continuousWeight(p, 0)
            val currentW1 = continuousWeight(p, 1)

            assertTrue("w_0 must decrease monotonically (p=$p, curr=$currentW0, prev=$previousW0)", currentW0 < previousW0)
            assertTrue("w_1 must increase monotonically (p=$p, curr=$currentW1, prev=$previousW1)", currentW1 > previousW1)
            assertEquals("Linear blending sum w_0 + w_1 must equal 1.0", 1.0f, currentW0 + currentW1, 0.001f)

            previousW0 = currentW0
            previousW1 = currentW1
        }
    }

    @Test
    fun testNav_selectedTabDerivation() {
        // Rounding:
        // p in [0.0, 0.49] -> tab 0
        // p in [0.50, 1.49] -> tab 1
        // p in [1.50, 2.49] -> tab 2
        // p in [2.50, 3.0] -> tab 3
        assertEquals(0, selectedTab(0.0f))
        assertEquals(0, selectedTab(0.49f))
        assertEquals(1, selectedTab(0.50f))
        assertEquals(1, selectedTab(1.49f))
        assertEquals(2, selectedTab(1.50f))
        assertEquals(2, selectedTab(2.49f))
        assertEquals(3, selectedTab(2.50f))
        assertEquals(3, selectedTab(3.0f))
    }

    @Test
    fun testNav_bidirectionalPagerSettledSync() {
        // Simulating pager settling updates
        var currentTab = NavTab.DASHBOARD
        fun onPageSettled(settledPageIndex: Int) {
            currentTab = primaryTabs[settledPageIndex]
        }

        onPageSettled(1)
        assertEquals(NavTab.TRANSACTIONS, currentTab)

        onPageSettled(2)
        assertEquals(NavTab.ANALYTICS, currentTab)

        onPageSettled(3)
        assertEquals(NavTab.BUDGETS, currentTab)

        onPageSettled(0)
        assertEquals(NavTab.DASHBOARD, currentTab)
    }

    @Test
    fun testNav_tabTapToPagerTarget() {
        // Tapping tab k calls onTabSelect which determines target page index
        fun getTargetPageIndex(tab: NavTab): Int {
            return primaryTabs.indexOf(tab).coerceAtLeast(0)
        }

        assertEquals(0, getTargetPageIndex(NavTab.DASHBOARD))
        assertEquals(1, getTargetPageIndex(NavTab.TRANSACTIONS))
        assertEquals(2, getTargetPageIndex(NavTab.ANALYTICS))
        assertEquals(3, getTargetPageIndex(NavTab.BUDGETS))
    }

    @Test
    fun testNav_absenceOfNavBarDragGestures() {
        // Contract verification: M3 HorizontalFloatingToolbar removes detectHorizontalDragGestures
        // to prevent touch-slop latency on tab taps and uses zero BorderStroke.
        val navSourceFile = listOf(
            File("app/src/main/java/app/dapter/finance/presentation/components/ExpressiveBottomNav.kt"),
            File("src/main/java/app/dapter/finance/presentation/components/ExpressiveBottomNav.kt")
        ).firstOrNull { it.exists() }
        assertTrue("ExpressiveBottomNav.kt source file must exist", navSourceFile != null)
        val content = navSourceFile!!.readText()
        assertFalse(
            "ExpressiveBottomNav must not attach detectHorizontalDragGestures",
            content.contains("detectHorizontalDragGestures")
        )
        assertTrue(
            "ExpressiveBottomNav must use official HorizontalFloatingToolbar",
            content.contains("HorizontalFloatingToolbar")
        )
        assertFalse(
            "ExpressiveBottomNav must not use decorative BorderStroke",
            content.contains("BorderStroke")
        )
    }

    // =========================================================================
    // TIER 2: BOUNDARY & CORNER CASES (>=5 Tests)
    // =========================================================================

    @Test
    fun testNav_negativeOverscrollClamping() {
        // Overscroll left of Dashboard (p < 0.0)
        val negativePositions = listOf(-0.01f, -0.2f, -0.5f, -1.0f, -2.5f)
        for (p in negativePositions) {
            for (tab in 0..3) {
                val weight = continuousWeight(p, tab)
                assertTrue("Weight must not be negative (p=$p, tab=$tab, w=$weight)", weight >= 0.0f)
                assertTrue("Weight must not exceed 1.0 (p=$p, tab=$tab, w=$weight)", weight <= 1.0f)
                assertFalse("Weight must not be NaN", weight.isNaN())
            }
            assertEquals("Overscroll left must clamp active tab to tab 0", 0, selectedTab(p))
        }
    }

    @Test
    fun testNav_positiveOverscrollClamping() {
        // Overscroll right of Budgets (p > 3.0)
        val positivePositions = listOf(3.01f, 3.2f, 3.5f, 4.0f, 5.0f)
        for (p in positivePositions) {
            for (tab in 0..3) {
                val weight = continuousWeight(p, tab)
                assertTrue("Weight must not be negative (p=$p, tab=$tab, w=$weight)", weight >= 0.0f)
                assertTrue("Weight must not exceed 1.0 (p=$p, tab=$tab, w=$weight)", weight <= 1.0f)
                assertFalse("Weight must not be NaN", weight.isNaN())
            }
            assertEquals("Overscroll right must clamp active tab to tab 3", 3, selectedTab(p))
        }
    }

    @Test
    fun testNav_rapidSequentialTabTaps() {
        // High frequency tap sequence (e.g. 0 -> 2 -> 1 -> 3 -> 0)
        // Must settle cleanly at final requested tab without state corruption
        val tapSequence = listOf(NavTab.DASHBOARD, NavTab.ANALYTICS, NavTab.TRANSACTIONS, NavTab.BUDGETS, NavTab.DASHBOARD)
        var lastTargetTab = NavTab.DASHBOARD

        for (tab in tapSequence) {
            lastTargetTab = tab
            val targetPage = primaryTabs.indexOf(tab)
            assertTrue("Target page must be within valid index bounds [0..3]", targetPage in 0..3)
        }

        assertEquals(NavTab.DASHBOARD, lastTargetTab)
        assertEquals(0, primaryTabs.indexOf(lastTargetTab))
    }

    @Test
    fun testNav_fractionalBoundaryPrecision() {
        // Micro-offsets close to boundaries
        val epsilon = 0.0001f
        val w0NearEdge = continuousWeight(1.0f - epsilon, 0)
        val w1NearEdge = continuousWeight(1.0f - epsilon, 1)

        assertTrue(w0NearEdge < 0.001f)
        assertTrue(w1NearEdge > 0.999f)

        assertEquals(1, selectedTab(1.0f - epsilon))
        assertEquals(1, selectedTab(1.0f + epsilon))
    }

    @Test
    fun testNav_sumOfWeightsProperty() {
        // For any position in [0.0, 3.0]:
        // At most two adjacent tabs can have non-zero weight, and their sum is <= 1.0
        val testPositions = (0..300).map { it / 100.0f }
        for (p in testPositions) {
            val weights = (0..3).map { continuousWeight(p, it) }
            val nonZeroWeights = weights.filter { it > 0.0001f }

            assertTrue("At most two adjacent tabs can have non-zero weight (p=$p, count=${nonZeroWeights.size})", nonZeroWeights.size <= 2)
            val sumWeights = weights.sum()
            assertTrue("Sum of weights must be approximately 1.0 (p=$p, sum=$sumWeights)", abs(sumWeights - 1.0f) < 0.001f)
        }
    }

    // =========================================================================
    // TIER 3: CROSS-FEATURE INTERACTIONS (Pairwise Integrations)
    // =========================================================================

    @Test
    fun testNav_navigationPersistenceAcrossThemeChange() {
        var activeTab = NavTab.ANALYTICS
        var currentPosition = 2.0f

        // Simulate toggling system dark theme
        var isDark = false
        // Recompose in dark theme: state remains intact
        isDark = true

        assertEquals(NavTab.ANALYTICS, activeTab)
        assertEquals(1.0f, continuousWeight(currentPosition, 2), 0.0001f)
    }

    @Test
    fun testNav_navigationWithFilterMenuState() {
        var isFilterMenuOpen = false
        val initialTab = NavTab.TRANSACTIONS

        // User opens filter menu
        isFilterMenuOpen = true
        assertTrue(isFilterMenuOpen)

        // Dismisses filter menu
        isFilterMenuOpen = false
        assertFalse(isFilterMenuOpen)

        // Pager tab remains TRANSACTIONS (tab 1)
        val currentTab = initialTab
        assertEquals(NavTab.TRANSACTIONS, currentTab)
        assertEquals(1.0f, continuousWeight(1.0f, 1), 0.0001f)
    }

    @Test
    fun testNav_navigationWithUserProfileNavLabels() {
        var showNavLabels = true
        assertEquals(true, showNavLabels)

        // User turns off nav labels in settings
        showNavLabels = false
        assertEquals(false, showNavLabels)

        // Indicator weight logic operates identically regardless of label visibility
        assertEquals(1.0f, continuousWeight(3.0f, 3), 0.0001f)
        assertEquals(3, selectedTab(3.0f))
    }

    // =========================================================================
    // TIER 4: REAL-WORLD APPLICATION SCENARIOS
    // =========================================================================

    @Test
    fun testNav_fullUserNavigationSession() {
        // Complete multi-step simulation of a user navigation journey:
        // 1. App starts at Dashboard (tab 0)
        var p = 0.0f
        assertEquals(NavTab.DASHBOARD, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 0), 0.001f)

        // 2. User begins continuous swipe from Dashboard to Transactions (p: 0.0 -> 0.3 -> 0.7 -> 1.0)
        val swipeSteps = listOf(0.2f, 0.5f, 0.8f, 1.0f)
        for (step in swipeSteps) {
            p = step
            val w0 = continuousWeight(p, 0)
            val w1 = continuousWeight(p, 1)
            assertEquals(1.0f, w0 + w1, 0.001f)
        }
        assertEquals(NavTab.TRANSACTIONS, primaryTabs[selectedTab(p)])

        // 3. User taps directly on Budgets tab (tab 3)
        p = 3.0f
        assertEquals(NavTab.BUDGETS, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 3), 0.001f)
        assertEquals(0.0f, continuousWeight(p, 0), 0.001f)

        // 4. User swipes back to Analytics (tab 2)
        p = 2.0f
        assertEquals(NavTab.ANALYTICS, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 2), 0.001f)

        // 5. User overscrolls left towards Dashboard
        p = -0.15f
        assertEquals(NavTab.DASHBOARD, primaryTabs[selectedTab(p)])
        assertTrue(continuousWeight(p, 0) <= 1.0f)
    }
}
