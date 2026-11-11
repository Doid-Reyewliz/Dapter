package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import kotlin.math.abs

/**
 * Total Balance Hero Card matching clean Material 3 container design with Dapter Blue palette.
 *
 * Features:
 * - Solid primaryContainer surface (DapterIceBlue in light mode, Deep Navy in dark mode, 28.dp rounded HeroCardShape)
 * - High-contrast onPrimaryContainer typography (WCAG AAA compliant)
 * - Net cash flow trend badge with tertiaryContainer/errorContainer directional indicators
 * - Dual nested Income and Expense sub-cards (14.dp SubCardShape) with solid subCardBg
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
    val isDark = isSystemInDarkTheme()
    val tactile = rememberTactileFeedback()

    val heroBg = MaterialTheme.colorScheme.primaryContainer
    val primaryTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelTextColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    val subCardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val subCardBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val isPositiveFlow = monthlyNetFlow >= 0

    Surface(
        shape = HeroCardShape,
        color = heroBg,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(labelTextColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = strings.totalBalance.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontSize = 11.sp
                        ),
                        color = labelTextColor
                    )
                }

                // Dynamic Trend / Savings Rate Badge
                Surface(
                    shape = PillShape,
                    color = if (isPositiveFlow) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.testTag("home_hero_trend_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (isPositiveFlow) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Total Balance Amount
            AnimatedKztAmount(
                amount = abs(totalBalance),
                prefix = if (totalBalance >= 0) "" else "-",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                ),
                color = primaryTextColor,
                modifier = Modifier.testTag("home_hero_balance_amount")
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Net Cash Flow Subtitle
            Row(verticalAlignment = Alignment.CenterVertically) {
                val flowSign = if (isPositiveFlow) "+" else ""
                AnimatedKztAmount(
                    amount = monthlyNetFlow,
                    prefix = flowSign,
                    suffix = " ${strings.thisMonth.lowercase()}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = labelTextColor.copy(alpha = 0.9f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dual Nested Sub-Cards (Income & Expense)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val incInteractionSource = remember { MutableInteractionSource() }
                val isIncPressed by incInteractionSource.collectIsPressedAsState()
                val incScale by animateFloatAsState(
                    targetValue = if (isIncPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
                    label = "home_income_subcard_scale"
                )

                // Income Sub-Card
                Surface(
                    onClick = {
                        tactile.onClick()
                        onIncomeClick?.invoke()
                    },
                    interactionSource = incInteractionSource,
                    shape = SubCardShape,
                    color = subCardBg,
                    border = BorderStroke(1.dp, subCardBorderColor),
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = incScale
                            scaleY = incScale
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
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = strings.income,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = strings.income.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedKztAmount(
                            amount = monthlyIncome,
                            prefix = "+",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val expInteractionSource = remember { MutableInteractionSource() }
                val isExpPressed by expInteractionSource.collectIsPressedAsState()
                val expScale by animateFloatAsState(
                    targetValue = if (isExpPressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
                    label = "home_expense_subcard_scale"
                )

                // Expense Sub-Card
                Surface(
                    onClick = {
                        tactile.onClick()
                        onExpenseClick?.invoke()
                    },
                    interactionSource = expInteractionSource,
                    shape = SubCardShape,
                    color = subCardBg,
                    border = BorderStroke(1.dp, subCardBorderColor),
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = expScale
                            scaleY = expScale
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
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = strings.expense,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = strings.expense.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedKztAmount(
                            amount = monthlyExpense,
                            prefix = "-",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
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
