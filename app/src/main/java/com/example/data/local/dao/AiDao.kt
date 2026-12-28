package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.data.local.entity.AiConversationEntity
import com.example.data.local.entity.AiMessageEntity
import com.example.data.local.entity.AiSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiDao {
    @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC")
    fun observeAllConversations(): Flow<List<AiConversationEntity>>

    @Query("SELECT * FROM ai_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): AiConversationEntity?

    @Upsert
    suspend fun upsertConversation(conversation: AiConversationEntity)

    @Query("DELETE FROM ai_conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("DELETE FROM ai_conversations")
    suspend fun clearAllConversations()

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessagesForConversation(conversationId: String): Flow<List<AiMessageEntity>>

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversationOnce(conversationId: String): List<AiMessageEntity>

    @Query("SELECT * FROM ai_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): AiMessageEntity?

    @Upsert
    suspend fun upsertMessage(message: AiMessageEntity)

    @Query("UPDATE ai_messages SET proposalStatus = :status WHERE id = :messageId")
    suspend fun updateProposalStatus(messageId: String, status: String)

    @Query("SELECT * FROM ai_settings WHERE id = 'default' LIMIT 1")
    fun observeSettings(): Flow<AiSettingsEntity?>

    @Query("SELECT * FROM ai_settings WHERE id = 'default' LIMIT 1")
    suspend fun getSettingsOnce(): AiSettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: AiSettingsEntity)
}
