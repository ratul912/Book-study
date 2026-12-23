package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionSnapshot
import com.example.data.ActiveTaskSnapshot
import com.example.data.BookTimer
import com.example.data.SadhanaCategory
import com.example.data.SadhanaTask
import com.example.data.SessionPhase
import com.example.data.TaskCompletion
import com.example.data.TaskTimerPhase
import com.example.data.TimerItemStatus
import com.example.ui.components.categoryColors
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils
import java.util.Calendar

private val sereneQuotes = listOf(
    "“সাধনা ছোট ছোট পদক্ষেপে বড় পরিবর্তন আনে।”",
    "“নিয়মিত অধ্যয়ন ও শান্ত মন—উভয়ই সাধনার মূল শক্তি।”",
    "“প্রতিদিনের কয়েকটি নিবেদিত মিনিটই জীবনকে সমৃদ্ধ করে।”",
)

@Composable
fun HomeScreen(
    timers: List<BookTimer>,
    todaySavedTotalMs: Long,
    sessionSnapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    tasks: List<SadhanaTask>,
    todayTaskCompletions: List<TaskCompletion>,
    activeTaskSnapshot: ActiveTaskSnapshot,
    liveTaskRemainingMs: Long,
    liveTaskElapsedMs: Long,
    notificationPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onStartSession: () -> Unit,
    onOpenSession: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenTasks: () -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onStopAlarm: () -> Unit,
    onStartTask: (SadhanaTask) -> Unit,
    onPauseTask: () -> Unit,
    onResumeTask: () -> Unit,
    onFinishTask: () -> Unit,
    onIncrementMala: () -> Unit,
    onAddTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSessionLocked = sessionSnapshot.isSessionActiveOrPaused
    val totalPlannedMinutes = remember(timers) { timers.sumOf { it.durationMinutes } }
    val todayReadSoFarMs = todaySavedTotalMs + if (isSessionLocked) liveStopwatchMs else 0L
    val remainingSessionMs = if (isSessionLocked) {
        val pendingAfterCurrent = sessionSnapshot.entries
            .drop(sessionSnapshot.currentIndex + 1)
            .filter { it.status == TimerItemStatus.PENDING }
            .sumOf { it.remainingMs }
        liveRemainingMs + pendingAfterCurrent
    } else {
        totalPlannedMinutes * 60_000L
    }
    val todayGrandTotalMs = todayReadSoFarMs + remainingSessionMs
    val activeSessionTotalPlannedMs = remember(sessionSnapshot.entries) {
        sessionSnapshot.entries.sumOf { it.totalPlannedMs }
    }
    val sessionTimerCount = if (isSessionLocked) sessionSnapshot.entries.size else timers.size
    val sessionDurationDisplayMs = if (isSessionLocked) activeSessionTotalPlannedMs else totalPlannedMinutes * 60_000L

    val completedTaskIdsToday = remember(todayTaskCompletions) {
        todayTaskCompletions.map { it.taskId }.toSet()
    }
    val completedTasksCount = remember(tasks, completedTaskIdsToday) {
        tasks.count { it.id in completedTaskIdsToday }
    }
    val upcomingReminderTask = remember(tasks) {
        val nowCal = Calendar.getInstance()
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        tasks.filter { it.reminderEnabled }
            .sortedBy { task ->
                val taskMin = task.reminderHour * 60 + task.reminderMinute
                if (taskMin >= nowMinutes) taskMin - nowMinutes else (24 * 60 - nowMinutes) + taskMin
            }
            .firstOrNull()
    }
    val quoteText = remember {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        sereneQuotes[dayOfYear % sereneQuotes.size]
    }
    val greeting = remember { TimeUtils.greetingForCurrentHour() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Serene top header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_joyguru_brand_1797866179720),
                    contentDescription = stringResource(R.string.app_display_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "আজকের দিন",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.app_display_name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = if (!notificationPermissionGranted) onRequestNotificationPermission else onOpenTasks,
                    modifier = Modifier.testTag("home_bell_button"),
                ) {
                    Icon(
                        imageVector = if (notificationPermissionGranted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                        contentDescription = "রিমাইন্ডার",
                        tint = if (notificationPermissionGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // Warm greeting banner
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Spa,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "মনকে শান্ত করুন, আজকের দিনটি সাধনা ও পাঠে ভরে তুলুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        // Notification permission alert if missing
        if (!notificationPermissionGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "টাইমার ও রিমাইন্ডার অ্যালার্মের জন্য নোটিফিকেশন অনুমতি দিন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.testTag("home_grant_notif_button"),
                        ) {
                            Text("অনুমতি")
                        }
                    }
                }
            }
        }

        // Live Active Sadhana Task Card (if running/paused)
        if (activeTaskSnapshot.isActiveOrPaused) {
            item {
                LiveTaskHomeCard(
                    activeTask = activeTaskSnapshot,
                    liveRemainingMs = liveTaskRemainingMs,
                    liveElapsedMs = liveTaskElapsedMs,
                    onOpenTasks = onOpenTasks,
                    onPause = onPauseTask,
                    onResume = onResumeTask,
                    onFinish = onFinishTask,
                    onIncrementMala = onIncrementMala,
                )
            }
        }

        // Live Active Book Reading Session Card (if running/paused/ringing)
        if (isSessionLocked) {
            item {
                LiveBookSessionHomeCard(
                    snapshot = sessionSnapshot,
                    liveRemainingMs = liveRemainingMs,
                    liveStopwatchMs = liveStopwatchMs,
                    onOpenSession = onOpenSession,
                    onPause = onPauseSession,
                    onResume = onResumeSession,
                    onStopAlarm = onStopAlarm,
                )
            }
        }

        // Today's Total Reading Time & Quick Start Card (preserves all requested totals!)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_total_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.today_total_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        TextButton(
                            onClick = onOpenBooks,
                            modifier = Modifier.testTag("home_open_books_link"),
                        ) {
                            Text("সব বই")
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    Text(
                        text = TimeUtils.formatHoursMinutesBengali(todayGrandTotalMs),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("today_grand_total_text"),
                    )

                    if (todayGrandTotalMs > 0L) {
                        val progress = (todayReadSoFarMs.toFloat() / todayGrandTotalMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "এখন পর্যন্ত পড়া হয়েছে",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(todayReadSoFarMs),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.testTag("today_read_so_far_text"),
                        )
                    }

                    if (sessionTimerCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Timer,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "$sessionTimerCount টি টাইমার",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "মোট ${TimeUtils.formatHoursMinutesBengali(sessionDurationDisplayMs)} চলবে",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("session_planned_summary_text"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isSessionLocked) {
                            Button(
                                onClick = onOpenSession,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_session_button"),
                            ) {
                                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_open_session))
                            }
                        } else {
                            Button(
                                onClick = onStartSession,
                                enabled = timers.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_session_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("সেশন শুরু করুন")
                            }
                            FilledTonalButton(
                                onClick = onAddTimer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_timer_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("বই যোগ")
                            }
                        }
                    }
                }
            }
        }

        // Side-by-side Reminder & Today's Goal cards (matching reference design)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Upcoming reminder card
                Card(
                    onClick = onOpenTasks,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_reminder_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "রিমাইন্ডার",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (upcomingReminderTask != null) {
                            Text(
                                text = upcomingReminderTask.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = TimeUtils.formatReminderTime(
                                    upcomingReminderTask.reminderHour,
                                    upcomingReminderTask.reminderMinute,
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Text(
                                text = "কোনো রিমাইন্ডার নেই",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "টাস্ক থেকে সেট করুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Today's Sadhana Goal Ring card
                Card(
                    onClick = onOpenTasks,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_goal_card"),
                ) {
                    val goalTotal = tasks.size
                    val goalFraction = if (goalTotal > 0) (completedTasksCount.toFloat() / goalTotal.toFloat()).coerceIn(0f, 1f) else 0f
                    val percent = (goalFraction * 100).toInt()
                    val ringColor = MaterialTheme.colorScheme.secondary
                    val trackColor = MaterialTheme.colorScheme.secondaryContainer

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "আজকের লক্ষ্য",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (goalTotal == 0) "টাস্ক যোগ করুন" else "$completedTasksCount/$goalTotal সম্পন্ন",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 6.dp.toPx()
                                val d = size.minDimension - stroke
                                val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = Size(d, d),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalFraction,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = Size(d, d),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = ringColor,
                            )
                        }
                    }
                }
            }
        }

        // Today's Tasks preview (quick start right from Home!)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "আজকের টাস্ক",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(
                    onClick = onOpenTasks,
                    modifier = Modifier.testTag("home_all_tasks_button"),
                ) {
                    Text(if (tasks.isEmpty()) "টাস্ক যোগ করুন" else "সব দেখুন")
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                Card(
                    onClick = onOpenTasks,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Spa,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ধ্যান, আসন, প্রাণায়াম, মন্ত্র বা পূজা যোগ করুন",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "টাইমার ও দৈনিক রিমাইন্ডারসহ সাধনা ট্র্যাক করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tasks.take(3).forEach { task ->
                        val catColors = categoryColors(task.category)
                        val isDone = task.id in completedTaskIdsToday
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(catColors.container),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(task.category),
                                        contentDescription = task.category.labelBn,
                                        tint = catColors.content,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = buildString {
                                        append(task.category.labelBn)
                                        if (task.category == SadhanaCategory.MANTRA) {
                                            append(" • ${task.malaCount} ${task.malaType.labelBn} (${task.totalJapaTarget} বার)")
                                        } else if (task.timerEnabled) {
                                            append(" • ${TimeUtils.formatMinutesBengali(task.durationMinutes)}")
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "সম্পন্ন",
                                        tint = LocalStatusColors.current.completed,
                                    )
                                } else {
                                    IconButton(
                                        onClick = { onStartTask(task) },
                                        modifier = Modifier.testTag("home_start_task_${task.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "শুরু করুন",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Serene quote footer card
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = quoteText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LiveTaskHomeCard(
    activeTask: ActiveTaskSnapshot,
    liveRemainingMs: Long,
    liveElapsedMs: Long,
    onOpenTasks: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onIncrementMala: () -> Unit,
) {
    val catColors = categoryColors(activeTask.category)
    val isPaused = activeTask.phase == TaskTimerPhase.PAUSED
    val hasDuration = activeTask.durationMs > 0L
    val progress = if (hasDuration) {
        (1f - (liveRemainingMs.toFloat() / activeTask.durationMs.toFloat())).coerceIn(0f, 1f)
    } else 0f

    Card(
        onClick = onOpenTasks,
        colors = CardDefaults.cardColors(containerColor = catColors.container),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_live_task_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = categoryIcon(activeTask.category),
                        contentDescription = null,
                        tint = catColors.content,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "সক্রিয় টাস্ক (লাইভ)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = catColors.content,
                    )
                }
                Text(
                    text = if (isPaused) "বিরতি" else "চলমান",
                    style = MaterialTheme.typography.labelSmall,
                    color = catColors.content,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTask.taskName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = catColors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeTask.category == SadhanaCategory.MANTRA) {
                        Text(
                            text = "${activeTask.completedMalas}/${activeTask.targetMalaCount} ${activeTask.malaType.labelBn} • ${activeTask.completedJapaCount} বার",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = catColors.content.copy(alpha = 0.85f),
                        )
                    } else {
                        Text(
                            text = "অতিবাহিত ${TimeUtils.formatStopwatch(liveElapsedMs)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = catColors.content.copy(alpha = 0.85f),
                        )
                    }
                }
                Text(
                    text = if (hasDuration) TimeUtils.formatClock(liveRemainingMs) else TimeUtils.formatStopwatch(liveElapsedMs),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = catColors.content,
                )
            }

            if (hasDuration) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = catColors.content,
                    trackColor = catColors.content.copy(alpha = 0.18f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeTask.category == SadhanaCategory.MANTRA) {
                    FilledTonalButton(
                        onClick = onIncrementMala,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_task_add_mala"),
                    ) {
                        Text("+1 ${activeTask.malaType.labelBn}", maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = if (isPaused) onResume else onPause,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_task_pause_resume"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPaused) "চালু" else "বিরতি")
                }
                Button(
                    onClick = onFinish,
                    colors = ButtonDefaults.buttonColors(containerColor = catColors.content),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_task_finish"),
                ) {
                    Text("সম্পন্ন")
                }
            }
        }
    }
}

@Composable
private fun LiveBookSessionHomeCard(
    snapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    onOpenSession: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopAlarm: () -> Unit,
) {
    val entry = snapshot.currentEntry ?: return
    val statusColors = LocalStatusColors.current
    val isRinging = snapshot.phase == SessionPhase.RINGING
    val isPaused = snapshot.phase == SessionPhase.PAUSED
    val container = when {
        isRinging -> statusColors.ringingContainer
        isPaused -> statusColors.pausedContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when {
        isRinging -> statusColors.ringing
        isPaused -> statusColors.paused
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val progress = if (entry.totalPlannedMs > 0L) {
        (1f - (liveRemainingMs.toFloat() / entry.totalPlannedMs.toFloat())).coerceIn(0f, 1f)
    } else 0f

    Card(
        onClick = onOpenSession,
        colors = CardDefaults.cardColors(containerColor = container),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_session_banner"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "বই পাঠ (লাইভ সেশন)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = content,
                    )
                }
                Text(
                    text = "টাইমার ${snapshot.currentIndex + 1}/${snapshot.entries.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = content,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.bookName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "মোট পড়া ${TimeUtils.formatStopwatch(liveStopwatchMs)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = content.copy(alpha = 0.85f),
                    )
                }
                Text(
                    text = TimeUtils.formatClock(liveRemainingMs),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = content,
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = content,
                trackColor = content.copy(alpha = 0.18f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (snapshot.isAlarmRinging) {
                    Button(
                        onClick = onStopAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = statusColors.ringing),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_stop_alarm_button"),
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_stop_alarm))
                    }
                } else {
                    FilledTonalButton(
                        onClick = if (isPaused) onResume else onPause,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(if (isPaused) "home_resume_button" else "home_pause_button"),
                    ) {
                        Text(if (isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause))
                    }
                }
                Button(
                    onClick = onOpenSession,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("সেশন খুলুন")
                }
            }
        }
    }
}
