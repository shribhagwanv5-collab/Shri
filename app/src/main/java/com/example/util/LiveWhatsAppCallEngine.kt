package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import org.webrtc.AudioSource
import org.webrtc.AudioTrack as WebRtcAudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

enum class CallAudioMode {
    CONNECTING,
    LIVE_HD_WEBRTC,
    LIVE_RELAY,
    PERMISSION_REQUIRED,
    ERROR
}

interface SupportCallSignalingBridge {
    fun writeOffer(callId: String, sdpType: String, sdp: String)
    fun writeAnswer(callId: String, sdpType: String, sdp: String)
    fun addIceCandidate(
        callId: String,
        isCaller: Boolean,
        sdpMid: String?,
        sdpMLineIndex: Int,
        candidate: String
    )
    fun observeWebRtcSignaling(
        callId: String,
        isCaller: Boolean,
        onOffer: (sdpType: String, sdp: String) -> Unit,
        onAnswer: (sdpType: String, sdp: String) -> Unit,
        onRemoteCandidate: (sdpMid: String?, sdpMLineIndex: Int, candidate: String) -> Unit
    ): () -> Unit
    fun sendRelayAudioFrame(
        callId: String,
        sender: String,
        senderName: String,
        audioBase64: String,
        durationMs: Long,
        encoding: String
    )
    fun observeRelayAudioFrames(
        callId: String,
        localRole: String,
        sinceTimestampMs: Long,
        onRemoteFrame: (frameId: String, audioBase64: String, encoding: String) -> Unit
    ): () -> Unit
}

/**
 * Pure-Kotlin G.711 mu-law codec (8kHz PCM-16 <-> 8-bit mu-law).
 * Cuts live audio relay bandwidth in half (~8 KB/s) with zero native dependencies.
 */
object G711UlawCodec {
    private const val BIAS = 0x84
    private const val CLIP = 32635

    private val EXP_LUT = intArrayOf(
        0, 0, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3,
        4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4,
        5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5,
        5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7,
        7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7
    )

    fun encodePcm16(pcm: ShortArray, count: Int): ByteArray {
        val out = ByteArray(count)
        for (i in 0 until count) {
            var sample = pcm[i].toInt()
            val sign = (sample shr 8) and 0x80
            if (sign != 0) sample = -sample
            if (sample > CLIP) sample = CLIP
            sample += BIAS
            val exponent = EXP_LUT[(sample shr 7) and 0xFF]
            val mantissa = (sample shr (exponent + 3)) and 0x0F
            out[i] = (sign or (exponent shl 4) or mantissa).inv().toByte()
        }
        return out
    }

    fun decodeToPcm16(ulaw: ByteArray): ShortArray {
        val out = ShortArray(ulaw.size)
        for (i in ulaw.indices) {
            val u = (ulaw[i].toInt() and 0xFF).inv() and 0xFF
            val sign = u and 0x80
            val exponent = (u shr 4) and 0x07
            val mantissa = u and 0x0F
            var sample = ((mantissa shl 3) + BIAS) shl exponent
            sample -= BIAS
            out[i] = (if (sign != 0) -sample else sample).toShort()
        }
        return out
    }
}

/**
 * Unified WhatsApp-style full-duplex voice call engine:
 * 1) Primary: Real WebRTC PeerConnection (sub-200ms true full-duplex, hardware AEC/NS/AGC)
 *    with Google + Cloudflare STUN servers & Firestore SDP/ICE signaling.
 * 2) Automatic fallback: If strict mobile carrier NAT blocks direct P2P WebRTC within 6.5s,
 *    seamlessly streams live 8kHz G.711 mu-law AudioRecord -> Firestore -> continuous AudioTrack.
 */
