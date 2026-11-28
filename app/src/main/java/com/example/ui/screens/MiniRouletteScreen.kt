package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

private val MINI_RED_NUMBERS = setOf(1, 3, 5, 8, 10, 12)

private enum class MiniOutsideBet(val label: String) {
    LOW("1-6"),
    EVEN("Even"),
    BLACK("Black"),
    RED("Red"),
    ODD("Odd"),
    HIGH("7-12")
}

@Composable
fun MiniRouletteScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    var selectedChip by remember { mutableStateOf(25.0) }
    var numBets by remember { mutableStateOf<Map<Int, Double>>(emptyMap()) }
    var outsideBets by remember { mutableStateOf<Map<MiniOutsideBet, Double>>(emptyMap()) }
    var lastNumBets by remember { mutableStateOf<Map<Int, Double>>(emptyMap()) }
    var lastOutBets by remember { mutableStateOf<Map<MiniOutsideBet, Double>>(emptyMap()) }

    var wheelAngle by remember { mutableStateOf(0f) }
    val animAngle by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(2200, easing = FastOutSlowInEasing),
        label = "mini_wheel"
    )
    var isSpinning by remember { mutableStateOf(false) }
    var landedNum by remember { mutableStateOf<Int?>(12) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val totalBet = numBets.values.sum() + outsideBets.values.sum()

    fun matchesOutside(bet: MiniOutsideBet, num: Int): Boolean {
        return when (bet) {
            MiniOutsideBet.LOW -> num in 1..6
            MiniOutsideBet.HIGH -> num in 7..12
            MiniOutsideBet.EVEN -> num % 2 == 0
            MiniOutsideBet.ODD -> num % 2 == 1
            MiniOutsideBet.RED -> num in MINI_RED_NUMBERS
            MiniOutsideBet.BLACK -> num !in MINI_RED_NUMBERS
        }
    }

    fun calculatePayout(num: Int): Double {
        var win = (numBets[num] ?: 0.0) * 11.4
        outsideBets.forEach { (bet, stake) ->
            if (matchesOutside(bet, num)) win += stake * 1.92
        }
        return win
    }

    fun pickOutcome(): Int {
        val forced = adminConfig.miniRouletteForcedNumber
        if (forced in 1..12) return forced
        return when (adminConfig.miniRouletteOutcomeMode) {
            "PLAYER_WIN" -> (1..12).maxByOrNull { calculatePayout(it) } ?: Random.nextInt(1, 13)
            "HOUSE_WIN" -> (1..12).filter { calculatePayout(it) <= 0.01 }.randomOrNull()
                ?: (1..12).minByOrNull { calculatePayout(it) } ?: 1
            else -> Random.nextInt(1, 13)
        }
    }

    fun spinWheel() {
        if (isSpinning) return
        if (totalBet <= 0.0) {
            resultIsWin = false
            resultMessage = "Tap numbers (1-12) or Outside bets to place your bet!"
            return
        }
        if (walletBalance < totalBet) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(totalBet, "Mini Roulette Bet")) return

        lastNumBets = numBets
        lastOutBets = outsideBets
        isSpinning = true
        resultMessage = null

        val targetNum = pickOutcome()
        wheelAngle += 1080f + (targetNum * 30f)

        coroutineScope.launch {
            delay(2250)
            landedNum = targetNum
            val payout = calculatePayout(targetNum)
            val rounded = String.format(Locale.US, "%.2f", payout).toDouble()
            if (rounded > 0.0) {
                repository.recordWin(rounded, "Mini Roulette #$targetNum")
                resultIsWin = true
                val colorName = if (targetNum in MINI_RED_NUMBERS) "RED" else "BLACK"
                resultMessage = "🎡 Landed #$targetNum ($colorName) — Won ₹${String.format(Locale.US, "%.2f", rounded)}!"
            } else {
                repository.recordLoss(totalBet, "Mini Roulette #$targetNum")
                resultIsWin = false
                resultMessage = "Landed #$targetNum — Try next spin!"
            }
            isSpinning = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "MINI ROULETTE",
                badge = "11.4X",
                subtitle = "12-Pocket Compact Emerald Table",
                accentColor = NeonGreen,
                walletBalance = walletBalance,
                backTestTag = "mini_roulette_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0E2F1A),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Green Casino Wheel
            Surface(
                color = Color(0xFF1A4B2C),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, Color(0xFF4CAF50)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val c = Offset(size.width / 2f, size.height / 2f)
                            rotate(animAngle, pivot = c) {
                                for (i in 1..12) {
                                    val color = if (i in MINI_RED_NUMBERS) Color(0xFFC62828) else Color(0xFF111111)
                                    drawArc(
                                        color = color,
                                        startAngle = (i - 1) * 30f - 90f,
                                        sweepAngle = 30f,
                                        useCenter = true
                                    )
                                }
                            }
                            drawCircle(color = Color(0xFFE0E0E0), radius = r * 0.42f, center = c)
                            drawCircle(color = GoldPrimary, radius = r, center = c, style = Stroke(4f))
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("💎", fontSize = 18.sp)
                            Text(
                                text = if (isSpinning) "..." else "${landedNum ?: 12}",
                                color = Color(0xFF0D47A1),
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Bet: ₹${String.format(Locale.US, "%.2f", totalBet)}  •  Min ₹25  Max ₹20,000",
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // 12-Number Felt Grid matching screenshot layout (Top: 2,4,6,8,10,12 / Mid: 1,3,5,7,9,11 / Bottom: Outside)
            Surface(
                color = Color(0xFF1B5E20),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, Color(0xFF81C784)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val topRow = listOf(2, 4, 6, 8, 10, 12)
                    val midRow = listOf(1, 3, 5, 7, 9, 11)

                    listOf(topRow, midRow).forEach { rowNums ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            rowNums.forEach { n ->
                                val stake = numBets[n] ?: 0.0
                                val bg = if (n in MINI_RED_NUMBERS) Color(0xFFC62828) else Color(0xFF121212)
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(if (stake > 0) 2.dp else 1.dp, if (stake > 0) GoldPrimary else Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable(enabled = !isSpinning) {
                                            numBets = numBets.toMutableMap().apply { this[n] = (this[n] ?: 0.0) + selectedChip }
                                        }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(n.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                        if (stake > 0) {
                                            Text("₹${stake.toInt()}", color = GoldPrimary, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MiniOutsideBet.values().forEach { bet ->
                            val stake = outsideBets[bet] ?: 0.0
                            val bg = when (bet) {
                                MiniOutsideBet.RED -> Color(0xFFC62828)
                                MiniOutsideBet.BLACK -> Color(0xFF121212)
                                else -> Color(0xFF2E7D32)
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(if (stake > 0) 2.dp else 1.dp, if (stake > 0) GoldPrimary else Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable(enabled = !isSpinning) {
                                        outsideBets = outsideBets.toMutableMap().apply { this[bet] = (this[bet] ?: 0.0) + selectedChip }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(bet.label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                    if (stake > 0) {
                                        Text("₹${stake.toInt()}", color = GoldPrimary, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clear / Rebet Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        numBets = emptyMap()
                        outsideBets = emptyMap()
                        resultMessage = null
                    },
                    enabled = !isSpinning,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text("✕ Clear", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        if (lastNumBets.isNotEmpty() || lastOutBets.isNotEmpty()) {
                            numBets = lastNumBets
                            outsideBets = lastOutBets
                        }
                    },
                    enabled = !isSpinning,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text("↻ Rebet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CasinoChipSelectorRow(
                        chips = listOf(10.0, 25.0, 50.0, 100.0, 500.0),
                        selectedChip = selectedChip,
                        enabled = !isSpinning,
                        onSelectChip = { selectedChip = it }
                    )

                    Button(
                        onClick = { spinWheel() },
                        enabled = !isSpinning,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43A047)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("mini_roulette_spin_btn")
                    ) {
                        Text(
                            text = if (isSpinning) "SPINNING..." else "SPIN MINI ROULETTE (₹${totalBet.toInt()}) 🎡",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.MINI_ROULETTE,
                repository = repository
            )
        }
    }
}
