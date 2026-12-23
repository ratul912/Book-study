package com.example.data

import com.example.util.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TaskRepository(
    private val taskDao: SadhanaTaskDao,
    private val completionDao: TaskCompletionDao,
    private val activeTaskDao: ActiveTaskDao,
) {
    val tasksFlow: Flow<List<SadhanaTask>> = taskDao.observeAllTasks().map { list ->
        list.map { it.toDomain() }
    }

    val allCompletionsFlow: Flow<List<TaskCompletion>> =
        completionDao.observeAllCompletions().map { list ->
            list.map { it.toDomain() }
        }

    fun observeCompletionsForDate(dateKey: String = TimeUtils.localDateKey()): Flow<List<TaskCompletion>> =
        completionDao.observeCompletionsForDate(dateKey).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getAllTasksOnce(): List<SadhanaTask> =
        taskDao.getAllTasksOnce().map { it.toDomain() }

    suspend fun getTaskById(id: Long): SadhanaTask? =
        taskDao.getTaskById(id)?.toDomain()

    suspend fun addTask(
        name: String,
        category: SadhanaCategory,
        durationMinutes: Int,
        timerEnabled: Boolean,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        mantraName: String,
        malaType: MalaType,
        malaCount: Int,
    ): Long {
        val nextOrder = taskDao.getMaxSortOrder() + 1
        val now = System.currentTimeMillis()
        return taskDao.insert(
            SadhanaTaskEntity(
                name = name.trim(),
                category = category.name,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                timerEnabled = timerEnabled,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour.coerceIn(0, 23),
                reminderMinute = reminderMinute.coerceIn(0, 59),
                mantraName = mantraName.trim(),
                malaType = malaType.beadsPerMala,
                malaCount = malaCount.coerceAtLeast(1),
                sortOrder = nextOrder,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun updateTask(
        id: Long,
        name: String,
        category: SadhanaCategory,
        durationMinutes: Int,
        timerEnabled: Boolean,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        mantraName: String,
        malaType: MalaType,
        malaCount: Int,
    ) {
        val existing = taskDao.getTaskById(id) ?: return
        taskDao.update(
            existing.copy(
                name = name.trim(),
                category = category.name,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                timerEnabled = timerEnabled,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour.coerceIn(0, 23),
                reminderMinute = reminderMinute.coerceIn(0, 59),
                mantraName = mantraName.trim(),
                malaType = malaType.beadsPerMala,
                malaCount = malaCount.coerceAtLeast(1),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteTask(id: Long) {
        taskDao.deleteById(id)
    }

    suspend fun saveCompletion(completion: TaskCompletion): Long {
        return completionDao.insert(
            TaskCompletionEntity(
                taskId = completion.taskId,
                taskName = completion.taskName,
                category = completion.category.name,
                localDateKey = completion.localDateKey,
                completedAtMs = completion.completedAtMs,
                durationMs = completion.durationMs.coerceAtLeast(0L),
                japaCount = completion.japaCount.coerceAtLeast(0),
                malaType = completion.malaType.beadsPerMala,
                malaCount = completion.malaCount.coerceAtLeast(0),
            )
        )
    }

    suspend fun clearAllCompletions() {
        completionDao.clearAll()
    }

    suspend fun saveActiveTaskState(state: ActiveTaskEntity) {
        activeTaskDao.saveActiveTask(state)
    }

    suspend fun getActiveTaskState(): ActiveTaskEntity? =
        activeTaskDao.getActiveTask()

    suspend fun clearActiveTaskState() {
        activeTaskDao.clearActiveTask()
    }

    suspend fun getAllCompletionsOnce(): List<TaskCompletion> =
        completionDao.getAllCompletionsOnce().map { it.toDomain() }

    suspend fun upsertTaskFromCloud(task: SadhanaTask) {
        val existing = taskDao.getTaskByCreatedAt(task.createdAt)
        if (existing == null) {
            taskDao.insert(
                SadhanaTaskEntity(
                    name = task.name.trim(),
                    category = task.category.name,
                    durationMinutes = task.durationMinutes.coerceAtLeast(1),
                    timerEnabled = task.timerEnabled,
                    reminderEnabled = task.reminderEnabled,
                    reminderHour = task.reminderHour.coerceIn(0, 23),
                    reminderMinute = task.reminderMinute.coerceIn(0, 59),
                    mantraName = task.mantraName.trim(),
                    malaType = task.malaType.beadsPerMala,
                    malaCount = task.malaCount.coerceAtLeast(1),
                    sortOrder = task.sortOrder.coerceAtLeast(0),
                    createdAt = task.createdAt,
                    updatedAt = task.updatedAt,
                )
            )
        } else if (task.updatedAt > existing.updatedAt) {
            taskDao.update(
                existing.copy(
                    name = task.name.trim(),
                    category = task.category.name,
                    durationMinutes = task.durationMinutes.coerceAtLeast(1),
                    timerEnabled = task.timerEnabled,
                    reminderEnabled = task.reminderEnabled,
                    reminderHour = task.reminderHour.coerceIn(0, 23),
                    reminderMinute = task.reminderMinute.coerceIn(0, 59),
                    mantraName = task.mantraName.trim(),
                    malaType = task.malaType.beadsPerMala,
                    malaCount = task.malaCount.coerceAtLeast(1),
                    sortOrder = task.sortOrder.coerceAtLeast(0),
                    updatedAt = task.updatedAt,
                )
            )
        }
    }

    suspend fun upsertCompletionFromCloud(completion: TaskCompletion) {
        val existing = completionDao.getCompletionByCompletedAt(completion.completedAtMs)
        if (existing != null) return
        completionDao.insert(
            TaskCompletionEntity(
                taskId = completion.taskId,
                taskName = completion.taskName,
                category = completion.category.name,
                localDateKey = completion.localDateKey,
                completedAtMs = completion.completedAtMs,
                durationMs = completion.durationMs.coerceAtLeast(0L),
                japaCount = completion.japaCount.coerceAtLeast(0),
                malaType = completion.malaType.beadsPerMala,
                malaCount = completion.malaCount.coerceAtLeast(0),
            )
        )
    }

    private fun SadhanaTaskEntity.toDomain() = SadhanaTask(
        id = id,
        name = name,
        category = runCatching { SadhanaCategory.valueOf(category) }.getOrDefault(SadhanaCategory.MEDITATION),
        durationMinutes = durationMinutes,
        timerEnabled = timerEnabled,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        mantraName = mantraName,
        malaType = MalaType.fromBeads(malaType),
        malaCount = malaCount.coerceAtLeast(1),
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun TaskCompletionEntity.toDomain() = TaskCompletion(
        id = id,
        taskId = taskId,
        taskName = taskName,
        category = runCatching { SadhanaCategory.valueOf(category) }.getOrDefault(SadhanaCategory.MEDITATION),
        localDateKey = localDateKey,
        completedAtMs = completedAtMs,
        durationMs = durationMs,
        japaCount = japaCount,
        malaType = MalaType.fromBeads(malaType),
        malaCount = malaCount,
    )
}
