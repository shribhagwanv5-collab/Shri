package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun SnakesNumbersScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val ladders = remember { mapOf(4 to 25, 13 to 46, 33 to 49, 42 to 63, 50 to 69, 62 to 81, 74 to 92) }
    val snakes = remember { mapOf(27 to 5, 40 to 3, 43 to 18, 54 to 31, 66 to 45, 76 to 58, 89 to 53, 99 to 41) }

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isRolling by remember { mutableStateOf(false) }
    var playerPos by remember { mutableStateOf(1) }
    var botPos by remember { mutableStateOf(1) }
    var diceVal by remember { mutableStateOf(6) }
    var statusBanner by remember { mutableStateOf("Roll Dice & Climb Ladders to 100!") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun squareCenterNormalized(sq: Int): Offset {
        val zeroIdx = (sq - 1).coerceIn(0, 99)
        val rowFromBottom = zeroIdx / 10
        val colRaw = zeroIdx % 10
        val col = if (rowFromBottom % 2 == 0) colRaw else 9 - colRaw
        val rowFromTop = 9 - rowFromBottom
        return Offset((col + 0.5f) / 10f, (rowFromTop + 0.5f) / 10f)
    }

    fun startSnakesMatch() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Snakes Numbers Entry")) return
        activeStake = selectedStake
        playerPos = 1
        botPos = 1
        diceVal = 1
        statusBanner = "Your Turn! Tap ROLL DICE to climb!"
        resultMessage = null
        isPlaying = true
        isRolling = false
    }

    fun endMatch(won: Boolean, msg: String) {
        isPlaying = false
        isRolling = false
        if (won) {
            val payout = String.format(Locale.US, "%.2f", activeStake * 2.5).toDouble()
            repository.recordWin(payout, "Snakes Numbers Win (2.5x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Snakes Numbers Lost ($botPos vs $playerPos)")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun rollDice() {
        if (!isPlaying || isRolling) return
        isRolling = true
        scope.launch {
            val mode = repository.adminConfig.value.snakesNumbersOutcomeMode
            repeat(5) {
                diceVal = (1..6).random()
                delay(80L)
            }
            val desiredPlayerRoll = when (mode) {
                "PLAYER_WIN" -> {
                    val ladderHit = (1..6).firstOrNull { playerPos + it in ladders }
                    ladderHit ?: (5..6).random()
                }
                "HOUSE_WIN" -> {
                    val snakeHit = (1..6).firstOrNull { playerPos + it in snakes }
                    snakeHit ?: (1..3).random()
                }
                else -> (1..6).random()
            }
            diceVal = desiredPlayerRoll
            var nextP = if (playerPos + desiredPlayerRoll <= 100) playerPos + desiredPlayerRoll else playerPos
            if (mode == "HOUSE_WIN" && nextP >= 100) {
                nextP = 97
            }
            playerPos = nextP
            delay(220L)
            if (nextP in ladders && mode != "HOUSE_WIN") {
                val dest = ladders[nextP]!!
                statusBanner = "🪜 LADDER! Climbed $nextP → $dest!"
                playerPos = dest
            } else if (nextP in snakes) {
                val dest = snakes[nextP]!!
                statusBanner = "🐍 SNAKE! Slid $nextP → $dest!"
                playerPos = dest
            } else {
                statusBanner = "🎲 Rolled $desiredPlayerRoll → Square $nextP"
            }

            if (playerPos >= 100 && mode != "HOUSE_WIN") {
                endMatch(true, "🏆 YOU REACHED 100 FIRST!")
                return@launch
            }

            // AI Bot Turn
            delay(380L)
            val botRoll = when (mode) {
                "HOUSE_WIN" -> (1..6).firstOrNull { botPos + it in ladders || botPos + it == 100 } ?: 6
                "PLAYER_WIN" -> (1..2).random()
                else -> (1..6).random()
            }
            var nextB = if (botPos + botRoll <= 100) botPos + botRoll else botPos
            if (nextB in ladders) nextB = ladders[nextB]!!
            else if (nextB in snakes && mode != "HOUSE_WIN") nextB = snakes[nextB]!!
            if (mode == "PLAYER_WIN" && nextB >= 96) nextB = 94
            botPos = nextB

            if (botPos >= 100 && mode != "PLAYER_WIN") {
                endMatch(false, "🤖 AI Bot reached 100 first!")
            } else {
                isRolling = false
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "SNAKES & LADDERS",
                badge = "2.5X 🎲",
                subtitle = "Numbers 1-100 Board • Race Bot to 100",
                accentColor = Color(0xFF76FF03),
                walletBalance = walletBalance,
                backTestTag = "snakes_numbers_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.SNAKES_NUMBERS
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = DarkSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🔵 YOU: #$playerPos", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text(statusBanner, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                    Text("🔴 BOT: #$botPos", color = Color(0xFFFF5252), fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            // 10x10 Snakes & Ladders Board Canvas
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, GoldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Alternating cell background + number labels
                    Column(modifier = Modifier.fillMaxSize()) {
                        for (rowTop in 0..9) {
                            val rowBottom = 9 - rowTop
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                for (col in 0..9) {
                                    val sq = if (rowBottom % 2 == 0) rowBottom * 10 + col + 1 else rowBottom * 10 + (9 - col) + 1
                                    val bg = when {
                                        sq == 100 -> GoldPrimary
                                        sq in ladders -> Color(0xFF1B5E20)
                                        sq in snakes -> Color(0xFF7F1D1D)
                                        (rowTop + col) % 2 == 0 -> Color(0xFF14213D)
                                        else -> Color(0xFF1E293B)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(bg)
                                            .border(0.4.dp, Color.White.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.TopStart
                                    ) {
                                        Text(
                                            text = if (sq == 100) "👑" else sq.toString(),
                                            color = if (sq == 100) Color.Black else Color.White.copy(alpha = 0.78f),
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Overlay Ladders, Snakes & Player/Bot Tokens
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        ladders.forEach { (from, to) ->
                            val a = squareCenterNormalized(from)
                            val b = squareCenterNormalized(to)
                            drawLine(
                                color = Color(0xFFFFD600).copy(alpha = 0.72f),
                                start = Offset(a.x * size.width, a.y * size.height),
                                end = Offset(b.x * size.width, b.y * size.height),
                                strokeWidth = 7f,
                                cap = StrokeCap.Round
                            )
                        }
                        snakes.forEach { (from, to) ->
                            val a = squareCenterNormalized(from)
                            val b = squareCenterNormalized(to)
                            drawLine(
                                color = Color(0xFF00E676).copy(alpha = 0.72f),
                                start = Offset(a.x * size.width, a.y * size.height),
                                end = Offset(b.x * size.width, b.y * size.height),
                                strokeWidth = 7f,
                                cap = StrokeCap.Round
                            )
                        }
                        val pOff = squareCenterNormalized(playerPos)
                        drawCircle(Color(0xFF00E5FF), radius = 14f, center = Offset(pOff.x * size.width - 5f, pOff.y * size.height))
                        val bOff = squareCenterNormalized(botPos)
                        drawCircle(Color(0xFFFF1744), radius = 12f, center = Offset(bOff.x * size.width + 6f, bOff.y * size.height))
                    }
                }
            }

            if (isPlaying) {
                Button(
                    onClick = { rollDice() },
                    enabled = !isRolling,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF76FF03)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(
                        text = if (isRolling) "🎲 ROLLING ($diceVal)..." else "🎲 ROLL DICE (Last: $diceVal)",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startSnakesMatch() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_snakes_btn")
                ) {
                    Text("START SNAKES & LADDERS — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.SNAKES_NUMBERS,
                repository = repository
            )
        }
    }
}

@Composable
fun BingoSkillScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    BackHandler { onBack() }

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var selectedRoom by remember { mutableStateOf("Daily Bingo") } // "Daily Bingo", "Multiplayer Hall", "Practice Room"
    var practiceChips by remember { mutableStateOf(5000.0) }
    var roundWasPractice by remember { mutableStateOf(false) }
    var cardNumbers by remember { mutableStateOf((1..25).toList()) }
    var calledBalls by remember { mutableStateOf<List<Int>>(emptyList()) }
    var daubedCells by remember { mutableStateOf<Set<Int>>(setOf(12)) } // center FREE
    var ballsRemaining by remember { mutableStateOf(20) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun countCompletedLines(daubed: Set<Int>): Int {
        var lines = 0
        for (r in 0..4) if ((0..4).all { c -> (r * 5 + c) in daubed }) lines++
        for (c in 0..4) if ((0..4).all { r -> (r * 5 + c) in daubed }) lines++
        if ((0..4).all { i -> (i * 5 + i) in daubed }) lines++
        if ((0..4).all { i -> (i * 5 + (4 - i)) in daubed }) lines++
        return lines
    }

    fun startBingo() {
        if (isPlaying) return
        val isPractice = selectedRoom == "Practice Room"
        if (isPractice) {
            if (practiceChips < selectedStake) {
                practiceChips = 5000.0
            }
            practiceChips -= selectedStake
            roundWasPractice = true
        } else {
            if (walletBalance < selectedStake) {
                resultIsWin = false
                resultMessage = "❌ Insufficient balance!"
                onNavigateToWallet()
                return
            }
            if (!repository.deductBetAmount(selectedStake, "$selectedRoom Entry")) return
            roundWasPractice = false
        }
        activeStake = selectedStake
        val nums = (1..50).shuffled().take(25)
        cardNumbers = nums
        daubedCells = setOf(12)
        calledBalls = emptyList()
        ballsRemaining = 18
        resultMessage = null
        isPlaying = true
    }

    fun finishBingo(won: Boolean, mult: Double, msg: String) {
        isPlaying = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            if (roundWasPractice) {
                practiceChips += payout
                resultIsWin = true
                resultMessage = "[PRACTICE] $msg — WON ${payout.toInt()} Pts!"
            } else {
                repository.recordWin(payout, "$selectedRoom (${String.format(Locale.US, "%.1f", mult)}x)")
                resultIsWin = true
                resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
            }
        } else {
            if (!roundWasPractice) {
                repository.recordLoss(activeStake, "$selectedRoom No Line")
            }
            resultIsWin = false
            resultMessage = if (roundWasPractice) "[PRACTICE] $msg" else msg
        }
    }

    // Auto Bingo Ball Caller
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val cardSet = cardNumbers.toSet()
        while (isPlaying && ballsRemaining > 0) {
            delay(1150L)
            if (!isPlaying) break
            val mode = repository.adminConfig.value.bingoSkillOutcomeMode
            val nextBall = when (mode) {
                "PLAYER_WIN" -> cardNumbers.filterIndexed { idx, n -> idx != 12 && n !in calledBalls }.randomOrNull()
                    ?: (1..50).filter { it !in calledBalls }.random()
                "HOUSE_WIN" -> (1..50).filter { it !in cardSet && it !in calledBalls }.randomOrNull()
                    ?: (1..50).filter { it !in calledBalls }.random()
                else -> (1..50).filter { it !in calledBalls }.random()
            }
            calledBalls = listOf(nextBall) + calledBalls
            ballsRemaining--
            if (ballsRemaining == 0) {
                val finalDaubed = if (mode == "PLAYER_WIN") {
                    daubedCells + cardNumbers.mapIndexedNotNull { i, n -> if (n in calledBalls) i else null }
                } else {
                    daubedCells
                }
                daubedCells = finalDaubed
                val lines = countCompletedLines(finalDaubed)
                if (lines >= 1 && mode != "HOUSE_WIN") {
                    finishBingo(true, (1.5 + lines * 1.2).coerceAtMost(8.0), "🔵 $lines BINGO LINE(S)!")
                } else if (mode == "PLAYER_WIN") {
                    finishBingo(true, 1.8, "🔵 BINGO AUTO-CLAIM LINE!")
                } else {
                    finishBingo(false, 0.0, "Caller finished! No Bingo line daubed.")
                }
            }
        }
    }

    val linesReady = remember(daubedCells) { countCompletedLines(daubedCells) }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "BINGO SKILL BLITZ",
                badge = "8X BINGO",
                subtitle = "Daub Called Balls (29, 28, 38...) • Claim Line!",
                accentColor = Color(0xFFE040FB),
                walletBalance = walletBalance,
                backTestTag = "bingo_skill_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.BINGO_SKILL
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Bingo Room Selector (Daily Bingo / Multiplayer Hall / Practice Room)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Daily Bingo", "Multiplayer Hall", "Practice Room").forEach { room ->
                    val selected = selectedRoom == room
                    Surface(
                        color = if (selected) Color(0xFFE040FB).copy(alpha = 0.25f) else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) Color(0xFFE040FB) else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(enabled = !isPlaying) { selectedRoom = room }
                            .testTag("bingo_room_${room.lowercase().replace(" ", "_")}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = room,
                                color = if (selected) Color.White else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                            Text(
                                text = when (room) {
                                    "Daily Bingo" -> "Daily ₹10K Pool"
                                    "Multiplayer Hall" -> "24 Live Players"
                                    else -> "${practiceChips.toInt()} Free Pts"
                                },
                                color = if (selected) GoldPrimary else TextMuted,
                                fontSize = 8.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Caller Balls Row (29, 28, 38 style)
            Surface(color = DarkSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("🎱 LIVE BALL CALLER", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text("Balls Left: $ballsRemaining", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val preview = calledBalls.ifEmpty { listOf(29, 28, 38, 14) }
                        items(preview.take(8)) { ball ->
                            val bg = listOf(Color(0xFF1E88E5), Color(0xFF00C853), Color(0xFFE91E63), Color(0xFFFFB300))[ball % 4]
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ball.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            // 5x5 B-I-N-G-O Ticket Grid
            Surface(
                color = Color(0xFF1A103D),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color(0xFFE040FB)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("B", "I", "N", "G", "O").forEach { letter ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFE040FB)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(letter, color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }
                    }
                    for (r in 0..4) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (c in 0..4) {
                                val idx = r * 5 + c
                                val num = cardNumbers[idx]
                                val isDaubed = idx in daubedCells
                                val isCalled = num in calledBalls
                                Surface(
                                    color = when {
                                        isDaubed -> NeonGreen
                                        isCalled -> GoldPrimary
                                        else -> Color(0xFF281C54)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isCalled && !isDaubed) Color.White else Color.Transparent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clickable(enabled = isPlaying && isCalled && !isDaubed) {
                                            daubedCells = daubedCells + idx
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (idx == 12) "⭐" else num.toString(),
                                            color = if (isDaubed || isCalled) Color.Black else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isPlaying) {
                Button(
                    onClick = {
                        if (linesReady > 0) {
                            val m = (1.6 + linesReady * 1.2).coerceAtMost(8.0)
                            finishBingo(true, m, "🎉 BINGO CLAIMED ($linesReady Lines)!")
                        }
                    },
                    enabled = linesReady > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(
                        if (linesReady > 0) "🏆 CLAIM BINGO! (${linesReady} Line${if (linesReady > 1) "s" else ""})" else "Tap Gold Called Numbers on Grid...",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startBingo() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_bingo_btn")
                ) {
                    Text("BUY BINGO CARD — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.BINGO_SKILL,
                repository = repository
            )
        }
    }
}

private data class ChessPiece(
    val type: Char, // 'P','R','N','B','Q','K'
    val isWhite: Boolean
) {
    fun glyph(): String = when {
        isWhite && type == 'K' -> "♔"
        isWhite && type == 'Q' -> "♕"
        isWhite && type == 'R' -> "♖"
        isWhite && type == 'B' -> "♗"
        isWhite && type == 'N' -> "♘"
        isWhite -> "♙"
        type == 'K' -> "♚"
        type == 'Q' -> "♛"
        type == 'R' -> "♜"
        type == 'B' -> "♝"
        type == 'N' -> "♞"
        else -> "♟"
    }

    fun captureMult(): Double = when (type) {
        'Q' -> 1.5
        'R' -> 0.8
        'B', 'N' -> 0.6
        'P' -> 0.3
        else -> 3.0
    }
}

private fun initialChessBoard(): List<ChessPiece?> {
    val backBlack = listOf('R', 'N', 'B', 'Q', 'K', 'B', 'N', 'R').map { ChessPiece(it, false) }
    val pawnsBlack = List(8) { ChessPiece('P', false) }
    val empty = List<ChessPiece?>(32) { null }
    val pawnsWhite = List(8) { ChessPiece('P', true) }
    val backWhite = listOf('R', 'N', 'B', 'Q', 'K', 'B', 'N', 'R').map { ChessPiece(it, true) }
    return backBlack + pawnsBlack + empty + pawnsWhite + backWhite
}

private fun legalChessTargets(board: List<ChessPiece?>, fromIdx: Int): Set<Int> {
    val p = board[fromIdx] ?: return emptySet()
    val r = fromIdx / 8
    val c = fromIdx % 8
    val res = mutableSetOf<Int>()

    fun addIfValid(nr: Int, nc: Int): Boolean {
        if (nr !in 0..7 || nc !in 0..7) return false
        val idx = nr * 8 + nc
        val occ = board[idx]
        return if (occ == null) {
            res.add(idx)
            true
        } else {
            if (occ.isWhite != p.isWhite) res.add(idx)
            false
        }
    }

    fun slide(dirs: List<Pair<Int, Int>>) {
        for ((dr, dc) in dirs) {
            var nr = r + dr
            var nc = c + dc
            while (addIfValid(nr, nc)) {
                nr += dr
                nc += dc
            }
        }
    }

    when (p.type) {
        'P' -> {
            val dir = if (p.isWhite) -1 else 1
            val nr = r + dir
            if (nr in 0..7 && board[nr * 8 + c] == null) {
                res.add(nr * 8 + c)
                val startRow = if (p.isWhite) 6 else 1
                if (r == startRow && board[(r + 2 * dir) * 8 + c] == null) {
                    res.add((r + 2 * dir) * 8 + c)
                }
            }
            for (dc in listOf(-1, 1)) {
                val nc = c + dc
                if (nr in 0..7 && nc in 0..7) {
                    val target = board[nr * 8 + nc]
                    if (target != null && target.isWhite != p.isWhite) res.add(nr * 8 + nc)
                }
            }
        }
        'N' -> listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1).forEach { (dr, dc) ->
            addIfValid(r + dr, c + dc)
        }
        'B' -> slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
        'R' -> slide(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
        'Q' -> slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1))
        'K' -> (-1..1).forEach { dr ->
            (-1..1).forEach { dc ->
                if (dr != 0 || dc != 0) addIfValid(r + dr, c + dc)
            }
        }
    }
    return res
}

@Composable
fun SpeedChessScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var board by remember { mutableStateOf(initialChessBoard()) }
    var selectedSquare by remember { mutableStateOf<Int?>(null) }
    var validMoves by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var blitzSeconds by remember { mutableStateOf(90) }
    var captureMult by remember { mutableStateOf(0.5) }
    var isPlayerTurn by remember { mutableStateOf(true) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun finishChess(won: Boolean, mult: Double, msg: String) {
        if (!isPlaying) return
        isPlaying = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Speed Chess ($msg ${String.format(Locale.US, "%.2f", mult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Speed Chess ($msg)")
            resultIsWin = false
            resultMessage = msg
        }
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (isPlaying && blitzSeconds > 0) {
            delay(1000L)
            blitzSeconds--
            if (blitzSeconds <= 0) {
                val liveMode = repository.adminConfig.value.speedChessOutcomeMode
                val winThreshold = if (liveMode == "HOUSE_WIN") 1.8 else 1.2
                if (liveMode == "PLAYER_WIN") finishChess(true, captureMult.coerceAtLeast(1.3), "⏱ Blitz Clock Win!")
                else if (captureMult >= winThreshold) finishChess(true, captureMult, "⏱ Blitz Clock Win!")
                else finishChess(false, 0.0, "⏱ Blitz Time Expired!")
            }
        }
    }

    fun startChessMatch() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Speed Chess Blitz Entry")) return
        activeStake = selectedStake
        board = initialChessBoard()
        selectedSquare = null
        validMoves = emptySet()
        blitzSeconds = 90
        captureMult = 0.5
        isPlayerTurn = true
        resultMessage = null
        isPlaying = true
    }

    fun performBotMove(currentBoard: List<ChessPiece?>) {
        scope.launch {
            delay(420L)
            if (!isPlaying) return@launch
            val mode = repository.adminConfig.value.speedChessOutcomeMode
            val blackPieces = currentBoard.indices.filter { currentBoard[it]?.isWhite == false }
            val allBlackMoves = mutableListOf<Pair<Int, Int>>()
            blackPieces.forEach { from ->
                legalChessTargets(currentBoard, from).forEach { to ->
                    allBlackMoves.add(from to to)
                }
            }
            if (allBlackMoves.isEmpty()) {
                finishChess(true, (captureMult + 2.5).coerceAtMost(6.0), "♔ CHECKMATE! You trapped AI!")
                return@launch
            }
            val chosen = if (mode == "HOUSE_WIN") {
                allBlackMoves.maxByOrNull { (_, to) -> currentBoard[to]?.captureMult() ?: 0.0 } ?: allBlackMoves.random()
            } else if (mode == "PLAYER_WIN") {
                allBlackMoves.firstOrNull { (_, to) -> currentBoard[to] == null } ?: allBlackMoves.random()
            } else {
                allBlackMoves.filter { (_, to) -> currentBoard[to] != null }.randomOrNull() ?: allBlackMoves.random()
            }

            val next = currentBoard.toMutableList()
            val captured = next[chosen.second]
            val mover = next[chosen.first]
            next[chosen.second] = if (mover?.type == 'P' && chosen.second / 8 == 7) ChessPiece('Q', false) else mover
            next[chosen.first] = null
            board = next
            isPlayerTurn = true

            if (captured?.type == 'K') {
                finishChess(false, 0.0, "♚ AI Captured Your King!")
            }
        }
    }

    fun onSquareTap(idx: Int) {
        if (!isPlaying || !isPlayerTurn) return
        val sel = selectedSquare
        if (sel != null && idx in validMoves) {
            val next = board.toMutableList()
            val captured = next[idx]
            val mover = next[sel]
            next[idx] = if (mover?.type == 'P' && idx / 8 == 0) ChessPiece('Q', true) else mover
            next[sel] = null
            board = next
            selectedSquare = null
            validMoves = emptySet()

            if (captured != null) {
                captureMult = (captureMult + captured.captureMult()).coerceAtMost(6.0)
                if (captured.type == 'K') {
                    finishChess(true, (captureMult + 2.0).coerceAtMost(6.0), "♔ KING CAPTURED! CHECKMATE!")
                    return
                }
            }
            isPlayerTurn = false
            performBotMove(next)
        } else {
            val tapped = board[idx]
            if (tapped != null && tapped.isWhite) {
                selectedSquare = idx
                validMoves = legalChessTargets(board, idx)
            } else {
                selectedSquare = null
                validMoves = emptySet()
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "SPEED CHESS BLITZ",
                badge = "5X KING",
                subtitle = "Play White • Capture Pieces & Cashout",
                accentColor = Color(0xFFAEEA00),
                walletBalance = walletBalance,
                backTestTag = "speed_chess_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.SPEED_CHESS
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = DarkSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("⏱ ${blitzSeconds}s", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text(if (isPlayerTurn) "⚪ Your Move" else "⚫ AI Thinking...", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("🔥 ${String.format(Locale.US, "%.2f", captureMult)}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            // 8x8 Chess Board
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, GoldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    for (r in 0..7) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            for (c in 0..7) {
                                val idx = r * 8 + c
                                val isDark = (r + c) % 2 == 1
                                val isSelected = selectedSquare == idx
                                val isValid = idx in validMoves
                                val cellBg = when {
                                    isSelected -> GoldPrimary
                                    isValid -> NeonGreen.copy(alpha = 0.65f)
                                    isDark -> Color(0xFF4B7399)
                                    else -> Color(0xFFEAE9D2)
                                }
                                val piece = board[idx]
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(cellBg)
                                        .clickable(enabled = isPlaying) { onSquareTap(idx) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (piece != null) {
                                        Text(
                                            text = piece.glyph(),
                                            fontSize = 24.sp,
                                            color = if (piece.isWhite) Color.White else Color.Black,
                                            textAlign = TextAlign.Center
                                        )
                                    } else if (isValid) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.45f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isPlaying) {
                val minCashoutMult = if (adminConfig.speedChessOutcomeMode == "HOUSE_WIN") 1.5 else 0.8
                val canCashout = captureMult >= minCashoutMult
                Button(
                    onClick = { finishChess(true, captureMult, "💰 Blitz Cashout!") },
                    enabled = canCashout,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        if (canCashout) "CASHOUT ₹${(activeStake * captureMult).toInt()} (${String.format(Locale.US, "%.2f", captureMult)}x)" else "CAPTURE ${minCashoutMult}x TO CASHOUT",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startChessMatch() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_speed_chess_btn")
                ) {
                    Text("PLAY SPEED CHESS — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.SPEED_CHESS,
                repository = repository
            )
        }
    }
}
