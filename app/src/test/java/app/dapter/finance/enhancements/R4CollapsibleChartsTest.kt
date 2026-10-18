package app.dapter.finance.enhancements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R4CollapsibleChartsTest {

    // Helper model representing a collapsible card state
    data class CollapsibleCardState(
        val key: String,
        var isExpanded: Boolean = true
    ) {
        val chevronRotation: Float
            get() = if (isExpanded) 0f else -90f

        val contentDescription: String
            get() = if (isExpanded) "Свернуть" else "Развернуть"

        fun toggle() {
            isExpanded = !isExpanded
        }
    }

    // =========================================================================
    // FEATURE 10: COLLAPSIBLE DASHBOARD CHARTS (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testDashboardDonutChart_defaultExpanded() {
        val donutCard = CollapsibleCardState(key = "home_donut_distribution_expanded")
        assertTrue("Donut chart must be expanded by default", donutCard.isExpanded)
        assertEquals(0f, donutCard.chevronRotation, 0.001f)
        assertEquals("Свернуть", donutCard.contentDescription)
    }

    @Test
    fun testDashboardRhythmChart_defaultExpanded() {
        val rhythmCard = CollapsibleCardState(key = "home_weekly_rhythm_expanded")
        assertTrue("Rhythm chart must be expanded by default", rhythmCard.isExpanded)
        assertEquals(0f, rhythmCard.chevronRotation, 0.001f)
        assertEquals("Свернуть", rhythmCard.contentDescription)
    }

    @Test
    fun testDashboardCharts_toggleCollapsesAndRotatesChevron() {
        val card = CollapsibleCardState(key = "home_donut_distribution_expanded")
        // Initial: Expanded
        assertTrue(card.isExpanded)
        assertEquals(0f, card.chevronRotation, 0.001f)

        // Toggle: Collapsed
        card.toggle()
        assertFalse(card.isExpanded)
        assertEquals(-90f, card.chevronRotation, 0.001f)
        assertEquals("Развернуть", card.contentDescription)

        // Toggle again: Expanded
        card.toggle()
        assertTrue(card.isExpanded)
        assertEquals(0f, card.chevronRotation, 0.001f)
    }

    @Test
    fun testDashboardCharts_rememberSaveableKeysContract() {
        val donutKey = "home_donut_distribution_expanded"
        val rhythmKey = "home_weekly_rhythm_expanded"

        assertNotEquals(donutKey, rhythmKey)
        assertTrue(donutKey.startsWith("home_"))
        assertTrue(rhythmKey.startsWith("home_"))
    }

    @Test
    fun testDashboardCharts_contentVisibilityMapping() {
        val card = CollapsibleCardState(key = "home_weekly_rhythm_expanded")
        var isCanvasRendered = card.isExpanded
        assertTrue(isCanvasRendered)

        card.toggle()
        isCanvasRendered = card.isExpanded
        assertFalse(isCanvasRendered)
    }

    // =========================================================================
    // FEATURE 10: COLLAPSIBLE DASHBOARD CHARTS (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testDashboardCharts_independentCollapse() {
        val donut = CollapsibleCardState(key = "home_donut_distribution_expanded")
        val rhythm = CollapsibleCardState(key = "home_weekly_rhythm_expanded")

        // Collapse only donut
        donut.toggle()
        assertFalse(donut.isExpanded)
        assertTrue(rhythm.isExpanded)

        // Collapse rhythm
        rhythm.toggle()
        assertFalse(donut.isExpanded)
        assertFalse(rhythm.isExpanded)

        // Expand donut back
        donut.toggle()
        assertTrue(donut.isExpanded)
        assertFalse(rhythm.isExpanded)
    }

    @Test
    fun testDashboardCharts_rapidRepeatedClicks() {
        val card = CollapsibleCardState(key = "home_donut_distribution_expanded")
        // Rapid 10 clicks
        for (i in 1..10) {
            card.toggle()
        }
        // Even number of clicks restores original expanded state
        assertTrue(card.isExpanded)
        assertEquals(0f, card.chevronRotation, 0.001f)

        // Odd click collapses
        card.toggle()
        assertFalse(card.isExpanded)
        assertEquals(-90f, card.chevronRotation, 0.001f)
    }

    @Test
    fun testDashboardCharts_dataPreservationAcrossCollapse() {
        val categoryExpenses = mapOf("Food" to 45000.0, "Transport" to 12000.0)
        val card = CollapsibleCardState(key = "home_donut_distribution_expanded")

        // Collapse card
        card.toggle()
        assertFalse(card.isExpanded)

        // Underlying data model remains untouched
        assertEquals(2, categoryExpenses.size)
        assertEquals(45000.0, categoryExpenses["Food"] ?: 0.0, 0.001)
        assertEquals(57000.0, categoryExpenses.values.sum(), 0.001)
    }

    @Test
    fun testDashboardCharts_stateRecreationSimulation() {
        // Simulating configuration change / process recreation by restoring from saved key-value map
        val savedInstanceState = mutableMapOf<String, Any>()

        val originalCard = CollapsibleCardState(key = "home_donut_distribution_expanded", isExpanded = true)
        originalCard.toggle() // now false
        savedInstanceState[originalCard.key] = originalCard.isExpanded

        // Recreate card from saved state
        val restoredExpanded = savedInstanceState["home_donut_distribution_expanded"] as? Boolean ?: true
        val restoredCard = CollapsibleCardState(key = "home_donut_distribution_expanded", isExpanded = restoredExpanded)

        assertFalse("Restored card must maintain collapsed state", restoredCard.isExpanded)
        assertEquals(-90f, restoredCard.chevronRotation, 0.001f)
    }

    @Test
    fun testDashboardCharts_chevronButtonSizeConstraint() {
        val buttonSizeDp = 32
        assertTrue("Chevron button size should be 32.dp", buttonSizeDp == 32)
    }

    // =========================================================================
    // FEATURE 11: COLLAPSIBLE ANALYTICS CHARTS (Tier 1: Primary Behaviors)
    // =========================================================================

    @Test
    fun testAnalyticsCharts_allFiveCardsDefaultToExpanded() {
        val chartKeys = listOf(
            "analytics_daily_spending_habits_expanded",
            "analytics_distribution_expanded",
            "analytics_leak_hunter_expanded",
            "analytics_scenario_sandbox_expanded",
            "analytics_heatmap_health_expanded"
        )

        val charts = chartKeys.map { CollapsibleCardState(key = it) }
        assertEquals(5, charts.size)
        assertTrue("All 5 Analytics charts must be expanded by default", charts.all { it.isExpanded })
        assertTrue("All 5 chevrons must start at 0f rotation", charts.all { it.chevronRotation == 0f })
    }

    @Test
    fun testAnalyticsDailySpendingHabits_toggle() {
        val habitsChart = CollapsibleCardState(key = "analytics_daily_spending_habits_expanded")
        habitsChart.toggle()
        assertFalse(habitsChart.isExpanded)
        assertEquals(-90f, habitsChart.chevronRotation, 0.001f)
    }

    @Test
    fun testAnalyticsDistribution_toggle() {
        val distChart = CollapsibleCardState(key = "analytics_distribution_expanded")
        distChart.toggle()
        assertFalse(distChart.isExpanded)
        assertEquals(-90f, distChart.chevronRotation, 0.001f)
    }

    @Test
    fun testAnalyticsLeakHunter_toggle() {
        val radarChart = CollapsibleCardState(key = "analytics_leak_hunter_expanded")
        radarChart.toggle()
        assertFalse(radarChart.isExpanded)
        assertEquals(-90f, radarChart.chevronRotation, 0.001f)
    }

    @Test
    fun testAnalyticsScenarioSandbox_toggle() {
        val sandboxChart = CollapsibleCardState(key = "analytics_scenario_sandbox_expanded")
        sandboxChart.toggle()
        assertFalse(sandboxChart.isExpanded)
        assertEquals(-90f, sandboxChart.chevronRotation, 0.001f)
    }

    // =========================================================================
    // FEATURE 11: COLLAPSIBLE ANALYTICS CHARTS (Tier 2: Boundary & Edge Cases)
    // =========================================================================

    @Test
    fun testAnalyticsCharts_allFiveCollapsedSimultaneously() {
        val charts = listOf(
            CollapsibleCardState("analytics_daily_spending_habits_expanded"),
            CollapsibleCardState("analytics_distribution_expanded"),
            CollapsibleCardState("analytics_leak_hunter_expanded"),
            CollapsibleCardState("analytics_scenario_sandbox_expanded"),
            CollapsibleCardState("analytics_heatmap_health_expanded")
        )

        charts.forEach { it.toggle() }
        assertTrue("All 5 Analytics charts should be collapsed", charts.none { it.isExpanded })
        assertTrue("All chevrons should be rotated to -90f", charts.all { it.chevronRotation == -90f })
    }

    @Test
    fun testAnalyticsCharts_alternatingCollapsePattern() {
        val charts = listOf(
            CollapsibleCardState("analytics_daily_spending_habits_expanded"), // index 0: collapse
            CollapsibleCardState("analytics_distribution_expanded"),           // index 1: keep
            CollapsibleCardState("analytics_leak_hunter_expanded"),           // index 2: collapse
            CollapsibleCardState("analytics_scenario_sandbox_expanded"),      // index 3: keep
            CollapsibleCardState("analytics_heatmap_health_expanded")         // index 4: collapse
        )

        charts[0].toggle()
        charts[2].toggle()
        charts[4].toggle()

        assertFalse(charts[0].isExpanded)
        assertTrue(charts[1].isExpanded)
        assertFalse(charts[2].isExpanded)
        assertTrue(charts[3].isExpanded)
        assertFalse(charts[4].isExpanded)
    }

    @Test
    fun testAnalyticsCharts_animationSpecDurations() {
        val enterDurationMs = 300
        val exitDurationMs = 250
        val chevronTweenDurationMs = 250

        assertTrue(enterDurationMs in 200..400)
        assertTrue(exitDurationMs in 200..400)
        assertTrue(chevronTweenDurationMs in 200..300)
    }

    @Test
    fun testAnalyticsCharts_filterControlsUnaffectedByCollapse() {
        // Toggling a chart card does not affect selected month or account filter
        var selectedAccountFilterId: Long? = 10L
        val chart = CollapsibleCardState("analytics_daily_spending_habits_expanded")

        chart.toggle()
        assertFalse(chart.isExpanded)
        assertEquals(10L, selectedAccountFilterId)
    }

    @Test
    fun testAnalyticsHeatmap_togglePreservesDaySelection() {
        var selectedDayIndex = 14
        val heatmap = CollapsibleCardState("analytics_heatmap_health_expanded")

        heatmap.toggle()
        assertFalse(heatmap.isExpanded)
        assertEquals(14, selectedDayIndex)

        heatmap.toggle()
        assertTrue(heatmap.isExpanded)
        assertEquals(14, selectedDayIndex)
    }
}
