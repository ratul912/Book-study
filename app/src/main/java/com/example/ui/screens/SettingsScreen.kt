package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.ui.theme.LocalStatusColors

private val GraceOptionsSeconds = listOf(10, 30, 60, 90, 120)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    notificationPermissionGranted: Boolean,
    exactAlarmAllowed: Boolean,
    fullScreenIntentAllowed: Boolean,
    batteryOptimizationIgnored: Boolean,
    onAlarmSoundChanged: (Boolean) -> Unit,
    onAlarmToneSelected: (uri: String?, title: String) -> Unit,
    onVibrationChanged: (Boolean) -> Unit,
    onAutoAdvanceChanged: (enabled: Boolean, seconds: Int) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    var showClearConfirm by remember { mutableStateOf(false) }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (pickedUri != null) {
                val ringtone = runCatching { RingtoneManager.getRingtone(context, pickedUri) }.getOrNull()
                val title = ringtone?.getTitle(context)?.takeIf { it.isNotBlank() } ?: "নির্বাচিত টোন"
                onAlarmToneSelected(pickedUri.toString(), title)
            } else {
                onAlarmToneSelected(null, "ছোট নোটিফিকেশন টোন")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "সেটিংস",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        // Alarm & sound section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "অ্যালার্ম ও সাউন্ড",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))

                    SettingSwitchRow(
                        icon = Icons.Outlined.Alarm,
                        title = "অ্যালার্ম সাউন্ড",
                        subtitle = "টাইমার শেষ হলে নির্বাচিত টোন বাজাবে",
                        checked = settings.alarmSoundEnabled,
                        onCheckedChange = onAlarmSoundChanged,
                        testTag = "setting_sound_switch",
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = settings.alarmSoundEnabled) {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "নোটিফিকেশন টোন নির্বাচন করুন")
                                    settings.alarmToneUri?.let {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                    }
                                }
                                runCatching { ringtonePickerLauncher.launch(intent) }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("setting_tone_picker"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = if (settings.alarmSoundEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "অ্যালার্ম টোন",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = settings.alarmToneTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "বদলান",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    SettingSwitchRow(
                        icon = Icons.Outlined.Vibration,
                        title = "ভাইব্রেশন",
                        subtitle = "টাইমার শেষ হলে হালকা ভাইব্রেশন দেবে",
                        checked = settings.vibrationEnabled,
                        onCheckedChange = onVibrationChanged,
                        testTag = "setting_vibration_switch",
                    )
                }
            }
        }

        // Auto-advance & 5s tone behavior section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "টাইমার শেষ হওয়ার পরের আচরণ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "স্বয়ংক্রিয়ভাবে পরের টাইমার",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "সময় না বাড়ালে নির্দিষ্ট সময় পর পরের বইয়ের টাইমার শুরু হবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.autoAdvanceEnabled,
                            onCheckedChange = { enabled ->
                                onAutoAdvanceChanged(enabled, settings.autoAdvanceSeconds)
                            },
                            modifier = Modifier.testTag("setting_auto_advance_switch"),
                        )
                    }

                    Text(
                        text = "লক-স্ক্রিন পপআপ ও অপেক্ষার সময় (ডিফল্ট 60 সেকেন্ড)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GraceOptionsSeconds.forEach { sec ->
                            FilterChip(
                                selected = settings.autoAdvanceSeconds == sec,
                                onClick = {
                                    onAutoAdvanceChanged(settings.autoAdvanceEnabled, sec)
                                },
                                label = { Text("$sec সেকেন্ড") },
                                modifier = Modifier.testTag("grace_chip_$sec"),
                            )
                        }
                    }

                    Text(
                        text = "একটি টাইমার শেষ হলে একবার ছোট নোটিফিকেশন টোন (1-3 সেকেন্ড) বাজবে এবং ফোন লক থাকলেও স্ক্রিন জ্বলে ${settings.autoAdvanceSeconds} সেকেন্ডের সময় বাড়ানোর পপআপ দেখাবে। এই সময়ে +2, +5 বা +10 মিনিট যোগ করা যাবে (সর্বোচ্চ 2 বার)। " +
                            if (settings.autoAdvanceEnabled) {
                                "সময় না বাড়ালে ${settings.autoAdvanceSeconds} সেকেন্ড পর পরের টাইমার নিজেই শুরু হবে।"
                            } else {
                                "ম্যানুয়াল মোড চালু আছে, তাই আপনি চাপ না দেওয়া পর্যন্ত পরের টাইমার শুরু হবে না।"
                            },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Permissions & reliability section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "অনুমতি ও নির্ভরযোগ্যতা",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    // Notifications permission
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (notificationPermissionGranted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (notificationPermissionGranted) statusColors.completed else statusColors.paused,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "নোটিফিকেশন অনুমতি",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = if (notificationPermissionGranted) {
                                    "চালু আছে — ব্যাকগ্রাউন্ডে টাইমার ও অ্যালার্ম দেখাবে।"
                                } else {
                                    "বন্ধ আছে — অনুমতি না দিলে অ্যাপ বন্ধ থাকলে টাইমার শেষের নোটিফিকেশন দেখা যাবে না।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!notificationPermissionGranted) {
                            TextButton(onClick = onRequestNotificationPermission) {
                                Text("চালু করুন")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Exact alarm permission (Android 12+)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (exactAlarmAllowed) Icons.Outlined.CheckCircle else Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = if (exactAlarmAllowed) statusColors.completed else statusColors.paused,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "নির্ভুল অ্যালার্ম অনুমতি",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = if (exactAlarmAllowed) {
                                    "চালু আছে — স্ক্রিন বন্ধ থাকলেও সঠিক সময়ে টাইমার শেষ হবে।"
                                } else {
                                    "বন্ধ থাকলে ব্যাটারি-সেভিং মোডে অ্যালার্ম কয়েক মিনিট দেরিতে বাজতে পারে।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmAllowed) {
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                            ) {
                                Text("সেটিংস")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Full-screen lock-screen popup permission (Android 14+)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (fullScreenIntentAllowed) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (fullScreenIntentAllowed) statusColors.completed else statusColors.paused,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "লক-স্ক্রিন পপআপ অনুমতি",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = if (fullScreenIntentAllowed) {
                                    "চালু আছে — মোবাইল লক থাকলেও টাইমার শেষ হলে লাইট জ্বলে পপআপ দেখাবে।"
                                } else {
                                    "বন্ধ থাকলে লক স্ক্রিনে সময় বাড়ানোর ফুল-স্ক্রিন পপআপ নাও আসতে পারে।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !fullScreenIntentAllowed) {
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                            ) {
                                Text("চালু করুন")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Battery optimization status + direct dialog & App Info shortcut
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (batteryOptimizationIgnored) Icons.Outlined.CheckCircle else Icons.Outlined.BatteryAlert,
                                contentDescription = null,
                                tint = if (batteryOptimizationIgnored) statusColors.completed else statusColors.paused,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ব্যাটারি অপ্টিমাইজেশন (Joyguru Book Time)",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = if (batteryOptimizationIgnored) {
                                        "Unrestricted চালু আছে — পাওয়ার বাটন চাপলেও টাইমার চলবে।"
                                    } else {
                                        "সীমাবদ্ধ আছে — সরাসরি Allow দিন অথবা অ্যাপ তথ্য পেজ থেকে Battery → Unrestricted করুন।"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            if (!batteryOptimizationIgnored) {
                                TextButton(
                                    onClick = {
                                        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(directIntent) }
                                            .onFailure { runCatching { context.startActivity(fallbackIntent) } }
                                    },
                                    modifier = Modifier.testTag("settings_battery_allow_button"),
                                ) {
                                    Text("চালু করুন")
                                }
                            }
                            TextButton(
                                onClick = {
                                    val appInfoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(appInfoIntent) }
                                },
                                modifier = Modifier.testTag("settings_app_info_button"),
                            ) {
                                Text("অ্যাপ তথ্য")
                            }
                        }
                    }
                }
            }
        }

        // Data management
        item {
            OutlinedButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_clear_history_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "সব পড়ার ইতিহাস মুছে ফেলুন",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // Footer
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "জয়গুরু বুক সময় • v1.0 • Android 11+",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.confirm_clear_history_title)) },
            text = { Text(stringResource(R.string.confirm_clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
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
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
