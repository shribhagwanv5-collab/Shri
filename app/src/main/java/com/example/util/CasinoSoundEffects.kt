package com.example.util

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

object CasinoSoundEffects {
    @Volatile
    var isSoundEnabled: Boolean = true

    private var toneGenerator: ToneGenerator? = null

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
        } catch (e: Exception) {
            Log.e("CasinoSound", "Error initializing ToneGenerator", e)
        }
    }

    fun playClick() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 30)
        } catch (_: Exception) {}
    }

    fun playGem() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_D, 70)
        } catch (_: Exception) {}
    }

    fun playSlice() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_C, 50)
        } catch (_: Exception) {}
    }

    fun playPump() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_1, 40)
        } catch (_: Exception) {}
    }

    fun playPop() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 120)
        } catch (_: Exception) {}
    }

    fun playBomb() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 250)
        } catch (_: Exception) {}
    }

    fun playCashout() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 160)
        } catch (_: Exception) {}
    }

    fun playWin() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_PROMPT, 180)
        } catch (_: Exception) {}
    }

    fun playBigWin() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_AUTOREDIAL_LITE, 350)
        } catch (_: Exception) {}
    }

    fun playReelStop() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 45)
        } catch (_: Exception) {}
    }

    fun playChipPlace() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_A, 38)
        } catch (_: Exception) {}
    }

    fun playCardFlip() {
        if (!isSoundEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_5, 42)
        } catch (_: Exception) {}
    }
}
