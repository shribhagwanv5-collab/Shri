package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlin.random.Random

data class RoadCar(
    val lane: Int,
    var x: Float, // 0.0 to 1.0 normalized
    val speed: Float,
    val emoji: String
)

@Composable
fun ChickenRoadScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var isGameActive by remember { mutableStateOf(false) }
    var currentLane by remember { mutableStateOf(0) } // 0 = Safe Grass Bottom, 1..5 = Highway Lanes, 6 = Finish Golden Lawn
    var isCrashed by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("सड़क पार करें! कारों से बचें और कभी भी कैशआउट करें!") }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }

    val laneMultipliers = listOf(1.30, 1.80, 2.50, 4.20, 10.00)
    val currentMultiplier = if (currentLane in 1..5) laneMultipliers[currentLane - 1] else if (currentLane >= 6) 10.00 else 1.00
    val currentPotentialWin = String.format("%.2f", selectedBet * currentMultiplier).toDouble()

    // 5 lanes of live moving traffic
    var cars by remember {
        mutableStateOf(
            listOf(
                RoadCar(1, 0.10f, 0.016f, "🚗"),
                RoadCar(1, 0.65f, 0.016f, "🚕"),
                RoadCar(2, 0.85f, -0.020f, "🏎️"),
                RoadCar(2, 0.30f, -0.020f, "🚙"),
                RoadCar(3, 0.20f, 0.013f, "🚛"),
                RoadCar(3, 0.75f, 0.013f, "🚚"),
                RoadCar(4, 0.90f, -0.022f, "🏎️"),
                RoadCar(4, 0.40f, -0.022f, "🚓"),
                RoadCar(5, 0.15f, 0.018f, "🛺"),
                RoadCar(5, 0.60f, 0.018f, "🚗")
            )
        )
    }

    // Traffic continuous physics loop (60 FPS)
    LaunchedEffect(Unit) {
        while (true) {
            delay(33)
            cars = cars.map { c ->
                var nx = c.x + c.speed
                if (nx > 1.25f) nx = -0.25f
                if (nx < -0.25f) nx = 1.25f
                c.copy(x = nx)
            }
        }
    }

    fun startChickenGame() {
        if (walletBalance < selectedBet) {
            statusText = "बैलेंस कम है! वॉलेट में पैसे जोड़ें।"
            onNavigateToWallet()
            return
        }

        val deducted = repository.deductBetAmount(selectedBet, "Chicken Road Bet ₹$selectedBet")
        if (!deducted) return

        isGameActive = true
        isCrashed = false
        currentLane = 0
        lastWinnings = null
        statusText = "🐔 मुर्गा सुरक्षित फुटपाथ पर है! 'HOP FORWARD' दबाकर सड़क पार करें!"
        CasinoSoundEffects.playClick()
    }

    fun hopForward() {
        if (!isGameActive || isCrashed) return

        val nextLane = currentLane + 1
        if (nextLane > 5) {
            // Already crossed lane 5 into finish golden lawn!
            currentLane = 6
            isGameActive = false
            val win = String.format("%.2f", selectedBet * 10.00).toDouble()
            lastWinnings = win
            repository.recordWin(win, "Chicken Road 10X Complete Crossing!")
            CasinoSoundEffects.playBigWin()
            statusText = "🏆 10X जैकपॉट! मुर्गे ने पूरी सड़क पार कर ली! ₹$win जीते!"
            return
        }

        val chickenMode = adminConfig.chickenRoadOutcomeMode.ifBlank {
            if (adminConfig.chickenRoadPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val safeLaneLimit = when (chickenMode) {
            "PLAYER_WIN" -> 5
            "HOUSE_WIN" -> adminConfig.chickenSafeLanes.coerceIn(1, 5)
            else -> 5
        }

        // PLAYER_WIN (YES): 100% safe | HOUSE_WIN (NO): early car hit | FAIR: balanced lane crash
        val shouldCrash = when (chickenMode) {
            "PLAYER_WIN" -> false
            "HOUSE_WIN" -> nextLane > safeLaneLimit || (nextLane >= 1 && Random.nextFloat() < 0.85f)
            else -> Random.nextFloat() < 0.28f
        }

        if (shouldCrash) {
            isCrashed = true
            isGameActive = false
            currentLane = nextLane
            CasinoSoundEffects.playBomb()
            repository.recordLoss(selectedBet, "Chicken Hit by Car at Lane $nextLane")
            statusText = "💥 SPLAT! मुर्गा कार से टकरा गया! दांव ₹${selectedBet.toInt()} का नुकसान।"
        } else {
            currentLane = nextLane
            val mult = laneMultipliers[nextLane - 1]
            CasinoSoundEffects.playGem()

            if (nextLane == 5) {
                statusText = "🌟 लेन 5 पार! 10.0x जैकपॉट! तुरंत कैशआउट करें या फिनिश लाइन जाएं!"
            } else {
                statusText = "✅ लेन $nextLane पार! (${mult}x) तुरंत कैशआउट करें या आगे कूदें!"
            }
        }
    }

    fun cashOutChicken() {
        if (!isGameActive || currentLane == 0) return
        isGameActive = false
        CasinoSoundEffects.playCashout()
        val win = currentPotentialWin
        lastWinnings = win
        repository.recordWin(win, "Chicken Road Cashout at Lane $currentLane (${currentMultiplier}x)")
        statusText = "💰 कैशआउट सफल! ₹$win विनिंग वॉलेट में जमा हुए!"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Bar - FIXED NO SQUASHING
        Surface(color = Color(0xFF0F172A), shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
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

                Spacer(modifier = Modifier.width(8.dp))
                GameLogoBadge(type = GameLogoType.CHICKEN_ROAD, size = 38.dp)
                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CHICKEN ROAD",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = Color(0xFFFF9100),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(color = Color(0xFFFF9100).copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text("10X ROAD", color = Color(0xFFFF9100), fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                    Text("सड़क पार करो और कैशआउट करो", color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Wallet Balance Chip
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier.clickable { onNavigateToWallet() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(text = "🪙", fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "₹${String.format("%.2f", walletBalance)}",
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            fontSize = 13.sp,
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
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Status Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isCrashed) Color(0xFF330B12) else if (lastWinnings != null) Color(0xFF0A291A) else Color(0xFF1E293B),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isCrashed) NeonRed else if (lastWinnings != null) NeonGreen else Color(0xFF334155))
            ) {
                Text(
                    text = statusText,
                    color = if (isCrashed) NeonRed else if (lastWinnings != null) NeonGreen else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // REAL GRAPHICAL HIGHWAY ARENA (मुर्गा सड़क पार करते हुए दिखता है)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0F172A))
                    .border(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFF9100), GoldPrimary)), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // TOP: FINISH LAWN (10.0X GOLDEN JACKPOT ZONE)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(
                                Brush.horizontalGradient(
                                    if (currentLane >= 5) listOf(Color(0xFF052E16), Color(0xFF14532D))
                                    else listOf(Color(0xFF1B2E1E), Color(0xFF0E1A10))
                                )
                            )
                            .border(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🏁", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("FINISH LAWN (10.0X JACKPOT)", color = GoldPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                            if (currentLane >= 5) {
                                Text(if (isCrashed) "💥" else "🐔👑", fontSize = 28.sp)
                            }
                        }
                    }

                    // 5 HIGHWAY ROAD LANES (LANE 5 TO LANE 1)
                    val lanes = listOf(5, 4, 3, 2, 1)
                    lanes.forEach { laneNum ->
                        val mult = laneMultipliers[laneNum - 1]
                        val isChickenOnThisLane = currentLane == laneNum
                        val isLaneCrossed = currentLane > laneNum

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(
                                    when {
                                        isChickenOnThisLane && isCrashed -> Color(0xFF450A0A)
                                        isChickenOnThisLane -> Color(0xFF1E293B)
                                        isLaneCrossed -> Color(0xFF064E3B).copy(alpha = 0.35f)
                                        else -> Color(0xFF111827)
                                    }
                                )
                                .border(0.5.dp, Color(0xFF374151)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Road Lane Dashed Markings
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val dashW = 26f
                                val spaceW = 18f
                                var curX = 0f
                                while (curX < size.width) {
                                    drawLine(
                                        color = Color(0xFFFBBF24).copy(alpha = 0.35f),
                                        start = Offset(curX, size.height),
                                        end = Offset(curX + dashW, size.height),
                                        strokeWidth = 2f
                                    )
                                    curX += dashW + spaceW
                                }
                            }

                            // Multiplier Tag on Left
                            Surface(
                                color = if (isLaneCrossed) NeonGreen else Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                            ) {
                                Text(
                                    text = "L$laneNum: ${mult}X",
                                    color = if (isLaneCrossed) DarkBackground else if (isChickenOnThisLane) GoldPrimary else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }

                            // Moving Traffic Cars
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val w = maxWidth
                                val laneCars = cars.filter { it.lane == laneNum }
                                laneCars.forEach { car ->
                                    val xOffset = w * car.x
                                    Box(
                                        modifier = Modifier
                                            .offset(x = xOffset)
                                            .align(Alignment.CenterStart)
                                    ) {
                                        Text(text = car.emoji, fontSize = 24.sp)
                                    }
                                }
                            }

                            // CHICKEN IN THIS LANE (मुर्गा यहाँ दिखता है)
                            if (isChickenOnThisLane) {
                                Box(
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Text(
                                        text = if (isCrashed) "💥" else "🐔",
                                        fontSize = 32.sp
                                    )
                                }
                            }
                        }
                    }

                    // BOTTOM: SAFE START SIDEWALK (LANE 0)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF1E293B))
                            .border(1.dp, Color(0xFF475569)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("START ZONE (शुरुआती फुटपाथ)", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (currentLane == 0) {
                                Text("🐔", fontSize = 28.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // PRIMARY ACTION BUTTONS (HOP & CASHOUT)
            if (isGameActive && currentLane in 1..4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // HOP FORWARD
                    Button(
                        onClick = { hopForward() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.KeyboardDoubleArrowUp, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "HOP LANE ${currentLane + 1} 🐔",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                    }

                    // CASHOUT
                    Button(
                        onClick = { cashOutChicken() },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = "CASHOUT ₹$currentPotentialWin 💰",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            } else if (isGameActive && currentLane == 0) {
                // First hop from sidewalk
                Button(
                    onClick = { hopForward() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.KeyboardDoubleArrowUp, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HOP INTO LANE 1 (1.30X) 🐔",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            } else {
                // START GAME BUTTON
                Button(
                    onClick = { startChickenGame() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "START CHICKEN RUN (दांव ₹${selectedBet.toInt()}) 🐔",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                            .clickable(enabled = !isGameActive) {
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
