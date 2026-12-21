package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ActiveSessionSnapshot
import com.example.data.SessionPhase
import com.example.util.TimeUtils

object NotificationHelper {
    const val CHANNEL_TIMER = "joyguru_timer_ongoing"
    const val CHANNEL_ALARM = "joyguru_timer_alarm"
    const val CHANNEL_RECOVERY = "joyguru_timer_recovery"

    const val NOTIF_ID_SERVICE = 1001
    const val NOTIF_ID_ALARM = 1002
    const val NOTIF_ID_RECOVERY = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.notification_channel_timer_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_timer_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.notification_channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_alarm_desc)
            // Sound is controlled explicitly by AlarmPlayer so it stops immediately on action/advance.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val recoveryChannel = NotificationChannel(
            CHANNEL_RECOVERY,
            "সেশন পুনরুদ্ধার",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "ফোন রিস্টার্টের পর অসম্পূর্ণ সেশন পুনরায় চালু করার নির্দেশনা"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(listOf(timerChannel, alarmChannel, recoveryChannel))
    }

    private fun openAppIntent(context: Context, openSessionTab: Boolean = true): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SESSION, openSessionTab)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceActionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, TimerForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildTimerNotification(
        context: Context,
        snapshot: ActiveSessionSnapshot,
        remainingMs: Long,
        stopwatchMs: Long,
        graceRemainingSec: Int,
    ): Notification {
        val entry = snapshot.currentEntry
        val bookName = entry?.bookName ?: context.getString(R.string.app_name)
        val isRinging = snapshot.phase == SessionPhase.RINGING
        val isPaused = snapshot.phase == SessionPhase.PAUSED

        val channelId = if (isRinging) CHANNEL_ALARM else CHANNEL_TIMER
        val title = when {
            isRinging -> "সময় শেষ: $bookName"
            isPaused -> "বিরতি: $bookName"
            else -> bookName
        }

        val body = when {
            isRinging -> if (graceRemainingSec > 0) {
                "পরের টাইমার শুরু হতে $graceRemainingSec সেকেন্ড বাকি • এক্সটেনশন ${entry?.extensionsUsed ?: 0}/2"
            } else {
                "সময় বাড়ান অথবা পরের টাইমার শুরু করুন"
            }
            isPaused -> "বাকি ${TimeUtils.formatClock(remainingMs)} • মোট ${TimeUtils.formatStopwatch(stopwatchMs)}"
            else -> "বাকি ${TimeUtils.formatClock(remainingMs)} • মোট ${TimeUtils.formatStopwatch(stopwatchMs)}"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(!isRinging)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(if (isRinging) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(if (isRinging) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(context, openSessionTab = true))

        if (isRinging) {
            if (snapshot.isAlarmRinging) {
                builder.addAction(
                    0,
                    context.getString(R.string.action_stop_alarm),
                    serviceActionIntent(context, TimerForegroundService.ACTION_STOP_ALARM, 11),
                )
            }
            if (entry?.canExtend == true) {
                builder.addAction(
                    0,
                    "+2 মিনিট",
                    serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_2, 12),
                )
                builder.addAction(
                    0,
                    "+5 মিনিট",
                    serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_5, 13),
                )
            } else {
                builder.addAction(
                    0,
                    "পরের টাইমার",
                    serviceActionIntent(context, TimerForegroundService.ACTION_NEXT, 14),
                )
            }
        } else {
            if (isPaused) {
                builder.addAction(
                    0,
                    context.getString(R.string.action_resume),
                    serviceActionIntent(context, TimerForegroundService.ACTION_RESUME, 21),
                )
            } else {
                builder.addAction(
                    0,
                    context.getString(R.string.action_pause),
                    serviceActionIntent(context, TimerForegroundService.ACTION_PAUSE, 22),
                )
            }
            if (entry?.canExtend == true) {
                builder.addAction(
                    0,
                    "+2 মিনিট",
                    serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_2, 23),
                )
            }
            builder.addAction(
                0,
                context.getString(R.string.action_stop),
                serviceActionIntent(context, TimerForegroundService.ACTION_STOP, 24),
            )
        }

        return builder.build()
    }

    fun showRecoveryNotification(context: Context, bookName: String, remainingMs: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_RECOVERY)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle("পড়ার সেশন পুনরুদ্ধার করা হয়েছে")
            .setContentText("$bookName • বাকি ${TimeUtils.formatClock(remainingMs)}। চালিয়ে যেতে ট্যাপ করুন।")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent(context, openSessionTab = true))
            .build()
        runCatching { nm.notify(NOTIF_ID_RECOVERY, notification) }
    }

    fun cancelServiceNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_SERVICE)
        nm.cancel(NOTIF_ID_ALARM)
        nm.cancel(NOTIF_ID_RECOVERY)
    }

    fun notifyUpdate(context: Context, notification: Notification) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID_SERVICE, notification) }
    }
}
