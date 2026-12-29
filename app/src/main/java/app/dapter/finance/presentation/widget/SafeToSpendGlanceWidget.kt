package app.dapter.finance.presentation.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityIntent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.dapter.finance.DapterApp
import app.dapter.finance.MainActivity
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.FrostSurfaceContainerHigh
import app.dapter.finance.ui.theme.FrostSurfaceContainerLow
import app.dapter.finance.ui.theme.FrostSurfaceContainerLowest
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.LightMintDark
import app.dapter.finance.ui.theme.ObsidianBg
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerHigh
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerLow
import app.dapter.finance.ui.theme.OnMintText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Six responsive layout tiers supported by [SafeToSpendGlanceWidget] via [SizeMode.Responsive].
 */
enum class WidgetLayoutTier {
    MICRO_PILL,
    SMALL_SQUARE,
    WIDE_BAR,
    MEDIUM_CARD,
    LARGE_CARD,
    EXPANDED_DASHBOARD
}

/**
 * Resolves the responsive [WidgetLayoutTier] for the given Glance widget [size].
 *
 * Breakpoints:
 * - [WidgetLayoutTier.MICRO_PILL]: `110.dp x 50.dp`
 * - [WidgetLayoutTier.SMALL_SQUARE]: `110.dp x 110.dp`
 * - [WidgetLayoutTier.WIDE_BAR]: `220.dp x 60.dp`
 * - [WidgetLayoutTier.MEDIUM_CARD]: `220.dp x 110.dp`
 * - [WidgetLayoutTier.LARGE_CARD]: `250.dp x 180.dp`
 * - [WidgetLayoutTier.EXPANDED_DASHBOARD]: `320.dp x 220.dp`
 */
fun resolveWidgetLayoutTier(size: DpSize): WidgetLayoutTier {
    val width = size.width
    val height = size.height
    if (!width.value.isFinite() || !height.value.isFinite()) {
        return WidgetLayoutTier.MICRO_PILL
    }
    return when {
        width >= 320.dp && height >= 220.dp -> WidgetLayoutTier.EXPANDED_DASHBOARD
        width >= 250.dp && height >= 180.dp -> WidgetLayoutTier.LARGE_CARD
        width >= 220.dp && height >= 110.dp -> WidgetLayoutTier.MEDIUM_CARD
        width >= 220.dp -> WidgetLayoutTier.WIDE_BAR
        height >= 110.dp -> WidgetLayoutTier.SMALL_SQUARE
        else -> WidgetLayoutTier.MICRO_PILL
    }
}

val RESPONSIVE_SIZES: Set<DpSize>
    get() = SafeToSpendGlanceWidget.RESPONSIVE_SIZES

data class WidgetCategoryMetric(
    val name: String,
    val amountFormatted: String,
    val sharePercent: Int
)

data class SafeToSpendData(
    val amountFormatted: String,
    val title: String,
    val subtitle: String,
    val compactAmountFormatted: String = amountFormatted,
    val dailyLimitFormatted: String = amountFormatted,
    val statusLabel: String = "В норме",
    val isOverBudget: Boolean = false,
    val isWarningPace: Boolean = false,
    val budgetUsedFraction: Float = 0f,
    val budgetProgressPercent: Int = 0,
    val monthSpentFormatted: String = "0 ₸",
    val monthBudgetFormatted: String = "0 ₸",
    val daysRemaining: Int = 1,
    val reserveDays: Int = 0,
    val topCategories: List<WidgetCategoryMetric> = emptyList(),
    val shortLabel: String = "Доступно",
    val addExpenseLabel: String = "+ Расход",
    val analyticsLabel: String = "Аналитика",
    val limitLabel: String = "Лимит",
    val budgetLabel: String = "Бюджет",
    val reserveLabel: String = "Запас",
    val daysSuffix: String = "дн.",
    val noExpensesLabel: String = "Нет трат за месяц"
)

class SafeToSpendGlanceWidget : GlanceAppWidget() {

