package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.heuristics.LeakHunterEngine
import app.dapter.finance.domain.heuristics.LeakHunterReport
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.CashFlow26WeekHeatmapCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.CustomSpendingIntervalDialog
import app.dapter.finance.presentation.components.DistributionMode
import app.dapter.finance.presentation.components.FinancialHealthCard
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.M3LinearWavyProgressIndicator
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.RechartsMode
import app.dapter.finance.presentation.components.SpendingChartInterval
import app.dapter.finance.presentation.components.SpendingDateRange
import app.dapter.finance.presentation.components.calculateDailySpendingForRange
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.formatSignedCurrencyAmount
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.AnalyticsTabState
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.toAnalyticsTabState
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.brandCyan
import app.dapter.finance.ui.theme.brandViolet
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: MainUiState,
    onMonthSelected: (String) -> Unit = {},
    onCategorySelected: (Long?) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabState = remember(state) { state.toAnalyticsTabState() }
    AnalyticsScreen(
        state = tabState,
        onMonthSelected = onMonthSelected,
        onCategorySelected = onCategorySelected,
        onToggleDarkMode = onToggleDarkMode,
        onProfileAvatarClick = onProfileAvatarClick,
        onOpenMonthlyRecap = onOpenMonthlyRecap,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: AnalyticsTabState,
    onMonthSelected: (String) -> Unit = {},
    onCategorySelected: (Long?) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var selectedDay by remember { mutableStateOf<CashFlowDay?>(null) }
    val appLangCode = LocalAppStrings.current.language.code
    val appLocale = remember(appLangCode) { Locale.forLanguageTag(appLangCode) }
    val keyFormat = remember { SimpleDateFormat("yyyy-MM", Locale.US) }
    val fullMonthFormat = remember(appLocale) { SimpleDateFormat("LLLL yyyy", appLocale) }
    val shortMonthFormat = remember(appLocale) { SimpleDateFormat("LLLL", appLocale) }
    val ddMmFormat = remember(appLocale) { SimpleDateFormat("dd.MM", appLocale) }

    val activeMonthKey = state.analyticsSelectedMonthKey
        ?: state.sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
        ?: state.sixMonthComparison.lastOrNull()?.monthKey
        ?: state.currentMonthKey

    // Filter transactions locally by selectedAccountId (or all accounts when null)
    val accountFilteredTransactions = remember(state.transactions, selectedAccountId) {
        if (selectedAccountId == null) {
            state.transactions
        } else {
            state.transactions.filter { tx ->
                tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
            }
        }
    }

    // Parse month start and end bounds for activeMonthKey
    val (monthStartMs, monthEndMs, activeMonthFullName, activeMonthShortName) = remember(activeMonthKey, keyFormat, fullMonthFormat, shortMonthFormat) {
        val cal = Calendar.getInstance()
        try {
            keyFormat.parse(activeMonthKey)?.let { cal.time = it }
        } catch (_: Exception) {}

        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis

        val fullLabel = fullMonthFormat.format(cal.time)
        val shortLabel = shortMonthFormat.format(cal.time)

        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, maxDay)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endMs = cal.timeInMillis

        MonthWindow(startMs, endMs, fullLabel, shortLabel)
    }

    // Filtered monthly transactions for selected month & account
    val monthTransactions = remember(accountFilteredTransactions, monthStartMs, monthEndMs) {
        accountFilteredTransactions.filter {
            it.timestamp in monthStartMs..monthEndMs &&
                it.splitParentId == null &&
                !it.isExcludedFromAnalytics
        }
    }

    val monthExpenseTxs = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.EXPENSE }
    }

    val monthIncomeTxs = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.INCOME }
    }

    val totalMonthSpent = remember(monthExpenseTxs, state.exchangeRates, state.groupedChildrenMap) {
        monthExpenseTxs.sumOf { state.effectiveTxAmountInKzt(it) }
    }

    val totalMonthIncome = remember(monthIncomeTxs, state.exchangeRates, state.groupedChildrenMap) {
        monthIncomeTxs.sumOf { state.effectiveTxAmountInKzt(it) }
    }

    // Distribution items for the selected month & account (use precomputed background slices when unfiltered)
    val distributionItems = remember(
        selectedAccountId,
        state.precomputedDistributionItems,
        monthExpenseTxs,
        state.categories,
        state.exchangeRates,
        state.groupedChildrenMap,
        totalMonthSpent
    ) {
        if (selectedAccountId == null && state.precomputedDistributionItems != null) {
            state.precomputedDistributionItems
        } else if (totalMonthSpent <= 0.0) {
            emptyList()
        } else {
            val categoryMap = state.categories.associateBy { it.id }
            monthExpenseTxs.groupBy { it.categoryId }
                .mapNotNull { (catId, txs) ->
                    val cat = categoryMap[catId] ?: return@mapNotNull null
                    val sum = txs.sumOf { state.effectiveTxAmountInKzt(it) }
                    val pct = ((sum / totalMonthSpent) * 100.0).toFloat()
                    val avg = sum / txs.size
                    CategoryDistributionItem(
                        categoryId = catId,
                        categoryName = cat.name,
                        colorHex = cat.colorHex,
                        iconName = cat.iconName,
                        amount = sum,
                        percentage = pct,
                        transactionCount = txs.size,
                        averageAmount = avg
                    )
                }
                .sortedByDescending { it.amount }
        }
    }

    val computeSubcategoryDistribution: () -> List<SubcategoryDistributionItem> = {
        if (totalMonthSpent <= 0.0) {
            emptyList()
        } else {
            val subcategoryMap = state.subcategories.associateBy { it.id }
            val subsByCategory = state.subcategories.groupBy { it.categoryId }
            val categoryMap = state.categories.associateBy { it.id }
            val merchantSubIdCache = mutableMapOf<Pair<Long, String>, Long?>()
            monthExpenseTxs.groupBy { tx ->
                val cacheKey = Pair(tx.categoryId, tx.merchant.lowercase().trim())
                val resolvedSubId = tx.subcategoryId ?: merchantSubIdCache.getOrPut(cacheKey) {
                    val catSubs = subsByCategory[tx.categoryId].orEmpty()
                    if (catSubs.isEmpty()) null
                    else {
                        val parentCat = categoryMap[tx.categoryId]
                        app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                            merchant = tx.merchant,
                            rawDetails = tx.rawNotificationText ?: tx.note,
                            type = tx.type,
                            availableCategories = listOfNotNull(parentCat),
                            availableSubcategories = catSubs
                        ).subcategoryId
                    }
                }
                resolvedSubId to tx.categoryId
            }
                .map { (key, txs) ->
                    val (subId, catId) = key
                    val parentCat = categoryMap[catId]
                    val sub = subId?.let { subcategoryMap[it] }
                    val subName = sub?.name ?: "Без подкатегории"
                    val catName = parentCat?.name ?: "Другое"
                    val colorHex = parentCat?.colorHex ?: "#8E8E93"
                    val iconName = if (!sub?.iconName.isNullOrBlank()) sub!!.iconName else (parentCat?.iconName ?: "category")
                    val sum = txs.sumOf { state.effectiveTxAmountInKzt(it) }
                    val pct = ((sum / totalMonthSpent) * 100.0).toFloat()
                    val avg = sum / txs.size
                    SubcategoryDistributionItem(
                        subcategoryId = subId,
                        subcategoryName = subName,
                        categoryId = catId,
                        categoryName = catName,
                        colorHex = colorHex,
                        iconName = iconName,
                        amount = sum,
                        percentage = pct,
                        transactionCount = txs.size,
                        averageAmount = avg
                    )
                }
                .sortedByDescending { it.amount }
        }
    }

    // Offload heavy account-filtered CategoryClassifier passes to Dispatchers.Default while keeping
    // precomputed / small datasets instant on first frame.
    val initialSubcategoryItems = remember(
        selectedAccountId,
        state.precomputedSubcategoryDistributionItems,
        monthExpenseTxs,
        state.categories,
        state.subcategories,
        state.exchangeRates,
        state.groupedChildrenMap,
        totalMonthSpent
    ) {
        when {
            selectedAccountId == null && state.precomputedSubcategoryDistributionItems != null ->
                state.precomputedSubcategoryDistributionItems
            monthExpenseTxs.size <= 30 -> computeSubcategoryDistribution()
            else -> emptyList()
        }
    }

    val subcategoryDistributionItems by produceState(
        initialValue = initialSubcategoryItems,
        selectedAccountId,
        state.precomputedSubcategoryDistributionItems,
        monthExpenseTxs,
        state.categories,
        state.subcategories,
        state.exchangeRates,
        state.groupedChildrenMap,
        totalMonthSpent
    ) {
        value = when {
            selectedAccountId == null && state.precomputedSubcategoryDistributionItems != null ->
                state.precomputedSubcategoryDistributionItems
            monthExpenseTxs.size <= 30 -> initialSubcategoryItems
            else -> withContext(Dispatchers.Default) { computeSubcategoryDistribution() }
        }
    }

    val currentDayOfMonth = remember(activeMonthKey, keyFormat) {
        val nowCal = Calendar.getInstance()
        val nowKey = keyFormat.format(nowCal.time)
        if (activeMonthKey == nowKey) {
            nowCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        } else {
            val cal = Calendar.getInstance()
            try {
                keyFormat.parse(activeMonthKey)?.let { cal.time = it }
            } catch (_: Exception) {}
            cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        }
    }

    val dailyAverage = remember(totalMonthSpent, currentDayOfMonth) {
        totalMonthSpent / currentDayOfMonth.coerceAtLeast(1)
    }

    val topCategoryItem = distributionItems.firstOrNull()

    // CashFlowDays (28 days) computed in single pass O(N + 28) with zero Calendar churn
    val filteredCashFlowDays = remember(accountFilteredTransactions, state.exchangeRates, ddMmFormat) {
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMidnight = todayCal.timeInMillis
        val dayDurationMs = 86_400_000L
        val windowStartMs = todayMidnight - 27 * dayDurationMs
        val windowEndMs = todayMidnight + dayDurationMs

        val incomes = DoubleArray(28)
        val expenses = DoubleArray(28)

        for (tx in accountFilteredTransactions) {
            val ts = tx.timestamp
            if (ts in windowStartMs until windowEndMs) {
                val dayIdx = ((ts - windowStartMs) / dayDurationMs).toInt().coerceIn(0, 27)
                val amount = state.txAmountInKzt(tx)
                if (tx.type == TransactionType.INCOME) {
                    incomes[dayIdx] += amount
                } else if (tx.type == TransactionType.EXPENSE) {
                    expenses[dayIdx] += amount
                }
            }
        }

        val dayCal = Calendar.getInstance()
        val days = ArrayList<CashFlowDay>(28)
        for (i in 0..27) {
            val dayStart = windowStartMs + i * dayDurationMs
            dayCal.timeInMillis = dayStart
            val inc = incomes[i]
            val exp = expenses[i]
            days.add(
                CashFlowDay(
                    dateString = ddMmFormat.format(dayCal.time),
                    dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                    income = inc,
                    expense = exp,
                    netFlow = inc - exp
                )
            )
        }
        days
    }

    val filteredBalance = remember(state.accounts, selectedAccountId, state.exchangeRates, state.totalBalance) {
        if (selectedAccountId == null) {
            state.totalBalance
        } else {
            state.accounts.firstOrNull { it.id == selectedAccountId }?.let { state.accountBalanceInKzt(it) } ?: 0.0
        }
    }

    val filteredSavingsRate = remember(totalMonthIncome, totalMonthSpent, state.savingsRate) {
        if (totalMonthIncome > 0) {
            ((totalMonthIncome - totalMonthSpent) / totalMonthIncome * 100.0).coerceIn(-100.0, 100.0)
        } else {
            state.savingsRate
        }
    }

    val leakHunterReport = remember(selectedAccountId, accountFilteredTransactions, state.categories, state.leakHunterReport) {
        if (selectedAccountId == null) {
            state.leakHunterReport
        } else {
            val categoryNames = state.categories.associate { it.id to it.name }
            LeakHunterEngine.analyze(accountFilteredTransactions) { catId ->
                categoryNames[catId] ?: "Прочее"
            }
        }
    }

    val onHeaderMonthSelected = remember(onMonthSelected, tactile) {
        { key: String ->
            tactile.onToggle()
            onMonthSelected(key)
        }
    }
    val onChipAccountSelected = remember(tactile) {
        { id: Long? ->
            tactile.onToggle()
            selectedAccountId = id
        }
    }
    val onRecapClick = remember(onOpenMonthlyRecap, tactile) {
        {
            tactile.onClick()
            onOpenMonthlyRecap()
        }
    }
    val onDaySelectedCb = remember { { day: CashFlowDay -> selectedDay = day } }
    val onDistCategorySelected = remember(onCategorySelected, tactile) {
        { id: Long? ->
            tactile.onToggle()
            onCategorySelected(id)
        }
    }
    val onHeatmapDayClick = remember(tactile) {
        { day: CashFlowDay ->
            tactile.onToggle()
            selectedDay = if (selectedDay == day) null else day
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        M3LinearLoadingIndicator(visible = state.isLoading)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("analytics_screen"),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = 110.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Header: "Analytics" bold title + Month selector pill dropdown + ProfileAvatarButton
            item(key = "analytics_header", contentType = "header") {
                AnalyticsTopHeader(
                    activeMonthLabel = activeMonthFullName,
                    months = state.sixMonthComparison,
                    activeMonthKey = activeMonthKey,
                    userProfile = state.userProfile,
                    onMonthSelected = onHeaderMonthSelected,
                    onProfileAvatarClick = onProfileAvatarClick,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 2. Account Filter Chips row (LazyRow with stable key & contentType)
            item(key = "analytics_account_chips", contentType = "account_chips") {
                AccountFilterChipsRow(
                    accounts = state.accounts,
                    selectedAccountId = selectedAccountId,
                    onAccountSelected = onChipAccountSelected
                )
            }

            // 2b. Monthly Wrapped Recap Entry Card (PDF & PNG Export)
            item(key = "analytics_monthly_recap", contentType = "recap_banner") {
                val strings = LocalAppStrings.current
                val recapTitle = when (strings.language) {
                    AppLanguage.KAZAKH -> "Ай қорытындысы"
                    AppLanguage.RUSSIAN -> "Итоги месяца"
                    AppLanguage.ENGLISH -> "Monthly Recap"
                }
                val recapSubtitle = when (strings.language) {
                    AppLanguage.KAZAKH -> "$activeMonthFullName карточкалары + PNG және PDF экспорт"
                    AppLanguage.RUSSIAN -> "Карточки за $activeMonthFullName + экспорт в PNG и PDF"
                    AppLanguage.ENGLISH -> "Cards for $activeMonthFullName + PNG & PDF export"
                }
                val openLabel = when (strings.language) {
                    AppLanguage.KAZAKH -> "Ашу"
                    AppLanguage.RUSSIAN -> "Открыть"
                    AppLanguage.ENGLISH -> "Open"
                }
                Surface(
                    onClick = onRecapClick,
                    shape = DapterShapes.largeIncreased,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .testTag("open_monthly_recap_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = recapTitle,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = recapSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = DapterShapes.medium,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = openLabel,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 3. 3 Summary Metric Cards row
            item(key = "analytics_kpi_row", contentType = "kpi_row") {
                AnalyticsSummaryKpiRow(
                    totalSpent = totalMonthSpent,
                    categoryCount = distributionItems.size.coerceAtLeast(state.categories.size.coerceAtMost(10)),
                    activeCategoriesWithSpend = distributionItems.size,
                    dailyAvg = dailyAverage,
                    dayNumber = currentDayOfMonth,
                    topCategoryName = topCategoryItem?.categoryName ?: "—",
                    topCategoryShare = topCategoryItem?.percentage?.roundToInt() ?: 0,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 4. Card 1: Daily Spending Habits
            item(key = "analytics_daily_habits", contentType = "daily_habits_card") {
                EnhancedDailySpendingHabitsCard(
                    cashFlowDays = filteredCashFlowDays,
                    allTransactions = accountFilteredTransactions,
                    exchangeRates = state.exchangeRates,
                    onDaySelected = onDaySelectedCb,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 5. Card 2: Distribution (Donut Chart + Category Progress Bars)
            item(key = "analytics_distribution", contentType = "distribution_card") {
                EnhancedDistributionCard(
                    items = distributionItems,
                    subcategoryItems = subcategoryDistributionItems,
                    totalCategoriesCount = state.categories.size.coerceAtLeast(distributionItems.size),
                    monthShortName = activeMonthShortName,
                    totalExpense = totalMonthSpent,
                    selectedCategoryId = state.analyticsSelectedCategoryId,
                    onCategorySelected = onDistCategorySelected,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 6. Card 3: Радар утечек и привычек (LeakHunterCard)
            item(key = "analytics_leak_hunter", contentType = "leak_hunter_card") {
                EnhancedLeakHunterSectionCard(
                    report = leakHunterReport,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 7. Card 4: Симулятор «Что, если?» (ScenarioSandboxCard)
            item(key = "analytics_scenario_sandbox", contentType = "scenario_sandbox_card") {
                EnhancedScenarioSandboxSectionCard(
                    transactions = accountFilteredTransactions,
                    categories = state.categories,
                    goals = state.goals,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 8. Card 5: CASH FLOW HEATMAP + FINANCIAL HEALTH
            item(key = "analytics_cashflow_health", contentType = "cashflow_health_card") {
                CashFlowAndHealthCombinedCard(
                    cashFlowDays = filteredCashFlowDays,
                    transactions = accountFilteredTransactions,
                    selectedDay = selectedDay,
                    onDayClick = onHeatmapDayClick,
                    monthlyIncome = if (totalMonthIncome > 0) totalMonthIncome else state.monthlyIncome,
                    monthlyExpense = if (totalMonthSpent > 0) totalMonthSpent else state.monthlyExpense,
                    totalBalance = filteredBalance,
                    savingsRate = filteredSavingsRate,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

private data class MonthWindow(
    val startMs: Long,
    val endMs: Long,
    val fullLabel: String,
    val shortLabel: String
)

// ============================================================================
// 1. TOP HEADER (Localized Title + Month Dropdown Pill + ProfileAvatarButton)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyticsTopHeader(
    activeMonthLabel: String,
    months: List<MonthlyComparisonData>,
    activeMonthKey: String,
    userProfile: app.dapter.finance.data.local.UserProfile,
    onMonthSelected: (String) -> Unit,
    onProfileAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowRow(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.navAnalytics,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box {
                Surface(
                    onClick = { menuExpanded = true },
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("analytics_month_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = activeMonthLabel,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = when (strings.language) {
                                AppLanguage.KAZAKH -> "Айды таңдау"
                                AppLanguage.RUSSIAN -> "Выбрать месяц"
                                AppLanguage.ENGLISH -> "Select Month"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val reversedMonths = remember(months) { months.reversed() }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = DapterShapes.large,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    reversedMonths.forEach { monthItem ->
                        val label = "${monthItem.monthLabel} ${monthItem.year}"
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    style = if (monthItem.monthKey == activeMonthKey) {
                                        MaterialTheme.typography.bodyMediumEmphasized
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = if (monthItem.monthKey == activeMonthKey) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onMonthSelected(monthItem.monthKey)
                            }
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            app.dapter.finance.presentation.components.AiChatHeaderButton(
                tab = app.dapter.finance.presentation.viewmodel.NavTab.ANALYTICS
            )
            ProfileAvatarButton(
                userProfile = userProfile,
                onClick = onProfileAvatarClick
            )
        }
    }
}

// ============================================================================
// 2. ACCOUNT FILTER CHIPS ROW
// ============================================================================
@Composable
private fun AccountFilterChipsRow(
    accounts: List<Account>,
    selectedAccountId: Long?,
    onAccountSelected: (Long?) -> Unit
) {
    val strings = LocalAppStrings.current
    val allAccountsLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Барлық шоттар"
        AppLanguage.RUSSIAN -> "Все счета"
        AppLanguage.ENGLISH -> "All Accounts"
    }
    val onAllClick = remember(onAccountSelected) { { onAccountSelected(null) } }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "analytics_chip_all", contentType = "account_chip") {
            val isAllSelected = selectedAccountId == null
            Surface(
                onClick = onAllClick,
                shape = PillShape,
                color = if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("analytics_account_chip_all")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isAllSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = allAccountsLabel,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = if (isAllSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        itemsIndexed(
            items = accounts,
            key = { _, account -> "analytics_chip_${account.id}" },
            contentType = { _, _ -> "account_chip" }
        ) { _, account ->
            val isSelected = selectedAccountId == account.id
            val isDark = isDapterDarkTheme()
            val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLow
            val bankColor = remember(account) { CategoryVisualRegistry.getBankColor(account) }
            val bankContainer = remember(bankColor, surfaceBase, isDark) {
                CategoryVisualRegistry.getContainerColor(bankColor, surfaceBase, isDark)
            }
            val (pillBg, dotColor, textColor) = if (isSelected) {
                Triple(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onPrimary,
                    MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Triple(
                    bankContainer,
                    bankColor,
                    MaterialTheme.colorScheme.onSurface
                )
            }
            val onChipClick = remember(onAccountSelected, account.id, isSelected) {
                { onAccountSelected(if (isSelected) null else account.id) }
            }

            Surface(
                onClick = onChipClick,
                shape = PillShape,
                color = pillBg,
                border = if (isSelected) {
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    null
                },
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("analytics_account_chip_${account.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BankBrandLogo(
                        bankBrand = account.bankBrand,
                        size = 18.dp
                    )
                    Text(
                        text = account.name.ifBlank { account.bankBrand.displayName },
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = textColor,
                        maxLines = 1
                    )
                    val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                    Text(
                        text = app.dapter.finance.presentation.components.formatAccountBalance(account.balance, account.currency, isPrivacyHidden),
                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. 3 SUMMARY METRIC CARDS ROW
// ============================================================================
@Composable
private fun AnalyticsSummaryKpiRow(
    totalSpent: Double,
    categoryCount: Int,
    activeCategoriesWithSpend: Int,
    dailyAvg: Double,
    dayNumber: Int,
    topCategoryName: String,
    topCategoryShare: Int,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val totalSpentTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Жалпы шығыс"
        AppLanguage.RUSSIAN -> "Всего трат"
        AppLanguage.ENGLISH -> "Total spent"
    }
    val dailyAvgTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Күндік орташа"
        AppLanguage.RUSSIAN -> "В среднем/д"
        AppLanguage.ENGLISH -> "Daily avg"
    }
    val topExpenseTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Топ шығыс"
        AppLanguage.RUSSIAN -> "Топ расход"
        AppLanguage.ENGLISH -> "Top expense"
    }
    val dayLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "$dayNumber-күн"
        AppLanguage.RUSSIAN -> "День $dayNumber"
        AppLanguage.ENGLISH -> "Day $dayNumber"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Total spent
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = totalSpentTitle,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${numberFmt.format(totalSpent.roundToInt())} ₸",
                    style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                val catDisplayCount = activeCategoriesWithSpend
                Text(
                    text = "$catDisplayCount ${strings.categoriesLabel}",
                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Card 2: Daily avg
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dailyAvgTitle,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${numberFmt.format(dailyAvg.roundToInt())} ₸",
                    style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Card 3: Top expense
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = topExpenseTitle,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                val cleanCatName = strings.localizeCategory(topCategoryName)
                    .substringBefore(" ")
                    .ifBlank { topCategoryName }
                Text(
                    text = cleanCatName,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.percentOfTotal(topCategoryShare),
                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ============================================================================
// 4. CARD 1: DAILY SPENDING HABITS (M3 Expressive Trajectory + Capsule Bars)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnhancedDailySpendingHabitsCard(
    cashFlowDays: List<CashFlowDay>,
    allTransactions: List<Transaction>,
    exchangeRates: Map<String, Double>,
    onDaySelected: ((CashFlowDay) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var spendingRange by remember { mutableStateOf(SpendingDateRange.createWeekly()) }
    var rechartsMode by remember { mutableStateOf(RechartsMode.AREA) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var isExpanded by rememberSaveable(key = "analytics_daily_spending_habits_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "daily_spending_habits_chevron"
    )

    val visibleDays = remember(cashFlowDays, allTransactions, spendingRange, exchangeRates) {
        if (allTransactions.isNotEmpty()) {
            calculateDailySpendingForRange(
                transactions = allTransactions,
                startMs = spendingRange.startMs,
                endMs = spendingRange.endMs,
                exchangeRates = if (exchangeRates.isNotEmpty()) exchangeRates else CurrencyRateService.DEFAULT_RATES
            )
        } else if (cashFlowDays.isNotEmpty()) {
            when (spendingRange.interval) {
                SpendingChartInterval.WEEKLY -> cashFlowDays.takeLast(7)
                SpendingChartInterval.MONTHLY -> cashFlowDays.takeLast(30)
                SpendingChartInterval.CUSTOM -> {
                    val count = spendingRange.dayCount.coerceIn(1, cashFlowDays.size)
                    cashFlowDays.takeLast(count)
                }
            }
        } else {
            emptyList()
        }
    }

    val totalExpenses = remember(visibleDays) { visibleDays.sumOf { it.expense } }
    val avgExpense = remember(visibleDays, totalExpenses) {
        if (visibleDays.isNotEmpty()) totalExpenses / visibleDays.size else 0.0
    }
    val maxExpense = remember(visibleDays) {
        val maxVal = visibleDays.maxOfOrNull { it.expense } ?: 0.0
        if (maxVal <= 0.0) 10000.0 else maxVal
    }
    val peakActualExpense = remember(visibleDays) {
        visibleDays.maxOfOrNull { it.expense } ?: 0.0
    }
    val zeroSpendDays = remember(visibleDays) { visibleDays.count { it.expense <= 10.0 } }

    val weekdayExpense = remember(visibleDays) {
        visibleDays.filterIndexed { index, _ -> (index % 7) in 0..4 }.let { list ->
            if (list.isNotEmpty()) list.sumOf { it.expense } / list.size else 0.0
        }
    }
    val weekendExpense = remember(visibleDays) {
        visibleDays.filterIndexed { index, _ -> (index % 7) in 5..6 }.let { list ->
            if (list.isNotEmpty()) list.sumOf { it.expense } / list.size else 0.0
        }
    }

    val chartProgressAnim = remember { Animatable(if (animatorsEnabled) 0f else 1f) }
    val chartTweenSpec = ExpressiveMotionTokens.effectsTween<Float>(durationMillis = 650)
    LaunchedEffect(spendingRange, rechartsMode, animatorsEnabled) {
        if (!animatorsEnabled) {
            chartProgressAnim.snapTo(1f)
        } else {
            chartProgressAnim.snapTo(0f)
            chartProgressAnim.animateTo(1f, animationSpec = chartTweenSpec)
        }
    }
    val chartProgress = chartProgressAnim.value

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_spending_habits_card"),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.dailyHabitsTitle,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Mode toggles pill
                    Surface(
                        shape = DapterShapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = DapterShapes.small,
                                color = if (rechartsMode == RechartsMode.AREA) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    Color.Transparent
                                },
                                shadowElevation = 0.dp,
                                onClick = {
                                    tactile.onToggle()
                                    rechartsMode = RechartsMode.AREA
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                        contentDescription = strings.areaView,
                                        tint = if (rechartsMode == RechartsMode.AREA) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = DapterShapes.small,
                                color = if (rechartsMode == RechartsMode.BAR) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    Color.Transparent
                                },
                                shadowElevation = 0.dp,
                                onClick = {
                                    tactile.onToggle()
                                    rechartsMode = RechartsMode.BAR
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = strings.columnView,
                                        tint = if (rechartsMode == RechartsMode.BAR) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("collapse_toggle_analytics_daily_spending_habits")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }

            val expandEnter = if (animatorsEnabled) {
                fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
            } else {
                EnterTransition.None
            }
            val expandExit = if (animatorsEnabled) {
                fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
            } else {
                ExitTransition.None
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

                    // Segmented Selector: Weekly | Monthly | Custom
                    val intervalItems = remember(strings) {
                        listOf(
                            M3ButtonGroupItem(
                                value = SpendingChartInterval.WEEKLY,
                                label = strings.weeklyTab,
                                testTag = "interval_tab_weekly"
                            ),
                            M3ButtonGroupItem(
                                value = SpendingChartInterval.MONTHLY,
                                label = strings.monthlyTab,
                                testTag = "interval_tab_monthly"
                            ),
                            M3ButtonGroupItem(
                                value = SpendingChartInterval.CUSTOM,
                                label = strings.customTab,
                                icon = Icons.Default.EditCalendar,
                                testTag = "interval_tab_custom"
                            )
                        )
                    }
                    M3ExpressiveConnectedButtonGroup(
                        items = intervalItems,
                        selectedValue = spendingRange.interval,
                        onValueSelected = { interval ->
                            selectedIndex = null
                            when (interval) {
                                SpendingChartInterval.WEEKLY -> spendingRange = SpendingDateRange.createWeekly()
                                SpendingChartInterval.MONTHLY -> spendingRange = SpendingDateRange.createMonthly()
                                SpendingChartInterval.CUSTOM -> showCustomDialog = true
                            }
                        },
                        height = 48.dp,
                        showCheckmarkOnSelected = false
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Active Date Range Row
                    Surface(
                        onClick = {
                            tactile.onClick()
                            showCustomDialog = true
                        },
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("active_date_range_badge")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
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
                                Spacer(modifier = Modifier.width(8.dp))
                                val appLocale = remember(strings.language) { Locale.forLanguageTag(strings.language.code) }
                                val localizedRangeLabel = remember(spendingRange.startMs, spendingRange.endMs, spendingRange.interval, appLocale) {
                                    val pattern = if (spendingRange.interval == SpendingChartInterval.CUSTOM) "dd MMM yyyy" else "dd MMM"
                                    val df = SimpleDateFormat(pattern, appLocale)
                                    "${df.format(Date(spendingRange.startMs))} – ${df.format(Date(spendingRange.endMs))}"
                                }
                                Text(
                                    text = localizedRangeLabel,
                                    style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                val localizedDaysBadge = when (strings.language) {
                                    AppLanguage.KAZAKH -> "${spendingRange.dayCount} күн"
                                    AppLanguage.RUSSIAN -> "${spendingRange.dayCount} дн"
                                    AppLanguage.ENGLISH -> "${spendingRange.dayCount}D"
                                }
                                Text(
                                    text = localizedDaysBadge,
                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 3 Stat Boxes: DAILY AVG | PEAK DAY | ZERO SPEND
                    val dailyAvgHeader = when (strings.language) {
                        AppLanguage.KAZAKH -> "КҮНДІК ОРТА"
                        AppLanguage.RUSSIAN -> "СРЕДН. / ДЕНЬ"
                        AppLanguage.ENGLISH -> "DAILY AVG"
                    }
                    val peakDayHeader = when (strings.language) {
                        AppLanguage.KAZAKH -> "ШЫҢ КҮНІ"
                        AppLanguage.RUSSIAN -> "ПИК ДНЯ"
                        AppLanguage.ENGLISH -> "PEAK DAY"
                    }
                    val zeroSpendHeader = when (strings.language) {
                        AppLanguage.KAZAKH -> "НӨЛДІК КҮН"
                        AppLanguage.RUSSIAN -> "БЕЗ ТРАТ"
                        AppLanguage.ENGLISH -> "ZERO SPEND"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HabitStatBox(
                            title = dailyAvgHeader,
                            value = formatKztShort(avgExpense),
                            subtitle = strings.baselineTarget,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        HabitStatBox(
                            title = peakDayHeader,
                            value = formatKztShort(peakActualExpense),
                            subtitle = strings.maxSingleDay,
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        HabitStatBox(
                            title = zeroSpendHeader,
                            value = "$zeroSpendDays ${strings.perDay}",
                            subtitle = strings.zeroBurnDays,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Spending Trajectory Title + AVG Pill
                    val trajectoryTitle = when (strings.language) {
                        AppLanguage.KAZAKH -> "Шығыс траекториясы"
                        AppLanguage.RUSSIAN -> "Траектория трат"
                        AppLanguage.ENGLISH -> "Spending Trajectory"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = trajectoryTitle,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${strings.avgLabel}: ${formatKztShort(avgExpense)}",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Smooth Trajectory Curve Canvas
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val surfaceColor = MaterialTheme.colorScheme.surface

                    val avgDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
                    val strokePath = remember { Path() }
                    val fillPath = remember { Path() }
                    val peakDayIndex = remember(visibleDays) {
                        visibleDays.indices.maxByOrNull { visibleDays[it].expense } ?: 0
                    }
                    val pointOffsets = remember(visibleDays.size) { ArrayList<Offset>(visibleDays.size) }
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val splineStroke = remember(density) {
                        Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round)
                    }

                    val hasTrajectorySpend = remember(visibleDays) {
                        visibleDays.any { it.expense > 0.0 }
                    }
                    val emptyTrajectoryMsg = when (strings.language) {
                        AppLanguage.KAZAKH -> "Осы кезеңде шығыстар жоқ"
                        AppLanguage.RUSSIAN -> "Нет трат за этот период"
                        AppLanguage.ENGLISH -> "No expenses in this period"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(DapterShapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        if (!hasTrajectorySpend) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = emptyTrajectoryMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(visibleDays) {
                                    detectTapGestures { offset ->
                                        val count = visibleDays.size
                                        if (count > 0) {
                                            val dayWidth = size.width / count
                                            val idx = (offset.x / dayWidth).toInt().coerceIn(0, count - 1)
                                            selectedIndex = idx
                                            onDaySelected?.invoke(visibleDays[idx])
                                        }
                                    }
                                }
                                .pointerInput(visibleDays) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val count = visibleDays.size
                                            if (count > 0) {
                                                val dayWidth = size.width / count
                                                val idx = (offset.x / dayWidth).toInt().coerceIn(0, count - 1)
                                                selectedIndex = idx
                                                onDaySelected?.invoke(visibleDays[idx])
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val count = visibleDays.size
                                            if (count > 0) {
                                                val dayWidth = size.width / count
                                                val idx = (change.position.x / dayWidth).toInt().coerceIn(0, count - 1)
                                                selectedIndex = idx
                                                onDaySelected?.invoke(visibleDays[idx])
                                            }
                                        }
                                    )
                                }
                        ) {
                            if (visibleDays.isEmpty()) return@Canvas

                            val chartWidth = size.width
                            val chartHeight = size.height - 20.dp.toPx()
                            val count = visibleDays.size
                            val dayStep = chartWidth / count.coerceAtLeast(1)

                            // Horizontal dashed reference line at average
                            val avgY = (chartHeight - (avgExpense / maxExpense * chartHeight * chartProgress).toFloat())
                                .coerceIn(6f, chartHeight - 4f)
                            drawLine(
                                color = primaryColor.copy(alpha = 0.35f),
                                start = Offset(0f, avgY),
                                end = Offset(chartWidth, avgY),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = avgDashEffect
                            )

                            pointOffsets.clear()
                            for (idx in visibleDays.indices) {
                                val day = visibleDays[idx]
                                val x = idx * dayStep + (dayStep / 2f)
                                val ratio = (day.expense / maxExpense).toFloat()
                                val y = (chartHeight - (ratio * (chartHeight - 10.dp.toPx()) * chartProgress))
                                    .coerceIn(6f, chartHeight)
                                pointOffsets.add(Offset(x, y))
                            }

                            if (rechartsMode == RechartsMode.AREA) {
                                strokePath.reset()
                                fillPath.reset()

                                for (idx in pointOffsets.indices) {
                                    val pt = pointOffsets[idx]
                                    if (idx == 0) {
                                        strokePath.moveTo(pt.x, pt.y)
                                        fillPath.moveTo(pt.x, chartHeight)
                                        fillPath.lineTo(pt.x, pt.y)
                                    } else {
                                        val prev = pointOffsets[idx - 1]
                                        val cx1 = prev.x + (pt.x - prev.x) / 2f
                                        val cy1 = prev.y
                                        val cx2 = prev.x + (pt.x - prev.x) / 2f
                                        val cy2 = pt.y
                                        strokePath.cubicTo(cx1, cy1, cx2, cy2, pt.x, pt.y)
                                        fillPath.cubicTo(cx1, cy1, cx2, cy2, pt.x, pt.y)
                                    }
                                }

                                if (pointOffsets.isNotEmpty()) {
                                    fillPath.lineTo(pointOffsets.last().x, chartHeight)
                                    fillPath.close()

                                    drawPath(
                                        path = fillPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                primaryColor.copy(alpha = 0.28f),
                                                primaryColor.copy(alpha = 0.02f)
                                            ),
                                            startY = 0f,
                                            endY = chartHeight
                                        )
                                    )

                                    drawPath(
                                        path = strokePath,
                                        color = primaryColor,
                                        style = splineStroke
                                    )
                                }

                                // Highlight peak or selected point
                                val highlightIdx = selectedIndex ?: peakDayIndex
                                if (highlightIdx in pointOffsets.indices) {
                                    val pt = pointOffsets[highlightIdx]
                                    drawCircle(
                                        color = primaryColor,
                                        radius = 5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = surfaceColor,
                                        radius = 2.5.dp.toPx(),
                                        center = pt
                                    )
                                }
                            } else {
                                val barWidth = (dayStep * 0.55f).coerceAtLeast(6f)
                                for (idx in pointOffsets.indices) {
                                    val pt = pointOffsets[idx]
                                    val isSelected = selectedIndex == idx
                                    val topY = pt.y
                                    val barHeight = (chartHeight - topY).coerceAtLeast(4f)
                                    drawRoundRect(
                                        color = if (isSelected) primaryColor else primaryColor.copy(alpha = 0.65f),
                                        topLeft = Offset(pt.x - (barWidth / 2f), topY),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                            }
                        }

                        // Small avg badge on the right side near average line
                        Surface(
                            shape = DapterShapes.extraSmall,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp)
                        ) {
                            Text(
                                text = formatKztShortNoSymbol(avgExpense),
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        }

                        // Bottom X-axis labels inside trajectory box
                        if (visibleDays.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = visibleDays.first().dateString,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (visibleDays.size > 2) {
                                    Text(
                                        text = visibleDays[visibleDays.size / 2].dateString,
                                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = visibleDays.last().dateString,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        // Tooltip when point is tapped
                        selectedIndex?.let { idx ->
                            if (idx in visibleDays.indices) {
                                val day = visibleDays[idx]
                                Surface(
                                    shape = DapterShapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset { IntOffset(0, 4) }
                                        .testTag("recharts_tooltip")
                                ) {
                                    Text(
                                        text = "${day.dateString}: ${formatKzt(day.expense)}",
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // 7-Day Vertical Capsule Bar Chart Row
                    val capsuleDays = remember(visibleDays) {
                        if (visibleDays.size >= 7) visibleDays.takeLast(7) else visibleDays
                    }
                    if (capsuleDays.isNotEmpty()) {
                        val capsuleMax = remember(capsuleDays) {
                            (capsuleDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(1.0)
                        }
                        val peakCapsuleIdx = remember(capsuleDays) {
                            capsuleDays.indices.maxByOrNull { capsuleDays[it].expense } ?: 0
                        }
                        val dayNames = remember(strings) {
                            listOf(
                                strings.daysOfWeekShort.getOrElse(3) { "Thu" },
                                strings.daysOfWeekShort.getOrElse(4) { "Fri" },
                                strings.daysOfWeekShort.getOrElse(5) { "Sat" },
                                strings.daysOfWeekShort.getOrElse(6) { "Sun" },
                                strings.daysOfWeekShort.getOrElse(0) { "Mon" },
                                strings.daysOfWeekShort.getOrElse(1) { "Tue" },
                                strings.daysOfWeekShort.getOrElse(2) { "Wed" }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            capsuleDays.forEachIndexed { idx, day ->
                                val isPeak = idx == peakCapsuleIdx && day.expense > 0
                                val ratio = (day.expense / capsuleMax).toFloat().coerceIn(0.15f, 1f)
                                val barHeightDp = (18f + ratio * 52f).dp
                                val dayPrefix = dayNames[idx % dayNames.size]

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(DapterShapes.small)
                                        .clickable {
                                            tactile.onToggle()
                                            onDaySelected?.invoke(day)
                                        }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(barHeightDp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isPeak) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.primaryContainer
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "$dayPrefix ${day.dayOfMonth}",
                                        style = if (isPeak) {
                                            MaterialTheme.typography.labelSmallEmphasized.tabularMoney()
                                        } else {
                                            MaterialTheme.typography.labelSmall.tabularMoney()
                                        },
                                        color = if (isPeak) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Weekday vs Weekend Comparison Bar Box
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            val weekendRatio = if (weekdayExpense + weekendExpense > 0) {
                                (weekendExpense / (weekdayExpense + weekendExpense) * 100).roundToInt()
                            } else 20
                            val weekendLabel = when (strings.language) {
                                AppLanguage.KAZAKH -> "Демалыс"
                                AppLanguage.RUSSIAN -> "Выходные"
                                AppLanguage.ENGLISH -> "Weekend"
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.weekdayVsWeekend.uppercase(),
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$weekendLabel: $weekendRatio%",
                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val combinedMax = (weekdayExpense + weekendExpense).coerceAtLeast(1.0)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = strings.monFriAvg,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = formatKztShort(weekdayExpense),
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    M3LinearWavyProgressIndicator(
                                        progress = {
                                            if (combinedMax > 0.0 && weekdayExpense > 0.0) {
                                                (weekdayExpense / combinedMax).toFloat().coerceIn(0f, 1f)
                                            } else {
                                                0f
                                            }
                                        },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = strings.satSunAvg,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = formatKztShort(weekendExpense),
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    M3LinearWavyProgressIndicator(
                                        progress = {
                                            if (combinedMax > 0.0 && weekendExpense > 0.0) {
                                                (weekendExpense / combinedMax).toFloat().coerceIn(0f, 1f)
                                            } else {
                                                0f
                                            }
                                        },
                                        color = MaterialTheme.colorScheme.secondary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomSpendingIntervalDialog(
            initialStartMs = spendingRange.startMs,
            initialEndMs = spendingRange.endMs,
            onDismiss = { showCustomDialog = false },
            onConfirm = { start, end ->
                spendingRange = SpendingDateRange.createCustom(start, end)
                showCustomDialog = false
            }
        )
    }
}

@Composable
private fun HabitStatBox(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================
// 5. CARD 2: DISTRIBUTION ("By Categories", Donut Chart, Category Rows)
// ============================================================================
private data class SubcategoryAccordionItemUiModel(
    val id: String,
    val subKey: String,
    val title: String,
    val amount: Double,
    val shareOfCategoryPct: Float,
    val shareOfTotalPct: Float,
    val transactionCount: Int,
    val isChecked: Boolean = true,
    val testTag: String,
    val checkboxTestTag: String
)

private data class DistributionRowUiModel(
    val id: String,
    val categoryId: Long? = null,
    val subKey: String? = null,
    val title: String,
    val subtitle: String? = null,
    val iconName: String = "category",
    val color: Color,
    val amount: Double,
    val percentage: Float,
    val isSelected: Boolean,
    val isChecked: Boolean = true,
    val isExpanded: Boolean = false,
    val subcategories: List<SubcategoryAccordionItemUiModel> = emptyList(),
    val onClick: () -> Unit,
    val onToggleChecked: (() -> Unit)? = null,
    val testTag: String,
    val checkboxTestTag: String? = null
)

@Composable
private fun EnhancedDistributionCard(
    items: List<CategoryDistributionItem>,
    subcategoryItems: List<SubcategoryDistributionItem> = emptyList(),
    totalCategoriesCount: Int,
    monthShortName: String,
    totalExpense: Double,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var isExpanded by rememberSaveable(key = "analytics_distribution_expanded") { mutableStateOf(true) }
    var distributionMode by rememberSaveable(key = "analytics_distribution_mode") {
        mutableStateOf(DistributionMode.CATEGORIES)
    }
    var selectedSubcategoryKey by remember { mutableStateOf<String?>(null) }
    // Stores keys ("sub_<catId>_<subId|-1>") of subcategories UNCHECKED by the user.
    // Empty means all subcategories are checked (100% compatible default).
    var uncheckedSubcategoryKeys by remember { mutableStateOf(setOf<String>()) }
    val expandedCategoryIds = remember { mutableStateMapOf<Long, Boolean>() }

    val allSubcategoryKeys = remember(subcategoryItems) {
        subcategoryItems.map { "sub_${it.categoryId}_${it.subcategoryId ?: -1}" }.toSet()
    }
    val effectiveUncheckedKeys = remember(uncheckedSubcategoryKeys, allSubcategoryKeys) {
        uncheckedSubcategoryKeys.intersect(allSubcategoryKeys)
    }
    val hasSubcategoryFilter = effectiveUncheckedKeys.isNotEmpty()
    val checkedSubcategoryItems = remember(subcategoryItems, effectiveUncheckedKeys) {
        subcategoryItems.filter { "sub_${it.categoryId}_${it.subcategoryId ?: -1}" !in effectiveUncheckedKeys }
    }
    val checkedSubcategoryTotal = remember(checkedSubcategoryItems) {
        checkedSubcategoryItems.sumOf { it.amount }
    }
    val checkedSubcategoryTxCount = remember(checkedSubcategoryItems) {
        checkedSubcategoryItems.sumOf { it.transactionCount }
    }
    val checkedShareOfMonthPct = remember(checkedSubcategoryTotal, totalExpense) {
        if (totalExpense > 0.0) ((checkedSubcategoryTotal / totalExpense) * 100.0).toFloat() else 0f
    }
    val checkedAverageTicket = remember(checkedSubcategoryTotal, checkedSubcategoryTxCount) {
        if (checkedSubcategoryTxCount > 0) checkedSubcategoryTotal / checkedSubcategoryTxCount else 0.0
    }
    val toggleSubcategoryChecked: (String) -> Unit = { key ->
        tactile.onToggle()
        uncheckedSubcategoryKeys = if (key in uncheckedSubcategoryKeys) {
            uncheckedSubcategoryKeys - key
        } else {
            uncheckedSubcategoryKeys + key
        }
    }

    LaunchedEffect(selectedCategoryId) {
        if (selectedCategoryId != null) {
            expandedCategoryIds[selectedCategoryId] = true
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "distribution_chevron"
    )

    val subsByCategoryMap = remember(subcategoryItems) {
        subcategoryItems.groupBy { it.categoryId }
    }

    val rowUiModels by remember(
        items,
        subcategoryItems,
        subsByCategoryMap,
        distributionMode,
        selectedSubcategoryKey,
        effectiveUncheckedKeys,
        checkedSubcategoryTotal,
        hasSubcategoryFilter,
        strings
    ) {
        derivedStateOf {
            if (distributionMode == DistributionMode.SUBCATEGORIES) {
                val baseTotal = if (hasSubcategoryFilter) checkedSubcategoryTotal else totalExpense
                subcategoryItems.take(16).map { sub ->
                    val itemColor = CategoryVisualRegistry.getColor(sub.colorHex)
                    val itemKey = "sub_${sub.categoryId}_${sub.subcategoryId ?: -1}"
                    val isChecked = itemKey !in effectiveUncheckedKeys
                    val isSelected = selectedSubcategoryKey == itemKey
                    val rawName = if (sub.subcategoryId == null) strings.noSubcategoryWord else sub.subcategoryName
                    val localizedSubName = strings.localizeSubcategory(rawName)
                    val dynamicPct = if (isChecked && baseTotal > 0.0) {
                        ((sub.amount / baseTotal) * 100.0).toFloat()
                    } else if (!isChecked) {
                        0f
                    } else {
                        sub.percentage
                    }
                    DistributionRowUiModel(
                        id = itemKey,
                        categoryId = sub.categoryId,
                        subKey = itemKey,
                        title = localizedSubName,
                        subtitle = strings.localizeCategory(sub.categoryName),
                        iconName = sub.iconName,
                        color = itemColor,
                        amount = sub.amount,
                        percentage = dynamicPct,
                        isSelected = isSelected,
                        isChecked = isChecked,
                        isExpanded = false,
                        subcategories = emptyList(),
                        onClick = {
                            tactile.onToggle()
                            selectedSubcategoryKey = if (isSelected) null else itemKey
                        },
                        onToggleChecked = { toggleSubcategoryChecked(itemKey) },
                        testTag = "distribution_item_sub_${sub.subcategoryId ?: -1}",
                        checkboxTestTag = "subcategory_checkbox_${sub.categoryId}_${sub.subcategoryId ?: -1}"
                    )
                }
            } else {
                val baseTotal = if (hasSubcategoryFilter) checkedSubcategoryTotal else totalExpense
                items.take(10).map { item ->
                    val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                    val rawCatSubs = subsByCategoryMap[item.categoryId].orEmpty().sortedByDescending { it.amount }
                    val effectiveCatAmount = if (hasSubcategoryFilter && rawCatSubs.isNotEmpty()) {
                        rawCatSubs
                            .filter { "sub_${it.categoryId}_${it.subcategoryId ?: -1}" !in effectiveUncheckedKeys }
                            .sumOf { it.amount }
                    } else {
                        item.amount
                    }
                    val effectiveCatPct = if (baseTotal > 0.0) {
                        ((effectiveCatAmount / baseTotal) * 100.0).toFloat()
                    } else 0f
                    val catSubs = rawCatSubs.map { sub ->
                        val subKey = "sub_${item.categoryId}_${sub.subcategoryId ?: -1}"
                        val isSubChecked = subKey !in effectiveUncheckedKeys
                        val denom = if (effectiveCatAmount > 0.0) effectiveCatAmount else item.amount
                        val shareOfCat = if (isSubChecked && denom > 0.0) ((sub.amount / denom) * 100.0).toFloat() else 0f
                        val rawName = if (sub.subcategoryId == null) strings.noSubcategoryWord else sub.subcategoryName
                        SubcategoryAccordionItemUiModel(
                            id = "cat_${item.categoryId}_sub_${sub.subcategoryId ?: -1}",
                            subKey = subKey,
                            title = strings.localizeSubcategory(rawName),
                            amount = sub.amount,
                            shareOfCategoryPct = shareOfCat,
                            shareOfTotalPct = sub.percentage,
                            transactionCount = sub.transactionCount,
                            isChecked = isSubChecked,
                            testTag = "distribution_dropdown_sub_${item.categoryId}_${sub.subcategoryId ?: -1}",
                            checkboxTestTag = "accordion_subcategory_checkbox_${item.categoryId}_${sub.subcategoryId ?: -1}"
                        )
                    }
                    val isCatExpanded = expandedCategoryIds[item.categoryId] == true
                    DistributionRowUiModel(
                        id = "cat_${item.categoryId}",
                        categoryId = item.categoryId,
                        title = strings.localizeCategory(item.categoryName),
                        subtitle = null,
                        iconName = item.iconName,
                        color = itemColor,
                        amount = effectiveCatAmount,
                        percentage = effectiveCatPct,
                        isSelected = isCatExpanded,
                        isChecked = effectiveCatAmount > 0.0 || !hasSubcategoryFilter,
                        isExpanded = isCatExpanded,
                        subcategories = catSubs,
                        onClick = {
                            tactile.onToggle()
                            val nextExpanded = !isCatExpanded
                            if (nextExpanded) {
                                expandedCategoryIds[item.categoryId] = true
                            } else {
                                expandedCategoryIds.remove(item.categoryId)
                            }
                        },
                        testTag = "distribution_item_cat_${item.categoryId}"
                    )
                }
            }
        }
    }

    val centerTopLabel: String
    val centerAmountText: String
    val centerSubtext: String

    if (distributionMode == DistributionMode.SUBCATEGORIES) {
        val selectedSubRow = rowUiModels.firstOrNull { it.isSelected }
        if (selectedSubRow != null) {
            centerTopLabel = selectedSubRow.title.uppercase()
            centerAmountText = "${numberFmt.format(selectedSubRow.amount.roundToInt())} ₸"
            centerSubtext = "${selectedSubRow.percentage.roundToInt()}% • ${selectedSubRow.subtitle.orEmpty()}"
        } else if (hasSubcategoryFilter) {
            centerTopLabel = when (strings.language) {
                AppLanguage.KAZAKH -> "ТАҢДАЛҒАН"
                AppLanguage.RUSSIAN -> "ВЫБРАНО"
                AppLanguage.ENGLISH -> "SELECTED"
            }
            centerAmountText = "${numberFmt.format(checkedSubcategoryTotal.roundToInt())} ₸"
            centerSubtext = "${checkedShareOfMonthPct.roundToInt()}% • ${checkedSubcategoryItems.size}/${subcategoryItems.size}"
        } else {
            centerTopLabel = "TOTAL SPENT"
            centerAmountText = "${numberFmt.format(totalExpense.roundToInt())} ₸"
            centerSubtext = monthShortName
        }
    } else if (hasSubcategoryFilter) {
        centerTopLabel = when (strings.language) {
            AppLanguage.KAZAKH -> "ТАҢДАЛҒАН"
            AppLanguage.RUSSIAN -> "ВЫБРАНО"
            AppLanguage.ENGLISH -> "SELECTED"
        }
        centerAmountText = "${numberFmt.format(checkedSubcategoryTotal.roundToInt())} ₸"
        centerSubtext = "${checkedShareOfMonthPct.roundToInt()}% • ${checkedSubcategoryItems.size}/${subcategoryItems.size}"
    } else {
        centerTopLabel = "TOTAL SPENT"
        centerAmountText = "${numberFmt.format(totalExpense.roundToInt())} ₸"
        centerSubtext = monthShortName
    }

    val expandEnter = if (animatorsEnabled) {
        fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
    } else {
        EnterTransition.None
    }
    val expandExit = if (animatorsEnabled) {
        fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
    } else {
        ExitTransition.None
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_distribution_card"),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.distribution,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (distributionMode == DistributionMode.SUBCATEGORIES) {
                            strings.bySubcategories
                        } else {
                            strings.byCategories
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onToggle()
                        isExpanded = !isExpanded
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collapse_toggle_analytics_distribution")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Full-width Segmented Mode Switcher ("By Categories" | "By Subcategories")
                    val modeItems = remember(strings) {
                        listOf(
                            M3ButtonGroupItem(
                                value = DistributionMode.CATEGORIES,
                                label = strings.byCategories,
                                testTag = "distribution_mode_categories"
                            ),
                            M3ButtonGroupItem(
                                value = DistributionMode.SUBCATEGORIES,
                                label = strings.bySubcategories,
                                testTag = "distribution_mode_subcategories"
                            )
                        )
                    }
                    M3ExpressiveConnectedButtonGroup(
                        items = modeItems,
                        selectedValue = distributionMode,
                        onValueSelected = { mode ->
                            distributionMode = mode
                            selectedSubcategoryKey = null
                        },
                        modifier = Modifier.testTag("distribution_mode_toggle_row"),
                        height = 48.dp,
                        showCheckmarkOnSelected = false
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Multi-Color Donut Chart with Center Text
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val emptyRingColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        val anySelected = remember(distributionMode, rowUiModels) {
                            distributionMode == DistributionMode.SUBCATEGORIES && rowUiModels.any { it.isSelected }
                        }

                        Canvas(modifier = Modifier.size(185.dp)) {
                            val strokeWidth = 28.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                            val arcSize = Size(diameter, diameter)
                            val activeSlices = rowUiModels.filter { it.isChecked && it.percentage > 0f }

                            if (activeSlices.isEmpty()) {
                                drawArc(
                                    color = emptyRingColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth)
                                )
                            } else {
                                var startAngle = -90f
                                activeSlices.forEach { item ->
                                    val isSelected = distributionMode == DistributionMode.SUBCATEGORIES && item.isSelected
                                    val sweepAngle = (item.percentage / 100f) * 360f
                                    val alpha = if (anySelected && !isSelected) 0.35f else 1f
                                    val effectiveStroke = if (isSelected) strokeWidth * 1.15f else strokeWidth

                                    drawArc(
                                        color = item.color.copy(alpha = alpha),
                                        startAngle = startAngle,
                                        sweepAngle = sweepAngle.coerceAtLeast(2f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = effectiveStroke, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweepAngle
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.widthIn(max = 124.dp)
                        ) {
                            Text(
                                text = centerTopLabel,
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = centerAmountText,
                                style = MaterialTheme.typography.titleLargeEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = centerSubtext,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Interactive Subcategory Checkbox Summary Banner (visible in Subcategories mode or when filtered)
                    if (subcategoryItems.isNotEmpty() && (distributionMode == DistributionMode.SUBCATEGORIES || hasSubcategoryFilter)) {
                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subcategory_checkbox_stats_banner")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val headerText = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Таңдалған ішкі санаттар (${checkedSubcategoryItems.size}/${subcategoryItems.size})"
                                            AppLanguage.RUSSIAN -> "Выбрано подкатегорий (${checkedSubcategoryItems.size}/${subcategoryItems.size})"
                                            AppLanguage.ENGLISH -> "Selected subcategories (${checkedSubcategoryItems.size}/${subcategoryItems.size})"
                                        }
                                        Text(
                                            text = headerText,
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${numberFmt.format(checkedSubcategoryTotal.roundToInt())} ₸",
                                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.testTag("subcategory_checkbox_total_amount")
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (hasSubcategoryFilter) {
                                            Surface(
                                                onClick = {
                                                    tactile.onToggle()
                                                    uncheckedSubcategoryKeys = emptySet()
                                                },
                                                shape = PillShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                                                    .testTag("subcategory_select_all_btn")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = when (strings.language) {
                                                            AppLanguage.KAZAKH -> "Барлығы"
                                                            AppLanguage.RUSSIAN -> "Все"
                                                            AppLanguage.ENGLISH -> "All"
                                                        },
                                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                        if (checkedSubcategoryItems.isNotEmpty()) {
                                            Surface(
                                                onClick = {
                                                    tactile.onToggle()
                                                    uncheckedSubcategoryKeys = allSubcategoryKeys
                                                },
                                                shape = PillShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                                                    .testTag("subcategory_clear_all_btn")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = when (strings.language) {
                                                            AppLanguage.KAZAKH -> "Тазарту"
                                                            AppLanguage.RUSSIAN -> "Сбросить"
                                                            AppLanguage.ENGLISH -> "Clear"
                                                        },
                                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val detailsLine = when (strings.language) {
                                    AppLanguage.KAZAKH -> "${checkedShareOfMonthPct.roundToInt()}% шығыннан • $checkedSubcategoryTxCount опер. • орташа ${numberFmt.format(checkedAverageTicket.roundToInt())} ₸"
                                    AppLanguage.RUSSIAN -> "${checkedShareOfMonthPct.roundToInt()}% от трат • $checkedSubcategoryTxCount опер. • ср. чек ${numberFmt.format(checkedAverageTicket.roundToInt())} ₸"
                                    AppLanguage.ENGLISH -> "${checkedShareOfMonthPct.roundToInt()}% of spend • $checkedSubcategoryTxCount txs • avg ${numberFmt.format(checkedAverageTicket.roundToInt())} ₸"
                                }
                                Text(
                                    text = detailsLine,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("subcategory_checkbox_stats_details")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Breakdown Rows (with inline Subcategory Dropdown Accordion in CATEGORIES mode)
                    val rowContentAnimSpec = ExpressiveMotionTokens.defaultSpatial<androidx.compose.ui.unit.IntSize>()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowUiModels.forEach { item ->
                            key(item.id) {
                                val rowChevronRotation by animateFloatAsState(
                                    targetValue = if (item.isExpanded) 180f else 0f,
                                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                                    label = "cat_row_chevron_${item.id}"
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .animateContentSize(animationSpec = rowContentAnimSpec)
                                        .clip(DapterShapes.medium)
                                        .clickable(onClick = item.onClick)
                                        .padding(vertical = 4.dp)
                                        .testTag(item.testTag)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .graphicsLayer { alpha = if (item.isChecked) 1f else 0.45f }
                                        ) {
                                            if (distributionMode == DistributionMode.SUBCATEGORIES && item.onToggleChecked != null) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = { item.onToggleChecked.invoke() },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = item.color,
                                                        checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                                    ),
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .testTag(item.checkboxTestTag ?: "subcategory_checkbox_${item.id}")
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        CategoryVisualRegistry.getContainerColor(
                                                            catColor = item.color,
                                                            baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                            isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = CategoryVisualRegistry.getIcon(item.iconName),
                                                    contentDescription = item.title,
                                                    tint = item.color,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMediumEmphasized,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.subtitle != null) {
                                                    Text(
                                                        text = item.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = DapterShapes.small,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "${item.percentage.roundToInt()}%",
                                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${numberFmt.format(item.amount.roundToInt())} ₸",
                                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            if (distributionMode == DistributionMode.CATEGORIES && item.subcategories.isNotEmpty()) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = if (item.isExpanded) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .graphicsLayer { rotationZ = rowChevronRotation }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    LinearProgressIndicator(
                                        progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = item.color,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                    )

                                    // Inline Subcategory Dropdown / Accordion
                                    AnimatedVisibility(
                                        visible = distributionMode == DistributionMode.CATEGORIES && item.isExpanded && item.subcategories.isNotEmpty(),
                                        enter = expandEnter,
                                        exit = expandExit
                                    ) {
                                        Surface(
                                            shape = CardShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp)
                                                .testTag("subcategory_dropdown_container_${item.categoryId ?: -1}")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                item.subcategories.forEach { sub ->
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .graphicsLayer { alpha = if (sub.isChecked) 1f else 0.45f }
                                                            .clickable { toggleSubcategoryChecked(sub.subKey) }
                                                            .testTag(sub.testTag)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                modifier = Modifier.weight(1f)
                                                            ) {
                                                                Checkbox(
                                                                    checked = sub.isChecked,
                                                                    onCheckedChange = { toggleSubcategoryChecked(sub.subKey) },
                                                                    colors = CheckboxDefaults.colors(
                                                                        checkedColor = item.color,
                                                                        checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                                                    ),
                                                                    modifier = Modifier
                                                                        .size(24.dp)
                                                                        .testTag(sub.checkboxTestTag)
                                                                )
                                                                Text(
                                                                    text = sub.title,
                                                                    style = MaterialTheme.typography.bodySmallEmphasized,
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f, fill = false)
                                                                )
                                                                Surface(
                                                                    shape = DapterShapes.extraSmall,
                                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                                ) {
                                                                    Text(
                                                                        text = "${sub.shareOfCategoryPct.roundToInt()}%",
                                                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                        maxLines = 1,
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                            }

                                                            Spacer(modifier = Modifier.width(8.dp))

                                                            Text(
                                                                text = "${numberFmt.format(sub.amount.roundToInt())} ₸",
                                                                style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.height(4.dp))

                                                        LinearProgressIndicator(
                                                            progress = { (sub.shareOfCategoryPct / 100f).coerceIn(0f, 1f) },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(4.dp)
                                                                .clip(CircleShape),
                                                            color = item.color,
                                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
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
}

// ============================================================================
// 6. CARD 3: РАДАР УТЕЧЕК И ПРИВЫЧЕК (LeakHunterCard)
// ============================================================================
@Composable
private fun EnhancedLeakHunterSectionCard(
    report: LeakHunterReport,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("ru", "KZ")) }
    val annualHabitsFormatted = formatter.format(report.totalAnnualHabitCost)
    val annualSubsFormatted = formatter.format(report.totalAnnualSubscriptionCost)
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var isExpanded by rememberSaveable(key = "analytics_leak_hunter_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "leak_hunter_chevron"
    )
    val expandEnter = if (animatorsEnabled) {
        fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
    } else {
        EnterTransition.None
    }
    val expandExit = if (animatorsEnabled) {
        fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
    } else {
        ExitTransition.None
    }

    val leakTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Шығындар мен әдеттер радары"
        AppLanguage.RUSSIAN -> "Радар утечек и привычек"
        AppLanguage.ENGLISH -> "Leak & Habit Radar"
    }
    val leakSubtitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Тұрақты шығындар мен әдеттер талдауы"
        AppLanguage.RUSSIAN -> "Анализ циклических списаний и привычек"
        AppLanguage.ENGLISH -> "Recurring charges & daily habit analysis"
    }
    val annualHabitsLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "КҮНДЕЛІКТІ ТӨЛЕМДЕРДІҢ ЖЫЛДЫҚ БАҒАСЫ"
        AppLanguage.RUSSIAN -> "ГОДОВАЯ ЦЕНА ЕЖЕДНЕВНЫХ ТРАТ"
        AppLanguage.ENGLISH -> "ANNUAL COST OF DAILY HABITS"
    }
    val detectedSubsLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "ТАБЫЛҒАН ЖАЗЫЛЫМДАР"
        AppLanguage.RUSSIAN -> "ОБНАРУЖЕННЫЕ ПОДПИСКИ"
        AppLanguage.ENGLISH -> "DETECTED SUBSCRIPTIONS"
    }
    val perYearSuffix = when (strings.language) {
        AppLanguage.KAZAKH -> "₸/жыл"
        AppLanguage.RUSSIAN -> "₸/год"
        AppLanguage.ENGLISH -> "₸/yr"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = leakTitle,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = leakSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        tactile.onToggle()
                        isExpanded = !isExpanded
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collapse_toggle_analytics_leak_hunter")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column {
                    Spacer(modifier = Modifier.height(18.dp))

                    // Section 1: Annual Habit Cost
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = annualHabitsLabel,
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "~$annualHabitsFormatted $perYearSuffix",
                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (report.habitualLeaks.isEmpty()) {
                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Пока не обнаружено частых мелких трат",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val displayedHabits = report.habitualLeaks.take(3)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            displayedHabits.forEachIndexed { idx, habit ->
                                val monthlyStr = formatter.format(habit.monthlyTotal)
                                val annualStr = formatter.format(habit.annualExtrapolatedCost)
                                val itemShape = listItemPositionShape(
                                    resolveListItemPosition(idx, displayedHabits.size),
                                    outerRadius = 24.dp,
                                    innerRadius = 6.dp
                                )

                                Surface(
                                    shape = itemShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = habit.merchant,
                                                style = MaterialTheme.typography.bodyMediumEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "$annualStr $perYearSuffix",
                                                style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                                                color = MaterialTheme.expenseColor,
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${habit.occurrencesPerMonth} раз в месяц (~$monthlyStr ₸)",
                                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = habit.metaphor,
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (report.subscriptions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = detectedSubsLabel,
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "~$annualSubsFormatted $perYearSuffix",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val displayedSubs = report.subscriptions.take(3)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            displayedSubs.forEachIndexed { idx, sub ->
                                val amountStr = formatter.format(sub.averageAmount)
                                val itemShape = listItemPositionShape(
                                    resolveListItemPosition(idx, displayedSubs.size),
                                    outerRadius = 24.dp,
                                    innerRadius = 6.dp
                                )
                                Surface(
                                    shape = itemShape,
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
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Autorenew,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sub.merchant,
                                                    style = MaterialTheme.typography.bodySmallEmphasized,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = sub.cycleDescription,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Text(
                                            text = "$amountStr ₸",
                                            style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurface,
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
    }
}

// ============================================================================
// 7. CARD 4: СИМУЛЯТОР «ЧТО, ЕСЛИ?» (ScenarioSandboxCard)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnhancedScenarioSandboxSectionCard(
    transactions: List<Transaction>,
    categories: List<Category>,
    goals: List<Goal>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("ru", "KZ")) }
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var isExpanded by rememberSaveable(key = "analytics_scenario_sandbox_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "scenario_sandbox_chevron"
    )
    val expandEnter = if (animatorsEnabled) {
        fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
    } else {
        EnterTransition.None
    }
    val expandExit = if (animatorsEnabled) {
        fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
    } else {
        ExitTransition.None
    }

    val recentTxs = remember(transactions) {
        val ninetyDaysAgo = System.currentTimeMillis() - 90L * 86400 * 1000L
        transactions.filter {
            it.timestamp >= ninetyDaysAgo &&
                it.type == TransactionType.EXPENSE &&
                !it.isExcludedFromAnalytics
        }
    }

    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    val categoryTotals = remember(recentTxs) {
        recentTxs.groupBy { it.categoryId }
            .mapValues { it.value.sumOf { tx -> tx.amount } / 3.0 }
            .toList()
            .sortedByDescending { it.second }
            .take(3)
    }

    val sliderState = remember { mutableStateMapOf<Long, Float>() }
    val hasSliderChanges by remember { derivedStateOf { sliderState.values.any { it != 0f } } }

    val projectedMonthlySavings by remember(categoryTotals) {
        derivedStateOf {
            var sum = 0.0
            for ((catId, avgAmount) in categoryTotals) {
                val pct = sliderState[catId] ?: 0f
                sum += avgAmount * (-pct)
            }
            sum
        }
    }

    val sandboxTitle = when (strings.language) {
        AppLanguage.KAZAKH -> "«Егер осылай болса?» симуляторы"
        AppLanguage.RUSSIAN -> "Симулятор «Что, если?»"
        AppLanguage.ENGLISH -> "What-If Simulator"
    }
    val sandboxSubtitle = when (strings.language) {
        AppLanguage.KAZAKH -> "Тарихыңыз негізінде кэшфлоу болжамы"
        AppLanguage.RUSSIAN -> "Прогноз кэшфлоу на базе твоей истории"
        AppLanguage.ENGLISH -> "Cashflow forecast based on your history"
    }
    val emptyHistoryPrompt = when (strings.language) {
        AppLanguage.KAZAKH -> "Симулятор үйренуі үшін бірнеше сатып алу жасаңыз."
        AppLanguage.RUSSIAN -> "Совершите несколько покупок, чтобы симулятор обучился на вашей истории трат."
        AppLanguage.ENGLISH -> "Log a few purchases so the simulator can learn from your spending history."
    }
    val resetCd = when (strings.language) {
        AppLanguage.KAZAKH -> "Қалпына келтіру"
        AppLanguage.RUSSIAN -> "Сброс"
        AppLanguage.ENGLISH -> "Reset"
    }
    val projectedSavingsLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Үнемдеу болжамы"
        AppLanguage.RUSSIAN -> "Прогноз экономии"
        AppLanguage.ENGLISH -> "Projected savings"
    }
    val expenseGrowthLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Шығыс өсімі"
        AppLanguage.RUSSIAN -> "Рост расходов"
        AppLanguage.ENGLISH -> "Expense growth"
    }
    val perMonthSuffix = when (strings.language) {
        AppLanguage.KAZAKH -> "₸ / ай"
        AppLanguage.RUSSIAN -> "₸ / мес"
        AppLanguage.ENGLISH -> "₸ / mo"
    }

    val contentAnimSpec = ExpressiveMotionTokens.defaultSpatial<androidx.compose.ui.unit.IntSize>()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .animateContentSize(animationSpec = contentAnimSpec)
        ) {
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sandboxTitle,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sandboxSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (hasSliderChanges) {
                        IconButton(
                            onClick = {
                                tactile.onToggle()
                                sliderState.clear()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = resetCd,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("collapse_toggle_analytics_scenario_sandbox")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

                    if (categoryTotals.isEmpty()) {
                        Text(
                            text = emptyHistoryPrompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        categoryTotals.forEach { (catId, monthlyAvg) ->
                            val catName = categoryMap[catId]?.name?.let { strings.localizeCategory(it) } ?: strings.otherWord
                            val currentVal = sliderState[catId] ?: 0f
                            val currentValPercent = (currentVal * 100).roundToInt()
                            val monthlyAvgStr = formatter.format(monthlyAvg)

                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = catName,
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            currentValPercent > 0 -> "+$currentValPercent% (~$monthlyAvgStr ₸)"
                                            currentValPercent < 0 -> "$currentValPercent% (~$monthlyAvgStr ₸)"
                                            else -> "0% (~$monthlyAvgStr ₸)"
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }

                                Slider(
                                    value = currentVal,
                                    onValueChange = { sliderState[catId] = it },
                                    valueRange = -0.50f..0.50f,
                                    steps = 9,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Savings Banner matching Theme tokens
                        val savingsStr = formatter.format(abs(projectedMonthlySavings).roundToInt())
                        val isSaving = projectedMonthlySavings >= 0.0

                        Surface(
                            shape = DapterShapes.large,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RocketLaunch,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isSaving) projectedSavingsLabel else expenseGrowthLabel,
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = DapterShapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${if (isSaving) "+" else "-"}$savingsStr $perMonthSuffix",
                                        style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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

// ============================================================================
// 8. CARD 5: CASH FLOW HEATMAP + FINANCIAL HEALTH COMBINED CARD
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashFlowAndHealthCombinedCard(
    cashFlowDays: List<CashFlowDay>,
    transactions: List<Transaction> = emptyList(),
    selectedDay: CashFlowDay?,
    onDayClick: (CashFlowDay) -> Unit,
    monthlyIncome: Double,
    monthlyExpense: Double,
    totalBalance: Double,
    savingsRate: Double,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    var isExpanded by rememberSaveable(key = "analytics_heatmap_health_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "heatmap_health_chevron"
    )
    val expandEnter = if (animatorsEnabled) {
        fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
    } else {
        EnterTransition.None
    }
    val expandExit = if (animatorsEnabled) {
        fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
    } else {
        ExitTransition.None
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header: CASH FLOW HEATMAP + Gain/Spend Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.cashFlowHeatmap,
                        style = MaterialTheme.typography.titleSmallEmphasized.copy(
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.cashFlowSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.incomeColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.gainWord,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.incomeColor,
                                maxLines = 1
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.expenseColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.spendWord,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.expenseColor,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("collapse_toggle_analytics_heatmap_health")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))

                    CashFlow26WeekHeatmapCard(
                        transactions = transactions,
                        cashFlowDays = cashFlowDays,
                        onDayClick = onDayClick,
                        compact = false
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Nested Financial Health Card
                    FinancialHealthCard(
                        monthlyIncome = monthlyIncome,
                        monthlyExpense = monthlyExpense,
                        totalBalance = totalBalance,
                        savingsRate = savingsRate
                    )
                }
            }
        }
    }
}

private fun formatKztShort(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fM ₸", amount / 1_000_000)
        amount >= 1_000 -> String.format(Locale.US, "%.1fk ₸", amount / 1_000)
        else -> String.format(Locale.US, "%.0f ₸", amount)
    }
}

private fun formatKztShortNoSymbol(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fM", amount / 1_000_000)
        amount >= 1_000 -> String.format(Locale.US, "%.1fk", amount / 1_000)
        else -> String.format(Locale.US, "%.0f", amount)
    }
}
