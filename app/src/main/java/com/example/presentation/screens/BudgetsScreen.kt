package com.example.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.DailyAllowanceCalculator
import com.example.domain.model.DailyAllowanceSummary
import com.example.domain.model.Goal
import com.example.domain.model.PaceStatus
import com.example.domain.model.RecurringRule
import com.example.presentation.components.AnimatedCurrencyText
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.M3ButtonGroupItem
import com.example.presentation.components.M3ExpressiveConnectedButtonGroup
import com.example.presentation.components.formatKzt
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.expenseColor
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.incomeColor
import com.example.presentation.components.UqypPageHeader
import com.example.presentation.localization.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import androidx.compose.material.icons.filled.AcUnit

enum class BudgetSectionTab {
    GOALS,
    BUDGETS,
    COOLDOWN
}

private fun getGoalIcon(iconName: String): ImageVector {
    return when (iconName) {
        "flight" -> Icons.Default.Flight
        "directions_car" -> Icons.Default.DirectionsCar
        "home" -> Icons.Default.Home
        "phone_iphone" -> Icons.Default.PhoneIphone
        "laptop" -> Icons.Default.Laptop
        "school" -> Icons.Default.School
        "paid" -> Icons.Default.Paid
        else -> Icons.Default.Savings
    }
}

private fun parseGoalColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF00A887)
    }
}

