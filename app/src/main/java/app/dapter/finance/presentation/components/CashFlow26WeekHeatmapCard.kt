package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.brandBlue
import app.dapter.finance.ui.theme.brandViolet
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val HEATMAP_WEEKS = 26
private const val HEATMAP_DAYS = HEATMAP_WEEKS * 7

data class HeatmapDayCell(
    val dateKey: String,
    val dayOfMonth: Int,
    val income: Double,
    val expense: Double,
    val txCount: Int
) {
    val netFlow: Double get() = income - expense
    val volume: Double get() = income + expense
    fun toCashFlowDay(): CashFlowDay = CashFlowDay(
        dateString = dateKey,
        dayOfMonth = dayOfMonth,
        income = income,
        expense = expense,
        netFlow = netFlow
    )
}

internal fun build26WeekHeatmapWeeks(
    transactions: List<Transaction>,
    cashFlowDays: List<CashFlowDay> = emptyList(),
    nowMillis: Long = System.currentTimeMillis()
): Pair<List<List<HeatmapDayCell>>, Int> {
    val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val dayAgg = HashMap<String, Triple<Double, Double, Int>>()
    for (tx in transactions) {
        if (tx.type == TransactionType.TRANSFER) continue
        val key = dateKeyFmt.format(Date(tx.timestamp))
        val prev = dayAgg[key] ?: Triple(0.0, 0.0, 0)
        dayAgg[key] = when (tx.type) {
            TransactionType.INCOME -> Triple(prev.first + tx.amount, prev.second, prev.third + 1)
            TransactionType.EXPENSE -> Triple(prev.first, prev.second + tx.amount, prev.third + 1)
            TransactionType.TRANSFER -> prev
        }
    }

    val cashFlowByKey = cashFlowDays.associateBy { it.dateString }

    // Align grid so the rightmost column finishes on the current week's Sunday (ISO week Mon..Sun)
    val endCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        while (get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }

    val startCal = (endCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -(HEATMAP_DAYS - 1))
    }

    val allCells = ArrayList<HeatmapDayCell>(HEATMAP_DAYS)
    val cursor = startCal.clone() as Calendar
    for (i in 0 until HEATMAP_DAYS) {
        val key = dateKeyFmt.format(cursor.time)
        val dayNum = cursor.get(Calendar.DAY_OF_MONTH)
        val txStats = dayAgg[key]
        val fallbackDay = cashFlowByKey[key]
        val cell = if (txStats != null) {
            HeatmapDayCell(
                dateKey = key,
                dayOfMonth = dayNum,
                income = txStats.first,
                expense = txStats.second,
                txCount = txStats.third
            )
        } else if (fallbackDay != null) {
            HeatmapDayCell(
                dateKey = key,
                dayOfMonth = fallbackDay.dayOfMonth,
                income = fallbackDay.income,
                expense = fallbackDay.expense,
                txCount = if (fallbackDay.income > 0 || fallbackDay.expense > 0) 1 else 0
            )
        } else {
            HeatmapDayCell(
                dateKey = key,
                dayOfMonth = dayNum,
                income = 0.0,
                expense = 0.0,
                txCount = 0
            )
        }
        allCells.add(cell)
        cursor.add(Calendar.DAY_OF_YEAR, 1)
    }

    val todayKey = dateKeyFmt.format(Date(nowMillis))
    val todayIdx = allCells.indexOfLast { it.dateKey == todayKey }.let { if (it >= 0) it else allCells.lastIndex }
    var streak = 0
    for (i in todayIdx downTo 0) {
        if (allCells[i].txCount > 0 || allCells[i].volume > 0.0) {
            streak++
        } else if (i < todayIdx) {
            break
        }
    }

    return allCells.chunked(7) to streak
}

