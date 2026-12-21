package com.example.util

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class PaymentRingtoneMode(val key: String, val label: String) {
    MOBILE_RINGTONE("MOBILE_RINGTONE", "📱 Mobile Ringtone / Song"),
    ROMANTIC_CHIME("ROMANTIC_CHIME", "🎶 Romantic Melody Chime")
}

data class PaymentRingtoneConfig(
    val isEnabled: Boolean = true,
    val gameEntryAlertEnabled: Boolean = false,
    val mode: PaymentRingtoneMode = PaymentRingtoneMode.MOBILE_RINGTONE,
    val customUriString: String = "",
    val customDisplayName: String = "Mobile Default Ringtone"
)

object PaymentRingtonePlayer {
    private const val PREFS_NAME = "payment_ringtone_prefs"
    private const val KEY_ENABLED = "ringtone_enabled"
    private const val KEY_GAME_ENTRY_ENABLED = "game_entry_ringtone_enabled"
    private const val KEY_MODE = "ringtone_mode"
    private const val KEY_CUSTOM_URI = "custom_ringtone_uri"
    private const val KEY_CUSTOM_NAME = "custom_ringtone_name"

    private val _config = MutableStateFlow(PaymentRingtoneConfig())
    val config: StateFlow<PaymentRingtoneConfig> = _config.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    @Volatile
    private var activeRingtone: Ringtone? = null

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    @Volatile
    private var stopChimeRequested = false

    @Volatile
    private var activeAudioFocusRequest: AudioFocusRequest? = null

    @Volatile
    private var activeAudioManager: AudioManager? = null

    private val eventDedupLock = Any()
    private var lastPlayedEventId: String? = null
    private var lastPlayedAtMs: Long = 0L

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var autoStopRunnable: Runnable? = null

