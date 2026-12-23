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

    private var lastOngoingNotifWallMs: Long = 0L

    var onSessionSaved: ((CompletedSessionSummary) -> Unit)? = null

    fun startSession(timers: List<BookTimer>) {
        if (timers.isEmpty()) return
        scope.launch {
            mutex.withLock {
                alarmPlayer.stop()
                cancelAllAlarms()
                NotificationHelper.cancelAlarmNotification(context)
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
                        extensionsUsed = 0,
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
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistStateLocked(state)
                scheduleAlarmClock(
                    triggerAtWallMs = state.activeTimerEndWallMs,
                    action = TimerAlarmReceiver.ACTION_TIMER_EXPIRED,
                    reqCode = REQ_CODE_TIMER_ALARM,
                )
                lastOngoingNotifWallMs = 0L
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
                cancelAllAlarms()
                NotificationHelper.cancelAlarmNotification(context)

                val isFromRinging = cur.phase == SessionPhase.RINGING
                val updatedEntries = cur.entries.toMutableList()
                val entry = updatedEntries.getOrNull(cur.currentIndex)
                val remaining = if (isFromRinging) {
                    0L
                } else {
                    computeRemainingMs(cur, nowWall, nowElapsed)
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
                    activeTimerEndWallMs = 0L,
                    ringingGraceEndElapsedMs = 0L,
                    ringingGraceEndWallMs = 0L,
                    isAlarmRinging = false,
                    entries = updatedEntries,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistStateLocked(next)
                updateOngoingNotificationLocked(next, force = true)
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
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistStateLocked(next)
                scheduleAlarmClock(
                    triggerAtWallMs = next.activeTimerEndWallMs,
                    action = TimerAlarmReceiver.ACTION_TIMER_EXPIRED,
                    reqCode = REQ_CODE_TIMER_ALARM,
                )
                lastOngoingNotifWallMs = 0L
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
                cancelAllAlarms()
                NotificationHelper.cancelAlarmNotification(context)

                val baseRemaining = when (cur.phase) {
                    SessionPhase.RUNNING -> computeRemainingMs(cur, nowWall, nowElapsed)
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
                    ringingGraceEndWallMs = 0L,
                    lastCompletedAutoStartNotice = "${entry.bookName}-এ +$extraMinutes মিনিট যোগ হয়েছে (${entry.extensionsUsed + 1}/$MAX_EXTENSIONS_PER_TIMER)",
                    entries = updatedEntries,
                )
                _snapshot.value = next
                updateLiveClocksLocked(nowElapsed, nowWall)
                persistStateLocked(next)
                scheduleAlarmClock(
                    triggerAtWallMs = next.activeTimerEndWallMs,
                    action = TimerAlarmReceiver.ACTION_TIMER_EXPIRED,
                    reqCode = REQ_CODE_TIMER_ALARM,
                )
                lastOngoingNotifWallMs = 0L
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
                    updateOngoingNotificationLocked(next, force = true)
                }
            }
        }
    }

    fun stopSessionAndSave() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (!cur.isSessionActiveOrPaused) {
                    alarmPlayer.stop()
                    cancelAllAlarms()
                    NotificationHelper.cancelAlarmNotification(context)
                    TimerForegroundService.stop(context)
                    return@withLock
                }
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                alarmPlayer.stop()
                cancelAllAlarms()
                NotificationHelper.cancelAlarmNotification(context)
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

    fun onGraceExpired() {
        scope.launch {
            mutex.withLock {
                val cur = _snapshot.value
                if (cur.phase != SessionPhase.RINGING) return@withLock
                val settings = settingsRepository.getSettingsOnce()
                val nowElapsed = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                alarmPlayer.stop()
                NotificationHelper.cancelAlarmNotification(context)
                if (settings.autoAdvanceEnabled) {
                    advanceToNextOrCompleteLocked(nowElapsed, nowWall, cur)
                } else {
                    val next = cur.copy(isAlarmRinging = false)
                    _snapshot.value = next
                    updateOngoingNotificationLocked(next, force = true)
                }
            }
        }
    }

    /**
     * Immediately recalculates remaining time & stopwatch from wall-clock/elapsedRealtime.
     * Called on ON_RESUME and during foreground UI ticks so screen-off never shows stale numbers.
     */
    fun syncNow() {
        scope.launch {
            tick(forceNotif = false)
        }
    }

    /** Called periodically (~1000ms) by TimerForegroundService or immediately on ON_RESUME. */
    suspend fun tick(forceNotif: Boolean = false) {
        mutex.withLock {
            val cur = _snapshot.value
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()

            when (cur.phase) {
                SessionPhase.RUNNING -> {
                    val remaining = computeRemainingMs(cur, nowWall, nowElapsed)
                    if (remaining <= 0L) {
                        handleTimerReachedZeroLocked(nowElapsed, nowWall, cur)
                    } else {
                        updateLiveClocksLocked(nowElapsed, nowWall)
                        if (forceNotif || nowWall - lastOngoingNotifWallMs >= ONGOING_NOTIF_REFRESH_MS) {
                            updateOngoingNotificationLocked(cur, force = forceNotif)
                        }
                    }
                }
                SessionPhase.RINGING -> {
                    val settings = settingsRepository.getSettingsOnce()
                    val graceRemainingMs = computeGraceRemainingMs(cur, nowWall, nowElapsed)
                    _graceRemainingSeconds.value = ((graceRemainingMs + 999L) / 1000L).toInt()
                    _liveStopwatchMs.value = cur.stopwatchAccumulatedMs
                    _liveRemainingMs.value = 0L

                    if (graceRemainingMs <= 0L) {
                        cancelGraceAlarm()
                        alarmPlayer.stop()
                        NotificationHelper.cancelAlarmNotification(context)
                        if (settings.autoAdvanceEnabled) {
                            advanceToNextOrCompleteLocked(nowElapsed, nowWall, cur)
                        } else {
                            val next = cur.copy(isAlarmRinging = false)
                            _snapshot.value = next
                            updateOngoingNotificationLocked(next, force = true)
                        }
                    } else if (forceNotif || nowWall - lastOngoingNotifWallMs >= ONGOING_NOTIF_REFRESH_MS) {
                        updateOngoingNotificationLocked(cur, force = forceNotif)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun computeRemainingMs(cur: ActiveSessionSnapshot, nowWall: Long, nowElapsed: Long): Long {
        // Wall-clock is authoritative across screen-off deep sleep; elapsedRealtime guards manual clock shifts.
        return when {
            cur.activeTimerEndWallMs > 0L -> (cur.activeTimerEndWallMs - nowWall).coerceAtLeast(0L)
            cur.activeTimerEndElapsedMs > 0L -> (cur.activeTimerEndElapsedMs - nowElapsed).coerceAtLeast(0L)
            else -> cur.currentEntry?.remainingMs ?: 0L
        }
    }

    private fun computeGraceRemainingMs(cur: ActiveSessionSnapshot, nowWall: Long, nowElapsed: Long): Long {
        return when {
            cur.ringingGraceEndWallMs > 0L -> (cur.ringingGraceEndWallMs - nowWall).coerceAtLeast(0L)
            cur.ringingGraceEndElapsedMs > 0L -> (cur.ringingGraceEndElapsedMs - nowElapsed).coerceAtLeast(0L)
            else -> 0L
        }
    }

    private suspend fun handleTimerReachedZeroLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveSessionSnapshot,
    ) {
        val entry = cur.currentEntry ?: return
        val settings = settingsRepository.getSettingsOnce()
        cancelTimerAlarm()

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

        // If extensions are already exhausted (2/2), play one short tone & auto-start next immediately
        if (!completedEntry.canExtend) {
            if (settings.alarmSoundEnabled || settings.vibrationEnabled) {
                alarmPlayer.playShortTone(
                    soundEnabled = settings.alarmSoundEnabled,
                    customToneUri = settings.alarmToneUri,
                    vibrationEnabled = settings.vibrationEnabled,
                )
            }
            val briefDoneSnapshot = cur.copy(
                stopwatchAccumulatedMs = newStopwatch,
                stopwatchRunningSinceElapsedMs = 0L,
                entries = updatedEntries,
            )
            advanceToNextOrCompleteLocked(nowElapsed, nowWall, briefDoneSnapshot)
            return
        }

        val graceSeconds = settings.autoAdvanceSeconds.coerceAtLeast(5)
        val graceMs = graceSeconds * 1000L

        val next = cur.copy(
            phase = SessionPhase.RINGING,
            stopwatchAccumulatedMs = newStopwatch,
            stopwatchRunningSinceElapsedMs = 0L,
            activeTimerEndElapsedMs = 0L,
            activeTimerEndWallMs = 0L,
            ringingStartedElapsedMs = nowElapsed,
            ringingGraceEndElapsedMs = nowElapsed + graceMs,
            ringingGraceEndWallMs = nowWall + graceMs,
            ringingGraceSeconds = graceSeconds,
            isAlarmRinging = settings.alarmSoundEnabled || settings.vibrationEnabled,
            entries = updatedEntries,
        )
        _snapshot.value = next
        _liveRemainingMs.value = 0L
        _liveStopwatchMs.value = newStopwatch
        _graceRemainingSeconds.value = graceSeconds
        persistStateLocked(next)

        NotificationHelper.showFullScreenAlarmNotification(
            context = context,
            bookName = completedEntry.bookName,
            extensionsUsed = completedEntry.extensionsUsed,
            canExtend = completedEntry.canExtend,
            graceSeconds = graceSeconds,
        )

        runCatching {
            context.startActivity(NotificationHelper.buildAlertActivityIntent(context))
        }

        if (settings.autoAdvanceEnabled) {
            scheduleAlarmClock(
                triggerAtWallMs = next.ringingGraceEndWallMs,
                action = TimerAlarmReceiver.ACTION_GRACE_EXPIRED,
                reqCode = REQ_CODE_GRACE_ALARM,
            )
        }

        if (settings.alarmSoundEnabled || settings.vibrationEnabled) {
            alarmPlayer.playShortTone(
                soundEnabled = settings.alarmSoundEnabled,
                customToneUri = settings.alarmToneUri,
                vibrationEnabled = settings.vibrationEnabled,
                onFinished = {
                    scope.launch {
                        mutex.withLock {
                            val current = _snapshot.value
                            if (current.phase == SessionPhase.RINGING && current.isAlarmRinging) {
                                _snapshot.value = current.copy(isAlarmRinging = false)
                            }
                        }
                    }
                },
            )
        }

        lastOngoingNotifWallMs = 0L
        TimerForegroundService.startOrUpdate(context)
    }

    private suspend fun advanceToNextOrCompleteLocked(
        nowElapsed: Long,
        nowWall: Long,
        cur: ActiveSessionSnapshot,
    ) {
        cancelAllAlarms()
        NotificationHelper.cancelAlarmNotification(context)

        val updatedEntries = cur.entries.toMutableList()
        val finishedEntry = updatedEntries.getOrNull(cur.currentIndex)
        if (finishedEntry != null) {
            val readAdd = if (cur.phase == SessionPhase.RUNNING && cur.activeTimerEndWallMs > 0L) {
                val rem = computeRemainingMs(cur, nowWall, nowElapsed)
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
            alarmPlayer.stop()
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
            ringingGraceEndWallMs = 0L,
            isAlarmRinging = false,
            lastCompletedAutoStartNotice = "পরের টাইমার শুরু হয়েছে: ${nextEntry.bookName}",
            entries = updatedEntries,
        )
        _snapshot.value = nextSnapshot
        updateLiveClocksLocked(nowElapsed, nowWall)
        persistStateLocked(nextSnapshot)
        scheduleAlarmClock(
            triggerAtWallMs = nextSnapshot.activeTimerEndWallMs,
            action = TimerAlarmReceiver.ACTION_TIMER_EXPIRED,
            reqCode = REQ_CODE_TIMER_ALARM,
        )
        lastOngoingNotifWallMs = 0L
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
            if (idx == cur.currentIndex && cur.phase == SessionPhase.RUNNING) {
                val rem = computeRemainingMs(cur, nowWall, nowElapsed)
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
            onSessionSaved?.invoke(summary)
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
                        val graceMs = entity.ringingGraceSeconds * 1000L
                        ActiveSessionSnapshot(
                            phase = SessionPhase.RINGING,
                            sessionStartedWallMs = entity.sessionStartedWallMs,
                            currentIndex = currentIdx,
                            stopwatchAccumulatedMs = totalStopwatch,
                            stopwatchRunningSinceElapsedMs = 0L,
                            ringingStartedElapsedMs = nowElapsed,
                            ringingGraceEndElapsedMs = nowElapsed + graceMs,
                            ringingGraceEndWallMs = nowWall + graceMs,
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
            updateLiveClocksLocked(nowElapsed, nowWall)
            persistStateLocked(restored)

            if (fromBoot) {
                restored.currentEntry?.let { entry ->
                    NotificationHelper.showRecoveryNotification(context, entry.bookName, entry.remainingMs)
                }
            } else if (restored.phase == SessionPhase.RUNNING) {
                scheduleAlarmClock(
                    triggerAtWallMs = restored.activeTimerEndWallMs,
                    action = TimerAlarmReceiver.ACTION_TIMER_EXPIRED,
                    reqCode = REQ_CODE_TIMER_ALARM,
                )
                runCatching { TimerForegroundService.startOrUpdate(context) }
            }
            restored
        }
    }

    private fun updateLiveClocksLocked(nowElapsed: Long, nowWall: Long) {
        val cur = _snapshot.value
        when (cur.phase) {
            SessionPhase.RUNNING -> {
                _liveRemainingMs.value = computeRemainingMs(cur, nowWall, nowElapsed)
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
                val graceRem = computeGraceRemainingMs(cur, nowWall, nowElapsed)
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
            pendingAlarmGraceRemainingMs = if (state.ringingGraceEndWallMs > 0L) {
                (state.ringingGraceEndWallMs - System.currentTimeMillis()).coerceAtLeast(0L)
            } else 0L,
        )
        repository.saveActiveSessionState(entity)
    }

    private fun updateOngoingNotificationLocked(state: ActiveSessionSnapshot, force: Boolean) {
        if (!state.isSessionActiveOrPaused) return
        val nowWall = System.currentTimeMillis()
        if (!force && nowWall - lastOngoingNotifWallMs < ONGOING_NOTIF_REFRESH_MS) return
        lastOngoingNotifWallMs = nowWall
        val notif = NotificationHelper.buildOngoingServiceNotification(
            context = context,
            snapshot = state,
            remainingMs = _liveRemainingMs.value,
            stopwatchMs = _liveStopwatchMs.value,
            graceRemainingSec = _graceRemainingSeconds.value,
        )
        NotificationHelper.notifyOngoingUpdate(context, notif)
    }

    /**
     * Schedules a Doze-immune AlarmClock wakeup (never stops when the phone screen turns off!).
     * Falls back cleanly only if the device blocks setAlarmClock.
     */
    private fun scheduleAlarmClock(triggerAtWallMs: Long, action: String, reqCode: Int) {
        if (triggerAtWallMs <= 0L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val operationPi = alarmPendingIntent(action, reqCode)
        val showPi = NotificationHelper.buildMainShowPendingIntent(context)
        val scheduledClock = runCatching {
            val info = AlarmManager.AlarmClockInfo(triggerAtWallMs, showPi)
            am.setAlarmClock(info, operationPi)
            true
        }.getOrDefault(false)

        if (!scheduledClock) {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else {
                true
            }
            runCatching {
                if (canExact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, operationPi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, operationPi)
                }
            }
        }
    }

    private fun cancelTimerAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(alarmPendingIntent(TimerAlarmReceiver.ACTION_TIMER_EXPIRED, REQ_CODE_TIMER_ALARM)) }
    }

    private fun cancelGraceAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(alarmPendingIntent(TimerAlarmReceiver.ACTION_GRACE_EXPIRED, REQ_CODE_GRACE_ALARM)) }
    }

    private fun cancelAllAlarms() {
        cancelTimerAlarm()
        cancelGraceAlarm()
    }

    private fun alarmPendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val REQ_CODE_TIMER_ALARM = 701
        private const val REQ_CODE_GRACE_ALARM = 702
        private const val ONGOING_NOTIF_REFRESH_MS = 15_000L
    }
}
