package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.navigation.LocalNavAnimatedVisibilityScope
import app.dapter.finance.presentation.navigation.LocalSharedTransitionScope
import app.dapter.finance.ui.theme.BerekeGreen
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.CashIndigo
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.EurasianBlue
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.JusanOrange
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.ListItemPosition
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Returns authentic brand badge color for graphic pills and badges.
 */
fun getBankBrandColor(brand: BankBrand?): Color {
    return when (brand) {
        BankBrand.KASPI -> KaspiRed
        BankBrand.HALYK -> HalykGreen
        BankBrand.FREEDOM -> FreedomTeal
        BankBrand.FORTE -> ForteMaroon
        BankBrand.BEREKE -> BerekeGreen
        BankBrand.JUSAN -> JusanOrange
        BankBrand.EUBANK -> EurasianBlue
        BankBrand.CASH -> CashIndigo
        BankBrand.BCC -> Color(0xFF009688)
        BankBrand.HCB -> Color(0xFFE51937)
        BankBrand.SIMPLY -> Color(0xFFFF7A00)
        BankBrand.OTHER, null -> Color(0xFF546E7A)
    }
}

/**
 * Provides WCAG 2.1 AA (>= 4.5:1) compliant text colors for bank account labels across all
 * light (`FrostSurfaceContainer*` / `PrimaryContainerLight`) and dark (`ObsidianSurfaceContainer*`
 * / `PrimaryContainerDark`) tonal surfaces.
 */
fun getAccessibleBankBrandTextColor(brand: BankBrand?, isDark: Boolean): Color {
    return when (brand) {
        BankBrand.KASPI -> if (isDark) Color(0xFFFF7A7A) else Color(0xFFB91C1C)
        BankBrand.HALYK -> if (isDark) Color(0xFF34D399) else Color(0xFF03694B)
        BankBrand.FREEDOM -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0B635C)
        BankBrand.FORTE -> if (isDark) Color(0xFFFB7B8E) else Color(0xFF881337)
        BankBrand.BEREKE -> if (isDark) Color(0xFF4ADE80) else Color(0xFF166534)
        BankBrand.JUSAN -> if (isDark) Color(0xFFFB923C) else Color(0xFF9A3412)
        BankBrand.EUBANK -> if (isDark) Color(0xFF60A5FA) else Color(0xFF1E40AF)
        BankBrand.CASH -> if (isDark) Color(0xFF939DFB) else Color(0xFF3730A3)
        BankBrand.BCC -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0B635C)
        BankBrand.HCB -> if (isDark) Color(0xFFFF7A7A) else Color(0xFFB91C1C)
        BankBrand.SIMPLY -> if (isDark) Color(0xFFFB923C) else Color(0xFF9C340A)
        BankBrand.OTHER, null -> if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    }
}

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

    if (tx.tags.any { hasCashbackKeywords(it) } || hasCashbackKeywords(tx.note)) {
        return 150.0
    }
    return null
}

