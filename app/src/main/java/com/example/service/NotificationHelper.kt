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
import com.example.TimerAlertActivity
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
            // Short notification tone is controlled cleanly by AlarmPlayer so it stops immediately on action/advance.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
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

    fun buildAlertActivityIntent(context: Context): Intent {
        return Intent(context, TimerAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
    }

    private fun openAlertPendingIntent(context: Context): PendingIntent {
        return PendingIntent.getActivity(
            context,
            301,
            buildAlertActivityIntent(context),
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

    /** Silent ongoing foreground service notification (updated periodically without disturbing full-screen alerts). */
    fun buildOngoingServiceNotification(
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

        val title = when {
            isRinging -> "সময় শেষ: $bookName"
            isPaused -> "বিরতি: $bookName"
            else -> bookName
        }

        val body = when {
            isRinging -> if (graceRemainingSec > 0) {
                "সময় বাড়াতে $graceRemainingSec সেকেন্ড বাকি • এক্সটেনশন ${entry?.extensionsUsed ?: 0}/2"
            } else {
                "পরের টাইমার শুরু হচ্ছে..."
            }
            isPaused -> "বাকি ${TimeUtils.formatClock(remainingMs)} • মোট ${TimeUtils.formatStopwatch(stopwatchMs)}"
            else -> "বাকি ${TimeUtils.formatClock(remainingMs)} • মোট ${TimeUtils.formatStopwatch(stopwatchMs)}"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(if (isRinging) openAlertPendingIntent(context) else openAppIntent(context, openSessionTab = true))

        if (isRinging) {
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
            }
            builder.addAction(
                0,
                context.getString(R.string.action_stop),
                serviceActionIntent(context, TimerForegroundService.ACTION_STOP, 14),
            )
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

    /** Dedicated high-priority full-screen notification posted ONCE when a timer finishes (wakes lock screen!). */
    fun showFullScreenAlarmNotification(
        context: Context,
        bookName: String,
        extensionsUsed: Int,
        canExtend: Boolean,
        graceSeconds: Int,
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val fullScreenPi = openAlertPendingIntent(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle("সময় শেষ: $bookName")
            .setContentText("আরও সময় যোগ করতে $graceSeconds সেকেন্ড সময় আছে • এক্সটেনশন $extensionsUsed/2")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(true)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)

        if (canExtend) {
            builder.addAction(
                0,
                "+2 মিনিট",
                serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_2, 31),
            )
            builder.addAction(
                0,
                "+5 মিনিট",
                serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_5, 32),
            )
            builder.addAction(
                0,
                "+10 মিনিট",
                serviceActionIntent(context, TimerForegroundService.ACTION_EXTEND_10, 33),
            )
        }

        runCatching { nm.notify(NOTIF_ID_ALARM, builder.build()) }
    }

    fun cancelAlarmNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_ALARM)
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

    fun notifyOngoingUpdate(context: Context, notification: Notification) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID_SERVICE, notification) }
    }
}
