package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveTaskSnapshot
import com.example.data.SadhanaCategory
import com.example.data.SadhanaTask
import com.example.data.TaskCompletion
import com.example.data.TaskTimerPhase
import com.example.ui.components.categoryColors
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils

@Composable
fun TasksScreen(
    tasks: List<SadhanaTask>,
    todayCompletions: List<TaskCompletion>,
    activeTask: ActiveTaskSnapshot,
    liveRemainingMs: Long,
    liveElapsedMs: Long,
    onAddTask: (SadhanaCategory?) -> Unit,
    onEditTask: (SadhanaTask) -> Unit,
    onDeleteTask: (SadhanaTask) -> Unit,
    onStartTask: (SadhanaTask) -> Unit,
    onPauseTask: () -> Unit,
    onResumeTask: () -> Unit,
    onFinishTask: () -> Unit,
    onCancelActiveTask: () -> Unit,
    onIncrementMala: () -> Unit,
    onDecrementMala: () -> Unit,
    onQuickCompleteTask: (SadhanaTask) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf<SadhanaCategory?>(null) }
    var deleteCandidate by remember { mutableStateOf<SadhanaTask?>(null) }

    val filteredTasks = remember(tasks, selectedCategory) {
        if (selectedCategory == null) tasks else tasks.filter { it.category == selectedCategory }
    }
    val completedTaskIdsToday = remember(todayCompletions) {
        todayCompletions.map { it.taskId }.toSet()
    }
    val completedCountToday = remember(tasks, todayCompletions) {
        tasks.count { task -> completedTaskIdsToday.contains(task.id) || todayCompletions.any { it.taskName == task.name } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tasks_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "টাস্ক তালিকা",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "আজ $completedCountToday / ${tasks.size} সম্পন্ন",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = { onAddTask(selectedCategory) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tasks_add_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("নতুন টাস্ক")
                }
            }
        }

        // Category filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("সব (${tasks.size})") },
                    modifier = Modifier.testTag("task_filter_all"),
                )
                SadhanaCategory.entries.forEach { category ->
                    val colors = categoryColors(category)
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = colors.content,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        label = { Text(category.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.container,
                            selectedLabelColor = colors.content,
                        ),
                        modifier = Modifier.testTag("task_filter_${category.name.lowercase()}"),
                    )
                }
            }
        }

        // Live active task card
        if (activeTask.isActiveOrPaused) {
            item(key = "active_task_card") {
                ActiveTaskLiveCard(
                    activeTask = activeTask,
                    liveRemainingMs = liveRemainingMs,
                    liveElapsedMs = liveElapsedMs,
                    onPause = onPauseTask,
                    onResume = onResumeTask,
                    onFinish = onFinishTask,
                    onCancel = onCancelActiveTask,
                    onIncrementMala = onIncrementMala,
                    onDecrementMala = onDecrementMala,
                )
            }
        }

        if (filteredTasks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val icon = selectedCategory?.let { categoryIcon(it) } ?: Icons.Outlined.CheckCircle
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = if (selectedCategory == null) {
                                "এখনও কোনো সাধনা টাস্ক নেই"
                            } else {
                                "${selectedCategory?.labelBn} বিভাগে কোনো টাস্ক নেই"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "ধ্যান, আসন, প্রাণায়াম, মন্ত্র (ছোটো/বড় মালা) বা পূজার টাস্ক যোগ করে টাইমার বা রিমাইন্ডার সেট করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { onAddTask(selectedCategory) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .height(48.dp)
                                .testTag("tasks_empty_add_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("প্রথম টাস্ক যোগ করুন")
                        }
                    }
                }
            }
        } else {
            items(
                items = filteredTasks,
                key = { it.id },
            ) { task ->
                val isDoneToday = completedTaskIdsToday.contains(task.id) ||
                    todayCompletions.any { it.taskName == task.name }
                val isRunningThis = activeTask.isActiveOrPaused && activeTask.taskId == task.id
                TaskListCard(
                    task = task,
                    isDoneToday = isDoneToday,
                    isActiveNow = isRunningThis,
                    onStart = { onStartTask(task) },
                    onQuickComplete = { onQuickCompleteTask(task) },
                    onEdit = { onEditTask(task) },
                    onDelete = { deleteCandidate = task },
                )
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    deleteCandidate?.let { task ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("টাস্ক মুছে ফেলবেন?") },
            text = { Text("${task.name} তালিকা থেকে স্থায়ীভাবে মুছে যাবে।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        onDeleteTask(task)
                    },
                    modifier = Modifier.testTag("confirm_delete_task_button"),
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActiveTaskLiveCard(
    activeTask: ActiveTaskSnapshot,
    liveRemainingMs: Long,
    liveElapsedMs: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
    onIncrementMala: () -> Unit,
    onDecrementMala: () -> Unit,
) {
    val colors = categoryColors(activeTask.category)
    val isRunning = activeTask.phase == TaskTimerPhase.RUNNING
    val hasCountdown = activeTask.durationMs > 0L
    val progress = if (hasCountdown) {
        (1f - (liveRemainingMs.toFloat() / activeTask.durationMs.toFloat())).coerceIn(0f, 1f)
    } else if (activeTask.category == SadhanaCategory.MANTRA && activeTask.targetMalaCount > 0) {
        (activeTask.completedMalas.toFloat() / activeTask.targetMalaCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.container),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_task_live_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.content.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(activeTask.category),
                            contentDescription = null,
                            tint = colors.content,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRunning) "চলমান • ${activeTask.category.labelBn}" else "বিরতি • ${activeTask.category.labelBn}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.content,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = activeTask.taskName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("active_task_cancel_button"),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "বাতিল করুন")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (hasCountdown) TimeUtils.formatClock(liveRemainingMs) else TimeUtils.formatStopwatch(liveElapsedMs),
                        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                    )
                    Text(
                        text = if (hasCountdown) {
                            "মোট ${TimeUtils.formatMinutesBengali((activeTask.durationMs / 60_000L).toInt())} • অতিক্রান্ত ${TimeUtils.formatStopwatch(liveElapsedMs)}"
                        } else {
                            "সময় গণনা চলছে (টাইমার ছাড়াই)"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (hasCountdown || activeTask.category == SadhanaCategory.MANTRA) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = colors.content,
                    trackColor = colors.content.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

            // Mantra mala counter controls
            if (activeTask.category == SadhanaCategory.MANTRA) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (activeTask.mantraName.isNotBlank()) {
                                Text(
                                    text = activeTask.mantraName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val targetJapa = activeTask.targetMalaCount * activeTask.malaType.beadsPerMala
                            Text(
                                text = "${activeTask.completedMalas} / ${activeTask.targetMalaCount} ${activeTask.malaType.labelBn} (${activeTask.completedJapaCount} / $targetJapa বার)",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.content,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = onDecrementMala,
                                enabled = activeTask.completedMalas > 0,
                                modifier = Modifier.testTag("task_mala_decrement"),
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "1 মালা কমান")
                            }
                            Button(
                                onClick = onIncrementMala,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.content),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("task_mala_increment"),
                            ) {
                                Text("+1 ${activeTask.malaType.labelBn}")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = if (isRunning) onPause else onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.content),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("active_task_pause_resume"),
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "বিরতি" else "চালু করুন")
                }
                OutlinedButton(
                    onClick = onFinish,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("active_task_finish"),
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("সম্পন্ন করুন")
                }
            }
        }
    }
}

