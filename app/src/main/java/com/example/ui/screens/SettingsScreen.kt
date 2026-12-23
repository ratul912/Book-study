package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.CloudSyncState
import com.example.data.CloudSyncStatus
import com.example.data.FontScaleOption
import com.example.data.ThemeMode
import com.example.ui.theme.LocalStatusColors
import com.example.util.TimeUtils

private val GraceOptionsSeconds = listOf(10, 30, 60, 90, 120)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    userDisplayName: String?,
    userEmail: String?,
    cloudSyncState: CloudSyncState,
    notificationPermissionGranted: Boolean,
    exactAlarmAllowed: Boolean,
    fullScreenIntentAllowed: Boolean,
    batteryOptimizationIgnored: Boolean,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onFontScaleChanged: (FontScaleOption) -> Unit,
    onTaskRemindersEnabledChanged: (Boolean) -> Unit,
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
    var showSignOutConfirm by remember { mutableStateOf(false) }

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

        // Google Account & Cloud Sync card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "সাধক",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = userEmail?.takeIf { it.isNotBlank() } ?: "Google অ্যাকাউন্ট সংযুক্ত",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = when (cloudSyncState.status) {
                                CloudSyncStatus.SYNCED -> Icons.Outlined.CloudDone
                                CloudSyncStatus.ERROR -> Icons.Outlined.WarningAmber
                                else -> Icons.Outlined.CloudSync
                            },
                            contentDescription = "ক্লাউড সিঙ্ক",
                            tint = when (cloudSyncState.status) {
                                CloudSyncStatus.SYNCED -> statusColors.completed
                                CloudSyncStatus.ERROR -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            },
                        )
                    }

                    Text(
                        text = when (cloudSyncState.status) {
                            CloudSyncStatus.SYNCING -> "ক্লাউডে ডেটা সিঙ্ক হচ্ছে…"
                            CloudSyncStatus.SYNCED -> if (cloudSyncState.lastSyncedAtMs > 0L) {
                                "সর্বশেষ সিঙ্ক: ${TimeUtils.formatDateLabel(TimeUtils.localDateKey(cloudSyncState.lastSyncedAtMs))}, ${TimeUtils.formatLocalTime(cloudSyncState.lastSyncedAtMs)}"
                            } else "ক্লাউডে সুরক্ষিত আছে।"
                            CloudSyncStatus.ERROR -> cloudSyncState.lastErrorBn ?: "ক্লাউড সিঙ্কে সমস্যা হয়েছে।"
                            CloudSyncStatus.IDLE -> "বই, সাধনা টাস্ক ও ইতিহাস Google অ্যাকাউন্টে সিঙ্ক হবে।"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (cloudSyncState.status == CloudSyncStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onSyncNow,
                            enabled = cloudSyncState.status != CloudSyncStatus.SYNCING,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_sync_now_button"),
                        ) {
                            if (cloudSyncState.status == CloudSyncStatus.SYNCING) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("সিঙ্ক হচ্ছে")
                            } else {
                                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.auth_sync_now))
                            }
                        }
                        OutlinedButton(
                            onClick = { showSignOutConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_sign_out_button"),
                        ) {
                            Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auth_sign_out))
                        }
                    }
                }
            }
        }

        // Appearance (Theme + Font Scale)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "অ্যাপিয়ারেন্স ও থিম",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("থিম", style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChanged(mode) },
                                label = { Text(mode.labelBn) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("ফন্ট সাইজ", style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FontScaleOption.entries.forEach { option ->
                            FilterChip(
                                selected = settings.fontScale == option,
                                onClick = { onFontScaleChanged(option) },
                                label = { Text(option.labelBn) },
                                modifier = Modifier.testTag("font_chip_${option.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }

        // Alarm, sound & reminders section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "স্মরণিকা ও নোটিফিকেশন",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))

                    SettingSwitchRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "দৈনিক টাস্ক রিমাইন্ডার",
                        subtitle = "ধ্যান, আসন, প্রাণায়াম, মন্ত্র ও পূজার নির্ধারিত সময়ে জানাবে",
                        checked = settings.taskRemindersEnabled,
                        onCheckedChange = onTaskRemindersEnabledChanged,
                        testTag = "setting_task_reminders_switch",
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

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
                            Text(text = "অ্যালার্ম টোন", style = MaterialTheme.typography.bodyLarge)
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

        // Auto-advance & 60s lock-screen window
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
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
                            Text("স্বয়ংক্রিয়ভাবে পরের টাইমার", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "সময় না বাড়ালে নির্দিষ্ট সময় পর পরের বইয়ের টাইমার শুরু হবে",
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
                        text = "স্ক্রিন বন্ধ থাকলেও AlarmClock মোডে কাউন্টডাউন একদম থামবে না। সময় শেষ হলে 1–3 সেকেন্ডের ছোট টোন বেজে ${settings.autoAdvanceSeconds} সেকেন্ডের লক-স্ক্রিন পপআপ দেখাবে (+2, +5, +10 মিনিট যোগ করার সুযোগ, সর্বোচ্চ 2 বার)।",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Permissions & battery reliability
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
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

                    PermissionStatusRow(
                        icon = if (notificationPermissionGranted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        granted = notificationPermissionGranted,
                        title = "নোটিফিকেশন অনুমতি",
                        subtitle = if (notificationPermissionGranted) "চালু আছে — ব্যাকগ্রাউন্ডে টাইমার ও অ্যালার্ম দেখাবে।" else "বন্ধ আছে — টাইমার শেষের নোটিফিকেশন দেখাতে অনুমতি দিন।",
                        actionLabel = if (!notificationPermissionGranted) "চালু করুন" else null,
                        onAction = onRequestNotificationPermission,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    PermissionStatusRow(
                        icon = if (exactAlarmAllowed) Icons.Outlined.CheckCircle else Icons.Outlined.Notifications,
                        granted = exactAlarmAllowed,
                        title = "নির্ভুল অ্যালার্ম অনুমতি",
                        subtitle = if (exactAlarmAllowed) "চালু আছে — স্ক্রিন বন্ধেও সঠিক সময়ে অ্যালার্ম বাজবে।" else "বন্ধ থাকলে ব্যাটারি সেভিংয়ে দেরি হতে পারে।",
                        actionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmAllowed) "সেটিংস" else null,
                        onAction = {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    PermissionStatusRow(
                        icon = if (fullScreenIntentAllowed) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        granted = fullScreenIntentAllowed,
                        title = "লক-স্ক্রিন পপআপ অনুমতি",
                        subtitle = if (fullScreenIntentAllowed) "চালু আছে — ফোন লক থাকলেও পপআপ দেখাবে।" else "বন্ধ থাকলে লক স্ক্রিনে পপআপ নাও আসতে পারে।",
                        actionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !fullScreenIntentAllowed) "চালু করুন" else null,
                        onAction = {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                                Text("ব্যাটারি অপ্টিমাইজেশন (Joyguru Book Time)", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = if (batteryOptimizationIgnored) {
                                        "Unrestricted চালু আছে — স্ক্রিন বন্ধ থাকলেও টাইমার চলবে।"
                                    } else {
                                        "সীমাবদ্ধ আছে — Allow দিন বা অ্যাপ তথ্য → Battery → Unrestricted করুন।"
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
                shape = RoundedCornerShape(14.dp),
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
                    text = "সব পড়া ও সাধনার ইতিহাস মুছে ফেলুন",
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
                    text = "জয়গুরু বুক সময় • v1.0 • অফলাইন + ক্লাউড সিঙ্ক",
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
            text = { Text("সংরক্ষিত সব দিনের পড়ার সেশন, সম্পন্ন সাধনা টাস্ক ও ক্লাউড ইতিহাস মুছে যাবে।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("সাইন আউট করবেন?") },
            text = { Text("আপনার ডেটা ক্লাউডে সুরক্ষিত থাকবে। পরে একই Google অ্যাকাউন্ট দিয়ে আবার সাইন ইন করলে সব ফিরে পাবেন।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(stringResource(R.string.auth_sign_out), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    granted: Boolean,
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) statusColors.completed else statusColors.paused,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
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
