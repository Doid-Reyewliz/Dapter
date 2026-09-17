package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.example.domain.model.Category
import com.example.presentation.components.CategoryVisualRegistry
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.TransactionType
import com.example.presentation.components.formatKzt
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.presentation.components.BentoCard
import com.example.presentation.components.M3ButtonGroupItem
import com.example.presentation.components.M3ExpressiveConnectedButtonGroup
import com.example.presentation.components.MiniBankDot
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.components.UqypPageHeader
import com.example.presentation.localization.AppLanguage
import com.example.presentation.localization.LocalAppStrings
import androidx.compose.material.icons.filled.Language
import com.example.presentation.viewmodel.MainUiState
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.ForteMaroon
import com.example.ui.theme.FreedomTeal
import com.example.ui.theme.HalykGreen
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.KaspiRed
import com.example.ui.theme.createHeaderTextStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    onDeleteAllData: () -> Unit,
    onRestoreDefaultData: () -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit,
    onSetThemeMode: (String) -> Unit = {},
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onEditProfileClick: () -> Unit,
    onEditHeaderTypographyClick: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onAddCategoryClick: () -> Unit = {},
    onEditCategoryClick: (Category) -> Unit = {},
    onDeleteCategoryClick: (Category) -> Unit = {},
    onParseStatementFile: (InputStream, String) -> Unit = { _, _ -> },
    onImportParsedTransactions: (Long) -> Unit = {},
    onClearParsedResults: () -> Unit = {},
    onRefreshCurrencyRates: () -> Unit = {},
    onExportTransactionsToCsv: (android.content.Context) -> Unit = {},
    onCreateBackup: (android.content.Context, (Result<String>) -> Unit) -> Unit = { _, _ -> },
    onRestoreBackup: (android.content.Context, Uri, (Result<com.example.domain.backup.BackupRestoreSummary>) -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var selectedTargetAccountId by remember { mutableStateOf<Long?>(null) }
    var backupResultMsg by remember { mutableStateOf<String?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    val tactile = rememberTactileFeedback()
    val context = LocalContext.current
    val isLight = MaterialTheme.colorScheme.background.red > 0.5f

    val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }
    val categoryByName = remember(state.categories) { state.categories.associateBy { it.name.lowercase() } }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                if (stream != null) {
                    var fileName = "statement.pdf"
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIdx != -1 && cursor.moveToFirst()) {
                            fileName = cursor.getString(nameIdx) ?: fileName
                        }
                    }
                    tactile.onClick()
                    onParseStatementFile(stream, fileName)
                }
            } catch (e: Exception) {
                // Ignore or log
            }
        }
    }

    val backupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isRestoring = true
            onRestoreBackup(context, uri) { result ->
                isRestoring = false
                result.onSuccess { summary ->
                    backupResultMsg = "Данные успешно восстановлены!\n• Счетов: ${summary.accountsRestored}\n• Транзакций: ${summary.transactionsRestored}\n• Категорий: ${summary.categoriesRestored}\n• Бюджетов: ${summary.budgetsRestored}\n• Целей: ${summary.goalsRestored}"
                }.onFailure { err ->
                    backupResultMsg = "Ошибка восстановления: ${err.localizedMessage ?: "Неизвестная ошибка"}"
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            UqypPageHeader(
                title = strings.navSettings,
                subtitle = strings.appName
            )
        }

        // Section: User Profile Card (Name & Photo)
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val avatarBg = MaterialTheme.colorScheme.primaryContainer
                    val avatarTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                    val avatarBorder = MaterialTheme.colorScheme.outlineVariant

                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(avatarBg)
                            .border(2.dp, avatarBorder, CircleShape)
                            .clickable { onEditProfileClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.userProfile.photoUri != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(state.userProfile.photoUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Profile Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            val initials = when (state.userProfile.avatarPreset) {
                                "kz_monogram" -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "KZ"
                                "finance" -> "💼"
                                "minimal" -> "⚡"
                                "gold" -> "🌟"
                                "diamond" -> "💎"
                                "shield" -> "🛡️"
                                else -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "KZ"
                            }
                            Text(
                                text = initials,
                                style = if (initials.length <= 2 && initials.all { it.isLetter() }) {
                                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    androidx.compose.ui.text.TextStyle(fontSize = 26.sp)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userProfile.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.userProfile.photoUri != null) strings.customPhotoActive else "${strings.presetAvatar}: ${state.userProfile.avatarPreset}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = onEditProfileClick,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("edit_profile_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.editWord, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Section: Language Selection
        item {
            Text(
                text = strings.languageSection,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Language",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.selectLanguage,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.currentLanguageSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val languageItems = listOf(
                        M3ButtonGroupItem(
                            value = AppLanguage.KAZAKH,
                            label = "🇰🇿 Қазақша",
                            testTag = "lang_kk"
                        ),
                        M3ButtonGroupItem(
                            value = AppLanguage.RUSSIAN,
                            label = "🇷🇺 Русский",
                            testTag = "lang_ru"
                        ),
                        M3ButtonGroupItem(
                            value = AppLanguage.ENGLISH,
                            label = "🇬🇧 English",
                            testTag = "lang_en"
                        )
                    )

                    M3ExpressiveConnectedButtonGroup(
                        items = languageItems,
                        selectedValue = state.appLanguage,
                        onValueSelected = { lang ->
                            tactile.onClick()
                            onSetAppLanguage(lang)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        showCheckmarkOnSelected = false
                    )
                }
            }
        }

        // Section: Appearance & Adaptive Material Colour
        item {
            Text(
                text = strings.themeSection,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Adaptive Material Colour Toggle Card
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ColorLens,
                            contentDescription = "Dynamic Color",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.dynamicColors,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.userProfile.useDynamicColor)
                                strings.dynamicColorsSubtitle
                            else
                                "Off: Dapter Sky Blue",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = state.userProfile.useDynamicColor,
                        onCheckedChange = {
                            tactile.onToggle()
                            onToggleDynamicColor(it)
                        },
                        modifier = Modifier.testTag("adaptive_color_switch")
                    )
                }
            }
        }

        // Dark Mode Toggle Card
        item {
            val isDarkActive = when (state.userProfile.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }

            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dark_mode_card"),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkActive) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = "Dark Mode Toggle",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Appearance & Theme",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (state.userProfile.themeMode) {
                                    "DARK" -> "Dark Obsidian canvas active"
                                    "LIGHT" -> "Light Sky Blue canvas active"
                                    else -> "Following system appearance (${if (isSystemInDarkTheme()) "Dark" else "Light"})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Material 3 Connected Button Group for Theme Mode
                    val themeItems = remember {
                        listOf(
                            M3ButtonGroupItem(
                                value = "SYSTEM",
                                label = "Auto",
                                icon = Icons.Default.BrightnessAuto,
                                testTag = "theme_mode_system"
                            ),
                            M3ButtonGroupItem(
                                value = "LIGHT",
                                label = "Light",
                                icon = Icons.Default.LightMode,
                                testTag = "theme_mode_light"
                            ),
                            M3ButtonGroupItem(
                                value = "DARK",
                                label = "Dark",
                                icon = Icons.Default.DarkMode,
                                testTag = "theme_mode_dark"
                            )
                        )
                    }

                    M3ExpressiveConnectedButtonGroup(
                        items = themeItems,
                        selectedValue = state.userProfile.themeMode,
                        onValueSelected = onSetThemeMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_button_group")
                    )
                }
            }
        }

        // Category Management Section
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MANAGE CATEGORIES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.CATEGORIES)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("settings_open_categories_btn")
                    ) {
                        Text("Управление", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        item {
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        tactile.onClick()
                        onNavigateTab(NavTab.CATEGORIES)
                    }
                    .testTag("settings_categories_card"),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Категории и правила выписок",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Редактирование, ключевые слова и массовая замена транзакций",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Открыть страницу категорий",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Нажмите на категорию или откройте полную страницу:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.categories.forEach { category ->
                            val catColor = CategoryVisualRegistry.getColor(category.colorHex)
                            val catIcon = CategoryVisualRegistry.getIcon(category.iconName)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                onClick = {
                                    tactile.onClick()
                                    onEditCategoryClick(category)
                                },
                                modifier = Modifier.testTag("settings_cat_${category.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(catColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit",
                                        tint = MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }


        // Section: Currency Exchange Rates (Item 13)
        item {
            Text(
                text = "CURRENCY EXCHANGE RATES",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exchange Rates to KZT",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val updateText = if (state.exchangeRatesLastUpdated > 0L) {
                                val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                                "Updated: ${sdf.format(Date(state.exchangeRatesLastUpdated))}"
                            } else {
                                "Offline baseline cache"
                            }
                            Text(
                                text = updateText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                tactile.onClick()
                                onRefreshCurrencyRates()
                            },
                            enabled = !state.isRefreshingRates,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            if (state.isRefreshingRates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh currency rates",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Grid of rates
                    val mainCurrencies = listOf("USD", "EUR", "RUB", "CNY", "GBP")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        mainCurrencies.forEach { curr ->
                            val rate = state.exchangeRates[curr] ?: com.example.data.currency.CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = curr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "≈ ${String.format(Locale.US, "%.2f", rate)} ₸",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Statement Importer (Moved here per user request #15)
        item {
            Text(
                text = "STATEMENT IMPORTER (PDF / CSV)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bank Statement Import",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "100% offline parser for Kaspi, Freedom, Halyk, Bereke & CSV",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bank support chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Supported banks:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MiniBankDot(KaspiRed)
                        Text("Kaspi", style = MaterialTheme.typography.labelSmall)
                        MiniBankDot(FreedomTeal)
                        Text("Freedom", style = MaterialTheme.typography.labelSmall)
                        MiniBankDot(HalykGreen)
                        Text("Halyk", style = MaterialTheme.typography.labelSmall)
                        MiniBankDot(ForteMaroon)
                        Text("Bereke", style = MaterialTheme.typography.labelSmall)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Select File Button
                    Button(
                        onClick = {
                            tactile.onClick()
                            filePickerLauncher.launch("*/*")
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_pick_statement_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Выбрать выписку (PDF / CSV)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Parsed results preview
                    if (state.statementParseResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                val detectedBank = state.statementDetectedBankName ?: "Банковская выписка"

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "РАСПОЗНАНО (${state.statementParseResults.size})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = detectedBank,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                var showAllParsed by remember { mutableStateOf(false) }
                                val displayedItems = if (showAllParsed) state.statementParseResults else state.statementParseResults.take(5)

                                displayedItems.forEach { item ->
                                    val matchedCat = (item.suggestedCategoryId?.let { categoryById[it] })
                                        ?: (item.categorySuggestion?.let { categoryByName[it.lowercase()] })
                                    val catColor = CategoryVisualRegistry.getColor(matchedCat?.colorHex)
                                    val catIcon = CategoryVisualRegistry.getIcon(matchedCat?.iconName)
                                    val catName = item.categorySuggestion ?: matchedCat?.name ?: "Другое"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(catColor.copy(alpha = 0.15f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = catIcon,
                                                    contentDescription = catName,
                                                    tint = catColor,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${item.date}: ${item.merchant}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = catName,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = catColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatKzt(item.amount),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (item.type == TransactionType.INCOME) IncomeEmerald else ExpenseRose
                                        )
                                    }
                                }

                                if (state.statementParseResults.size > 5) {
                                    TextButton(
                                        onClick = { showAllParsed = !showAllParsed },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(
                                            text = if (showAllParsed) "Свернуть" else "Показать все (${state.statementParseResults.size})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Target Account selection
                                val targetId = state.statementTargetAccountId
                                    ?: selectedTargetAccountId
                                    ?: state.accounts.firstOrNull()?.id
                                    ?: 1L

                                Text(
                                    text = "СЧЕТ ЗАЧИСЛЕНИЯ:",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.accounts.forEach { acc ->
                                        val isSelected = acc.id == targetId
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedTargetAccountId = acc.id
                                                tactile.onClick()
                                            },
                                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            tactile.onToggle()
                                            onClearParsedResults()
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Очистить")
                                    }

                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onImportParsedTransactions(targetId)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("settings_import_confirm_btn")
                                    ) {
                                        Text("Импортировать ${state.statementParseResults.size}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Danger Zone (Delete All Data)
        item {
            Text(
                text = "DATA MANAGEMENT",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Section: CSV Export & Data Portability
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = "Экспорт в CSV",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Экспорт в CSV / Excel",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Выгрузка всех ${state.transactions.size} операций с поддержкой кириллицы (UTF-8 BOM) для Google Таблиц или Excel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            tactile.onSuccess()
                            onExportTransactionsToCsv(context)
                        },
                        enabled = !state.isExportingCsv && state.transactions.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_export_csv_btn")
                    ) {
                        if (state.isExportingCsv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Формирование CSV...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Экспортировать транзакции (${state.transactions.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // Section: Full Backup & Restore to Downloads
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = "Backup & Restore",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Бэкап и восстановление",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Экспорт всех данных (счета, транзакции, категории, бюджеты, профиль, фото) в папку Downloads и восстановление из файла.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                tactile.onClick()
                                isBackingUp = true
                                onCreateBackup(context) { result ->
                                    isBackingUp = false
                                    result.onSuccess { path ->
                                        backupResultMsg = "Бэкап успешно сохранён в папку Downloads:\n$path"
                                    }.onFailure { err ->
                                        backupResultMsg = "Ошибка создания бэкапа: ${err.localizedMessage ?: "Неизвестная ошибка"}"
                                    }
                                }
                            },
                            enabled = !isBackingUp && !isRestoring,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_backup_btn")
                        ) {
                            if (isBackingUp) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Сохранение бэкапа...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Создать бэкап в Downloads",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                backupPickerLauncher.launch("*/*")
                            },
                            enabled = !isBackingUp && !isRestoring,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restore_backup_btn")
                        ) {
                            if (isRestoring) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Чтение бэкапа...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Восстановить данные из файла",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                borderColor = ExpenseRose.copy(alpha = 0.35f)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ExpenseRose.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = "Delete All Data",
                                tint = ExpenseRose,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Delete All Data",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Permanently wipe all accounts, transactions, budgets, and recurring rules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            tactile.onClick()
                            showDeleteConfirmationDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ExpenseRose,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_all_data_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Delete All Data",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    // Two-stage Confirmation Dialog for Delete All Data
    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = ExpenseRose,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Delete All Data?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "This will permanently delete all your accounts, transactions, budgets, and recurring rules. Because Dapter is 100% offline, this action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onDelete()
                        showDeleteConfirmationDialog = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpenseRose,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_all_data_btn")
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        showDeleteConfirmationDialog = false
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Result Dialog for Backup & Restore
    if (backupResultMsg != null) {
        AlertDialog(
            onDismissRequest = { backupResultMsg = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Резервная копия",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = backupResultMsg ?: "",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onClick()
                        backupResultMsg = null
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
fun SettingDetailRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
