package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.tabularMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InternalTransferSuggestionBanner(
    pair: InternalTransferPair,
    onMerge: (InternalTransferPair) -> Unit,
    onDismiss: (InternalTransferPair) -> Unit,
    modifier: Modifier = Modifier,
    accounts: List<Account> = emptyList(),
    sourceAccountName: String? = null,
    destinationAccountName: String? = null,
    visible: Boolean = true
) {
    val tactile = rememberTactileFeedback()
    val fromAccountName = sourceAccountName
        ?: accounts.find { it.id == pair.expenseTransaction.accountId }?.name
        ?: "Счёт ${pair.expenseTransaction.accountId}"
    val toAccountName = destinationAccountName
        ?: accounts.find { it.id == pair.incomeTransaction.accountId }?.name
        ?: "Счёт ${pair.incomeTransaction.accountId}"

    val formattedAmount = "${MoneyMath.formatMoney(pair.expenseTransaction.amount)} ₸"

    val timeDiffFormatted = remember(pair.timeDifferenceMillis) {
        val totalSeconds = (pair.timeDifferenceMillis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        when {
            minutes == 0L -> "$seconds сек"
            seconds == 0L -> "$minutes мин"
            else -> "$minutes мин $seconds сек"
        }
    }

    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val expandSpec = ExpressiveMotionTokens.defaultSpatial<IntSize>()
    val shrinkSpec = ExpressiveMotionTokens.fastEffects<IntSize>()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fadeSpec) + expandVertically(expandSpec),
        exit = fadeOut(fadeSpec) + shrinkVertically(shrinkSpec)
    ) {
        Box(
            modifier = Modifier.testTag("internal_transfer_banner")
        ) {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("internal_transfer_banner_${pair.expenseTransaction.id}"),
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    // Header row: Icon, title, account route, and quick dismiss icon button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Возможный перевод между счетами",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Возможный перевод между счетами",
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$fromAccountName → $toAccountName",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                tactile.onClick()
                                onDismiss(pair)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("internal_transfer_close_btn_${pair.expenseTransaction.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Отклонить",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Informative text describing the candidate pair and timing
                    Text(
                        text = "Списание $formattedAmount со счёта «$fromAccountName» и зачисление на «$toAccountName». Разница во времени: $timeDiffFormatted.",
                        style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action buttons: Dismiss and Merge
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                onDismiss(pair)
                            },
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("internal_transfer_dismiss_btn_${pair.expenseTransaction.id}")
                        ) {
                            Text(
                                text = "Отклонить",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .testTag("internal_transfer_dismiss_btn")
                                    .testTag("dismiss_transfer_btn")
                            )
                        }

                        Button(
                            onClick = {
                                tactile.onSuccess()
                                onMerge(pair)
                            },
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("internal_transfer_merge_btn_${pair.expenseTransaction.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Объединить в перевод",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                modifier = Modifier
                                    .testTag("internal_transfer_merge_btn")
                                    .testTag("merge_transfer_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}
