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

class AlarmPlayer(private val context: Context) {
    private var activeRingtone: Ringtone? = null

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun start(
        soundEnabled: Boolean,
        customToneUri: String?,
        vibrationEnabled: Boolean,
    ) {
        stop()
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
                        ringtone.isLooping = true
                        ringtone.play()
                        activeRingtone = ringtone
                    }
                }
            }
        }
        if (vibrationEnabled) {
            runCatching {
                val vibrator = getVibrator()
                if (vibrator?.hasVibrator() == true) {
                    val pattern = longArrayOf(0L, 450L, 350L, 450L, 600L)
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                }
            }
        }
    }

    fun stop() {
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
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }
}
