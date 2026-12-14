package app.dapter.finance.presentation.components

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.CashflowForecast
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney

private data class ForecastStatusStyle(
    val badgeBg: Color,
    val badgeFg: Color
)

@Composable
fun CashflowForecastCard(
    forecast: CashflowForecast,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val hasNoActivity = forecast.dailyBurnRate <= 0.01 && forecast.dailyIncomeRate <= 0.01

    val statusStyle = when {
        hasNoActivity -> ForecastStatusStyle(
            badgeBg = MaterialTheme.colorScheme.secondaryContainer,
            badgeFg = MaterialTheme.colorScheme.onSecondaryContainer
        )
        forecast.burnStatus == BurnStatus.SURPLUS -> ForecastStatusStyle(
            badgeBg = MaterialTheme.mintBadgeColor,
            badgeFg = MaterialTheme.onMintBadgeColor
        )
        forecast.burnStatus == BurnStatus.BALANCED -> ForecastStatusStyle(
            badgeBg = MaterialTheme.colorScheme.primaryContainer,
            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer
        )
        forecast.burnStatus == BurnStatus.CAUTION -> ForecastStatusStyle(
            badgeBg = MaterialTheme.colorScheme.tertiaryContainer,
            badgeFg = MaterialTheme.colorScheme.onTertiaryContainer
        )
        else -> ForecastStatusStyle(
            badgeBg = MaterialTheme.peachBadgeColor,
            badgeFg = MaterialTheme.onPeachBadgeColor
        )
    }

    val statusIcon = when {
        hasNoActivity -> Icons.Default.Info
        forecast.burnStatus == BurnStatus.SURPLUS -> Icons.Default.CheckCircle
        forecast.burnStatus == BurnStatus.BALANCED -> Icons.Default.Shield
        forecast.burnStatus == BurnStatus.CAUTION -> Icons.Default.Info
        else -> Icons.Default.Warning
    }

    val dayUnit = when (strings.language) {
        AppLanguage.KAZAKH -> "күн"
        AppLanguage.RUSSIAN -> "д"
        AppLanguage.ENGLISH -> "d"
    }

    val runwayText = when {
        hasNoActivity -> when (strings.language) {
            AppLanguage.KAZAKH -> "Деректер жоқ"
            AppLanguage.RUSSIAN -> "Нет операций"
            AppLanguage.ENGLISH -> "No activity"
        }
        forecast.currentRunwayDays >= 365 -> when (strings.language) {
            AppLanguage.KAZAKH -> "Қор > 1 жыл"
            AppLanguage.RUSSIAN -> "Запас > 1 года"
            AppLanguage.ENGLISH -> "Runway > 1 yr"
        }
        forecast.currentRunwayDays > 0 -> when (strings.language) {
            AppLanguage.KAZAKH -> "Қор ${forecast.currentRunwayDays} күн"
            AppLanguage.RUSSIAN -> "Запас ${forecast.currentRunwayDays} дн."
            AppLanguage.ENGLISH -> "${forecast.currentRunwayDays}d runway"
        }
        else -> when (strings.language) {
            AppLanguage.KAZAKH -> "Қор таусылды"
            AppLanguage.RUSSIAN -> "Резерв исчерпан"
            AppLanguage.ENGLISH -> "Reserve depleted"
        }
    }

    val cardTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "БОЛЖАМ ЖӘНЕ ҚОР"
        AppLanguage.RUSSIAN -> "ПРОГНОЗ И ЗАПАС ХОДА"
        AppLanguage.ENGLISH -> "CASHFLOW FORECAST"
    }
    val burnRateLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "ШЫҒЫН ҚАРҚЫНЫ"
        AppLanguage.RUSSIAN -> "СКОРОСТЬ ТРАТ"
        AppLanguage.ENGLISH -> "DAILY BURN"
    }
    val avgIncomeLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "ОРТАША КІРІС"
        AppLanguage.RUSSIAN -> "СРЕДНИЙ ДОХОД"
        AppLanguage.ENGLISH -> "AVG INCOME"
    }
    val projectedEomLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "АЙ СОҢЫНА БОЛЖАМ"
        AppLanguage.RUSSIAN -> "ПРОГНОЗ НА КОНЕЦ МЕС."
        AppLanguage.ENGLISH -> "END OF MONTH"
    }
    val recurringLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "МІНДЕТТІ ТӨЛЕМДЕР"
        AppLanguage.RUSSIAN -> "ОБЯЗАТЕЛЬНЫЕ ПЛАТЕЖИ"
        AppLanguage.ENGLISH -> "RECURRING BILLS"
    }
    val noSubscriptionsLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Жазылым жоқ"
        AppLanguage.RUSSIAN -> "Нет подписок"
        AppLanguage.ENGLISH -> "No bills"
    }
    val displayAdvice = if (hasNoActivity) {
        when (strings.language) {
            AppLanguage.KAZAKH -> "Болжамды есептеу үшін осы айдағы кірістер мен шығыстарды қосыңыз."
            AppLanguage.RUSSIAN -> "Добавьте доходы и расходы за этот месяц, чтобы рассчитать прогноз."
            AppLanguage.ENGLISH -> "Add income and expenses this month to calculate your cashflow forecast."
        }
    } else {
        forecast.adviceMessage
    }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(statusStyle.badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = "Forecast Status",
                            tint = statusStyle.badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = ChipShape,
                    color = statusStyle.badgeBg
                ) {
                    Text(
                        text = runwayText,
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = statusStyle.badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Metrics Grid (2x2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Burn
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = burnRateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatKzt(forecast.dailyBurnRate)} / $dayUnit",
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Daily Income
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = avgIncomeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "+${formatKzt(forecast.dailyIncomeRate)} / $dayUnit",
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.incomeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Projected End of Month
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = projectedEomLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatKzt(forecast.projectedEndOfMonthBalance),
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = if (forecast.projectedEndOfMonthBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.expenseColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Pending Recurring Commitments
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recurringLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (forecast.pendingRecurringAmount > 0) "-${formatKzt(forecast.pendingRecurringAmount)}" else noSubscriptionsLabel,
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = if (forecast.pendingRecurringAmount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Advice Banner
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayAdvice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
