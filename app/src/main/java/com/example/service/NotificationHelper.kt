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
import com.example.data.ActiveTaskSnapshot
import com.example.data.SadhanaCategory
import com.example.data.SessionPhase
import com.example.data.TaskTimerPhase
import com.example.util.TimeUtils

object NotificationHelper {
    const val CHANNEL_TIMER = "joyguru_timer_ongoing"
    const val CHANNEL_ALARM = "joyguru_timer_alarm"
    const val CHANNEL_RECOVERY = "joyguru_timer_recovery"
    const val CHANNEL_TASK_REMINDER = "joyguru_task_reminder"

    const val NOTIF_ID_SERVICE = 1001
    const val NOTIF_ID_ALARM = 1002
    const val NOTIF_ID_RECOVERY = 1003
    const val NOTIF_ID_TASK_COMPLETE = 1004
    const val NOTIF_ID_TASK_ONGOING = 1005
    const val NOTIF_ID_REMINDER_BASE = 2000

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

        val reminderChannel = NotificationChannel(
            CHANNEL_TASK_REMINDER,
            "সাধনা রিমাইন্ডার",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "ধ্যান, আসন, প্রাণায়াম, মন্ত্র ও পূজার দৈনিক রিমাইন্ডার"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(listOf(timerChannel, alarmChannel, recoveryChannel, reminderChannel))
    }

    private fun openAppIntent(
        context: Context,
        openSessionTab: Boolean = true,
        openTasksTab: Boolean = false,
        reqCode: Int = 0,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SESSION, openSessionTab)
            putExtra(MainActivity.EXTRA_OPEN_TASKS, openTasksTab)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildMainShowPendingIntent(context: Context): PendingIntent {
        return openAppIntent(context, openSessionTab = true, openTasksTab = false, reqCode = 399)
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

    /**
     * Silent ongoing foreground service notification.
     * Uses SystemUI native countdown chronometer when RUNNING so the timer keeps ticking smoothly
     * even when the phone screen is off — without spamming NotificationManager!
     */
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
        val isRunning = snapshot.phase == SessionPhase.RUNNING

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
            else -> "টাইমার ${snapshot.currentIndex + 1}/${snapshot.entries.size} • মোট ${TimeUtils.formatStopwatch(stopwatchMs)}"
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
            .setContentIntent(
                if (isRinging) openAlertPendingIntent(context)
                else openAppIntent(context, openSessionTab = true, openTasksTab = false, reqCode = 0)
            )

        if (isRunning && snapshot.activeTimerEndWallMs > System.currentTimeMillis()) {
            builder
                .setShowWhen(true)
                .setWhen(snapshot.activeTimerEndWallMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else if (isRinging && snapshot.ringingGraceEndWallMs > System.currentTimeMillis()) {
            builder
                .setShowWhen(true)
                .setWhen(snapshot.ringingGraceEndWallMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder
                .setUsesChronometer(false)
                .setShowWhen(false)
        }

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
            .setContentIntent(openAppIntent(context, openSessionTab = true, openTasksTab = false, reqCode = 40))
            .build()
        runCatching { nm.notify(NOTIF_ID_RECOVERY, notification) }
    }

    fun updateTaskOngoingNotification(context: Context, snapshot: ActiveTaskSnapshot) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!snapshot.isActiveOrPaused) {
            nm.cancel(NOTIF_ID_TASK_ONGOING)
            return
        }
        val title = if (snapshot.phase == TaskTimerPhase.PAUSED) {
            "বিরতি: ${snapshot.taskName}"
        } else {
            "${snapshot.category.labelBn}: ${snapshot.taskName}"
        }
        val body = if (snapshot.category == SadhanaCategory.MANTRA) {
            "${snapshot.completedMalas}/${snapshot.targetMalaCount} ${snapshot.malaType.labelBn} • ${snapshot.completedJapaCount} বার"
        } else {
            if (snapshot.phase == TaskTimerPhase.PAUSED) {
                "বাকি ${TimeUtils.formatClock(snapshot.remainingMs)}"
            } else {
                "সাধনা চলছে..."
            }
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(context, openSessionTab = false, openTasksTab = true, reqCode = 41))

        if (snapshot.phase == TaskTimerPhase.RUNNING && snapshot.endWallMs > System.currentTimeMillis()) {
            builder
                .setShowWhen(true)
                .setWhen(snapshot.endWallMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder.setUsesChronometer(false).setShowWhen(false)
        }
        runCatching { nm.notify(NOTIF_ID_TASK_ONGOING, builder.build()) }
    }

    fun showTaskCompleteNotification(context: Context, taskName: String, categoryLabel: String, japaSummary: String? = null) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val body = buildString {
            append("$categoryLabel সম্পন্ন হয়েছে।")
            if (!japaSummary.isNullOrBlank()) {
                append(" ($japaSummary)")
            }
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_TASK_REMINDER)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle("সাধনা সম্পন্ন: $taskName")
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(context, openSessionTab = false, openTasksTab = true, reqCode = 42))
            .build()
        runCatching { nm.notify(NOTIF_ID_TASK_COMPLETE, notification) }
    }

    fun showTaskReminderNotification(context: Context, taskId: Long, taskName: String, categoryLabel: String, detailText: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_TASK_REMINDER)
            .setSmallIcon(R.drawable.ic_notification_book)
            .setContentTitle("সাধনার সময়: $taskName")
            .setContentText("$categoryLabel • $detailText")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(context, openSessionTab = false, openTasksTab = true, reqCode = (taskId.toInt() and 0x7FFF) + 500))
            .build()
        runCatching { nm.notify(NOTIF_ID_REMINDER_BASE + (taskId.toInt() and 0x3FF), notification) }
    }

    fun cancelServiceNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_SERVICE)
        nm.cancel(NOTIF_ID_ALARM)
        nm.cancel(NOTIF_ID_RECOVERY)
    }

    fun cancelTaskNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_TASK_ONGOING)
    }

    fun notifyOngoingUpdate(context: Context, notification: Notification) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID_SERVICE, notification) }
    }
}
