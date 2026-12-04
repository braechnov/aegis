package com.example.runtime

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class KernelRemoteCommand(
    val action: String = "send",
    val vt: String = "vtable_vt",
    val selector: String = "#status",
    val arg: String? = null,
    val slotKey: String = "tv_probe",
    val slotValue: String = "active",
    val ternaryState: String = "RESOLVED",
)

data class KernelRemoteCommandResult(
    val ok: Boolean,
    val output: String,
    val epoch: Int = 1,
    val vtable: String = "vtable_vt",
    val action: String = "send",
)

data class LanTvServerStatus(
    val isRunning: Boolean = false,
    val port: Int = 8080,
    val lanUrls: List<String> = emptyList(),
    val detectedInterfaces: List<String> = emptyList(),
    val isEmulatorOrIsolatedNat: Boolean = false,
    val networkDiagnostic: String = "Start LAN server to inspect Wi-Fi reachability.",
    val requestCount: Int = 0,
    val lastClientIp: String = "none",
    val lastServedAt: String = "never",
    val lastError: String? = null,
)

/**
 * Lightweight embedded LAN HTTP/1.1 wallboard server designed for Panasonic Smart TV
 * inbuilt web browsers on the same home Wi-Fi network.
 *
 * Endpoints:
 * - `GET /` or `GET /tv` -> Live auto-polling ES5 10-ft TV wallboard HTML
 * - `GET /static` -> Standalone static HTML snapshot (no polling)
 * - `GET /api/snapshot` -> Live JSON kernel/studio/kanban telemetry
 * - `GET /api/channel?ch=<1..19>` -> Syncs active TV channel back to the app
 * - `GET /api/health` -> Lightweight JSON readiness probe
 */
