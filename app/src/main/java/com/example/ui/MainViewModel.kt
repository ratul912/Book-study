package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.JoyguruApplication
import com.example.data.ActiveSessionSnapshot
import com.example.data.AppSettings
import com.example.data.BookTimer
import com.example.data.DailyHistoryGroup
import com.example.util.TimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    HOME,
    SESSION,
    HISTORY,
    SETTINGS,
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JoyguruApplication
    private val repository = app.timerRepository
    private val settingsRepository = app.settingsRepository
    private val engine = app.sessionEngine

    // Cold-launch splash guard: never replays when returning from background or rotating.
    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _todayDateKey = MutableStateFlow(TimeUtils.localDateKey())

    val timers: StateFlow<List<BookTimer>> = repository.timersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyGroups: StateFlow<List<DailyHistoryGroup>> = repository.historyGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySavedTotalMs: StateFlow<Long> = _todayDateKey
        .flatMapLatest { key -> repository.observeTodayTotal(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val sessionSnapshot: StateFlow<ActiveSessionSnapshot> = engine.snapshot
    val liveRemainingMs: StateFlow<Long> = engine.liveRemainingMs
    val liveStopwatchMs: StateFlow<Long> = engine.liveStopwatchMs
    val graceRemainingSeconds: StateFlow<Int> = engine.graceRemainingSeconds

    private val _editorVisible = MutableStateFlow(false)
    val editorVisible: StateFlow<Boolean> = _editorVisible.asStateFlow()

    private val _editingTimer = MutableStateFlow<BookTimer?>(null)
    val editingTimer: StateFlow<BookTimer?> = _editingTimer.asStateFlow()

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

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun openAddTimer() {
        if (sessionSnapshot.value.isSessionActiveOrPaused) {
            _toastMessage.value = "সেশন চলাকালীন নতুন টাইমার যোগ করা যাবে না।"
            return
        }
        _editingTimer.value = null
        _editorVisible.value = true
    }

    fun openEditTimer(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) {
            _toastMessage.value = "সেশন চলাকালীন টাইমার সম্পাদনা করা যাবে না।"
            return
        }
        _editingTimer.value = timer
        _editorVisible.value = true
    }

    fun dismissEditor() {
        _editorVisible.value = false
        _editingTimer.value = null
    }

    fun saveTimer(bookName: String, durationMinutes: Int) {
        val editing = _editingTimer.value
        viewModelScope.launch {
            if (editing == null) {
                repository.addTimer(bookName, durationMinutes)
                _toastMessage.value = "টাইমার যোগ হয়েছে: ${bookName.trim()}"
            } else {
                repository.updateTimer(editing.id, bookName, durationMinutes)
                _toastMessage.value = "টাইমার আপডেট হয়েছে"
            }
            dismissEditor()
        }
    }

    fun deleteTimer(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch {
            repository.deleteTimer(timer.id)
            _toastMessage.value = "${timer.bookName} মুছে ফেলা হয়েছে"
        }
    }

    fun moveTimerUp(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch { repository.moveTimer(timer.id, -1) }
    }

    fun moveTimerDown(timer: BookTimer) {
        if (sessionSnapshot.value.isSessionActiveOrPaused) return
        viewModelScope.launch { repository.moveTimer(timer.id, +1) }
    }

    fun startSession() {
        val currentTimers = timers.value
        if (currentTimers.isEmpty()) {
            _toastMessage.value = "প্রথমে অন্তত একটি বইয়ের টাইমার যোগ করুন।"
            return
        }
        engine.startSession(currentTimers)
        _currentTab.value = AppTab.SESSION
    }

    fun pauseSession() = engine.pauseSession()
    fun resumeSession() = engine.resumeSession()
    fun extendTimer(minutes: Int) = engine.extendCurrentTimer(minutes)
    fun stopAlarmOnly() = engine.stopAlarmOnly()
    fun advanceToNext() = engine.advanceNow()
    fun stopSession() = engine.stopSessionAndSave()
    fun dismissCompletedSummary() {
        engine.dismissSummary()
        _currentTab.value = AppTab.HOME
    }

    fun clearSessionNotice() = engine.clearNotice()
    fun clearToastMessage() {
        _toastMessage.value = null
    }

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAlarmSoundEnabled(enabled) }
    }

    fun setAlarmTone(uri: String?, title: String) {
        viewModelScope.launch { settingsRepository.setAlarmTone(uri, title) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVibrationEnabled(enabled) }
    }

    fun setAutoAdvanceBehavior(enabled: Boolean, seconds: Int) {
        viewModelScope.launch { settingsRepository.setAutoAdvanceBehavior(enabled, seconds) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _toastMessage.value = "সব ইতিহাস মুছে ফেলা হয়েছে"
        }
    }
}
