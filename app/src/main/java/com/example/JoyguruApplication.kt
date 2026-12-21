package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.SettingsRepository
import com.example.data.TimerRepository
import com.example.service.NotificationHelper
import com.example.service.SessionEngine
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
    lateinit var sessionEngine: SessionEngine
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
        sessionEngine = SessionEngine(
            context = this,
            repository = timerRepository,
            settingsRepository = settingsRepository,
        )
        appScope.launch {
            sessionEngine.restoreFromDatabase(fromBoot = false)
        }
    }
}
