package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MalaType
import com.example.data.SadhanaCategory
import com.example.data.SadhanaTask
import com.example.ui.components.categoryColors
import com.example.ui.components.categoryIcon
import com.example.util.TimeUtils

private val TaskPresetMinutes = listOf(10, 15, 20, 30, 45, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    editingTask: SadhanaTask?,
    preselectedCategory: SadhanaCategory?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: SadhanaCategory,
        durationMinutes: Int,
        timerEnabled: Boolean,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        mantraName: String,
        malaType: MalaType,
        malaCount: Int,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingTask) { mutableStateOf(editingTask?.name ?: "") }
    var category by remember(editingTask, preselectedCategory) {
        mutableStateOf(editingTask?.category ?: preselectedCategory ?: SadhanaCategory.MEDITATION)
    }
    var timerEnabled by remember(editingTask) { mutableStateOf(editingTask?.timerEnabled ?: true) }
    var durationText by remember(editingTask) { mutableStateOf((editingTask?.durationMinutes ?: 20).toString()) }
    var reminderEnabled by remember(editingTask) { mutableStateOf(editingTask?.reminderEnabled ?: false) }
    var reminderHour by remember(editingTask) { mutableIntStateOf(editingTask?.reminderHour ?: 6) }
    var reminderMinute by remember(editingTask) { mutableIntStateOf(editingTask?.reminderMinute ?: 0) }
    var mantraName by remember(editingTask) { mutableStateOf(editingTask?.mantraName ?: "") }
    var malaType by remember(editingTask) { mutableStateOf(editingTask?.malaType ?: MalaType.MALA_108) }
    var malaCountText by remember(editingTask) { mutableStateOf((editingTask?.malaCount ?: 1).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedMalaCount = malaCountText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val totalJapa = malaType.beadsPerMala * parsedMalaCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (editingTask == null) "নতুন সাধনা টাস্ক" else "টাস্ক সম্পাদনা করুন",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Category selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "বিভাগ নির্বাচন করুন",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SadhanaCategory.entries.forEach { cat ->
                        val colors = categoryColors(cat)
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (name.isBlank()) {
                                    name = cat.labelBn
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    tint = colors.content,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = { Text(cat.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.container,
                                selectedLabelColor = colors.content,
                            ),
                            modifier = Modifier.testTag("editor_category_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = null
                },
                label = { Text("টাস্কের নাম") },
                placeholder = { Text("যেমন: প্রাতঃ ধ্যান / সূর্যনমস্কার") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_name_input"),
            )

            // Mantra configuration section
            if (category == SadhanaCategory.MANTRA) {
                Surface(
                    color = categoryColors(SadhanaCategory.MANTRA).container,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "মন্ত্র কনফিগারেশন",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = categoryColors(SadhanaCategory.MANTRA).content,
                        )
                        OutlinedTextField(
                            value = mantraName,
                            onValueChange = { mantraName = it },
                            label = { Text("মন্ত্রের নাম") },
                            placeholder = { Text("যেমন: ওঁ নমঃ শিবায় / হরে কৃষ্ণ") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mantra_name_input"),
                        )

                        Text(
                            text = "মালার ধরন",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        MalaType.entries.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { malaType = option }
                                    .padding(vertical = 4.dp)
                                    .testTag("mala_type_${option.beadsPerMala}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = malaType == option,
                                    onClick = { malaType = option },
                                )
                                Column {
                                    Text(
                                        text = option.labelBn,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = option.descriptionBn,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = malaCountText,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 4) {
                                    malaCountText = input
                                    validationError = null
                                }
                            },
                            label = { Text("মালার সংখ্যা (${malaType.labelBn})") },
                            placeholder = { Text("যেমন: 3") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mala_count_input"),
                        )

                        // Live math preview
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "মোট জপের লক্ষ্য",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${malaType.beadsPerMala} × $parsedMalaCount = $totalJapa বার",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = categoryColors(SadhanaCategory.MANTRA).content,
                                    modifier = Modifier.testTag("mantra_formula_preview"),
                                )
                                Text(
                                    text = "$parsedMalaCount ${malaType.labelBn} (${malaType.descriptionBn})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Timer mode switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("টাইমার মোড", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "স্ক্রিন বন্ধ থাকলেও AlarmClock মোডে নিখুঁতভাবে চলবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = timerEnabled,
                    onCheckedChange = { timerEnabled = it },
                    modifier = Modifier.testTag("task_timer_enabled_switch"),
                )
            }

            if (timerEnabled) {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 4) {
                            durationText = input
                            validationError = null
                        }
                    },
                    label = { Text("সময় (মিনিট)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_duration_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskPresetMinutes.forEach { preset ->
                        FilterChip(
                            selected = durationText == preset.toString(),
                            onClick = { durationText = preset.toString() },
                            label = { Text("$preset মি.") },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Reminder mode switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("দৈনিক রিমাইন্ডার", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "প্রতিদিন নির্দিষ্ট সময়ে নোটিফিকেশন পাঠাবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    modifier = Modifier.testTag("task_reminder_enabled_switch"),
                )
            }

            if (reminderEnabled) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "নির্ধারিত সময়: ${TimeUtils.formatReminderTime(reminderHour, reminderMinute)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { reminderHour = (reminderHour + 23) % 24 }) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "ঘণ্টা কমান")
                                }
                                Text(
                                    text = "${reminderHour.toString().padStart(2, '0')} ঘণ্টা",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(onClick = { reminderHour = (reminderHour + 1) % 24 }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "ঘণ্টা বাড়ান")
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { reminderMinute = (reminderMinute + 55) % 60 }) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "মিনিট কমান")
                                }
                                Text(
                                    text = "${reminderMinute.toString().padStart(2, '0')} মি.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(onClick = { reminderMinute = (reminderMinute + 5) % 60 }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "মিনিট বাড়ান")
                                }
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val parsedMinutes = durationText.toIntOrNull() ?: 0
                        val count = malaCountText.toIntOrNull() ?: 0
                        when {
                            trimmedName.isEmpty() -> validationError = "অনুগ্রহ করে টাস্কের নাম লিখুন।"
                            timerEnabled && parsedMinutes < 1 -> validationError = "অনুগ্রহ করে 1 বা তার বেশি মিনিট দিন।"
                            category == SadhanaCategory.MANTRA && count < 1 -> validationError = "মালার সংখ্যা কমপক্ষে 1 হতে হবে।"
                            else -> onSave(
                                trimmedName,
                                category,
                                parsedMinutes.coerceAtLeast(1),
                                timerEnabled,
                                reminderEnabled,
                                reminderHour,
                                reminderMinute,
                                mantraName.trim(),
                                malaType,
                                count.coerceAtLeast(1),
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_task_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
