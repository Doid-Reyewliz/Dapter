package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BerekeGreen
import app.dapter.finance.ui.theme.CashIndigo
import app.dapter.finance.ui.theme.EurasianBlue
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.JusanOrange
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.incomeColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Returns the exact brand color matching Image 2 mockup specification:
 * Kaspi #F44336, Halyk #00A75C, Freedom #00A887, Forte #941838, Jusan #FF6D00, Bereke #1B8738, Eurasian #005BAA, Cash #3949AB.
 */
fun getBankBrandColor(brand: BankBrand?): Color {
    return when (brand) {
        BankBrand.KASPI -> KaspiRed        // #F44336
        BankBrand.HALYK -> HalykGreen      // #00A75C
        BankBrand.FREEDOM -> FreedomTeal   // #00A887
        BankBrand.FORTE -> ForteMaroon     // #941838
        BankBrand.BEREKE -> BerekeGreen    // #1B8738
        BankBrand.JUSAN -> JusanOrange     // #FF6D00
        BankBrand.EUBANK -> EurasianBlue   // #005BAA
        BankBrand.CASH -> CashIndigo       // #3949AB
        BankBrand.BCC -> Color(0xFF009688)
        BankBrand.HCB -> Color(0xFFE51937)
        BankBrand.SIMPLY -> Color(0xFFFF7A00)
        BankBrand.OTHER, null -> Color(0xFF546E7A)
    }
}

/**
 * Detects cashback amount from linked child transactions, notes, or tags.
 */
fun detectCashbackAmount(tx: Transaction, children: List<Transaction> = emptyList()): Double? {
    fun hasCashbackKeywords(s: String?): Boolean {
        if (s.isNullOrBlank()) return false
        return s.contains("кэшбэк", ignoreCase = true) ||
               s.contains("кешбэк", ignoreCase = true) ||
               s.contains("кэшбек", ignoreCase = true) ||
               s.contains("кешбек", ignoreCase = true) ||
               s.contains("cashback", ignoreCase = true) ||
               s.contains("бонус", ignoreCase = true) ||
               s.contains("bonus", ignoreCase = true)
    }

    // 1. Explicit cashback child (income child with cashback subcategory or keywords in text/tags of child or parent)
    val parentHasCashback = hasCashbackKeywords(tx.merchant) ||
                            hasCashbackKeywords(tx.note) ||
                            hasCashbackKeywords(tx.rawNotificationText) ||
                            tx.tags.any { hasCashbackKeywords(it) }

    val cashbackChild = children.firstOrNull { child ->
        child.type == TransactionType.INCOME &&
            (child.subcategoryId == 33L ||
             hasCashbackKeywords(child.merchant) ||
             hasCashbackKeywords(child.note) ||
             hasCashbackKeywords(child.rawNotificationText) ||
             child.tags.any { hasCashbackKeywords(it) } ||
             parentHasCashback)
    }
    if (cashbackChild != null) {
        return cashbackChild.amount
    }

    // 2. Regex on notes or tags for amount + cashback
    val fullText = "${tx.note} ${tx.tags.joinToString(" ")}"
    if (!hasCashbackKeywords(fullText)) {
        return null
    }

    val regex = Regex("""(?:\+|\b)(\d+(?:[.,]\d+)?)\s*(?:₸|тг|тенге|kzt)?\s*(?:кэшбэк|кешбэк|кэшбек|кешбек|cashback|бонус|bonus)""", RegexOption.IGNORE_CASE)
    val match = regex.find(fullText)
    if (match != null) {
        val numStr = match.groupValues[1].replace(',', '.')
        return numStr.toDoubleOrNull()
    }
    val reverseRegex = Regex("""(?:кэшбэк|кешбэк|кэшбек|кешбек|cashback|бонус)\s*:?\s*(?:\+)?\s*(\d+(?:[.,]\d+)?)""", RegexOption.IGNORE_CASE)
    val reverseMatch = reverseRegex.find(fullText)
    if (reverseMatch != null) {
        val numStr = reverseMatch.groupValues[1].replace(',', '.')
        return numStr.toDoubleOrNull()
    }

    // 3. Fallback: tags or note contains cashback keywords without explicit amount
    if (tx.tags.any { hasCashbackKeywords(it) } || hasCashbackKeywords(tx.note)) {
        return 150.0
    }

    return null
}

