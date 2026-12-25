package dev.nullwave.app

import dev.nullwave.app.data.db.CharacterDao
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatDao
import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.model.PocketVoicePresets
import dev.nullwave.app.data.model.StarterCharacters
import dev.nullwave.app.data.repo.NullwaveRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NullwaveRepositoryTest {

    @Test
    fun `saveCharacter strips custom voice path when permission is not confirmed`() = runTest {
        val charDao = mockk<CharacterDao>(relaxed = true)
        val chatDao = mockk<ChatDao>(relaxed = true)
        val repo = NullwaveRepository(charDao, chatDao)

        val captured = slot<CharacterEntity>()
        coEvery { charDao.upsert(capture(captured)) } returns Unit

        val unconfirmed = StarterCharacters.buildDefaults().first().copy(
            customVoicePath = "/tmp/sample.wav",
            customVoiceName = "sample.wav",
            voicePermissionConfirmed = false
        )

        repo.saveCharacter(unconfirmed)

        assertNull(captured.captured.customVoicePath)
        assertNull(captured.captured.customVoiceName)
        assertFalse(captured.captured.voicePermissionConfirmed)
    }

    @Test
    fun `resetCharacterVoice restores default alba preset and clears custom sample`() = runTest {
        val charDao = mockk<CharacterDao>(relaxed = true)
        val chatDao = mockk<ChatDao>(relaxed = true)
        val repo = NullwaveRepository(charDao, chatDao)

        val existing = StarterCharacters.buildDefaults()[1].copy(
            voicePresetId = "javert",
            customVoicePath = "/tmp/custom.wav",
            customVoiceName = "custom.wav",
            voicePermissionConfirmed = true
        )
        coEvery { charDao.getById(existing.id) } returns existing

        val updated = repo.resetCharacterVoice(existing.id)

        assertEquals(PocketVoicePresets.DEFAULT_VOICE_ID, updated?.voicePresetId)
        assertNull(updated?.customVoicePath)
        assertFalse(updated?.voicePermissionConfirmed ?: true)
        coVerify { charDao.upsert(match { it.voicePresetId == "alba" && it.customVoicePath == null }) }
    }

    @Test
    fun `editUserMessageAndTrim updates prompt and deletes subsequent messages`() = runTest {
        val charDao = mockk<CharacterDao>(relaxed = true)
        val chatDao = mockk<ChatDao>(relaxed = true)
        val repo = NullwaveRepository(charDao, chatDao)

        val msg = ChatMessageEntity("m1", "s1", "user", "Old question", 500L)
        repo.editUserMessageAndTrim("s1", msg, "New question")

        coVerify { chatDao.updateMessageContent("m1", "New question", false) }
        coVerify { chatDao.deleteMessagesAfter("s1", 500L) }
    }

    @Test
    fun `setSessionPinned delegates to chatDao`() = runTest {
        val charDao = mockk<CharacterDao>(relaxed = true)
        val chatDao = mockk<ChatDao>(relaxed = true)
        val repo = NullwaveRepository(charDao, chatDao)

        repo.setSessionPinned("s1", true)

        coVerify { chatDao.setSessionPinned("s1", true) }
    }

    @Test
    fun `observeSessions routes blank query to observeSessions and non-blank to searchSessions`() {
        val charDao = mockk<CharacterDao>(relaxed = true)
        val chatDao = mockk<ChatDao>(relaxed = true)
        every { chatDao.observeSessions() } returns flowOf(emptyList())
        every { chatDao.searchSessions("gravity") } returns flowOf(emptyList())

        val repo = NullwaveRepository(charDao, chatDao)
        repo.observeSessions("   ")
        repo.observeSessions("  gravity ")

        verify { chatDao.observeSessions() }
        verify { chatDao.searchSessions("gravity") }
    }
}
