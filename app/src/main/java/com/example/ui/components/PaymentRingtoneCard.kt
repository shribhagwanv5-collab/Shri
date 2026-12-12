package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.ui.theme.*
import com.example.util.PaymentRingtoneMode
import com.example.util.PaymentRingtonePlayer

@Composable
fun PaymentRingtoneAlertCard(
    title: String = "🔔 QR PAYMENT RINGTONE ALERT",
    subtitle: String = "Nayi QR payment receive hote hi aapka Mobile Ringtone / Selected Song (jaise 'Pal Pal Dil Ke Paas') bajega — approve ke baad nahi.",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        PaymentRingtonePlayer.refreshConfig(context)
    }
    val ringConfig by PaymentRingtonePlayer.config.collectAsState()
    val isPlaying by PaymentRingtonePlayer.isPlaying.collectAsState()

    val songFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            PaymentRingtonePlayer.setCustomRingtoneUri(context, uri)
            val pickedName = PaymentRingtonePlayer.config.value.customDisplayName
            Toast.makeText(context, "🎵 Song Set: $pickedName", Toast.LENGTH_SHORT).show()
        }
    }

    val systemRingtonePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                PaymentRingtonePlayer.setCustomRingtoneUri(context, uri)
                Toast.makeText(
                    context,
                    "📱 Ringtone Set: ${PaymentRingtonePlayer.config.value.customDisplayName}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                PaymentRingtonePlayer.clearCustomRingtone(context)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_ringtone_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "QR Payment Ringtone",
                        tint = GoldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = ringConfig.isEnabled,
                    onCheckedChange = {
                        PaymentRingtonePlayer.setEnabled(context, it)
                        if (it) {
                            com.example.service.AdminPaymentMonitorService.startIfAdminApp(context)
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = GoldPrimary),
                    modifier = Modifier.testTag("payment_ringtone_switch")
                )
            }

            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp
            )

            val isAdminBuild = com.example.BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)
            val isMonitorServiceRunning by com.example.service.AdminPaymentMonitorService.isRunning.collectAsState()
            var hasNotifPerm by remember {
                mutableStateOf(
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.POST_NOTIFICATIONS
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                )
            }
            val notifPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotifPerm = granted
                com.example.service.AdminPaymentMonitorService.startIfAdminApp(context)
            }
            if (isAdminBuild) {
                Surface(
                    color = if (hasNotifPerm && isMonitorServiceRunning) Color(0xFF0E2918) else Color(0xFF2B1C0E),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (hasNotifPerm && isMonitorServiceRunning) NeonGreen.copy(alpha = 0.6f) else GoldPrimary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (hasNotifPerm && isMonitorServiceRunning) {
                                "🟢 24x7 Background QR Monitor Active (App band hone par bhi bajega)"
                            } else {
                                "⚠️ Background alert ke liye Notification allow karein"
                            },
                            color = if (hasNotifPerm && isMonitorServiceRunning) NeonGreen else GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = { notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("ALLOW", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE RINGTONE / SONG",
                            color = TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (ringConfig.mode == PaymentRingtoneMode.ROMANTIC_CHIME) {
                                "🎶 Romantic Instrumental Bell Chime"
                            } else {
                                "🎵 ${ringConfig.customDisplayName}"
                            },
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            if (isPlaying) {
                                PaymentRingtonePlayer.stop()
                            } else {
                                PaymentRingtonePlayer.playPaymentRingtone(context, durationMs = 12_000L, forceTest = true)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPlaying) NeonRed else NeonGreen
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("test_payment_ringtone_btn")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Stop Ringtone" else "Test Ringtone",
                            tint = if (isPlaying) Color.White else DarkBackground,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPlaying) "STOP" else "TEST",
                            color = if (isPlaying) Color.White else DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val mobileSelected = ringConfig.mode == PaymentRingtoneMode.MOBILE_RINGTONE
                FilterChip(
                    selected = mobileSelected,
                    onClick = { PaymentRingtonePlayer.setMode(context, PaymentRingtoneMode.MOBILE_RINGTONE) },
                    label = { Text("📱 Mobile Ringtone", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !mobileSelected,
                    onClick = { PaymentRingtonePlayer.setMode(context, PaymentRingtoneMode.ROMANTIC_CHIME) },
                    label = { Text("🎶 Bell Chime", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { songFilePicker.launch(arrayOf("audio/*")) },
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("pick_custom_song_btn")
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = "Select Song File", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Select Song (MP3)", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val existingUri = ringConfig.customUriString
                            .takeIf { it.isNotBlank() }
                            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select QR Payment Ringtone")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            if (existingUri != null) {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                            }
                        }
                        runCatching { systemRingtonePicker.launch(intent) }
                            .onFailure {
                                PaymentRingtonePlayer.clearCustomRingtone(context)
                                Toast.makeText(context, "Default Mobile Ringtone Active!", Toast.LENGTH_SHORT).show()
                            }
                    },
                    border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("pick_phone_ringtone_btn")
                ) {
                    Icon(Icons.Default.RingVolume, contentDescription = "Pick Phone Ringtone", tint = RoyalBlue, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Phone Ringtone", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Player Game Entry / Live Bet Notification + Ringtone Control
            Surface(
                color = Color(0xFF102033),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (ringConfig.gameEntryAlertEnabled) NeonGreen.copy(alpha = 0.65f) else DarkBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = "Player Game Entry Alert",
                                tint = NeonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "🎮 PLAYER GAME ENTRY ALERT",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Koi bhi player game khelne aaye ya bet lagaye toh Admin ko Notification + Ringtone bajega",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Switch(
                            checked = ringConfig.gameEntryAlertEnabled,
                            onCheckedChange = {
                                PaymentRingtonePlayer.setGameEntryAlertEnabled(context, it)
                                if (it) {
                                    com.example.service.AdminPaymentMonitorService.startIfAdminApp(context)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen),
                            modifier = Modifier.testTag("player_game_alert_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                com.example.data.GameRepository.getInstance(context).triggerTestPlayerGameAlert()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("test_player_game_alert_btn")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = "Test Game Alert", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Game Entry Alert & Ringtone", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentRingtoneLiveBanner(
    event: com.example.model.PaymentRingtoneEvent,
    isPlaying: Boolean,
    onStopAndDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF0E2618),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, GoldPrimary),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("payment_ringtone_live_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "QR Payment Received",
                    tint = GoldPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "🔔 QR PAYMENT RECEIVED • ₹${String.format("%.2f", event.amount)}",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${event.userName} • ${event.statusLabel}",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onStopAndDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) NeonRed else GoldPrimary
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("stop_payment_ringtone_banner_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop Ringtone",
                    tint = if (isPlaying) Color.White else DarkBackground,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPlaying) "STOP RINGTONE" else "DISMISS",
                    color = if (isPlaying) Color.White else DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun PlayerGameAlertLiveBanner(
    event: com.example.model.PlayerGameAlertEvent,
    isPlaying: Boolean,
    onStopAndDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBet = event.alertType == "PLACED_BET"
    Surface(
        color = Color(0xFF0E1D34),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (isBet) GoldPrimary else NeonGreen),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("player_game_alert_live_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = "Player Entered Game",
                    tint = if (isBet) GoldPrimary else NeonGreen,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isBet) {
                            "💰 LIVE BET ₹${event.amount.toInt()} • ${event.gameName}"
                        } else {
                            "🎮 GAME KHELNE AAYA • ${event.gameName}"
                        },
                        color = if (isBet) GoldLight else NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${event.userName} (${event.userId}) • +91 ${event.userMobile} • Wallet ₹${String.format(java.util.Locale.US, "%.0f", event.walletMrp)}",
                        color = TextPrimary,
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onStopAndDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) NeonRed else NeonGreen
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("stop_player_game_ringtone_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop Game Alert Ringtone",
                    tint = if (isPlaying) Color.White else DarkBackground,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPlaying) "STOP" else "OK",
                    color = if (isPlaying) Color.White else DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun DepositApprovedCongratulationsDialog(
    event: com.example.model.PaymentRingtoneEvent,
    walletBalance: Double,
    onPlayGames: () -> Unit,
    onDismiss: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(event.eventId) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "congrats_dialog_scale"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0A1F15),
            border = BorderStroke(
                2.dp,
                Brush.linearGradient(listOf(GoldPrimary, NeonGreen, ChampagneGold))
            ),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .scale(scale)
                .testTag("deposit_approved_congrats_dialog")
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF123624),
                                Color(0xFF0A1D13),
                                Color(0xFF09120E)
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(GoldLight, GoldPrimary, Color(0xFFB38600))
                            )
                        )
                        .border(2.dp, NeonGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Celebration,
                        contentDescription = "Congratulations Payment Approved",
                        tint = DarkBackground,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = "👏 CONGRATULATIONS! 🎉",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    letterSpacing = 0.8.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Aapka QR / UPI Payment Approve Ho Gaya Hai!\nAmount aapke Game Wallet me credit kar diya gaya hai.",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )

                Surface(
                    color = Color(0xFF0E2C1B),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, NeonGreen.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Approved",
                                tint = NeonGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PAYMENT APPROVED • CREDITED",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            text = "+₹${String.format("%.2f", event.amount)}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 28.sp
                        )
                        HorizontalDivider(color = NeonGreen.copy(alpha = 0.25f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Txn ID: ${event.txnId}",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Balance: ₹${String.format("%.2f", walletBalance)}",
                                color = GoldLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Button(
                    onClick = onPlayGames,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("congrats_play_games_btn")
                ) {
                    Text(
                        text = "PLAY GAMES NOW 🎮",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.6.sp
                    )
                }

                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("congrats_dismiss_btn")
                ) {
                    Text(
                        text = "OK, CLOSE",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