    companion object {
        val MICRO_PILL_SIZE = DpSize(110.dp, 50.dp)
        val SMALL_SQUARE_SIZE = DpSize(110.dp, 110.dp)
        val WIDE_BAR_SIZE = DpSize(220.dp, 60.dp)
        val MEDIUM_CARD_SIZE = DpSize(220.dp, 110.dp)
        val LARGE_CARD_SIZE = DpSize(250.dp, 180.dp)
        val EXPANDED_DASHBOARD_SIZE = DpSize(320.dp, 220.dp)

        val RESPONSIVE_SIZES: Set<DpSize> = setOf(
            MICRO_PILL_SIZE,
            SMALL_SQUARE_SIZE,
            WIDE_BAR_SIZE,
            MEDIUM_CARD_SIZE,
            LARGE_CARD_SIZE,
            EXPANDED_DASHBOARD_SIZE
        )

        private const val ACTION_QUICK_ADD = "quick_add"
        private const val ACTION_ANALYTICS = "analytics"

        private val widgetUpdateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        suspend fun updateAllWidgets(context: Context) {
            runCatching {
                SafeToSpendGlanceWidget().updateAll(context.applicationContext)
            }
        }

        fun updateAllWidgetsAsync(context: Context) {
            val appCtx = context.applicationContext
            widgetUpdateScope.launch {
                updateAllWidgets(appCtx)
            }
        }

        private val WarningBadgeBg = DayNightColorProvider(
            day = Color(0xFFFEF3C7),
            night = Color(0xFF422F12)
        )
        private val WarningBadgeText = DayNightColorProvider(
            day = Color(0xFF92400E),
            night = Color(0xFFFBBF24)
        )
        private val WarningProgressTint = DayNightColorProvider(
            day = Color(0xFFD97706),
            night = Color(0xFFF59E0B)
        )
        private val HealthyBadgeBg = DayNightColorProvider(
            day = LightMint,
            night = LightMintDark
        )
        private val HealthyBadgeText = DayNightColorProvider(
            day = OnMintText,
            night = LightMint
        )
        private val WidgetCardSurface = DayNightColorProvider(
            day = FrostSurfaceContainerLow,
            night = ObsidianSurfaceContainerLow
        )
        private val WidgetExpandedSurface = DayNightColorProvider(
            day = FrostSurfaceContainerLowest,
            night = ObsidianBg
        )
        private val WidgetTrackSurface = DayNightColorProvider(
            day = FrostSurfaceContainerHigh,
            night = ObsidianSurfaceContainerHigh
        )
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = calculateSafeToSpend(context)

        provideContent {
            GlanceTheme(
                colors = ColorProviders(
                    light = LightColorScheme,
                    dark = DarkColorScheme
                )
            ) {
                val layoutTier = resolveWidgetLayoutTier(LocalSize.current)
                SafeToSpendWidgetContent(
                    context = context,
                    data = data,
                    layoutTier = layoutTier
                )
            }
        }
    }

    private fun formatCompactKzt(amount: Double): String {
        val safe = maxOf(0.0, amount)
        return when {
            safe >= 1_000_000.0 -> String.format(Locale.US, "%.1fM ₸", safe / 1_000_000.0)
            safe >= 100_000.0 -> "${(safe / 1_000.0).roundToInt()}к ₸"
            else -> "${MoneyMath.formatMoney(safe)} ₸"
        }
    }