class AegisLanTvServer(
    private val snapshotProvider: () -> TvWallboardSnapshot,
    private val onChannelRequested: (Int) -> Unit = {},
    private val onKernelCommand: ((KernelRemoteCommand) -> KernelRemoteCommandResult)? = null,
    private val unifiedApi: AegisUnifiedApi? = null,
    private val onStatusChanged: (LanTvServerStatus) -> Unit = {},
) {
    private val running = AtomicBoolean(false)
    private val requestCounter = AtomicInteger(0)

    // TODO(aegis-pure-dispatch): Isolate java.net.ServerSocket/Socket blocking I/O behind pure AegisEventBus channel messages routed via TvConsole_vt / ApiGateway_vt
    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptThread: Thread? = null

    @Volatile
    private var workerPool: ExecutorService? = null

    @Volatile
    private var currentStatus: LanTvServerStatus = LanTvServerStatus()

    fun status(): LanTvServerStatus = currentStatus

    fun start(preferredPort: Int = 8080): LanTvServerStatus {
        if (running.get()) {
            val diag = inspectLanReachability(currentStatus.port)
            val refreshed = currentStatus.copy(
                lanUrls = diag.urls,
                detectedInterfaces = diag.interfaces,
                isEmulatorOrIsolatedNat = diag.isEmulatorOrIsolatedNat,
                networkDiagnostic = diag.diagnostic,
            )
            updateStatus(refreshed)
            return refreshed
        }

        val socket = openServerSocket(preferredPort)
        if (socket == null) {
            val failed = currentStatus.copy(
                isRunning = false,
                lastError = "Unable to bind LAN HTTP port $preferredPort..${preferredPort + 10}",
            )
            updateStatus(failed)
            return failed
        }

        serverSocket = socket
        running.set(true)
        val boundPort = socket.localPort
        val diag = inspectLanReachability(boundPort)
        val pool = Executors.newCachedThreadPool { r ->
            Thread(r, "aegis-lan-tv-worker").apply { isDaemon = true }
        }
        workerPool = pool

        updateStatus(
            LanTvServerStatus(
                isRunning = true,
                port = boundPort,
                lanUrls = diag.urls,
                detectedInterfaces = diag.interfaces,
                isEmulatorOrIsolatedNat = diag.isEmulatorOrIsolatedNat,
                networkDiagnostic = diag.diagnostic,
                requestCount = requestCounter.get(),
                lastClientIp = currentStatus.lastClientIp,
                lastServedAt = currentStatus.lastServedAt,
                lastError = null,
            ),
        )

        val thread = Thread({
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    pool.execute { handleClient(client) }
                } catch (_: SocketException) {
                    break
                } catch (ex: Exception) {
                    if (running.get()) {
                        updateStatus(currentStatus.copy(lastError = ex.message ?: ex.javaClass.simpleName))
                    }
                }
            }
        }, "aegis-lan-tv-accept").apply {
            isDaemon = true
            start()
        }
        acceptThread = thread
        return currentStatus
    }

    fun stop(): LanTvServerStatus {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { workerPool?.shutdownNow() }
        workerPool = null
        acceptThread = null
        val stopped = currentStatus.copy(isRunning = false)
        updateStatus(stopped)
        return stopped
    }

    /**
     * Runs a real loopback HTTP GET against `/tv` and `/api/snapshot` to confirm the
     * server is actively accepting connections and rendering valid TV HTML + JSON.
     */
    fun probeLoopbackHealth(): String {
        val st = currentStatus
        if (!st.isRunning) return "Server is stopped. Start LAN Server first."
        val startMs = System.currentTimeMillis()
        return runCatching {
            val tvConn = (URL("http://127.0.0.1:${st.port}/tv").openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                requestMethod = "GET"
            }
            val tvCode = tvConn.responseCode
            val tvBytes = tvConn.inputStream.readBytes().size
            tvConn.disconnect()

            val apiConn = (URL("http://127.0.0.1:${st.port}/api/snapshot").openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                requestMethod = "GET"
            }
            val apiCode = apiConn.responseCode
            val apiBytes = apiConn.inputStream.readBytes().size
            apiConn.disconnect()

            val elapsed = System.currentTimeMillis() - startMs
            "PASS (${elapsed}ms) · GET /tv => HTTP $tvCode ($tvBytes B) · GET /api/snapshot => HTTP $apiCode ($apiBytes B)"
        }.getOrElse { ex ->
            "FAIL: ${ex.javaClass.simpleName}: ${ex.message}"
        }
    }

    private fun openServerSocket(preferredPort: Int): ServerSocket? {
        if (preferredPort == 0) {
            return runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", 0), 32)
                }
            }.getOrNull()
        }
        for (port in preferredPort..(preferredPort + 10)) {
            val s = runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", port), 32)
                }
            }.getOrNull()
            if (s != null) return s
        }
        return null
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            try {
                sock.soTimeout = 10_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.trim().split(Regex("\\s+"))
                val method = parts.getOrNull(0).orEmpty().uppercase(Locale.US)
                val rawTarget = parts.getOrNull(1).orEmpty()
                val normalizedPath = normalizePath(rawTarget)
                val query = rawTarget.substringAfter("?", "")

                // Drain HTTP headers and capture Content-Length for POST /api/kernel
                var contentLength = 0
                var headerLine = reader.readLine()
                while (!headerLine.isNullOrEmpty()) {
                    if (headerLine.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = headerLine.substringAfter(":").trim().toIntOrNull()?.coerceIn(0, 32_768) ?: 0
                    }
                    headerLine = reader.readLine()
                }

                val requestBody = if (method == "POST" && contentLength > 0) {
                    val buf = CharArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val n = reader.read(buf, readTotal, contentLength - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                    String(buf, 0, readTotal)
                } else {
                    ""
                }

                val clientIp = sock.inetAddress?.hostAddress ?: "unknown"
                val count = requestCounter.incrementAndGet()
                val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                updateStatus(
                    currentStatus.copy(
                        requestCount = count,
                        lastClientIp = clientIp,
                        lastServedAt = now,
                        lastError = null,
                    ),
                )

                if (method == "OPTIONS") {
                    writeResponse(sock, 204, "No Content", "text/plain; charset=utf-8", "", headOnly = true)
                    return
                }

                if (method != "GET" && method != "HEAD" && !(method == "POST" && (normalizedPath == "/api/kernel" || normalizedPath.startsWith("/api/v1/")))) {
                    writeResponse(sock, 405, "Method Not Allowed", "text/plain; charset=utf-8", "Method Not Allowed", method == "HEAD")
                    return
                }

                when (normalizedPath) {
                    "/", "/tv", "/index.html", "/wallboard" -> {
                        val html = AegisTvWallboardRenderer.renderPanasonicHtml(
                            snapshot = snapshotProvider(),
                            livePollEnabled = true,
                        )
                        writeResponse(sock, 200, "OK", "text/html; charset=utf-8", html, method == "HEAD")
                    }
                    "/static", "/tv-wallboard.html" -> {
                        val html = AegisTvWallboardRenderer.renderPanasonicHtml(
                            snapshot = snapshotProvider(),
                            livePollEnabled = false,
                        )
                        writeResponse(sock, 200, "OK", "text/html; charset=utf-8", html, method == "HEAD")
                    }
                    "/api/snapshot" -> {
                        val json = AegisTvWallboardRenderer.renderJsonSnapshot(snapshotProvider())
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/health" -> {
                        val json = "{\"ok\":true,\"port\":${currentStatus.port},\"requests\":$count}"
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/channel" -> {
                        val chParam = query.split("&")
                            .mapNotNull { kv ->
                                val idx = kv.indexOf('=')
                                if (idx > 0) kv.substring(0, idx) to kv.substring(idx + 1) else null
                            }
                            .firstOrNull { it.first == "ch" }
                            ?.second
                            ?.toIntOrNull()
                        if (chParam != null) {
                            onChannelRequested(chParam)
                        }
                        val json = AegisTvWallboardRenderer.renderJsonSnapshot(snapshotProvider())
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/kernel" -> {
                        val cmd = parseKernelCommand(query, requestBody)
                        val handler = onKernelCommand
                        val result = if (handler != null) {
                            runCatching { handler(cmd) }.getOrElse { ex ->
                                KernelRemoteCommandResult(
                                    ok = false,
                                    output = "Kernel error: ${ex.message ?: ex.javaClass.simpleName}",
                                    epoch = snapshotProvider().piumartaEpoch,
                                    vtable = cmd.vt,
                                    action = cmd.action,
                                )
                            }
                        } else {
                            KernelRemoteCommandResult(
                                ok = false,
                                output = "Kernel command handler is not attached on this LAN server",
                                epoch = snapshotProvider().piumartaEpoch,
                                vtable = cmd.vt,
                                action = cmd.action,
                            )
                        }
                        val snapJson = AegisTvWallboardRenderer.renderJsonSnapshot(snapshotProvider())
                        val bodyJson = buildString {
                            append("{")
                            append("\"ok\":").append(result.ok).append(",")
                            append("\"output\":\"").append(AegisTvWallboardRenderer.escapeJson(result.output)).append("\",")
                            append("\"epoch\":").append(result.epoch).append(",")
                            append("\"vtable\":\"").append(AegisTvWallboardRenderer.escapeJson(result.vtable)).append("\",")
                            append("\"action\":\"").append(AegisTvWallboardRenderer.escapeJson(result.action)).append("\",")
                            append("\"snapshot\":").append(snapJson)
                            append("}")
                        }
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", bodyJson, method == "HEAD")
                    }
                    "/api/v1/schema" -> {
                        val json = unifiedApi?.describeSchemaJson()
                            ?: """{"ok":false,"error":"Unified API gateway is not attached"}"""
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/v1/tables" -> {
                        val res = unifiedApi?.dispatch("persistence", "list_tables", source = "lan-http")
                        val json = res?.dataJson ?: """{"adminAreas":[]}"""
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/v1/events" -> {
                        val json = unifiedApi?.exportEventsJson(60)
                            ?: """{"totalDispatches":0,"events":[]}"""
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/v1/todos" -> {
                        val json = unifiedApi?.exportNativeTodosJson()
                            ?: """{"count":0,"items":[]}"""
                        writeResponse(sock, 200, "OK", "application/json; charset=utf-8", json, method == "HEAD")
                    }
                    "/api/v1/tower" -> {
                        val api = unifiedApi
                        if (api == null) {
                            writeResponse(sock, 503, "Service Unavailable", "application/json; charset=utf-8", """{"allStagesVerified":false,"error":"Unified API gateway is not attached"}""", method == "HEAD")
                        } else {
                            val qp = parseQueryParams(query)
                            qp["target"]?.takeIf { it.isNotBlank() }?.let { rawTarget ->
                                api.runCircularTower(com.example.metacompiler.NativeBinaryTarget.parse(rawTarget))
                            }
                            writeResponse(sock, 200, "OK", "application/json; charset=utf-8", api.exportCircularTowerJson(), method == "HEAD")
                        }
                    }
                    "/tableau" -> {
                        val api = unifiedApi
                        if (api == null) {
                            writeResponse(sock, 503, "Service Unavailable", "text/plain; charset=utf-8", "Unified API gateway not attached", method == "HEAD")
                        } else {
                            val qp = parseQueryParams(query)
                            val platform = TableauClientPlatform.parse(qp["platform"] ?: "web")
                            val tQuery = TableauQueryRequest(
                                dataSource = qp["dataSource"]?.ifBlank { null } ?: "kernel_vtables",
                                markType = TableauMarkType.parse(qp["markType"]),
                                aggregation = TableauAggregation.parse(qp["aggregation"]),
                                searchFilter = qp["searchFilter"].orEmpty(),
                                crossFilterKey = qp["crossFilterKey"]?.takeIf { it.isNotBlank() },
                            )
                            val wb = api.tableauEngine.executeQuery(tQuery, platform)
                            val html = api.tableauEngine.renderTableauWebHtml(wb)
                            writeResponse(sock, 200, "OK", "text/html; charset=utf-8", html, method == "HEAD")
                        }
                    }
                    "/api/v1/tableau" -> {
                        val api = unifiedApi
                        if (api == null) {
                            writeResponse(sock, 503, "Service Unavailable", "application/json; charset=utf-8", """{"ok":false,"error":"Unified API gateway not attached"}""", method == "HEAD")
                        } else {
                            val qp = parseQueryParams(query)
                            val platform = TableauClientPlatform.parse(qp["platform"] ?: "android")
                            val tQuery = TableauQueryRequest(
                                dataSource = qp["dataSource"]?.ifBlank { null } ?: "kernel_vtables",
                                markType = TableauMarkType.parse(qp["markType"]),
                                aggregation = TableauAggregation.parse(qp["aggregation"]),
                                searchFilter = qp["searchFilter"].orEmpty(),
                                crossFilterKey = qp["crossFilterKey"]?.takeIf { it.isNotBlank() },
                            )
                            val payload = api.tableauEngine.exportWorkbookJson(platform, tQuery)
                            writeResponse(sock, 200, "OK", "application/json; charset=utf-8", payload, method == "HEAD")
                        }
                    }
                    "/api/v1/dispatch" -> {
                        val api = unifiedApi
                        if (api == null) {
                            writeResponse(sock, 503, "Service Unavailable", "application/json; charset=utf-8", """{"ok":false,"error":"Unified API gateway not attached"}""", method == "HEAD")
                        } else {
                            val reqJson = parseJsonObjectSafe(requestBody)
                            val mod = reqJson["module"]?.jsonPrimitive?.content ?: "kernel"
                            val sel = reqJson["selector"]?.jsonPrimitive?.content ?: "status"
                            val src = reqJson["source"]?.jsonPrimitive?.content ?: "http-unified-api"
                            val paramsObj = runCatching { reqJson["params"]?.jsonObject }.getOrNull() ?: buildJsonObject { }
                            val result = api.dispatch(module = mod, selector = sel, params = paramsObj, source = src)
                            val payload = formatUnifiedResultJson(result)
                            writeResponse(sock, 200, "OK", "application/json; charset=utf-8", payload, method == "HEAD")
                        }
                    }
                    "/assets/d3.min.js" -> {
                        writeResponse(
                            sock,
                            200,
                            "OK",
                            "application/javascript; charset=utf-8",
                            "/* Aegis offline LAN mode: built-in ES5 SVG VTable trend renderer active */\n",
                            method == "HEAD",
                        )
                    }
                    "/favicon.ico" -> {
                        writeResponse(sock, 204, "No Content", "image/x-icon", "", headOnly = true)
                    }
                    else -> {
                        val api = unifiedApi
                        val dynamicParams = if (requestBody.isNotBlank()) parseJsonObjectSafe(requestBody) else buildJsonObject {
                            query.split("&").forEach { kv ->
                                val idx = kv.indexOf('=')
                                if (idx > 0) {
                                    val k = runCatching { URLDecoder.decode(kv.substring(0, idx), "UTF-8") }.getOrDefault(kv.substring(0, idx))
                                    val v = runCatching { URLDecoder.decode(kv.substring(idx + 1), "UTF-8") }.getOrDefault(kv.substring(idx + 1))
                                    put(k, v)
                                }
                            }
                        }
                        val dynamicResult = api?.invokeDynamicRoute(normalizedPath, dynamicParams)
                        if (dynamicResult != null) {
                            writeResponse(sock, 200, "OK", "application/json; charset=utf-8", formatUnifiedResultJson(dynamicResult), method == "HEAD")
                        } else {
                            writeResponse(sock, 404, "Not Found", "text/plain; charset=utf-8", "Not Found: $normalizedPath", method == "HEAD")
                        }
                    }
                }
            } catch (ex: Exception) {
                val errMsg = "${ex.javaClass.simpleName}: ${ex.message ?: "request error"}"
                if (running.get()) {
                    updateStatus(currentStatus.copy(lastError = errMsg))
                }
                runCatching {
                    writeResponse(
                        sock,
                        500,
                        "Internal Server Error",
                        "text/plain; charset=utf-8",
                        "Aegis LAN TV Server error: $errMsg",
                        headOnly = false,
                    )
                }
            }
        }
    }

    private fun writeResponse(
        socket: Socket,
        statusCode: Int,
        reason: String,
        contentType: String,
        body: String,
        headOnly: Boolean,
    ) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(" ").append(reason).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
            append("Pragma: no-cache\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, HEAD, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(headers.toByteArray(StandardCharsets.UTF_8))
        if (!headOnly && bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }

    private fun parseKernelCommand(query: String, body: String): KernelRemoteCommand {
        if (body.isNotBlank()) {
            val parsed = runCatching {
                val obj = Json { ignoreUnknownKeys = true }.parseToJsonElement(body).jsonObject
                KernelRemoteCommand(
                    action = obj["action"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "send" },
                    vt = obj["vt"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "vtable_vt" },
                    selector = obj["selector"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "#status" },
                    arg = obj["arg"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                    slotKey = obj["slotKey"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "tv_probe" },
                    slotValue = obj["slotValue"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "active" },
                    ternaryState = obj["ternaryState"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "RESOLVED" },
                )
            }.getOrNull()
            if (parsed != null) return parsed
        }
        val params = query.split("&")
            .mapNotNull { kv ->
                val idx = kv.indexOf('=')
                if (idx > 0) {
                    val k = runCatching { URLDecoder.decode(kv.substring(0, idx), "UTF-8") }.getOrDefault(kv.substring(0, idx))
                    val v = runCatching { URLDecoder.decode(kv.substring(idx + 1), "UTF-8") }.getOrDefault(kv.substring(idx + 1))
                    k to v
                } else null
            }
            .toMap()
        return KernelRemoteCommand(
            action = params["action"]?.trim().orEmpty().ifEmpty { "send" },
            vt = params["vt"]?.trim().orEmpty().ifEmpty { "vtable_vt" },
            selector = params["selector"]?.trim().orEmpty().ifEmpty { "#status" },
            arg = params["arg"]?.takeIf { it.isNotBlank() },
            slotKey = (params["slotKey"] ?: params["slot"])?.trim().orEmpty().ifEmpty { "tv_probe" },
            slotValue = (params["slotValue"] ?: params["value"])?.trim().orEmpty().ifEmpty { "active" },
            ternaryState = (params["ternaryState"] ?: params["state"])?.trim().orEmpty().ifEmpty { "RESOLVED" },
        )
    }

    private fun parseQueryParams(query: String): Map<String, String> =
        query.split("&")
            .mapNotNull { kv ->
                val idx = kv.indexOf('=')
                if (idx > 0) {
                    val k = runCatching { URLDecoder.decode(kv.substring(0, idx), "UTF-8") }.getOrDefault(kv.substring(0, idx))
                    val v = runCatching { URLDecoder.decode(kv.substring(idx + 1), "UTF-8") }.getOrDefault(kv.substring(idx + 1))
                    k to v
                } else null
            }
            .toMap()

    private fun parseJsonObjectSafe(raw: String): JsonObject {
        if (raw.isBlank()) return buildJsonObject { }
        return runCatching { Json { ignoreUnknownKeys = true }.parseToJsonElement(raw).jsonObject }
            .getOrElse { buildJsonObject { } }
    }

    private fun formatUnifiedResultJson(result: UnifiedDispatchResult): String {
        val rawData = result.dataJson.trim().takeIf { it.startsWith("{") || it.startsWith("[") } ?: "{}"
        return buildString {
            append("{")
            append("\"ok\":").append(result.ok).append(",")
            append("\"module\":\"").append(AegisTvWallboardRenderer.escapeJson(result.module)).append("\",")
            append("\"selector\":\"").append(AegisTvWallboardRenderer.escapeJson(result.selector)).append("\",")
            append("\"output\":\"").append(AegisTvWallboardRenderer.escapeJson(result.output)).append("\",")
            append("\"epoch\":").append(result.epoch).append(",")
            append("\"eventId\":\"").append(AegisTvWallboardRenderer.escapeJson(result.eventId)).append("\",")
            append("\"data\":").append(rawData)
            append("}")
        }
    }

    private fun updateStatus(next: LanTvServerStatus) {
        currentStatus = next
        onStatusChanged(next)
    }

    companion object {
        internal fun normalizePath(rawTarget: String): String {
            var path = rawTarget.substringBefore("?").trim()
            if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
                val afterScheme = path.substringAfter("://")
                val slashIdx = afterScheme.indexOf('/')
                path = if (slashIdx >= 0) afterScheme.substring(slashIdx) else "/"
            }
            if (path.isEmpty()) return "/"
            if (path.length > 1 && path.endsWith("/")) {
                path = path.trimEnd('/')
            }
            return path
        }

        private fun interfacePriority(ifaceName: String, ip: String): Int {
            val name = ifaceName.lowercase(Locale.US)
            val isWifiOrLanName = name.startsWith("wlan") || name.startsWith("wifi") ||
                name.startsWith("eth") || name.startsWith("en") || name.startsWith("ap") || name.startsWith("swlan")
            val isCellularOrVpn = name.startsWith("rmnet") || name.startsWith("ccmni") ||
                name.startsWith("pdp") || name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("dummy")
            val isHomePrivateIp = ip.startsWith("192.168.") || ip.startsWith("10.") ||
                (ip.startsWith("172.") && (ip.split(".").getOrNull(1)?.toIntOrNull() in 16..31))
            return when {
                isWifiOrLanName && isHomePrivateIp -> 0
                isWifiOrLanName -> 1
                !isCellularOrVpn && isHomePrivateIp -> 2
                !isCellularOrVpn -> 3
                else -> 10
            }
        }

        data class LanReachabilityReport(
            val urls: List<String>,
            val interfaces: List<String>,
            val isEmulatorOrIsolatedNat: Boolean,
            val diagnostic: String,
        )

        fun isEmulatorNatAddress(ip: String): Boolean =
            ip.startsWith("10.0.2.") || ip == "127.0.0.1"

        fun inspectLanReachability(port: Int): LanReachabilityReport {
            val ranked = mutableListOf<Triple<Int, String, String>>()
            val ifaceDescriptions = mutableListOf<String>()
            runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                            val host = addr.hostAddress ?: continue
                            val name = iface.name.orEmpty()
                            val prio = interfacePriority(name, host)
                            ranked += Triple(prio, host, "http://$host:$port/tv")
                            val tag = when {
                                isEmulatorNatAddress(host) -> "EMULATOR NAT (unreachable from home TV)"
                                name.startsWith("tun") || name.startsWith("ppp") -> "VPN"
                                name.startsWith("rmnet") || name.startsWith("ccmni") -> "CELLULAR"
                                else -> "LAN"
                            }
                            ifaceDescriptions += "$name -> $host [$tag]"
                        }
                    }
                }
            }
            val sorted = ranked.sortedBy { it.first }
            val urls = sorted.map { it.third }.distinct().toMutableList()
            val primaryIp = sorted.firstOrNull()?.second ?: "127.0.0.1"
            if (urls.isEmpty()) {
                urls += "http://127.0.0.1:$port/tv"
            }

            val allIsolated = sorted.isEmpty() || sorted.all { isEmulatorNatAddress(it.second) }
            val primaryIsVpnOrCell = sorted.firstOrNull()?.first?.let { it >= 10 } ?: false
            val diagnostic = when {
                allIsolated ->
                    "UNREACHABLE FROM HOME TV: Detected isolated Emulator/Cloud NAT ($primaryIp). " +
                        "Your physical Panasonic TV cannot connect to an emulator's private 10.0.2.x IP. " +
                        "Use Option 3 (S3 Pre-Signed HTTPS URL) below, OR export & install the APK on a phone on your home Wi-Fi."
                primaryIsVpnOrCell ->
                    "WARNING: Only VPN or Cellular IP ($primaryIp) detected. Connect your phone to the same home Wi-Fi as your Panasonic TV and pause any VPN."
                else ->
                    "HOME LAN READY ($primaryIp:$port): Open this URL in your Panasonic TV browser on the same Wi-Fi. " +
                        "Keep this screen awake; if connection still fails, check router AP/Client Isolation."
            }
            return LanReachabilityReport(
                urls = urls,
                interfaces = ifaceDescriptions.ifEmpty { listOf("lo -> 127.0.0.1 [LOOPBACK ONLY]") },
                isEmulatorOrIsolatedNat = allIsolated || primaryIsVpnOrCell,
                diagnostic = diagnostic,
            )
        }

        fun detectLocalLanUrls(port: Int): List<String> = inspectLanReachability(port).urls
    }
}
