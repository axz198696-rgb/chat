package com.voicepulse.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.voicepulse.app.data.realtime.SocketSignalingClient
import com.voicepulse.app.data.repository.AppRepository
import com.voicepulse.app.data.repository.DemoRepository
import com.voicepulse.app.data.repository.FirebaseRepository
import com.voicepulse.app.webrtc.VoiceEngine

class VoicePulseApp : Application() {
    lateinit var repository: AppRepository
        private set
    lateinit var signalingClient: SocketSignalingClient
        private set
    lateinit var voiceEngine: VoiceEngine
        private set

    override fun onCreate() {
        super.onCreate()
        val hasFirebase = FirebaseApp.getApps(this).isNotEmpty()
        repository = if (hasFirebase) FirebaseRepository() else DemoRepository()
        signalingClient = SocketSignalingClient(BuildConfig.SIGNALING_SERVER_URL)
        voiceEngine = VoiceEngine()
    }
}
