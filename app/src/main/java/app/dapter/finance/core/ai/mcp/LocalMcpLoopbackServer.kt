package app.dapter.finance.core.ai.mcp

import android.util.Log
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.query.FinancialHistoryQueryEngine
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.concurrent.Semaphore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-dependency loopback-only (`127.0.0.1`) MCP JSON-RPC 2.0 HTTP bridge backed by [BlindMcpRelayService].
 *
 * Security invariants:
 * - Binds exclusively to `127.0.0.1` (unreachable from LAN or Internet; desktop agents connect via
 *   explicit `adb forward tcp:8765 tcp:8765`).
 * - Requires exchanging a single-use 6-digit pairing code (`POST /pair`) for a TTL-bound session token.
 * - Authorizes every `POST /mcp` call via [BlindMcpRelayService.authorizeRelayCall].
 * - Strictly read-only: exposes only privacy-sanitized summaries & queries (zero PAN/OTP/raw SMS).
 */
class LocalMcpLoopbackServer(
    val relayService: BlindMcpRelayService,
    private val contextRepository: AiContextRepository,
    private val repository: FinanceRepository,
    private val uiStateHolder: MainUiStateHolder,
    private val port: Int = BlindMcpRelayService.DEFAULT_LOOPBACK_PORT,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val isAppLockedProvider: () -> Boolean = { false },
) {
    private val serverLock = Any()
    private val clientPermits = Semaphore(MAX_CONCURRENT_CLIENTS)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    @Volatile
    private var watchdogJob: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _servedRequests = MutableStateFlow(0)
    val servedRequests: StateFlow<Int> = _servedRequests.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val bindAddress: String
        get() = "${BlindMcpRelayService.LOCAL_LOOPBACK_HOST}:$port"

    val adbForwardCommand: String
        get() = "adb forward tcp:$port tcp:$port"

    /** Starts the loopback socket (if not running) and generates a fresh 6-digit single-use pairing code. */
    fun startPairingSession(ttl: RelaySessionTtl = relayService.selectedTtl.value): PairingCodeTicket? {
        _lastError.value = null
        val started = ensureServerStarted()
        if (!started) return null
        val ticket = relayService.generatePairingCode(ttl)
        startWatchdog()
        return ticket
    }

    /** Immediately revokes any active session/code and closes the loopback listening socket. */
    fun stopAndRevoke(reason: String = "Отозвано пользователем") {
        relayService.revokeSession(reason)
        stopServerOnly()
    }

    private fun ensureServerStarted(): Boolean = synchronized(serverLock) {
        if (_isRunning.value && serverSocket?.isClosed == false) {
            return@synchronized true
        }
        try {
            val loopback = InetAddress.getByName(BlindMcpRelayService.LOCAL_LOOPBACK_HOST)
            val socket = ServerSocket(port, 8, loopback).apply {
                reuseAddress = true
            }
            serverSocket = socket
            _isRunning.value = true
            acceptJob = scope.launch(Dispatchers.IO) {
                acceptLoop(socket)
            }
            Log.i(TAG, "Local MCP loopback server listening on $bindAddress")
            true
        } catch (t: Throwable) {
            val msg = t.message ?: t::class.simpleName ?: "Unable to bind 127.0.0.1:$port"
            Log.e(TAG, "Failed to start local MCP server: $msg", t)
            _lastError.value = msg
            stopServerOnly()
            false
        }
    }

    private fun stopServerOnly() = synchronized(serverLock) {
        watchdogJob?.cancel()
        watchdogJob = null
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Throwable) {
        }
        serverSocket = null
        _isRunning.value = false
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch(Dispatchers.IO) {
            while (isActive && _isRunning.value) {
                delay(15_000L)
                val status = relayService.refreshStatus().status
                if (status != BlindRelayTileStatus.ACTIVE && status != BlindRelayTileStatus.AWAITING_PAIRING) {
                    Log.i(TAG, "MCP relay status is $status; auto-stopping loopback server.")
                    stopServerOnly()
                    break
                }
            }
        }
    }

    private suspend fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed && _isRunning.value) {
            val client = try {
                socket.accept()
            } catch (_: SocketException) {
                break
            } catch (e: IOException) {
                if (!socket.isClosed) Log.w(TAG, "Accept error: ${e.message}")
                continue
            }
            if (!clientPermits.tryAcquire()) {
                runCatching {
                    client.use { sock ->
                        writeHttpJson(sock, 503, JSONObject().put("error", "Too many concurrent connections"))
                    }
                }
                continue
            }
            scope.launch(Dispatchers.IO) {
                try {
                    handleClient(client)
                } finally {
                    clientPermits.release()
                }
            }
        }
    }

    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            try {
                sock.soTimeout = CLIENT_READ_TIMEOUT_MS
                // Enforce strict loopback peer invariant at socket layer
                if (sock.inetAddress?.isLoopbackAddress != true) {
                    writeHttpJson(sock, 403, JSONObject().put("error", "Loopback connections only"))
                    return
                }

                val request = try {
                    readHttpRequest(sock) ?: return
                } catch (_: HeaderTooLargeException) {
                    writeHttpJson(sock, 431, JSONObject().put("error", "Request header fields too large"))
                    return
                }
                val rawHostHeader = request.headers["host"]?.trim().orEmpty()
                val hostHeader = extractHostWithoutPort(rawHostHeader)
                if (hostHeader.isEmpty() || !BlindMcpRelayService.isLoopbackHost(hostHeader)) {
                    writeHttpJson(sock, 403, JSONObject().put("error", "Non-loopback or missing Host forbidden"))
                    return
                }

                // Block browser cross-origin CSRF / DNS rebinding attempts
                val originHeader = request.headers["origin"]?.trim()
                if (!originHeader.isNullOrEmpty()) {
                    val originHost = runCatching { URI(originHeader).host.orEmpty() }.getOrDefault("")
                    if (originHost.isEmpty() || !BlindMcpRelayService.isLoopbackHost(originHost)) {
                        writeHttpJson(sock, 403, JSONObject().put("error", "Cross-origin requests forbidden"))
                        return
                    }
                }

                when {
                    request.method == "GET" && request.path == "/health" -> {
                        val locked = isAppLockedProvider()
                        writeHttpJson(
                            sock,
                            200,
                            JSONObject()
                                .put("status", if (locked) "locked" else "ok")
                                .put("loopbackOnly", true),
                        )
                    }

                    request.method == "POST" && request.path == "/pair" -> {
                        if (isAppLockedProvider()) {
                            writeHttpJson(sock, 423, JSONObject().put("error", "App is locked"))
                            return
                        }
                        if (!isJsonContentType(request.headers["content-type"])) {
                            writeHttpJson(sock, 415, JSONObject().put("error", "Content-Type must be application/json"))
                            return
                        }
                        handlePairRequest(sock, request.body)
                    }

                    request.method == "POST" && request.path == "/mcp" -> {
                        if (isAppLockedProvider()) {
                            writeHttpJson(sock, 423, JSONObject().put("error", "App is locked"))
                            return
                        }
                        if (!isJsonContentType(request.headers["content-type"])) {
                            writeHttpJson(sock, 415, JSONObject().put("error", "Content-Type must be application/json"))
                            return
                        }
                        handleMcpJsonRpc(sock, request, hostHeader)
                    }

                    else -> {
                        writeHttpJson(sock, 404, JSONObject().put("error", "Not found"))
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Client handling error: ${t.message}")
                runCatching {
                    writeHttpJson(sock, 500, JSONObject().put("error", "Internal relay error"))
                }
            }
        }
    }

    private fun handlePairRequest(sock: Socket, body: String) {
        val json = try {
            JSONObject(body.ifBlank { "{}" })
        } catch (_: Throwable) {
            writeHttpJson(sock, 400, JSONObject().put("error", "Invalid JSON body"))
            return
        }
        val code = json.optString("code", "").trim()
        val clientName = json.optString("clientName", "Local MCP Client").trim()

        // Always enforce the user-authorized ticket TTL (never allow client-side TTL override)
        val result = relayService.validatePairingCode(
            code = code,
            ttlMinutes = null,
            clientName = clientName,
        )
        if (!result.isValid || result.session == null) {
            writeHttpJson(
                sock,
                401,
                JSONObject()
                    .put("paired", false)
                    .put("reason", result.failureReason?.name ?: "UNAUTHORIZED")
                    .put("remainingAttempts", result.remainingAttempts)
                    .put("message", result.message ?: "Pairing rejected"),
            )
            return
        }

        val s = result.session
        writeHttpJson(
            sock,
            200,
            JSONObject()
                .put("paired", true)
                .put("sessionId", s.sessionId)
                .put("ttlMinutes", s.ttlMinutes)
                .put("expiresAtMillis", s.expiresAtMillis)
                .put("mcpEndpoint", "http://$bindAddress/mcp"),
        )
    }

    private suspend fun handleMcpJsonRpc(
        sock: Socket,
        request: HttpRequest,
        hostHeader: String,
    ) {
        val authHeader = request.headers["authorization"].orEmpty().trim()
        val sessionId = when {
            authHeader.startsWith("Bearer ", ignoreCase = true) -> authHeader.substring(7).trim()
            else -> request.headers["x-mcp-session"].orEmpty().trim()
        }

        val authz = relayService.authorizeRelayCall(sessionId = sessionId, targetHost = hostHeader)
        if (!authz.allowed) {
            writeHttpJson(
                sock,
                401,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("error", JSONObject().put("code", -32001).put("message", authz.reason ?: "Unauthorized")),
            )
            return
        }

        val rpc = try {
            JSONObject(request.body)
        } catch (_: Throwable) {
            writeHttpJson(
                sock,
                400,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("error", JSONObject().put("code", -32700).put("message", "Parse error")),
            )
            return
        }

        val id = rpc.opt("id")
        val method = rpc.optString("method", "")
        val params = rpc.optJSONObject("params") ?: JSONObject()
        _servedRequests.update { it + 1 }

        if (method == "notifications/initialized") {
            writeHttpNoContent(sock)
            return
        }

        val responseObj = when (method) {
            "initialize" -> buildJsonRpcResult(
                id,
                JSONObject()
                    .put("protocolVersion", "2024-11-05")
                    .put("capabilities", JSONObject().put("tools", JSONObject()))
                    .put(
                        "serverInfo",
                        JSONObject()
                            .put("name", "dapter-local-mcp")
                            .put("version", "1.1.0"),
                    ),
            )

            "ping" -> buildJsonRpcResult(id, JSONObject())

            "tools/list" -> buildJsonRpcResult(id, buildToolsListPayload())

            "tools/call" -> {
                val toolName = params.optString("name", "")
                val arguments = params.optJSONObject("arguments") ?: JSONObject()
                val textPayload = executeReadOnlyTool(toolName, arguments)
                if (textPayload == null) {
                    buildJsonRpcError(id, -32602, "Unknown read-only tool: $toolName")
                } else {
                    buildJsonRpcResult(
                        id,
                        JSONObject()
                            .put(
                                "content",
                                JSONArray().put(
                                    JSONObject()
                                        .put("type", "text")
                                        .put("text", textPayload),
                                ),
                            )
                            .put("isError", false),
                    )
                }
            }

            else -> buildJsonRpcError(id, -32601, "Method not found: $method")
        }

        writeHttpJson(sock, 200, responseObj)
    }

    private fun buildToolsListPayload(): JSONObject {
        val tools = JSONArray()

        tools.put(
            JSONObject()
                .put("name", "get_financial_summary")
                .put("description", "Returns a privacy-sanitized financial overview (balances, safe-to-spend, monthly totals, burn rate, subscriptions). Read-only.")
                .put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject())),
        )

        tools.put(
            JSONObject()
                .put("name", "query_transactions")
                .put("description", "Queries the full local transaction history with exact totals by period, transaction type, and category or merchant filter. Read-only.")
                .put(
                    "inputSchema",
                    JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put("period", JSONObject().put("type", "string").put("description", "e.g. 'this month', 'last month', 'february', 'last 30 days', 'all time'"))
                                .put("type", JSONObject().put("type", "string").put("description", "EXPENSE, INCOME, TRANSFER, or empty for all"))
                                .put("filter", JSONObject().put("type", "string").put("description", "Category, subcategory, or merchant substring")),
                        ),
                ),
        )

        tools.put(
            JSONObject()
                .put("name", "get_budgets")
                .put("description", "Returns active monthly budget limits, spent amounts, utilization percentages, and pace deltas. Read-only.")
                .put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject())),
        )

        tools.put(
            JSONObject()
                .put("name", "get_goals_and_debts")
                .put("description", "Returns savings goals progress and active/overdue debts summary. Read-only.")
                .put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject())),
        )

        return JSONObject().put("tools", tools)
    }

    private suspend fun executeReadOnlyTool(toolName: String, args: JSONObject): String? {
        val state = uiStateHolder.current()
        return when (toolName) {
            "get_financial_summary" -> {
                val ctx = contextRepository.buildContext(state)
                val out = JSONObject()
                out.put("totalBalanceKzt", ctx.accountsSummary.totalBalanceKzt)
                out.put("activeAccountsCount", ctx.accountsSummary.activeAccountsCount)
                val accArr = JSONArray()
                ctx.accountsSummary.accounts.forEach { a ->
                    accArr.put(
                        JSONObject()
                            .put("name", a.name)
                            .put("type", a.type.name)
                            .put("balance", a.balance)
                            .put("currency", a.currency)
                            .put("balanceInKzt", a.balanceInKzt),
                    )
                }
                out.put("accounts", accArr)
                out.put(
                    "safeToSpend",
                    JSONObject()
                        .put("availableTodayKzt", ctx.safeToSpendSnapshot.availableTodayKzt)
                        .put("daysRemainingInMonth", ctx.safeToSpendSnapshot.daysRemainingInMonth)
                        .put("upcomingSubscriptionsKzt", ctx.safeToSpendSnapshot.upcomingSubscriptionsKzt),
                )
                out.put(
                    "pace",
                    JSONObject()
                        .put("dailyBurnRateKzt", ctx.anomaliesAndPace.dailyBurnRateKzt)
                        .put("projectedEndOfMonthBalanceKzt", ctx.anomaliesAndPace.projectedEndOfMonthBalanceKzt)
                        .put("runwayDays", ctx.anomaliesAndPace.runwayDays)
                        .put("burnStatus", ctx.anomaliesAndPace.burnStatus.name),
                )
                val histArr = JSONArray()
                ctx.monthlyHistory.forEach { m ->
                    histArr.put(
                        JSONObject()
                            .put("month", m.monthKey)
                            .put("expenseKzt", m.totalExpenseKzt)
                            .put("incomeKzt", m.totalIncomeKzt),
                    )
                }
                out.put("monthlyHistory", histArr)
                out.toString(2)
            }

            "query_transactions" -> {
                val allTxs = runCatching { repository.getAllTransactionsSync() }.getOrDefault(state.transactions)
                val res = FinancialHistoryQueryEngine.executeStructuredToolCall(
                    periodArg = args.optString("period", ""),
                    typeArg = args.optString("type", ""),
                    filterArg = args.optString("filter", ""),
                    allTransactions = allTxs,
                    state = state,
                )
                val out = JSONObject()
                out.put("title", res.title)
                out.put("period", res.periodLabel)
                out.put("totalAmountKzt", res.totalAmountKzt)
                out.put("matchCount", res.matchCount)
                out.put("averageAmountKzt", res.averageAmountKzt)
                out.put("summary", res.summaryText)
                val items = JSONArray()
                res.topItems.forEach { item ->
                    items.put(
                        JSONObject()
                            .put("merchant", AiContextRepository.sanitizeText(item.merchant))
                            .put("category", item.categoryName)
                            .put("amountKzt", item.amountKzt)
                            .put("type", item.type.name)
                            .put("timestamp", item.timestamp),
                    )
                }
                out.put("sampleTransactions", items)
                out.toString(2)
            }

            "get_budgets" -> {
                val ctx = contextRepository.buildContext(state)
                val b = ctx.monthlyBudgetStatus
                val out = JSONObject()
                out.put("month", b.monthKey)
                out.put("totalLimitKzt", b.totalLimitKzt)
                out.put("totalSpentKzt", b.totalSpentInBudgetedCategoriesKzt)
                out.put("utilizationPercent", b.overallUtilizationPercent)
                val arr = JSONArray()
                b.budgets.forEach { item ->
                    arr.put(
                        JSONObject()
                            .put("category", item.categoryName)
                            .put("limitKzt", item.limitKzt)
                            .put("spentKzt", item.spentKzt)
                            .put("remainingKzt", item.remainingKzt)
                            .put("utilizationPercent", item.utilizationPercent)
                            .put("isOverBudget", item.isOverBudget),
                    )
                }
                out.put("budgets", arr)
                out.toString(2)
            }

            "get_goals_and_debts" -> {
                val ctx = contextRepository.buildContext(state)
                val out = JSONObject()
                val goalsArr = JSONArray()
                state.goals.forEach { g ->
                    goalsArr.put(
                        JSONObject()
                            .put("title", AiContextRepository.sanitizeText(g.title))
                            .put("currentAmount", g.currentAmount)
                            .put("targetAmount", g.targetAmount)
                            .put("currency", g.currency)
                            .put("percentage", g.percentage)
                            .put("isCompleted", g.isCompleted),
                    )
                }
                out.put("goals", goalsArr)
                out.put(
                    "debts",
                    JSONObject()
                        .put("totalLentRemaining", ctx.debtsOverview.totalLentRemaining)
                        .put("totalBorrowedRemaining", ctx.debtsOverview.totalBorrowedRemaining)
                        .put("activeDebtsCount", ctx.debtsOverview.activeDebtsCount)
                        .put("overdueCount", ctx.debtsOverview.overdueCount)
                        .put("summaryFormatted", "Lent: ${MoneyMath.formatMoney(ctx.debtsOverview.totalLentRemaining)} ₸, Borrowed: ${MoneyMath.formatMoney(ctx.debtsOverview.totalBorrowedRemaining)} ₸"),
                )
                out.toString(2)
            }

            else -> null
        }
    }

    private fun buildJsonRpcResult(id: Any?, result: JSONObject): JSONObject =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
            .put("result", result)

    private fun buildJsonRpcError(id: Any?, code: Int, message: String): JSONObject =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
            .put("error", JSONObject().put("code", code).put("message", message))

    private class HeaderTooLargeException : IOException("HTTP headers exceeded limit")

    private fun extractHostWithoutPort(rawHost: String): String {
        if (rawHost.isEmpty()) return ""
        return if (rawHost.startsWith("[")) {
            val endBracket = rawHost.indexOf(']')
            if (endBracket > 0) rawHost.substring(0, endBracket + 1) else ""
        } else {
            rawHost.substringBefore(':').trim()
        }
    }

    private fun isJsonContentType(contentType: String?): Boolean {
        val mediaType = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return mediaType == "application/json" || mediaType.endsWith("+json")
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
    )

    private fun readHttpRequest(sock: Socket): HttpRequest? {
        val input = BufferedInputStream(sock.getInputStream())
        val headerBytes = ByteArrayOutputStream()
        var matched = 0
        while (headerBytes.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            headerBytes.write(b)
            matched = when {
                (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
                else -> 0
            }
            if (matched == 4) break
        }
        if (matched != 4) {
            throw HeaderTooLargeException()
        }
        val headerText = headerBytes.toString(StandardCharsets.UTF_8.name())
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val requestParts = lines[0].split(" ")
        if (requestParts.size < 2) return null
        val method = requestParts[0].uppercase()
        val path = requestParts[1].substringBefore('?')

        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
            val idx = lines[i].indexOf(':')
            if (idx > 0) {
                headers[lines[i].substring(0, idx).trim().lowercase()] = lines[i].substring(idx + 1).trim()
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
        val body = if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(buf, offset, contentLength - offset)
                if (read < 0) break
                offset += read
            }
            String(buf, 0, offset, StandardCharsets.UTF_8)
        } else {
            ""
        }

        return HttpRequest(method = method, path = path, headers = headers, body = body)
    }

    private fun writeHttpJson(sock: Socket, statusCode: Int, json: JSONObject) {
        val payload = json.toString().toByteArray(StandardCharsets.UTF_8)
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            415 -> "Unsupported Media Type"
            423 -> "Locked"
            431 -> "Request Header Fields Too Large"
            503 -> "Service Unavailable"
            else -> "Internal Server Error"
        }
        val headers = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${payload.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(StandardCharsets.UTF_8)
        val out = sock.getOutputStream()
        out.write(headers)
        out.write(payload)
        out.flush()
    }

    private fun writeHttpNoContent(sock: Socket) {
        val headers = "HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.UTF_8)
        val out = sock.getOutputStream()
        out.write(headers)
        out.flush()
    }

    companion object {
        private const val TAG = "LocalMcpLoopbackServer"
        private const val CLIENT_READ_TIMEOUT_MS = 10_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 256 * 1024
        private const val MAX_CONCURRENT_CLIENTS = 8
    }
}
