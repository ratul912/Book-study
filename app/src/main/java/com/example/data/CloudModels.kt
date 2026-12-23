package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudBookTimer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookName: String = "",
    val durationMinutes: Int = 15,
    val author: String = "",
    val totalPages: Int = 0,
    val readPages: Int = 0,
    val sortOrder: Int = 0,
    val localCreatedAtMs: Long = 0L,
    val localUpdatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudReadingSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localDateKey: String = "",
    val startedAtMs: Long = 0L,
    val endedAtMs: Long = 0L,
    val totalReadMs: Long = 0L,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val items: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudSadhanaTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = SadhanaCategory.MEDITATION.name,
    val durationMinutes: Int = 15,
    val timerEnabled: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 6,
    val reminderMinute: Int = 0,
    val mantraName: String = "",
    val malaType: Int = MalaType.MALA_108.beadsPerMala,
    val malaCount: Int = 1,
    val sortOrder: Int = 0,
    val localCreatedAtMs: Long = 0L,
    val localUpdatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudTaskCompletion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskName: String = "",
    val category: String = SadhanaCategory.MEDITATION.name,
    val localDateKey: String = "",
    val completedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val japaCount: Int = 0,
    val malaType: Int = MalaType.MALA_108.beadsPerMala,
    val malaCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudAppPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alarmSoundEnabled: Boolean = true,
    val alarmToneTitle: String = "ছোট নোটিফিকেশন টোন",
    val vibrationEnabled: Boolean = true,
    val autoAdvanceEnabled: Boolean = true,
    val autoAdvanceSeconds: Int = DEFAULT_AUTO_ADVANCE_SECONDS,
    val themeMode: String = ThemeMode.LIGHT.name,
    val fontScale: String = FontScaleOption.MEDIUM.name,
    val taskRemindersEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
