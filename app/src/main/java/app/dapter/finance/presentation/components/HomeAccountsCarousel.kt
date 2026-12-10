package app.dapter.finance.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.launch

/**
 * Material 3 Expressive Multi-Browse Carousel (`HorizontalMultiBrowseCarousel`) for Accounts & Cards.
 *
 * - Uses official `androidx.compose.material3.carousel` (`maskClip`, `maskBorder`, `carouselItemDrawInfo`)
 *   for smooth 120fps scroll-linked morphing between expanded hero account cards and compressed
 *   vertical bank-logo pills.
 * - Keeps a compact vertical "+" Add Account pill pinned cleanly at the right edge of the row.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeAccountsCarousel(
    accounts: List<Account>,
    selectedAccountId: Long?,
    onAccountSelect: (Long?) -> Unit,
    onAddAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteAccountClick: ((Account) -> Unit)? = null,
    onEditAccountClick: ((Account) -> Unit)? = null,
    cardShape: Shape = RoundedCornerShape(24.dp)
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()
    val coroutineScope = rememberCoroutineScope()
    val cardHeight = 124.dp

    Column(modifier = modifier.fillMaxWidth()) {
        // Section Header Row (shows "All" filter reset chip only when filtering by an account)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
            )

            if (selectedAccountId != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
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
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (accounts.isEmpty()) {
            // Empty state: clean full-width Add Account pill
            Surface(
                onClick = {
                    tactile.onClick()
                    onAddAccountClick()
                },
                shape = cardShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.76f else 0.90f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
                    .testTag("add_account_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = strings.addAccount,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.addAccount,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            return
        }

        val carouselState = rememberCarouselState { accounts.size }

        // Sync carousel position cleanly whenever selectedAccountId changes
        LaunchedEffect(selectedAccountId, accounts.size) {
            if (selectedAccountId != null) {
                val targetIndex = accounts.indexOfFirst { it.id == selectedAccountId }
                if (targetIndex >= 0 && targetIndex != carouselState.currentItem) {
                    carouselState.animateScrollToItem(targetIndex)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Official Material 3 Expressive Multi-Browse Carousel:
            // preferredItemWidth = 252.dp mathematically guarantees largeCount = 1 (one full hero card)
            // flanked by sleek compressed vertical bank-logo pills, with 1:1 animateScrollToItem alignment.
            HorizontalMultiBrowseCarousel(
                state = carouselState,
                preferredItemWidth = 252.dp,
                itemSpacing = 8.dp,
                minSmallItemWidth = 48.dp,
                maxSmallItemWidth = 58.dp,
                contentPadding = PaddingValues(0.dp),
                flingBehavior = CarouselDefaults.singleAdvanceFlingBehavior(state = carouselState),
                modifier = Modifier
                    .weight(1f)
                    .height(cardHeight)
                    .testTag("home_accounts_lazy_row")
            ) { index ->
                val account = accounts.getOrNull(index) ?: return@HorizontalMultiBrowseCarousel
                val isSelected = selectedAccountId == account.id
                val brandColor = remember(account) { CategoryVisualRegistry.getBankColor(account) }

                val cardBg = remember(brandColor, isDark) {
                    if (isDark) {
                        lerp(Color(0xFF141822), brandColor, 0.24f)
                    } else {
                        lerp(Color(0xFFEEF3FA), brandColor, 0.15f)
                    }
                }
                val cardBorderColor = remember(brandColor, isDark, isSelected) {
                    brandColor.copy(
                        alpha = when {
                            isSelected -> if (isDark) 0.78f else 0.62f
                            isDark -> 0.22f
                            else -> 0.20f
                        }
                    )
                }
                val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .maskClip(cardShape)
                        .background(cardBg)
                        .maskBorder(
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, cardBorderColor),
                            shape = cardShape
                        )
                        .combinedClickable(
                            onClick = {
                                tactile.onToggle()
                                val info = carouselItemDrawInfo
                                val isCompressed = info.maxSize > info.minSize &&
                                    info.size < info.minSize + (info.maxSize - info.minSize) * 0.65f
                                if (isCompressed) {
                                    onAccountSelect(account.id)
                                } else {
                                    onAccountSelect(if (isSelected) null else account.id)
                                }
                            },
                            onLongClick = {
                                tactile.onLongPress()
                                onEditAccountClick?.invoke(account)
                            }
                        )
                        .testTag("account_card_${account.id}")
                ) {
                    // Layer 1: Collapsed Vertical Pill Content (centered bank logo tracked to maskRect.center.x in 120fps draw phase)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val info = carouselItemDrawInfo
                                val span = (info.maxSize - info.minSize).coerceAtLeast(1f)
                                val expandFraction = if (accounts.size == 1 || info.maxSize <= info.minSize + 2f) {
                                    1f
                                } else {
                                    ((info.size - info.minSize) / span).coerceIn(0f, 1f)
                                }
                                alpha = (1f - ((expandFraction - 0.58f) / 0.14f)).coerceIn(0f, 1f)
                                translationX = info.maskRect.center.x - (size.width / 2f)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        BankBrandLogo(
                            bankBrand = account.bankBrand,
                            size = 36.dp
                        )
                    }

                    // Layer 2: Expanded Account Card Content (smoothly glides & fades in with carouselItemDrawInfo)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val info = carouselItemDrawInfo
                                val span = (info.maxSize - info.minSize).coerceAtLeast(1f)
                                val expandFraction = if (accounts.size == 1 || info.maxSize <= info.minSize + 2f) {
                                    1f
                                } else {
                                    ((info.size - info.minSize) / span).coerceIn(0f, 1f)
                                }
                                alpha = ((expandFraction - 0.72f) / 0.20f).coerceIn(0f, 1f)
                                translationX = info.maskRect.left
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BankBrandLogo(
                                bankBrand = account.bankBrand,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val localizedBrandTitle = if (account.bankBrand == BankBrand.CASH) {
                                    when (strings.language) {
                                        AppLanguage.KAZAKH -> "ҚОЛМА-ҚОЛ"
                                        AppLanguage.RUSSIAN -> "НАЛИЧНЫЕ"
                                        AppLanguage.ENGLISH -> "CASH"
                                    }
                                } else {
                                    account.bankBrand.displayName.uppercase()
                                }
                                Text(
                                    text = localizedBrandTitle,
                                    style = MaterialTheme.typography.labelMediumEmphasized.copy(
                                        letterSpacing = 0.5.sp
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatAccountBalance(account.balance, account.currency, isPrivacyHidden),
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = if (isPrivacyHidden || account.balance >= 0) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.expenseColor
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                            )

                            if (onEditAccountClick != null || onDeleteAccountClick != null) {
                                val actionBoxBg = if (isDark) {
                                    Color.Black.copy(alpha = 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onEditAccountClick != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(actionBoxBg)
                                                .clickable(role = Role.Button) {
                                                    val info = carouselItemDrawInfo
                                                    val isCompressed = info.maxSize > info.minSize &&
                                                        info.size < info.minSize + (info.maxSize - info.minSize) * 0.70f
                                                    if (isCompressed) {
                                                        tactile.onToggle()
                                                        onAccountSelect(account.id)
                                                    } else {
                                                        tactile.onClick()
                                                        onEditAccountClick(account)
                                                    }
                                                }
                                                .testTag("edit_account_${account.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = strings.editWord,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    if (onDeleteAccountClick != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(actionBoxBg)
                                                .clickable(role = Role.Button) {
                                                    val info = carouselItemDrawInfo
                                                    val isCompressed = info.maxSize > info.minSize &&
                                                        info.size < info.minSize + (info.maxSize - info.minSize) * 0.70f
                                                    if (isCompressed) {
                                                        tactile.onToggle()
                                                        onAccountSelect(account.id)
                                                    } else {
                                                        tactile.onClick()
                                                        onDeleteAccountClick(account)
                                                    }
                                                }
                                                .testTag("delete_account_${account.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = strings.btnDelete,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pinned Compact Vertical "+" Add Account Pill on the Right Edge
            Surface(
                onClick = {
                    tactile.onClick()
                    onAddAccountClick()
                },
                shape = cardShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.76f else 0.90f),
                modifier = Modifier
                    .width(58.dp)
                    .height(cardHeight)
                    .testTag("add_account_btn")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDark) Color.Black.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = strings.addAccount,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
