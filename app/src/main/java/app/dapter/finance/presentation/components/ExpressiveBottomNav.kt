package app.dapter.finance.presentation.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.ActionFabShape
import app.dapter.finance.ui.theme.BottomNavItemPillShape
import app.dapter.finance.ui.theme.BottomNavPillShape
import app.dapter.finance.ui.theme.DapterTheme

/**
 * Pure mathematical functions for continuous bottom navigation indicator synchronization,
 * rubber-band edge damping, and velocity-aware target tab resolution.
 */
object NavigationSyncMath {
    fun computeTabActiveWeight(progress: Float, tabIndex: Int): Float {
        if (progress.isNaN()) return 0f
        return (1.0f - abs(progress - tabIndex.toFloat())).coerceIn(0.0f, 1.0f)
    }

    fun computeSelectedTabIndex(progress: Float, tabCount: Int = 4): Int {
        if (progress.isNaN() || tabCount <= 0) return 0
        return progress.roundToInt().coerceIn(0, tabCount - 1)
    }

    fun computeDampedProgress(rawProgress: Float, maxIndex: Float = 3f): Float {
        return when {
            rawProgress < 0f -> {
                val overflow = -rawProgress
                -0.35f * ln(1f + overflow)
            }
            rawProgress > maxIndex -> {
                val overflow = rawProgress - maxIndex
                maxIndex + 0.35f * ln(1f + overflow)
            }
            else -> rawProgress
        }
    }

    fun computeReleaseTargetIndex(
        startIdx: Int,
        pDamped: Float,
        effectiveVelocityPxPerSec: Float,
        vMin: Float,
        vStrong: Float,
        maxIndex: Int = 3
    ): Int {
        return when {
            effectiveVelocityPxPerSec > vStrong && startIdx <= maxIndex - 2 -> (startIdx + 2).coerceAtMost(maxIndex)
            effectiveVelocityPxPerSec > vMin && startIdx < maxIndex -> (startIdx + 1).coerceAtMost(maxIndex)
            effectiveVelocityPxPerSec < -vStrong && startIdx >= 2 -> (startIdx - 2).coerceAtLeast(0)
            effectiveVelocityPxPerSec < -vMin && startIdx > 0 -> (startIdx - 1).coerceAtLeast(0)
            else -> pDamped.roundToInt().coerceIn(0, maxIndex)
        }
    }
}

/**
 * Floating Frosted Glass Expressive Bottom Navigation Bar with Contextual Action Button.
 *
 * Visual Features:
 * - Ultra-refined frosted glass pill container (translucent gradient + specular border)
 * - Luminous Blue-Violet brand gradient on active tab pill (#3B76EF -> #7C8CF8)
 * - 52.dp contextual action button with specular highlight and ambient glow
 * - Continuous bidirectional synchronization with HorizontalPager via [pagerProgress]
 */
