package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CasinoAvatarStyle
import com.example.model.VirtualTableNode
import com.example.ui.theme.*
import com.example.util.CasinoHaptics
import kotlin.math.hypot

private val LOUNGE_TABLES = listOf(
    VirtualTableNode("tbl_roulette_1", "Lightning Roulette 4K", "500x Monte Carlo", -0.58f, 0.34f, 0xFFFFD700),
    VirtualTableNode("tbl_baccarat_1", "Speed Baccarat Gold", "Macau Velvet", 0.0f, 0.28f, 0xFF10B981),
    VirtualTableNode("tbl_blackjack_1", "Salon Privé Blackjack", "VIP Penthouse", 0.58f, 0.34f, 0xFFD4AF37),
    VirtualTableNode("tbl_andar_bahar_1", "Royal Andar Bahar", "4K Hindi Studio", -0.45f, 0.68f, 0xFF00E676),
    VirtualTableNode("tbl_sicbo_1", "Mega Sic Bo 3D", "1000x Triple", 0.45f, 0.68f, 0xFFFFB800)
)

@Composable
fun Casino3DLoungeView(
    selectedAvatarId: String,
    hapticsEnabled: Boolean,
    playerName: String,
    onSelectAvatar: (CasinoAvatarStyle) -> Unit,
    onEnterTable: (String) -> Unit,
    onOpenSalonPrive: () -> Unit
) {
    val context = LocalContext.current
    val avatar = CasinoAvatarStyle.entries.firstOrNull { it.id == selectedAvatarId } ?: CasinoAvatarStyle.ROYAL_KING

    var avatarX by remember { mutableFloatStateOf(0.0f) } // -0.85..0.85
    var avatarZ by remember { mutableFloatStateOf(0.84f) } // 0.22..0.90
    var vrGyroEnabled by remember { mutableStateOf(false) }
    var vrTiltX by remember { mutableFloatStateOf(0f) }
    var vrTiltY by remember { mutableFloatStateOf(0f) }

    val animX by animateFloatAsState(avatarX, spring(stiffness = Spring.StiffnessMediumLow), label = "avX")
    val animZ by animateFloatAsState(avatarZ, spring(stiffness = Spring.StiffnessMediumLow), label = "avZ")

    DisposableEffect(vrGyroEnabled) {
        if (!vrGyroEnabled) {
            vrTiltX = 0f
            vrTiltY = 0f
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val vals = event?.values ?: return
                vrTiltX = (vals[0] / 9.8f).coerceIn(-0.6f, 0.6f)
                vrTiltY = ((vals[1] - 4.5f) / 9.8f).coerceIn(-0.4f, 0.4f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accel != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val nearestTable = remember(animX, animZ) {
        LOUNGE_TABLES.minByOrNull { node ->
            hypot((node.floorX - animX).toDouble(), (node.floorZ - animZ).toDouble())
        }
    }
    val nearestDistance = remember(nearestTable, animX, animZ) {
        nearestTable?.let {
            hypot((it.floorX - animX).toDouble(), (it.floorZ - animZ).toDouble())
        } ?: 99.0
    }

    val pulseTransition = rememberInfiniteTransition(label = "chandelier")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "glowPulse"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Luxury Header & VR/AR Sensor Toggle
        Card(
            colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("3D & VR MONTE CARLO LOUNGE", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text("Walk your VIP Avatar across tables • Tap floor or drag camera", color = TextSecondary, fontSize = 10.sp)
                }
                Surface(
                    color = if (vrGyroEnabled) EmeraldAccent.copy(alpha = 0.25f) else EmeraldObsidianBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (vrGyroEnabled) EmeraldAccent else ChampagneGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                            vrGyroEnabled = !vrGyroEnabled
                            CasinoHaptics.cardFlip(context, hapticsEnabled)
                        }
                        .testTag("vr_gyro_toggle_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Vrpano, contentDescription = "VR Gyro Mode", tint = if (vrGyroEnabled) EmeraldAccent else GoldPrimary, modifier = Modifier.size(16.dp))
                        Text(if (vrGyroEnabled) "VR 360° ON" else "VR LOOK", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    }
                }
            }
        }

        // Custom Avatar Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CasinoAvatarStyle.entries.forEach { style ->
                val isSelected = style == avatar
                Surface(
                    color = if (isSelected) EmeraldCardSurface else EmeraldObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) GoldPrimary else DarkBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                            onSelectAvatar(style)
                            CasinoHaptics.loungeStep(context, hapticsEnabled)
                        }
                        .testTag("avatar_pick_${style.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(style.emoji, fontSize = 16.sp)
                        Text(style.title, color = if (isSelected) GoldLight else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 3D Perspective Virtual Lounge Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = EmeraldObsidianBg),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, ChampagneGold),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                vrTiltX = (vrTiltX + dragAmount.x / 500f).coerceIn(-0.6f, 0.6f)
                                vrTiltY = (vrTiltY + dragAmount.y / 500f).coerceIn(-0.35f, 0.35f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { tap ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val horizonY = h * 0.25f
                                val normZ = ((tap.y - horizonY) / (h - horizonY)).coerceIn(0.22f, 0.90f)
                                val perspectiveScale = 0.35f + 0.65f * normZ
                                val normX = (((tap.x - w / 2f) / (w * 0.45f)) / perspectiveScale).coerceIn(-0.85f, 0.85f)
                                avatarX = normX
                                avatarZ = normZ
                                CasinoHaptics.loungeStep(context, hapticsEnabled)
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val horizonY = h * (0.24f + vrTiltY * 0.14f)
                    val vanishX = w * 0.5f + vrTiltX * w * 0.18f

                    // Sky / Ceiling Luxury Monte Carlo Dome
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF030706), Color(0xFF0A221A), EmeraldObsidianBg)
                        ),
                        size = androidx.compose.ui.geometry.Size(w, horizonY)
                    )

                    // Overhead Golden Chandelier Glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GoldPrimary.copy(alpha = 0.38f * glowPulse), Color.Transparent),
                            center = Offset(vanishX, horizonY * 0.38f),
                            radius = w * 0.32f
                        ),
                        radius = w * 0.32f,
                        center = Offset(vanishX, horizonY * 0.38f)
                    )

                    // Floor Emerald Marble Backdrop
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF071A13), Color(0xFF040B08), Color(0xFF020403))
                        ),
                        topLeft = Offset(0f, horizonY),
                        size = androidx.compose.ui.geometry.Size(w, h - horizonY)
                    )

                    // 3D Perspective Floor Grid Lines (radial from vanishing point)
                    for (i in -5..5) {
                        val bottomX = w * 0.5f + i * (w * 0.17f) - vrTiltX * 90f
                        drawLine(
                            color = ChampagneGold.copy(alpha = 0.22f),
                            start = Offset(vanishX, horizonY),
                            end = Offset(bottomX, h),
                            strokeWidth = 1.5f
                        )
                    }
                    // Horizontal Depth Rings
                    listOf(0.18f, 0.34f, 0.54f, 0.76f, 0.94f).forEach { d ->
                        val y = horizonY + (h - horizonY) * d
                        drawLine(
                            color = EmeraldAccent.copy(alpha = 0.22f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.5f
                        )
                    }

                    // Helper to project 3D (floorX, floorZ) to screen (sx, sy, scale)
                    fun project(fx: Float, fz: Float): Triple<Float, Float, Float> {
                        val scale = 0.38f + 0.62f * fz
                        val sy = horizonY + (h - horizonY) * fz
                        val sx = w * 0.5f + fx * (w * 0.43f) * scale + vrTiltX * (1f - fz) * 55f
                        return Triple(sx, sy, scale)
                    }

                    // Render 3D Casino Tables
                    LOUNGE_TABLES.forEach { table ->
                        val (tx, ty, sc) = project(table.floorX, table.floorZ)
                        val isNear = nearestTable?.tableId == table.tableId && nearestDistance < 0.26
                        val rx = 44f * sc
                        val ry = 20f * sc

                        // Table Pedestal Shadow
                        drawOval(
                            color = Color.Black.copy(alpha = 0.6f),
                            topLeft = Offset(tx - rx * 1.1f, ty - ry * 0.4f),
                            size = androidx.compose.ui.geometry.Size(rx * 2.2f, ry * 1.4f)
                        )
                        // Emerald Velvet Table Top
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF10B981), Color(0xFF064E3B)),
                                center = Offset(tx, ty - 6f * sc),
                                radius = rx
                            ),
                            topLeft = Offset(tx - rx, ty - ry - 6f * sc),
                            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
                        )
                        // 24K Gold Rim
                        drawOval(
                            color = if (isNear) Color(0xFFFFD700) else Color(table.accentHex),
                            topLeft = Offset(tx - rx, ty - ry - 6f * sc),
                            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                            style = Stroke(width = if (isNear) 4.5f else 2.5f)
                        )

                        if (isNear) {
                            drawCircle(
                                color = GoldPrimary.copy(alpha = 0.26f * glowPulse),
                                radius = rx * 1.35f,
                                center = Offset(tx, ty - 6f * sc)
                            )
                        }
                    }

                    // Render Walkable Custom 3D VIP Avatar
                    val (ax, ay, aScale) = project(animX, animZ)
                    val avRadius = 24f * aScale
                    // Avatar Floor Aura Ring
                    drawOval(
                        color = Color(avatar.auraHex).copy(alpha = 0.42f * glowPulse),
                        topLeft = Offset(ax - avRadius * 1.3f, ay - avRadius * 0.35f),
                        size = androidx.compose.ui.geometry.Size(avRadius * 2.6f, avRadius * 0.85f)
                    )
                    // Avatar Body Cone
                    val bodyPath = Path().apply {
                        moveTo(ax - avRadius * 0.65f, ay)
                        lineTo(ax + avRadius * 0.65f, ay)
                        lineTo(ax + avRadius * 0.38f, ay - avRadius * 1.45f)
                        lineTo(ax - avRadius * 0.38f, ay - avRadius * 1.45f)
                        close()
                    }
                    drawPath(
                        path = bodyPath,
                        brush = Brush.verticalGradient(listOf(Color(avatar.auraHex), EmeraldVelvetSurface))
                    )
                    // Avatar Head Sphere
                    drawCircle(
                        color = GoldLight,
                        radius = avRadius * 0.58f,
                        center = Offset(ax, ay - avRadius * 1.85f)
                    )
                    drawCircle(
                        color = EmeraldObsidianBg,
                        radius = avRadius * 0.44f,
                        center = Offset(ax, ay - avRadius * 1.85f)
                    )
                }

                // Overlay Labels for Tables & Player Badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "${avatar.emoji} $playerName • Monte Carlo Floor",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = EmeraldAccent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldAccent),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clickable { onOpenSalonPrive() }
                            .testTag("lounge_salon_prive_btn")
                    ) {
                        Text(
                            text = "Salon Privé 🔐",
                            color = NeonGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // Nearest Table Interactive HUD at Bottom of 3D View
                nearestTable?.let { table ->
                    Surface(
                        color = EmeraldVelvetSurface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (nearestDistance < 0.28) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(table.title, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                Text(
                                    text = if (nearestDistance < 0.28) "At Table • 4K Studio Ready" else "Tap floor/arrows to walk closer (${table.subtitle})",
                                    color = if (nearestDistance < 0.28) NeonGreen else TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Button(
                                onClick = {
                                    CasinoHaptics.cardFlip(context, hapticsEnabled)
                                    onEnterTable(table.tableId)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("lounge_enter_table_btn")
                            ) {
                                Text("SIT & PLAY", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Clean Walk D-Pad Controls + Quick Teleport Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val step = 0.16f
            listOf(
                Triple("⬅️", -step, 0f),
                Triple("⬆️", 0f, -step),
                Triple("⬇️", 0f, step),
                Triple("➡️", step, 0f)
            ).forEach { (icon, dx, dz) ->
                Surface(
                    color = EmeraldCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                            avatarX = (avatarX + dx).coerceIn(-0.85f, 0.85f)
                            avatarZ = (avatarZ + dz).coerceIn(0.22f, 0.90f)
                            CasinoHaptics.loungeStep(context, hapticsEnabled)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(icon, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
