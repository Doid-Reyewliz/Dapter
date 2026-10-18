package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.localization.LocalAppStrings
import java.util.Calendar

data class CalendarDayItem(
    val dayOfWeek: String, // "Дс", "Сс", ...
    val dayOfMonth: Int,   // 15, 16, ...
    val timeMillis: Long,  // Start of day
    val hasTransactions: Boolean = false,
    val isToday: Boolean = false
)

/**
 * Material 3 Expressive Week Calendar Strip.
 * Inspired by modern Google Material 3 Expressive UI (Image 1, 4).
 *
 * Features:
 * - Dynamic week date strip with squircle day capsules
 * - Transaction dot indicator
 * - Bouncy animated active day selection
 * - Month pill badge with dropdown indicator
 * - Quick range preset capsules (Бүгін, Осы апта, Осы ай, Барлығы)
 */
@Composable
fun M3ExpressiveCalendarStrip(
    transactions: List<Transaction>,
    selectedDateMillis: Long?,
    onDateSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFullCalendar: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    var weekOffset by remember { mutableIntStateOf(0) } // 0 = current week, -1 = last week, etc.

    // Compute the 7 days of the currently focused week
    val (days, monthTitle) = remember(weekOffset, transactions, strings.language) {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            add(Calendar.WEEK_OF_YEAR, weekOffset)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val todayCal = Calendar.getInstance()
        val txTimestamps = transactions.map { it.timestamp }

        val list = mutableListOf<CalendarDayItem>()
        for (i in 0..6) {
            val dayStart = cal.timeInMillis
            val dayEnd = dayStart + 86400000L - 1L

            val isToday = (cal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                    cal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR))

            val hasTx = txTimestamps.any { it in dayStart..dayEnd }
            val dayOfWeekLabel = strings.daysOfWeekShort.getOrElse(i) { "" }

            list.add(
                CalendarDayItem(
                    dayOfWeek = dayOfWeekLabel,
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    timeMillis = dayStart,
                    hasTransactions = hasTx,
                    isToday = isToday
                )
            )
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        // Reset cal to week start to get month name
        cal.add(Calendar.DAY_OF_MONTH, -7)
        val monthName = strings.monthsFull.getOrElse(cal.get(Calendar.MONTH)) { "" }
        val year = cal.get(Calendar.YEAR)
        val title = "$monthName $year"

        Pair(list, title)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainer
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Top Bar: Month Dropdown Pill + Week Navigator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Month Dropdown Pill (Image 4 "Tokyo ✏️" capsule style)
                Surface(
                    onClick = {
                        tactile.onClick()
                        onOpenFullCalendar?.invoke()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = primaryColor
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = onSurfaceVariant
                        )
                    }
                }

                // Prev / Next Week Chevrons
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            weekOffset--
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous week",
                            tint = onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (weekOffset != 0) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                weekOffset = 0
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = primaryColor.copy(alpha = 0.15f),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = strings.today,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                color = primaryColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            weekOffset++
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next week",
                            tint = onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 7 Days Capsule Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                days.forEach { item ->
                    val isSelected = selectedDateMillis?.let { sel ->
                        sel in item.timeMillis..(item.timeMillis + 86400000L - 1L)
                    } ?: false

                    val capsuleBg by animateColorAsState(
                        targetValue = if (isSelected) primaryColor else Color.Transparent,
                        label = "cal_day_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else onSurface,
                        label = "cal_day_text"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(capsuleBg)
                            .clickable {
                                tactile.onClick()
                                if (isSelected) {
                                    onDateSelected(null) // Unselect / reset
                                } else {
                                    onDateSelected(item.timeMillis)
                                }
                            }
                            .padding(vertical = 8.dp)
                    ) {
                        // Day of week letter (Дс, Сс, ...)
                        Text(
                            text = item.dayOfWeek,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (isSelected) contentColor else onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Day number (15, 16, ...)
                        Text(
                            text = item.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isSelected || item.isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = contentColor
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Activity dot indicator
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> contentColor
                                        item.hasTransactions -> primaryColor
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}
