package com.example.core.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors

/**
 * Low-latency barcode scanner audio & haptic feedback manager.
 * Dispatches tones and haptics off the main UI thread so POS cart additions have zero latency.
 */
class BarcodeFeedbackManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var toneGenerator: ToneGenerator? = null

    private fun getOrCreateToneGenerator(): ToneGenerator? {
        toneGenerator?.let { return it }
        return synchronized(this) {
            toneGenerator ?: runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            }.getOrNull().also { toneGenerator = it }
        }
    }

    fun playSuccess(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) {
            audioExecutor.execute {
                runCatching {
                    getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 85)
                }
            }
        }
        if (vibrationEnabled) {
            vibrate(45L)
        }
    }

    fun playError(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) {
            audioExecutor.execute {
                runCatching {
                    getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_NACK, 180)
                }
            }
        }
        if (vibrationEnabled) {
            vibrate(120L)
        }
    }

    private fun vibrate(durationMs: Long) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        }
    }

    fun release() {
        runCatching {
            toneGenerator?.release()
            toneGenerator = null
            audioExecutor.shutdown()
        }
    }
}
