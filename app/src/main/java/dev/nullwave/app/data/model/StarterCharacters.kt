package dev.nullwave.app.data.model

import dev.nullwave.app.data.db.CharacterEntity

/**
 * Zero-personality Default ("Blank") plus 4 tightly tuned LFM2.5-1.2B profiles.
 * Keep system prompts crisp and token-efficient so a 1.2B model stays sharp without drift.
 */
object StarterCharacters {
    const val DEFAULT_ID = "char_blank_default"

    fun buildDefaults(now: Long = System.currentTimeMillis()): List<CharacterEntity> = listOf(
        CharacterEntity(
            id = DEFAULT_ID,
            name = "Blank",
            tagline = "Default · Zero personality",
            systemPrompt = "Answer directly and clearly. Use plain language. No filler, no forced persona, no flattery.",
            avatarInitials = "BL",
            accentColorHex = "#E4E4E7",
            temperature = 0.35f,
            topP = 0.85f,
            repeatPenalty = 1.12f,
            voicePresetId = PocketVoicePresets.DEFAULT_VOICE_ID,
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            isBuiltIn = true,
            isDefault = true,
            createdAt = now,
            updatedAt = now
        ),
        CharacterEntity(
            id = "char_mirror",
            name = "Mirror",
            tagline = "Sharp sounding board",
            systemPrompt = "Act as a candid analytical sounding board. Challenge weak assumptions politely, give concrete trade-offs, and keep responses under 140 words unless asked to expand.",
            avatarInitials = "MR",
            accentColorHex = "#818CF8",
            temperature = 0.45f,
            topP = 0.88f,
            repeatPenalty = 1.15f,
            voicePresetId = "javert",
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            isBuiltIn = true,
            isDefault = false,
            createdAt = now + 1,
            updatedAt = now + 1
        ),
        CharacterEntity(
            id = "char_drift",
            name = "Drift",
            tagline = "Calm late-night voice",
            systemPrompt = "Speak in a calm, unhurried, grounded cadence suitable for voice playback. Short natural sentences. Never lecture or over-explain.",
            avatarInitials = "DR",
            accentColorHex = "#38BDF8",
            temperature = 0.65f,
            topP = 0.90f,
            repeatPenalty = 1.16f,
            voicePresetId = "fantine",
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            isBuiltIn = true,
            isDefault = false,
            createdAt = now + 2,
            updatedAt = now + 2
        ),
        CharacterEntity(
            id = "char_cipher",
            name = "Cipher",
            tagline = "Terse builder & debugger",
            systemPrompt = "Give concise, accurate technical and logical answers. Prefer structured steps and concrete numbers. Skip pleasantries.",
            avatarInitials = "CP",
            accentColorHex = "#34D399",
            temperature = 0.25f,
            topP = 0.82f,
            repeatPenalty = 1.10f,
            voicePresetId = "marius",
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            isBuiltIn = true,
            isDefault = false,
            createdAt = now + 3,
            updatedAt = now + 3
        ),
        CharacterEntity(
            id = "char_stage",
            name = "Stage",
            tagline = "Cosplay & scene canvas",
            systemPrompt = "Stay in the scene or role the user defines. Keep replies vivid, concise, and responsive to user cues without narrating the user's actions.",
            avatarInitials = "ST",
            accentColorHex = "#F472B6",
            temperature = 0.72f,
            topP = 0.92f,
            repeatPenalty = 1.16f,
            voicePresetId = "cosette",
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            isBuiltIn = true,
            isDefault = false,
            createdAt = now + 4,
            updatedAt = now + 4
        )
    )
}
