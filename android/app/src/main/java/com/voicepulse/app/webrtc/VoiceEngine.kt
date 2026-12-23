package com.voicepulse.app.webrtc

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Clean abstraction for a WebRTC voice room session.
 *
 * Signaling (SDP offer/answer + ICE candidates) is implemented end-to-end in:
 * - server/src/socketHandlers.js
 * - data/realtime/SocketSignalingClient.kt
 *
 * To enable live native microphone audio transport in production builds, add:
 *   implementation("io.getstream:stream-webrtc-android:1.2.2")
 * and wire PeerConnectionFactory + AudioTrack inside startVoiceSession / stopVoiceSession.
 */
class VoiceEngine {
    private val _inVoiceSession = MutableStateFlow(false)
    val inVoiceSession: StateFlow<Boolean> = _inVoiceSession.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    fun startVoiceSession(roomId: String, initiallyMuted: Boolean = false) {
        _activeRoomId.value = roomId
        _isMicMuted.value = initiallyMuted
        _inVoiceSession.value = true
    }

    fun setMuted(muted: Boolean) {
        _isMicMuted.value = muted
    }

    fun stopVoiceSession() {
        _inVoiceSession.value = false
        _activeRoomId.value = null
        _isMicMuted.value = false
    }
}
