package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.GameRepository
import com.example.model.SupportCallSession
import com.example.model.SupportCallStatus
import com.example.model.SupportChatCatalog
import com.example.ui.theme.*
import com.example.util.SupportVoiceCallEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SupportCrimson = Color(0xFFD32F2F)
private val SupportCrimsonDark = Color(0xFFB71C1C)

/**
 * Real-time Player <-> Admin direct calling modal backed by Firestore signaling +
 * live AAC voice clips (auto-played on the other device).
 */
@Composable
fun DirectSupportCallDialog(
    repository: GameRepository,
    callId: String,
    localRole: String, // "player" or "admin"
    localDisplayName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val allCalls by repository.supportCalls.collectAsState()
    val callSettings by repository.supportCallSettings.collectAsState()
    val voiceClips by repository.activeCallVoiceClips.collectAsState()

    val call = remember(allCalls, callId) { allCalls.firstOrNull { it.id == callId } }
    val engine = remember(context) { SupportVoiceCallEngine(context) }

    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(true) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var callSeconds by remember { mutableIntStateOf(0) }
    var playingClipId by remember { mutableStateOf<String?>(null) }
    val playedClipIds = remember(callId) { mutableStateListOf<String>() }

    // Ensure voice clip listener is attached for this call
    LaunchedEffect(callId, call?.status) {
        if (call?.status == SupportCallStatus.ACCEPTED) {
            repository.observeVoiceClipsForCall(callId)
        }
    }

    // Cleanup recorder, player, and ringtone on exit
    DisposableEffect(Unit) {
        onDispose {
            engine.releaseAll()
        }
    }

    val isIncomingForMe = call != null && call.initiatedBy != localRole

    // Manage incoming ringtone / outgoing ringback tone cleanly on status change
    LaunchedEffect(call?.status, isIncomingForMe) {
        engine.setSpeakerphoneOn(isSpeaker)
        when (call?.status) {
            SupportCallStatus.RINGING -> {
                if (isIncomingForMe) {
                    engine.stopRingbackTone()
                    engine.startRingtone()
                } else {
                    engine.stopRingtone()
                    engine.startRingbackTone()
                }
            }
            SupportCallStatus.ACCEPTED -> {
                engine.stopRingtone()
                engine.stopRingbackTone()
            }
            SupportCallStatus.DECLINED, SupportCallStatus.ENDED, SupportCallStatus.BUSY_DND, SupportCallStatus.MISSED -> {
                engine.stopRingtone()
                engine.stopRingbackTone()
                engine.stopRecordingAndDiscard()
                isRecording = false
            }
            null -> Unit
        }
    }

    // Connected duration timer
    LaunchedEffect(call?.status, call?.answeredAt) {
        while (call?.status == SupportCallStatus.ACCEPTED) {
            val base = if (call.answeredAt > 0L) call.answeredAt else System.currentTimeMillis()
            callSeconds = ((System.currentTimeMillis() - base) / 1000L).toInt().coerceAtLeast(0)
            delay(1000)
        }
    }

    // Active voice recording timer
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000)
                recordingSeconds++
                if (recordingSeconds >= 40) {
                    // Auto-stop & send before 45s recorder limit
                    val res = engine.stopRecordingAndEncode()
                    isRecording = false
                    res.onSuccess { (b64, dur) ->
                        repository.sendCallVoiceClip(callId, localRole, localDisplayName, b64, dur)
                        Toast.makeText(context, "Voice message sent", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // Auto-play incoming voice clips from the other party in real time (also resumes right after recording ends)
    LaunchedEffect(voiceClips.size, isMuted, isSpeaker, isRecording) {
        if (isMuted || isRecording) return@LaunchedEffect
        val nextUnplayed = voiceClips.firstOrNull { it.sender != localRole && it.id !in playedClipIds }
            ?: return@LaunchedEffect
        playedClipIds.add(nextUnplayed.id)
        playingClipId = nextUnplayed.id
        engine.playBase64Clip(
            audioBase64 = nextUnplayed.audioBase64,
            clipId = nextUnplayed.id,
            speakerOn = isSpeaker,
            onComplete = { playingClipId = null }
        )
    }

    val startVoiceCapture: () -> Unit = {
        val res = engine.startRecording()
        res.onSuccess {
            isRecording = true
            engine.stopPlayback()
            playingClipId = null
        }.onFailure { err ->
            Toast.makeText(context, err.message ?: "Mic start nahi hua.", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            Toast.makeText(context, "Bat karne ke liye Microphone permission zaroori hai.", Toast.LENGTH_LONG).show()
        }
    }

    val status = call?.status ?: SupportCallStatus.RINGING
    val peerTitle = if (localRole == "player") {
        SupportChatCatalog.formatAgentHandle(call?.agentName)
    } else {
        "${call?.userName ?: "Player"} (+91 ${call?.userMobile.orEmpty()})"
    }

    val durationText = String.format(Locale.US, "%02d:%02d", callSeconds / 60, callSeconds % 60)

    Dialog(
        onDismissRequest = {
            if (status != SupportCallStatus.ACCEPTED && status != SupportCallStatus.RINGING) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF141820),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, if (status == SupportCallStatus.ACCEPTED) NeonGreen else SupportCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top status pill
                Surface(
                    color = when (status) {
                        SupportCallStatus.ACCEPTED -> NeonGreen.copy(alpha = 0.2f)
                        SupportCallStatus.BUSY_DND -> GoldPrimary.copy(alpha = 0.2f)
                        SupportCallStatus.RINGING -> SupportCrimson.copy(alpha = 0.2f)
                        else -> Color.White.copy(alpha = 0.1f)
                    },
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(
                        text = when (status) {
                            SupportCallStatus.RINGING -> when {
                                isIncomingForMe -> "INCOMING CALL..."
                                localRole == "player" -> "CALLING ADMIN PANEL..."
                                else -> "CALLING PLAYER..."
                            }
                            SupportCallStatus.ACCEPTED -> "CONNECTED • $durationText"
                            SupportCallStatus.BUSY_DND -> "DO NOT DISTURB (DND)"
                            SupportCallStatus.DECLINED -> "CALL DECLINED"
                            SupportCallStatus.MISSED -> "MISSED CALL"
                            SupportCallStatus.ENDED -> "CALL ENDED"
                        },
                        color = when (status) {
                            SupportCallStatus.ACCEPTED -> NeonGreen
                            SupportCallStatus.BUSY_DND -> GoldLight
                            SupportCallStatus.RINGING -> Color(0xFFFF8A80)
                            else -> TextSecondary
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Avatar
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (status == SupportCallStatus.ACCEPTED) listOf(NeonGreen, Color(0xFF0E7A4A))
                                else listOf(SupportCrimson, SupportCrimsonDark)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (status == SupportCallStatus.BUSY_DND) Icons.Default.PhoneDisabled else Icons.Default.SupportAgent,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = peerTitle,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "51 Club Support • ${SupportChatCatalog.categoryFromKey(call?.category).label}",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                when (status) {
                    SupportCallStatus.BUSY_DND -> {
                        Surface(
                            color = Color(0xFF2B2214),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = callSettings.dndMessage,
                                color = GoldCream,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("call_dnd_ok_button")
                        ) {
                            Text("OK, CHAT ME MESSAGE KAREIN", color = DarkBackground, fontWeight = FontWeight.Black)
                        }
                    }

                    SupportCallStatus.RINGING -> {
                        Text(
                            text = when {
                                isIncomingForMe && localRole == "player" ->
                                    "Customer Care aapse direct voice call par baat karna chahta hai."
                                isIncomingForMe ->
                                    "Player aapse direct voice call par baat karna chahta hai."
                                localRole == "player" ->
                                    "Admin Panel par live ring ja rahi hai... Kripya wait karein."
                                else ->
                                    "Player ke phone par live ring ja rahi hai... Kripya wait karein."
                            },
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isIncomingForMe) {
                                Button(
                                    onClick = {
                                        engine.stopRingtone()
                                        engine.stopRingbackTone()
                                        val answerName = if (localRole == "admin") localDisplayName else (call?.agentName ?: localDisplayName)
                                        repository.acceptSupportCall(callId, answerName)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = CircleShape,
                                    modifier = Modifier.size(60.dp).testTag("call_accept_button"),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Accept Call", tint = DarkBackground, modifier = Modifier.size(28.dp))
                                }
                            }
                            Button(
                                onClick = {
                                    engine.stopRingtone()
                                    engine.stopRingbackTone()
                                    if (isIncomingForMe) {
                                        repository.declineSupportCall(callId)
                                    } else {
                                        repository.endSupportCall(callId)
                                    }
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SupportCrimson),
                                shape = CircleShape,
                                modifier = Modifier.size(60.dp).testTag("call_end_button"),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                    }

                    SupportCallStatus.ACCEPTED -> {
                        // Voice clips feed (auto-plays live on other phone)
                        Surface(
                            color = Color(0xFF0E1117),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 180.dp)
                        ) {
                            if (voiceClips.isEmpty()) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "🎙️ 'Speak' button dabakar apni aawaz bhejein.\nSaamne wale phone par live auto-play hogi!",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(voiceClips) { clip ->
                                        val isMine = clip.sender == localRole
                                        val isPlaying = playingClipId == clip.id
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                        ) {
                                            Surface(
                                                color = if (isMine) Color(0xFF1F3B2E) else Color(0xFF2B2433),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        playingClipId = clip.id
                                                        engine.playBase64Clip(
                                                            audioBase64 = clip.audioBase64,
                                                            clipId = clip.id,
                                                            speakerOn = isSpeaker,
                                                            onComplete = { playingClipId = null }
                                                        )
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                                                        contentDescription = "Play Voice",
                                                        tint = if (isMine) NeonGreen else GoldLight,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${if (isMine) "You" else clip.senderName.ifBlank { "Live" }} • ${(clip.durationMs / 1000L).coerceAtLeast(1)}s",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Main Talk Button (Tap to Start Speaking / Tap to Send)
                        Button(
                            onClick = {
                                if (isRecording) {
                                    val res = engine.stopRecordingAndEncode()
                                    isRecording = false
                                    res.onSuccess { (b64, dur) ->
                                        repository.sendCallVoiceClip(callId, localRole, localDisplayName, b64, dur)
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Voice send failed.", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        startVoiceCapture()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) SupportCrimson else NeonGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("call_speak_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isRecording) Color.White else DarkBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRecording) "STOP & SEND (${recordingSeconds}s)" else "TAP TO SPEAK (LIVE VOICE)",
                                color = if (isRecording) Color.White else DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Mute / End Call / Speaker Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    if (isMuted) engine.stopPlayback()
                                },
                                modifier = Modifier.testTag("call_mute_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(if (isMuted) GoldPrimary else DarkSurfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                        contentDescription = "Mute Incoming",
                                        tint = if (isMuted) DarkBackground else Color.White
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    engine.stopRecordingAndDiscard()
                                    isRecording = false
                                    repository.endSupportCall(callId)
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("call_end_connected_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(SupportCrimson),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }

                            IconButton(
                                onClick = {
                                    isSpeaker = !isSpeaker
                                    engine.setSpeakerphoneOn(isSpeaker)
                                },
                                modifier = Modifier.testTag("call_speaker_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(if (isSpeaker) NeonGreen else DarkSurfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaker) Icons.Default.SpeakerPhone else Icons.Default.PhoneInTalk,
                                        contentDescription = "Speaker",
                                        tint = if (isSpeaker) DarkBackground else Color.White
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = when (status) {
                                SupportCallStatus.DECLINED -> "Call decline ho gayi hai. Kripya live chat me message chhod dein."
                                SupportCallStatus.MISSED -> "Call answer nahi ho payi."
                                else -> "Call khatam ho gayi hai ($durationText)."
                            },
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("CLOSE", color = DarkBackground, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating Incoming Call banner shown across ANY Admin Panel tab when DND is OFF.
 */
@Composable
fun AdminIncomingCallOverlay(
    repository: GameRepository,
    playRingtone: Boolean = true
) {
    val context = LocalContext.current
    val calls by repository.supportCalls.collectAsState()
    val settings by repository.supportCallSettings.collectAsState()
    var activeAdminCallId by remember { mutableStateOf<String?>(null) }

    val incomingCall = remember(calls, settings.doNotDisturb, activeAdminCallId) {
        if (settings.doNotDisturb) {
            null
        } else {
            val now = System.currentTimeMillis()
            calls.firstOrNull {
                it.status == SupportCallStatus.RINGING &&
                    it.initiatedBy == "player" &&
                    it.id != activeAdminCallId &&
                    kotlin.math.abs(now - it.createdAt) < 15 * 60_000L
            }
        }
    }

    val ringEngine = remember(context) { SupportVoiceCallEngine(context) }

    LaunchedEffect(incomingCall?.id, settings.doNotDisturb, playRingtone) {
        if (playRingtone && incomingCall != null && !settings.doNotDisturb) {
            ringEngine.startRingtone()
        } else {
            ringEngine.stopRingtone()
        }
    }
    DisposableEffect(Unit) {
        onDispose { ringEngine.releaseAll() }
    }

    if (incomingCall != null) {
        Surface(
            color = Color(0xFF201012),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, SupportCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("admin_incoming_call_banner")
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SupportCrimson),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.RingVolume, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "INCOMING CALL • ${incomingCall.userName}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+91 ${incomingCall.userMobile} • ${SupportChatCatalog.categoryFromKey(incomingCall.category).label} • ${SupportChatCatalog.formatAgentHandle(incomingCall.agentName)}",
                                color = GoldLight,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            ringEngine.stopRingtone()
                            repository.acceptSupportCall(incomingCall.id, incomingCall.agentName)
                            activeAdminCallId = incomingCall.id
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_accept_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Accept", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = {
                            ringEngine.stopRingtone()
                            repository.declineSupportCall(incomingCall.id)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SupportCrimson),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_decline_call_button")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Decline", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            ringEngine.stopRingtone()
                            repository.declineSupportCall(incomingCall.id, SupportCallStatus.BUSY_DND)
                            repository.setSupportCallsDoNotDisturb(true)
                            Toast.makeText(context, "Do Not Disturb (DND) ON kar diya gaya", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_quick_dnd_button")
                    ) {
                        Text("DND", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    val openCallId = activeAdminCallId
    if (openCallId != null) {
        val currentCall = calls.firstOrNull { it.id == openCallId }
        DirectSupportCallDialog(
            repository = repository,
            callId = openCallId,
            localRole = "admin",
            localDisplayName = SupportChatCatalog.formatAgentHandle(currentCall?.agentName),
            onDismiss = { activeAdminCallId = null }
        )
    }
}

/**
 * Global Incoming Call banner for Players so when Admin calls a Player from Admin Panel,
 * the Player's phone rings live with Accept/Decline on ANY screen (even when chat is closed).
 */
@Composable
fun PlayerIncomingCallOverlay(
    repository: GameRepository,
    userMobile: String,
    playerName: String,
    isChatDialogOpen: Boolean
) {
    val context = LocalContext.current
    val calls by repository.supportCalls.collectAsState()
    var activePlayerCallId by remember { mutableStateOf<String?>(null) }
    val cleanMobile = userMobile.takeLast(10)

    val incomingCall = remember(calls, cleanMobile, activePlayerCallId, isChatDialogOpen) {
        if (isChatDialogOpen || cleanMobile.isBlank()) {
            null
        } else {
            val now = System.currentTimeMillis()
            calls.firstOrNull {
                it.status == SupportCallStatus.RINGING &&
                    it.initiatedBy == "admin" &&
                    it.userMobile.takeLast(10) == cleanMobile &&
                    it.id != activePlayerCallId &&
                    kotlin.math.abs(now - it.createdAt) < 15 * 60_000L
            }
        }
    }

    val ringEngine = remember(context) { SupportVoiceCallEngine(context) }

    LaunchedEffect(incomingCall?.id, isChatDialogOpen) {
        if (incomingCall != null && !isChatDialogOpen) {
            ringEngine.startRingtone()
        } else {
            ringEngine.stopRingtone()
        }
    }
    DisposableEffect(Unit) {
        onDispose { ringEngine.releaseAll() }
    }

    if (incomingCall != null) {
        Surface(
            color = Color(0xFF201012),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, SupportCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("player_incoming_call_banner")
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SupportCrimson),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.RingVolume, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INCOMING CALL • ${SupportChatCatalog.formatAgentHandle(incomingCall.agentName)}",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "51 Club Customer Care • ${SupportChatCatalog.categoryFromKey(incomingCall.category).label}",
                            color = GoldLight,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            ringEngine.stopRingtone()
                            repository.acceptSupportCall(incomingCall.id, incomingCall.agentName)
                            activePlayerCallId = incomingCall.id
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("player_accept_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Accept", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            ringEngine.stopRingtone()
                            repository.declineSupportCall(incomingCall.id)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SupportCrimson),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("player_decline_call_button")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Decline", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    val openCallId = activePlayerCallId
    if (openCallId != null) {
        DirectSupportCallDialog(
            repository = repository,
            callId = openCallId,
            localRole = "player",
            localDisplayName = playerName.ifBlank { "Player" },
            onDismiss = { activePlayerCallId = null }
        )
    }
}

/**
 * Admin Do Not Call / Do Not Disturb toggle card + Recent Calls log with Call Back buttons.
 */
@Composable
fun AdminDndControlCard(
    repository: GameRepository,
    onCallBackPlayer: (SupportCallSession) -> Unit
) {
    val context = LocalContext.current
    val settings by repository.supportCallSettings.collectAsState()
    val calls by repository.supportCalls.collectAsState()
    val isDnd = settings.doNotDisturb
    var showRecentCalls by remember { mutableStateOf(false) }

    Surface(
        color = if (isDnd) Color(0xFF2B181A) else Color(0xFF13241A),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isDnd) SupportCrimson else NeonGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isDnd) Icons.Default.DoNotDisturbOn else Icons.Default.Call,
                        contentDescription = null,
                        tint = if (isDnd) Color(0xFFFF8A80) else NeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDnd) "DND ON (Calls Muted)" else "Calls ON",
                        color = if (isDnd) Color(0xFFFFB3B3) else NeonGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                    if (calls.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = DarkSurface,
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { showRecentCalls = !showRecentCalls }
                        ) {
                            Text(
                                text = if (showRecentCalls) "Calls (${calls.size}) ▲" else "Calls (${calls.size}) ▼",
                                color = GoldLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Switch(
                    checked = isDnd,
                    onCheckedChange = { enabled ->
                        repository.setSupportCallsDoNotDisturb(enabled)
                        Toast.makeText(
                            context,
                            if (enabled) "Do Not Disturb ON: Calls muted" else "Do Not Disturb OFF: Calls enabled",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SupportCrimson,
                        uncheckedThumbColor = DarkBackground,
                        uncheckedTrackColor = NeonGreen
                    ),
                    modifier = Modifier.testTag("admin_support_dnd_switch")
                )
            }

            if (showRecentCalls && calls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val fmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(calls.take(8)) { c ->
                        val chipColor = when (c.status) {
                            SupportCallStatus.RINGING -> SupportCrimson
                            SupportCallStatus.ACCEPTED -> NeonGreen
                            SupportCallStatus.BUSY_DND -> GoldPrimary
                            else -> DarkBorder
                        }
                        Surface(
                            color = DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCallBackPlayer(c) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (c.status) {
                                        SupportCallStatus.BUSY_DND -> Icons.Default.PhoneDisabled
                                        SupportCallStatus.ACCEPTED -> Icons.Default.PhoneInTalk
                                        else -> Icons.Default.Call
                                    },
                                    contentDescription = "Call Back",
                                    tint = if (c.status == SupportCallStatus.BUSY_DND) GoldLight else NeonGreen,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Column {
                                    Text(
                                        text = "${c.userMobile.takeLast(4)} • ${c.status.name}",
                                        color = TextPrimary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${fmt.format(Date(c.createdAt))} • Call Back",
                                        color = TextSecondary,
                                        fontSize = 8.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
