package com.example.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ReadingSessionWithItems(
    @Embedded val session: ReadingSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val items: List<SessionItemEntity>,
)

@Dao
interface BookTimerDao {
    @Query("SELECT * FROM book_timers ORDER BY sortOrder ASC, id ASC")
    fun observeAllTimers(): Flow<List<BookTimerEntity>>

    @Query("SELECT * FROM book_timers ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllTimersOnce(): List<BookTimerEntity>

    @Query("SELECT * FROM book_timers WHERE id = :id LIMIT 1")
    suspend fun getTimerById(id: Long): BookTimerEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM book_timers")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(timer: BookTimerEntity): Long

    @Update
    suspend fun update(timer: BookTimerEntity)

    @Update
    suspend fun updateAll(timers: List<BookTimerEntity>)

    @Query("DELETE FROM book_timers WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SessionHistoryDao {
    @Transaction
    @Query("SELECT * FROM reading_sessions ORDER BY startedAtMs DESC")
    fun observeAllSessionsWithItems(): Flow<List<ReadingSessionWithItems>>

    @Query("SELECT COALESCE(SUM(totalReadMs), 0) FROM reading_sessions WHERE localDateKey = :dateKey")
    fun observeTotalForDate(dateKey: String): Flow<Long>

    @Insert
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Insert
    suspend fun insertItems(items: List<SessionItemEntity>)

    @Query("DELETE FROM reading_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface ActiveSessionDao {
    @Query("SELECT * FROM active_session_state WHERE id = 1 LIMIT 1")
    suspend fun getActiveSession(): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveSession(state: ActiveSessionEntity)

    @Query("DELETE FROM active_session_state")
    suspend fun clearActiveSession()
}
