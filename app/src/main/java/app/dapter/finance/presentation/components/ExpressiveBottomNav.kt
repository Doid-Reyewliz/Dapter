package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.isDapterDarkTheme
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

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
        if (rawProgress.isNaN()) return 0f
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
        val safeMax = maxIndex.coerceAtLeast(0)
        if (pDamped.isNaN()) return startIdx.coerceIn(0, safeMax)
        return when {
            effectiveVelocityPxPerSec > vStrong && startIdx <= safeMax - 2 -> (startIdx + 2).coerceAtMost(safeMax)
            effectiveVelocityPxPerSec > vMin && startIdx < safeMax -> (startIdx + 1).coerceAtMost(safeMax)
            effectiveVelocityPxPerSec < -vStrong && startIdx >= 2 -> (startIdx - 2).coerceAtLeast(0)
            effectiveVelocityPxPerSec < -vMin && startIdx > 0 -> (startIdx - 1).coerceAtLeast(0)
            else -> pDamped.roundToInt().coerceIn(0, safeMax)
        }
    }
}

/**
 * Floating Material 3 Expressive Bottom Navigation Bar with Detached Vibrant FAB.
 *
 * Visual Features:
 * - Official M3 [HorizontalFloatingToolbar] (`CircleShape`, `surfaceContainerHigh`, zero border)
 * - Fixed equal-width tab slots (no width jumping across selection or `showNavLabels` toggles)
 * - Continuous `CircleShape` sliding `secondaryContainer` pill indicator synced with [HorizontalPager]
 * - Detached `56.dp` Vibrant [FloatingActionButton] (`tertiaryContainer` / `primaryContainer`, zero border)
 */
