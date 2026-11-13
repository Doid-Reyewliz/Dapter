package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.FinOfflineApp
import com.example.MainActivity
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class DailyBudgetGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            try {
                val repository = (context.applicationContext as? FinOfflineApp)?.repository
                if (repository != null) {
                    val calendar = Calendar.getInstance()
                    val (monthStart, monthEnd) = DailyBudgetWidgetCalculator.monthBounds(calendar)
                    val accounts = repository.getAllAccountsSync()
                    val budgets = repository.allBudgets.first()
                    val transactions = repository.getTransactionsBetween(monthStart, monthEnd).first()
                    DailyBudgetWidgetCalculator.compute(
                        accounts = accounts,
                        budgets = budgets,
                        transactions = transactions,
                        calendar = calendar
                    )
                } else {
                    DailyBudgetWidgetCalculator.compute(emptyList(), emptyList(), emptyList())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                DailyBudgetWidgetCalculator.compute(emptyList(), emptyList(), emptyList())
            }
        }

        val onQuickAdd = actionStartActivity(createQuickAddIntent(context))
        val onRefresh = actionRunCallback<RefreshDailyBudgetWidgetAction>()

        provideContent {
            GlanceTheme {
                DailyBudgetWidgetContent(
                    snapshot = snapshot,
                    onQuickAdd = onQuickAdd,
                    onRefresh = onRefresh
                )
            }
        }
    }

    companion object {
        internal fun createQuickAddIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("shortcut_action", "quick_expense")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

        suspend fun refreshAll(context: Context) {
            try {
                DailyBudgetGlanceWidget().updateAll(context)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Safe no-op when no widgets are pinned or in unit test environments
            }
        }
    }
}

class RefreshDailyBudgetWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        DailyBudgetGlanceWidget.refreshAll(context)
    }
}

@Composable
fun DailyBudgetWidgetContent(
    snapshot: DailyBudgetWidgetSnapshot,
    onQuickAdd: Action,
    onRefresh: Action
) {
    val titleText = "Дневной бюджет"
    val refreshLabel = "Обновить"
    val quickAddLabel = "+ Расход"
    val noBudgetLabel = "Бюджет не задан"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(20.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = titleText,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = GlanceModifier.defaultWeight(),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .clickable(onRefresh)
                    .semantics { contentDescription = refreshLabel }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (snapshot.hasBudgets) {
            val dailyFormatted = DailyBudgetWidgetCalculator.formatAmount(
                amount = snapshot.dailyAllowance,
                currency = snapshot.currency
            )
            val remainingFormatted = DailyBudgetWidgetCalculator.formatAmount(
                amount = snapshot.remainingBudget,
                currency = snapshot.currency
            )
            val primaryTextColor = if (snapshot.remainingBudget < 0.0) {
                GlanceTheme.colors.error
            } else {
                GlanceTheme.colors.onSurface
            }

            Text(
                text = dailyFormatted,
                style = TextStyle(
                    color = primaryTextColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(2.dp))

            Text(
                text = "Остаток: $remainingFormatted • ${snapshot.remainingDaysInMonth} дн.",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        } else {
            Text(
                text = noBudgetLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = "Добавьте лимит в Бюджетах",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.defaultWeight())
        Spacer(modifier = GlanceModifier.height(8.dp))

        Button(
            text = quickAddLabel,
            onClick = onQuickAdd,
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primaryContainer,
                contentColor = GlanceTheme.colors.onPrimaryContainer
            ),
            modifier = GlanceModifier.fillMaxWidth()
        )
    }
}
