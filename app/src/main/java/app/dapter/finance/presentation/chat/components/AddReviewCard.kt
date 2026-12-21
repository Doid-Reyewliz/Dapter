package app.dapter.finance.presentation.chat.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ai.facts.FactCheckResult
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.chat.MutationToolType
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Date
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale
import kotlin.math.abs

object AddReviewCardTags {
    const val CARD: String = "ai_add_review_card"
    const val CONFIRM_BUTTON: String = "ai_review_confirm"
    const val REJECT_BUTTON: String = "ai_review_reject"
    const val FACT_STATUS_BADGE: String = "ai_review_fact_status"
}

/**
 * M3 Expressive manual-review gate card rendered whenever the local AI assistant proposes
 * a database mutation (`add_transaction`, `update_transaction`, `delete_transaction`).
 */
@Composable
fun AddReviewCard(
    pendingToolCall: PendingToolCall,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
    isExecuting: Boolean = false,
    allowConfirmOnViolation: Boolean = true,
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val factValid = pendingToolCall.factCheck.isValid
    val mutationLabel = strings.aiMutationLabel(pendingToolCall.mutationType)

    val mutationAccent = when (pendingToolCall.mutationType) {
        MutationToolType.ADD_TRANSACTION -> when (pendingToolCall.transactionType) {
            TransactionType.INCOME -> MaterialTheme.incomeColor
            TransactionType.EXPENSE -> MaterialTheme.expenseColor
            TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
        }
        MutationToolType.UPDATE_TRANSACTION,
        MutationToolType.SET_BUDGET,
        MutationToolType.ADD_IMPULSE_COOLDOWN -> MaterialTheme.colorScheme.primary
        MutationToolType.ADD_GOAL -> MaterialTheme.incomeColor
        MutationToolType.ADD_DEBT -> if (pendingToolCall.debtType == DebtType.BORROWED) {
            MaterialTheme.expenseColor
        } else {
            MaterialTheme.colorScheme.primary
        }
        MutationToolType.DELETE_TRANSACTION -> MaterialTheme.expenseColor
    }

    val mutationBadgeBg: Color
    val mutationBadgeFg: Color
    when (pendingToolCall.mutationType) {
        MutationToolType.ADD_TRANSACTION -> when (pendingToolCall.transactionType) {
            TransactionType.INCOME -> {
                mutationBadgeBg = MaterialTheme.mintBadgeColor
                mutationBadgeFg = MaterialTheme.onMintBadgeColor
            }
            TransactionType.EXPENSE -> {
                mutationBadgeBg = MaterialTheme.peachBadgeColor
                mutationBadgeFg = MaterialTheme.onPeachBadgeColor
            }
            TransactionType.TRANSFER -> {
                mutationBadgeBg = MaterialTheme.colorScheme.primaryContainer
                mutationBadgeFg = MaterialTheme.colorScheme.onPrimaryContainer
            }
        }
        MutationToolType.UPDATE_TRANSACTION,
        MutationToolType.SET_BUDGET,
        MutationToolType.ADD_IMPULSE_COOLDOWN -> {
            mutationBadgeBg = MaterialTheme.colorScheme.primaryContainer
            mutationBadgeFg = MaterialTheme.colorScheme.onPrimaryContainer
        }
        MutationToolType.ADD_GOAL -> {
            mutationBadgeBg = MaterialTheme.mintBadgeColor
            mutationBadgeFg = MaterialTheme.onMintBadgeColor
        }
        MutationToolType.ADD_DEBT -> if (pendingToolCall.debtType == DebtType.BORROWED) {
            mutationBadgeBg = MaterialTheme.peachBadgeColor
            mutationBadgeFg = MaterialTheme.onPeachBadgeColor
        } else {
            mutationBadgeBg = MaterialTheme.colorScheme.primaryContainer
            mutationBadgeFg = MaterialTheme.colorScheme.onPrimaryContainer
        }
        MutationToolType.DELETE_TRANSACTION -> {
            mutationBadgeBg = MaterialTheme.peachBadgeColor
            mutationBadgeFg = MaterialTheme.onPeachBadgeColor
        }
    }

    val mutationIcon = when (pendingToolCall.mutationType) {
        MutationToolType.ADD_TRANSACTION -> Icons.Rounded.Add
        MutationToolType.UPDATE_TRANSACTION -> Icons.Rounded.Edit
        MutationToolType.DELETE_TRANSACTION -> Icons.Rounded.Delete
        MutationToolType.ADD_DEBT -> Icons.Rounded.Handshake
        MutationToolType.SET_BUDGET -> Icons.Rounded.PieChart
        MutationToolType.ADD_GOAL -> Icons.Rounded.Flag
        MutationToolType.ADD_IMPULSE_COOLDOWN -> Icons.Rounded.HourglassTop
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(AddReviewCardTags.CARD),
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        border = if (factValid) null else BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: Mutation type + Fact-check pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(mutationBadgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = mutationIcon,
                            contentDescription = mutationLabel,
                            tint = mutationBadgeFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = mutationLabel,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FactStatusPill(factCheck = pendingToolCall.factCheck)
            }

            // Hero Amount Display with tabular figures
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = strings.aiReviewAmountLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatReviewAmount(
                            amount = pendingToolCall.amount,
                            currency = pendingToolCall.currency,
                            type = pendingToolCall.transactionType,
                            mutationType = pendingToolCall.mutationType,
                            missingAmountLabel = strings.aiReviewAmountMissing,
                        ),
                        style = MaterialTheme.typography.headlineMediumEmphasized.tabularMoney(),
                        color = mutationAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Contextual details tailored to each tool type
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val lang = strings.language
                val locale = Locale.forLanguageTag(lang.code)
                when (pendingToolCall.mutationType) {
                    MutationToolType.ADD_DEBT -> {
                        ReviewDetailRow(
                            icon = Icons.Rounded.Handshake,
                            label = when (lang) {
                                AppLanguage.KAZAKH -> "Контакт"
                                AppLanguage.RUSSIAN -> "Контакт"
                                AppLanguage.ENGLISH -> "Person"
                            },
                            value = pendingToolCall.merchant.ifBlank { strings.aiReviewNotSpecified },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReviewDetailRow(
                            icon = Icons.Rounded.Label,
                            label = when (lang) {
                                AppLanguage.KAZAKH -> "Түрі"
                                AppLanguage.RUSSIAN -> "Тип"
                                AppLanguage.ENGLISH -> "Direction"
                            },
                            value = if (pendingToolCall.debtType == DebtType.BORROWED) {
                                when (lang) {
                                    AppLanguage.KAZAKH -> "Мен қарызбын"
                                    AppLanguage.RUSSIAN -> "Я должен"
                                    AppLanguage.ENGLISH -> "I borrowed"
                                }
                            } else {
                                when (lang) {
                                    AppLanguage.KAZAKH -> "Маған қарыз"
                                    AppLanguage.RUSSIAN -> "Мне должны"
                                    AppLanguage.ENGLISH -> "I lent"
                                }
                            },
                        )
                        if (pendingToolCall.dueDateMillis != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewDetailRow(
                                icon = Icons.Rounded.Schedule,
                                label = when (lang) {
                                    AppLanguage.KAZAKH -> "Мерзімі"
                                    AppLanguage.RUSSIAN -> "Срок"
                                    AppLanguage.ENGLISH -> "Due date"
                                },
                                value = SimpleDateFormat("d MMM yyyy", locale).format(Date(pendingToolCall.dueDateMillis)),
                            )
                        }
                    }

                    MutationToolType.SET_BUDGET -> {
                        ReviewDetailRow(
                            icon = Icons.Rounded.Label,
                            label = strings.aiReviewCategoryLabel,
                            value = pendingToolCall.categoryName.ifBlank { strings.aiReviewNoCategory },
                        )
                        if (!pendingToolCall.monthKey.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewDetailRow(
                                icon = Icons.Rounded.Schedule,
                                label = when (lang) {
                                    AppLanguage.KAZAKH -> "Кезең"
                                    AppLanguage.RUSSIAN -> "Период"
                                    AppLanguage.ENGLISH -> "Month"
                                },
                                value = pendingToolCall.monthKey,
                            )
                        }
                    }

                    MutationToolType.ADD_GOAL -> {
                        ReviewDetailRow(
                            icon = Icons.Rounded.Flag,
                            label = when (lang) {
                                AppLanguage.KAZAKH -> "Мақсат"
                                AppLanguage.RUSSIAN -> "Название цели"
                                AppLanguage.ENGLISH -> "Goal"
                            },
                            value = pendingToolCall.merchant.ifBlank { strings.aiReviewNotSpecified },
                        )
                        if (pendingToolCall.dueDateMillis != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewDetailRow(
                                icon = Icons.Rounded.Schedule,
                                label = when (lang) {
                                    AppLanguage.KAZAKH -> "Мерзімі"
                                    AppLanguage.RUSSIAN -> "Дедлайн"
                                    AppLanguage.ENGLISH -> "Deadline"
                                },
                                value = SimpleDateFormat("d MMM yyyy", locale).format(Date(pendingToolCall.dueDateMillis)),
                            )
                        }
                    }

                    MutationToolType.ADD_IMPULSE_COOLDOWN -> {
                        ReviewDetailRow(
                            icon = Icons.Rounded.Storefront,
                            label = when (lang) {
                                AppLanguage.KAZAKH -> "Сатып алу"
                                AppLanguage.RUSSIAN -> "Покупка"
                                AppLanguage.ENGLISH -> "Item"
                            },
                            value = pendingToolCall.merchant.ifBlank { strings.aiReviewNotSpecified },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReviewDetailRow(
                            icon = Icons.Rounded.HourglassTop,
                            label = when (lang) {
                                AppLanguage.KAZAKH -> "Кідіріс"
                                AppLanguage.RUSSIAN -> "Пауза"
                                AppLanguage.ENGLISH -> "Cooldown"
                            },
                            value = when (lang) {
                                AppLanguage.KAZAKH -> "${pendingToolCall.cooldownHours} сағ"
                                AppLanguage.RUSSIAN -> "${pendingToolCall.cooldownHours} ч"
                                AppLanguage.ENGLISH -> "${pendingToolCall.cooldownHours}h"
                            },
                        )
                    }

                    else -> {
                        ReviewDetailRow(
                            icon = Icons.Rounded.Storefront,
                            label = strings.aiReviewMerchantLabel,
                            value = pendingToolCall.merchant.ifBlank { strings.aiReviewNotSpecified },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReviewDetailRow(
                            icon = Icons.Rounded.Label,
                            label = strings.aiReviewCategoryLabel,
                            value = pendingToolCall.categoryName.ifBlank { strings.aiReviewNoCategory },
                        )
                        if (pendingToolCall.accountName.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReviewDetailRow(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                label = when (lang) {
                                    AppLanguage.KAZAKH -> "Шот"
                                    AppLanguage.RUSSIAN -> "Счёт"
                                    AppLanguage.ENGLISH -> "Account"
                                },
                                value = pendingToolCall.accountName,
                            )
                        }
                    }
                }
            }

            // Detailed Fact-Check Banner when any violation exists
            if (!factValid) {
                FactViolationBanner(factCheck = pendingToolCall.factCheck)
            }

            // Action Buttons: Reject & Confirm
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        tactile.onDelete()
                        onReject()
                    },
                    enabled = !isExecuting,
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag(AddReviewCardTags.REJECT_BUTTON),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.aiReviewReject,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                val confirmEnabled = !isExecuting && (allowConfirmOnViolation || factValid)
                Button(
                    onClick = {
                        tactile.onSuccess()
                        onConfirm()
                    },
                    enabled = confirmEnabled,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (factValid) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        contentColor = if (factValid) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onError
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag(AddReviewCardTags.CONFIRM_BUTTON),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.btnConfirm,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun FactStatusPill(factCheck: FactCheckResult) {
    val strings = LocalAppStrings.current
    val containerColor: Color
    val contentColor: Color
    val label: String
    val icon = if (factCheck.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.Warning

    if (factCheck.isValid) {
        containerColor = MaterialTheme.mintBadgeColor
        contentColor = MaterialTheme.onMintBadgeColor
        label = strings.aiReviewFactsOk
    } else {
        containerColor = MaterialTheme.peachBadgeColor
        contentColor = MaterialTheme.onPeachBadgeColor
        label = strings.aiReviewHallucinationRisk
    }

    Surface(
        modifier = Modifier.testTag(AddReviewCardTags.FACT_STATUS_BADGE),
        shape = PillShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ReviewDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FactViolationBanner(factCheck: FactCheckResult) {
    val strings = LocalAppStrings.current
    val description = buildList {
        for (violation in factCheck.violations) {
            add(strings.aiReviewViolationText(violation))
        }
        if (isEmpty() && !factCheck.reason.isNullOrBlank()) {
            add(factCheck.reason)
        }
    }.joinToString(" ")

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = description.ifBlank { strings.aiReviewViolationFallback },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun formatReviewAmount(
    amount: Double?,
    currency: String,
    type: TransactionType,
    mutationType: MutationToolType,
    missingAmountLabel: String,
): String {
    if (amount == null) return missingAmountLabel
    val absValue = abs(amount)
    val currencySymbol = when (currency.uppercase(Locale.ROOT)) {
        "KZT" -> "₸"
        "USD" -> "$"
        "EUR" -> "€"
        "RUB" -> "₽"
        else -> currency
    }
    val whole = absValue.toLong()
    val hasFraction = abs(absValue - whole.toDouble()) >= 0.005
    val formatted = if (!hasFraction) {
        MoneyMath.formatMoney(absValue)
    } else {
        val fractionStr = String.format(Locale.ROOT, "%.2f", absValue)
        val dotIndex = fractionStr.indexOf('.')
        val intPart = fractionStr.substring(0, dotIndex).toDouble()
        val fracPart = fractionStr.substring(dotIndex + 1)
        "${MoneyMath.formatMoney(intPart)},$fracPart"
    }
    val prefix = when {
        mutationType == MutationToolType.DELETE_TRANSACTION ||
            mutationType == MutationToolType.SET_BUDGET ||
            mutationType == MutationToolType.ADD_GOAL ||
            mutationType == MutationToolType.ADD_IMPULSE_COOLDOWN ||
            mutationType == MutationToolType.ADD_DEBT -> ""
        type == TransactionType.INCOME -> "+"
        type == TransactionType.EXPENSE -> "−"
        else -> ""
    }
    return "$prefix$formatted $currencySymbol"
}

@Preview(showBackground = true)
@Composable
private fun AddReviewCardVerifiedPreview() {
    DapterTheme(darkTheme = false) {
        AddReviewCard(
            modifier = Modifier.padding(16.dp),
            pendingToolCall = PendingToolCall(
                mutationType = MutationToolType.ADD_TRANSACTION,
                amount = 1850.0,
                currency = "KZT",
                transactionType = TransactionType.EXPENSE,
                merchant = "Starbucks Dostyk",
                categoryName = "Кофе и кафе",
                factCheck = FactCheckResult(isValid = true, extractedAmounts = listOf(1850.0)),
            ),
            onConfirm = {},
            onReject = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AddReviewCardViolationDarkPreview() {
    DapterTheme(darkTheme = true) {
        AddReviewCard(
            modifier = Modifier.padding(16.dp),
            pendingToolCall = PendingToolCall(
                mutationType = MutationToolType.ADD_TRANSACTION,
                amount = 99000.0,
                currency = "KZT",
                transactionType = TransactionType.EXPENSE,
                merchant = "Неизвестный перевод",
                categoryName = "Переводы",
                factCheck = FactCheckResult(
                    isValid = false,
                    violations = setOf(FactViolation.AMOUNT_NOT_IN_MESSAGE),
                    extractedAmounts = listOf(1500.0),
                    reason = "Сумма 99000 не найдена в сообщении",
                ),
            ),
            onConfirm = {},
            onReject = {},
        )
    }
}
