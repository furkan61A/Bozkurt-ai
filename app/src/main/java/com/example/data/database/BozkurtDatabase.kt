package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_sessions")
data class UserSession(
    @PrimaryKey val id: Int = 1,
    val firstName: String,
    val lastName: String,
    val questionsUsed: Int = 0,
    val photosUsed: Int = 0,
    val videosUsed: Int = 0,
    val lastResetTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sender: String, // "user" or "bozkurt"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val imageBase64: String? = null, // image attachments
    val mediaType: String? = null, // "image", "video", or null for pure text
    val isGenerated: Boolean = false,
    val promptUsed: String? = null
)

@Entity(tableName = "saved_reports")
data class SavedReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val numericData: String, // e.g., "12, 45, 23, 89"
    val labels: String, // e.g., "Oca, Şub, Mar, Nis"
    val plotType: String, // "BAR", "LINE", "PIE"
    val insights: String, // deep AI insights
    val timestamp: Long = System.currentTimeMillis(),
    val isEncrypted: Boolean = true
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    fun getSessionFlow(): Flow<UserSession?>

    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    suspend fun getSession(): UserSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: UserSession)

    @Query("UPDATE user_sessions SET questionsUsed = :questions, photosUsed = :photos, videosUsed = :videos, lastResetTime = :time WHERE id = 1")
    suspend fun updateLimits(questions: Int, photos: Int, videos: Int, time: Long)

    @Query("DELETE FROM user_sessions")
    suspend fun clearSession()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessagesFlow(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM saved_reports ORDER BY timestamp DESC")
    fun getAllReportsFlow(): Flow<List<SavedReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: SavedReport)

    @Query("DELETE FROM saved_reports WHERE id = :id")
    suspend fun deleteReport(id: Int)
}

@Database(entities = [UserSession::class, ChatMessage::class, SavedReport::class], version = 1, exportSchema = false)
abstract class BozkurtDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun messageDao(): MessageDao
    abstract fun reportDao(): ReportDao

    companion object {
        @Volatile
        private var INSTANCE: BozkurtDatabase? = null

        fun getDatabase(context: android.content.Context): BozkurtDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BozkurtDatabase::class.java,
                    "bozkurt_secure_database.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
