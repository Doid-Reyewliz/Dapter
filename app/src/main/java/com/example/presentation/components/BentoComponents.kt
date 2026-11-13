package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.presentation.localization.LocalAppStrings
import com.example.domain.model.Account
import com.example.domain.model.BankBrand
import com.example.domain.model.CoverStyle
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.expenseColor
import com.example.ui.theme.ForteMaroon
import com.example.ui.theme.FreedomTeal
import com.example.ui.theme.HalykGreen
import com.example.ui.theme.HeaderTypographyConfig
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.incomeColor
import com.example.ui.theme.KaspiRed
import com.example.ui.theme.PulseGreen
import com.example.ui.theme.createRoundedNumberTextStyle
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

val NumberFormatKZ = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US).apply { groupingSeparator = ' ' })

fun formatKzt(amount: Double): String {
    return "${NumberFormatKZ.format(amount)} ₸"
}

fun getCurrencySymbol(currency: String): String {
    return when (currency.uppercase().trim()) {
        "KZT", "ТЕНГЕ", "ТЕНГ" -> "₸"
        "USD", "$" -> "$"
        "EUR", "€" -> "€"
        "RUB", "₽", "РУБ" -> "₽"
        "GBP", "£" -> "£"
        "CNY", "¥", "ЮАНЬ" -> "¥"
        "TRY", "₺" -> "₺"
        "JPY" -> "¥"
        "AED" -> "AED"
        else -> currency.uppercase().trim().ifEmpty { "₸" }
    }
}

fun formatCurrencyAmount(amount: Double, currency: String): String {
    val symbol = getCurrencySymbol(currency)
    val absAmount = kotlin.math.abs(amount)
    val hasCents = (absAmount % 1.0 >= 0.005)
    val formattedNumber = if (hasCents) {
        String.format(java.util.Locale.US, "%,.2f", absAmount).replace(',', ' ')
    } else {
        NumberFormatKZ.format(absAmount)
    }
    return when (symbol) {
        "$", "£" -> "$symbol$formattedNumber"
        else -> "$formattedNumber $symbol"
    }
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    cornerSize: Dp = 18.dp,
    shape: androidx.compose.ui.graphics.Shape? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val effectiveShape = shape ?: RoundedCornerShape(cornerSize)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = effectiveShape,
            color = containerColor,
            border = if (borderColor != Color.Transparent) androidx.compose.foundation.BorderStroke(1.dp, borderColor) else null,
            tonalElevation = 2.dp
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = effectiveShape,
            color = containerColor,
            border = if (borderColor != Color.Transparent) androidx.compose.foundation.BorderStroke(1.dp, borderColor) else null,
            tonalElevation = 1.dp
        ) {
            content()
        }
    }
}

