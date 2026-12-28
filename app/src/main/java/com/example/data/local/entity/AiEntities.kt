package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AiAssistantMode(val arabicLabel: String) {
    GENERAL("أثَر AI — المساعد العام"),
    SPECIALIST("مساعد أثَر المتخصص")
}

@Entity(
    tableName = "ai_conversations",
    indices = [Index("mode"), Index("updatedAt")]
)
data class AiConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String = AiAssistantMode.SPECIALIST.name,
    val scopeType: String? = null, // HOME, WAREHOUSE, ROOM, MAINTENANCE, PROJECT, GENERAL
    val scopeId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ai_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId"), Index("createdAt")]
)
data class AiMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // USER, ASSISTANT, SYSTEM
    val content: String,
    val modelUsed: String = "",
    val hasAttachment: Boolean = false,
    val attachmentLabel: String? = null,
    val proposalJson: String? = null,
    val proposalStatus: String? = null, // PENDING, APPROVED, REJECTED
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_settings")
data class AiSettingsEntity(
    @PrimaryKey val id: String = "default",
    val aiEnabled: Boolean = true,
    val allowImageAttachments: Boolean = false,
    val allowDocumentAttachments: Boolean = false,
    val allowLocalDataContext: Boolean = true,
    val dailyUsedCount: Int = 0,
    val dailyQuotaLimit: Int = 40,
    val lastQuotaDay: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
