package ai.cosmic.toolkit.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions", indices = [Index(value = ["updatedAt"])])
data class SessionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val folder: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "messages", indices = [Index(value = ["sessionId", "createdAt"])])
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val providerId: String?,
    val modelId: String?,
    val createdAt: Long,
    val error: Boolean = false
)
