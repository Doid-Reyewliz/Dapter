package app.dapter.finance.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.IncomeEmerald
import app.dapter.finance.ui.theme.incomeColor

@Composable
fun FinancialHealthCard(
    monthlyIncome: Double,
    monthlyExpense: Double,
    totalBalance: Double,
    savingsRate: Double,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    // Calculate Financial Health Score (0 - 100)
    val savingsScore = when {
        savingsRate >= 25.0 -> 40
        savingsRate >= 15.0 -> 35
        savingsRate >= 10.0 -> 30
        savingsRate > 0.0 -> 22
        else -> 8
    }

    val expenseRunway = if (monthlyExpense > 0) (totalBalance / monthlyExpense) else if (totalBalance > 0) 4.0 else 0.0
    val runwayScore = when {
        expenseRunway >= 3.0 -> 35
        expenseRunway >= 1.5 -> 28
        expenseRunway >= 0.8 -> 20
        expenseRunway > 0.0 -> 12
        else -> 5
    }

    val controlScore = if (monthlyExpense <= monthlyIncome) 25 else 10
    val score = (savingsScore + runwayScore + controlScore).coerceIn(15, 100)

    val currentIncomeColor = MaterialTheme.incomeColor
    val currentExpenseColor = MaterialTheme.expenseColor

    val (tierColor, tierLabel, recommendation) = when {
        score >= 80 -> Triple(
            currentIncomeColor,
            when (strings.language) {
                AppLanguage.KAZAKH -> "Керемет"
                AppLanguage.RUSSIAN -> "Отлично"
                AppLanguage.ENGLISH -> "Excellent"
            },
            when (strings.language) {
                AppLanguage.KAZAKH -> "Қаржылық тұрақтылық жоғары деңгейде!"
                AppLanguage.RUSSIAN -> "Отличная финансовая подушка и баланс!"
                AppLanguage.ENGLISH -> "High financial stability & solid cushion!"
            }
        )
        score >= 65 -> Triple(
            Color(0xFF0288D1),
            when (strings.language) {
                AppLanguage.KAZAKH -> "Жақсы"
                AppLanguage.RUSSIAN -> "Хорошо"
                AppLanguage.ENGLISH -> "Good"
            },
            when (strings.language) {
                AppLanguage.KAZAKH -> "Шығындар бақылауда, қор қалыптасуда"
                AppLanguage.RUSSIAN -> "Расходы под контролем, баланс растет"
                AppLanguage.ENGLISH -> "Spending is steady, positive trajectory"
            }
        )
        score >= 45 -> Triple(
            Color(0xFFF59E0B),
            when (strings.language) {
                AppLanguage.KAZAKH -> "Орташа"
                AppLanguage.RUSSIAN -> "Удовлетворительно"
                AppLanguage.ENGLISH -> "Fair"
            },
            when (strings.language) {
                AppLanguage.KAZAKH -> "Шығындарды оңтайландыру ұсынылады"
                AppLanguage.RUSSIAN -> "Рекомендуется оптимизировать расходы"
                AppLanguage.ENGLISH -> "Consider trimming unnecessary expenses"
            }
        )
        else -> Triple(
            currentExpenseColor,
            when (strings.language) {
                AppLanguage.KAZAKH -> "Назар аударыңыз"
                AppLanguage.RUSSIAN -> "Требует внимания"
                AppLanguage.ENGLISH -> "Needs Attention"
            },
            when (strings.language) {
                AppLanguage.KAZAKH -> "Шығындар кірістен асып кетуі мүмкін"
                AppLanguage.RUSSIAN -> "Расходы превышают плановые доходы"
                AppLanguage.ENGLISH -> "Expenses currently outweigh income"
            }
        )
    }

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(score) {
        animatedProgress.animateTo(
            targetValue = score / 100f,
            animationSpec = tween(durationMillis = 900)
        )
    }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 18.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tierColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = tierColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "ҚАРЖЫЛЫҚ САУЛЫҚ"
                            AppLanguage.RUSSIAN -> "ФИНАНСОВОЕ ЗДОРОВЬЕ"
                            AppLanguage.ENGLISH -> "FINANCIAL HEALTH"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Tier Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(tierColor.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tierLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = tierColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Body Row: Score Gauge + Key Breakdown Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Arc / Circular Gauge
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                        // Track
                        drawArc(
                            color = trackColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            style = stroke
                        )
                        // Active Arc
                        drawArc(
                            color = tierColor,
                            startAngle = 140f,
                            sweepAngle = 260f * animatedProgress.value,
                            useCenter = false,
                            style = stroke
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(animatedProgress.value * 100).toInt()}",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/ 100",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Metric chips column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Metric 1: Savings rate
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Үнемдеу үлесі"
                                AppLanguage.RUSSIAN -> "Сбережения"
                                AppLanguage.ENGLISH -> "Savings Rate"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${if (savingsRate >= 0) "+" else ""}${savingsRate.toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (savingsRate >= 0) currentIncomeColor else currentExpenseColor
                        )
                    }

                    // Metric 2: Safety runway cushion
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Қор қоры"
                                AppLanguage.RUSSIAN -> "Запас баланса"
                                AppLanguage.ENGLISH -> "Safety Cushion"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", expenseRunway.coerceAtMost(12.0)),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Recommendation Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = tierColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = recommendation,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
