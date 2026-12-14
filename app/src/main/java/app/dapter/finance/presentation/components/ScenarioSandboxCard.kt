package app.dapter.finance.presentation.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney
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

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = BentoCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .animateContentSize(
                    animationSpec = ExpressiveMotionTokens.defaultEffects()
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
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
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Симулятор «Что, если?»",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Прогноз кэшфлоу на базе твоей истории",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (sliderState.values.any { it != 0f }) {
                    IconButton(
                        onClick = { sliderState.clear() },
                        modifier = Modifier.size(48.dp)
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
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = catName,
                                style = MaterialTheme.typography.bodyMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = when {
                                    currentValPercent > 0 -> "+$currentValPercent% (~$monthlyAvgStr ₸)"
                                    currentValPercent < 0 -> "$currentValPercent% (~$monthlyAvgStr ₸)"
                                    else -> "0% (~$monthlyAvgStr ₸)"
                                },
                                style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                color = when {
                                    currentValPercent < 0 -> MaterialTheme.incomeColor
                                    currentValPercent > 0 -> MaterialTheme.expenseColor
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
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
                    shape = CardShape,
                    color = if (isSaving) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isSaving) "Прогноз экономии: +$savingsStr ₸ в месяц" else "Увеличение расходов: +$savingsStr ₸ в месяц",
                            style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                            color = if (isSaving) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )

                        if (isSaving && primaryGoal != null && projectedMonthlySavings > 1000.0) {
                            val remainingToGoal = (primaryGoal.targetAmount - primaryGoal.currentAmount).coerceAtLeast(0.0)
                            val monthsFaster = (remainingToGoal / projectedMonthlySavings).coerceAtLeast(0.1)
                            val monthsFasterFormatted = String.format(Locale.US, "%.1f", monthsFaster)

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ты накопишь на цель «${primaryGoal.title}» на $monthsFasterFormatted мес. быстрее!",
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
