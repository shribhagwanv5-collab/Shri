package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlightTakeoff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.EagleGameState
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun GoldenEagleScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var targetMultiplier by remember { mutableStateOf(2.00) }
    var gameState by remember { mutableStateOf(EagleGameState.WAITING) }
    var currentMultiplier by remember { mutableStateOf(1.00) }
    var statusText by remember { mutableStateOf("ईगल उड़ान भरेगा! कभी भी CASHOUT बटन दबाकर पैसा निकालें!") }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }
    var flightProgress by remember { mutableStateOf(0f) } // 0f to 1f

    val currentPotentialWin = String.format("%.2f", selectedBet * currentMultiplier).toDouble()

    fun manualCashout() {
        if (gameState != EagleGameState.FLYING) return
        gameState = EagleGameState.CASHED_OUT
        val win = currentPotentialWin
        lastWinnings = win
        repository.recordWin(win, "Golden Eagle Manual Cashout (${currentMultiplier}x)")
        CasinoSoundEffects.playCashout()
        statusText = "💰 कैशआउट सफल! ₹$win विनिंग वॉलेट में जमा हुए (${currentMultiplier}x)!"
    }

    fun startFlight() {
        if (gameState == EagleGameState.FLYING) return
        if (walletBalance < selectedBet) {
            statusText = "बैलेंस कम है! वॉलेट में पैसे जमा करें।"
            onNavigateToWallet()
            return
        }

        val deducted = repository.deductBetAmount(selectedBet, "Golden Eagle Soar Bet ₹$selectedBet")
        if (!deducted) return

        gameState = EagleGameState.FLYING
        currentMultiplier = 1.00
        flightProgress = 0f
        lastWinnings = null
        statusText = "🦅 ईगल आसमान में उड़ रहा है! जब चाहें CASHOUT दबाएं!"
        CasinoSoundEffects.playClick()

        val peak = when (adminConfig.eagleRigMode) {
            "HIGH_FLY" -> Random.nextDouble(5.0, 15.0)
            "EARLY_CRASH" -> Random.nextDouble(1.10, 1.30)
            else -> adminConfig.eagleCrashTarget.takeIf { it > 1.0 } ?: Random.nextDouble(1.20, 6.0)
        }
        val peakFormatted = String.format("%.2f", peak).toDouble()

        scope.launch {
            var cur = 1.00
            while (cur < peakFormatted && gameState == EagleGameState.FLYING) {
                delay(60)
                cur += 0.04
                currentMultiplier = String.format("%.2f", cur).toDouble()
                flightProgress = ((cur - 1.0) / (peakFormatted - 1.0)).toFloat().coerceIn(0f, 1f)
                CasinoSoundEffects.playPump()

                // Auto target reached
                if (cur >= targetMultiplier) {
                    gameState = EagleGameState.CASHED_OUT
                    val win = String.format("%.2f", selectedBet * targetMultiplier).toDouble()
                    lastWinnings = win
                    repository.recordWin(win, "Golden Eagle Auto Target (${targetMultiplier}x)")
                    CasinoSoundEffects.playBigWin()
                    statusText = "🎉 ऑटो टारगेट पूरा हुआ! ₹$win विनिंग वॉलेट में जमा हुए!"
                    break
                }
            }

            if (gameState == EagleGameState.FLYING) {
                gameState = EagleGameState.DIVED
                CasinoSoundEffects.playBomb()
                repository.recordLoss(selectedBet, "Golden Eagle Dived at ${peakFormatted}x")
                statusText = "💥 ईगल ${peakFormatted}x पर नीचे गिर गया! दांव ₹${selectedBet.toInt()} का नुकसान।"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Bar
        Surface(color = Color(0xFF0F172A), shadowElevation = 6.dp) {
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    GameLogoBadge(type = GameLogoType.EAGLE_GAME, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "GOLDEN EAGLE",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color(0xFFFFD700),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = Color(0xFFFFD700).copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    "SKY CRASH",
                                    color = Color(0xFFFFD700),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text("Soar Multiplier • Live Cashout", color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                }

                // Balance Chip
                Surface(
                    color = Color(0xFF1E293B),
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
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = when (gameState) {
                    EagleGameState.DIVED -> Color(0xFF330B12)
                    EagleGameState.CASHED_OUT -> Color(0xFF0A291A)
                    else -> Color(0xFF1E293B)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    when (gameState) {
                        EagleGameState.DIVED -> NeonRed
                        EagleGameState.CASHED_OUT -> NeonGreen
                        else -> Color(0xFF334155)
                    }
                )
            ) {
                Text(
                    text = statusText,
                    color = when (gameState) {
                        EagleGameState.DIVED -> NeonRed
                        EagleGameState.CASHED_OUT -> NeonGreen
                        else -> TextPrimary
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Realistic Canvas Sky Arena
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF060D1A))
                    .border(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFFD700), Color(0xFFFF9100))), RoundedCornerShape(20.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Grid altitude lines
                    for (i in 1..4) {
                        val yLine = h * (i / 5f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(0f, yLine),
                            end = Offset(w, yLine),
                            strokeWidth = 1f
                        )
                    }

                    // Flight Path Trajectory Curve
                    val endX = w * (0.15f + flightProgress * 0.7f)
                    val endY = h * (0.85f - flightProgress * 0.65f)

                    val path = Path().apply {
                        moveTo(w * 0.15f, h * 0.85f)
                        quadraticTo(
                            w * 0.45f,
                            h * 0.85f,
                            endX,
                            endY
                        )
                    }

                    // Gold flight path stroke
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(Color(0xFFFF9100), Color(0xFFFFD700))),
                        style = Stroke(width = 6f)
                    )
                }

                // Eagle Position
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val w = maxWidth
                    val h = maxHeight
                    val posX = w * (0.15f + flightProgress * 0.7f) - 25.dp
                    val posY = h * (0.85f - flightProgress * 0.65f) - 25.dp

                    Box(
                        modifier = Modifier.offset(x = posX, y = posY)
                    ) {
                        Text(
                            text = if (gameState == EagleGameState.DIVED) "💥" else "🦅",
                            fontSize = 42.sp
                        )
                    }
                }

                // Big Centered Multiplier
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${String.format("%.2f", currentMultiplier)}x",
                        color = when (gameState) {
                            EagleGameState.DIVED -> NeonRed
                            EagleGameState.CASHED_OUT -> NeonGreen
                            else -> Color(0xFFFFD700)
                        },
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Black
                    )
                    if (gameState == EagleGameState.FLYING) {
                        Text(
                            text = "Next Cashout: ₹$currentPotentialWin",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // BIG ACTION BUTTON
            if (gameState == EagleGameState.FLYING) {
                Button(
                    onClick = { manualCashout() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = "CASHOUT ₹$currentPotentialWin (${currentMultiplier}x) 💰",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                }
            } else {
                Button(
                    onClick = { startFlight() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(Icons.Default.FlightTakeoff, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "START FLIGHT (दांव ₹${selectedBet.toInt()}) 🦅",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bet Selector Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                    Surface(
                        color = if (selectedBet == bet) GoldPrimary else Color(0xFF1E293B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selectedBet == bet) GoldPrimary else Color(0xFF334155)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = gameState != EagleGameState.FLYING) {
                                selectedBet = bet
                                CasinoSoundEffects.playClick()
                            }
                    ) {
                        Text(
                            text = "₹${bet.toInt()}",
                            color = if (selectedBet == bet) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
