package com.example.data

const val MAX_EXTENSIONS_PER_TIMER = 2
const val DEFAULT_AUTO_ADVANCE_SECONDS = 60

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

enum class TaskTimerPhase {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED,
}

enum class ThemeMode(val labelBn: String) {
    LIGHT("লাইট (ডিফল্ট)"),
    DARK("ডার্ক"),
    SYSTEM("সিস্টেম"),
}

enum class FontScaleOption(val labelBn: String, val multiplier: Float) {
    SMALL("ছোট", 0.9f),
    MEDIUM("মাঝারি", 1.0f),
    LARGE("বড়", 1.15f),
}

enum class SadhanaCategory(val labelBn: String) {
    MEDITATION("ধ্যান"),
    ASANA("আসন"),
    PRANAYAMA("প্রাণায়াম"),
    MANTRA("মন্ত্র"),
    PUJA("পূজা"),
}

enum class MalaType(
    val beadsPerMala: Int,
    val labelBn: String,
    val descriptionBn: String,
) {
    MALA_108(
        beadsPerMala = 108,
        labelBn = "ছোটো মালা",
        descriptionBn = "108 বার = 1 ছোটো মালা",
    ),
    MALA_1008(
        beadsPerMala = 1008,
        labelBn = "বড় মালা",
        descriptionBn = "1008 বার = 1 বড় মালা",
    );

    companion object {
        fun fromBeads(beads: Int): MalaType =
            if (beads == MALA_1008.beadsPerMala) MALA_1008 else MALA_108
    }
}

data class BookTimer(
    val id: Long = 0L,
    val bookName: String,
    val durationMinutes: Int,
    val author: String = "",
    val totalPages: Int = 0,
    val readPages: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = if (totalPages > 0) (readPages.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f) else 0f
}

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
    val ringingGraceEndWallMs: Long = 0L,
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

data class SadhanaTask(
    val id: Long = 0L,
    val name: String,
    val category: SadhanaCategory,
    val durationMinutes: Int = 15,
    val timerEnabled: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 6,
    val reminderMinute: Int = 0,
    val mantraName: String = "",
    val malaType: MalaType = MalaType.MALA_108,
    val malaCount: Int = 1,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val totalJapaTarget: Int
        get() = if (category == SadhanaCategory.MANTRA) malaType.beadsPerMala * malaCount.coerceAtLeast(1) else 0

    val japaFormulaText: String
        get() = "${malaType.beadsPerMala} × ${malaCount.coerceAtLeast(1)} = $totalJapaTarget বার"
}

data class TaskCompletion(
    val id: Long = 0L,
    val taskId: Long,
    val taskName: String,
    val category: SadhanaCategory,
    val localDateKey: String,
    val completedAtMs: Long,
    val durationMs: Long,
    val japaCount: Int = 0,
    val malaType: MalaType = MalaType.MALA_108,
    val malaCount: Int = 0,
)

data class ActiveTaskSnapshot(
    val taskId: Long = 0L,
    val taskName: String = "",
    val category: SadhanaCategory = SadhanaCategory.MEDITATION,
    val phase: TaskTimerPhase = TaskTimerPhase.IDLE,
    val durationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val endWallMs: Long = 0L,
    val endElapsedMs: Long = 0L,
    val elapsedAccumulatedMs: Long = 0L,
    val runningSinceElapsedMs: Long = 0L,
    val startedAtWallMs: Long = 0L,
    val mantraName: String = "",
    val malaType: MalaType = MalaType.MALA_108,
    val targetMalaCount: Int = 1,
    val completedMalas: Int = 0,
    val lastNotice: String? = null,
) {
    val isActiveOrPaused: Boolean
        get() = phase == TaskTimerPhase.RUNNING || phase == TaskTimerPhase.PAUSED

    val completedJapaCount: Int
        get() = if (category == SadhanaCategory.MANTRA) completedMalas * malaType.beadsPerMala else 0
}

data class AppSettings(
    val alarmSoundEnabled: Boolean = true,
    val alarmToneUri: String? = null,
    val alarmToneTitle: String = "ছোট নোটিফিকেশন টোন",
    val vibrationEnabled: Boolean = true,
    val autoAdvanceEnabled: Boolean = true,
    val autoAdvanceSeconds: Int = DEFAULT_AUTO_ADVANCE_SECONDS,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val fontScale: FontScaleOption = FontScaleOption.MEDIUM,
    val taskRemindersEnabled: Boolean = true,
)
