package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.CloudSyncRepository
import com.example.data.SettingsRepository
import com.example.data.TaskRepository
import com.example.data.TimerRepository
import com.example.service.NotificationHelper
import com.example.service.SessionEngine
import com.example.service.TaskEngine
import com.example.service.TaskReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class JoyguruApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var timerRepository: TimerRepository
        private set
    lateinit var taskRepository: TaskRepository
        private set
    lateinit var cloudSyncRepository: CloudSyncRepository
        private set
    lateinit var sessionEngine: SessionEngine
        private set
    lateinit var taskEngine: TaskEngine
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        database = AppDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        timerRepository = TimerRepository(
            bookTimerDao = database.bookTimerDao(),
            historyDao = database.sessionHistoryDao(),
            activeSessionDao = database.activeSessionDao(),
        )
        taskRepository = TaskRepository(
            taskDao = database.sadhanaTaskDao(),
            completionDao = database.taskCompletionDao(),
            activeTaskDao = database.activeTaskDao(),
        )
        cloudSyncRepository = CloudSyncRepository(
            context = this,
            timerRepository = timerRepository,
            taskRepository = taskRepository,
            settingsRepository = settingsRepository,
        )
        sessionEngine = SessionEngine(
            context = this,
            repository = timerRepository,
            settingsRepository = settingsRepository,
        )
        taskEngine = TaskEngine(
            context = this,
            repository = taskRepository,
            settingsRepository = settingsRepository,
        )
        sessionEngine.onSessionSaved = { summary ->
            appScope.launch { cloudSyncRepository.pushSession(summary) }
        }
        taskEngine.onCompletionSaved = { completion ->
            appScope.launch { cloudSyncRepository.pushTaskCompletion(completion) }
        }
        appScope.launch {
            sessionEngine.restoreFromDatabase(fromBoot = false)
            taskEngine.restoreFromDatabase(fromBoot = false)
            val settings = settingsRepository.getSettingsOnce()
            val tasks = taskRepository.getAllTasksOnce()
            TaskReminderScheduler.rescheduleAll(this@JoyguruApplication, tasks, settings.taskRemindersEnabled)
        }
    }
}
