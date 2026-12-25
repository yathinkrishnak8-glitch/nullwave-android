package dev.nullwave.app.data.repo

import dev.nullwave.app.data.db.CharacterDao
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatDao
import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.db.ChatSessionEntity
import dev.nullwave.app.data.model.CharacterTransferCodec
import dev.nullwave.app.data.model.PocketVoicePresets
import dev.nullwave.app.data.model.StarterCharacters
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class NullwaveRepository(
    private val characterDao: CharacterDao,
    private val chatDao: ChatDao
) {
    fun observeCharacters(): Flow<List<CharacterEntity>> = characterDao.observeAll()

    fun observeSessions(query: String): Flow<List<ChatSessionEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            chatDao.observeSessions()
        } else {
            chatDao.searchSessions(trimmed)
        }
    }

    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    suspend fun ensureSeeded() {
        if (characterDao.count() == 0) {
            characterDao.insertAllIgnore(StarterCharacters.buildDefaults())
        }
    }

    suspend fun getCharacter(id: String): CharacterEntity? = characterDao.getById(id)

    suspend fun saveCharacter(character: CharacterEntity) {
        val validated = character.copy(
            name = character.name.trim().ifEmpty { "Untitled" }.take(40),
            tagline = character.tagline.trim().take(80),
            systemPrompt = character.systemPrompt.trim().take(2000),
            avatarInitials = character.avatarInitials.trim().take(2).uppercase()
                .ifEmpty { character.name.trim().take(2).uppercase().ifEmpty { "NW" } },
            customVoicePath = if (character.voicePermissionConfirmed) character.customVoicePath else null,
            customVoiceName = if (character.voicePermissionConfirmed) character.customVoiceName else null,
            updatedAt = System.currentTimeMillis()
        )
        characterDao.upsert(validated)
    }

    suspend fun deleteCharacter(id: String) {
        characterDao.deleteNonDefault(id)
    }

    suspend fun resetCharacterVoice(characterId: String): CharacterEntity? {
        val existing = characterDao.getById(characterId) ?: return null
        val updated = existing.copy(
            voicePresetId = PocketVoicePresets.DEFAULT_VOICE_ID,
            customVoicePath = null,
            customVoiceName = null,
            voicePermissionConfirmed = false,
            updatedAt = System.currentTimeMillis()
        )
        characterDao.upsert(updated)
        return updated
    }

    suspend fun importCharactersFromJson(rawJson: String): Result<Int> {
        val parsed = CharacterTransferCodec.importFromJson(rawJson)
        return parsed.map { imported ->
            imported.forEach { characterDao.upsert(it) }
            imported.size
        }
    }

    suspend fun createSession(characterId: String, title: String = "New Chat"): ChatSessionEntity {
        val now = System.currentTimeMillis()
        val session = ChatSessionEntity(
            id = "sess_${UUID.randomUUID().toString().take(8)}",
            title = title,
            characterId = characterId,
            isPinned = false,
            createdAt = now,
            updatedAt = now
        )
        chatDao.upsertSession(session)
        return session
    }

    suspend fun getSession(sessionId: String): ChatSessionEntity? = chatDao.getSession(sessionId)

    suspend fun updateSessionCharacter(sessionId: String, characterId: String) {
        chatDao.updateSessionCharacter(sessionId, characterId, System.currentTimeMillis())
    }

    suspend fun setSessionPinned(sessionId: String, pinned: Boolean) {
        chatDao.setSessionPinned(sessionId, pinned)
    }

    suspend fun renameSession(sessionId: String, title: String) {
        val clean = title.trim().ifEmpty { "Untitled Chat" }.take(60)
        chatDao.updateSessionTitle(sessionId, clean, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: String) {
        chatDao.deleteSession(sessionId)
    }

    suspend fun appendMessage(
        sessionId: String,
        role: String,
        content: String,
        isError: Boolean = false
    ): ChatMessageEntity {
        val now = System.currentTimeMillis()
        val message = ChatMessageEntity(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            sessionId = sessionId,
            role = role,
            content = content,
            createdAt = now,
            isError = isError
        )
        chatDao.upsertMessage(message)

        val session = chatDao.getSession(sessionId)
        if (session != null) {
            val nextTitle = if (session.title == "New Chat" && role == "user" && content.isNotBlank()) {
                content.trim().lineSequence().first().take(42)
            } else {
                session.title
            }
            chatDao.updateSessionTitle(sessionId, nextTitle, now)
        }
        return message
    }

    suspend fun updateMessage(messageId: String, content: String, isError: Boolean = false) {
        chatDao.updateMessageContent(messageId, content, isError)
    }

    suspend fun deleteMessage(messageId: String) {
        chatDao.deleteMessage(messageId)
    }

    suspend fun getMessagesOnce(sessionId: String): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(sessionId)

    suspend fun editUserMessageAndTrim(sessionId: String, message: ChatMessageEntity, newContent: String) {
        val clean = newContent.trim()
        if (clean.isEmpty()) return
        chatDao.updateMessageContent(message.id, clean, false)
        chatDao.deleteMessagesAfter(sessionId, message.createdAt)
    }
}