@Composable
fun NetCashFlowHeroBento(
    totalBalance: Double,
    monthlyIncome: Double,
    monthlyExpense: Double,
    monthlyNetFlow: Double,
    savingsRate: Double,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    heroShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    headerConfig: HeaderTypographyConfig = HeaderTypographyConfig(),
    expressiveActionShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp)
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isPositiveFlow = monthlyNetFlow >= 0

    Surface(
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            // Header Row: Label & Quick Add action button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.totalBalance.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Quick Add Compact Pill Button (prime thumb-zone, eliminates need for clunky floating FAB!)
                Surface(
                    onClick = {
                        tactile.onClick()
                        onQuickAddClick()
                    },
                    shape = expressiveActionShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .testTag("home_quick_add_fab")
                        .spotlightTarget("spotlight_quick_add")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Quick Add",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.quickAdd,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Balance Row
            val balanceTextStyle = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            AnimatedCurrencyText(
                amount = totalBalance,
                prefix = if (totalBalance >= 0) "+" else "",
                style = balanceTextStyle,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Net Flow & Savings Rate Subtitle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isPositiveFlow) "+${formatKzt(monthlyNetFlow)}" else formatKzt(monthlyNetFlow),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isPositiveFlow) MaterialTheme.incomeColor else MaterialTheme.expenseColor
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "•  ${strings.savingsRate} ${savingsRate.toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dual Income / Expense Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Income Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.incomeColor.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.incomeColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = strings.income,
                                tint = MaterialTheme.incomeColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.income,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AnimatedCurrencyText(
                                amount = monthlyIncome,
                                prefix = "+",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.incomeColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Expense Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.expenseColor.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.expenseColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = strings.expense,
                                tint = MaterialTheme.expenseColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.expense,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AnimatedCurrencyText(
                                amount = kotlin.math.abs(monthlyExpense),
                                prefix = "-",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.expenseColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountsCarousel(
    accounts: List<Account>,
    selectedAccountId: Long?,
    onAccountSelect: (Long?) -> Unit,
    onAddAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteAccountClick: ((Account) -> Unit)? = null,
    onEditCoverClick: ((Account) -> Unit)? = null,
    cardShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.accountsAndCards.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectedAccountId != null) {
                    Surface(
                        onClick = {
                            tactile.onToggle()
                            onAccountSelect(null)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = strings.allWord,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "+ ${strings.addWord}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier
                        .clickable {
                            tactile.onClick()
                            onAddAccountClick()
                        }
                        .testTag("add_account_btn")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            accounts.forEach { account ->
                val isSelected = selectedAccountId == account.id
                val brandColor = when (account.bankBrand) {
                    BankBrand.KASPI -> KaspiRed
                    BankBrand.HALYK -> HalykGreen
                    BankBrand.FREEDOM -> FreedomTeal
                    BankBrand.FORTE -> ForteMaroon
                    BankBrand.BEREKE -> Color(0xFF007A3D)
                    BankBrand.BCC -> Color(0xFF009688)
                    BankBrand.JUSAN -> Color(0xFFFE5000)
                    BankBrand.EUBANK -> Color(0xFF1976D2)
                    BankBrand.HCB -> Color(0xFFE51937)
                    BankBrand.SIMPLY -> Color(0xFFFF7A00)
                    BankBrand.CASH -> Color(0xFF3949AB)
                    BankBrand.OTHER -> Color(0xFF546E7A)
                }

                val brandInitial = when (account.bankBrand) {
                    BankBrand.KASPI -> "K"
                    BankBrand.HALYK -> "H"
                    BankBrand.FREEDOM -> "F"
                    BankBrand.FORTE -> "F"
                    BankBrand.BEREKE -> "B"
                    BankBrand.BCC -> "B"
                    BankBrand.JUSAN -> "J"
                    BankBrand.EUBANK -> "E"
                    BankBrand.HCB -> "H"
                    BankBrand.SIMPLY -> "S"
                    BankBrand.CASH -> "C"
                    BankBrand.OTHER -> "O"
                }

                val borderAnim by animateDpAsState(
                    targetValue = if (isSelected) 2.5.dp else 1.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                    label = "border"
                )

                Surface(
                    onClick = {
                        tactile.onToggle()
                        onAccountSelect(if (isSelected) null else account.id)
                    },
                    shape = cardShape,
                    color = Color.Transparent,
                    tonalElevation = if (isSelected) 4.dp else 2.dp,
                    border = androidx.compose.foundation.BorderStroke(
                        borderAnim,
                        if (isSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .width(178.dp)
                        .testTag("account_card_${account.id}")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AccountCoverBackground(
                            coverStyle = account.coverStyle,
                            fallbackColorHex = account.colorHex,
                            modifier = Modifier.matchParentSize()
                        )

                        Column(
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Brand badge & name
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val brandShape = when (account.bankBrand) {
                                        BankBrand.KASPI -> RoundedCornerShape(8.dp)
                                        BankBrand.FREEDOM -> com.example.ui.theme.M3ExpressiveShapes.AsymmetricLeaf
                                        BankBrand.HALYK -> com.example.ui.theme.M3ExpressiveShapes.Squircle
                                        BankBrand.FORTE -> com.example.ui.theme.M3ExpressiveShapes.CutCornerSmall
                                        else -> CircleShape
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(brandShape)
                                            .background(brandColor.copy(alpha = 0.92f))
                                            .border(1.dp, Color.White.copy(alpha = 0.35f), brandShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = brandInitial,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = account.bankBrand.displayName.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.4.sp,
                                                fontSize = 10.sp
                                            ),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        if (account.lastFourDigits != null) {
                                            Text(
                                                text = "•••• ${account.lastFourDigits}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (onEditCoverClick != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.16f))
                                                .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                                    tactile.onClick()
                                                    onEditCoverClick(account)
                                                }
                                                .testTag("edit_cover_account_${account.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = "Edit Cover",
                                                tint = Color.White.copy(alpha = 0.92f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }

                                    if (onDeleteAccountClick != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                                    tactile.onClick()
                                                    onDeleteAccountClick(account)
                                                }
                                                .testTag("delete_account_${account.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Account",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            AnimatedCurrencyText(
                                amount = account.balance,
                                currencySymbol = getCurrencySymbol(account.currency),
                                decimals = if (kotlin.math.abs(account.balance) % 1.0 >= 0.005) 2 else 0,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = if (account.balance >= 0) Color.White else Color(0xFFFFB4AB)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Modern mini activity indicator
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.25f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.45f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.72f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.95f))
                                )
                            }
                        }
                    }
                }
            }

            // Plus slot
            Surface(
                onClick = {
                    tactile.onClick()
                    onAddAccountClick()
                },
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .width(96.dp)
                    .height(96.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.addWord,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun CashFlowHeatmapCard(
    cashFlowDays: List<com.example.domain.model.CashFlowDay>,
    onDayClick: (com.example.domain.model.CashFlowDay) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 18.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.cashFlowHeatmap,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = strings.cashFlowSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }

                // Legend
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.incomeColor)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = strings.gainWord, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.expenseColor)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = strings.spendWord, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4 rows x 7 columns grid (28 days)
            val chunked = cashFlowDays.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                chunked.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        week.forEach { day ->
                            val cellColor = when {
                                day.netFlow > 10000 -> MaterialTheme.incomeColor
                                day.netFlow > 0 -> MaterialTheme.incomeColor.copy(alpha = 0.5f)
                                day.netFlow < -15000 -> MaterialTheme.expenseColor
                                day.netFlow < 0 -> MaterialTheme.expenseColor.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(cellColor)
                                    .clickable { onDayClick(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (day.netFlow != 0.0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveBottomNav(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val navBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

    // Primary navigation tabs shown in the bottom bar
    val displayedTabs = remember {
        listOf(
            NavTab.DASHBOARD,
            NavTab.TRANSACTIONS,
            NavTab.SUMMARY,
            NavTab.BUDGETS,
            NavTab.SETTINGS
        )
    }

    // Floating pill shape navigation bar without background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp, start = 14.dp, end = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val navShape = RoundedCornerShape(26.dp)
        Surface(
            shape = navShape,
            color = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .clip(navShape)
                .dapterGlass(
                    shape = navShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tintAlpha = 0.78f,
                    borderColor = navBorder
                )
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                displayedTabs.forEach { tab ->
                    val isSelected = currentTab == tab
                    val iconVector = when (tab) {
                        NavTab.DASHBOARD -> Icons.Default.Dashboard
                        NavTab.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                        NavTab.SUMMARY -> Icons.Default.PieChart
                        NavTab.BUDGETS -> Icons.Default.AccountBalanceWallet
                        NavTab.SETTINGS -> Icons.Default.Settings
                        NavTab.BANKS -> Icons.Default.Security
                        NavTab.ANALYTICS -> Icons.Default.Insights
                        NavTab.CATEGORIES -> Icons.Default.Category
                        else -> Icons.Default.Settings
                    }

                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "pillBg"
                    )

                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "contentColor"
                    )

                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.05f else 1.0f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "iconScale"
                    )

                    val horizontalPadding by animateDpAsState(
                        targetValue = if (isSelected) 12.dp else 8.dp,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "horizontalPadding"
                    )

                    Surface(
                        onClick = {
                            if (currentTab != tab) {
                                tactile.onToggle()
                            }
                            onTabSelect(tab)
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = pillBg,
                        contentColor = contentColor,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("nav_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = horizontalPadding,
                                vertical = 9.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = tab.title,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                                tint = contentColor
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                        expandHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                                exit = fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                       shrinkHorizontally(animationSpec = tween(160, easing = FastOutSlowInEasing))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    val strings = LocalAppStrings.current
                                    val localizedTabTitle = when (tab) {
                                        NavTab.DASHBOARD -> strings.navOverview
                                        NavTab.TRANSACTIONS -> strings.navTransactions
                                        NavTab.SUMMARY -> strings.navAnalytics
                                        NavTab.BUDGETS -> strings.navBudgets
                                        NavTab.SETTINGS -> strings.navSettings
                                        NavTab.BANKS -> strings.navBanks
                                        NavTab.CATEGORIES -> strings.navCategories
                                        NavTab.ANALYTICS -> strings.navAnalytics
                                        else -> tab.title
                                    }
                                    Text(
                                        text = localizedTabTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = contentColor,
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

@Composable
fun MiniBankDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}
