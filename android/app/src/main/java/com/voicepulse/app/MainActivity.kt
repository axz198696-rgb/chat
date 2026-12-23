package com.voicepulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voicepulse.app.ui.navigation.VoicePulseRoot
import com.voicepulse.app.ui.state.AppViewModel
import com.voicepulse.app.ui.theme.VoicePulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as VoicePulseApp

        setContent {
            VoicePulseTheme {
                // Arabic-first RTL layout direction
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val viewModel: AppViewModel = viewModel(
                        factory = AppViewModel.Factory(
                            repository = app.repository,
                            signalingClient = app.signalingClient,
                            voiceEngine = app.voiceEngine
                        )
                    )
                    VoicePulseRoot(viewModel = viewModel)
                }
            }
        }
    }
}
