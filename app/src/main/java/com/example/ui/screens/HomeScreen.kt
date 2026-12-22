package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionSnapshot
import com.example.data.ActiveTimerEntry
import com.example.data.BookTimer
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.SessionPhase
import com.example.data.TimerItemStatus
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils

@Composable
fun HomeScreen(
    timers: List<BookTimer>,
    todaySavedTotalMs: Long,
    sessionSnapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    notificationPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onAddTimer: () -> Unit,
    onEditTimer: (BookTimer) -> Unit,
    onDeleteTimer: (BookTimer) -> Unit,
    onMoveUp: (BookTimer) -> Unit,
    onMoveDown: (BookTimer) -> Unit,
    onStartSession: () -> Unit,
    onOpenSession: () -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onStopAlarm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLocked = sessionSnapshot.isSessionActiveOrPaused
    val totalPlannedMinutes = remember(timers) { timers.sumOf { it.durationMinutes } }
    val todayReadSoFarMs = todaySavedTotalMs + if (isLocked) liveStopwatchMs else 0L
    val remainingSessionMs = if (isLocked) {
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
    val sessionTimerCount = if (isLocked) sessionSnapshot.entries.size else timers.size
    val sessionDurationDisplayMs = if (isLocked) activeSessionTotalPlannedMs else totalPlannedMinutes * 60_000L
    var timerPendingDelete by remember { mutableStateOf<BookTimer?>(null) }

    val statusByTimerId = remember(sessionSnapshot) {
        if (isLocked) {
            sessionSnapshot.entries.associateBy { it.timerId }
        } else {
            emptyMap()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header with brand icon & name
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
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
                        text = stringResource(R.string.app_display_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (timers.isEmpty()) {
                            "শান্ত ও নিয়মিত বই পড়ার সঙ্গী"
                        } else {
                            "${timers.size} টি বই • মোট ${TimeUtils.formatMinutesBengali(totalPlannedMinutes)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Notification permission banner if missing
        if (!notificationPermissionGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    ),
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
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "নোটিফিকেশন অনুমতি বন্ধ আছে",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "ব্যাকগ্রাউন্ডে টাইমার ও অ্যালার্ম দেখাতে অনুমতি দিন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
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

        // Today's total reading time hero card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_total_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.today_total_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }

                    Text(
                        text = TimeUtils.formatHoursMinutesBengali(todayGrandTotalMs),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("today_grand_total_text"),
                    )

                    if (todayGrandTotalMs > 0L) {
                        val progress = (todayReadSoFarMs.toFloat() / todayGrandTotalMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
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
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(todayReadSoFarMs),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("today_read_so_far_text"),
                        )
                    }

                    if (sessionTimerCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isLocked) {
                            Button(
                                onClick = onOpenSession,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_session_button"),
                            ) {
                                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_open_session))
                            }
                            if (sessionSnapshot.phase == SessionPhase.RUNNING) {
                                FilledTonalButton(
                                    onClick = onPauseSession,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_pause_button"),
                                ) {
                                    Text(stringResource(R.string.action_pause))
                                }
                            } else if (sessionSnapshot.phase == SessionPhase.PAUSED) {
                                FilledTonalButton(
                                    onClick = onResumeSession,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_resume_button"),
                                ) {
                                    Text(stringResource(R.string.action_resume))
                                }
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
                                Text(stringResource(R.string.action_start_session))
                            }
                            FilledTonalButton(
                                onClick = onAddTimer,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_timer_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("যোগ করুন")
                            }
                        }
                    }
                }
            }
        }

        // Active session mini live card
        if (isLocked) {
            item {
                val entry = sessionSnapshot.currentEntry
                val statusColors = LocalStatusColors.current
                val container = when (sessionSnapshot.phase) {
                    SessionPhase.RINGING -> statusColors.ringingContainer
                    SessionPhase.PAUSED -> statusColors.pausedContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
                val content = when (sessionSnapshot.phase) {
                    SessionPhase.RINGING -> statusColors.ringing
                    SessionPhase.PAUSED -> statusColors.paused
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }

                Card(
                    onClick = onOpenSession,
                    colors = CardDefaults.cardColors(containerColor = container),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_session_banner"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.current_session_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = content.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = entry?.bookName ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = TimeUtils.formatClock(liveRemainingMs),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = content,
                                )
                                Text(
                                    text = "মোট ${TimeUtils.formatStopwatch(liveStopwatchMs)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = content.copy(alpha = 0.85f),
                                )
                            }
                        }

                        if (sessionSnapshot.isAlarmRinging) {
                            Button(
                                onClick = onStopAlarm,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = statusColors.ringing,
                                    contentColor = MaterialTheme.colorScheme.surface,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("home_stop_alarm_button"),
                            ) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_stop_alarm))
                            }
                        }
                    }
                }
            }
        }

        // Section header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.timers_list_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (!isLocked && timers.isNotEmpty()) {
                    TextButton(
                        onClick = onAddTimer,
                        modifier = Modifier.testTag("header_add_timer_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_add_timer))
                    }
                }
            }
            AnimatedVisibility(visible = isLocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.edit_locked_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Empty state
        if (timers.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_timers_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.empty_timers_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.empty_timers_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onAddTimer,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_add_timer_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_add_timer))
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = timers,
                key = { _, item -> item.id },
            ) { index, timer ->
                val activeEntry = statusByTimerId[timer.id]
                val status = activeEntry?.status ?: TimerItemStatus.PENDING
                val remaining = when {
                    activeEntry != null && activeEntry.status == TimerItemStatus.ACTIVE -> liveRemainingMs
                    activeEntry != null -> activeEntry.remainingMs
                    else -> null
                }

                BookTimerCard(
                    index = index,
                    totalCount = timers.size,
                    timer = timer,
                    status = status,
                    remainingMs = remaining,
                    extensionsUsed = activeEntry?.extensionsUsed ?: 0,
                    editingEnabled = !isLocked,
                    onEdit = { onEditTimer(timer) },
                    onDelete = { timerPendingDelete = timer },
                    onMoveUp = { onMoveUp(timer) },
                    onMoveDown = { onMoveDown(timer) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    timerPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { timerPendingDelete = null },
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text("\"${target.bookName}\" — ${stringResource(R.string.confirm_delete_body)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTimer(target)
                        timerPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_timer_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { timerPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun BookTimerCard(
    index: Int,
    totalCount: Int,
    timer: BookTimer,
    status: TimerItemStatus,
    remainingMs: Long?,
    extensionsUsed: Int,
    editingEnabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val (statusLabel, badgeBg, badgeFg, badgeIcon) = when (status) {
        TimerItemStatus.ACTIVE -> Quad(
            stringResource(R.string.status_active),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Outlined.PlayArrow,
        )
        TimerItemStatus.PAUSED -> Quad(
            stringResource(R.string.status_paused),
            statusColors.pausedContainer,
            statusColors.paused,
            Icons.Outlined.PauseCircle,
        )
        TimerItemStatus.RINGING -> Quad(
            stringResource(R.string.status_ringing),
            statusColors.ringingContainer,
            statusColors.ringing,
            Icons.Rounded.Alarm,
        )
        TimerItemStatus.COMPLETED -> Quad(
            stringResource(R.string.status_completed),
            statusColors.completedContainer,
            statusColors.completed,
            Icons.Outlined.CheckCircle,
        )
        TimerItemStatus.PENDING -> Quad(
            stringResource(R.string.status_pending),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Outlined.Schedule,
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (status == TimerItemStatus.ACTIVE || status == TimerItemStatus.RINGING) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (status == TimerItemStatus.ACTIVE) 3.dp else 1.dp,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timer_card_${timer.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = if (editingEnabled) 6.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timer.bookName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Book,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TimeUtils.formatMinutesBengali(timer.durationMinutes),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (extensionsUsed > 0) {
                            Text(
                                text = "• +$extensionsUsed/$MAX_EXTENSIONS_PER_TIMER",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = statusLabel,
                                modifier = Modifier.size(14.dp),
                                tint = badgeFg,
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg,
                            )
                        }
                    }

                    if (remainingMs != null && status != TimerItemStatus.PENDING && status != TimerItemStatus.COMPLETED) {
                        Text(
                            text = TimeUtils.formatClock(remainingMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                        )
                    }
                }
            }

            if (editingEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.testTag("timer_move_up_${timer.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "উপরে নিন",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier.testTag("timer_move_down_${timer.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = "নিচে নিন",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("timer_edit_${timer.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("timer_delete_${timer.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
