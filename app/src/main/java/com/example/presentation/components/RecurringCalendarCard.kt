package com.example.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.heuristics.RecurringEventSource
import com.example.domain.model.RecurringRule
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun RecurringCalendarCard(
    subscriptions: List<DetectedSubscription>,
    rules: List<RecurringRule>,
    onPromoteSubscription: ((DetectedSubscription) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDayOfMonth by remember { mutableStateOf<Int?>(null) }

    val (monthStartMillis, monthEndMillis, daysInMonth, firstDayOffset, monthTitle) = remember(monthOffset) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }
        val start = cal.timeInMillis
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        // Monday = 0 .. Sunday = 6
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val offset = (dayOfWeek - Calendar.MONDAY + 7) % 7
        val titleFormat = SimpleDateFormat("LLLL yyyy", Locale("ru"))
        val title = titleFormat.format(cal.time).replaceFirstChar { it.uppercase() }

        cal.set(Calendar.DAY_OF_MONTH, days)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        CalendarMonthMeta(start, end, days, offset, title)
    }

    val monthEvents = remember(subscriptions, rules, monthStartMillis, monthEndMillis) {
        LeakHunterEngine.projectCalendarEvents(
            subscriptions = subscriptions,
            rules = rules,
            fromTimestamp = monthStartMillis,
            toTimestamp = monthEndMillis
        )
    }

    val eventsByDay = remember(monthEvents) {
        monthEvents.groupBy { event ->
            Calendar.getInstance().apply { timeInMillis = event.dueTimestamp }.get(Calendar.DAY_OF_MONTH)
        }
    }

    val displayedEvents = remember(monthEvents, eventsByDay, selectedDayOfMonth) {
        if (selectedDayOfMonth != null) {
            eventsByDay[selectedDayOfMonth] ?: emptyList()
        } else {
            monthEvents
        }
    }

    val subByMerchant = remember(subscriptions) {
        subscriptions.associateBy { it.merchant.lowercase().trim() }
    }

    val formatter = remember {
        NumberFormat.getNumberInstance(Locale("ru", "KZ")).apply { maximumFractionDigits = 0 }
    }
    val dayFormat = remember { SimpleDateFormat("dd MMM", Locale("ru")) }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 28.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header + Month Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "КАЛЕНДАРЬ ПЛАТЕЖЕЙ",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            monthOffset--
                            selectedDayOfMonth = null
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Предыдущий месяц"
                        )
                    }
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            monthOffset++
                            selectedDayOfMonth = null
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Следующий месяц"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekday header
            val weekdays = remember { listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс") }
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Calendar Grid
            val totalCells = firstDayOffset + daysInMonth
            val rows = (totalCells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowIdx in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (colIdx in 0 until 7) {
                            val cellIndex = rowIdx * 7 + colIdx
                            val dayNum = cellIndex - firstDayOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val dayEvents = eventsByDay[dayNum].orEmpty()
                                val hasRule = dayEvents.any { it.source == RecurringEventSource.RULE }
                                val hasPredicted = dayEvents.any { it.source == RecurringEventSource.DETECTED_SUBSCRIPTION }
                                val isSelected = selectedDayOfMonth == dayNum

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                dayEvents.isNotEmpty() -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                                            }
                                        )
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(10.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable {
                                            tactile.onClick()
                                            selectedDayOfMonth = if (isSelected) null else dayNum
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (dayEvents.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        if (hasRule || hasPredicted) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (hasRule) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                                if (hasPredicted) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.tertiary)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Upcoming Agenda List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDayOfMonth != null) {
                        "Списания за $selectedDayOfMonth число (${displayedEvents.size})"
                    } else {
                        "Предстоящие в этом месяце (${displayedEvents.size})"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (selectedDayOfMonth != null) {
                    Text(
                        text = "Показать все",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { selectedDayOfMonth = null }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (displayedEvents.isEmpty()) {
                Text(
                    text = "Нет запланированных или прогнозируемых платежей.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayedEvents.take(6).forEach { event ->
                        val isPredicted = event.source == RecurringEventSource.DETECTED_SUBSCRIPTION
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isPredicted) MaterialTheme.colorScheme.tertiary
                                                else MaterialTheme.colorScheme.primary
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${dayFormat.format(Date(event.dueTimestamp))} • ${event.cycleDescription}" +
                                                if (isPredicted) " • Прогноз" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${formatter.format(event.amount)} ${event.currency}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isPredicted && onPromoteSubscription != null) {
                                        val matchingSub = subByMerchant[event.title.lowercase().trim()]
                                        if (matchingSub != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        tactile.onClick()
                                                        onPromoteSubscription(matchingSub)
                                                    }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.AddAlert,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "В календарь",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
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
            }
        }
    }
}

private data class CalendarMonthMeta(
    val startMillis: Long,
    val endMillis: Long,
    val daysInMonth: Int,
    val firstDayOffset: Int,
    val title: String
)
