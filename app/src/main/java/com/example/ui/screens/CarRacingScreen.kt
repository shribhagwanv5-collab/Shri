package com.example.ui.screens

import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.pow
import kotlin.random.Random

private enum class CarCrashStage {
    WAITING_BETS, RACING, CRASHED
}

private data class CarRaceHistoryItem(
    val multiplier: Double,
    val roundId: Int
)

private data class CarSimulatedRacer(
    val name: String,
    val carEmoji: String,
    val bet: Double,
    val targetCashout: Double
)

private val CAR_RACER_NAMES = listOf(
    "rohit_gt_99", "karan_f1", "amit_turbo_7", "vicky_lambo", "priya_drift",
    "rahul_speed", "deepak_ferrari", "ajay_nitro_8", "suraj_racer", "manish_vip"
)

@Composable
fun CarRacingScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    // Aviator-style Game Engine State
    var stage by remember { mutableStateOf(CarCrashStage.WAITING_BETS) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.00) }
    var roundNumber by remember { mutableIntStateOf(101) }

    // Dual Betting States (Just like Aviator Bet 1 & Bet 2)
    var betInput1 by remember { mutableStateOf(50.0) }
    var activeBet1 by remember { mutableStateOf<Double?>(null) }
    var wonAmount1 by remember { mutableStateOf<Double?>(null) }
    var cashedMult1 by remember { mutableStateOf<Double?>(null) }

    var betInput2 by remember { mutableStateOf(100.0) }
    var activeBet2 by remember { mutableStateOf<Double?>(null) }
    var wonAmount2 by remember { mutableStateOf<Double?>(null) }
    var cashedMult2 by remember { mutableStateOf<Double?>(null) }

    // Queued next-round bets
    var queuedBet1 by remember { mutableStateOf<Double?>(null) }
    var queuedBet2 by remember { mutableStateOf<Double?>(null) }

    // Auto-Cashout Selector for Bet 1
    var autoCashoutTarget by remember { mutableStateOf<Double?>(null) }

    // Result Feedback Banner (Win / Loss on screen)
    var resultPopupText by remember { mutableStateOf<String?>(null) }
    var resultPopupIsWin by remember { mutableStateOf(true) }

    // Crash History Strip (newest first)
    var crashHistory by remember {
        mutableStateOf(
            listOf(
                CarRaceHistoryItem(3.48, 100),
                CarRaceHistoryItem(1.19, 99),
                CarRaceHistoryItem(8.75, 98),
                CarRaceHistoryItem(2.14, 97),
                CarRaceHistoryItem(1.06, 96),
                CarRaceHistoryItem(4.60, 95),
                CarRaceHistoryItem(12.40, 94),
                CarRaceHistoryItem(1.78, 93)
            )
        )
    }

    // Simulated live racers per round
    var liveRacers by remember {
        mutableStateOf(
            CAR_RACER_NAMES.take(6).map { name ->
                CarSimulatedRacer(
                    name = name,
                    carEmoji = listOf("🏎️", "🏁", "🚘", "⚡").random(),
                    bet = listOf(100.0, 200.0, 500.0, 1000.0, 2500.0).random(),
                    targetCashout = (120..650).random() / 100.0
                )
            }
        )
    }

    // Keep latest adminConfig reference inside LaunchedEffect loop
    val latestCarMode by rememberUpdatedState(adminConfig.carRacingOutcomeMode)
    val latestAdminWins by rememberUpdatedState(adminConfig.carRacingPlayerWins)

    fun cashOutSlot(slot: Int, atMult: Double) {
        if (stage != CarCrashStage.RACING) return
        if (slot == 1 && activeBet1 != null && wonAmount1 == null) {
            val bet = activeBet1!!
            val win = bet * atMult
            wonAmount1 = win
            cashedMult1 = atMult
            repository.recordWin(win, "Nitro Car Crash Cashout @ ${String.format("%.2f", atMult)}x")
            resultPopupIsWin = true
            resultPopupText = "🎉 Congratulations! आपने ₹${String.format("%.2f", win)} जीता! (${String.format("%.2f", atMult)}x)"
        } else if (slot == 2 && activeBet2 != null && wonAmount2 == null) {
            val bet = activeBet2!!
            val win = bet * atMult
            wonAmount2 = win
            cashedMult2 = atMult
            repository.recordWin(win, "Nitro Car Crash Bet 2 @ ${String.format("%.2f", atMult)}x")
            resultPopupIsWin = true
            resultPopupText = "🎉 Congratulations! आपने ₹${String.format("%.2f", win)} जीता! (${String.format("%.2f", atMult)}x)"
        }
    }

    // Continuous Aviator-Style Round Loop
    LaunchedEffect(Unit) {
        while (isActive) {
            // 1. WAITING PHASE (5 seconds countdown)
            stage = CarCrashStage.WAITING_BETS
            multiplier = 1.00
            wonAmount1 = null
            wonAmount2 = null
            cashedMult1 = null
            cashedMult2 = null

            // Convert queued bets into active bets
            queuedBet1?.let { q ->
                if (activeBet1 == null) {
                    activeBet1 = q
                }
                queuedBet1 = null
            }
            queuedBet2?.let { q ->
                if (activeBet2 == null) {
                    activeBet2 = q
                }
                queuedBet2 = null
            }

            // Refresh simulated racers
            liveRacers = CAR_RACER_NAMES.shuffled().take(6).map { name ->
                CarSimulatedRacer(
                    name = name,
                    carEmoji = listOf("🏎️", "🏁", "🚘", "⚡").random(),
                    bet = listOf(50.0, 100.0, 250.0, 500.0, 1000.0, 2000.0).random(),
                    targetCashout = (115..750).random() / 100.0
                )
            }

            for (sec in 5 downTo 1) {
                countdown = sec
                delay(1000)
            }

            // 2. RACING PHASE (Exponential Rising Multiplier just like Aviator)
            stage = CarCrashStage.RACING
            resultPopupText = null

            // Determine crash point respecting Admin Panel YES / NO / FAIR
            val mode = latestCarMode.ifBlank { if (latestAdminWins) "PLAYER_WIN" else "HOUSE_WIN" }
            val targetCrash = when (mode) {
                "PLAYER_WIN" -> Random.nextDouble(4.50, 18.50)
                "HOUSE_WIN" -> {
                    val playerHasBet = (activeBet1 != null || activeBet2 != null)
                    if (playerHasBet) {
                        Random.nextDouble(1.04, 1.19)
                    } else {
                        if (Random.nextDouble() < 0.45) Random.nextDouble(1.08, 1.85)
                        else Random.nextDouble(1.90, 6.20)
                    }
                }
                else -> {
                    val r = Random.nextDouble()
                    when {
                        r < 0.35 -> Random.nextDouble(1.15, 1.95)
                        r < 0.80 -> Random.nextDouble(1.95, 4.80)
                        else -> Random.nextDouble(4.80, 14.0)
                    }
                }
            }

            var elapsedTicks = 0
            while (multiplier < targetCrash && isActive) {
                delay(55)
                elapsedTicks++
                val nextMult = 1.0 + (elapsedTicks * 0.015).pow(1.38)
                multiplier = minOf(nextMult, targetCrash)

                // Check Auto-Cashout on Bet 1
                val autoTarget = autoCashoutTarget
                if (autoTarget != null && activeBet1 != null && wonAmount1 == null && multiplier >= autoTarget) {
                    cashOutSlot(1, autoTarget)
                }

                if (multiplier >= targetCrash) break
            }

            // 3. CRASHED PHASE
            multiplier = targetCrash
            stage = CarCrashStage.CRASHED

            // Record losses for un-cashed bets
            val lost1 = if (activeBet1 != null && wonAmount1 == null) activeBet1!! else 0.0
            val lost2 = if (activeBet2 != null && wonAmount2 == null) activeBet2!! else 0.0
            val totalLost = lost1 + lost2
            if (totalLost > 0.0) {
                repository.recordLoss(totalLost, "Nitro Car Crash @ ${String.format("%.2f", targetCrash)}x")
                if (wonAmount1 == null && wonAmount2 == null) {
                    resultPopupIsWin = false
                    resultPopupText = "😔 Crash @ ${String.format("%.2f", targetCrash)}x! आपने ₹${String.format("%.0f", totalLost)} हारा!"
                }
            }

            crashHistory = listOf(CarRaceHistoryItem(targetCrash, roundNumber)) + crashHistory.take(19)
            roundNumber++

            delay(2800)
            activeBet1 = null
            activeBet2 = null
        }
    }

    val isElectricPhase = stage == CarCrashStage.RACING && multiplier >= 1.50
    val isGoldPhase = stage == CarCrashStage.RACING && multiplier >= 3.00
    val trackAccent = when {
        stage == CarCrashStage.CRASHED -> NeonRed
        isGoldPhase -> GoldPrimary
        isElectricPhase -> Color(0xFF00E5FF)
        else -> NeonGreen
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Header Bar
        Surface(color = DarkSurface, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = "Nitro Car Crash",
                            tint = GoldPrimary,
                            modifier = Modifier.padding(6.dp).size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "NITRO CAR CRASH",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = trackAccent,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = "Aviator-Style Multiplier • Cashout Anytime",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                        )
                    }
                }

                // Wallet Balance Pill
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable { onNavigateToWallet() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "₹${String.format("%.2f", walletBalance)}",
                            color = TextGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }

        // Top Last Crash Multipliers Strip (Just like Aviator!)
        Surface(
            color = Color(0xFF090D15),
            border = BorderStroke(0.8.dp, DarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFF1B2333),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(NeonGreen)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("HISTORY", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(crashHistory) { item ->
                        val pillColor = when {
                            item.multiplier >= 5.0 -> RoyalViolet
                            item.multiplier >= 2.0 -> GoldPrimary
                            else -> Color(0xFF2979FF)
                        }
                        Surface(
                            color = pillColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${String.format("%.2f", item.multiplier)}x",
                                color = pillColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main Scrollable Arena
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // =====================================================================
            // AVIATOR-STYLE RACING TRACK & MULTIPLIER VIEWPORT
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF070A10)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    Brush.verticalGradient(listOf(trackAccent.copy(alpha = 0.7f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(245.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    // Exponential Highway Curve Canvas
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Subtle Highway Speed Grid Lines
                        for (i in 1..4) {
                            val y = h * (i / 5f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.05f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        for (i in 1..5) {
                            val x = w * (i / 6f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.04f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        if (stage == CarCrashStage.RACING || stage == CarCrashStage.CRASHED) {
                            val progress = ((multiplier - 1.0) / 4.2).coerceIn(0.08, 0.90).toFloat()
                            val endX = w * progress
                            val endY = h - (h * progress * 0.82f)

                            val trailPath = Path().apply {
                                moveTo(24f, h - 22f)
                                quadraticTo(w * 0.34f, h - 22f, endX, endY)
                            }
                            val fillPath = Path().apply {
                                moveTo(24f, h - 22f)
                                quadraticTo(w * 0.34f, h - 22f, endX, endY)
                                lineTo(endX, h - 22f)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    listOf(trackAccent.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = trailPath,
                                color = trackAccent,
                                style = Stroke(width = 4.dp.toPx())
                            )

                            // Glowing Supercar Exhaust Beacon at Tip
                            drawCircle(
                                color = trackAccent.copy(alpha = 0.35f),
                                radius = 18.dp.toPx(),
                                center = Offset(endX, endY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 7.dp.toPx(),
                                center = Offset(endX, endY)
                            )
                        }
                    }

                    // Top-Left Round Tag + Auto Cashout Tag
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = DarkSurface.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DarkBorder)
                        ) {
                            Text(
                                text = "ROUND #$roundNumber",
                                color = TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = DarkSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, trackAccent.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = autoCashoutTarget?.let { "AUTO @ ${it}x ⚡" } ?: "TURBO NITRO ENGINE",
                                color = trackAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Center Live Multiplier / Countdown Overlay
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (stage) {
                            CarCrashStage.WAITING_BETS -> {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "RACE STARTS IN",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                                Text(
                                    text = "${countdown}s",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        color = GoldPrimary
                                    )
                                )
                                Text(
                                    text = "Place bets & tap Cashout before Car Crashes!",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }

                            CarCrashStage.RACING -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🏎️💨", fontSize = 28.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "FULL THROTTLE",
                                        color = trackAccent,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                                Text(
                                    text = "${String.format("%.2f", multiplier)}x",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        color = if (isGoldPhase) GoldLight else if (isElectricPhase) Color(0xFF00E5FF) else Color.White
                                    )
                                )
                            }

                            CarCrashStage.CRASHED -> {
                                Text("💥 CRASHED! 💥", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 1.5.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "@ ${String.format("%.2f", multiplier)}x",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        color = NeonRed
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Win / Loss Result Notification Card on Screen
            if (resultPopupText != null) {
                Surface(
                    color = if (resultPopupIsWin) Color(0xFF143A1C) else Color(0xFF3A141A),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, if (resultPopupIsWin) NeonGreen else NeonRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resultPopupText ?: "",
                        color = if (resultPopupIsWin) NeonGreen else Color(0xFFFF8A80),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Auto-Cashout Quick Selector Strip
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("AUTO CASHOUT:", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(null, 1.5, 2.0, 3.0, 5.0).forEach { target ->
                            val selected = autoCashoutTarget == target
                            Surface(
                                color = if (selected) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (selected) GoldLight else DarkBorder),
                                modifier = Modifier.clickable { autoCashoutTarget = target }
                            ) {
                                Text(
                                    text = target?.let { "${it}x" } ?: "OFF",
                                    color = if (selected) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // =====================================================================
            // DUAL AVIATOR-STYLE RACE BET PANELS (BET 1 & BET 2)
            // =====================================================================
            CarCrashBetCard(
                title = "RACE BET 1 (दांव 1)",
                betAmount = betInput1,
                onAmountChange = { betInput1 = it },
                activeBet = activeBet1,
                queuedBet = queuedBet1,
                wonAmount = wonAmount1,
                cashedMult = cashedMult1,
                stage = stage,
                multiplier = multiplier,
                walletBalance = walletBalance,
                accentColor = GoldPrimary,
                onPlaceBet = { amt ->
                    val ok = repository.deductBetAmount(amt, "Nitro Car Crash Bet 1")
                    if (ok) {
                        if (stage == CarCrashStage.WAITING_BETS) activeBet1 = amt else queuedBet1 = amt
                        resultPopupText = null
                    } else {
                        resultPopupIsWin = false
                        resultPopupText = "Insufficient balance! Please add money in Wallet."
                    }
                },
                onCancelBet = {
                    val refund = activeBet1 ?: queuedBet1 ?: 0.0
                    if (refund > 0.0) {
                        repository.recordWin(refund, "Nitro Car Crash Bet 1 Refund")
                    }
                    activeBet1 = null
                    queuedBet1 = null
                },
                onCashOut = { cashOutSlot(1, multiplier) }
            )

            CarCrashBetCard(
                title = "RACE BET 2 (दांव 2)",
                betAmount = betInput2,
                onAmountChange = { betInput2 = it },
                activeBet = activeBet2,
                queuedBet = queuedBet2,
                wonAmount = wonAmount2,
                cashedMult = cashedMult2,
                stage = stage,
                multiplier = multiplier,
                walletBalance = walletBalance,
                accentColor = Color(0xFF00E5FF),
                onPlaceBet = { amt ->
                    val ok = repository.deductBetAmount(amt, "Nitro Car Crash Bet 2")
                    if (ok) {
                        if (stage == CarCrashStage.WAITING_BETS) activeBet2 = amt else queuedBet2 = amt
                        resultPopupText = null
                    } else {
                        resultPopupIsWin = false
                        resultPopupText = "Insufficient balance! Please add money in Wallet."
                    }
                },
                onCancelBet = {
                    val refund = activeBet2 ?: queuedBet2 ?: 0.0
                    if (refund > 0.0) {
                        repository.recordWin(refund, "Nitro Car Crash Bet 2 Refund")
                    }
                    activeBet2 = null
                    queuedBet2 = null
                },
                onCashOut = { cashOutSlot(2, multiplier) }
            )

            // Live Racers Table
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NeonGreen))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("LIVE RACERS ON TRACK", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Text("Round #$roundNumber", color = TextSecondary, fontSize = 10.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    liveRacers.forEach { racer ->
                        val cashedOut = (stage == CarCrashStage.RACING || stage == CarCrashStage.CRASHED) &&
                            multiplier >= racer.targetCashout &&
                            (stage == CarCrashStage.RACING || racer.targetCashout <= multiplier)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${racer.carEmoji} ${racer.name}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.3f))
                            Text("₹${racer.bet.toInt()}", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                            Text(
                                text = if (cashedOut) "${String.format("%.2f", racer.targetCashout)}x" else if (stage == CarCrashStage.CRASHED) "CRASHED" else "RACING",
                                color = if (cashedOut) NeonGreen else if (stage == CarCrashStage.CRASHED) NeonRed else GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(0.9f),
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = if (cashedOut) "+₹${(racer.bet * racer.targetCashout).toInt()}" else "—",
                                color = if (cashedOut) NeonGreen else TextMuted,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(0.9f),
                                textAlign = TextAlign.End
                            )
                        }
                        HorizontalDivider(color = DarkBorder.copy(alpha = 0.4f), thickness = 0.5.dp)
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.CAR_RACING,
                repository = repository
            )
        }
    }
}

@Composable
private fun CarCrashBetCard(
    title: String,
    betAmount: Double,
    onAmountChange: (Double) -> Unit,
    activeBet: Double?,
    queuedBet: Double?,
    wonAmount: Double?,
    cashedMult: Double?,
    stage: CarCrashStage,
    multiplier: Double,
    walletBalance: Double,
    accentColor: Color,
    onPlaceBet: (Double) -> Unit,
    onCancelBet: () -> Unit,
    onCashOut: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.2.dp,
            if (activeBet != null && wonAmount == null) NeonGreen.copy(alpha = 0.7f) else accentColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = accentColor, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 0.8.sp)
                when {
                    wonAmount != null -> Text(
                        "WON ₹${String.format("%.2f", wonAmount)} @ ${String.format("%.2f", cashedMult ?: 1.0)}x",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                    activeBet != null -> Text("LIVE BET: ₹${activeBet.toInt()}", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    queuedBet != null -> Text("QUEUED NEXT: ₹${queuedBet.toInt()}", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Amount Stepper + Primary Action Button Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Stepper
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkCardSurface)
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onAmountChange((betAmount - 10.0).coerceAtLeast(10.0)) },
                        enabled = activeBet == null && queuedBet == null,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "₹${betAmount.toInt()}",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                    IconButton(
                        onClick = { onAmountChange((betAmount + 10.0).coerceAtMost(10000.0)) },
                        enabled = activeBet == null && queuedBet == null,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }

                // Aviator-style Main Bet / Cancel / Cashout CTA Button
                val canCashOut = stage == CarCrashStage.RACING && activeBet != null && wonAmount == null
                val canCancel = (stage == CarCrashStage.WAITING_BETS && activeBet != null) || queuedBet != null
                val currentCashoutVal = (activeBet ?: 0.0) * multiplier

                Button(
                    onClick = {
                        when {
                            canCashOut -> onCashOut()
                            canCancel -> onCancelBet()
                            else -> onPlaceBet(betAmount)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            canCashOut -> GoldPrimary
                            canCancel -> NeonRed
                            else -> NeonGreen
                        }
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("car_crash_${title.lowercase().replace(" ", "_")}_btn")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                canCashOut -> "CASHOUT ₹${String.format("%.0f", currentCashoutVal)}"
                                canCancel -> "CANCEL BET"
                                wonAmount != null -> "CASHED OUT ✅"
                                stage == CarCrashStage.RACING -> "BET NEXT ROUND"
                                else -> "PLACE BET ₹${betAmount.toInt()}"
                            },
                            color = if (canCancel) Color.White else DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Chips Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(10.0, 50.0, 100.0, 500.0, 1000.0).forEach { chip ->
                    Surface(
                        color = if (betAmount == chip) accentColor.copy(alpha = 0.25f) else DarkCardSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (betAmount == chip) accentColor else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = activeBet == null && queuedBet == null) { onAmountChange(chip) }
                    ) {
                        Text(
                            text = "₹${chip.toInt()}",
                            color = if (betAmount == chip) accentColor else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 5.dp)
                        )
                    }
                }
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = activeBet == null && queuedBet == null && walletBalance >= 10.0) {
                            onAmountChange(walletBalance.toInt().toDouble().coerceAtLeast(10.0))
                        }
                ) {
                    Text(
                        text = "ALL",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
            }
        }
    }
}
