package app.dapter.finance.core.ai.mcp

import android.os.Build
import android.service.quicksettings.Tile
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Supported TTL presets (in minutes) for blind local MCP pairing sessions.
 */
enum class RelaySessionTtl(val minutes: Int) {
    MINUTES_15(15),
    MINUTES_30(30),
    MINUTES_60(60);

    val durationMillis: Long
        get() = minutes * 60_000L

    companion object {
        val SUPPORTED_MINUTES: Set<Int> = setOf(15, 30, 60)

        fun fromMinutes(minutes: Int): RelaySessionTtl? =
            entries.firstOrNull { it.minutes == minutes }

        fun requireMinutes(minutes: Int): RelaySessionTtl =
            fromMinutes(minutes) ?: throw IllegalArgumentException(
                "Unsupported MCP relay TTL: $minutes min. Allowed values: 15, 30, 60.",
            )
    }
}

/** High-level lifecycle state rendered by the Quick Settings tile for the blind MCP bridge. */
enum class BlindRelayTileStatus {
    INACTIVE,
    AWAITING_PAIRING,
    ACTIVE,
    REVOKED,
    EXPIRED,
}

/**
 * Snapshot model for Android QuickSettingsTile (`TileService`) representing the current
 * blind local MCP bridge state without requiring network permissions.
 */
