package com.example.data

import androidx.room.ColumnInfo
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
    @ColumnInfo(defaultValue = "") val author: String = "",
    @ColumnInfo(defaultValue = "0") val totalPages: Int = 0,
    @ColumnInfo(defaultValue = "0") val readPages: Int = 0,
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

@Entity(tableName = "sadhana_tasks")
data class SadhanaTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val durationMinutes: Int,
    val timerEnabled: Boolean,
    val reminderEnabled: Boolean,
    val reminderHour: Int,
    val reminderMinute: Int,
    val mantraName: String,
    val malaType: Int,
    val malaCount: Int,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "task_completions",
    indices = [Index(value = ["localDateKey"]), Index(value = ["taskId"])],
)
data class TaskCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val taskName: String,
    val category: String,
    val localDateKey: String,
    val completedAtMs: Long,
    val durationMs: Long,
    val japaCount: Int,
    val malaType: Int,
    val malaCount: Int,
)

@Entity(tableName = "active_task_state")
data class ActiveTaskEntity(
    @PrimaryKey val id: Int = 1,
    val taskId: Long,
    val taskName: String,
    val category: String,
    val phase: String,
    val durationMs: Long,
    val remainingMs: Long,
    val endWallMs: Long,
    val elapsedAccumulatedMs: Long,
    val startedAtWallMs: Long,
    val mantraName: String,
    val malaType: Int,
    val targetMalaCount: Int,
    val completedMalas: Int,
    val savedAtWallMs: Long,
)
