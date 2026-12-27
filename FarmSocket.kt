package com.ah.virtualphonefarm.data.remote

import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.domain.FarmEvent
import com.ah.virtualphonefarm.domain.ServerAddress
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException

sealed interface SocketMessage {
    data object Hello : SocketMessage
    data class Event(val event: FarmEvent) : SocketMessage
}

class FarmSocket(private val factory: ApiFactory) {
    /** Completes with an exception when the connection ends, so the caller can retry. */
    fun messages(settings: AppSettings): Flow<SocketMessage> = callbackFlow {
        // OkHttp accepts an http(s) URL here and performs the WebSocket upgrade.
        val request = Request.Builder().url(ServerAddress.baseUrl(settings) + "ws").build()
        val socket = factory.client(settings).newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        parse(text)?.let { trySend(it) }
                    } catch (e: IllegalArgumentException) {
                        close(IOException("Unreadable message from server", e))
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    close(IOException(if (code == 1008) "API token rejected" else "Server closed the connection"))
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    val reason = if (response?.code == 403) "API token rejected" else t.message
                    close(IOException(reason ?: "Connection failed", t))
                }
            },
        )
        awaitClose { socket.cancel() }
    }.buffer(Channel.UNLIMITED)

    private fun parse(text: String): SocketMessage? {
        val json = factory.json
        val root = json.parseToJsonElement(text).jsonObject
        val data = root["data"] as? JsonObject ?: return null
        val event = when (root["type"]?.jsonPrimitive?.content) {
            "hello" -> return SocketMessage.Hello
            "device" -> FarmEvent.DeviceChanged(json.decodeFromJsonElement<DeviceDto>(data).toDomain())
            "task" -> FarmEvent.TaskChanged(json.decodeFromJsonElement<TaskDto>(data).toDomain())
            "log" -> FarmEvent.Logged(json.decodeFromJsonElement<LogDto>(data).toDomain())
            "stats" -> FarmEvent.StatsChanged(json.decodeFromJsonElement<StatsDto>(data).toDomain())
            else -> return null
        }
        return SocketMessage.Event(event)
    }
}
