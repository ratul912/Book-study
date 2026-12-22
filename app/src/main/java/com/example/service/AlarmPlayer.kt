package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmPlayer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeRingtone: Ringtone? = null
    private var autoStopJob: Job? = null

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /**
     * Plays a single short notification tone (capped at ~2.5s) and an optional brief vibration
     * pulse so it alerts clearly even on a locked phone without looping loudly.
     */
    fun playShortTone(
        soundEnabled: Boolean,
        customToneUri: String?,
        vibrationEnabled: Boolean,
        maxDurationMs: Long = SHORT_TONE_MAX_MS,
        onFinished: () -> Unit = {},
    ) {
        stop()
        var startedAny = false

        if (soundEnabled) {
            runCatching {
                val uri = resolveToneUri(customToneUri)
                if (uri != null) {
                    val ringtone = RingtoneManager.getRingtone(context, uri)
                    if (ringtone != null) {
                        ringtone.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        ringtone.isLooping = false
                        ringtone.play()
                        activeRingtone = ringtone
                        startedAny = true
                    }
                }
            }
        }

        if (vibrationEnabled) {
            runCatching {
                val vibrator = getVibrator()
                if (vibrator?.hasVibrator() == true) {
                    val pattern = longArrayOf(0L, 280L, 140L, 280L)
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                    startedAny = true
                }
            }
        }

        if (startedAny) {
            autoStopJob = scope.launch {
                delay(maxDurationMs)
                stop()
                onFinished()
            }
        } else {
            onFinished()
        }
    }

    fun stop() {
        autoStopJob?.cancel()
        autoStopJob = null
        runCatching {
            activeRingtone?.stop()
        }
        activeRingtone = null
        runCatching {
            getVibrator()?.cancel()
        }
    }

    private fun resolveToneUri(customToneUri: String?): Uri? {
        if (!customToneUri.isNullOrBlank()) {
            return runCatching { Uri.parse(customToneUri) }.getOrNull()
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }

    companion object {
        const val SHORT_TONE_MAX_MS = 2_500L
    }
}
