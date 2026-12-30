package com.example.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

data class RelayNodeSnapshot(
    val nodeId: String,
    val userId: String,
    val consentActive: Boolean,
    val sharingEnabled: Boolean,
    val revoked: Boolean,
    val networkType: String,
    val region: String,
    val dailyCapBytes: Long,
    val todayBytes: Long,
)

/**
 * Outbound WebSocket client for the BandwidthHub Provider Gateway Prototype.
 *
 * - Strictly NOT a VpnService. Opens a normal outbound WebSocket connection to an
 *   operator-configured relay gateway only while consent + sharing are actively ON.
 * - Executes only allowlisted HTTPS GET/HEAD requests with redirects disabled,
 *   SSRF/private-host guards, and a 128 KB response cap.
 * - Immediately disconnects when sharing is paused, stopped, or consent is revoked.
 */
class RelayWebSocketClient(
    private val scope: CoroutineScope,
    private val onStatusChanged: (connected: Boolean, statusLabel: String) -> Unit,
    private val onBytesForwarded: (ingressBytes: Long, egressBytes: Long, networkType: String) -> Unit,
    private val wsClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val forwardClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
) {
    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var currentNormalizedUrl: String? = null

    @Volatile
    private var latestSnapshot: RelayNodeSnapshot? = null

    @Volatile
    private var connected: Boolean = false

    fun sync(rawRelayUrl: String, snapshot: RelayNodeSnapshot) {
        latestSnapshot = snapshot
        val normalized = normalizeRelayUrl(rawRelayUrl)
        if (normalized == null || !snapshot.sharingEnabled || !snapshot.consentActive || snapshot.revoked) {
            disconnect()
            return
        }

        val socket = activeSocket
        if (socket != null && currentNormalizedUrl == normalized && connected) {
            sendJson(
                socket,
                JSONObject().apply {
                    put("type", "HEARTBEAT")
                    put("nodeId", snapshot.nodeId)
                    put("consentActive", snapshot.consentActive)
                    put("sharingEnabled", snapshot.sharingEnabled)
                    put("todayBytes", snapshot.todayBytes)
                }
            )
            return
        }

        if (socket != null && currentNormalizedUrl == normalized) {
            // Connection handshake already in flight.
            return
        }

        disconnect()
        currentNormalizedUrl = normalized
        val hostLabel = runCatching { URI(normalized).host }.getOrNull() ?: normalized
        onStatusChanged(false, "Connecting to relay ($hostLabel)…")

        val request = Request.Builder().url(normalized).build()
        activeSocket = wsClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (activeSocket !== webSocket) {
                        webSocket.close(1000, "Replaced")
                        return
                    }
                    connected = true
                    onStatusChanged(true, "Relay CONNECTED ($hostLabel)")
                    val snap = latestSnapshot ?: return
                    sendJson(webSocket, buildRegisterPayload("REGISTER", snap))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncomingMessage(webSocket, text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (activeSocket === webSocket) {
                        activeSocket = null
                        connected = false
                        onStatusChanged(false, "Relay disconnected")
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (activeSocket === webSocket) {
                        activeSocket = null
                        connected = false
                        val detail = t.message?.take(60) ?: "Unreachable"
                        onStatusChanged(false, "Relay error: $detail")
                    }
                }
            }
        )
    }

    fun disconnect() {
        val socket = activeSocket
        activeSocket = null
        currentNormalizedUrl = null
        connected = false
        if (socket != null) {
            runCatching { socket.close(1000, "Provider stopped sharing") }
        }
    }

    private fun handleIncomingMessage(socket: WebSocket, raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "REGISTERED", "STATUS_ACK" -> {
                val eligible = msg.optBoolean("eligible", false)
                val hostLabel = currentNormalizedUrl?.let { runCatching { URI(it).host }.getOrNull() } ?: "relay"
                onStatusChanged(
                    true,
                    if (eligible) "Relay ONLINE ($hostLabel) • Waiting for allowlisted request"
                    else "Relay connected ($hostLabel) • PAUSED by policy"
                )
            }
            "HEARTBEAT_ACK" -> {
                // Keep-alive acknowledged.
            }
            "FORWARD_REQUEST" -> {
                val requestId = msg.optString("requestId")
                val targetUrl = msg.optString("url")
                val method = msg.optString("method", "GET").uppercase()
                val maxBytes = msg.optInt("maxBytes", MAX_RESPONSE_BYTES).coerceIn(1024, MAX_RESPONSE_BYTES)
                if (requestId.isBlank()) return
                scope.launch(Dispatchers.IO) {
                    executeForwardRequest(socket, requestId, targetUrl, method, maxBytes)
                }
            }
        }
    }

    private fun executeForwardRequest(
        socket: WebSocket,
        requestId: String,
        targetUrl: String,
        method: String,
        maxBytes: Int,
    ) {
        val snap = latestSnapshot
        if (snap == null || !snap.sharingEnabled || !snap.consentActive || snap.revoked) {
            sendJson(
                socket,
                JSONObject().apply {
                    put("type", "FORWARD_RESPONSE")
                    put("requestId", requestId)
                    put("error", "PROVIDER_PAUSED")
                }
            )
            return
        }

        val (allowed, reason) = isTargetAllowed(targetUrl, method)
        if (!allowed) {
            sendJson(
                socket,
                JSONObject().apply {
                    put("type", "FORWARD_RESPONSE")
                    put("requestId", requestId)
                    put("error", "POLICY_BLOCKED: ${reason ?: "Target denied"}")
                }
            )
            return
        }

        try {
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "BandwidthHub-Provider-Prototype/1.0")
            if (method == "HEAD") reqBuilder.head() else reqBuilder.get()

            forwardClient.newCall(reqBuilder.build()).execute().use { response ->
                val bodyBytes = if (method == "HEAD") {
                    ByteArray(0)
                } else {
                    val stream = response.body?.byteStream()
                    if (stream == null) {
                        ByteArray(0)
                    } else {
                        val buffer = ByteArray(4096)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (total < maxBytes) {
                            val remaining = maxBytes - total
                            val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            total += read
                        }
                        out.toByteArray()
                    }
                }

                val ingressBytes = targetUrl.toByteArray(Charsets.UTF_8).size.toLong()
                val egressBytes = bodyBytes.size.toLong()
                val preview = String(bodyBytes, Charsets.UTF_8).take(1200)

                sendJson(
                    socket,
                    JSONObject().apply {
                        put("type", "FORWARD_RESPONSE")
                        put("requestId", requestId)
                        put("statusCode", response.code)
                        put("ingressBytes", ingressBytes)
                        put("egressBytes", egressBytes)
                        put("bodyPreview", preview)
                    }
                )
                onBytesForwarded(ingressBytes, egressBytes, snap.networkType)
            }
        } catch (e: Exception) {
            sendJson(
                socket,
                JSONObject().apply {
                    put("type", "FORWARD_RESPONSE")
                    put("requestId", requestId)
                    put("error", e.message?.take(200) ?: "FORWARD_IO_ERROR")
                }
            )
        }
    }

    private fun buildRegisterPayload(type: String, snap: RelayNodeSnapshot): JSONObject =
        JSONObject().apply {
            put("type", type)
            put("nodeId", snap.nodeId)
            put("userId", snap.userId)
            put("consentActive", snap.consentActive)
            put("sharingEnabled", snap.sharingEnabled)
            put("revoked", snap.revoked)
            put("healthStatus", "HEALTHY")
            put("networkType", snap.networkType)
            put("region", snap.region)
            put("dailyCapBytes", snap.dailyCapBytes)
            put("todayBytes", snap.todayBytes)
        }

    private fun sendJson(socket: WebSocket, json: JSONObject) {
        runCatching { socket.send(json.toString()) }
    }

    companion object {
        const val DEFAULT_RELAY_URL: String = "wss://nethubvpn.onrender.com/ws/node"
        val ALLOWED_DOMAINS: Set<String> = setOf(
            "example.com",
            "httpbin.org",
            "jsonplaceholder.typicode.com",
        )
        val ALLOWED_METHODS: Set<String> = setOf("GET", "HEAD")
        const val MAX_RESPONSE_BYTES: Int = 131_072

        private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

        fun normalizeRelayUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val upgraded = when {
                trimmed.startsWith("https://", ignoreCase = true) -> "wss://" + trimmed.substring(8)
                trimmed.startsWith("http://", ignoreCase = true) -> "ws://" + trimmed.substring(7)
                trimmed.startsWith("wss://", ignoreCase = true) -> trimmed
                trimmed.startsWith("ws://", ignoreCase = true) -> trimmed
                else -> return null
            }
            val uri = runCatching { URI(upgraded) }.getOrNull() ?: return null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val scheme = uri.scheme?.lowercase() ?: return null
            val path = uri.rawPath.orEmpty().let { if (it.isBlank() || it == "/") "/ws/node" else it }
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
            return "$scheme://$host$portPart$path$queryPart"
        }

        fun isTargetAllowed(rawUrl: String, method: String = "GET"): Pair<Boolean, String?> {
            val upperMethod = method.trim().uppercase()
            if (upperMethod !in ALLOWED_METHODS) {
                return false to "Method $upperMethod is not permitted."
            }
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull()
                ?: return false to "Malformed URL."
            if (!uri.scheme.equals("https", ignoreCase = true)) {
                return false to "Only HTTPS targets are permitted."
            }
            if (!uri.rawUserInfo.isNullOrEmpty()) {
                return false to "URL userinfo is prohibited."
            }
            if (uri.port != -1 && uri.port != 443) {
                return false to "Only port 443 is permitted."
            }
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false to "Missing host."
            if (
                host == "localhost" ||
                host.endsWith(".local") ||
                host.endsWith(".internal") ||
                host.endsWith(".localhost") ||
                host.contains(":") ||
                IPV4_REGEX.matches(host)
            ) {
                return false to "Private, loopback, and raw IP hosts are blocked."
            }
            val matchesAllowlist = ALLOWED_DOMAINS.any { domain ->
                host == domain || host.endsWith(".$domain")
            }
            if (!matchesAllowlist) {
                return false to "Host $host is outside the prototype allowlist."
            }
            return true to null
        }
    }
}
