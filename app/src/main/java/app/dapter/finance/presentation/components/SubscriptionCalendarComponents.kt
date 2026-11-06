package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.heuristics.CalendarBillEvent
import app.dapter.finance.domain.heuristics.CalendarBillSource
import app.dapter.finance.domain.heuristics.DetectedSubscription
import app.dapter.finance.domain.heuristics.MonthCalendarProjection
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

private val WEEKDAY_LABELS_RU = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private val MONTH_NAMES_RU = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

/**
 * Interactive Monthly Subscription & Upcoming Bills Calendar section for `BudgetsScreen`.
 */
@Composable
fun SubscriptionCalendarSection(
    recurringRules: List<RecurringRule>,
    debts: List<Debt>,
    transactions: List<Transaction>,
    onScheduleOnDayClick: (dayOfMonth: Int) -> Unit,
    onAddDetectedSubscription: (DetectedSubscription) -> Unit,
    modifier: Modifier = Modifier,
    precomputedSubscriptions: List<DetectedSubscription>? = null
) {
    val tactile = rememberTactileFeedback()
    val nowCal = remember { Calendar.getInstance() }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)
    val currentDayOfMonth = nowCal.get(Calendar.DAY_OF_MONTH)

    var viewedYear by remember { mutableIntStateOf(currentYear) }
    var viewedMonth by remember { mutableIntStateOf(currentMonth) }
    var selectedDay by remember(viewedYear, viewedMonth) {
        mutableStateOf<Int?>(
            if (viewedYear == currentYear && viewedMonth == currentMonth) currentDayOfMonth else 1
        )
    }

    // Projection cache keyed by (year to month) to enable instantaneous O(1) animated flipping
    val projectionCache = remember(recurringRules, debts, transactions, precomputedSubscriptions) {
        mutableMapOf<Pair<Int, Int>, MonthCalendarProjection>()
    }

    var currentProjection by remember(recurringRules, debts, transactions, precomputedSubscriptions) {
        val initialKey = viewedYear to viewedMonth
        mutableStateOf(
            projectionCache[initialKey] ?: SubscriptionCalendarEngine.projectMonth(
                year = viewedYear,
                month = viewedMonth,
                recurringRules = recurringRules,
                debts = debts,
                transactions = transactions,
                detectedSubscriptions = precomputedSubscriptions
            ).also { projectionCache[initialKey] = it }
        )
    }

    // Completely offload projection computation and prefetch adjacent months on Dispatchers.Default
    LaunchedEffect(viewedYear, viewedMonth, recurringRules, debts, transactions, precomputedSubscriptions) {
        val currentKey = viewedYear to viewedMonth
        val cached = projectionCache[currentKey]
        if (cached != null) {
            currentProjection = cached
        } else {
            val computed = withContext(Dispatchers.Default) {
                SubscriptionCalendarEngine.projectMonth(
                    year = viewedYear,
                    month = viewedMonth,
                    recurringRules = recurringRules,
                    debts = debts,
                    transactions = transactions,
                    detectedSubscriptions = precomputedSubscriptions
                )
            }
            projectionCache[currentKey] = computed
            currentProjection = computed
        }

        // Asynchronously prefetch previous and next month to guarantee 60-120fps flip animations
        withContext(Dispatchers.Default) {
            val prevMonth = if (viewedMonth == 0) 11 else viewedMonth - 1
            val prevYear = if (viewedMonth == 0) viewedYear - 1 else viewedYear
            val prevKey = prevYear to prevMonth
            if (!projectionCache.containsKey(prevKey)) {
                projectionCache[prevKey] = SubscriptionCalendarEngine.projectMonth(
                    year = prevYear,
                    month = prevMonth,
                    recurringRules = recurringRules,
                    debts = debts,
                    transactions = transactions,
                    detectedSubscriptions = precomputedSubscriptions
                )
            }
            val nextMonth = if (viewedMonth == 11) 0 else viewedMonth + 1
            val nextYear = if (viewedMonth == 11) viewedYear + 1 else viewedYear
            val nextKey = nextYear to nextMonth
            if (!projectionCache.containsKey(nextKey)) {
                projectionCache[nextKey] = SubscriptionCalendarEngine.projectMonth(
                    year = nextYear,
                    month = nextMonth,
                    recurringRules = recurringRules,
                    debts = debts,
                    transactions = transactions,
                    detectedSubscriptions = precomputedSubscriptions
                )
            }
        }
    }

    val monthTitle = remember(viewedYear, viewedMonth) {
        val monthName = MONTH_NAMES_RU.getOrElse(viewedMonth) {
            DateFormatSymbols.getInstance(Locale.getDefault()).months.getOrElse(viewedMonth) { "" }
        }
        "$monthName $viewedYear"
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("subscription_calendar_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header & Month Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "КАЛЕНДАРЬ СПИСАНИЙ",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("calendar_month_title")
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            if (viewedMonth == 0) {
                                viewedMonth = 11
                                viewedYear -= 1
                            } else {
                                viewedMonth -= 1
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("calendar_prev_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Предыдущий месяц"
                        )
                    }
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            if (viewedMonth == 11) {
                                viewedMonth = 0
                                viewedYear += 1
                            } else {
                                viewedMonth += 1
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("calendar_next_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Следующий месяц"
                        )
                    }
                }
            }

            // 2. KPI Summary Row: Monthly Load | Remaining This Month | Annual Subscription Load
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalendarKpiMiniCard(
                    label = "План на месяц",
                    value = formatKzt(currentProjection.totalMonthlyPlanned),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calendar_kpi_monthly_planned")
                )
                CalendarKpiMiniCard(
                    label = "Осталось списать",
                    value = formatKzt(currentProjection.upcomingRemainingThisMonth),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calendar_kpi_remaining")
                )
                CalendarKpiMiniCard(
                    label = "Годовая нагрузка",
                    value = formatKzt(currentProjection.totalAnnualLoad),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calendar_kpi_annual")
                )
            }

            // 3. Weekday Header Row (Пн .. Вс)
            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_LABELS_RU.forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. 7-Column Monthly Grid with Directional Month Flip Animation
            AnimatedContent(
                targetState = Pair(viewedYear, viewedMonth),
                transitionSpec = {
                    val initialTotal = initialState.first * 12 + initialState.second
                    val targetTotal = targetState.first * 12 + targetState.second
                    val dir = if (targetTotal >= initialTotal) 1 else -1
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetX = { fullWidth -> (fullWidth * 0.35f * dir).toInt() }
                    ) + fadeIn(tween(200)) + scaleIn(initialScale = 0.96f))
                        .togetherWith(
                            slideOutHorizontally(
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                targetOffsetX = { fullWidth -> (-fullWidth * 0.35f * dir).toInt() }
                            ) + fadeOut(tween(150)) + scaleOut(targetScale = 0.96f)
                        )
                },
                label = "calendar_month_flip_transition"
            ) { (animYear, animMonth) ->
                val monthProj = projectionCache[animYear to animMonth] ?: currentProjection
                val totalCells = monthProj.firstDayOfWeekOffset + monthProj.daysInMonth
                val rowsCount = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIdx in 0 until rowsCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (colIdx in 0 until 7) {
                                val cellIndex = rowIdx * 7 + colIdx
                                val dayNumber = cellIndex - monthProj.firstDayOfWeekOffset + 1
                                if (dayNumber in 1..monthProj.daysInMonth) {
                                    val dayEvents = monthProj.eventsByDay[dayNumber].orEmpty()
                                    val isToday = animYear == currentYear &&
                                        animMonth == currentMonth &&
                                        dayNumber == currentDayOfMonth
                                    val isSelected = selectedDay == dayNumber

                                    CalendarDayCell(
                                        dayNumber = dayNumber,
                                        events = dayEvents,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            selectedDay = dayNumber
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("calendar_day_cell_$dayNumber")
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(46.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 5. Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot(color = MaterialTheme.colorScheme.primary, label = "Автоплатеж / Подписка")
                CalendarLegendDot(color = MaterialTheme.colorScheme.tertiary, label = "Найдено в истории")
                CalendarLegendDot(color = MaterialTheme.colorScheme.error, label = "Возврат долга")
            }

            // 6. Selected Day Details Card + Quick Schedule Button
            val activeDay = selectedDay
            if (activeDay != null && activeDay in 1..currentProjection.daysInMonth) {
                val dayEvents = currentProjection.eventsByDay[activeDay].orEmpty()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_selected_day_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$activeDay ${MONTH_NAMES_RU.getOrElse(viewedMonth) { "" }}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (dayEvents.isEmpty()) {
                                        "Нет запланированных списаний на этот день"
                                    } else {
                                        "Списаний: ${dayEvents.size} • Сумма: ${formatKzt(dayEvents.sumOf { it.amount })}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    tactile.onClick()
                                    onScheduleOnDayClick(activeDay)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("calendar_schedule_on_day_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "На $activeDay число",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        dayEvents.forEach { ev ->
                            CalendarEventRowItem(event = ev)
                        }
                    }
                }
            }

            // 7. Auto-Detected Unscheduled Subscriptions Banner (LeakHunter integration)
            AnimatedVisibility(visible = currentProjection.unscheduledDetectedSubscriptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Обнаружены регулярные подписки в выписке",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    currentProjection.unscheduledDetectedSubscriptions.forEach { sub ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detected_sub_card_${sub.merchant}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sub.merchant,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${formatKzt(sub.averageAmount)} • ${sub.cycleDescription} (${sub.occurrenceCount} списаний)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        tactile.onSuccess()
                                        onAddDetectedSubscription(sub)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ),
                                    modifier = Modifier.testTag("add_detected_sub_btn_${sub.merchant}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "В календарь",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarKpiMiniCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    events: List<CalendarBillEvent>,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasDebt = events.any { it.source == CalendarBillSource.DEBT_DUE }
    val hasDetected = events.any { it.source == CalendarBillSource.DETECTED_SUBSCRIPTION }
    val hasRule = events.any { it.source == CalendarBillSource.RECURRING_RULE }

    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        events.isNotEmpty() -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected || isToday || events.isNotEmpty()) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = textColor
            )

            if (events.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasRule) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                        )
                    }
                    if (hasDetected) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary
                                )
                        )
                    }
                    if (hasDebt) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CalendarEventRowItem(event: CalendarBillEvent) {
    val badgeColor = when (event.source) {
        CalendarBillSource.RECURRING_RULE -> MaterialTheme.colorScheme.primary
        CalendarBillSource.DETECTED_SUBSCRIPTION -> MaterialTheme.colorScheme.tertiary
        CalendarBillSource.DEBT_DUE -> MaterialTheme.colorScheme.error
    }
    val sourceSubtitle = when (event.source) {
        CalendarBillSource.RECURRING_RULE -> if (event.isAutoRecord) "Авто-списание" else "Напоминание"
        CalendarBillSource.DETECTED_SUBSCRIPTION -> "Прогноз по выписке (${event.categoryHint ?: "регулярный"})"
        CalendarBillSource.DEBT_DUE -> "Срок возврата долга"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
            Column {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sourceSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = formatKzt(event.amount),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Compact 7-day Upcoming Bills Radar widget for `DashboardScreen`.
 */
@Composable
fun UpcomingBillsRadarCard(
    upcomingBills: List<CalendarBillEvent>,
    onOpenCalendarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (upcomingBills.isEmpty()) return

    val nowMillis = remember(upcomingBills) { System.currentTimeMillis() }
    val totalUpcomingAmount = remember(upcomingBills) { upcomingBills.sumOf { it.amount } }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        onClick = onOpenCalendarClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_upcoming_bills_radar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Ближайшие списания (7 дней)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${upcomingBills.size} платежей на сумму ${formatKzt(totalUpcomingAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Открыть календарь подписок",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            upcomingBills.take(3).forEach { bill ->
                val daysLeft = SubscriptionCalendarEngine.daysUntil(bill.dueDateMillis, nowMillis)
                val badgeText = when {
                    daysLeft < 0 -> "Просрочено"
                    daysLeft == 0 -> "Сегодня"
                    daysLeft == 1 -> "Завтра"
                    else -> "Через $daysLeft дн."
                }
                val isUrgent = daysLeft <= 1

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (bill.source == CalendarBillSource.DEBT_DUE) {
                                Icons.Default.Schedule
                            } else {
                                Icons.Default.Autorenew
                            },
                            contentDescription = null,
                            tint = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = bill.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isUrgent) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isUrgent) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = formatKzt(bill.amount),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
