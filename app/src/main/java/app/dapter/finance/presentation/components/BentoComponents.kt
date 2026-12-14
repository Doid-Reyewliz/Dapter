package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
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

fun formatSignedCurrencyAmount(amount: Double, currency: String): String {
    val sign = if (amount <= -0.005) "-" else ""
    return "$sign${formatCurrencyAmount(amount, currency)}"
}

fun formatMaskedCurrencyAmount(currency: String): String {
    val symbol = getCurrencySymbol(currency)
    return when (symbol) {
        "$", "£" -> "${symbol}••••"
        else -> "•••• $symbol"
    }
}

fun formatAccountBalance(amount: Double, currency: String, isPrivacyHidden: Boolean): String {
    return if (isPrivacyHidden) {
        formatMaskedCurrencyAmount(currency)
    } else {
        formatSignedCurrencyAmount(amount, currency)
    }
}

private fun resolveBentoShape(cornerSize: Dp): Shape = when {
    cornerSize >= 32.dp -> DapterShapes.extraLargeIncreased
    cornerSize >= 28.dp -> HeroCardShape
    cornerSize >= 22.dp -> BentoCardShape
    cornerSize >= 18.dp -> DapterShapes.largeIncreased
    cornerSize >= 14.dp -> CardShape
    cornerSize >= 10.dp -> SubCardShape
    else -> ChipShape
}

