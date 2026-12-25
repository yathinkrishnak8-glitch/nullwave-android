package dev.nullwave.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val tagline: String,
    val systemPrompt: String,
    val avatarInitials: String,
    val avatarImagePath: String? = null,
    val accentColorHex: String,
    val temperature: Float,
    val topP: Float,
    val repeatPenalty: Float,
    val voicePresetId: String,
    val customVoicePath: String?,
    val customVoiceName: String?,
    val voicePermissionConfirmed: Boolean,
    val isBuiltIn: Boolean,
    val isDefault: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_sessions",
    indices = [Index(value = ["characterId"]), Index(value = ["updatedAt"])]
)
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val characterId: String,
    val isPinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"]), Index(value = ["createdAt"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val createdAt: Long,
    val isError: Boolean = false
)
