package app.dapter.finance.presentation.dialogs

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DialogShape
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class QuickPreset {
    DAYS_7,
    DAYS_30,
    THIS_MONTH,
    THIS_YEAR
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomDateRangeDialog(
    initialStartMs: Long? = null,
    initialEndMs: Long? = null,
    onDismiss: () -> Unit,
    onConfirmRange: (startMs: Long, endMs: Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    val defaultStart = remember {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        cal.timeInMillis
    }

    val defaultEnd = remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        cal.timeInMillis
    }

    var startTimestamp by remember(initialStartMs) {
        mutableLongStateOf(initialStartMs ?: defaultStart)
    }

    var endTimestamp by remember(initialEndMs) {
        mutableLongStateOf(initialEndMs ?: defaultEnd)
    }

    var selectedPreset by remember {
        mutableStateOf<QuickPreset?>(
            if (initialStartMs == null && initialEndMs == null) QuickPreset.DAYS_7 else null
        )
    }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val daysCount = remember(startTimestamp, endTimestamp) {
        val diff = (endTimestamp - startTimestamp).coerceAtLeast(0)
        ((diff / (1000 * 60 * 60 * 24)) + 1).toInt().coerceAtLeast(1)
    }

    // Modal DatePicker for Start Date (precedes ExpressiveDialog in composition order)
    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = localMillisToUtcMidnight(startTimestamp)
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            shape = DialogShape,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onClick()
                        datePickerState.selectedDateMillis?.let { utcMs ->
                            val localStart = utcMidnightToLocalDay(utcMs, isEndOfDay = false)
                            startTimestamp = localStart
                            if (startTimestamp > endTimestamp) {
                                endTimestamp = utcMidnightToLocalDay(utcMs, isEndOfDay = true)
                            }
                            selectedPreset = null
                        }
                        showStartDatePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(strings.applyWord, style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        showStartDatePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(strings.cancelWord, style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                title = {
                    Text(
                        text = strings.selectStartDate,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                }
            )
        }
    }

    // Modal DatePicker for End Date (precedes ExpressiveDialog in composition order)
    if (showEndDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = localMillisToUtcMidnight(endTimestamp)
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            shape = DialogShape,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onClick()
                        datePickerState.selectedDateMillis?.let { utcMs ->
                            val localEnd = utcMidnightToLocalDay(utcMs, isEndOfDay = true)
                            endTimestamp = localEnd
                            if (endTimestamp < startTimestamp) {
                                startTimestamp = utcMidnightToLocalDay(utcMs, isEndOfDay = false)
                            }
                            selectedPreset = null
                        }
                        showEndDatePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(strings.applyWord, style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        showEndDatePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(strings.cancelWord, style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                title = {
                    Text(
                        text = strings.selectEndDate,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                }
            )
        }
    }

    if (!showStartDatePicker && !showEndDatePicker) {
        ExpressiveDialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(24.dp)
            ) {
                // Sticky Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                        text = strings.dateRangeTitle,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Interactive Date Cards: ОТ and ДО
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DateSelectionCard(
                            label = strings.dateCardFrom,
                            dateText = formatDate(startTimestamp, strings.language),
                            onClick = {
                                tactile.onClick()
                                showStartDatePicker = true
                            },
                            modifier = Modifier.weight(1f)
                        )

                        DateSelectionCard(
                            label = strings.dateCardTo,
                            dateText = formatDate(endTimestamp, strings.language),
                            onClick = {
                                tactile.onClick()
                                showEndDatePicker = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Summary Badge (solid primaryContainer)
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.formatDaysSelected(daysCount),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // Quick Presets Section
                    Text(
                        text = strings.quickPresets,
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presetList = listOf(
                            QuickPreset.DAYS_7 to strings.days7,
                            QuickPreset.DAYS_30 to strings.days30,
                            QuickPreset.THIS_MONTH to strings.thisMonth,
                            QuickPreset.THIS_YEAR to strings.thisYear
                        )
                        presetList.forEach { (preset, label) ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = {
                                    tactile.onToggle()
                                    val (start, end) = getPresetRange(preset)
                                    startTimestamp = start
                                    endTimestamp = end
                                    selectedPreset = preset
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = ChipShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Sticky Actions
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
                        Text(strings.cancelWord, style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            tactile.onSuccess()
                            onConfirmRange(startTimestamp, endTimestamp)
                            onDismiss()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.applyWord, style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateSelectionCard(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatDate(ms: Long, language: AppLanguage): String {
    val locale = when (language) {
        AppLanguage.KAZAKH -> Locale("kk", "KZ")
        AppLanguage.RUSSIAN -> Locale("ru", "RU")
        AppLanguage.ENGLISH -> Locale.ENGLISH
    }
    val sdf = SimpleDateFormat("dd MMM yyyy", locale)
    val formatted = sdf.format(Date(ms))
    return formatted.replace(".", "").split(" ").joinToString(" ") { word ->
        word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
}

private fun localMillisToUtcMidnight(localMs: Long): Long {
    val localCal = Calendar.getInstance().apply {
        timeInMillis = localMs
    }
    val year = localCal.get(Calendar.YEAR)
    val month = localCal.get(Calendar.MONTH)
    val day = localCal.get(Calendar.DAY_OF_MONTH)

    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
    }
    return utcCal.timeInMillis
}

private fun utcMidnightToLocalDay(utcMs: Long, isEndOfDay: Boolean): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMs
    }
    val year = utcCal.get(Calendar.YEAR)
    val month = utcCal.get(Calendar.MONTH)
    val day = utcCal.get(Calendar.DAY_OF_MONTH)

    val localCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        if (isEndOfDay) {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        } else {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    return localCal.timeInMillis
}

private fun getPresetRange(preset: QuickPreset): Pair<Long, Long> {
    val now = System.currentTimeMillis()
    val endCal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    val startCal = Calendar.getInstance().apply {
        timeInMillis = now
        when (preset) {
            QuickPreset.DAYS_7 -> {
                add(Calendar.DAY_OF_YEAR, -6)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            QuickPreset.DAYS_30 -> {
                add(Calendar.DAY_OF_YEAR, -29)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            QuickPreset.THIS_MONTH -> {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            QuickPreset.THIS_YEAR -> {
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
    }
    return Pair(startCal.timeInMillis, endCal.timeInMillis)
}
