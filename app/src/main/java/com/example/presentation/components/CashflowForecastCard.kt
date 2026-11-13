package com.example.presentation.components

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BurnStatus
import com.example.domain.model.CashflowForecast
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald

@Composable
fun CashflowForecastCard(
    forecast: CashflowForecast,
    modifier: Modifier = Modifier
) {
    val statusColor = when (forecast.burnStatus) {
        BurnStatus.SURPLUS -> IncomeEmerald
        BurnStatus.BALANCED -> MaterialTheme.colorScheme.primary
        BurnStatus.CAUTION -> Color(0xFFFFA000)
        BurnStatus.CRITICAL -> ExpenseRose
    }

    val statusIcon = when (forecast.burnStatus) {
        BurnStatus.SURPLUS -> Icons.Default.CheckCircle
        BurnStatus.BALANCED -> Icons.Default.Shield
        BurnStatus.CAUTION -> Icons.Default.Info
        BurnStatus.CRITICAL -> Icons.Default.Warning
    }

    val runwayText = when {
        forecast.currentRunwayDays >= 365 -> "Запас > 1 года"
        forecast.currentRunwayDays > 0 -> "Запас ${forecast.currentRunwayDays} дн."
        else -> "Резерв исчерпан"
    }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 28.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = "Forecast Status",
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ПРОГНОЗ И ЗАПАС ХОДА",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Cashflow Burn Rate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = runwayText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Metrics Grid (2x2)
            Row(modifier = Modifier.fillMaxWidth()) {
                // Daily Burn
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "СКОРОСТЬ ТРАТ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatKzt(forecast.dailyBurnRate)} / д",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Daily Income
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "СРЕДНИЙ ДОХОД",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "+${formatKzt(forecast.dailyIncomeRate)} / д",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = IncomeEmerald
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                // Projected End of Month
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ПРОГНОЗ НА КОНЕЦ МЕС.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatKzt(forecast.projectedEndOfMonthBalance),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (forecast.projectedEndOfMonthBalance >= 0) MaterialTheme.colorScheme.primary else ExpenseRose
                    )
                }

                // Pending Recurring Commitments
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ОБЯЗАТЕЛЬНЫЕ ПЛАТЕЖИ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (forecast.pendingRecurringAmount > 0) "-${formatKzt(forecast.pendingRecurringAmount)}" else "Нет подписок",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (forecast.pendingRecurringAmount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val runwayAnim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
            val targetRunwayFraction = (forecast.currentRunwayDays / 90f).coerceIn(0.04f, 1f)
            androidx.compose.runtime.LaunchedEffect(forecast.currentRunwayDays) {
                runwayAnim.snapTo(0f)
                runwayAnim.animateTo(
                    targetValue = targetRunwayFraction,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 700,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(runwayAnim.value)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(statusColor)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Advice Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = forecast.adviceMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