@Composable
private fun TaskListCard(
    task: SadhanaTask,
    isDoneToday: Boolean,
    isActiveNow: Boolean,
    onStart: () -> Unit,
    onQuickComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = categoryColors(task.category)
    val statusColors = LocalStatusColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActiveNow) 3.dp else 1.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.container,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(task.category),
                            contentDescription = task.category.labelBn,
                            tint = colors.content,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = task.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(task.category.labelBn)
                            if (task.category == SadhanaCategory.MANTRA) {
                                append(" • ${task.malaCount} ${task.malaType.labelBn} (${task.totalJapaTarget} বার)")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onQuickComplete,
                    modifier = Modifier.testTag("task_quick_complete_${task.id}"),
                ) {
                    Icon(
                        imageVector = if (isDoneToday) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isDoneToday) "সম্পন্ন" else "সম্পন্ন চিহ্ন দিন",
                        tint = if (isDoneToday) statusColors.completed else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Badges row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (task.timerEnabled) {
                    TaskBadge(
                        icon = Icons.Outlined.Alarm,
                        label = TimeUtils.formatMinutesBengali(task.durationMinutes),
                    )
                }
                if (task.reminderEnabled) {
                    TaskBadge(
                        icon = Icons.Outlined.NotificationsActive,
                        label = TimeUtils.formatReminderTime(task.reminderHour, task.reminderMinute),
                    )
                }
                if (task.category == SadhanaCategory.MANTRA && task.mantraName.isNotBlank()) {
                    TaskBadge(
                        icon = null,
                        label = "${task.mantraName} • ${task.japaFormulaText}",
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("task_edit_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "সম্পাদনা",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("task_delete_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "মুছে ফেলুন",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onStart,
                    enabled = !isActiveNow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("task_start_${task.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isActiveNow) "চলমান" else "শুরু করুন")
                }
            }
        }
    }
}

@Composable
private fun TaskBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