    fun refreshConfig(context: Context): PaymentRingtoneConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("migrated_game_alert_off_v1", false)) {
            prefs.edit()
                .putBoolean(KEY_GAME_ENTRY_ENABLED, false)
                .putBoolean("migrated_game_alert_off_v1", true)
                .apply()
        }
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val gameEntryEnabled = prefs.getBoolean(KEY_GAME_ENTRY_ENABLED, false)
        val modeKey = prefs.getString(KEY_MODE, PaymentRingtoneMode.MOBILE_RINGTONE.key)
        val mode = PaymentRingtoneMode.entries.find { it.key == modeKey } ?: PaymentRingtoneMode.MOBILE_RINGTONE
        val uriStr = prefs.getString(KEY_CUSTOM_URI, "") ?: ""
        val name = prefs.getString(KEY_CUSTOM_NAME, "Mobile Default Ringtone") ?: "Mobile Default Ringtone"
        val loaded = PaymentRingtoneConfig(
            isEnabled = enabled,
            gameEntryAlertEnabled = gameEntryEnabled,
            mode = mode,
            customUriString = uriStr,
            customDisplayName = name.ifBlank { "Mobile Default Ringtone" }
        )
        _config.value = loaded
        return loaded
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val cur = refreshConfig(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        _config.value = cur.copy(isEnabled = enabled)
        if (!enabled) stop()
    }

    fun setGameEntryAlertEnabled(context: Context, enabled: Boolean) {
        val cur = refreshConfig(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GAME_ENTRY_ENABLED, enabled)
            .apply()
        _config.value = cur.copy(gameEntryAlertEnabled = enabled)
        if (!enabled) stop()
    }

    fun setMode(context: Context, mode: PaymentRingtoneMode) {
        val cur = refreshConfig(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.key)
            .apply()
        _config.value = cur.copy(mode = mode)
    }

    fun setCustomRingtoneUri(context: Context, uri: Uri, explicitName: String? = null) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Ringtone URIs from system picker do not always grant persistable flags
        }
        val resolvedName = explicitName?.takeIf { it.isNotBlank() }
            ?: resolveAudioDisplayName(context, uri)
            ?: "Selected Song / Ringtone"

        val cur = refreshConfig(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_MODE, PaymentRingtoneMode.MOBILE_RINGTONE.key)
            .putString(KEY_CUSTOM_URI, uri.toString())
            .putString(KEY_CUSTOM_NAME, resolvedName)
            .apply()
        _config.value = cur.copy(
            isEnabled = true,
            mode = PaymentRingtoneMode.MOBILE_RINGTONE,
            customUriString = uri.toString(),
            customDisplayName = resolvedName
        )
    }

    fun clearCustomRingtone(context: Context) {
        val cur = refreshConfig(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_URI, "")
            .putString(KEY_CUSTOM_NAME, "Mobile Default Ringtone")
            .apply()
        _config.value = cur.copy(
            customUriString = "",
            customDisplayName = "Mobile Default Ringtone"
        )
    }

    fun resolveAudioDisplayName(context: Context, uri: Uri): String? {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        } catch (_: Exception) {}
        return try {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/')
        }
    }

    fun playPaymentRingtone(
        context: Context,
        durationMs: Long = 15_000L,
        forceTest: Boolean = false,
        eventId: String? = null
    ) {
        val appCtx = context.applicationContext ?: context
        val cfg = refreshConfig(appCtx)
        if (!cfg.isEnabled && !forceTest) return
        dispatchPlayback(appCtx, cfg, durationMs, forceTest, eventId)
    }

    fun playPlayerGameAlertRingtone(
        context: Context,
        durationMs: Long = 10_000L,
        forceTest: Boolean = false,
        eventId: String? = null
    ) {
        val appCtx = context.applicationContext ?: context
        val cfg = refreshConfig(appCtx)
        if (!cfg.gameEntryAlertEnabled && !forceTest) return
        dispatchPlayback(appCtx, cfg, durationMs, forceTest, eventId)
    }

    private fun dispatchPlayback(
        appCtx: Context,
        cfg: PaymentRingtoneConfig,
        durationMs: Long,
        forceTest: Boolean,
        eventId: String?
    ) {
        if (!forceTest && !eventId.isNullOrBlank()) {
            val now = System.currentTimeMillis()
            val shouldSkip = synchronized(eventDedupLock) {
                if (lastPlayedEventId == eventId && (now - lastPlayedAtMs) < 10_000L) {
                    true
                } else {
                    lastPlayedEventId = eventId
                    lastPlayedAtMs = now
                    false
                }
            }
            if (shouldSkip) return
        }

        val runner = Runnable {
            startPlaybackInternal(appCtx, cfg, durationMs)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runner.run()
        } else {
            runCatching { mainHandler.post(runner) }
                .onFailure { runner.run() }
        }
    }

    private fun startPlaybackInternal(
        appCtx: Context,
        cfg: PaymentRingtoneConfig,
        durationMs: Long
    ) {
        stop()
        requestAudioFocus(appCtx)

        if (cfg.mode == PaymentRingtoneMode.ROMANTIC_CHIME) {
            playRomanticChimeSequence()
            scheduleAutoStop(durationMs)
            return
        }

        val targetUri: Uri? = cfg.customUriString
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: runCatching {
                RingtoneManager.getActualDefaultRingtoneUri(appCtx, RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()

        if (targetUri != null && tryPlayUriWithMediaPlayer(appCtx, targetUri)) {
            scheduleAutoStop(durationMs)
            return
        }

        if (targetUri != null && tryPlayUriWithRingtone(appCtx, targetUri)) {
            scheduleAutoStop(durationMs)
            return
        }

        // Clean instrumental fallback if device has no ringtone URI or is in test sandbox
        playRomanticChimeSequence()
        scheduleAutoStop(durationMs)
    }

    private fun resolvePreferredAudioAttributes(context: Context): AudioAttributes {
        val am = runCatching {
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        val musicVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1 }.getOrDefault(1)
        val ringVol = runCatching { am?.getStreamVolume(AudioManager.STREAM_RING) ?: 0 }.getOrDefault(0)
        // If phone media volume is muted (0) but ringtone volume is ON, route via ringtone stream so Admin still hears it
        return if (musicVol <= 0 && ringVol > 0) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        } else {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        }
    }

    private fun requestAudioFocus(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            activeAudioManager = am
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(resolvePreferredAudioAttributes(context))
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                activeAudioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            val am = activeAudioManager
            if (am != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    activeAudioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(null)
                }
            }
        }
        activeAudioFocusRequest = null
    }

    private fun tryPlayUriWithMediaPlayer(context: Context, uri: Uri): Boolean {
        return try {
            val attrs = resolvePreferredAudioAttributes(context)
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                runCatching { setWakeMode(context.applicationContext, PowerManager.PARTIAL_WAKE_LOCK) }
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
            activeMediaPlayer = mp
            _isPlaying.value = true
            true
        } catch (e: Exception) {
            Log.w("PaymentRingtone", "MediaPlayer playback skipped/failed: ${e.message}")
            false
        }
    }

    private fun tryPlayUriWithRingtone(context: Context, uri: Uri): Boolean {
        return try {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.play()
            activeRingtone = ringtone
            _isPlaying.value = true
            true
        } catch (e: Exception) {
            Log.w("PaymentRingtone", "RingtoneManager playback failed: ${e.message}")
            false
        }
    }

    private fun playRomanticChimeSequence() {
        stopChimeRequested = false
        _isPlaying.value = true
        Thread {
            var track: AudioTrack? = null
            try {
                val sampleRate = 22050
                // Original warm acoustic bell-chime arpeggio (gentle celebratory melody cadence)
                val notesHz = listOf(
                    329.63 to 420, // E4
                    392.00 to 380, // G4
                    440.00 to 520, // A4
                    392.00 to 320, // G4
                    440.00 to 420, // A4
                    493.88 to 480, // B4
                    523.25 to 680, // C5
                    493.88 to 380, // B4
                    440.00 to 480, // A4
                    392.00 to 520, // G4
                    440.00 to 450, // A4
                    523.25 to 520, // C5
                    587.33 to 750, // D5
                    523.25 to 600, // C5
                    493.88 to 520, // B4
                    440.00 to 900  // A4
                )
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    _isPlaying.value = false
                    return@Thread
                }
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, sampleRate / 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                activeAudioTrack = track
                track.play()

                for ((freq, durMs) in notesHz) {
                    if (stopChimeRequested) break
                    val sampleCount = (sampleRate * durMs) / 1000
                    val pcm = ShortArray(sampleCount)
                    for (i in 0 until sampleCount) {
                        val t = i.toDouble() / sampleRate
                        val attack = (i / (sampleRate * 0.018)).coerceIn(0.0, 1.0)
                        val decay = exp(-3.4 * (t / (durMs / 1000.0)))
                        val env = attack * decay
                        val fundamental = sin(2.0 * PI * freq * t)
                        val harmonic2 = 0.28 * sin(2.0 * PI * freq * 2.0 * t)
                        val harmonic3 = 0.10 * sin(2.0 * PI * freq * 3.0 * t)
                        val sample = ((fundamental + harmonic2 + harmonic3) / 1.38) * env * 0.72
                        pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    if (!stopChimeRequested) {
                        track.write(pcm, 0, pcm.size)
                    }
                }
            } catch (e: Exception) {
                Log.w("PaymentRingtone", "Chime synthesis skipped: ${e.message}")
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
                _isPlaying.value = false
            }
        }.start()
    }

    private fun scheduleAutoStop(durationMs: Long) {
        runCatching {
            autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable { stop() }
            autoStopRunnable = r
            mainHandler.postDelayed(r, durationMs)
        }
    }

    fun stop() {
        stopChimeRequested = true
        runCatching { autoStopRunnable?.let { mainHandler.removeCallbacks(it) } }
        autoStopRunnable = null
        runCatching {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
        }
        activeMediaPlayer = null
        runCatching {
            activeRingtone?.stop()
        }
        activeRingtone = null
        runCatching {
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.release()
        }
        activeAudioTrack = null
        abandonAudioFocus()
        _isPlaying.value = false
    }
}
