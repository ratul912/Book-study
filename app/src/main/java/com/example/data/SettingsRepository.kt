package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.joyguruDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "joyguru_settings",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val ALARM_SOUND_ENABLED = booleanPreferencesKey("alarm_sound_enabled")
        val ALARM_TONE_URI = stringPreferencesKey("alarm_tone_uri")
        val ALARM_TONE_TITLE = stringPreferencesKey("alarm_tone_title")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val AUTO_ADVANCE_ENABLED = booleanPreferencesKey("auto_advance_enabled")
        val AUTO_ADVANCE_SECONDS = intPreferencesKey("auto_advance_seconds_v2")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val TASK_REMINDERS_ENABLED = booleanPreferencesKey("task_reminders_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.joyguruDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.LIGHT

        val fontScale = prefs[Keys.FONT_SCALE]?.let { raw ->
            runCatching { FontScaleOption.valueOf(raw) }.getOrNull()
        } ?: FontScaleOption.MEDIUM

        AppSettings(
            alarmSoundEnabled = prefs[Keys.ALARM_SOUND_ENABLED] ?: true,
            alarmToneUri = prefs[Keys.ALARM_TONE_URI],
            alarmToneTitle = prefs[Keys.ALARM_TONE_TITLE] ?: "ছোট নোটিফিকেশন টোন",
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            autoAdvanceEnabled = prefs[Keys.AUTO_ADVANCE_ENABLED] ?: true,
            autoAdvanceSeconds = prefs[Keys.AUTO_ADVANCE_SECONDS] ?: DEFAULT_AUTO_ADVANCE_SECONDS,
            themeMode = themeMode,
            fontScale = fontScale,
            taskRemindersEnabled = prefs[Keys.TASK_REMINDERS_ENABLED] ?: true,
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setAlarmSoundEnabled(enabled: Boolean) {
        context.joyguruDataStore.edit { it[Keys.ALARM_SOUND_ENABLED] = enabled }
    }

    suspend fun setAlarmTone(uri: String?, title: String) {
        context.joyguruDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.ALARM_TONE_URI)
            } else {
                prefs[Keys.ALARM_TONE_URI] = uri
            }
            prefs[Keys.ALARM_TONE_TITLE] = title
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.joyguruDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAutoAdvanceBehavior(enabled: Boolean, seconds: Int) {
        context.joyguruDataStore.edit { prefs ->
            prefs[Keys.AUTO_ADVANCE_ENABLED] = enabled
            prefs[Keys.AUTO_ADVANCE_SECONDS] = seconds.coerceIn(5, 300)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.joyguruDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontScale(scale: FontScaleOption) {
        context.joyguruDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setTaskRemindersEnabled(enabled: Boolean) {
        context.joyguruDataStore.edit { it[Keys.TASK_REMINDERS_ENABLED] = enabled }
    }
}
