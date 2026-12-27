package app.dapter.finance.presentation.dialogs

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor

object OnboardingPrefs {
    private const val PREFS_NAME = "dapter_onboarding_prefs"
    private const val KEY_COMPLETED_V1 = "onboarding_completed_v1"

    fun isCompleted(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_COMPLETED_V1, false)

    fun markCompleted(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COMPLETED_V1, true)
            .apply()
    }
}

/**
 * Compact, skippable 3-step M3 Expressive Guided Onboarding dialog for first-run users:
 * 1. Language & offline-first privacy introduction
 * 2. Bank Push auto-capture & battery optimization setup
 * 3. First action launchpad (Import Statement / Add Transaction / Explore)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingSetupDialog(
    currentLanguage: AppLanguage,
    isNotificationListenerEnabled: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenBankImport: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    var step by rememberSaveable { mutableIntStateOf(0) }

    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val isIgnoringBattery = remember(context, step) {
        powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    ExpressiveDialog(onDismissRequest = onFinish) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .testTag("onboarding_setup_dialog"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Step indicator dots + Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (idx in 0..2) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (idx == step) 22.dp else 6.dp)
                                .clip(PillShape)
                                .background(
                                    if (idx == step) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                        )
                    }
                }
                TextButton(
                    onClick = {
                        tactile.onToggle()
                        onFinish()
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("onboarding_skip_btn")
                ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Өткізу"
                            AppLanguage.RUSSIAN -> "Пропустить"
                            AppLanguage.ENGLISH -> "Skip"
                        },
                        style = MaterialTheme.typography.labelMediumEmphasized
                    )
                }
            }

            when (step) {
                0 -> {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Dapter-ге қош келдіңіз!"
                            AppLanguage.RUSSIAN -> "Добро пожаловать в Dapter!"
                            AppLanguage.ENGLISH -> "Welcome to Dapter!"
                        },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Барлық қаржы деректеріңіз тек осы құрылғыда сақталады. Ыңғайлы тілді таңдаңыз:"
                            AppLanguage.RUSSIAN -> "Все ваши финансы хранятся локально и приватно на этом устройстве. Выберите язык интерфейса:"
                            AppLanguage.ENGLISH -> "Your finances stay 100% private and offline on this device. Choose your preferred language:"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    M3ExpressiveConnectedButtonGroup(
                        items = listOf(
                            M3ButtonGroupItem(AppLanguage.KAZAKH, "Қазақша", testTag = "onboarding_lang_kk"),
                            M3ButtonGroupItem(AppLanguage.RUSSIAN, "Русский", testTag = "onboarding_lang_ru"),
                            M3ButtonGroupItem(AppLanguage.ENGLISH, "English", testTag = "onboarding_lang_en")
                        ),
                        selectedValue = currentLanguage,
                        onValueSelected = { lang ->
                            tactile.onToggle()
                            onSelectLanguage(lang)
                        },
                        height = 48.dp,
                        showCheckmarkOnSelected = false
                    )
                }

                1 -> {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                if (isNotificationListenerEnabled) MaterialTheme.mintBadgeColor
                                else MaterialTheme.colorScheme.secondaryContainer
                            )
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isNotificationListenerEnabled) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = if (isNotificationListenerEnabled) MaterialTheme.onMintBadgeColor
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Банк Push-хабарламаларын автоматты оқу"
                            AppLanguage.RUSSIAN -> "Авто-учёт банковских Push"
                            AppLanguage.ENGLISH -> "Auto-Capture Bank Pushes"
                        },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Kaspi, Halyk, Freedom және басқа банктердің шығындарын қолмен енгізбей-ақ тіркеңіз."
                            AppLanguage.RUSSIAN -> "Dapter автоматически фиксирует траты из уведомлений Kaspi, Halyk, Freedom и других банков без ручного ввода."
                            AppLanguage.ENGLISH -> "Automatically capture expenses from Kaspi, Halyk, Freedom and other bank notifications offline."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("onboarding_notif_perm_btn")
                        ) {
                            Icon(
                                imageVector = if (isNotificationListenerEnabled) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isNotificationListenerEnabled) {
                                    when (strings.language) {
                                        AppLanguage.KAZAKH -> "Хабарламаға рұқсат қосулы"
                                        AppLanguage.RUSSIAN -> "Доступ к уведомлениям включён"
                                        AppLanguage.ENGLISH -> "Notification Access Enabled"
                                    }
                                } else {
                                    when (strings.language) {
                                        AppLanguage.KAZAKH -> "Хабарлама оқуға рұқсат беру"
                                        AppLanguage.RUSSIAN -> "Включить доступ к уведомлениям"
                                        AppLanguage.ENGLISH -> "Enable Notification Access"
                                    }
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isIgnoringBattery && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            OutlinedButton(
                                onClick = {
                                    tactile.onClick()
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                },
                                shapes = ButtonDefaults.shapes(),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("onboarding_battery_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Батарея шектеуін алып тастау"
                                        AppLanguage.RUSSIAN -> "Убрать ограничения батареи"
                                        AppLanguage.ENGLISH -> "Disable Battery Restrictions"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Бәрі дайын!"
                            AppLanguage.RUSSIAN -> "Всё готово к старту!"
                            AppLanguage.ENGLISH -> "You're All Set!"
                        },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Kaspi/Halyk PDF үзіндісін бір рет басып жүктеңіз (немесе «Бөлісу» арқылы Dapter-ге жіберіңіз) немесе алғашқы операцияны қосыңыз."
                            AppLanguage.RUSSIAN -> "Импортируйте PDF/CSV выписку из банка (или просто нажмите «Поделиться» файлом в Dapter) или добавьте первую операцию."
                            AppLanguage.ENGLISH -> "Import a bank PDF/CSV statement (or share any statement directly into Dapter) or record your first transaction."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                onFinish()
                                onOpenBankImport()
                            },
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("onboarding_import_statement_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Банк үзіндісін жүктеу (PDF / CSV)"
                                        AppLanguage.RUSSIAN -> "Загрузить выписку банка (PDF / CSV)"
                                        AppLanguage.ENGLISH -> "Import Bank Statement (PDF / CSV)"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                tactile.onClick()
                                onFinish()
                                onOpenAddTransaction()
                            },
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("onboarding_add_tx_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = when (strings.language) {
                                        AppLanguage.KAZAKH -> "Алғашқы операцияны қосу"
                                        AppLanguage.RUSSIAN -> "Добавить первую операцию"
                                        AppLanguage.ENGLISH -> "Add First Transaction"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = {
                            tactile.onToggle()
                            step -= 1
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Артқа"
                                AppLanguage.RUSSIAN -> "Назад"
                                AppLanguage.ENGLISH -> "Back"
                            }
                        )
                    }
                }

                Button(
                    onClick = {
                        tactile.onClick()
                        if (step < 2) {
                            step += 1
                        } else {
                            onFinish()
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("onboarding_next_btn")
                ) {
                    Text(
                        text = if (step < 2) {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Келесі"
                                AppLanguage.RUSSIAN -> "Далее"
                                AppLanguage.ENGLISH -> "Next"
                            }
                        } else {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Бастау"
                                AppLanguage.RUSSIAN -> "Начать"
                                AppLanguage.ENGLISH -> "Get Started"
                            }
                        },
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                    if (step < 2) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
