package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.ActionFabShape
import app.dapter.finance.ui.theme.BottomNavItemPillShape
import app.dapter.finance.ui.theme.BottomNavPillShape

/**
 * Floating Expressive Bottom Navigation Bar with Adjacent Contextual Action Button.
 *
 * - Left/Center: Floating pill containing 4 primary destinations:
 *   1. Home (DASHBOARD)
 *   2. Activity (TRANSACTIONS)
 *   3. Analytics (ANALYTICS)
 *   4. Goals (BUDGETS)
 * - Right: Contextual 52.dp circular action button:
 *   - On Activity (TRANSACTIONS): shows '^' KeyboardArrowUp to toggle filter FAB menu, or '×' Close when expanded.
 *   - On Home, Analytics, and Goals: shows '+' Add to open full-screen AddTransactionScreen.
 */
@Composable
fun ExpressiveBottomNav(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
    onActionClick: () -> Unit = {},
    isFilterMenuExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val navBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

    // 4 Primary navigation destinations matching the Sleek mockups
    val displayedTabs = remember {
        listOf(
            NavTab.DASHBOARD,
            NavTab.TRANSACTIONS,
            NavTab.ANALYTICS,
            NavTab.BUDGETS
        )
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp, start = 8.dp, end = 8.dp)
            .pointerInput(currentTab) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = { dragAccumulator = 0f },
                    onDragCancel = { dragAccumulator = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulator += dragAmount
                        val currentIndex = displayedTabs.indexOf(currentTab)
                        val swipeThreshold = 40f
                        if (dragAccumulator < -swipeThreshold && currentIndex != -1 && currentIndex < displayedTabs.lastIndex) {
                            tactile.onToggle()
                            onTabSelect(displayedTabs[currentIndex + 1])
                            dragAccumulator = 0f
                        } else if (dragAccumulator > swipeThreshold && currentIndex > 0) {
                            tactile.onToggle()
                            onTabSelect(displayedTabs[currentIndex - 1])
                            dragAccumulator = 0f
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Main 4-tab floating navigation pill
            Surface(
                shape = BottomNavPillShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, navBorder),
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    displayedTabs.forEach { tab ->
                        val isSelected = currentTab == tab
                        val iconVector = when (tab) {
                            NavTab.DASHBOARD -> Icons.Default.Dashboard
                            NavTab.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                            NavTab.ANALYTICS -> Icons.Default.Insights
                            NavTab.BUDGETS -> Icons.Default.AccountBalanceWallet
                            else -> Icons.Default.Dashboard
                        }

                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "navPillBg"
                        )

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "navContentColor"
                        )

                        val tabInteractionSource = remember { MutableInteractionSource() }
                        val isTabPressed by tabInteractionSource.collectIsPressedAsState()

                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                isTabPressed -> 0.90f
                                isSelected -> 1.10f
                                else -> 1.0f
                            },
                            animationSpec = spring(
                                dampingRatio = 0.56f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "navIconScale"
                        )

                        val horizontalPadding by animateDpAsState(
                            targetValue = if (isSelected) 10.dp else 4.dp,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navHorizontalPadding"
                        )

                        Surface(
                            onClick = {
                                if (currentTab != tab) {
                                    tactile.onToggle()
                                }
                                onTabSelect(tab)
                            },
                            interactionSource = tabInteractionSource,
                            shape = BottomNavItemPillShape,
                            color = pillBg,
                            contentColor = contentColor,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .graphicsLayer {
                                    val pillScale = if (isTabPressed) 0.95f else 1f
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .testTag("nav_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = horizontalPadding,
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
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                    tint = contentColor
                                )

                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                                            expandHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)),
                                    exit = fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) +
                                            shrinkHorizontally(animationSpec = tween(160, easing = FastOutSlowInEasing))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(4.dp))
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
                                            color = contentColor,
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

            val actionBtnBg by animateColorAsState(
                targetValue = if (showCloseState) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "actionBtnBg"
            )
            val actionBtnContentColor by animateColorAsState(
                targetValue = if (showCloseState) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "actionBtnContentColor"
            )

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

            Surface(
                onClick = {
                    tactile.onClick()
                    onActionClick()
                },
                interactionSource = fabInteractionSource,
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        scaleX = fabScale
                        scaleY = fabScale
                    }
                    .testTag("nav_contextual_action_btn"),
                shape = ActionFabShape,
                color = actionBtnBg,
                contentColor = actionBtnContentColor,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp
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
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            onTransactionsTab -> {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Quick Filters",
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Transaction",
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