data class BlindRelayTileState(
    val status: BlindRelayTileStatus = BlindRelayTileStatus.INACTIVE,
    val isActive: Boolean = false,
    val title: String = "Слепой MCP-мост",
    val subtitle: String = "Локальный доступ выключен",
    val contentDescription: String = "Локальный слепой MCP-мост отключён",
    val androidTileState: Int = Tile.STATE_INACTIVE,
    val ttlMinutes: Int = RelaySessionTtl.MINUTES_30.minutes,
    val remainingMinutes: Int = 0,
    val bindHost: String = BlindMcpRelayService.LOCAL_LOOPBACK_HOST,
    val directInternetBlocked: Boolean = true,
    val activeSessionId: String? = null,
) {
    fun applyToTile(tile: Tile) {
        tile.label = title
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.contentDescription = contentDescription
        }
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

enum class PairingFailureReason {
    INVALID_FORMAT,
    NO_ACTIVE_CODE,
    CODE_MISMATCH,
    CODE_ALREADY_USED,
    CODE_EXPIRED,
    TOO_MANY_ATTEMPTS,
    UNSUPPORTED_TTL,
}

data class PairingCodeTicket(
    val code: String,
    val issuedAtMillis: Long,
    val expiresAtMillis: Long,
    val ttlMinutes: Int,
    val isConsumed: Boolean = false,
)

data class BlindRelaySession(
    val sessionId: String,
    val clientName: String,
    val bindHost: String,
    val bindPort: Int,
    val ttlMinutes: Int,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val directInternetAccessAllowed: Boolean = false,
)

data class PairingResult(
    val isValid: Boolean,
    val session: BlindRelaySession? = null,
    val failureReason: PairingFailureReason? = null,
    val remainingAttempts: Int = 0,
    val message: String? = null,
)

data class RelayAuthorizationResult(
    val allowed: Boolean,
    val reason: String? = null,
)

/**
 * Blind local-only MCP bridge manager.
 *
 * Security & privacy invariants:
 * - Binds strictly to loopback hosts (`127.0.0.1` / `localhost` / `::1`) with zero open-internet access.
 * - Issues cryptographically random 6-digit single-use pairing codes.
 * - Enforces configurable session TTL (`15`, `30`, `60` minutes) and immediate revocation via [revokeSession].
 * - Maintains a reactive [BlindRelayTileState] model suitable for Android `QuickSettingsTile`.
 */
class BlindMcpRelayService(
    private val bindHost: String = LOCAL_LOOPBACK_HOST,
    private val bindPort: Int = DEFAULT_LOOPBACK_PORT,
    defaultTtl: RelaySessionTtl = RelaySessionTtl.MINUTES_30,
    private val pairingCodeValidityMillis: Long = DEFAULT_PAIRING_CODE_VALIDITY_MS,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    init {
        require(isLoopbackHost(bindHost)) {
            "BlindMcpRelayService forbids non-loopback host '$bindHost'. Direct internet access is disabled."
        }
        require(bindPort in 1024..65535) {
            "Bind port must be an unprivileged local port (1024..65535), got $bindPort."
        }
        require(pairingCodeValidityMillis > 0L) {
            "Pairing code validity must be positive."
        }
    }

    private val lock = Any()
    private var failedAttempts: Int = 0

    private val _selectedTtl = MutableStateFlow(defaultTtl)
    val selectedTtl: StateFlow<RelaySessionTtl> = _selectedTtl.asStateFlow()

    private val _currentPairingTicket = MutableStateFlow<PairingCodeTicket?>(null)
    val currentPairingTicket: StateFlow<PairingCodeTicket?> = _currentPairingTicket.asStateFlow()

    private val _activeSession = MutableStateFlow<BlindRelaySession?>(null)
    val activeSession: StateFlow<BlindRelaySession?> = _activeSession.asStateFlow()

    private val _tileState = MutableStateFlow(
        BlindRelayTileState(
            ttlMinutes = defaultTtl.minutes,
            bindHost = bindHost,
        ),
    )
    val tileState: StateFlow<BlindRelayTileState> = _tileState.asStateFlow()

    /** Indicates whether direct open-internet egress is permitted (always `false` by design). */
    val directInternetAccessAllowed: Boolean = false

    fun setSessionTtl(ttl: RelaySessionTtl) {
        synchronized(lock) {
            _selectedTtl.value = ttl
            refreshStateLocked(now = clock())
        }
    }

    fun setSessionTtlMinutes(minutes: Int) {
        setSessionTtl(RelaySessionTtl.requireMinutes(minutes))
    }

    /**
     * Generates a fresh 6-digit single-use pairing code and invalidates any previously unconsumed code.
     */
    fun generatePairingCode(
        ttl: RelaySessionTtl = _selectedTtl.value,
    ): PairingCodeTicket = synchronized(lock) {
        val now = clock()
        _selectedTtl.value = ttl
        failedAttempts = 0

        val numericCode = secureRandom.nextInt(PAIRING_CODE_UPPER_BOUND)
        val formattedCode = numericCode.toString().padStart(PAIRING_CODE_LENGTH, '0')
        val ticket = PairingCodeTicket(
            code = formattedCode,
            issuedAtMillis = now,
            expiresAtMillis = now + pairingCodeValidityMillis,
            ttlMinutes = ttl.minutes,
            isConsumed = false,
        )
        _currentPairingTicket.value = ticket
        updateTileForPairingTicketLocked(ticket)
        return@synchronized ticket
    }

    fun generatePairingCode(ttlMinutes: Int): PairingCodeTicket =
        generatePairingCode(RelaySessionTtl.requireMinutes(ttlMinutes))

    /** Checks syntax only (`^\d{6}$`) without consuming any pairing ticket. */
    fun isWellFormedPairingCode(code: String): Boolean =
        code.length == PAIRING_CODE_LENGTH && code.all { it in '0'..'9' }

    /**
     * Validates a 6-digit pairing code and atomically consumes it on success, starting a local
     * session bounded to [ttlMinutes] (`15`, `30`, or `60`).
     */
    fun validatePairingCode(
        code: String,
        ttlMinutes: Int? = null,
        clientName: String = DEFAULT_CLIENT_NAME,
    ): PairingResult = synchronized(lock) {
        val now = clock()
        val trimmedCode = code.trim()
        if (!isWellFormedPairingCode(trimmedCode)) {
            return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.INVALID_FORMAT,
                remainingAttempts = (MAX_PAIRING_ATTEMPTS - failedAttempts).coerceAtLeast(0),
                message = "Код сопряжения должен состоять ровно из 6 цифр.",
            )
        }

        val ticket = _currentPairingTicket.value
            ?: return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.NO_ACTIVE_CODE,
                remainingAttempts = 0,
                message = "Активный код сопряжения не сгенерирован.",
            )

        val ticketTtl = RelaySessionTtl.fromMinutes(ticket.ttlMinutes) ?: _selectedTtl.value
        val resolvedTtl = if (ttlMinutes != null) {
            val requestedTtl = RelaySessionTtl.fromMinutes(ttlMinutes) ?: return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.UNSUPPORTED_TTL,
                remainingAttempts = (MAX_PAIRING_ATTEMPTS - failedAttempts).coerceAtLeast(0),
                message = "Поддерживается только TTL 15, 30 или 60 минут.",
            )
            // Never allow the connecting client to escalate TTL beyond the user-authorized ticket TTL
            if (requestedTtl.minutes <= ticketTtl.minutes) requestedTtl else ticketTtl
        } else {
            ticketTtl
        }

        if (ticket.isConsumed) {
            return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.CODE_ALREADY_USED,
                remainingAttempts = 0,
                message = "Одноразовый код уже был использован.",
            )
        }

        if (now > ticket.expiresAtMillis) {
            _currentPairingTicket.value = ticket.copy(isConsumed = true)
            refreshStateLocked(now = now, forceExpiredStatus = true)
            return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.CODE_EXPIRED,
                remainingAttempts = 0,
                message = "Срок действия кода сопряжения истёк.",
            )
        }

        if (failedAttempts >= MAX_PAIRING_ATTEMPTS) {
            _currentPairingTicket.value = ticket.copy(isConsumed = true)
            return@synchronized PairingResult(
                isValid = false,
                failureReason = PairingFailureReason.TOO_MANY_ATTEMPTS,
                remainingAttempts = 0,
                message = "Превышено число попыток ввода кода. Сгенерируйте новый код.",
            )
        }

        if (!constantTimeEquals(trimmedCode, ticket.code)) {
            failedAttempts += 1
            val left = (MAX_PAIRING_ATTEMPTS - failedAttempts).coerceAtLeast(0)
            if (left == 0) {
                _currentPairingTicket.value = ticket.copy(isConsumed = true)
            }
            return@synchronized PairingResult(
                isValid = false,
                failureReason = if (left == 0) {
                    PairingFailureReason.TOO_MANY_ATTEMPTS
                } else {
                    PairingFailureReason.CODE_MISMATCH
                },
                remainingAttempts = left,
                message = "Неверный 6-значный код сопряжения.",
            )
        }

        // Consume single-use code atomically before issuing session.
        _currentPairingTicket.value = ticket.copy(isConsumed = true)
        failedAttempts = 0
        _selectedTtl.value = resolvedTtl

        val sanitizedClient = clientName.trim().ifEmpty { DEFAULT_CLIENT_NAME }.take(64)
        val session = BlindRelaySession(
            sessionId = UUID.randomUUID().toString(),
            clientName = sanitizedClient,
            bindHost = bindHost,
            bindPort = bindPort,
            ttlMinutes = resolvedTtl.minutes,
            createdAtMillis = now,
            expiresAtMillis = now + resolvedTtl.durationMillis,
            directInternetAccessAllowed = false,
        )
        _activeSession.value = session
        _tileState.value = buildActiveTileState(session, now)

        return@synchronized PairingResult(
            isValid = true,
            session = session,
            failureReason = null,
            remainingAttempts = MAX_PAIRING_ATTEMPTS,
            message = "Локальная MCP-сессия активна (${resolvedTtl.minutes} мин).",
        )
    }

    /** Convenience overload accepting [RelaySessionTtl]. */
    fun pairWithCode(
        code: String,
        ttl: RelaySessionTtl? = null,
        clientName: String = DEFAULT_CLIENT_NAME,
    ): PairingResult = validatePairingCode(
        code = code,
        ttlMinutes = ttl?.minutes,
        clientName = clientName,
    )

    /** Returns `true` if a non-revoked session exists and has not exceeded its TTL. */
    fun isSessionActive(): Boolean = synchronized(lock) {
        val now = clock()
        refreshStateLocked(now = now)
        val session = _activeSession.value ?: return@synchronized false
        now < session.expiresAtMillis
    }

    /** Re-evaluates TTL expiration against [clock] and returns the updated [BlindRelayTileState]. */
    fun refreshStatus(): BlindRelayTileState = synchronized(lock) {
        refreshStateLocked(now = clock())
        _tileState.value
    }

    /**
     * Immediately revokes the active local MCP session and any pending single-use code,
     * transitioning [tileState] to inactive (`REVOKED`).
     */
    fun revokeSession(reason: String = "Отозвано пользователем") {
        synchronized(lock) {
            _activeSession.value = null
            _currentPairingTicket.value = _currentPairingTicket.value?.copy(isConsumed = true)
            failedAttempts = 0
            _tileState.value = BlindRelayTileState(
                status = BlindRelayTileStatus.REVOKED,
                isActive = false,
                title = "Слепой MCP-мост",
                subtitle = reason,
                contentDescription = "Локальный слепой MCP-мост отозван: $reason",
                androidTileState = Tile.STATE_INACTIVE,
                ttlMinutes = _selectedTtl.value.minutes,
                remainingMinutes = 0,
                bindHost = bindHost,
                directInternetBlocked = true,
                activeSessionId = null,
            )
        }
    }

    /**
     * Verifies whether an incoming local MCP request is authorized under the blind relay policy:
     * active non-expired session matching [sessionId] and strict loopback-only [targetHost].
     */
    fun authorizeRelayCall(
        sessionId: String,
        targetHost: String = bindHost,
    ): RelayAuthorizationResult = synchronized(lock) {
        if (!isLoopbackHost(targetHost)) {
            return@synchronized RelayAuthorizationResult(
                allowed = false,
                reason = "Direct internet/non-loopback access is forbidden ($targetHost).",
            )
        }
        val now = clock()
        refreshStateLocked(now = now)
        val session = _activeSession.value
            ?: return@synchronized RelayAuthorizationResult(
                allowed = false,
                reason = "No active local MCP session.",
            )
        if (!constantTimeEquals(sessionId, session.sessionId)) {
            return@synchronized RelayAuthorizationResult(
                allowed = false,
                reason = "Session ID mismatch or revoked.",
            )
        }
        if (now >= session.expiresAtMillis) {
            return@synchronized RelayAuthorizationResult(
                allowed = false,
                reason = "Session TTL expired.",
            )
        }
        return@synchronized RelayAuthorizationResult(allowed = true)
    }

    private fun refreshStateLocked(
        now: Long,
        forceExpiredStatus: Boolean = false,
    ) {
        val session = _activeSession.value
        if (session != null) {
            if (now >= session.expiresAtMillis) {
                _activeSession.value = null
                _tileState.value = BlindRelayTileState(
                    status = BlindRelayTileStatus.EXPIRED,
                    isActive = false,
                    title = "Слепой MCP-мост",
                    subtitle = "Сессия истекла (${session.ttlMinutes} мин)",
                    contentDescription = "Сессия слепого MCP-моста истекла",
                    androidTileState = Tile.STATE_INACTIVE,
                    ttlMinutes = _selectedTtl.value.minutes,
                    remainingMinutes = 0,
                    bindHost = bindHost,
                    directInternetBlocked = true,
                    activeSessionId = null,
                )
            } else {
                _tileState.value = buildActiveTileState(session, now)
            }
            return
        }

        val ticket = _currentPairingTicket.value
        if (ticket != null && !ticket.isConsumed && now <= ticket.expiresAtMillis) {
            updateTileForPairingTicketLocked(ticket)
        } else if (forceExpiredStatus || (_tileState.value.status == BlindRelayTileStatus.AWAITING_PAIRING)) {
            if (ticket != null && !ticket.isConsumed && now > ticket.expiresAtMillis) {
                _currentPairingTicket.value = ticket.copy(isConsumed = true)
            }
            _tileState.value = BlindRelayTileState(
                status = BlindRelayTileStatus.EXPIRED,
                isActive = false,
                title = "Слепой MCP-мост",
                subtitle = "Код сопряжения истёк",
                contentDescription = "Код сопряжения слепого MCP-моста истёк",
                androidTileState = Tile.STATE_INACTIVE,
                ttlMinutes = _selectedTtl.value.minutes,
                remainingMinutes = 0,
                bindHost = bindHost,
                directInternetBlocked = true,
                activeSessionId = null,
            )
        } else if (_tileState.value.status == BlindRelayTileStatus.INACTIVE) {
            _tileState.value = _tileState.value.copy(
                ttlMinutes = _selectedTtl.value.minutes,
            )
        }
    }

    private fun updateTileForPairingTicketLocked(ticket: PairingCodeTicket) {
        _tileState.value = BlindRelayTileState(
            status = BlindRelayTileStatus.AWAITING_PAIRING,
            isActive = false,
            title = "Слепой MCP-мост",
            subtitle = "Ожидание кода (${ticket.ttlMinutes} мин)",
            contentDescription = "Слепой MCP-мост ожидает подтверждения одноразового кода",
            androidTileState = Tile.STATE_INACTIVE,
            ttlMinutes = ticket.ttlMinutes,
            remainingMinutes = 0,
            bindHost = bindHost,
            directInternetBlocked = true,
            activeSessionId = null,
        )
    }

    private fun buildActiveTileState(session: BlindRelaySession, now: Long): BlindRelayTileState {
        val remainingMs = (session.expiresAtMillis - now).coerceAtLeast(0L)
        val remainingMins = ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        return BlindRelayTileState(
            status = BlindRelayTileStatus.ACTIVE,
            isActive = true,
            title = "Слепой MCP-мост",
            subtitle = "Активен ($remainingMins мин • $bindHost)",
            contentDescription = "Локальный слепой MCP-мост активен, осталось $remainingMins мин",
            androidTileState = Tile.STATE_ACTIVE,
            ttlMinutes = session.ttlMinutes,
            remainingMinutes = remainingMins,
            bindHost = session.bindHost,
            directInternetBlocked = true,
            activeSessionId = session.sessionId,
        )
    }

    private fun constantTimeEquals(left: String, right: String): Boolean =
        MessageDigest.isEqual(
            left.toByteArray(Charsets.UTF_8),
            right.toByteArray(Charsets.UTF_8),
        )

    companion object {
        const val LOCAL_LOOPBACK_HOST: String = "127.0.0.1"
        const val DEFAULT_LOOPBACK_PORT: Int = 8765
        const val PAIRING_CODE_LENGTH: Int = 6
        private const val PAIRING_CODE_UPPER_BOUND: Int = 1_000_000
        const val DEFAULT_PAIRING_CODE_VALIDITY_MS: Long = 5 * 60_000L
        const val MAX_PAIRING_ATTEMPTS: Int = 5
        private const val DEFAULT_CLIENT_NAME: String = "Local MCP Client"

        private val LOOPBACK_HOSTS: Set<String> = setOf("127.0.0.1", "localhost", "::1", "[::1]")
        private val IPV4_LOOPBACK_REGEX: Regex = Regex("^127\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

        fun isLoopbackHost(host: String): Boolean {
            val normalized = host.trim().lowercase()
            if (normalized in LOOPBACK_HOSTS) return true
            val match = IPV4_LOOPBACK_REGEX.matchEntire(normalized) ?: return false
            return (1..3).all { idx ->
                val octet = match.groupValues[idx].toIntOrNull()
                octet != null && octet in 0..255
            }
        }
    }
}
