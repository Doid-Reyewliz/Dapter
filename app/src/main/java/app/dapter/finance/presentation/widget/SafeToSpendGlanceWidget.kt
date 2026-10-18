package app.dapter.finance.presentation.widget

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.dapter.finance.DapterApp
import app.dapter.finance.MainActivity
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.domain.util.MoneyMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.util.Calendar

data class SafeToSpendData(
    val amountFormatted: String,
    val title: String,
    val subtitle: String
)

class SafeToSpendGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = calculateSafeToSpend(context)

        provideContent {
            GlanceTheme {
                SafeToSpendWidgetContent(context, data)
            }
        }
    }

    private suspend fun calculateSafeToSpend(context: Context): SafeToSpendData {
        return try {
            val app = context.applicationContext as? DapterApp
            val db = app?.database ?: FinDatabase.getDatabase(context, CoroutineScope(Dispatchers.IO))
            val calendar = Calendar.getInstance()
            val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
            val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            val daysRemaining = maxOf(1, maxDays - currentDay + 1)

            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfMonth = calendar.timeInMillis

            val allTransactions = db.transactionDao().getAllTransactionsSync()
            val monthSpent = allTransactions
                .filter { it.timestamp >= startOfMonth && it.type == "EXPENSE" && !it.isExcludedFromAnalytics }
                .sumOf { it.amount }

            val budgets = db.budgetDao().getAllBudgetsSync()
            val accounts = db.accountDao().getAllAccountsSync()

            if (budgets.isNotEmpty()) {
                val totalBudget = budgets.sumOf { it.amountLimit + it.rolloverAmount }
                val remaining = maxOf(0.0, totalBudget - monthSpent)
                val daily = remaining / daysRemaining
                SafeToSpendData(
                    amountFormatted = MoneyMath.formatMoney(daily) + " ₸",
                    title = "Safe-to-Spend Today",
                    subtitle = "$daysRemaining дн. до конца месяца"
                )
            } else {
                val liquidBalance = accounts
                    .filter { it.type == "CHECKING" || it.type == "CASH" || it.type == "CARD" }
                    .sumOf { it.balance }
                val daily = if (liquidBalance > 0.0) liquidBalance / daysRemaining else 0.0
                SafeToSpendData(
                    amountFormatted = MoneyMath.formatMoney(daily) + " ₸",
                    title = "Доступно на сегодня",
                    subtitle = "$daysRemaining дн. до конца месяца"
                )
            }
        } catch (_: Exception) {
            SafeToSpendData(
                amountFormatted = "0 ₸",
                title = "Safe-to-Spend",
                subtitle = "Обновите приложение"
            )
        }
    }

    @Composable
    private fun SafeToSpendWidgetContent(context: Context, data: SafeToSpendData) {
        val launchAction = actionStartActivity(ComponentName(context, MainActivity::class.java))

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF14171F)))
                .cornerRadius(16.dp)
                .padding(12.dp)
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = data.title.uppercase(),
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF9E9E9E)),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                Text(
                    text = data.amountFormatted,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFFFFFF)),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(2.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = data.subtitle,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF757575)),
                            fontSize = 11.sp
                        )
                    )

                    Button(
                        text = "+ Расход",
                        onClick = launchAction,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = ColorProvider(Color(0xFF22C55E)),
                            contentColor = ColorProvider(Color.White)
                        )
                    )
                }
            }
        }
    }
}

class SafeToSpendWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SafeToSpendGlanceWidget()
}
