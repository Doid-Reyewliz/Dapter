package app.dapter.finance.presentation.screens

import android.content.Intent
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.notification.FinFlowForegroundService
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.DapterPageHeader
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.getAccessibleBankBrandTextColor
import app.dapter.finance.presentation.components.getBankBrandColor
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.io.ByteArrayInputStream
import java.io.InputStream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BankIntegrationScreen(
    state: MainUiState,
    onSimulatePush: (BankBrand, String) -> Unit,
    onParseStatement: (String, Boolean) -> Unit,
    onParseStatementFile: (InputStream, String) -> Unit = { _, _ -> },
    onImportParsedTransactions: (Long) -> Unit,
    onClearParsedResults: () -> Unit,
    onSelectTargetAccount: (Long) -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val tactile = rememberTactileFeedback()
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var isIgnoringBattery by remember(context) {
        mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true)
    }
    var isBgServiceRunning by remember(context) {
        mutableStateOf(FinFlowForegroundService.isEnabled(context))
    }

    var customPushText by remember { mutableStateOf("") }
    var selectedSimulatorBank by remember { mutableStateOf(BankBrand.FREEDOM) }

    var statementText by remember { mutableStateOf("") }
    var selectedStatementBankKaspi by remember { mutableStateOf(true) }
    var selectedTargetAccountId by remember { mutableStateOf<Long?>(null) }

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            DapterPageHeader(
                title = strings.navBanks,
                subtitle = strings.kazakhstanBanking,
                onBack = onBack
            )
        }

        // Notification Listener Status & Settings Card
        item {
            BentoCard(
                shape = HeroCardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "24/7 BACKGROUND MONITORING & NOTIFICATIONS",
                                style = MaterialTheme.typography.labelMediumEmphasized.copy(
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Непрерывный учет расходов из банковских пушей",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = SubCardShape,
                            color = if (state.isNotificationListenerEnabled)
                                MaterialTheme.mintBadgeColor
                            else
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (state.isNotificationListenerEnabled)
                                MaterialTheme.onMintBadgeColor
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = if (state.isNotificationListenerEnabled) "CONNECTED" else "STANDBY / SIMULATOR",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 24/7 Foreground Service Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Фоновая служба 24/7 (Always-On)",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Удерживает Dapter в памяти, гарантируя мгновенный перехват",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        val bgServiceInteractionSource = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .toggleable(
                                    value = isBgServiceRunning,
                                    role = Role.Switch,
                                    interactionSource = bgServiceInteractionSource,
                                    indication = null,
                                    onValueChange = { checked ->
                                        tactile.onClick()
                                        isBgServiceRunning = checked
                                        FinFlowForegroundService.setEnabled(context, checked)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Switch(
                                checked = isBgServiceRunning,
                                onCheckedChange = null,
                                interactionSource = bgServiceInteractionSource
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Battery Optimization Warning / Exemption
                    if (!isIgnoringBattery) {
                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ElectricBolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Оптимизация батареи активна",
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "Android может засыпать приложение при блокировке экрана.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        tactile.onClick()
                                        try {
                                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            try {
                                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                            } catch (_: Exception) {}
                                        }
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = strings.btnSetLimit,
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.incomeColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Батарея: без ограничений (максимальный приоритет в фоне)",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.incomeColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Monitored Banks Chips
                    Text(
                        text = "Поддерживаемые банки (актуальные пакеты):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BankChip(name = "Freedom", pkg = "ffinbank.MyFreedom", brand = BankBrand.FREEDOM)
                        BankChip(name = "Kaspi", pkg = "kz.kaspi.mobile", brand = BankBrand.KASPI)
                        BankChip(name = "Halyk", pkg = "kz.kkb.homebank", brand = BankBrand.HALYK)
                        BankChip(name = "Forte", pkg = "kz.forte.bank", brand = BankBrand.FORTE)
                        BankChip(name = "Bereke", pkg = "kz.berekebank.mobile", brand = BankBrand.BEREKE)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // Fallback
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_notification_settings_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.btnOpenNotificationSettings,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Live Push Notification Simulator Card
        item {
            BentoCard(
                shape = HeroCardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "LIVE BANK PUSH SIMULATOR",
                        style = MaterialTheme.typography.labelMediumEmphasized.copy(
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Test instant regex extraction and auto-recording",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 1-Tap Preset Push Buttons
                    Text(
                        text = "Quick 1-Tap Presets:",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PresetPushRow(
                            bankName = "Freedom",
                            brand = BankBrand.FREEDOM,
                            sampleText = "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *7788. Доступно: 120 000 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(0, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FREEDOM, "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *7788. Доступно: 120 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Kaspi",
                            brand = BankBrand.KASPI,
                            sampleText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 45 200 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(1, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.KASPI, "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 45 200 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Halyk",
                            brand = BankBrand.HALYK,
                            sampleText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(2, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.HALYK, "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT")
                            }
                        )

                        PresetPushRow(
                            bankName = "Forte",
                            brand = BankBrand.FORTE,
                            sampleText = "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344. Ostatok: 85000 KZT",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(3, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FORTE, "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344. Ostatok: 85000 KZT")
                            }
                        )

                        PresetPushRow(
                            bankName = "BCC",
                            brand = BankBrand.BCC,
                            sampleText = "BCC.KZ: Покупка 6 200 ₸, INTERFOOD. Карта *8899. Доступно: 85 000 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(4, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.BCC, "BCC.KZ: Покупка 6 200 ₸, INTERFOOD. Карта *8899. Доступно: 85 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Jusan",
                            brand = BankBrand.JUSAN,
                            sampleText = "Jusan: Төлем 3 500 ₸, Qazaq Republic. Карта *1234. Қалдық: 42 000 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(5, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.JUSAN, "Jusan: Төлем 3 500 ₸, Qazaq Republic. Карта *1234. Қалдық: 42 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Kaspi P2P",
                            brand = BankBrand.KASPI,
                            sampleText = "Kaspi: Перевод: Дамир С. 12 000 ₸. Доступно: 68 000 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(6, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.KASPI, "Kaspi: Перевод: Дамир С. 12 000 ₸. Доступно: 68 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Halyk ATM",
                            brand = BankBrand.HALYK,
                            sampleText = "Снятие наличных 20 000 ₸ в банкомате Halyk. Карта *1092. Доступно: 48 000 ₸",
                            shape = listItemPositionShape(app.dapter.finance.ui.theme.resolveListItemPosition(7, 8), 24.dp, 6.dp),
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.HALYK, "Снятие наличных 20 000 ₸ в банкомате Halyk. Карта *1092. Доступно: 48 000 ₸")
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Custom Push Test Input
                    OutlinedTextField(
                        value = customPushText,
                        onValueChange = { customPushText = it },
                        placeholder = { Text("Or enter custom push text e.g. 'Покупка: 3 400 ₸, Small'") },
                        shape = DapterShapes.largeIncreased,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_push_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val simulatorBanks = listOf(
                            BankBrand.KASPI, BankBrand.HALYK, BankBrand.FREEDOM, BankBrand.FORTE,
                            BankBrand.BCC, BankBrand.JUSAN, BankBrand.EUBANK, BankBrand.HCB, BankBrand.SIMPLY
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            simulatorBanks.forEach { b ->
                                FilterChip(
                                    selected = selectedSimulatorBank == b,
                                    onClick = { selectedSimulatorBank = b },
                                    label = { Text(b.displayName.substringBefore(" "), maxLines = 1) },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (customPushText.isNotBlank()) {
                                    onSimulatePush(selectedSimulatorBank, customPushText)
                                    customPushText = ""
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            enabled = customPushText.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("simulate_push_btn")
                        ) {
                            Text(
                                text = strings.btnSimulatePush,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Statement Parser Module Card (Offline PDF & CSV)
        item {
            BentoCard(
                shape = HeroCardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "STATEMENT PARSER (PDF / CSV)",
                        style = MaterialTheme.typography.labelMediumEmphasized.copy(
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Kaspi, Bereke, Freedom, Halyk, and CSV statements",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Primary Action: Pick Statement File from Device Storage
                    Button(
                        onClick = {
                            tactile.onClick()
                            filePickerLauncher.launch("*/*")
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pick_statement_file_btn")
                    ) {
                        Icon(imageVector = Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.btnSelectStatementFile,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Or paste raw statement rows manually:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedStatementBankKaspi,
                            onClick = { selectedStatementBankKaspi = true },
                            label = { Text("Kaspi Format", maxLines = 1) },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !selectedStatementBankKaspi,
                            onClick = { selectedStatementBankKaspi = false },
                            label = { Text("Universal CSV", maxLines = 1) },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick Load Sample Statement & Paste Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                statementText = if (selectedStatementBankKaspi) {
                                    """
                                    Дата;Детали;Сумма
                                    05.09.2026;Списание: Magnum Daily, Карта *4412;-12 400
                                    04.09.2026;Покупка: Wolt Kazakhstan;-4 800
                                    03.09.2026;Списание: Yandex Go;-2 150
                                    02.09.2026;Пополнение: Зарплата АО Kaspi;+380 000
                                    01.09.2026;Списание: Netflix Subscription;-3 200
                                    """.trimIndent()
                                } else {
                                    """
                                    date,merchant,amount,type
                                    2026-09-05,Galmart Supermarket,9500,EXPENSE
                                    2026-09-04,Dodo Pizza Delivery,5200,EXPENSE
                                    2026-09-03,Qazaq Oil Fuel,11000,EXPENSE
                                    2026-09-01,Freelance Project Income,180000,INCOME
                                    """.trimIndent()
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("load_sample_statement_btn")
                        ) {
                            Text(
                                text = strings.btnLoadSampleStatement,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    statementText = clipText
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("paste_clipboard_btn")
                        ) {
                            Text(
                                text = strings.btnPasteClipboard,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = statementText,
                        onValueChange = { statementText = it },
                        placeholder = { Text("Paste CSV or statement rows here...") },
                        maxLines = 6,
                        shape = CardShape,
                        modifier = Modifier.fillMaxWidth().testTag("statement_input_field")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (statementText.isNotBlank()) {
                                tactile.onClick()
                                onParseStatement(statementText, selectedStatementBankKaspi)
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        enabled = statementText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("parse_statement_btn")
                    ) {
                        Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.btnParseTextStatement,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Parsed Results Preview & Import
                    if (state.statementParseResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Surface(
                            shape = BentoCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                val detectedBank = state.statementDetectedBankName ?: "Bank Statement"

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PARSED TRANSACTIONS (${state.statementParseResults.size})",
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )

                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AccountBalance,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = detectedBank,
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                var showAllParsed by remember { mutableStateOf(false) }
                                val displayedItems = if (showAllParsed) state.statementParseResults else state.statementParseResults.take(6)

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
                                             Surface(
                                                 shape = CircleShape,
                                                 color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                 border = BorderStroke(1.dp, catColor),
                                                 modifier = Modifier.size(28.dp)
                                             ) {
                                                 Box(contentAlignment = Alignment.Center) {
                                                     Icon(
                                                         imageVector = catIcon,
                                                         contentDescription = catName,
                                                         tint = catColor,
                                                         modifier = Modifier.size(16.dp)
                                                     )
                                                 }
                                             }
                                             Spacer(modifier = Modifier.width(10.dp))
                                             Column(modifier = Modifier.weight(1f)) {
                                                 Text(
                                                     text = "${item.date}: ${item.merchant}",
                                                     style = MaterialTheme.typography.bodySmallEmphasized,
                                                     color = MaterialTheme.colorScheme.onSurface,
                                                     maxLines = 1,
                                                     overflow = TextOverflow.Ellipsis
                                                 )
                                                 Text(
                                                     text = catName,
                                                     style = MaterialTheme.typography.labelSmallEmphasized,
                                                     color = MaterialTheme.colorScheme.onSurfaceVariant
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

                                if (state.statementParseResults.size > 6) {
                                    TextButton(
                                        onClick = { showAllParsed = !showAllParsed },
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = if (showAllParsed) strings.btnShowFewer else "${strings.btnShowAll} (${state.statementParseResults.size})",
                                            style = MaterialTheme.typography.labelSmallEmphasized
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Select target account for import
                                val targetId = selectedTargetAccountId
                                    ?: state.statementTargetAccountId
                                    ?: state.accounts.firstOrNull()?.id
                                    ?: 1L

                                Text(
                                    text = "TARGET ACCOUNT:",
                                    style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                 )
                                Spacer(modifier = Modifier.height(6.dp))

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
                                                onSelectTargetAccount(acc.id)
                                                tactile.onClick()
                                            },
                                            leadingIcon = {
                                                BankBrandLogo(
                                                    bankBrand = acc.bankBrand,
                                                    size = 18.dp
                                                )
                                            },
                                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                            shape = ChipShape,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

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
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Text(strings.btnClear, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onImportParsedTransactions(targetId)
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("confirm_import_btn")
                                    ) {
                                        Text(
                                            text = "${strings.btnImportAll} (${state.statementParseResults.size})",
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
        }

        item {
            Spacer(modifier = Modifier.height(90.dp))
        }
    }
}

@Composable
fun BankChip(name: String, pkg: String, brand: BankBrand) {
    val isDark = isDapterDarkTheme()
    val brandColor = remember(brand) { getBankBrandColor(brand) }
    val brandTextColor = remember(brand, isDark) { getAccessibleBankBrandTextColor(brand, isDark) }
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(brandColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = brandTextColor
                )
            }
            Text(
                text = pkg,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PresetPushRow(
    bankName: String,
    brand: BankBrand,
    sampleText: String,
    onClick: () -> Unit,
    shape: Shape = CardShape
) {
    val isDark = isDapterDarkTheme()
    val brandColor = remember(brand) { getBankBrandColor(brand) }
    val brandTextColor = remember(brand, isDark) { getAccessibleBankBrandTextColor(brand, isDark) }
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.5.dp, brandColor),
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = bankName.take(1),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = brandTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = sampleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = ChipShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = LocalAppStrings.current.btnRun,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
