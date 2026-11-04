package app.dapter.finance.presentation.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.FiscalQrParser
import app.dapter.finance.domain.parser.ImageCaptureSource
import app.dapter.finance.domain.parser.ReceiptAnalysisResult
import app.dapter.finance.domain.parser.ReceiptImageAnalyzer
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.viewmodel.MainUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReceiptLineItem(
    val name: String,
    val price: Double
)

/**
 * Material 3 Expressive Receipt Scanner screen.
 * Supports camera capture, gallery import, raw OFD QR / text parsing via FiscalQrParser,
 * structured preview with line items, and one-tap transaction creation.
 */
@Composable
fun ReceiptScannerScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveTransaction: (Transaction) -> Unit = {},
    analyzer: ReceiptImageAnalyzer = remember { DefaultReceiptImageAnalyzer() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawInput by rememberSaveable { mutableStateOf("") }
    var merchant by rememberSaveable { mutableStateOf("Чек покупки") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var parsedTimestamp by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var fiscalSign by rememberSaveable { mutableStateOf<String?>(null) }
    var lineItems by remember { mutableStateOf<List<ReceiptLineItem>>(emptyList()) }
    var captureStatus by remember { mutableStateOf<String?>(null) }

    var selectedAccountId by rememberSaveable {
        mutableStateOf<Long?>(state.selectedAccountId ?: state.accounts.firstOrNull()?.id)
    }
    var selectedCategoryId by rememberSaveable {
        val expenseCats = state.categories.filter { it.type == TransactionType.EXPENSE }
        mutableStateOf<Long?>(expenseCats.firstOrNull()?.id ?: state.categories.firstOrNull()?.id)
    }

    val parseInput: (String) -> Unit = { text ->
        val trimmed = text.trim()
        val fiscalQr = FiscalQrParser.parse(trimmed)

        var totalAmt = fiscalQr?.totalAmount ?: 0.0
        var ts = fiscalQr?.timestamp ?: System.currentTimeMillis()
        var fSign = fiscalQr?.fiscalSign
        var detectedMerchant = ""
        val extractedItems = mutableListOf<ReceiptLineItem>()

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val priceRegex = Regex("""^(.*?)(?:\s+|\.{2,}|…)([0-9]+(?:[\.,][0-9]{1,2})?)\s*(?:₸|тг|тенге|kzt)?$""", RegexOption.IGNORE_CASE)

        for (line in lines) {
            if (line.startsWith("http://") || line.startsWith("https://") || line.contains("?t=") || line.contains("&s=")) {
                continue
            }
            val match = priceRegex.find(line)
            if (match != null) {
                val namePart = match.groupValues[1].trim()
                val priceVal = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: 0.0

                val isSummary = namePart.contains("ИТОГО", ignoreCase = true) ||
                        namePart.contains("СУММА", ignoreCase = true) ||
                        namePart.contains("ИТОГ", ignoreCase = true) ||
                        namePart.contains("TOTAL", ignoreCase = true)

                if (isSummary) {
                    if (totalAmt == 0.0) {
                        totalAmt = priceVal
                    }
                } else if (namePart.isNotBlank() && priceVal > 0.0) {
                    extractedItems.add(ReceiptLineItem(namePart, priceVal))
                }
            } else {
                if (detectedMerchant.isBlank()) {
                    val clean = line.replace("\"", "").replace("'", "")
                    if (!clean.contains("ЧЕК", ignoreCase = true) &&
                        !clean.contains("ФИСКАЛЬНЫЙ", ignoreCase = true) &&
                        !clean.contains("ПРОДАЖА", ignoreCase = true) &&
                        clean.length in 3..60
                    ) {
                        detectedMerchant = line
                    }
                }
            }
        }

        if (totalAmt == 0.0 && extractedItems.isNotEmpty()) {
            totalAmt = extractedItems.sumOf { it.price }
        }

        if (detectedMerchant.isNotBlank()) {
            merchant = detectedMerchant
        } else if (fiscalQr != null) {
            merchant = "Фискальный чек"
        }

        if (totalAmt > 0.0) {
            amountText = if (totalAmt % 1.0 == 0.0) totalAmt.toLong().toString() else totalAmt.toString()
        }
        parsedTimestamp = ts
        fiscalSign = fSign
        lineItems = extractedItems

        // Automatic category inference
        val predictedCategoryName = CategoryClassifier.guessCategoryName(
            merchant = merchant,
            rawDetails = trimmed,
            type = TransactionType.EXPENSE,
            customCategories = state.categories
        )
        val matchedCategory = state.categories.find {
            it.name.equals(predictedCategoryName, ignoreCase = true)
        }
        if (matchedCategory != null) {
            selectedCategoryId = matchedCategory.id
        }
    }

    val handleResult: (ReceiptAnalysisResult) -> Unit = { result ->
        if (result.fiscalQr != null) {
            val payload = result.qrPayload ?: result.rawText
            rawInput = payload
            parseInput(payload)
            val fq = result.fiscalQr
            if (fq.totalAmount > 0.0) {
                amountText = if (fq.totalAmount % 1.0 == 0.0) fq.totalAmount.toLong().toString() else fq.totalAmount.toString()
            }
            if (fq.timestamp > 0L) {
                parsedTimestamp = fq.timestamp
            }
            if (!fq.fiscalSign.isNullOrBlank()) {
                fiscalSign = fq.fiscalSign
            }
            if (merchant.isBlank() || merchant == "Чек покупки") {
                merchant = "Фискальный чек"
            }
        } else {
            rawInput = result.rawText
            parseInput(result.rawText)
        }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            captureStatus = "Чек сфотографирован"
            scope.launch {
                val result = analyzer.analyzeBitmap(bitmap, ImageCaptureSource.CAMERA)
                handleResult(result)
            }
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            captureStatus = "Чек загружен из галереи"
            scope.launch {
                val result = analyzer.analyzeUri(context, uri, ImageCaptureSource.GALLERY)
                handleResult(result)
            }
        }
    }


    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.forLanguageTag("ru")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .testTag("receipt_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Сканер чеков",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Распознавание OFD QR и чеков покупок",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Screen Body
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Capture Buttons Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ElevatedCard(
                        onClick = { cameraLauncher.launch(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_scan_camera_btn"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Камера",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    ElevatedCard(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_scan_gallery_btn"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Галерея",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Capture Status if present
            captureStatus?.let { status ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Raw QR & Text Input Card
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "OFD QR или текст чека",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = rawInput,
                            onValueChange = { rawInput = it },
                            label = { Text("Вставьте QR URL (t=...&s=...) или строки позиций") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .testTag("receipt_raw_input"),
                            shape = RoundedCornerShape(14.dp),
                            maxLines = 4
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { parseInput(rawInput) },
                                enabled = rawInput.isNotBlank(),
                                modifier = Modifier.testTag("receipt_parse_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Распознать")
                            }
                        }
                    }
                }
            }

            // Structured Preview Card
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Данные чека",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            // Formatted parsed date
                            Text(
                                text = dateFormat.format(Date(parsedTimestamp)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("receipt_date_text")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Hero Amount Input
                        Text(
                            text = "СУММА К ОПЛАТЕ",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            label = { Text("Итоговая сумма (₸)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_amount_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Merchant Input
                        Text(
                            text = "МАГАЗИН / ОРГАНИЗАЦИЯ",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = merchant,
                            onValueChange = { merchant = it },
                            label = { Text("Название магазина") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_merchant_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        // Extracted Line Items List
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "ПОЗИЦИИ ЧЕКА (${lineItems.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_items_list"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            if (lineItems.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = "Позиции не извлечены (сумма задана вручную или из QR)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    lineItems.forEachIndexed { index, item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${MoneyMath.formatMoney(item.price)} ₸",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (index < lineItems.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Target Account Selector Chips
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "СЧЁТ ОПЛАТЫ",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.accounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("receipt_account_chip_${acc.id}")
                                )
                            }
                        }

                        // Category Selector Chips
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "КАТЕГОРИЯ РАСХОДА",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        val expenseCategories = state.categories.filter { it.type == TransactionType.EXPENSE }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(expenseCategories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = selectedCategoryId == cat.id,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = { Text(cat.name) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("receipt_category_chip_${cat.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Save CTA Button
            item {
                val parsedAmt = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
                val canSave = parsedAmt > 0.0 && selectedAccountId != null && selectedCategoryId != null

                Button(
                    onClick = {
                        val accId = selectedAccountId ?: return@Button
                        val catId = selectedCategoryId ?: return@Button
                        val acc = state.accounts.find { it.id == accId }

                        val noteText = buildString {
                            if (lineItems.isNotEmpty()) {
                                append(lineItems.joinToString(", ") { "${it.name}: ${MoneyMath.formatMoney(it.price)} ₸" })
                            }
                            if (fiscalSign != null) {
                                if (isNotEmpty()) append(" | ")
                                append("ФП: $fiscalSign")
                            }
                        }

                        val tx = Transaction(
                            id = 0,
                            accountId = accId,
                            amount = parsedAmt,
                            currency = acc?.currency ?: "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = catId,
                            merchant = merchant.ifBlank { "Чек покупки" },
                            timestamp = parsedTimestamp,
                            note = noteText,
                            tags = listOf("receipt", "scanner")
                        )
                        onSaveTransaction(tx)
                        onBack()
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("receipt_create_tx_btn"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (parsedAmt > 0.0) "Создать транзакцию • ${MoneyMath.formatMoney(parsedAmt)} ₸"
                        else "Создать транзакцию",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
