package com.example.runtime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class TelemetryBrokerState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    RECONNECTING("Reconnecting"),
    ERROR("Error"),
}

data class TelemetryBrokerStatus(
    val state: TelemetryBrokerState = TelemetryBrokerState.DISCONNECTED,
    val brokerUrl: String = DEFAULT_BROKER_URL,
    val hasAuthToken: Boolean = false,
    val framesSent: Int = 0,
    val framesReceived: Int = 0,
    val reconnectAttempt: Int = 0,
    val lastEvent: String = "Idle — enter your @aegis/telemetry-broker ws:// or wss:// URL and tap Connect.",
    val lastSyncedAt: String = "never",
    val lastError: String? = null,
) {
    companion object {
        const val DEFAULT_BROKER_URL = "wss://your-internal-aegis-stream.com/v1/telemetry"
    }
}

sealed interface TelemetryBrokerInboundEvent {
    data class Welcome(
        val clientId: String,
        val connectedClients: Int,
        val activeChannel: Int?,
        val autoCycle: Boolean?,
    ) : TelemetryBrokerInboundEvent

    data class ChannelSelect(val channel: Int) : TelemetryBrokerInboundEvent
    data class AutoCycleToggle(val enabled: Boolean) : TelemetryBrokerInboundEvent
    data class TelemetryFrame(val epoch: Int?, val activeChannel: Int?) : TelemetryBrokerInboundEvent
    data class FederationDelta(val deltaJson: String) : TelemetryBrokerInboundEvent
    data class KernelCommand(
        val commandId: String,
        val action: String,
        val vt: String,
        val selector: String,
        val arg: String?,
        val slotKey: String,
        val slotValue: String,
        val ternaryState: String,
    ) : TelemetryBrokerInboundEvent
    data class BrokerError(val message: String) : TelemetryBrokerInboundEvent
    data object Pong : TelemetryBrokerInboundEvent
    data class Unknown(val type: String) : TelemetryBrokerInboundEvent
}

/**
 * Pure JSON wire-protocol codec shared between the Android OkHttp WebSocket client,
 * `@aegis/telemetry-broker`, and `docs/index.html`.
 */
object TelemetryBrokerProtocol {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeHello(channel: Int, clientName: String = "aegis-android-console"): String =
        buildJsonObject {
            put("type", "hello")
            put("client", clientName)
            put("channel", channel.coerceIn(1, 9))
        }.toString()

    fun encodeChannelSelect(channel: Int): String =
        buildJsonObject {
            put("type", "channel.select")
            put("channel", channel.coerceIn(1, 9))
        }.toString()

    fun encodeAutoCycleToggle(enabled: Boolean): String =
        buildJsonObject {
            put("type", "autocycle.toggle")
            put("enabled", enabled)
        }.toString()

    fun encodeTelemetryEnvelope(snapshot: TvWallboardSnapshot, eventNote: String? = null): String {
        val baseObj = json.parseToJsonElement(AegisTvWallboardRenderer.renderJsonSnapshot(snapshot)).jsonObject
        val enrichedPayload = if (eventNote.isNullOrBlank()) {
            baseObj
        } else {
            JsonObject(baseObj + ("eventNote" to kotlinx.serialization.json.JsonPrimitive(eventNote)))
        }
        return buildJsonObject {
            put("type", "kernel.telemetry")
            put("payload", enrichedPayload)
        }.toString()
    }

    fun encodeFederationDelta(deltaJson: String): String {
        val deltaObj = json.parseToJsonElement(deltaJson).jsonObject
        return buildJsonObject {
            put("type", "federation.delta")
            put("delta", deltaObj)
        }.toString()
    }

    fun encodeKernelCommand(
        commandId: String,
        action: String,
        vt: String,
        selector: String = "#status",
        arg: String? = null,
        slotKey: String = "tv_probe",
        slotValue: String = "active",
        ternaryState: String = "RESOLVED",
    ): String = buildJsonObject {
        put("type", "kernel.command")
        put("commandId", commandId)
        put("action", action)
        put("vt", vt)
        put("selector", selector)
        if (!arg.isNullOrBlank()) put("arg", arg)
        put("slotKey", slotKey)
        put("slotValue", slotValue)
        put("ternaryState", ternaryState)
    }.toString()

