package dev.nullwave.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.db.ChatSessionEntity
import dev.nullwave.app.data.download.DownloadStatus
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.download.ModelDownloadState
import dev.nullwave.app.data.engine.ChatInferenceEngine
import dev.nullwave.app.data.engine.ModelNotReadyException
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.CharacterTransferCodec
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.StarterCharacters
import dev.nullwave.app.data.prefs.AppSettings
import dev.nullwave.app.data.prefs.SettingsRepository
import dev.nullwave.app.data.repo.NullwaveRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

data class NullwaveUiState(
    val characters: List<CharacterEntity> = emptyList(),
    val activeCharacter: CharacterEntity? = null,
    val sessions: List<ChatSessionEntity> = emptyList(),
    val activeSessionId: String? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val searchQuery: String = "",
    val isStreaming: Boolean = false,
    val isDriftActive: Boolean = false,
    val streamingMessageId: String? = null,
    val requiresModelDownloadBanner: Boolean = false,
    val inlineError: String? = null,
    val settings: AppSettings = AppSettings(),
    val downloadStates: Map<String, ModelDownloadState> = emptyMap(),
    val isOnline: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: NullwaveRepository,
    private val settingsRepository: SettingsRepository,
    private val downloadManager: ModelDownloadManager,
    private val chatEngine: ChatInferenceEngine,
    private val isOnlineFlow: StateFlow<Boolean>
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _activeSessionId = MutableStateFlow<String?>(null)
    private val _activeCharacterId = MutableStateFlow(StarterCharacters.DEFAULT_ID)
    private val _isStreaming = MutableStateFlow(false)
    private val _isDriftActive = MutableStateFlow(false)
    private val _streamingMessageId = MutableStateFlow<String?>(null)
    private val _inlineError = MutableStateFlow<String?>(null)
    private val _requiresModelBanner = MutableStateFlow(false)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _autoSpeakEvents = MutableSharedFlow<Pair<String, CharacterEntity>>(extraBufferCapacity = 4)
    val autoSpeakEvents: SharedFlow<Pair<String, CharacterEntity>> = _autoSpeakEvents.asSharedFlow()

    private var activeGenerationJob: Job? = null
    private var driftLoopJob: Job? = null
    private var driftBeatIndex = 0
    private var driftTopicHint: String? = null

    private val charactersFlow = repository.observeCharacters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val sessionsFlow = _searchQuery
        .flatMapLatest { q -> repository.observeSessions(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val messagesFlow = _activeSessionId
        .flatMapLatest { sid ->
            if (sid == null) flowOf(emptyList()) else repository.observeMessages(sid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val settingsFlow = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val coreDataFlow = combine(
        charactersFlow,
        _activeCharacterId,
        sessionsFlow,
        _activeSessionId,
        messagesFlow
    ) { chars, activeCharId, sessions, activeSid, messages ->
        val selected = chars.firstOrNull { it.id == activeCharId }
            ?: chars.firstOrNull { it.isDefault }
            ?: chars.firstOrNull()
        CoreData(chars, selected, sessions, activeSid, messages)
    }

    private val runtimeFlow = combine(
        _searchQuery,
        _isStreaming,
        _streamingMessageId,
        _inlineError,
        _requiresModelBanner,
        _isDriftActive
    ) { values ->
        RuntimeData(
            searchQuery = values[0] as String,
            isStreaming = values[1] as Boolean,
            streamingMessageId = values[2] as String?,
            inlineError = values[3] as String?,
            requiresModelBanner = values[4] as Boolean,
            isDriftActive = values[5] as Boolean
        )
    }

    val uiState: StateFlow<NullwaveUiState> = combine(
        coreDataFlow,
        runtimeFlow,
        settingsFlow,
        downloadManager.states,
        isOnlineFlow
    ) { core, rt, settings, downloads, online ->
        val defaultModelInstalled = downloads[ModelCatalog.DEFAULT_CHAT_MODEL_ID]?.status == DownloadStatus.INSTALLED
        NullwaveUiState(
            characters = core.characters,
            activeCharacter = core.activeCharacter,
            sessions = core.sessions,
            activeSessionId = core.activeSessionId,
            messages = core.messages,
            searchQuery = rt.searchQuery,
            isStreaming = rt.isStreaming,
            isDriftActive = rt.isDriftActive,
            streamingMessageId = rt.streamingMessageId,
            requiresModelDownloadBanner = rt.requiresModelBanner || !defaultModelInstalled,
            inlineError = rt.inlineError,
            settings = settings,
            downloadStates = downloads,
            isOnline = online
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NullwaveUiState())

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val existingSessions = sessionsFlow.value
            if (existingSessions.isNotEmpty()) {
                val latest = existingSessions.first()
                _activeSessionId.value = latest.id
                _activeCharacterId.value = latest.characterId
            } else {
                val created = repository.createSession(StarterCharacters.DEFAULT_ID)
                _activeSessionId.value = created.id
                _activeCharacterId.value = created.characterId
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun dismissError() {
        _inlineError.value = null
    }

    fun selectSession(session: ChatSessionEntity) {
        stopDrift()
        stopGeneration()
        _activeSessionId.value = session.id
        _activeCharacterId.value = session.characterId
        _inlineError.value = null
    }

    fun startNewSession(characterId: String = _activeCharacterId.value) {
        stopDrift()
        stopGeneration()
        viewModelScope.launch {
            val session = repository.createSession(characterId)
            _activeSessionId.value = session.id
            _activeCharacterId.value = characterId
            _inlineError.value = null
        }
    }

    fun toggleSessionPinned(session: ChatSessionEntity) {
        viewModelScope.launch {
            repository.setSessionPinned(session.id, !session.isPinned)
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                stopDrift()
                stopGeneration()
            }
            repository.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                val next = sessionsFlow.value.firstOrNull { it.id != sessionId }
                if (next != null) {
                    _activeSessionId.value = next.id
                    _activeCharacterId.value = next.characterId
                } else {
                    val fresh = repository.createSession(_activeCharacterId.value)
                    _activeSessionId.value = fresh.id
                }
            }
        }
    }

    fun selectCharacter(characterId: String) {
        _activeCharacterId.value = characterId
        val sid = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionCharacter(sid, characterId)
        }
    }

    fun saveCharacter(character: CharacterEntity) {
        viewModelScope.launch {
            repository.saveCharacter(character)
            _activeCharacterId.value = character.id
            _toastEvents.tryEmit("Saved ${character.name}")
        }
    }

    fun assignVoicePresetToActive(presetId: String) {
        val current = uiState.value.activeCharacter ?: return
        viewModelScope.launch {
            val updated = current.copy(
                voicePresetId = presetId,
                customVoicePath = null,
                customVoiceName = null,
                voicePermissionConfirmed = false,
                updatedAt = System.currentTimeMillis()
            )
            repository.saveCharacter(updated)
            _toastEvents.tryEmit("${current.name} voice set to $presetId")
        }
    }

    fun deleteCharacter(character: CharacterEntity) {
        if (character.isDefault) {
            _toastEvents.tryEmit("Default profile cannot be deleted.")
            return
        }
        viewModelScope.launch {
            repository.deleteCharacter(character.id)
            if (_activeCharacterId.value == character.id) {
                _activeCharacterId.value = StarterCharacters.DEFAULT_ID
            }
            _toastEvents.tryEmit("Deleted ${character.name}")
        }
    }

    fun resetCharacterVoice(characterId: String) {
        viewModelScope.launch {
            repository.resetCharacterVoice(characterId)
            _toastEvents.tryEmit("Voice reset to default (Alba).")
        }
    }

    fun buildExportJson(singleCharacter: CharacterEntity? = null): String {
        val list = if (singleCharacter != null) listOf(singleCharacter) else uiState.value.characters
        return CharacterTransferCodec.exportToJson(list)
    }

    fun importCharactersJson(rawJson: String) {
        viewModelScope.launch {
            repository.importCharactersFromJson(rawJson)
                .onSuccess { count ->
                    _toastEvents.tryEmit("Imported $count character${if (count == 1) "" else "s"}.")
                }
                .onFailure { err ->
                    _inlineError.value = err.message ?: "Invalid character JSON file."
                }
        }
    }

    fun sendMessage(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isEmpty()) return

        // Slash commands (/drift, /stop, /voice, /clear)
        if (prompt.startsWith("/")) {
            handleSlashCommand(prompt)
            return
        }

        if (_isStreaming.value) {
            // Allow interrupting an ongoing stream cleanly
            stopGeneration()
        }

        val wasDrifting = _isDriftActive.value
        if (wasDrifting) {
            // Pause beat timer while answering user interruption; resume after reply completes
            driftLoopJob?.cancel()
            driftLoopJob = null
        }

        viewModelScope.launch {
            _inlineError.value = null
            val char = uiState.value.activeCharacter
                ?: repository.getCharacter(StarterCharacters.DEFAULT_ID)
                ?: return@launch
            val sid = _activeSessionId.value ?: repository.createSession(char.id).also {
                _activeSessionId.value = it.id
            }.id

            repository.appendMessage(sid, role = "user", content = prompt)
            streamAssistantReply(sid, char, resumeDriftAfter = wasDrifting)
        }
    }

    private fun handleSlashCommand(raw: String) {
        val parts = raw.split(" ", limit = 2)
        val cmd = parts[0].lowercase()
        val arg = parts.getOrNull(1)?.trim().orEmpty()

        when (cmd) {
            "/drift" -> startDrift(arg.ifBlank { null })
            "/stop" -> {
                stopDrift()
                stopGeneration()
                _toastEvents.tryEmit("Stopped.")
            }
            "/voice" -> toggleAutoVoice()
            "/clear" -> {
                startNewSession()
                _toastEvents.tryEmit("Started a fresh chat.")
            }
            else -> _toastEvents.tryEmit("Unknown command: $cmd. Try /drift, /stop, /voice, or /clear.")
        }
    }

    fun startDrift(topicHint: String? = null) {
        driftTopicHint = topicHint
        _isDriftActive.value = true
        _toastEvents.tryEmit(
            if (topicHint != null) "Drift started ($topicHint). Type anytime to jump in."
            else "Drift active. Type anytime to jump in."
        )
        scheduleDriftLoop(immediate = true)
    }

    fun stopDrift() {
        driftLoopJob?.cancel()
        driftLoopJob = null
        if (_isDriftActive.value) {
            _isDriftActive.value = false
        }
    }

    private fun scheduleDriftLoop(immediate: Boolean) {
        driftLoopJob?.cancel()
        driftLoopJob = viewModelScope.launch {
            if (!immediate) {
                delay(9_500L)
            }
            while (isActive && _isDriftActive.value) {
                if (!_isStreaming.value) {
                    emitDriftBeat()
                }
                delay(9_500L)
            }
        }
    }

    private suspend fun emitDriftBeat() {
        val char = uiState.value.activeCharacter
            ?: repository.getCharacter(StarterCharacters.DEFAULT_ID)
            ?: return
        val sid = _activeSessionId.value ?: repository.createSession(char.id).also {
            _activeSessionId.value = it.id
        }.id

        val modelInstalled = downloadManager.states.value[ModelCatalog.DEFAULT_CHAT_MODEL_ID]?.status == DownloadStatus.INSTALLED
        if (modelInstalled) {
            // Use the on-device LLM to generate a fresh autonomous conversational beat
            val driftCue = buildString {
                append("Continue the conversation spontaneously with one short, engaging question or observation (under 35 words). ")
                if (!driftTopicHint.isNullOrBlank()) {
                    append("Keep it lightly connected to: ${driftTopicHint}.")
                }
            }
            val syntheticHistory = repository.getMessagesOnce(sid) + ChatMessageEntity(
                id = "drift_cue_${System.currentTimeMillis()}",
                sessionId = sid,
                role = "user",
                content = driftCue,
                createdAt = System.currentTimeMillis()
            )
            _isStreaming.value = true
            val placeholder = repository.appendMessage(sid, role = "assistant", content = "")
            _streamingMessageId.value = placeholder.id
            val buffer = StringBuilder()
            try {
                chatEngine.streamReply(
                    character = char,
                    history = syntheticHistory,
                    settings = settingsFlow.value
                ).collect { chunk ->
                    buffer.append(chunk)
                    repository.updateMessage(placeholder.id, buffer.toString(), isError = false)
                }
                val finalText = buffer.toString().trim()
                if (finalText.isNotEmpty() && settingsFlow.value.autoReadReplies) {
                    _autoSpeakEvents.tryEmit(finalText to char)
                }
            } catch (_: Exception) {
                val fallback = nextBuiltInDriftBeat(char)
                repository.updateMessage(placeholder.id, fallback, isError = false)
                if (settingsFlow.value.autoReadReplies) {
                    _autoSpeakEvents.tryEmit(fallback to char)
                }
            } finally {
                _isStreaming.value = false
                _streamingMessageId.value = null
            }
        } else {
            // Instant engaging character beat even before downloading the 697 MB GGUF
            val line = nextBuiltInDriftBeat(char)
            repository.appendMessage(sid, role = "assistant", content = line)
            if (settingsFlow.value.autoReadReplies) {
                _autoSpeakEvents.tryEmit(line to char)
            }
        }
    }

    private fun nextBuiltInDriftBeat(character: CharacterEntity): String {
        val pool = when (character.id) {
            "char_mirror" -> listOf(
                "What's one assumption in your current project that you haven't stress-tested yet?",
                "If you had to cut half the scope of what you're building today, which half actually matters?",
                "What's the smallest experiment that would prove or kill your main idea in an hour?"
            )
            "char_drift" -> listOf(
                "Quiet hour. What's still sitting at the back of your mind from today?",
                "If you didn't have to optimize anything tonight, what would you actually want to make?",
                "Sometimes the best ideas show up right after you stop forcing them. Anything drifting through?"
            )
            "char_cipher" -> listOf(
                "Which bottleneck is costing you more right now: latency, memory, or architecture complexity?",
                "Name one component you've been putting off refactoring—let's strip it down to basics.",
                "What's the cleanest benchmark you could run tonight to verify your build?"
            )
            "char_stage" -> listOf(
                "The rain hits the neon glass outside the safehouse. Do we check the encrypted drive first, or move before the sweep?",
                "A faint static hums on channel four—someone left a coordinate packet. Ready to open it?",
                "The scene's yours. Drop a line whenever you want to steer the next turn."
            )
            else -> listOf(
                "Quick check-in: what are you working on right now, or want to bounce around?",
                "Curious—what's one thing you'd like to get unstuck on in the next ten minutes?",
                "Jump in anytime with a thought, question, or idea and I'll pick it up from there."
            )
        }
        val line = pool[driftBeatIndex % pool.size]
        driftBeatIndex++
        return if (!driftTopicHint.isNullOrBlank() && driftBeatIndex == 1) {
            "On ${driftTopicHint}: $line"
        } else {
            line
        }
    }

    fun editUserMessageAndResend(message: ChatMessageEntity, newContent: String) {
        val clean = newContent.trim()
        if (clean.isEmpty()) return
        stopGeneration()
        viewModelScope.launch {
            val sid = _activeSessionId.value ?: return@launch
            val char = uiState.value.activeCharacter ?: return@launch
            repository.editUserMessageAndTrim(sid, message, clean)
            streamAssistantReply(sid, char, resumeDriftAfter = _isDriftActive.value)
        }
    }

    fun regenerateLastReply() {
        stopGeneration()
        viewModelScope.launch {
            val sid = _activeSessionId.value ?: return@launch
            val char = uiState.value.activeCharacter ?: return@launch
            val history = repository.getMessagesOnce(sid)
            val last = history.lastOrNull() ?: return@launch
            if (last.role == "assistant") {
                repository.deleteMessage(last.id)
            }
            streamAssistantReply(sid, char, resumeDriftAfter = _isDriftActive.value)
        }
    }

    fun stopGeneration() {
        chatEngine.stop()
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isStreaming.value = false
        _streamingMessageId.value = null
    }

    private fun streamAssistantReply(
        sessionId: String,
        character: CharacterEntity,
        resumeDriftAfter: Boolean = false
    ) {
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isStreaming.value = true
            _inlineError.value = null
            val placeholder = repository.appendMessage(sessionId, role = "assistant", content = "")
            _streamingMessageId.value = placeholder.id

            val buffer = StringBuilder()
            try {
                val history = repository.getMessagesOnce(sessionId)
                    .filter { it.id != placeholder.id }

                chatEngine.streamReply(
                    character = character,
                    history = history,
                    settings = settingsFlow.value
                ).collect { chunk ->
                    buffer.append(chunk)
                    repository.updateMessage(placeholder.id, buffer.toString(), isError = false)
                }

                val finalText = buffer.toString().trim()
                if (finalText.isEmpty()) {
                    repository.updateMessage(
                        placeholder.id,
                        "No response tokens were generated.",
                        isError = true
                    )
                } else if (settingsFlow.value.autoReadReplies) {
                    _autoSpeakEvents.tryEmit(finalText to character)
                }
            } catch (_: CancellationException) {
                if (buffer.isEmpty()) {
                    repository.deleteMessage(placeholder.id)
                }
            } catch (e: ModelNotReadyException) {
                if (e.requiresDownload) {
                    _requiresModelBanner.value = true
                }
                repository.updateMessage(placeholder.id, e.message, isError = true)
                _inlineError.value = e.message
            } catch (e: Exception) {
                val msg = e.message ?: "Generation failed."
                repository.updateMessage(placeholder.id, msg, isError = true)
                _inlineError.value = msg
            } finally {
                _isStreaming.value = false
                _streamingMessageId.value = null
                if (resumeDriftAfter && _isDriftActive.value) {
                    scheduleDriftLoop(immediate = false)
                }
            }
        }
    }

    fun primaryModelFileName(modelId: String): String =
        downloadManager.getPrimaryArtifactFileName(modelId) ?: "$modelId.bin"

    fun startOrResumeModelDownload(modelId: String) {
        if (!isOnlineFlow.value) {
            _inlineError.value = "You are offline. Connect to the internet to download models."
            return
        }
        downloadManager.startOrResume(modelId)
    }

    fun pauseModelDownload(modelId: String) = downloadManager.pause(modelId)

    fun retryModelDownload(modelId: String) {
        if (!isOnlineFlow.value) {
            _inlineError.value = "You are offline. Connect to the internet to retry download."
            return
        }
        downloadManager.retry(modelId)
    }

    fun deleteModel(modelId: String) {
        stopGeneration()
        downloadManager.delete(modelId)
        _toastEvents.tryEmit("Model removed from device storage.")
    }

    fun exportModelToStream(modelId: String, outputStream: OutputStream, deleteAfterExport: Boolean) {
        viewModelScope.launch {
            if (deleteAfterExport) stopGeneration()
            downloadManager.exportPrimaryArtifact(modelId, outputStream, deleteAfterExport)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (deleteAfterExport) "Model moved out of app storage." else "Model exported."
                    )
                }
                .onFailure { err ->
                    _inlineError.value = err.message ?: "Failed to export model."
                }
        }
    }

    fun importModelFromStream(modelId: String, inputStream: InputStream) {
        viewModelScope.launch {
            downloadManager.importPrimaryArtifact(modelId, inputStream)
                .onSuccess {
                    _toastEvents.tryEmit("Model verified (SHA-256) and installed.")
                }
                .onFailure { err ->
                    _inlineError.value = err.message ?: "Failed to import model."
                }
        }
    }

    fun toggleAutoVoice() {
        val next = !settingsFlow.value.autoReadReplies
        viewModelScope.launch {
            settingsRepository.setAutoReadReplies(next)
            _toastEvents.tryEmit(if (next) "Auto-voice enabled" else "Auto-voice muted")
        }
    }

    fun setShowVisualizer(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowVisualizer(enabled) }
    fun setAutoReadReplies(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoReadReplies(enabled) }
    fun setActiveVoiceModelId(modelId: String) = viewModelScope.launch {
        settingsRepository.setActiveVoiceModelId(modelId)
        val label = ModelCatalog.findById(modelId)?.shortLabel ?: modelId
        _toastEvents.tryEmit("Active audio weights: Pocket TTS $label")
    }
    fun setActiveSoundbed(bed: AmbientSoundbed) = viewModelScope.launch {
        settingsRepository.setActiveSoundbedId(bed.id)
    }
    fun setNoRepackRamSaver(enabled: Boolean) = viewModelScope.launch { settingsRepository.setNoRepackRamSaver(enabled) }
    fun setCpuThreads(threads: Int) = viewModelScope.launch { settingsRepository.setCpuThreads(threads) }
    fun setContextLength(ctx: Int) = viewModelScope.launch { settingsRepository.setContextLength(ctx) }
    fun setMaxTokens(tokens: Int) = viewModelScope.launch { settingsRepository.setMaxTokens(tokens) }

    private data class CoreData(
        val characters: List<CharacterEntity>,
        val activeCharacter: CharacterEntity?,
        val sessions: List<ChatSessionEntity>,
        val activeSessionId: String?,
        val messages: List<ChatMessageEntity>
    )

    private data class RuntimeData(
        val searchQuery: String,
        val isStreaming: Boolean,
        val streamingMessageId: String?,
        val inlineError: String?,
        val requiresModelBanner: Boolean,
        val isDriftActive: Boolean
    )

    class Factory(
        private val repository: NullwaveRepository,
        private val settingsRepository: SettingsRepository,
        private val downloadManager: ModelDownloadManager,
        private val chatEngine: ChatInferenceEngine,
        private val isOnlineFlow: StateFlow<Boolean>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository,
                settingsRepository = settingsRepository,
                downloadManager = downloadManager,
                chatEngine = chatEngine,
                isOnlineFlow = isOnlineFlow
            ) as T
        }
    }
}
