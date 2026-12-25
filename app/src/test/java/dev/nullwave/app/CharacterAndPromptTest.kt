package dev.nullwave.app

import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.engine.PromptFormatter
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.CharacterTransferCodec
import dev.nullwave.app.data.model.StarterCharacters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterAndPromptTest {

    @Test
    fun `starter characters contain default Blank plus exactly 4 tuned profiles`() {
        val defaults = StarterCharacters.buildDefaults(now = 1000L)
        assertEquals(5, defaults.size)
        assertEquals(1, defaults.count { it.isDefault })
        assertEquals("Blank", defaults.first { it.isDefault }.name)
        assertEquals(listOf("Blank", "Mirror", "Drift", "Cipher", "Stage"), defaults.map { it.name })
    }

    @Test
    fun `character export and import round trip preserves fields and strips private local paths`() {
        val original = StarterCharacters.buildDefaults(now = 1000L).first().copy(
            avatarImagePath = "/data/user/0/dev.nullwave.app/files/avatars/pic.jpg",
            customVoicePath = "/data/user/0/dev.nullwave.app/files/voices/private.wav",
            voicePermissionConfirmed = true
        )

        val exported = CharacterTransferCodec.exportToJson(listOf(original))
        val importedResult = CharacterTransferCodec.importFromJson(exported, now = 2000L)

        assertTrue(importedResult.isSuccess)
        val imported = importedResult.getOrThrow().single()
        assertEquals(original.name, imported.name)
        assertEquals(original.systemPrompt, imported.systemPrompt)
        assertEquals(original.voicePresetId, imported.voicePresetId)
        assertNull(imported.avatarImagePath)
        assertNull(imported.customVoicePath)
        assertFalse(imported.voicePermissionConfirmed)
        assertFalse(imported.isDefault)
    }

    @Test
    fun `ambient soundbed lookup resolves valid ids and falls back to silent`() {
        assertEquals(AmbientSoundbed.SOFT_RAIN, AmbientSoundbed.fromId("soft_rain"))
        assertEquals(AmbientSoundbed.WARM_BROWN, AmbientSoundbed.fromId("warm_brown"))
        assertEquals(AmbientSoundbed.NIGHT_HUM, AmbientSoundbed.fromId("night_hum"))
        assertEquals(AmbientSoundbed.SILENT, AmbientSoundbed.fromId("unknown_id"))
    }

    @Test
    fun `import rejects empty or invalid json cleanly`() {
        assertTrue(CharacterTransferCodec.importFromJson("").isFailure)
        assertTrue(CharacterTransferCodec.importFromJson("{not-json").isFailure)
        assertTrue(CharacterTransferCodec.importFromJson("""{"characters":[{"name":"   "}]}""").isFailure)
    }

    @Test
    fun `prompt formatter builds ChatML prompt and excludes error messages`() {
        val char = StarterCharacters.buildDefaults(now = 1000L).first()
        val history = listOf(
            ChatMessageEntity("1", "s1", "user", "Hi", 1L, isError = false),
            ChatMessageEntity("2", "s1", "assistant", "Failed to load", 2L, isError = true),
            ChatMessageEntity("3", "s1", "user", "Explain gravity briefly.", 3L, isError = false)
        )

        val prompt = PromptFormatter.buildLfm25Prompt(char, history)
        assertTrue(prompt.startsWith("<|im_start|>system\n"))
        assertFalse(prompt.contains("Failed to load"))
        assertTrue(prompt.contains("<|im_start|>user\nExplain gravity briefly.<|im_end|>"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }
}
