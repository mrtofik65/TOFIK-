package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

enum class MessageSender {
    USER,
    ASSISTANT
}

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sender: String, // "USER" or "ASSISTANT"
    val text: String,
    val tag: String? = null, // e.g., "AI", "COMMAND", "CALL", "TORCH", "YOUTUBE", "WHATSAPP", "TIME", "DATE", "ERROR"
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_messages ORDER BY timestamp ASC, id ASC")
    fun observeAll(): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM conversation_messages")
    suspend fun clearAll()
}

@Database(entities = [ConversationMessageEntity::class], version = 1, exportSchema = false)
abstract class TofikDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao

    companion object {
        @Volatile
        private var INSTANCE: TofikDatabase? = null

        fun getInstance(context: Context): TofikDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TofikDatabase::class.java,
                    "tofik_ai_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class ConversationRepository(private val dao: ConversationDao) {
    val messages: Flow<List<ConversationMessageEntity>> = dao.observeAll()

    suspend fun getRecentMessages(limit: Int = 12): List<ConversationMessageEntity> {
        return dao.getRecent(limit).reversed()
    }

    suspend fun addMessage(sender: MessageSender, text: String, tag: String? = null): Long {
        return dao.insert(
            ConversationMessageEntity(
                sender = sender.name,
                text = text,
                tag = tag,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMessage(id: Long) = dao.deleteById(id)

    suspend fun clearHistory() = dao.clearAll()
}
