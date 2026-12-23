package app.dapter.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ai.runtime.DeviceRamAdvisor
import app.dapter.finance.core.ai.runtime.LocalAiModelProfile
import app.dapter.finance.core.ai.runtime.LocalModelState
import app.dapter.finance.data.local.AppStorageManager
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.DialogShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale

fun localModelTierLabel(profile: LocalAiModelProfile, language: AppLanguage): String = when (profile) {
    LocalAiModelProfile.QWEN3_0_6B -> when (language) {
        AppLanguage.KAZAKH -> "Ықшам • жылдам іске қосылады"
        AppLanguage.RUSSIAN -> "Компактная • быстрый старт"
        AppLanguage.ENGLISH -> "Compact • fastest startup"
    }
    LocalAiModelProfile.QWEN3_1_7B -> when (language) {
        AppLanguage.KAZAKH -> "Жеңіл • орташа құрылғыларға"
        AppLanguage.RUSSIAN -> "Оптимальная • для 6+ ГБ ОЗУ"
        AppLanguage.ENGLISH -> "Balanced • for 6+ GB RAM"
    }
    LocalAiModelProfile.GEMMA4_E2B -> when (language) {
        AppLanguage.KAZAKH -> "Жылдам әрі дәл • қазақша мен орысша жақсы"
        AppLanguage.RUSSIAN -> "Быстрая и точная • сильный RU и KK"
        AppLanguage.ENGLISH -> "Fast & accurate • strong multilingual"
    }
    LocalAiModelProfile.GEMMA4_E4B -> when (language) {
        AppLanguage.KAZAKH -> "Ең жоғары дәлдік • ең аз қате"
        AppLanguage.RUSSIAN -> "Максимальная точность • минимум галлюцинаций"
        AppLanguage.ENGLISH -> "Highest accuracy • lowest hallucinations"
    }
}

fun localModelShortStatus(
    state: LocalModelState,
    language: AppLanguage,
): String {
    val locale = Locale.forLanguageTag(language.code)
    return when (state) {
        is LocalModelState.Installed -> {
            val name = state.profile?.displayName ?: state.fileName
            val size = AppStorageManager.formatBytes(state.sizeBytes, locale)
            "$name • $size"
        }
        is LocalModelState.Downloading -> {
            val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
            when (language) {
                AppLanguage.KAZAKH -> "Жүктелуде: ${state.profile.displayName} ($pct%)"
                AppLanguage.RUSSIAN -> "Загрузка: ${state.profile.displayName} ($pct%)"
                AppLanguage.ENGLISH -> "Downloading: ${state.profile.displayName} ($pct%)"
            }
        }
        is LocalModelState.Error -> when (language) {
            AppLanguage.KAZAKH -> "Жүктеу қатесі"
            AppLanguage.RUSSIAN -> "Ошибка загрузки"
            AppLanguage.ENGLISH -> "Download failed"
        }
        LocalModelState.NotInstalled -> when (language) {
            AppLanguage.KAZAKH -> "Орнатылмаған"
            AppLanguage.RUSSIAN -> "Не установлена"
            AppLanguage.ENGLISH -> "Not installed"
        }
    }
}