/**
 * Clean Material 3 Expressive Bento Card with tonal surface elevation.
 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    cornerSize: Dp = 24.dp,
    shape: Shape? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val effectiveShape = shape ?: resolveBentoShape(cornerSize)
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScaleState = animateFloatAsState(
            targetValue = if (isPressed) 0.96f else 1f,
            animationSpec = ExpressiveMotionTokens.fastSpatial(),
            label = "bento_card_press_scale"
        )
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier.graphicsLayer {
                val scale = pressScaleState.value
                scaleX = scale
                scaleY = scale
            },
            shape = effectiveShape,
            color = containerColor,
            border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
            tonalElevation = 0.dp
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = effectiveShape,
            color = containerColor,
            border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
            tonalElevation = 0.dp
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetCashFlowHeroBento(
    totalBalance: Double,
    monthlyIncome: Double,
    monthlyExpense: Double,
    monthlyNetFlow: Double,
    savingsRate: Double,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    heroShape: Shape = HeroCardShape,
    headerConfig: HeaderTypographyConfig = HeaderTypographyConfig(),
    expressiveActionShape: Shape = SubCardShape
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isPositiveFlow = monthlyNetFlow >= 0

    Surface(
        shape = heroShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row: Label & Quick Add action button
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
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.totalBalance.uppercase(),
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Add Action Button (>= 48.dp touch target)
                Surface(
                    onClick = {
                        tactile.onClick()
                        onQuickAddClick()
                    },
                    shape = expressiveActionShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("home_quick_add_fab")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = strings.quickAdd,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.quickAdd,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Balance Row
            Text(
                text = (if (totalBalance >= 0) "+" else "") + formatKzt(totalBalance),
                style = MaterialTheme.typography.headlineLargeEmphasized.tabularMoney(),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Net Flow & Savings Rate Subtitle
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isPositiveFlow) "+${formatKzt(monthlyNetFlow)}" else formatKzt(monthlyNetFlow),
                    style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                    color = if (isPositiveFlow) MaterialTheme.incomeColor else MaterialTheme.expenseColor
                )
                Text(
                    text = "•  ${strings.savingsRate} ${savingsRate.toInt()}%",
                    style = MaterialTheme.typography.bodySmall.tabularMoney(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dual Sub-Cards (Income & Expense)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Income Card
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.income,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+${formatKzt(monthlyIncome)}",
                                style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.incomeColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Expense Card
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.expense,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "-${formatKzt(monthlyExpense)}",
                                style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.expenseColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
    cardShape: Shape = CardShape
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.accountsAndCards.uppercase(),
                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (selectedAccountId != null) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(ChipShape)
                            .clickable(role = Role.Button) {
                                tactile.onToggle()
                                onAccountSelect(null)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = strings.allWord,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(ChipShape)
                        .clickable(role = Role.Button) {
                            tactile.onClick()
                            onAddAccountClick()
                        }
                        .testTag("add_account_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ ${strings.addWord}",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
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
                val brandColor = remember(account) { CategoryVisualRegistry.getBankColor(account) }
                val brandTextColor = remember(account.bankBrand, isDark) {
                    getAccessibleBankBrandTextColor(account.bankBrand, isDark)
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

                val borderProgressState = animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    label = "border_progress"
                )

                Surface(
                    onClick = {
                        tactile.onToggle()
                        onAccountSelect(if (isSelected) null else account.id)
                    },
                    shape = cardShape,
                    color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .width(200.dp)
                        .heightIn(min = 140.dp)
                        .clip(cardShape)
                        .drawWithCache {
                            val outline = cardShape.createOutline(size, layoutDirection, this)
                            onDrawWithContent {
                                drawContent()
                                val progress = borderProgressState.value.coerceIn(0f, 1f)
                                if (progress > 0.01f) {
                                    val strokePx = (1.dp.toPx() + 1.dp.toPx() * progress) * 2f
                                    drawOutline(
                                        outline = outline,
                                        color = brandColor.copy(alpha = progress),
                                        style = Stroke(width = strokePx)
                                    )
                                }
                            }
                        }
                        .testTag("account_card_${account.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Brand badge & name
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BankBrandLogo(
                                bankBrand = account.bankBrand,
                                size = 32.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.bankBrand.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (account.lastFourDigits != null) {
                                    Text(
                                        text = "•••• ${account.lastFourDigits}",
                                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                        Text(
                            text = formatAccountBalance(account.balance, account.currency, isPrivacyHidden),
                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                            color = if (isPrivacyHidden || account.balance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.expenseColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Bottom Row: Activity rhythm bars + optional Delete button (>= 48.dp touch target)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val baseTrack = MaterialTheme.colorScheme.surfaceContainerHighest
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(lerp(baseTrack, brandColor, 0.25f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(lerp(baseTrack, brandColor, 0.50f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(lerp(baseTrack, brandColor, 0.75f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(brandColor)
                                )
                            }

                            if (onDeleteAccountClick != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        tactile.onClick()
                                        onDeleteAccountClick(account)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_account_${account.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.btnDelete,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .widthIn(min = 112.dp)
                    .heightIn(min = 140.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = strings.addAccount,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.addWord,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashFlowHeatmapCard(
    cashFlowDays: List<app.dapter.finance.domain.model.CashFlowDay>,
    onDayClick: (app.dapter.finance.domain.model.CashFlowDay) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val chunked = remember(cashFlowDays) { cashFlowDays.chunked(7) }
    val gridSizeState = remember { androidx.compose.runtime.mutableStateOf(IntSize.Zero) }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = BentoCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = strings.cashFlowHeatmap,
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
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

                // Legend
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4 rows x 7 columns grid (28 days) with grid-level pointerInput (no < 48dp clickable nodes)
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { gridSizeState.value = it }
                    .pointerInput(chunked) {
                        detectTapGestures { offset ->
                            val size = gridSizeState.value
                            if (chunked.isEmpty() || size.width <= 0 || size.height <= 0) return@detectTapGestures
                            val rowIdx = ((offset.y / size.height) * chunked.size).toInt()
                                .coerceIn(0, chunked.lastIndex)
                            val row = chunked[rowIdx]
                            val colIdx = ((offset.x / size.width) * 7).toInt().coerceIn(0, 6)
                            row.getOrNull(colIdx)?.let(onDayClick)
                        }
                    }
            ) {
                chunked.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        week.forEach { day ->
                            val (cellColor, cellTextColor) = when {
                                day.netFlow > 10000 -> MaterialTheme.mintBadgeColor to MaterialTheme.onMintBadgeColor
                                day.netFlow > 0 -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.incomeColor
                                day.netFlow < -15000 -> MaterialTheme.peachBadgeColor to MaterialTheme.onPeachBadgeColor
                                day.netFlow < 0 -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.expenseColor
                                else -> MaterialTheme.colorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(ChipShape)
                                    .background(cellColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                    color = cellTextColor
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

@Preview(name = "Light Mode", showBackground = true)
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun BentoComponentsPreview() {
    DapterTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BentoCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Clean Bento Card",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Standard M3 container with pure tonal surface",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            NetCashFlowHeroBento(
                totalBalance = 1_250_000.0,
                monthlyIncome = 850_000.0,
                monthlyExpense = 320_000.0,
                monthlyNetFlow = 530_000.0,
                savingsRate = 62.0,
                onQuickAddClick = {}
            )
        }
    }
}