/**
 * 26-week CashFlow Activity Heatmap inspired by GitHub/Cashiro contribution grids.
 * Supports compact dashboard embedding and expanded analytics inspection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashFlow26WeekHeatmapCard(
    transactions: List<Transaction> = emptyList(),
    cashFlowDays: List<CashFlowDay> = emptyList(),
    onDayClick: (CashFlowDay) -> Unit = {},
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val incomeAccent = MaterialTheme.incomeColor
    val lowIncomeCellColor = MaterialTheme.mintBadgeColor
    val brandBlueColor = MaterialTheme.brandBlue
    val brandVioletColor = MaterialTheme.brandViolet
    val lowExpenseCellColor = MaterialTheme.colorScheme.primaryContainer
    val emptyCellColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()

    val (weeks, streak) = remember(transactions, cashFlowDays) {
        build26WeekHeatmapWeeks(transactions, cashFlowDays)
    }
    val activeDaysCount = remember(weeks) {
        weeks.sumOf { week -> week.count { it.txCount > 0 || it.volume > 0.0 } }
    }
    var selectedCell by remember { mutableStateOf<HeatmapDayCell?>(null) }

    val scrollState = rememberScrollState()
    LaunchedEffect(weeks.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    val cellSize = if (compact) 11.dp else 14.dp
    val cellSpacing = if (compact) 3.dp else 4.dp
    val density = LocalDensity.current
    val stridePx = remember(density, cellSize, cellSpacing) {
        with(density) { (cellSize + cellSpacing).toPx() }
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_flow_heatmap_card")
                .padding(if (compact) 14.dp else 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 30.dp else 34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(if (compact) 17.dp else 19.dp)
                        )
                    }
                    val heatmapStrings = app.dapter.finance.presentation.localization.LocalAppStrings.current
                    val heatmapLang = heatmapStrings.language
                    val heatmapTitle = when (heatmapLang) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Шығын ырғағы · 26 апта"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Ритм трат · 26 недель"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Spending rhythm · 26 weeks"
                    }
                    val activeDaysLabel = when (heatmapLang) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Жарты жылда $activeDaysCount белсенді күн"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "$activeDaysCount активных дн. за полгода"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "$activeDaysCount active days in 6 months"
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = heatmapTitle,
                            style = MaterialTheme.typography.titleSmallEmphasized.copy(
                                fontSize = if (compact) 14.sp else 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeDaysLabel,
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val streakUnit = when (app.dapter.finance.presentation.localization.LocalAppStrings.current.language) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "к"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "д"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "d"
                }
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$streak$streakUnit",
                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 10.dp else 12.dp))

            // Container-level pointerInput tap inspection across the 26x7 heatmap grid (zero < 48.dp clickable nodes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Row(
                    modifier = Modifier.pointerInput(weeks, stridePx) {
                        detectTapGestures { offset ->
                            if (weeks.isEmpty() || stridePx <= 0f) return@detectTapGestures
                            val weekIdx = (offset.x / stridePx).toInt().coerceIn(0, weeks.lastIndex)
                            val week = weeks[weekIdx]
                            if (week.isEmpty()) return@detectTapGestures
                            val dayIdx = (offset.y / stridePx).toInt().coerceIn(0, week.lastIndex)
                            val cell = week[dayIdx]
                            val isSelected = selectedCell?.dateKey == cell.dateKey
                            selectedCell = if (isSelected) null else cell
                            onDayClick(cell.toCashFlowDay())
                        }
                    },
                    horizontalArrangement = Arrangement.spacedBy(cellSpacing)
                ) {
                    weeks.forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                            week.forEach { cell ->
                                val isSelected = selectedCell?.dateKey == cell.dateKey
                                val cellColor = when {
                                    cell.income > 0.0 && cell.netFlow > 0.0 -> {
                                        if (cell.netFlow >= 25_000.0) incomeAccent else lowIncomeCellColor
                                    }
                                    cell.expense >= 30_000.0 -> brandVioletColor
                                    cell.expense >= 10_000.0 -> brandBlueColor
                                    cell.expense > 0.0 || cell.txCount > 0 -> lowExpenseCellColor
                                    else -> emptyCellColor
                                }
                                Box(
                                    modifier = Modifier
                                        .size(cellSize)
                                        .clip(DapterShapes.extraSmall)
                                        .background(cellColor)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    shape = DapterShapes.extraSmall
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            if (!compact) {
                val legendLang = app.dapter.finance.presentation.localization.LocalAppStrings.current.language
                val scrollHint = when (legendLang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Дс–Жс · көлденең жылжытыңыз"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Пн–Вс · прокрутите по горизонтали"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Mon–Sun · scroll horizontally"
                }
                val quietLabel = when (legendLang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Тыныш"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Тихо"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Quiet"
                }
                val plusLabel = when (legendLang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Плюс"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Плюс"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Plus"
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = scrollHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = quietLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        listOf(
                            emptyCellColor,
                            lowExpenseCellColor,
                            brandBlueColor,
                            brandVioletColor,
                            incomeAccent
                        ).forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(DapterShapes.extraSmall)
                                    .background(swatch)
                            )
                        }
                        Text(
                            text = plusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            val panelEnter = if (animatorsEnabled) {
                fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
            } else {
                EnterTransition.None
            }
            val panelExit = if (animatorsEnabled) {
                fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
            } else {
                ExitTransition.None
            }

            AnimatedVisibility(
                visible = selectedCell != null,
                enter = panelEnter,
                exit = panelExit
            ) {
                selectedCell?.let { cell ->
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = SubCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cell.dateKey} · +${formatKzt(cell.income)} / -${formatKzt(cell.expense)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ).tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val netSign = if (cell.netFlow > 0) "+" else if (cell.netFlow < 0) "-" else ""
                                Text(
                                    text = "$netSign${formatKzt(kotlin.math.abs(cell.netFlow))}",
                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                    color = if (cell.netFlow > 0) incomeAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