@Composable
fun ExpressiveBottomNav(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
    onActionClick: () -> Unit = {},
    isFilterMenuExpanded: Boolean = false,
    showNavLabels: Boolean = true,
    pagerProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    // 4 Primary navigation destinations
    val displayedTabs = remember {
        listOf(
            NavTab.DASHBOARD,
            NavTab.TRANSACTIONS,
            NavTab.ANALYTICS,
            NavTab.BUDGETS
        )
    }

    val currentTabIndex = remember(currentTab) {
        displayedTabs.indexOf(currentTab).coerceAtLeast(0)
    }
    val currentTabIndexState by rememberUpdatedState(currentTabIndex)
    val onTabSelectState by rememberUpdatedState(onTabSelect)

    // Dynamic continuous indicator position: continuous float [0.0f, 3.0f]
    val indicatorProgress = remember { Animatable(currentTabIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragStartIndex by remember { mutableIntStateOf(currentTabIndex) }
    var dragStartAccumulator by remember { mutableFloatStateOf(0f) }
    var lastNotchIndex by remember { mutableIntStateOf(currentTabIndex) }

    val externalProgress = pagerProgress?.invoke() ?: Float.NaN
    val hasExternalPagerProgress = !isDragging && !externalProgress.isNaN()

    // Keep indicatorProgress aligned with external pager swiping so transitions remain seamless
    LaunchedEffect(hasExternalPagerProgress, externalProgress) {
        if (hasExternalPagerProgress) {
            val clamped = externalProgress.coerceIn(0f, (displayedTabs.size - 1).toFloat())
            indicatorProgress.snapTo(clamped)
            lastNotchIndex = NavigationSyncMath.computeSelectedTabIndex(clamped, displayedTabs.size)
        }
    }

    // Synchronize indicator when currentTab changes externally (or upon commitment)
    LaunchedEffect(currentTabIndex) {
        if (!isDragging && !hasExternalPagerProgress) {
            indicatorProgress.animateTo(
                targetValue = currentTabIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            lastNotchIndex = currentTabIndex
        }
    }

    val effectiveProgress = when {
        isDragging -> indicatorProgress.value
        hasExternalPagerProgress -> externalProgress.coerceIn(0f, (displayedTabs.size - 1).toFloat())
        else -> indicatorProgress.value
    }
    val effectiveSelectedTabIndex = NavigationSyncMath.computeSelectedTabIndex(
        effectiveProgress,
        displayedTabs.size
    )

    val stepWidthPx = with(density) { 72.dp.toPx() }
    val velocityTracker = remember { VelocityTracker() }

    // Glass Pill Fill Gradient
    val navPillBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xD91E2A4A), // 85% opacity cobalt navy
                    Color(0xCC111827)  // 80% opacity obsidian slate
                ),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xEBFFFFFF), // 92% opacity milk glass
                    Color(0xDEEAF0FC)  // 87% opacity soft ice blue
                ),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        }
    }

    // 1.dp Specular Chamfer Rim Border
    val specularBorder = remember(isDark) {
        if (isDark) {
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x66FFFFFF), // 40% white light angle
                        Color(0x338FA3F9), // 20% iris violet refraction
                        Color(0x1A38BDF8), // 10% sky cyan
                        Color(0x0DFFFFFF)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
        } else {
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x99FFFFFF), // 60% pure white specular rim
                        Color(0x4D8FA3F9), // 30% soft iris violet
                        Color(0x2638BDF8), // 15% cyan
                        Color(0x33FFFFFF)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
        }
    }

    // Active Tab Pill Gradient (deepened stop preserves Blue-Violet identity with >= 4.5:1 white text contrast)
    val activeTabBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF2563EB), // Dapter Primary Azure Blue
                Color(0xFF5562F2)  // High-contrast Indigo-Violet
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, start = 8.dp, end = 8.dp)
            .pointerInput(displayedTabs) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragStartIndex = currentTabIndexState
                        dragStartAccumulator = 0f
                        lastNotchIndex = currentTabIndexState
                        velocityTracker.resetTracking()
                    },
                    onDragEnd = {
                        val velocityX = velocityTracker.calculateVelocity().x
                        val effectiveVelocity = velocityX

                        val startIdx = dragStartIndex
                        val pDamped = indicatorProgress.value

                        val vMin = with(density) { 600.dp.toPx() }
                        val vStrong = with(density) { 2000.dp.toPx() }

                        val targetIndex = NavigationSyncMath.computeReleaseTargetIndex(
                            startIdx = startIdx,
                            pDamped = pDamped,
                            effectiveVelocityPxPerSec = effectiveVelocity,
                            vMin = vMin,
                            vStrong = vStrong,
                            maxIndex = displayedTabs.size - 1
                        )

                        // Commit screen switch upon release
                        if (targetIndex != currentTabIndexState) {
                            tactile.onClick()
                            onTabSelectState(displayedTabs[targetIndex])
                        }

                        coroutineScope.launch {
                            indicatorProgress.animateTo(
                                targetValue = targetIndex.toFloat(),
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            isDragging = false
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            indicatorProgress.animateTo(
                                targetValue = currentTabIndexState.toFloat(),
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            isDragging = false
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        dragStartAccumulator += dragAmount
                        val rawProgress = dragStartIndex + (dragStartAccumulator / stepWidthPx)

                        // Force Damping (Logarithmic Rubber-Band Resistance at edges)
                        val dampedProgress = NavigationSyncMath.computeDampedProgress(
                            rawProgress = rawProgress,
                            maxIndex = (displayedTabs.size - 1).toFloat()
                        )

                        coroutineScope.launch {
                            indicatorProgress.snapTo(dampedProgress)
                        }

                        // Mechanical notch haptics during drag
                        val currentNotch = NavigationSyncMath.computeSelectedTabIndex(
                            dampedProgress,
                            displayedTabs.size
                        )
                        if (currentNotch != lastNotchIndex) {
                            tactile.onToggle()
                            lastNotchIndex = currentNotch
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Main 4-tab floating frosted glass pill
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 12.dp,
                        shape = BottomNavPillShape,
                        clip = false,
                        ambientColor = if (isDark) Color(0x660B0F19) else Color(0x263B76EF),
                        spotColor = if (isDark) Color(0x4D3B76EF) else Color(0x332563EB)
                    )
                    .clip(BottomNavPillShape)
                    .background(navPillBrush)
                    .border(specularBorder, BottomNavPillShape)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    displayedTabs.forEachIndexed { tabIndex, tab ->
                        val isSelected = tabIndex == effectiveSelectedTabIndex
                        val tabActiveWeight = NavigationSyncMath.computeTabActiveWeight(
                            progress = effectiveProgress,
                            tabIndex = tabIndex
                        )

                        val iconVector = when (tab) {
                            NavTab.DASHBOARD -> Icons.Default.Dashboard
                            NavTab.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                            NavTab.ANALYTICS -> Icons.Default.Insights
                            NavTab.BUDGETS -> Icons.Default.AccountBalanceWallet
                            else -> Icons.Default.Dashboard
                        }

                        val effectiveContentColor = androidx.compose.ui.graphics.lerp(
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            Color.White,
                            tabActiveWeight
                        )

                        val tabInteractionSource = remember { MutableInteractionSource() }
                        val isTabPressed by tabInteractionSource.collectIsPressedAsState()

                        val effectiveIconScale = if (isTabPressed) {
                            0.90f
                        } else {
                            1.0f + 0.08f * tabActiveWeight
                        }

                        val effectivePadding = androidx.compose.ui.unit.lerp(
                            6.dp,
                            12.dp,
                            tabActiveWeight
                        )

                        val dynamicTabBrush = remember(tabActiveWeight) {
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF3B76EF).copy(alpha = tabActiveWeight),
                                    Color(0xFF7C8CF8).copy(alpha = tabActiveWeight)
                                )
                            )
                        }

                        Surface(
                            onClick = {
                                if (currentTab != tab) {
                                    tactile.onToggle()
                                }
                                onTabSelect(tab)
                            },
                            interactionSource = tabInteractionSource,
                            shape = BottomNavItemPillShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .graphicsLayer {
                                    val pillScale = if (isTabPressed) 0.95f else 1f
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .then(
                                    when {
                                        tabActiveWeight >= 0.98f -> {
                                            Modifier
                                                .clip(BottomNavItemPillShape)
                                                .background(activeTabBrush)
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(Color(0x66FFFFFF), Color.Transparent)
                                                    ),
                                                    shape = BottomNavItemPillShape
                                                )
                                        }
                                        tabActiveWeight > 0.02f -> {
                                            Modifier
                                                .clip(BottomNavItemPillShape)
                                                .background(dynamicTabBrush)
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(Color.White.copy(alpha = 0.4f * tabActiveWeight), Color.Transparent)
                                                    ),
                                                    shape = BottomNavItemPillShape
                                                )
                                        }
                                        else -> Modifier
                                    }
                                )
                                .testTag("nav_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = effectivePadding,
                                    vertical = 9.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = tab.title,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = effectiveIconScale
                                            scaleY = effectiveIconScale
                                        },
                                    tint = effectiveContentColor
                                )

                                AnimatedVisibility(
                                    visible = isSelected && showNavLabels,
                                    enter = fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                            expandHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                                    exit = fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                            shrinkHorizontally(animationSpec = tween(160, easing = FastOutSlowInEasing))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        val strings = LocalAppStrings.current
                                        val localizedTabTitle = when (tab) {
                                            NavTab.DASHBOARD -> strings.navOverview
                                            NavTab.TRANSACTIONS -> strings.navTransactions
                                            NavTab.ANALYTICS -> strings.navAnalytics
                                            NavTab.BUDGETS -> strings.navBudgets
                                            else -> tab.title
                                        }
                                        Text(
                                            text = localizedTabTitle,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = effectiveContentColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Circular Action Button (52.dp)
            val isTransactions = displayedTabs.getOrNull(effectiveSelectedTabIndex) == NavTab.TRANSACTIONS
            val showCloseState = isTransactions && isFilterMenuExpanded

            val actionFabBrush = remember(showCloseState) {
                if (showCloseState) {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1D4ED8), Color(0xFF0369A1)) // Electric Blue to Deep Sky Cyan (>=4.5:1 icon contrast)
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF2563EB), Color(0xFF5562F2)) // Deep Dapter Blue-Violet (>=4.5:1 icon contrast)
                    )
                }
            }

            val fabInteractionSource = remember { MutableInteractionSource() }
            val isFabPressed by fabInteractionSource.collectIsPressedAsState()
            val fabScale by animateFloatAsState(
                targetValue = if (isFabPressed) 0.88f else 1f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = 700f
                ),
                label = "fabPressScale"
            )

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        scaleX = fabScale
                        scaleY = fabScale
                    }
                    .shadow(
                        elevation = 10.dp,
                        shape = ActionFabShape,
                        clip = false,
                        ambientColor = Color(0x4D3B76EF),
                        spotColor = Color(0x663B76EF)
                    )
                    .clip(ActionFabShape)
                    .background(actionFabBrush)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(Color(0x80FFFFFF), Color(0x3338BDF8), Color(0x1AFFFFFF))
                        ),
                        shape = ActionFabShape
                    )
            ) {
                Surface(
                    onClick = {
                        tactile.onClick()
                        onActionClick()
                    },
                    interactionSource = fabInteractionSource,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth().size(52.dp).testTag("nav_contextual_action_btn")
                ) {
                    Box(
                        modifier = Modifier.size(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = Pair(isTransactions, showCloseState),
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.75f, animationSpec = spring(dampingRatio = 0.6f)))
                                    .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.75f))
                            },
                            label = "contextual_action_icon"
                        ) { (onTransactionsTab, isClose) ->
                            when {
                                isClose -> {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Filters",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                onTransactionsTab -> {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Quick Filters",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add Transaction",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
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

@Preview(name = "Bottom Nav - Light", showBackground = true)
@Preview(name = "Bottom Nav - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ExpressiveBottomNavPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExpressiveBottomNav(
                currentTab = NavTab.DASHBOARD,
                onTabSelect = {},
                showNavLabels = true
            )
        }
    }
}
