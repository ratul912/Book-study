package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.SadhanaTask
import java.util.Calendar

object TaskReminderScheduler {
    private const val REQ_CODE_BASE = 8100

    fun scheduleForTask(context: Context, task: SadhanaTask, globallyEnabled: Boolean) {
        if (!globallyEnabled || !task.reminderEnabled || task.id <= 0L) {
            cancelForTask(context, task.id)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtWallMs = nextOccurrenceWallMs(task.reminderHour, task.reminderMinute)
        val pi = reminderPendingIntent(context, task.id)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            }
        }
    }

    fun cancelForTask(context: Context, taskId: Long) {
        if (taskId <= 0L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(reminderPendingIntent(context, taskId)) }
    }

    fun rescheduleAll(context: Context, tasks: List<SadhanaTask>, globallyEnabled: Boolean) {
        tasks.forEach { scheduleForTask(context, it, globallyEnabled) }
    }

    private fun nextOccurrenceWallMs(hour: Int, minute: Int): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now + 1000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun reminderPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TASK_REMINDER
            putExtra(ReminderAlarmReceiver.EXTRA_TASK_ID, taskId)
        }
        val reqCode = REQ_CODE_BASE + (taskId.toInt() and 0x7FF)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