/**
 * Material 3 Expressive Tonal Activity Transaction Card.
 *
 * Features:
 * - Solid tonal `surfaceContainer` / `primaryContainer` elevation
 * - Tactile `MotionScheme` spatial press feedback (0.97f scale)
 * - 42.dp expressive category icon container
 * - WCAG 2.1 AA/AAA typography for tabular amounts, merchant, and bank tags
 * - >= 48.dp touch targets on all interactive controls
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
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
    itemPosition: ListItemPosition = ListItemPosition.SINGLE,
    modifier: Modifier = Modifier,
    sharedBoundsKey: String = "tx_card_${tx.id}"
) {
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()
    val tactile = rememberTactileFeedback()
    val timeFormat = remember(strings.language) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag(strings.language.code))
    }

    val isGroupParent = children.isNotEmpty()
    val netAmount = if (isGroupParent) TransactionGroup.calculateNetAmount(tx, children) else tx.amount

    val accessibleBankTextColor = remember(account, isDark) {
        getAccessibleBankBrandTextColor(account?.bankBrand, isDark)
    }
    val categoryColor = remember(category) { CategoryVisualRegistry.getColor(category?.colorHex) }
    val catShape = remember(category) { CategoryVisualRegistry.getCategoryShape(category?.iconName) }
    val cashbackAmount = remember(tx, children) { detectCashbackAmount(tx, children) }
    val hasNote = remember(tx.note) { tx.note.isNotBlank() }

    val cardShape = remember(itemPosition) {
        listItemPositionShape(itemPosition)
    }

    val selectedBorderColor = MaterialTheme.colorScheme.primary
    val highlightPulseState = animateFloatAsState(
        targetValue = if (isNewlyAdded) 1f else 0f,
        animationSpec = ExpressiveMotionTokens.effectsTween(durationMillis = 1000),
        label = "activity_card_border_pulse"
    )

    val cardBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val cardPrimaryTextColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val cardSecondaryTextColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val txInteractionSource = remember { MutableInteractionSource() }
    val isTxPressed by txInteractionSource.collectIsPressedAsState()
    val txPressScaleState = animateFloatAsState(
        targetValue = if (isTxPressed) 0.97f else 1f,
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "tx_card_press_scale"
    )

    val sharedSurfaceModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = sharedBoundsKey),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.ContainerBoundsTransform
            )
        }
    } else {
        Modifier
    }
    val sharedMerchantModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "${sharedBoundsKey}_merchant"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
            )
        }
    } else {
        Modifier
    }
    val sharedAmountModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "${sharedBoundsKey}_amount"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
            )
        }
    } else {
        Modifier
    }

    Surface(
        shape = cardShape,
        color = cardBg,
        modifier = modifier
            .then(sharedSurfaceModifier)
            .fillMaxWidth()
            .graphicsLayer {
                val scale = txPressScaleState.value
                scaleX = scale
                scaleY = scale
            }
            .clip(cardShape)
            .drawWithCache {
                val outline = cardShape.createOutline(size, layoutDirection, this)
                val strokePx = 1.dp.toPx() * 2f
                onDrawWithContent {
                    drawContent()
                    if (isSelected || (isNewlyAdded && highlightPulseState.value > 0.01f)) {
                        val borderColor = if (isSelected) {
                            selectedBorderColor
                        } else {
                            selectedBorderColor.copy(
                                alpha = 0.6f * highlightPulseState.value.coerceIn(0f, 1f)
                            )
                        }
                        drawOutline(
                            outline = outline,
                            color = borderColor,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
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
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                // 42.dp Category Icon Container with unified category tonal surface
                val catIconBg = CategoryVisualRegistry.getContainerColor(
                    catColor = categoryColor,
                    baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                    isDark = isDark
                )
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(catShape)
                        .background(catIconBg),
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

                // Middle Column: Merchant / Title, Badges, Account, Category Chip, Tags
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tx.merchant.ifBlank { category?.name ?: "Transaction" },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = cardPrimaryTextColor,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .then(sharedMerchantModifier)
                        )

                        if (isNewlyAdded) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "NEW",
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (isGroupParent) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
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
                                        style = MaterialTheme.typography.labelSmallEmphasized,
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
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = accessibleBankTextColor,
                                maxLines = 1
                            )
                        }

                        // High-Contrast Category Chip
                        val subcategory = subcategories.firstOrNull { it.id == tx.subcategoryId }
                        val categoryTitle = subcategory?.name ?: category?.name
                        if (!categoryTitle.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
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
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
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
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.mintBadgeColor,
                            modifier = Modifier.testTag("cashback_badge_${tx.id}")
                        ) {
                            Text(
                                text = "+${formatKzt(cashbackAmount)} cashback",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.onMintBadgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // SubtitleTag pill: note indicator
                    if (hasNote) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubtitleTagPill(
                                text = tx.note.trim().take(24) + if (tx.note.trim().length > 24) "…" else "",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("subtitle_note_tag_${tx.id}")
                            )
                        }
                    }

                    // Tags row (hide internal technical capture tags such as auto_captured)
                    val visibleTags = remember(tx.tags) {
                        tx.tags.filterNot { it.removePrefix("#").equals("auto_captured", ignoreCase = true) }
                    }
                    if (visibleTags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            visibleTags.take(3).forEach { tag ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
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
                        TransactionType.EXPENSE -> "-₸$formattedNumber" to cardPrimaryTextColor
                        TransactionType.TRANSFER -> "₸$formattedNumber" to MaterialTheme.colorScheme.primary
                    }

                    Text(
                        text = if (!isForeign) amountText else {
                            val sign = when (tx.type) {
                                TransactionType.INCOME -> "+"
                                TransactionType.EXPENSE -> "-"
                                else -> ""
                            }
                            "$sign${formatCurrencyAmount(displayAmount, tx.currency)}"
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = amountColor,
                        modifier = sharedAmountModifier
                    )

                    // Strikethrough original amount if parent with offset
                    if (isGroupParent && kotlin.math.abs(netAmount - tx.amount) > 0.001) {
                        val origNumber = String.format(Locale.US, "%,.2f", tx.amount)
                        val origSign = if (tx.type == TransactionType.EXPENSE) "-" else "+"
                        Text(
                            text = "$origSign₸$origNumber",
                            style = MaterialTheme.typography.labelSmall.copy(
                                textDecoration = TextDecoration.LineThrough
                            ).tabularMoney(),
                            color = cardSecondaryTextColor
                        )
                    }

                    // Secondary currency row
                    if (isForeign) {
                        Text(
                            text = "≈ ${formatKzt(kztEquivalent)}",
                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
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
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            color = cardSecondaryTextColor
                        )

                        if (isGroupParent) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    tactile.onToggle()
                                    onToggleExpand()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = cardSecondaryTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Group Composition
            val expandSpec = ExpressiveMotionTokens.defaultSpatial<IntSize>()
            val shrinkSpec = ExpressiveMotionTokens.fastEffects<IntSize>()
            val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()

            AnimatedVisibility(
                visible = isGroupParent && isExpanded,
                enter = expandVertically(expandSpec) + fadeIn(fadeSpec),
                exit = shrinkVertically(shrinkSpec) + fadeOut(fadeSpec)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${strings.groupComposition} (${children.size})",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )

                    children.forEach { child ->
                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(1.dp, childColor.copy(alpha = 0.5f), CircleShape),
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
                                            style = MaterialTheme.typography.bodySmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = timeFormat.format(Date(child.timestamp)),
                                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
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
                                        TransactionType.EXPENSE -> "-" to MaterialTheme.colorScheme.onSurface
                                        TransactionType.TRANSFER -> "" to MaterialTheme.colorScheme.primary
                                    }
                                    Text(
                                        text = "$childSign₸$childFormatted",
                                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                        color = childColor
                                    )
                                    IconButton(
                                        onClick = {
                                            tactile.onClick()
                                            onUngroupChild(child)
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LinkOff,
                                            contentDescription = strings.ungroupTransaction,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

@Composable
private fun SubtitleTagPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Preview(name = "Activity Card - Light", showBackground = true)
@Preview(name = "Activity Card - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ActivityTransactionCardPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(16.dp)) {
            ActivityTransactionCard(
                tx = Transaction(
                    id = 1L,
                    accountId = 1L,
                    categoryId = 1L,
                    amount = 14500.0,
                    type = TransactionType.EXPENSE,
                    merchant = "Magnum Daily",
                    note = "Groceries +150 ₸ cashback",
                    tags = listOf("food", "market"),
                    timestamp = System.currentTimeMillis()
                ),
                category = Category(
                    id = 1L,
                    name = "Supermarket",
                    iconName = "ShoppingCart",
                    colorHex = "#3B76EF",
                    type = TransactionType.EXPENSE
                ),
                account = Account(
                    id = 1L,
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    bankBrand = BankBrand.KASPI,
                    colorHex = "#F44336",
                    balance = 125000.0
                )
            )
        }
    }
}

@Preview(name = "Activity Card Grouped - Light", showBackground = true)
@Preview(name = "Activity Card Grouped - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ActivityTransactionCardGroupedPreview() {
    val parentTx = Transaction(
        id = 2L,
        accountId = 1L,
        categoryId = 2L,
        amount = 8900.0,
        type = TransactionType.EXPENSE,
        merchant = "Mega Center",
        timestamp = System.currentTimeMillis()
    )
    val childTx1 = Transaction(
        id = 3L,
        accountId = 1L,
        categoryId = 2L,
        amount = 5400.0,
        type = TransactionType.EXPENSE,
        merchant = "Zara",
        timestamp = System.currentTimeMillis()
    )
    val childTx2 = Transaction(
        id = 4L,
        accountId = 1L,
        categoryId = 3L,
        amount = 3500.0,
        type = TransactionType.EXPENSE,
        merchant = "Coffee Day",
        timestamp = System.currentTimeMillis()
    )
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(16.dp)) {
            ActivityTransactionCard(
                tx = parentTx,
                category = Category(
                    id = 2L,
                    name = "Shopping",
                    iconName = "ShoppingBag",
                    colorHex = "#7C8CF8",
                    type = TransactionType.EXPENSE
                ),
                account = Account(
                    id = 1L,
                    name = "Halyk Bonus",
                    type = AccountType.DEBIT_CARD,
                    bankBrand = BankBrand.HALYK,
                    colorHex = "#00A75C",
                    balance = 85000.0
                ),
                children = listOf(childTx1, childTx2),
                isExpanded = true
            )
        }
    }
}
