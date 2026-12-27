package app.dapter.finance.presentation.screens

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.ai.insights.AiFinancialInsightEngine
import app.dapter.finance.core.ai.insights.CachedAiInsight
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.domain.export.RecapImageExporter
import app.dapter.finance.domain.export.RecapPdfExporter
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.recap.MonthlyRecapEngine
import app.dapter.finance.domain.recap.TopCategoryRecapItem
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ShareCard
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.maskCurrencyForPrivateMode
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.brandBlue
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Wrapped-style 5-card Monthly Financial Recap experience with instant PNG poster & A4 PDF export.
 */
@Composable
fun MonthlyRecapScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tactile = rememberTactileFeedback()
    val coroutineScope = rememberCoroutineScope()

    val strings = LocalAppStrings.current
    val displayLocale = remember(strings.language) { Locale.forLanguageTag(strings.language.code) }
    var isYearlyRecap by rememberSaveable { mutableStateOf(false) }

    val activeMonthKey = state.analyticsSelectedMonthKey
        ?: state.sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
    val (year, month) = remember(activeMonthKey) {
        MonthlyRecapEngine.parseYearMonth(activeMonthKey)
    }

    val recapData = remember(
        state.transactions,
        state.categories,
        year,
        month,
        isYearlyRecap,
        state.exchangeRates,
        state.groupedChildrenMap,
        displayLocale
    ) {
        if (isYearlyRecap) {
            MonthlyRecapEngine.computeYearlyRecap(
                transactions = state.transactions,
                categories = state.categories,
                year = year,
                exchangeRates = state.exchangeRates,
                groupedChildrenMap = state.groupedChildrenMap,
                displayLocale = displayLocale
            )
        } else {
            MonthlyRecapEngine.computeMonthlyRecap(
                transactions = state.transactions,
                categories = state.categories,
                year = year,
                month = month,
                exchangeRates = state.exchangeRates,
                groupedChildrenMap = state.groupedChildrenMap,
                displayLocale = displayLocale
            )
        }
    }

    val globalPrivacyMode = LocalPrivacyModeEnabled.current
    var isPrivateMode by rememberSaveable(globalPrivacyMode) { mutableStateOf(globalPrivacyMode) }
    val injectedInsightEngine = app.dapter.finance.presentation.di.LocalAppScreenDependencies.current.insightEngine
    val insightEngine = remember(context, injectedInsightEngine) {
        injectedInsightEngine ?: AiFinancialInsightEngine(context)
    }
    var aiInsight by remember(recapData.monthKey, strings.language) { mutableStateOf<CachedAiInsight?>(null) }
    LaunchedEffect(recapData.monthKey, recapData.totalTransactionCount, strings.language, state.userProfile.aiMascot) {
        aiInsight = insightEngine.getRecapInsight(
            recap = recapData,
            language = strings.language,
            mascotKey = state.userProfile.aiMascot,
        )
    }

    MonthlyRecapContent(
        recapData = recapData,
        onBack = onBack,
        onExportPng = {
            tactile.onClick()
            RecapImageExporter.exportAndShare(
                context = context,
                recapData = recapData,
                isPrivateMode = isPrivateMode,
                launchChooser = true
            )
            onShowMessage("PNG отчёт ${recapData.monthDisplayName} готов к отправке")
        },
        onExportPdf = {
            tactile.onClick()
            val uri = RecapPdfExporter.generateRecapPdf(context, recapData)
            RecapPdfExporter.shareRecapPdf(context, uri, recapData.monthDisplayName, launchChooser = true)
            onShowMessage("PDF отчёт ${recapData.monthDisplayName} сформирован")
        },
        modifier = modifier,
        isPrivateMode = isPrivateMode,
        onPrivateModeChange = { isPrivateMode = it },
        isYearlyRecap = isYearlyRecap,
        onToggleYearlyRecap = { isYearlyRecap = it },
        aiInsight = aiInsight,
    )
}

