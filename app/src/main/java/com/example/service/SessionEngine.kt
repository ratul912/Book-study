package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.example.data.ActiveSessionCodec
import com.example.data.ActiveSessionEntity
import com.example.data.ActiveSessionSnapshot
import com.example.data.ActiveTimerEntry
import com.example.data.BookTimer
import com.example.data.CompletedSessionSummary
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.SessionPhase
import com.example.data.SessionTimerDetail
import com.example.data.SettingsRepository
import com.example.data.TimerItemStatus
import com.example.data.TimerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SessionEngine(
    private val context: Context,
    private val repository: TimerRepository,
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val alarmPlayer = AlarmPlayer(context)

    private val _snapshot = MutableStateFlow(ActiveSessionSnapshot())
    val snapshot: StateFlow<ActiveSessionSnapshot> = _snapshot.asStateFlow()

    private val _liveRemainingMs = MutableStateFlow(0L)
    val liveRemainingMs: StateFlow<Long> = _liveRemainingMs.asStateFlow()

    private val _liveStopwatchMs = MutableStateFlow(0L)
    val liveStopwatchMs: StateFlow<Long> = _liveStopwatchMs.asStateFlow()

    private val _graceRemainingSeconds = MutableStateFlow(0)
    val graceRemainingSeconds: StateFlow<Int> = _graceRemainingSeconds.asStateFlow()

    fun startSession(timers: List<BookTimer>) {
        if (timers.isEmpty()) return
        scope.launch {
            mutex.withLock {
                alarmPlayer.stop()
                cancelScheduledAlarm()
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val firstDurationMs = timers.first().durationMinutes * 60_000L

                val entries = timers.mapIndexed { idx, timer ->
                    val plannedMs = timer.durationMinutes * 60_000L
                    ActiveTimerEntry(
                        timerId = timer.id,
                        bookName = timer.bookName,
                        baseDurationMinutes = timer.durationMinutes,
                        totalPlannedMs = plannedMs,
                        remainingMs = plannedMs,
                        actualReadMs = 0L,
                        extensionsUsed = 0, // Always reset to 0 on a new session
                        status = if (idx == 0) TimerItemStatus.ACTIVE else TimerItemStatus.PENDING,
                    )
                }

                val state = ActiveSessionSnapshot(
                    phase = SessionPhase.RUNNING,
                    sessionStartedWallMs = nowWall,
                    currentIndex = 0,
                    stopwatchAccumulatedMs = 0L,
                    stopwatchRunningSinceElapsedMs = nowElapsed,
                    activeTimerEndElapsedMs = nowElapsed + firstDurationMs,
                    activeTimerEndWallMs = nowWall + firstDurationMs,
                    entries = entries,
                )
                _snapshot.value = state
                updateLiveClocksLocked(nowElapsed)
                persistStateLocked(state)
                scheduleExactOrFallbackAlarm(state.activeTimerEndWallMs)
                TimerForegroundService.startOrUpdate(context)
            }
        }
    }

    fun pauseSession() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != SessionPhase.RUNNING && cur.phase != SessionPhase.RINGING) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()

                alarmPlayer.stop()
                cancelScheduledAlarm()

                val isFromRinging = cur.phase == SessionPhase.RINGING
                val updatedEntries = cur.entries.toMutableList()
                val entry = updatedEntries.getOrNull(cur.currentIndex)
                val remaining = if (isFromRinging) {
                    0L
                } else {
                    (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                }

                if (entry != null) {
                    val elapsedThisRun = if (isFromRinging) 0L else (entry.remainingMs - remaining).coerceAtLeast(0L)
                    updatedEntries[cur.currentIndex] = entry.copy(
                        remainingMs = remaining,
                        actualReadMs = entry.actualReadMs + elapsedThisRun,
                        status = TimerItemStatus.PAUSED,
                    )
                }

                val newStopwatch = if (cur.phase == SessionPhase.RUNNING) {
                    cur.stopwatchAccumulatedMs + (nowElapsed - cur.stopwatchRunningSinceElapsedMs).coerceAtLeast(0L)
                } else {
                    cur.stopwatchAccumulatedMs
                }

                val next = cur.copy(
                    phase = SessionPhase.PAUSED,
                    stopwatchAccumulatedMs = newStopwatch,
                    stopwatchRunningSinceElapsedMs = 0L,
                    activeTimerEndElapsedMs = 0L,
                    activeTimerEndWallMs = nowWall,
                    isAlarmRinging = false,
                    ringingGraceEndElapsedMs = 0L,
                    entries = updatedEntries,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed)
                persistStateLocked(next)
                updateNotificationLocked(next)
            }
        }
    }

    fun resumeSession() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != SessionPhase.PAUSED) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val entry = cur.currentEntry ?: return@withLock

                if (entry.remainingMs <= 0L) {
                    // Resumed from a paused finished timer -> advance to next or complete
                    advanceToNextOrCompleteLocked(nowElapsed, nowWall, cur.copy(stopwatchRunningSinceElapsedMs = nowElapsed))
                    return@withLock
                }

                val updatedEntries = cur.entries.toMutableList()
                updatedEntries[cur.currentIndex] = entry.copy(status = TimerItemStatus.ACTIVE)

                val next = cur.copy(
                    phase = SessionPhase.RUNNING,
                    stopwatchRunningSinceElapsedMs = nowElapsed,
                    activeTimerEndElapsedMs = nowElapsed + entry.remainingMs,
                    activeTimerEndWallMs = nowWall + entry.remainingMs,
                    isAlarmRinging = false,
                    recoveredAfterReboot = false,
                    entries = updatedEntries,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed)
                persistStateLocked(next)
                scheduleExactOrFallbackAlarm(next.activeTimerEndWallMs)
                TimerForegroundService.startOrUpdate(context)
            }
        }
    }

    fun extendCurrentTimer(extraMinutes: Int) {
        if (extraMinutes <= 0) return
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isSessionActiveOrPaused) return@withLock
                val entry = cur.currentEntry ?: return@withLock
                if (!entry.canExtend) return@withLock

                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val extraMs = extraMinutes * 60_000L

                alarmPlayer.stop()
                cancelScheduledAlarm()

                val baseRemaining = when (cur.phase) {
                    SessionPhase.RUNNING -> (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                    SessionPhase.PAUSED -> entry.remainingMs.coerceAtLeast(0L)
                    SessionPhase.RINGING -> 0L
                    else -> 0L
                }
                val newRemaining = baseRemaining + extraMs
                val readSoFarAdd = if (cur.phase == SessionPhase.RUNNING) {
                    (entry.remainingMs - baseRemaining).coerceAtLeast(0L)
                } else 0L

                val updatedEntries = cur.entries.toMutableList()
                updatedEntries[cur.currentIndex] = entry.copy(
                    totalPlannedMs = entry.totalPlannedMs + extraMs,
                    remainingMs = newRemaining,
                    actualReadMs = entry.actualReadMs + readSoFarAdd,
                    extensionsUsed = (entry.extensionsUsed + 1).coerceAtMost(MAX_EXTENSIONS_PER_TIMER),
                    status = TimerItemStatus.ACTIVE,
                )

                val stopwatchRunningSince = when (cur.phase) {
                    SessionPhase.RUNNING -> cur.stopwatchRunningSinceElapsedMs
                    else -> nowElapsed
                }

                val next = cur.copy(
                    phase = SessionPhase.RUNNING,
                    stopwatchRunningSinceElapsedMs = stopwatchRunningSince,
                    activeTimerEndElapsedMs = nowElapsed + newRemaining,
                    activeTimerEndWallMs = nowWall + newRemaining,
                    isAlarmRinging = false,
                    ringingGraceEndElapsedMs = 0L,
                    lastCompletedAutoStartNotice = "${entry.bookName}-এ +$extraMinutes মিনিট যোগ হয়েছে (${entry.extensionsUsed + 1}/$MAX_EXTENSIONS_PER_TIMER)",
                    entries = updatedEntries,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed)
                persistStateLocked(next)
                scheduleExactOrFallbackAlarm(next.activeTimerEndWallMs)
                TimerForegroundService.startOrUpdate(context)
            }
        }
    }

    fun stopAlarmOnly() {
        scope.launch {
            mutex.withLock {
                alarmPlayer.stop()
                val cur = _snapshot.value
                if (cur.isAlarmRinging) {
                    val next = cur.copy(isAlarmRinging = false)
                    _snapshot.value = next
                    updateNotificationLocked(next)
                }
            }
        }
    }

    fun advanceNow() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isSessionActiveOrPaused) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                alarmPlayer.stop()
                cancelScheduledAlarm()
                advanceToNextOrCompleteLocked(nowElapsed, nowWall, cur)
            }
        }
    }

    fun stopSessionAndSave() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isSessionActiveOrPaused) {
                    alarmPlayer.stop()
                    cancelScheduledAlarm()
                    TimerForegroundService.stop(context)
                    return@withLock
                }
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                alarmPlayer.stop()
                cancelScheduledAlarm()
                finishSessionLocked(nowElapsed, nowWall, cur)
            }
        }
    }

    fun dismissSummary() {
        scope.launch {
            mutex.withLock {
                _snapshot.value = ActiveSessionSnapshot()
                _liveRemainingMs.value = 0L
                _liveStopwatchMs.value = 0L
                _graceRemainingSeconds.value = 0
                NotificationHelper.cancelServiceNotifications(context)
            }
        }
    }

    fun clearNotice() {
        val cur = _snapshot.value
        if (cur.lastCompletedAutoStartNotice != null) {
            _snapshot.value = cur.copy(lastCompletedAutoStartNotice = null)
        }
    }

    fun onAlarmFired() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != SessionPhase.RUNNING) return@withLock
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                handleTimerReachedZeroLocked(nowElapsed, nowWall, cur)
            }
        }
    }

    /** Called periodically (~500ms) by TimerForegroundService while RUNNING or RINGING. */
    suspend fun tick() {
        mutex.withLock {
            val cur = _snapshot.value
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()

            when (cur.phase) {
                SessionPhase.RUNNING -> {
                    val remaining = (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        handleTimerReachedZeroLocked(nowElapsed, nowWall, cur)
                    } else {
                        updateLiveClocksLocked(nowElapsed)
                        updateNotificationLocked(cur)
                    }
                }
                SessionPhase.RINGING -> {
                    val settings = settingsRepository.getSettingsOnce()
                    val graceRemainingMs = (cur.ringingGraceEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                    _graceRemainingSeconds.value = ((graceRemainingMs + 999L) / 1000L).toInt()
                    val swMs = cur.stopwatchAccumulatedMs
                    _liveStopwatchMs.value = swMs
                    _liveRemainingMs.value = 0L

                    if (graceRemainingMs <= 0L) {
                        alarmPlayer.stop()
                        if (settings.autoAdvanceEnabled) {
                            advanceToNextOrCompleteLocked(nowElapsed, nowWall, cur)
                        } else {
                            // Manual mode: stop tone after configured window, wait for user action
                            val next = cur.copy(isAlarmRinging = false)
                            _snapshot.value = next
                            updateNotificationLocked(next)
                        }
                    } else {
                        updateNotificationLocked(cur)
                    }
                }
                else -> Unit
            }
        }
    }

    private suspend fun handleTimerReachedZeroLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveSessionSnapshot,
    ) {
        val entry = cur.currentEntry ?: return
        val settings = settingsRepository.getSettingsOnce()

        // Commit elapsed read time and pause stopwatch during completion grace window
        val updatedEntries = cur.entries.toMutableList()
        val elapsedAdd = entry.remainingMs.coerceAtLeast(0L)
        val completedEntry = entry.copy(
            remainingMs = 0L,
            actualReadMs = entry.actualReadMs + elapsedAdd,
            status = TimerItemStatus.RINGING,
        )
        updatedEntries[cur.currentIndex] = completedEntry

        val newStopwatch = cur.stopwatchAccumulatedMs +
            (nowElapsed - cur.stopwatchRunningSinceElapsedMs).coerceAtLeast(0L)

        // If extensions are already exhausted (2/2), mark complete and auto-start next immediately
        if (!completedEntry.canExtend) {
            val briefDoneSnapshot = cur.copy(
                stopwatchAccumulatedMs = newStopwatch,
                stopwatchRunningSinceElapsedMs = 0L,
                entries = updatedEntries,
            )
            // Start a brief non-blocking chime only if sound enabled (next timer stops it shortly)
            if (settings.alarmSoundEnabled || settings.vibrationEnabled) {
                alarmPlayer.start(settings.alarmSoundEnabled, settings.alarmToneUri, settings.vibrationEnabled)
            }
            alarmPlayer.stop()
            advanceToNextOrCompleteLocked(nowElapsed, nowWall, briefDoneSnapshot)
            return
        }

        // Play alarm tone for the configured grace window (default 5 seconds)
        val graceSeconds = settings.autoAdvanceSeconds.coerceAtLeast(5)
        val graceMs = graceSeconds * 1000L
        alarmPlayer.start(
            soundEnabled = settings.alarmSoundEnabled,
            customToneUri = settings.alarmToneUri,
            vibrationEnabled = settings.vibrationEnabled,
        )

        val next = cur.copy(
            phase = SessionPhase.RINGING,
            stopwatchAccumulatedMs = newStopwatch,
            stopwatchRunningSinceElapsedMs = 0L,
            activeTimerEndElapsedMs = 0L,
            activeTimerEndWallMs = 0L,
            ringingStartedElapsedMs = nowElapsed,
            ringingGraceEndElapsedMs = nowElapsed + graceMs,
            ringingGraceSeconds = graceSeconds,
            isAlarmRinging = settings.alarmSoundEnabled || settings.vibrationEnabled,
            entries = updatedEntries,
        )
        _snapshot.value = next
        _liveRemainingMs.value = 0L
        _liveStopwatchMs.value = newStopwatch
        _graceRemainingSeconds.value = graceSeconds
        persistStateLocked(next)
        TimerForegroundService.startOrUpdate(context)
    }

    private suspend fun advanceToNextOrCompleteLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveSessionSnapshot,
    ) {
        alarmPlayer.stop()
        cancelScheduledAlarm()

        val updatedEntries = cur.entries.toMutableList()
        val finishedEntry = updatedEntries.getOrNull(cur.currentIndex)
        if (finishedEntry != null) {
            val readAdd = if (cur.phase == SessionPhase.RUNNING && cur.activeTimerEndElapsedMs > 0L) {
                val rem = (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                (finishedEntry.remainingMs - rem).coerceAtLeast(0L)
            } else 0L
            updatedEntries[cur.currentIndex] = finishedEntry.copy(
                remainingMs = 0L,
                actualReadMs = finishedEntry.actualReadMs + readAdd,
                status = TimerItemStatus.COMPLETED,
            )
        }

        val baseStopwatch = if (cur.phase == SessionPhase.RUNNING && cur.stopwatchRunningSinceElapsedMs > 0L) {
            cur.stopwatchAccumulatedMs + (nowElapsed - cur.stopwatchRunningSinceElapsedMs).coerceAtLeast(0L)
        } else {
            cur.stopwatchAccumulatedMs
        }

        val nextIdx = cur.currentIndex + 1
        if (nextIdx >= updatedEntries.size) {
            finishSessionLocked(
                nowElapsed = nowElapsed,
                nowWall = nowWall,
                cur = cur.copy(
                    stopwatchAccumulatedMs = baseStopwatch,
                    stopwatchRunningSinceElapsedMs = 0L,
                    entries = updatedEntries,
                ),
            )
            return
        }

        val nextEntry = updatedEntries[nextIdx]
        updatedEntries[nextIdx] = nextEntry.copy(status = TimerItemStatus.ACTIVE)

        val nextSnapshot = cur.copy(
            phase = SessionPhase.RUNNING,
            currentIndex = nextIdx,
            stopwatchAccumulatedMs = baseStopwatch,
            stopwatchRunningSinceElapsedMs = nowElapsed,
            activeTimerEndElapsedMs = nowElapsed + nextEntry.remainingMs,
            activeTimerEndWallMs = nowWall + nextEntry.remainingMs,
            ringingGraceEndElapsedMs = 0L,
            isAlarmRinging = false,
            lastCompletedAutoStartNotice = "পরের টাইমার শুরু হয়েছে: ${nextEntry.bookName}",
            entries = updatedEntries,
        )
        _snapshot.value = nextSnapshot
        updateLiveClocksLocked(nowElapsed)
        persistStateLocked(nextSnapshot)
        scheduleExactOrFallbackAlarm(nextSnapshot.activeTimerEndWallMs)
        TimerForegroundService.startOrUpdate(context)
    }

    private suspend fun finishSessionLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveSessionSnapshot,
    ) {
        val totalReadMs = if (cur.phase == SessionPhase.RUNNING && cur.stopwatchRunningSinceElapsedMs > 0L) {
            cur.stopwatchAccumulatedMs + (nowElapsed - cur.stopwatchRunningSinceElapsedMs).coerceAtLeast(0L)
        } else {
            cur.stopwatchAccumulatedMs
        }

        val finalizedEntries = cur.entries.mapIndexed { idx, entry ->
            if (idx == cur.currentIndex && cur.phase == SessionPhase.RUNNING && cur.activeTimerEndElapsedMs > 0L) {
                val rem = (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                val add = (entry.remainingMs - rem).coerceAtLeast(0L)
                entry.copy(actualReadMs = entry.actualReadMs + add)
            } else {
                entry
            }
        }

        val details = finalizedEntries.map { entry ->
            SessionTimerDetail(
                bookName = entry.bookName,
                plannedMinutes = entry.baseDurationMinutes,
                actualReadMs = entry.actualReadMs,
                extensionsUsed = entry.extensionsUsed,
                completed = entry.status == TimerItemStatus.COMPLETED,
            )
        }

        val summary = CompletedSessionSummary(
            startedAtMs = if (cur.sessionStartedWallMs > 0L) cur.sessionStartedWallMs else nowWall - totalReadMs,
            endedAtMs = nowWall,
            totalReadMs = totalReadMs,
            completedBooksCount = details.count { it.completed },
            totalBooksCount = details.size,
            items = details,
        )

        if (totalReadMs >= 1000L || summary.completedBooksCount > 0) {
            repository.saveCompletedSession(summary)
        }
        repository.clearActiveSessionState()

        _snapshot.value = ActiveSessionSnapshot(
            phase = SessionPhase.COMPLETED,
            completedSummary = summary,
            entries = finalizedEntries,
        )
        _liveRemainingMs.value = 0L
        _liveStopwatchMs.value = totalReadMs
        _graceRemainingSeconds.value = 0
        NotificationHelper.cancelServiceNotifications(context)
        TimerForegroundService.stop(context)
    }

    suspend fun restoreFromDatabase(fromBoot: Boolean): ActiveSessionSnapshot? {
        return mutex.withLock {
            // Skip restore if already active in memory
            if (_snapshot.value.isSessionActiveOrPaused) return@withLock _snapshot.value
            val entity = repository.getActiveSessionState() ?: return@withLock null
            val entries = ActiveSessionCodec.decodeEntries(entity.entriesJson)
            if (entries.isEmpty()) {
                repository.clearActiveSessionState()
                return@withLock null
            }

            val phase = runCatching { SessionPhase.valueOf(entity.phase) }.getOrDefault(SessionPhase.PAUSED)
            if (phase == SessionPhase.IDLE || phase == SessionPhase.COMPLETED) {
                repository.clearActiveSessionState()
                return@withLock null
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val currentIdx = entity.currentIndex.coerceIn(0, entries.lastIndex)

            val restored = when (phase) {
                SessionPhase.RUNNING -> {
                    val remaining = (entity.activeTimerEndWallMs - nowWall).coerceAtLeast(0L)
                    val elapsedSinceSave = (nowWall - entity.savedAtWallMs).coerceAtLeast(0L)
                    val totalStopwatch = entity.stopwatchAccumulatedMs + elapsedSinceSave
                    val updatedEntries = entries.toMutableList()
                    updatedEntries[currentIdx] = updatedEntries[currentIdx].copy(
                        remainingMs = remaining,
                        status = if (fromBoot) TimerItemStatus.PAUSED else TimerItemStatus.ACTIVE,
                    )
                    if (fromBoot) {
                        // On Android 12+/14+, pause cleanly on reboot and show high-priority resume notification
                        ActiveSessionSnapshot(
                            phase = SessionPhase.PAUSED,
                            sessionStartedWallMs = entity.sessionStartedWallMs,
                            currentIndex = currentIdx,
                            stopwatchAccumulatedMs = totalStopwatch,
                            stopwatchRunningSinceElapsedMs = 0L,
                            ringingGraceSeconds = entity.ringingGraceSeconds,
                            recoveredAfterReboot = true,
                            entries = updatedEntries,
                        )
                    } else if (remaining <= 0L) {
                        ActiveSessionSnapshot(
                            phase = SessionPhase.RINGING,
                            sessionStartedWallMs = entity.sessionStartedWallMs,
                            currentIndex = currentIdx,
                            stopwatchAccumulatedMs = totalStopwatch,
                            stopwatchRunningSinceElapsedMs = 0L,
                            ringingStartedElapsedMs = nowElapsed,
                            ringingGraceEndElapsedMs = nowElapsed + (entity.ringingGraceSeconds * 1000L),
                            ringingGraceSeconds = entity.ringingGraceSeconds,
                            isAlarmRinging = false,
                            entries = updatedEntries,
                        )
                    } else {
                        ActiveSessionSnapshot(
                            phase = SessionPhase.RUNNING,
                            sessionStartedWallMs = entity.sessionStartedWallMs,
                            currentIndex = currentIdx,
                            stopwatchAccumulatedMs = totalStopwatch,
                            stopwatchRunningSinceElapsedMs = nowElapsed,
                            activeTimerEndElapsedMs = nowElapsed + remaining,
                            activeTimerEndWallMs = entity.activeTimerEndWallMs,
                            ringingGraceSeconds = entity.ringingGraceSeconds,
                            entries = updatedEntries,
                        )
                    }
                }
                else -> {
                    ActiveSessionSnapshot(
                        phase = SessionPhase.PAUSED,
                        sessionStartedWallMs = entity.sessionStartedWallMs,
                        currentIndex = currentIdx,
                        stopwatchAccumulatedMs = entity.stopwatchAccumulatedMs,
                        stopwatchRunningSinceElapsedMs = 0L,
                        ringingGraceSeconds = entity.ringingGraceSeconds,
                        recoveredAfterReboot = fromBoot,
                        entries = entries,
                    )
                }
            }

            _snapshot.value = restored
            updateLiveClocksLocked(nowElapsed)
            persistStateLocked(restored)

            if (fromBoot) {
                restored.currentEntry?.let { entry ->
                    NotificationHelper.showRecoveryNotification(context, entry.bookName, entry.remainingMs)
                }
            } else if (restored.phase == SessionPhase.RUNNING) {
                scheduleExactOrFallbackAlarm(restored.activeTimerEndWallMs)
                runCatching { TimerForegroundService.startOrUpdate(context) }
            }
            restored
        }
    }

    private fun updateLiveClocksLocked(nowElapsed: Long) {
        val cur = _snapshot.value
        when (cur.phase) {
            SessionPhase.RUNNING -> {
                _liveRemainingMs.value = (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                _liveStopwatchMs.value = cur.stopwatchAccumulatedMs +
                    (nowElapsed - cur.stopwatchRunningSinceElapsedMs).coerceAtLeast(0L)
                _graceRemainingSeconds.value = 0
            }
            SessionPhase.PAUSED -> {
                _liveRemainingMs.value = cur.currentEntry?.remainingMs ?: 0L
                _liveStopwatchMs.value = cur.stopwatchAccumulatedMs
                _graceRemainingSeconds.value = 0
            }
            SessionPhase.RINGING -> {
                _liveRemainingMs.value = 0L
                _liveStopwatchMs.value = cur.stopwatchAccumulatedMs
                val graceRem = (cur.ringingGraceEndElapsedMs - nowElapsed).coerceAtLeast(0L)
                _graceRemainingSeconds.value = ((graceRem + 999L) / 1000L).toInt()
            }
            else -> {
                _liveRemainingMs.value = 0L
                _liveStopwatchMs.value = 0L
                _graceRemainingSeconds.value = 0
            }
        }
    }

    private suspend fun persistStateLocked(state: ActiveSessionSnapshot) {
        val entity = ActiveSessionEntity(
            id = 1,
            phase = state.phase.name,
            sessionStartedWallMs = state.sessionStartedWallMs,
            currentIndex = state.currentIndex,
            stopwatchAccumulatedMs = state.stopwatchAccumulatedMs,
            currentRemainingMs = state.currentEntry?.remainingMs ?: 0L,
            activeTimerEndWallMs = state.activeTimerEndWallMs,
            entriesJson = ActiveSessionCodec.encodeEntries(state.entries),
            savedAtWallMs = System.currentTimeMillis(),
            ringingGraceSeconds = state.ringingGraceSeconds,
        )
        repository.saveActiveSessionState(entity)
    }

    private fun updateNotificationLocked(state: ActiveSessionSnapshot) {
        if (!state.isSessionActiveOrPaused) return
        val notif = NotificationHelper.buildTimerNotification(
            context = context,
            snapshot = state,
            remainingMs = _liveRemainingMs.value,
            stopwatchMs = _liveStopwatchMs.value,
            graceRemainingSec = _graceRemainingSeconds.value,
        )
        NotificationHelper.notifyUpdate(context, notif)
    }

    private fun scheduleExactOrFallbackAlarm(triggerAtWallMs: Long) {
        if (triggerAtWallMs <= 0L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent()
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            }
        }
    }

    private fun cancelScheduledAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(alarmPendingIntent()) }
    }

    private fun alarmPendingIntent(): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            701,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
