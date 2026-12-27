package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["timestampMillis"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val author: String,
    val text: String,
    val timestampMillis: Long,
    val isConfirmation: Boolean = false,
    val backendMode: String? = null,
    val metadataJson: String? = null,
)
