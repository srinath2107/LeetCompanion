package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- ROOM ENTITIES ---

@Entity(tableName = "user_sessions")
data class UserSession(
    @PrimaryKey val id: Int = 1,
    val username: String,
    val timezone: String = "Asia/Kolkata",
    val capabilityTier: String = "INTERMEDIATE", // BEGINNER, INTERMEDIATE, ADVANCED
    val notificationWindow: String = "EVENING", // MORNING, NOON, EVENING, NIGHT
    val fcmToken: String = "",
    val globalRanking: Int = 0,
    val totalSolved: Int = 0,
    val isLoggedIn: Boolean = false,
    val isNotificationEnabled: Boolean = true
)

@Entity(tableName = "challenge_logs")
data class ChallengeLog(
    @PrimaryKey val titleSlug: String,
    val title: String,
    val difficulty: String,
    val dateCompleted: String, // yyyy-MM-dd
    val timestamp: Long = System.currentTimeMillis()
)

// --- DAOS ---

@Dao
interface UserSessionDao {
    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    fun getActiveSessionFlow(): Flow<UserSession?>

    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    suspend fun getActiveSession(): UserSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: UserSession)

    @Query("UPDATE user_sessions SET isLoggedIn = :loggedIn WHERE id = 1")
    suspend fun updateLoginState(loggedIn: Boolean)

    @Query("UPDATE user_sessions SET capabilityTier = :tier, notificationWindow = :window, timezone = :timezone WHERE id = 1")
    suspend fun updatePreferences(tier: String, window: String, timezone: String)

    @Query("UPDATE user_sessions SET globalRanking = :ranking, totalSolved = :solved WHERE id = 1")
    suspend fun updateRankingAndSolved(ranking: Int, solved: Int)

    @Query("DELETE FROM user_sessions")
    suspend fun clearSession()
}

@Dao
interface ChallengeLogDao {
    @Query("SELECT * FROM challenge_logs ORDER BY timestamp DESC")
    fun getAllLogsFlow(): Flow<List<ChallengeLog>>

    @Query("SELECT * FROM challenge_logs WHERE titleSlug = :titleSlug LIMIT 1")
    suspend fun getLogBySlug(titleSlug: String): ChallengeLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ChallengeLog)

    @Query("DELETE FROM challenge_logs WHERE titleSlug = :titleSlug")
    suspend fun deleteLogBySlug(titleSlug: String)

    @Query("DELETE FROM challenge_logs")
    suspend fun clearLogs()
}

// --- DATABASE ---

@Database(entities = [UserSession::class, ChallengeLog::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userSessionDao(): UserSessionDao
    abstract fun challengeLogDao(): ChallengeLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "leet_companion_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