@Composable
fun ExpressiveBottomNav(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
    onActionClick: () -> Unit = {},
    onOpenAiChat: (() -> Unit)? = null,
    aiMascot: AiMascotType = AiMascotType.DAPY,
    isFilterMenuExpanded: Boolean = false,
    showNavLabels: Boolean = true,
    pagerProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val density = LocalDensity.current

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

    // Dynamic continuous indicator position: continuous float [0.0f, 3.0f]
    val indicatorProgress = remember { Animatable(currentTabIndex.toFloat()) }

    val latestPagerProgress by rememberUpdatedState(pagerProgress)
    val hasPagerProgressProvider = pagerProgress != null
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val tabSettleSpring = ExpressiveMotionTokens.defaultSpatial<Float>()
    val fabPressSpring = ExpressiveMotionTokens.fastSpatial<Float>()
    val fastEffectsSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val fastEffectsColorSpec = ExpressiveMotionTokens.fastEffects<Color>()
    val labelExpandSpec = ExpressiveMotionTokens.defaultSpatial<IntSize>()
    val labelShrinkSpec = ExpressiveMotionTokens.fastEffects<IntSize>()

    // Keep indicatorProgress aligned with external pager swiping and settle cleanly if a swipe is cancelled
    LaunchedEffect(hasPagerProgressProvider, animatorsEnabled) {
        if (hasPagerProgressProvider) {
            var wasExternalScrolling = false
            snapshotFlow { latestPagerProgress?.invoke() ?: Float.NaN }
                .collectLatest { raw ->
                    if (!raw.isNaN()) {
                        wasExternalScrolling = true
                        val clamped = raw.coerceIn(0f, (displayedTabs.size - 1).toFloat())
                        indicatorProgress.snapTo(clamped)
                    } else if (wasExternalScrolling) {
                        wasExternalScrolling = false
                        val target = currentTabIndexState.toFloat()
                        if (abs(indicatorProgress.value - target) > 0.001f) {
                            if (animatorsEnabled) {
                                indicatorProgress.animateTo(
                                    targetValue = target,
                                    animationSpec = tabSettleSpring
                                )
                            } else {
                                indicatorProgress.snapTo(target)
                            }
                        }
                    }
                }
        }
    }

    // Synchronize indicator when currentTab changes externally (or upon commitment)
    LaunchedEffect(currentTabIndex, animatorsEnabled) {
        val currentExternal = latestPagerProgress?.invoke() ?: Float.NaN
        if (currentExternal.isNaN()) {
            if (animatorsEnabled) {
                indicatorProgress.animateTo(
                    targetValue = currentTabIndex.toFloat(),
                    animationSpec = tabSettleSpring
                )
            } else {
                indicatorProgress.snapTo(currentTabIndex.toFloat())
            }
        }
    }

    val effectiveSelectedTabIndex by remember {
        derivedStateOf {
            NavigationSyncMath.computeSelectedTabIndex(
                indicatorProgress.value,
                displayedTabs.size
            )
        }
    }

    val isDark = isDapterDarkTheme()
    val activePillColor = lerp(
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.secondary,
        if (isDark) 0.18f else 0.26f
    )
    val activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    val inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant

    val scrimBgColor = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to scrimBgColor.copy(alpha = 0.78f),
                        1.0f to scrimBgColor
                    )
                )
            }
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val hasAiDapFab = onOpenAiChat != null
        val isTransactions = displayedTabs.getOrNull(effectiveSelectedTabIndex) == NavTab.TRANSACTIONS
        val showCloseState = isTransactions && isFilterMenuExpanded
        val vibrantColors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()

        val targetFabContainerColor = if (showCloseState) {
            MaterialTheme.colorScheme.primaryContainer
        } else if (isDark) {
            Color(0xFFD6DCFF)
        } else {
            vibrantColors.fabContainerColor
        }
        val targetFabContentColor = if (showCloseState) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else if (isDark) {
            Color(0xFF1A1F4B)
        } else {
            vibrantColors.fabContentColor
        }
        val fabContainerColor by animateColorAsState(
            targetValue = targetFabContainerColor,
            animationSpec = fastEffectsColorSpec,
            label = "fabContainerColor"
        )
        val fabContentColor by animateColorAsState(
            targetValue = targetFabContentColor,
            animationSpec = fastEffectsColorSpec,
            label = "fabContentColor"
        )
        val fabCornerRadius by animateDpAsState(
            targetValue = if (showCloseState) 28.dp else 16.dp,
            animationSpec = ExpressiveMotionTokens.fastSpatial(),
            label = "fabCornerRadius"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                shape = FloatingToolbarDefaults.ContainerShape,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                expandedShadowElevation = 6.dp,
                collapsedShadowElevation = 6.dp,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(56.dp)
                    .widthIn(max = if (hasAiDapFab) 348.dp else if (showNavLabels) 332.dp else 264.dp)
            ) {
                val slotLefts = remember { mutableStateListOf(0f, 0f, 0f, 0f) }
                val slotWidths = remember { mutableStateListOf(0f, 0f, 0f, 0f) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .drawBehind {
                            // Layer 1: Single continuous sliding capsule pill drawn in the draw phase (zero subcomposition)
                            val raw = indicatorProgress.value
                            val safeProgress = if (raw.isNaN()) {
                                currentTabIndexState.toFloat()
                            } else {
                                raw.coerceIn(0f, (displayedTabs.size - 1).toFloat())
                            }
                            val inset = 2.dp.toPx()
                            val pillHeight = (size.height - inset * 2f).coerceAtLeast(0f)
                            val radius = pillHeight / 2f

                            val low = safeProgress.toInt().coerceIn(0, displayedTabs.lastIndex)
                            val high = (low + 1).coerceIn(0, displayedTabs.lastIndex)
                            val frac = (safeProgress - low).coerceIn(0f, 1f)
                            val lowW = slotWidths[low]
                            val highW = slotWidths[high]

                            val (pillLeft, pillWidth) = if (lowW > 0f && highW > 0f) {
                                val x = slotLefts[low] + (slotLefts[high] - slotLefts[low]) * frac
                                val w = lowW + (highW - lowW) * frac
                                (x + inset) to (w - inset * 2f).coerceAtLeast(0f)
                            } else {
                                val visualSlotCount = if (hasAiDapFab) displayedTabs.size + 1 else displayedTabs.size.coerceAtLeast(1)
                                val slotWidth = size.width / visualSlotCount
                                val visualProgress = if (hasAiDapFab) {
                                    when {
                                        safeProgress <= 1f -> safeProgress
                                        safeProgress < 2f -> 1f + (safeProgress - 1f) * 2f
                                        else -> safeProgress + 1f
                                    }
                                } else {
                                    safeProgress
                                }
                                (visualProgress * slotWidth + inset) to (slotWidth - inset * 2f).coerceAtLeast(0f)
                            }

                            drawRoundRect(
                                color = activePillColor,
                                topLeft = Offset(x = pillLeft, y = inset),
                                size = Size(width = pillWidth, height = pillHeight),
                                cornerRadius = CornerRadius(radius, radius)
                            )
                        }
                ) {
                    // Layer 2: Tab slots (+ centered live AI Mascot when active)
                    val strings = LocalAppStrings.current
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayedTabs.forEachIndexed { tabIndex, tab ->
                            if (hasAiDapFab && tabIndex == 2) {
                                // Centered live 2.5D/3D AI Mascot button right inside the floating pill
                                val mascotInteractionSource = remember { MutableInteractionSource() }
                                val isMascotPressed by mascotInteractionSource.collectIsPressedAsState()
                                val mascotPressScale = animateFloatAsState(
                                    targetValue = if (isMascotPressed && animatorsEnabled) 0.88f else 1f,
                                    animationSpec = fabPressSpring,
                                    label = "centerMascotScale"
                                )
                                Box(
                                    modifier = (if (showNavLabels) {
                                        Modifier.width(54.dp)
                                    } else {
                                        Modifier.weight(1f)
                                    })
                                        .fillMaxHeight()
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .graphicsLayer {
                                            val s = mascotPressScale.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clickable(
                                            interactionSource = mascotInteractionSource,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = {
                                                tactile.onClick()
                                                onOpenAiChat?.invoke()
                                            }
                                        )
                                        .testTag("ai_chat_entry_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DapyAiMascot(
                                        size = 46.dp,
                                        mood = DapyMascotMood.HAPPY,
                                        mascotType = aiMascot,
                                        showShadow = false,
                                        interactive = false,
                                        contentDescription = strings.aiChatTitle,
                                    )
                                }
                            }

                            val isSelected = tabIndex == effectiveSelectedTabIndex
                            val iconVector = when (tab) {
                                NavTab.DASHBOARD -> if (isSelected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
                                NavTab.TRANSACTIONS -> if (isSelected) Icons.AutoMirrored.Filled.ReceiptLong else Icons.AutoMirrored.Outlined.ReceiptLong
                                NavTab.ANALYTICS -> if (isSelected) Icons.Filled.Analytics else Icons.Outlined.Analytics
                                NavTab.BUDGETS -> if (isSelected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                                else -> if (isSelected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
                            }
                            val localizedTabTitle = when (tab) {
                                NavTab.DASHBOARD -> strings.navOverview
                                NavTab.TRANSACTIONS -> strings.navTransactions
                                NavTab.ANALYTICS -> strings.navAnalytics
                                NavTab.BUDGETS -> strings.navBudgets
                                else -> tab.title
                            }
                            val shortNavLabel = when (tab) {
                                NavTab.DASHBOARD -> strings.navBarOverview
                                NavTab.TRANSACTIONS -> strings.navBarTransactions
                                NavTab.ANALYTICS -> strings.navBarAnalytics
                                NavTab.BUDGETS -> strings.navBarBudgets
                                else -> tab.title
                            }

                            val tabInteractionSource = remember { MutableInteractionSource() }
                            val isTabPressed by tabInteractionSource.collectIsPressedAsState()
                            val tabPressScaleState = animateFloatAsState(
                                targetValue = if (isTabPressed && animatorsEnabled) 0.93f else 1f,
                                animationSpec = fabPressSpring,
                                label = "tabPressScale"
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) activeContentColor else inactiveContentColor,
                                animationSpec = fastEffectsColorSpec,
                                label = "tabContentColor"
                            )
                            val targetSlotWeight = if (showNavLabels && isSelected) {
                                (1.52f + shortNavLabel.length * 0.115f).coerceIn(1.95f, 2.55f)
                            } else {
                                1f
                            }
                            val slotWeight by animateFloatAsState(
                                targetValue = targetSlotWeight,
                                animationSpec = tabSettleSpring,
                                label = "tabSlotWeight_$tabIndex"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(slotWeight.coerceAtLeast(0.5f))
                                    .fillMaxHeight()
                                    .defaultMinSize(minWidth = 40.dp, minHeight = 48.dp)
                                    .onPlaced { coords ->
                                        val newX = coords.positionInParent().x
                                        val newW = coords.size.width.toFloat()
                                        if (abs(slotLefts[tabIndex] - newX) > 0.5f) {
                                            slotLefts[tabIndex] = newX
                                        }
                                        if (abs(slotWidths[tabIndex] - newW) > 0.5f) {
                                            slotWidths[tabIndex] = newW
                                        }
                                    }
                                    .graphicsLayer {
                                        val pillScale = tabPressScaleState.value
                                        scaleX = pillScale
                                        scaleY = pillScale
                                    }
                                    .clip(CircleShape)
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = localizedTabTitle
                                    }
                                    .clickable(
                                        interactionSource = tabInteractionSource,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                        onClick = {
                                            if (currentTab != tab) {
                                                tactile.onToggle()
                                            }
                                            onTabSelect(tab)
                                        }
                                    )
                                    .testTag("nav_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                val iconScaleModifier = Modifier.graphicsLayer {
                                    val weight = NavigationSyncMath.computeTabActiveWeight(
                                        progress = indicatorProgress.value,
                                        tabIndex = tabIndex
                                    )
                                    val scale = 1.0f + 0.08f * weight
                                    scaleX = scale
                                    scaleY = scale
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = if (showNavLabels && isSelected) 8.dp else 0.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier
                                            .size(if (showNavLabels && isSelected) 22.dp else 24.dp)
                                            .then(iconScaleModifier)
                                    )
                                    AnimatedVisibility(
                                        visible = showNavLabels && isSelected,
                                        enter = if (animatorsEnabled) {
                                            fadeIn(fastEffectsSpec) + expandHorizontally(
                                                animationSpec = labelExpandSpec,
                                                expandFrom = Alignment.Start
                                            )
                                        } else {
                                            EnterTransition.None
                                        },
                                        exit = if (animatorsEnabled) {
                                            fadeOut(fastEffectsSpec) + shrinkHorizontally(
                                                animationSpec = labelShrinkSpec,
                                                shrinkTowards = Alignment.Start
                                            )
                                        } else {
                                            ExitTransition.None
                                        }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = shortNavLabel,
                                                style = MaterialTheme.typography.labelMediumEmphasized.copy(
                                                    fontSize = 12.sp,
                                                    lineHeight = 14.sp,
                                                    letterSpacing = (-0.1).sp
                                                ),
                                                color = contentColor,
                                                maxLines = 1,
                                                softWrap = false,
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

            // Detached Vibrant Contextual Action FAB (+ / Filters) on the right
            val fabInteractionSource = remember { MutableInteractionSource() }
            val isFabPressed by fabInteractionSource.collectIsPressedAsState()
            val fabScaleState = animateFloatAsState(
                targetValue = if (isFabPressed && animatorsEnabled) 0.88f else 1f,
                animationSpec = fabPressSpring,
                label = "fabPressScale"
            )

            FloatingActionButton(
                onClick = {
                    tactile.onClick()
                    onActionClick()
                },
                interactionSource = fabInteractionSource,
                shape = RoundedCornerShape(fabCornerRadius),
                containerColor = fabContainerColor,
                contentColor = fabContentColor,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp
                ),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .size(56.dp)
                    .graphicsLayer {
                        val scale = fabScaleState.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .testTag("nav_contextual_action_btn")
            ) {
                AnimatedContent(
                    targetState = Pair(isTransactions, showCloseState),
                    transitionSpec = {
                        if (animatorsEnabled) {
                            (fadeIn(fastEffectsSpec) + scaleIn(initialScale = 0.78f, animationSpec = fabPressSpring))
                                .togetherWith(fadeOut(fastEffectsSpec) + scaleOut(targetScale = 0.78f, animationSpec = fastEffectsSpec))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "contextual_action_icon"
                ) { (onTransactionsTab, isClose) ->
                    when {
                        isClose -> {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Filters",
                                tint = fabContentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        onTransactionsTab -> {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Quick Filters",
                                tint = fabContentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Transaction",
                                tint = fabContentColor,
                                modifier = Modifier.size(26.dp)
                            )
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

@Preview(name = "Bottom Nav Icons Only - Light", showBackground = true)
@Preview(name = "Bottom Nav Icons Only - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ExpressiveBottomNavIconsOnlyPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExpressiveBottomNav(
                currentTab = NavTab.TRANSACTIONS,
                onTabSelect = {},
                showNavLabels = false
            )
        }
    }
}
