package app.dapter.finance.presentation.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import app.dapter.finance.core.ai.categorization.AiCategorySuggestion
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.isDapterDarkTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalView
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
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.SETTLED_CHECK_HOLD_MS
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expressiveBounce
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun InboxZeroSwipeDialog(
    unreviewedTransactions: List<Transaction>,
    categories: List<Category>,
    onConfirmCategory: (Transaction) -> Unit,
    onChangeCategory: (Transaction, Category) -> Unit,
    onExcludeTransaction: (Transaction) -> Unit,
    onDismiss: () -> Unit,
    onSuggestAiCategory: (suspend (Transaction) -> AiCategorySuggestion?)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

        PredictiveBackHandler(enabled = true) { progressFlow ->
            try {
                progressFlow.collect { backEvent ->
                    predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
                }
                predictiveBackProgress = 0f
                onDismiss()
            } catch (_: CancellationException) {
                predictiveBackProgress = 0f
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val backScale = 1f - (0.06f * predictiveBackProgress)
                    scaleX = backScale
                    scaleY = backScale
                    alpha = 1f - (0.15f * predictiveBackProgress)
                },
            color = MaterialTheme.colorScheme.background
        ) {
            InboxZeroSwipeContent(
                transactions = unreviewedTransactions,
                categories = categories,
                onConfirm = onConfirmCategory,
                onChange = onChangeCategory,
                onExclude = onExcludeTransaction,
                onClose = onDismiss,
                onSuggestAiCategory = onSuggestAiCategory,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InboxZeroSwipeContent(
    transactions: List<Transaction>,
    categories: List<Category>,
    onConfirm: (Transaction) -> Unit,
    onChange: (Transaction, Category) -> Unit,
    onExclude: (Transaction) -> Unit,
    onClose: () -> Unit,
    onSuggestAiCategory: (suspend (Transaction) -> AiCategorySuggestion?)? = null,
) {
    val haptic = rememberTactileFeedback()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var processedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    val performConfirmHaptic = {
        haptic.onSuccess()
        val hapticConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(hapticConstant)
    }

    val performExcludeHaptic = {
        haptic.onDelete()
        val hapticConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(hapticConstant)
    }

    val remainingTransactions = remember(transactions, processedIds) {
        transactions.filter { it.id !in processedIds }
    }
    val remainingCount = remainingTransactions.size
    val currentTx = remainingTransactions.firstOrNull()

    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var resetJob by remember { mutableStateOf<Job?>(null) }
    var settledBurstTick by remember { mutableIntStateOf(0) }
    var showSettledBurst by remember { mutableStateOf(false) }

    LaunchedEffect(settledBurstTick) {
        if (settledBurstTick > 0) {
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
                showSettledBurst = true
                delay(SETTLED_CHECK_HOLD_MS)
                showSettledBurst = false
            } else {
                showSettledBurst = false
            }
        }
    }

    val advanceCard: (Long) -> Unit = { processedTxId ->
        resetJob?.cancel()
        resetJob = null
        dragOffsetX = 0f
        dragOffsetY = 0f
        processedIds = processedIds + processedTxId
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = "🗂️ Inbox Zero Swipe",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (remainingCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$remainingCount",
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showSettledBurst,
                    enter = fadeIn(ExpressiveMotionTokens.effectsTween(120)),
                    exit = fadeOut(ExpressiveMotionTokens.effectsTween(180))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(8.dp))
                        InboxZeroSettledMorphBadge(
                            morphKey = settledBurstTick,
                            size = 24.dp
                        )
                    }
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("inbox_zero_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Закрыть")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (currentTx != null) {
            val strings = LocalAppStrings.current
            val isDark = isDapterDarkTheme()
            var aiSuggestion by remember(currentTx.id) { mutableStateOf<AiCategorySuggestion?>(null) }
            LaunchedEffect(currentTx.id, onSuggestAiCategory) {
                aiSuggestion = if (onSuggestAiCategory != null) {
                    runCatching { onSuggestAiCategory(currentTx) }.getOrNull()
                } else {
                    null
                }
            }

            Text(
                text = when (strings.language) {
                    AppLanguage.KAZAKH -> "Орбитадағы санатқа сүйреңіз • жоғары: жасыру"
                    AppLanguage.RUSSIAN -> "Перетяните в категорию на орбите • вверх: скрыть"
                    AppLanguage.ENGLISH -> "Drag to a category on orbit • swipe up to hide"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // One-tap AI Suggestion Pill (applies category + auto-learns merchant rule via LearnCategoryUseCase)
            val activeSuggestion = aiSuggestion
            if (activeSuggestion != null && activeSuggestion.suggestedCategory.id != currentTx.categoryId) {
                Spacer(modifier = Modifier.height(8.dp))
                val catColor = CategoryVisualRegistry.getColor(activeSuggestion.suggestedCategory.colorHex)
                val catBg = CategoryVisualRegistry.getContainerColor(
                    catColor,
                    MaterialTheme.colorScheme.surfaceContainer,
                    isDark,
                )
                val localizedCatName = strings.localizeCategory(activeSuggestion.suggestedCategory.name)
                Surface(
                    onClick = {
                        performConfirmHaptic()
                        settledBurstTick++
                        onChange(currentTx, activeSuggestion.suggestedCategory)
                        advanceCard(currentTx.id)
                    },
                    shape = PillShape,
                    color = catBg,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("inbox_zero_ai_suggestion_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "AI: $localizedCatName • Қолдану және есте сақтау"
                                AppLanguage.RUSSIAN -> "ИИ: $localizedCatName • Применить и запомнить"
                                AppLanguage.ENGLISH -> "AI: $localizedCatName • Apply & learn"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val inboxStrings = app.dapter.finance.presentation.localization.LocalAppStrings.current
            val inboxLocale = remember(inboxStrings.language) { Locale.forLanguageTag(inboxStrings.language.code) }
            val currentCat = categories.find { it.id == currentTx.categoryId }
            val formatter = remember(inboxLocale) { NumberFormat.getNumberInstance(inboxLocale) }
            val amountStr = remember(currentTx.amount, formatter) { formatter.format(currentTx.amount) }
            val dateFormat = remember(inboxLocale) { SimpleDateFormat("dd MMMM, HH:mm", inboxLocale) }
            val dateStr = remember(currentTx.timestamp, dateFormat) {
                dateFormat.format(Date(currentTx.timestamp))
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
                val orbitColor = MaterialTheme.colorScheme.outlineVariant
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
                val excludeScale by animateFloatAsState(
                    targetValue = if (isExcludeTargeted) 1.15f else 1.0f,
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    label = "excludeScale"
                )

                Surface(
                    shape = SubCardShape,
                    color = if (isExcludeTargeted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (isExcludeTargeted) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer,
                    border = if (isExcludeTargeted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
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
                            tint = if (isExcludeTargeted) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Скрыть (Exclude)",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = if (isExcludeTargeted) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                // 3. Central Transaction Card (rendered at zIndex 1f)
                val suggestedColor = remember(currentCat) { CategoryVisualRegistry.getColor(currentCat?.colorHex) }
                val suggestedIcon = remember(currentCat) { CategoryVisualRegistry.getIcon(currentCat?.iconName) }
                val targetCatColor = targetCategory?.let { CategoryVisualRegistry.getColor(it.colorHex) }

                val cardBorder = when {
                    targetCatColor != null -> BorderStroke(2.5.dp, targetCatColor)
                    isExcludeTargeted -> BorderStroke(2.5.dp, MaterialTheme.colorScheme.error)
                    else -> null
                }
                val snapBackSpec = ExpressiveMotionTokens.defaultSpatial<Float>()

                Card(
                    shape = DapterShapes.largeIncreased,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = cardBorder,
                    elevation = CardDefaults.cardElevation(defaultElevation = if (targetCategory != null) 10.dp else 4.dp),
                    modifier = Modifier
                        .zIndex(5f)
                        .size(width = 180.dp, height = 146.dp)
                        .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
                        .rotate(dragOffsetX / 35f)
                        .testTag("inbox_zero_card")
                        .pointerInput(currentTx.id, snapBackSpec) {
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
                                            performExcludeHaptic()
                                            onExclude(currentTx)
                                            advanceCard(currentTx.id)
                                        }
                                        dropTarget != null -> {
                                            performConfirmHaptic()
                                            settledBurstTick++
                                            onChange(currentTx, dropTarget)
                                            advanceCard(currentTx.id)
                                        }
                                        else -> {
                                            resetJob?.cancel()
                                            resetJob = scope.launch {
                                                coroutineScope {
                                                    launch {
                                                        animate(
                                                            initialValue = dragOffsetX,
                                                            targetValue = 0f,
                                                            animationSpec = snapBackSpec
                                                        ) { v, _ -> dragOffsetX = v }
                                                    }
                                                    launch {
                                                        animate(
                                                            initialValue = dragOffsetY,
                                                            targetValue = 0f,
                                                            animationSpec = snapBackSpec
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
                                                    animationSpec = snapBackSpec
                                                ) { v, _ -> dragOffsetX = v }
                                            }
                                            launch {
                                                animate(
                                                    initialValue = dragOffsetY,
                                                    targetValue = 0f,
                                                    animationSpec = snapBackSpec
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
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp).tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = DapterShapes.extraSmall,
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
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inbox_zero_merchant")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "-$amountStr ${currentTx.currency}",
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inbox_zero_amount")
                            )
                        }

                        // Bottom: Suggested category pill
                        Surface(
                            shape = SubCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                            performConfirmHaptic()
                            settledBurstTick++
                            onChange(currentTx, category)
                            advanceCard(currentTx.id)
                        },
                        modifier = Modifier.offset {
                            IntOffset(catX.roundToInt(), catY.roundToInt())
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons for one-tap actions
            val excludeInteractionSource = remember { MutableInteractionSource() }
            val changeInteractionSource = remember { MutableInteractionSource() }
            val confirmInteractionSource = remember { MutableInteractionSource() }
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
                        performExcludeHaptic()
                        onExclude(currentTx)
                        advanceCard(currentTx.id)
                    },
                    interactionSource = excludeInteractionSource,
                    modifier = Modifier
                        .size(52.dp)
                        .expressiveBounce(interactionSource = excludeInteractionSource)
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
                    interactionSource = changeInteractionSource,
                    modifier = Modifier
                        .size(52.dp)
                        .expressiveBounce(interactionSource = changeInteractionSource)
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
                        performConfirmHaptic()
                        settledBurstTick++
                        onConfirm(currentTx)
                        advanceCard(currentTx.id)
                    },
                    interactionSource = confirmInteractionSource,
                    modifier = Modifier
                        .size(60.dp)
                        .expressiveBounce(interactionSource = confirmInteractionSource)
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
                        modifier = Modifier.testTag("settled_check_overlay"),
                        contentAlignment = Alignment.Center
                    ) {
                        InboxZeroSettledMorphBadge(
                            morphKey = "inbox_zero_complete",
                            size = 80.dp,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "🎉 Inbox Zero!",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Все неразобранные операции проверены и разложены по полочкам.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onClose,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Отлично", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // Quick category picker dialog (fallback for change button)
    if (showCategoryPicker && currentTx != null) {
        ExpressiveDialog(
            onDismissRequest = { showCategoryPicker = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Выберите категорию",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    categories.forEachIndexed { idx, cat ->
                        val catColor = remember(cat.colorHex) { CategoryVisualRegistry.getColor(cat.colorHex) }
                        val catIcon = remember(cat.iconName) { CategoryVisualRegistry.getIcon(cat.iconName) }
                        val itemShape = listItemPositionShape(
                            resolveListItemPosition(idx, categories.size),
                            outerRadius = 24.dp,
                            innerRadius = 6.dp
                        )
                        Surface(
                            onClick = {
                                performConfirmHaptic()
                                settledBurstTick++
                                onChange(currentTx, cat)
                                showCategoryPicker = false
                                advanceCard(currentTx.id)
                            },
                            shape = itemShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = catIcon,
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCategoryPicker = false },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(LocalAppStrings.current.cancelWord)
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxZeroSettledMorphBadge(
    morphKey: Any?,
    size: Dp,
    containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    modifier: Modifier = Modifier
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val scale = remember(morphKey) { Animatable(if (animatorsEnabled) 0.65f else 1f) }
    val checkScale = remember(morphKey) { Animatable(if (animatorsEnabled) 0.4f else 1f) }
    val spatialSpec = ExpressiveMotionTokens.fastSpatial<Float>()

    LaunchedEffect(morphKey, animatorsEnabled) {
        if (animatorsEnabled) {
            scale.snapTo(0.65f)
            checkScale.snapTo(0.4f)
            coroutineScope {
                launch {
                    scale.animateTo(
                        targetValue = 1f,
                        animationSpec = spatialSpec
                    )
                }
                launch {
                    checkScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spatialSpec
                    )
                }
            }
        } else {
            scale.snapTo(1f)
            checkScale.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(containerColor)
            .testTag("settled_check_badge"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(size * 0.58f)
                .graphicsLayer {
                    scaleX = checkScale.value
                    scaleY = checkScale.value
                }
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
        animationSpec = ExpressiveMotionTokens.fastSpatial(),
        label = "bubbleScale"
    )

    val surfaceColor = when {
        isTargeted -> MaterialTheme.colorScheme.primaryContainer
        isSuggested -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val iconColor = when {
        isTargeted -> MaterialTheme.colorScheme.onPrimaryContainer
        isSuggested -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val bubbleBorder = when {
        isTargeted -> BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
        isSuggested -> BorderStroke(2.dp, catColor)
        else -> null
    }
    val elevation = if (isTargeted) 12.dp else if (isSuggested) 4.dp else 2.dp

    Column(
        modifier = modifier
            .zIndex(2f)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(SubCardShape)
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
            border = bubbleBorder,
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
            color = if (isTargeted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = diameter + 18.dp)
        )
    }
}
