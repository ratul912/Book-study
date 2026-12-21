package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookTimer

private val QuickMinutes = listOf(5, 10, 15, 20, 30, 45, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerEditorSheet(
    editingTimer: BookTimer?,
    onDismiss: () -> Unit,
    onSave: (bookName: String, durationMinutes: Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bookName by remember(editingTimer) { mutableStateOf(editingTimer?.bookName ?: "") }
    var minutesText by remember(editingTimer) { mutableStateOf((editingTimer?.durationMinutes ?: 15).toString()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }

    val parsedMinutes = minutesText.toIntOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (editingTimer == null) "নতুন বইয়ের টাইমার" else "টাইমার সম্পাদনা",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = bookName,
                onValueChange = {
                    bookName = it
                    if (nameError != null) nameError = null
                },
                label = { Text("বইয়ের নাম") },
                placeholder = { Text("যেমন: শ্রীমদ্ভগবদ্গীতা / উপন্যাস") },
                leadingIcon = {
                    Icon(Icons.Outlined.Book, contentDescription = null)
                },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timer_name_input"),
            )

            Text(
                text = "পড়ার সময় (মিনিট)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Quick duration chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickMinutes.forEach { preset ->
                    FilterChip(
                        selected = parsedMinutes == preset,
                        onClick = {
                            minutesText = preset.toString()
                            durationError = null
                        },
                        label = { Text("$preset মিনিট") },
                        modifier = Modifier.testTag("duration_chip_$preset"),
                    )
                }
            }

            // Stepper + direct input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val cur = (minutesText.toIntOrNull() ?: 1)
                        val next = (cur - 1).coerceAtLeast(1)
                        minutesText = next.toString()
                        durationError = null
                    },
                    modifier = Modifier.testTag("duration_decrease_button"),
                ) {
                    Icon(Icons.Outlined.Remove, contentDescription = "1 মিনিট কমান", modifier = Modifier.size(20.dp))
                }

                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }.take(4)
                        minutesText = filtered
                        if (durationError != null) durationError = null
                    },
                    label = { Text("মিনিট") },
                    leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                    singleLine = true,
                    isError = durationError != null,
                    supportingText = durationError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_duration_input"),
                )

                FilledTonalIconButton(
                    onClick = {
                        val cur = (minutesText.toIntOrNull() ?: 0)
                        val next = (cur + 1).coerceAtMost(720)
                        minutesText = next.toString()
                        durationError = null
                    },
                    modifier = Modifier.testTag("duration_increase_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "1 মিনিট বাড়ান", modifier = Modifier.size(20.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("timer_editor_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val trimmed = bookName.trim()
                        val mins = minutesText.toIntOrNull()
                        var valid = true
                        if (trimmed.isEmpty()) {
                            nameError = "অনুগ্রহ করে বইয়ের নাম লিখুন।"
                            valid = false
                        }
                        if (mins == null || mins <= 0 || mins > 720) {
                            durationError = "1 থেকে 720 এর মধ্যে সঠিক মিনিট দিন।"
                            valid = false
                        }
                        if (valid && mins != null) {
                            onSave(trimmed, mins)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("timer_editor_save"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}