    fun encodeKernelResult(
        commandId: String,
        result: KernelRemoteCommandResult,
        snapshot: TvWallboardSnapshot? = null,
    ): String = buildJsonObject {
        put("type", "kernel.result")
        put("commandId", commandId)
        put("ok", result.ok)
        put("output", result.output)
        put("epoch", result.epoch)
        put("vtable", result.vtable)
        put("action", result.action)
        if (snapshot != null) {
            put("payload", json.parseToJsonElement(AegisTvWallboardRenderer.renderJsonSnapshot(snapshot)).jsonObject)
        }
    }.toString()

    fun decodeInbound(rawText: String): TelemetryBrokerInboundEvent {
        val root = runCatching { json.parseToJsonElement(rawText).jsonObject }.getOrNull()
            ?: return TelemetryBrokerInboundEvent.Unknown("malformed")
        val type = root["type"]?.jsonPrimitive?.content.orEmpty()
        return when (type) {
            "welcome" -> TelemetryBrokerInboundEvent.Welcome(
                clientId = root["clientId"]?.jsonPrimitive?.content.orEmpty(),
                connectedClients = root["connectedClients"]?.jsonPrimitive?.intOrNull ?: 1,
                activeChannel = root["activeChannel"]?.jsonPrimitive?.intOrNull,
                autoCycle = root["autoCycle"]?.jsonPrimitive?.booleanOrNull,
            )
            "channel.select" -> {
                val ch = root["channel"]?.jsonPrimitive?.intOrNull
                if (ch != null && ch in 1..9) {
                    TelemetryBrokerInboundEvent.ChannelSelect(ch)
                } else {
                    TelemetryBrokerInboundEvent.Unknown("channel.select:invalid")
                }
            }
            "autocycle.toggle" -> {
                val enabled = root["enabled"]?.jsonPrimitive?.booleanOrNull
                if (enabled != null) {
                    TelemetryBrokerInboundEvent.AutoCycleToggle(enabled)
                } else {
                    TelemetryBrokerInboundEvent.Unknown("autocycle.toggle:invalid")
                }
            }
            "kernel.telemetry" -> {
                val payload = root["payload"]?.jsonObject
                TelemetryBrokerInboundEvent.TelemetryFrame(
                    epoch = payload?.get("piumartaEpoch")?.jsonPrimitive?.intOrNull,
                    activeChannel = payload?.get("activeChannel")?.jsonPrimitive?.intOrNull,
                )
            }
            "federation.delta" -> {
                val delta = root["delta"]?.jsonObject
                if (delta != null) {
                    TelemetryBrokerInboundEvent.FederationDelta(delta.toString())
                } else {
                    TelemetryBrokerInboundEvent.Unknown("federation.delta:empty")
                }
            }
            "kernel.command" -> TelemetryBrokerInboundEvent.KernelCommand(
                commandId = root["commandId"]?.jsonPrimitive?.content.orEmpty().ifBlank { "cmd-${System.currentTimeMillis()}" },
                action = root["action"]?.jsonPrimitive?.content.orEmpty().ifBlank { "send" },
                vt = root["vt"]?.jsonPrimitive?.content.orEmpty().ifBlank { "vtable_vt" },
                selector = root["selector"]?.jsonPrimitive?.content.orEmpty().ifBlank { "#status" },
                arg = root["arg"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                slotKey = root["slotKey"]?.jsonPrimitive?.content.orEmpty().ifBlank { "tv_probe" },
                slotValue = root["slotValue"]?.jsonPrimitive?.content.orEmpty().ifBlank { "active" },
                ternaryState = root["ternaryState"]?.jsonPrimitive?.content.orEmpty().ifBlank { "RESOLVED" },
            )
            "pong" -> TelemetryBrokerInboundEvent.Pong
            "error" -> TelemetryBrokerInboundEvent.BrokerError(
                message = root["message"]?.jsonPrimitive?.content ?: "Broker error",
            )
            else -> TelemetryBrokerInboundEvent.Unknown(type)
        }
    }

    fun normalizeBrokerUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("ws://", ignoreCase = true) -> trimmed
            trimmed.startsWith("wss://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> "wss://" + trimmed.removePrefix("https://")
            trimmed.startsWith("http://", ignoreCase = true) -> "ws://" + trimmed.removePrefix("http://")
            else -> "wss://$trimmed"
        }
    }
}

