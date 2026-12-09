package app.dapter.finance.navigation

import app.dapter.finance.presentation.components.NavigationSyncMath
import app.dapter.finance.presentation.navigation.NavRoutes
import app.dapter.finance.presentation.viewmodel.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Milestone 2 (R2): Navigation Bar & HorizontalPager Bidirectional Sync Math.
 */
class NavigationSyncLogicTest {

    @Test
    fun `computeTabActiveWeight sums to 1 for adjacent tabs during swipe`() {
        val sampleProgress = listOf(0.0f, 0.15f, 0.5f, 0.85f, 1.0f, 1.25f, 2.5f, 3.0f)
        for (p in sampleProgress) {
            val weights = (0..3).map { NavigationSyncMath.computeTabActiveWeight(p, it) }
            val sum = weights.sum()
            assertEquals("Total active weight at p=$p must equal 1.0", 1.0f, sum, 0.001f)
            weights.forEach { w ->
                assertTrue("Weight must be bounded in [0, 1]", w in 0.0f..1.0f)
            }
        }
    }

    @Test
    fun `computeSelectedTabIndex clamps and rounds accurately`() {
        assertEquals(0, NavigationSyncMath.computeSelectedTabIndex(-2.0f))
        assertEquals(0, NavigationSyncMath.computeSelectedTabIndex(0.49f))
        assertEquals(1, NavigationSyncMath.computeSelectedTabIndex(0.51f))
        assertEquals(2, NavigationSyncMath.computeSelectedTabIndex(2.49f))
        assertEquals(3, NavigationSyncMath.computeSelectedTabIndex(2.51f))
        assertEquals(3, NavigationSyncMath.computeSelectedTabIndex(10.0f))
        assertEquals(0, NavigationSyncMath.computeSelectedTabIndex(Float.NaN))
        assertEquals(0f, NavigationSyncMath.computeTabActiveWeight(Float.NaN, 0), 0.0001f)
        assertEquals(0f, NavigationSyncMath.computeTabActiveWeight(Float.NaN, 2), 0.0001f)
    }

    @Test
    fun `computeDampedProgress applies logarithmic resistance outside bounds`() {
        assertEquals(1.5f, NavigationSyncMath.computeDampedProgress(1.5f), 0.001f)
        val leftOverscroll = NavigationSyncMath.computeDampedProgress(-1.0f)
        assertTrue(leftOverscroll < 0f && leftOverscroll > -0.35f)
        val rightOverscroll = NavigationSyncMath.computeDampedProgress(4.0f)
        assertTrue(rightOverscroll > 3.0f && rightOverscroll < 3.35f)
    }

    @Test
    fun `computeReleaseTargetIndex respects velocity thresholds and clamps`() {
        val vMin = 600f
        val vStrong = 2000f

        // Slow drag snaps to nearest tab
        assertEquals(
            1,
            NavigationSyncMath.computeReleaseTargetIndex(1, 1.3f, 150f, vMin, vStrong)
        )
        // Moderate fling advances 1 tab
        assertEquals(
            2,
            NavigationSyncMath.computeReleaseTargetIndex(1, 1.2f, 900f, vMin, vStrong)
        )
        // Strong fling advances 2 tabs
        assertEquals(
            3,
            NavigationSyncMath.computeReleaseTargetIndex(1, 1.1f, 2500f, vMin, vStrong)
        )
        // Strong negative fling from tab 2 jumps back to tab 0
        assertEquals(
            0,
            NavigationSyncMath.computeReleaseTargetIndex(2, 1.9f, -2500f, vMin, vStrong)
        )
    }

    @Test
    fun `computeDampedProgress and computeReleaseTargetIndex handle Float NaN safely`() {
        val dampedNaN = NavigationSyncMath.computeDampedProgress(Float.NaN)
        assertFalse("computeDampedProgress(NaN) must not return NaN", dampedNaN.isNaN())
        assertEquals(0f, dampedNaN, 0.0001f)

        assertEquals(
            1,
            NavigationSyncMath.computeReleaseTargetIndex(
                startIdx = 1,
                pDamped = Float.NaN,
                effectiveVelocityPxPerSec = 0f,
                vMin = 600f,
                vStrong = 2000f
            )
        )
        assertEquals(
            3,
            NavigationSyncMath.computeReleaseTargetIndex(
                startIdx = 9,
                pDamped = Float.NaN,
                effectiveVelocityPxPerSec = 2500f,
                vMin = 600f,
                vStrong = 2000f,
                maxIndex = 3
            )
        )
        assertEquals(
            0,
            NavigationSyncMath.computeReleaseTargetIndex(
                startIdx = -2,
                pDamped = Float.NaN,
                effectiveVelocityPxPerSec = 0f,
                vMin = 600f,
                vStrong = 2000f,
                maxIndex = 3
            )
        )
    }

    @Test
    fun `primary tabs map deterministically to NavRoutes indices`() {
        val expected = listOf(
            NavTab.DASHBOARD to 0,
            NavTab.TRANSACTIONS to 1,
            NavTab.ANALYTICS to 2,
            NavTab.BUDGETS to 3
        )
        for ((tab, index) in expected) {
            val route = NavRoutes.fromNavTab(tab)
            assertTrue(route.isPrimaryTab)
            assertEquals(index, route.tabIndex)
        }
    }
}
