package dev.nullwave.app.data.model

enum class ModelKind {
    CHAT_LLM,
    VOICE_TTS
}

data class ModelArtifact(
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
)

data class ModelSpec(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val versionTag: String,
    val kind: ModelKind,
    val summary: String,
    val ramEstimateMb: Int,
    val isDefault: Boolean,
    val isExperimental: Boolean,
    val artifacts: List<ModelArtifact>
) {
    val totalSizeBytes: Long
        get() = artifacts.sumOf { it.sizeBytes }

    val canDownload: Boolean
        get() = !isExperimental && artifacts.isNotEmpty()
}

object ModelCatalog {
    const val DEFAULT_CHAT_MODEL_ID = "lfm25-1.2b-instruct-q4km"
    const val DEFAULT_VOICE_MODEL_ID = "kyutai-pocket-tts-18m-en"
    const val VOICE_MODEL_100M_ID = "kyutai-pocket-tts-100m-en"

    val defaultChatModel = ModelSpec(
        id = DEFAULT_CHAT_MODEL_ID,
        displayName = "LFM2.5-1.2B-Instruct (Q4_K_M)",
        shortLabel = "LFM2.5-1.2B",
        versionTag = "hf-8ed28802",
        kind = ModelKind.CHAT_LLM,
        summary = "Official LiquidAI 1.2B hybrid model tuned for fast on-device ARM64 chat.",
        ramEstimateMb = 760,
        isDefault = true,
        isExperimental = false,
        artifacts = listOf(
            ModelArtifact(
                fileName = "LFM2.5-1.2B-Instruct-Q4_K_M.gguf",
                url = "https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF/resolve/8ed288026e23958ad9dfa92d53ed773a8eee7125/LFM2.5-1.2B-Instruct-Q4_K_M.gguf",
                sizeBytes = 730_895_168L,
                sha256 = "b1b3de114215d9507409a662a501a631095a479a419584e8a2ded6304b19b4f5"
            )
        )
    )

    val defaultVoiceModel = ModelSpec(
        id = DEFAULT_VOICE_MODEL_ID,
        displayName = "Pocket TTS 18M (Fast · int8)",
        shortLabel = "18M",
        versionTag = "v4.0.1 / 2026-10",
        kind = ModelKind.VOICE_TTS,
        summary = "Lightweight 18M English neural TTS (~190 MB RAM, 10.7x real-time).",
        ramEstimateMb = 190,
        isDefault = true,
        isExperimental = false,
        artifacts = listOf(
            ModelArtifact(
                fileName = "pocket_tts_english_18m_2026-10.safetensors",
                url = "https://huggingface.co/kyutai/pocket-tts-without-voice-cloning/resolve/a7056f505a4a8ca72d8b5fb1440071d6f1a35739/languages/english_18m_2026-10/model.safetensors",
                sizeBytes = 111_728_528L,
                sha256 = "599329dcea2f2a8d17b575e1c6e11b78822453c9073040d55c26faadf4883188"
            ),
            ModelArtifact(
                fileName = "pocket_tts_english_18m_tokenizer.model",
                url = "https://huggingface.co/kyutai/pocket-tts-without-voice-cloning/resolve/a7056f505a4a8ca72d8b5fb1440071d6f1a35739/languages/english_18m_2026-10/tokenizer.model",
                sizeBytes = 59_339L,
                sha256 = "d461765ae179566678c93091c5fa6f2984c31bbe990bf1aa62d92c64d91bc3f6"
            )
        )
    )

    val highCapacityVoiceModel = ModelSpec(
        id = VOICE_MODEL_100M_ID,
        displayName = "Pocket TTS 100M (Studio · int8)",
        shortLabel = "100M",
        versionTag = "tts_b6369a24",
        kind = ModelKind.VOICE_TTS,
        summary = "Richer 100M prosody & expressiveness (~419 MB RAM, 2.2x real-time).",
        ramEstimateMb = 419,
        isDefault = false,
        isExperimental = false,
        artifacts = listOf(
            ModelArtifact(
                fileName = "tts_b6369a24.safetensors",
                url = "https://huggingface.co/kyutai/pocket-tts-without-voice-cloning/resolve/a7056f505a4a8ca72d8b5fb1440071d6f1a35739/tts_b6369a24.safetensors",
                sizeBytes = 235_738_732L,
                sha256 = "58aa704a88faad35f22c34ea1cb55c4c5629de8b8e035c6e4936e2673dc07617"
            ),
            ModelArtifact(
                fileName = "pocket_tts_100m_tokenizer.model",
                url = "https://huggingface.co/kyutai/pocket-tts-without-voice-cloning/resolve/a7056f505a4a8ca72d8b5fb1440071d6f1a35739/languages/english_18m_2026-10/tokenizer.model",
                sizeBytes = 59_339L,
                sha256 = "d461765ae179566678c93091c5fa6f2984c31bbe990bf1aa62d92c64d91bc3f6"
            )
        )
    )

    val downloadableVoiceModels: List<ModelSpec> = listOf(
        defaultVoiceModel,
        highCapacityVoiceModel
    )

    val experimentalModels: List<ModelSpec> = listOf(
        ModelSpec(
            id = "qwen25-1.5b-instruct-q4km",
            displayName = "Qwen2.5-1.5B-Instruct (Q4_K_M)",
            shortLabel = "Qwen2.5-1.5B",
            versionTag = "Experimental",
            kind = ModelKind.CHAT_LLM,
            summary = "Larger 1.5B chat model. Download disabled in this release.",
            ramEstimateMb = 1180,
            isDefault = false,
            isExperimental = true,
            artifacts = emptyList()
        ),
        ModelSpec(
            id = "smollm2-1.7b-instruct-q4km",
            displayName = "SmolLM2-1.7B-Instruct (Q4_K_M)",
            shortLabel = "SmolLM2-1.7B",
            versionTag = "Experimental",
            kind = ModelKind.CHAT_LLM,
            summary = "1.7B compact model. Download disabled in this release.",
            ramEstimateMb = 1280,
            isDefault = false,
            isExperimental = true,
            artifacts = emptyList()
        )
    )

    val allModels: List<ModelSpec> = listOf(
        defaultChatModel,
        defaultVoiceModel,
        highCapacityVoiceModel
    ) + experimentalModels

    fun findById(id: String): ModelSpec? = allModels.firstOrNull { it.id == id }
}

object PocketVoicePresets {
    const val DEFAULT_VOICE_ID = "alba"

    val presets: List<Pair<String, String>> = listOf(
        "alba" to "Alba (Neutral Clear)",
        "marius" to "Marius (Low Warm)",
        "javert" to "Javert (Crisp Baritone)",
        "jean" to "Jean (Steady Narrative)",
        "fantine" to "Fantine (Soft Calm)",
        "cosette" to "Cosette (Bright Light)",
        "eponine" to "Eponine (Dry Direct)",
        "azelma" to "Azelma (Measured Even)"
    )

    fun labelFor(voiceId: String): String =
        presets.firstOrNull { it.first == voiceId }?.second ?: "Alba (Neutral Clear)"
}

enum class AmbientSoundbed(val id: String, val label: String, val subtitle: String) {
    SILENT("silent", "Silent", "Pure voice only"),
    SOFT_RAIN("soft_rain", "Soft Rain", "Procedural 0 MB rainfall"),
    WARM_BROWN("warm_brown", "Warm Brown", "Deep low-pass focus hum"),
    NIGHT_HUM("night_hum", "Night Hum", "Subtle late-night drone");

    companion object {
        fun fromId(id: String): AmbientSoundbed = entries.firstOrNull { it.id == id } ?: SILENT
    }
}