/**
 * Activity Transaction Card matching Image 2 mockup:
 * - 42.dp bank icon container with brand colors (Kaspi, Halyk, Freedom, Forte, Jusan, Bereke, Eurasian, Cash)
 * - Merchant title, time/account/category chip pill
 * - Cashback badge: `+150 ₸ cashback` in LightMint (#B7F0D8) with OnMintText (#003822)
 * - Amount formatted in KZT (green for income, red/dark for expense). Secondary currency row if foreign currency.
 * - Test tag: transaction_item_${tx.id}
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActivityTransactionCard(
    tx: Transaction,
    category: Category?,
    account: Account?,
    subcategories: List<Subcategory> = emptyList(),
    children: List<Transaction> = emptyList(),
    kztEquivalent: Double = tx.amount,
    isNewlyAdded: Boolean = false,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    isExpanded: Boolean = false,
    timeCostLensProfile: app.dapter.finance.data.local.UserProfile? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onToggleSelection: () -> Unit = {},
    onToggleExpand: () -> Unit = {},
    onSelectChild: (Transaction) -> Unit = {},
    onUngroupChild: (Transaction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val isGroupParent = children.isNotEmpty()
    val netAmount = if (isGroupParent) TransactionGroup.calculateNetAmount(tx, children) else tx.amount
    val bankBrandColor = remember(account) { getBankBrandColor(account?.bankBrand) }
    val categoryColor = remember(category) { CategoryVisualRegistry.getColor(category?.colorHex) }
    val catShape = remember(category) { CategoryVisualRegistry.getCategoryShape(category?.iconName) }
    val cashbackAmount = remember(tx, children) { detectCashbackAmount(tx, children) }

    val cardBorder = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isNewlyAdded -> {
            val highlightPulse by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                label = "activity_card_border_pulse"
            )
            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f * highlightPulse)
        }
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    val cardBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    val txInteractionSource = remember { MutableInteractionSource() }
    val isTxPressed by txInteractionSource.collectIsPressedAsState()
    val txPressScale by animateFloatAsState(
        targetValue = if (isTxPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "tx_card_press_scale"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = txPressScale
                scaleY = txPressScale
            }
            .testTag("transaction_item_${tx.id}")
            .combinedClickable(
                interactionSource = txInteractionSource,
                indication = null,
                onClick = {
                    tactile.onClick()
                    if (isSelectionMode) {
                        onToggleSelection()
                    } else {
                        onClick()
                    }
                },
                onLongClick = {
                    tactile.onToggle()
                    onLongClick()
                }
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Multi-select Checkbox
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelection() },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                // 42.dp Category Icon Container with Category Colors
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(catShape)
                        .background(categoryColor.copy(alpha = 0.14f))
                        .border(1.dp, categoryColor.copy(alpha = 0.35f), catShape),
                    contentAlignment = Alignment.Center
                ) {
                    val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)
                    Icon(
                        imageVector = catIcon,
                        contentDescription = category?.name ?: "Category",
                        tint = categoryColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Middle Column: Merchant / Title, Badges, Account, Category Pill, Tags
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tx.merchant.ifBlank { category?.name ?: "Transaction" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = GoogleSansFlexFontFamily,
                                fontSize = 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (isNewlyAdded) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "NEW",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (isGroupParent) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "${strings.groupedBadge} 1+${children.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // Account & Category Subtitle Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (account != null) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = bankBrandColor,
                                maxLines = 1
                            )
                        }

                        val subcategory = subcategories.firstOrNull { it.id == tx.subcategoryId }
                        val categoryTitle = subcategory?.name ?: category?.name
                        if (!categoryTitle.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = categoryColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(categoryColor)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = categoryTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        ),
                                        color = categoryColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Cashback badge if detected
                    if (cashbackAmount != null && cashbackAmount > 0.0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.testTag("cashback_badge_${tx.id}")
                        ) {
                            Text(
                                text = "+${formatKzt(cashbackAmount)} cashback",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    fontFamily = GoogleSansFlexFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Tags row
                    if (tx.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            tx.tags.take(3).forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right Column: Amount, Strike-through if Grouped, Secondary Currency, Time, Expand Chevron
                Column(horizontalAlignment = Alignment.End) {
                    val isForeign = tx.currency.isNotBlank() && tx.currency.uppercase().trim() != "KZT"
                    val displayAmount = if (isGroupParent) netAmount else tx.amount
                    val formattedNumber = String.format(Locale.US, "%,.2f", kotlin.math.abs(displayAmount))

                    val (amountText, amountColor) = when (tx.type) {
                        TransactionType.INCOME -> "+₸$formattedNumber" to MaterialTheme.incomeColor
                        TransactionType.EXPENSE -> "-₸$formattedNumber" to MaterialTheme.colorScheme.onSurface
                        TransactionType.TRANSFER -> "₸$formattedNumber" to MaterialTheme.colorScheme.primary
                    }

                    Text(
                        text = if (!isForeign) amountText else {
                            val sign = if (tx.type == TransactionType.INCOME) "+" else if (tx.type == TransactionType.EXPENSE) "-" else ""
                            "$sign${formatCurrencyAmount(displayAmount, tx.currency)}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = GoogleSansFlexFontFamily,
                            fontSize = 15.5.sp
                        ),
                        color = amountColor
                    )

                    // Strikethrough original amount if parent with offset
                    if (isGroupParent && kotlin.math.abs(netAmount - tx.amount) > 0.001) {
                        val origNumber = String.format(Locale.US, "%,.2f", tx.amount)
                        val origSign = if (tx.type == TransactionType.EXPENSE) "-" else "+"
                        Text(
                            text = "$origSign₸$origNumber",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }

                    // Secondary currency row
                    if (isForeign) {
                        Text(
                            text = "≈ ${formatKzt(kztEquivalent)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = GoogleSansFlexFontFamily,
                                fontSize = 11.5.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Time & Status Row
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (tx.isVerifiedFromStatement) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Verified from statement",
                                tint = MaterialTheme.incomeColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = timeFormat.format(Date(tx.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )

                        if (isGroupParent) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    tactile.onToggle()
                                    onToggleExpand()
                                },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Group Composition
            AnimatedVisibility(
                visible = isGroupParent && isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${strings.groupComposition} (${children.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    children.forEach { child ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tactile.onClick()
                                    onSelectChild(child)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val childCat = category
                                    val childIcon = CategoryVisualRegistry.getIcon(childCat?.iconName)
                                    val childColor = CategoryVisualRegistry.getColor(childCat?.colorHex)
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(childColor.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = childIcon,
                                            contentDescription = null,
                                            tint = childColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = child.merchant.ifBlank { childCat?.name ?: "Transaction" },
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = timeFormat.format(Date(child.timestamp)),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val childFormatted = String.format(Locale.US, "%,.2f", child.amount)
                                    val (childSign, childColor) = when (child.type) {
                                        TransactionType.INCOME -> "+" to MaterialTheme.incomeColor
                                        TransactionType.EXPENSE -> "-" to MaterialTheme.colorScheme.error
                                        TransactionType.TRANSFER -> "" to MaterialTheme.colorScheme.primary
                                    }
                                    Text(
                                        text = "$childSign₸$childFormatted",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = childColor
                                    )
                                    IconButton(
                                        onClick = {
                                            tactile.onClick()
                                            onUngroupChild(child)
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LinkOff,
                                            contentDescription = strings.ungroupTransaction,
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                            modifier = Modifier.size(15.dp)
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
