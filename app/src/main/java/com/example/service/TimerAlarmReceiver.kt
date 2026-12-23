package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.JoyguruApplication

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? JoyguruApplication ?: return
        when (intent?.action) {
            ACTION_GRACE_EXPIRED -> app.sessionEngine.onGraceExpired()
            ACTION_TASK_TIMER_EXPIRED -> app.taskEngine.onTaskAlarmFired()
            else -> app.sessionEngine.onAlarmFired()
        }
    }

    companion object {
        const val ACTION_TIMER_EXPIRED = "com.example.action.TIMER_EXPIRED"
        const val ACTION_GRACE_EXPIRED = "com.example.action.GRACE_EXPIRED"
        const val ACTION_TASK_TIMER_EXPIRED = "com.example.action.TASK_TIMER_EXPIRED"
    }
}
