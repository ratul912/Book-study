package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.JoyguruApplication
import com.example.data.SessionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val engine: SessionEngine
        get() = (application as JoyguruApplication).sessionEngine

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> engine.pauseSession()
            ACTION_RESUME -> engine.resumeSession()
            ACTION_EXTEND_2 -> engine.extendCurrentTimer(2)
            ACTION_EXTEND_5 -> engine.extendCurrentTimer(5)
            ACTION_EXTEND_10 -> engine.extendCurrentTimer(10)
            ACTION_STOP_ALARM -> engine.stopAlarmOnly()
            ACTION_NEXT -> engine.advanceNow()
            ACTION_STOP -> {
                engine.stopSessionAndSave()
                stopServiceGracefully()
                return START_NOT_STICKY
            }
            ACTION_SHUTDOWN -> {
                stopServiceGracefully()
                return START_NOT_STICKY
            }
        }

        val snap = engine.snapshot.value
        val notification = NotificationHelper.buildTimerNotification(
            context = this,
            snapshot = snap,
            remainingMs = engine.liveRemainingMs.value,
            stopwatchMs = engine.liveStopwatchMs.value,
            graceRemainingSec = engine.graceRemainingSeconds.value,
        )

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.NOTIF_ID_SERVICE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_SERVICE, notification)
            }
        }

        acquireWakeLockIfNeeded(snap.phase)
        ensureTickLoop()
        return START_STICKY
    }

    private fun ensureTickLoop() {
        if (tickJob?.isActive == true) return
        tickJob = serviceScope.launch {
            while (isActive) {
                val phase = engine.snapshot.value.phase
                if (phase == SessionPhase.RUNNING || phase == SessionPhase.RINGING) {
                    engine.tick()
                    delay(500L)
                } else if (phase == SessionPhase.PAUSED) {
                    releaseWakeLock()
                    delay(1000L)
                } else {
                    stopServiceGracefully()
                    break
                }
            }
        }
    }

    private fun acquireWakeLockIfNeeded(phase: SessionPhase) {
        if (phase != SessionPhase.RUNNING && phase != SessionPhase.RINGING) {
            releaseWakeLock()
            return
        }
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JoyguruBookTime::TimerWakeLock")
                .apply { acquire(3 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun stopServiceGracefully() {
        tickJob?.cancel()
        tickJob = null
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.action.START_OR_UPDATE"
        const val ACTION_PAUSE = "com.example.action.PAUSE"
        const val ACTION_RESUME = "com.example.action.RESUME"
        const val ACTION_EXTEND_2 = "com.example.action.EXTEND_2"
        const val ACTION_EXTEND_5 = "com.example.action.EXTEND_5"
        const val ACTION_EXTEND_10 = "com.example.action.EXTEND_10"
        const val ACTION_STOP_ALARM = "com.example.action.STOP_ALARM"
        const val ACTION_NEXT = "com.example.action.NEXT"
        const val ACTION_STOP = "com.example.action.STOP"
        const val ACTION_SHUTDOWN = "com.example.action.SHUTDOWN"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_SHUTDOWN
            }
            runCatching { context.stopService(intent) }
        }
    }
}
