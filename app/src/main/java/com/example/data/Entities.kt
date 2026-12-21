package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "book_timers")
data class BookTimerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookName: String,
    val durationMinutes: Int,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "reading_sessions",
    indices = [Index(value = ["localDateKey"])],
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val localDateKey: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val totalReadMs: Long,
    val completedCount: Int,
    val totalCount: Int,
)

@Entity(
    tableName = "session_items",
    foreignKeys = [
        ForeignKey(
            entity = ReadingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class SessionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val bookName: String,
    val plannedMinutes: Int,
    val actualReadMs: Long,
    val extensionsUsed: Int,
    val completed: Boolean,
    val sortOrder: Int,
)

@Entity(tableName = "active_session_state")
data class ActiveSessionEntity(
    @PrimaryKey val id: Int = 1,
    val phase: String,
    val sessionStartedWallMs: Long,
    val currentIndex: Int,
    val stopwatchAccumulatedMs: Long,
    val currentRemainingMs: Long,
    val activeTimerEndWallMs: Long,
    val entriesJson: String,
    val savedAtWallMs: Long,
    val ringingGraceSeconds: Int,
    val pendingAlarmGraceRemainingMs: Long = 0L,
)
