package app.dapter.finance.presentation.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.DapterApp
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.core.ai.runtime.LocalAiModelProfile
import app.dapter.finance.core.ai.runtime.LocalModelState
import app.dapter.finance.presentation.components.LocalAiModelCatalogSheet
import app.dapter.finance.data.local.AppStorageBreakdown
import app.dapter.finance.data.local.AppStorageManager
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale
import kotlinx.coroutines.launch
import app.dapter.finance.presentation.di.LocalAppScreenDependencies

/**
 * Material 3 Expressive Storage & On-Demand AI Model management card inside SettingsScreen.
 * Shows live disk footprint (Database, AI Model, Cache, Backups) and one-tap optimization controls.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StorageSettingsSection(
    modifier: Modifier = Modifier,
    injectedModelManager: LocalAiModelManager? = null,
    injectedLlmService: LiteRtLmServiceImpl? = null,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val language = strings.language
    val locale = remember(language) { Locale.forLanguageTag(language.code) }
    val tactile = rememberTactileFeedback()
    val scope = rememberCoroutineScope()

    val deps = LocalAppScreenDependencies.current
    val modelManager = remember(injectedModelManager, deps.localModelManager, context) {
        injectedModelManager ?: deps.localModelManager ?: LocalAiModelManager(context)
    }
    val llmService = injectedLlmService ?: deps.localLlmService
    val dapterApp = context.applicationContext as? DapterApp

    val modelState by modelManager.state.collectAsState()
    var breakdown by remember { mutableStateOf(AppStorageBreakdown()) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refreshBreakdown() {
        scope.launch {
            breakdown = AppStorageManager.measureBreakdown(context)
        }
    }

    LaunchedEffect(modelState) {
        refreshBreakdown()
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = modelManager.importModelFromUri(uri, uri.lastPathSegment)
                isBusy = false
                statusMessage = res.fold(
                    onSuccess = {
                        when (language) {
                            AppLanguage.KAZAKH -> "AI моделі сәтті импортталды"
                            AppLanguage.RUSSIAN -> "AI-модель успешно импортирована"
                            AppLanguage.ENGLISH -> "AI model imported"
                        }
                    },
                    onFailure = { it.localizedMessage ?: "Import error" },
                )
                refreshBreakdown()
            }
        }
    }

    val cardBg = MaterialTheme.colorScheme.surfaceContainer
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_settings_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = when (language) {
                AppLanguage.KAZAKH -> "ЖАДЫ ЖӘНЕ AI МОДЕЛІ"
                AppLanguage.RUSSIAN -> "ХРАНИЛИЩЕ И AI-МОДЕЛЬ"
                AppLanguage.ENGLISH -> "STORAGE & AI MODEL"
            },
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = subtitleColor,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = BentoCardShape,
            color = cardBg,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header row with total footprint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Деректер өлшемі"
                                AppLanguage.RUSSIAN -> "Размер данных"
                                AppLanguage.ENGLISH -> "App Data Footprint"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = AppStorageManager.formatBytes(breakdown.totalBytes, locale),
                            style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Breakdown rows
                StorageMetricRow(
                    label = when (language) {
                        AppLanguage.KAZAKH -> "Операциялар қоры"
                        AppLanguage.RUSSIAN -> "База операций"
                        AppLanguage.ENGLISH -> "Transactions Database"
                    },
                    value = AppStorageManager.formatBytes(breakdown.databaseBytes, locale),
                )
                StorageMetricRow(
                    label = when (language) {
                        AppLanguage.KAZAKH -> "Локалды AI моделі"
                        AppLanguage.RUSSIAN -> "Локальная AI-модель"
                        AppLanguage.ENGLISH -> "On-Device AI Model"
                    },
                    value = if (breakdown.aiModelBytes > 0L) {
                        AppStorageManager.formatBytes(breakdown.aiModelBytes, locale)
                    } else {
                        when (language) {
                            AppLanguage.KAZAKH -> "Жүктелмеген"
                            AppLanguage.RUSSIAN -> "Не загружена"
                            AppLanguage.ENGLISH -> "Not installed"
                        }
                    },
                )
                StorageMetricRow(
                    label = when (language) {
                        AppLanguage.KAZAKH -> "Кэш және уақытша файлдар"
                        AppLanguage.RUSSIAN -> "Кэш и временные файлы"
                        AppLanguage.ENGLISH -> "Cache & Temp Files"
                    },
                    value = AppStorageManager.formatBytes(breakdown.cacheBytes, locale),
                )
                StorageMetricRow(
                    label = when (language) {
                        AppLanguage.KAZAKH -> "Резервтік көшірмелер"
                        AppLanguage.RUSSIAN -> "Авто-бэкапы"
                        AppLanguage.ENGLISH -> "Auto Backups"
                    },
                    value = AppStorageManager.formatBytes(breakdown.backupsBytes, locale),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // AI Model download progress or controls
                when (val ms = modelState) {
                    is LocalModelState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${ms.profile.displayName} • ${AppStorageManager.formatBytes(ms.downloadedBytes, locale)} / ${AppStorageManager.formatBytes(ms.totalBytes, locale)}",
                                style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (ms.progress > 0f) {
                                LinearProgressIndicator(
                                    progress = { ms.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    modelManager.cancelDownload()
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                            ) {
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "Жүктеуді тоқтату"
                                        AppLanguage.RUSSIAN -> "Отменить загрузку"
                                        AppLanguage.ENGLISH -> "Cancel Download"
                                    },
                                )
                            }
                        }
                    }

                    is LocalModelState.Installed -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = ms.profile?.displayName ?: ms.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                enabled = !isBusy,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                onClick = {
                                    tactile.onClick()
                                    isBusy = true
                                    scope.launch {
                                        val freed = modelManager.deleteAllModelsAndCache(llmService)
                                        isBusy = false
                                        statusMessage = when (language) {
                                            AppLanguage.KAZAKH -> "Босатылды: ${AppStorageManager.formatBytes(freed, locale)}"
                                            AppLanguage.RUSSIAN -> "Освобождено: ${AppStorageManager.formatBytes(freed, locale)}"
                                            AppLanguage.ENGLISH -> "Freed ${AppStorageManager.formatBytes(freed, locale)}"
                                        }
                                        refreshBreakdown()
                                    }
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
                                        AppLanguage.KAZAKH -> "Модельді өшіру"
                                        AppLanguage.RUSSIAN -> "Удалить модель"
                                        AppLanguage.ENGLISH -> "Remove Model"
                                    },
                                )
                            }
                        }
                    }

                    else -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    tactile.onClick()
                                    modelManager.downloadModel(
                                        profile = modelManager.recommendedProfile(),
                                        llmService = llmService,
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "AI жүктеу (${modelManager.recommendedProfile().displayName})"
                                        AppLanguage.RUSSIAN -> "Скачать ${modelManager.recommendedProfile().displayName}"
                                        AppLanguage.ENGLISH -> "Download ${modelManager.recommendedProfile().displayName}"
                                    },
                                )
                            }
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    tactile.onClick()
                                    importLauncher.launch(arrayOf("*/*"))
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "Файлдан"
                                        AppLanguage.RUSSIAN -> "Из файла"
                                        AppLanguage.ENGLISH -> "Import"
                                    },
                                )
                            }
                        }
                    }
                }

                // Maintenance actions: Optimize DB + Clear Cache
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        enabled = !isBusy && dapterApp != null,
                        onClick = {
                            tactile.onClick()
                            val app = dapterApp ?: return@FilledTonalButton
                            isBusy = true
                            scope.launch {
                                val report = AppStorageManager.optimizeUserData(
                                    context = context,
                                    database = app.database,
                                    userProfileManager = app.userProfileManager,
                                )
                                isBusy = false
                                statusMessage = when (language) {
                                    AppLanguage.KAZAKH -> "Қор оңтайландырылды (${AppStorageManager.formatBytes(report.freedBytes, locale)})"
                                    AppLanguage.RUSSIAN -> "База сжата (освобождено ${AppStorageManager.formatBytes(report.freedBytes, locale)})"
                                    AppLanguage.ENGLISH -> "Database optimized (${AppStorageManager.formatBytes(report.freedBytes, locale)} freed)"
                                }
                                refreshBreakdown()
                            }
                        },
                        modifier = Modifier.testTag("settings_optimize_db_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Қорды сығу"
                                AppLanguage.RUSSIAN -> "Сжать базу"
                                AppLanguage.ENGLISH -> "Optimize DB"
                            },
                        )
                    }

                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            tactile.onClick()
                            isBusy = true
                            scope.launch {
                                val freed = AppStorageManager.clearCaches(context)
                                isBusy = false
                                statusMessage = when (language) {
                                    AppLanguage.KAZAKH -> "Кэш тазартылды: ${AppStorageManager.formatBytes(freed, locale)}"
                                    AppLanguage.RUSSIAN -> "Кэш очищен: ${AppStorageManager.formatBytes(freed, locale)}"
                                    AppLanguage.ENGLISH -> "Cache cleared: ${AppStorageManager.formatBytes(freed, locale)}"
                                }
                                refreshBreakdown()
                            }
                        },
                        modifier = Modifier.testTag("settings_clear_cache_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Кэшті тазарту"
                                AppLanguage.RUSSIAN -> "Очистить кэш"
                                AppLanguage.ENGLISH -> "Clear Cache"
                            },
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.tabularMoney(),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
