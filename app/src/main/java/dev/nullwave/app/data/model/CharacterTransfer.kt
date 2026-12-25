package dev.nullwave.app.data.model

import dev.nullwave.app.data.db.CharacterEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class CharacterExportPayload(
    val schemaVersion: Int = 1,
    val app: String = "NULLWAVE",
    val characters: List<CharacterDto>
)

@Serializable
data class CharacterDto(
    val name: String,
    val tagline: String = "",
    val systemPrompt: String = "",
    val avatarInitials: String = "",
    val accentColorHex: String = "#818CF8",
    val temperature: Float = 0.45f,
    val topP: Float = 0.88f,
    val repeatPenalty: Float = 1.12f,
    val voicePresetId: String = PocketVoicePresets.DEFAULT_VOICE_ID
)

object CharacterTransferCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(characters: List<CharacterEntity>): String {
        val payload = CharacterExportPayload(
            characters = characters.map {
                CharacterDto(
                    name = it.name,
                    tagline = it.tagline,
                    systemPrompt = it.systemPrompt,
                    avatarInitials = it.avatarInitials,
                    accentColorHex = it.accentColorHex,
                    temperature = it.temperature,
                    topP = it.topP,
                    repeatPenalty = it.repeatPenalty,
                    voicePresetId = it.voicePresetId
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun importFromJson(rawJson: String, now: Long = System.currentTimeMillis()): Result<List<CharacterEntity>> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "JSON file is empty." }

            val dtos: List<CharacterDto> = if (trimmed.startsWith("[")) {
                json.decodeFromString<List<CharacterDto>>(trimmed)
            } else {
                try {
                    json.decodeFromString<CharacterExportPayload>(trimmed).characters
                } catch (_: Exception) {
                    listOf(json.decodeFromString<CharacterDto>(trimmed))
                }
            }

            require(dtos.isNotEmpty()) { "No characters found in JSON." }

            dtos.mapIndexed { idx, dto ->
                val cleanName = dto.name.trim()
                require(cleanName.isNotEmpty()) { "Character at index $idx is missing a name." }
                val initials = dto.avatarInitials.trim().take(2).uppercase()
                    .ifEmpty { cleanName.take(2).uppercase() }
                val safeHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(dto.accentColorHex)) {
                    dto.accentColorHex
                } else {
                    "#818CF8"
                }
                CharacterEntity(
                    id = "char_${UUID.randomUUID().toString().take(8)}",
                    name = cleanName.take(40),
                    tagline = dto.tagline.trim().take(80),
                    systemPrompt = dto.systemPrompt.trim().take(2000),
                    avatarInitials = initials,
                    accentColorHex = safeHex,
                    temperature = dto.temperature.coerceIn(0.05f, 1.5f),
                    topP = dto.topP.coerceIn(0.1f, 1.0f),
                    repeatPenalty = dto.repeatPenalty.coerceIn(1.0f, 1.5f),
                    voicePresetId = dto.voicePresetId.ifBlank { PocketVoicePresets.DEFAULT_VOICE_ID },
                    customVoicePath = null,
                    customVoiceName = null,
                    voicePermissionConfirmed = false,
                    isBuiltIn = false,
                    isDefault = false,
                    createdAt = now + idx,
                    updatedAt = now + idx
                )
            }
        }
    }
}
