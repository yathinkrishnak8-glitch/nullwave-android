package dev.nullwave.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import dev.nullwave.app.ui.chat.MainViewModel
import dev.nullwave.app.ui.chat.NullwaveApp
import dev.nullwave.app.ui.theme.NullwaveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        val app = application as NullwaveApplication
        val factory = MainViewModel.Factory(
            repository = app.repository,
            settingsRepository = app.settingsRepository,
            downloadManager = app.downloadManager,
            chatEngine = app.chatEngine,
            isOnlineFlow = app.networkMonitor.isOnline
        )
        val viewModel = ViewModelProvider(this, factory)[MainViewModel::class.java]

        setContent {
            NullwaveTheme {
                NullwaveApp(
                    viewModel = viewModel,
                    voiceEngine = app.voiceEngine
                )
            }
        }
    }
}
