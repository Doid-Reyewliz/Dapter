package app.dapter.finance.presentation.components

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.tabularMoney

/**
 * Horizontal Swipeable Account Cards with dedicated Trailing "+ Add" card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeAccountsCarousel(
    accounts: List<Account>,
    selectedAccountId: Long?,
    onAccountSelect: (Long?) -> Unit,
    onAddAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteAccountClick: ((Account) -> Unit)? = null,
    onEditAccountClick: ((Account) -> Unit)? = null,
    cardShape: Shape = CardShape
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val isDark = isDapterDarkTheme()

    Column(modifier = modifier.fillMaxWidth()) {
        // Section Header Row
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

        Spacer(modifier = Modifier.height(6.dp))

        // Horizontal LazyRow of Account Cards + Dedicated Trailing "+ Add" Card
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_accounts_lazy_row"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 0.dp)
        ) {
            items(
                items = accounts,
                key = { it.id }
            ) { account ->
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
                    BankBrand.CASH -> "₸"
                    BankBrand.OTHER -> "O"
                }

                val borderProgressState = animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    label = "border_progress"
                )

                Surface(
                    shape = cardShape,
                    color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .width(204.dp)
                        .heightIn(min = 144.dp)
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
                        .combinedClickable(
                            onClick = {
                                tactile.onToggle()
                                onAccountSelect(if (isSelected) null else account.id)
                            },
                            onLongClick = {
                                tactile.onLongPress()
                                onEditAccountClick?.invoke(account)
                            }
                        )
                        .testTag("account_card_${account.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Row: Brand Icon + Name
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
                                val localizedBrandTitle = if (account.bankBrand == BankBrand.CASH) {
                                    when (strings.language) {
                                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "ҚОЛМА-ҚОЛ"
                                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "НАЛИЧНЫЕ"
                                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "CASH"
                                    }
                                } else {
                                    account.bankBrand.displayName.uppercase()
                                }
                                Text(
                                    text = localizedBrandTitle,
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

                        // Balance (preserves "-" sign for negative balances; masks when privacy mode is active)
                        val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                        Text(
                            text = formatAccountBalance(account.balance, account.currency, isPrivacyHidden),
                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                            color = if (isPrivacyHidden || account.balance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.expenseColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Bottom Row: Micro brand accent bar + non-overlapping >= 48.dp Edit/Delete actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val baseTrack = MaterialTheme.colorScheme.surfaceContainerHighest
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(lerp(baseTrack, brandColor, 0.30f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(4.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(lerp(baseTrack, brandColor, 0.65f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(DapterShapes.extraSmall)
                                        .background(brandColor)
                                )
                            }

                            if (onEditAccountClick != null || onDeleteAccountClick != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (onEditAccountClick != null) {
                                        IconButton(
                                            onClick = {
                                                tactile.onClick()
                                                onEditAccountClick(account)
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("edit_account_${account.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = strings.editWord,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    if (onDeleteAccountClick != null) {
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
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated Trailing "+ Add" Account Card
            item(key = "add_account_card_trailing") {
                Surface(
                    onClick = {
                        tactile.onClick()
                        onAddAccountClick()
                    },
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .widthIn(min = 136.dp)
                        .heightIn(min = 144.dp)
                        .testTag("home_trailing_add_account_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.addAccount,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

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
}
