package app.dapter.finance.presentation.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.NumberFormatKZ
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.rememberTactileFeedback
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
 * 3. Hero Amount Card: Lavender surface, currency, numeric input, subtitle, quick increment chips
 * 4. Category Card: All categories button, featured selected banner, quick pills, subcategory chips (hidden in Transfer)
 * 5. Payment Account Card: Bank-branded tinted cards with balance, dual From/To in Transfer
 * 6. Details Card: Payee/Merchant with history autofill, Transaction Time with picker, Note & #tags input
 * 7. Automation Card: Auto-categorize Future switch, Split Bill (Складчина) with configuration sheet
 * 8. Primary Save CTA: 56dp rounded pill with checkmark and dynamic label
 */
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

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0 && selectedAccountId != 0L && (
        selectedType != TransactionType.TRANSFER || (selectedToAccountId != null && selectedToAccountId != selectedAccountId)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ==========================================
        // 1. TOP HEADER
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = {
                    tactile.onClick()
                    onBackClick()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(40.dp)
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
                text = "Add Transaction",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            ProfileAvatarButton(
                userProfile = userProfile,
                onClick = {
                    tactile.onClick()
                    onProfileAvatarClick()
                },
                testTag = "add_tx_profile_avatar_btn"
            )
        }

        // ==========================================
        // 2. 3-WAY SEGMENTED TYPE SELECTOR
        // ==========================================
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("add_tx_type_selector")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(
                    TransactionType.EXPENSE to "add_tx_type_expense",
                    TransactionType.INCOME to "add_tx_type_income",
                    TransactionType.TRANSFER to "add_tx_type_transfer"
                ).forEach { (type, tag) ->
                    val isSelected = selectedType == type
                    Surface(
                        onClick = {
                            tactile.onClick()
                            selectedType = type
                            selectedSubcategoryId = null
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (isSelected) 3.dp else 0.dp,
                        tonalElevation = if (isSelected) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = type.title,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // ==========================================
        // 3. HERO AMOUNT CARD & QUICK INCREMENTS
        // ==========================================
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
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
                    text = "ENTER AMOUNT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Large Amount Input with Currency Symbol
                val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
                val currencySymbol = if (selectedAccount != null && selectedAccount.currency != "KZT") {
                    selectedAccount.currency
                } else "₸"

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currencySymbol,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    BasicTextField(
                        value = amountText,
                        onValueChange = { input ->
                            val filtered = input.filter { c -> c.isDigit() || c == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                amountText = filtered
                            }
                        },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp,
                            color = MaterialTheme.colorScheme.onSurface,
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
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 38.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        )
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
                val heroSubtitle = if (selectedType == TransactionType.TRANSFER) {
                    val fromName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Account"
                    val toName = accounts.firstOrNull { it.id == selectedToAccountId }?.name ?: "Destination"
                    "$fromName → $toName"
                } else {
                    val catName = selectedCategory?.name ?: "Category"
                    val merch = if (merchantText.isNotBlank()) merchantText.trim() else "Wolt Kazakhstan"
                    "$catName • $merch"
                }

                Text(
                    text = heroSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("add_tx_hero_subtitle")
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Quick Increment Chips (+500, +1 000, +5 000, +10 000)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        500 to "add_tx_quick_amount_500",
                        1000 to "add_tx_quick_amount_1000",
                        5000 to "add_tx_quick_amount_5000",
                        10000 to "add_tx_quick_amount_10000"
                    ).forEach { (inc, tag) ->
                        val label = "+${NumberFormatKZ.format(inc)} ₸"
                        Surface(
                            onClick = {
                                tactile.onClick()
                                val current = amountText.toDoubleOrNull() ?: 0.0
                                val next = current + inc
                                amountText = if (next % 1.0 == 0.0) next.toLong().toString() else "%.2f".format(Locale.US, next)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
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
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("add_tx_category_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CATEGORY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "All categories >",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    tactile.onClick()
                                    showAllCategoriesDialog = true
                                    onAllCategoriesClick()
                                }
                                .testTag("add_tx_all_categories_btn")
                        )
                    }

                    // Featured Selected Category Banner
                    val catColor = CategoryVisualRegistry.getColor(selectedCategory?.colorHex)
                    val currentSubs = subcategories.filter { it.categoryId == selectedCategory?.id }
                    val bannerSubtitle = if (currentSubs.isNotEmpty()) {
                        currentSubs.joinToString(", ") { it.name }
                    } else {
                        "Food delivery, cafes, restaurants"
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(catColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryVisualRegistry.getIcon(selectedCategory?.iconName),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedCategory?.name ?: "Select Category",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Quick-Select Category Pills (2-Line Horizontal Scroll)
                    if (filteredCategories.isNotEmpty()) {
                        val catRow1 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 == 0 } }
                        val catRow2 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 != 0 } }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                    Surface(
                                        onClick = {
                                            tactile.onClick()
                                            selectedCategory = cat
                                            selectedSubcategoryId = null
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("add_tx_category_chip_${cat.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else chipColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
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
                                        Surface(
                                            onClick = {
                                                tactile.onClick()
                                                selectedCategory = cat
                                                selectedSubcategoryId = null
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.testTag("add_tx_category_chip_${cat.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                                    contentDescription = null,
                                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else chipColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = cat.name,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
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
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("add_tx_subcategory_chip_${sub.id}")
                                    ) {
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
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
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("add_tx_subcategory_chip_${sub.id}")
                                        ) {
                                            Text(
                                                text = sub.name,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

        // ==========================================
        // 5. PAYMENT ACCOUNT CARD
        // ==========================================
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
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
                        text = if (selectedType == TransactionType.TRANSFER) "FROM ACCOUNT" else "PAYMENT ACCOUNT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${accounts.size} accounts connected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Selectable Account Cards Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(accounts, key = { it.id }) { acc ->
                        val isSelected = selectedAccountId == acc.id
                        val bankColor = CategoryVisualRegistry.getBankColor(acc)
                        Surface(
                            onClick = {
                                tactile.onClick()
                                selectedAccountId = acc.id
                                if (selectedToAccountId == acc.id) {
                                    selectedToAccountId = accounts.firstOrNull { it.id != acc.id }?.id
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = bankColor.copy(alpha = if (isSelected) 0.18f else 0.08f),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) bankColor else bankColor.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .width(155.dp)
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
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(bankColor)
                                    )
                                    Text(
                                        text = acc.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = acc.type.name.replace("_", " "),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "₸ ${NumberFormatKZ.format(acc.balance)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                // Dual Account Selector in Transfer Mode (To Account)
                if (selectedType == TransactionType.TRANSFER) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "TO ACCOUNT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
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
                            Surface(
                                onClick = {
                                    if (!isSource) {
                                        tactile.onClick()
                                        selectedToAccountId = acc.id
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = bankColor.copy(alpha = if (isToSelected) 0.18f else 0.08f),
                                border = BorderStroke(
                                    width = if (isToSelected) 2.dp else 1.dp,
                                    color = if (isToSelected) bankColor else bankColor.copy(alpha = 0.25f)
                                ),
                                enabled = !isSource,
                                modifier = Modifier
                                    .width(155.dp)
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
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = acc.type.name.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "₸ ${NumberFormatKZ.format(acc.balance)}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        )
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
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                            text = "PAYEE / MERCHANT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BasicTextField(
                            value = merchantText,
                            onValueChange = { merchantText = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (merchantText.isEmpty()) {
                                        Text(
                                            text = "e.g. Wolt Delivery",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
                        modifier = Modifier.testTag("add_tx_merchant_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Recent Merchants",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

                // 2. Transaction Time Row
                val timeFormat = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()) }
                val isToday = remember(selectedTimestamp) {
                    val cal1 = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                    val cal2 = Calendar.getInstance()
                    cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
                }
                val formattedTime = if (isToday) "Today, ${timeFormat.format(Date(selectedTimestamp))}" else timeFormat.format(Date(selectedTimestamp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                            text = "TRANSACTION TIME",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("add_tx_time_text")
                        )
                    }

                    Surface(
                        onClick = {
                            tactile.onClick()
                            showTimePickerDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.testTag("add_tx_time_change_btn")
                    ) {
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

                // 3. Note & Tags Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                            text = "NOTE & TAGS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BasicTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (noteText.isEmpty()) {
                                        Text(
                                            text = "e.g. #dinner #burgers",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-categorize Future",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val autoSub = if (merchantText.isNotBlank() && selectedCategory != null) {
                            "Map \"${merchantText.trim()}\" to ${selectedCategory?.name}"
                        } else {
                            "Map merchant to category automatically"
                        }
                        Text(
                            text = autoSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Switch(
                        checked = autoCategorizeFuture,
                        onCheckedChange = { autoCategorizeFuture = it },
                        modifier = Modifier.testTag("add_tx_autocategorize_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

                // Row 2: Split Bill (Складчина)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Split Bill (Складчина)",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Share payment request link",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = {
                            tactile.onClick()
                            showSplitBillSheet = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.testTag("add_tx_split_configure_btn")
                    ) {
                        Text(
                            text = "Configure",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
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

        val ctaLabel = when (selectedType) {
            TransactionType.EXPENSE -> if (parsedAmount > 0.0) "✓ Save Expense • ₸ $formattedAmount" else "Save Expense"
            TransactionType.INCOME -> if (parsedAmount > 0.0) "✓ Save Income • ₸ $formattedAmount" else "Save Income"
            TransactionType.TRANSFER -> if (parsedAmount > 0.0) "✓ Save Transfer • ₸ $formattedAmount" else "Save Transfer"
        }

        Surface(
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
            shape = RoundedCornerShape(20.dp),
            color = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (canSave) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            tonalElevation = 4.dp,
            shadowElevation = if (canSave) 6.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp)
                .testTag("add_tx_save_btn")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // ==========================================
    // HELPER DIALOGS & CONFIGURATION SHEETS
    // ==========================================

    // 1. All Categories Dialog
    if (showAllCategoriesDialog) {
        AlertDialog(
            onDismissRequest = { showAllCategoriesDialog = false },
            title = {
                Text(
                    text = "All Categories",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                val allForType = categories.filter { it.type == selectedType }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allForType, key = { it.id }) { cat ->
                        val isSelected = selectedCategory?.id == cat.id
                        val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                        Surface(
                            onClick = {
                                tactile.onClick()
                                selectedCategory = cat
                                selectedSubcategoryId = null
                                showAllCategoriesDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(catColor.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryVisualRegistry.getIcon(cat.iconName),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllCategoriesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 2. Recent Merchants Dialog
    if (showMerchantHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showMerchantHistoryDialog = false },
            title = {
                Text(
                    text = "Recent Merchants",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                if (recentMerchants.isEmpty()) {
                    Text(
                        text = "No recent merchants found in transaction history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recentMerchants) { merch ->
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    merchantText = merch
                                    showMerchantHistoryDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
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
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMerchantHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Time Picker Dialog
    if (showTimePickerDialog) {
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = {
                Text(
                    text = "Transaction Time",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Date Adjustments:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedTimestamp = System.currentTimeMillis()
                                showTimePickerDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Now")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedTimestamp = System.currentTimeMillis() - 24 * 3600 * 1000L
                                showTimePickerDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Yesterday")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    // 4. Split Bill Configuration Sheet / Dialog
    if (showSplitBillSheet) {
        AlertDialog(
            onDismissRequest = { showSplitBillSheet = false },
            modifier = Modifier.testTag("split_bill_config_sheet"),
            title = {
                Text(
                    text = "Split Bill (Складчина)",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Select number of participants to split the total bill:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 3, 4, 5).forEach { count ->
                            val isSelected = splitParticipants == count
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    splitParticipants = count
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }

                    val currentAmt = amountText.toDoubleOrNull() ?: 0.0
                    val perPerson = if (splitParticipants > 0) currentAmt / splitParticipants else 0.0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "EACH PERSON PAYS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₸ ${NumberFormatKZ.format(perPerson)}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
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
                    }
                ) {
                    Text("Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSplitBillSheet = false }) {
                    Text("Close")
                }
            }
        )
    }
}