    private suspend fun calculateSafeToSpend(context: Context): SafeToSpendData {
        return try {
            val app = context.applicationContext as? DapterApp
            val db = app?.database ?: FinDatabase.getDatabase(context, CoroutineScope(Dispatchers.IO))
            val calendar = Calendar.getInstance()
            val currentYear = calendar.get(Calendar.YEAR)
            val currentMonth = calendar.get(Calendar.MONTH) + 1
            val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
            val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
            val daysRemaining = maxOf(1, maxDays - currentDay + 1)
            val monthKey = String.format(Locale.US, "%04d-%02d", currentYear, currentMonth)

            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfMonth = calendar.timeInMillis

            val endCal = Calendar.getInstance().apply {
                timeInMillis = startOfMonth
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val endOfMonth = endCal.timeInMillis

            val rateService = CurrencyRateService.getInstance(context)
            fun toKzt(amount: Double, currency: String): Double =
                rateService.convert(amount, currency.ifBlank { "KZT" }, "KZT")

            val langCode = app?.userProfileManager?.profileFlow?.value?.appLanguage
                ?: context.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)
                    .getString("app_language", "ru")
                ?: "ru"
            val language = AppLanguage.fromCode(langCode)

            val monthTxEntities = db.transactionDao().getTransactionsBetweenSync(startOfMonth, endOfMonth)
            val monthTxs = monthTxEntities.map { it.toDomain() }
            val monthParentIds = monthTxs.filter { it.splitParentId == null }.map { it.id }
            val childrenByParent = if (monthParentIds.isNotEmpty()) {
                db.transactionDao().getSplitChildrenForParentsSync(monthParentIds)
                    .map { it.toDomain() }
                    .groupBy { it.splitParentId ?: 0L }
            } else {
                emptyMap()
            }

            val widgetRates = rateService.rates.value
            fun effectiveKzt(tx: Transaction): Double {
                val children = childrenByParent[tx.id].orEmpty()
                return if (children.isNotEmpty()) {
                    TransactionGroup.calculateNetAmountInCurrency(
                        parent = tx,
                        children = children,
                        targetCurrency = "KZT",
                        exchangeRates = widgetRates
                    )
                } else {
                    toKzt(tx.amount, tx.currency)
                }
            }

            val monthExpenses = monthTxs.filter {
                it.type == TransactionType.EXPENSE &&
                    !it.isExcludedFromAnalytics &&
                    it.splitParentId == null
            }
            val monthSpent = monthExpenses.sumOf { effectiveKzt(it) }
            val monthIncome = monthTxs
                .filter {
                    it.type == TransactionType.INCOME &&
                        !it.isExcludedFromAnalytics &&
                        it.splitParentId == null
                }
                .sumOf { effectiveKzt(it) }

            val categoriesById = db.categoryDao().getAllCategoriesSync().associateBy { it.id }
            val otherFallbackName = when (language) {
                AppLanguage.KAZAKH -> "Басқа"
                AppLanguage.RUSSIAN -> "Прочее"
                AppLanguage.ENGLISH -> "Other"
            }
            val hideAmounts = app?.userProfileManager?.profileFlow?.value?.hideWidgetAmounts
                ?: UserProfileManager.isWidgetPrivacyEnabled(context)
            fun maskOrFormat(text: String): String = if (hideAmounts) "•••• ₸" else text

            val topCategories = monthExpenses
                .groupBy { it.categoryId }
                .entries
                .map { (categoryId, items) ->
                    val amount = items.sumOf { effectiveKzt(it) }
                    val sharePct = if (monthSpent > 0.0) ((amount / monthSpent) * 100.0).roundToInt() else 0
                    val name = categoriesById[categoryId]?.name ?: otherFallbackName
                    WidgetCategoryMetric(
                        name = name,
                        amountFormatted = maskOrFormat("${MoneyMath.formatMoney(amount)} ₸"),
                        sharePercent = sharePct
                    )
                }
                .sortedByDescending { it.sharePercent }
                .take(3)

            val allBudgets = db.budgetDao().getAllBudgetsSync()
            val budgets = allBudgets.filter { it.monthKey == monthKey }.ifEmpty { allBudgets }
            val accounts = db.accountDao().getAllAccountsSync()
            val nowMs = System.currentTimeMillis()
            val pendingInstallmentsKzt = runCatching {
                db.installmentDao().getActiveInstallmentsSync()
                    .map { it.toDomain() }
                    .filter { !it.isClosed && it.remainingMonths > 0 && it.nextDueDateMillis in nowMs..endOfMonth }
                    .sumOf { toKzt(it.monthlyPayment, it.currency) }
            }.getOrDefault(0.0)
            val dailyAverageBurn = if (currentDay > 0 && monthSpent > 0.0) monthSpent / currentDay else 0.0

            val titleToday = when (language) {
                AppLanguage.KAZAKH -> "Бүгінге қолжетімді"
                AppLanguage.RUSSIAN -> "Доступно на сегодня"
                AppLanguage.ENGLISH -> "Safe to spend today"
            }
            val shortLabel = when (language) {
                AppLanguage.KAZAKH -> "Қолжетімді"
                AppLanguage.RUSSIAN -> "Доступно"
                AppLanguage.ENGLISH -> "Available"
            }
            val addExpenseLabel = when (language) {
                AppLanguage.KAZAKH -> "+ Шығын"
                AppLanguage.RUSSIAN -> "+ Расход"
                AppLanguage.ENGLISH -> "+ Spend"
            }
            val analyticsLabel = when (language) {
                AppLanguage.KAZAKH -> "Аналитика"
                AppLanguage.RUSSIAN -> "Аналитика"
                AppLanguage.ENGLISH -> "Analytics"
            }
            val limitLabel = when (language) {
                AppLanguage.KAZAKH -> "Лимит"
                AppLanguage.RUSSIAN -> "Лимит"
                AppLanguage.ENGLISH -> "Limit"
            }
            val budgetLabel = when (language) {
                AppLanguage.KAZAKH -> "Бюджет"
                AppLanguage.RUSSIAN -> "Бюджет"
                AppLanguage.ENGLISH -> "Budget"
            }
            val reserveLabel = when (language) {
                AppLanguage.KAZAKH -> "Қор"
                AppLanguage.RUSSIAN -> "Запас"
                AppLanguage.ENGLISH -> "Reserve"
            }
            val daysSuffix = when (language) {
                AppLanguage.KAZAKH -> "күн"
                AppLanguage.RUSSIAN -> "дн."
                AppLanguage.ENGLISH -> "d"
            }
            val noExpensesLabel = when (language) {
                AppLanguage.KAZAKH -> "Осы айда шығын жоқ"
                AppLanguage.RUSSIAN -> "Нет расходов за месяц"
                AppLanguage.ENGLISH -> "No spending this month"
            }
            val subtitleDaysLeft = when (language) {
                AppLanguage.KAZAKH -> "Ай соңына дейін $daysRemaining күн"
                AppLanguage.RUSSIAN -> "$daysRemaining дн. до конца месяца"
                AppLanguage.ENGLISH -> "$daysRemaining days left in month"
            }

            if (budgets.isNotEmpty()) {
                val totalBudget = budgets.sumOf { it.amountLimit + it.rolloverAmount }
                val remaining = maxOf(0.0, totalBudget - monthSpent - pendingInstallmentsKzt)
                val daily = remaining / daysRemaining
                val dailyLimit = if (maxDays > 0) totalBudget / maxDays else daily
                val usedFraction = if (totalBudget > 0.0) (monthSpent / totalBudget).toFloat().coerceIn(0f, 1f) else 0f
                val usedPercent = if (totalBudget > 0.0) ((monthSpent / totalBudget) * 100.0).roundToInt().coerceAtLeast(0) else 0
                val reserveDays = if (dailyAverageBurn > 0.0) {
                    (remaining / dailyAverageBurn).roundToInt().coerceAtLeast(0)
                } else {
                    daysRemaining
                }
                val isOverBudget = totalBudget > 0.0 && monthSpent > totalBudget
                val expectedFraction = currentDay.toFloat() / maxDays.coerceAtLeast(1).toFloat()
                val isWarningPace = !isOverBudget && totalBudget > 0.0 && usedFraction > expectedFraction + 0.1f
                val statusLabel = when {
                    isOverBudget -> when (language) {
                        AppLanguage.KAZAKH -> "Артық шығын"
                        AppLanguage.RUSSIAN -> "Перерасход"
                        AppLanguage.ENGLISH -> "Over budget"
                    }
                    isWarningPace -> when (language) {
                        AppLanguage.KAZAKH -> "Жоғары қарқын"
                        AppLanguage.RUSSIAN -> "Ускорение"
                        AppLanguage.ENGLISH -> "Fast pace"
                    }
                    else -> when (language) {
                        AppLanguage.KAZAKH -> "Қалыпты"
                        AppLanguage.RUSSIAN -> "В норме"
                        AppLanguage.ENGLISH -> "On track"
                    }
                }

                SafeToSpendData(
                    amountFormatted = maskOrFormat("${MoneyMath.formatMoney(daily)} ₸"),
                    title = titleToday,
                    subtitle = subtitleDaysLeft,
                    compactAmountFormatted = maskOrFormat(formatCompactKzt(daily)),
                    dailyLimitFormatted = maskOrFormat(formatCompactKzt(dailyLimit)),
                    statusLabel = statusLabel,
                    isOverBudget = isOverBudget,
                    isWarningPace = isWarningPace,
                    budgetUsedFraction = usedFraction,
                    budgetProgressPercent = usedPercent,
                    monthSpentFormatted = maskOrFormat(formatCompactKzt(monthSpent)),
                    monthBudgetFormatted = maskOrFormat(formatCompactKzt(totalBudget)),
                    daysRemaining = daysRemaining,
                    reserveDays = reserveDays,
                    topCategories = topCategories,
                    shortLabel = shortLabel,
                    addExpenseLabel = addExpenseLabel,
                    analyticsLabel = analyticsLabel,
                    limitLabel = limitLabel,
                    budgetLabel = budgetLabel,
                    reserveLabel = reserveLabel,
                    daysSuffix = daysSuffix,
                    noExpensesLabel = noExpensesLabel
                )
            } else {
                val liquidBalance = accounts
                    .filter { !it.isArchived && it.type in setOf("CHECKING", "CASH", "CARD", "DEBIT_CARD") }
                    .sumOf { toKzt(it.balance, it.currency) }
                val safeLiquid = maxOf(0.0, liquidBalance - pendingInstallmentsKzt)
                val daily = safeLiquid / daysRemaining
                val referencePool = maxOf(safeLiquid + monthSpent, monthIncome, 1.0)
                val usedFraction = if (monthSpent > 0.0) (monthSpent / referencePool).toFloat().coerceIn(0f, 1f) else 0f
                val usedPercent = (usedFraction * 100f).roundToInt()
                val reserveDays = if (dailyAverageBurn > 0.0) {
                    (safeLiquid / dailyAverageBurn).roundToInt().coerceAtLeast(0)
                } else {
                    daysRemaining
                }
                val isOverBudget = liquidBalance <= 0.0 && monthSpent > 0.0
                val statusLabel = if (isOverBudget) {
                    when (language) {
                        AppLanguage.KAZAKH -> "Тапшылық"
                        AppLanguage.RUSSIAN -> "Дефицит"
                        AppLanguage.ENGLISH -> "Deficit"
                    }
                } else {
                    when (language) {
                        AppLanguage.KAZAKH -> "Қалыпты"
                        AppLanguage.RUSSIAN -> "В норме"
                        AppLanguage.ENGLISH -> "On track"
                    }
                }

                SafeToSpendData(
                    amountFormatted = maskOrFormat("${MoneyMath.formatMoney(daily)} ₸"),
                    title = titleToday,
                    subtitle = subtitleDaysLeft,
                    compactAmountFormatted = maskOrFormat(formatCompactKzt(daily)),
                    dailyLimitFormatted = maskOrFormat(formatCompactKzt(daily)),
                    statusLabel = statusLabel,
                    isOverBudget = isOverBudget,
                    isWarningPace = false,
                    budgetUsedFraction = usedFraction,
                    budgetProgressPercent = usedPercent,
                    monthSpentFormatted = maskOrFormat(formatCompactKzt(monthSpent)),
                    monthBudgetFormatted = maskOrFormat(formatCompactKzt(referencePool)),
                    daysRemaining = daysRemaining,
                    reserveDays = reserveDays,
                    topCategories = topCategories,
                    shortLabel = shortLabel,
                    addExpenseLabel = addExpenseLabel,
                    analyticsLabel = analyticsLabel,
                    limitLabel = limitLabel,
                    budgetLabel = budgetLabel,
                    reserveLabel = reserveLabel,
                    daysSuffix = daysSuffix,
                    noExpensesLabel = noExpensesLabel
                )
            }
        } catch (_: Exception) {
            SafeToSpendData(
                amountFormatted = "0 ₸",
                title = "Доступно",
                subtitle = "Обновите приложение",
                compactAmountFormatted = "0 ₸",
                dailyLimitFormatted = "0 ₸",
                statusLabel = "Нет данных"
            )
        }
    }

