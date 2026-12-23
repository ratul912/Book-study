package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.JoyguruApplication
import com.example.data.ActiveSessionSnapshot
import com.example.data.ActiveTaskSnapshot
import com.example.data.AppSettings
import com.example.data.BookTimer
import com.example.data.DailyHistoryGroup
import com.example.data.FontScaleOption
import com.example.data.MalaType
import com.example.data.SadhanaCategory
import com.example.data.SadhanaTask
import com.example.data.TaskCompletion
import android.content.Context
import com.example.data.CloudSyncState
import com.example.data.ThemeMode
import com.example.service.TaskReminderScheduler
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signInWithGoogle
import com.example.ui.auth.signOutGoogle
import com.example.util.TimeUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Exact 5-tab navigation order: হোম, বই, টাস্ক, ইতিহাস, সেটিংস. */
enum class AppTab {
    HOME,
    BOOKS,
    TASKS,
    HISTORY,
    SETTINGS,
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JoyguruApplication
    private val repository = app.timerRepository
    private val taskRepository = app.taskRepository
    private val settingsRepository = app.settingsRepository
    private val cloudSync = app.cloudSyncRepository
    private val engine = app.sessionEngine
    private val taskEngine = app.taskEngine
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(firebaseAuth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    val cloudSyncState: StateFlow<CloudSyncState> = cloudSync.syncState

    // Cold-launch splash guard: never replays when returning from background or rotating.
    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Inside BOOKS tab, controls whether full SessionScreen or BooksScreen list is visible.
    private val _showSessionDetail = MutableStateFlow(false)
    val showSessionDetail: StateFlow<Boolean> = _showSessionDetail.asStateFlow()

    private val _todayDateKey = MutableStateFlow(TimeUtils.localDateKey())
    val todayDateKey: StateFlow<String> = _todayDateKey.asStateFlow()

    val timers: StateFlow<List<BookTimer>> = repository.timersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyGroups: StateFlow<List<DailyHistoryGroup>> = repository.historyGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySavedTotalMs: StateFlow<Long> = _todayDateKey
        .flatMapLatest { key -> repository.observeTodayTotal(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val tasks: StateFlow<List<SadhanaTask>> = taskRepository.tasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTaskCompletions: StateFlow<List<TaskCompletion>> = taskRepository.allCompletionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayTaskCompletions: StateFlow<List<TaskCompletion>> = _todayDateKey
        .flatMapLatest { key -> taskRepository.observeCompletionsForDate(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    // Book session live flows
    val sessionSnapshot: StateFlow<ActiveSessionSnapshot> = engine.snapshot
    val liveRemainingMs: StateFlow<Long> = engine.liveRemainingMs
    val liveStopwatchMs: StateFlow<Long> = engine.liveStopwatchMs
    val graceRemainingSeconds: StateFlow<Int> = engine.graceRemainingSeconds

    // Sadhana task live flows
    val activeTaskSnapshot: StateFlow<ActiveTaskSnapshot> = taskEngine.snapshot
    val liveTaskRemainingMs: StateFlow<Long> = taskEngine.liveRemainingMs
    val liveTaskElapsedMs: StateFlow<Long> = taskEngine.liveElapsedMs

    // Book editor sheet state
    private val _editorVisible = MutableStateFlow(false)
    val editorVisible: StateFlow<Boolean> = _editorVisible.asStateFlow()

    private val _editingTimer = MutableStateFlow<BookTimer?>(null)
    val editingTimer: StateFlow<BookTimer?> = _editingTimer.asStateFlow()

    // Task editor sheet state
    private val _taskEditorVisible = MutableStateFlow(false)
    val taskEditorVisible: StateFlow<Boolean> = _taskEditorVisible.asStateFlow()

    private val _editingTask = MutableStateFlow<SadhanaTask?>(null)
    val editingTask: StateFlow<SadhanaTask?> = _editingTask.asStateFlow()

    private val _preselectedTaskCategory = MutableStateFlow<SadhanaCategory?>(null)
    val preselectedTaskCategory: StateFlow<SadhanaCategory?> = _preselectedTaskCategory.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun finishSplash() {
        _showSplash.value = false
    }

    fun refreshLocalDate() {
        val nowKey = TimeUtils.localDateKey()
        if (_todayDateKey.value != nowKey) {
            _todayDateKey.value = nowKey
        }
    }

    fun syncTimersNow() {
        engine.syncNow()
        taskEngine.syncNow()
    }

    fun tryAutoSignIn(context: Context) {
        if (_currentUser.value != null) {
            syncCloudNow(silent = true)
            return
        }
        viewModelScope.launch {
            val user = attemptAutoSignIn(context)
            if (user != null) {
                _currentUser.value = user
                syncCloudNow(silent = true)
            }
        }
    }

    fun startGoogleSignIn(context: Context) {
        if (_authLoading.value) return
        _authLoading.value = true
        _authError.value = null
        viewModelScope.launch {
            val result = signInWithGoogle(context)
            _authLoading.value = false
            result.onSuccess { user ->
                _currentUser.value = user
                syncCloudNow(silent = false)
            }.onFailure { err ->
                _authError.value = err.message ?: "সাইন ইন করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            signOutGoogle(context)
            cloudSync.resetStateOnSignOut()
            _currentUser.value = null
            _authError.value = null
            _currentTab.value = AppTab.HOME
            _showSessionDetail.value = false
        }
    }

    fun syncCloudNow(silent: Boolean = false) {
        if (_currentUser.value == null) return
        viewModelScope.launch {
            val result = cloudSync.syncAllNow()
            if (!silent) {
                _toastMessage.value = if (result.isSuccess) {
                    "ক্লাউড সিঙ্ক সম্পন্ন হয়েছে"
                } else {
                    "সিঙ্ক করতে সমস্যা হয়েছে। ইন্টারনেট সংযোগ দেখুন।"
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab != AppTab.BOOKS) {
            _showSessionDetail.value = false
        }
    }

    fun openSessionDetail() {
        _currentTab.value = AppTab.BOOKS
        _showSessionDetail.value = true
    }

    fun closeSessionDetail() {
        _showSessionDetail.value = false
    }

    // ---- Book timer actions ----

    fun openAddTimer() {
        if (sessionSnapshot.value.isSessionActiveOrPaused) {
            _toastMessage.value = "সেশন চলাকালীন নতুন বই যোগ করা যাবে না।"
            return
        }
        _editingTimer.value = null
        _editorVisible.value = true
    }

    fun openEditTimer(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) {
            _toastMessage.value = "সেশন চলাকালীন বই সম্পাদনা করা যাবে না।"
            return
        }
        _editingTimer.value = timer
        _editorVisible.value = true
    }

    fun dismissEditor() {
        _editorVisible.value = false
        _editingTimer.value = null
    }

    fun saveTimer(
        bookName: String,
        durationMinutes: Int,
        author: String = "",
        totalPages: Int = 0,
        readPages: Int = 0,
    ) {
        val editing = _editingTimer.value
        viewModelScope.launch {
            if (editing == null) {
                val newId = repository.addTimer(bookName, durationMinutes, author, totalPages, readPages)
                repository.getTimerById(newId)?.let { cloudSync.pushBook(it) }
                _toastMessage.value = "বই যোগ হয়েছে: ${bookName.trim()}"
            } else {
                repository.updateTimer(editing.id, bookName, durationMinutes, author, totalPages, readPages)
                repository.getTimerById(editing.id)?.let { cloudSync.pushBook(it) }
                _toastMessage.value = "বইয়ের তথ্য আপডেট হয়েছে"
            }
            dismissEditor()
        }
    }

    fun deleteTimer(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch {
            repository.deleteTimer(timer.id)
            cloudSync.deleteBook(timer.createdAt)
            _toastMessage.value = "${timer.bookName} মুছে ফেলা হয়েছে"
        }
    }

    fun moveTimerUp(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch {
            repository.moveTimer(timer.id, -1)
            repository.getAllTimersOnce().forEach { cloudSync.pushBook(it) }
        }
    }

    fun moveTimerDown(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch {
            repository.moveTimer(timer.id, +1)
            repository.getAllTimersOnce().forEach { cloudSync.pushBook(it) }
        }
    }

    fun startSession() {
        val currentTimers = timers.value
        if (currentTimers.isEmpty()) {
            _toastMessage.value = "প্রথমে অন্তত একটি বইয়ের টাইমার যোগ করুন।"
            return
        }
        engine.startSession(currentTimers)
        _currentTab.value = AppTab.BOOKS
        _showSessionDetail.value = true
    }

    fun pauseSession() = engine.pauseSession()
    fun resumeSession() = engine.resumeSession()
    fun extendTimer(minutes: Int) = engine.extendCurrentTimer(minutes)
    fun stopAlarmOnly() = engine.stopAlarmOnly()
    fun stopSession() = engine.stopSessionAndSave()
    fun dismissCompletedSummary() {
        engine.dismissSummary()
        _showSessionDetail.value = false
        _currentTab.value = AppTab.HOME
    }

    fun clearSessionNotice() = engine.clearNotice()

    // ---- Sadhana task actions ----

    fun openAddTask(defaultCategory: SadhanaCategory? = null) {
        _editingTask.value = null
        _preselectedTaskCategory.value = defaultCategory
        _taskEditorVisible.value = true
    }

    fun openEditTask(task: SadhanaTask) {
        _editingTask.value = task
        _preselectedTaskCategory.value = null
        _taskEditorVisible.value = true
    }

    fun dismissTaskEditor() {
        _taskEditorVisible.value = false
        _editingTask.value = null
        _preselectedTaskCategory.value = null
    }

    fun saveTask(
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
        val editing = _editingTask.value
        viewModelScope.launch {
            val globallyEnabled = settings.value.taskRemindersEnabled
            if (editing == null) {
                val newId = taskRepository.addTask(
                    name = name,
                    category = category,
                    durationMinutes = durationMinutes,
                    timerEnabled = timerEnabled,
                    reminderEnabled = reminderEnabled,
                    reminderHour = reminderHour,
                    reminderMinute = reminderMinute,
                    mantraName = mantraName,
                    malaType = malaType,
                    malaCount = malaCount,
                )
                val saved = taskRepository.getTaskById(newId)
                if (saved != null) {
                    TaskReminderScheduler.scheduleForTask(app, saved, globallyEnabled)
                    cloudSync.pushTask(saved)
                }
                _toastMessage.value = "টাস্ক যোগ হয়েছে: ${name.trim()}"
            } else {
                taskRepository.updateTask(
                    id = editing.id,
                    name = name,
                    category = category,
                    durationMinutes = durationMinutes,
                    timerEnabled = timerEnabled,
                    reminderEnabled = reminderEnabled,
                    reminderHour = reminderHour,
                    reminderMinute = reminderMinute,
                    mantraName = mantraName,
                    malaType = malaType,
                    malaCount = malaCount,
                )
                val updated = taskRepository.getTaskById(editing.id)
                if (updated != null) {
                    TaskReminderScheduler.scheduleForTask(app, updated, globallyEnabled)
                    cloudSync.pushTask(updated)
                }
                _toastMessage.value = "টাস্ক আপডেট হয়েছে"
            }
            dismissTaskEditor()
        }
    }

    fun deleteTask(task: SadhanaTask) {
        viewModelScope.launch {
            TaskReminderScheduler.cancelForTask(app, task.id)
            taskRepository.deleteTask(task.id)
            cloudSync.deleteTask(task.createdAt)
            if (activeTaskSnapshot.value.isActiveOrPaused && activeTaskSnapshot.value.taskId == task.id) {
                taskEngine.cancelTask()
            }
            _toastMessage.value = "${task.name} মুছে ফেলা হয়েছে"
        }
    }

    fun startTask(task: SadhanaTask) {
        taskEngine.startTask(task)
    }

    fun pauseTask() = taskEngine.pauseTask()
    fun resumeTask() = taskEngine.resumeTask()
    fun incrementMala() = taskEngine.incrementMala()
    fun decrementMala() = taskEngine.decrementMala()
    fun finishTask() = taskEngine.finishTask()
    fun cancelActiveTask() = taskEngine.cancelTask()
    fun quickCompleteTask(task: SadhanaTask) = taskEngine.quickCompleteTask(task)
    fun clearTaskNotice() = taskEngine.clearNotice()

    fun clearToastMessage() {
        _toastMessage.value = null
    }

    // ---- Settings actions ----

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAlarmSoundEnabled(enabled)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setAlarmTone(uri: String?, title: String) {
        viewModelScope.launch {
            settingsRepository.setAlarmTone(uri, title)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setVibrationEnabled(enabled)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setAutoAdvanceBehavior(enabled: Boolean, seconds: Int) {
        viewModelScope.launch {
            settingsRepository.setAutoAdvanceBehavior(enabled, seconds)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setFontScale(scale: FontScaleOption) {
        viewModelScope.launch {
            settingsRepository.setFontScale(scale)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun setTaskRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTaskRemindersEnabled(enabled)
            TaskReminderScheduler.rescheduleAll(app, tasks.value, enabled)
            cloudSync.pushPreferences(settingsRepository.getSettingsOnce())
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            taskRepository.clearAllCompletions()
            cloudSync.clearAllCloudHistory()
            _toastMessage.value = "সব ইতিহাস মুছে ফেলা হয়েছে"
        }
    }
}
