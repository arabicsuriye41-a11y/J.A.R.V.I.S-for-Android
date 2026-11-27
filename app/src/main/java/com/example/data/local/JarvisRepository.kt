package com.example.data.local

import kotlinx.coroutines.flow.Flow

class JarvisRepository(
    private val dao: JarvisDao,
    private val settingsDataStore: SettingsDataStore
) {
    val settingsFlow: Flow<JarvisSettings> = settingsDataStore.settingsFlow

    fun observeConversations(query: String): Flow<List<ConversationSummary>> {
        return if (query.isBlank()) {
            dao.observeConversationSummaries()
        } else {
            dao.searchConversations(query.trim())
        }
    }

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    fun observeMemories(): Flow<List<MemoryEntity>> = dao.observeMemories()

    suspend fun getMemoriesOnce(): List<MemoryEntity> = dao.getMemoriesOnce()

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        dao.getMessagesOnce(conversationId)

    suspend fun getOrCreateActiveConversation(): Long {
        val latest = dao.getLatestConversation()
        if (latest != null) return latest.id
        return createNewConversation()
    }

    suspend fun createNewConversation(title: String = "Yeni Sohbet"): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = title,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateConversationTitleIfDefault(conversationId: Long, firstUserMessage: String) {
        val conv = dao.getConversationById(conversationId) ?: return
        val newTitle = if (conv.title == "Yeni Sohbet") {
            firstUserMessage.trim().replace("\n", " ").take(42).let {
                if (firstUserMessage.length > 42) "$it..." else it
            }.ifBlank { "Yeni Sohbet" }
        } else conv.title
        dao.updateConversationMeta(conversationId, newTitle, System.currentTimeMillis())
    }

    suspend fun touchConversation(conversationId: Long) {
        dao.touchConversation(conversationId, System.currentTimeMillis())
    }

    suspend fun insertMessage(message: MessageEntity): Long {
        val id = dao.insertMessage(message)
        dao.touchConversation(message.conversationId, message.timestamp)
        return id
    }

    suspend fun updateMessage(message: MessageEntity) = dao.updateMessage(message)

    suspend fun updateMessageActionStatus(messageId: Long, status: String, content: String) {
        dao.updateMessageActionStatus(messageId, status, content)
    }

    suspend fun deleteMessagesFromId(conversationId: Long, fromId: Long) {
        dao.deleteMessagesFromId(conversationId, fromId)
    }

    suspend fun deleteConversation(conversationId: Long) =
        dao.deleteConversationById(conversationId)

    suspend fun deleteAllConversations() = dao.deleteAllConversations()

    suspend fun addMemory(content: String, category: MemoryCategory): Long {
        val now = System.currentTimeMillis()
        return dao.insertMemory(
            MemoryEntity(
                category = category.name,
                content = content.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteMemory(memoryId: Long) = dao.deleteMemoryById(memoryId)

    suspend fun deleteAllMemories() = dao.deleteAllMemories()

    suspend fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        settingsDataStore.updateSettings(transform)
    }

    suspend fun resetApplication() {
        dao.deleteAllConversations()
        dao.deleteAllMemories()
        settingsDataStore.clearAll()
    }
}
