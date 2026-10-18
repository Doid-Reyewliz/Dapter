package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class M3ButtonGroupItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

/**
 * Material 3 Connected Button Group with Expressive morphing pill shapes,
 * adhering to https://m3.material.io/components/button-groups/overview
 * and the user's reference design with animated checkmark and morphing pill corners.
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
    val tactile = rememberTactileFeedback()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item.value == selectedValue

            // Expressive Shape Morphing:
            // The selected button transforms into a standalone full pill (CircleShape).
            // Unselected items share connected inner corners (8dp) and rounded outer caps (25dp).
            val shape = if (isSelected) {
                CircleShape
            } else {
                when {
                    items.size == 1 -> CircleShape
                    index == 0 -> RoundedCornerShape(
                        topStart = 25.dp,
                        bottomStart = 25.dp,
                        topEnd = 8.dp,
                        bottomEnd = 8.dp
                    )
                    index == items.lastIndex -> RoundedCornerShape(
                        topStart = 8.dp,
                        bottomStart = 8.dp,
                        topEnd = 25.dp,
                        bottomEnd = 25.dp
                    )
                    else -> RoundedCornerShape(8.dp)
                }
            }

            val containerColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "btn_container_color"
            )

            val contentColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "btn_content_color"
            )

            val interactionSource = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(shape)
                    .background(containerColor)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = contentColor),
                        role = Role.RadioButton,
                        onClick = {
                            if (!isSelected) {
                                tactile.onToggle()
                                onValueSelected(item.value)
                            }
                        }
                    )
                    .then(
                        if (item.testTag != null) Modifier.testTag(item.testTag)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Checkmark for selected item as in M3 reference (✓ 8 oz)
                    if (showCheckmarkOnSelected) {
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = contentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                        }
                    }

                    // Item Icon (if present and not already showing checkmark or if checkmark disabled)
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
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            letterSpacing = 0.sp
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
