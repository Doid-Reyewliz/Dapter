package app.dapter.finance.presentation.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.NumberFormatKZ
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.formatSignedCurrencyAmount
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Full-screen Add Transaction experience faithfully matching the Sleek design mockup.
 *
 * Visual sections:
 * 1. Top Header: Tinted back button, title, profile avatar button
 * 2. 3-Way Segmented Pill Selector: Expense, Income, Transfer
 * 3. Hero Amount Card: Tonal primaryContainer surface, currency, numeric input, subtitle, quick increment chips
 * 4. Category Card: All categories button, featured selected banner, quick pills, subcategory chips (hidden in Transfer)
 * 5. Payment Account Card: Bank-branded tinted cards with balance, dual From/To in Transfer
 * 6. Details Card: Payee/Merchant with history autofill, Transaction Time with picker, Note & #tags input
 * 7. Automation Card: Auto-categorize Future switch, Split Bill (Складчина) with configuration sheet
 * 8. Primary Save CTA: 56dp rounded pill with checkmark and dynamic label
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory> = emptyList(),
    recentMerchants: List<String> = emptyList(),
    initialType: TransactionType = TransactionType.EXPENSE,
    initialAccountId: Long? = null,
    initialCategoryId: Long? = null,
    userProfile: UserProfile = UserProfile(),
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    onProfileAvatarClick: () -> Unit,
    onAllCategoriesClick: () -> Unit = {},
    onOpenReceiptScanner: (() -> Unit)? = null,
    onOpenAiChat: (() -> Unit)? = null,
    onSaveTransaction: (
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long?,
        merchant: String,
        note: String,
        tags: List<String>,
        autoCategorizeFuture: Boolean
    ) -> Unit,
    onSaveTransactionWithTimestamp: ((
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long?,
        merchant: String,
        note: String,
        tags: List<String>,
        autoCategorizeFuture: Boolean,
        timestamp: Long
    ) -> Unit)? = null
) {
    val context = LocalContext.current
    val tactile = rememberTactileFeedback()
    val scrollState = rememberScrollState()
    val strings = app.dapter.finance.presentation.localization.LocalAppStrings.current
    val isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
    val lang = strings.language

    // 1. Transaction Type State
    var selectedType by rememberSaveable { mutableStateOf(initialType) }

    // 2. Amount Entry State
    var amountText by rememberSaveable { mutableStateOf("") }

    // 3. Category & Subcategory State
    val filteredCategories = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }
    }
    var selectedCategory by remember(categories, selectedType) {
        mutableStateOf(
            if (initialCategoryId != null) {
                categories.firstOrNull { it.id == initialCategoryId && it.type == selectedType }
                    ?: filteredCategories.firstOrNull()
            } else {
                filteredCategories.firstOrNull()
            }
        )
    }
    var selectedSubcategoryId by rememberSaveable(selectedCategory?.id) {
        mutableStateOf<Long?>(null)
    }

    // 4. Accounts State
    var selectedAccountId by remember(accounts) {
        mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var selectedToAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.id != (initialAccountId ?: accounts.firstOrNull()?.id) }?.id)
    }

    // 5. Merchant, Time, Note & Tags State
    var merchantText by rememberSaveable { mutableStateOf("") }
    var selectedTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var noteText by rememberSaveable { mutableStateOf("") }

    // 6. Automation State
    var autoCategorizeFuture by rememberSaveable { mutableStateOf(false) }

    // Dialog & Sheet State
    var showAllCategoriesDialog by remember { mutableStateOf(false) }
    var showMerchantHistoryDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showSplitBillSheet by remember { mutableStateOf(false) }
    var splitParticipants by rememberSaveable { mutableIntStateOf(2) }

    val parsedAmount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0 && selectedAccountId != 0L && (
        selectedType != TransactionType.TRANSFER || (selectedToAccountId != null && selectedToAccountId != selectedAccountId)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        // ==========================================
        // 1. PINNED TOP HEADER
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = {
                    tactile.onClick()
                    onBackClick()
                },
                shape = DapterShapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("add_tx_back_btn")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = when (lang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Операция қосу"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Новая операция"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Add Transaction"
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (onOpenReceiptScanner != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = {
                        tactile.onClick()
                        onOpenReceiptScanner()
                    },
                    shape = DapterShapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("add_tx_receipt_scanner_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Чек сканері"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Сканер чеков"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Receipt Scanner"
                            },
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (onOpenAiChat != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = {
                        tactile.onClick()
                        onOpenAiChat()
                    },
                    shape = DapterShapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("add_tx_ai_chat_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ==========================================
            // 2. 3-WAY SEGMENTED TYPE SELECTOR
            // ==========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_type_selector")
        ) {
            M3ExpressiveConnectedButtonGroup(
                items = listOf(
                    M3ButtonGroupItem(TransactionType.EXPENSE, strings.expense, testTag = "add_tx_type_expense"),
                    M3ButtonGroupItem(TransactionType.INCOME, strings.income, testTag = "add_tx_type_income"),
                    M3ButtonGroupItem(TransactionType.TRANSFER, strings.transfer, testTag = "add_tx_type_transfer")
                ),
                selectedValue = selectedType,
                onValueSelected = { type ->
                    selectedType = type
                    selectedSubcategoryId = null
                },
                height = 50.dp,
                showCheckmarkOnSelected = false
            )
        }

        // ==========================================
        // 3. HERO AMOUNT CARD & QUICK INCREMENTS
        // ==========================================
        Surface(
            shape = HeroCardShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_amount_hero_card")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when (lang) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "СОМАНЫ ЕНГІЗІҢІЗ"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "ВВЕДИТЕ СУММУ"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "ENTER AMOUNT"
                    },
                    style = MaterialTheme.typography.labelSmallEmphasized.copy(
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                // Large Amount Input with Currency Symbol
                val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
                val selectedCurrencyCode = selectedAccount?.currency?.uppercase()?.trim().orEmpty().ifEmpty { "KZT" }
                val currencySymbol = when (selectedCurrencyCode) {
                    "KZT" -> "₸"
                    "USD" -> "$"
                    "EUR" -> "€"
                    "RUB" -> "₽"
                    "GBP" -> "£"
                    else -> selectedCurrencyCode
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currencySymbol,
                        style = MaterialTheme.typography.displayMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    BasicTextField(
                        value = amountText,
                        onValueChange = { input ->
                            val normalized = input.replace(',', '.')
                            val filtered = normalized.filter { c -> c.isDigit() || c == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                amountText = filtered
                            }
                        },
                        textStyle = MaterialTheme.typography.displayMediumEmphasized.tabularMoney().copy(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Start
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = MaterialTheme.typography.displayMediumEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .wrapContentWidth()
                            .defaultMinSize(minWidth = 36.dp)
                            .testTag("add_tx_amount_input")
                    )
                }

                // Dynamic Context Subtitle
                val accountFallback = when (lang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Шот"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Счёт"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Account"
                }
                val categoryFallback = when (lang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Санат"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Категория"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Category"
                }
                val heroSubtitle = if (selectedType == TransactionType.TRANSFER) {
                    val fromName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: accountFallback
                    val toName = accounts.firstOrNull { it.id == selectedToAccountId }?.name ?: accountFallback
                    "$fromName → $toName"
                } else {
                    val catName = selectedCategory?.let { strings.localizeCategory(it.name) } ?: categoryFallback
                    val merch = merchantText.trim()
                    if (merch.isNotBlank()) "$catName • $merch" else catName
                }

                Text(
                    text = heroSubtitle,
                    style = MaterialTheme.typography.bodySmallEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("add_tx_hero_subtitle")
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Currency-aware Quick Increment Chips
                val quickIncrements = remember(selectedCurrencyCode) {
                    if (selectedCurrencyCode in setOf("USD", "EUR", "GBP", "CHF")) {
                        listOf(
                            5 to "add_tx_quick_amount_500",
                            10 to "add_tx_quick_amount_1000",
                            50 to "add_tx_quick_amount_5000",
                            100 to "add_tx_quick_amount_10000"
                        )
                    } else {
                        listOf(
                            500 to "add_tx_quick_amount_500",
                            1000 to "add_tx_quick_amount_1000",
                            5000 to "add_tx_quick_amount_5000",
                            10000 to "add_tx_quick_amount_10000"
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickIncrements.forEach { (inc, tag) ->
                        val label = if (selectedCurrencyCode in setOf("USD", "EUR", "GBP")) {
                            "+$currencySymbol${NumberFormatKZ.format(inc)}"
                        } else {
                            "+${NumberFormatKZ.format(inc)} $currencySymbol"
                        }
                        Surface(
                            onClick = {
                                tactile.onClick()
                                val current = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
                                val next = current + inc
                                amountText = if (next % 1.0 == 0.0) next.toLong().toString() else "%.2f".format(Locale.US, next)
                            },
                            shape = DapterShapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // ==========================================
        // 4. CATEGORY CARD (EXPENSE & INCOME MODES)
        // ==========================================
        if (selectedType != TransactionType.TRANSFER) {
            Surface(
                shape = DapterShapes.largeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("add_tx_category_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "САНАТ"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "КАТЕГОРИЯ"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "CATEGORY"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(DapterShapes.small)
                                .clickable {
                                    tactile.onClick()
                                    showAllCategoriesDialog = true
                                    onAllCategoriesClick()
                                }
                                .testTag("add_tx_all_categories_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (lang) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Барлық санаттар ›"
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Все категории ›"
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "All categories >"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }

                    // Featured Selected Category Banner
                    val catColor = CategoryVisualRegistry.getColor(selectedCategory?.colorHex)
                    val currentSubs = subcategories.filter { it.categoryId == selectedCategory?.id }
                    val bannerSubtitle = if (currentSubs.isNotEmpty()) {
                        currentSubs.joinToString(", ") { it.name }
                    } else {
                        when (selectedType) {
                            TransactionType.INCOME -> strings.income
                            TransactionType.TRANSFER -> strings.transfer
                            TransactionType.EXPENSE -> strings.expense
                        }
                    }

                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_tx_selected_category_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val catIconBg = CategoryVisualRegistry.getContainerColor(
                                catColor = catColor,
                                baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                                isDark = isDark
                            )
                            Surface(
                                shape = CircleShape,
                                color = catIconBg,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CategoryVisualRegistry.getIcon(selectedCategory?.iconName),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedCategory?.let { strings.localizeCategory(it.name) } ?: when (lang) {
                                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Санат"
                                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Категория"
                                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Category"
                                    },
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bannerSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = catColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Quick-Select Category Pills (2-Line Horizontal Scroll)
                    if (filteredCategories.isNotEmpty()) {
                        val catRow1 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 == 0 } }
                        val catRow2 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 != 0 } }
                        val chipBaseSurface = MaterialTheme.colorScheme.surfaceContainerHigh
                        val cardFadeColor = MaterialTheme.colorScheme.surfaceContainer
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithContent {
                                    drawContent()
                                    val fadeWidth = 28.dp.toPx()
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, cardFadeColor),
                                            startX = size.width - fadeWidth,
                                            endX = size.width
                                        ),
                                        topLeft = androidx.compose.ui.geometry.Offset(size.width - fadeWidth, 0f),
                                        size = androidx.compose.ui.geometry.Size(fadeWidth, size.height)
                                    )
                                }
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                catRow1.forEach { cat ->
                                    val isSelected = selectedCategory?.id == cat.id
                                    val chipColor = CategoryVisualRegistry.getColor(cat.colorHex)
                                    val selectedBg = CategoryVisualRegistry.getContainerColor(chipColor, chipBaseSurface, isDark)
                                    Surface(
                                        onClick = {
                                            tactile.onClick()
                                            selectedCategory = cat
                                            selectedSubcategoryId = null
                                        },
                                        shape = if (isSelected) CircleShape else CardShape,
                                        color = if (isSelected) selectedBg else chipBaseSurface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("add_tx_category_chip_${cat.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                                contentDescription = null,
                                                tint = chipColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = strings.localizeCategory(cat.name),
                                                style = if (isSelected) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            if (catRow2.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    catRow2.forEach { cat ->
                                        val isSelected = selectedCategory?.id == cat.id
                                        val chipColor = CategoryVisualRegistry.getColor(cat.colorHex)
                                        val selectedBg = CategoryVisualRegistry.getContainerColor(chipColor, chipBaseSurface, isDark)
                                        Surface(
                                            onClick = {
                                                tactile.onClick()
                                                selectedCategory = cat
                                                selectedSubcategoryId = null
                                            },
                                            shape = if (isSelected) CircleShape else CardShape,
                                            color = if (isSelected) selectedBg else chipBaseSurface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("add_tx_category_chip_${cat.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                                    contentDescription = null,
                                                    tint = chipColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = strings.localizeCategory(cat.name),
                                                    style = if (isSelected) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Subcategory Selector Chips (2-Line Horizontal Scroll)
                    if (currentSubs.isNotEmpty()) {
                        val subRow1 = remember(currentSubs) { currentSubs.filterIndexed { index, _ -> index % 2 == 0 } }
                        val subRow2 = remember(currentSubs) { currentSubs.filterIndexed { index, _ -> index % 2 != 0 } }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                subRow1.forEach { sub ->
                                    val isSelected = selectedSubcategoryId == sub.id
                                    Surface(
                                        onClick = {
                                            tactile.onClick()
                                            selectedSubcategoryId = if (isSelected) null else sub.id
                                        },
                                        shape = SubCardShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("add_tx_subcategory_chip_${sub.id}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = sub.name,
                                                style = if (isSelected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            if (subRow2.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    subRow2.forEach { sub ->
                                        val isSelected = selectedSubcategoryId == sub.id
                                        Surface(
                                            onClick = {
                                                tactile.onClick()
                                                selectedSubcategoryId = if (isSelected) null else sub.id
                                            },
                                            shape = SubCardShape,
                                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("add_tx_subcategory_chip_${sub.id}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = sub.name,
                                                    style = if (isSelected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    softWrap = false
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

        // ==========================================
        // 5. PAYMENT ACCOUNT CARD
        // ==========================================
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_account_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedType == TransactionType.TRANSFER) {
                            when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "ҚАЙ ШОТТАН"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "СО СЧЁТА"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "FROM ACCOUNT"
                            }
                        } else {
                            when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "ТӨЛЕМ ШОТЫ"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "СЧЁТ ОПЛАТЫ"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "PAYMENT ACCOUNT"
                            }
                        },
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (lang) {
                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "${accounts.size} шот"
                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "${accounts.size} счетов"
                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "${accounts.size} accounts"
                        },
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                // Selectable Account Cards Row (borderless M3 Expressive tonal highlight + trailing edge fade)
                val accountCardFadeColor = MaterialTheme.colorScheme.surfaceContainer
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()
                            val fadeWidth = 28.dp.toPx()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, accountCardFadeColor),
                                    startX = size.width - fadeWidth,
                                    endX = size.width
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(size.width - fadeWidth, 0f),
                                size = androidx.compose.ui.geometry.Size(fadeWidth, size.height)
                            )
                        }
                ) {
                    items(accounts, key = { it.id }) { acc ->
                        val isSelected = selectedAccountId == acc.id
                        val cardBg = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        val cardContent = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        Surface(
                            onClick = {
                                tactile.onClick()
                                selectedAccountId = acc.id
                                if (selectedToAccountId == acc.id) {
                                    selectedToAccountId = accounts.firstOrNull { it.id != acc.id }?.id
                                }
                            },
                            shape = CardShape,
                            color = cardBg,
                            contentColor = cardContent,
                            modifier = Modifier
                                .width(160.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("add_tx_account_item_${acc.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BankBrandLogo(
                                        bankBrand = acc.bankBrand,
                                        size = 20.dp
                                    )
                                    Text(
                                        text = acc.name,
                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                        color = cardContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val localizedAccType = when (lang) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> when (acc.type) {
                                        app.dapter.finance.domain.model.AccountType.CASH -> "ҚОЛМА-ҚОЛ"
                                        app.dapter.finance.domain.model.AccountType.DEBIT_CARD -> "ДЕБЕТ КАРТА"
                                        app.dapter.finance.domain.model.AccountType.CREDIT_CARD -> "КРЕДИТ КАРТА"
                                        app.dapter.finance.domain.model.AccountType.SAVINGS -> "ЖИНАҚ"
                                    }
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> when (acc.type) {
                                        app.dapter.finance.domain.model.AccountType.CASH -> "НАЛИЧНЫЕ"
                                        app.dapter.finance.domain.model.AccountType.DEBIT_CARD -> "ДЕБЕТОВАЯ"
                                        app.dapter.finance.domain.model.AccountType.CREDIT_CARD -> "КРЕДИТНАЯ"
                                        app.dapter.finance.domain.model.AccountType.SAVINGS -> "НАКОПИТЕЛЬНЫЙ"
                                    }
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> acc.type.name.replace("_", " ")
                                }
                                Text(
                                    text = localizedAccType,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                Text(
                                    text = app.dapter.finance.presentation.components.formatAccountBalance(acc.balance, acc.currency, isPrivacyHidden),
                                    style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                    color = cardContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Dual Account Selector in Transfer Mode (To Account)
                if (selectedType == TransactionType.TRANSFER) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (lang) {
                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "АЛУШЫ ШОТ"
                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "НА СЧЁТ"
                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "TO ACCOUNT"
                        },
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(accounts, key = { it.id }) { acc ->
                            val isToSelected = selectedToAccountId == acc.id
                            val isSource = selectedAccountId == acc.id
                            val bankColor = CategoryVisualRegistry.getBankColor(acc)
                            val cardBg = if (isToSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            val cardContent = if (isToSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            Surface(
                                onClick = {
                                    if (!isSource) {
                                        tactile.onClick()
                                        selectedToAccountId = acc.id
                                    }
                                },
                                shape = CardShape,
                                color = cardBg,
                                contentColor = cardContent,
                                enabled = !isSource,
                                modifier = Modifier
                                    .width(160.dp)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("add_tx_to_account_item_${acc.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(bankColor)
                                        )
                                        Text(
                                            text = acc.name,
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            color = cardContent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val localizedToAccType = when (lang) {
                                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> when (acc.type) {
                                            app.dapter.finance.domain.model.AccountType.CASH -> "ҚОЛМА-ҚОЛ"
                                            app.dapter.finance.domain.model.AccountType.DEBIT_CARD -> "ДЕБЕТ КАРТА"
                                            app.dapter.finance.domain.model.AccountType.CREDIT_CARD -> "КРЕДИТ КАРТА"
                                            app.dapter.finance.domain.model.AccountType.SAVINGS -> "ЖИНАҚ"
                                        }
                                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> when (acc.type) {
                                            app.dapter.finance.domain.model.AccountType.CASH -> "НАЛИЧНЫЕ"
                                            app.dapter.finance.domain.model.AccountType.DEBIT_CARD -> "ДЕБЕТОВАЯ"
                                            app.dapter.finance.domain.model.AccountType.CREDIT_CARD -> "КРЕДИТНАЯ"
                                            app.dapter.finance.domain.model.AccountType.SAVINGS -> "НАКОПИТЕЛЬНЫЙ"
                                        }
                                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> acc.type.name.replace("_", " ")
                                    }
                                    Text(
                                        text = localizedToAccType,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = if (isToSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                    Text(
                                        text = app.dapter.finance.presentation.components.formatAccountBalance(acc.balance, acc.currency, isPrivacyHidden),
                                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                        color = cardContent,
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

        // ==========================================
        // 6. DETAILS CARD (MERCHANT, TIME, NOTE/TAGS)
        // ==========================================
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_details_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Payee / Merchant Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "АЛУШЫ / ДҮКЕН"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "ПОЛУЧАТЕЛЬ / МАГАЗИН"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "PAYEE / MERCHANT"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BasicTextField(
                            value = merchantText,
                            onValueChange = { merchantText = it },
                            textStyle = MaterialTheme.typography.bodyLargeEmphasized.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (merchantText.isEmpty()) {
                                        Text(
                                            text = when (lang) {
                                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Мысалы: Magnum, Wolt"
                                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Например: Magnum, Wolt"
                                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "e.g. Wolt Delivery"
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .testTag("add_tx_merchant_input")
                        )
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            showMerchantHistoryDialog = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("add_tx_merchant_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Recent Merchants",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 2. Transaction Time Row
                val appLocale = remember(lang) { Locale.forLanguageTag(lang.code) }
                val timeFormat = remember(appLocale) { SimpleDateFormat("dd MMM yyyy • HH:mm", appLocale) }
                val isToday = remember(selectedTimestamp) {
                    val cal1 = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                    val cal2 = Calendar.getInstance()
                    cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
                }
                val todayPrefix = when (lang) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Бүгін"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Сегодня"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Today"
                }
                val formattedTime = if (isToday) "$todayPrefix, ${timeFormat.format(Date(selectedTimestamp))}" else timeFormat.format(Date(selectedTimestamp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "ОПЕРАЦИЯ УАҚЫТЫ"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "ВРЕМЯ ОПЕРАЦИИ"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "TRANSACTION TIME"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("add_tx_time_text")
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            tactile.onClick()
                            showTimePickerDialog = true
                        },
                        shape = SubCardShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("add_tx_time_change_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = when (lang) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Өзгерту"
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Изменить"
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Change"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 3. Note & Tags Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "ЖАЗБА ЖӘНЕ ТЕГТЕР"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "ЗАМЕТКА И ТЕГИ"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "NOTE & TAGS"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BasicTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (noteText.isEmpty()) {
                                        Text(
                                            text = when (lang) {
                                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Мысалы: #кешкіас #кофе"
                                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Например: #ужин #кофе"
                                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "e.g. #dinner #burgers"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .testTag("add_tx_note_tags_input")
                        )
                    }
                }
            }
        }

        // ==========================================
        // 7. AUTOMATION CARD (AUTO-CATEGORIZE & SPLIT BILL)
        // ==========================================
        Surface(
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_automation_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Row 1: Auto-categorize Future
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Авто-санаттау"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Авто-категоризация"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Auto-categorize Future"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val locCatName = selectedCategory?.let { strings.localizeCategory(it.name) }
                        val autoSub = if (merchantText.isNotBlank() && locCatName != null) {
                            when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "«${merchantText.trim()}» → $locCatName"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "«${merchantText.trim()}» → $locCatName"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Map \"${merchantText.trim()}\" to $locCatName"
                            }
                        } else {
                            when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Сатушыны санатқа автоматты бекіту"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Привязать магазин к категории"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Map merchant to category automatically"
                            }
                        }
                        Text(
                            text = autoSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val autoCatInteractionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .testTag("add_tx_autocategorize_switch")
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .toggleable(
                                value = autoCategorizeFuture,
                                role = Role.Switch,
                                interactionSource = autoCatInteractionSource,
                                indication = null,
                                onValueChange = {
                                    tactile.onToggle()
                                    autoCategorizeFuture = it
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Switch(
                            checked = autoCategorizeFuture,
                            onCheckedChange = null,
                            interactionSource = autoCatInteractionSource
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Row 2: Split Bill (Складчина)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Шотты бөлу"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Разделить счёт"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Split Bill (Складчина)"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Төлем сілтемесімен бөлісу"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Поделиться ссылкой на оплату"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Share payment request link"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            tactile.onClick()
                            showSplitBillSheet = true
                        },
                        shape = SubCardShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("add_tx_split_configure_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = when (lang) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Баптау"
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Настроить"
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Configure"
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // ==========================================
        // 8. PRIMARY SAVE CTA BUTTON
        // ==========================================
        val formattedAmount = if (parsedAmount % 1.0 == 0.0) {
            NumberFormatKZ.format(parsedAmount.toLong())
        } else {
            DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US).apply { groupingSeparator = ' ' }).format(parsedAmount)
        }

        val ctaLabel = when (lang) {
            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> when (selectedType) {
                TransactionType.EXPENSE -> if (parsedAmount > 0.0) "✓ Шығысты сақтау • ₸ $formattedAmount" else "Шығысты сақтау"
                TransactionType.INCOME -> if (parsedAmount > 0.0) "✓ Кірісті сақтау • ₸ $formattedAmount" else "Кірісті сақтау"
                TransactionType.TRANSFER -> if (parsedAmount > 0.0) "✓ Аударымды сақтау • ₸ $formattedAmount" else "Аударымды сақтау"
            }
            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> when (selectedType) {
                TransactionType.EXPENSE -> if (parsedAmount > 0.0) "✓ Сохранить расход • ₸ $formattedAmount" else "Сохранить расход"
                TransactionType.INCOME -> if (parsedAmount > 0.0) "✓ Сохранить доход • ₸ $formattedAmount" else "Сохранить доход"
                TransactionType.TRANSFER -> if (parsedAmount > 0.0) "✓ Сохранить перевод • ₸ $formattedAmount" else "Сохранить перевод"
            }
            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> when (selectedType) {
                TransactionType.EXPENSE -> if (parsedAmount > 0.0) "✓ Save Expense • ₸ $formattedAmount" else "Save Expense"
                TransactionType.INCOME -> if (parsedAmount > 0.0) "✓ Save Income • ₸ $formattedAmount" else "Save Income"
                TransactionType.TRANSFER -> if (parsedAmount > 0.0) "✓ Save Transfer • ₸ $formattedAmount" else "Save Transfer"
            }
        }

        Button(
            onClick = {
                if (canSave) {
                    tactile.onClick()
                    val tagRegex = Regex("#([\\p{L}\\p{N}_]+)")
                    val parsedTags = tagRegex.findAll(noteText).map { it.groupValues[1] }.toList()
                    val cleanNote = noteText.trim()
                    val catId = selectedCategory?.id ?: 0L

                    if (onSaveTransactionWithTimestamp != null) {
                        onSaveTransactionWithTimestamp(
                            selectedAccountId,
                            if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                            parsedAmount,
                            selectedType,
                            catId,
                            selectedSubcategoryId,
                            merchantText.trim(),
                            cleanNote,
                            parsedTags,
                            autoCategorizeFuture,
                            selectedTimestamp
                        )
                    } else {
                        onSaveTransaction(
                            selectedAccountId,
                            if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                            parsedAmount,
                            selectedType,
                            catId,
                            selectedSubcategoryId,
                            merchantText.trim(),
                            cleanNote,
                            parsedTags,
                            autoCategorizeFuture
                        )
                    }
                }
            },
            enabled = canSave,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                .padding(horizontal = 16.dp)
                .testTag("add_tx_save_btn")
        ) {
            Text(
                text = ctaLabel,
                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // ==========================================
    // HELPER DIALOGS & CONFIGURATION SHEETS
    // ==========================================

    // 1. All Categories Dialog
    if (showAllCategoriesDialog) {
        ExpressiveDialog(onDismissRequest = { showAllCategoriesDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = when (lang) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Барлық санаттар"
                        app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Все категории"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "All Categories"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                val allForType = categories.filter { it.type == selectedType }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(allForType, key = { _, it -> it.id }) { idx, cat ->
                        val isSelected = selectedCategory?.id == cat.id
                        val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                        val catContainer = CategoryVisualRegistry.getContainerColor(
                            catColor,
                            MaterialTheme.colorScheme.surfaceContainerLow,
                            isDark
                        )
                        val itemShape = listItemPositionShape(
                            resolveListItemPosition(idx, allForType.size),
                            outerRadius = 24.dp,
                            innerRadius = 6.dp
                        )
                        Surface(
                            onClick = {
                                tactile.onClick()
                                selectedCategory = cat
                                selectedSubcategoryId = null
                                showAllCategoriesDialog = false
                            },
                            shape = itemShape,
                            color = if (isSelected) catContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerLowest else catContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = strings.localizeCategory(cat.name),
                                    style = MaterialTheme.typography.bodyMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = catColor
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showAllCategoriesDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            when (lang) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Жабу"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Закрыть"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Close"
                            }
                        )
                    }
                }
            }
        }
    }

    // 2. Recent Merchants Dialog
    if (showMerchantHistoryDialog) {
        ExpressiveDialog(onDismissRequest = { showMerchantHistoryDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Recent Merchants",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (recentMerchants.isEmpty()) {
                    Text(
                        text = "No recent merchants found in transaction history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(recentMerchants, key = { _, merch -> merch }) { idx, merch ->
                            val itemShape = listItemPositionShape(
                                resolveListItemPosition(idx, recentMerchants.size),
                                outerRadius = 24.dp,
                                innerRadius = 6.dp
                            )
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    merchantText = merch
                                    showMerchantHistoryDialog = false
                                },
                                shape = itemShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = merch,
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showMerchantHistoryDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }

    // 3. Time Picker Dialog
    if (showTimePickerDialog) {
        ExpressiveDialog(onDismissRequest = { showTimePickerDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Transaction Time",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Date Adjustments:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                tactile.onClick()
                                selectedTimestamp = System.currentTimeMillis()
                                showTimePickerDialog = false
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("Now")
                        }
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                selectedTimestamp = System.currentTimeMillis() - 24 * 3600 * 1000L
                                showTimePickerDialog = false
                            },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("Yesterday")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showTimePickerDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    // 4. Split Bill Configuration Sheet / Dialog
    if (showSplitBillSheet) {
        ExpressiveDialog(
            onDismissRequest = { showSplitBillSheet = false },
            modifier = Modifier.testTag("split_bill_config_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Split Bill (Складчина)",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Select number of participants to split the total bill:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 3, 4, 5).forEach { count ->
                            val isSelected = splitParticipants == count
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    splitParticipants = count
                                },
                                shape = SubCardShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney()
                                    )
                                }
                            }
                        }
                    }

                    val currentAmt = amountText.toDoubleOrNull() ?: 0.0
                    val perPerson = if (splitParticipants > 0) currentAmt / splitParticipants else 0.0
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "EACH PERSON PAYS",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "₸ ${NumberFormatKZ.format(perPerson)}",
                                style = MaterialTheme.typography.headlineMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showSplitBillSheet = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Close")
                    }
                    Button(
                        onClick = {
                            tactile.onClick()
                            val currentAmt = amountText.toDoubleOrNull() ?: 0.0
                            val perPerson = if (splitParticipants > 0) currentAmt / splitParticipants else 0.0
                            val shareMsg = "Складчина в Dapter: общая сумма ₸ ${NumberFormatKZ.format(currentAmt)}, с каждого по ₸ ${NumberFormatKZ.format(perPerson)}. Пожалуйста, переведите на Kaspi/Freedom."
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareMsg)
                                type = "text/plain"
                            }
                            try {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Payment Request"))
                            } catch (_: Exception) {}
                            showSplitBillSheet = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Share")
                    }
                }
            }
        }
    }
}
