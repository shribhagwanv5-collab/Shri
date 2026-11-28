package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun MineIslandScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    val multipliers = remember { listOf(1.1, 1.2, 1.5, 2.0, 3.0, 5.0, 10.0, 20.0, 50.0, 100.0) }
    val stepLabels = remember { listOf("1.1x", "1.2x", "1.5x", "2x", "3x", "5x", "10x", "20x", "50x", "100x") }

    var selectedBet by remember { mutableStateOf(10.0) }
    var isGameActive by remember { mutableStateOf(false) }
    var currentStep by remember { mutableStateOf(0) } // 0 = shore, 1..10 = stone index
    var sunkStep by remember { mutableStateOf<Int?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "ocean_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )
    val hopBounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "kangaroo_bob"
    )

    val currentMultiplier = if (currentStep in 1..10) multipliers[currentStep - 1] else 1.0
    val currentCashoutValue = (selectedBet * currentMultiplier).let {
        String.format(Locale.US, "%.2f", it).toDouble()
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "MINE ISLAND",
                badge = "100X",
                subtitle = "SmartSoft Tropical Kangaroo Hop",
                accentColor = Color(0xFF00E5FF),
                walletBalance = walletBalance,
                backTestTag = "mine_island_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tropical Beach & Ocean Canvas
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFF00E5FF), GoldPrimary))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Sky
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF29B6F6), Color(0xFF81D4FA), Color(0xFFB3E5FC))
                            ),
                            size = Size(w, h * 0.34f)
                        )

                        // Distant silhouettes
                        val mountainPath = Path().apply {
                            moveTo(0f, h * 0.34f)
                            lineTo(w * 0.18f, h * 0.21f)
                            lineTo(w * 0.32f, h * 0.28f)
                            lineTo(w * 0.50f, h * 0.17f)
                            lineTo(w * 0.72f, h * 0.30f)
                            lineTo(w, h * 0.26f)
                            lineTo(w, h * 0.34f)
                            close()
                        }
                        drawPath(mountainPath, Color(0xFF4FC3F7).copy(alpha = 0.55f))

                        // Tropical Turquoise Ocean
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF00ACC1), Color(0xFF0097A7), Color(0xFF00838F))
                            ),
                            topLeft = Offset(0f, h * 0.34f),
                            size = Size(w, h * 0.48f)
                        )

                        // Animated waves
                        for (row in 0..3) {
                            val wy = h * (0.42f + row * 0.09f)
                            val waveOffset = sin(wavePhase + row * 1.1f) * 14f
                            drawLine(
                                color = Color.White.copy(alpha = 0.28f),
                                start = Offset(w * 0.1f + waveOffset, wy),
                                end = Offset(w * 0.42f + waveOffset, wy),
                                strokeWidth = 4f
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.22f),
                                start = Offset(w * 0.58f - waveOffset, wy + 12f),
                                end = Offset(w * 0.88f - waveOffset, wy + 12f),
                                strokeWidth = 3f
                            )
                        }

                        // Golden Sandy Shore
                        val shorePath = Path().apply {
                            moveTo(0f, h * 0.80f)
                            quadraticTo(w * 0.5f, h * 0.73f, w, h * 0.82f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(shorePath, Color(0xFFF6D58E))
                        // Surf foam
                        drawLine(
                            color = Color.White.copy(alpha = 0.85f),
                            start = Offset(0f, h * 0.80f),
                            end = Offset(w, h * 0.82f),
                            strokeWidth = 6f
                        )

                        // Floating TNT Barrels in ocean
                        val barrelPositions = listOf(
                            Offset(w * 0.18f, h * 0.52f),
                            Offset(w * 0.52f, h * 0.50f),
                            Offset(w * 0.30f, h * 0.65f)
                        )
                        barrelPositions.forEachIndexed { idx, pos ->
                            val bob = sin(wavePhase + idx) * 4f
                            drawRoundRect(
                                color = Color(0xFF795548),
                                topLeft = Offset(pos.x - 16f, pos.y - 14f + bob),
                                size = Size(32f, 28f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                            )
                            drawRect(
                                color = Color(0xFFD50000),
                                topLeft = Offset(pos.x - 14f, pos.y - 4f + bob),
                                size = Size(28f, 8f)
                            )
                        }

                        // Surfboard on left shore
                        drawOval(
                            color = Color(0xFFFFD54F),
                            topLeft = Offset(w * 0.06f, h * 0.54f),
                            size = Size(28f, 92f)
                        )
                    }

                    // Top Online & Brand Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "● Online: 245",
                                color = Color(0xFF69F0AE),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF01579B).copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD54F))
                        ) {
                            Text(
                                text = "🏝️ Mine Island",
                                color = Color(0xFFFFEB3B),
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // 10 Stepping Stones Curved Path from Bottom Center to Top Left-Center (matches screenshot!)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 42.dp, bottom = 14.dp, start = 16.dp, end = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (idx in 9 downTo 0) {
                            val stoneNum = idx + 1
                            val isHere = currentStep == stoneNum && sunkStep == null
                            val isSunkHere = sunkStep == stoneNum
                            val isPassed = currentStep > stoneNum && sunkStep == null
                            val horizBias = when (stoneNum) {
                                10 -> 0.25f
                                9 -> 0.34f
                                8 -> 0.44f
                                7 -> 0.53f
                                6 -> 0.62f
                                5 -> 0.70f
                                4 -> 0.72f
                                3 -> 0.66f
                                2 -> 0.58f
                                else -> 0.50f
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Spacer(modifier = Modifier.weight(horizBias.coerceAtLeast(0.05f)))
                                Surface(
                                    color = when {
                                        isSunkHere -> Color(0xFFD50000)
                                        isHere -> Color(0xFF00E676)
                                        isPassed -> Color(0xFF00B0FF)
                                        else -> Color(0xFFE0B472)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (isHere || isSunkHere) 2.dp else 1.2.dp,
                                        color = if (isHere || isSunkHere) Color.White else Color(0xFF8D6E63)
                                    ),
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                    ) {
                                        if (isHere) {
                                            Text(
                                                text = "🦘",
                                                fontSize = 13.sp,
                                                modifier = Modifier.offset(y = (-hopBounce * 3).dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        } else if (isSunkHere) {
                                            Text(text = "💥", fontSize = 12.sp)
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = stepLabels[idx],
                                            color = if (isSunkHere) Color.White else Color(0xFF1A1A1A),
                                            fontWeight = FontWeight.Black,
                                            fontSize = if (stoneNum <= 3) 12.sp else 10.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.weight((1f - horizBias).coerceAtLeast(0.05f)))
                            }
                        }
                    }

                    // Shore Kangaroo when waiting at step 0
                    if (currentStep == 0 && sunkStep == null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 74.dp, bottom = 10.dp)
                        ) {
                            Text(
                                text = "🦘",
                                fontSize = 34.sp,
                                modifier = Modifier.offset(y = (-hopBounce * 4).dp)
                            )
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            // Play Controls (SmartSoft Glossy Blue Style)
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isGameActive && sunkStep == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Step: $currentStep / 10",
                                color = TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Cashout: ₹$currentCashoutValue (${currentMultiplier}x)",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val nextStep = currentStep + 1
                                    if (nextStep <= 10) {
                                        val islandMode = adminConfig.mineIslandOutcomeMode.ifBlank {
                                            if (adminConfig.mineIslandPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
                                        }
                                        val willSurvive = when (islandMode) {
                                            "PLAYER_WIN" -> true
                                            "HOUSE_WIN" -> if (nextStep == 1) false else nextStep <= adminConfig.mineIslandSafeIslands
                                            else -> Random.nextDouble() > 0.30
                                        }
                                        if (willSurvive) {
                                            currentStep = nextStep
                                            if (nextStep == 10) {
                                                val won = repository.playMineIslandCashout(selectedBet, 10, 100.0) ?: (selectedBet * 100.0)
                                                isGameActive = false
                                                resultIsWin = true
                                                resultMessage = "🎉 100X ISLAND SUMMIT! Won ₹${String.format(Locale.US, "%.2f", won)}!"
                                            } else {
                                                resultIsWin = true
                                                resultMessage = "🦘 Safe hop to ${stepLabels[nextStep - 1]}! Tap HOP NEXT or CASH OUT."
                                            }
                                        } else {
                                            sunkStep = nextStep
                                            isGameActive = false
                                            repository.recordLoss(selectedBet, "Mine Island TNT on ${stepLabels[nextStep - 1]}")
                                            resultIsWin = false
                                            resultMessage = "💥 TNT Splash at ${stepLabels[nextStep - 1]}! Lost ₹${selectedBet.toInt()}"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("mine_island_hop_btn")
                            ) {
                                val nextLabel = stepLabels.getOrNull(currentStep) ?: "100x"
                                Text("HOP → $nextLabel 🦘", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    if (currentStep > 0) {
                                        val won = repository.playMineIslandCashout(selectedBet, currentStep, currentMultiplier) ?: currentCashoutValue
                                        isGameActive = false
                                        resultIsWin = true
                                        resultMessage = "💰 Cashed Out ₹${String.format(Locale.US, "%.2f", won)} @ ${currentMultiplier}x!"
                                    }
                                },
                                enabled = currentStep > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("mine_island_cashout_btn")
                            ) {
                                Text("CASH OUT ₹${currentCashoutValue.toInt()}", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    } else {
                        // Bet Adjustment Bar matching SmartSoft +/- pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color(0xFF2196F3),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedBet = (selectedBet - 10.0).coerceAtLeast(10.0) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("−", color = Color(0xFFFFEB3B), fontWeight = FontWeight.Black, fontSize = 22.sp)
                                }
                            }

                            Surface(
                                color = Color(0xFF141C2E),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.2f INR", selectedBet),
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                    Text("BET AMOUNT", color = TextSecondary, fontSize = 9.sp)
                                }
                            }

                            Surface(
                                color = Color(0xFF2196F3),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedBet = (selectedBet + 10.0).coerceAtMost(20000.0) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("+", color = Color(0xFF69F0AE), fontWeight = FontWeight.Black, fontSize = 22.sp)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10.0, 25.0, 50.0, 100.0, 500.0).forEach { chip ->
                                val sel = selectedBet == chip
                                Surface(
                                    color = if (sel) Color(0xFF00B0FF) else Color(0xFF161E31),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedBet = chip }
                                ) {
                                    Text(
                                        text = "₹${chip.toInt()}",
                                        color = if (sel) Color.White else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (walletBalance < selectedBet) {
                                    resultIsWin = false
                                    resultMessage = "❌ Insufficient balance! Please deposit to play."
                                    onNavigateToWallet()
                                    return@Button
                                }
                                if (repository.deductBetAmount(selectedBet, "Mine Island Hop Bet")) {
                                    isGameActive = true
                                    currentStep = 0
                                    sunkStep = null
                                    resultIsWin = true
                                    resultMessage = "🏝️ Kangaroo is ready on shore! Tap HOP → 1.1x"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2)),
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(2.dp, Color(0xFF81D4FA)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("mine_island_start_btn")
                        ) {
                            Text(
                                text = "PLAY  (₹${selectedBet.toInt()})",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.MINE_ISLAND,
                repository = repository
            )
        }
    }
}
