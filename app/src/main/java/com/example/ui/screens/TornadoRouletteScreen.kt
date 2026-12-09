package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

private val TORNADO_RED_NUMBERS = setOf(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)

private enum class TornadoOutsideBet(val label: String, val multiplier: Double) {
    DOZEN_1("1st 12", 3.0),
    DOZEN_2("2nd 12", 3.0),
    DOZEN_3("3rd 12", 3.0),
    LOW("1 - 18", 2.0),
    EVEN("EVEN", 2.0),
    RED("RED", 2.0),
    BLACK("BLACK", 2.0),
    ODD("ODD", 2.0),
    HIGH("19 - 36", 2.0)
}

@Composable
fun TornadoRouletteScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    var selectedChip by remember { mutableStateOf(20.0) }
    var numberBets by remember { mutableStateOf<Map<Int, Double>>(emptyMap()) }
    var outsideBets by remember { mutableStateOf<Map<TornadoOutsideBet, Double>>(emptyMap()) }

    var tornadoCards by remember {
        mutableStateOf(mapOf(17 to 50, 29 to 100, 7 to 200))
    }
    var recentHistory by remember {
        mutableStateOf(listOf(22, 11, 23, 30, 20, 16, 29, 19, 24, 30, 5, 6, 28))
    }

    var isSpinning by remember { mutableStateOf(false) }
    var wheelAngle by remember { mutableStateOf(0f) }
    val animatedWheelAngle by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(2600, easing = FastOutSlowInEasing),
        label = "tornado_wheel"
    )
    BackHandler { onBack() }

    var isPracticeMode by remember { mutableStateOf(false) }
    var practiceChips by remember { mutableStateOf(10_000.0) }
    var landedNumber by remember { mutableStateOf<Int?>(22) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val totalBet = numberBets.values.sum() + outsideBets.values.sum()

    fun matchesOutside(bet: TornadoOutsideBet, num: Int): Boolean {
        if (num == 0) return false
        return when (bet) {
            TornadoOutsideBet.DOZEN_1 -> num in 1..12
            TornadoOutsideBet.DOZEN_2 -> num in 13..24
            TornadoOutsideBet.DOZEN_3 -> num in 25..36
            TornadoOutsideBet.LOW -> num in 1..18
            TornadoOutsideBet.HIGH -> num in 19..36
            TornadoOutsideBet.EVEN -> num % 2 == 0
            TornadoOutsideBet.ODD -> num % 2 == 1
            TornadoOutsideBet.RED -> num in TORNADO_RED_NUMBERS
            TornadoOutsideBet.BLACK -> num !in TORNADO_RED_NUMBERS
        }
    }

    fun calculatePayoutForNumber(num: Int, tCards: Map<Int, Int>): Double {
        var win = 0.0
        val straightStake = numberBets[num] ?: 0.0
        if (straightStake > 0) {
            val mult = tCards[num]?.toDouble() ?: 36.0
            win += straightStake * mult
        }
        outsideBets.forEach { (bet, stake) ->
            if (matchesOutside(bet, num)) {
                win += stake * bet.multiplier
            }
        }
        return win
    }

    fun pickOutcomeNumber(tCards: Map<Int, Int>): Int {
        val forced = adminConfig.tornadoRouletteForcedNumber
        if (forced in 0..36) return forced
        return when (adminConfig.tornadoRouletteOutcomeMode) {
            "PLAYER_WIN" -> {
                val winningCandidates = (0..36).filter { calculatePayoutForNumber(it, tCards) > totalBet }
                winningCandidates.maxByOrNull { calculatePayoutForNumber(it, tCards) }
                    ?: (numberBets.keys.firstOrNull() ?: Random.nextInt(0, 37))
            }
            "HOUSE_WIN" -> {
                val zeroPayoutCandidates = (0..36).filter { calculatePayoutForNumber(it, tCards) <= 0.01 }
                if (zeroPayoutCandidates.isNotEmpty()) {
                    zeroPayoutCandidates.random()
                } else {
                    (0..36).minByOrNull { calculatePayoutForNumber(it, tCards) } ?: 0
                }
            }
            else -> Random.nextInt(0, 37)
        }
    }

    fun spinWheel() {
        if (isSpinning) return
        if (totalBet <= 0.0) {
            resultIsWin = false
            resultMessage = "Tap any numbers or Outside bets on the table first!"
            return
        }
        val activePractice = isPracticeMode
        if (activePractice) {
            if (practiceChips < totalBet) {
                practiceChips = 10_000.0
                resultIsWin = true
                resultMessage = "🎁 Refilled 10,000 Practice Chips! Spin again."
                return
            }
            practiceChips -= totalBet
        } else {
            if (walletBalance < totalBet) {
                resultIsWin = false
                resultMessage = "❌ Insufficient balance for ₹${totalBet.toInt()} total bet!"
                onNavigateToWallet()
                return
            }
            if (!repository.deductBetAmount(totalBet, "Tornado Roulette Bet")) return
        }

        isSpinning = true
        resultMessage = null

        val newTornadoCount = Random.nextInt(1, 5)
        val tornadoPool = (1..36).shuffled().take(newTornadoCount)
        val multChoices = listOf(50, 100, 150, 200, 300, 500)
        val nextTornadoCards = tornadoPool.associateWith { multChoices.random() }
        tornadoCards = nextTornadoCards

        val winningNum = pickOutcomeNumber(nextTornadoCards)
        wheelAngle += 1080f + (winningNum * (360f / 37f))

        coroutineScope.launch {
            delay(2650)
            landedNumber = winningNum
            recentHistory = (listOf(winningNum) + recentHistory).take(14)

            val payout = calculatePayoutForNumber(winningNum, nextTornadoCards)
            val roundedWin = String.format(Locale.US, "%.2f", payout).toDouble()
            if (roundedWin > 0.0) {
                if (activePractice) {
                    practiceChips += roundedWin
                } else {
                    repository.recordWin(roundedWin, "Tornado Roulette #$winningNum")
                }
                resultIsWin = true
                val tTag = nextTornadoCards[winningNum]?.let { " ⚡ ${it}x TORNADO!" } ?: ""
                val prefix = if (activePractice) "[PRACTICE] " else ""
                resultMessage = "${prefix}🌪️ Landed #$winningNum$tTag — Won ₹${String.format(Locale.US, "%.2f", roundedWin)}!"
            } else {
                if (!activePractice) {
                    repository.recordLoss(totalBet, "Tornado Roulette #$winningNum")
                }
                resultIsWin = false
                val prefix = if (activePractice) "[PRACTICE] " else ""
                resultMessage = "${prefix}Landed #$winningNum — Better luck next spin!"
            }
            isSpinning = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "TORNADO ROULETTE",
                badge = "500X",
                subtitle = "Pascal European Lightning Roulette",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "tornado_roulette_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A121D),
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
            // Real Cash vs Practice Mode Free Chips Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (!isPracticeMode) NeonGreen.copy(alpha = 0.2f) else DarkSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (!isPracticeMode) NeonGreen else DarkBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(enabled = !isSpinning) { isPracticeMode = false }
                        .testTag("roulette_real_mode_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Real Cash (₹${walletBalance.toInt()})",
                            color = if (!isPracticeMode) NeonGreen else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    color = if (isPracticeMode) Color(0xFF00E5FF).copy(alpha = 0.2f) else DarkSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isPracticeMode) Color(0xFF00E5FF) else DarkBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(enabled = !isSpinning) { isPracticeMode = true }
                        .testTag("roulette_practice_mode_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Practice Chips (${practiceChips.toInt()})",
                            color = if (isPracticeMode) Color(0xFF00E5FF) else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // History Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                recentHistory.take(10).forEachIndexed { idx, num ->
                    val pillColor = when {
                        num == 0 -> Color(0xFF00C853)
                        num in TORNADO_RED_NUMBERS -> Color(0xFFD50000)
                        else -> Color(0xFF212B3B)
                    }
                    Surface(
                        color = pillColor,
                        shape = RoundedCornerShape(6.dp),
                        border = if (idx == 0) BorderStroke(1.5.dp, GoldPrimary) else null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = num.toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            // Luxury Roulette Wheel & Tornado Cards
            Surface(
                color = Color(0xFF0D1B2A),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(168.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val center = Offset(size.width / 2f, size.height / 2f)

                            // Outer Metallic Bezel
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0xFF3E2723), Color(0xFF1A1A1A))),
                                radius = r,
                                center = center
                            )
                            drawCircle(
                                color = GoldPrimary,
                                radius = r - 4f,
                                center = center,
                                style = Stroke(width = 4f)
                            )

                            rotate(animatedWheelAngle, pivot = center) {
                                val sweep = 360f / 37f
                                for (i in 0..36) {
                                    val c = when {
                                        i == 0 -> Color(0xFF00C853)
                                        i % 2 == 1 -> Color(0xFFC62828)
                                        else -> Color(0xFF111827)
                                    }
                                    drawArc(
                                        color = c,
                                        startAngle = i * sweep - 90f,
                                        sweepAngle = sweep,
                                        useCenter = true,
                                        topLeft = Offset(12f, 12f),
                                        size = androidx.compose.ui.geometry.Size(size.width - 24f, size.height - 24f)
                                    )
                                }
                            }

                            drawCircle(
                                color = Color(0xFF111827),
                                radius = r * 0.44f,
                                center = center
                            )
                            drawCircle(
                                color = GoldPrimary,
                                radius = r * 0.44f,
                                center = center,
                                style = Stroke(width = 3f)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val disp = landedNumber ?: 0
                            val dispColor = when {
                                disp == 0 -> NeonGreen
                                disp in TORNADO_RED_NUMBERS -> Color(0xFFFF5252)
                                else -> Color.White
                            }
                            Text(
                                text = if (isSpinning) "..." else "$disp",
                                color = dispColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 28.sp
                            )
                            Text(
                                text = if (isSpinning) "SPINNING" else "RESULT",
                                color = GoldLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 5 Tornado Multiplier Lightning Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val entries = tornadoCards.entries.toList()
                        for (slot in 0..4) {
                            val card = entries.getOrNull(slot)
                            Surface(
                                color = if (card != null) Color(0xFF1C1F2E) else Color(0xFF111722),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (card != null) 1.5.dp else 1.dp,
                                    color = if (card != null) GoldPrimary else Color(0xFF283546)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (card != null) {
                                        Text(
                                            text = "${card.key}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "⚡${card.value}x",
                                            color = GoldPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    } else {
                                        Text("⚡", color = Color(0xFF334155), fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 0 + 3x12 European Number Grid
            Surface(
                color = Color(0xFF0B1522),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF2B3A4E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Zero Banner
                    val zeroStake = numberBets[0] ?: 0.0
                    Surface(
                        color = Color(0xFF00894B),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(if (zeroStake > 0) 2.dp else 1.dp, if (zeroStake > 0) GoldPrimary else Color(0xFF4CAF50)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSpinning) {
                                numberBets = numberBets.toMutableMap().apply {
                                    this[0] = (this[0] ?: 0.0) + selectedChip
                                }
                            }
                    ) {
                        Text(
                            text = if (zeroStake > 0) "0  (₹${zeroStake.toInt()})" else "0  (36X / 500X ⚡)",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    // 6 columns x 6 rows compact mobile grid for 1..36
                    for (row in 0..5) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 1..6) {
                                val num = row * 6 + col
                                val stake = numberBets[num] ?: 0.0
                                val tMult = tornadoCards[num]
                                val cellColor = if (num in TORNADO_RED_NUMBERS) Color(0xFFB71C1C) else Color(0xFF1A2233)
                                Surface(
                                    color = cellColor,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(
                                        width = when {
                                            stake > 0 -> 2.dp
                                            tMult != null -> 1.5.dp
                                            else -> 0.8.dp
                                        },
                                        color = when {
                                            stake > 0 -> Color(0xFF00E5FF)
                                            tMult != null -> GoldPrimary
                                            else -> Color(0xFF334155)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clickable(enabled = !isSpinning) {
                                            numberBets = numberBets.toMutableMap().apply {
                                                this[num] = (this[num] ?: 0.0) + selectedChip
                                            }
                                        }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = num.toString(),
                                            color = if (tMult != null) GoldPrimary else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                        if (stake > 0) {
                                            Text("₹${stake.toInt()}", color = Color(0xFF00E5FF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        } else if (tMult != null) {
                                            Text("${tMult}x", color = GoldLight, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Outside Bets Row 1: Dozens
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(TornadoOutsideBet.DOZEN_1, TornadoOutsideBet.DOZEN_2, TornadoOutsideBet.DOZEN_3).forEach { bet ->
                            val stake = outsideBets[bet] ?: 0.0
                            Surface(
                                color = if (stake > 0) Color(0xFF1F3B4D) else Color(0xFF131C2B),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (stake > 0) GoldPrimary else Color(0xFF334155)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable(enabled = !isSpinning) {
                                        outsideBets = outsideBets.toMutableMap().apply {
                                            this[bet] = (this[bet] ?: 0.0) + selectedChip
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (stake > 0) "${bet.label} (₹${stake.toInt()})" else bet.label,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    // Outside Bets Row 2: 1-18, EVEN, RED, BLACK, ODD, 19-36
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            TornadoOutsideBet.LOW,
                            TornadoOutsideBet.EVEN,
                            TornadoOutsideBet.RED,
                            TornadoOutsideBet.BLACK,
                            TornadoOutsideBet.ODD,
                            TornadoOutsideBet.HIGH
                        ).forEach { bet ->
                            val stake = outsideBets[bet] ?: 0.0
                            val bg = when (bet) {
                                TornadoOutsideBet.RED -> Color(0xFFB71C1C)
                                TornadoOutsideBet.BLACK -> Color(0xFF141824)
                                else -> if (stake > 0) Color(0xFF1F3B4D) else Color(0xFF131C2B)
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.2.dp, if (stake > 0) GoldPrimary else Color(0xFF334155)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable(enabled = !isSpinning) {
                                        outsideBets = outsideBets.toMutableMap().apply {
                                            this[bet] = (this[bet] ?: 0.0) + selectedChip
                                        }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(bet.label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 9.sp)
                                    if (stake > 0) {
                                        Text("₹${stake.toInt()}", color = GoldPrimary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            // Chip Selector + Clear / Spin Controls
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CasinoChipSelectorRow(
                        chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                        selectedChip = selectedChip,
                        enabled = !isSpinning,
                        onSelectChip = { selectedChip = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                numberBets = emptyMap()
                                outsideBets = emptyMap()
                                resultMessage = null
                            },
                            enabled = !isSpinning && totalBet > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("CLEAR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { spinWheel() },
                            enabled = !isSpinning,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("tornado_roulette_spin_btn")
                        ) {
                            Text(
                                text = if (isSpinning) "SPINNING WHEEL..." else "SPIN  (₹${totalBet.toInt()}) 🌪️",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.TORNADO_ROULETTE,
                repository = repository
            )
        }
    }
}
