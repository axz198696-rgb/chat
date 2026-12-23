package com.voicepulse.app.data.realtime

import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.net.URI

/**
 * Real-time Socket.IO client matching server/src/socketHandlers.js.
 * Handles rooms, DMs, voice seats, gift bursts, moderation events, and WebRTC SDP/ICE signaling.
 */
class SocketSignalingClient(
    private val serverUrl: String
) {
    private var socket: Socket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    var onWebRtcOffer: ((fromUid: String, data: JSONObject) -> Unit)? = null
    var onWebRtcAnswer: ((fromUid: String, data: JSONObject) -> Unit)? = null
    var onIceCandidate: ((fromUid: String, data: JSONObject) -> Unit)? = null

    fun connect(uid: String, displayName: String, firebaseIdToken: String? = null) {
        disconnect()
        val authMap = mutableMapOf<String, String>(
            "uid" to uid,
            "displayName" to displayName
        )
        if (!firebaseIdToken.isNullOrBlank()) {
            authMap["idToken"] = firebaseIdToken
        }
        val opts = IO.Options().apply {
            reconnection = true
            transports = arrayOf("websocket")
            auth = authMap
        }
        socket = IO.socket(URI.create(serverUrl), opts).apply {
            on(Socket.EVENT_CONNECT) { _connected.value = true }
            on(Socket.EVENT_DISCONNECT) { _connected.value = false }
            on("webrtc:offer") { args ->
                val obj = args.firstOrNull() as? JSONObject ?: return@on
                onWebRtcOffer?.invoke(obj.optString("fromUid"), obj.optJSONObject("data") ?: JSONObject())
            }
            on("webrtc:answer") { args ->
                val obj = args.firstOrNull() as? JSONObject ?: return@on
                onWebRtcAnswer?.invoke(obj.optString("fromUid"), obj.optJSONObject("data") ?: JSONObject())
            }
            on("webrtc:ice-candidate") { args ->
                val obj = args.firstOrNull() as? JSONObject ?: return@on
                onIceCandidate?.invoke(obj.optString("fromUid"), obj.optJSONObject("data") ?: JSONObject())
            }
            connect()
        }
    }

    fun sendOffer(roomId: String, targetUid: String, sdpJson: JSONObject) {
        emit("webrtc:offer", JSONObject().apply {
            put("roomId", roomId)
            put("targetUid", targetUid)
            put("data", sdpJson)
        })
    }

    fun sendAnswer(roomId: String, targetUid: String, sdpJson: JSONObject) {
        emit("webrtc:answer", JSONObject().apply {
            put("roomId", roomId)
            put("targetUid", targetUid)
            put("data", sdpJson)
        })
    }

    fun sendIceCandidate(roomId: String, targetUid: String, candidateJson: JSONObject) {
        emit("webrtc:ice-candidate", JSONObject().apply {
            put("roomId", roomId)
            put("targetUid", targetUid)
            put("data", candidateJson)
        })
    }

    fun emit(event: String, payload: JSONObject) {
        socket?.emit(event, payload)
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
        _connected.value = false
    }
}
