package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Plays a crisp 1-second notification chime when a new Customer Service chat message arrives
 * (for both Player and Admin Panel). Automatically stops after 1000ms.
 */
object SupportMessageAlert {
    const val CHIME_DURATION_MS = 1000L
    @Volatile
    private var lastPlayedAtMs = 0L

    fun playOneSecondNotification(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastPlayedAtMs < 1100L) return
        lastPlayedAtMs = now
        val appContext = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.post {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = if (uri != null) RingtoneManager.getRingtone(appContext, uri) else null
                if (ringtone != null) {
                    ringtone.play()
                    mainHandler.postDelayed({
                        try {
                            if (ringtone.isPlaying) ringtone.stop()
                        } catch (_: Exception) {
                        }
                    }, CHIME_DURATION_MS)
                } else {
                    val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, CHIME_DURATION_MS.toInt())
                    mainHandler.postDelayed({
                        try { tone.release() } catch (_: Exception) {}
                    }, CHIME_DURATION_MS + 100L)
                }
            } catch (e: Exception) {
                Log.w("SupportMessageAlert", "Notification chime error: ${e.message}")
            }
        }
    }
}

/**
 * Real on-device voice recorder, compact Base64 encoder, MediaPlayer auto-player,
 * Speaker toggle, and incoming call ringtone controller for Player ↔ Admin calling.
 */
