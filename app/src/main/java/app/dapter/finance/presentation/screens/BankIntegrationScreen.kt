package app.dapter.finance.presentation.screens

import android.content.Intent
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.ui.text.style.TextOverflow
import app.dapter.finance.ui.theme.M3ExpressiveShapes
import java.io.InputStream
import java.io.ByteArrayInputStream
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.dapter.finance.data.notification.FinFlowForegroundService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import androidx.compose.material3.TextButton
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.ForteMaroon
import app.dapter.finance.ui.theme.FreedomTeal
import app.dapter.finance.ui.theme.HalykGreen
import app.dapter.finance.ui.theme.IncomeEmerald
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.presentation.components.DapterPageHeader
import app.dapter.finance.presentation.localization.LocalAppStrings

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

        // 100% Offline & Zero Telemetry Badge Card
        item {
            BentoCard(
                cornerSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "Zero Telemetry",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = "100% OFFLINE & ZERO TELEMETRY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Zero internet permissions. All banking statements and push notifications stay strictly encrypted on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Notification Listener Status & Settings Card
        item {
            BentoCard(
                cornerSize = 30.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "24/7 BACKGROUND MONITORING & NOTIFICATIONS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Непрерывный учет расходов из банковских пушей",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (state.isNotificationListenerEnabled)
                                IncomeEmerald.copy(alpha = 0.2f)
                            else
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (state.isNotificationListenerEnabled)
                                IncomeEmerald
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = if (state.isNotificationListenerEnabled) "CONNECTED" else "STANDBY / SIMULATOR",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                        Switch(
                            checked = isBgServiceRunning,
                            onCheckedChange = { checked ->
                                tactile.onClick()
                                isBgServiceRunning = checked
                                FinFlowForegroundService.setEnabled(context, checked)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Battery Optimization Warning / Exemption
                    if (!isIgnoringBattery) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ElectricBolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Оптимизация батареи активна",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Android может засыпать приложение при блокировке экрана.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(strings.btnSetLimit, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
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
                                tint = IncomeEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Батарея: без ограничений (максимальный приоритет в фоне)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = IncomeEmerald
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
                        BankChip(name = "Freedom", pkg = "ffinbank.MyFreedom", color = FreedomTeal)
                        BankChip(name = "Kaspi", pkg = "kz.kaspi.mobile", color = KaspiRed)
                        BankChip(name = "Halyk", pkg = "kz.kkb.homebank", color = HalykGreen)
                        BankChip(name = "Forte", pkg = "kz.forte.bank", color = ForteMaroon)
                        BankChip(name = "Bereke", pkg = "kz.berekebank.mobile", color = Color(0xFF1E88E5))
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
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("open_notification_settings_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnOpenNotificationSettings)
                    }
                }
            }
        }

        // Live Push Notification Simulator Card
        item {
            BentoCard(
                cornerSize = 30.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "LIVE BANK PUSH SIMULATOR",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Test instant regex extraction and auto-recording",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 1-Tap Preset Push Buttons
                    Text(
                        text = "Quick 1-Tap Presets:",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PresetPushRow(
                            bankName = "Freedom",
                            color = FreedomTeal,
                            sampleText = "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *7788. Доступно: 120 000 ₸",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FREEDOM, "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *7788. Доступно: 120 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Kaspi",
                            color = KaspiRed,
                            sampleText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 45 200 ₸",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.KASPI, "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 45 200 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Halyk",
                            color = HalykGreen,
                            sampleText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.HALYK, "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT")
                            }
                        )

                        PresetPushRow(
                            bankName = "Forte",
                            color = ForteMaroon,
                            sampleText = "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344. Ostatok: 85000 KZT",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FORTE, "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344. Ostatok: 85000 KZT")
                            }
                        )

                        PresetPushRow(
                            bankName = "BCC",
                            color = Color(0xFF009688),
                            sampleText = "BCC.KZ: Покупка 6 200 ₸, INTERFOOD. Карта *8899. Доступно: 85 000 ₸",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.BCC, "BCC.KZ: Покупка 6 200 ₸, INTERFOOD. Карта *8899. Доступно: 85 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Jusan",
                            color = Color(0xFFFE5000),
                            sampleText = "Jusan: Төлем 3 500 ₸, Qazaq Republic. Карта *1234. Қалдық: 42 000 ₸",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.JUSAN, "Jusan: Төлем 3 500 ₸, Qazaq Republic. Карта *1234. Қалдық: 42 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Kaspi P2P",
                            color = KaspiRed,
                            sampleText = "Kaspi: Перевод: Дамир С. 12 000 ₸. Доступно: 68 000 ₸",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.KASPI, "Kaspi: Перевод: Дамир С. 12 000 ₸. Доступно: 68 000 ₸")
                            }
                        )

                        PresetPushRow(
                            bankName = "Halyk ATM",
                            color = HalykGreen,
                            sampleText = "Снятие наличных 20 000 ₸ в банкомате Halyk. Карта *1092. Доступно: 48 000 ₸",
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
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_push_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.foundation.lazy.LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(listOf(
                                BankBrand.KASPI, BankBrand.HALYK, BankBrand.FREEDOM, BankBrand.FORTE,
                                BankBrand.BCC, BankBrand.JUSAN, BankBrand.EUBANK, BankBrand.HCB, BankBrand.SIMPLY
                            ).size) { idx ->
                                val b = listOf(
                                    BankBrand.KASPI, BankBrand.HALYK, BankBrand.FREEDOM, BankBrand.FORTE,
                                    BankBrand.BCC, BankBrand.JUSAN, BankBrand.EUBANK, BankBrand.HCB, BankBrand.SIMPLY
                                )[idx]
                                FilterChip(
                                    selected = selectedSimulatorBank == b,
                                    onClick = { selectedSimulatorBank = b },
                                    label = { Text(b.displayName.substringBefore(" ")) },
                                    shape = RoundedCornerShape(12.dp)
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
                            shape = RoundedCornerShape(16.dp),
                            enabled = customPushText.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simulate_push_btn")
                        ) {
                            Text(strings.btnSimulatePush)
                        }
                    }
                }
            }
        }

        // Statement Parser Module Card (Offline PDF & CSV)
        item {
            BentoCard(
                cornerSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "OFFLINE STATEMENT PARSER (PDF / CSV)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "100% offline parsing for Kaspi, Bereke, Freedom, Halyk, and CSV statements",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Primary Action: Pick Statement File from Device Storage
                    Button(
                        onClick = {
                            tactile.onClick()
                            filePickerLauncher.launch("*/*")
                        },
                        shape = M3ExpressiveShapes.Large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("pick_statement_file_btn")
                    ) {
                        Icon(imageVector = Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnSelectStatementFile, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
                            label = { Text("Kaspi Format") },
                            shape = M3ExpressiveShapes.Small
                        )
                        FilterChip(
                            selected = !selectedStatementBankKaspi,
                            onClick = { selectedStatementBankKaspi = false },
                            label = { Text("Universal CSV") },
                            shape = M3ExpressiveShapes.Small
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
                            shape = M3ExpressiveShapes.Medium,
                            modifier = Modifier.weight(1f).testTag("load_sample_statement_btn")
                        ) {
                            Text(strings.btnLoadSampleStatement)
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    statementText = clipText
                                }
                            },
                            shape = M3ExpressiveShapes.Medium,
                            modifier = Modifier.testTag("paste_clipboard_btn")
                        ) {
                            Text(strings.btnPasteClipboard)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = statementText,
                        onValueChange = { statementText = it },
                        placeholder = { Text("Paste CSV or statement rows here...") },
                        maxLines = 6,
                        shape = M3ExpressiveShapes.Large,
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
                        shape = M3ExpressiveShapes.Large,
                        enabled = statementText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("parse_statement_btn")
                    ) {
                        Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnParseTextStatement)
                    }

                    // Parsed Results Preview & Import
                    if (state.statementParseResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Surface(
                            shape = M3ExpressiveShapes.BentoCard,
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
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Surface(
                                        shape = M3ExpressiveShapes.Small,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AccountBalance,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = detectedBank,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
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
                                             Box(
                                                 modifier = Modifier
                                                     .size(28.dp)
                                                     .clip(CircleShape)
                                                     .background(catColor.copy(alpha = 0.15f)),
                                                 contentAlignment = Alignment.Center
                                             ) {
                                                 Icon(
                                                     imageVector = catIcon,
                                                     contentDescription = catName,
                                                     tint = catColor,
                                                     modifier = Modifier.size(16.dp)
                                                 )
                                             }
                                             Spacer(modifier = Modifier.width(10.dp))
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
                                                         fontSize = 11.sp,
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
                                             color = if (item.type == app.dapter.finance.domain.model.TransactionType.INCOME) IncomeEmerald else ExpenseRose
                                         )
                                    }
                                }

                                if (state.statementParseResults.size > 6) {
                                    TextButton(
                                        onClick = { showAllParsed = !showAllParsed },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(
                                            text = if (showAllParsed) strings.btnShowFewer else "${strings.btnShowAll} (${state.statementParseResults.size})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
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
                                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                            shape = M3ExpressiveShapes.Small
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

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
                                        shape = M3ExpressiveShapes.Medium
                                    ) {
                                        Text(strings.btnClear)
                                    }

                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onImportParsedTransactions(targetId)
                                        },
                                        shape = M3ExpressiveShapes.Medium,
                                        modifier = Modifier.testTag("confirm_import_btn")
                                    ) {
                                        Text("${strings.btnImportAll} (${state.statementParseResults.size})")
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
fun BankChip(name: String, pkg: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = color
            )
            Text(
                text = pkg,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PresetPushRow(
    bankName: String,
    color: Color,
    sampleText: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = color,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = bankName.take(1),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = sampleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = LocalAppStrings.current.btnRun,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
