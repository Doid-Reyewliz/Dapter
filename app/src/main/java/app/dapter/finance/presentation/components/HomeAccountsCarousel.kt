package app.dapter.finance.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BerekeGreen
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.CashIndigo
import app.dapter.finance.ui.theme.DeepPurple
import app.dapter.finance.ui.theme.EurasianBlue
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.JusanOrange
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.M3ExpressiveShapes

/**
 * Horizontal Swipeable Account Cards with dedicated Trailing "+ Add" card.
 * Matching Sleek Home Mockup (Image 3).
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

    Column(modifier = modifier.fillMaxWidth()) {
        // Section Header Row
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
                        .clickable(role = Role.Button) {
                            tactile.onClick()
                            onAddAccountClick()
                        }
                        .testTag("add_account_btn")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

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
                val brandColor = when (account.bankBrand) {
                    BankBrand.KASPI -> KaspiRed
                    BankBrand.HALYK -> HalykGreen
                    BankBrand.FREEDOM -> FreedomTeal
                    BankBrand.FORTE -> ForteMaroon
                    BankBrand.BEREKE -> BerekeGreen
                    BankBrand.BCC -> Color(0xFF009688)
                    BankBrand.JUSAN -> JusanOrange
                    BankBrand.EUBANK -> EurasianBlue
                    BankBrand.HCB -> Color(0xFFE51937)
                    BankBrand.SIMPLY -> Color(0xFFFF7A00)
                    BankBrand.CASH -> CashIndigo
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
                    BankBrand.CASH -> "₸"
                    BankBrand.OTHER -> "O"
                }

                val borderAnim by animateDpAsState(
                    targetValue = if (isSelected) 2.dp else 1.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "border"
                )

                Surface(
                    shape = cardShape,
                    color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = if (isSelected) 3.dp else 1.dp,
                    border = BorderStroke(
                        borderAnim,
                        if (isSelected) brandColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .width(168.dp)
                        .height(122.dp)
                        .clip(cardShape)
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
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Row: Brand Icon, Name, and Delete Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                val brandShape = when (account.bankBrand) {
                                    BankBrand.KASPI -> RoundedCornerShape(8.dp)
                                    BankBrand.FREEDOM -> M3ExpressiveShapes.AsymmetricLeaf
                                    BankBrand.HALYK -> M3ExpressiveShapes.Squircle
                                    BankBrand.FORTE -> M3ExpressiveShapes.CutCornerSmall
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
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        ),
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
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    if (account.lastFourDigits != null) {
                                        Text(
                                            text = "•••• ${account.lastFourDigits}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (onEditAccountClick != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .clickable(role = Role.Button) {
                                                tactile.onClick()
                                                onEditAccountClick(account)
                                            }
                                            .testTag("edit_account_${account.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Account",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                if (onDeleteAccountClick != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .clickable(role = Role.Button) {
                                                tactile.onClick()
                                                onDeleteAccountClick(account)
                                            }
                                            .testTag("delete_account_${account.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Account",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Row: Balance & Micro Rhythm Accent
                        Column {
                            Text(
                                text = formatCurrencyAmount(account.balance, account.currency),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = if (account.balance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Micro brand accent bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(brandColor.copy(alpha = 0.25f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(brandColor.copy(alpha = 0.6f))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(brandColor)
                                )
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
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.5.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .width(135.dp)
                        .height(122.dp)
                        .testTag("home_trailing_add_account_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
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
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
