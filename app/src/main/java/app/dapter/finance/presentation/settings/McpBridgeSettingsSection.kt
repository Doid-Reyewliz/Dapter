package app.dapter.finance.presentation.settings

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ai.mcp.BlindRelayTileStatus
import app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer
import app.dapter.finance.core.ai.mcp.RelaySessionTtl
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.delay
import app.dapter.finance.presentation.di.LocalAppScreenDependencies

/**
 * Material 3 Expressive Local MCP Bridge control card in SettingsScreen.
 * Allows starting a time-limited loopback-only (`127.0.0.1:8765`) read-only MCP session with
 * a single-use 6-digit pairing code for external desktop AI agents (Claude, Gemini, Cursor).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun McpBridgeSettingsSection(
    modifier: Modifier = Modifier,
    mcpServer: LocalMcpLoopbackServer? = null,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val language = strings.language
    val tactile = rememberTactileFeedback()

    val server = mcpServer ?: LocalAppScreenDependencies.current.mcpLoopbackServer ?: return
    val relay = server.relayService

    val isRunning by server.isRunning.collectAsState()
    val servedRequests by server.servedRequests.collectAsState()
    val lastError by server.lastError.collectAsState()
    val selectedTtl by relay.selectedTtl.collectAsState()
    val ticket by relay.currentPairingTicket.collectAsState()
    val activeSession by relay.activeSession.collectAsState()
    val tileState by relay.tileState.collectAsState()

    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    // Keep countdown & expiration fresh while running
    LaunchedEffect(isRunning, tileState.status) {
        while (isRunning) {
            delay(5_000L)
            relay.refreshStatus()
        }
    }

    val statusText = when (tileState.status) {
        BlindRelayTileStatus.ACTIVE -> when (language) {
            AppLanguage.KAZAKH -> "Белсенді (${tileState.remainingMinutes} мин)"
            AppLanguage.RUSSIAN -> "Активен (${tileState.remainingMinutes} мин)"
            AppLanguage.ENGLISH -> "Active (${tileState.remainingMinutes}m left)"
        }
        BlindRelayTileStatus.AWAITING_PAIRING -> when (language) {
            AppLanguage.KAZAKH -> "Код күтуде"
            AppLanguage.RUSSIAN -> "Ожидает код"
            AppLanguage.ENGLISH -> "Awaiting code"
        }
        BlindRelayTileStatus.EXPIRED -> when (language) {
            AppLanguage.KAZAKH -> "Мерзімі өтті"
            AppLanguage.RUSSIAN -> "Сессия истекла"
            AppLanguage.ENGLISH -> "Expired"
        }
        BlindRelayTileStatus.REVOKED -> when (language) {
            AppLanguage.KAZAKH -> "Өшірілді"
            AppLanguage.RUSSIAN -> "Отозван"
            AppLanguage.ENGLISH -> "Revoked"
        }
        BlindRelayTileStatus.INACTIVE -> when (language) {
            AppLanguage.KAZAKH -> "Өшірулі"
            AppLanguage.RUSSIAN -> "Выключен"
            AppLanguage.ENGLISH -> "Inactive"
        }
    }

    val isLive = isRunning && (tileState.status == BlindRelayTileStatus.ACTIVE || tileState.status == BlindRelayTileStatus.AWAITING_PAIRING)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mcp_bridge_settings_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = when (language) {
                AppLanguage.KAZAKH -> "ЛОКАЛДЫ AI КӨПІРІ (MCP)"
                AppLanguage.RUSSIAN -> "ЛОКАЛЬНЫЙ MCP-МОСТ"
                AppLanguage.ENGLISH -> "LOCAL MCP BRIDGE"
            },
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Surface(
            shape = BentoCardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (tileState.status == BlindRelayTileStatus.ACTIVE) {
                                    MaterialTheme.mintBadgeColor
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hub,
                            contentDescription = null,
                            tint = if (tileState.status == BlindRelayTileStatus.ACTIVE) {
                                MaterialTheme.onMintBadgeColor
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Десктоп AI агенттеріне оқу режимі"
                                AppLanguage.RUSSIAN -> "Доступ для локальных AI-агентов"
                                AppLanguage.ENGLISH -> "Read-Only Desktop AI Access"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Тек 127.0.0.1 • тек оқу • интернетсіз"
                                AppLanguage.RUSSIAN -> "Только 127.0.0.1 • чтение • без выхода в сеть"
                                AppLanguage.ENGLISH -> "Loopback 127.0.0.1 only • read-only • offline"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = PillShape,
                        color = if (tileState.status == BlindRelayTileStatus.ACTIVE) {
                            MaterialTheme.mintBadgeColor
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (tileState.status == BlindRelayTileStatus.ACTIVE) {
                            MaterialTheme.onMintBadgeColor
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // TTL Selector (15 / 30 / 60 min)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Уақыт:"
                            AppLanguage.RUSSIAN -> "Таймер:"
                            AppLanguage.ENGLISH -> "TTL:"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RelaySessionTtl.entries.forEach { ttl ->
                        FilterChip(
                            selected = selectedTtl == ttl,
                            onClick = {
                                tactile.onClick()
                                relay.setSessionTtl(ttl)
                            },
                            shape = ChipShape,
                            label = {
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "${ttl.minutes} мин"
                                        AppLanguage.RUSSIAN -> "${ttl.minutes} мин"
                                        AppLanguage.ENGLISH -> "${ttl.minutes}m"
                                    },
                                    style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                )
                            },
                        )
                    }
                }

                // Pairing Code Display when awaiting pairing
                val currentTicket = ticket
                if (isLive && currentTicket != null && !currentTicket.isConsumed && activeSession == null) {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = when (language) {
                                        AppLanguage.KAZAKH -> "Бір реттік 6 таңбалы код"
                                        AppLanguage.RUSSIAN -> "Одноразовый 6-значный код"
                                        AppLanguage.ENGLISH -> "One-time 6-digit pairing code"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val spacedCode = if (currentTicket.code.length == 6) {
                                "${currentTicket.code.substring(0, 3)} ${currentTicket.code.substring(3)}"
                            } else {
                                currentTicket.code
                            }
                            Text(
                                text = spacedCode,
                                style = MaterialTheme.typography.headlineMedium.tabularMoney(),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("mcp_pairing_code_text"),
                            )
                            Text(
                                text = "${server.adbForwardCommand}  •  http://${server.bindAddress}/mcp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Active Session Details
                val session = activeSession
                if (isLive && session != null) {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = session.clientName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Сұраныстар: $servedRequests • http://${server.bindAddress}/mcp"
                                    AppLanguage.RUSSIAN -> "Запросов: $servedRequests • http://${server.bindAddress}/mcp"
                                    AppLanguage.ENGLISH -> "Requests: $servedRequests • http://${server.bindAddress}/mcp"
                                },
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Action Buttons
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isLive) {
                        Button(
                            onClick = {
                                tactile.onSuccess()
                                copiedFeedback = null
                                server.startPairingSession(selectedTtl)
                            },
                            modifier = Modifier.testTag("mcp_start_session_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Код алу және қосу"
                                    AppLanguage.RUSSIAN -> "Получить код и запустить"
                                    AppLanguage.ENGLISH -> "Generate Code & Start"
                                },
                            )
                        }
                    } else {
                        FilledTonalButton(
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            onClick = {
                                tactile.onDelete()
                                copiedFeedback = null
                                server.stopAndRevoke()
                            },
                            modifier = Modifier.testTag("mcp_revoke_session_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Тоқтату"
                                    AppLanguage.RUSSIAN -> "Остановить"
                                    AppLanguage.ENGLISH -> "Stop & Revoke"
                                },
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val snippet = buildString {
                                    append(server.adbForwardCommand)
                                    val c = ticket?.takeIf { !it.isConsumed }?.code
                                    if (c != null) {
                                        append("\n# Pair: curl -X POST -H 'Content-Type: application/json' http://${server.bindAddress}/pair -d '{\"code\":\"$c\",\"clientName\":\"Desktop\"}'")
                                    }
                                    append("\n# MCP: http://${server.bindAddress}/mcp")
                                }
                                val clip = ClipData.newPlainText("Dapter MCP", snippet).apply {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        description.extras = PersistableBundle().apply {
                                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                        }
                                    }
                                }
                                cm?.setPrimaryClip(clip)
                                copiedFeedback = when (language) {
                                    AppLanguage.KAZAKH -> "Пәрмен көшірілді"
                                    AppLanguage.RUSSIAN -> "Команда подключения скопирована"
                                    AppLanguage.ENGLISH -> "Connection command copied"
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Көшіру"
                                    AppLanguage.RUSSIAN -> "Копировать"
                                    AppLanguage.ENGLISH -> "Copy"
                                },
                            )
                        }
                    }
                }

                if (!copiedFeedback.isNullOrBlank()) {
                    Text(
                        text = copiedFeedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!lastError.isNullOrBlank()) {
                    Text(
                        text = lastError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
