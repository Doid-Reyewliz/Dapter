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
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

/**
 * Floating Frosted Glass Expressive Bottom Navigation Bar with Contextual Action Button.
 *
 * Visual Features:
 * - Ultra-refined frosted glass pill container (translucent gradient + specular border)
 * - Luminous Blue-Violet brand gradient on active tab pill (#3B76EF -> #7C8CF8)
 * - 52.dp contextual action button with specular highlight and ambient glow
 * - Hardware-accelerated Skia blur on API 31+ with graceful fallback
 */
@Composable
fun ExpressiveBottomNav(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
    onActionClick: () -> Unit = {},
    isFilterMenuExpanded: Boolean = false,
    showNavLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val isDark = isSystemInDarkTheme()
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

    // Dynamic continuous indicator position: continuous float [0.0f, 3.0f]
    val indicatorProgress = remember { Animatable(currentTabIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragStartAccumulator by remember { mutableFloatStateOf(0f) }
    var lastNotchIndex by remember { mutableIntStateOf(currentTabIndex) }

    // Synchronize indicator when currentTab changes externally (or upon commitment)
    LaunchedEffect(currentTabIndex) {
        if (!isDragging) {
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

    // Active Tab Pill Gradient
    val activeTabBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF3B76EF), // Dapter Electric Azure Blue
                Color(0xFF7C8CF8)  // Dapter Luminous Blue-Violet
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, start = 8.dp, end = 8.dp)
            .pointerInput(currentTab, displayedTabs) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragStartAccumulator = 0f
                        lastNotchIndex = currentTabIndex
                        velocityTracker.resetTracking()
                    },
                    onDragEnd = {
                        val velocityX = velocityTracker.calculateVelocity().x
                        val effectiveVelocity = velocityX // Indicator follows the finger: swipe right = next tab

                        val startIdx = currentTabIndex
                        val pDamped = indicatorProgress.value

                        val vMin = with(density) { 600.dp.toPx() }
                        val vStrong = with(density) { 2000.dp.toPx() }

                        val targetIndex = when {
                            effectiveVelocity > vStrong && startIdx <= 1 -> (startIdx + 2).coerceAtMost(3)
                            effectiveVelocity > vMin && startIdx < 3 -> (startIdx + 1).coerceAtMost(3)
                            effectiveVelocity < -vStrong && startIdx >= 2 -> (startIdx - 2).coerceAtLeast(0)
                            effectiveVelocity < -vMin && startIdx > 0 -> (startIdx - 1).coerceAtLeast(0)
                            else -> pDamped.roundToInt().coerceIn(0, 3)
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

                        // COMMIT SCREEN SWITCH ONLY UPON RELEASE!
                        if (targetIndex != currentTabIndex) {
                            tactile.onClick()
                            onTabSelect(displayedTabs[targetIndex])
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            indicatorProgress.animateTo(
                                targetValue = currentTabIndex.toFloat(),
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
                        val rawProgress = currentTabIndex + (dragStartAccumulator / stepWidthPx)

                        // Force Damping (Logarithmic Rubber-Band Resistance at edges)
                        val dampedProgress = when {
                            rawProgress < 0f -> {
                                val overflow = -rawProgress
                                -0.35f * ln(1f + overflow)
                            }
                            rawProgress > 3f -> {
                                val overflow = rawProgress - 3f
                                3f + 0.35f * ln(1f + overflow)
                            }
                            else -> rawProgress
                        }

                        coroutineScope.launch {
                            indicatorProgress.snapTo(dampedProgress)
                        }

                        // Mechanical notch haptics during drag
                        val currentNotch = dampedProgress.roundToInt().coerceIn(0, 3)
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
                    // NOTE: no RenderEffect blur here — graphicsLayer blur applies to the layer's own
                    // content (icons/labels), not the backdrop. Frosted look comes from the translucent
                    // gradient fill + specular rim.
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
                        val isSelected = currentTab == tab
                        val tabActiveWeight = if (isDragging) {
                            val dist = abs(indicatorProgress.value - tabIndex)
                            (1f - dist).coerceIn(0f, 1f)
                        } else {
                            if (isSelected) 1f else 0f
                        }

                        val iconVector = when (tab) {
                            NavTab.DASHBOARD -> Icons.Default.Dashboard
                            NavTab.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                            NavTab.ANALYTICS -> Icons.Default.Insights
                            NavTab.BUDGETS -> Icons.Default.AccountBalanceWallet
                            else -> Icons.Default.Dashboard
                        }

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "navContentColor"
                        )
                        val dynamicContentColor = androidx.compose.ui.graphics.lerp(
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            Color.White,
                            tabActiveWeight
                        )
                        val effectiveContentColor = if (isDragging) dynamicContentColor else contentColor

                        val tabInteractionSource = remember { MutableInteractionSource() }
                        val isTabPressed by tabInteractionSource.collectIsPressedAsState()

                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                isTabPressed -> 0.90f
                                isSelected -> 1.08f
                                else -> 1.0f
                            },
                            animationSpec = spring(
                                dampingRatio = 0.56f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "navIconScale"
                        )
                        val effectiveIconScale = if (isDragging) (1.0f + 0.08f * tabActiveWeight) else iconScale

                        val horizontalPadding by animateDpAsState(
                            targetValue = if (isSelected) 12.dp else 6.dp,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navHorizontalPadding"
                        )
                        val effectivePadding = if (isDragging) {
                            androidx.compose.ui.unit.lerp(6.dp, 12.dp, tabActiveWeight)
                        } else {
                            horizontalPadding
                        }

                        val draggingTabBrush = remember(tabActiveWeight) {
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
                                        isDragging && tabActiveWeight > 0.05f -> {
                                            Modifier
                                                .clip(BottomNavItemPillShape)
                                                .background(draggingTabBrush)
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(Color.White.copy(alpha = 0.4f * tabActiveWeight), Color.Transparent)
                                                    ),
                                                    shape = BottomNavItemPillShape
                                                )
                                        }
                                        !isDragging && isSelected -> {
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
            val isTransactions = currentTab == NavTab.TRANSACTIONS
            val showCloseState = isTransactions && isFilterMenuExpanded

            val actionFabBrush = remember(showCloseState) {
                if (showCloseState) {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF2563EB), Color(0xFF06B6D4)) // Electric Blue to Neon Cyan
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF3B76EF), Color(0xFF7C8CF8), Color(0xFF8FA3F9)) // Authentic Dapter Blue-Violet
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