@Composable
fun BudgetsScreen(
    state: MainUiState,
    onAddBudgetClick: () -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onAddRecurringClick: () -> Unit,
    onExecuteRecurring: (RecurringRule) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onAddGoalClick: () -> Unit = {},
    onContributeGoalClick: (Goal) -> Unit = {},
    onEditGoalClick: (Goal) -> Unit = {},
    onDeleteGoal: (Long) -> Unit = {},
    onAddImpulseClick: () -> Unit = {},
    onImpulseSaved: (com.example.domain.model.ImpulseCooldown) -> Unit = {},
    onImpulsePurchased: (com.example.domain.model.ImpulseCooldown) -> Unit = {},
    onPromoteSubscription: (com.example.domain.heuristics.DetectedSubscription) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    var currentSection by remember { mutableStateOf(BudgetSectionTab.GOALS) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            UqypPageHeader(
                title = strings.navBudgets,
                subtitle = strings.appName
            )
        }

        // Section Switcher
        item {
            val sectionItems = listOf(
                M3ButtonGroupItem(
                    value = BudgetSectionTab.GOALS,
                    label = "${strings.tabGoals} (${state.goals.size})",
                    icon = Icons.Default.Savings,
                    testTag = "budgets_tab_goals"
                ),
                M3ButtonGroupItem(
                    value = BudgetSectionTab.BUDGETS,
                    label = strings.tabLimits,
                    icon = Icons.Default.Autorenew,
                    testTag = "budgets_tab_budgets"
                ),
                M3ButtonGroupItem(
                    value = BudgetSectionTab.COOLDOWN,
                    label = "Остывание (${state.impulseCooldowns.count { it.status == com.example.domain.model.ImpulseCooldownStatus.PENDING }})",
                    icon = Icons.Default.AcUnit,
                    testTag = "budgets_tab_cooldown"
                )
            )
            M3ExpressiveConnectedButtonGroup(
                items = sectionItems,
                selectedValue = currentSection,
                onValueSelected = {
                    tactile.onClick()
                    currentSection = it
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (currentSection == BudgetSectionTab.GOALS) {
            // Smart Goals Header Banner
            item {
                val totalTarget = state.goals.sumOf { it.targetAmount }
                val totalCurrent = state.goals.sumOf { it.currentAmount }
                val overallProgress = if (totalTarget > 0) (totalCurrent / totalTarget).toFloat().coerceIn(0f, 1f) else 0f

                BentoCard(
                    cornerSize = 30.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.goalsSectionHeader,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (totalTarget > 0) "${strings.accumulated}: ${formatKzt(totalCurrent)} ${strings.ofWord} ${formatKzt(totalTarget)}"
                                    else strings.goalsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onAddGoalClick()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("add_goal_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = strings.newGoal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.newGoal,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }

                        if (state.goals.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            LinearProgressIndicator(
                                progress = { overallProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = MaterialTheme.incomeColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // Goals list or empty state
            if (state.goals.isEmpty()) {
                item {
                    BentoCard(
                        cornerSize = 26.dp,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = strings.noGoalsTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.noGoalsDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    tactile.onClick()
                                    onAddGoalClick()
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("empty_create_goal_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.createFirstGoal)
                            }
                        }
                    }
                }
            } else {
                items(
                    items = state.goals,
                    key = { it.id },
                    contentType = { "goal_card" }
                ) { goal ->
                    val goalColor = parseGoalColor(goal.colorHex)
                    val goalIcon = getGoalIcon(goal.iconName)

                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 26.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(goalColor.copy(alpha = 0.16f))
                                            .border(1.dp, goalColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = goalIcon,
                                            contentDescription = goal.title,
                                            tint = goalColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = goal.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val daysLeftText = goal.deadlineMillis?.let { dl ->
                                            val days = ((dl - System.currentTimeMillis()) / (1000 * 60 * 60 * 24)).coerceAtLeast(0)
                                            "До дедлайна: $days дн."
                                        } ?: "Бессрочная цель"
                                        Text(
                                            text = daysLeftText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Percentage badge or checkmark
                                if (goal.isCompleted || goal.progress >= 1f) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.incomeColor.copy(alpha = 0.16f),
                                        contentColor = MaterialTheme.incomeColor
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.completed, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = goalColor.copy(alpha = 0.15f),
                                        contentColor = goalColor
                                    ) {
                                        Text(
                                            text = "${goal.percentage}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Progress Bar
                            LinearProgressIndicator(
                                progress = { goal.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = goalColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Amounts row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatKzt(goal.currentAmount)} / ${formatKzt(goal.targetAmount)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${strings.leftWord}: ${formatKzt(goal.remainingAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        tactile.onClick()
                                        onContributeGoalClick(goal)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = goalColor,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("goal_contribute_btn_${goal.id}")
                                ) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("+ ${strings.contribute}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            tactile.onClick()
                                            onEditGoalClick(goal)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = strings.editWord,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            tactile.onDelete()
                                            onDeleteGoal(goal.id)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.deleteWord,
                                            tint = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Daily Allowance Hero Banner
            val summary = state.dailyAllowanceSummary
            if (summary.activeLimitBudgetsCount > 0 || state.budgets.isNotEmpty()) {
                item {
                    DailyAllowanceBannerCard(summary = summary)
                }
            }

            // Existing Smart Roll-over Budgets
            item {
                // Smart Budget Header Banner
                BentoCard(
                    cornerSize = 30.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.limitsSectionHeader,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = strings.limitsSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }

                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onAddBudgetClick()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("add_budget_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = strings.newBudget,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.newBudget,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Budget Items List
            if (state.budgets.isEmpty()) {
                item {
                    BentoCard(cornerSize = 24.dp, modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.noBudgetsDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val cal = Calendar.getInstance()
                val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
                val totalDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

                items(
                    items = state.budgets,
                    key = { it.id },
                    contentType = { "budget_card" }
                ) { budget ->
                    val primaryCategory = categoryMap[budget.effectiveCategoryIds.firstOrNull() ?: budget.categoryId]
                    val catColor = CategoryVisualRegistry.getColor(primaryCategory?.colorHex)
                    val catIcon = CategoryVisualRegistry.getIcon(primaryCategory?.iconName)
                    val spent = state.spentForBudget(budget)
                    val paceInfo = remember(budget, spent, dayOfMonth, totalDaysInMonth) {
                        DailyAllowanceCalculator.calculateBudgetPace(
                            budget = budget,
                            spentAmount = spent,
                            dayOfMonth = dayOfMonth,
                            totalDaysInMonth = totalDaysInMonth
                        )
                    }
                    val totalAllowance = budget.amountLimit + budget.rolloverAmount
                    val progress = paceInfo.actualProgress.coerceIn(0f, 1f)
                    val isOverspent = spent > totalAllowance && budget.budgetType == BudgetType.LIMIT
                    val remaining = totalAllowance - spent

                    val displayTitle = budget.title.ifBlank {
                        budget.effectiveCategoryIds
                            .mapNotNull { categoryMap[it] }
                            .joinToString(", ") { strings.localizeCategory(it.name) }
                            .ifBlank { "Category #${budget.categoryId}" }
                    }

                    val typeColor = when (budget.budgetType) {
                        BudgetType.LIMIT -> catColor
                        BudgetType.TARGET -> IncomeEmerald
                        BudgetType.EXPECTED -> MaterialTheme.colorScheme.tertiary
                    }

                    val statusColor = when (paceInfo.status) {
                        PaceStatus.ON_TRACK, PaceStatus.TARGET_MET -> IncomeEmerald
                        PaceStatus.WARNING, PaceStatus.TARGET_BEHIND -> Color(0xFFFFA000)
                        PaceStatus.OVER_PACE, PaceStatus.EXCEEDED -> ExpenseRose
                    }

                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 26.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(typeColor.copy(alpha = 0.16f))
                                            .border(1.dp, typeColor.copy(alpha = 0.32f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = displayTitle,
                                            tint = typeColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = typeColor.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = strings.budgetTypeName(budget.budgetType),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = typeColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = statusColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = strings.paceStatusLabel(paceInfo.status),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (budget.rolloverAmount > 0) {
                                            Text(
                                                text = "+${formatKzt(budget.rolloverAmount)} rolled over",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.incomeColor
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        tactile.onDelete()
                                        onDeleteBudget(budget.id)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.deleteWord,
                                        tint = MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Progress Bar with vertical Today pace marker for LIMIT budgets
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = if (isOverspent) MaterialTheme.expenseColor else typeColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                                if (budget.budgetType == BudgetType.LIMIT) {
                                    val markerColor = MaterialTheme.colorScheme.onSurface
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val x = size.width * paceInfo.expectedProgress.coerceIn(0.02f, 0.98f)
                                        drawLine(
                                            color = markerColor.copy(alpha = 0.85f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 2.5.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatKzt(spent)} / ${formatKzt(totalAllowance)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isOverspent) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurface
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (isOverspent) "${strings.overspentWord}: ${formatKzt(-remaining)}"
                                        else "${formatKzt(remaining.coerceAtLeast(0.0))} ${strings.leftWord}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            color = if (isOverspent) MaterialTheme.expenseColor else MaterialTheme.incomeColor
                                        )
                                    )
                                    if (budget.budgetType == BudgetType.LIMIT && paceInfo.remainingAmount > 0) {
                                        Text(
                                            text = "${formatKzt(paceInfo.dailyAllowance)}${strings.perDayUnit}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recurring Rules Section
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recurringPayments,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        onClick = {
                            tactile.onClick()
                            onAddRecurringClick()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.newRecurring,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.newRecurring,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                val leakReport = remember(state.transactions, state.categories) {
                    com.example.domain.heuristics.LeakHunterEngine.analyze(state.transactions) { catId ->
                        state.categories.find { it.id == catId }?.name ?: "Прочее"
                    }
                }
                com.example.presentation.components.RecurringCalendarCard(
                    subscriptions = leakReport.subscriptions,
                    rules = state.recurringRules,
                    onPromoteSubscription = onPromoteSubscription
                )
            }

            if (state.recurringRules.isEmpty()) {
                item {
                    BentoCard(cornerSize = 24.dp, modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.recurringSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = state.recurringRules,
                    key = { it.id },
                    contentType = { "recurring_card" }
                ) { rule ->
                    val cat = categoryMap[rule.categoryId]
                    val acc = accountMap[rule.accountId]

                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 22.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Autorenew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = rule.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = rule.frequency.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${strings.deadline}: ${dateFormat.format(Date(rule.nextDueDate))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatKzt(rule.amount),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        onClick = {
                                            tactile.onSuccess()
                                            onExecuteRecurring(rule)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Text(
                                            text = strings.executeNow,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            tactile.onDelete()
                                            onDeleteRecurring(rule.id)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.deleteWord,
                                            tint = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (currentSection == BudgetSectionTab.COOLDOWN) {
            item {
                com.example.presentation.components.ImpulseCooldownSection(
                    items = state.impulseCooldowns,
                    totalSavedMoney = state.userProfile.totalImpulseSaved,
                    currency = "₸",
                    onAddItemClick = onAddImpulseClick,
                    onItemSaved = onImpulseSaved,
                    onItemPurchased = onImpulsePurchased
                )
            }
        }
    }
}

@Composable
fun DailyAllowanceBannerCard(
    summary: DailyAllowanceSummary,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isHealthy = summary.remainingBudget >= 0.0
    val accent = if (isHealthy) IncomeEmerald else ExpenseRose

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 26.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        borderColor = accent.copy(alpha = 0.28f),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.dailyAllowanceTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = accent
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = strings.daysLeftInMonth(summary.remainingDaysInMonth),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = strings.dailyAllowanceSafePrefix(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            AnimatedCurrencyText(
                amount = summary.dailyAllowance,
                suffix = strings.perDayUnit,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                ),
                color = if (isHealthy) MaterialTheme.colorScheme.onSurface else ExpenseRose
            )

            if (summary.totalLimitBudget > 0.0) {
                Spacer(modifier = Modifier.height(8.dp))
                val progress = (summary.totalSpentOnLimits / summary.totalLimitBudget).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatKzt(summary.totalSpentOnLimits)} / ${formatKzt(summary.totalLimitBudget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${strings.leftWord}: ${formatKzt(summary.remainingBudget)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent
                    )
                }
            }
        }
    }
}