    private fun buildLaunchIntent(context: Context, extraAction: String? = null): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when (extraAction) {
                ACTION_QUICK_ADD -> putExtra("EXTRA_ACTION_RAPID_EXPENSE", true)
                ACTION_ANALYTICS -> putExtra("shortcut_action", "analytics")
            }
        }
    }

    @Composable
    private fun SafeToSpendWidgetContent(
        context: Context,
        data: SafeToSpendData,
        layoutTier: WidgetLayoutTier
    ) {
        val openAppAction = actionStartActivityIntent(buildLaunchIntent(context))
        val quickAddAction = actionStartActivityIntent(buildLaunchIntent(context, ACTION_QUICK_ADD))
        val analyticsAction = actionStartActivityIntent(buildLaunchIntent(context, ACTION_ANALYTICS))

        val statusBgColor: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.errorContainer
            data.isWarningPace -> WarningBadgeBg
            else -> HealthyBadgeBg
        }
        val statusTextColor: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.onErrorContainer
            data.isWarningPace -> WarningBadgeText
            else -> HealthyBadgeText
        }
        val progressTint: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.error
            data.isWarningPace -> WarningProgressTint
            else -> GlanceTheme.colors.primary
        }

        when (layoutTier) {
            WidgetLayoutTier.MICRO_PILL -> {
                MicroPillWidgetLayout(
                    data = data,
                    onClickAction = openAppAction
                )
            }
            WidgetLayoutTier.SMALL_SQUARE -> {
                SmallSquareWidgetLayout(
                    data = data,
                    statusBgColor = statusBgColor,
                    statusTextColor = statusTextColor,
                    onClickAction = openAppAction
                )
            }
            WidgetLayoutTier.WIDE_BAR -> {
                WideBarWidgetLayout(
                    data = data,
                    onClickAction = openAppAction,
                    quickAddAction = quickAddAction
                )
            }
            WidgetLayoutTier.MEDIUM_CARD -> {
                MediumCardWidgetLayout(
                    data = data,
                    statusBgColor = statusBgColor,
                    statusTextColor = statusTextColor,
                    onClickAction = openAppAction,
                    quickAddAction = quickAddAction
                )
            }
            WidgetLayoutTier.LARGE_CARD -> {
                LargeCardWidgetLayout(
                    data = data,
                    statusBgColor = statusBgColor,
                    statusTextColor = statusTextColor,
                    progressTint = progressTint,
                    onClickAction = openAppAction,
                    quickAddAction = quickAddAction
                )
            }
            WidgetLayoutTier.EXPANDED_DASHBOARD -> {
                ExpandedDashboardWidgetLayout(
                    data = data,
                    statusBgColor = statusBgColor,
                    statusTextColor = statusTextColor,
                    progressTint = progressTint,
                    onClickAction = openAppAction,
                    quickAddAction = quickAddAction,
                    analyticsAction = analyticsAction
                )
            }
        }
    }

    /**
     * Custom M3 Expressive pill action button avoiding Android `Button` internal padding/minWidth
     * clipping on compact Glance widget sizes.
     */
    @Composable
    private fun WidgetPillAction(
        text: String,
        onClick: androidx.glance.action.Action,
        backgroundColor: ColorProvider,
        contentColor: ColorProvider,
        modifier: GlanceModifier = GlanceModifier,
        fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
        cornerRadiusDp: androidx.compose.ui.unit.Dp = 16.dp
    ) {
        Box(
            modifier = modifier
                .background(backgroundColor)
                .cornerRadius(cornerRadiusDp)
                .clickable(onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = TextStyle(
                    color = contentColor,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }

    @Composable
    private fun MicroPillWidgetLayout(
        data: SafeToSpendData,
        onClickAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetCardSurface)
                .cornerRadius(20.dp)
                .clickable(onClickAction)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalAlignment = Alignment.Vertical.CenterVertically) {
                Text(
                    text = data.shortLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
                Text(
                    text = data.compactAmountFormatted,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun SmallSquareWidgetLayout(
        data: SafeToSpendData,
        statusBgColor: ColorProvider,
        statusTextColor: ColorProvider,
        onClickAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetCardSurface)
                .cornerRadius(22.dp)
                .clickable(onClickAction)
                .padding(10.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Box(
                    modifier = GlanceModifier
                        .background(statusBgColor)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = data.statusLabel,
                        style = TextStyle(
                            color = statusTextColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = data.shortLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(2.dp))

                Text(
                    text = data.compactAmountFormatted,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun WideBarWidgetLayout(
        data: SafeToSpendData,
        onClickAction: androidx.glance.action.Action,
        quickAddAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetCardSurface)
                .cornerRadius(20.dp)
                .clickable(onClickAction)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = data.title.uppercase(),
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = data.amountFormatted,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                WidgetPillAction(
                    text = "+",
                    onClick = quickAddAction,
                    backgroundColor = GlanceTheme.colors.primary,
                    contentColor = GlanceTheme.colors.onPrimary,
                    modifier = GlanceModifier.width(36.dp).height(36.dp),
                    fontSize = 18.sp,
                    cornerRadiusDp = 18.dp
                )
            }
        }
    }

    @Composable
    private fun MediumCardWidgetLayout(
        data: SafeToSpendData,
        statusBgColor: ColorProvider,
        statusTextColor: ColorProvider,
        onClickAction: androidx.glance.action.Action,
        quickAddAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetCardSurface)
                .cornerRadius(24.dp)
                .clickable(onClickAction)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = data.shortLabel.uppercase(),
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(statusBgColor)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = data.statusLabel,
                            style = TextStyle(
                                color = statusTextColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = data.amountFormatted,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = "${data.limitLabel}: ${data.dailyLimitFormatted}",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    WidgetPillAction(
                        text = data.addExpenseLabel,
                        onClick = quickAddAction,
                        backgroundColor = GlanceTheme.colors.primary,
                        contentColor = GlanceTheme.colors.onPrimary,
                        modifier = GlanceModifier.height(30.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 15.dp
                    )
                }
            }
        }
    }

    @Composable
    private fun LargeCardWidgetLayout(
        data: SafeToSpendData,
        statusBgColor: ColorProvider,
        statusTextColor: ColorProvider,
        progressTint: ColorProvider,
        onClickAction: androidx.glance.action.Action,
        quickAddAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetCardSurface)
                .cornerRadius(26.dp)
                .clickable(onClickAction)
                .padding(14.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = data.title.uppercase(),
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(statusBgColor)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = data.statusLabel,
                            style = TextStyle(
                                color = statusTextColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Text(
                    text = data.amountFormatted,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = "${data.monthSpentFormatted} / ${data.monthBudgetFormatted}",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "${data.budgetProgressPercent}%",
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                LinearProgressIndicator(
                    progress = data.budgetUsedFraction,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .cornerRadius(4.dp),
                    color = progressTint,
                    backgroundColor = WidgetTrackSurface
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = "${data.reserveLabel}: ${data.reserveDays} ${data.daysSuffix} • ${data.daysRemaining} ${data.daysSuffix}",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetPillAction(
                        text = data.addExpenseLabel,
                        onClick = quickAddAction,
                        backgroundColor = GlanceTheme.colors.primary,
                        contentColor = GlanceTheme.colors.onPrimary,
                        modifier = GlanceModifier.height(30.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 15.dp
                    )
                }
            }
        }
    }

    @Composable
    private fun ExpandedDashboardWidgetLayout(
        data: SafeToSpendData,
        statusBgColor: ColorProvider,
        statusTextColor: ColorProvider,
        progressTint: ColorProvider,
        onClickAction: androidx.glance.action.Action,
        quickAddAction: androidx.glance.action.Action,
        analyticsAction: androidx.glance.action.Action
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetExpandedSurface)
                .cornerRadius(28.dp)
                .clickable(onClickAction)
                .padding(14.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Text(
                        text = data.title.uppercase(),
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(statusBgColor)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${data.statusLabel} • ${data.budgetProgressPercent}%",
                            style = TextStyle(
                                color = statusTextColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.Bottom
                ) {
                    Text(
                        text = data.amountFormatted,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "${data.reserveLabel}: ${data.reserveDays} ${data.daysSuffix}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                LinearProgressIndicator(
                    progress = data.budgetUsedFraction,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .cornerRadius(3.dp),
                    color = progressTint,
                    backgroundColor = WidgetTrackSurface
                )

                Spacer(modifier = GlanceModifier.height(3.dp))

                Text(
                    text = "${data.budgetLabel}: ${data.monthSpentFormatted} / ${data.monthBudgetFormatted}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                if (data.topCategories.isNotEmpty()) {
                    data.topCategories.take(2).forEach { cat ->
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            Text(
                                text = cat.name,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurface,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = "${cat.amountFormatted} (${cat.sharePercent}%)",
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${data.noExpensesLabel} • ${data.daysRemaining} ${data.daysSuffix}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    WidgetPillAction(
                        text = data.addExpenseLabel,
                        onClick = quickAddAction,
                        backgroundColor = GlanceTheme.colors.primary,
                        contentColor = GlanceTheme.colors.onPrimary,
                        modifier = GlanceModifier.defaultWeight().height(32.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 16.dp
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetPillAction(
                        text = data.analyticsLabel,
                        onClick = analyticsAction,
                        backgroundColor = GlanceTheme.colors.primaryContainer,
                        contentColor = GlanceTheme.colors.onPrimaryContainer,
                        modifier = GlanceModifier.defaultWeight().height(32.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 16.dp
                    )
                }
            }
        }
    }
}

class SafeToSpendWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SafeToSpendGlanceWidget()
}
