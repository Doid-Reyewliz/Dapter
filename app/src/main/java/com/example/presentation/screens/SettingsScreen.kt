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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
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
import java.io.ByteArrayInputStream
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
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
import com.example.presentation.components.spotlightTarget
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

import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule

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
    onUpdateTimeCostSettings: (hourlyRate: Double, monthlyIncome: Double, workingHoursPerWeek: Int, enabled: Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateSmartRoundUpSettings: (enabled: Boolean, step: Int, targetGoalId: Long?) -> Unit = { _, _, _ -> },
    onTransferRoundUpToGoal: (targetGoalId: Long, sourceAccountId: Long) -> Unit = { _, _ -> },
    onAutoRecategorize: () -> Unit = {},
    onToggleGlassmorphism: (Boolean) -> Unit = {},
    onReplayTutorial: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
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
                var fileName = "statement.pdf"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIdx) ?: fileName
                    }
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    tactile.onClick()
                    onParseStatementFile(ByteArrayInputStream(bytes), fileName)
                }
            } catch (t: Throwable) {
                t.printStackTrace()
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
        state = listState,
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

        // Glassmorphism Blur Toggle Card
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
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BlurOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.glassmorphismTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.glassmorphismSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = state.userProfile.enableGlassmorphism,
                        onCheckedChange = {
                            tactile.onToggle()
                            onToggleGlassmorphism(it)
                        },
                        modifier = Modifier.testTag("glassmorphism_switch")
                    )
                }
            }
        }

        // Replay Spotlight Tutorial Card
        item {
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("replay_tutorial_card"),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                onClick = {
                    tactile.onClick()
                    onReplayTutorial()
                }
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
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.replayTutorialTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.replayTutorialSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // On-Device AI Assistant Card
        item {
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_ai_assistant_card"),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                onClick = {
                    tactile.onClick()
                    onNavigateTab(NavTab.AI_ASSISTANT)
                }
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
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI-ассистент (On-Device)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Офлайн-аналитика и Qwen 2.5",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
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
                        style = MaterialTheme.typography.labelMedium.copy(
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
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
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


        // Section: Behavioral FinTech (Time-Cost Lens & Smart Round-Up)
        item {
            Text(
                text = "ПОВЕДЕНЧЕСКИЙ ФИНТЕХ",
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("time_cost_lens_card")
                    .spotlightTarget("spotlight_time_cost"),
                cornerSize = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Feature 7: Time-Cost Lens
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Линза времени (Time-Cost Lens)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Показывать цену в часах вашей работы",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.userProfile.enableTimeCostLens,
                            onCheckedChange = { isChecked ->
                                onUpdateTimeCostSettings(
                                    state.userProfile.hourlyRate,
                                    state.userProfile.monthlyIncome,
                                    state.userProfile.workingHoursPerWeek,
                                    isChecked
                                )
                            }
                        )
                    }

                    if (state.userProfile.enableTimeCostLens) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            var monthlyIncomeInput by remember(state.userProfile.monthlyIncome) {
                                mutableStateOf(if (state.userProfile.monthlyIncome > 0) state.userProfile.monthlyIncome.toInt().toString() else "")
                            }
                            var hoursInput by remember(state.userProfile.workingHoursPerWeek) {
                                mutableStateOf(state.userProfile.workingHoursPerWeek.toString())
                            }

                            OutlinedTextField(
                                value = monthlyIncomeInput,
                                onValueChange = {
                                    monthlyIncomeInput = it
                                    val income = it.toDoubleOrNull() ?: 0.0
                                    val hours = hoursInput.toIntOrNull() ?: 40
                                    onUpdateTimeCostSettings(0.0, income, hours, true)
                                },
                                label = { Text("Доход в мес (₸)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )

                            OutlinedTextField(
                                value = hoursInput,
                                onValueChange = {
                                    hoursInput = it
                                    val hours = it.toIntOrNull() ?: 40
                                    val income = monthlyIncomeInput.toDoubleOrNull() ?: 0.0
                                    onUpdateTimeCostSettings(0.0, income, hours, true)
                                },
                                label = { Text("Часов в нед") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    // Feature 10: Smart Round-Up
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Умное округление (Smart Round-Up)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Автонакопление сдачи со всех банков в цель",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.userProfile.enableSmartRoundUp,
                            onCheckedChange = { isChecked ->
                                onUpdateSmartRoundUpSettings(
                                    isChecked,
                                    state.userProfile.roundUpStep,
                                    state.userProfile.roundUpTargetGoalId
                                )
                            }
                        )
                    }

                    if (state.userProfile.enableSmartRoundUp) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Шаг округления:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(100, 500, 1000).forEach { step ->
                                FilterChip(
                                    selected = state.userProfile.roundUpStep == step,
                                    onClick = {
                                        onUpdateSmartRoundUpSettings(true, step, state.userProfile.roundUpTargetGoalId)
                                    },
                                    label = { Text("до $step ₸") }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Накоплено сдачи:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${state.userProfile.virtualRoundUpSaved.toInt()} ₸",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                val primaryGoal = state.goals.firstOrNull { it.id == state.userProfile.roundUpTargetGoalId }
                                    ?: state.goals.firstOrNull { !it.isCompleted }
                                val primaryAccount = state.accounts.firstOrNull()
                                if (primaryGoal != null && primaryAccount != null && state.userProfile.virtualRoundUpSaved > 0) {
                                    Button(
                                        onClick = {
                                            onTransferRoundUpToGoal(primaryGoal.id, primaryAccount.id)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(strings.btnTransferToGoal(primaryGoal.title.take(10)))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

//        // Section: Automatic Bank Integrations & Push Simulator
//        item {
//            Text(
//                text = "BANK NOTIFICATIONS & SIMULATOR",
//                style = MaterialTheme.typography.labelMedium.copy(
//                    fontWeight = FontWeight.Bold,
//                    letterSpacing = 1.2.sp
//                ),
//                color = MaterialTheme.colorScheme.onSurfaceVariant,
//                modifier = Modifier.padding(horizontal = 4.dp)
//            )
//        }
//
//        item {
//            BentoCard(
//                modifier = Modifier
//                    .fillMaxWidth()
//                    .clickable {
//                        tactile.onClick()
//                        onNavigateTab(NavTab.BANKS)
//                    }
//                    .testTag("settings_bank_integrations_card"),
//                cornerSize = 26.dp,
//                containerColor = MaterialTheme.colorScheme.surfaceContainer
//            ) {
//                Column(modifier = Modifier.padding(18.dp)) {
//                    Row(
//                        modifier = Modifier.fillMaxWidth(),
//                        verticalAlignment = Alignment.CenterVertically
//                    ) {
//                        Box(
//                            modifier = Modifier
//                                .size(42.dp)
//                                .clip(RoundedCornerShape(14.dp))
//                                .background(MaterialTheme.colorScheme.primaryContainer),
//                            contentAlignment = Alignment.Center
//                        ) {
//                            Icon(
//                                imageVector = Icons.Default.Security,
//                                contentDescription = null,
//                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
//                                modifier = Modifier.size(22.dp)
//                            )
//                        }
//
//                        Spacer(modifier = Modifier.width(14.dp))
//
//                        Column(modifier = Modifier.weight(1f)) {
//                            Text(
//                                text = "Интеграции банков и Пуш-тест",
//                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
//                                color = MaterialTheme.colorScheme.onSurface
//                            )
//                            Text(
//                                text = "Freedom, Kaspi, Halyk, Forte, BCC, Jusan, Eurasian, HCB, Simply",
//                                style = MaterialTheme.typography.labelSmall,
//                                color = MaterialTheme.colorScheme.outline
//                            )
//                        }
//
//                        Icon(
//                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
//                            contentDescription = null,
//                            tint = MaterialTheme.colorScheme.onSurfaceVariant
//                        )
//                    }
//                }
//            }
//        }

        // Section: Security & Biometrics
        item {
            Text(
                text = "SECURITY & PRIVACY",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            val context = LocalContext.current
            val authManager = remember { com.example.data.security.BiometricAuthManager.getInstance(context) }
            var isPinSet by remember { mutableStateOf(authManager.isPinSet()) }
            var isBioEnabled by remember { mutableStateOf(authManager.isBiometricEnabled) }
            var showPinDialog by remember { mutableStateOf(false) }

            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 26.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Защита PIN и биометрией",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isPinSet) "PIN-код установлен" else "PIN-код не установлен",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPinSet) IncomeEmerald else MaterialTheme.colorScheme.outline
                            )
                        }

                        Button(
                            onClick = {
                                tactile.onClick()
                                showPinDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = if (isPinSet) ButtonDefaults.outlinedButtonColors() else ButtonDefaults.buttonColors()
                        ) {
                            Text(if (isPinSet) strings.btnChange else strings.btnEnable, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (isPinSet && authManager.isBiometricAvailable) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Вход по отпечатку / Face ID",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = isBioEnabled,
                                onCheckedChange = { checked ->
                                    tactile.onToggle()
                                    authManager.setBiometricEnabled(checked)
                                    isBioEnabled = checked
                                }
                            )
                        }
                    }
                }
            }

            if (showPinDialog) {
                var pinInput by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showPinDialog = false },
                    title = { Text(if (isPinSet) "Новый PIN-код" else "Установите PIN-код (4 цифры)") },
                    text = {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinInput = it },
                            label = { Text("4 цифры") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (pinInput.length == 4) {
                                    authManager.setPin(pinInput)
                                    isPinSet = true
                                    showPinDialog = false
                                }
                            },
                            enabled = pinInput.length == 4
                        ) {
                            Text(strings.btnSave)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPinDialog = false }) {
                            Text(strings.btnCancel)
                        }
                    }
                )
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
                                val targetId = selectedTargetAccountId
                                    ?: state.statementTargetAccountId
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

        // Section: Smart Recategorization Card
        item {
            val otherCatIds = remember(state.categories) {
                state.categories.filter {
                    it.name.contains("Другое", ignoreCase = true) ||
                    it.name.contains("Other", ignoreCase = true) ||
                    it.name.contains("Басқа", ignoreCase = true) ||
                    it.name.contains("Прочее", ignoreCase = true) ||
                    it.id == 15L
                }.map { it.id }.toSet()
            }
            val unassignedCount = remember(state.transactions, otherCatIds) {
                state.transactions.count { tx ->
                    tx.subcategoryId == null || tx.categoryId in otherCatIds
                }
            }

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
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Умная перекатегоризация",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Без категории/подкатегории: $unassignedCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unassignedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Автоматически определяет категории и подкатегории для операций из 'Другое' и записей без подкатегории на основе локальной истории и ключевых слов.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            tactile.onClick()
                            onAutoRecategorize()
                        },
                        enabled = !state.isRecategorizing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_auto_recategorize_btn")
                    ) {
                        if (state.isRecategorizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.btnProcessing)
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (unassignedCount > 0) "${strings.btnRecategorize} ($unassignedCount)" else strings.btnRecategorizeAll
                            )
                        }
                    }
                }
            }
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
                            Text(strings.btnGeneratingCsv)
                        } else {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.btnExportCsv} (${state.transactions.size})",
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
                                Text(strings.btnSavingBackup)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.btnCreateBackup,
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
                                Text(strings.btnReadingBackup)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.btnRestoreBackup,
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
                                contentDescription = strings.btnDeleteAllData,
                                tint = ExpenseRose,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.btnDeleteAllData,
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
                            text = strings.btnDeleteAllData,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        // ── Subagent-owned settings slots (see presentation/settings/*) ──
        item { com.example.presentation.settings.PrivacySettingsSection(onNavigateTab = onNavigateTab) }
        item { com.example.presentation.settings.BankingSettingsSection(onNavigateTab = onNavigateTab) }
        item { com.example.presentation.settings.FinanceToolsSettingsSection(onNavigateTab = onNavigateTab) }
        item { com.example.presentation.settings.SystemIntegrationSettingsSection(onNavigateTab = onNavigateTab) }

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