/**
 * Real OkHttp WebSocket client that streams live Aegis kernel & Studio telemetry snapshots
 * to `@aegis/telemetry-broker` and receives bidirectional channel/auto-cycle remote commands
 * from 10-ft TV wallboards and QR-paired mobile controllers.
 */
class AegisTelemetryBrokerClient(
    private val snapshotProvider: () -> TvWallboardSnapshot,
    private val onRemoteChannelRequested: (Int) -> Unit = {},
    private val onRemoteAutoCycleRequested: (Boolean) -> Unit = {},
    private val onRemoteFederationDelta: (String) -> Unit = {},
    private val onRemoteKernelCommand: ((KernelRemoteCommand) -> KernelRemoteCommandResult)? = null,
    private val onStatusChanged: (TelemetryBrokerStatus) -> Unit = {},
) {
    private val okHttp = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "aegis-ws-broker-reconnect").apply { isDaemon = true }
    }

    private val shouldReconnect = AtomicBoolean(false)
    private val sentCount = AtomicInteger(0)
    private val receivedCount = AtomicInteger(0)
    private val reconnectAttempts = AtomicInteger(0)

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var reconnectFuture: ScheduledFuture<*>? = null

    @Volatile
    private var activeUrl: String = TelemetryBrokerStatus.DEFAULT_BROKER_URL

    @Volatile
    private var activeToken: String = ""

    @Volatile
    private var currentStatus: TelemetryBrokerStatus = TelemetryBrokerStatus()

    fun status(): TelemetryBrokerStatus = currentStatus

    fun isConnected(): Boolean = currentStatus.state == TelemetryBrokerState.CONNECTED

    fun connect(rawUrl: String, bearerToken: String = ""): TelemetryBrokerStatus {
        val normalized = TelemetryBrokerProtocol.normalizeBrokerUrl(rawUrl)
        if (normalized.isBlank()) {
            val err = currentStatus.copy(
                state = TelemetryBrokerState.ERROR,
                lastError = "Broker URL cannot be blank",
                lastEvent = "Provide a ws:// or wss:// broker endpoint",
            )
            updateStatus(err)
            return err
        }

        cancelScheduledReconnect()
        closeActiveSocket(1000, "reconfigure")

        activeUrl = normalized
        activeToken = bearerToken.trim()
        shouldReconnect.set(true)
        reconnectAttempts.set(0)

        openSocketInternal(isRetry = false)
        return currentStatus
    }

    fun disconnect(): TelemetryBrokerStatus {
        shouldReconnect.set(false)
        cancelScheduledReconnect()
        closeActiveSocket(1000, "client-disconnect")
        val next = currentStatus.copy(
            state = TelemetryBrokerState.DISCONNECTED,
            reconnectAttempt = 0,
            lastEvent = "Disconnected from telemetry broker",
            lastError = null,
        )
        updateStatus(next)
        return next
    }

    fun publishSnapshot(snapshot: TvWallboardSnapshot, eventNote: String? = null): Boolean {
        val ws = activeSocket ?: return false
        if (currentStatus.state != TelemetryBrokerState.CONNECTED) return false
        val frame = TelemetryBrokerProtocol.encodeTelemetryEnvelope(snapshot, eventNote)
        val ok = runCatching { ws.send(frame) }.getOrDefault(false)
        if (ok) {
            val sent = sentCount.incrementAndGet()
            updateStatus(
                currentStatus.copy(
                    framesSent = sent,
                    lastSyncedAt = nowClock(),
                    lastEvent = eventNote ?: "Pushed epoch #${snapshot.piumartaEpoch} (CH ${snapshot.activeChannel})",
                    lastError = null,
                ),
            )
        }
        return ok
    }

    fun publishChannelSelect(channel: Int): Boolean {
        val ws = activeSocket ?: return false
        if (currentStatus.state != TelemetryBrokerState.CONNECTED) return false
        val ok = runCatching { ws.send(TelemetryBrokerProtocol.encodeChannelSelect(channel)) }.getOrDefault(false)
        if (ok) {
            val sent = sentCount.incrementAndGet()
            updateStatus(
                currentStatus.copy(
                    framesSent = sent,
                    lastSyncedAt = nowClock(),
                    lastEvent = "Broadcast channel switch -> CH $channel",
                ),
            )
        }
        return ok
    }

    fun publishFederationDelta(deltaJson: String): Boolean {
        val ws = activeSocket ?: return false
        if (currentStatus.state != TelemetryBrokerState.CONNECTED) return false
        val frame = runCatching { TelemetryBrokerProtocol.encodeFederationDelta(deltaJson) }.getOrNull() ?: return false
        val ok = runCatching { ws.send(frame) }.getOrDefault(false)
        if (ok) {
            val sent = sentCount.incrementAndGet()
            updateStatus(
                currentStatus.copy(
                    framesSent = sent,
                    lastSyncedAt = nowClock(),
                    lastEvent = "Broadcast /obj/aegis epistemic federation delta",
                ),
            )
        }
        return ok
    }

    fun shutdown() {
        disconnect()
        runCatching { scheduler.shutdownNow() }
        runCatching { okHttp.dispatcher.executorService.shutdown() }
        runCatching { okHttp.connectionPool.evictAll() }
    }

    private fun openSocketInternal(isRetry: Boolean) {
        val url = activeUrl
        val token = activeToken
        val attempt = reconnectAttempts.get()
        updateStatus(
            currentStatus.copy(
                state = if (isRetry) TelemetryBrokerState.RECONNECTING else TelemetryBrokerState.CONNECTING,
                brokerUrl = url,
                hasAuthToken = token.isNotEmpty(),
                reconnectAttempt = attempt,
                lastEvent = if (isRetry) "Reconnecting (attempt #$attempt) -> $url" else "Connecting -> $url",
                lastError = null,
            ),
        )

        val reqBuilder = Request.Builder().url(url)
        if (token.isNotEmpty()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }
        val request = try {
            reqBuilder.build()
        } catch (ex: Exception) {
            shouldReconnect.set(false)
            updateStatus(
                currentStatus.copy(
                    state = TelemetryBrokerState.ERROR,
                    lastError = ex.message ?: "Invalid broker URL",
                    lastEvent = "Invalid broker URL: $url",
                ),
            )
            return
        }

        val ws = okHttp.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (activeSocket !== webSocket) return
                    reconnectAttempts.set(0)
                    val snap = runCatching { snapshotProvider() }.getOrNull()
                    val hello = TelemetryBrokerProtocol.encodeHello(snap?.activeChannel ?: 1)
                    webSocket.send(hello)
                    val sentAfterHello = sentCount.incrementAndGet()
                    updateStatus(
                        currentStatus.copy(
                            state = TelemetryBrokerState.CONNECTED,
                            brokerUrl = url,
                            hasAuthToken = token.isNotEmpty(),
                            framesSent = sentAfterHello,
                            reconnectAttempt = 0,
                            lastSyncedAt = nowClock(),
                            lastEvent = "Connected to broker ($url)",
                            lastError = null,
                        ),
                    )
                    if (snap != null) {
                        publishSnapshot(snap, "Android console attached · epoch #${snap.piumartaEpoch}")
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (activeSocket !== webSocket) return
                    val rx = receivedCount.incrementAndGet()
                    val event = TelemetryBrokerProtocol.decodeInbound(text)
                    val summary = when (event) {
                        is TelemetryBrokerInboundEvent.Welcome ->
                            "Broker welcome (${event.connectedClients} peers · id=${event.clientId})"
                        is TelemetryBrokerInboundEvent.ChannelSelect -> {
                            onRemoteChannelRequested(event.channel)
                            "Remote channel switch -> CH ${event.channel}"
                        }
                        is TelemetryBrokerInboundEvent.AutoCycleToggle -> {
                            onRemoteAutoCycleRequested(event.enabled)
                            "Remote auto-cycle -> ${if (event.enabled) "ON" else "OFF"}"
                        }
                        is TelemetryBrokerInboundEvent.TelemetryFrame ->
                            "Peer telemetry frame (epoch=${event.epoch ?: "?"})"
                        is TelemetryBrokerInboundEvent.FederationDelta -> {
                            onRemoteFederationDelta(event.deltaJson)
                            "Converged live peer epistemic federation delta"
                        }
                        is TelemetryBrokerInboundEvent.KernelCommand -> {
                            val cmd = KernelRemoteCommand(
                                action = event.action,
                                vt = event.vt,
                                selector = event.selector,
                                arg = event.arg,
                                slotKey = event.slotKey,
                                slotValue = event.slotValue,
                                ternaryState = event.ternaryState,
                            )
                            val handler = onRemoteKernelCommand
                            val result = if (handler != null) {
                                runCatching { handler(cmd) }.getOrElse { ex ->
                                    KernelRemoteCommandResult(
                                        ok = false,
                                        output = "Kernel error: ${ex.message ?: ex.javaClass.simpleName}",
                                        vtable = cmd.vt,
                                        action = cmd.action,
                                    )
                                }
                            } else {
                                KernelRemoteCommandResult(
                                    ok = false,
                                    output = "No kernel handler attached on Android console",
                                    vtable = cmd.vt,
                                    action = cmd.action,
                                )
                            }
                            val freshSnap = runCatching { snapshotProvider() }.getOrNull()
                            val resFrame = TelemetryBrokerProtocol.encodeKernelResult(event.commandId, result, freshSnap)
                            runCatching { webSocket.send(resFrame) }
                            sentCount.incrementAndGet()
                            if (freshSnap != null) {
                                publishSnapshot(freshSnap, "TV Kernel: ${cmd.vt} ${cmd.selector}")
                            }
                            "Executed remote kernel ${cmd.action} on ${cmd.vt}"
                        }
                        is TelemetryBrokerInboundEvent.BrokerError ->
                            "Broker rejected frame: ${event.message}"
                        TelemetryBrokerInboundEvent.Pong ->
                            "Broker pong"
                        is TelemetryBrokerInboundEvent.Unknown ->
                            "Inbound frame (${event.type})"
                    }
                    updateStatus(
                        currentStatus.copy(
                            framesReceived = rx,
                            lastSyncedAt = nowClock(),
                            lastEvent = summary,
                        ),
                    )
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (activeSocket === webSocket) {
                        activeSocket = null
                    }
                    if (shouldReconnect.get()) {
                        scheduleReconnect("Closed ($code ${reason.ifBlank { "no reason" }})")
                    } else {
                        updateStatus(
                            currentStatus.copy(
                                state = TelemetryBrokerState.DISCONNECTED,
                                lastEvent = "Disconnected ($code)",
                            ),
                        )
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (activeSocket === webSocket) {
                        activeSocket = null
                    }
                    val httpCode = response?.code
                    val detail = buildString {
                        if (httpCode != null) append("HTTP $httpCode · ")
                        append(t.message ?: t.javaClass.simpleName)
                    }
                    if (httpCode == 401 || httpCode == 403) {
                        // Do not spin-retry on rejected credentials
                        shouldReconnect.set(false)
                        updateStatus(
                            currentStatus.copy(
                                state = TelemetryBrokerState.ERROR,
                                lastError = "Authentication failed ($detail)",
                                lastEvent = "Broker rejected token ($detail)",
                            ),
                        )
                        return
                    }
                    if (shouldReconnect.get()) {
                        scheduleReconnect(detail)
                    } else {
                        updateStatus(
                            currentStatus.copy(
                                state = TelemetryBrokerState.ERROR,
                                lastError = detail,
                                lastEvent = "Broker error: $detail",
                            ),
                        )
                    }
                }
            },
        )
        activeSocket = ws
    }

    private fun scheduleReconnect(reason: String) {
        if (!shouldReconnect.get()) return
        val nextAttempt = reconnectAttempts.incrementAndGet()
        val delaySec = (2L shl (nextAttempt - 1).coerceAtMost(3)).coerceAtMost(15L)
        updateStatus(
            currentStatus.copy(
                state = TelemetryBrokerState.RECONNECTING,
                reconnectAttempt = nextAttempt,
                lastError = reason,
                lastEvent = "Reconnecting in ${delaySec}s ($reason)",
            ),
        )
        cancelScheduledReconnect()
        reconnectFuture = runCatching {
            scheduler.schedule(
                {
                    if (shouldReconnect.get()) {
                        openSocketInternal(isRetry = true)
                    }
                },
                delaySec,
                TimeUnit.SECONDS,
            )
        }.getOrNull()
    }

    private fun cancelScheduledReconnect() {
        reconnectFuture?.cancel(false)
        reconnectFuture = null
    }

    private fun closeActiveSocket(code: Int, reason: String) {
        val existing = activeSocket
        activeSocket = null
        runCatching { existing?.close(code, reason) }
    }

    private fun updateStatus(next: TelemetryBrokerStatus) {
        currentStatus = next
        onStatusChanged(next)
    }

    private fun nowClock(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
}