/**
 * Material 3 Expressive catalog bottom sheet for selecting, downloading, importing, or removing
 * one of the 4 supported on-device LiteRT-LM models, with soft RAM-tier recommendations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalAiModelCatalogSheet(
    modelState: LocalModelState,
    deviceRamGb: Int,
    language: AppLanguage,
    onSelectProfile: (LocalAiModelProfile) -> Unit,
    onCancelDownload: () -> Unit,
    onImportFromDevice: () -> Unit,
    onRemoveInstalled: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tactile = rememberTactileFeedback()
    val locale = Locale.forLanguageTag(language.code)
    val recommendedProfile = remember(deviceRamGb) {
        DeviceRamAdvisor.recommendedProfileForRamGb(deviceRamGb)
    }
    var heavyWarningProfile by remember { mutableStateOf<LocalAiModelProfile?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("local_model_catalog_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (language) {
                    AppLanguage.KAZAKH -> "Офлайн AI модельдері"
                    AppLanguage.RUSSIAN -> "Локальные AI-модели"
                    AppLanguage.ENGLISH -> "On-device AI Models"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = when (language) {
                    AppLanguage.KAZAKH -> "Құрылғыда ~${deviceRamGb} ГБ ЖЖҚ анықталды. Орын үнемдеу үшін бір ғана белсенді модель сақталады."
                    AppLanguage.RUSSIAN -> "На устройстве ~${deviceRamGb} ГБ ОЗУ. Для экономии памяти хранится одна активная модель."
                    AppLanguage.ENGLISH -> "Detected ~${deviceRamGb} GB RAM. Only one active model is stored at a time to save space."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (modelState is LocalModelState.Error) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = modelState.message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            val profiles = LocalAiModelProfile.entries
            val installedProfile = (modelState as? LocalModelState.Installed)?.profile
            val downloadingState = modelState as? LocalModelState.Downloading

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                profiles.forEachIndexed { index, profile ->
                    val isInstalled = installedProfile == profile
                    val isDownloadingThis = downloadingState?.profile == profile
                    val isRecommended = recommendedProfile == profile
                    val isHeavy = DeviceRamAdvisor.isHeavyForDevice(profile, deviceRamGb)
                    val sizeText = AppStorageManager.formatBytes(profile.approxSizeBytes, locale)

                    SegmentedListItem(
                        selected = isInstalled,
                        enabled = downloadingState == null || isDownloadingThis,
                        onClick = {
                            if (isInstalled || isDownloadingThis) return@SegmentedListItem
                            tactile.onClick()
                            if (isHeavy) {
                                heavyWarningProfile = profile
                            } else {
                                onSelectProfile(profile)
                            }
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = profiles.size),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("model_profile_${profile.id}"),
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isInstalled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = when {
                                        isInstalled -> Icons.Rounded.CheckCircle
                                        profile == LocalAiModelProfile.GEMMA4_E4B || profile == LocalAiModelProfile.GEMMA4_E2B -> Icons.Rounded.AutoAwesome
                                        else -> Icons.Rounded.Memory
                                    },
                                    contentDescription = null,
                                    tint = if (isInstalled) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        trailingContent = {
                            when {
                                isDownloadingThis -> {
                                    IconButton(
                                        onClick = {
                                            tactile.onClick()
                                            onCancelDownload()
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                        )
                                    }
                                }
                                isInstalled -> {
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ) {
                                        Text(
                                            text = when (language) {
                                                AppLanguage.KAZAKH -> "Белсенді"
                                                AppLanguage.RUSSIAN -> "Активна"
                                                AppLanguage.ENGLISH -> "Active"
                                            },
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                        overlineContent = if (isRecommended) {
                            {
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "Ұсынылады"
                                        AppLanguage.RUSSIAN -> "Рекомендуется"
                                        AppLanguage.ENGLISH -> "Recommended"
                                    },
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            null
                        },
                        supportingContent = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = localModelTierLabel(profile, language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = sizeText,
                                        style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "• ${profile.minRecommendedRamGb}+ GB RAM",
                                        style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                        color = if (isHeavy) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                if (isDownloadingThis && downloadingState != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    if (downloadingState.progress > 0f) {
                                        LinearWavyProgressIndicator(
                                            progress = { downloadingState.progress },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        LinearWavyProgressIndicator(
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Text(
                                        text = "${AppStorageManager.formatBytes(downloadingState.downloadedBytes, locale)} / ${AppStorageManager.formatBytes(downloadingState.totalBytes, locale)}",
                                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    enabled = downloadingState == null,
                    onClick = {
                        tactile.onClick()
                        onImportFromDevice()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Файлдан таңдау"
                            AppLanguage.RUSSIAN -> "Из файла"
                            AppLanguage.ENGLISH -> "Import file"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (modelState is LocalModelState.Installed && onRemoveInstalled != null) {
                    FilledTonalButton(
                        enabled = downloadingState == null,
                        onClick = {
                            tactile.onClick()
                            onRemoveInstalled()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Өшіру"
                                AppLanguage.RUSSIAN -> "Удалить"
                                AppLanguage.ENGLISH -> "Remove"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    heavyWarningProfile?.let { warningProfile ->
        AlertDialog(
            onDismissRequest = { heavyWarningProfile = null },
            shape = DialogShape,
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            },
            title = {
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Үлкен модель"
                        AppLanguage.RUSSIAN -> "Тяжёлая модель для устройства"
                        AppLanguage.ENGLISH -> "Heavy Model for This Device"
                    },
                )
            },
            text = {
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "${warningProfile.displayName} кемінде ${warningProfile.minRecommendedRamGb} ГБ ЖЖҚ қажет етеді (сізде ~${deviceRamGb} ГБ). Баяу жұмыс істеуі мүмкін. Құрылғыңызға ${recommendedProfile.displayName} ұсынылады."
                        AppLanguage.RUSSIAN -> "${warningProfile.displayName} рекомендуется для устройств от ${warningProfile.minRecommendedRamGb} ГБ ОЗУ (у вас ~${deviceRamGb} ГБ). Ответы могут быть медленнее. Для вашего телефона лучше подойдёт ${recommendedProfile.displayName}."
                        AppLanguage.ENGLISH -> "${warningProfile.displayName} is recommended for ${warningProfile.minRecommendedRamGb}+ GB RAM devices (detected ~${deviceRamGb} GB). It may run slower. ${recommendedProfile.displayName} is recommended for your phone."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onClick()
                        heavyWarningProfile = null
                        onSelectProfile(recommendedProfile)
                    },
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "${recommendedProfile.displayName} таңдау"
                            AppLanguage.RUSSIAN -> "Выбрать ${recommendedProfile.displayName}"
                            AppLanguage.ENGLISH -> "Use ${recommendedProfile.displayName}"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tactile.onClick()
                        val chosen = warningProfile
                        heavyWarningProfile = null
                        onSelectProfile(chosen)
                    },
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Бәрібір жүктеу"
                            AppLanguage.RUSSIAN -> "Всё равно скачать"
                            AppLanguage.ENGLISH -> "Download anyway"
                        },
                    )
                }
            },
        )
    }
}
