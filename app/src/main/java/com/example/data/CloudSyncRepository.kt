package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

enum class CloudSyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    ERROR,
}

data class CloudSyncState(
    val status: CloudSyncStatus = CloudSyncStatus.IDLE,
    val lastSyncedAtMs: Long = 0L,
    val lastErrorBn: String? = null,
)

class CloudSyncRepository(
    context: Context,
    private val timerRepository: TimerRepository,
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
) {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    private val _syncState = MutableStateFlow(CloudSyncState())
    val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("ক্লাউড সিঙ্কের জন্য Google দিয়ে সাইন ইন করা প্রয়োজন।")

    private fun bookDocId(createdAtMs: Long): String = "b_${createdAtMs.coerceAtLeast(1L)}"
    private fun sessionDocId(startedAtMs: Long): String = "s_${startedAtMs.coerceAtLeast(1L)}"
    private fun taskDocId(createdAtMs: Long): String = "t_${createdAtMs.coerceAtLeast(1L)}"
    private fun completionDocId(completedAtMs: Long): String = "c_${completedAtMs.coerceAtLeast(1L)}"

    fun resetStateOnSignOut() {
        _syncState.value = CloudSyncState()
    }

    suspend fun syncAllNow(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Signed out"))
        _syncState.value = _syncState.value.copy(status = CloudSyncStatus.SYNCING, lastErrorBn = null)
        return try {
            // 1. Pull remote records and merge into Room
            pullBooks(uid)
            pullSessions(uid)
            pullTasks(uid)
            pullCompletions(uid)
            pullPreferences(uid)

            // 2. Push all local records back so anything added offline is uploaded
            timerRepository.getAllTimersOnce().forEach { pushBookInternal(uid, it) }
            timerRepository.getAllSessionsOnce().forEach { pushSessionInternal(uid, it) }
            taskRepository.getAllTasksOnce().forEach { pushTaskInternal(uid, it) }
            taskRepository.getAllCompletionsOnce().forEach { pushCompletionInternal(uid, it) }
            pushPreferencesInternal(uid, settingsRepository.getSettingsOnce())

            _syncState.value = CloudSyncState(
                status = CloudSyncStatus.SYNCED,
                lastSyncedAtMs = System.currentTimeMillis(),
                lastErrorBn = null,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            if (e.cause is FirebaseFirestoreException) {
                handleFirestoreError(e, OperationType.LIST, "users/$uid")
                _syncState.value = _syncState.value.copy(
                    status = CloudSyncStatus.ERROR,
                    lastErrorBn = "ক্লাউড সিঙ্ক ব্যর্থ হয়েছে।",
                )
                return Result.failure(e)
            }
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            _syncState.value = _syncState.value.copy(
                status = CloudSyncStatus.ERROR,
                lastErrorBn = "ইন্টারনেট সংযোগ বা ক্লাউড সিঙ্কে সমস্যা হয়েছে।",
            )
            Result.failure(e)
        }
    }

    suspend fun pushBook(timer: BookTimer): Result<Unit> = runCatchingMutation("users") {
        val uid = requireUserId()
        pushBookInternal(uid, timer)
        markSynced()
    }

    suspend fun deleteBook(createdAtMs: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/books/${bookDocId(createdAtMs)}"
        return try {
            db.document(path).delete().await()
            markSynced()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSession(summary: CompletedSessionSummary): Result<Unit> = runCatchingMutation("sessions") {
        val uid = requireUserId()
        val item = SessionHistoryItem(
            id = 0L,
            localDateKey = com.example.util.TimeUtils.localDateKey(summary.startedAtMs),
            startedAtMs = summary.startedAtMs,
            endedAtMs = summary.endedAtMs,
            totalReadMs = summary.totalReadMs,
            completedCount = summary.completedBooksCount,
            totalCount = summary.totalBooksCount,
            items = summary.items,
        )
        pushSessionInternal(uid, item)
        markSynced()
    }

    suspend fun pushTask(task: SadhanaTask): Result<Unit> = runCatchingMutation("tasks") {
        val uid = requireUserId()
        pushTaskInternal(uid, task)
        markSynced()
    }

    suspend fun deleteTask(createdAtMs: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/tasks/${taskDocId(createdAtMs)}"
        return try {
            db.document(path).delete().await()
            markSynced()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushTaskCompletion(completion: TaskCompletion): Result<Unit> =
        runCatchingMutation("taskCompletions") {
            val uid = requireUserId()
            pushCompletionInternal(uid, completion)
            markSynced()
        }

    suspend fun pushPreferences(settings: AppSettings): Result<Unit> = runCatchingMutation("preferences") {
        val uid = requireUserId()
        pushPreferencesInternal(uid, settings)
        markSynced()
    }

    suspend fun clearAllCloudHistory(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val sessionsPath = "users/$uid/sessions"
            val sessionsSnap = db.collection(sessionsPath).get().await()
            sessionsSnap.documents.forEach { it.reference.delete().await() }

            val compPath = "users/$uid/taskCompletions"
            val compSnap = db.collection(compPath).get().await()
            compSnap.documents.forEach { it.reference.delete().await() }

            markSynced()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/history")
            Result.failure(e)
        }
    }

    // ---- Internal push helpers ----

    private suspend fun pushBookInternal(uid: String, timer: BookTimer) {
        val docRef = db.collection("users/$uid/books").document(bookDocId(timer.createdAt))
        val safeName = timer.bookName.trim().take(150).ifEmpty { "বই" }
        val safeAuthor = timer.author.trim().take(150)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val data = mapOf(
                "userId" to uid,
                "bookName" to safeName,
                "durationMinutes" to timer.durationMinutes.coerceIn(1, 1440),
                "author" to safeAuthor,
                "totalPages" to timer.totalPages.coerceIn(0, 50000),
                "readPages" to timer.readPages.coerceIn(0, 50000),
                "sortOrder" to timer.sortOrder.coerceIn(0, 10000),
                "localCreatedAtMs" to timer.createdAt.coerceAtLeast(1L),
                "localUpdatedAtMs" to timer.updatedAt.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(data).await()
        } else {
            val remoteUpdated = snap.getLong("localUpdatedAtMs") ?: 0L
            if (timer.updatedAt >= remoteUpdated) {
                val updates = mapOf(
                    "bookName" to safeName,
                    "durationMinutes" to timer.durationMinutes.coerceIn(1, 1440),
                    "author" to safeAuthor,
                    "totalPages" to timer.totalPages.coerceIn(0, 50000),
                    "readPages" to timer.readPages.coerceIn(0, 50000),
                    "sortOrder" to timer.sortOrder.coerceIn(0, 10000),
                    "localUpdatedAtMs" to timer.updatedAt.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
        }
    }

    private suspend fun pushSessionInternal(uid: String, session: SessionHistoryItem) {
        val docRef = db.collection("users/$uid/sessions").document(sessionDocId(session.startedAtMs))
        val snap = docRef.get().await()
        if (snap.exists()) return
        val itemsList = session.items.take(100).map { d ->
            mapOf(
                "bookName" to d.bookName.take(150),
                "plannedMinutes" to d.plannedMinutes.coerceIn(0, 1440),
                "actualReadMs" to d.actualReadMs.coerceAtLeast(0L),
                "extensionsUsed" to d.extensionsUsed.coerceIn(0, 10),
                "completed" to d.completed,
            )
        }
        val data = mapOf(
            "userId" to uid,
            "localDateKey" to session.localDateKey.take(10),
            "startedAtMs" to session.startedAtMs.coerceAtLeast(1L),
            "endedAtMs" to session.endedAtMs.coerceAtLeast(0L),
            "totalReadMs" to session.totalReadMs.coerceAtLeast(0L),
            "completedCount" to session.completedCount.coerceIn(0, 1000),
            "totalCount" to session.totalCount.coerceIn(0, 1000),
            "items" to itemsList,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(data).await()
    }

    private suspend fun pushTaskInternal(uid: String, task: SadhanaTask) {
        val docRef = db.collection("users/$uid/tasks").document(taskDocId(task.createdAt))
        val safeName = task.name.trim().take(150).ifEmpty { "টাস্ক" }
        val safeMantra = task.mantraName.trim().take(150)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val data = mapOf(
                "userId" to uid,
                "name" to safeName,
                "category" to task.category.name,
                "durationMinutes" to task.durationMinutes.coerceIn(1, 1440),
                "timerEnabled" to task.timerEnabled,
                "reminderEnabled" to task.reminderEnabled,
                "reminderHour" to task.reminderHour.coerceIn(0, 23),
                "reminderMinute" to task.reminderMinute.coerceIn(0, 59),
                "mantraName" to safeMantra,
                "malaType" to task.malaType.beadsPerMala,
                "malaCount" to task.malaCount.coerceIn(1, 10000),
                "sortOrder" to task.sortOrder.coerceIn(0, 10000),
                "localCreatedAtMs" to task.createdAt.coerceAtLeast(1L),
                "localUpdatedAtMs" to task.updatedAt.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(data).await()
        } else {
            val remoteUpdated = snap.getLong("localUpdatedAtMs") ?: 0L
            if (task.updatedAt >= remoteUpdated) {
                val updates = mapOf(
                    "name" to safeName,
                    "category" to task.category.name,
                    "durationMinutes" to task.durationMinutes.coerceIn(1, 1440),
                    "timerEnabled" to task.timerEnabled,
                    "reminderEnabled" to task.reminderEnabled,
                    "reminderHour" to task.reminderHour.coerceIn(0, 23),
                    "reminderMinute" to task.reminderMinute.coerceIn(0, 59),
                    "mantraName" to safeMantra,
                    "malaType" to task.malaType.beadsPerMala,
                    "malaCount" to task.malaCount.coerceIn(1, 10000),
                    "sortOrder" to task.sortOrder.coerceIn(0, 10000),
                    "localUpdatedAtMs" to task.updatedAt.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
        }
    }

    private suspend fun pushCompletionInternal(uid: String, completion: TaskCompletion) {
        val docRef = db.collection("users/$uid/taskCompletions")
            .document(completionDocId(completion.completedAtMs))
        val snap = docRef.get().await()
        if (snap.exists()) return
        val data = mapOf(
            "userId" to uid,
            "taskName" to completion.taskName.trim().take(150).ifEmpty { "টাস্ক" },
            "category" to completion.category.name,
            "localDateKey" to completion.localDateKey.take(10),
            "completedAtMs" to completion.completedAtMs.coerceAtLeast(1L),
            "durationMs" to completion.durationMs.coerceAtLeast(0L),
            "japaCount" to completion.japaCount.coerceAtLeast(0),
            "malaType" to completion.malaType.beadsPerMala,
            "malaCount" to completion.malaCount.coerceIn(0, 10000),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(data).await()
    }

    private suspend fun pushPreferencesInternal(uid: String, settings: AppSettings) {
        val docRef = db.collection("users/$uid/preferences").document("app")
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val data = mapOf(
                "userId" to uid,
                "alarmSoundEnabled" to settings.alarmSoundEnabled,
                "alarmToneTitle" to settings.alarmToneTitle.take(120),
                "vibrationEnabled" to settings.vibrationEnabled,
                "autoAdvanceEnabled" to settings.autoAdvanceEnabled,
                "autoAdvanceSeconds" to settings.autoAdvanceSeconds.coerceIn(5, 300),
                "themeMode" to settings.themeMode.name,
                "fontScale" to settings.fontScale.name,
                "taskRemindersEnabled" to settings.taskRemindersEnabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(data).await()
        } else {
            val updates = mapOf(
                "alarmSoundEnabled" to settings.alarmSoundEnabled,
                "alarmToneTitle" to settings.alarmToneTitle.take(120),
                "vibrationEnabled" to settings.vibrationEnabled,
                "autoAdvanceEnabled" to settings.autoAdvanceEnabled,
                "autoAdvanceSeconds" to settings.autoAdvanceSeconds.coerceIn(5, 300),
                "themeMode" to settings.themeMode.name,
                "fontScale" to settings.fontScale.name,
                "taskRemindersEnabled" to settings.taskRemindersEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
        }
    }

    // ---- Internal pull helpers ----

    private suspend fun pullBooks(uid: String) {
        val snap = db.collection("users/$uid/books").get(
            // default server-then-cache read
        ).await()
        snap.documents.forEach { doc ->
            val model = doc.toObject(CloudBookTimer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@forEach
            if (model.bookName.isBlank() || model.localCreatedAtMs <= 0L) return@forEach
            timerRepository.upsertTimerFromCloud(
                BookTimer(
                    bookName = model.bookName,
                    durationMinutes = model.durationMinutes.coerceAtLeast(1),
                    author = model.author,
                    totalPages = model.totalPages,
                    readPages = model.readPages,
                    sortOrder = model.sortOrder,
                    createdAt = model.localCreatedAtMs,
                    updatedAt = model.localUpdatedAtMs,
                )
            )
        }
    }

    private suspend fun pullSessions(uid: String) {
        val snap = db.collection("users/$uid/sessions").get().await()
        snap.documents.forEach { doc ->
            val raw = doc.data ?: return@forEach
            val startedAtMs = (raw["startedAtMs"] as? Number)?.toLong() ?: return@forEach
            val localDateKey = raw["localDateKey"] as? String ?: return@forEach
            @Suppress("UNCHECKED_CAST")
            val rawItems = (raw["items"] as? List<Map<String, Any>>) ?: emptyList()
            val details = rawItems.map { item ->
                SessionTimerDetail(
                    bookName = (item["bookName"] as? String) ?: "",
                    plannedMinutes = (item["plannedMinutes"] as? Number)?.toInt() ?: 0,
                    actualReadMs = (item["actualReadMs"] as? Number)?.toLong() ?: 0L,
                    extensionsUsed = (item["extensionsUsed"] as? Number)?.toInt() ?: 0,
                    completed = (item["completed"] as? Boolean) ?: false,
                )
            }
            timerRepository.upsertSessionFromCloud(
                SessionHistoryItem(
                    id = 0L,
                    localDateKey = localDateKey,
                    startedAtMs = startedAtMs,
                    endedAtMs = (raw["endedAtMs"] as? Number)?.toLong() ?: startedAtMs,
                    totalReadMs = (raw["totalReadMs"] as? Number)?.toLong() ?: 0L,
                    completedCount = (raw["completedCount"] as? Number)?.toInt() ?: 0,
                    totalCount = (raw["totalCount"] as? Number)?.toInt() ?: details.size,
                    items = details,
                )
            )
        }
    }

    private suspend fun pullTasks(uid: String) {
        val snap = db.collection("users/$uid/tasks").get().await()
        snap.documents.forEach { doc ->
            val model = doc.toObject(CloudSadhanaTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@forEach
            if (model.name.isBlank() || model.localCreatedAtMs <= 0L) return@forEach
            val cat = runCatching { SadhanaCategory.valueOf(model.category) }
                .getOrDefault(SadhanaCategory.MEDITATION)
            taskRepository.upsertTaskFromCloud(
                SadhanaTask(
                    name = model.name,
                    category = cat,
                    durationMinutes = model.durationMinutes.coerceAtLeast(1),
                    timerEnabled = model.timerEnabled,
                    reminderEnabled = model.reminderEnabled,
                    reminderHour = model.reminderHour,
                    reminderMinute = model.reminderMinute,
                    mantraName = model.mantraName,
                    malaType = MalaType.fromBeads(model.malaType),
                    malaCount = model.malaCount.coerceAtLeast(1),
                    sortOrder = model.sortOrder,
                    createdAt = model.localCreatedAtMs,
                    updatedAt = model.localUpdatedAtMs,
                )
            )
        }
    }

    private suspend fun pullCompletions(uid: String) {
        val snap = db.collection("users/$uid/taskCompletions").get().await()
        snap.documents.forEach { doc ->
            val model = doc.toObject(CloudTaskCompletion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@forEach
            if (model.completedAtMs <= 0L || model.localDateKey.isBlank()) return@forEach
            val cat = runCatching { SadhanaCategory.valueOf(model.category) }
                .getOrDefault(SadhanaCategory.MEDITATION)
            taskRepository.upsertCompletionFromCloud(
                TaskCompletion(
                    taskId = 0L,
                    taskName = model.taskName,
                    category = cat,
                    localDateKey = model.localDateKey,
                    completedAtMs = model.completedAtMs,
                    durationMs = model.durationMs,
                    japaCount = model.japaCount,
                    malaType = MalaType.fromBeads(model.malaType),
                    malaCount = model.malaCount,
                )
            )
        }
    }

    private suspend fun pullPreferences(uid: String) {
        val snap = db.collection("users/$uid/preferences").document("app").get().await()
        val model = snap.toObject(CloudAppPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return
        settingsRepository.setAlarmSoundEnabled(model.alarmSoundEnabled)
        settingsRepository.setVibrationEnabled(model.vibrationEnabled)
        settingsRepository.setAutoAdvanceBehavior(model.autoAdvanceEnabled, model.autoAdvanceSeconds)
        settingsRepository.setTaskRemindersEnabled(model.taskRemindersEnabled)
        runCatching { ThemeMode.valueOf(model.themeMode) }.getOrNull()?.let {
            settingsRepository.setThemeMode(it)
        }
        runCatching { FontScaleOption.valueOf(model.fontScale) }.getOrNull()?.let {
            settingsRepository.setFontScale(it)
        }
    }

    private suspend fun runCatchingMutation(
        label: String,
        block: suspend () -> Unit,
    ): Result<Unit> {
        if (auth.currentUser == null) return Result.success(Unit)
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, label)
            _syncState.value = _syncState.value.copy(
                status = CloudSyncStatus.ERROR,
                lastErrorBn = "ক্লাউড সিঙ্ক ব্যর্থ হয়েছে।",
            )
            Result.failure(e)
        }
    }

    private fun markSynced() {
        _syncState.value = CloudSyncState(
            status = CloudSyncStatus.SYNCED,
            lastSyncedAtMs = System.currentTimeMillis(),
            lastErrorBn = null,
        )
    }
}
