package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily

/**
 * Normalization Action Banner for Activity / Transactions Screen matching Image 2 mockup.
 * Displays smart auto-categorization status:
 * - Soft lavender container (LavenderHero #EAE6FE, rounded corners 20.dp).
 * - Icons.Rounded.AutoFixHigh in circular container.
 * - Dynamic uncategorized count ("889 uncategorized found").
 * - DeepPurple "Run" pill button triggering smart normalization rule pipeline.
 * - Shows loading state while isRecategorizing is true.
 * - Hidden when unassignedCount is 0 and not recategorizing.
 */
@Composable
fun NormalizationActionBanner(
    unassignedCount: Int,
    isRecategorizing: Boolean,
    onAutoRecategorize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    AnimatedVisibility(
        visible = unassignedCount > 0 || isRecategorizing,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val bannerContainerColor = MaterialTheme.colorScheme.primaryContainer
        val bannerBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        val bannerTextColor = MaterialTheme.colorScheme.onPrimaryContainer
        val bannerSubtitleColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = bannerContainerColor,
            border = BorderStroke(1.dp, bannerBorderColor),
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
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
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
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = GoogleSansFlexFontFamily,
                                fontSize = 13.5.sp
                            ),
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
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontFamily = GoogleSansFlexFontFamily
                            ),
                            color = bannerSubtitleColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // "Run" Pill Button
                Button(
                    onClick = {
                        tactile.onClick()
                        onAutoRecategorize()
                    },
                    enabled = !isRecategorizing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("normalization_run_btn")
                ) {
                    if (isRecategorizing) {
                        M3MiniLoadingIndicator(
                            dotSize = 3.5.dp,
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
                                modifier = Modifier.size(15.dp)
                            )
                            val runLabel = when (strings.language) {
                                AppLanguage.KAZAKH -> "Іске қосу"
                                AppLanguage.RUSSIAN -> "Запуск"
                                AppLanguage.ENGLISH -> "Run"
                            }
                            Text(
                                text = runLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    fontFamily = GoogleSansFlexFontFamily
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
