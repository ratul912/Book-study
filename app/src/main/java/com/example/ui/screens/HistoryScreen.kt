package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyHistoryGroup
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.MalaType
import com.example.data.SadhanaCategory
import com.example.data.SessionHistoryItem
import com.example.data.TaskCompletion
import com.example.ui.components.categoryColors
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils
import java.util.Calendar

@Composable
fun HistoryScreen(
    historyGroups: List<DailyHistoryGroup>,
    taskCompletions: List<TaskCompletion>,
    todayTotalMs: Long,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    val initialCal = remember { Calendar.getInstance() }
    var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf<String?>(null) }

    val todayKey = remember { TimeUtils.localDateKey() }

    val activeDates = remember(historyGroups, taskCompletions) {
        buildSet {
            historyGroups.forEach { add(it.localDateKey) }
            taskCompletions.forEach { add(it.localDateKey) }
        }
    }

    val visibleHistoryGroups = remember(historyGroups, selectedDateKey) {
        val key = selectedDateKey ?: return@remember historyGroups
        historyGroups.filter { it.localDateKey == key }
    }

    val visibleTaskCompletions = remember(taskCompletions, selectedDateKey) {
        val key = selectedDateKey ?: return@remember taskCompletions
        taskCompletions.filter { it.localDateKey == key }
    }

    val totalSessionsCount = remember(visibleHistoryGroups) {
        visibleHistoryGroups.sumOf { it.sessions.size }
    }
    val totalSessionDurationMs = remember(visibleHistoryGroups) {
        visibleHistoryGroups.sumOf { it.totalReadMs }
    }
    val totalTasksDurationMs = remember(visibleTaskCompletions) {
        visibleTaskCompletions.sumOf { it.durationMs }
    }
    val totalJapaCount = remember(visibleTaskCompletions) {
        visibleTaskCompletions.sumOf { it.japaCount }
    }
    val totalSmallMalas = remember(visibleTaskCompletions) {
        visibleTaskCompletions
            .filter { it.category == SadhanaCategory.MANTRA && it.malaType == MalaType.MALA_108 }
            .sumOf { it.malaCount }
    }
    val totalBigMalas = remember(visibleTaskCompletions) {
        visibleTaskCompletions
            .filter { it.category == SadhanaCategory.MANTRA && it.malaType == MalaType.MALA_1008 }
            .sumOf { it.malaCount }
    }
    val totalBooksCompleted = remember(visibleHistoryGroups) {
        visibleHistoryGroups.sumOf { g -> g.sessions.sumOf { it.completedCount } }
    }

    val hasAnyData = historyGroups.isNotEmpty() || taskCompletions.isNotEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ইতিহাস",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (selectedDateKey == null) {
                            "সব দিনের পড়া ও সাধনার সারাংশ"
                        } else {
                            "ফিল্টার: ${TimeUtils.formatDateLabel(selectedDateKey!!)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDateKey != null) {
                        TextButton(onClick = { selectedDateKey = null }) {
                            Text("সব দিন")
                        }
                    }
                    if (hasAnyData) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("history_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "ইতিহাস মুছে ফেলুন",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        // Interactive Monthly Calendar Card
        item {
            MonthlyCalendarCard(
                year = displayedYear,
                monthZeroIndexed = displayedMonth,
                todayKey = todayKey,
                selectedDateKey = selectedDateKey,
                activeDates = activeDates,
                onPrevMonth = {
                    if (displayedMonth == 0) {
                        displayedMonth = 11
                        displayedYear -= 1
                    } else {
                        displayedMonth -= 1
                    }
                },
                onNextMonth = {
                    if (displayedMonth == 11) {
                        displayedMonth = 0
                        displayedYear += 1
                    } else {
                        displayedMonth += 1
                    }
                },
                onSelectDate = { key ->
                    selectedDateKey = if (selectedDateKey == key) null else key
                },
            )
        }

        // Today reading banner (preserved requirement)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "এখন পর্যন্ত পড়া হয়েছে (আজ)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Text(
                            text = TimeUtils.formatHoursMinutesBengali(todayTotalMs),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "$totalBooksCompleted",
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "সম্পন্ন বই",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 3 Summary Cards: পাঠ সেশন, টাস্ক সম্পন্ন, মন্ত্র জপ
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryStatCard(
                    icon = Icons.Outlined.MenuBook,
                    title = "পাঠ সেশন",
                    value = "$totalSessionsCount টি",
                    subtitle = TimeUtils.formatHoursMinutesBengali(totalSessionDurationMs),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    icon = Icons.Outlined.SelfImprovement,
                    title = "টাস্ক সম্পন্ন",
                    value = "${visibleTaskCompletions.size} টি",
                    subtitle = TimeUtils.formatHoursMinutesBengali(totalTasksDurationMs),
                    containerColor = categoryColors(SadhanaCategory.MEDITATION).container,
                    accentColor = categoryColors(SadhanaCategory.MEDITATION).content,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "মন্ত্র জপ",
                    value = "$totalJapaCount বার",
                    subtitle = buildString {
                        if (totalSmallMalas > 0) append("$totalSmallMalas ছোটো ")
                        if (totalBigMalas > 0) append("$totalBigMalas বড়")
                        if (totalSmallMalas == 0 && totalBigMalas == 0) append("0 মালা")
                    }.trim(),
                    containerColor = categoryColors(SadhanaCategory.MANTRA).container,
                    accentColor = categoryColors(SadhanaCategory.MANTRA).content,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (visibleHistoryGroups.isEmpty() && visibleTaskCompletions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Text(
                            text = if (selectedDateKey == null) "এখনও কোনো ইতিহাস সংরক্ষিত হয়নি" else "এই তারিখে কোনো রেকর্ড নেই",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "পড়ার সেশন বা সাধনা টাস্ক সম্পন্ন হলে তারিখভিত্তিক সারাংশ ও জপের হিসাব এখানে দেখাবে।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            // Reading sessions grouped by date (preserved)
            if (visibleHistoryGroups.isNotEmpty()) {
                item {
                    Text(
                        text = "বই পড়ার সেশন",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                visibleHistoryGroups.forEach { group ->
                    item(key = "header_${group.localDateKey}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = TimeUtils.formatDateLabel(group.localDateKey),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "মোট ${TimeUtils.formatDurationBengali(group.totalReadMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    items(
                        items = group.sessions,
                        key = { "sess_${it.id}_${it.startedAtMs}" },
                    ) { session ->
                        SessionHistoryCard(session = session)
                    }
                }
            }

            // Completed Sadhana tasks list
            if (visibleTaskCompletions.isNotEmpty()) {
                item {
                    Text(
                        text = "সম্পন্ন সাধনা কার্যক্রম",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                items(
                    items = visibleTaskCompletions,
                    key = { "tc_${it.id}_${it.completedAtMs}" },
                ) { completion ->
                    TaskCompletionCard(completion = completion)
                }
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.confirm_clear_history_title)) },
            text = { Text("সংরক্ষিত সব দিনের পড়ার সেশন, সম্পন্ন সাধনা টাস্ক ও জপের হিসাব মুছে যাবে।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun MonthlyCalendarCard(
    year: Int,
    monthZeroIndexed: Int,
    todayKey: String,
    selectedDateKey: String?,
    activeDates: Set<String>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val firstDayOfWeek = remember(year, monthZeroIndexed) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday
    }
    val daysInMonth = remember(year, monthZeroIndexed) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "আগের মাস")
                }
                Text(
                    text = TimeUtils.monthYearLabel(year, monthZeroIndexed),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "পরের মাস")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                TimeUtils.bengaliWeekdaysShort.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val totalCells = firstDayOfWeek + daysInMonth
            val rows = (totalCells + 6) / 7
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstDayOfWeek + 1
                        if (dayNum in 1..daysInMonth) {
                            val dateKey = TimeUtils.dateKeyFor(year, monthZeroIndexed, dayNum)
                            val isSelected = selectedDateKey == dateKey
                            val isToday = todayKey == dateKey
                            val hasData = activeDates.contains(dateKey)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(dateKey) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    if (hasData) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.secondary
                                                ),
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    subtitle: String,
    containerColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SessionHistoryCard(session: SessionHistoryItem) {
    val statusColors = LocalStatusColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${TimeUtils.formatLocalTime(session.startedAtMs)} – ${TimeUtils.formatLocalTime(session.endedAtMs)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = TimeUtils.formatDurationBengali(session.totalReadMs),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (session.items.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                session.items.forEach { detail ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (detail.completed) statusColors.completed else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = detail.bookName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = buildString {
                                append(TimeUtils.formatDurationBengali(detail.actualReadMs))
                                if (detail.extensionsUsed > 0) {
                                    append(" (+${detail.extensionsUsed}/$MAX_EXTENSIONS_PER_TIMER)")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCompletionCard(completion: TaskCompletion) {
    val colors = categoryColors(completion.category)
    val statusColors = LocalStatusColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = colors.container,
                shape = CircleShape,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(completion.category),
                        contentDescription = completion.category.labelBn,
                        tint = colors.content,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = completion.taskName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = buildString {
                        append(TimeUtils.formatDateLabel(completion.localDateKey))
                        append(" • ${TimeUtils.formatLocalTime(completion.completedAtMs)}")
                        if (completion.durationMs > 0L) {
                            append(" • ${TimeUtils.formatDurationBengali(completion.durationMs)}")
                        }
                        if (completion.category == SadhanaCategory.MANTRA && completion.japaCount > 0) {
                            append(" • ${completion.japaCount} বার (${completion.malaCount} ${completion.malaType.labelBn})")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = "সম্পন্ন",
                tint = statusColors.completed,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