@Composable
fun MonthlyRecapContent(
    recapData: MonthlyRecapData,
    onBack: () -> Unit,
    onExportPng: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier,
    isPrivateMode: Boolean = false,
    onPrivateModeChange: ((Boolean) -> Unit)? = null,
    isYearlyRecap: Boolean = false,
    onToggleYearlyRecap: ((Boolean) -> Unit)? = null,
    aiInsight: CachedAiInsight? = null,
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val coroutineScope = rememberCoroutineScope()
    val pageCount = 5
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    var fallbackPrivateMode by rememberSaveable(isPrivateMode) { mutableStateOf(isPrivateMode) }
    val effectivePrivateMode = if (onPrivateModeChange != null) isPrivateMode else fallbackPrivateMode
    val togglePrivateMode: (Boolean) -> Unit = { newValue ->
        tactile.onToggle()
        if (onPrivateModeChange != null) {
            onPrivateModeChange(newValue)
        } else {
            fallbackPrivateMode = newValue
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("monthly_recap_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // 1. Story Progress Bar (5 segments, each wrapped in >= 48.dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recap_story_progress_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (index in 0 until pageCount) {
                    val isCompletedOrCurrent = index <= pagerState.currentPage
                    val barColor by animateColorAsState(
                        targetValue = if (isCompletedOrCurrent) MaterialTheme.brandBlue else MaterialTheme.colorScheme.surfaceContainerHighest,
                        animationSpec = ExpressiveMotionTokens.effectsTween(220),
                        label = "storySegmentColor_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(ChipShape)
                            .clickable {
                                tactile.onToggle()
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 2. Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        val headerKicker = when (strings.language) {
                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH ->
                                if (isYearlyRecap) "ЖЫЛ ҚОРЫТЫНДЫСЫ" else "АЙ ҚОРЫТЫНДЫСЫ"
                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN ->
                                if (isYearlyRecap) "ИТОГИ ГОДА" else "ИТОГИ МЕСЯЦА"
                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH ->
                                if (isYearlyRecap) "YEARLY SUMMARY" else "MONTHLY SUMMARY"
                        }
                        Text(
                            text = headerKicker,
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.1.sp
                            ),
                            color = MaterialTheme.brandBlue
                        )
                        Text(
                            text = recapData.monthDisplayName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (onToggleYearlyRecap != null) {
                    val monthChipLabel = when (strings.language) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Ай"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Месяц"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Month"
                    }
                    val yearChipLabel = when (strings.language) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Жыл"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Год"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Year"
                    }
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    onToggleYearlyRecap(false)
                                },
                                shape = PillShape,
                                color = if (!isYearlyRecap) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier.testTag("recap_period_month_btn")
                            ) {
                                Text(
                                    text = monthChipLabel,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = if (!isYearlyRecap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    onToggleYearlyRecap(true)
                                },
                                shape = PillShape,
                                color = if (isYearlyRecap) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier.testTag("recap_period_year_btn")
                            ) {
                                Text(
                                    text = yearChipLabel,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = if (isYearlyRecap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("recap_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Recap",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Private Mode Toggle ("Скрыть суммы")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val toggleContainerColor by animateColorAsState(
                    targetValue = if (effectivePrivateMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    animationSpec = ExpressiveMotionTokens.effectsTween(200),
                    label = "privateModeBg"
                )
                Surface(
                    shape = PillShape,
                    color = toggleContainerColor,
                    border = if (effectivePrivateMode) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(PillShape)
                        .toggleable(
                            value = effectivePrivateMode,
                            role = Role.Switch,
                            onValueChange = togglePrivateMode
                        )
                        .testTag("recap_private_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (effectivePrivateMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = if (effectivePrivateMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Скрыть суммы",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = if (effectivePrivateMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. 5-Card Wrapped Story Carousel
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("recap_story_pager")
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp)
                ) {
                    when (page) {
                        0 -> NetBalanceHeroSlide(recapData, effectivePrivateMode, aiInsight, isYearlyRecap)
                        1 -> IncomeHighlightsSlide(recapData, effectivePrivateMode, isYearlyRecap)
                        2 -> SpendingBreakdownSlide(recapData, effectivePrivateMode, isYearlyRecap)
                        3 -> TopCategoriesSlide(recapData, effectivePrivateMode, isYearlyRecap)
                        4 -> ShareablePosterSlide(recapData, effectivePrivateMode, isYearlyRecap)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Story Slide Stepper Indicator + Navigation Arrows
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    enabled = pagerState.currentPage > 0,
                    onClick = {
                        tactile.onToggle()
                        coroutineScope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Previous slide"
                    )
                }

                Text(
                    text = "${pagerState.currentPage + 1} / $pageCount",
                    style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                IconButton(
                    enabled = pagerState.currentPage < pageCount - 1,
                    onClick = {
                        tactile.onToggle()
                        coroutineScope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(pageCount - 1))
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Next slide"
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5. Export & Share Action Bar (PNG Poster + PDF Document)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onExportPdf,
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("recap_export_pdf_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.brandBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PDF Отчёт",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onExportPng,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("recap_share_png_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Recap PNG",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun NetBalanceHeroSlide(
    recapData: MonthlyRecapData,
    isPrivateMode: Boolean,
    aiInsight: CachedAiInsight? = null,
    isYearlyRecap: Boolean = false,
) {
    val isPositive = recapData.netBalance >= 0.0
    val sign = if (isPositive) "+" else "-"
    val netBalanceDisplay = maskCurrencyForPrivateMode(
        "$sign${formatKzt(kotlin.math.abs(recapData.netBalance))}",
        isPrivateMode
    )

    BentoCard(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap_slide_net_balance")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (isYearlyRecap) "ИТОГИ ГОДА • КАРТОЧКА 1/5" else "ИТОГИ МЕСЯЦА • КАРТОЧКА 1/5",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Чистый баланс за ${recapData.monthDisplayName}",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = netBalanceDisplay,
                    style = MaterialTheme.typography.displaySmallEmphasized.tabularMoney(),
                    color = if (isPositive) MaterialTheme.incomeColor else MaterialTheme.expenseColor
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "Норма сбережений: %.1f%%", recapData.savingsRate),
                            style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (aiInsight != null && !isPrivateMode) {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (isYearlyRecap) {
                                        aiInsight.headline
                                            .replace("за месяц", "за год")
                                            .replace("Ай қорытындысы", "Жыл қорытындысы")
                                            .replace("Monthly", "Yearly")
                                    } else {
                                        aiInsight.headline
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text(
                                text = aiInsight.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
                SummaryStatRow(
                    label = if (isYearlyRecap) "Всего операций за год" else "Всего операций за месяц",
                    value = "${recapData.totalTransactionCount}"
                )
                SummaryStatRow(
                    label = "Средний расход в день",
                    value = maskCurrencyForPrivateMode(formatKzt(recapData.dailyAverageSpending), isPrivateMode)
                )
            }
        }
    }
}

@Composable
private fun IncomeHighlightsSlide(
    recapData: MonthlyRecapData,
    isPrivateMode: Boolean,
    isYearlyRecap: Boolean = false
) {
    BentoCard(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap_slide_income")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.mintBadgeColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.onMintBadgeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ДОХОДЫ И СБЕРЕЖЕНИЯ • 2/5",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.onMintBadgeColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = if (isYearlyRecap) "Общий доход за год" else "Общий доход за месяц",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = maskCurrencyForPrivateMode("+${formatKzt(recapData.totalIncome)}", isPrivateMode),
                    style = MaterialTheme.typography.displaySmallEmphasized.tabularMoney(),
                    color = MaterialTheme.incomeColor
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Доля сохранённого дохода",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                val normalizedSavings = (recapData.savingsRate.toFloat() / 100f).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = normalizedSavings,
                    animationSpec = ExpressiveMotionTokens.effectsTween(500),
                    label = "savingsProgress"
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = MaterialTheme.brandBlue,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = String.format(Locale.US, "%.1f%% от всех поступлений сохранено", recapData.savingsRate),
                    style = MaterialTheme.typography.bodySmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SummaryStatRow(
                label = "Чистый остаток",
                value = maskCurrencyForPrivateMode(formatKzt(recapData.netBalance), isPrivateMode)
            )
        }
    }
}

@Composable
private fun SpendingBreakdownSlide(
    recapData: MonthlyRecapData,
    isPrivateMode: Boolean,
    isYearlyRecap: Boolean = false
) {
    BentoCard(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap_slide_spending")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.peachBadgeColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingDown,
                            contentDescription = null,
                            tint = MaterialTheme.onPeachBadgeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "СТРУКТУРА РАСХОДОВ • 3/5",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.onPeachBadgeColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = if (isYearlyRecap) "Всего расходов за год" else "Всего расходов за месяц",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = maskCurrencyForPrivateMode("-${formatKzt(recapData.totalExpenses)}", isPrivateMode),
                    style = MaterialTheme.typography.displaySmallEmphasized.tabularMoney(),
                    color = MaterialTheme.expenseColor
                )

                Spacer(modifier = Modifier.height(20.dp))

                recapData.largestExpense?.let { largest ->
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.brandBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isYearlyRecap) "Крупнейшая покупка года" else "Крупнейшая покупка месяца",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.brandBlue
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = largest.merchant.ifBlank { "Расход" },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = maskCurrencyForPrivateMode(formatKzt(largest.amount), isPrivateMode),
                                style = MaterialTheme.typography.titleLargeEmphasized.tabularMoney(),
                                color = MaterialTheme.expenseColor
                            )
                        }
                    }
                }
            }

            SummaryStatRow(
                label = "Средний чек в день",
                value = maskCurrencyForPrivateMode(formatKzt(recapData.dailyAverageSpending), isPrivateMode)
            )
        }
    }
}

@Composable
private fun TopCategoriesSlide(
    recapData: MonthlyRecapData,
    isPrivateMode: Boolean,
    isYearlyRecap: Boolean = false
) {
    BentoCard(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap_slide_top_categories")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = SubCardShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "ТОП КАТЕГОРИЙ • 4/5",
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Text(
                text = "Куда уходили деньги",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (recapData.topCategories.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isYearlyRecap) "В этом году не было расходов" else "В этом месяце не было расходов",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                recapData.topCategories.forEachIndexed { index, item ->
                    val catColor = CategoryVisualRegistry.getColor(item.colorHex)
                    val catIcon = CategoryVisualRegistry.getIcon(item.iconName)
                    val maskedAmount = maskCurrencyForPrivateMode(formatKzt(item.amount), isPrivateMode)
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                            .border(1.5.dp, catColor, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = item.categoryName,
                                            tint = catColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "#${index + 1} ${item.categoryName}",
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = "$maskedAmount (${String.format(Locale.US, "%.1f%%", item.percentageOfTotal)})",
                                    style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { (item.percentageOfTotal.toFloat() / 100f).coerceIn(0f, 1f) },
                                color = catColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareablePosterSlide(
    recapData: MonthlyRecapData,
    isPrivateMode: Boolean,
    isYearlyRecap: Boolean = false
) {
    BentoCard(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap_slide_poster")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            ShareCard(
                recapData = recapData,
                isPrivateMode = isPrivateMode
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (isYearlyRecap) {
                    "Нажмите «Recap PNG» или «PDF Отчёт» ниже, чтобы поделиться карточкой итогов года."
                } else {
                    "Нажмите «Recap PNG» или «PDF Отчёт» ниже, чтобы поделиться карточкой итогов месяца."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SummaryStatRow(
    label: String,
    value: String
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(name = "Monthly Recap - Light", showBackground = true)
@Preview(name = "Monthly Recap - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun MonthlyRecapScreenPreview() {
    val sampleRecap = MonthlyRecapData(
        monthKey = "2026-11",
        monthDisplayName = "November 2026",
        totalIncome = 850_000.0,
        totalExpenses = 320_000.0,
        netBalance = 530_000.0,
        savingsRate = 62.35,
        topCategories = listOf(
            TopCategoryRecapItem(1L, "Супермаркеты", "shopping_cart", "#3B76EF", 140_000.0, 43.75),
            TopCategoryRecapItem(2L, "Рестораны", "restaurant", "#7C8CF8", 95_000.0, 29.68),
            TopCategoryRecapItem(3L, "Транспорт", "directions_car", "#38BDF8", 85_000.0, 26.57)
        ),
        totalTransactionCount = 42,
        dailyAverageSpending = 10_666.0,
        largestExpense = Transaction(
            id = 10L,
            accountId = 1L,
            categoryId = 1L,
            amount = 48_000.0,
            type = TransactionType.EXPENSE,
            merchant = "Magnum Hyper",
            timestamp = System.currentTimeMillis()
        )
    )
    DapterTheme {
        MonthlyRecapContent(
            recapData = sampleRecap,
            onBack = {},
            onExportPng = {},
            onExportPdf = {}
        )
    }
}
