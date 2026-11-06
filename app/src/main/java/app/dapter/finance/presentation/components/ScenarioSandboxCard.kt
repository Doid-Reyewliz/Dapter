package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ScenarioSandboxCard(
    transactions: List<Transaction>,
    categories: List<Category>,
    goals: List<Goal>,
    modifier: Modifier = Modifier
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("ru", "KZ")) }

    // Memoize 90-day baseline and top 3 expense categories to prevent slider stutter
    val categoryTotals = remember(transactions) {
        val ninetyDaysAgo = System.currentTimeMillis() - 90L * 86400 * 1000L
        transactions.asSequence()
            .filter { it.timestamp >= ninetyDaysAgo && it.type == TransactionType.EXPENSE && !it.isExcludedFromAnalytics }
            .groupBy { it.categoryId }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } / 3.0 }
            .toList()
            .sortedByDescending { it.second }
            .take(3)
    }

    // Memoize category lookup map for O(1) name resolution
    val categoryNameMap = remember(categories) {
        categories.associate { it.id to it.name }
    }

    // Memoize active primary goal
    val primaryGoal = remember(goals) { goals.firstOrNull { !it.isCompleted } }

    // Slider state per category ID (delta percentage: -50% to +50%)
    val sliderState = remember { mutableStateMapOf<Long, Float>() }

    // Calculate dynamic savings across memoized top categories
    val projectedMonthlySavings = categoryTotals.sumOf { (catId, avgAmount) ->
        val pct = sliderState[catId] ?: 0f
        avgAmount * (-pct)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .animateContentSize()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "🔮 Симулятор «Что, если?»",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Прогноз кэшфлоу на базе твоей истории",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                if (sliderState.values.any { it != 0f }) {
                    IconButton(
                        onClick = { sliderState.clear() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Сброс",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (categoryTotals.isEmpty()) {
                Text(
                    text = "Совершите несколько покупок, чтобы симулятор обучился на вашей истории трат.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                categoryTotals.forEach { (catId, monthlyAvg) ->
                    val catName = categoryNameMap[catId] ?: "Категория"
                    val currentVal = sliderState[catId] ?: 0f
                    val currentValPercent = (currentVal * 100).roundToInt()
                    val monthlyAvgStr = formatter.format(monthlyAvg)

                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = catName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    currentValPercent > 0 -> "+$currentValPercent% (~$monthlyAvgStr ₸)"
                                    currentValPercent < 0 -> "$currentValPercent% (~$monthlyAvgStr ₸)"
                                    else -> "0% (~$monthlyAvgStr ₸)"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    currentValPercent < 0 -> MaterialTheme.colorScheme.primary
                                    currentValPercent > 0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        Slider(
                            value = currentVal,
                            onValueChange = { sliderState[catId] = it },
                            valueRange = -0.50f..0.50f,
                            steps = 9 // 10% steps
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Forecast dynamic projection card
                val savingsStr = formatter.format(kotlin.math.abs(projectedMonthlySavings))
                val isSaving = projectedMonthlySavings >= 0.0

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSaving) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isSaving) "🚀 Прогноз экономии: +$savingsStr ₸ в месяц" else "⚠️ Увеличение расходов: +$savingsStr ₸ в месяц",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSaving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )

                        if (isSaving && primaryGoal != null && projectedMonthlySavings > 1000.0) {
                            val remainingToGoal = (primaryGoal.targetAmount - primaryGoal.currentAmount).coerceAtLeast(0.0)
                            val monthsFaster = (remainingToGoal / projectedMonthlySavings).coerceAtLeast(0.1)
                            val monthsFasterFormatted = String.format(Locale.US, "%.1f", monthsFaster)

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ты накопишь на цель «${primaryGoal.title}» на $monthsFasterFormatted мес. быстрее!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
