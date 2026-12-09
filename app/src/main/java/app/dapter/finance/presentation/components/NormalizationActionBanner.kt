package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.tabularMoney

/**
 * Normalization Action Banner for Activity / Transactions Screen.
 * Displays smart auto-categorization status on a pure tonal `primaryContainer` surface:
 * - [Icons.Rounded.AutoFixHigh] in a circular `primary` badge.
 * - Dynamic uncategorized count ("889 uncategorized found").
 * - Expressive "Run" button triggering smart normalization rule pipeline.
 * - Shows loading state while [isRecategorizing] is true.
 * - Hidden when [unassignedCount] is 0 and not recategorizing.
 */
@Composable
fun NormalizationActionBanner(
    unassignedCount: Int,
    isRecategorizing: Boolean,
    onAutoRecategorize: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val fadeSpec = ExpressiveMotionTokens.fastEffects<Float>()

    AnimatedVisibility(
        visible = unassignedCount > 0 || isRecategorizing,
        enter = fadeIn(fadeSpec),
        exit = fadeOut(fadeSpec),
        modifier = modifier
    ) {
        val bannerContainerColor = MaterialTheme.colorScheme.primaryContainer
        val bannerTextColor = MaterialTheme.colorScheme.onPrimaryContainer

        Surface(
            shape = CardShape,
            color = bannerContainerColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("normalization_action_banner")
                .clickable {
                    if (!isRecategorizing) {
                        tactile.onClick()
                        onAutoRecategorize()
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left Icon & Text Content
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Circular magic/auto-fix icon container
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Count and description column
                    Column {
                        val countText = when (strings.language) {
                            AppLanguage.KAZAKH -> "$unassignedCount санатталмаған табылды"
                            AppLanguage.RUSSIAN -> "$unassignedCount без категории / подкатегории"
                            AppLanguage.ENGLISH -> "$unassignedCount uncategorized found"
                        }
                        Text(
                            text = countText,
                            style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                            color = bannerTextColor
                        )

                        val subtitleText = when {
                            isRecategorizing -> {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Авто-санаттау орындалуда..."
                                    AppLanguage.RUSSIAN -> "Идет умная классификация..."
                                    AppLanguage.ENGLISH -> "Categorizing transactions..."
                                }
                            }
                            else -> {
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Ережелер бойынша ақылды санаттау"
                                    AppLanguage.RUSSIAN -> "Умное распределение по правилам"
                                    AppLanguage.ENGLISH -> "Smart rule-based auto-categorization"
                                }
                            }
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = bannerTextColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // "Run" Expressive Pill Button
                Button(
                    onClick = {
                        tactile.onClick()
                        onAutoRecategorize()
                    },
                    enabled = !isRecategorizing,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("normalization_run_btn")
                ) {
                    if (isRecategorizing) {
                        M3MiniLoadingIndicator(
                            dotSize = 3.5.dp,
                            dotColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            val runLabel = when (strings.language) {
                                AppLanguage.KAZAKH -> "Іске қосу"
                                AppLanguage.RUSSIAN -> "Запуск"
                                AppLanguage.ENGLISH -> "Run"
                            }
                            Text(
                                text = runLabel,
                                style = MaterialTheme.typography.labelLargeEmphasized
                            )
                        }
                    }
                }

                if (onDismiss != null && !isRecategorizing) {
                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("normalization_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = when (strings.language) {
                                AppLanguage.KAZAKH -> "Жасыру"
                                AppLanguage.RUSSIAN -> "Скрыть"
                                AppLanguage.ENGLISH -> "Dismiss"
                            },
                            tint = bannerTextColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
