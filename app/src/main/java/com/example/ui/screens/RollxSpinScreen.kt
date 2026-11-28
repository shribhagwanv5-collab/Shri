package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.RollxSector
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RollxSpinScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var lastRoundBet by remember { mutableStateOf(50.0) }
    var isSpinning by remember { mutableStateOf(false) }
    var wheelAngle by remember { mutableStateOf(0f) }
    var winningSector by remember { mutableStateOf<RollxSector?>(null) }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }
    var showResultPopup by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Spin Rolex Wheel: 1.5X • 1.8X • 2.0X • 2.5X • 0.5X • 8X • 0X") }

    val rotationAnim by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(durationMillis = 2800, easing = CubicBezierEasing(0.18f, 0.85f, 0.22f, 1.0f)),
        label = "wheel_rotation"
    )

    val sectors = remember {
        listOf(
            RollxSector(1, "Oyster 1.5X", 1.5, 0xFF2979FF, "1.5X"),
            RollxSector(2, "Datejust 1.8X", 1.8, 0xFF00BCD4, "1.8X"),
            RollxSector(3, "Explorer 2.0X", 2.0, 0xFF00E676, "2.0X"),
            RollxSector(4, "Submariner 2.5X", 2.5, 0xFFFFAB00, "2.5X"),
            RollxSector(5, "Half Back 0.5X", 0.5, 0xFFFF6D00, "0.5X"),
            RollxSector(6, "Day-Date 8X VIP", 8.0, 0xFFFFD700, "8X"),
            RollxSector(7, "Zero Loss 0X", 0.0, 0xFFFF1744, "0X")
        )
    }
    val sliceAngle = 360f / sectors.size.toFloat()

    Scaffold(
        topBar = {
            Surface(
                color = DarkSurface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .testTag("rollx_back_btn")
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "ROLEX SPIN",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = Color(0xFFFFD700),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "8X VIP",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .background(Color(0xFFFFD700), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "1.5X • 1.8X • 2.0X • 2.5X • 8X • 0X",
                                fontSize = 10.sp,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier.clickable { onNavigateToWallet() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = "🪙", fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "₹${String.format("%.2f", walletBalance)}",
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GameLogoBadge(
                type = GameLogoType.ROLLX_SPIN,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Multiplier Strip (1.5 - 1.8 - 2.0 - 2.5 - 0.5 - 8 - 0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sectors.forEach { sec ->
                    val isHit = !isSpinning && winningSector?.id == sec.id
                    Surface(
                        color = if (isHit) Color(sec.colorHex) else Color(0xFF111827),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            width = if (isHit) 2.dp else 1.dp,
                            color = if (isHit) Color.White else Color(sec.colorHex).copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = sec.rewardTag,
                            color = if (isHit) Color.Black else Color(sec.colorHex),
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wheel Outer Housing
            Box(
                modifier = Modifier
                    .size(286.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.sweepGradient(
                            listOf(
                                Color(0xFFFFD700),
                                Color(0xFF1E293B),
                                Color(0xFFFFD700),
                                Color(0xFF0F172A),
                                Color(0xFFFFD700)
                            )
                        )
                    )
                    .padding(9.dp),
                contentAlignment = Alignment.Center
            ) {
                // Spinning 7-Sector Wheel
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .rotate(rotationAnim),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sliceColors = listOf(
                            Color(0xFF0D2847),
                            Color(0xFF073642),
                            Color(0xFF063B27),
                            Color(0xFF3E2704),
                            Color(0xFF3B1A08),
                            Color(0xFF4A3500),
                            Color(0xFF420A14)
                        )
                        sectors.forEachIndexed { index, _ ->
                            val startAngle = -90f - (sliceAngle / 2f) + (index * sliceAngle)
                            drawArc(
                                color = sliceColors[index % sliceColors.size],
                                startAngle = startAngle,
                                sweepAngle = sliceAngle,
                                useCenter = true
                            )
                            drawArc(
                                color = Color(0xFFFFD700).copy(alpha = 0.55f),
                                startAngle = startAngle,
                                sweepAngle = sliceAngle,
                                useCenter = true,
                                style = Stroke(width = 2.5f)
                            )
                        }
                        drawCircle(
                            color = Color(0xFFFFD700),
                            radius = size.minDimension / 2f - 1.5f,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 3f)
                        )
                    }

                    sectors.forEachIndexed { index, sector ->
                        val sectorAngle = index * sliceAngle
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .rotate(sectorAngle),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 18.dp)
                            ) {
                                Text(
                                    text = sector.rewardTag,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(sector.colorHex)
                                )
                                Text(
                                    text = "⌚",
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                // Center Hub
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFFFFD700), Color(0xFFFF8F00))))
                        .border(2.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "👑", fontSize = 20.sp)
                }

                // Top Arrow Pointer
                Text(
                    text = "▼",
                    color = Color(0xFFFF1744),
                    fontSize = 26.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-8).dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Result Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFFFFD700))
            ) {
                Text(
                    text = statusText,
                    color = when {
                        lastWinnings != null && lastWinnings!! >= lastRoundBet && lastWinnings!! > 0 -> NeonGreen
                        lastWinnings != null && lastWinnings!! > 0 -> GoldLight
                        lastWinnings != null -> NeonRed
                        else -> TextPrimary
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Controls
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "CHOOSE BET AMOUNT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                            val isSelected = selectedBet == bet
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isSpinning) { selectedBet = bet },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFFFFD700) else Color(0xFF0F172A),
                                border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0xFF334155))
                            ) {
                                Text(
                                    text = "₹${bet.toInt()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (isSpinning) return@Button
                            if (walletBalance < selectedBet) {
                                statusText = "❌ Insufficient balance! Please deposit to play."
                                onNavigateToWallet()
                                return@Button
                            }

                            scope.launch {
                                isSpinning = true
                                lastRoundBet = selectedBet
                                showResultPopup = false
                                statusText = "Rolex Wheel is spinning..."

                                val started = repository.playRollxSpin(selectedBet) { sector, win ->
                                    val targetIdx = sectors.indexOfFirst { it.id == sector.id }.coerceAtLeast(0)
                                    val currentMod = ((wheelAngle % 360f) + 360f) % 360f
                                    val desiredMod = (360f - (targetIdx * sliceAngle)) % 360f
                                    val delta = (desiredMod - currentMod + 360f) % 360f
                                    wheelAngle += (360f * 5f) + delta
                                    winningSector = sector
                                    lastWinnings = win
                                }

                                if (!started) {
                                    isSpinning = false
                                    statusText = "❌ Unable to place bet. Check wallet balance."
                                    return@launch
                                }

                                delay(2900)
                                isSpinning = false
                                val win = lastWinnings ?: 0.0
                                val sec = winningSector
                                statusText = when {
                                    win >= lastRoundBet && win > 0 ->
                                        "🎉 Congratulations! ${sec?.rewardTag} पर रुकी • आपने ₹${String.format("%.2f", win)} जीता!"
                                    win > 0 ->
                                        "⚠️ 0.5X Return: ₹${String.format("%.2f", win)} मिली (Loss ₹${String.format("%.2f", lastRoundBet - win)})"
                                    else ->
                                        "😔 Sorry! ${sec?.rewardTag ?: "0X"} पर रुकी • आपने ₹${lastRoundBet.toInt()} Loss किया!"
                                }
                                showResultPopup = true
                            }
                        },
                        enabled = !isSpinning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("rollx_spin_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isSpinning) "SPINNING ROLEX WHEEL..." else "SPIN ROLEX (₹${selectedBet.toInt()}) 👑",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.ROLLX_SPIN,
                repository = repository
            )
        }
    }

    if (showResultPopup && winningSector != null && lastWinnings != null) {
        GameResultPopupDialog(
            gameTitle = "Rolex Luxury Spin",
            betAmount = lastRoundBet,
            wonAmount = lastWinnings!!,
            detailText = "${winningSector!!.rewardTag} • ${winningSector!!.modelName}",
            onDismiss = { showResultPopup = false }
        )
    }
}
