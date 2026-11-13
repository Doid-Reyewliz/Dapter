package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasClickAction
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DailyBudgetGlanceWidgetTest {

    private val quickAddAction: Action = actionStartActivity<MainActivity>()
    private val refreshAction: Action = actionRunCallback<RefreshDailyBudgetWidgetAction>()

    @Test
    fun content_withActiveBudget_rendersAllowanceRemainingAndButtons() = runGlanceAppWidgetUnitTest {
        val snapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = 8_000.0,
            remainingBudget = 80_000.0,
            totalLimitBudget = 100_000.0,
            totalSpentOnLimits = 20_000.0,
            remainingDaysInMonth = 10,
            activeLimitBudgetsCount = 1,
            currency = "KZT",
            hasBudgets = true
        )

        provideComposable {
            GlanceTheme {
                DailyBudgetWidgetContent(
                    snapshot = snapshot,
                    onQuickAdd = quickAddAction,
                    onRefresh = refreshAction
                )
            }
        }

        onNode(hasText("Дневной бюджет")).assertExists()
        onNode(hasText("8 000 ₸")).assertExists()
        onNode(hasText("Остаток: 80 000 ₸ • 10 дн.")).assertExists()
        onNode(hasText("+ Расход")).assertExists()
        onNode(hasText("+ Расход")).assert(hasClickAction())
        onNode(hasContentDescription("Обновить")).assertExists()
        onNode(hasContentDescription("Обновить")).assert(hasClickAction())
    }

    @Test
    fun content_withExceededBudget_rendersZeroAllowanceAndNegativeRemaining() = runGlanceAppWidgetUnitTest {
        val snapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = 0.0,
            remainingBudget = -3_500.0,
            totalLimitBudget = 50_000.0,
            totalSpentOnLimits = 53_500.0,
            remainingDaysInMonth = 10,
            activeLimitBudgetsCount = 1,
            currency = "KZT",
            hasBudgets = true
        )

        provideComposable {
            GlanceTheme {
                DailyBudgetWidgetContent(
                    snapshot = snapshot,
                    onQuickAdd = quickAddAction,
                    onRefresh = refreshAction
                )
            }
        }

        onAllNodes(hasText("0 ₸")).assertCountEquals(2)
        onNode(hasText("Остаток: -3 500 ₸ • 10 дн.")).assertExists()
    }

    @Test
    fun content_withNoBudgets_rendersEmptyStateAndQuickAddButton() = runGlanceAppWidgetUnitTest {
        val snapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = 0.0,
            remainingBudget = 0.0,
            totalLimitBudget = 0.0,
            totalSpentOnLimits = 0.0,
            remainingDaysInMonth = 10,
            activeLimitBudgetsCount = 0,
            currency = "KZT",
            hasBudgets = false
        )

        provideComposable {
            GlanceTheme {
                DailyBudgetWidgetContent(
                    snapshot = snapshot,
                    onQuickAdd = quickAddAction,
                    onRefresh = refreshAction
                )
            }
        }

        onNode(hasText("Бюджет не задан")).assertExists()
        onNode(hasText("Добавьте лимит в Бюджетах")).assertExists()
        onNode(hasText("+ Расход")).assert(hasClickAction())
        onNode(hasContentDescription("Обновить")).assert(hasClickAction())
    }

    @Test
    fun createQuickAddIntent_configuresMainActivityQuickExpenseLaunch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = DailyBudgetGlanceWidget.createQuickAddIntent(context)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("quick_expense", intent.getStringExtra("shortcut_action"))
        val expectedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        assertTrue((intent.flags and expectedFlags) == expectedFlags)
    }
}
