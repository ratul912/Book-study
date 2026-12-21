package com.example.data

import com.example.util.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TimerRepository(
    private val bookTimerDao: BookTimerDao,
    private val historyDao: SessionHistoryDao,
    private val activeSessionDao: ActiveSessionDao,
) {
    val timersFlow: Flow<List<BookTimer>> = bookTimerDao.observeAllTimers().map { list ->
        list.map { it.toDomain() }
    }

    val historyGroupsFlow: Flow<List<DailyHistoryGroup>> =
        historyDao.observeAllSessionsWithItems().map { rows ->
            rows.map { row ->
                SessionHistoryItem(
                    id = row.session.id,
                    localDateKey = row.session.localDateKey,
                    startedAtMs = row.session.startedAtMs,
                    endedAtMs = row.session.endedAtMs,
                    totalReadMs = row.session.totalReadMs,
                    completedCount = row.session.completedCount,
                    totalCount = row.session.totalCount,
                    items = row.items.sortedBy { it.sortOrder }.map { item ->
                        SessionTimerDetail(
                            bookName = item.bookName,
                            plannedMinutes = item.plannedMinutes,
                            actualReadMs = item.actualReadMs,
                            extensionsUsed = item.extensionsUsed,
                            completed = item.completed,
                        )
                    },
                )
            }.groupBy { it.localDateKey }
                .entries
                .sortedByDescending { it.key }
                .map { (dateKey, sessions) ->
                    DailyHistoryGroup(
                        localDateKey = dateKey,
                        totalReadMs = sessions.sumOf { it.totalReadMs },
                        sessions = sessions.sortedByDescending { it.startedAtMs },
                    )
                }
        }

    fun observeTodayTotal(dateKey: String = TimeUtils.localDateKey()): Flow<Long> =
        historyDao.observeTotalForDate(dateKey)

    suspend fun getAllTimersOnce(): List<BookTimer> =
        bookTimerDao.getAllTimersOnce().map { it.toDomain() }

    suspend fun addTimer(bookName: String, durationMinutes: Int): Long {
        val nextOrder = bookTimerDao.getMaxSortOrder() + 1
        val now = System.currentTimeMillis()
        return bookTimerDao.insert(
            BookTimerEntity(
                bookName = bookName.trim(),
                durationMinutes = durationMinutes,
                sortOrder = nextOrder,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun updateTimer(id: Long, bookName: String, durationMinutes: Int) {
        val existing = bookTimerDao.getTimerById(id) ?: return
        bookTimerDao.update(
            existing.copy(
                bookName = bookName.trim(),
                durationMinutes = durationMinutes,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteTimer(id: Long) {
        bookTimerDao.deleteById(id)
        normalizeSortOrder()
    }

    suspend fun moveTimer(id: Long, direction: Int) {
        val current = bookTimerDao.getAllTimersOnce().toMutableList()
        val index = current.indexOfFirst { it.id == id }
        val target = index + direction
        if (index == -1 || target !in current.indices) return
        val item = current.removeAt(index)
        current.add(target, item)
        val reindexed = current.mapIndexed { idx, entity ->
            entity.copy(sortOrder = idx)
        }
        bookTimerDao.updateAll(reindexed)
    }

    private suspend fun normalizeSortOrder() {
        val current = bookTimerDao.getAllTimersOnce()
        val reindexed = current.mapIndexed { idx, entity ->
            entity.copy(sortOrder = idx)
        }
        if (reindexed.isNotEmpty()) {
            bookTimerDao.updateAll(reindexed)
        }
    }

    suspend fun saveCompletedSession(summary: CompletedSessionSummary) {
        val dateKey = TimeUtils.localDateKey(summary.startedAtMs)
        val sessionId = historyDao.insertSession(
            ReadingSessionEntity(
                localDateKey = dateKey,
                startedAtMs = summary.startedAtMs,
                endedAtMs = summary.endedAtMs,
                totalReadMs = summary.totalReadMs,
                completedCount = summary.completedBooksCount,
                totalCount = summary.totalBooksCount,
            )
        )
        val itemEntities = summary.items.mapIndexed { idx, detail ->
            SessionItemEntity(
                sessionId = sessionId,
                bookName = detail.bookName,
                plannedMinutes = detail.plannedMinutes,
                actualReadMs = detail.actualReadMs,
                extensionsUsed = detail.extensionsUsed,
                completed = detail.completed,
                sortOrder = idx,
            )
        }
        if (itemEntities.isNotEmpty()) {
            historyDao.insertItems(itemEntities)
        }
    }

    suspend fun clearAllHistory() {
        historyDao.clearAllSessions()
    }

    suspend fun saveActiveSessionState(state: ActiveSessionEntity) {
        activeSessionDao.saveActiveSession(state)
    }

    suspend fun getActiveSessionState(): ActiveSessionEntity? =
        activeSessionDao.getActiveSession()

    suspend fun clearActiveSessionState() {
        activeSessionDao.clearActiveSession()
    }

    private fun BookTimerEntity.toDomain() = BookTimer(
        id = id,
        bookName = bookName,
        durationMinutes = durationMinutes,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
