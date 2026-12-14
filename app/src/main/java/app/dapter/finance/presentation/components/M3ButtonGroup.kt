package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.ExpressiveMotionTokens

data class M3ButtonGroupItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

/**
 * Material 3 Expressive Connected Button Group backed by official M3 `1.5.0` [ButtonGroup]
 * and [FilledTonalToggleButton] with morphing connected shapes, opaque tonal colors,
 * [ExpressiveMotionTokens] animations, and >= 48.dp touch target preservation.
 */
@Composable
fun <T> M3ExpressiveConnectedButtonGroup(
    items: List<M3ButtonGroupItem<T>>,
    selectedValue: T,
    onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    showCheckmarkOnSelected: Boolean = true
) {
    if (items.isEmpty()) return

    val tactile = rememberTactileFeedback()
    val colorScheme = MaterialTheme.colorScheme
    val toggleColors = ToggleButtonDefaults.colors(
        containerColor = colorScheme.secondaryContainer,
        contentColor = colorScheme.onSecondaryContainer,
        checkedContainerColor = colorScheme.primary,
        checkedContentColor = colorScheme.onPrimary
    )
    val effectiveContentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    val effectiveButtonSize = when {
        height <= 36.dp -> ToggleButtonSize.ExtraSmall
        height <= 46.dp -> ToggleButtonSize.Small
        else -> ToggleButtonSize.Medium
    }
    val interactionSources = remember(items) {
        items.map { MutableInteractionSource() }
    }

    val isCompactHeight = height < 48.dp
    val groupHeightModifier = if (isCompactHeight) {
        Modifier.height(height)
    } else {
        Modifier.heightIn(min = height)
    }
    val itemHeightModifier = if (isCompactHeight) {
        Modifier.height(height)
    } else {
        Modifier.defaultMinSize(minHeight = height)
    }

    val buttonGroupContent: @Composable () -> Unit = {
        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            modifier = modifier
                .fillMaxWidth()
                .then(groupHeightModifier),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = item.value == selectedValue
                val interactionSource = interactionSources[index]

                customItem(
                    buttonGroupContent = {
                        val shapes = when {
                            items.size == 1 -> ToggleButtonDefaults.shapesFor(effectiveButtonSize)
                            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) colorScheme.onPrimary else colorScheme.onSecondaryContainer,
                            animationSpec = ExpressiveMotionTokens.fastEffects(),
                            label = "m3_btn_group_content_color"
                        )

                        FilledTonalToggleButton(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                if (checked || !isSelected) {
                                    tactile.onToggle()
                                    onValueSelected(item.value)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .then(itemHeightModifier)
                                .animateWidth(interactionSource)
                                .semantics { role = Role.RadioButton }
                                .then(
                                    if (item.testTag != null) Modifier.testTag(item.testTag)
                                    else Modifier
                                ),
                            buttonSize = effectiveButtonSize,
                            shapes = shapes,
                            colors = toggleColors,
                            contentPadding = effectiveContentPadding,
                            interactionSource = interactionSource
                        ) {
                            if (showCheckmarkOnSelected) {
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(animationSpec = ExpressiveMotionTokens.fastEffects()),
                                    exit = fadeOut(animationSpec = ExpressiveMotionTokens.fastEffects())
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                }
                            }

                            if (item.icon != null && (!isSelected || !showCheckmarkOnSelected)) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }

                            Text(
                                text = item.label,
                                style = if (isSelected) {
                                    MaterialTheme.typography.labelLargeEmphasized
                                } else {
                                    MaterialTheme.typography.labelLarge
                                },
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = item.label,
                                    style = if (isSelected) {
                                        MaterialTheme.typography.labelLargeEmphasized
                                    } else {
                                        MaterialTheme.typography.labelLarge
                                    }
                                )
                            },
                            leadingIcon = when {
                                isSelected -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colorScheme.primary
                                        )
                                    }
                                }
                                item.icon != null -> {
                                    {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null
                                        )
                                    }
                                }
                                else -> null
                            },
                            onClick = {
                                menuState.dismiss()
                                if (!isSelected) {
                                    tactile.onToggle()
                                    onValueSelected(item.value)
                                }
                            }
                        )
                    }
                )
            }
        }
    }

    if (isCompactHeight) {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides height,
            content = buttonGroupContent
        )
    } else {
        buttonGroupContent()
    }
}

/**
 * Reusable Material 3 Expressive primary action button with [ButtonDefaults.shapes] press morphing
 * and guaranteed >= 48.dp minimum touch target.
 */
@Composable
fun DapterActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val tactile = rememberTactileFeedback()
    Button(
        onClick = {
            tactile.onClick()
            onClick()
        },
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        colors = colors,
        border = border,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Reusable Material 3 Expressive [SplitButtonLayout] wrapper pairing a primary action with a
 * contextual trailing toggle/menu trigger.
 */
@Composable
fun DapterSplitButton(
    onPrimaryClick: () -> Unit,
    trailingExpanded: Boolean,
    onTrailingCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: @Composable RowScope.() -> Unit,
    trailingContent: @Composable RowScope.() -> Unit
) {
    val tactile = rememberTactileFeedback()
    SplitButtonLayout(
        leadingButton = {
            SplitButtonDefaults.LeadingButton(
                onClick = {
                    tactile.onClick()
                    onPrimaryClick()
                },
                enabled = enabled,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                content = leadingContent
            )
        },
        trailingButton = {
            SplitButtonDefaults.TrailingButton(
                checked = trailingExpanded,
                onCheckedChange = { checked ->
                    tactile.onToggle()
                    onTrailingCheckedChange(checked)
                },
                enabled = enabled,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                content = trailingContent
            )
        },
        modifier = modifier
    )
}
