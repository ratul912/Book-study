package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionSnapshot
import com.example.data.BookTimer
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.TimerItemStatus
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils

private enum class BookFilter(val labelBn: String) {
    ALL("সব বই"),
    IN_PROGRESS("চলমান"),
    COMPLETED("সম্পন্ন"),
}

@Composable
fun BooksScreen(
    timers: List<BookTimer>,
    todaySavedTotalMs: Long,
    sessionSnapshot: ActiveSessionSnapshot,
    liveRemainingMs: Long,
    liveStopwatchMs: Long,
    onAddTimer: () -> Unit,
    onEditTimer: (BookTimer) -> Unit,
    onDeleteTimer: (BookTimer) -> Unit,
    onMoveUp: (BookTimer) -> Unit,
    onMoveDown: (BookTimer) -> Unit,
    onStartSession: () -> Unit,
    onOpenSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLocked = sessionSnapshot.isSessionActiveOrPaused
    val totalPlannedMinutes = remember(timers) { timers.sumOf { it.durationMinutes } }
    val todayReadSoFarMs = todaySavedTotalMs + if (isLocked) liveStopwatchMs else 0L
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BookFilter.ALL) }
    var showSearch by remember { mutableStateOf(false) }
    var timerPendingDelete by remember { mutableStateOf<BookTimer?>(null) }

    val statusByTimerId = remember(sessionSnapshot) {
        if (isLocked) sessionSnapshot.entries.associateBy { it.timerId } else emptyMap()
    }

    val filteredTimers = remember(timers, searchQuery, selectedFilter) {
        timers.filter { timer ->
            val matchesQuery = searchQuery.isBlank() ||
                timer.bookName.contains(searchQuery.trim(), ignoreCase = true) ||
                timer.author.contains(searchQuery.trim(), ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                BookFilter.ALL -> true
                BookFilter.IN_PROGRESS -> timer.totalPages > 0 && timer.readPages < timer.totalPages
                BookFilter.COMPLETED -> timer.totalPages > 0 && timer.readPages >= timer.totalPages
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("books_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "বই লাইব্রেরি",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (timers.isEmpty()) {
                            "আপনার পড়ার বই ও টাইমার তালিকা"
                        } else {
                            "${timers.size} টি বই • মোট ${TimeUtils.formatMinutesBengali(totalPlannedMinutes)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                    modifier = Modifier.testTag("books_search_toggle"),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "বই খুঁজুন")
                }
                if (!isLocked) {
                    IconButton(
                        onClick = onAddTimer,
                        modifier = Modifier.testTag("header_add_timer_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "নতুন বই যোগ করুন",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Optional Search Bar
        if (showSearch) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("বই বা লেখকের নাম লিখুন...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("books_search_input"),
                )
            }
        }

        // Filter chips (matching reference pill style)
        if (timers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BookFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("books_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Edit-lock banner when session is running
        item {
            AnimatedVisibility(visible = isLocked) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.edit_locked_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Book list
        if (filteredTimers.isEmpty()) {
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = if (timers.isEmpty()) stringResource(R.string.empty_timers_title) else "কোনো বই পাওয়া যায়নি",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (timers.isEmpty()) {
                                stringResource(R.string.empty_timers_subtitle)
                            } else {
                                "অন্য ফিল্টার নির্বাচন করুন বা নতুন বই যোগ করুন।"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!isLocked && timers.isEmpty()) {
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
            }
        } else {
            itemsIndexed(
                items = filteredTimers,
                key = { _, item -> item.id },
            ) { index, timer ->
                val actualIndex = timers.indexOfFirst { it.id == timer.id }
                val activeEntry = statusByTimerId[timer.id]
                val status = activeEntry?.status ?: TimerItemStatus.PENDING
                val remaining = when {
                    activeEntry != null && activeEntry.status == TimerItemStatus.ACTIVE -> liveRemainingMs
                    activeEntry != null -> activeEntry.remainingMs
                    else -> null
                }

                BookLibraryCard(
                    index = if (actualIndex >= 0) actualIndex else index,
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

        // Prominent Add New Book CTA button (matching reference board)
        if (!isLocked) {
            item {
                Button(
                    onClick = onAddTimer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("books_add_new_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("নতুন বই যোগ করুন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Quick Book Reading Session launcher / opener card (teal card matching reference board)
        item {
            Card(
                onClick = { if (isLocked) onOpenSession() else onStartSession() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("books_session_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Outlined.Timer else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isLocked) "চলমান পাঠ সেশন দেখুন" else "পাঠ সেশন শুরু করুন",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = if (isLocked) {
                                "বাকি ${TimeUtils.formatClock(liveRemainingMs)} • আজ পড়া ${TimeUtils.formatHoursMinutesBengali(todayReadSoFarMs)}"
                            } else if (timers.isNotEmpty()) {
                                "${timers.size} টি টাইমার • মোট ${TimeUtils.formatMinutesBengali(totalPlannedMinutes)} চলবে"
                            } else {
                                "সেশন শুরু করতে আগে একটি বই যোগ করুন"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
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
private fun BookLibraryCard(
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
    val coverColors = listOf(
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary,
    )
    val (coverBg, coverFg) = coverColors[index % coverColors.size]

    val (statusLabel, badgeBg, badgeFg, badgeIcon) = when (status) {
        TimerItemStatus.ACTIVE -> BookStatusQuad(
            stringResource(R.string.status_active),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Outlined.PlayArrow,
        )
        TimerItemStatus.PAUSED -> BookStatusQuad(
            stringResource(R.string.status_paused),
            statusColors.pausedContainer,
            statusColors.paused,
            Icons.Outlined.PauseCircle,
        )
        TimerItemStatus.RINGING -> BookStatusQuad(
            stringResource(R.string.status_ringing),
            statusColors.ringingContainer,
            statusColors.ringing,
            Icons.Rounded.Alarm,
        )
        TimerItemStatus.COMPLETED -> BookStatusQuad(
            stringResource(R.string.status_completed),
            statusColors.completedContainer,
            statusColors.completed,
            Icons.Outlined.CheckCircle,
        )
        TimerItemStatus.PENDING -> BookStatusQuad(
            stringResource(R.string.status_pending),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Outlined.Schedule,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (status == TimerItemStatus.ACTIVE) 3.dp else 1.dp),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timer_card_${timer.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = if (editingEnabled) 6.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Warm styled book cover thumbnail
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(coverBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Book,
                        contentDescription = null,
                        tint = coverFg,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = timer.bookName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (timer.author.isNotBlank()) {
                        Text(
                            text = timer.author,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "টাইমার ${TimeUtils.formatMinutesBengali(timer.durationMinutes)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        if (extensionsUsed > 0) {
                            Text(
                                text = "+$extensionsUsed/$MAX_EXTENSIONS_PER_TIMER",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }

                    if (timer.totalPages > 0) {
                        val percent = (timer.progressFraction * 100).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { timer.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = coverFg,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                            Text(
                                text = "${timer.readPages}/${timer.totalPages} ($percent%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!editingEnabled) {
                        Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(badgeIcon, contentDescription = statusLabel, modifier = Modifier.size(13.dp), tint = badgeFg)
                                Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = badgeFg)
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "উপরে নিন", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier.testTag("timer_move_down_${timer.id}"),
                    ) {
                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "নিচে নিন", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("timer_edit_${timer.id}"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.action_edit), modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("timer_delete_${timer.id}"),
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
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

private data class BookStatusQuad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
