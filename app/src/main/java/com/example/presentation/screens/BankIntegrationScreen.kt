package com.example.presentation.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BankBrand
import com.example.presentation.components.BentoCard
import com.example.presentation.components.formatKzt
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.ForteMaroon
import com.example.ui.theme.FreedomTeal
import com.example.ui.theme.HalykGreen
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.KaspiRed

@Composable
fun BankIntegrationScreen(
    state: MainUiState,
    onSimulatePush: (BankBrand, String) -> Unit,
    onParseStatement: (String, Boolean) -> Unit,
    onImportParsedTransactions: (Long) -> Unit,
    onClearParsedResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tactile = rememberTactileFeedback()
    var customPushText by remember { mutableStateOf("") }
    var selectedSimulatorBank by remember { mutableStateOf(BankBrand.KASPI) }

    var statementText by remember { mutableStateOf("") }
    var selectedStatementBankKaspi by remember { mutableStateOf(true) }
    var selectedTargetAccountId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))

            // 100% Offline & Zero Telemetry Badge Card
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
                                text = "NOTIFICATION LISTENER SERVICE",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Background push regex parser",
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Monitored Banks Chips
                    Text(
                        text = "Monitored packages:",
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
                        BankChip(name = "Kaspi", pkg = "kz.kaspi.mobile", color = KaspiRed)
                        BankChip(name = "Halyk", pkg = "kz.halykbank.mobile", color = HalykGreen)
                        BankChip(name = "Freedom", pkg = "kz.ffin.bank", color = FreedomTeal)
                        BankChip(name = "Forte", pkg = "kz.forte.app", color = ForteMaroon)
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
                        Text("Open Android Notification Access Settings")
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
                            bankName = "Kaspi",
                            color = KaspiRed,
                            sampleText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.KASPI, "Списание: 14 500 ₸, Magnum Daily. Карта *4412")
                            }
                        )

                        PresetPushRow(
                            bankName = "Halyk",
                            color = HalykGreen,
                            sampleText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.HALYK, "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092")
                            }
                        )

                        PresetPushRow(
                            bankName = "Freedom",
                            color = FreedomTeal,
                            sampleText = "Pokupka: 5 600 KZT, Galmart, Karta *7788",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FREEDOM, "Pokupka: 5 600 KZT, Galmart, Karta *7788")
                            }
                        )

                        PresetPushRow(
                            bankName = "Forte",
                            color = ForteMaroon,
                            sampleText = "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344",
                            onClick = {
                                tactile.onSuccess()
                                onSimulatePush(BankBrand.FORTE, "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344")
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(BankBrand.KASPI, BankBrand.HALYK, BankBrand.FREEDOM, BankBrand.FORTE).forEach { b ->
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
                            modifier = Modifier.testTag("simulate_push_btn")
                        ) {
                            Text("Simulate")
                        }
                    }
                }
            }
        }

        // Statement Parser Module Card
        item {
            BentoCard(
                cornerSize = 30.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "BANK STATEMENT PARSER (CSV / TABULAR)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Batch import statements from Kaspi, Halyk or CSV exports",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedStatementBankKaspi,
                            onClick = { selectedStatementBankKaspi = true },
                            label = { Text("Kaspi Statement") },
                            shape = RoundedCornerShape(14.dp)
                        )
                        FilterChip(
                            selected = !selectedStatementBankKaspi,
                            onClick = { selectedStatementBankKaspi = false },
                            label = { Text("Universal CSV") },
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Quick Load Sample Statement Button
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("load_sample_statement_btn")
                    ) {
                        Text("Load Sample Statement Data")
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = statementText,
                        onValueChange = { statementText = it },
                        placeholder = { Text("Paste CSV or statement rows here...") },
                        maxLines = 6,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("statement_input_field")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (statementText.isNotBlank()) {
                                tactile.onClick()
                                onParseStatement(statementText, selectedStatementBankKaspi)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        enabled = statementText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("parse_statement_btn")
                    ) {
                        Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Parse Statement")
                    }

                    // Parsed Results Preview & Import
                    if (state.statementParseResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "PARSED TRANSACTIONS (${state.statementParseResults.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                state.statementParseResults.take(4).forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.date}: ${item.merchant}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatKzt(item.amount),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (item.type == com.example.domain.model.TransactionType.INCOME) IncomeEmerald else ExpenseRose
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Select target account for import
                                val targetId = selectedTargetAccountId ?: state.accounts.firstOrNull()?.id ?: 1L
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
                                        Text("Clear")
                                    }

                                    Button(
                                        onClick = {
                                            tactile.onSuccess()
                                            onImportParsedTransactions(targetId)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("confirm_import_btn")
                                    ) {
                                        Text("Import ${state.statementParseResults.size} Items")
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
                    text = "Test",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
