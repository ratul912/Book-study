package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.JoyguruApplication
import com.example.data.SadhanaCategory
import com.example.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_TASK_REMINDER) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return
        val app = context.applicationContext as? JoyguruApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSettingsOnce()
                val task = app.taskRepository.getTaskById(taskId)
                if (task != null && task.reminderEnabled && settings.taskRemindersEnabled) {
                    val detail = if (task.category == SadhanaCategory.MANTRA) {
                        "${task.malaCount} ${task.malaType.labelBn} • ${task.totalJapaTarget} বার"
                    } else if (task.timerEnabled) {
                        "${TimeUtils.formatMinutesBengali(task.durationMinutes)} সাধনার সময় হয়েছে"
                    } else {
                        "আজকের সাধনা সম্পন্ন করুন"
                    }
                    NotificationHelper.showTaskReminderNotification(
                        context = app,
                        taskId = task.id,
                        taskName = task.name,
                        categoryLabel = task.category.labelBn,
                        detailText = detail,
                    )
                    // Schedule the next day's occurrence
                    TaskReminderScheduler.scheduleForTask(app, task, globallyEnabled = true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TASK_REMINDER = "com.example.action.TASK_REMINDER"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