class SupportVoiceCallEngine(private val context: Context) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartedAtMs: Long = 0L

    private var player: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var ringToneGenerator: ToneGenerator? = null
    private var ringLoopRunnable: Runnable? = null
    private var ringbackGenerator: ToneGenerator? = null
    private var ringbackRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    val isRecording: Boolean
        get() = recorder != null

    fun setSpeakerphoneOn(enabled: Boolean) {
        try {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager.mode = if (enabled) AudioManager.MODE_NORMAL else AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Speaker toggle error: ${e.message}")
        }
    }

    private fun startRingVibration() {
        try {
            val pattern = longArrayOf(0L, 650L, 550L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator?.vibrate(android.os.VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(android.os.VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(pattern, 0)
                }
            }
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Vibration start error: ${e.message}")
        }
    }

    private fun stopRingVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vm?.defaultVibrator?.cancel()
            } else {
                @Suppress("DEPRECATION")
                val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                v?.cancel()
            }
        } catch (_: Exception) {
        }
    }

    fun startRingtone() {
        stopRingtone()
        stopRingbackTone()
        startRingVibration()
        var startedSystemRingtone = false
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (uri != null) {
                val ringtone = RingtoneManager.getRingtone(appContext, uri)
                if (ringtone != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        ringtone.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ringtone.isLooping = true
                    }
                    ringtone.play()
                    activeRingtone = ringtone
                    startedSystemRingtone = true
                }
            }
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Ringtone start error: ${e.message}")
        }
        if (!startedSystemRingtone) {
            try {
                val gen = ToneGenerator(AudioManager.STREAM_RING, 95)
                ringToneGenerator = gen
                val loop = object : Runnable {
                    override fun run() {
                        if (ringToneGenerator !== gen) return
                        try {
                            gen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1400)
                        } catch (_: Exception) {
                        }
                        mainHandler.postDelayed(this, 2600L)
                    }
                }
                ringLoopRunnable = loop
                mainHandler.post(loop)
            } catch (e: Exception) {
                Log.w("SupportCallEngine", "Fallback ringtone error: ${e.message}")
            }
        }
    }

    fun stopRingtone() {
        stopRingVibration()
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        } finally {
            activeRingtone = null
        }
        ringLoopRunnable?.let { mainHandler.removeCallbacks(it) }
        ringLoopRunnable = null
        try {
            ringToneGenerator?.stopTone()
            ringToneGenerator?.release()
        } catch (_: Exception) {
        } finally {
            ringToneGenerator = null
        }
    }

    fun startRingbackTone() {
        stopRingbackTone()
        stopRingtone()
        try {
            val gen = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            ringbackGenerator = gen
            val loop = object : Runnable {
                override fun run() {
                    if (ringbackGenerator !== gen) return
                    try {
                        gen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1000)
                    } catch (_: Exception) {
                    }
                    mainHandler.postDelayed(this, 3000L)
                }
            }
            ringbackRunnable = loop
            mainHandler.post(loop)
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Ringback tone error: ${e.message}")
        }
    }

    fun stopRingbackTone() {
        ringbackRunnable?.let { mainHandler.removeCallbacks(it) }
        ringbackRunnable = null
        try {
            ringbackGenerator?.stopTone()
            ringbackGenerator?.release()
        } catch (_: Exception) {
        } finally {
            ringbackGenerator = null
        }
    }

    fun getMaxAmplitude(): Int {
        return try {
            recorder?.maxAmplitude ?: 0
        } catch (_: Exception) {
            0
        }
    }

    fun startRecording(): Result<Unit> = runCatching {
        stopRecordingAndDiscard()
        val outDir = File(appContext.cacheDir, "support_voice").apply { mkdirs() }
        val file = File(outDir, "clip_${System.currentTimeMillis()}.m4a")
        fun tryStart(audioSource: Int): MediaRecorder {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            return try {
                mr.setAudioSource(audioSource)
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioSamplingRate(16000)
                mr.setAudioEncodingBitRate(24000)
                mr.setMaxDuration(45_000)
                mr.setOutputFile(file.absolutePath)
                mr.prepare()
                mr.start()
                mr
            } catch (e: Exception) {
                try { mr.reset() } catch (_: Exception) {}
                try { mr.release() } catch (_: Exception) {}
                throw e
            }
        }
        val mr = try {
            tryStart(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
        } catch (_: Exception) {
            tryStart(MediaRecorder.AudioSource.MIC)
        }
        recorder = mr
        activeRecordingFile = file
        recordingStartedAtMs = System.currentTimeMillis()
    }

    /**
     * Stops recording and returns Pair(base64, durationMs). Max raw size ~450 KB so Firestore accepts it reliably.
     */
    fun stopRecordingAndEncode(): Result<Pair<String, Long>> = runCatching {
        val mr = recorder ?: throw IllegalStateException("Recording active nahi hai.")
        val file = activeRecordingFile ?: throw IllegalStateException("Recording file missing hai.")
        val durationMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(300L)
        try {
            mr.stop()
        } finally {
            try { mr.reset() } catch (_: Exception) {}
            try { mr.release() } catch (_: Exception) {}
            recorder = null
        }
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("Audio record nahi hui, kripya dubara bolen.")
        }
        if (file.length() > 480_000L) {
            file.delete()
            throw IllegalArgumentException("Voice clip max 450 KB allowed hai (chhota clip bhejein).")
        }
        val bytes = file.readBytes()
        file.delete()
        activeRecordingFile = null
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        b64 to durationMs
    }

    fun stopRecordingAndDiscard() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        activeRecordingFile?.delete()
        activeRecordingFile = null
    }

    fun playBase64Clip(
        audioBase64: String,
        clipId: String,
        speakerOn: Boolean = true,
        onComplete: () -> Unit = {}
    ) {
        if (audioBase64.isBlank()) return
        stopPlayback()
        try {
            val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
            val outDir = File(appContext.cacheDir, "support_voice").apply { mkdirs() }
            val file = File(outDir, "play_${clipId.hashCode().toUInt()}.m4a")
            FileOutputStream(file).use { it.write(bytes) }
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (speakerOn) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onComplete()
                    true
                }
                prepare()
                start()
            }
            player = mp
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Playback error: ${e.message}")
            onComplete()
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.reset()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun releaseAll() {
        stopRingtone()
        stopRingbackTone()
        stopRecordingAndDiscard()
        stopPlayback()
    }
}
