package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.JoyguruApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext as? JoyguruApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.sessionEngine.restoreFromDatabase(fromBoot = true)
                app.taskEngine.restoreFromDatabase(fromBoot = true)
                val settings = app.settingsRepository.getSettingsOnce()
                val tasks = app.taskRepository.getAllTasksOnce()
                TaskReminderScheduler.rescheduleAll(app, tasks, settings.taskRemindersEnabled)
            } finally {
                pending.finish()
            }
        }
    }
}
