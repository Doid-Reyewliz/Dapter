package app.dapter.finance.presentation.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.MaterialMotionTokens
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.formatSignedCurrencyAmount
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.navigation.LocalNavAnimatedVisibilityScope
import app.dapter.finance.presentation.navigation.LocalSharedTransitionScope
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Detailed view for a transaction, integrated with Material 3 Container Transform
 * and Shared Element Transitions for smooth spatial continuity.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailView(
    transaction: Transaction,
    category: Category?,
    account: Account?,
    toAccount: Account?,
    subcategories: List<Subcategory> = emptyList(),
    exchangeRates: Map<String, Double> = emptyMap(),
    groupedChildren: List<Transaction> = emptyList(),
    parentTransaction: Transaction? = null,
    onBack: () -> Unit,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit = {},
    onSplit: (Transaction, app.dapter.finance.domain.heuristics.SplitPreset) -> Unit = { _, _ -> },
    onOpenTransaction: (Transaction) -> Unit = {},
    onUngroupChild: (Transaction) -> Unit = {},
    onUngroupAll: (Transaction) -> Unit = {},
    onOpenAddToGroup: (Transaction) -> Unit = {},
    onMarkAsLoan: ((Transaction) -> Unit)? = null,
    onTeachParser: ((app.dapter.finance.data.local.entity.CustomParserRuleEntity) -> Unit)? = null,
    modifier: Modifier = Modifier,
    sharedBoundsKey: String = "tx_card_${transaction.id}"
) {
    val strings = LocalAppStrings.current
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val tactile = rememberTactileFeedback()
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showUngroupConfirmation by remember { mutableStateOf(false) }
    var showTeachParserSheet by remember { mutableStateOf(false) }

    if (showTeachParserSheet && !transaction.rawNotificationText.isNullOrBlank()) {
        app.dapter.finance.presentation.dialogs.TeachMessageSheet(
            rawMessageText = transaction.rawNotificationText,
            onDismiss = { showTeachParserSheet = false },
            onSaveRule = { rule, _ ->
                onTeachParser?.invoke(rule)
                showTeachParserSheet = false
            },
            initialRuleName = transaction.merchant,
            initialTransactionType = transaction.type,
            defaultCategoryId = transaction.categoryId
        )
    }

    // Intercept hardware and gesture back navigation
    BackHandler {
        tactile.onToggle()
        onBack()
    }

    val fullDateFormat = remember(strings.language) {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag(strings.language.code))
    }
    val timeFormat = remember(strings.language) {
        SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag(strings.language.code))
    }
    val dateString = remember(transaction.timestamp, fullDateFormat) { fullDateFormat.format(Date(transaction.timestamp)) }
    val timeString = remember(transaction.timestamp, timeFormat) { timeFormat.format(Date(transaction.timestamp)) }

    val sign = when (transaction.type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> ""
    }

    val incomeTint = MaterialTheme.incomeColor
    val expenseTint = MaterialTheme.expenseColor

    val amountColor = when (transaction.type) {
        TransactionType.INCOME -> incomeTint
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
    }

    val isGroupParent = groupedChildren.isNotEmpty()
    val isGroupChild = parentTransaction != null || transaction.splitParentId != null

    val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
    val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

    if (showDeleteConfirmation) {
        val deleteTitle = when (strings.language) {
            AppLanguage.KAZAKH -> "Транзакцияны өшіру керек пе?"
            AppLanguage.RUSSIAN -> "Удалить транзакцию?"
            AppLanguage.ENGLISH -> "Delete Transaction?"
        }
        val deleteBody = when (strings.language) {
            AppLanguage.KAZAKH -> "${transaction.merchant} (${formatKzt(transaction.amount)}) транзакциясын өшіруге сенімдісіз бе? Шот теңгерімі автоматты түрде жаңартылады."
            AppLanguage.RUSSIAN -> "Вы уверены, что хотите навсегда удалить транзакцию ${transaction.merchant} на сумму ${formatKzt(transaction.amount)}? Баланс счёта обновится автоматически."
            AppLanguage.ENGLISH -> "Are you sure you want to permanently remove this transaction of ${formatKzt(transaction.amount)} from ${transaction.merchant}? Your account balance will be automatically adjusted."
        }
        ExpressiveDialog(
            onDismissRequest = { showDeleteConfirmation = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = deleteTitle,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = deleteBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDeleteConfirmation = false },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.cancel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            showDeleteConfirmation = false
                            onDelete(transaction)
                            onBack()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.deleteWord,
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }

    if (showUngroupConfirmation) {
        val ungroupTitle = when (strings.language) {
            AppLanguage.KAZAKH -> "Топты тарату керек пе?"
            AppLanguage.RUSSIAN -> "Разгруппировать все?"
            AppLanguage.ENGLISH -> "Ungroup All?"
        }
        val ungroupBody = when (strings.language) {
            AppLanguage.KAZAKH -> "Барлық байланысты транзакциялар тізімге жеке жазбалар ретінде қайтарылады."
            AppLanguage.RUSSIAN -> "Все связанные транзакции вернутся в список как самостоятельные отдельные записи."
            AppLanguage.ENGLISH -> "All linked transactions will return to the list as separate standalone entries."
        }
        ExpressiveDialog(
            onDismissRequest = { showUngroupConfirmation = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = ungroupTitle,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ungroupBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showUngroupConfirmation = false },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.cancel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            showUngroupConfirmation = false
                            onUngroupAll(transaction)
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.ungroupAll,
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }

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
        modifier = modifier
            .then(sharedSurfaceModifier)
            .fillMaxSize()
            .testTag("transaction_detail_view"),
        color = MaterialTheme.colorScheme.background
    ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Top Navigation Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to list",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "ОПЕРАЦИЯ МӘЛІМЕТІ"
                                AppLanguage.RUSSIAN -> "ДЕТАЛИ ОПЕРАЦИИ"
                                AppLanguage.ENGLISH -> "TRANSACTION DETAILS"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "#TX-${transaction.id}",
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                tactile.onClick()
                                onEdit(transaction)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit transaction",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                tactile.onClick()
                                val summary = buildString {
                                    appendLine("Transaction Receipt")
                                    appendLine("Merchant: ${transaction.merchant}")
                                    val isForeign = transaction.currency.isNotBlank() && transaction.currency.uppercase().trim() != "KZT"
                                    val formattedAmount = formatCurrencyAmount(transaction.amount, transaction.currency)
                                    val currUpper = transaction.currency.uppercase().trim()
                                    val rate = exchangeRates[currUpper] ?: app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES[currUpper] ?: 1.0
                                    val amountStr = if (isForeign) {
                                        "$sign$formattedAmount (≈ ${formatKzt(transaction.amount * rate)})"
                                    } else {
                                        "$sign$formattedAmount"
                                    }
                                    appendLine("Amount: $amountStr")
                                    appendLine("Type: ${transaction.type.name}")
                                    appendLine("Category: ${category?.name ?: "General"}")
                                    appendLine("Account: ${account?.name ?: "Default"}")
                                    appendLine("Date: $dateString, $timeString")
                                    if (transaction.note.isNotBlank()) appendLine("Note: ${transaction.note}")
                                }
                                clipboardManager.setText(AnnotatedString(summary))
                                Toast.makeText(context, "Receipt copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy receipt",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                tactile.onToggle()
                                showDeleteConfirmation = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete transaction",
                                tint = expenseTint
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hero Header Card with Shared Elements
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerSize = 28.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Category Avatar (68dp in detail)
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.5.dp, catColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = catIcon,
                                contentDescription = category?.name ?: "Category",
                                tint = catColor,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Merchant Name
                        Text(
                            text = transaction.merchant,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = sharedMerchantModifier
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Amount Display
                        val groupNetAmount = if (isGroupParent) {
                            TransactionGroup.calculateNetAmount(transaction, groupedChildren, exchangeRates)
                        } else transaction.amount

                        val isForeign = transaction.currency.isNotBlank() && transaction.currency.uppercase().trim() != "KZT"
                        val displayAmountVal = if (isGroupParent) kotlin.math.abs(groupNetAmount) else transaction.amount
                        val formattedAmount = formatCurrencyAmount(displayAmountVal, transaction.currency)
                        val currUpper = transaction.currency.uppercase().trim()
                        val rate = exchangeRates[currUpper] ?: app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES[currUpper] ?: 1.0
                        val kztEquivalent = displayAmountVal * rate

                        val displaySign = if (isGroupParent) {
                            if (transaction.type == TransactionType.EXPENSE) {
                                if (groupNetAmount >= 0) "-" else "+"
                            } else "+"
                        } else sign

                        val displayAmountColor = if (isGroupParent) {
                            if (transaction.type == TransactionType.EXPENSE) {
                                if (groupNetAmount >= 0) MaterialTheme.colorScheme.onSurface else incomeTint
                            } else incomeTint
                        } else amountColor

                        Text(
                            text = "$displaySign$formattedAmount",
                            style = MaterialTheme.typography.displaySmallEmphasized.tabularMoney(),
                            color = displayAmountColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = sharedAmountModifier
                        )
                        if (isGroupParent) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${strings.groupNetTotal} • ${formatKzt(transaction.amount)}",
                                style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (isForeign) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "≈ ${formatKzt(kztEquivalent)}",
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Badges FlowRow (Transaction Type & Group / Auto-captured indicator)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val typeContainer = when (transaction.type) {
                                TransactionType.INCOME -> MaterialTheme.mintBadgeColor
                                TransactionType.EXPENSE -> MaterialTheme.peachBadgeColor
                                TransactionType.TRANSFER -> MaterialTheme.colorScheme.primaryContainer
                            }
                            val typeContentColor = when (transaction.type) {
                                TransactionType.INCOME -> MaterialTheme.onMintBadgeColor
                                TransactionType.EXPENSE -> MaterialTheme.onPeachBadgeColor
                                TransactionType.TRANSFER -> MaterialTheme.colorScheme.onPrimaryContainer
                            }
                            Surface(
                                shape = DapterShapes.medium,
                                color = typeContainer
                            ) {
                                Text(
                                    text = transaction.type.name,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = typeContentColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            if (isGroupParent) {
                                Surface(
                                    shape = DapterShapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Layers,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${strings.groupedBadge} (${1 + groupedChildren.size})",
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            } else if (isGroupChild) {
                                Surface(
                                    shape = DapterShapes.medium,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    onClick = { parentTransaction?.let { onOpenTransaction(it) } },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = strings.groupedBadge,
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            if (transaction.isAutoCaptured) {
                                Surface(
                                    shape = DapterShapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FlashOn,
                                            contentDescription = "Auto-captured",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Bank Push",
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Detail Information Bento Grid
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Category & Account Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Category Bento Card (With Shared Category Tag)
                        BentoCard(
                            modifier = Modifier.weight(1f),
                            cornerSize = 22.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "САНАТ"
                                            AppLanguage.RUSSIAN -> "КАТЕГОРИЯ"
                                            AppLanguage.ENGLISH -> "CATEGORY"
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                val subcategory = subcategories.firstOrNull { it.id == transaction.subcategoryId }
                                val localizedCat = strings.localizeCategory(category?.name ?: strings.otherWord)
                                val categoryDisplayName = if (subcategory != null) {
                                    "$localizedCat • ${strings.localizeSubcategory(subcategory.name)}"
                                } else {
                                    localizedCat
                                }
                                Text(
                                    text = categoryDisplayName,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (subcategory != null) strings.localizeSubcategory(subcategory.name) else "Monthly Ledger",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Account Bento Card
                        BentoCard(
                            modifier = Modifier.weight(1f),
                            cornerSize = 22.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "ШОТ"
                                            AppLanguage.RUSSIAN -> "СЧЁТ"
                                            AppLanguage.ENGLISH -> "ACCOUNT"
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    account?.let { acc ->
                                        BankBrandLogo(
                                            bankBrand = acc.bankBrand,
                                            size = 20.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = account?.name ?: "Primary Account",
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                Text(
                                    text = "${strings.balanceLabel}: ${app.dapter.finance.presentation.components.formatAccountBalance(account?.balance ?: 0.0, account?.currency ?: "KZT", isPrivacyHidden)}",
                                    style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Transfer Details (if applicable)
                    if (transaction.type == TransactionType.TRANSFER && toAccount != null) {
                        BentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerSize = 20.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when (strings.language) {
                                                AppLanguage.KAZAKH -> "АУДАРЫМ АЛУШЫ"
                                                AppLanguage.RUSSIAN -> "ПОЛУЧАТЕЛЬ ПЕРЕВОДА"
                                                AppLanguage.ENGLISH -> "TRANSFER DESTINATION"
                                            },
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            BankBrandLogo(
                                                bankBrand = toAccount.bankBrand,
                                                size = 16.dp
                                            )
                                            Text(
                                                text = toAccount.name,
                                                style = MaterialTheme.typography.bodyMediumEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                Text(
                                    text = app.dapter.finance.presentation.components.formatAccountBalance(toAccount.balance, toAccount.currency, isPrivacyHidden),
                                    style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                    color = if (isPrivacyHidden) MaterialTheme.colorScheme.onSurfaceVariant else if (toAccount.balance < 0) expenseTint else incomeTint
                                )
                            }
                        }
                    }

                    // Date & Time Full Card
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 22.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = dateString,
                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$timeString (UTC+5)",
                                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Notes / Description Bento
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 22.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "ЖАЗБА МЕН ПІКІР"
                                        AppLanguage.RUSSIAN -> "ЗАМЕТКА И КОММЕНТАРИЙ"
                                        AppLanguage.ENGLISH -> "NOTE & MEMO"
                                    },
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (transaction.note.isNotBlank()) transaction.note else when (strings.language) {
                                    AppLanguage.KAZAKH -> "Түсініктеме немесе чек жазбасы жоқ."
                                    AppLanguage.RUSSIAN -> "Заметка или комментарий отсутствуют."
                                    AppLanguage.ENGLISH -> "No memo or receipt notes attached."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (transaction.note.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Tags Section (hide internal auto_captured technical tag)
                    val visibleTags = remember(transaction.tags) {
                        transaction.tags.filterNot { tag ->
                            val clean = tag.removePrefix("#").trim()
                            clean.equals("auto_captured", ignoreCase = true) ||
                                clean.equals("auto captured", ignoreCase = true)
                        }
                    }
                    if (visibleTags.isNotEmpty()) {
                        BentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerSize = 22.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "ТЕГТЕР"
                                        AppLanguage.RUSSIAN -> "ТЕГИ"
                                        AppLanguage.ENGLISH -> "TAGS"
                                    },
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    visibleTags.forEach { tag ->
                                        Surface(
                                            shape = ChipShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelMediumEmphasized,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Auto-Captured Raw SMS/Push Telemetry
                    if (!transaction.rawNotificationText.isNullOrBlank()) {
                        BentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerSize = 22.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = incomeTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "БАНК ХАБАРЛАМАСЫНЫҢ ТҮПНҰСҚАСЫ"
                                            AppLanguage.RUSSIAN -> "ОРИГИНАЛ УВЕДОМЛЕНИЯ БАНКА"
                                            AppLanguage.ENGLISH -> "ORIGINAL BANK NOTIFICATION"
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = transaction.rawNotificationText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Transaction Grouping Section
                if (isGroupParent) {
                    Spacer(modifier = Modifier.height(18.dp))
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 22.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${strings.groupComposition.uppercase()} (${1 + groupedChildren.size})",
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney().copy(
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        tactile.onClick()
                                        showUngroupConfirmation = true
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = strings.ungroupAll,
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val groupTotalCount = 1 + groupedChildren.size
                            val parentItemShape = listItemPositionShape(
                                position = resolveListItemPosition(0, groupTotalCount),
                                outerRadius = 24.dp,
                                innerRadius = 6.dp
                            )

                            // 1. Primary parent item
                            Surface(
                                shape = parentItemShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = transaction.merchant,
                                                style = MaterialTheme.typography.bodyMediumEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = DapterShapes.extraSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = strings.groupMainTransaction.uppercase(),
                                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = strings.groupMainTransaction,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    val pSign = when (transaction.type) {
                                        TransactionType.EXPENSE -> "-"
                                        TransactionType.INCOME -> "+"
                                        TransactionType.TRANSFER -> ""
                                    }
                                    Text(
                                        text = "$pSign${formatKzt(transaction.amount)}",
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = amountColor
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // 2. Child items
                            groupedChildren.forEachIndexed { index, child ->
                                val childShape = listItemPositionShape(
                                    position = resolveListItemPosition(index + 1, groupTotalCount),
                                    outerRadius = 24.dp,
                                    innerRadius = 6.dp
                                )
                                Surface(
                                    onClick = {
                                        tactile.onClick()
                                        onOpenTransaction(child)
                                    },
                                    shape = childShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = child.merchant.ifBlank { strings.groupedBadge },
                                                style = MaterialTheme.typography.bodyMediumEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (child.note.isNotBlank()) {
                                                Text(
                                                    text = child.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        val cSign = when (child.type) {
                                            TransactionType.EXPENSE -> "-"
                                            TransactionType.INCOME -> "+"
                                            TransactionType.TRANSFER -> ""
                                        }
                                        val cColor = when (child.type) {
                                            TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                            TransactionType.INCOME -> incomeTint
                                            TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                                        }
                                        Text(
                                            text = "$cSign${formatKzt(child.amount)}",
                                            style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                            color = cColor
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
                                if (index < groupedChildren.lastIndex) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    onOpenAddToGroup(transaction)
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.addToGroup,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                } else if (isGroupChild) {
                    Spacer(modifier = Modifier.height(18.dp))
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 22.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.groupedBadge.uppercase(),
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(letterSpacing = 0.8.sp),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Бұл операция «${parentTransaction?.merchant}» (${formatKzt(parentTransaction?.amount ?: 0.0)}) тобына біріктірілген."
                                    AppLanguage.RUSSIAN -> "Эта транзакция объединена с «${parentTransaction?.merchant}» (${formatKzt(parentTransaction?.amount ?: 0.0)})."
                                    AppLanguage.ENGLISH -> "This transaction is grouped with \"${parentTransaction?.merchant}\" (${formatKzt(parentTransaction?.amount ?: 0.0)})."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        tactile.onClick()
                                        parentTransaction?.let { onOpenTransaction(it) }
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Негізгіге"
                                            AppLanguage.RUSSIAN -> "К основной"
                                            AppLanguage.ENGLISH -> "To Primary"
                                        },
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        tactile.onClick()
                                        onUngroupChild(transaction)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = strings.ungroupTransaction,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Standalone transaction - offer grouping
                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.groupTransactionsTitle,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.groupDescriptionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    onOpenAddToGroup(transaction)
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addToGroup)
                            }
                        }
                    }
                }

                // Feature 6: One-Tap Rule Split Presets
                if (transaction.type == TransactionType.EXPENSE && transaction.amount >= 100.0) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Surface(
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Чекті жылдам бөлу (One-Tap)"
                                        AppLanguage.RUSSIAN -> "Быстрый сплит чека (One-Tap)"
                                        AppLanguage.ENGLISH -> "Quick Split (One-Tap Rule)"
                                    },
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Чекті жеке шығыс және өтемақы ретінде бөлу:"
                                    AppLanguage.RUSSIAN -> "Разбить чек по шаблону на личные расходы и компенсацию:"
                                    AppLanguage.ENGLISH -> "Split receipt into personal spend and reimbursement:"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                app.dapter.finance.domain.heuristics.ReceiptSplitter.PRESETS.forEach { preset ->
                                    OutlinedButton(
                                        onClick = {
                                            tactile.onClick()
                                            onSplit(transaction, preset)
                                            onBack()
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = "${(preset.primaryRatio * 100).toInt()}/${(preset.secondaryRatio * 100).toInt()}",
                                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val canMarkAsLoan = onMarkAsLoan != null && !transaction.tags.contains("debt")
                val canTeachParser = onTeachParser != null && !transaction.rawNotificationText.isNullOrBlank()
                if (canMarkAsLoan || canTeachParser) {
                    Spacer(modifier = Modifier.height(18.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canMarkAsLoan) {
                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    onMarkAsLoan?.invoke(transaction)
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("detail_mark_as_loan_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Handshake,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Қарыз ретінде"
                                        AppLanguage.RUSSIAN -> "Оформить как долг"
                                        AppLanguage.ENGLISH -> "Mark as Loan"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (canTeachParser) {
                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    showTeachParserSheet = true
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("detail_teach_parser_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Парсерді үйрету"
                                        AppLanguage.RUSSIAN -> "Обучить парсер"
                                        AppLanguage.ENGLISH -> "Teach Parser"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Bottom Action Buttons
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            onEdit(transaction)
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.editWord,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            tactile.onToggle()
                            onBack()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("detail_done_button")
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Тізімге қайту"
                                AppLanguage.RUSSIAN -> "К списку"
                                AppLanguage.ENGLISH -> "Back to List"
                            },
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))
            }
        }
}
