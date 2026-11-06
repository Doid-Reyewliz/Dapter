package app.dapter.finance.presentation.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.MiniBankDot
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.incomeColor
import java.io.ByteArrayInputStream
import java.io.InputStream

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
    onRestoreBackup: (android.content.Context, Uri, (Result<app.dapter.finance.domain.backup.BackupRestoreSummary>) -> Unit) -> Unit = { _, _, _ -> },
    onUpdateTimeCostSettings: (hourlyRate: Double, monthlyIncome: Double, workingHoursPerWeek: Int, enabled: Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateSmartRoundUpSettings: (enabled: Boolean, step: Int, targetGoalId: Long?) -> Unit = { _, _, _ -> },
    onTransferRoundUpToGoal: (targetGoalId: Long, sourceAccountId: Long) -> Unit = { _, _ -> },
    onAutoRecategorize: () -> Unit = {},
    onToggleNavLabels: (Boolean) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var showBackupOptionsDialog by remember { mutableStateOf(false) }
    var showFinancialToolsDialog by remember { mutableStateOf(false) }
    var selectedTargetAccountId by remember { mutableStateOf<Long?>(null) }
    var backupResultMsg by remember { mutableStateOf<String?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    val tactile = rememberTactileFeedback()
    val context = LocalContext.current

    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }

    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    val iconBoxBg = MaterialTheme.colorScheme.primaryContainer
    val iconTint = MaterialTheme.colorScheme.primary
    val softPillBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant

    val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }
    val categoryByName = remember(state.categories) { state.categories.associateBy { it.name.lowercase() } }

    val authManager = remember { app.dapter.finance.data.security.BiometricAuthManager.getInstance(context) }
    var isPinSet by remember { mutableStateOf(authManager.isPinSet()) }
    var isBioEnabled by remember { mutableStateOf(authManager.isBiometricEnabled) }
    var showPinDialog by remember { mutableStateOf(false) }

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
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
            .testTag("settings_screen"),
        contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Bar: Circular lavender back button (#EAE6FE) + "Preferences & Style" in Google Sans Flex bold
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        tactile.onClick()
                        onBack()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("settings_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                    text = "Preferences & Style",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = GoogleSansFlexFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 2. Profile Card: White rounded card (24.dp) with user avatar, verified badge, User Name, subtitle, and lavender pill "✎ Edit"
        item {
            SettingsWhiteCard(containerColor = cardBg) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clickable {
                                tactile.onClick()
                                onEditProfileClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(iconBoxBg)
                                .border(2.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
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
                                        .size(64.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                val initials = when (state.userProfile.avatarPreset) {
                                    "kz_monogram" -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "FB"
                                    "finance" -> "💼"
                                    "minimal" -> "⚡"
                                    "gold" -> "🌟"
                                    "diamond" -> "💎"
                                    "shield" -> "🛡️"
                                    else -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "FB"
                                }
                                Text(
                                    text = initials,
                                    style = if (initials.length <= 2 && initials.all { it.isLetter() }) {
                                        MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        androidx.compose.ui.text.TextStyle(fontSize = 26.sp)
                                    },
                                    color = iconTint
                                )
                            }
                        }

                        // Verified badge icon at bottom center of avatar
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 2.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userProfile.name.ifBlank { "Farabek" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = GoogleSansFlexFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.userProfile.photoUri != null) "Custom photo active" else "Custom profile active",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GoogleSansFlexFontFamily,
                                fontSize = 13.sp
                            ),
                            color = subtitleColor
                        )
                    }

                    Surface(
                        onClick = {
                            tactile.onClick()
                            onEditProfileClick()
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("edit_profile_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 3. Section: APP LANGUAGE
        item {
            SettingsSectionHeader(title = "APP LANGUAGE")
        }

        item {
            SettingsWhiteCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.Language,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Select Language",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Changes currency symbols & regional hints",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val languages = listOf(
                        Triple(AppLanguage.KAZAKH, "KZ", "Қазақша"),
                        Triple(AppLanguage.RUSSIAN, "RU", "Русский"),
                        Triple(AppLanguage.ENGLISH, "GB", "English")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        languages.forEach { (lang, code, label) ->
                            val isSelected = state.appLanguage == lang
                            val tag = when (lang) {
                                AppLanguage.KAZAKH -> "lang_kk"
                                AppLanguage.RUSSIAN -> "lang_ru"
                                AppLanguage.ENGLISH -> "lang_en"
                            }
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onSetAppLanguage(lang)
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else (if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag(tag)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else subtitleColor
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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

        // 4. Section: THEME & APPEARANCE
        item {
            SettingsSectionHeader(title = "THEME & APPEARANCE")
        }

        item {
            SettingsWhiteCard(
                containerColor = cardBg,
                modifier = Modifier.testTag("dark_mode_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // 1. Dynamic Colours row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.Palette,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dynamic Colours",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Harmonize lavender palette with accounts",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Switch(
                            checked = state.userProfile.useDynamicColor,
                            onCheckedChange = {
                                tactile.onToggle()
                                onToggleDynamicColor(it)
                            },
                            thumbContent = if (state.userProfile.useDynamicColor) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.testTag("adaptive_color_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = dividerColor
                    )

                    // 2. Appearance Mode row + 3-option pill segmented control
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.DarkMode,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Text(
                            text = "Appearance Mode",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GoogleSansFlexFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val themeOptions = listOf(
                        Triple("SYSTEM", "Auto", Icons.Default.Check),
                        Triple("LIGHT", "Light", Icons.Default.LightMode),
                        Triple("DARK", "Dark", Icons.Default.DarkMode)
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = softPillBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_button_group")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            themeOptions.forEach { (modeValue, label, iconVec) ->
                                val isSelected = state.userProfile.themeMode == modeValue ||
                                    (state.userProfile.themeMode.isBlank() && modeValue == "SYSTEM")
                                val itemTag = when (modeValue) {
                                    "SYSTEM" -> "theme_mode_system"
                                    "LIGHT" -> "theme_mode_light"
                                    else -> "theme_mode_dark"
                                }

                                Surface(
                                    onClick = {
                                        tactile.onClick()
                                        onSetThemeMode(modeValue)
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isSelected) (if (isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLowest) else Color.Transparent,
                                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag(itemTag)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else subtitleColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = GoogleSansFlexFontFamily,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 13.sp
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else subtitleColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = dividerColor
                    )

                    // 4. Navigation Bar Labels row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.AutoMirrored.Filled.Label,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Navigation Bar Labels",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Show text labels under navigation icons",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Switch(
                            checked = state.userProfile.showNavLabels,
                            onCheckedChange = {
                                tactile.onToggle()
                                onToggleNavLabels(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.testTag("show_nav_labels_switch")
                        )
                    }
                }
            }
        }

        // 5. Section: SPENDING TAGS & CATEGORIES with right badge "${state.categories.size} Active"
        item {
            SettingsSectionHeader(
                title = "SPENDING TAGS & CATEGORIES",
                rightBadgeText = "${state.categories.size} Active"
            )
        }

        item {
            SettingsWhiteCard(
                containerColor = cardBg,
                modifier = Modifier.testTag("settings_categories_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tactile.onClick()
                                onNavigateTab(NavTab.CATEGORIES)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.Category,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Manage Categories",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Edit tags, budget limits & icons",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Surface(
                            onClick = {
                                tactile.onClick()
                                onNavigateTab(NavTab.CATEGORIES)
                            },
                            shape = CircleShape,
                            color = softPillBg,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("settings_open_categories_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open Categories",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val previewCategories = state.categories.take(6)
                        previewCategories.forEachIndexed { idx, category ->
                            val catIcon = CategoryVisualRegistry.getIcon(category.iconName)
                            val isLavenderAccent = idx % 2 == 1
                            val chipBg = if (isLavenderAccent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val chipContentColor = if (isLavenderAccent) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }

                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onEditCategoryClick(category)
                                },
                                shape = RoundedCornerShape(50),
                                color = chipBg,
                                modifier = Modifier.testTag("settings_cat_${category.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = null,
                                        tint = chipContentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        ),
                                        color = chipContentColor
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit",
                                        tint = chipContentColor.copy(alpha = 0.65f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        // "+ New" pill chip calling onAddCategoryClick()
                        Surface(
                            onClick = {
                                tactile.onClick()
                                onAddCategoryClick()
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.testTag("settings_add_category_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Category",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = GoogleSansFlexFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Section: SECURITY & STORAGE
        item {
            SettingsSectionHeader(title = "SECURITY & STORAGE")
        }

        item {
            SettingsWhiteCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // 1. Biometric Unlock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tactile.onClick()
                                showPinDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.Fingerprint,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Biometric Unlock",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Require FaceID / TouchID on launch",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Switch(
                            checked = isBioEnabled || isPinSet,
                            onCheckedChange = { checked ->
                                tactile.onToggle()
                                if (checked && !isPinSet) {
                                    showPinDialog = true
                                } else if (!checked) {
                                    authManager.clearPin()
                                    isPinSet = false
                                    isBioEnabled = false
                                } else {
                                    authManager.setBiometricEnabled(true)
                                    isBioEnabled = true
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.testTag("biometric_unlock_switch")
                        )
                    }

                    if (isPinSet) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                tactile.onDelete()
                                authManager.clearPin()
                                isPinSet = false
                                isBioEnabled = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remove_pin_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Удалить PIN-код",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = dividerColor
                    )

                    // 2. Daily Vault Backup
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tactile.onClick()
                                showBackupOptionsDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.CloudDone,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Vault Backup",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Encrypted copy saved at 04:00 AM",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Surface(
                            onClick = {
                                tactile.onClick()
                                isBackingUp = true
                                onCreateBackup(context) { result ->
                                    isBackingUp = false
                                    result.onSuccess { path ->
                                        backupResultMsg = "Backup saved to Downloads:\n$path"
                                    }.onFailure { err ->
                                        backupResultMsg = "Backup error: ${err.localizedMessage ?: "Unknown error"}"
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("create_backup_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isBackingUp) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Text(
                                        text = "Auto",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Requirement 6: Existing Features preserved in same style - DATA & INTEGRATIONS
        item {
            SettingsSectionHeader(title = "DATA & INTEGRATIONS")
        }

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

            SettingsWhiteCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // 1. Bank Statements & Push Integration
                    SettingsActionRow(
                        icon = Icons.Default.AccountBalance,
                        title = "Bank Statements & Push",
                        subtitle = "Kaspi, Freedom, Halyk, Bereke PDF/CSV & Push",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        pillText = "Import",
                        testTag = "settings_pick_statement_btn",
                        onRowClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.BANKS)
                        },
                        onPillClick = {
                            tactile.onClick()
                            filePickerLauncher.launch("*/*")
                        }
                    )

                    // Inline Statement Parse Results if user picked a statement file
                    if (state.statementParseResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = softPillBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                val detectedBank = state.statementDetectedBankName ?: "Bank Statement"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PARSED (${state.statementParseResults.size})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = detectedBank,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = subtitleColor
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                val displayedItems = state.statementParseResults.take(4)
                                displayedItems.forEach { item ->
                                    val matchedCat = (item.suggestedCategoryId?.let { categoryById[it] })
                                        ?: (item.categorySuggestion?.let { categoryByName[it.lowercase()] })
                                    val catColor = CategoryVisualRegistry.getColor(matchedCat?.colorHex)
                                    val catName = item.categorySuggestion ?: matchedCat?.name ?: "Other"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.date}: ${item.merchant}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = catName,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = catColor
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatKzt(item.amount),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (item.type == TransactionType.INCOME) MaterialTheme.incomeColor else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                val targetId = selectedTargetAccountId
                                    ?: state.statementTargetAccountId
                                    ?: state.accounts.firstOrNull()?.id
                                    ?: 1L

                                if (state.accounts.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        state.accounts.forEach { acc ->
                                            FilterChip(
                                                selected = acc.id == targetId,
                                                onClick = {
                                                    selectedTargetAccountId = acc.id
                                                    tactile.onClick()
                                                },
                                                label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            tactile.onToggle()
                                            onClearParsedResults()
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Clear")
                                    }
                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onImportParsedTransactions(targetId)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("settings_import_confirm_btn")
                                    ) {
                                        Text("Import ${state.statementParseResults.size}")
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = dividerColor)

                    // 2. Smart Parser Rules & Auto-Recategorize
                    SettingsActionRow(
                        icon = Icons.Default.Rule,
                        title = "Smart Parser Rules",
                        subtitle = if (unassignedCount > 0) "$unassignedCount uncategorized transactions" else "Custom regex & merchant auto-tagging",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        pillText = if (state.isRecategorizing) "..." else "Rules",
                        testTag = "settings_auto_recategorize_btn",
                        onRowClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.PARSER_RULES)
                        },
                        onPillClick = {
                            tactile.onClick()
                            onAutoRecategorize()
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = dividerColor)

                    // 3. Receipt Scanner
                    SettingsNavigationRow(
                        icon = Icons.Default.DocumentScanner,
                        title = "Receipt Scanner",
                        subtitle = "Scan paper receipts & extract line items",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        softPillBg = softPillBg,
                        testTag = "settings_receipt_scanner_btn",
                        onClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.RECEIPT_SCANNER)
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = dividerColor)

                    // 4. Debts & Loans
                    SettingsNavigationRow(
                        icon = Icons.Default.Handshake,
                        title = "Debts & Loans",
                        subtitle = "Track money lent, borrowed & split bills",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        softPillBg = softPillBg,
                        testTag = "settings_debts_btn",
                        onClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.DEBTS)
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = dividerColor)

                    // 5. Export to CSV & Restore Backup
                    SettingsActionRow(
                        icon = Icons.Default.FileDownload,
                        title = "Export CSV & Restore Backup",
                        subtitle = "${state.transactions.size} transactions ready for export",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        pillText = if (state.isExportingCsv) "..." else "CSV",
                        testTag = "settings_export_csv_btn",
                        onRowClick = {
                            tactile.onClick()
                            backupPickerLauncher.launch("*/*")
                        },
                        onPillClick = {
                            tactile.onSuccess()
                            onExportTransactionsToCsv(context)
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = dividerColor)

                    // 6. Financial Tools (Time-Cost Lens & Smart Round-Up)
                    SettingsActionRow(
                        icon = Icons.Default.Savings,
                        title = "Financial Tools",
                        subtitle = "Time-Cost Lens & Smart Round-Up (${state.userProfile.virtualRoundUpSaved.toInt()} ₸)",
                        iconBoxBg = iconBoxBg,
                        iconTint = iconTint,
                        subtitleColor = subtitleColor,
                        pillText = if (state.userProfile.enableTimeCostLens || state.userProfile.enableSmartRoundUp) "Active" else "Setup",
                        testTag = "settings_financial_tools_btn",
                        onRowClick = {
                            tactile.onClick()
                            showFinancialToolsDialog = true
                        },
                        onPillClick = {
                            tactile.onClick()
                            showFinancialToolsDialog = true
                        }
                    )
                }
            }
        }

        // 8. Section: DATA MANAGEMENT (Restore Demo Data & Delete All Data)
        item {
            SettingsSectionHeader(title = "DATA MANAGEMENT")
        }

        item {
            SettingsWhiteCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {

                    // Delete All Data
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tactile.onClick()
                                showDeleteConfirmationDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBox(
                            icon = Icons.Default.DeleteForever,
                            backgroundColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            iconTint = MaterialTheme.colorScheme.error
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Delete All Data",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Permanently wipe all offline accounts & history",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontSize = 12.sp
                                ),
                                color = subtitleColor
                            )
                        }

                        Surface(
                            onClick = {
                                tactile.onClick()
                                showDeleteConfirmationDialog = true
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.testTag("delete_all_data_btn")
                        ) {
                            Text(
                                text = "Wipe",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Subagent-owned settings slots (preserved for compatibility)
        item { app.dapter.finance.presentation.settings.PrivacySettingsSection(onNavigateTab = onNavigateTab) }
        item { app.dapter.finance.presentation.settings.BankingSettingsSection(onNavigateTab = onNavigateTab) }
        item { app.dapter.finance.presentation.settings.FinanceToolsSettingsSection(onNavigateTab = onNavigateTab) }
        item { app.dapter.finance.presentation.settings.SystemIntegrationSettingsSection(onNavigateTab = onNavigateTab) }
    }

    // PIN Dialog for Biometric Unlock
    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isPinSet) "Change PIN Code" else "Set 4-Digit PIN Code") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinInput = it },
                    label = { Text("4 digits") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.length == 4) {
                            authManager.setPin(pinInput)
                            authManager.setBiometricEnabled(true)
                            isPinSet = true
                            isBioEnabled = true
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

    // Backup Options Dialog (Create or Restore Backup)
    if (showBackupOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showBackupOptionsDialog = false },
            title = {
                Text(
                    text = "Daily Vault Backup",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Create an encrypted backup archive in your Downloads folder or restore from a previous backup file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = subtitleColor
                    )
                    Button(
                        onClick = {
                            showBackupOptionsDialog = false
                            isBackingUp = true
                            onCreateBackup(context) { result ->
                                isBackingUp = false
                                result.onSuccess { path ->
                                    backupResultMsg = "Backup saved to Downloads:\n$path"
                                }.onFailure { err ->
                                    backupResultMsg = "Backup error: ${err.localizedMessage ?: "Unknown error"}"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnCreateBackup)
                    }
                    OutlinedButton(
                        onClick = {
                            showBackupOptionsDialog = false
                            backupPickerLauncher.launch("*/*")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_backup_btn")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnRestoreBackup)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupOptionsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Financial Tools Dialog (Time-Cost Lens & Smart Round-Up)
    if (showFinancialToolsDialog) {
        var monthlyIncomeInput by remember(state.userProfile.monthlyIncome) {
            mutableStateOf(if (state.userProfile.monthlyIncome > 0) state.userProfile.monthlyIncome.toInt().toString() else "")
        }
        var hoursInput by remember(state.userProfile.workingHoursPerWeek) {
            mutableStateOf(state.userProfile.workingHoursPerWeek.toString())
        }

        AlertDialog(
            onDismissRequest = { showFinancialToolsDialog = false },
            title = {
                Text(
                    text = "Financial Tools",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Time-Cost Lens", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Display prices in working hours", style = MaterialTheme.typography.bodySmall, color = subtitleColor)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = monthlyIncomeInput,
                                onValueChange = {
                                    monthlyIncomeInput = it
                                    val income = it.toDoubleOrNull() ?: 0.0
                                    val hours = hoursInput.toIntOrNull() ?: 40
                                    onUpdateTimeCostSettings(0.0, income, hours, true)
                                },
                                label = { Text("Monthly (₸)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = hoursInput,
                                onValueChange = {
                                    hoursInput = it
                                    val hours = it.toIntOrNull() ?: 40
                                    val income = monthlyIncomeInput.toDoubleOrNull() ?: 0.0
                                    onUpdateTimeCostSettings(0.0, income, hours, true)
                                },
                                label = { Text("Hrs/wk") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Round-Up", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Saved spare change: ${state.userProfile.virtualRoundUpSaved.toInt()} ₸", style = MaterialTheme.typography.bodySmall, color = subtitleColor)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(100, 500, 1000).forEach { step ->
                                FilterChip(
                                    selected = state.userProfile.roundUpStep == step,
                                    onClick = {
                                        onUpdateSmartRoundUpSettings(true, step, state.userProfile.roundUpTargetGoalId)
                                    },
                                    label = { Text("$step ₸") }
                                )
                            }
                        }

                        val primaryGoal = state.goals.firstOrNull { it.id == state.userProfile.roundUpTargetGoalId }
                            ?: state.goals.firstOrNull { !it.isCompleted }
                        val primaryAccount = state.accounts.firstOrNull()
                        if (primaryGoal != null && primaryAccount != null && state.userProfile.virtualRoundUpSaved > 0) {
                            Button(
                                onClick = {
                                    onTransferRoundUpToGoal(primaryGoal.id, primaryAccount.id)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.btnTransferToGoal(primaryGoal.title.take(12)))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFinancialToolsDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    // Two-stage Confirmation Dialog for Delete All Data
    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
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
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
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
                    text = "Vault Backup",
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
private fun SettingsSectionHeader(
    title: String,
    rightBadgeText: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = GoogleSansFlexFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.1.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (rightBadgeText != null) {
            Text(
                text = rightBadgeText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SettingsWhiteCard(
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            ),
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        content = content
    )
}

@Composable
private fun LavenderIconBox(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBoxBg: Color,
    iconTint: Color,
    subtitleColor: Color,
    pillText: String,
    testTag: String,
    onRowClick: () -> Unit,
    onPillClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBox(
            icon = icon,
            backgroundColor = iconBoxBg,
            iconTint = iconTint
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontSize = 12.sp
                ),
                color = subtitleColor
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            onClick = onPillClick,
            shape = RoundedCornerShape(50),
            color = iconBoxBg,
            modifier = Modifier.testTag(testTag)
        ) {
            Text(
                text = pillText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = iconTint,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBoxBg: Color,
    iconTint: Color,
    subtitleColor: Color,
    softPillBg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBox(
            icon = icon,
            backgroundColor = iconBoxBg,
            iconTint = iconTint
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontSize = 12.sp
                ),
                color = subtitleColor
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = softPillBg,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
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
