package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActiveSessionSnapshot
import com.example.data.AppSettings
import com.example.data.CompletedSessionSummary
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.SessionPhase
import com.example.data.TimerItemStatus
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils

@Composable
fun SessionScreen(
    snapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    graceRemainingSeconds: Int,
    settings: AppSettings,
    timerCount: Int,
    totalPlannedSessionMs: Long,
    todaySavedTotalMs: Long,
    onStartSession: () -> Unit,
    onGoHome: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onExtend: (Int) -> Unit,
    onStopAlarmOnly: () -> Unit,
    onStopSession: () -> Unit,
    onDismissSummary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showStopConfirm by remember { mutableStateOf(false) }

    when (snapshot.phase) {
        SessionPhase.COMPLETED -> {
            val summary = snapshot.completedSummary
            if (summary != null) {
                SessionCompletedView(
                    summary = summary,
                    onDone = onDismissSummary,
                    modifier = modifier,
                )
            } else {
                IdleSessionView(
                    timerCount = timerCount,
                    totalPlannedSessionMs = totalPlannedSessionMs,
                    todaySavedTotalMs = todaySavedTotalMs,
                    onStartSession = onStartSession,
                    onGoHome = onGoHome,
                    modifier = modifier,
                )
            }
        }
        SessionPhase.IDLE -> {
            IdleSessionView(
                timerCount = timerCount,
                totalPlannedSessionMs = totalPlannedSessionMs,
                todaySavedTotalMs = todaySavedTotalMs,
                onStartSession = onStartSession,
                onGoHome = onGoHome,
                modifier = modifier,
            )
        }
        else -> {
            ActiveSessionContent(
                snapshot = snapshot,
                liveRemainingMs = liveRemainingMs,
                liveStopwatchMs = liveStopwatchMs,
                graceRemainingSeconds = graceRemainingSeconds,
                autoAdvanceEnabled = settings.autoAdvanceEnabled,
                todaySavedTotalMs = todaySavedTotalMs,
                onPause = onPause,
                onResume = onResume,
                onExtend = onExtend,
                onStopAlarmOnly = onStopAlarmOnly,
                onRequestStop = { showStopConfirm = true },
                modifier = modifier,
            )
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text(stringResource(R.string.confirm_stop_title)) },
            text = { Text(stringResource(R.string.confirm_stop_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        onStopSession()
                    },
                    modifier = Modifier.testTag("confirm_stop_session_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_stop),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActiveSessionContent(
    snapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    graceRemainingSeconds: Int,
    autoAdvanceEnabled: Boolean,
    todaySavedTotalMs: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onExtend: (Int) -> Unit,
    onStopAlarmOnly: () -> Unit,
    onRequestStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = snapshot.currentEntry ?: return
    val statusColors = LocalStatusColors.current
    val isRinging = snapshot.phase == SessionPhase.RINGING
    val isPaused = snapshot.phase == SessionPhase.PAUSED

    val progressTarget = if (entry.totalPlannedMs > 0L) {
        (liveRemainingMs.toFloat() / entry.totalPlannedMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 350),
        label = "timer_progress",
    )

    val dialAccent = when {
        isRinging -> statusColors.ringing
        isPaused -> statusColors.paused
        else -> MaterialTheme.colorScheme.primary
    }
    val dialTrack = MaterialTheme.colorScheme.surfaceVariant

    val statusText = when {
        isRinging -> stringResource(R.string.status_ringing)
        isPaused -> stringResource(R.string.status_paused)
        else -> stringResource(R.string.status_active)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("active_session_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Reboot recovery banner
        if (snapshot.recoveredAfterReboot) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = statusColors.pausedContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, tint = statusColors.paused)
                        Text(
                            text = "রিস্টার্টের পর সেশন পুনরুদ্ধার হয়েছে। চালিয়ে যেতে \"চালু করুন\" চাপুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.paused,
                        )
                    }
                }
            }
        }

        // Top stopwatch & queue progress row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "মোট ${TimeUtils.formatStopwatch(liveStopwatchMs)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("session_stopwatch_text"),
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "টাইমার ${snapshot.currentIndex + 1}/${snapshot.entries.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Session summary strip (total today, read so far, timer count & total session length)
        item {
            val todayReadSoFarMs = todaySavedTotalMs + liveStopwatchMs
            val pendingAfterCurrent = snapshot.entries
                .drop(snapshot.currentIndex + 1)
                .filter { it.status == TimerItemStatus.PENDING }
                .sumOf { it.remainingMs }
            val todayGrandTotalMs = todayReadSoFarMs + liveRemainingMs + pendingAfterCurrent
            val totalSessionPlannedMs = snapshot.entries.sumOf { it.totalPlannedMs }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "আজকের মোট পড়ার সময়",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(todayGrandTotalMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "এখন পর্যন্ত পড়া হয়েছে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(todayReadSoFarMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "মোট সেশন (${snapshot.entries.size} টি টাইমার)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(totalSessionPlannedMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Book title & extension badge
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = entry.bookName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (isRinging) statusColors.ringingContainer else if (isPaused) statusColors.pausedContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRinging) statusColors.ringing else if (isPaused) statusColors.paused else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "সময় বাড়ানো: ${entry.extensionsUsed}/$MAX_EXTENSIONS_PER_TIMER",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("extension_count_badge"),
                        )
                    }
                }
            }
        }

        // Circular Canvas Countdown Dial
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth(0.72f)
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 14.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(
                            x = (size.width - diameter) / 2f,
                            y = (size.height - diameter) / 2f,
                        )
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = dialTrack,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )

                        drawArc(
                            color = dialAccent,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isRinging) "00:00" else TimeUtils.formatClock(liveRemainingMs),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFeatureSettings = "tnum",
                                fontSize = 46.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = dialAccent,
                            modifier = Modifier.testTag("session_remaining_time"),
                        )
                        Text(
                            text = if (isRinging) {
                                if (autoAdvanceEnabled && graceRemainingSeconds > 0) {
                                    "পরেরটি $graceRemainingSeconds সে."
                                } else {
                                    "সিদ্ধান্তের অপেক্ষা"
                                }
                            } else {
                                "বাকি সময়"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Ringing alarm card with immediate Stop Alarm + auto-advance countdown
        item {
            AnimatedVisibility(visible = isRinging) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = statusColors.ringingContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ringing_alarm_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = statusColors.ringing)
                            Text(
                                text = "টাইমারের সময় শেষ হয়েছে!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColors.ringing,
                            )
                        }
                        Text(
                            text = if (autoAdvanceEnabled && graceRemainingSeconds > 0) {
                                "সময় না বাড়ালে $graceRemainingSeconds সেকেন্ড পর পরের টাইমার স্বয়ংক্রিয়ভাবে শুরু হবে।"
                            } else if (!autoAdvanceEnabled) {
                                "সময় বাড়ান অথবা পরের টাইমার শুরু করতে নিচে চাপুন।"
                            } else {
                                "পরের টাইমার শুরু হচ্ছে..."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = statusColors.ringing.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                        )
                        if (snapshot.isAlarmRinging) {
                            Button(
                                onClick = onStopAlarmOnly,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = statusColors.ringing,
                                    contentColor = MaterialTheme.colorScheme.surface,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("stop_alarm_button"),
                            ) {
                                Icon(Icons.Rounded.AlarmOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_stop_alarm))
                            }
                        }
                    }
                }
            }
        }

        // Extend time options (+2, +5, +10 minutes)
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (entry.canExtend) {
                            "সময় বাড়ান (সর্বোচ্চ 2 বার • বাকি ${MAX_EXTENSIONS_PER_TIMER - entry.extensionsUsed} বার)"
                        } else {
                            "সর্বোচ্চ 2 বার সময় বাড়ানো হয়েছে"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(2, 5, 10).forEach { mins ->
                            FilledTonalButton(
                                onClick = { onExtend(mins) },
                                enabled = entry.canExtend,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("extend_${mins}_button"),
                            ) {
                                Text(
                                    text = "+$mins মিনিট",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Pause/Resume control (Next/Skip button intentionally removed)
        item {
            if (isPaused) {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("session_resume_button"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_resume))
                }
            } else {
                Button(
                    onClick = onPause,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("session_pause_button"),
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_pause))
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRequestStop,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("session_stop_button"),
            ) {
                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("সেশন বন্ধ করুন")
            }
        }

        // Queue overview
        item {
            Text(
                text = "এই সেশনের বইসমূহ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }

        itemsIndexed(snapshot.entries) { idx, item ->
            val isCurrent = idx == snapshot.currentIndex
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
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
                    val iconTint = when (item.status) {
                        TimerItemStatus.COMPLETED -> statusColors.completed
                        TimerItemStatus.RINGING -> statusColors.ringing
                        TimerItemStatus.PAUSED -> statusColors.paused
                        TimerItemStatus.ACTIVE -> MaterialTheme.colorScheme.primary
                        TimerItemStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Icon(
                        imageVector = when (item.status) {
                            TimerItemStatus.COMPLETED -> Icons.Outlined.CheckCircle
                            TimerItemStatus.RINGING -> Icons.Outlined.NotificationsActive
                            TimerItemStatus.ACTIVE -> Icons.Outlined.PlayArrow
                            TimerItemStatus.PAUSED -> Icons.Outlined.Pause
                            TimerItemStatus.PENDING -> Icons.Outlined.Schedule
                        },
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.bookName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${TimeUtils.formatMinutesBengali(item.baseDurationMinutes)}" +
                                if (item.extensionsUsed > 0) " • এক্সটেনশন ${item.extensionsUsed}/$MAX_EXTENSIONS_PER_TIMER" else "",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = when (item.status) {
                            TimerItemStatus.COMPLETED -> stringResource(R.string.status_completed)
                            TimerItemStatus.ACTIVE -> TimeUtils.formatClock(liveRemainingMs)
                            TimerItemStatus.PAUSED -> TimeUtils.formatClock(item.remainingMs)
                            TimerItemStatus.RINGING -> stringResource(R.string.status_ringing)
                            TimerItemStatus.PENDING -> stringResource(R.string.status_pending)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = iconTint,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun IdleSessionView(
    timerCount: Int,
    totalPlannedSessionMs: Long,
    todaySavedTotalMs: Long,
    onStartSession: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasTimers = timerCount > 0
    val todayGrandTotalMs = todaySavedTotalMs + totalPlannedSessionMs

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("idle_session_view"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp),
                )
            }
            Text(
                text = "এখন কোনো সেশন চলছে না",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            if (hasTimers) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "আজকের মোট পড়ার সময়",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                            Text(
                                text = TimeUtils.formatHoursMinutesBengali(todayGrandTotalMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "এখন পর্যন্ত পড়া হয়েছে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                            Text(
                                text = TimeUtils.formatHoursMinutesBengali(todaySavedTotalMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$timerCount টি টাইমার",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "মোট ${TimeUtils.formatHoursMinutesBengali(totalPlannedSessionMs)} চলবে",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "সেশন শুরু করতে আগে হোম স্ক্রিন থেকে বইয়ের টাইমার যোগ করুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(4.dp))
            if (hasTimers) {
                Button(
                    onClick = onStartSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("idle_start_session_button"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_start_session))
                }
            } else {
                Button(
                    onClick = onGoHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("হোমে যান")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun SessionCompletedView(
    summary: CompletedSessionSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("session_completed_screen"),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Spacer(Modifier.height(12.dp)) }

        item {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(statusColors.completedContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = statusColors.completed,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.session_complete_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.session_complete_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryStatRow("মোট পড়ার সময়", TimeUtils.formatDurationBengali(summary.totalReadMs))
                    SummaryStatRow("সম্পন্ন বই", "${summary.completedBooksCount}/${summary.totalBooksCount} টি")
                    SummaryStatRow("শুরুর সময়", TimeUtils.formatLocalTime(summary.startedAtMs))
                    SummaryStatRow("শেষের সময়", TimeUtils.formatLocalTime(summary.endedAtMs))
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "বইয়ের বিবরণ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    summary.items.forEachIndexed { idx, detail ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = detail.bookName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "নির্ধারিত ${detail.plannedMinutes} মিনিট • এক্সটেনশন ${detail.extensionsUsed}/$MAX_EXTENSIONS_PER_TIMER",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = TimeUtils.formatDurationBengali(detail.actualReadMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = if (detail.completed) statusColors.completed else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (idx < summary.items.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("summary_done_button"),
            ) {
                Text("হোমে ফিরে যান")
            }
        }

        item { Spacer(Modifier.height(48.dp)) }
    }
}

@Composable
private fun SummaryStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
