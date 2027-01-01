package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.File
import java.io.FileOutputStream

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

    fun startRingtone() {
        stopRingtone()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone?.isLooping = true
            }
            ringtone?.play()
            activeRingtone = ringtone
        } catch (e: Exception) {
            Log.w("SupportCallEngine", "Ringtone start error: ${e.message}")
        }
    }

    fun stopRingtone() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        } finally {
            activeRingtone = null
        }
    }

    fun startRecording(): Result<Unit> = runCatching {
        stopRecordingAndDiscard()
        val outDir = File(appContext.cacheDir, "support_voice").apply { mkdirs() }
        val file = File(outDir, "clip_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(16000)
        mr.setAudioEncodingBitRate(24000)
        mr.setMaxDuration(45_000)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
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
        stopRecordingAndDiscard()
        stopPlayback()
    }
}
