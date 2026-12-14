package app.dapter.finance.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Supported date interval modes for the daily spending chart.
 */
enum class SpendingChartInterval(val displayName: String, val defaultDays: Int) {
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
    CUSTOM("Custom", -1)
}

/**
 * Encapsulates the selected date range for filtering the daily spending chart.
 */
data class SpendingDateRange(
    val interval: SpendingChartInterval,
    val startMs: Long,
    val endMs: Long,
    val label: String
) {
    val dayCount: Int
        get() {
            val diff = endMs - startMs
            return ((diff / (1000 * 60 * 60 * 24)) + 1).toInt().coerceAtLeast(1)
        }

    companion object {
        fun createWeekly(): SpendingDateRange {
            val endCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val startCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -6)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val df = SimpleDateFormat("dd MMM", Locale.getDefault())
            val label = "${df.format(startCal.time)} – ${df.format(endCal.time)}"
            return SpendingDateRange(
                interval = SpendingChartInterval.WEEKLY,
                startMs = startCal.timeInMillis,
                endMs = endCal.timeInMillis,
                label = label
            )
        }

        fun createMonthly(): SpendingDateRange {
            val endCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val startCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -29)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val df = SimpleDateFormat("dd MMM", Locale.getDefault())
            val label = "${df.format(startCal.time)} – ${df.format(endCal.time)}"
            return SpendingDateRange(
                interval = SpendingChartInterval.MONTHLY,
                startMs = startCal.timeInMillis,
                endMs = endCal.timeInMillis,
                label = label
            )
        }

        fun createCustom(startMs: Long, endMs: Long): SpendingDateRange {
            val df = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            val label = "${df.format(startMs)} – ${df.format(endMs)}"
            return SpendingDateRange(
                interval = SpendingChartInterval.CUSTOM,
                startMs = startMs,
                endMs = endMs,
                label = label
            )
        }
    }
}

/**
 * Calculates daily cash flow and spending points for any specified date range.
 */
