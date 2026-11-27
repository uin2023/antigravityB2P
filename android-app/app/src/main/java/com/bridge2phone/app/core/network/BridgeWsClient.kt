package com.bridge2phone.app.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

class BridgeWsClient(
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _connectionState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WsConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<JsonObject>(extraBufferCapacity = 64)
    val events: SharedFlow<JsonObject> = _events.asSharedFlow()

    private var activeWs: WebSocket? = null
    private var connectJob: Job? = null
    private var pingJob: Job? = null
    private var currentHost: String = ""
    private var currentPort: Int = 8765
    private var currentToken: String = ""
    private var subscribedConversationId: String? = null
    private var manuallyClosed = false

    fun connect(host: String, port: Int, token: String) {
        currentHost = host
        currentPort = port
        currentToken = token
        manuallyClosed = false
        connectJob?.cancel()
        connectJob = scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive && !manuallyClosed) {
                openSocket()
                // Wait until socket closes before reconnecting
                while (isActive && !manuallyClosed && _connectionState.value != WsConnectionState.DISCONNECTED) {
                    delay(500)
                }
                if (manuallyClosed) break
                attempt = (attempt + 1).coerceAtMost(5)
                delay(1500L * attempt)
            }
        }
    }

    private fun openSocket() {
        _connectionState.value = WsConnectionState.CONNECTING
        val encToken = URLEncoder.encode(currentToken, "UTF-8")
        val request = Request.Builder()
            .url("ws://$currentHost:$currentPort/ws/v1?token=$encToken")
            .build()

        activeWs = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionState.value = WsConnectionState.CONNECTED
                sendJson(buildJsonObject { put("type", "subscribe_list") })
                subscribedConversationId?.let { id ->
                    sendJson(buildJsonObject {
                        put("type", "subscribe_conversation")
                        put("conversationId", id)
                    })
                }
                startPingLoop()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                if (obj != null) {
                    _events.tryEmit(obj)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                stopPingLoop()
                _connectionState.value = WsConnectionState.DISCONNECTED
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                stopPingLoop()
                _connectionState.value = WsConnectionState.DISCONNECTED
            }
        })
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive && _connectionState.value == WsConnectionState.CONNECTED) {
                delay(15_000)
                sendJson(buildJsonObject {
                    put("type", "ping")
                    put("ts", System.currentTimeMillis())
                })
            }
        }
    }

    private fun stopPingLoop() {
        pingJob?.cancel()
        pingJob = null
    }

    fun subscribeConversation(conversationId: String) {
        val prev = subscribedConversationId
        if (prev != null && prev != conversationId) {
            sendJson(buildJsonObject {
                put("type", "unsubscribe_conversation")
                put("conversationId", prev)
            })
        }
        subscribedConversationId = conversationId
        sendJson(buildJsonObject {
            put("type", "subscribe_conversation")
            put("conversationId", conversationId)
        })
    }

    fun disconnect() {
        manuallyClosed = true
        connectJob?.cancel()
        stopPingLoop()
        activeWs?.close(1000, "User disconnected")
        activeWs = null
        _connectionState.value = WsConnectionState.DISCONNECTED
    }

    private fun sendJson(obj: JsonObject) {
        activeWs?.send(obj.toString())
    }
}
