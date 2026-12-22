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
            else -> app.sessionEngine.onAlarmFired()
        }
    }

    companion object {
        const val ACTION_TIMER_EXPIRED = "com.example.action.TIMER_EXPIRED"
        const val ACTION_GRACE_EXPIRED = "com.example.action.GRACE_EXPIRED"
    }
}
