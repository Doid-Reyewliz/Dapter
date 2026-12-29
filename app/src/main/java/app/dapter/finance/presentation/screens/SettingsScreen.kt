package app.dapter.finance.presentation.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import app.dapter.finance.core.ai.runtime.CloudGoogleAiModel
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.core.ai.runtime.LocalModelState
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.AiMascotType
import app.dapter.finance.presentation.components.LocalAiModelCatalogSheet
import app.dapter.finance.presentation.components.localModelShortStatus
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.DapyAiMascot
import app.dapter.finance.presentation.components.DapyMascotMood
import app.dapter.finance.presentation.components.rememberAiMascotChatTheme
import app.dapter.finance.presentation.components.ExpressiveAlertDialog
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.launch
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
    onRestoreBackupWithPassword: ((android.content.Context, Uri, String?, (Result<app.dapter.finance.domain.backup.BackupRestoreSummary>) -> Unit) -> Unit)? = null,
    onUpdateTimeCostSettings: (hourlyRate: Double, monthlyIncome: Double, workingHoursPerWeek: Int, enabled: Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateSmartRoundUpSettings: (enabled: Boolean, step: Int, targetGoalId: Long?) -> Unit = { _, _, _ -> },
    onTransferRoundUpToGoal: (targetGoalId: Long, sourceAccountId: Long) -> Unit = { _, _ -> },
    onAutoRecategorize: () -> Unit = {},
    onToggleNavLabels: (Boolean) -> Unit = {},
    onSetAiMascot: (String) -> Unit = {},
    onSetAiEngineMode: (String) -> Unit = {},
    onSetCloudAiModel: (String) -> Unit = {},
    onSetAiEnableThinking: (Boolean) -> Unit = {},
    onSetGoogleHydrogenApiKey: (String) -> Unit = {},
    onSetDeveloperMcpEnabled: (Boolean) -> Unit = {},
    onSetAirGappedMode: (Boolean) -> Unit = {},
    onSetHideWidgetAmounts: (Boolean) -> Unit = {},
    hydrogenClient: GoogleHydrogenClient? = null,
    localModelManager: LocalAiModelManager? = null,
    localLlmService: LiteRtLmServiceImpl? = null,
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
    val settingsScope = rememberCoroutineScope()
    val deps = app.dapter.finance.presentation.di.LocalAppScreenDependencies.current
    val resolvedHydrogenClient = remember(hydrogenClient, deps.hydrogenClient, state.userProfile.airGappedMode) {
        hydrogenClient ?: deps.hydrogenClient ?: GoogleHydrogenClient(
            isAirGappedProvider = { state.userProfile.airGappedMode }
        )
    }
    val resolvedLocalModelManager = localModelManager ?: deps.localModelManager
    val resolvedLocalLlmService = localLlmService ?: deps.localLlmService
    val fallbackModelState = remember { kotlinx.coroutines.flow.MutableStateFlow<LocalModelState>(LocalModelState.NotInstalled) }
    val localModelState by (resolvedLocalModelManager?.state ?: fallbackModelState).collectAsState()
    var showLocalModelCatalog by remember { mutableStateOf(false) }
    val settingsModelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && resolvedLocalModelManager != null) {
            settingsScope.launch {
                val suggestedName = uri.lastPathSegment?.substringAfterLast('/')
                resolvedLocalModelManager.importModelFromUri(uri, suggestedName, llmService = resolvedLocalLlmService)
            }
        }
    }
    var hydrogenKeyDraft by remember { mutableStateOf(state.userProfile.googleHydrogenApiKey) }
    var hydrogenKeyVisible by remember { mutableStateOf(false) }
    var isTestingHydrogen by remember { mutableStateOf(false) }
    var hydrogenTestStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var autoBackupConfig by remember {
        mutableStateOf(app.dapter.finance.data.worker.EncryptedBackupWorker.loadConfig(context))
    }
    var hasBackupPassphrase by remember {
        mutableStateOf(app.dapter.finance.data.worker.AutoBackupKeyManager.hasUserPassword(context))
    }
    var pendingEncryptedRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePasswordError by remember { mutableStateOf<String?>(null) }
    var versionTapCount by remember { mutableStateOf(0) }
    var devUnlockBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.userProfile.googleHydrogenApiKey) {
        if (hydrogenKeyDraft != state.userProfile.googleHydrogenApiKey) {
            hydrogenKeyDraft = state.userProfile.googleHydrogenApiKey
        }
    }

    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }

    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    val iconBoxBg = MaterialTheme.colorScheme.primaryContainer
    val iconTint = MaterialTheme.colorScheme.onPrimaryContainer
    val softPillBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant

    val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }
    val categoryByName = remember(state.categories) { state.categories.associateBy { it.name.lowercase() } }

    val authManager = remember { app.dapter.finance.data.security.BiometricAuthManager.getInstance(context) }
    var isPinSet by remember { mutableStateOf(authManager.isPinSet()) }
    var isBioEnabled by remember { mutableStateOf(authManager.isBiometricEnabled) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showRemovePinVerifyDialog by remember { mutableStateOf(false) }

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

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val updated = autoBackupConfig.copy(folderUri = treeUri.toString())
            autoBackupConfig = updated
            app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
        }
    }

    val formatRestoreSuccess: (app.dapter.finance.domain.backup.BackupRestoreSummary) -> String = { summary ->
        buildString {
            append(
                when (strings.language) {
                    AppLanguage.KAZAKH -> "Деректер сәтті қалпына келтірілді!\n"
                    AppLanguage.RUSSIAN -> "Данные успешно восстановлены!\n"
                    AppLanguage.ENGLISH -> "Data restored successfully!\n"
                }
            )
            append("• ${strings.accountsAndCards}: ${summary.accountsRestored}\n")
            append("• ${strings.navTransactions}: ${summary.transactionsRestored}\n")
            append("• ${strings.navCategories}: ${summary.categoriesRestored}\n")
            append("• ${strings.navBudgets}: ${summary.budgetsRestored}\n")
            append("• ${strings.goalsWidgetTitle}: ${summary.goalsRestored}")
            if (summary.recurringRulesRestored > 0) append("\n• Подписки/регулярные: ${summary.recurringRulesRestored}")
            if (summary.debtsRestored > 0) append("\n• Долги: ${summary.debtsRestored}")
            if (summary.p2pRulesRestored > 0) append("\n• P2P-правила: ${summary.p2pRulesRestored}")
        }
    }

    val backupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isRestoring = true
            val handleRestoreResult: (Result<app.dapter.finance.domain.backup.BackupRestoreSummary>) -> Unit = { result ->
                isRestoring = false
                result.onSuccess { summary ->
                    pendingEncryptedRestoreUri = null
                    restorePasswordError = null
                    backupResultMsg = formatRestoreSuccess(summary)
                }.onFailure { err ->
                    if (err is app.dapter.finance.domain.backup.EncryptedBackupPasswordException) {
                        pendingEncryptedRestoreUri = uri
                        restorePasswordError = null
                    } else {
                        backupResultMsg = "Ошибка восстановления: ${err.localizedMessage ?: "Неизвестная ошибка"}"
                    }
                }
            }
            if (onRestoreBackupWithPassword != null) {
                onRestoreBackupWithPassword(context, uri, null, handleRestoreResult)
            } else {
                onRestoreBackup(context, uri, handleRestoreResult)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Pinned Top Bar: M3 Expressive back button + "Preferences & Style"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = {
                    tactile.onClick()
                    onBack()
                },
                shape = DapterShapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .size(48.dp)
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
                text = when (strings.language) {
                    AppLanguage.KAZAKH -> "Баптаулар және Стиль"
                    AppLanguage.RUSSIAN -> "Настройки и Стиль"
                    AppLanguage.ENGLISH -> "Preferences & Style"
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 2. Profile Card: Tonal card with user avatar, verified badge, User Name, subtitle, and "Edit" pill
        item {
            SettingsTonalCard(containerColor = cardBg) {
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
                                        .crossfade(ExpressiveMotionTokens.areSystemAnimatorsEnabled())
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
                                        MaterialTheme.typography.titleLargeEmphasized
                                    } else {
                                        MaterialTheme.typography.headlineSmallEmphasized
                                    },
                                    color = iconTint
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userProfile.name.ifBlank { "Farabek" },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.userProfile.photoUri != null) {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Жеке фото белсенді"
                                    AppLanguage.RUSSIAN -> "Своё фото активно"
                                    AppLanguage.ENGLISH -> "Custom photo active"
                                }
                            } else {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Жеке профиль белсенді"
                                    AppLanguage.RUSSIAN -> "Личный профиль активен"
                                    AppLanguage.ENGLISH -> "Custom profile active"
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            tactile.onClick()
                            onEditProfileClick()
                        },
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("edit_profile_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Өңдеу"
                                    AppLanguage.RUSSIAN -> "Изм."
                                    AppLanguage.ENGLISH -> "Edit"
                                },
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 7. DATA & INTEGRATIONS
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "НЕГІЗГІ ЖӘНЕ БАНКТЕР"
                    AppLanguage.RUSSIAN -> "ОСНОВНОЕ И БАНКИ"
                    AppLanguage.ENGLISH -> "CORE FINANCES & BANKS"
                }
            )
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

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Bank Statements & Push Integration
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(0, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        SettingsActionRow(
                            icon = Icons.Default.AccountBalance,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "Банк үзінділері және Push"
                                AppLanguage.RUSSIAN -> "Банковские выписки и Push"
                                AppLanguage.ENGLISH -> "Bank Statements & Push"
                            },
                            subtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Kaspi, Freedom, Halyk, Bereke PDF/CSV және Push"
                                AppLanguage.RUSSIAN -> "Kaspi, Freedom, Halyk, Bereke PDF/CSV и Push"
                                AppLanguage.ENGLISH -> "Kaspi, Freedom, Halyk, Bereke PDF/CSV & Push"
                            },
                            iconBoxBg = iconBoxBg,
                            iconTint = iconTint,
                            subtitleColor = subtitleColor,
                            pillText = when (strings.language) {
                                AppLanguage.KAZAKH -> "Импорт"
                                AppLanguage.RUSSIAN -> "Импорт"
                                AppLanguage.ENGLISH -> "Import"
                            },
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
                                shape = CardShape,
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
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = detectedBank,
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = subtitleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                                    style = MaterialTheme.typography.bodySmallEmphasized,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(catColor)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = catName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = subtitleColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatKzt(item.amount),
                                                style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                                color = if (item.type == TransactionType.INCOME) MaterialTheme.incomeColor else MaterialTheme.expenseColor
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
                                                    leadingIcon = {
                                                        BankBrandLogo(
                                                            bankBrand = acc.bankBrand,
                                                            size = 18.dp
                                                        )
                                                    },
                                                    label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                                    shape = ChipShape,
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                tactile.onToggle()
                                                onClearParsedResults()
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Text("Clear")
                                        }
                                        Button(
                                            onClick = {
                                                tactile.onSuccess()
                                                onImportParsedTransactions(targetId)
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("settings_import_confirm_btn")
                                        ) {
                                            Text(
                                                text = "Import ${state.statementParseResults.size}",
                                                style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Smart Parser Rules & Auto-Recategorize
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(1, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SettingsActionRow(
                            icon = Icons.Default.Rule,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "Парсинг ережелері"
                                AppLanguage.RUSSIAN -> "Правила парсинга"
                                AppLanguage.ENGLISH -> "Smart Parser Rules"
                            },
                            subtitle = if (unassignedCount > 0) {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Санатсыз $unassignedCount операция бар"
                                    AppLanguage.RUSSIAN -> "$unassignedCount операций без категории"
                                    AppLanguage.ENGLISH -> "$unassignedCount uncategorized transactions"
                                }
                            } else {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Regex үлгілері және авто-санаттау"
                                    AppLanguage.RUSSIAN -> "Шаблоны уведомлений и авто-разбор"
                                    AppLanguage.ENGLISH -> "Custom templates & merchant auto-tagging"
                                }
                            },
                            iconBoxBg = iconBoxBg,
                            iconTint = iconTint,
                            subtitleColor = subtitleColor,
                            pillText = if (state.isRecategorizing) "..." else when (strings.language) {
                                AppLanguage.KAZAKH -> "Санаттау"
                                AppLanguage.RUSSIAN -> "Разбор"
                                AppLanguage.ENGLISH -> "Auto-tag"
                            },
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
                    }
                }

                // 3. Receipt Scanner
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(2, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SettingsNavigationRow(
                            icon = Icons.Default.DocumentScanner,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "Чек сканері"
                                AppLanguage.RUSSIAN -> "Сканер чеков"
                                AppLanguage.ENGLISH -> "Receipt Scanner"
                            },
                            subtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Қағаз чектер мен ОФД QR-кодтарды тану"
                                AppLanguage.RUSSIAN -> "Распознавание чеков и ОФД QR-кодов"
                                AppLanguage.ENGLISH -> "Scan paper receipts & OFD QR codes"
                            },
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
                    }
                }

                // 4. Debts & Loans
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(3, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SettingsNavigationRow(
                            icon = Icons.Default.Handshake,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "Қарыздар мен берешектер"
                                AppLanguage.RUSSIAN -> "Долги и займы"
                                AppLanguage.ENGLISH -> "Debts & Loans"
                            },
                            subtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Берілген, алынған қарыздар және ортақ есеп"
                                AppLanguage.RUSSIAN -> "Учёт выданных, взятых займов и сплитов"
                                AppLanguage.ENGLISH -> "Track money lent, borrowed & split bills"
                            },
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
                    }
                }

                // 6. Financial Tools (Time-Cost Lens & Smart Round-Up)
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(4, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SettingsActionRow(
                            icon = Icons.Default.Savings,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "Қаржы құралдары"
                                AppLanguage.RUSSIAN -> "Финансовые инструменты"
                                AppLanguage.ENGLISH -> "Financial Tools"
                            },
                            subtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Уақыт құны және Smart Round-Up (${state.userProfile.virtualRoundUpSaved.toInt()} ₸)"
                                AppLanguage.RUSSIAN -> "Цена во времени и Smart Round-Up (${state.userProfile.virtualRoundUpSaved.toInt()} ₸)"
                                AppLanguage.ENGLISH -> "Time-Cost Lens & Smart Round-Up (${state.userProfile.virtualRoundUpSaved.toInt()} ₸)"
                            },
                            iconBoxBg = iconBoxBg,
                            iconTint = iconTint,
                            subtitleColor = subtitleColor,
                            pillText = if (state.userProfile.enableTimeCostLens || state.userProfile.enableSmartRoundUp) {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Белсенді"
                                    AppLanguage.RUSSIAN -> "Активно"
                                    AppLanguage.ENGLISH -> "Active"
                                }
                            } else {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Баптау"
                                    AppLanguage.RUSSIAN -> "Настроить"
                                    AppLanguage.ENGLISH -> "Setup"
                                }
                            },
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
        }

        // 5. Section: SPENDING TAGS & CATEGORIES with right badge "${state.categories.size} Active"
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "САНАТТАР МЕН ТЕГТЕР"
                    AppLanguage.RUSSIAN -> "КАТЕГОРИИ И ТЕГИ"
                    AppLanguage.ENGLISH -> "SPENDING TAGS & CATEGORIES"
                },
                rightBadgeText = when (strings.language) {
                    AppLanguage.KAZAKH -> "${state.categories.size} белсенді"
                    AppLanguage.RUSSIAN -> "${state.categories.size} актив."
                    AppLanguage.ENGLISH -> "${state.categories.size} Active"
                }
            )
        }

        item {
            SettingsTonalCard(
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
                            .heightIn(min = 48.dp)
                            .clickable {
                                tactile.onClick()
                                onNavigateTab(NavTab.CATEGORIES)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.Category,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Санаттарды басқару"
                                    AppLanguage.RUSSIAN -> "Управление категориями"
                                    AppLanguage.ENGLISH -> "Manage Categories"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Тегтер, лимиттер және белгішелер"
                                    AppLanguage.RUSSIAN -> "Теги, лимиты и иконки"
                                    AppLanguage.ENGLISH -> "Edit tags, budget limits & icons"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                tactile.onClick()
                                onNavigateTab(NavTab.CATEGORIES)
                            },
                            shape = DapterShapes.large,
                            color = softPillBg,
                            modifier = Modifier
                                .size(48.dp)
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
                        val baseChipSurface = MaterialTheme.colorScheme.surfaceContainerHigh
                        previewCategories.forEach { category ->
                            val catIcon = CategoryVisualRegistry.getIcon(category.iconName)
                            val catColor = CategoryVisualRegistry.getColor(category.colorHex)
                            val chipBg = CategoryVisualRegistry.getContainerColor(catColor, baseChipSurface, isDark)
                            val chipTextColor = MaterialTheme.colorScheme.onSurface

                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onEditCategoryClick(category)
                                },
                                shape = PillShape,
                                color = chipBg,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("settings_cat_${category.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = strings.localizeCategory(category.name),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = chipTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("settings_add_category_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Жаңа"
                                        AppLanguage.RUSSIAN -> "Новая"
                                        AppLanguage.ENGLISH -> "New"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Section: SECURITY & STORAGE
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "ҚАУІПСІЗДІК ЖӘНЕ КӨШІРМЕ"
                    AppLanguage.RUSSIAN -> "БЕЗОПАСНОСТЬ И БЭКАПЫ"
                    AppLanguage.ENGLISH -> "SECURITY & BACKUPS"
                }
            )
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Biometric Unlock
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(0, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    tactile.onClick()
                                    showPinDialog = true
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsIconBox(
                                icon = Icons.Default.Fingerprint,
                                backgroundColor = iconBoxBg,
                                iconTint = iconTint
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Биометриялық құлып"
                                        AppLanguage.RUSSIAN -> "Биометрический вход"
                                        AppLanguage.ENGLISH -> "Biometric Unlock"
                                    },
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Кіргенде саусақ ізі немесе PIN сұрау"
                                        AppLanguage.RUSSIAN -> "Отпечаток пальца или PIN при входе"
                                        AppLanguage.ENGLISH -> "Require fingerprint or PIN on launch"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            AccessibleSettingsSwitch(
                                checked = isBioEnabled || isPinSet,
                                onCheckedChange = { checked ->
                                    tactile.onToggle()
                                    if (checked && !isPinSet) {
                                        showPinDialog = true
                                    } else if (!checked) {
                                        // Require current PIN or biometric verification before disabling app lock
                                        showRemovePinVerifyDialog = true
                                    } else {
                                        authManager.setBiometricEnabled(true)
                                        isBioEnabled = true
                                    }
                                },
                                modifier = Modifier.testTag("biometric_unlock_switch")
                            )
                        }

                        if (isPinSet) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    tactile.onDelete()
                                    showRemovePinVerifyDialog = true
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "PIN-кодты өшіру"
                                        AppLanguage.RUSSIAN -> "Удалить PIN-код"
                                        AppLanguage.ENGLISH -> "Remove PIN"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Daily Vault Backup
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(1, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                            .heightIn(min = 48.dp)
                            .clickable {
                                tactile.onClick()
                                showBackupOptionsDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.CloudDone,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Авто-резервтік көшірме"
                                    AppLanguage.RUSSIAN -> "Авто-бэкап"
                                    AppLanguage.ENGLISH -> "Auto-Backup"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val freqSummary = if (!autoBackupConfig.enabled) {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Өшірулі • қолмен баптау"
                                    AppLanguage.RUSSIAN -> "Выключен • настройка расписания"
                                    AppLanguage.ENGLISH -> "Disabled • tap to configure"
                                }
                            } else {
                                val intervalLabel = when (autoBackupConfig.intervalHours) {
                                    72L -> when (strings.language) {
                                        AppLanguage.KAZAKH -> "Әр 3 күнде"
                                        AppLanguage.RUSSIAN -> "Раз в 3 дня"
                                        AppLanguage.ENGLISH -> "Every 3 days"
                                    }
                                    168L -> when (strings.language) {
                                        AppLanguage.KAZAKH -> "Апта сайын"
                                        AppLanguage.RUSSIAN -> "Раз в неделю"
                                        AppLanguage.ENGLISH -> "Weekly"
                                    }
                                    else -> when (strings.language) {
                                        AppLanguage.KAZAKH -> "Күн сайын"
                                        AppLanguage.RUSSIAN -> "Ежедневно"
                                        AppLanguage.ENGLISH -> "Daily"
                                    }
                                }
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "$intervalLabel • ${autoBackupConfig.maxCopies} көшірме"
                                    AppLanguage.RUSSIAN -> "$intervalLabel • до ${autoBackupConfig.maxCopies} копий"
                                    AppLanguage.ENGLISH -> "$intervalLabel • up to ${autoBackupConfig.maxCopies} copies"
                                }
                            }
                            Text(
                                text = freqSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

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
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("create_backup_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isBackingUp) {
                                    app.dapter.finance.presentation.components.M3MiniLoadingIndicator(
                                        dotSize = 4.dp,
                                        dotColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Көшірме"
                                            AppLanguage.RUSSIAN -> "Бэкап"
                                            AppLanguage.ENGLISH -> "Backup"
                                        },
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Air-Gapped Mode (100% Offline Network Kill-Switch)
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(2, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.Lock,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Автономды режим (Air-Gapped)"
                                    AppLanguage.RUSSIAN -> "Автономный режим (Air-Gapped)"
                                    AppLanguage.ENGLISH -> "Air-Gapped Mode (100% Offline)"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Валюта курстары мен бұлттық ЖИ-ге желілік сұраныстарды толық бұғаттайды"
                                    AppLanguage.RUSSIAN -> "Блокирует любые сетевые запросы (курсы валют и облачный ИИ)"
                                    AppLanguage.ENGLISH -> "Blocks all outgoing network calls (currency API and cloud AI)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AccessibleSettingsSwitch(
                            checked = state.userProfile.airGappedMode,
                            onCheckedChange = { checked ->
                                tactile.onToggle()
                                onSetAirGappedMode(checked)
                            },
                            modifier = Modifier.testTag("air_gapped_mode_switch")
                        )
                    }
                }

                // 4. Widget Privacy Masking
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(3, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.VisibilityOff,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Виджеттердегі соманы жасыру"
                                    AppLanguage.RUSSIAN -> "Скрыть суммы на виджетах"
                                    AppLanguage.ENGLISH -> "Hide Widget Amounts"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Басты экран виджеттерінде сандар орнына •••• ₸ көрсету"
                                    AppLanguage.RUSSIAN -> "Показывать •••• ₸ вместо остатка на виджетах рабочего стола"
                                    AppLanguage.ENGLISH -> "Mask balances with •••• ₸ on home-screen widgets"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AccessibleSettingsSwitch(
                            checked = state.userProfile.hideWidgetAmounts,
                            onCheckedChange = { checked ->
                                tactile.onToggle()
                                onSetHideWidgetAmounts(checked)
                            },
                            modifier = Modifier.testTag("hide_widget_amounts_switch")
                        )
                    }
                }
                // 5. Export to CSV & Restore Backup
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(4, 5), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SettingsActionRow(
                            icon = Icons.Default.FileDownload,
                            title = when (strings.language) {
                                AppLanguage.KAZAKH -> "CSV экспорт және резервтік көшірме"
                                AppLanguage.RUSSIAN -> "Экспорт CSV и резервные копии"
                                AppLanguage.ENGLISH -> "Export CSV & Backup Options"
                            },
                            subtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Экспорттауға дайын: ${state.transactions.size} операция • қалпына келтіру үшін басыңыз"
                                AppLanguage.RUSSIAN -> "Готово к экспорту: ${state.transactions.size} операций • нажмите для бэкапа/восстановления"
                                AppLanguage.ENGLISH -> "${state.transactions.size} transactions ready • tap for backup & restore"
                            },
                            iconBoxBg = iconBoxBg,
                            iconTint = iconTint,
                            subtitleColor = subtitleColor,
                            pillText = if (state.isExportingCsv) "..." else "CSV",
                            testTag = "settings_export_csv_btn",
                            onRowClick = {
                                tactile.onClick()
                                showBackupOptionsDialog = true
                            },
                            onPillClick = {
                                tactile.onSuccess()
                                onExportTransactionsToCsv(context)
                            }
                        )
                    }
                }

            }
        }

        // 3b. Section: AI ASSISTANT (Engine Mode + Mascot)
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "ЖИ-КӨМЕКШІ"
                    AppLanguage.RUSSIAN -> "ИИ-АССИСТЕНТ"
                    AppLanguage.ENGLISH -> "AI ASSISTANT"
                }
            )
        }

        item {
            val selectedEngine = state.userProfile.aiEngineMode.ifBlank { "LOCAL" }
            val isHydrogenSelected = selectedEngine == "CLOUD_HYDROGEN"
            val selectedCloudModel = CloudGoogleAiModel.fromKey(state.userProfile.cloudAiModel)
            val hasSavedKey = state.userProfile.googleHydrogenApiKey.isNotBlank()
            val selectedMascot = AiMascotType.fromKey(state.userProfile.aiMascot)
            val aiSectionRowCount = if (isHydrogenSelected) 2 else 4
            val segmentedColors = ListItemDefaults.segmentedColors(
                containerColor = cardBg,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                // 1. AI Engine Switcher: Local vs Online Google Hydrogen
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = aiSectionRowCount),
                    colors = segmentedColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_engine_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsIconBox(
                                icon = if (isHydrogenSelected) Icons.Default.CloudDone else Icons.Default.Memory,
                                backgroundColor = iconBoxBg,
                                iconTint = iconTint
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "ЖИ режимі"
                                        AppLanguage.RUSSIAN -> "Режим ИИ"
                                        AppLanguage.ENGLISH -> "AI Engine"
                                    },
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isHydrogenSelected) {
                                        when (strings.language) {
                                            AppLanguage.KAZAKH -> "Онлайн • ${selectedCloudModel.fullDisplayName}"
                                            AppLanguage.RUSSIAN -> "Онлайн • ${selectedCloudModel.fullDisplayName}"
                                            AppLanguage.ENGLISH -> "Online • ${selectedCloudModel.fullDisplayName}"
                                        }
                                    } else {
                                        when (strings.language) {
                                            AppLanguage.KAZAKH -> "Жергілікті • Құрылғыда офлайн жұмыс"
                                            AppLanguage.RUSSIAN -> "Локально • Офлайн на устройстве"
                                            AppLanguage.ENGLISH -> "Local • Runs offline on device"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isHydrogenSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = PillShape,
                                    color = if (hasSavedKey) MaterialTheme.mintBadgeColor else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (hasSavedKey) MaterialTheme.onMintBadgeColor else MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                    Text(
                                        text = if (hasSavedKey) {
                                            when (strings.language) {
                                                AppLanguage.KAZAKH -> "Кілт бар"
                                                AppLanguage.RUSSIAN -> "Ключ ок"
                                                AppLanguage.ENGLISH -> "Key set"
                                            }
                                        } else {
                                            when (strings.language) {
                                                AppLanguage.KAZAKH -> "Кілт қажет"
                                                AppLanguage.RUSSIAN -> "Нужен ключ"
                                                AppLanguage.ENGLISH -> "Need key"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_engine_button_group")
                        ) {
                            M3ExpressiveConnectedButtonGroup(
                                items = listOf(
                                    M3ButtonGroupItem(
                                        value = "LOCAL",
                                        label = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Жергілікті"
                                            AppLanguage.RUSSIAN -> "Локальный"
                                            AppLanguage.ENGLISH -> "Local"
                                        },
                                        icon = Icons.Default.Memory,
                                        testTag = "ai_engine_local"
                                    ),
                                    M3ButtonGroupItem(
                                        value = "CLOUD_HYDROGEN",
                                        label = "Google AI",
                                        icon = Icons.Default.CloudDone,
                                        testTag = "ai_engine_hydrogen"
                                    )
                                ),
                                selectedValue = selectedEngine,
                                onValueSelected = { modeValue ->
                                    tactile.onToggle()
                                    hydrogenTestStatus = null
                                    onSetAiEngineMode(modeValue)
                                },
                                height = 48.dp,
                                showCheckmarkOnSelected = false
                            )
                        }

                        AnimatedVisibility(
                            visible = isHydrogenSelected,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Cloud Google AI моделі"
                                        AppLanguage.RUSSIAN -> "Модель Cloud Google AI"
                                        AppLanguage.ENGLISH -> "Cloud Google AI Model"
                                    },
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = subtitleColor
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cloud_ai_model_group")
                                ) {
                                    M3ExpressiveConnectedButtonGroup(
                                        items = listOf(
                                            M3ButtonGroupItem(
                                                value = CloudGoogleAiModel.HYDROGEN.modelId,
                                                label = CloudGoogleAiModel.HYDROGEN.displayName,
                                                testTag = "cloud_ai_model_hydrogen"
                                            ),
                                            M3ButtonGroupItem(
                                                value = CloudGoogleAiModel.NEON.modelId,
                                                label = CloudGoogleAiModel.NEON.displayName,
                                                testTag = "cloud_ai_model_neon"
                                            ),
                                            M3ButtonGroupItem(
                                                value = CloudGoogleAiModel.HELIUM.modelId,
                                                label = CloudGoogleAiModel.HELIUM.displayName,
                                                testTag = "cloud_ai_model_helium"
                                            )
                                        ),
                                        selectedValue = selectedCloudModel.modelId,
                                        onValueSelected = { modelId ->
                                            tactile.onToggle()
                                            hydrogenTestStatus = null
                                            onSetCloudAiModel(modelId)
                                        },
                                        height = 44.dp,
                                        showCheckmarkOnSelected = false
                                    )
                                }

                                OutlinedTextField(
                                    value = hydrogenKeyDraft,
                                    onValueChange = { updated ->
                                        hydrogenKeyDraft = updated
                                        hydrogenTestStatus = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hydrogen_api_key_input"),
                                    singleLine = true,
                                    shape = CardShape,
                                    label = {
                                        Text(
                                            text = when (strings.language) {
                                                AppLanguage.KAZAKH -> "Google AI Studio API кілті"
                                                AppLanguage.RUSSIAN -> "API-ключ Google AI Studio"
                                                AppLanguage.ENGLISH -> "Google AI Studio API Key"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "AIza...",
                                            maxLines = 1
                                        )
                                    },
                                    visualTransformation = if (hydrogenKeyVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { hydrogenKeyVisible = !hydrogenKeyVisible }) {
                                            Icon(
                                                imageVector = if (hydrogenKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = null
                                            )
                                        }
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val trimmedDraft = hydrogenKeyDraft.trim()
                                    val hasUnsavedChanges = trimmedDraft != state.userProfile.googleHydrogenApiKey
                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onSetGoogleHydrogenApiKey(trimmedDraft)
                                            hydrogenTestStatus = true to when (strings.language) {
                                                AppLanguage.KAZAKH -> if (trimmedDraft.isNotEmpty()) "Кілт сақталды" else "Кілт тазартылды"
                                                AppLanguage.RUSSIAN -> if (trimmedDraft.isNotEmpty()) "Ключ сохранён" else "Ключ очищен"
                                                AppLanguage.ENGLISH -> if (trimmedDraft.isNotEmpty()) "API key saved" else "API key cleared"
                                            }
                                        },
                                        enabled = hasUnsavedChanges || (trimmedDraft.isNotEmpty() && !hasSavedKey),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hydrogen_save_key_btn")
                                    ) {
                                        Text(
                                            text = when (strings.language) {
                                                AppLanguage.KAZAKH -> "Сақтау"
                                                AppLanguage.RUSSIAN -> "Сохранить"
                                                AppLanguage.ENGLISH -> "Save"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            tactile.onClick()
                                            val keyToTest = trimmedDraft
                                            if (keyToTest != state.userProfile.googleHydrogenApiKey) {
                                                onSetGoogleHydrogenApiKey(keyToTest)
                                            }
                                            isTestingHydrogen = true
                                            hydrogenTestStatus = null
                                            settingsScope.launch {
                                                val result = resolvedHydrogenClient.testConnection(
                                                    apiKey = keyToTest,
                                                    language = strings.language,
                                                    modelId = selectedCloudModel.modelId
                                                )
                                                isTestingHydrogen = false
                                                hydrogenTestStatus = result.fold(
                                                    onSuccess = { msg -> true to msg },
                                                    onFailure = { err -> false to (err.message ?: "Connection failed") }
                                                )
                                            }
                                        },
                                        enabled = trimmedDraft.isNotEmpty() && !isTestingHydrogen,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hydrogen_test_btn")
                                    ) {
                                        if (isTestingHydrogen) {
                                            app.dapter.finance.presentation.components.M3MiniLoadingIndicator(
                                                dotSize = 4.dp,
                                                dotColor = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Text(
                                                text = when (strings.language) {
                                                    AppLanguage.KAZAKH -> "Тексеру"
                                                    AppLanguage.RUSSIAN -> "Проверить"
                                                    AppLanguage.ENGLISH -> "Test"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                hydrogenTestStatus?.let { (isSuccess, statusMsg) ->
                                    Surface(
                                        shape = CardShape,
                                        color = if (isSuccess) MaterialTheme.mintBadgeColor else MaterialTheme.peachBadgeColor,
                                        contentColor = if (isSuccess) MaterialTheme.onMintBadgeColor else MaterialTheme.onPeachBadgeColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = statusMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Онлайн режимде тек карта нөмірлері мен SMS кодтарсыз қаржылық жиынтық жіберіледі."
                                        AppLanguage.RUSSIAN -> "В онлайн-режиме отправляются только обезличенные сводки без номеров карт и SMS-кодов."
                                        AppLanguage.ENGLISH -> "Online mode only sends anonymized summaries without card numbers or SMS codes."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor
                                )
                            }
                        }
                    }
                }

                // 2. Local AI Model Selector (only in LOCAL mode)
                if (!isHydrogenSelected) {
                    SegmentedListItem(
                        onClick = {
                            tactile.onClick()
                            showLocalModelCatalog = true
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = aiSectionRowCount),
                        colors = segmentedColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_local_model_row"),
                        leadingContent = {
                            SettingsIconBox(
                                icon = Icons.Default.AutoAwesome,
                                backgroundColor = iconBoxBg,
                                iconTint = iconTint,
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = subtitleColor,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        supportingContent = {
                            Text(
                                text = localModelShortStatus(localModelState, strings.language),
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Офлайн модель"
                                AppLanguage.RUSSIAN -> "Локальная модель"
                                AppLanguage.ENGLISH -> "Local Model"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // 3. Optional Deep Reasoning (Thinking Mode) toggle
                    val installedProfile = (localModelState as? LocalModelState.Installed)?.profile
                    val supportsThinking = installedProfile?.supportsThinking ?: true
                    SegmentedListItem(
                        checked = state.userProfile.aiEnableThinking,
                        onCheckedChange = { enabled ->
                            tactile.onToggle()
                            onSetAiEnableThinking(enabled)
                        },
                        enabled = supportsThinking,
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = aiSectionRowCount),
                        colors = segmentedColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_thinking_mode_row"),
                        leadingContent = {
                            SettingsIconBox(
                                icon = Icons.Default.AutoFixHigh,
                                backgroundColor = iconBoxBg,
                                iconTint = iconTint,
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = state.userProfile.aiEnableThinking,
                                onCheckedChange = { enabled ->
                                    tactile.onToggle()
                                    onSetAiEnableThinking(enabled)
                                },
                                enabled = supportsThinking,
                                modifier = Modifier.testTag("ai_thinking_mode_switch"),
                            )
                        },
                        supportingContent = {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Күрделі сұрақтарда дәлдік жоғары, бірақ жауап сәл баяу"
                                    AppLanguage.RUSSIAN -> "Выше точность на сложных вопросах, но ответ занимает больше времени"
                                    AppLanguage.ENGLISH -> "Higher accuracy on complex prompts, slightly slower replies"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Терең талдау"
                                AppLanguage.RUSSIAN -> "Глубокий анализ"
                                AppLanguage.ENGLISH -> "Deep Reasoning"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 4. AI Assistant Mascot Picker
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(
                        index = aiSectionRowCount - 1,
                        count = aiSectionRowCount,
                    ),
                    colors = segmentedColors,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Көмекші кейіпкерін таңдаңыз"
                            AppLanguage.RUSSIAN -> "Выберите персонажа ассистента"
                            AppLanguage.ENGLISH -> "Choose your AI companion"
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Чат түстері мен көңіл-күйі таңдалған маскотқа бейімделеді"
                            AppLanguage.RUSSIAN -> "Цвета и атмосфера ИИ-чата адаптируются под выбранного маскота"
                            AppLanguage.ENGLISH -> "AI chat colors and accents automatically adapt to your mascot"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val mascotOptions = listOf(
                        Triple(
                            AiMascotType.DAPY,
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Дэпи"
                                AppLanguage.RUSSIAN -> "Дэпи"
                                AppLanguage.ENGLISH -> "Dapy"
                            },
                            Pair(Color(0xFF557EEB), Color(0xFFA8AAFC))
                        ),
                        Triple(
                            AiMascotType.OCTO,
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Окто"
                                AppLanguage.RUSSIAN -> "Окто"
                                AppLanguage.ENGLISH -> "Octo"
                            },
                            Pair(Color(0xFFEF4444), Color(0xFFFCA5A5))
                        ),
                        Triple(
                            AiMascotType.CAPY,
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Капи"
                                AppLanguage.RUSSIAN -> "Капи"
                                AppLanguage.ENGLISH -> "Capy"
                            },
                            Pair(Color(0xFFC48E62), Color(0xFFEA580C))
                        ),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_mascot_picker"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        mascotOptions.forEach { (type, label, accentPair) ->
                            val isSelected = selectedMascot == type
                            val optionTheme = rememberAiMascotChatTheme(type)
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    onSetAiMascot(type.storageKey)
                                },
                                shape = CardShape,
                                color = if (isSelected) optionTheme.userBubbleBg else softPillBg,
                                border = if (isSelected) {
                                    BorderStroke(2.dp, optionTheme.primaryAccent)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mascot_option_${type.storageKey}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DapyAiMascot(
                                        size = 64.dp,
                                        mascotType = type,
                                        mood = if (isSelected) DapyMascotMood.HAPPY else DapyMascotMood.IDLE,
                                        showShadow = true,
                                        interactive = false,
                                    )
                                    Text(
                                        text = label,
                                        style = if (isSelected) {
                                            MaterialTheme.typography.labelLargeEmphasized
                                        } else {
                                            MaterialTheme.typography.labelLarge
                                        },
                                        color = if (isSelected) {
                                            optionTheme.userBubbleText
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(accentPair.first)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(accentPair.second)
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

        // 3. Section: APP LANGUAGE
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "ҚОСЫМША ТІЛІ"
                    AppLanguage.RUSSIAN -> "ЯЗЫК ПРИЛОЖЕНИЯ"
                    AppLanguage.ENGLISH -> "APP LANGUAGE"
                }
            )
        }

        item {
            SettingsTonalCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.Language,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Тілді таңдау"
                                    AppLanguage.RUSSIAN -> "Выбор языка"
                                    AppLanguage.ENGLISH -> "Select Language"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Валюта белгілері мен аймақтық форматтарды өзгертеді"
                                    AppLanguage.RUSSIAN -> "Меняет символы валют и региональные форматы"
                                    AppLanguage.ENGLISH -> "Changes currency symbols & regional hints"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val languages = listOf(
                        AppLanguage.KAZAKH to "Қазақша",
                        AppLanguage.RUSSIAN to "Русский",
                        AppLanguage.ENGLISH to "English"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        languages.forEach { (lang, label) ->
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
                                shape = DapterShapes.large,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(tag)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = if (isSelected) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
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
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "ТАҚЫРЫП ЖӘНЕ БЕЗЕНДІРУ"
                    AppLanguage.RUSSIAN -> "ТЕМА И ОФОРМЛЕНИЕ"
                    AppLanguage.ENGLISH -> "THEME & APPEARANCE"
                }
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dark_mode_card"),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Dynamic Colours row
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(0, 3), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.Palette,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Динамикалық түстер"
                                    AppLanguage.RUSSIAN -> "Динамические цвета"
                                    AppLanguage.ENGLISH -> "Dynamic Colours"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Түстер палитрасын тұсқағазға бейімдеу"
                                    AppLanguage.RUSSIAN -> "Адаптация палитры под обои системы"
                                    AppLanguage.ENGLISH -> "Harmonize colour palette with wallpaper"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        AccessibleSettingsSwitch(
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
                            modifier = Modifier.testTag("adaptive_color_switch")
                        )
                    }
                }

                // 2. Appearance Mode row + M3 Expressive Connected Button Group
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(1, 3), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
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
                            SettingsIconBox(
                                icon = Icons.Default.DarkMode,
                                backgroundColor = iconBoxBg,
                                iconTint = iconTint
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Көрініс режимі"
                                    AppLanguage.RUSSIAN -> "Режим темы"
                                    AppLanguage.ENGLISH -> "Appearance Mode"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val selectedThemeMode = state.userProfile.themeMode.ifBlank { "SYSTEM" }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_button_group")
                        ) {
                            M3ExpressiveConnectedButtonGroup(
                                items = listOf(
                                    M3ButtonGroupItem(
                                        "SYSTEM",
                                        when (strings.language) {
                                            AppLanguage.KAZAKH -> "Авто"
                                            AppLanguage.RUSSIAN -> "Авто"
                                            AppLanguage.ENGLISH -> "Auto"
                                        },
                                        Icons.Default.Check,
                                        "theme_mode_system"
                                    ),
                                    M3ButtonGroupItem(
                                        "LIGHT",
                                        when (strings.language) {
                                            AppLanguage.KAZAKH -> "Ашық"
                                            AppLanguage.RUSSIAN -> "Светлая"
                                            AppLanguage.ENGLISH -> "Light"
                                        },
                                        Icons.Default.LightMode,
                                        "theme_mode_light"
                                    ),
                                    M3ButtonGroupItem(
                                        "DARK",
                                        when (strings.language) {
                                            AppLanguage.KAZAKH -> "Күңгірт"
                                            AppLanguage.RUSSIAN -> "Тёмная"
                                            AppLanguage.ENGLISH -> "Dark"
                                        },
                                        Icons.Default.DarkMode,
                                        "theme_mode_dark"
                                    )
                                ),
                                selectedValue = selectedThemeMode,
                                onValueSelected = { modeValue ->
                                    onSetThemeMode(modeValue)
                                },
                                height = 48.dp,
                                showCheckmarkOnSelected = false
                            )
                        }
                    }
                }

                // 3. Navigation Bar Labels row
                Surface(
                    shape = listItemPositionShape(resolveListItemPosition(2, 3), outerRadius = 24.dp, innerRadius = 6.dp),
                    color = cardBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.AutoMirrored.Filled.Label,
                            backgroundColor = iconBoxBg,
                            iconTint = iconTint
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Навигация жазулары"
                                    AppLanguage.RUSSIAN -> "Подписи в навигации"
                                    AppLanguage.ENGLISH -> "Navigation Bar Labels"
                                },
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Белсенді бет атауын көрсету"
                                    AppLanguage.RUSSIAN -> "Показывать подпись активной вкладки"
                                    AppLanguage.ENGLISH -> "Show label for the active tab"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        AccessibleSettingsSwitch(
                            checked = state.userProfile.showNavLabels,
                            onCheckedChange = {
                                tactile.onToggle()
                                onToggleNavLabels(it)
                            },
                            modifier = Modifier.testTag("show_nav_labels_switch")
                        )
                    }
                }
            }
        }

        // 7.5. Section: STORAGE & ON-DEMAND AI MODEL
        item {
            app.dapter.finance.presentation.settings.StorageSettingsSection()
        }

        // 7.6. Section: LOCAL BLIND MCP BRIDGE (Personal / Developer-only, hidden behind 7 taps on App Version)
        if (state.userProfile.enableDeveloperMcp) {
            item {
                app.dapter.finance.presentation.settings.McpBridgeSettingsSection()
            }
        }

        // 8. Section: DATA MANAGEMENT (Delete All Data)
        item {
            SettingsSectionHeader(
                title = when (strings.language) {
                    AppLanguage.KAZAKH -> "ҚАУІПТІ АЙМАҚ"
                    AppLanguage.RUSSIAN -> "ОПАСНАЯ ЗОНА"
                    AppLanguage.ENGLISH -> "DANGER ZONE"
                }
            )
        }

        item {
            SettingsTonalCard(containerColor = cardBg) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // Delete All Data
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                tactile.onClick()
                                showDeleteConfirmationDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBox(
                            icon = Icons.Default.DeleteForever,
                            backgroundColor = MaterialTheme.colorScheme.errorContainer,
                            iconTint = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Delete All Data",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Permanently wipe all offline accounts & history",
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                tactile.onClick()
                                showDeleteConfirmationDialog = true
                            },
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("delete_all_data_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Wipe",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            }
                        }
                    }
                }
            }

            // 9. App Version Footer (7 taps toggles Personal Developer Local MCP section)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = {
                            tactile.onClick()
                            if (state.userProfile.enableDeveloperMcp) {
                                versionTapCount = 0
                                onSetDeveloperMcpEnabled(false)
                                devUnlockBanner = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Жергілікті MCP жасырылды"
                                    AppLanguage.RUSSIAN -> "Локальный MCP скрыт"
                                    AppLanguage.ENGLISH -> "Local MCP hidden"
                                }
                            } else {
                                val next = versionTapCount + 1
                                if (next >= 7) {
                                    versionTapCount = 0
                                    onSetDeveloperMcpEnabled(true)
                                    devUnlockBanner = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Жеке жергілікті MCP ашылды"
                                        AppLanguage.RUSSIAN -> "Личный локальный MCP открыт"
                                        AppLanguage.ENGLISH -> "Personal Local MCP unlocked"
                                    }
                                } else {
                                    versionTapCount = next
                                    if (next >= 4) {
                                        val left = 7 - next
                                        devUnlockBanner = when (strings.language) {
                                            AppLanguage.KAZAKH -> "MCP ашуға тағы $left рет басыңыз"
                                            AppLanguage.RUSSIAN -> "Ещё $left нажатия для открытия MCP"
                                            AppLanguage.ENGLISH -> "$left more taps to unlock MCP"
                                        }
                                    }
                                }
                            }
                        },
                        shape = PillShape,
                        color = Color.Transparent,
                        modifier = Modifier.testTag("settings_version_footer")
                    ) {
                        Text(
                            text = "Dapter • v${app.dapter.finance.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = subtitleColor.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    devUnlockBanner?.let { banner ->
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    // Local AI Model Catalog Sheet
    if (showLocalModelCatalog) {
        LocalAiModelCatalogSheet(
            modelState = localModelState,
            deviceRamGb = resolvedLocalModelManager?.deviceRamGb() ?: 8,
            language = strings.language,
            onSelectProfile = { profile ->
                resolvedLocalModelManager?.downloadModel(profile = profile, llmService = resolvedLocalLlmService)
            },
            onCancelDownload = {
                resolvedLocalModelManager?.cancelDownload()
            },
            onImportFromDevice = {
                showLocalModelCatalog = false
                settingsModelImportLauncher.launch(arrayOf("*/*"))
            },
            onRemoveInstalled = if (resolvedLocalModelManager != null) {
                {
                    settingsScope.launch {
                        resolvedLocalModelManager.deleteAllModelsAndCache(resolvedLocalLlmService)
                    }
                }
            } else {
                null
            },
            onDismiss = { showLocalModelCatalog = false },
        )
    }

    // PIN Dialog for Biometric Unlock
    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        ExpressiveDialog(onDismissRequest = { showPinDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> if (isPinSet) "PIN-кодты өзгерту" else "4 таңбалы PIN-код орнату"
                        AppLanguage.RUSSIAN -> if (isPinSet) "Изменить PIN-код" else "Установить 4-значный PIN-код"
                        AppLanguage.ENGLISH -> if (isPinSet) "Change PIN Code" else "Set 4-Digit PIN Code"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinInput = it },
                        label = {
                            Text(
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "4 сан"
                                    AppLanguage.RUSSIAN -> "4 цифры"
                                    AppLanguage.ENGLISH -> "4 digits"
                                }
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showPinDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            if (pinInput.length == 4) {
                                tactile.onSuccess()
                                authManager.setPin(pinInput)
                                authManager.setBiometricEnabled(true)
                                isPinSet = true
                                isBioEnabled = true
                                showPinDialog = false
                            }
                        },
                        enabled = pinInput.length == 4,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnSave)
                    }
                }
            }
        }
    }

    // Re-authentication Dialog before disabling / clearing PIN
    if (showRemovePinVerifyDialog) {
        var verifyPinInput by remember { mutableStateOf("") }
        var verifyError by remember { mutableStateOf<String?>(null) }
        val verifyScope = rememberCoroutineScope()
        ExpressiveDialog(onDismissRequest = { showRemovePinVerifyDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "PIN-кодты растау"
                        AppLanguage.RUSSIAN -> "Подтвердите текущий PIN"
                        AppLanguage.ENGLISH -> "Confirm Current PIN"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Қорғанысты өшіру үшін ағымдағы PIN-кодты енгізіңіз"
                        AppLanguage.RUSSIAN -> "Введите текущий PIN-код, чтобы отключить защиту приложения"
                        AppLanguage.ENGLISH -> "Enter your current PIN to disable app lock"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = verifyPinInput,
                    onValueChange = {
                        if (it.length <= 4 && it.all { ch -> ch.isDigit() }) {
                            verifyPinInput = it
                            verifyError = null
                        }
                    },
                    label = {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Ағымдағы PIN (4 сан)"
                                AppLanguage.RUSSIAN -> "Текущий PIN (4 цифры)"
                                AppLanguage.ENGLISH -> "Current PIN (4 digits)"
                            }
                        )
                    },
                    isError = verifyError != null,
                    supportingText = verifyError?.let { err -> { Text(err) } },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showRemovePinVerifyDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            if (verifyPinInput.length == 4) {
                                verifyScope.launch {
                                    val valid = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                        authManager.verifyPinOnly(verifyPinInput)
                                    }
                                    if (valid) {
                                        tactile.onDelete()
                                        authManager.clearPin()
                                        isPinSet = false
                                        isBioEnabled = false
                                        showRemovePinVerifyDialog = false
                                    } else {
                                        tactile.onDelete()
                                        val lockSec = ((authManager.getRemainingLockoutMs() + 999L) / 1000L).toInt()
                                        verifyError = if (lockSec > 0) {
                                            when (strings.language) {
                                                AppLanguage.KAZAKH -> "Тым көп қате. $lockSec сек күтіңіз"
                                                AppLanguage.RUSSIAN -> "Слишком много попыток. Подождите $lockSec сек"
                                                AppLanguage.ENGLISH -> "Too many attempts. Wait ${lockSec}s"
                                            }
                                        } else {
                                            when (strings.language) {
                                                AppLanguage.KAZAKH -> "Қате PIN-код"
                                                AppLanguage.RUSSIAN -> "Неверный PIN-код"
                                                AppLanguage.ENGLISH -> "Incorrect PIN"
                                            }
                                        }
                                        verifyPinInput = ""
                                    }
                                }
                            }
                        },
                        enabled = verifyPinInput.length == 4,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Өшіру"
                                AppLanguage.RUSSIAN -> "Удалить"
                                AppLanguage.ENGLISH -> "Remove"
                            }
                        )
                    }
                }
            }
        }
    }

    // Flexible Auto-Backup & Manual Backup Dialog
    if (showBackupOptionsDialog) {
        val lastBackupFormatted = remember(autoBackupConfig.lastBackupTimestamp, strings.language) {
            if (autoBackupConfig.lastBackupTimestamp > 0L) {
                val fmt = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.forLanguageTag(strings.language.code))
                fmt.format(java.util.Date(autoBackupConfig.lastBackupTimestamp))
            } else {
                when (strings.language) {
                    AppLanguage.KAZAKH -> "Әлі жасалмаған"
                    AppLanguage.RUSSIAN -> "Ещё не выполнялся"
                    AppLanguage.ENGLISH -> "Not run yet"
                }
            }
        }
        ExpressiveDialog(onDismissRequest = { showBackupOptionsDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Автоматты бэкап баптаулары"
                        AppLanguage.RUSSIAN -> "Автобэкап и резервные копии"
                        AppLanguage.ENGLISH -> "Auto-Backup & Vault"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Enable / Disable Auto-Backup Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Автоматты бэкап"
                                    AppLanguage.RUSSIAN -> "Автоматический бэкап"
                                    AppLanguage.ENGLISH -> "Automatic backup"
                                },
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Соңғысы: $lastBackupFormatted"
                                    AppLanguage.RUSSIAN -> "Последний: $lastBackupFormatted"
                                    AppLanguage.ENGLISH -> "Last run: $lastBackupFormatted"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor
                            )
                        }
                        Switch(
                            checked = autoBackupConfig.enabled,
                            onCheckedChange = { enabled ->
                                tactile.onToggle()
                                val updated = autoBackupConfig.copy(enabled = enabled)
                                autoBackupConfig = updated
                                app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
                            },
                            modifier = Modifier.testTag("auto_backup_enabled_switch")
                        )
                    }

                    if (autoBackupConfig.enabled) {
                        // 2. Frequency Selector (Daily / Every 3 days / Weekly)
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Жиілігі"
                                AppLanguage.RUSSIAN -> "Периодичность"
                                AppLanguage.ENGLISH -> "Schedule"
                            },
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = subtitleColor
                        )
                        val intervals = listOf(
                            24L to when (strings.language) {
                                AppLanguage.KAZAKH -> "Күн сайын"
                                AppLanguage.RUSSIAN -> "Ежедневно"
                                AppLanguage.ENGLISH -> "Daily"
                            },
                            72L to when (strings.language) {
                                AppLanguage.KAZAKH -> "3 күнде 1 рет"
                                AppLanguage.RUSSIAN -> "Раз в 3 дня"
                                AppLanguage.ENGLISH -> "Every 3d"
                            },
                            168L to when (strings.language) {
                                AppLanguage.KAZAKH -> "Апта сайын"
                                AppLanguage.RUSSIAN -> "Раз в неделю"
                                AppLanguage.ENGLISH -> "Weekly"
                            }
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            intervals.forEach { (hours, label) ->
                                val selected = autoBackupConfig.intervalHours == hours
                                Surface(
                                    onClick = {
                                        tactile.onToggle()
                                        val updated = autoBackupConfig.copy(intervalHours = hours)
                                        autoBackupConfig = updated
                                        app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
                                    },
                                    shape = PillShape,
                                    color = if (selected) MaterialTheme.colorScheme.primary else softPillBg,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // 3. Retention Copies Selector (3 / 5 / 10)
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Сақталатын көшірмелер саны"
                                AppLanguage.RUSSIAN -> "Хранить последних копий"
                                AppLanguage.ENGLISH -> "Copies to keep"
                            },
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = subtitleColor
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 10).forEach { count ->
                                val selected = autoBackupConfig.maxCopies == count
                                Surface(
                                    onClick = {
                                        tactile.onToggle()
                                        val updated = autoBackupConfig.copy(maxCopies = count)
                                        autoBackupConfig = updated
                                        app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
                                    },
                                    shape = PillShape,
                                    color = if (selected) MaterialTheme.colorScheme.primary else softPillBg,
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // 4. Require Charging Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Тек қуаттау кезінде"
                                    AppLanguage.RUSSIAN -> "Только на зарядке"
                                    AppLanguage.ENGLISH -> "Only while charging"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = autoBackupConfig.requireCharging,
                                onCheckedChange = { charging ->
                                    tactile.onToggle()
                                    val updated = autoBackupConfig.copy(requireCharging = charging)
                                    autoBackupConfig = updated
                                    app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
                                }
                            )
                        }

                        // 5. SAF Custom Folder Picker
                        val hasCustomFolder = !autoBackupConfig.folderUri.isNullOrBlank()
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                backupFolderLauncher.launch(null)
                            },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> if (hasCustomFolder) "Қалтаны өзгерту (SAF)" else "Бэкап қалтасын таңдау"
                                    AppLanguage.RUSSIAN -> if (hasCustomFolder) "Сменить папку автобэкапа" else "Выбрать папку для автобэкапа"
                                    AppLanguage.ENGLISH -> if (hasCustomFolder) "Change backup folder" else "Choose backup folder"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hasCustomFolder) {
                            TextButton(
                                onClick = {
                                    tactile.onClick()
                                    val updated = autoBackupConfig.copy(folderUri = null)
                                    autoBackupConfig = updated
                                    app.dapter.finance.data.worker.EncryptedBackupWorker.saveConfig(context, updated)
                                }
                            ) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Ішкі қоймаға қайтару"
                                        AppLanguage.RUSSIAN -> "Сбросить на внутреннее хранилище"
                                        AppLanguage.ENGLISH -> "Reset to private app storage"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        // 5b. Backup Encryption Passphrase & SAF Device-Key Warning
                        var passphraseDraft by remember { mutableStateOf("") }
                        var passphraseVisible by remember { mutableStateOf(false) }
                        if (hasCustomFolder && !hasBackupPassphrase) {
                            Surface(
                                shape = CardShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saf_backup_no_passphrase_warning")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Құпия сөзсіз сыртқы бэкап тек осы телефон кілтімен шифрланады. Құрылғыны ауыстырғанда ашылмайды — төменде құпия сөз орнатыңыз."
                                            AppLanguage.RUSSIAN -> "Без пароля автобэкап в папку шифруется ключом этого телефона — на новом устройстве его нельзя будет расшифровать. Задайте пароль ниже."
                                            AppLanguage.ENGLISH -> "Without a passphrase, folder auto-backups use a device-only KeyStore key and cannot be decrypted on a new phone. Set a passphrase below."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = passphraseDraft,
                            onValueChange = { passphraseDraft = it },
                            singleLine = true,
                            shape = CardShape,
                            visualTransformation = if (passphraseVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passphraseVisible = !passphraseVisible }) {
                                    Icon(
                                        imageVector = if (passphraseVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> if (hasBackupPassphrase) "Бэкап паролі орнатылған (өзгерту)" else "Бэкап шифрлау паролі"
                                        AppLanguage.RUSSIAN -> if (hasBackupPassphrase) "Пароль бэкапа задан (изменить)" else "Пароль шифрования бэкапа"
                                        AppLanguage.ENGLISH -> if (hasBackupPassphrase) "Backup passphrase set (change)" else "Backup encryption passphrase"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_passphrase_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val trimmed = passphraseDraft.trim()
                                    if (trimmed.isNotEmpty()) {
                                        tactile.onSuccess()
                                        app.dapter.finance.data.worker.AutoBackupKeyManager.saveUserPassword(context, trimmed)
                                        hasBackupPassphrase = true
                                        passphraseDraft = ""
                                        backupResultMsg = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Бэкап құпия сөзі сақталды. Оны қауіпсіз жерде сақтаңыз!"
                                            AppLanguage.RUSSIAN -> "Пароль бэкапа сохранён. Запишите его — он нужен для восстановления на другом устройстве."
                                            AppLanguage.ENGLISH -> "Backup passphrase saved. Store it safely — it is required to restore on another device."
                                        }
                                    }
                                },
                                enabled = passphraseDraft.trim().length >= 4,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("save_backup_passphrase_btn")
                            ) {
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Парольді сақтау"
                                        AppLanguage.RUSSIAN -> "Сохранить пароль"
                                        AppLanguage.ENGLISH -> "Save passphrase"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hasBackupPassphrase) {
                                OutlinedButton(
                                    onClick = {
                                        tactile.onDelete()
                                        app.dapter.finance.data.worker.AutoBackupKeyManager.saveUserPassword(context, null)
                                        hasBackupPassphrase = false
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Text(
                                        text = when (strings.language) {
                                            AppLanguage.KAZAKH -> "Тазалау"
                                            AppLanguage.RUSSIAN -> "Сбросить"
                                            AppLanguage.ENGLISH -> "Clear"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // 6. Run Auto-Backup Now
                        FilledTonalButton(
                            onClick = {
                                tactile.onSuccess()
                                app.dapter.finance.data.worker.EncryptedBackupWorker.runBackupNow(context)
                                backupResultMsg = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Автобэкап фондық режимде іске қосылды"
                                    AppLanguage.RUSSIAN -> "Автобэкап запущен в фоне"
                                    AppLanguage.ENGLISH -> "Encrypted auto-backup started in background"
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Қазір бэкап жасау"
                                    AppLanguage.RUSSIAN -> "Выполнить автобэкап сейчас"
                                    AppLanguage.ENGLISH -> "Run auto-backup now"
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    Button(
                        onClick = {
                            tactile.onClick()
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
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnCreateBackup)
                    }
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showBackupOptionsDialog = false
                            backupPickerLauncher.launch("*/*")
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("restore_backup_btn")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnRestoreBackup)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showBackupOptionsDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Жабу"
                                AppLanguage.RUSSIAN -> "Закрыть"
                                AppLanguage.ENGLISH -> "Close"
                            }
                        )
                    }
                }
            }
        }
    }

    // Password Prompt Dialog when restoring an encrypted backup from another device
    val pendingUri = pendingEncryptedRestoreUri
    if (pendingUri != null) {
        var restorePasswordInput by remember(pendingUri) { mutableStateOf("") }
        var restorePasswordVisible by remember(pendingUri) { mutableStateOf(false) }
        ExpressiveDialog(onDismissRequest = { pendingEncryptedRestoreUri = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Шифрланған бэкап паролі"
                        AppLanguage.RUSSIAN -> "Пароль зашифрованного бэкапа"
                        AppLanguage.ENGLISH -> "Encrypted Backup Passphrase"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Бұл резервтік көшірме AES-256-GCM арқылы қорғалған. Қалпына келтіру үшін құпия сөзді енгізіңіз."
                        AppLanguage.RUSSIAN -> "Файл защищён шифрованием AES-256-GCM. Введите пароль, чтобы восстановить данные."
                        AppLanguage.ENGLISH -> "This backup is protected with AES-256-GCM. Enter your passphrase to decrypt and restore."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor
                )
                OutlinedTextField(
                    value = restorePasswordInput,
                    onValueChange = {
                        restorePasswordInput = it
                        restorePasswordError = null
                    },
                    singleLine = true,
                    isError = restorePasswordError != null,
                    supportingText = restorePasswordError?.let { err -> { Text(err) } },
                    visualTransformation = if (restorePasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { restorePasswordVisible = !restorePasswordVisible }) {
                            Icon(
                                imageVector = if (restorePasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    label = {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Құпия сөз"
                                AppLanguage.RUSSIAN -> "Пароль"
                                AppLanguage.ENGLISH -> "Passphrase"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            pendingEncryptedRestoreUri = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            tactile.onClick()
                            isRestoring = true
                            val callback: (Result<app.dapter.finance.domain.backup.BackupRestoreSummary>) -> Unit = { result ->
                                isRestoring = false
                                result.onSuccess { summary ->
                                    pendingEncryptedRestoreUri = null
                                    restorePasswordError = null
                                    backupResultMsg = formatRestoreSuccess(summary)
                                }.onFailure { err ->
                                    restorePasswordError = err.localizedMessage ?: "Неверный пароль"
                                }
                            }
                            if (onRestoreBackupWithPassword != null) {
                                onRestoreBackupWithPassword(context, pendingUri, restorePasswordInput.trim(), callback)
                            } else {
                                onRestoreBackup(context, pendingUri, callback)
                            }
                        },
                        enabled = restorePasswordInput.isNotBlank() && !isRestoring,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnRestoreBackup)
                    }
                }
            }
        }
    }

    // Financial Tools Dialog (Time-Cost Lens & Smart Round-Up)
    if (showFinancialToolsDialog) {
        var monthlyIncomeInput by remember(state.userProfile.monthlyIncome) {
            mutableStateOf(if (state.userProfile.monthlyIncome > 0) state.userProfile.monthlyIncome.toInt().toString() else "")
        }
        var hoursInput by remember(state.userProfile.workingHoursPerWeek) {
            mutableStateOf(state.userProfile.workingHoursPerWeek.toString())
        }

        ExpressiveDialog(onDismissRequest = { showFinancialToolsDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Financial Tools",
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Time-Cost Lens", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text("Display prices in working hours", style = MaterialTheme.typography.bodySmall, color = subtitleColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AccessibleSettingsSwitch(
                            checked = state.userProfile.enableTimeCostLens,
                            onCheckedChange = { isChecked ->
                                tactile.onToggle()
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Round-Up", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text(
                                text = "Saved spare change: ${state.userProfile.virtualRoundUpSaved.toInt()} ₸",
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = subtitleColor
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AccessibleSettingsSwitch(
                            checked = state.userProfile.enableSmartRoundUp,
                            onCheckedChange = { isChecked ->
                                tactile.onToggle()
                                onUpdateSmartRoundUpSettings(
                                    isChecked,
                                    state.userProfile.roundUpStep,
                                    state.userProfile.roundUpTargetGoalId
                                )
                            }
                        )
                    }

                    if (state.userProfile.enableSmartRoundUp) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(100, 500, 1000).forEach { step ->
                                FilterChip(
                                    selected = state.userProfile.roundUpStep == step,
                                    onClick = {
                                        tactile.onClick()
                                        onUpdateSmartRoundUpSettings(true, step, state.userProfile.roundUpTargetGoalId)
                                    },
                                    label = {
                                        Text(
                                            text = "$step ₸",
                                            style = MaterialTheme.typography.labelLarge.tabularMoney()
                                        )
                                    },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        val primaryGoal = state.goals.firstOrNull { it.id == state.userProfile.roundUpTargetGoalId }
                            ?: state.goals.firstOrNull { !it.isCompleted }
                        val primaryAccount = state.accounts.firstOrNull()
                        if (primaryGoal != null && primaryAccount != null && state.userProfile.virtualRoundUpSaved > 0) {
                            Button(
                                onClick = {
                                    tactile.onClick()
                                    onTransferRoundUpToGoal(primaryGoal.id, primaryAccount.id)
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Text(strings.btnTransferToGoal(primaryGoal.title.take(12)))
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
                    Button(
                        onClick = {
                            tactile.onClick()
                            showFinancialToolsDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    // Two-stage Confirmation Dialog for Delete All Data
    if (showDeleteConfirmationDialog) {
        ExpressiveDialog(onDismissRequest = { showDeleteConfirmationDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Барлық деректерді жою керек пе?"
                        AppLanguage.RUSSIAN -> "Удалить все данные?"
                        AppLanguage.ENGLISH -> "Delete All Data?"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Барлық шоттар, операциялар, бюджеттер және қайталанатын төлемдер біржола жойылады. Бұл әрекетті кері қайтару мүмкін емес."
                            AppLanguage.RUSSIAN -> "Все счета, операции, бюджеты и регулярные правила будут удалены безвозвратно. Это действие нельзя отменить."
                            AppLanguage.ENGLISH -> "This will permanently delete all your accounts, transactions, budgets, and recurring rules. This action cannot be undone."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            showDeleteConfirmationDialog = false
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            showDeleteConfirmationDialog = false
                            onDeleteAllData()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("confirm_delete_all_data_btn")
                    ) {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Барлығын жою"
                                AppLanguage.RUSSIAN -> "Удалить всё"
                                AppLanguage.ENGLISH -> "Delete Everything"
                            }
                        )
                    }
                }
            }
        }
    }

    // Result Dialog for Backup & Restore
    if (backupResultMsg != null) {
        ExpressiveAlertDialog(
            onDismissRequest = { backupResultMsg = null },
            title = "Vault Backup",
            text = backupResultMsg ?: "",
            confirmButtonText = "OK",
            onConfirm = { backupResultMsg = null },
            icon = Icons.Default.CheckCircle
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
            style = MaterialTheme.typography.labelMediumEmphasized.copy(
                letterSpacing = 1.1.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (rightBadgeText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = rightBadgeText,
                style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsTonalCard(
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = containerColor,
        tonalElevation = 0.dp,
        content = content
    )
}

@Composable
private fun SettingsIconBox(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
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
            .heightIn(min = 48.dp)
            .clickable { onRowClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBox(
            icon = icon,
            backgroundColor = iconBoxBg,
            iconTint = iconTint
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            onClick = onPillClick,
            shape = PillShape,
            color = iconBoxBg,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag(testTag)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pillText,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = iconTint,
                    maxLines = 1,
                    softWrap = false
                )
            }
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
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBox(
            icon = icon,
            backgroundColor = iconBoxBg,
            iconTint = iconTint
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            onClick = onClick,
            shape = DapterShapes.large,
            color = softPillBg,
            modifier = Modifier.size(48.dp)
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun AccessibleSettingsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            interactionSource = interactionSource,
            thumbContent = thumbContent
        )
    }
}
