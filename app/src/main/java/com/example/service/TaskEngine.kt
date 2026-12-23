package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.example.data.ActiveTaskEntity
import com.example.data.ActiveTaskSnapshot
import com.example.data.MalaType
import com.example.data.SadhanaCategory
import com.example.data.SadhanaTask
import com.example.data.SettingsRepository
import com.example.data.TaskCompletion
import com.example.data.TaskRepository
import com.example.data.TaskTimerPhase
import com.example.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TaskEngine(
    private val context: Context,
    private val repository: TaskRepository,
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val alarmPlayer = AlarmPlayer(context)

    private val _snapshot = MutableStateFlow(ActiveTaskSnapshot())
    val snapshot: StateFlow<ActiveTaskSnapshot> = _snapshot.asStateFlow()

    private val _liveRemainingMs = MutableStateFlow(0L)
    val liveRemainingMs: StateFlow<Long> = _liveRemainingMs.asStateFlow()

    private val _liveElapsedMs = MutableStateFlow(0L)
    val liveElapsedMs: StateFlow<Long> = _liveElapsedMs.asStateFlow()

    var onCompletionSaved: ((TaskCompletion) -> Unit)? = null

    fun startTask(task: SadhanaTask) {
        scope.launch {
            mutex.withLock {
                alarmPlayer.stop()
                cancelTaskAlarm()
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val durationMs = if (task.timerEnabled) task.durationMinutes.coerceAtLeast(1) * 60_000L else 0L

                val next = ActiveTaskSnapshot(
                    taskId = task.id,
                    taskName = task.name,
                    category = task.category,
                    phase = TaskTimerPhase.RUNNING,
                    durationMs = durationMs,
                    remainingMs = durationMs,
                    endWallMs = if (durationMs > 0L) nowWall + durationMs else 0L,
                    endElapsedMs = if (durationMs > 0L) nowElapsed + durationMs else 0L,
                    elapsedAccumulatedMs = 0L,
                    runningSinceElapsedMs = nowElapsed,
                    startedAtWallMs = nowWall,
                    mantraName = task.mantraName,
                    malaType = task.malaType,
                    targetMalaCount = task.malaCount.coerceAtLeast(1),
                    completedMalas = 0,
                    lastNotice = null,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistLocked(next)
                if (next.endWallMs > 0L) {
                    scheduleTaskAlarmClock(next.endWallMs)
                }
                NotificationHelper.updateTaskOngoingNotification(context, next)
            }
        }
    }

    fun pauseTask() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != TaskTimerPhase.RUNNING) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                cancelTaskAlarm()

                val rem = computeRemainingMs(cur, nowWall, nowElapsed)
                val elapsed = cur.elapsedAccumulatedMs + (nowElapsed - cur.runningSinceElapsedMs).coerceAtLeast(0L)

                val next = cur.copy(
                    phase = TaskTimerPhase.PAUSED,
                    remainingMs = rem,
                    endWallMs = 0L,
                    endElapsedMs = 0L,
                    elapsedAccumulatedMs = elapsed,
                    runningSinceElapsedMs = 0L,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistLocked(next)
                NotificationHelper.updateTaskOngoingNotification(context, next)
            }
        }
    }

    fun resumeTask() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != TaskTimerPhase.PAUSED) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()

                if (cur.durationMs > 0L && cur.remainingMs <= 0L) {
                    completeTaskLocked(nowElapsed, nowWall, cur, playSound = false)
                    return@withLock
                }

                val next = cur.copy(
                    phase = TaskTimerPhase.RUNNING,
                    endWallMs = if (cur.durationMs > 0L) nowWall + cur.remainingMs else 0L,
                    endElapsedMs = if (cur.durationMs > 0L) nowElapsed + cur.remainingMs else 0L,
                    runningSinceElapsedMs = nowElapsed,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistLocked(next)
                if (next.endWallMs > 0L) {
                    scheduleTaskAlarmClock(next.endWallMs)
                }
                NotificationHelper.updateTaskOngoingNotification(context, next)
            }
        }
    }

    fun incrementMala() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isActiveOrPaused || cur.category != SadhanaCategory.MANTRA) return@withLock
                val nextCount = cur.completedMalas + 1
                val next = cur.copy(completedMalas = nextCount)
                _snapshot.value = next
                persistLocked(next)
                NotificationHelper.updateTaskOngoingNotification(context, next)
            }
        }
    }

    fun decrementMala() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isActiveOrPaused || cur.category != SadhanaCategory.MANTRA) return@withLock
                if (cur.completedMalas <= 0) return@withLock
                val next = cur.copy(completedMalas = cur.completedMalas - 1)
                _snapshot.value = next
                persistLocked(next)
                NotificationHelper.updateTaskOngoingNotification(context, next)
            }
        }
    }

    fun finishTask() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isActiveOrPaused) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                completeTaskLocked(nowElapsed, nowWall, cur, playSound = false)
            }
        }
    }

    fun cancelTask() {
        scope.launch {
            mutex.withLock {
                alarmPlayer.stop()
                cancelTaskAlarm()
                repository.clearActiveTaskState()
                _snapshot.value = ActiveTaskSnapshot()
                _liveRemainingMs.value = 0L
                _liveElapsedMs.value = 0L
                NotificationHelper.cancelTaskNotifications(context)
            }
        }
    }

    fun quickCompleteTask(task: SadhanaTask) {
        scope.launch {
            val nowWall = System.currentTimeMillis()
            val durationMs = if (task.timerEnabled) task.durationMinutes * 60_000L else 0L
            val japa = if (task.category == SadhanaCategory.MANTRA) task.totalJapaTarget else 0
            val malas = if (task.category == SadhanaCategory.MANTRA) task.malaCount else 0
            val completion = TaskCompletion(
                taskId = task.id,
                taskName = task.name,
                category = task.category,
                localDateKey = TimeUtils.localDateKey(nowWall),
                completedAtMs = nowWall,
                durationMs = durationMs,
                japaCount = japa,
                malaType = task.malaType,
                malaCount = malas,
            )
            repository.saveCompletion(completion)
            onCompletionSaved?.invoke(completion)
            val cur = _snapshot.value
            if (cur.isActiveOrPaused && cur.taskId == task.id) {
                mutex.withLock {
                    cancelTaskAlarm()
                    repository.clearActiveTaskState()
                    _snapshot.value = ActiveTaskSnapshot(
                        lastNotice = "${task.name} সম্পন্ন হিসেবে সংরক্ষিত হয়েছে",
                    )
                    _liveRemainingMs.value = 0L
                    _liveElapsedMs.value = 0L
                    NotificationHelper.cancelTaskNotifications(context)
                }
            }
        }
    }

    fun onTaskAlarmFired() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != TaskTimerPhase.RUNNING || cur.durationMs <= 0L) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                completeTaskLocked(nowElapsed, nowWall, cur, playSound = true)
            }
        }
    }

    fun clearNotice() {
        val cur = _snapshot.value
        if (cur.lastNotice != null) {
            _snapshot.value = cur.copy(lastNotice = null)
        }
    }

    fun syncNow() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != TaskTimerPhase.RUNNING) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                if (cur.durationMs > 0L) {
                    val rem = computeRemainingMs(cur, nowWall, nowElapsed)
                    if (rem <= 0L) {
                        completeTaskLocked(nowElapsed, nowWall, cur, playSound = true)
                        return@withLock
                    }
                }
                updateLiveClocksLocked(nowElapsed, nowWall)
            }
        }
    }

    suspend fun restoreFromDatabase(fromBoot: Boolean) {
        mutex.withLock {
            if (_snapshot.value.isActiveOrPaused) return@withLock
            val entity = repository.getActiveTaskState() ?: return@withLock
            val phase = runCatching { TaskTimerPhase.valueOf(entity.phase) }.getOrDefault(TaskTimerPhase.IDLE)
            if (phase != TaskTimerPhase.RUNNING && phase != TaskTimerPhase.PAUSED) {
                repository.clearActiveTaskState()
                return@withLock
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val category = runCatching { SadhanaCategory.valueOf(entity.category) }.getOrDefault(SadhanaCategory.MEDITATION)
            val malaType = MalaType.fromBeads(entity.malaType)

            if (phase == TaskTimerPhase.RUNNING) {
                val elapsedSinceSave = (nowWall - entity.savedAtWallMs).coerceAtLeast(0L)
                val totalElapsed = entity.elapsedAccumulatedMs + elapsedSinceSave
                val remaining = if (entity.durationMs > 0L) {
                    (entity.endWallMs - nowWall).coerceAtLeast(0L)
                } else 0L

                if (entity.durationMs > 0L && remaining <= 0L) {
                    val expired = ActiveTaskSnapshot(
                        taskId = entity.taskId,
                        taskName = entity.taskName,
                        category = category,
                        phase = TaskTimerPhase.RUNNING,
                        durationMs = entity.durationMs,
                        remainingMs = 0L,
                        endWallMs = entity.endWallMs,
                        elapsedAccumulatedMs = totalElapsed,
                        startedAtWallMs = entity.startedAtWallMs,
                        mantraName = entity.mantraName,
                        malaType = malaType,
                        targetMalaCount = entity.targetMalaCount,
                        completedMalas = entity.completedMalas,
                    )
                    completeTaskLocked(nowElapsed, nowWall, expired, playSound = !fromBoot)
                    return@withLock
                }

                val restored = ActiveTaskSnapshot(
                    taskId = entity.taskId,
                    taskName = entity.taskName,
                    category = category,
                    phase = if (fromBoot) TaskTimerPhase.PAUSED else TaskTimerPhase.RUNNING,
                    durationMs = entity.durationMs,
                    remainingMs = remaining,
                    endWallMs = if (!fromBoot && entity.durationMs > 0L) entity.endWallMs else 0L,
                    endElapsedMs = if (!fromBoot && entity.durationMs > 0L) nowElapsed + remaining else 0L,
                    elapsedAccumulatedMs = totalElapsed,
                    runningSinceElapsedMs = if (fromBoot) 0L else nowElapsed,
                    startedAtWallMs = entity.startedAtWallMs,
                    mantraName = entity.mantraName,
                    malaType = malaType,
                    targetMalaCount = entity.targetMalaCount,
                    completedMalas = entity.completedMalas,
                )
                _snapshot.value = restored
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistLocked(restored)
                if (!fromBoot && restored.endWallMs > 0L) {
                    scheduleTaskAlarmClock(restored.endWallMs)
                }
                NotificationHelper.updateTaskOngoingNotification(context, restored)
            } else {
                val restored = ActiveTaskSnapshot(
                    taskId = entity.taskId,
                    taskName = entity.taskName,
                    category = category,
                    phase = TaskTimerPhase.PAUSED,
                    durationMs = entity.durationMs,
                    remainingMs = entity.remainingMs,
                    elapsedAccumulatedMs = entity.elapsedAccumulatedMs,
                    startedAtWallMs = entity.startedAtWallMs,
                    mantraName = entity.mantraName,
                    malaType = malaType,
                    targetMalaCount = entity.targetMalaCount,
                    completedMalas = entity.completedMalas,
                )
                _snapshot.value = restored
                updateLiveClocksLocked(nowElapsed, nowWall)
                NotificationHelper.updateTaskOngoingNotification(context, restored)
            }
        }
    }

    private suspend fun completeTaskLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveTaskSnapshot,
        playSound: Boolean,
    ) {
        cancelTaskAlarm()
        val totalDurationMs = if (cur.phase == TaskTimerPhase.RUNNING && cur.runningSinceElapsedMs > 0L) {
            cur.elapsedAccumulatedMs + (nowElapsed - cur.runningSinceElapsedMs).coerceAtLeast(0L)
        } else {
            cur.elapsedAccumulatedMs
        }.let { elapsed ->
            if (cur.durationMs > 0L) elapsed.coerceAtLeast(cur.durationMs.takeIf { playSound } ?: 0L) else elapsed
        }

        val finalMalas = if (cur.category == SadhanaCategory.MANTRA) {
            if (cur.completedMalas > 0) cur.completedMalas else cur.targetMalaCount
        } else 0
        val finalJapa = if (cur.category == SadhanaCategory.MANTRA) {
            finalMalas * cur.malaType.beadsPerMala
        } else 0

        val completion = TaskCompletion(
            taskId = cur.taskId,
            taskName = cur.taskName,
            category = cur.category,
            localDateKey = TimeUtils.localDateKey(nowWall),
            completedAtMs = nowWall,
            durationMs = totalDurationMs,
            japaCount = finalJapa,
            malaType = cur.malaType,
            malaCount = finalMalas,
        )
        repository.saveCompletion(completion)
        onCompletionSaved?.invoke(completion)
        repository.clearActiveTaskState()
        NotificationHelper.cancelTaskNotifications(context)

        val japaSummary = if (cur.category == SadhanaCategory.MANTRA) {
            "$finalMalas ${cur.malaType.labelBn} • $finalJapa বার"
        } else null

        if (playSound) {
            val settings = settingsRepository.getSettingsOnce()
            if (settings.alarmSoundEnabled || settings.vibrationEnabled) {
                alarmPlayer.playShortTone(
                    soundEnabled = settings.alarmSoundEnabled,
                    customToneUri = settings.alarmToneUri,
                    vibrationEnabled = settings.vibrationEnabled,
                )
            }
            NotificationHelper.showTaskCompleteNotification(
                context = context,
                taskName = cur.taskName,
                categoryLabel = cur.category.labelBn,
                japaSummary = japaSummary,
            )
        }

        _snapshot.value = ActiveTaskSnapshot(
            phase = TaskTimerPhase.COMPLETED,
            lastNotice = "${cur.taskName} সম্পন্ন হয়েছে!",
        )
        _liveRemainingMs.value = 0L
        _liveElapsedMs.value = 0L
    }

    private fun computeRemainingMs(cur: ActiveTaskSnapshot, nowWall: Long, nowElapsed: Long): Long {
        if (cur.durationMs <= 0L) return 0L
        return when {
            cur.endWallMs > 0L -> (cur.endWallMs - nowWall).coerceAtLeast(0L)
            cur.endElapsedMs > 0L -> (cur.endElapsedMs - nowElapsed).coerceAtLeast(0L)
            else -> cur.remainingMs
        }
    }

    private fun updateLiveClocksLocked(nowElapsed: Long, nowWall: Long) {
        val cur = _snapshot.value
        when (cur.phase) {
            TaskTimerPhase.RUNNING -> {
                _liveRemainingMs.value = computeRemainingMs(cur, nowWall, nowElapsed)
                _liveElapsedMs.value = cur.elapsedAccumulatedMs +
                    (nowElapsed - cur.runningSinceElapsedMs).coerceAtLeast(0L)
            }
            TaskTimerPhase.PAUSED -> {
                _liveRemainingMs.value = cur.remainingMs
                _liveElapsedMs.value = cur.elapsedAccumulatedMs
            }
            else -> {
                _liveRemainingMs.value = 0L
                _liveElapsedMs.value = 0L
            }
        }
    }

    private suspend fun persistLocked(state: ActiveTaskSnapshot) {
        repository.saveActiveTaskState(
            ActiveTaskEntity(
                id = 1,
                taskId = state.taskId,
                taskName = state.taskName,
                category = state.category.name,
                phase = state.phase.name,
                durationMs = state.durationMs,
                remainingMs = state.remainingMs,
                endWallMs = state.endWallMs,
                elapsedAccumulatedMs = state.elapsedAccumulatedMs,
                startedAtWallMs = state.startedAtWallMs,
                mantraName = state.mantraName,
                malaType = state.malaType.beadsPerMala,
                targetMalaCount = state.targetMalaCount,
                completedMalas = state.completedMalas,
                savedAtWallMs = System.currentTimeMillis(),
            )
        )
    }

    private fun scheduleTaskAlarmClock(triggerAtWallMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = taskAlarmPendingIntent()
        val showPi = NotificationHelper.buildMainShowPendingIntent(context)
        val ok = runCatching {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtWallMs, showPi), pi)
            true
        }.getOrDefault(false)
        if (!ok) {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
            runCatching {
                if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            }
        }
    }

    private fun cancelTaskAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(taskAlarmPendingIntent()) }
    }

    private fun taskAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_TASK_TIMER_EXPIRED
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_TASK_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val REQ_CODE_TASK_ALARM = 705
    }
}
