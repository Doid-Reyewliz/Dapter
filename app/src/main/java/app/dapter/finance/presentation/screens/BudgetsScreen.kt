package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.heuristics.DetectedSubscription
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.BudgetPaceCalculator
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.ImpulseCooldownStatus
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.presentation.components.BudgetAnimatedGradientMeshCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.presentation.components.M3LinearWavyProgressIndicator
import app.dapter.finance.presentation.components.MaterialMotionTokens
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.SettledCheckBadge
import app.dapter.finance.presentation.components.SubscriptionCalendarSection
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.navigation.LocalNavAnimatedVisibilityScope
import app.dapter.finance.presentation.navigation.LocalSharedTransitionScope
import app.dapter.finance.presentation.navigation.navigationTransitionInputBlocker
import app.dapter.finance.presentation.viewmodel.BudgetsTabState
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.toBudgetsTabState
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class BudgetSectionTab {
    GOALS,
    BUDGETS,
    INSTALLMENTS,
    CALENDAR,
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

private fun formatNumberOnly(amount: Double): String {
    return formatKzt(amount).replace("₸", "").trim()
}

@OptIn(ExperimentalSharedTransitionApi::class)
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
    onImpulseSaved: (app.dapter.finance.domain.model.ImpulseCooldown) -> Unit = {},
    onImpulsePurchased: (app.dapter.finance.domain.model.ImpulseCooldown) -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onScheduleOnDayClick: (Int) -> Unit = { onAddRecurringClick() },
    onAddDetectedSubscription: (DetectedSubscription) -> Unit = {},
    onOpenDebtsClick: (() -> Unit)? = null,
    onAddInstallmentClick: () -> Unit = {},
    onRecordInstallmentPayment: (Long) -> Unit = {},
    onDeleteInstallment: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabState = remember(state) { state.toBudgetsTabState() }
    BudgetsScreen(
        state = tabState,
        onAddBudgetClick = onAddBudgetClick,
        onDeleteBudget = onDeleteBudget,
        onAddRecurringClick = onAddRecurringClick,
        onExecuteRecurring = onExecuteRecurring,
        onDeleteRecurring = onDeleteRecurring,
        onAddGoalClick = onAddGoalClick,
        onContributeGoalClick = onContributeGoalClick,
        onEditGoalClick = onEditGoalClick,
        onDeleteGoal = onDeleteGoal,
        onAddImpulseClick = onAddImpulseClick,
        onImpulseSaved = onImpulseSaved,
        onImpulsePurchased = onImpulsePurchased,
        onProfileAvatarClick = onProfileAvatarClick,
        onScheduleOnDayClick = onScheduleOnDayClick,
        onAddDetectedSubscription = onAddDetectedSubscription,
        onOpenDebtsClick = onOpenDebtsClick,
        onAddInstallmentClick = onAddInstallmentClick,
        onRecordInstallmentPayment = onRecordInstallmentPayment,
        onDeleteInstallment = onDeleteInstallment,
        modifier = modifier
    )
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    state: BudgetsTabState,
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
    onImpulseSaved: (app.dapter.finance.domain.model.ImpulseCooldown) -> Unit = {},
    onImpulsePurchased: (app.dapter.finance.domain.model.ImpulseCooldown) -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onScheduleOnDayClick: (Int) -> Unit = { onAddRecurringClick() },
    onAddDetectedSubscription: (DetectedSubscription) -> Unit = {},
    onOpenDebtsClick: (() -> Unit)? = null,
    onAddInstallmentClick: () -> Unit = {},
    onRecordInstallmentPayment: (Long) -> Unit = {},
    onDeleteInstallment: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val dateFormat = remember(strings.language) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag(strings.language.code))
    }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var currentSection by remember { mutableStateOf(BudgetSectionTab.GOALS) }
    var expandedBudgetId by remember { mutableStateOf<Long?>(null) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val (currentDayOfMonth, daysInMonth) = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.DAY_OF_MONTH) to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val overPaceAlerts = remember(state.budgets, state.categorySpendingMap, categoryMap, currentDayOfMonth, daysInMonth, strings.language) {
        state.budgets.mapNotNull { budget ->
            val spent = state.categorySpendingMap[budget.categoryId] ?: 0.0
            val totalAllowance = budget.amountLimit + budget.rolloverAmount
            val pace = BudgetPaceCalculator.calculate(
                spent = spent,
                limit = totalAllowance,
                currentDayOfMonth = currentDayOfMonth,
                daysInMonth = daysInMonth
            )
            if (spent > totalAllowance || pace.isOverPace) {
                val catName = strings.localizeCategory(categoryMap[budget.categoryId]?.name ?: "#${budget.categoryId}")
                Triple(catName, spent, totalAllowance)
            } else null
        }
    }
    val upcomingBills = remember(state.recurringRules) {
        val nowMs = System.currentTimeMillis()
        val sevenDaysMs = 7L * 86_400_000L
        state.recurringRules.filter { it.nextDueDate in nowMs..(nowMs + sevenDaysMs) }
    }
    val expiredCooldowns = remember(state.impulseCooldowns) {
        state.impulseCooldowns.filter { it.status == ImpulseCooldownStatus.PENDING && it.isExpired }
    }
    val subcategorySubscriptions = remember(state.transactions, state.subcategories) {
        SubscriptionCalendarEngine.extractSubscriptionsFromSubcategory(
            transactions = state.transactions,
            subcategories = state.subcategories
        )
    }
    val totalAlertCount = overPaceAlerts.size + upcomingBills.size + subcategorySubscriptions.size + expiredCooldowns.size

    if (showNotificationsDialog) {
        ExpressiveDialog(
            onDismissRequest = { showNotificationsDialog = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Бюджет хабарламалары"
                        AppLanguage.RUSSIAN -> "Уведомления бюджета"
                        AppLanguage.ENGLISH -> "Budget Alerts"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (totalAlertCount == 0) {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.incomeColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Барлығы бақылауда — артық шығындар мен шұғыл төлемдер жоқ."
                                    AppLanguage.RUSSIAN -> "Всё под контролем — перерасходов и срочных списаний нет."
                                    AppLanguage.ENGLISH -> "All clear — no over-pace budgets, urgent bills, or expired holds."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    if (overPaceAlerts.isNotEmpty()) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                currentSection = BudgetSectionTab.BUDGETS
                                showNotificationsDialog = false
                            },
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Лимиттен асқан немесе қарқыны жоғары (${overPaceAlerts.size})"
                                            AppLanguage.RUSSIAN -> "Превышение темпа или лимита (${overPaceAlerts.size})"
                                            AppLanguage.ENGLISH -> "Over-pace or overspent budgets (${overPaceAlerts.size})"
                                        },
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    val preview = overPaceAlerts.take(2).joinToString(", ") { (name, spent, limit) ->
                                        "$name (${formatKzt(spent)} / ${formatKzt(limit)})"
                                    }
                                    Text(
                                        text = preview,
                                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val upcomingCount = upcomingBills.size + subcategorySubscriptions.size
                    if (upcomingCount > 0) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                currentSection = BudgetSectionTab.CALENDAR
                                showNotificationsDialog = false
                            },
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Алдағы төлемдер мен жазылымдар ($upcomingCount)"
                                            AppLanguage.RUSSIAN -> "Ближайшие платежи и подписки ($upcomingCount)"
                                            AppLanguage.ENGLISH -> "Upcoming bills & subscriptions ($upcomingCount)"
                                        },
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    val firstBill = upcomingBills.firstOrNull()?.let { "${it.title} • ${formatKzt(it.amount)}" }
                                        ?: subcategorySubscriptions.firstOrNull()?.let { "${it.merchant} • ${formatKzt(it.averageAmount)}" }
                                        ?: ""
                                    if (firstBill.isNotBlank()) {
                                        Text(
                                            text = firstBill,
                                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (expiredCooldowns.isNotEmpty()) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                currentSection = BudgetSectionTab.COOLDOWN
                                showNotificationsDialog = false
                            },
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AcUnit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Шешімге дайын тілектер (${expiredCooldowns.size})"
                                            AppLanguage.RUSSIAN -> "Желания готовы к решению (${expiredCooldowns.size})"
                                            AppLanguage.ENGLISH -> "Ready-to-resolve wishes (${expiredCooldowns.size})"
                                        },
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = expiredCooldowns.take(2).joinToString(", ") { it.title },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showNotificationsDialog = false },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.close,
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }

    val showGoals = currentSection == BudgetSectionTab.GOALS
    // By default when Piggy Bank & Goals is active, show all sections in a single vertical scrollable LazyColumn
    // or filter to specific section when another pill is selected.
    val showBudgetsAndRecurring = currentSection == BudgetSectionTab.GOALS || currentSection == BudgetSectionTab.BUDGETS
    val showInstallments = currentSection == BudgetSectionTab.GOALS || currentSection == BudgetSectionTab.INSTALLMENTS
    val showCalendar = currentSection == BudgetSectionTab.GOALS || currentSection == BudgetSectionTab.BUDGETS || currentSection == BudgetSectionTab.CALENDAR
    val showCooldown = currentSection == BudgetSectionTab.GOALS || currentSection == BudgetSectionTab.COOLDOWN

    val itemFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val itemPlacementSpec = ExpressiveMotionTokens.defaultSpatial<IntOffset>()
    val expandFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val expandScaleSpec = ExpressiveMotionTokens.defaultSpatial<Float>()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 110.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Header: M3 Expressive Medium Two-Row Header (eyebrow + actions on row 1, full-width title below so it never truncates)
        item(key = "budgets_top_header", contentType = "top_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "DAPTER ҚАРЖЫ"
                            AppLanguage.RUSSIAN -> "DAPTER ФИНАНСЫ"
                            AppLanguage.ENGLISH -> "DAPTER FINANCE"
                        },
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                tactile.onClick()
                                showNotificationsDialog = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("budgets_notifications_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsNone,
                                    contentDescription = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Хабарламалар"
                                        AppLanguage.RUSSIAN -> "Уведомления"
                                        AppLanguage.ENGLISH -> "Notifications"
                                    },
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                                if (totalAlertCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                }
                            }
                        }
                        app.dapter.finance.presentation.components.AiChatHeaderButton(
                            tab = app.dapter.finance.presentation.viewmodel.NavTab.BUDGETS,
                            size = 40.dp
                        )
                        ProfileAvatarButton(
                            userProfile = state.userProfile,
                            onClick = onProfileAvatarClick,
                            size = 40.dp
                        )
                    }
                }
                Text(
                    text = strings.navBudgets,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Compact 1-row Horizontal Section Pills (M3 1.5.0 FilledTonalToggleButton)
        item(key = "budgets_section_pills", contentType = "section_pills") {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "tab_goals", contentType = "section_pill") {
                    SectionFilterPill(
                        label = strings.tabGoals,
                        icon = Icons.Default.Check,
                        selected = currentSection == BudgetSectionTab.GOALS,
                        onClick = {
                            tactile.onClick()
                            currentSection = BudgetSectionTab.GOALS
                        },
                        testTag = "budgets_tab_goals"
                    )
                }
                item(key = "tab_budgets", contentType = "section_pill") {
                    SectionFilterPill(
                        label = strings.tabLimits,
                        icon = Icons.Default.SwapHoriz,
                        selected = currentSection == BudgetSectionTab.BUDGETS,
                        onClick = {
                            tactile.onClick()
                            currentSection = BudgetSectionTab.BUDGETS
                        },
                        testTag = "budgets_tab_budgets"
                    )
                }
                item(key = "tab_installments", contentType = "section_pill") {
                    val activeBnplCount = remember(state.installments) { state.installments.count { !it.isClosed } }
                    val baseLabel = when (strings.language) {
                        AppLanguage.KAZAKH -> "Бөліп төлеу"
                        AppLanguage.RUSSIAN -> "Рассрочки"
                        AppLanguage.ENGLISH -> "Installments"
                    }
                    SectionFilterPill(
                        label = if (activeBnplCount > 0) "$baseLabel ($activeBnplCount)" else baseLabel,
                        icon = Icons.Default.CreditCard,
                        selected = currentSection == BudgetSectionTab.INSTALLMENTS,
                        onClick = {
                            tactile.onClick()
                            currentSection = BudgetSectionTab.INSTALLMENTS
                        },
                        testTag = "budgets_tab_installments"
                    )
                }
                item(key = "tab_calendar", contentType = "section_pill") {
                    SectionFilterPill(
                        label = when (strings.language) {
                            AppLanguage.KAZAKH -> "Күнтізбе және Радар"
                            AppLanguage.RUSSIAN -> "Календарь и Радар"
                            AppLanguage.ENGLISH -> "Calendar & Radar"
                        },
                        icon = Icons.Default.CalendarMonth,
                        selected = currentSection == BudgetSectionTab.CALENDAR,
                        onClick = {
                            tactile.onClick()
                            currentSection = BudgetSectionTab.CALENDAR
                        },
                        testTag = "budgets_tab_calendar"
                    )
                }
                item(key = "tab_cooldown", contentType = "section_pill") {
                    SectionFilterPill(
                        label = when (strings.language) {
                            AppLanguage.KAZAKH -> "Суыту тізімі"
                            AppLanguage.RUSSIAN -> "Остывание"
                            AppLanguage.ENGLISH -> "Cooling-off"
                        },
                        icon = Icons.Default.AcUnit,
                        selected = currentSection == BudgetSectionTab.COOLDOWN,
                        onClick = {
                            tactile.onClick()
                            currentSection = BudgetSectionTab.COOLDOWN
                        },
                        testTag = "budgets_tab_cooldown"
                    )
                }
                if (onOpenDebtsClick != null) {
                    item(key = "tab_debts", contentType = "section_pill") {
                        val activeDebtsCount = remember(state.debts) { state.debts.count { !it.isSettled } }
                        val baseLabel = when (strings.language) {
                            AppLanguage.KAZAKH -> "Қарыздар"
                            AppLanguage.RUSSIAN -> "Долги"
                            AppLanguage.ENGLISH -> "Debts"
                        }
                        SectionFilterPill(
                            label = if (activeDebtsCount > 0) "$baseLabel ($activeDebtsCount)" else baseLabel,
                            icon = Icons.Default.Handshake,
                            selected = false,
                            onClick = {
                                tactile.onClick()
                                onOpenDebtsClick()
                            },
                            testTag = "budgets_tab_debts"
                        )
                    }
                }
            }
        }

        // ====================================================================
        // SECTION 1: FINANCIAL GOALS & PIGGY BANK
        // ====================================================================
        if (showGoals) {
            item(key = "budgets_goals_hero", contentType = "goals_hero") {
                val totalTarget = state.totalGoalsTarget
                val totalCurrent = state.totalGoalsCurrent
                val overallProgress = state.overallGoalsProgress
                val overallPercent = (overallProgress * 100).toInt()

                BudgetAnimatedGradientMeshCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.goalsSectionHeader,
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = buildAnnotatedString {
                                        append("${strings.accumulated}: ")
                                        withStyle(
                                            SpanStyle(
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        ) {
                                            append(formatKzt(totalCurrent))
                                        }
                                        append(" ${strings.ofWord} ${formatKzt(totalTarget)}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onAddGoalClick()
                                },
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("add_goal_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        M3LinearWavyProgressIndicator(
                            progress = { overallProgress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Жалпы мақсат прогресі"
                                    AppLanguage.RUSSIAN -> "Общий прогресс целей"
                                    AppLanguage.ENGLISH -> "Overall Target Progress"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "$overallPercent% жиналды"
                                    AppLanguage.RUSSIAN -> "$overallPercent% выполнено"
                                    AppLanguage.ENGLISH -> "$overallPercent% achieved"
                                },
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (state.goals.isEmpty()) {
                item(key = "budgets_goals_empty", contentType = "empty_card") {
                    Surface(
                        shape = BentoCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = strings.noGoalsTitle,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = strings.noGoalsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    tactile.onClick()
                                    onAddGoalClick()
                                },
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("empty_create_goal_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.createFirstGoal,
                                    style = MaterialTheme.typography.labelLargeEmphasized
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = state.goals,
                    key = { "goal_${it.id}" },
                    contentType = { "goal_card" }
                ) { goal ->
                    val onContributeClick = remember(goal, onContributeGoalClick, tactile) {
                        {
                            tactile.onClick()
                            onContributeGoalClick(goal)
                        }
                    }
                    val onEditClick = remember(goal, onEditGoalClick, tactile) {
                        {
                            tactile.onClick()
                            onEditGoalClick(goal)
                        }
                    }
                    val onDeleteClick = remember(goal.id, onDeleteGoal, tactile) {
                        {
                            tactile.onDelete()
                            onDeleteGoal(goal.id)
                        }
                    }
                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = itemFadeSpec,
                            placementSpec = itemPlacementSpec,
                            fadeOutSpec = itemFadeSpec
                        )
                    ) {
                        GoalItemCard(
                            goal = goal,
                            onContributeClick = onContributeClick,
                            onEditClick = onEditClick,
                            onDeleteClick = onDeleteClick
                        )
                    }
                }
            }
        }

        // ====================================================================
        // SECTION 2: MONTHLY LIMITS & BUDGET & SECTION 3: RECURRING BILLS
        // ====================================================================
        if (showBudgetsAndRecurring) {
            // Section 2 Header
            item(key = "budgets_limits_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.limitsSectionHeader,
                            style = MaterialTheme.typography.labelMediumEmphasized.copy(letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.limitsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            tactile.onClick()
                            onAddBudgetClick()
                        },
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("add_budget_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.newBudget,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.newBudget,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Monthly Limits Main Card with Info & Sub-cards Grid
            item(key = "budgets_limits_card", contentType = "limits_card") {
                Surface(
                    shape = BentoCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DataUsage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Айлық санат лимиттерін орнатып, апталық шығын қарқынын бақылаңыз."
                                    AppLanguage.RUSSIAN -> "Установите месячные лимиты по категориям для контроля темпа трат."
                                    AppLanguage.ENGLISH -> "Set monthly category limits to stay within budget and auto-adjust weekly spend."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.budgets.isEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                shape = CardShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noBudgetsDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(18.dp))
                            val expandedBudget = remember(state.budgets, expandedBudgetId) {
                                state.budgets.firstOrNull { it.id == expandedBudgetId }
                            }
                            val budgetExpandTransition = updateTransition(
                                targetState = expandedBudget,
                                label = "budget_expand_transition"
                            )
                            SharedTransitionLayout(modifier = Modifier.fillMaxWidth()) {
                                val budgetSharedScope = this
                                budgetExpandTransition.AnimatedContent(
                                    transitionSpec = {
                                        if (!animatorsEnabled) {
                                            EnterTransition.None togetherWith ExitTransition.None
                                        } else {
                                            (fadeIn(expandFadeSpec) +
                                                scaleIn(initialScale = 0.94f, animationSpec = expandScaleSpec))
                                                .togetherWith(
                                                    fadeOut(expandFadeSpec) +
                                                        scaleOut(targetScale = 0.96f, animationSpec = expandFadeSpec)
                                                )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationTransitionInputBlocker(
                                            isTransitionRunning = budgetExpandTransition.isRunning
                                        )
                                ) { activeBudget ->
                                    CompositionLocalProvider(
                                        LocalSharedTransitionScope provides budgetSharedScope,
                                        LocalNavAnimatedVisibilityScope provides this
                                    ) {
                                    if (activeBudget != null) {
                                        val globalIndex = remember(state.budgets, activeBudget.id) {
                                            state.budgets.indexOfFirst { it.id == activeBudget.id }.coerceAtLeast(0)
                                        }
                                        val category = categoryMap[activeBudget.categoryId]
                                        val catName = strings.localizeCategory(category?.name ?: "Category #${activeBudget.categoryId}")
                                        val spent = state.categorySpendingMap[activeBudget.categoryId] ?: 0.0
                                        val totalAllowance = activeBudget.amountLimit + activeBudget.rolloverAmount
                                        val progress = if (totalAllowance > 0) (spent / totalAllowance).toFloat().coerceIn(0f, 1f) else 0f
                                        val pct = (progress * 100).toInt()
                                        val isOverspent = spent > totalAllowance
                                        val barColor = if (isOverspent) {
                                            MaterialTheme.expenseColor
                                        } else {
                                            app.dapter.finance.presentation.components.CategoryVisualRegistry.getColor(category?.colorHex)
                                        }
                                        ExpandedBudgetDetailCard(
                                            budget = activeBudget,
                                            categoryName = catName,
                                            percentage = pct,
                                            progress = progress,
                                            spent = spent,
                                            limit = totalAllowance,
                                            barColor = barColor,
                                            sharedBoundsKey = "budget_card_${activeBudget.id}",
                                            onCollapse = {
                                                tactile.onClick()
                                                expandedBudgetId = null
                                            },
                                            onDelete = {
                                                tactile.onDelete()
                                                expandedBudgetId = null
                                                onDeleteBudget(activeBudget.id)
                                            }
                                        )
                                    } else {
                                        val chunkedBudgets = remember(state.budgets) { state.budgets.chunked(2) }
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            chunkedBudgets.forEachIndexed { rowIndex, rowBudgets ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    rowBudgets.forEachIndexed { colIndex, budget ->
                                                        val globalIndex = rowIndex * 2 + colIndex
                                                        val category = categoryMap[budget.categoryId]
                                                        val catName = strings.localizeCategory(category?.name ?: "Category #${budget.categoryId}")
                                                        val spent = state.categorySpendingMap[budget.categoryId] ?: 0.0
                                                        val totalAllowance = budget.amountLimit + budget.rolloverAmount
                                                        val progress = if (totalAllowance > 0) (spent / totalAllowance).toFloat().coerceIn(0f, 1f) else 0f
                                                        val pct = (progress * 100).toInt()
                                                        val isOverspent = spent > totalAllowance
                                                        val barColor = if (isOverspent) {
                                                            MaterialTheme.expenseColor
                                                        } else {
                                                            app.dapter.finance.presentation.components.CategoryVisualRegistry.getColor(category?.colorHex)
                                                        }

                                                        val onDeleteClick = remember(budget.id, onDeleteBudget, tactile) {
                                                            {
                                                                tactile.onDelete()
                                                                onDeleteBudget(budget.id)
                                                            }
                                                        }
                                                        val onExpandClick = remember(budget.id, tactile) {
                                                            {
                                                                tactile.onClick()
                                                                expandedBudgetId = budget.id
                                                            }
                                                        }
                                                        BudgetCategorySubCard(
                                                            categoryName = catName,
                                                            percentage = pct,
                                                            progress = progress,
                                                            spent = spent,
                                                            limit = totalAllowance,
                                                            barColor = barColor,
                                                            onDelete = onDeleteClick,
                                                            modifier = Modifier.weight(1f),
                                                            onClick = onExpandClick,
                                                            sharedBoundsKey = "budget_card_${budget.id}"
                                                        )
                                                    }
                                                    if (rowBudgets.size == 1) {
                                                        Spacer(modifier = Modifier.weight(1f))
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

            // ================================================================
            // SECTION 3: RECURRING BILLS & SUBSCRIPTIONS
            // ================================================================
            item(key = "budgets_recurring_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.recurringPayments,
                            style = MaterialTheme.typography.labelMediumEmphasized.copy(letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.recurringSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = {
                            tactile.onClick()
                            onAddRecurringClick()
                        },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = strings.newRecurring,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.newRecurring,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state.recurringRules.isEmpty()) {
                item(key = "budgets_recurring_empty", contentType = "empty_card") {
                    Surface(
                        shape = BentoCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Жоспарланған тұрақты төлемдер жоқ"
                                    AppLanguage.RUSSIAN -> "Нет запланированных регулярных платежей"
                                    AppLanguage.ENGLISH -> "No recurring payments scheduled yet"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = state.recurringRules,
                    key = { _, rule -> "recurring_${rule.id}" },
                    contentType = { _, _ -> "recurring_card" }
                ) { _, rule ->
                    val ruleCategory = categoryMap[rule.categoryId]
                    val deadlineStr = remember(rule.nextDueDate, dateFormat) {
                        dateFormat.format(Date(rule.nextDueDate))
                    }
                    val onExecuteRule = remember(rule, onExecuteRecurring, tactile) {
                        {
                            tactile.onSuccess()
                            onExecuteRecurring(rule)
                        }
                    }
                    val onDeleteRule = remember(rule.id, onDeleteRecurring, tactile) {
                        {
                            tactile.onDelete()
                            onDeleteRecurring(rule.id)
                        }
                    }

                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = itemFadeSpec,
                            placementSpec = itemPlacementSpec,
                            fadeOutSpec = itemFadeSpec
                        )
                    ) {
                        RecurringRuleCard(
                            rule = rule,
                            category = ruleCategory,
                            deadlineFormatted = deadlineStr,
                            onExecute = onExecuteRule,
                            onDelete = onDeleteRule
                        )
                    }
                }
            }
        }

        // ====================================================================
        // SECTION 2.5: SUBSCRIPTION & UPCOMING BILLS CALENDAR
        // ================================================================
        if (showCalendar) {
            item(key = "budgets_calendar_section", contentType = "calendar_section") {
                SubscriptionCalendarSection(
                    recurringRules = state.recurringRules,
                    debts = state.debts,
                    transactions = state.transactions,
                    subcategories = state.subcategories,
                    onScheduleOnDayClick = onScheduleOnDayClick,
                    onAddDetectedSubscription = onAddDetectedSubscription
                )
            }
        }

        // ====================================================================
        // SECTION 4: COOLING-OFF LIST
        // ====================================================================
        if (showCooldown) {
            item(key = "budgets_cooldown_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "СУЫТУ ТІЗІМІ"
                                AppLanguage.RUSSIAN -> "СПИСОК ОСТЫВАНИЯ"
                                AppLanguage.ENGLISH -> "COOLING-OFF LIST"
                            },
                            style = MaterialTheme.typography.labelMediumEmphasized.copy(letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Импульсивті сатып алулар алдындағы үзіліс"
                                AppLanguage.RUSSIAN -> "Пауза перед импульсивной покупкой"
                                AppLanguage.ENGLISH -> "Pause before impulsive buys"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val holdWishLabel = when (strings.language) {
                        AppLanguage.KAZAKH -> "Кейінге қалдыру"
                        AppLanguage.RUSSIAN -> "Отложить"
                        AppLanguage.ENGLISH -> "Hold Wish"
                    }
                    Surface(
                        onClick = {
                            tactile.onClick()
                            onAddImpulseClick()
                        },
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("add_impulse_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = holdWishLabel,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = holdWishLabel,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "budgets_cooldown_card", contentType = "cooldown_card") {
                val handleImpulseSaved = remember(onImpulseSaved, tactile) {
                    { cooldown: app.dapter.finance.domain.model.ImpulseCooldown ->
                        tactile.onSuccess()
                        onImpulseSaved(cooldown)
                    }
                }
                val handleImpulsePurchased = remember(onImpulsePurchased, tactile) {
                    { cooldown: app.dapter.finance.domain.model.ImpulseCooldown ->
                        tactile.onClick()
                        onImpulsePurchased(cooldown)
                    }
                }
                CoolingOffListCard(
                    items = state.impulseCooldowns,
                    totalSavedMoney = state.userProfile.totalImpulseSaved,
                    onItemSaved = handleImpulseSaved,
                    onItemPurchased = handleImpulsePurchased
                )
            }
        }

        // ====================================================================
        // SECTION 5: INSTALLMENTS / BNPL TRACKER (Kaspi Red, 0-0-12, Halyk)
        // ====================================================================
        if (showInstallments) {
            item(key = "budgets_installments_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Бөліп төлеу (Kaspi / BNPL)"
                                AppLanguage.RUSSIAN -> "Рассрочки (Kaspi / BNPL)"
                                AppLanguage.ENGLISH -> "Installments & BNPL"
                            },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Болжам мен Safe-to-Spend-ке автоматты енеді"
                                AppLanguage.RUSSIAN -> "Автоматически учитываются в прогнозе и Safe-to-Spend"
                                AppLanguage.ENGLISH -> "Automatically factored into cashflow & Safe-to-Spend"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            tactile.onClick()
                            onAddInstallmentClick()
                        },
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("add_installment_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Қосу"
                                    AppLanguage.RUSSIAN -> "Добавить"
                                    AppLanguage.ENGLISH -> "Add"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val activeInstallments = state.installments.filter { !it.isClosed }
            if (state.installments.isEmpty()) {
                item(key = "budgets_installments_empty", contentType = "empty_card") {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("installments_empty_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Kaspi Red немесе 0-0-12 жоқ"
                                    AppLanguage.RUSSIAN -> "Активных рассрочек нет"
                                    AppLanguage.ENGLISH -> "No active installments"
                                },
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Төлем кестесін бақылап, Safe-to-Spend-тен автоматты шегеру үшін қосыңыз."
                                    AppLanguage.RUSSIAN -> "Добавьте Kaspi Red, 0-0-12 или Halyk — Dapter учтёт ежемесячный платёж в остатке до конца месяца."
                                    AppLanguage.ENGLISH -> "Track Kaspi Red, 0-0-12, or Halyk BNPL plans to automatically reserve monthly payments."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val monthlyLoad = activeInstallments.sumOf { it.monthlyPayment }
                val totalRemainingDebt = activeInstallments.sumOf { it.remainingAmount }
                item(key = "budgets_installments_summary", contentType = "installments_summary") {
                    Surface(
                        shape = BentoCardShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("installments_summary_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Ай сайынғы жүктеме"
                                        AppLanguage.RUSSIAN -> "Платёж в месяц"
                                        AppLanguage.ENGLISH -> "Monthly BNPL load"
                                    },
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "${formatKzt(monthlyLoad)} / мес.",
                                    style = MaterialTheme.typography.titleLargeEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Қалдық қарыз"
                                        AppLanguage.RUSSIAN -> "Остаток по всем"
                                        AppLanguage.ENGLISH -> "Total remaining"
                                    },
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = formatKzt(totalRemainingDebt),
                                    style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                items(
                    items = state.installments,
                    key = { "installment_${it.id}" },
                    contentType = { "installment_card" }
                ) { inst ->
                    InstallmentItemCard(
                        installment = inst,
                        dateFormat = dateFormat,
                        onRecordPayment = {
                            tactile.onSuccess()
                            onRecordInstallmentPayment(inst.id)
                        },
                        onDelete = {
                            tactile.onClick()
                            onDeleteInstallment(inst.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InstallmentItemCard(
    installment: Installment,
    dateFormat: SimpleDateFormat,
    onRecordPayment: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val providerColor = remember(installment.provider.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(installment.provider.colorHex))
        } catch (_: Exception) {
            Color(0xFFF14635)
        }
    }
    val nextDueText = remember(installment.nextDueDateMillis, dateFormat) {
        dateFormat.format(Date(installment.nextDueDateMillis))
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("installment_card_${installment.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = PillShape,
                        color = providerColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = installment.provider.displayName,
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = providerColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = installment.title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = PillShape,
                    color = if (installment.isClosed) {
                        MaterialTheme.incomeColor.copy(alpha = 0.15f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = "${installment.safePaidMonths}/${installment.safeTotalMonths}",
                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                        color = if (installment.isClosed) MaterialTheme.incomeColor else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            M3LinearWavyProgressIndicator(
                progress = { installment.progress },
                color = if (installment.isClosed) MaterialTheme.incomeColor else providerColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${formatKzt(installment.monthlyPayment)} / мес.",
                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (installment.isClosed) {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Толық өтелді"
                                AppLanguage.RUSSIAN -> "Полностью погашена"
                                AppLanguage.ENGLISH -> "Fully paid off"
                            }
                        } else {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Қалды: ${formatKzt(installment.remainingAmount)} • $nextDueText"
                                AppLanguage.RUSSIAN -> "Осталось: ${formatKzt(installment.remainingAmount)} • до $nextDueText"
                                AppLanguage.ENGLISH -> "Left: ${formatKzt(installment.remainingAmount)} • due $nextDueText"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!installment.isClosed) {
                        Button(
                            onClick = onRecordPayment,
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("installment_pay_btn_${installment.id}")
                        ) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Төлеу"
                                    AppLanguage.RUSSIAN -> "Оплатить"
                                    AppLanguage.ENGLISH -> "Pay month"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("installment_delete_btn_${installment.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = when (strings.language) {
                                AppLanguage.KAZAKH -> "Жою"
                                AppLanguage.RUSSIAN -> "Удалить"
                                AppLanguage.ENGLISH -> "Delete"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionFilterPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilledTonalToggleButton(
        checked = selected,
        onCheckedChange = { checked ->
            if (checked || !selected) {
                onClick()
            }
        },
        buttonSize = ToggleButtonSize.Medium,
        shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Medium),
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { role = Role.Tab }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.labelLargeEmphasized
            } else {
                MaterialTheme.typography.labelLarge
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalItemCard(
    goal: Goal,
    onContributeClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val goalIcon = remember(goal.iconName) { getGoalIcon(goal.iconName) }
    val subtitleText = remember(goal.deadlineMillis, strings.language) {
        goal.deadlineMillis?.let { dl ->
            val days = ((dl - System.currentTimeMillis()) / (1000 * 60 * 60 * 24)).coerceAtLeast(0)
            when (strings.language) {
                AppLanguage.KAZAKH -> "Мерзімі: $days күн • Авто-жинақ қосулы"
                AppLanguage.RUSSIAN -> "Цель через $days дн. • Авто-накопление"
                AppLanguage.ENGLISH -> "Target in $days days • Auto-stash on"
            }
        } ?: when (strings.language) {
            AppLanguage.KAZAKH -> "Мерзімсіз қоржын • Авто-жинақ қосулы"
            AppLanguage.RUSSIAN -> "Бессрочная копилка • Авто-накопление"
            AppLanguage.ENGLISH -> "Indefinite piggy bank • Auto-stash on"
        }
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_card_${goal.id}")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Top Row: Icon Box + Title & Active Dot + Percentage Badge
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
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = goalIcon,
                            contentDescription = goal.title,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.incomeColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "${goal.percentage}%",
                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Wavy Progress Bar
            M3LinearWavyProgressIndicator(
                progress = { goal.progress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // SAVED / TARGET and REMAINING Columns
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        text = "${strings.accumulated.uppercase()} / ${strings.targetWord.uppercase()}",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                append(formatKzt(goal.currentAmount))
                            }
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                append(" / ${formatKzt(goal.targetAmount)}")
                            }
                        },
                        style = MaterialTheme.typography.titleMedium.tabularMoney()
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.remaining.uppercase(),
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${strings.leftWord}: ${formatKzt(goal.remainingAmount)}",
                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bottom Action Row: "+ Contribute" Button + Edit & Delete Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onContributeClick,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("goal_contribute_btn_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.contribute,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = strings.editWord,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = strings.deleteWord,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun BudgetCategorySubCard(
    categoryName: String,
    percentage: Int,
    progress: Float,
    spent: Double,
    limit: Double,
    barColor: Color,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    currentDayOfMonth: Int = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) },
    daysInMonth: Int = remember { Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH) },
    onClick: (() -> Unit)? = null,
    sharedBoundsKey: String? = null
) {
    val strings = LocalAppStrings.current
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = ExpressiveMotionTokens.effectsSpring(),
        label = "budget_subcard_progress"
    )
    val pace = remember(spent, limit, currentDayOfMonth, daysInMonth) {
        BudgetPaceCalculator.calculate(
            spent = spent,
            limit = limit,
            currentDayOfMonth = currentDayOfMonth,
            daysInMonth = daysInMonth
        )
    }

    val sharedSurfaceModifier = if (
        sharedTransitionScope != null &&
        animatedVisibilityScope != null &&
        sharedBoundsKey != null
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = sharedBoundsKey),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.ContainerBoundsTransform
            )
        }
    } else {
        Modifier
    }
    val sharedTitleModifier = if (
        sharedTransitionScope != null &&
        animatedVisibilityScope != null &&
        sharedBoundsKey != null
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "${sharedBoundsKey}_title"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
            )
        }
    } else {
        Modifier
    }

    Surface(
        onClick = { onClick?.invoke() ?: onDelete() },
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(sharedSurfaceModifier)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .then(sharedTitleModifier)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = animatedProgress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0))
                            val totalPx = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                            val rawPx = (constraints.maxWidth * pace.todayFraction - placeable.width / 2f).roundToInt()
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(x = rawPx.coerceIn(0, totalPx), y = 0)
                            }
                        }
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .testTag("budget_pace_tick")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "${formatNumberOnly(spent)} ${strings.ofWord} ${formatKzt(limit)}",
                style = MaterialTheme.typography.labelSmall.tabularMoney(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            val paceLabel = when {
                pace.isOverPace -> when (strings.language) {
                    AppLanguage.KAZAKH -> "Озық (+${kotlin.math.abs(pace.daysDelta)}к)"
                    AppLanguage.RUSSIAN -> "Опережает (+${kotlin.math.abs(pace.daysDelta)}д)"
                    AppLanguage.ENGLISH -> "Over pace (+${kotlin.math.abs(pace.daysDelta)}d)"
                }
                pace.daysDelta < 0 -> when (strings.language) {
                    AppLanguage.KAZAKH -> "Қор ${kotlin.math.abs(pace.daysDelta)}к"
                    AppLanguage.RUSSIAN -> "Запас ${kotlin.math.abs(pace.daysDelta)}д"
                    AppLanguage.ENGLISH -> "${kotlin.math.abs(pace.daysDelta)}d buffer"
                }
                else -> when (strings.language) {
                    AppLanguage.KAZAKH -> "Қалыпты"
                    AppLanguage.RUSSIAN -> "В темпе"
                    AppLanguage.ENGLISH -> "On pace"
                }
            }
            Surface(
                shape = DapterShapes.extraSmall,
                color = when {
                    pace.isOverPace -> MaterialTheme.colorScheme.errorContainer
                    pace.daysDelta < 0 -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.testTag("budget_pace_badge")
            ) {
                Text(
                    text = paceLabel,
                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                    color = when {
                        pace.isOverPace -> MaterialTheme.colorScheme.onErrorContainer
                        pace.daysDelta < 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ExpandedBudgetDetailCard(
    budget: Budget,
    categoryName: String,
    percentage: Int,
    progress: Float,
    spent: Double,
    limit: Double,
    barColor: Color,
    sharedBoundsKey: String,
    onCollapse: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    val (currentDayOfMonth, daysInMonth) = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.DAY_OF_MONTH) to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val remainingDays = (daysInMonth - currentDayOfMonth + 1).coerceAtLeast(1)
    val remainingBudget = limit - spent
    val dailyAllowance = (remainingBudget.coerceAtLeast(0.0)) / remainingDays
    val pace = remember(spent, limit, currentDayOfMonth, daysInMonth) {
        BudgetPaceCalculator.calculate(
            spent = spent,
            limit = limit,
            currentDayOfMonth = currentDayOfMonth,
            daysInMonth = daysInMonth
        )
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = ExpressiveMotionTokens.effectsSpring(),
        label = "budget_expanded_progress"
    )

    val sharedCardModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = sharedBoundsKey),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.ContainerBoundsTransform
            )
        }
    } else {
        Modifier
    }
    val sharedTitleModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "${sharedBoundsKey}_title"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
            )
        }
    } else {
        Modifier
    }

    Surface(
        onClick = onCollapse,
        shape = DapterShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .then(sharedCardModifier)
            .testTag("expanded_budget_detail_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = categoryName,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = sharedTitleModifier
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatNumberOnly(spent)} ${strings.ofWord} ${formatKzt(limit)} ($percentage%)",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = animatedProgress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0))
                            val totalPx = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                            val rawPx = (constraints.maxWidth * pace.todayFraction - placeable.width / 2f).roundToInt()
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(x = rawPx.coerceIn(0, totalPx), y = 0)
                            }
                        }
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .testTag("budget_pace_tick")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val paceLabel = when {
                    pace.isOverPace -> when (strings.language) {
                        AppLanguage.KAZAKH -> "Озық (+${kotlin.math.abs(pace.daysDelta)}к)"
                        AppLanguage.RUSSIAN -> "Опережает (+${kotlin.math.abs(pace.daysDelta)}д)"
                        AppLanguage.ENGLISH -> "Over pace (+${kotlin.math.abs(pace.daysDelta)}d)"
                    }
                    pace.daysDelta < 0 -> when (strings.language) {
                        AppLanguage.KAZAKH -> "Қор ${kotlin.math.abs(pace.daysDelta)}к"
                        AppLanguage.RUSSIAN -> "Запас ${kotlin.math.abs(pace.daysDelta)}д"
                        AppLanguage.ENGLISH -> "${kotlin.math.abs(pace.daysDelta)}d buffer"
                    }
                    else -> when (strings.language) {
                        AppLanguage.KAZAKH -> "Қалыпты"
                        AppLanguage.RUSSIAN -> "В темпе"
                        AppLanguage.ENGLISH -> "On pace"
                    }
                }
                Surface(
                    shape = ChipShape,
                    color = when {
                        pace.isOverPace -> MaterialTheme.colorScheme.errorContainer
                        pace.daysDelta < 0 -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.testTag("budget_pace_badge")
                ) {
                    Text(
                        text = paceLabel,
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = when {
                            pace.isOverPace -> MaterialTheme.colorScheme.onErrorContainer
                            pace.daysDelta < 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = ChipShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (remainingBudget >= 0.0) {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "${formatKzt(dailyAllowance)}/күн ($remainingDays к)"
                                AppLanguage.RUSSIAN -> "${formatKzt(dailyAllowance)}/день ($remainingDays д)"
                                AppLanguage.ENGLISH -> "${formatKzt(dailyAllowance)}/day ($remainingDays d)"
                            }
                        } else {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Артық: ${formatKzt(-remainingBudget)}"
                                AppLanguage.RUSSIAN -> "Перерасход: ${formatKzt(-remainingBudget)}"
                                AppLanguage.ENGLISH -> "Over by ${formatKzt(-remainingBudget)}"
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (budget.rolloverAmount != 0.0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Келесі айға қалдық: ${formatKzt(budget.rolloverAmount)}"
                        AppLanguage.RUSSIAN -> "Перенос остатка: ${formatKzt(budget.rolloverAmount)}"
                        AppLanguage.ENGLISH -> "Rollover: ${formatKzt(budget.rolloverAmount)}"
                    },
                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDelete,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = strings.deleteWord,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.deleteWord,
                        style = MaterialTheme.typography.labelMediumEmphasized
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringRuleCard(
    rule: RecurringRule,
    category: Category?,
    deadlineFormatted: String,
    onExecute: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()
    val baseSurface = MaterialTheme.colorScheme.surfaceContainer
    val catColor = remember(category?.colorHex) {
        CategoryVisualRegistry.getColor(category?.colorHex)
    }
    val iconBoxBg = remember(catColor, baseSurface, isDark) {
        CategoryVisualRegistry.getContainerColor(catColor, baseSurface, isDark)
    }
    val iconTint = catColor
    val iconVector = remember(category?.iconName, rule.title) {
        if (category != null) {
            CategoryVisualRegistry.getIcon(category.iconName)
        } else if (rule.title.contains("Spotify", ignoreCase = true)) {
            Icons.Default.Headphones
        } else {
            Icons.Default.Autorenew
        }
    }
    val actionLabel = if (rule.isAutoRecord) {
        when (strings.language) {
            AppLanguage.KAZAKH -> "Авто-төлем"
            AppLanguage.RUSSIAN -> "Авто-платёж"
            AppLanguage.ENGLISH -> "Auto-pay"
        }
    } else {
        strings.executeNow
    }
    val actionBg = if (rule.isAutoRecord) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer
    val actionContentColor = if (rule.isAutoRecord) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(iconBoxBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = rule.title,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = rule.title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = rule.frequency.label,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${strings.deadline}: $deadlineFormatted",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            var showSettled by remember { mutableStateOf(false) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatKzt(rule.amount),
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SettledCheckBadge(
                            settled = showSettled,
                            size = 24.dp,
                            onSettledFinished = { showSettled = false }
                        )
                        Surface(
                            onClick = {
                                showSettled = true
                                onExecute()
                            },
                            shape = PillShape,
                            color = actionBg,
                            contentColor = actionContentColor,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = strings.deleteWord,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoolingOffListCard(
    items: List<ImpulseCooldown>,
    totalSavedMoney: Double,
    onItemSaved: (ImpulseCooldown) -> Unit,
    onItemPurchased: (ImpulseCooldown) -> Unit
) {
    val strings = LocalAppStrings.current
    val pendingItems = remember(items) { items.filter { it.status == ImpulseCooldownStatus.PENDING } }
    val displayTotal = remember(pendingItems, totalSavedMoney) {
        if (totalSavedMoney > 0) totalSavedMoney else pendingItems.sumOf { it.targetAmount }
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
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
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "ҮЗІЛІСТЕН ҮНЕМДЕЛГЕН СОМА"
                                AppLanguage.RUSSIAN -> "СЭКОНОМЛЕНО НА ПАУЗАХ"
                                AppLanguage.ENGLISH -> "SAVED MONEY FROM PAUSES"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.6.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatKzt(displayTotal),
                            style = MaterialTheme.typography.headlineSmallEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "${pendingItems.size} дана"
                            AppLanguage.RUSSIAN -> "${pendingItems.size} шт."
                            AppLanguage.ENGLISH -> "${pendingItems.size} items"
                        },
                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (pendingItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    pendingItems.forEachIndexed { idx, item ->
                        key(item.id) {
                            val remainingDays = ((item.remainingMillis / (1000L * 60 * 60 * 24)).toInt()).coerceAtLeast(1)
                            val subtitle = if (item.isExpired) {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Күту мерзімі аяқталды • Шешімге дайын"
                                    AppLanguage.RUSSIAN -> "Период ожидания завершён • Можно решить"
                                    AppLanguage.ENGLISH -> "Freeze period completed • Ready to resolve"
                                }
                            } else {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Күтуге $remainingDays күн қалды"
                                    AppLanguage.RUSSIAN -> "Осталось $remainingDays дн. ожидания"
                                    AppLanguage.ENGLISH -> "$remainingDays days left in freeze period"
                                }
                            }
                            val onRowClick = remember(item, onItemPurchased) {
                                { onItemPurchased(item) }
                            }
                            val onSaveClick = remember(item, onItemSaved) {
                                { onItemSaved(item) }
                            }
                            val itemShape = listItemPositionShape(
                                resolveListItemPosition(idx, pendingItems.size),
                                outerRadius = 24.dp,
                                innerRadius = 6.dp
                            )

                            Surface(
                                onClick = onRowClick,
                                shape = itemShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CreditCard,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = formatKzt(item.targetAmount),
                                            style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = onSaveClick,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = when (strings.language) {
                                                        AppLanguage.KAZAKH -> "Үнемдеу"
                                                        AppLanguage.RUSSIAN -> "Сохранить средства"
                                                        AppLanguage.ENGLISH -> "Save Money"
                                                    },
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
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
            }
        }
    }
}

