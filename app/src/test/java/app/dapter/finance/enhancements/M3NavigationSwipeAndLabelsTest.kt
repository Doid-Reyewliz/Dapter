package app.dapter.finance.enhancements

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.presentation.viewmodel.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.ln
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3NavigationSwipeAndLabelsTest {

    private lateinit var context: Context
    private lateinit var userProfileManager: UserProfileManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Clear prefs before each test
        context.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        userProfileManager = UserProfileManager(context)
    }

    // =========================================================================
    // 1. SETTINGS PERSISTENCE & REACTIVITY FOR showNavLabels
    // =========================================================================

    @Test
    fun testShowNavLabels_defaultIsTrue() {
        val initialProfile = userProfileManager.profileFlow.value
        assertTrue("showNavLabels should default to true", initialProfile.showNavLabels)
    }

    @Test
    fun testShowNavLabels_togglePersistsAndEmits() {
        // Toggle to false
        userProfileManager.setShowNavLabels(false)
        assertFalse("profileFlow should immediately reflect false", userProfileManager.profileFlow.value.showNavLabels)

        // Verify SharedPreferences persistence across fresh manager instance
        val reloadedManager = UserProfileManager(context)
        assertFalse("Reloaded manager must read persisted false from prefs", reloadedManager.profileFlow.value.showNavLabels)

        // Toggle back to true
        userProfileManager.setShowNavLabels(true)
        assertTrue("profileFlow should reflect true", userProfileManager.profileFlow.value.showNavLabels)
        val reloadedManager2 = UserProfileManager(context)
        assertTrue("Reloaded manager must read persisted true from prefs", reloadedManager2.profileFlow.value.showNavLabels)
    }

    // =========================================================================
    // 2. CONTINUOUS NAVIGATION GESTURE MATHEMATICS & LOGARITHMIC DAMPING
    // =========================================================================

    private fun computeDampedProgress(rawProgress: Float): Float {
        return when {
            rawProgress < 0f -> {
                val overflow = -rawProgress
                -0.35f * ln(1f + overflow)
            }
            rawProgress > 3f -> {
                val overflow = rawProgress - 3f
                3f + 0.35f * ln(1f + overflow)
            }
            else -> rawProgress
        }
    }

    @Test
    fun testGesturePhysics_inBoundsLinearProgress() {
        // Within bounds [0.0, 3.0], damping must be linear identity
        assertEquals(0.0f, computeDampedProgress(0.0f), 0.001f)
        assertEquals(1.0f, computeDampedProgress(1.0f), 0.001f)
        assertEquals(1.5f, computeDampedProgress(1.5f), 0.001f)
        assertEquals(2.0f, computeDampedProgress(2.0f), 0.001f)
        assertEquals(3.0f, computeDampedProgress(3.0f), 0.001f)
    }

    @Test
    fun testGesturePhysics_edgeOverscrollLogarithmicDamping() {
        // Overscroll past Dashboard (index 0, swipe right => rawProgress < 0)
        val dampedNegative1 = computeDampedProgress(-1.0f)
        val dampedNegative5 = computeDampedProgress(-5.0f)
        val dampedNegative20 = computeDampedProgress(-20.0f)

        assertTrue("Damped progress must be negative", dampedNegative1 < 0f)
        assertTrue("Damped stretch must resist extension (-1.0f -> damped: $dampedNegative1)", dampedNegative1 > -0.30f)
        assertTrue("Even huge overscroll of -20 must be bounded by ~-1.1", dampedNegative20 > -1.2f)

        // Overscroll past Budgets (index 3, swipe left => rawProgress > 3)
        val dampedPositive4 = computeDampedProgress(4.0f)
        val dampedPositive8 = computeDampedProgress(8.0f)
        val dampedPositive25 = computeDampedProgress(25.0f)

        assertTrue("Damped progress must be > 3.0", dampedPositive4 > 3.0f)
        assertTrue("Damped stretch must resist extension (4.0f -> damped: $dampedPositive4)", dampedPositive4 < 3.30f)
        assertTrue("Even huge overscroll of 25 must be bounded by ~4.1", dampedPositive25 < 4.2f)
    }

    // =========================================================================
    // 3. VELOCITY-RESPONSIVE TARGET NOTCH SELECTION (ANIXART STYLE)
    // =========================================================================

    private fun computeReleaseTargetIndex(
        startIdx: Int,
        pDamped: Float,
        effectiveVelocityPxPerSec: Float,
        vMin: Float = 600f,
        vStrong: Float = 2000f
    ): Int {
        return when {
            effectiveVelocityPxPerSec > vStrong && startIdx <= 1 -> (startIdx + 2).coerceAtMost(3)
            effectiveVelocityPxPerSec > vMin && startIdx < 3 -> (startIdx + 1).coerceAtMost(3)
            effectiveVelocityPxPerSec < -vStrong && startIdx >= 2 -> (startIdx - 2).coerceAtLeast(0)
            effectiveVelocityPxPerSec < -vMin && startIdx > 0 -> (startIdx - 1).coerceAtLeast(0)
            else -> pDamped.roundToInt().coerceIn(0, 3)
        }
    }

    @Test
    fun testVelocityTarget_slowDragSnapsToNearestNeighbor() {
        // Slow release at 1.4 from startIdx 1 -> snaps to 1
        assertEquals(1, computeReleaseTargetIndex(startIdx = 1, pDamped = 1.4f, effectiveVelocityPxPerSec = 100f))
        // Slow release at 1.6 from startIdx 1 -> snaps to 2
        assertEquals(2, computeReleaseTargetIndex(startIdx = 1, pDamped = 1.6f, effectiveVelocityPxPerSec = 100f))
    }

    @Test
    fun testVelocityTarget_moderateFlingAdvancesOneTab() {
        // Moderate flick left (+800 px/s) from Dashboard (0) -> Transactions (1)
        assertEquals(1, computeReleaseTargetIndex(startIdx = 0, pDamped = 0.2f, effectiveVelocityPxPerSec = 800f))
        // Moderate flick right (-800 px/s) from Budgets (3) -> Analytics (2)
        assertEquals(2, computeReleaseTargetIndex(startIdx = 3, pDamped = 2.8f, effectiveVelocityPxPerSec = -800f))
    }

    @Test
    fun testVelocityTarget_strongFlingAdvancesTwoTabs() {
        // Strong flick left (+2500 px/s) from Dashboard (0) -> Analytics (2)
        assertEquals(2, computeReleaseTargetIndex(startIdx = 0, pDamped = 0.3f, effectiveVelocityPxPerSec = 2500f))
        // Strong flick right (-2500 px/s) from Budgets (3) -> Transactions (1)
        assertEquals(1, computeReleaseTargetIndex(startIdx = 3, pDamped = 2.7f, effectiveVelocityPxPerSec = -2500f))
    }

    @Test
    fun testVelocityTarget_boundaryClamping() {
        // Strong flick left from Analytics (2) or Budgets (3) cannot exceed index 3
        assertEquals(3, computeReleaseTargetIndex(startIdx = 2, pDamped = 2.5f, effectiveVelocityPxPerSec = 4000f))
        assertEquals(3, computeReleaseTargetIndex(startIdx = 3, pDamped = 3.1f, effectiveVelocityPxPerSec = 4000f))

        // Strong flick right from Transactions (1) or Dashboard (0) cannot go below index 0
        assertEquals(0, computeReleaseTargetIndex(startIdx = 1, pDamped = 0.5f, effectiveVelocityPxPerSec = -4000f))
        assertEquals(0, computeReleaseTargetIndex(startIdx = 0, pDamped = -0.1f, effectiveVelocityPxPerSec = -4000f))
    }
}
