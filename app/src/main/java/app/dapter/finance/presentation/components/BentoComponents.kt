package app.dapter.finance.presentation.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.IncomeEmerald
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.PulseGreen
import app.dapter.finance.ui.theme.GlassTokens
import app.dapter.finance.ui.theme.glassmorphic
import app.dapter.finance.ui.theme.createRoundedNumberTextStyle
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

/**
 * Hardware-accelerated Frosted Glass Bento Card with specular rim gradient and soft blue-violet elevation.
 * Automatically adapts across all 44+ bento call sites in the application.
 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    cornerSize: Dp = 18.dp,
    shape: Shape? = null,
    isGlass: Boolean = true,
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    elevation: Dp = 4.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val effectiveShape = shape ?: RoundedCornerShape(cornerSize)

    val cardModifier = if (isGlass && containerColor == Color.Unspecified) {
        modifier.glassmorphic(
            shape = effectiveShape,
            isDark = isDark,
            elevation = elevation,
            customBorder = if (borderColor != Color.Unspecified && borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
        )
    } else {
        val fallbackColor = if (containerColor != Color.Unspecified) containerColor else MaterialTheme.colorScheme.surfaceContainer
        val fallbackBorder = if (borderColor != Color.Unspecified && borderColor != Color.Transparent) {
            BorderStroke(1.dp, borderColor)
        } else if (borderColor == Color.Transparent) {
            null
        } else {
            if (isDark) GlassTokens.SpecularBorderDark else GlassTokens.SpecularBorderLight
        }
        modifier
            .shadow(
                elevation = elevation,
                shape = effectiveShape,
                ambientColor = if (isDark) GlassTokens.ShadowAmbientDark else GlassTokens.ShadowAmbientLight,
                spotColor = if (isDark) GlassTokens.ShadowSpotDark else GlassTokens.ShadowSpotLight,
                clip = false
            )
            .clip(effectiveShape)
            .background(fallbackColor)
            .then(if (fallbackBorder != null) Modifier.border(fallbackBorder, effectiveShape) else Modifier)
    }

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.96f else 1f,
            animationSpec = spring(
                dampingRatio = 0.62f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "bento_card_press_scale"
        )
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = cardModifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
            shape = effectiveShape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp
        ) {
            content()
        }
    } else {
        Surface(
            modifier = cardModifier,
            shape = effectiveShape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp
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
    heroShape: Shape = RoundedCornerShape(22.dp),
    headerConfig: HeaderTypographyConfig = HeaderTypographyConfig(),
    expressiveActionShape: Shape = RoundedCornerShape(14.dp)
) {
    val isDark = isSystemInDarkTheme()
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isPositiveFlow = monthlyNetFlow >= 0

    val heroFill = if (isDark) GlassTokens.HeroFillDark else GlassTokens.HeroFillLight
    val heroBorder = if (isDark) GlassTokens.SpecularBorderDark else GlassTokens.SpecularBorderLight
    val primaryTextColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val labelTextColor = if (isDark) Color(0xFFA5B4FC) else Color(0xFF1E3A8A)

    Surface(
        shape = heroShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .glassmorphic(
                shape = heroShape,
                isDark = isDark,
                elevation = 8.dp,
                customFill = heroFill,
                customBorder = heroBorder
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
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
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(labelTextColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = strings.totalBalance.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            fontSize = 11.sp
                        ),
                        color = labelTextColor
                    )
                }

                // Quick Add Compact Pill Button with Brand Gradient
                Surface(
                    onClick = {
                        tactile.onClick()
                        onQuickAddClick()
                    },
                    shape = expressiveActionShape,
                    color = Color.Transparent,
                    contentColor = Color.White,
                    modifier = Modifier
                        .testTag("home_quick_add_fab")
                        .shadow(4.dp, expressiveActionShape, ambientColor = Color(0x333B76EF), spotColor = Color(0x407C8CF8))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF3B76EF), Color(0xFF7C8CF8))
                            ),
                            shape = expressiveActionShape
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Quick Add",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.quickAdd,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Balance Row (WCAG AAA >= 13.0:1)
            val balanceTextStyle = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 32.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )
            Text(
                text = (if (totalBalance >= 0) "+" else "") + formatKzt(totalBalance),
                style = balanceTextStyle,
                color = primaryTextColor
            )

            Spacer(modifier = Modifier.height(3.dp))

            // Net Flow & Savings Rate Subtitle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isPositiveFlow) "+${formatKzt(monthlyNetFlow)}" else formatKzt(monthlyNetFlow),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isPositiveFlow) (if (isDark) Color(0xFF4ADE80) else Color(0xFF047857)) else (if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "•  ${strings.savingsRate} ${savingsRate.toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dual Frosted Income / Expense Sub-Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val subCardShape = RoundedCornerShape(14.dp)
                val incomeSubCardBg = if (isDark) {
                    Brush.linearGradient(listOf(Color(0x331E2A4A), Color(0x26111827)))
                } else {
                    Brush.linearGradient(listOf(Color(0xCCFFFFFF), Color(0xB3F0F4FD)))
                }
                val expenseSubCardBg = incomeSubCardBg

                val incomeBorder = BorderStroke(1.dp, if (isDark) Color(0x334ADE80) else Color(0x4D047857))
                val expenseBorder = BorderStroke(1.dp, if (isDark) Color(0x33FB7185) else Color(0x4DBE123C))

                // Income Card
                Surface(
                    shape = subCardShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clip(subCardShape)
                        .background(incomeSubCardBg, subCardShape)
                        .border(incomeBorder, subCardShape)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0x264ADE80) else Color(0x26047857)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = strings.income,
                                tint = if (isDark) Color(0xFF4ADE80) else Color(0xFF047857),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(9.dp))
                        Column {
                            Text(
                                text = strings.income,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                            )
                            Text(
                                text = "+${formatKzt(monthlyIncome)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = if (isDark) Color(0xFF4ADE80) else Color(0xFF047857),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Expense Card
                Surface(
                    shape = subCardShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clip(subCardShape)
                        .background(expenseSubCardBg, subCardShape)
                        .border(expenseBorder, subCardShape)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0x26FB7185) else Color(0x26BE123C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = strings.expense,
                                tint = if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(9.dp))
                        Column {
                            Text(
                                text = strings.expense,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                            )
                            Text(
                                text = "-${formatKzt(monthlyExpense)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C),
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
    cardShape: Shape = RoundedCornerShape(16.dp)
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isDark = isSystemInDarkTheme()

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
                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectedAccountId != null) {
                    Surface(
                        onClick = {
                            tactile.onToggle()
                            onAccountSelect(null)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDark) Color(0x333B76EF) else Color(0x1F3B76EF),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = strings.allWord,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB),
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "+ ${strings.addWord}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB),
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
                    targetValue = if (isSelected) 2.dp else 1.dp,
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
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .width(165.dp)
                        .glassmorphic(
                            shape = cardShape,
                            isDark = isDark,
                            elevation = if (isSelected) 6.dp else 2.dp,
                            customBorder = BorderStroke(
                                borderAnim,
                                if (isSelected) brandColor else (if (isDark) Color(0x338FA3F9) else Color(0x333B76EF))
                            )
                        )
                        .testTag("account_card_${account.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Brand badge & name
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val brandShape = when (account.bankBrand) {
                                    BankBrand.KASPI -> RoundedCornerShape(8.dp)
                                    BankBrand.FREEDOM -> app.dapter.finance.ui.theme.M3ExpressiveShapes.AsymmetricLeaf
                                    BankBrand.HALYK -> app.dapter.finance.ui.theme.M3ExpressiveShapes.Squircle
                                    BankBrand.FORTE -> app.dapter.finance.ui.theme.M3ExpressiveShapes.CutCornerSmall
                                    else -> CircleShape
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(brandShape)
                                        .background(brandColor),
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
                                            fontSize = 11.sp
                                        ),
                                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                                        maxLines = 1
                                    )
                                    if (account.lastFourDigits != null) {
                                        Text(
                                            text = "•••• ${account.lastFourDigits}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                                        )
                                    }
                                }
                            }

                            if (onDeleteAccountClick != null) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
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
                                        tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = formatCurrencyAmount(account.balance, account.currency),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = if (account.balance >= 0) (if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)) else (if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C))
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
                                    .background(brandColor.copy(alpha = 0.2f))
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(brandColor.copy(alpha = 0.4f))
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(brandColor.copy(alpha = 0.7f))
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(brandColor)
                            )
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
                color = Color.Transparent,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .width(96.dp)
                    .height(96.dp)
                    .glassmorphic(
                        shape = cardShape,
                        isDark = isDark,
                        elevation = 2.dp
                    )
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
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF3B76EF), Color(0xFF7C8CF8))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.addWord,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB)
                    )
                }
            }
        }
    }
}

@Composable
fun CashFlowHeatmapCard(
    cashFlowDays: List<app.dapter.finance.domain.model.CashFlowDay>,
    onDayClick: (app.dapter.finance.domain.model.CashFlowDay) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isDark = isSystemInDarkTheme()

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        cornerSize = 18.dp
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
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                    )
                    Text(
                        text = strings.cashFlowSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                    )
                }

                // Legend
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF4ADE80) else Color(0xFF047857))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = strings.gainWord,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = strings.spendWord,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                    )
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
                                day.netFlow > 10000 -> if (isDark) Color(0xFF4ADE80) else Color(0xFF047857)
                                day.netFlow > 0 -> if (isDark) Color(0x664ADE80) else Color(0x66047857)
                                day.netFlow < -15000 -> if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
                                day.netFlow < 0 -> if (isDark) Color(0x66FB7185) else Color(0x66BE123C)
                                else -> if (isDark) Color(0x331E2A4A) else Color(0x1FDEE9FD)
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
                                        color = if (day.netFlow != 0.0) Color.White else (if (isDark) Color(0xFF94A3B8) else Color(0xFF475569))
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
fun MiniBankDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}