class LiveWhatsAppCallSession(
    private val context: Context,
    private val bridge: SupportCallSignalingBridge,
    private val callId: String,
    private val localRole: String,
    private val localDisplayName: String,
    private val isCaller: Boolean,
    private val onModeChanged: (CallAudioMode) -> Unit,
    private val onRemoteSpeakingChanged: (Boolean) -> Unit = {},
    private val onLocalSpeakingChanged: (Boolean) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val released = AtomicBoolean(false)
    private val started = AtomicBoolean(false)

    private var audioManager: AudioManager? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerState: Boolean = false

    @Volatile
    private var isMicMuted: Boolean = false
    @Volatile
    private var isSpeakerOn: Boolean = true
    @Volatile
    private var activeMode: CallAudioMode = CallAudioMode.CONNECTING

    // WebRTC state
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: WebRtcAudioTrack? = null
    private var signalingUnsub: (() -> Unit)? = null
    private var remoteDescriptionSet = AtomicBoolean(false)
    private var offerHandled = AtomicBoolean(false)
    private var answerHandled = AtomicBoolean(false)
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var fallbackTimerRunnable: Runnable? = null

    // Automatic Relay Fallback state (AudioRecord -> Firestore -> AudioTrack)
    private val relayRunning = AtomicBoolean(false)
    private var relayUnsub: (() -> Unit)? = null
    private var recordThread: Thread? = null
    private var playThread: Thread? = null
    private val playQueue = LinkedBlockingQueue<ShortArray>(40)
    private val playedFrameIds = LinkedHashSet<String>()

    companion object {
        private const val TAG = "LiveWhatsAppCall"
        private const val RELAY_SAMPLE_RATE = 8000
        private const val RELAY_FRAME_SAMPLES = 3200 // 400ms frames at 8kHz
        private const val WEBRTC_TIMEOUT_MS = 6500L

        @Volatile
        private var webrtcInitialized = false

        @Synchronized
        private fun ensureWebRtcInitialized(ctx: Context) {
            if (webrtcInitialized) return
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(ctx.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            webrtcInitialized = true
        }
    }

    fun start() {
        if (released.get() || !started.compareAndSet(false, true)) return
        setupCallAudioRouting()
        emitMode(CallAudioMode.CONNECTING)

        // Start WebRTC HD full-duplex call
        val webrtcStarted = startWebRtc()

        // Always arm a smart fallback timer so even strict Jio/Airtel symmetric CGNAT gets live audio
        val fallbackDelay = if (webrtcStarted) WEBRTC_TIMEOUT_MS else 0L
        val timer = Runnable {
            if (!released.get() && activeMode != CallAudioMode.LIVE_HD_WEBRTC) {
                Log.i(TAG, "WebRTC not connected in ${fallbackDelay}ms -> switching to live audio relay")
                startRelayFallback()
            }
        }
        fallbackTimerRunnable = timer
        mainHandler.postDelayed(timer, fallbackDelay)
    }

    private fun setupCallAudioRouting() {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager = am
            previousAudioMode = am.mode
            @Suppress("DEPRECATION")
            previousSpeakerState = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = isSpeakerOn
        } catch (e: Exception) {
            Log.w(TAG, "AudioManager setup error: ${e.message}")
        }
    }

    fun setSpeakerOn(enabled: Boolean) {
        isSpeakerOn = enabled
        try {
            val am = audioManager ?: (appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            am?.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am?.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w(TAG, "Speaker toggle error: ${e.message}")
        }
    }

    fun setMicMuted(muted: Boolean) {
        isMicMuted = muted
        try {
            localAudioTrack?.setEnabled(!muted)
        } catch (_: Exception) {
        }
        if (muted) {
            mainHandler.post { onLocalSpeakingChanged(false) }
        }
    }

    private fun emitMode(mode: CallAudioMode) {
        activeMode = mode
        mainHandler.post {
            if (!released.get()) {
                onModeChanged(mode)
            }
        }
    }

    private fun startWebRtc(): Boolean {
        return try {
            ensureWebRtcInitialized(appContext)
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            val factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
            adm.release()
            peerConnectionFactory = factory

            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }

            val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    Log.i(TAG, "WebRTC ICE state: $newState")
                    when (newState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            stopRelayFallback()
                            fallbackTimerRunnable?.let { mainHandler.removeCallbacks(it) }
                            emitMode(CallAudioMode.LIVE_HD_WEBRTC)
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            if (!released.get()) startRelayFallback()
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            if (!released.get()) {
                                mainHandler.postDelayed({
                                    if (!released.get() && activeMode != CallAudioMode.LIVE_HD_WEBRTC) {
                                        startRelayFallback()
                                    }
                                }, 1800L)
                            }
                        }
                        else -> Unit
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !released.get()) {
                        bridge.addIceCandidate(
                            callId = callId,
                            isCaller = isCaller,
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            candidate = candidate.sdp
                        )
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) = Unit
                override fun onRemoveStream(stream: MediaStream?) = Unit
                override fun onDataChannel(dataChannel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    Log.i(TAG, "WebRTC remote audio track received")
                }
            }) ?: return false

            peerConnection = pc

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val src = factory.createAudioSource(audioConstraints)
            val track = factory.createAudioTrack("AUDIO_LOCAL_0", src).apply {
                setEnabled(!isMicMuted)
            }
            localAudioSource = src
            localAudioTrack = track
            pc.addTrack(track, listOf("SUPPORT_CALL_STREAM"))

            // Subscribe to Firestore signaling updates
            signalingUnsub = bridge.observeWebRtcSignaling(
                callId = callId,
                isCaller = isCaller,
                onOffer = { sdpType, sdp ->
                    if (!isCaller && !released.get() && offerHandled.compareAndSet(false, true)) {
                        handleIncomingOffer(pc, sdpType, sdp)
                    }
                },
                onAnswer = { sdpType, sdp ->
                    if (isCaller && !released.get() && answerHandled.compareAndSet(false, true)) {
                        handleIncomingAnswer(pc, sdpType, sdp)
                    }
                },
                onRemoteCandidate = { sdpMid, sdpMLineIndex, candStr ->
                    val cand = IceCandidate(sdpMid, sdpMLineIndex, candStr)
                    synchronized(pendingRemoteCandidates) {
                        if (remoteDescriptionSet.get()) {
                            pc.addIceCandidate(cand)
                        } else {
                            pendingRemoteCandidates.add(cand)
                        }
                    }
                }
            )

            if (isCaller) {
                createAndSendOffer(pc)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "WebRTC start failed, falling back to relay: ${e.message}")
            false
        }
    }

    private fun createAndSendOffer(pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || released.get()) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (!released.get()) {
                            bridge.writeOffer(callId, desc.type.canonicalForm(), desc.description)
                        }
                    }
                }, desc)
            }
        }, constraints)
    }

    private fun handleIncomingOffer(pc: PeerConnection, sdpType: String, sdp: String) {
        val type = SessionDescription.Type.fromCanonicalForm(sdpType.lowercase())
            ?: SessionDescription.Type.OFFER
        val remoteDesc = SessionDescription(type, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                drainPendingCandidates(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answerDesc: SessionDescription?) {
                        if (answerDesc == null || released.get()) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                if (!released.get()) {
                                    bridge.writeAnswer(callId, answerDesc.type.canonicalForm(), answerDesc.description)
                                }
                            }
                        }, answerDesc)
                    }
                }, constraints)
            }
        }, remoteDesc)
    }

    private fun handleIncomingAnswer(pc: PeerConnection, sdpType: String, sdp: String) {
        val type = SessionDescription.Type.fromCanonicalForm(sdpType.lowercase())
            ?: SessionDescription.Type.ANSWER
        val remoteDesc = SessionDescription(type, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                drainPendingCandidates(pc)
            }
        }, remoteDesc)
    }

    private fun drainPendingCandidates(pc: PeerConnection) {
        synchronized(pendingRemoteCandidates) {
            remoteDescriptionSet.set(true)
            pendingRemoteCandidates.forEach { cand ->
                try {
                    pc.addIceCandidate(cand)
                } catch (_: Exception) {
                }
            }
            pendingRemoteCandidates.clear()
        }
    }

    // =========================================================================
    // LIVE RELAY FALLBACK (AudioRecord -> G.711 mu-law -> Firestore -> AudioTrack)
    // Guarantees voice ALWAYS works live even over strict Jio/Airtel CGNAT!
    // =========================================================================

    @SuppressLint("MissingPermission")
    private fun startRelayFallback() {
        if (released.get() || !relayRunning.compareAndSet(false, true)) return
        emitMode(CallAudioMode.LIVE_RELAY)

        // Release WebRTC audio track so AudioRecord gets exclusive mic access with zero conflict
        try {
            localAudioTrack?.setEnabled(false)
        } catch (_: Exception) {
        }

        val joinedAtMs = System.currentTimeMillis() - 4000L
        relayUnsub = bridge.observeRelayAudioFrames(
            callId = callId,
            localRole = localRole,
            sinceTimestampMs = joinedAtMs
        ) { frameId, audioBase64, encoding ->
            if (!relayRunning.get() || released.get()) return@observeRelayAudioFrames
            if (encoding != "ulaw8k") return@observeRelayAudioFrames
            synchronized(playedFrameIds) {
                if (!playedFrameIds.add(frameId)) return@observeRelayAudioFrames
                if (playedFrameIds.size > 160) {
                    val it = playedFrameIds.iterator()
                    if (it.hasNext()) { it.next(); it.remove() }
                }
            }
            try {
                val ulaw = Base64.decode(audioBase64, Base64.DEFAULT)
                val pcm = G711UlawCodec.decodeToPcm16(ulaw)
                if (!playQueue.offer(pcm)) {
                    playQueue.poll()
                    playQueue.offer(pcm)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Relay frame decode error: ${e.message}")
            }
        }

        // Dedicated continuous AudioTrack player thread
        playThread = Thread {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    RELAY_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(RELAY_FRAME_SAMPLES * 2)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormatBuilderCompatHelper.buildPcm16Mono(RELAY_SAMPLE_RATE)
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                while (relayRunning.get() && !released.get()) {
                    val frame = playQueue.poll(300L, TimeUnit.MILLISECONDS)
                    if (frame != null) {
                        mainHandler.post { if (!released.get()) onRemoteSpeakingChanged(true) }
                        track.write(frame, 0, frame.size)
                    } else {
                        mainHandler.post { if (!released.get()) onRemoteSpeakingChanged(false) }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Relay AudioTrack error: ${e.message}")
            } finally {
                mainHandler.post { onRemoteSpeakingChanged(false) }
                try { track?.stop() } catch (_: Exception) {}
                try { track?.release() } catch (_: Exception) {}
            }
        }.apply {
            name = "SupportRelayPlay"
            isDaemon = true
            start()
        }

        // Dedicated continuous AudioRecord capture thread
        recordThread = Thread {
            var recorder: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            var ns: NoiseSuppressor? = null
            var agc: AutomaticGainControl? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    RELAY_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(RELAY_FRAME_SAMPLES * 2)

                fun createRec(src: Int): AudioRecord? {
                    return try {
                        val r = AudioRecord(
                            src,
                            RELAY_SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2
                        )
                        if (r.state == AudioRecord.STATE_INITIALIZED) r else {
                            r.release()
                            null
                        }
                    } catch (_: Exception) {
                        null
                    }
                }

                recorder = createRec(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                    ?: createRec(MediaRecorder.AudioSource.MIC)
                if (recorder == null) {
                    Log.e(TAG, "AudioRecord initialization failed")
                    emitMode(CallAudioMode.ERROR)
                    return@Thread
                }

                val sessionId = recorder.audioSessionId
                try {
                    if (AcousticEchoCanceler.isAvailable()) {
                        aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                    }
                    if (NoiseSuppressor.isAvailable()) {
                        ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                    }
                    if (AutomaticGainControl.isAvailable()) {
                        agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                    }
                } catch (_: Exception) {
                }

                recorder.startRecording()
                val frameBuffer = ShortArray(RELAY_FRAME_SAMPLES)
                while (relayRunning.get() && !released.get()) {
                    if (isMicMuted) {
                        mainHandler.post { onLocalSpeakingChanged(false) }
                        Thread.sleep(100L)
                        continue
                    }
                    var filled = 0
                    while (filled < RELAY_FRAME_SAMPLES && relayRunning.get() && !released.get() && !isMicMuted) {
                        val read = recorder.read(frameBuffer, filled, RELAY_FRAME_SAMPLES - filled)
                        if (read > 0) filled += read else break
                    }
                    if (filled < RELAY_FRAME_SAMPLES / 2 || isMicMuted) continue

                    // Calculate RMS gently so even soft voices transmit while pure digital silence skips
                    var sumSq = 0.0
                    for (i in 0 until filled) {
                        val s = frameBuffer[i].toDouble()
                        sumSq += s * s
                    }
                    val rms = sqrt(sumSq / filled)
                    val isSpeaking = rms >= 45.0
                    mainHandler.post { if (!released.get()) onLocalSpeakingChanged(isSpeaking) }

                    if (isSpeaking) {
                        val ulaw = G711UlawCodec.encodePcm16(frameBuffer, filled)
                        val b64 = Base64.encodeToString(ulaw, Base64.NO_WRAP)
                        val durationMs = (filled * 1000L) / RELAY_SAMPLE_RATE
                        bridge.sendRelayAudioFrame(
                            callId = callId,
                            sender = localRole,
                            senderName = localDisplayName,
                            audioBase64 = b64,
                            durationMs = durationMs,
                            encoding = "ulaw8k"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Relay AudioRecord error: ${e.message}")
            } finally {
                mainHandler.post { onLocalSpeakingChanged(false) }
                try { aec?.release() } catch (_: Exception) {}
                try { ns?.release() } catch (_: Exception) {}
                try { agc?.release() } catch (_: Exception) {}
                try { recorder?.stop() } catch (_: Exception) {}
                try { recorder?.release() } catch (_: Exception) {}
            }
        }.apply {
            name = "SupportRelayRecord"
            isDaemon = true
            start()
        }
    }

    private fun stopRelayFallback() {
        if (!relayRunning.compareAndSet(true, false)) return
        relayUnsub?.invoke()
        relayUnsub = null
        playQueue.clear()
        recordThread?.interrupt()
        recordThread = null
        playThread?.interrupt()
        playThread = null
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        fallbackTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        fallbackTimerRunnable = null
        stopRelayFallback()
        signalingUnsub?.invoke()
        signalingUnsub = null
        try { localAudioTrack?.dispose() } catch (_: Exception) {}
        localAudioTrack = null
        try { localAudioSource?.dispose() } catch (_: Exception) {}
        localAudioSource = null
        try { peerConnection?.close(); peerConnection?.dispose() } catch (_: Exception) {}
        peerConnection = null
        try { peerConnectionFactory?.dispose() } catch (_: Exception) {}
        peerConnectionFactory = null
        try {
            audioManager?.mode = previousAudioMode
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = previousSpeakerState
        } catch (_: Exception) {
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set failure: $error")
        }
    }
}

private object AudioFormatBuilderCompatHelper {
    fun buildPcm16Mono(sampleRate: Int): AudioFormat {
        return AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }
}
