package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import kotlin.math.abs

/**
 * Total Balance Hero Card using Material 3 Expressive pure tonal surface hierarchy.
 *
 * Features:
 * - Solid `primaryContainer` surface with `HeroCardShape` (28.dp)
 * - High-contrast `onPrimaryContainer` typography (WCAG AAA compliant)
 * - Net cash flow trend badge with `tertiaryContainer`/`errorContainer` directional indicators
 * - Dual nested Income and Expense sub-cards (`CardShape`) with solid tonal surfaces
 */
@Composable
fun HomeBalanceHeroCard(
    totalBalance: Double,
    monthlyIncome: Double,
    monthlyExpense: Double,
    monthlyNetFlow: Double,
    savingsRate: Double,
    modifier: Modifier = Modifier,
    onIncomeClick: (() -> Unit)? = null,
    onExpenseClick: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()
    val tactile = rememberTactileFeedback()

    val primaryTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val subCardBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val isPositiveFlow = monthlyNetFlow >= 0

    Surface(
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = primaryTextColor,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_hero_balance_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row: Label & Savings / Flow Trend Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(primaryTextColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = strings.totalBalance.uppercase(),
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.2.sp
                        ),
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Dynamic Trend / Savings Rate Badge
                Surface(
                    shape = PillShape,
                    color = if (isPositiveFlow) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.testTag("home_hero_trend_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPositiveFlow) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (isPositiveFlow) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        val badgeText = when {
                            savingsRate > 0 -> "+${savingsRate.toInt()}%"
                            savingsRate < 0 -> "${savingsRate.toInt()}%"
                            isPositiveFlow -> "+0%"
                            else -> "-0%"
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                            color = if (isPositiveFlow) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Total Balance Amount
            AnimatedKztAmount(
                amount = abs(totalBalance),
                prefix = if (totalBalance >= 0) "" else "-",
                style = MaterialTheme.typography.displaySmallEmphasized.tabularMoney(),
                color = primaryTextColor,
                modifier = Modifier.testTag("home_hero_balance_amount")
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Net Cash Flow Subtitle + Account Badge Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    val flowSign = if (isPositiveFlow) "+" else ""
                    AnimatedKztAmount(
                        amount = monthlyNetFlow,
                        prefix = flowSign,
                        suffix = " ${strings.thisMonth.lowercase()}",
                        style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                        color = primaryTextColor
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // M3 Expressive 14.dp Progress Track with 4.dp gap & Stop-Dot
            val reachedPct = savingsRate.toInt().coerceIn(0, 100)
            val targetProgress = if (reachedPct <= 0) 0f else (savingsRate.toFloat().coerceIn(6f, 100f) / 100f).coerceIn(0.06f, 0.96f)
            val reachedLabel = when (strings.language) {
                AppLanguage.KAZAKH -> "$reachedPct%"
                AppLanguage.RUSSIAN -> "$reachedPct%"
                AppLanguage.ENGLISH -> "$reachedPct% Reached"
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.savingsRate,
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Text(
                        text = reachedLabel,
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (targetProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(targetProgress)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight((1f - targetProgress).coerceAtLeast(0.04f))
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dual Nested Sub-Cards (Income & Expense)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val incInteractionSource = remember { MutableInteractionSource() }
                val isIncPressed by incInteractionSource.collectIsPressedAsState()
                val incScaleState = animateFloatAsState(
                    targetValue = if (isIncPressed) 0.95f else 1f,
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    label = "home_income_subcard_scale"
                )

                // Income Sub-Card
                Surface(
                    onClick = {
                        tactile.onClick()
                        onIncomeClick?.invoke()
                    },
                    interactionSource = incInteractionSource,
                    shape = CardShape,
                    color = subCardBg,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val scale = incScaleState.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .testTag("home_income_subcard")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.mintBadgeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = strings.income,
                                    tint = MaterialTheme.onMintBadgeColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = strings.income.uppercase(),
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(start = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedKztAmount(
                            amount = monthlyIncome,
                            prefix = "+",
                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val expInteractionSource = remember { MutableInteractionSource() }
                val isExpPressed by expInteractionSource.collectIsPressedAsState()
                val expScaleState = animateFloatAsState(
                    targetValue = if (isExpPressed) 0.95f else 1f,
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    label = "home_expense_subcard_scale"
                )

                // Expense Sub-Card
                Surface(
                    onClick = {
                        tactile.onClick()
                        onExpenseClick?.invoke()
                    },
                    interactionSource = expInteractionSource,
                    shape = CardShape,
                    color = subCardBg,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val scale = expScaleState.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .testTag("home_expense_subcard")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.peachBadgeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = strings.expense,
                                    tint = MaterialTheme.onPeachBadgeColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = strings.expense.uppercase(),
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(start = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedKztAmount(
                            amount = monthlyExpense,
                            prefix = "-",
                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Hero Footer Row
            val breakdownText = when (strings.language) {
                AppLanguage.KAZAKH -> "Талдауды көру"
                AppLanguage.RUSSIAN -> "Подробнее"
                AppLanguage.ENGLISH -> "View Breakdown"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = breakdownText,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun HomeBalanceHeroCardPreview() {
    DapterTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            HomeBalanceHeroCard(
                totalBalance = 1_250_000.0,
                monthlyIncome = 850_000.0,
                monthlyExpense = 320_000.0,
                monthlyNetFlow = 530_000.0,
                savingsRate = 62.0
            )
        }
    }
}
