package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.round
import kotlin.random.Random

// =============================================================================
// 1. DAMAN HI-LO CARD STREAK (HIGHER / LOWER + INSTANT CASHOUT)
// =============================================================================
private data class HiLoCard(val rank: Int, val suit: String) {
    val label: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }
    val isRed: Boolean get() = suit == "♥️" || suit == "♦️"
}

@Composable
fun DamanHiLoScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val suits = remember { listOf("♠️", "♥️", "♦️", "♣️") }
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var activeRound by remember { mutableStateOf(false) }
    var isAnimating by remember { mutableStateOf(false) }
    var currentCard by remember { mutableStateOf(HiLoCard(7, "♠️")) }
    var streakCount by remember { mutableIntStateOf(0) }
    var currentMultiplier by remember { mutableDoubleStateOf(1.0) }
    var cardTrail by remember { mutableStateOf(listOf(HiLoCard(7, "♠️"))) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val highChancePct = remember(currentCard) {
        ((13 - currentCard.rank).coerceAtLeast(1) / 13.0 * 100.0)
    }
    val lowChancePct = remember(currentCard) {
        ((currentCard.rank - 1).coerceAtLeast(1) / 13.0 * 100.0)
    }

    fun startRound() {
        if (activeRound || isAnimating) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Daman Hi-Lo."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Daman Hi-Lo Entry ₹${selectedChip.toInt()}")) {
            return
        }
        val starter = HiLoCard(Random.nextInt(4, 11), suits.random())
        currentCard = starter
        cardTrail = listOf(starter)
        streakCount = 0
        currentMultiplier = 1.0
        activeRound = true
        statusBanner = null
        CasinoSoundEffects.playClick()
    }

    fun pickDirection(guessHigh: Boolean) {
        if (!activeRound || isAnimating) return
        isAnimating = true
        statusBanner = null

        scope.launch {
            delay(220L)
            val mode = adminConfig.damanHiLoOutcomeMode
            val shouldWin = when (mode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> {
                    val prob = if (guessHigh) (13 - currentCard.rank) / 13.0 else (currentCard.rank - 1) / 13.0
                    Random.nextDouble() < prob.coerceIn(0.12, 0.90)
                }
            }

            val nextRank = if (shouldWin) {
                if (guessHigh) {
                    if (currentCard.rank < 13) Random.nextInt(currentCard.rank + 1, 14) else 13
                } else {
                    if (currentCard.rank > 1) Random.nextInt(1, currentCard.rank) else 1
                }
            } else {
                if (guessHigh) {
                    Random.nextInt(1, currentCard.rank.coerceAtLeast(2))
                } else {
                    Random.nextInt(currentCard.rank.coerceAtMost(12) + 1, 14)
                }
            }

            val drawn = HiLoCard(nextRank, suits.random())
            val actuallyWon = if (guessHigh) drawn.rank >= currentCard.rank else drawn.rank <= currentCard.rank
            val resolvedWin = if (mode == "PLAYER_WIN") true else if (mode == "HOUSE_WIN") false else actuallyWon

            currentCard = drawn
            cardTrail = (cardTrail + drawn).takeLast(7)

            if (resolvedWin) {
                streakCount += 1
                val stepFactor = if (guessHigh) {
                    (12.5 / (13 - drawn.rank + 4).coerceAtLeast(2)).coerceIn(1.22, 2.25)
                } else {
                    (12.5 / (drawn.rank + 3).coerceAtLeast(2)).coerceIn(1.22, 2.25)
                }
                currentMultiplier = (round((currentMultiplier * stepFactor) * 100.0) / 100.0).coerceAtMost(24.0)
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🃏 HIT ${drawn.label}${drawn.suit}! Multiplier ${currentMultiplier}x — Continue or Cashout!"
            } else {
                activeRound = false
                repository.recordLoss(selectedChip, "Daman Hi-Lo Bust (${drawn.label}${drawn.suit})")
                statusIsWin = false
                statusBanner = "💥 Drew ${drawn.label}${drawn.suit} — Streak Broken! -₹${selectedChip.toInt()}"
            }
            isAnimating = false
        }
    }

    fun cashoutHiLo() {
        if (!activeRound || streakCount == 0 || isAnimating) return
        val payout = round((selectedChip * currentMultiplier) * 100.0) / 100.0
        activeRound = false
        repository.recordWin(payout, "Daman Hi-Lo Cashout @ ${currentMultiplier}x")
        CasinoSoundEffects.playBigWin()
        statusIsWin = true
        statusBanner = "💰 CASHED OUT ${currentMultiplier}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DAMAN HI-LO",
                badge = "DAMAN",
                subtitle = "Predict Higher or Lower • Build Card Streak up to 24x",
                accentColor = Color(0xFF00E676),
                walletBalance = walletBalance,
                backTestTag = "daman_hilo_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF081018)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(cardTrail) { card ->
                    Surface(
                        color = DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (card.isRed) NeonRed.copy(alpha = 0.6f) else GoldPrimary.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "${card.label}${card.suit}",
                            color = if (card.isRed) Color(0xFFFF6B6B) else Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1B2A)),
                border = BorderStroke(1.5.dp, if (activeRound) NeonGreen else GoldPrimary.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("STREAK: $streakCount", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.2f", currentMultiplier)}x",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Luxury Playing Card Display
                    Surface(
                        color = Color(0xFFFFFBF2),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(3.dp, GoldPrimary),
                        shadowElevation = 10.dp,
                        modifier = Modifier.size(width = 132.dp, height = 180.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            Text(
                                text = "${currentCard.label}\n${currentCard.suit}",
                                color = if (currentCard.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            Text(
                                text = currentCard.suit,
                                fontSize = 46.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            Text(
                                text = currentCard.label,
                                color = if (currentCard.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                modifier = Modifier.align(Alignment.BottomEnd)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { pickDirection(true) },
                            enabled = activeRound && !isAnimating,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("daman_hilo_higher_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("HIGHER ▲", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("${highChancePct.toInt()}% Chance", color = DarkBackground.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = { pickDirection(false) },
                            enabled = activeRound && !isAnimating,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6D00)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("daman_hilo_lower_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LOWER ▼", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("${lowChancePct.toInt()}% Chance", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            if (!activeRound) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                    selectedChip = selectedChip,
                    onSelectChip = { selectedChip = it }
                )
                Button(
                    onClick = { startRound() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_hilo_start_btn")
                ) {
                    Text(
                        text = "DEAL CARD ₹${selectedChip.toInt()} 🃏",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            } else {
                Button(
                    onClick = { cashoutHiLo() },
                    enabled = streakCount > 0 && !isAnimating,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_hilo_cashout_btn")
                ) {
                    val winPreview = round((selectedChip * currentMultiplier) * 100.0) / 100.0
                    Text(
                        text = if (streakCount == 0) "PICK HIGHER OR LOWER FIRST" else "CASHOUT ₹${String.format(Locale.US, "%.2f", winPreview)} 💰",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_HILO, repository = repository)
        }
    }
}

// =============================================================================
// 2. DAMAN GOAL SHOOTOUT (FOOTBALL PENALTY VS ANIMATED GOALKEEPER)
// =============================================================================
@Composable
fun DamanGoalScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val goalSteps = remember { listOf(1.45, 2.18, 3.30, 5.20, 9.50) }
    val zoneLabels = remember { listOf("TOP LEFT", "CENTER", "TOP RIGHT", "LOW LEFT", "LOW RIGHT") }

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var activeMatch by remember { mutableStateOf(false) }
    var isKicking by remember { mutableStateOf(false) }
    var currentStep by remember { mutableIntStateOf(0) }
    var ballTargetZone by remember { mutableIntStateOf(-1) }
    var keeperZone by remember { mutableIntStateOf(1) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val animProgress by animateFloatAsState(
        targetValue = if (isKicking || ballTargetZone >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "goal_kick"
    )

    fun startPenaltyMatch() {
        if (activeMatch || isKicking) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Daman Goal."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Daman Goal Entry ₹${selectedChip.toInt()}")) {
            return
        }
        activeMatch = true
        currentStep = 0
        ballTargetZone = -1
        keeperZone = 1
        statusBanner = null
        CasinoSoundEffects.playClick()
    }

    fun shootZone(zoneIndex: Int) {
        if (!activeMatch || isKicking) return
        isKicking = true
        ballTargetZone = zoneIndex
        statusBanner = null

        scope.launch {
            delay(360L)
            val mode = adminConfig.damanGoalOutcomeMode
            val playerScores = when (mode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextDouble() < 0.72
            }

            keeperZone = if (playerScores) {
                (0..4).filter { it != zoneIndex }.random()
            } else {
                zoneIndex
            }

            if (playerScores) {
                val nextStep = currentStep + 1
                currentStep = nextStep
                val mult = goalSteps[(nextStep - 1).coerceIn(0, goalSteps.lastIndex)]
                CasinoSoundEffects.playBigWin()
                if (nextStep >= goalSteps.size) {
                    val payout = round((selectedChip * mult) * 100.0) / 100.0
                    activeMatch = false
                    repository.recordWin(payout, "Daman Goal Champion ${mult}x")
                    statusIsWin = true
                    statusBanner = "⚽🏆 ALL 5 GOALS SCORED! Won ₹${String.format(Locale.US, "%.2f", payout)}"
                } else {
                    statusIsWin = true
                    statusBanner = "⚽ GOAL! Multiplier ${mult}x — Shoot Again or Cashout!"
                }
            } else {
                activeMatch = false
                repository.recordLoss(selectedChip, "Daman Goal Saved by Keeper")
                statusIsWin = false
                statusBanner = "🧤 KEEPER SAVED IT! Lost ₹${selectedChip.toInt()}"
            }
            isKicking = false
        }
    }

    fun cashoutGoal() {
        if (!activeMatch || currentStep == 0 || isKicking) return
        val mult = goalSteps[(currentStep - 1).coerceIn(0, goalSteps.lastIndex)]
        val payout = round((selectedChip * mult) * 100.0) / 100.0
        activeMatch = false
        repository.recordWin(payout, "Daman Goal Cashout @ ${mult}x")
        CasinoSoundEffects.playBigWin()
        statusIsWin = true
        statusBanner = "💰 GOAL CASHOUT ${mult}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DAMAN GOAL",
                badge = "DAMAN",
                subtitle = "Penalty Shootout • Beat Keeper for 9.5x Multiplier",
                accentColor = Color(0xFF00B0FF),
                walletBalance = walletBalance,
                backTestTag = "daman_goal_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF07131E)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Multiplier Ladder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                goalSteps.forEachIndexed { idx, mult ->
                    val reached = idx < currentStep
                    val isCurrent = idx == currentStep && activeMatch
                    Surface(
                        color = when {
                            reached -> NeonGreen.copy(alpha = 0.25f)
                            isCurrent -> GoldPrimary
                            else -> DarkSurfaceVariant
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (reached) NeonGreen else if (isCurrent) Color.White else DarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${mult}x",
                            color = if (isCurrent) DarkBackground else if (reached) NeonGreen else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            // Stadium Pitch & Goal Canvas
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A2418)),
                border = BorderStroke(1.5.dp, Color(0xFF00B0FF).copy(alpha = 0.65f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        drawRect(
                            brush = Brush.verticalGradient(listOf(Color(0xFF061B2E), Color(0xFF0B4625), Color(0xFF0E5E32)))
                        )
                        // Goal frame
                        val gw = w * 0.74f
                        val gh = h * 0.48f
                        val gx = (w - gw) / 2f
                        val gy = h * 0.10f
                        drawRect(color = Color.White.copy(alpha = 0.08f), topLeft = Offset(gx, gy), size = Size(gw, gh))
                        for (i in 1..6) {
                            val x = gx + gw * (i / 7f)
                            drawLine(Color.White.copy(alpha = 0.2f), Offset(x, gy), Offset(x, gy + gh), strokeWidth = 1.5f)
                        }
                        for (j in 1..3) {
                            val y = gy + gh * (j / 4f)
                            drawLine(Color.White.copy(alpha = 0.2f), Offset(gx, y), Offset(gx + gw, y), strokeWidth = 1.5f)
                        }
                        drawRect(color = Color.White, topLeft = Offset(gx, gy), size = Size(gw, gh), style = Stroke(width = 6f))

                        val zonePositions = listOf(
                            Offset(gx + gw * 0.18f, gy + gh * 0.28f),
                            Offset(gx + gw * 0.50f, gy + gh * 0.30f),
                            Offset(gx + gw * 0.82f, gy + gh * 0.28f),
                            Offset(gx + gw * 0.20f, gy + gh * 0.75f),
                            Offset(gx + gw * 0.80f, gy + gh * 0.75f)
                        )
                        // Keeper glove target
                        val kp = zonePositions[keeperZone.coerceIn(0, 4)]
                        drawCircle(color = Color(0xFFFF9100), radius = 22f, center = kp)
                        drawCircle(color = Color.White, radius = 12f, center = kp)

                        // Soccer ball
                        val startPos = Offset(w * 0.5f, h * 0.84f)
                        val endPos = if (ballTargetZone in 0..4) zonePositions[ballTargetZone] else startPos
                        val bx = startPos.x + (endPos.x - startPos.x) * animProgress
                        val by = startPos.y + (endPos.y - startPos.y) * animProgress
                        val ballRadius = 18f - (4f * animProgress)
                        drawCircle(color = GoldPrimary, radius = ballRadius + 3f, center = Offset(bx, by))
                        drawCircle(color = Color.White, radius = ballRadius, center = Offset(bx, by))
                    }
                }
            }

            // 5 Target Zones Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (0..2).forEach { idx ->
                        Button(
                            onClick = { shootZone(idx) },
                            enabled = activeMatch && !isKicking,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF13293D)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF00B0FF)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("daman_goal_zone_$idx")
                        ) {
                            Text("⚽ ${zoneLabels[idx]}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (3..4).forEach { idx ->
                        Button(
                            onClick = { shootZone(idx) },
                            enabled = activeMatch && !isKicking,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF13293D)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF00B0FF)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("daman_goal_zone_$idx")
                        ) {
                            Text("⚽ ${zoneLabels[idx]}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            if (!activeMatch) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                    selectedChip = selectedChip,
                    onSelectChip = { selectedChip = it }
                )
                Button(
                    onClick = { startPenaltyMatch() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_goal_start_btn")
                ) {
                    Text("KICK OFF ₹${selectedChip.toInt()} ⚽", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            } else {
                val curMult = if (currentStep > 0) goalSteps[currentStep - 1] else 1.0
                Button(
                    onClick = { cashoutGoal() },
                    enabled = currentStep > 0 && !isKicking,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_goal_cashout_btn")
                ) {
                    val payout = round((selectedChip * curMult) * 100.0) / 100.0
                    Text(
                        text = if (currentStep == 0) "AIM A ZONE ABOVE TO SHOOT!" else "CASHOUT ₹${String.format(Locale.US, "%.2f", payout)} (${curMult}x) 💰",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_GOAL, repository = repository)
        }
    }
}

// =============================================================================
// 3. DAMAN TOWER CLIMB (8-FLOOR CRYSTAL TOWER + CASHOUT)
// =============================================================================
private enum class TowerRisk(val title: String, val cols: Int, val safeCols: Int, val stepFactor: Double) {
    EASY("EASY", 4, 3, 1.32),
    MEDIUM("MEDIUM", 3, 2, 1.48),
    HARD("HARD", 3, 1, 2.40)
}

@Composable
fun DamanTowerScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var risk by remember { mutableStateOf(TowerRisk.EASY) }
    var activeClimb by remember { mutableStateOf(false) }
    var currentFloor by remember { mutableIntStateOf(0) } // 0..7 bottom to top
    var revealedChoices by remember { mutableStateOf<Map<Int, Pair<Int, Boolean>>>(emptyMap()) }
    var currentMultiplier by remember { mutableDoubleStateOf(1.0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun floorMultiplier(floorIndex: Int): Double {
        var m = 1.0
        repeat(floorIndex + 1) { m *= risk.stepFactor }
        return (round(m * 100.0) / 100.0).coerceAtMost(50.0)
    }

    fun startClimb() {
        if (activeClimb) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to climb Daman Tower."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Daman Tower Entry ₹${selectedChip.toInt()} (${risk.title})")) {
            return
        }
        activeClimb = true
        currentFloor = 0
        revealedChoices = emptyMap()
        currentMultiplier = 1.0
        statusBanner = null
        CasinoSoundEffects.playClick()
    }

    fun pickTile(floor: Int, col: Int) {
        if (!activeClimb || floor != currentFloor) return
        val mode = adminConfig.damanTowerOutcomeMode
        val isSafe = when (mode) {
            "PLAYER_WIN" -> true
            "HOUSE_WIN" -> false
            else -> Random.nextDouble() < (risk.safeCols.toDouble() / risk.cols.toDouble())
        }

        revealedChoices = revealedChoices + (floor to (col to isSafe))
        if (isSafe) {
            val mult = floorMultiplier(floor)
            currentMultiplier = mult
            CasinoSoundEffects.playBigWin()
            if (floor >= 7) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                activeClimb = false
                repository.recordWin(payout, "Daman Tower Top Floor ${mult}x")
                statusIsWin = true
                statusBanner = "👑 TOWER SUMMIT REACHED! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                currentFloor = floor + 1
                statusIsWin = true
                statusBanner = "💎 Floor ${floor + 1} Cleared (${mult}x) — Climb Higher or Cashout!"
            }
        } else {
            activeClimb = false
            repository.recordLoss(selectedChip, "Daman Tower Trap on Floor ${floor + 1}")
            CasinoSoundEffects.playBomb()
            statusIsWin = false
            statusBanner = "💣 TRAP HIT on Floor ${floor + 1}! Lost ₹${selectedChip.toInt()}"
        }
    }

    fun cashoutTower() {
        if (!activeClimb || currentFloor == 0) return
        val payout = round((selectedChip * currentMultiplier) * 100.0) / 100.0
        activeClimb = false
        repository.recordWin(payout, "Daman Tower Cashout @ ${currentMultiplier}x (Floor $currentFloor)")
        CasinoSoundEffects.playBigWin()
        statusIsWin = true
        statusBanner = "💰 TOWER CASHOUT ${currentMultiplier}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DAMAN TOWER",
                badge = "DAMAN",
                subtitle = "8 Crystal Floors • Choose Safe Tiles & Cashout up to 50x",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "daman_tower_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A0D1C)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TowerRisk.values().forEach { r ->
                    val sel = r == risk
                    Surface(
                        color = if (sel) GoldPrimary else DarkSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !activeClimb) { risk = r }
                    ) {
                        Text(
                            text = "${r.title} (${r.safeCols}/${r.cols})",
                            color = if (sel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            // 8 Floors rendered Top (7) -> Bottom (0)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF11162B)),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (floor in 7 downTo 0) {
                        val isCurrent = activeClimb && floor == currentFloor
                        val choice = revealedChoices[floor]
                        val mult = floorMultiplier(floor)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${mult}x",
                                color = if (isCurrent) GoldPrimary else if (choice?.second == true) NeonGreen else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.width(46.dp)
                            )
                            for (col in 0 until risk.cols) {
                                val pickedHere = choice?.first == col
                                val safeHere = choice?.second == true
                                Surface(
                                    color = when {
                                        pickedHere && safeHere -> NeonGreen.copy(alpha = 0.25f)
                                        pickedHere && !safeHere -> NeonRed.copy(alpha = 0.30f)
                                        isCurrent -> GoldPrimary.copy(alpha = 0.22f)
                                        else -> DarkSurfaceVariant
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (isCurrent) 1.5.dp else 1.dp,
                                        color = when {
                                            pickedHere && safeHere -> NeonGreen
                                            pickedHere && !safeHere -> NeonRed
                                            isCurrent -> GoldPrimary
                                            else -> DarkBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clickable(enabled = isCurrent) { pickTile(floor, col) }
                                        .testTag("daman_tower_tile_${floor}_$col")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = when {
                                                pickedHere && safeHere -> "💎"
                                                pickedHere && !safeHere -> "💣"
                                                isCurrent -> "⬆️"
                                                else -> "▪️"
                                            },
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            if (!activeClimb) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                    selectedChip = selectedChip,
                    onSelectChip = { selectedChip = it }
                )
                Button(
                    onClick = { startClimb() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_tower_start_btn")
                ) {
                    Text("START CLIMB ₹${selectedChip.toInt()} 🏰", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            } else {
                Button(
                    onClick = { cashoutTower() },
                    enabled = currentFloor > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_tower_cashout_btn")
                ) {
                    val winPreview = round((selectedChip * currentMultiplier) * 100.0) / 100.0
                    Text(
                        text = if (currentFloor == 0) "PICK A FLOOR 1 TILE ABOVE!" else "CASHOUT ₹${String.format(Locale.US, "%.2f", winPreview)} (${currentMultiplier}x) 💰",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_TOWER, repository = repository)
        }
    }
}

// =============================================================================
// 4. DAMAN COIN FLIP STREAK (HEADS / TAILS + STREAK CASHOUT)
// =============================================================================
@Composable
fun DamanCoinFlipScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val streakTable = remember { listOf(1.96, 3.85, 7.50, 15.0, 30.0) }
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var activeStreak by remember { mutableStateOf(false) }
    var isFlipping by remember { mutableStateOf(false) }
    var winsInRow by remember { mutableIntStateOf(0) }
    var lastCoinFace by remember { mutableStateOf("HEADS") }
    var spinCount by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val flipAngle by animateFloatAsState(
        targetValue = spinCount * 1080f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "coin_flip"
    )

    fun startCoinSession() {
        if (activeStreak || isFlipping) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Coin Flip."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Coin Flip Entry ₹${selectedChip.toInt()}")) {
            return
        }
        activeStreak = true
        winsInRow = 0
        statusBanner = null
        CasinoSoundEffects.playClick()
    }

    fun flipCoin(pick: String) {
        if (!activeStreak || isFlipping) return
        isFlipping = true
        spinCount += 1
        statusBanner = null

        scope.launch {
            delay(520L)
            val mode = adminConfig.damanCoinFlipOutcomeMode
            val won = when (mode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextBoolean()
            }
            val resultFace = if (won) pick else if (pick == "HEADS") "TAILS" else "HEADS"
            lastCoinFace = resultFace

            if (won) {
                val nextWins = winsInRow + 1
                winsInRow = nextWins
                val mult = streakTable[(nextWins - 1).coerceIn(0, streakTable.lastIndex)]
                CasinoSoundEffects.playBigWin()
                if (nextWins >= streakTable.size) {
                    val payout = round((selectedChip * mult) * 100.0) / 100.0
                    activeStreak = false
                    repository.recordWin(payout, "Coin Flip MAX Streak ${mult}x ($resultFace)")
                    statusIsWin = true
                    statusBanner = "🪙👑 5X STREAK JACKPOT ($resultFace)! Won ₹${String.format(Locale.US, "%.2f", payout)}"
                } else {
                    statusIsWin = true
                    statusBanner = "🪙 $resultFace! Streak $nextWins (${mult}x) — Flip Again or Cashout!"
                }
            } else {
                activeStreak = false
                repository.recordLoss(selectedChip, "Coin Flip Miss ($resultFace)")
                statusIsWin = false
                statusBanner = "💥 Landed $resultFace — Streak Ended! -₹${selectedChip.toInt()}"
            }
            isFlipping = false
        }
    }

    fun cashoutCoin() {
        if (!activeStreak || winsInRow == 0 || isFlipping) return
        val mult = streakTable[(winsInRow - 1).coerceIn(0, streakTable.lastIndex)]
        val payout = round((selectedChip * mult) * 100.0) / 100.0
        activeStreak = false
        repository.recordWin(payout, "Coin Flip Cashout @ ${mult}x ($winsInRow streak)")
        CasinoSoundEffects.playBigWin()
        statusIsWin = true
        statusBanner = "💰 COIN FLIP CASHOUT ${mult}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "COIN FLIP",
                badge = "DAMAN",
                subtitle = "Heads or Tails • Build 5x Streak up to 30x",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "daman_coinflip_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A0D16)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                streakTable.forEachIndexed { idx, mult ->
                    val hit = idx < winsInRow
                    val next = idx == winsInRow && activeStreak
                    Surface(
                        color = when {
                            hit -> NeonGreen.copy(alpha = 0.25f)
                            next -> GoldPrimary
                            else -> DarkSurfaceVariant
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hit) NeonGreen else if (next) Color.White else DarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${mult}x",
                            color = if (next) DarkBackground else if (hit) NeonGreen else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF141826)),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val scaleXFactor = abs(cos(Math.toRadians(flipAngle.toDouble()))).toFloat().coerceAtLeast(0.18f)
                    Box(
                        modifier = Modifier
                            .size(134.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val rx = (size.minDimension * 0.44f) * scaleXFactor
                            val ry = size.minDimension * 0.44f
                            val coinColor = if (lastCoinFace == "HEADS") GoldPrimary else Color(0xFF00E5FF)
                            drawOval(
                                color = coinColor,
                                topLeft = Offset(cx - rx, cy - ry),
                                size = Size(rx * 2f, ry * 2f)
                            )
                            drawOval(
                                color = Color.White.copy(alpha = 0.7f),
                                topLeft = Offset(cx - rx * 0.84f, cy - ry * 0.84f),
                                size = Size(rx * 1.68f, ry * 1.68f),
                                style = Stroke(width = 3f)
                            )
                        }
                        Text(
                            text = if (isFlipping) "✨" else if (lastCoinFace == "HEADS") "👑\nHEADS" else "🦅\nTAILS",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { flipCoin("HEADS") },
                            enabled = activeStreak && !isFlipping,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("daman_coinflip_heads_btn")
                        ) {
                            Text("👑 HEADS", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Button(
                            onClick = { flipCoin("TAILS") },
                            enabled = activeStreak && !isFlipping,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("daman_coinflip_tails_btn")
                        ) {
                            Text("🦅 TAILS", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            if (!activeStreak) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                    selectedChip = selectedChip,
                    onSelectChip = { selectedChip = it }
                )
                Button(
                    onClick = { startCoinSession() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_coinflip_start_btn")
                ) {
                    Text("START COIN FLIP ₹${selectedChip.toInt()} 🪙", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            } else {
                val curMult = if (winsInRow > 0) streakTable[winsInRow - 1] else 1.0
                Button(
                    onClick = { cashoutCoin() },
                    enabled = winsInRow > 0 && !isFlipping,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("daman_coinflip_cashout_btn")
                ) {
                    val winPreview = round((selectedChip * curMult) * 100.0) / 100.0
                    Text(
                        text = if (winsInRow == 0) "PICK HEADS OR TAILS TO FLIP!" else "CASHOUT ₹${String.format(Locale.US, "%.2f", winPreview)} (${curMult}x) 💰",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_COIN_FLIP, repository = repository)
        }
    }
}
