package dev.nullwave.app

import android.app.Application
import dev.nullwave.app.data.db.AppDatabase
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.engine.ChatInferenceEngine
import dev.nullwave.app.data.engine.LocalLlamaChatEngine
import dev.nullwave.app.data.engine.VoiceEngine
import dev.nullwave.app.data.prefs.SettingsRepository
import dev.nullwave.app.data.repo.NetworkMonitor
import dev.nullwave.app.data.repo.NullwaveRepository
import java.io.File

class NullwaveApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var repository: NullwaveRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var downloadManager: ModelDownloadManager
        private set
    lateinit var chatEngine: ChatInferenceEngine
        private set
    lateinit var voiceEngine: VoiceEngine
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = NullwaveRepository(
            characterDao = database.characterDao(),
            chatDao = database.chatDao()
        )
        settingsRepository = SettingsRepository(this)
        downloadManager = ModelDownloadManager(
            modelsDir = File(filesDir, "models")
        )
        chatEngine = LocalLlamaChatEngine(downloadManager)
        voiceEngine = VoiceEngine(this)
        networkMonitor = NetworkMonitor(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        voiceEngine.release()
    }
}
