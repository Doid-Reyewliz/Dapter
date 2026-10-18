package app.dapter.finance.presentation.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.rememberTactileFeedback
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun InboxZeroSwipeDialog(
    unreviewedTransactions: List<Transaction>,
    categories: List<Category>,
    onConfirmCategory: (Transaction) -> Unit,
    onChangeCategory: (Transaction, Category) -> Unit,
    onExcludeTransaction: (Transaction) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            InboxZeroSwipeContent(
                transactions = unreviewedTransactions,
                categories = categories,
                onConfirm = onConfirmCategory,
                onChange = onChangeCategory,
                onExclude = onExcludeTransaction,
                onClose = onDismiss
            )
        }
    }
}

@Composable
fun InboxZeroSwipeContent(
    transactions: List<Transaction>,
    categories: List<Category>,
    onConfirm: (Transaction) -> Unit,
    onChange: (Transaction, Category) -> Unit,
    onExclude: (Transaction) -> Unit,
    onClose: () -> Unit
) {
    val haptic = rememberTactileFeedback()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var currentIndex by remember { mutableIntStateOf(0) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    val remainingCount = (transactions.size - currentIndex).coerceAtLeast(0)
    val currentTx = if (currentIndex < transactions.size) transactions[currentIndex] else null

    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var resetJob by remember { mutableStateOf<Job?>(null) }

    val advanceCard = {
        resetJob?.cancel()
        resetJob = null
        dragOffsetX = 0f
        dragOffsetY = 0f
        currentIndex++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🗂️ Inbox Zero Swipe",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (remainingCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$remainingCount",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("inbox_zero_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Закрыть")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (currentTx != null) {
            Text(
                text = "Перетяните в категорию на орбите • вверх: скрыть",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            val currentCat = categories.find { it.id == currentTx.categoryId }
            val formatter = remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-KZ")) }
            val amountStr = remember(currentTx.amount) { formatter.format(currentTx.amount) }
            val dateStr = remember(currentTx.timestamp) {
                SimpleDateFormat("dd MMMM, HH:mm", Locale.forLanguageTag("ru-KZ")).format(Date(currentTx.timestamp))
            }

            val categoryCount = categories.size
            val bubbleDiameter = when {
                categoryCount <= 6 -> 46.dp
                categoryCount <= 8 -> 44.dp
                categoryCount <= 12 -> 40.dp
                categoryCount <= 16 -> 36.dp
                else -> 32.dp
            }
            val iconSize = when {
                categoryCount <= 6 -> 20.dp
                categoryCount <= 8 -> 19.dp
                categoryCount <= 12 -> 18.dp
                categoryCount <= 16 -> 16.dp
                else -> 14.dp
            }
            val fontSize = when {
                categoryCount <= 6 -> 10.sp
                categoryCount <= 8 -> 9.5.sp
                categoryCount <= 12 -> 9.sp
                categoryCount <= 16 -> 8.sp
                else -> 7.sp
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("inbox_zero_arena"),
                contentAlignment = Alignment.Center
            ) {
                val arenaWidthDp = maxWidth
                val arenaHeightDp = maxHeight

                // Adaptive ellipse radii ensuring >= 20dp card clearance across viewports
                val rxDp = ((arenaWidthDp - bubbleDiameter - 12.dp) / 2f).coerceIn(135.dp, 175.dp)
                val ryDp = ((arenaHeightDp - bubbleDiameter - 52.dp) / 2f).coerceIn(150.dp, 215.dp)
                val rxPx = with(density) { rxDp.toPx() }
                val ryPx = with(density) { ryDp.toPx() }

                val angleStep = if (categoryCount > 0) (2 * Math.PI) / categoryCount else 0.0
                // Shift startAngle by + (angleStep / 2) to clear 12 o'clock for the Exclude target guide
                val startAngle = -Math.PI / 2.0 + (if (categoryCount > 0) Math.PI / categoryCount else 0.0)

                // Proximity hit-testing helper evaluated synchronously
                fun findTargetCategory(x: Float, y: Float): Category? {
                    val dragDist = hypot(x, y)
                    val minDragDistPx = with(density) { 35.dp.toPx() }
                    val hitRadiusPx = with(density) { 85.dp.toPx() }

                    val isUpwardExclude = y < -with(density) { 100.dp.toPx() } &&
                            kotlin.math.abs(x) < with(density) { 55.dp.toPx() }

                    if (dragDist < minDragDistPx || isUpwardExclude) {
                        return null
                    }
                    var bestCat: Category? = null
                    var bestDist = Float.MAX_VALUE
                    categories.forEachIndexed { i, cat ->
                        val angle = startAngle + i * angleStep
                        val cx = (rxPx * Math.cos(angle)).toFloat()
                        val cy = (ryPx * Math.sin(angle)).toFloat()
                        val d = hypot(x - cx, y - cy)
                        if (d < bestDist) {
                            bestDist = d
                            bestCat = cat
                        }
                    }
                    return if (bestDist <= hitRadiusPx) bestCat else null
                }

                val isExcludeTargeted by remember(density) {
                    derivedStateOf {
                        dragOffsetY < -with(density) { 100.dp.toPx() } &&
                            kotlin.math.abs(dragOffsetX) < with(density) { 70.dp.toPx() }
                    }
                }

                val targetCategory by remember(categories, rxPx, ryPx, density, startAngle, angleStep) {
                    derivedStateOf {
                        if (isExcludeTargeted) null else findTargetCategory(dragOffsetX, dragOffsetY)
                    }
                }

                // Tactile feedback on entering a category target zone
                LaunchedEffect(targetCategory?.id) {
                    if (targetCategory != null) {
                        haptic.onToggle()
                    }
                }

                LaunchedEffect(isExcludeTargeted) {
                    if (isExcludeTargeted) {
                        haptic.onToggle()
                    }
                }

                // 1. Subtle orbital ring background
                val orbitColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                Canvas(
                    modifier = Modifier.size(
                        width = rxDp * 2,
                        height = ryDp * 2
                    )
                ) {
                    drawOval(
                        color = orbitColor,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    )
                }

                // 2. Top Exclude Target Guide
                val excludeRed = Color(0xFFEF4444)
                val excludeScale by animateFloatAsState(
                    targetValue = if (isExcludeTargeted) 1.15f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "excludeScale"
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isExcludeTargeted) excludeRed else excludeRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, excludeRed.copy(alpha = if (isExcludeTargeted) 1.0f else 0.4f)),
                    shadowElevation = if (isExcludeTargeted) 8.dp else 0.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .graphicsLayer {
                            scaleX = excludeScale
                            scaleY = excludeScale
                        }
                        .testTag("inbox_zero_exclude_target")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = if (isExcludeTargeted) Color.White else excludeRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Скрыть (Exclude)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isExcludeTargeted) Color.White else excludeRed
                        )
                    }
                }

                // 3. Central Transaction Card (rendered at zIndex 1f)
                val suggestedColor = remember(currentCat) { CategoryVisualRegistry.getColor(currentCat?.colorHex) }
                val suggestedIcon = remember(currentCat) { CategoryVisualRegistry.getIcon(currentCat?.iconName) }
                val targetCatColor = targetCategory?.let { CategoryVisualRegistry.getColor(it.colorHex) }

                val cardBorderColor = targetCatColor
                    ?: if (isExcludeTargeted) excludeRed else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                val cardBorderWidth = if (targetCategory != null || isExcludeTargeted) 2.5.dp else 1.dp

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(cardBorderWidth, cardBorderColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (targetCategory != null) 10.dp else 4.dp),
                    modifier = Modifier
                        .zIndex(5f)
                        .size(width = 180.dp, height = 146.dp)
                        .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
                        .rotate(dragOffsetX / 35f)
                        .testTag("inbox_zero_card")
                        .pointerInput(currentTx.id) {
                            detectDragGestures(
                                onDragStart = {
                                    resetJob?.cancel()
                                    resetJob = null
                                },
                                onDragEnd = {
                                    val isExclude = dragOffsetY < -with(density) { 100.dp.toPx() } &&
                                        kotlin.math.abs(dragOffsetX) < with(density) { 70.dp.toPx() }
                                    val dropTarget = if (isExclude) null else findTargetCategory(dragOffsetX, dragOffsetY)

                                    when {
                                        isExclude -> {
                                            haptic.onDelete()
                                            onExclude(currentTx)
                                            advanceCard()
                                        }
                                        dropTarget != null -> {
                                            haptic.onSuccess()
                                            onChange(currentTx, dropTarget)
                                            advanceCard()
                                        }
                                        else -> {
                                            resetJob?.cancel()
                                            resetJob = scope.launch {
                                                coroutineScope {
                                                    launch {
                                                        animate(
                                                            initialValue = dragOffsetX,
                                                            targetValue = 0f,
                                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                        ) { v, _ -> dragOffsetX = v }
                                                    }
                                                    launch {
                                                        animate(
                                                            initialValue = dragOffsetY,
                                                            targetValue = 0f,
                                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                        ) { v, _ -> dragOffsetY = v }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    resetJob?.cancel()
                                    resetJob = scope.launch {
                                        coroutineScope {
                                            launch {
                                                animate(
                                                    initialValue = dragOffsetX,
                                                    targetValue = 0f,
                                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                ) { v, _ -> dragOffsetX = v }
                                            }
                                            launch {
                                                animate(
                                                    initialValue = dragOffsetY,
                                                    targetValue = 0f,
                                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                ) { v, _ -> dragOffsetY = v }
                                            }
                                        }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    dragOffsetY += dragAmount.y
                                }
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top row: Date & auto-push badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Авто-пуш",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }

                        // Middle: Merchant & Amount
                        Column(modifier = Modifier.padding(vertical = 1.dp)) {
                            Text(
                                text = currentTx.merchant,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inbox_zero_merchant")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "-$amountStr ${currentTx.currency}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 18.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("inbox_zero_amount")
                            )
                        }

                        // Bottom: Suggested category pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inbox_zero_suggested_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        imageVector = suggestedIcon,
                                        contentDescription = null,
                                        tint = suggestedColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = currentCat?.name ?: "Без категории",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Рекомендовано",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 4. Orbital Category Bubbles (rendered AFTER card, at zIndex 2f)
                categories.forEachIndexed { i, category ->
                    val angle = startAngle + i * angleStep
                    val catX = (rxPx * Math.cos(angle)).toFloat()
                    val catY = (ryPx * Math.sin(angle)).toFloat()
                    val isTargeted = (targetCategory?.id == category.id)
                    val isSuggested = (currentTx.categoryId == category.id)

                    CategoryRadialBubble(
                        category = category,
                        isTargeted = isTargeted,
                        isSuggested = isSuggested,
                        diameter = bubbleDiameter,
                        iconSize = iconSize,
                        fontSize = fontSize,
                        onClick = {
                            haptic.onSuccess()
                            onChange(currentTx, category)
                            advanceCard()
                        },
                        modifier = Modifier.offset {
                            IntOffset(catX.roundToInt(), catY.roundToInt())
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons for one-tap actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Button 1: Exclude
                IconButton(
                    onClick = {
                        haptic.onDelete()
                        onExclude(currentTx)
                        advanceCard()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .testTag("inbox_zero_exclude_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = "Исключить",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                // Button 2: Change category fallback dialog
                IconButton(
                    onClick = {
                        haptic.onToggle()
                        showCategoryPicker = true
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .testTag("inbox_zero_change_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Сменить категорию",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                // Button 3: Confirm suggested category
                IconButton(
                    onClick = {
                        haptic.onSuccess()
                        onConfirm(currentTx)
                        advanceCard()
                    },
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("inbox_zero_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Подтвердить",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else {
            // Completion Screen (Inbox Zero!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "🎉 Inbox Zero!",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Все неразобранные операции проверены и разложены по полочкам.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onClose,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Отлично")
                    }
                }
            }
        }
    }

    // Quick category picker dialog (fallback for change button)
    if (showCategoryPicker && currentTx != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCategoryPicker = false },
            title = { Text("Выберите категорию") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    categories.forEach { cat ->
                        Surface(
                            onClick = {
                                onChange(currentTx, cat)
                                showCategoryPicker = false
                                advanceCard()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun CategoryRadialBubble(
    category: Category,
    isTargeted: Boolean,
    isSuggested: Boolean,
    diameter: Dp,
    iconSize: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = remember(category.colorHex) { CategoryVisualRegistry.getColor(category.colorHex) }
    val catIcon = remember(category.iconName) { CategoryVisualRegistry.getIcon(category.iconName) }
    val targetScale = if (isTargeted) 1.35f else if (isSuggested) 1.08f else 1.0f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bubbleScale"
    )

    val surfaceColor = if (isTargeted) {
        catColor
    } else if (isSuggested) {
        catColor.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val iconColor = if (isTargeted) {
        Color.White
    } else {
        catColor
    }

    val borderColor = if (isTargeted) {
        Color.White
    } else if (isSuggested) {
        catColor
    } else {
        catColor.copy(alpha = 0.45f)
    }

    val borderWidth = if (isTargeted) 2.5.dp else if (isSuggested) 2.dp else 1.dp
    val elevation = if (isTargeted) 12.dp else if (isSuggested) 4.dp else 2.dp

    Column(
        modifier = modifier
            .zIndex(2f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag("inbox_zero_category_bubble_${category.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = surfaceColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = elevation,
            modifier = Modifier.size(diameter)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = catIcon,
                    contentDescription = category.name,
                    tint = iconColor,
                    modifier = Modifier.size(iconSize)
                )

                if (isSuggested && !isTargeted) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(catColor)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = category.name,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = fontSize,
                fontWeight = if (isTargeted || isSuggested) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isTargeted) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = diameter + 18.dp)
        )
    }
}
