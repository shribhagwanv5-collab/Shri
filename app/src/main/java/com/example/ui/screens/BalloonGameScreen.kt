package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Air
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun BalloonGameScreen(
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
    var isHoldingPump by remember { mutableStateOf(false) }
    var isGameActive by remember { mutableStateOf(false) }
    var isPopped by remember { mutableStateOf(false) }
    var currentMultiplier by remember { mutableStateOf(1.00) }
    var pumpRadius by remember { mutableStateOf(70f) }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }
    var statusText by remember { mutableStateOf("गुब्बारा फुलाने के लिए 'HOLD TO PUMP' बटन दबाकर रखें!") }

    var pumpJob by remember { mutableStateOf<Job?>(null) }

    fun cashOutBalloon() {
        if (!isGameActive || isPopped) return
        isGameActive = false
        pumpJob?.cancel()
        val win = String.format("%.2f", selectedBet * currentMultiplier).toDouble()
        lastWinnings = win
        repository.recordWin(win, "Balloon Game Cashout (${currentMultiplier}x)")
        CasinoSoundEffects.playCashout()
        statusText = "🎉 बधाई हो! गुब्बारे से ₹$win कैशआउट हुए (${currentMultiplier}x)!"
    }

    fun startPumping() {
        if (isPopped) {
            // Reset for next round
            isPopped = false
            currentMultiplier = 1.00
            pumpRadius = 70f
            lastWinnings = null
        }

        if (!isGameActive) {
            if (walletBalance < selectedBet) {
                statusText = "बैलेंस कम है! वॉलेट में पैसे जोड़ें।"
                onNavigateToWallet()
                return
            }

            val deducted = repository.deductBetAmount(selectedBet, "SmartSoft Balloon Bet ₹$selectedBet")
            if (!deducted) return

            isGameActive = true
            currentMultiplier = 1.00
            pumpRadius = 70f
            lastWinnings = null
            isPopped = false
        }

        isHoldingPump = true
        statusText = "🎈 गुब्बारा फूल रहा है! कैशआउट के लिए उंगली उठाएं!"

        val balloonMode = adminConfig.balloonOutcomeMode.ifBlank {
            if (adminConfig.balloonPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val popTarget = when (balloonMode) {
            "PLAYER_WIN" -> 25.00 // YES: Inflates high up to 25x safely
            "HOUSE_WIN" -> 1.10 // NO: Pops immediately at 1.1x!
            else -> Random.nextDouble(1.30, 4.50)
        }

        pumpJob?.cancel()
        pumpJob = scope.launch {
            while (isHoldingPump && isGameActive && !isPopped) {
                delay(120)
                val nextMult = String.format("%.2f", currentMultiplier + 0.08).toDouble()

                if (nextMult >= popTarget) {
                    // Exploded!
                    isPopped = true
                    isGameActive = false
                    isHoldingPump = false
                    pumpRadius = 30f
                    CasinoSoundEffects.playPop()
                    repository.recordLoss(selectedBet, "Balloon Popped at ${nextMult}x")
                    statusText = "💥 POP! गुब्बारा फूट गया (${nextMult}x)! दांव ₹${selectedBet.toInt()} का नुकसान।"
                    break
                } else {
                    currentMultiplier = nextMult
                    pumpRadius = (70f + (nextMult.toFloat() - 1f) * 60f).coerceAtMost(220f)
                    CasinoSoundEffects.playPump()
                }
            }
        }
    }

    fun stopPumping() {
        if (!isHoldingPump) return
        isHoldingPump = false
        pumpJob?.cancel()

        if (isGameActive && !isPopped && currentMultiplier > 1.00) {
            cashOutBalloon()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Luxury Top Bar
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
                    GameLogoBadge(type = GameLogoType.BALLOON_GAME, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "BALLOON POP",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color(0xFFFFD54F),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = Color(0xFFFFD54F).copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    "SMARTSOFT",
                                    color = Color(0xFFFFD54F),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text("Hold To Pump • Real Physics", color = TextSecondary, fontSize = 11.sp, maxLines = 1)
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
                color = if (isPopped) Color(0xFF330B12) else if (lastWinnings != null) Color(0xFF0A291A) else Color(0xFF1E293B),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (isPopped) NeonRed else if (lastWinnings != null) NeonGreen else Color(0xFF334155))
            ) {
                Text(
                    text = statusText,
                    color = if (isPopped) NeonRed else if (lastWinnings != null) NeonGreen else TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Realistic Interactive Canvas Balloon Arena
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF090E17))
                    .border(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF9100))), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f - 30f
                    val currentRadius = pumpRadius.coerceIn(90f, 260f)

                    if (!isPopped) {
                        // 1. Balloon String (लहराता धागा)
                        val stringStartY = centerY + currentRadius
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(centerX, stringStartY),
                            end = Offset(centerX - 10f, stringStartY + 40f),
                            strokeWidth = 3f
                        )
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(centerX - 10f, stringStartY + 40f),
                            end = Offset(centerX + 8f, stringStartY + 80f),
                            strokeWidth = 3f
                        )
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(centerX + 8f, stringStartY + 80f),
                            end = Offset(centerX, stringStartY + 120f),
                            strokeWidth = 3f
                        )

                        // 2. Air Pump Hose to machine
                        drawLine(
                            color = Color(0xFFFF9100),
                            start = Offset(centerX, size.height),
                            end = Offset(centerX, stringStartY + 120f),
                            strokeWidth = 8f
                        )

                        // 3. Balloon Tie Knot (गुब्बारे की गाँठ)
                        drawCircle(
                            color = Color(0xFFB71C1C),
                            radius = 14f,
                            center = Offset(centerX, stringStartY + 4f)
                        )

                        // 4. Outer Soft Glow Halo
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x55FF5252), Color.Transparent),
                                center = Offset(centerX, centerY),
                                radius = currentRadius * 1.35f
                            ),
                            radius = currentRadius * 1.35f,
                            center = Offset(centerX, centerY)
                        )

                        // 5. 3D Shiny Metallic Red/Gold Balloon Body
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF8A80), // Specular light hit
                                    Color(0xFFFF1744), // Vibrant red
                                    Color(0xFFD50000), // Deep ruby
                                    Color(0xFF880E4F)  // Shadow gradient
                                ),
                                center = Offset(centerX - currentRadius * 0.35f, centerY - currentRadius * 0.35f),
                                radius = currentRadius * 1.25f
                            ),
                            radius = currentRadius,
                            center = Offset(centerX, centerY)
                        )

                        // 6. Luxury Gold Border Ring
                        drawCircle(
                            color = Color(0xFFFFD700).copy(alpha = 0.6f),
                            radius = currentRadius,
                            center = Offset(centerX, centerY),
                            style = Stroke(width = 3f)
                        )

                        // 7. Realistic Glossy Reflection (कांच जैसी चमक)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.05f)),
                                center = Offset(centerX - currentRadius * 0.42f, centerY - currentRadius * 0.42f),
                                radius = currentRadius * 0.35f
                            ),
                            radius = currentRadius * 0.28f,
                            center = Offset(centerX - currentRadius * 0.42f, centerY - currentRadius * 0.42f)
                        )
                    } else {
                        // Dynamic Explosion Blast Confetti
                        for (i in 0 until 18) {
                            val angle = (i * 20) * Math.PI / 180
                            val dist = 130f
                            val px = (centerX + Math.cos(angle) * dist).toFloat()
                            val py = (centerY + Math.sin(angle) * dist).toFloat()
                            drawCircle(
                                color = if (i % 2 == 0) Color(0xFFFF1744) else Color(0xFFFFD700),
                                radius = 12f,
                                center = Offset(px, py)
                            )
                        }
                    }
                }

                // Multiplier in Center of Balloon
                if (!isPopped) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${String.format("%.2f", currentMultiplier)}x",
                            color = Color.White,
                            fontSize = (26 + (pumpRadius / 15f)).sp,
                            fontWeight = FontWeight.Black
                        )
                        if (isGameActive) {
                            Text(
                                text = "₹${String.format("%.2f", selectedBet * currentMultiplier)}",
                                color = GoldPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    Text(
                        text = "💥 POPPED!",
                        color = NeonRed,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // HUGE TACTILE "HOLD TO PUMP" BUTTON
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isHoldingPump) Brush.horizontalGradient(listOf(NeonGreen, Color(0xFF00E676)))
                        else Brush.horizontalGradient(listOf(Color(0xFFFF9100), Color(0xFFFFD54F)))
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                startPumping()
                                tryAwaitRelease()
                                stopPumping()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Air,
                        contentDescription = null,
                        tint = DarkBackground,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHoldingPump) "RELEASING CASHOUT 💰..." else "HOLD TO PUMP AIR (दबाकर रखें) 🎈",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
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
