package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.recap.TopCategoryRecapItem
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PRIVATE_CURRENCY_MASK = "•••• ₸"

private val SUFFIX_CURRENCY_AMOUNT_REGEX = Regex(
    pattern = """[+-]?\s*(?:\d{1,3}(?:[,\s\u00A0\u202F]\d{3})+|\d+)(?:[.,]\d+)?(?:[кКkKmMмМ])?\s*(?:₸|KZT|USD|EUR|RUB|GBP|CNY|TRY|AED|тг\.?|тенге|€|₽|£|\$|¥|₺)(?![A-Za-zА-Яа-яЁё])""",
    options = setOf(RegexOption.IGNORE_CASE)
)

private val PREFIX_CURRENCY_AMOUNT_REGEX = Regex(
    pattern = """(?:[+-]\s*)?(?:₸|\$|€|£|¥|₺|₽)\s*(?:\d{1,3}(?:[,\s\u00A0\u202F]\d{3})+|\d+)(?:[.,]\d+)?(?:[кКkKmMмМ])?"""
)

/**
 * Pure helper that masks monetary amounts (`"•••• ₸"`) when [isPrivateMode] is enabled,
 * while strictly preserving percentages (`"42%"`, `"-18%"`), category names, and streak counters.
 */
fun maskCurrencyForPrivateMode(
    formattedValue: String,
    isPrivateMode: Boolean
): String {
    if (!isPrivateMode || formattedValue.isEmpty()) return formattedValue
    val afterSuffixMask = SUFFIX_CURRENCY_AMOUNT_REGEX.replace(formattedValue) { PRIVATE_CURRENCY_MASK }
    return PREFIX_CURRENCY_AMOUNT_REGEX.replace(afterSuffixMask) { PRIVATE_CURRENCY_MASK }
}

/**
 * Shareable Monthly Recap card displaying net balance, savings rate, income/expense summary,
 * top spending categories, and optional streak counter with full private-mode masking support.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareCard(
    recapData: MonthlyRecapData,
    modifier: Modifier = Modifier,
    isPrivateMode: Boolean = false,
    streakDays: Int? = null
) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val posterContentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val posterGradient = Brush.linearGradient(
        colors = listOf(primaryContainer, secondaryContainer)
    )
    val sign = if (recapData.netBalance >= 0.0) "+" else "-"
    val netBalanceDisplay = maskCurrencyForPrivateMode(
        formattedValue = "$sign${formatKzt(abs(recapData.netBalance))}",
        isPrivateMode = isPrivateMode
    )
    val incomeDisplay = maskCurrencyForPrivateMode(
        formattedValue = "+${formatKzt(recapData.totalIncome)}",
        isPrivateMode = isPrivateMode
    )
    val expenseDisplay = maskCurrencyForPrivateMode(
        formattedValue = "-${formatKzt(recapData.totalExpenses)}",
        isPrivateMode = isPrivateMode
    )

    Column(
        modifier = Modifier
            .testTag("recap_share_card")
            .then(modifier)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = CardShape,
            color = primaryContainer,
            contentColor = posterContentColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(posterGradient)
                    .padding(18.dp)
            ) {
                val strings = app.dapter.finance.presentation.localization.LocalAppStrings.current
                val langLocale = remember(strings.language) { Locale.forLanguageTag(strings.language.code) }
                val recapBannerLabel = when (strings.language) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "АЙ ҚОРЫТЫНДЫСЫ"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "ИТОГИ МЕСЯЦА"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "MONTHLY RECAP"
                }
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$recapBannerLabel • ${recapData.monthDisplayName.uppercase(langLocale)}",
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = posterContentColor,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isPrivateMode) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = when (strings.language) {
                                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Құпия"
                                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Приватно"
                                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Private"
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = netBalanceDisplay,
                        style = MaterialTheme.typography.headlineMediumEmphasized.tabularMoney(),
                        color = posterContentColor,
                        modifier = Modifier.testTag("share_card_net_balance")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when (strings.language) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> String.format(langLocale, "Жинақ үлесі: %.1f%%", recapData.savingsRate)
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> String.format(langLocale, "Норма сбережений: %.1f%%", recapData.savingsRate)
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> String.format(langLocale, "Savings rate: %.1f%%", recapData.savingsRate)
                            },
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                            color = posterContentColor,
                            modifier = Modifier.testTag("share_card_savings_rate")
                        )
                        if (streakDays != null && streakDays > 0) {
                            Text(
                                text = when (strings.language) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "• Серия: $streakDays күн"
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "• Серия: $streakDays дн."
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "• Streak: ${streakDays}d"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                color = posterContentColor,
                                modifier = Modifier.testTag("share_card_streak")
                            )
                        }
                    }
                }
            }
        }

        val shareStrings = app.dapter.finance.presentation.localization.LocalAppStrings.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = shareStrings.income,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = incomeDisplay,
                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.incomeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("share_card_income")
                    )
                }
            }

            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = shareStrings.expense,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = expenseDisplay,
                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.expenseColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("share_card_expenses")
                    )
                }
            }
        }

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
                    text = when (shareStrings.language) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Барлық операциялар"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Всего операций"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Total transactions"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${recapData.totalTransactionCount}",
                    style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("share_card_tx_count")
                )
            }
        }

        if (recapData.topCategories.isNotEmpty()) {
            Text(
                text = when (shareStrings.language) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Айдың үздік санаттары"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Топ категорий месяца"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Top categories"
                },
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            recapData.topCategories.take(3).forEachIndexed { idx, cat ->
                val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                val maskedAmount = maskCurrencyForPrivateMode(formatKzt(cat.amount), isPrivateMode)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                            Text(
                                text = "#${idx + 1} ${shareStrings.localizeCategory(cat.categoryName)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$maskedAmount (${cat.percentageOfTotal.roundToInt()}%)",
                            style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "ShareCard - Public", showBackground = true)
@Preview(name = "ShareCard - Private", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ShareCardPreview() {
    val sample = MonthlyRecapData(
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
        largestExpense = null
    )
    DapterTheme {
        ShareCard(
            recapData = sample,
            isPrivateMode = true,
            streakDays = 14,
            modifier = Modifier.padding(16.dp)
        )
    }
}