fun calculateDailySpendingForRange(
    transactions: List<Transaction>,
    startMs: Long,
    endMs: Long,
    exchangeRates: Map<String, Double> = app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES
): List<CashFlowDay> {
    val days = mutableListOf<CashFlowDay>()
    val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())

    fun convertTx(tx: Transaction): Double {
        val curr = tx.currency.uppercase().trim()
        if (curr == "KZT" || curr.isEmpty()) return tx.amount
        val rate = exchangeRates[curr] ?: app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
        return tx.amount * rate
    }

    val startCal = Calendar.getInstance().apply {
        timeInMillis = startMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val endCal = Calendar.getInstance().apply {
        timeInMillis = endMs
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }

    val currCal = startCal.clone() as Calendar
    var count = 0
    // Limit to 180 points maximum for chart legibility
    while (currCal.timeInMillis <= endCal.timeInMillis && count < 180) {
        val dayStart = (currCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayEnd = dayStart + 86400000L

        val dayTxs = transactions.filter { it.timestamp in dayStart until dayEnd }
        val inc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { convertTx(it) }
        val exp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { convertTx(it) }

        days.add(
            CashFlowDay(
                dateString = dateFormat.format(currCal.time),
                dayOfMonth = currCal.get(Calendar.DAY_OF_MONTH),
                income = inc,
                expense = exp,
                netFlow = inc - exp
            )
        )
        currCal.add(Calendar.DAY_OF_YEAR, 1)
        count++
    }
    return days
}

/**
 * Polished Date Range Picker component for filtering the daily spending chart.
 * Allows switching between Weekly, Monthly, or Custom date intervals.
 */
@Composable
fun DailySpendingDateRangePicker(
    currentRange: SpendingDateRange,
    onRangeSelected: (SpendingDateRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    var showCustomDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Interval Selector Row (Weekly, Monthly, Custom)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SubCardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SpendingChartInterval.entries.forEach { interval ->
                val isSelected = currentRange.interval == interval
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    animationSpec = ExpressiveMotionTokens.fastEffects(),
                    label = "bg"
                )
                val textTint by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = ExpressiveMotionTokens.fastEffects(),
                    label = "tint"
                )

                Surface(
                    onClick = {
                        tactile.onToggle()
                        when (interval) {
                            SpendingChartInterval.WEEKLY -> {
                                onRangeSelected(SpendingDateRange.createWeekly())
                            }
                            SpendingChartInterval.MONTHLY -> {
                                onRangeSelected(SpendingDateRange.createMonthly())
                            }
                            SpendingChartInterval.CUSTOM -> {
                                showCustomDialog = true
                            }
                        }
                    },
                    shape = ChipShape,
                    color = bg,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("interval_tab_${interval.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (interval == SpendingChartInterval.CUSTOM) {
                            Icon(
                                imageVector = Icons.Default.EditCalendar,
                                contentDescription = null,
                                tint = textTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        val tabText = when (interval) {
                            SpendingChartInterval.WEEKLY -> strings.weeklyTab
                            SpendingChartInterval.MONTHLY -> strings.monthlyTab
                            SpendingChartInterval.CUSTOM -> strings.customTab
                        }
                        Text(
                            text = tabText,
                            style = if (isSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                            color = textTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Active Date Range Badge with clickable edit affordance
        Surface(
            shape = CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = if (currentRange.interval == SpendingChartInterval.CUSTOM) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
            onClick = {
                tactile.onClick()
                showCustomDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("active_date_range_badge")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val appLocale = remember(strings.language) { Locale.forLanguageTag(strings.language.code) }
                    val localizedRangeLabel = remember(currentRange.startMs, currentRange.endMs, currentRange.interval, appLocale) {
                        val pattern = if (currentRange.interval == SpendingChartInterval.CUSTOM) "dd MMM yyyy" else "dd MMM"
                        val df = SimpleDateFormat(pattern, appLocale)
                        "${df.format(Date(currentRange.startMs))} – ${df.format(Date(currentRange.endMs))}"
                    }
                    Text(
                        text = localizedRangeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ).tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = ChipShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val localizedDaysBadge = when (strings.language) {
                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "${currentRange.dayCount} күн"
                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "${currentRange.dayCount} дн"
                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "${currentRange.dayCount}D"
                        }
                        Text(
                            text = localizedDaysBadge,
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 10.sp).tabularMoney(),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.EditCalendar,
                            contentDescription = strings.customRange,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomSpendingIntervalDialog(
            initialStartMs = currentRange.startMs,
            initialEndMs = currentRange.endMs,
            onDismiss = { showCustomDialog = false },
            onConfirm = { start, end ->
                onRangeSelected(SpendingDateRange.createCustom(start, end))
                showCustomDialog = false
            }
        )
    }
}

/**
 * Modal dialog for selecting custom date intervals with quick presets
 * and day-by-day adjustments.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomSpendingIntervalDialog(
    initialStartMs: Long,
    initialEndMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (startMs: Long, endMs: Long) -> Unit
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    var startMs by remember { mutableLongStateOf(initialStartMs) }
    var endMs by remember { mutableLongStateOf(initialEndMs) }

    val dayCount = remember(startMs, endMs) {
        val diff = (endMs - startMs).coerceAtLeast(0)
        ((diff / (1000 * 60 * 60 * 24)) + 1).toInt()
    }

    val presets = listOf(
        "${strings.days7} (1W)" to 7,
        "${strings.days14} (2W)" to 14,
        "${strings.days28} (1M)" to 30,
        "60 ${strings.perDay} (2M)" to 60,
        "90 ${strings.perDay}" to 90,
        "180 ${strings.perDay}" to 180
    )

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("custom_interval_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }

            Text(
                text = strings.filterSpendingInterval,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Formatted Range Hero
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${dateFormat.format(startMs)}  —  ${dateFormat.format(endMs)}",
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$dayCount ${strings.perDay}",
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Quick Interval Presets
            Text(
                text = strings.quickPresets,
                style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (title, days) ->
                    val isMatched = dayCount == days
                    FilterChip(
                        selected = isMatched,
                        onClick = {
                            tactile.onToggle()
                            val now = System.currentTimeMillis()
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = now
                                add(Calendar.DAY_OF_YEAR, -(days - 1))
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            startMs = cal.timeInMillis
                            endMs = now
                        },
                        label = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        shape = SubCardShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            // Fine-tune Start and End Days
            Text(
                text = strings.adjustDates,
                style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Start Date Adjuster
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.startDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = SimpleDateFormat("dd MMM", Locale.getDefault()).format(startMs),
                            style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = {
                                    tactile.onToggle()
                                    startMs -= 86400000L
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = Icons.Default.Remove, contentDescription = "-1D", modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = {
                                    tactile.onToggle()
                                    if (startMs + 86400000L < endMs) {
                                        startMs += 86400000L
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = "+1D", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // End Date Adjuster
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.endDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = SimpleDateFormat("dd MMM", Locale.getDefault()).format(endMs),
                            style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = {
                                    tactile.onToggle()
                                    if (endMs - 86400000L > startMs) {
                                        endMs -= 86400000L
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = Icons.Default.Remove, contentDescription = "-1D", modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = {
                                    tactile.onToggle()
                                    endMs += 86400000L
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = "+1D", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = strings.cancelWord,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        tactile.onClick()
                        onConfirm(startMs, endMs)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("apply_custom_interval_btn")
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.applyWord,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
