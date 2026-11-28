package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.CameraAngleOption
import com.example.model.SalonPriveRoom
import com.example.ui.theme.*
import com.example.util.CasinoHaptics

@Composable
fun SalonPriveLobbyCard(
    repository: GameRepository,
    activeRoom: SalonPriveRoom?,
    hapticsEnabled: Boolean,
    onRoomEntered: (SalonPriveRoom) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var joinCodeInput by remember { mutableStateOf("") }
    var isSoloPrivate by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(ChampagneGold, EmeraldAccent, ChampagneGold))),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.VpnKey, contentDescription = "Salon Prive", tint = GoldPrimary)
                    Column {
                        Text("SALON PRIVÉ • INVITATION ONLY", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text("4K Private Studio • Solo VIP or Invite Friends via Code", color = TextSecondary, fontSize = 10.sp)
                    }
                }
                Surface(color = ChampagneGold.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                    Text("4K UHD", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                }
            }

            if (activeRoom != null) {
                Surface(
                    color = EmeraldObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldAccent)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Room: ${activeRoom.roomCode}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text(
                                text = if (activeRoom.isSoloPrivate) "SOLO PRIVATE 🔒" else "FRIENDS TABLE 👥",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Text("Seated VIPs: ${activeRoom.seatedPlayers.joinToString(", ")}", color = TextPrimary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeRoom.roomCode))
                                    Toast.makeText(context, "Invite Code ${activeRoom.roomCode} copied!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Copy Code", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    CasinoHaptics.cardFlip(context, hapticsEnabled)
                                    onRoomEntered(activeRoom)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("ENTER 4K ROOM", color = EmeraldObsidianBg, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            } else {
                // Solo vs Invite Friends Toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = !isSoloPrivate,
                        onClick = { isSoloPrivate = false },
                        label = { Text("Invite Friends 👥", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isSoloPrivate,
                        onClick = { isSoloPrivate = true },
                        label = { Text("Solo VIP Table 👑", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        CasinoHaptics.cardFlip(context, hapticsEnabled)
                        val room = repository.createSalonPriveRoom(
                            tableId = "tbl_baccarat_1",
                            tableName = "Salon Privé 4K Studio",
                            isSoloPrivate = isSoloPrivate,
                            minBet = 100.0
                        )
                        Toast.makeText(context, "👑 Private Room ${room.roomCode} Created!", Toast.LENGTH_SHORT).show()
                        onRoomEntered(room)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("create_salon_prive_btn")
                ) {
                    Icon(Icons.Default.AddModerator, contentDescription = null, tint = EmeraldObsidianBg, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSoloPrivate) "OPEN SOLO PRIVÉ TABLE (4K)" else "CREATE INVITE-ONLY TABLE",
                        color = EmeraldObsidianBg,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase() },
                        placeholder = { Text("Enter VIP-XXXX Code", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.65f)
                            .testTag("join_salon_code_input")
                    )
                    Button(
                        enabled = !isJoining,
                        onClick = {
                            isJoining = true
                            repository.joinSalonPriveRoom(joinCodeInput) { res ->
                                isJoining = false
                                res.onSuccess { room ->
                                    CasinoHaptics.cardFlip(context, hapticsEnabled)
                                    Toast.makeText(context, "✅ Joined ${room.hostName}'s Private Table!", Toast.LENGTH_SHORT).show()
                                    onRoomEntered(room)
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Failed to join room", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier
                            .weight(0.35f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("join_salon_code_btn")
                    ) {
                        Text(if (isJoining) "..." else "JOIN", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun Live4KStudioHud(
    table: LiveCasinoTable,
    salonRoom: SalonPriveRoom?,
    cameraAngle: CameraAngleOption,
    liveGameStage: String,
    roundCountdown: Int,
    wheelRotation: Float,
    totalBetPlaced: Double,
    hapticsEnabled: Boolean,
    onSelectCameraAngle: (CameraAngleOption) -> Unit,
    onOpenProvablyFair: () -> Unit,
    onLeaveSalonRoom: () -> Unit
) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, ChampagneGold.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 4K Camera Feed Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Image(
                    painter = painterResource(id = table.bannerRes),
                    contentDescription = "${table.name} 4K Studio Feed",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    EmeraldObsidianBg.copy(alpha = 0.92f)
                                )
                            )
                        )
                )

                // Top Studio Telemetry Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, EmeraldAccent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(NeonRed))
                            Text(
                                text = "4K UHD • 60FPS • ${cameraAngle.badge}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp
                            )
                        }
                    }

                    Surface(
                        color = EmeraldObsidianBg.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ChampagneGold),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clickable { onOpenProvablyFair() }
                            .testTag("table_provably_fair_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "Provably Fair", tint = EmeraldAccent, modifier = Modifier.size(13.dp))
                            Text("PROVABLY FAIR", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 9.sp)
                        }
                    }
                }

                if (liveGameStage == "SPINNING") {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .align(Alignment.Center)
                            .rotate(wheelRotation)
                            .clip(CircleShape)
                            .background(EmeraldObsidianBg.copy(alpha = 0.78f))
                            .border(2.dp, GoldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(table.icon, contentDescription = null, tint = GoldLight, modifier = Modifier.size(26.dp))
                    }
                }

                // Bottom Dealer & Bet Overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (liveGameStage) {
                                "BETS_OPEN" -> "🟢 4K DEALER LIVE • PLACE BETS"
                                "SPINNING" -> "⚡ DEALING / SPINNING ($roundCountdown s)"
                                else -> "🏆 ROUND SETTLED"
                            },
                            color = if (liveGameStage == "BETS_OPEN") NeonGreen else GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${table.dealerName} • ${cameraAngle.label}",
                            color = TextPrimary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = GoldPrimary,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Bet: ₹${totalBetPlaced.toInt()}",
                            color = EmeraldObsidianBg,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Multi-Angle Camera Switcher Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CameraAngleOption.entries.forEach { angle ->
                    val selected = angle == cameraAngle
                    Surface(
                        color = if (selected) EmeraldCardSurface else EmeraldObsidianBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                            .clickable {
                                CasinoHaptics.loungeStep(context, hapticsEnabled)
                                onSelectCameraAngle(angle)
                            }
                            .testTag("camera_angle_${angle.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                            Text(
                                text = angle.label,
                                color = if (selected) GoldLight else TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Salon Prive Private Room Strip (if inside an Invitation-Only Table)
            if (salonRoom != null) {
                Surface(
                    color = EmeraldObsidianBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🔐 Salon Privé Code: ${salonRoom.roomCode}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Text("VIP Seated: ${salonRoom.seatedPlayers.joinToString(", ")}", color = EmeraldAccent, fontSize = 10.sp)
                        }
                        TextButton(onClick = onLeaveSalonRoom) {
                            Text("Leave Room", color = NeonRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
