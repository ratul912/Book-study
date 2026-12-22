package com.example.data

const val MAX_EXTENSIONS_PER_TIMER = 2
const val DEFAULT_AUTO_ADVANCE_SECONDS = 10

enum class TimerItemStatus {
    PENDING,
    ACTIVE,
    PAUSED,
    RINGING,
    COMPLETED,
}

enum class SessionPhase {
    IDLE,
    RUNNING,
    PAUSED,
    RINGING,
    COMPLETED,
}

data class BookTimer(
    val id: Long = 0L,
    val bookName: String,
    val durationMinutes: Int,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class ActiveTimerEntry(
    val timerId: Long,
    val bookName: String,
    val baseDurationMinutes: Int,
    val totalPlannedMs: Long,
    val remainingMs: Long,
    val actualReadMs: Long = 0L,
    val extensionsUsed: Int = 0,
    val status: TimerItemStatus = TimerItemStatus.PENDING,
) {
    val canExtend: Boolean get() = extensionsUsed < MAX_EXTENSIONS_PER_TIMER
}

data class ActiveSessionSnapshot(
    val phase: SessionPhase = SessionPhase.IDLE,
    val sessionStartedWallMs: Long = 0L,
    val currentIndex: Int = 0,
    val stopwatchAccumulatedMs: Long = 0L,
    val stopwatchRunningSinceElapsedMs: Long = 0L,
    val activeTimerEndElapsedMs: Long = 0L,
    val activeTimerEndWallMs: Long = 0L,
    val ringingStartedElapsedMs: Long = 0L,
    val ringingGraceEndElapsedMs: Long = 0L,
    val ringingGraceSeconds: Int = DEFAULT_AUTO_ADVANCE_SECONDS,
    val isAlarmRinging: Boolean = false,
    val entries: List<ActiveTimerEntry> = emptyList(),
    val completedSummary: CompletedSessionSummary? = null,
    val lastCompletedAutoStartNotice: String? = null,
    val recoveredAfterReboot: Boolean = false,
) {
    val currentEntry: ActiveTimerEntry?
        get() = entries.getOrNull(currentIndex)

    val isSessionActiveOrPaused: Boolean
        get() = phase == SessionPhase.RUNNING || phase == SessionPhase.PAUSED || phase == SessionPhase.RINGING
}

data class CompletedSessionSummary(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val totalReadMs: Long,
    val completedBooksCount: Int,
    val totalBooksCount: Int,
    val items: List<SessionTimerDetail>,
)

data class SessionTimerDetail(
    val bookName: String,
    val plannedMinutes: Int,
    val actualReadMs: Long,
    val extensionsUsed: Int,
    val completed: Boolean,
)

data class SessionHistoryItem(
    val id: Long,
    val localDateKey: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val totalReadMs: Long,
    val completedCount: Int,
    val totalCount: Int,
    val items: List<SessionTimerDetail>,
)

data class DailyHistoryGroup(
    val localDateKey: String,
    val totalReadMs: Long,
    val sessions: List<SessionHistoryItem>,
)

data class AppSettings(
    val alarmSoundEnabled: Boolean = true,
    val alarmToneUri: String? = null,
    val alarmToneTitle: String = "ছোট নোটিফিকেশন টোন",
    val vibrationEnabled: Boolean = true,
    val autoAdvanceEnabled: Boolean = true,
    val autoAdvanceSeconds: Int = DEFAULT_AUTO_ADVANCE_SECONDS,
)
