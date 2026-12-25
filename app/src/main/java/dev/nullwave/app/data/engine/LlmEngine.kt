package dev.nullwave.app.data.engine

import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.prefs.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class ModelNotReadyException(
    val requiresDownload: Boolean,
    override val message: String
) : Exception(message)

interface ChatInferenceEngine {
    fun streamReply(
        character: CharacterEntity,
        history: List<ChatMessageEntity>,
        settings: AppSettings
    ): Flow<String>

    fun stop()
}

object PromptFormatter {
    /**
     * ChatML format used by LiquidAI LFM2.5-1.2B-Instruct.
     * Keeps history bounded to the most recent turns so 1.2B stays crisp and fast on mobile RAM.
     */
    fun buildLfm25Prompt(
        character: CharacterEntity,
        history: List<ChatMessageEntity>,
        maxHistoryMessages: Int = 12
    ): String {
        val sb = StringBuilder()
        sb.append("<|im_start|>system\n")
        sb.append(character.systemPrompt.trim())
        sb.append("<|im_end|>\n")

        val trimmed = history
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(maxHistoryMessages)

        for (msg in trimmed) {
            val role = if (msg.role == "assistant") "assistant" else "user"
            sb.append("<|im_start|>").append(role).append("\n")
            sb.append(msg.content.trim()).append("<|im_end|>\n")
        }
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }
}

class LocalLlamaChatEngine(
    private val downloadManager: ModelDownloadManager,
    private val bridge: LlamaNativeBridge = LlamaNativeBridge()
) : ChatInferenceEngine {

    override fun streamReply(
        character: CharacterEntity,
        history: List<ChatMessageEntity>,
        settings: AppSettings
    ): Flow<String> = callbackFlow {
        val modelFile = downloadManager.getPrimaryArtifactFile(ModelCatalog.DEFAULT_CHAT_MODEL_ID)
        if (modelFile == null || !modelFile.exists()) {
            close(
                ModelNotReadyException(
                    requiresDownload = true,
                    message = "Default model (LFM2.5-1.2B-Instruct) is not downloaded yet. Open Settings -> Advanced -> Models to download it."
                )
            )
            return@callbackFlow
        }

        if (!bridge.isNativeAvailable) {
            close(
                ModelNotReadyException(
                    requiresDownload = false,
                    message = "Native ARM64 inference library (libnullwave_llama.so) is not bundled in this build. Use the GitHub Actions ARM64 NDK build to run on-device GGUF inference."
                )
            )
            return@callbackFlow
        }

        val worker = launch(Dispatchers.IO) {
            val loaded = bridge.loadModel(
                path = modelFile.absolutePath,
                contextLength = settings.contextLength,
                threads = settings.cpuThreads,
                noRepack = settings.noRepackRamSaver
            )
            if (!loaded) {
                close(
                    ModelNotReadyException(
                        requiresDownload = false,
                        message = "Could not load GGUF model into memory. Try lowering Context Length in Advanced Settings."
                    )
                )
                return@launch
            }

            val prompt = PromptFormatter.buildLfm25Prompt(character, history)
            val result = bridge.generate(
                prompt = prompt,
                temperature = character.temperature,
                topP = character.topP,
                repeatPenalty = character.repeatPenalty,
                maxTokens = settings.maxTokens
            ) { token ->
                trySend(token)
            }

            if (result < 0) {
                close(IllegalStateException("Native inference exited with code $result."))
            } else {
                close()
            }
        }

        awaitClose {
            bridge.abort()
            worker.cancel()
        }
    }.flowOn(Dispatchers.IO)

    override fun stop() {
        bridge.abort()
    }
}
