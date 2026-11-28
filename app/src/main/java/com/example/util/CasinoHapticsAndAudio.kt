package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object CasinoHaptics {

    @Suppress("DEPRECATION")
    private fun vibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun pulse(context: Context, durationMs: Long, amplitude: Int) {
        val vib = vibrator(context) ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun waveform(context: Context, timings: LongArray, amplitudes: IntArray) {
        val vib = vibrator(context) ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                vib.vibrate(timings, -1)
            }
        } catch (_: Exception) {
        }
    }

    fun chipPlace(context: Context, hapticsEnabled: Boolean) {
        CasinoSoundEffects.playChipPlace()
        if (hapticsEnabled) pulse(context, 20L, 175)
    }

    fun cardFlip(context: Context, hapticsEnabled: Boolean) {
        CasinoSoundEffects.playCardFlip()
        if (hapticsEnabled) waveform(context, longArrayOf(0, 14, 24, 18), intArrayOf(0, 120, 0, 180))
    }

    fun wheelTick(context: Context, hapticsEnabled: Boolean) {
        CasinoSoundEffects.playReelStop()
        if (hapticsEnabled) pulse(context, 12L, 95)
    }

    fun loungeStep(context: Context, hapticsEnabled: Boolean) {
        CasinoSoundEffects.playClick()
        if (hapticsEnabled) pulse(context, 15L, 110)
    }

    fun bigWin(context: Context, hapticsEnabled: Boolean) {
        CasinoSoundEffects.playBigWin()
        if (hapticsEnabled) {
            waveform(
                context,
                longArrayOf(0, 45, 50, 75, 50, 110),
                intArrayOf(0, 160, 0, 210, 0, 255)
            )
        }
    }
}
