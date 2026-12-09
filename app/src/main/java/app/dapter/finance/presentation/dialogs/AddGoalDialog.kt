package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.OnPrimaryLight
import app.dapter.finance.ui.theme.OnSurfaceLight
import java.util.Calendar

private val GOAL_ICONS = listOf(
    "savings" to Icons.Default.Savings,
    "flight" to Icons.Default.Flight,
    "directions_car" to Icons.Default.DirectionsCar,
    "home" to Icons.Default.Home,
    "phone_iphone" to Icons.Default.PhoneIphone,
    "laptop" to Icons.Default.Laptop,
    "school" to Icons.Default.School,
    "paid" to Icons.Default.Paid
)

private val GOAL_COLORS = listOf(
    "#00A887", // Teal
    "#F57C00", // Orange
    "#0288D1", // Blue
    "#E91E63", // Pink
    "#7B1FA2", // Purple
    "#2E7D32", // Green
    "#FBC02D"  // Gold
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGoalDialog(
    initialGoal: Goal? = null,
    onDismiss: () -> Unit,
    onConfirm: (Goal) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var title by remember { mutableStateOf(initialGoal?.title ?: "") }
    var targetAmountText by remember {
        mutableStateOf(if (initialGoal != null && initialGoal.targetAmount > 0) initialGoal.targetAmount.toLong().toString() else "")
    }
    var selectedColor by remember { mutableStateOf(initialGoal?.colorHex ?: "#00A887") }
    var selectedIcon by remember { mutableStateOf(initialGoal?.iconName ?: "savings") }
    var selectedMonthsDuration by remember { mutableStateOf<Int?>(null) }

    val quickTitles = listOf("Подушка безопасности", "Отпуск", "iPhone", "Автомобиль", "Ремонт", "Инвестиции")

    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Text(
                text = if (initialGoal == null) "Новая цель / Копилка" else "Редактировать цель",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Title Field
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название цели") },
                    placeholder = { Text("Например, Отпуск в Анталье") },
                    singleLine = true,
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_dialog_title_field")
                )

                // Quick suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickTitles.forEach { qTitle ->
                        FilterChip(
                            selected = title == qTitle,
                            onClick = {
                                tactile.onClick()
                                title = qTitle
                                when (qTitle) {
                                    "Подушка безопасности" -> { selectedIcon = "savings"; selectedColor = "#00A887" }
                                    "Отпуск" -> { selectedIcon = "flight"; selectedColor = "#0288D1" }
                                    "iPhone" -> { selectedIcon = "phone_iphone"; selectedColor = "#7B1FA2" }
                                    "Автомобиль" -> { selectedIcon = "directions_car"; selectedColor = "#F57C00" }
                                    "Ремонт" -> { selectedIcon = "home"; selectedColor = "#E91E63" }
                                    "Инвестиции" -> { selectedIcon = "paid"; selectedColor = "#2E7D32" }
                                }
                            },
                            label = {
                                Text(
                                    text = qTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Target Amount Field
                OutlinedTextField(
                    value = targetAmountText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() || it == '.' }) {
                            targetAmountText = input
                        }
                    },
                    label = { Text("Целевая сумма (₸)") },
                    placeholder = { Text("500000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_dialog_target_field")
                )

                // Duration / Deadline Quick Chips
                Column {
                    Text(
                        text = "Срок накопления:",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(3 to "3 месяца", 6 to "6 месяцев", 12 to "1 год", 24 to "2 года").forEach { (months, label) ->
                            FilterChip(
                                selected = selectedMonthsDuration == months,
                                onClick = {
                                    tactile.onClick()
                                    selectedMonthsDuration = if (selectedMonthsDuration == months) null else months
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                shape = ChipShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // Icon Picker
                Column {
                    Text(
                        text = "Иконка:",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GOAL_ICONS.forEach { (iconKey, vector) ->
                            val isSelected = selectedIcon == iconKey
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        tactile.onClick()
                                        selectedIcon = iconKey
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = vector,
                                    contentDescription = iconKey,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Color Picker
                Column {
                    Text(
                        text = "Цвет:",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GOAL_COLORS.forEach { hex ->
                            val parsedColor = try {
                                Color(android.graphics.Color.parseColor(hex))
                            } catch (_: Exception) {
                                Color(0xFF00A887)
                            }
                            val isSelected = selectedColor.equals(hex, ignoreCase = true)
                            val checkTint = if (parsedColor.luminance() > 0.4f) OnSurfaceLight else OnPrimaryLight
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        tactile.onClick()
                                        selectedColor = hex
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(parsedColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = checkTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val amount = targetAmountText.toDoubleOrNull() ?: 0.0
            val isValid = title.isNotBlank() && amount > 0.0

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
                    Text("Отмена", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        if (isValid) {
                            tactile.onSuccess()
                            val deadline = selectedMonthsDuration?.let { months ->
                                val cal = Calendar.getInstance()
                                cal.add(Calendar.MONTH, months)
                                cal.timeInMillis
                            } ?: initialGoal?.deadlineMillis

                            val goal = (initialGoal ?: Goal(
                                title = title.trim(),
                                targetAmount = amount,
                                currency = "KZT"
                            )).copy(
                                title = title.trim(),
                                targetAmount = amount,
                                deadlineMillis = deadline,
                                colorHex = selectedColor,
                                iconName = selectedIcon
                            )
                            onConfirm(goal)
                        }
                    },
                    enabled = isValid,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("goal_dialog_save_btn")
                ) {
                    Text(
                        text = if (initialGoal == null) "Создать цель" else "Сохранить",
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        }
    }
}
