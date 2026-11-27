package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object MessageRole {
    const val USER = "USER"
    const val ASSISTANT = "ASSISTANT"
}

object ActionStatus {
    const val NONE = "NONE"
    const val PENDING_CONFIRMATION = "PENDING_CONFIRMATION"
    const val EXECUTED = "EXECUTED"
    const val CANCELLED = "CANCELLED"
    const val FAILED = "FAILED"
}

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val imageUriString: String? = null,
    val actionType: String? = null,
    val actionTitle: String? = null,
    val actionTarget: String? = null,
    val actionPayload: String? = null,
    val actionStatus: String = ActionStatus.NONE,
    val isError: Boolean = false
)

enum class MemoryCategory(val labelTr: String) {
    PREFERENCE("Tercih"),
    FACT("Bilgi"),
    TASK("Görev"),
    HABIT("Alışkanlık");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FACT
        }
    }
}

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = MemoryCategory.FACT.name,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
