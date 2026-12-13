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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.ProvablyFairModal
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

private enum class CarCrashStage {
    WAITING_BETS, RACING, CRASHED
}

private data class CarRaceHistoryItem(
    val multiplier: Double,
    val roundId: Int,
    val serverSeed: String = "51club_car_seed_${roundId}"
)

private data class CarSimulatedRacer(
    val name: String,
    val carEmoji: String,
    val bet: Double,
    val targetCashout: Double
)

private data class CarMyBetRecord(
    val roundId: Int,
    val bet: Double,
    val cashoutMult: Double?,
    val wonAmount: Double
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

    // Aviator-Style Car Racing Engine State
    var stage by remember { mutableStateOf(CarCrashStage.WAITING_BETS) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.00) }
    var roundNumber by remember { mutableIntStateOf(201) }

    // Dual Betting Slots (Just like Aviator Bet 1 & Bet 2)
    var betInput1 by remember { mutableStateOf(50.0) }
    var activeBet1 by remember { mutableStateOf<Double?>(null) }
    var wonAmount1 by remember { mutableStateOf<Double?>(null) }
    var cashedMult1 by remember { mutableStateOf<Double?>(null) }
    var queuedBet1 by remember { mutableStateOf<Double?>(null) }
    var autoBet1Enabled by remember { mutableStateOf(false) }
    var autoCashoutTarget1 by remember { mutableStateOf<Double?>(null) }

    var betInput2 by remember { mutableStateOf(100.0) }
    var activeBet2 by remember { mutableStateOf<Double?>(null) }
    var wonAmount2 by remember { mutableStateOf<Double?>(null) }
    var cashedMult2 by remember { mutableStateOf<Double?>(null) }
    var queuedBet2 by remember { mutableStateOf<Double?>(null) }
    var autoBet2Enabled by remember { mutableStateOf(false) }
    var autoCashoutTarget2 by remember { mutableStateOf<Double?>(null) }

    // Result Banner
    var resultPopupText by remember { mutableStateOf<String?>(null) }
    var resultPopupIsWin by remember { mutableStateOf(true) }

    // Lobby Tabs: 0 = ALL BETS, 1 = MY BETS, 2 = TOP WINS
    var lobbyTab by remember { mutableIntStateOf(0) }
    var myRoundRecords by remember { mutableStateOf<List<CarMyBetRecord>>(emptyList()) }

    // Provably Fair Modal State
    var showProvablyFairModal by remember { mutableStateOf(false) }
    var selectedFairItem by remember { mutableStateOf<CarRaceHistoryItem?>(null) }

    // Crash History Strip (newest first)
    var crashHistory by remember {
        mutableStateOf(
            listOf(
                CarRaceHistoryItem(4.12, 200),
                CarRaceHistoryItem(1.24, 199),
                CarRaceHistoryItem(9.85, 198),
                CarRaceHistoryItem(2.38, 197),
                CarRaceHistoryItem(1.09, 196),
                CarRaceHistoryItem(6.15, 195),
                CarRaceHistoryItem(14.20, 194),
                CarRaceHistoryItem(1.66, 193)
            )
        )
    }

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

    // Highway scrolling animation
    val infiniteTransition = rememberInfiniteTransition(label = "car_aviator_track")
    val roadOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "road_scroll"
    )
    val flamePulse by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nitro_flame"
    )

    // Latest Admin Config hooks inside continuous loop
    val latestCarMode by rememberUpdatedState(adminConfig.carRacingOutcomeMode)
    val latestAdminWins by rememberUpdatedState(adminConfig.carRacingPlayerWins)
    val latestForcedCrash by rememberUpdatedState(adminConfig.carRacingForcedCrash)
    val latestAutoKill by rememberUpdatedState(adminConfig.autoKillPlayer)

    fun cashOutSlot(slot: Int, atMult: Double) {
        if (stage != CarCrashStage.RACING) return
        if (slot == 1 && activeBet1 != null && wonAmount1 == null) {
            val bet = activeBet1!!
            val win = bet * atMult
            wonAmount1 = win
            cashedMult1 = atMult
            repository.recordWin(win, "Car Racing Aviator Cashout @ ${String.format(Locale.US, "%.2f", atMult)}x")
            myRoundRecords = (listOf(CarMyBetRecord(roundNumber, bet, atMult, win)) + myRoundRecords).take(30)
            resultPopupIsWin = true
            resultPopupText = "🎉 CASHOUT! आपने ₹${String.format(Locale.US, "%.2f", win)} जीता (${String.format(Locale.US, "%.2f", atMult)}x)"
        } else if (slot == 2 && activeBet2 != null && wonAmount2 == null) {
            val bet = activeBet2!!
            val win = bet * atMult
            wonAmount2 = win
            cashedMult2 = atMult
            repository.recordWin(win, "Car Racing Aviator Bet 2 @ ${String.format(Locale.US, "%.2f", atMult)}x")
            myRoundRecords = (listOf(CarMyBetRecord(roundNumber, bet, atMult, win)) + myRoundRecords).take(30)
            resultPopupIsWin = true
            resultPopupText = "🎉 CASHOUT! आपने ₹${String.format(Locale.US, "%.2f", win)} जीता (${String.format(Locale.US, "%.2f", atMult)}x)"
        }
    }

    // Continuous Aviator-Style Round Loop
    LaunchedEffect(Unit) {
        while (isActive) {
            stage = CarCrashStage.WAITING_BETS
            multiplier = 1.00
            wonAmount1 = null
            wonAmount2 = null
            cashedMult1 = null
            cashedMult2 = null

            // Auto-Bet Placement if enabled
            if (autoBet1Enabled && activeBet1 == null && queuedBet1 == null) {
                if (repository.deductBetAmount(betInput1, "Car Racing Aviator Auto-Bet 1")) {
                    activeBet1 = betInput1
                }
            }
            if (autoBet2Enabled && activeBet2 == null && queuedBet2 == null) {
                if (repository.deductBetAmount(betInput2, "Car Racing Aviator Auto-Bet 2")) {
                    activeBet2 = betInput2
                }
            }

            // Convert queued next-round bets into active bets
            queuedBet1?.let { q ->
                if (activeBet1 == null) activeBet1 = q
                queuedBet1 = null
            }
            queuedBet2?.let { q ->
                if (activeBet2 == null) activeBet2 = q
                queuedBet2 = null
            }

            liveRacers = CAR_RACER_NAMES.shuffled().take(6).map { name ->
                CarSimulatedRacer(
                    name = name,
                    carEmoji = listOf("🏎️", "🏁", "🚘", "⚡").random(),
                    bet = listOf(50.0, 100.0, 250.0, 500.0, 1000.0, 2500.0).random(),
                    targetCashout = (115..780).random() / 100.0
                )
            }

            for (sec in 5 downTo 1) {
                countdown = sec
                delay(1000)
            }

            // 2. RACING PHASE
            stage = CarCrashStage.RACING
            resultPopupText = null

            val forcedCrash = latestForcedCrash
            val mode = latestCarMode.ifBlank { if (latestAdminWins) "PLAYER_WIN" else "HOUSE_WIN" }
            val targetCrash = when {
                forcedCrash != null && forcedCrash >= 1.01 -> forcedCrash
                mode == "PLAYER_WIN" -> Random.nextDouble(4.50, 18.50)
                mode == "RANDOM_STEALTH" -> {
                    val playerHasBet = (activeBet1 != null || activeBet2 != null)
                    val minAuto = listOfNotNull(autoCashoutTarget1, autoCashoutTarget2).minOrNull()
                    if (playerHasBet) {
                        if (minAuto != null && minAuto > 1.24) {
                            val cap = (minAuto - 0.06).coerceIn(1.16, 2.25)
                            Random.nextDouble(1.07, cap)
                        } else {
                            val r = Random.nextDouble()
                            when {
                                r < 0.45 -> Random.nextDouble(1.06, 1.32)
                                r < 0.85 -> Random.nextDouble(1.33, 1.82)
                                else -> Random.nextDouble(1.02, 1.14)
                            }
                        }
                    } else {
                        val r = Random.nextDouble()
                        when {
                            r < 0.35 -> Random.nextDouble(1.18, 2.15)
                            r < 0.78 -> Random.nextDouble(2.15, 5.60)
                            else -> Random.nextDouble(5.60, 11.40)
                        }
                    }
                }
                mode == "HOUSE_WIN" -> {
                    val playerHasBet = (activeBet1 != null || activeBet2 != null)
                    if (playerHasBet || latestAutoKill) {
                        if (playerHasBet) Random.nextDouble(1.04, 1.19)
                        else Random.nextDouble(1.10, 3.80)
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

                autoCashoutTarget1?.let { t1 ->
                    if (activeBet1 != null && wonAmount1 == null && multiplier >= t1) {
                        cashOutSlot(1, t1)
                    }
                }
                autoCashoutTarget2?.let { t2 ->
                    if (activeBet2 != null && wonAmount2 == null && multiplier >= t2) {
                        cashOutSlot(2, t2)
                    }
                }

                if (multiplier >= targetCrash) break
            }

            // 3. CRASHED PHASE
            multiplier = targetCrash
            stage = CarCrashStage.CRASHED

            val lost1 = if (activeBet1 != null && wonAmount1 == null) activeBet1!! else 0.0
            val lost2 = if (activeBet2 != null && wonAmount2 == null) activeBet2!! else 0.0
            if (lost1 > 0.0) {
                myRoundRecords = (listOf(CarMyBetRecord(roundNumber, lost1, null, 0.0)) + myRoundRecords).take(30)
            }
            if (lost2 > 0.0) {
                myRoundRecords = (listOf(CarMyBetRecord(roundNumber, lost2, null, 0.0)) + myRoundRecords).take(30)
            }
            val totalLost = lost1 + lost2
            if (totalLost > 0.0) {
                repository.recordLoss(totalLost, "Car Racing Aviator Crash @ ${String.format(Locale.US, "%.2f", targetCrash)}x")
                if (wonAmount1 == null && wonAmount2 == null) {
                    resultPopupIsWin = false
                    resultPopupText = "💥 Car Crashed @ ${String.format(Locale.US, "%.2f", targetCrash)}x! आपने ₹${String.format(Locale.US, "%.0f", totalLost)} हारा!"
                }
            }

            crashHistory = listOf(CarRaceHistoryItem(targetCrash, roundNumber)) + crashHistory.take(19)
            roundNumber++

            delay(2600)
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
    val liveKmh = when (stage) {
        CarCrashStage.WAITING_BETS -> 0
        CarCrashStage.CRASHED -> 0
        CarCrashStage.RACING -> (110 + (multiplier - 1.0) * 140).toInt().coerceIn(110, 498)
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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("car_racing_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    GameLogoBadge(
                        type = GameLogoType.CAR_RACING,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "CAR RACING AVIATOR",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = trackAccent,
                                letterSpacing = 0.6.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Nitro Supercar Crash • Cashout Anytime",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Provably Fair Badge Button
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clickable {
                            selectedFairItem = crashHistory.firstOrNull()
                            showProvablyFairModal = true
                        }
                        .testTag("car_racing_fair_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Provably Fair SHA-256",
                            tint = EmeraldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("FAIR", color = EmeraldAccent, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    }
                }

                // Wallet Balance Pill
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clickable { onNavigateToWallet() }
                        .testTag("car_racing_wallet_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "₹${String.format(Locale.US, "%.2f", walletBalance)}",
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

        // Top Last Crash Multipliers Strip (Clickable -> Provably Fair)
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
                        Text("ROUNDS", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Black)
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
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable {
                                selectedFairItem = item
                                showProvablyFairModal = true
                            }
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.2f", item.multiplier)}x",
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
            // AVIATOR-STYLE ANIMATED SUPERCAR & HIGHWAY CURVE VIEWPORT
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF060910)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    Brush.verticalGradient(listOf(trackAccent.copy(alpha = 0.8f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
                    .testTag("car_racing_aviator_viewport")
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Deep Neon Sky & Highway Horizon
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF070B16),
                                    Color(0xFF0C1426),
                                    Color(0xFF141824)
                                )
                            )
                        )

                        // Speed grid lines
                        for (i in 1..4) {
                            val y = h * (i / 5f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.05f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        for (i in 1..6) {
                            val x = w * (i / 7f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.04f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Scrolling Asphalt Highway Strip along bottom
                        val roadTop = h - 32.dp.toPx()
                        drawRect(
                            color = Color(0xFF151923),
                            topLeft = Offset(0f, roadTop),
                            size = Size(w, 32.dp.toPx())
                        )
                        drawLine(
                            color = trackAccent.copy(alpha = 0.6f),
                            start = Offset(0f, roadTop),
                            end = Offset(w, roadTop),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        val dashSpacing = 44.dp.toPx()
                        val shift = if (stage == CarCrashStage.RACING) roadOffset * dashSpacing else 0f
                        var dx = -shift
                        while (dx < w + dashSpacing) {
                            drawRoundRect(
                                color = Color(0xFFFFD54F).copy(alpha = 0.65f),
                                topLeft = Offset(dx, roadTop + 14.dp.toPx()),
                                size = Size(20.dp.toPx(), 3.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                            dx += dashSpacing
                        }

                        if (stage == CarCrashStage.RACING || stage == CarCrashStage.CRASHED) {
                            val progress = ((multiplier - 1.0) / 4.2).coerceIn(0.08, 0.87).toFloat()
                            val endX = w * progress
                            val endY = (h - 32.dp.toPx()) - ((h - 68.dp.toPx()) * progress * 0.90f)

                            val trailPath = Path().apply {
                                moveTo(20f, h - 32.dp.toPx())
                                quadraticTo(w * 0.34f, h - 32.dp.toPx(), endX, endY)
                            }
                            val fillPath = Path().apply {
                                moveTo(20f, h - 32.dp.toPx())
                                quadraticTo(w * 0.34f, h - 32.dp.toPx(), endX, endY)
                                lineTo(endX, h - 32.dp.toPx())
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    listOf(trackAccent.copy(alpha = 0.30f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = trailPath,
                                color = trackAccent,
                                style = Stroke(width = 4.dp.toPx())
                            )

                            if (stage == CarCrashStage.RACING) {
                                val carAngle = (-22f * progress).coerceIn(-24f, -4f)
                                rotate(degrees = carAngle, pivot = Offset(endX, endY)) {
                                    // Headlight Cone
                                    val beamPath = Path().apply {
                                        moveTo(endX + 24.dp.toPx(), endY - 4.dp.toPx())
                                        lineTo(endX + 74.dp.toPx(), endY - 22.dp.toPx())
                                        lineTo(endX + 74.dp.toPx(), endY + 12.dp.toPx())
                                        close()
                                    }
                                    drawPath(
                                        path = beamPath,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0x66FFF59D), Color.Transparent),
                                            startX = endX + 24.dp.toPx(),
                                            endX = endX + 74.dp.toPx()
                                        )
                                    )

                                    // Dynamic Nitro Flame Exhaust Jet
                                    val flameLen = (18.dp.toPx() * flamePulse)
                                    val flamePath = Path().apply {
                                        moveTo(endX - 24.dp.toPx(), endY - 4.dp.toPx())
                                        lineTo(endX - 24.dp.toPx() - flameLen, endY)
                                        lineTo(endX - 24.dp.toPx(), endY + 4.dp.toPx())
                                        close()
                                    }
                                    drawPath(path = flamePath, color = Color(0xFFFF6D00))
                                    drawCircle(
                                        color = Color(0xFF00E5FF).copy(alpha = 0.6f),
                                        radius = 6.dp.toPx(),
                                        center = Offset(endX - 24.dp.toPx(), endY)
                                    )

                                    // Supercar Aerodynamic Body
                                    val chassisPath = Path().apply {
                                        moveTo(endX - 24.dp.toPx(), endY + 4.dp.toPx())
                                        lineTo(endX - 22.dp.toPx(), endY - 7.dp.toPx())
                                        lineTo(endX - 8.dp.toPx(), endY - 12.dp.toPx())
                                        lineTo(endX + 12.dp.toPx(), endY - 10.dp.toPx())
                                        lineTo(endX + 26.dp.toPx(), endY - 2.dp.toPx())
                                        lineTo(endX + 26.dp.toPx(), endY + 4.dp.toPx())
                                        close()
                                    }
                                    drawPath(path = chassisPath, color = trackAccent)

                                    // Rear Spoiler
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(endX - 23.dp.toPx(), endY - 12.dp.toPx()),
                                        end = Offset(endX - 16.dp.toPx(), endY - 12.dp.toPx()),
                                        strokeWidth = 2.5.dp.toPx()
                                    )

                                    // Tinted Cockpit Glass
                                    val glassPath = Path().apply {
                                        moveTo(endX - 6.dp.toPx(), endY - 9.dp.toPx())
                                        lineTo(endX + 10.dp.toPx(), endY - 8.dp.toPx())
                                        lineTo(endX + 16.dp.toPx(), endY - 3.dp.toPx())
                                        lineTo(endX - 6.dp.toPx(), endY - 3.dp.toPx())
                                        close()
                                    }
                                    drawPath(path = glassPath, color = Color(0xFF0F172A))

                                    // Racing Wheels
                                    drawCircle(color = Color.Black, radius = 5.5.dp.toPx(), center = Offset(endX - 13.dp.toPx(), endY + 5.dp.toPx()))
                                    drawCircle(color = GoldLight, radius = 2.4.dp.toPx(), center = Offset(endX - 13.dp.toPx(), endY + 5.dp.toPx()))
                                    drawCircle(color = Color.Black, radius = 5.5.dp.toPx(), center = Offset(endX + 14.dp.toPx(), endY + 5.dp.toPx()))
                                    drawCircle(color = GoldLight, radius = 2.4.dp.toPx(), center = Offset(endX + 14.dp.toPx(), endY + 5.dp.toPx()))
                                }
                            } else {
                                // Crash Explosion Burst
                                drawCircle(
                                    color = NeonRed.copy(alpha = 0.25f),
                                    radius = 30.dp.toPx(),
                                    center = Offset(endX, endY)
                                )
                                drawCircle(
                                    color = Color(0xFFFF6D00).copy(alpha = 0.65f),
                                    radius = 16.dp.toPx(),
                                    center = Offset(endX, endY)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 6.dp.toPx(),
                                    center = Offset(endX, endY)
                                )
                            }
                        }
                    }

                    // Top HUD Row: Round ID + Speedometer km/h + Engine status
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = DarkSurface.copy(alpha = 0.85f),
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
                            color = DarkSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, trackAccent.copy(alpha = 0.65f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = "Speedometer",
                                    tint = trackAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$liveKmh km/h",
                                    color = trackAccent,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                            }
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
                                    contentDescription = "Starting Grid",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(36.dp)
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
                                    text = "Place bets & Cashout before Supercar Crashes!",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }

                            CarCrashStage.RACING -> {
                                Text(
                                    text = if (isGoldPhase) "🔥 HYPER NITRO BOOST" else if (isElectricPhase) "⚡ TURBO ACCELERATING" else "🏎️ FULL THROTTLE",
                                    color = trackAccent,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", multiplier)}x",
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
                                    text = "@ ${String.format(Locale.US, "%.2f", multiplier)}x",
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

            // Win / Loss Result Notification Card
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

            // =====================================================================
            // DUAL AVIATOR-STYLE BET PANELS (WITH BET / AUTO TABS)
            // =====================================================================
            CarCrashBetCard(
                title = "NITRO BET 1",
                betAmount = betInput1,
                onAmountChange = { betInput1 = it },
                activeBet = activeBet1,
                queuedBet = queuedBet1,
                wonAmount = wonAmount1,
                cashedMult = cashedMult1,
                autoBetEnabled = autoBet1Enabled,
                onToggleAutoBet = { autoBet1Enabled = it },
                autoCashoutTarget = autoCashoutTarget1,
                onAutoCashoutChange = { autoCashoutTarget1 = it },
                stage = stage,
                multiplier = multiplier,
                walletBalance = walletBalance,
                accentColor = GoldPrimary,
                onPlaceBet = { amt ->
                    val ok = repository.deductBetAmount(amt, "Car Racing Aviator Bet 1")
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
                        repository.recordWin(refund, "Car Racing Aviator Bet 1 Refund")
                    }
                    activeBet1 = null
                    queuedBet1 = null
                },
                onCashOut = { cashOutSlot(1, multiplier) }
            )

            CarCrashBetCard(
                title = "NITRO BET 2",
                betAmount = betInput2,
                onAmountChange = { betInput2 = it },
                activeBet = activeBet2,
                queuedBet = queuedBet2,
                wonAmount = wonAmount2,
                cashedMult = cashedMult2,
                autoBetEnabled = autoBet2Enabled,
                onToggleAutoBet = { autoBet2Enabled = it },
                autoCashoutTarget = autoCashoutTarget2,
                onAutoCashoutChange = { autoCashoutTarget2 = it },
                stage = stage,
                multiplier = multiplier,
                walletBalance = walletBalance,
                accentColor = Color(0xFF00E5FF),
                onPlaceBet = { amt ->
                    val ok = repository.deductBetAmount(amt, "Car Racing Aviator Bet 2")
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
                        repository.recordWin(refund, "Car Racing Aviator Bet 2 Refund")
                    }
                    activeBet2 = null
                    queuedBet2 = null
                },
                onCashOut = { cashOutSlot(2, multiplier) }
            )

            // =====================================================================
            // AVIATOR LOBBY TABS: ALL BETS / MY BETS / TOP WINS
            // =====================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DarkCardSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("ALL BETS", "MY BETS (${myRoundRecords.size})", "TOP WINS").forEachIndexed { idx, label ->
                            val selected = lobbyTab == idx
                            Surface(
                                color = if (selected) GoldPrimary else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { lobbyTab = idx }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when (lobbyTab) {
                        0 -> {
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
                                        text = if (cashedOut) "${String.format(Locale.US, "%.2f", racer.targetCashout)}x" else if (stage == CarCrashStage.CRASHED) "CRASHED" else "RACING",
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
                        1 -> {
                            if (myRoundRecords.isEmpty()) {
                                Text(
                                    text = "No rounds played yet in this session.",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                )
                            } else {
                                myRoundRecords.take(8).forEach { rec ->
                                    val isWin = rec.wonAmount > 0.0
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("#${rec.roundId}", color = TextSecondary, fontSize = 11.sp)
                                        Text("Bet ₹${rec.bet.toInt()}", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = rec.cashoutMult?.let { "${String.format(Locale.US, "%.2f", it)}x" } ?: "CRASHED",
                                            color = if (isWin) NeonGreen else NeonRed,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = if (isWin) "+₹${String.format(Locale.US, "%.0f", rec.wonAmount)}" else "-₹${rec.bet.toInt()}",
                                            color = if (isWin) NeonGreen else NeonRed,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    HorizontalDivider(color = DarkBorder.copy(alpha = 0.4f), thickness = 0.5.dp)
                                }
                            }
                        }
                        else -> {
                            listOf(
                                Triple("vikram_lambo_07", "24.80x", "₹1,24,000"),
                                Triple("arjun_f1_pro", "18.40x", "₹92,000"),
                                Triple("sanjay_nitro", "14.20x", "₹71,000"),
                                Triple("neha_racer", "9.85x", "₹49,250")
                            ).forEach { (player, mult, amt) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("🏆 $player", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(mult, color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    Text(amt, color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.4f), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.CAR_RACING,
                repository = repository
            )
        }
    }

    if (showProvablyFairModal) {
        ProvablyFairModal(
            repository = repository,
            onDismiss = { showProvablyFairModal = false }
        )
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
    autoBetEnabled: Boolean,
    onToggleAutoBet: (Boolean) -> Unit,
    autoCashoutTarget: Double?,
    onAutoCashoutChange: (Double?) -> Unit,
    stage: CarCrashStage,
    multiplier: Double,
    walletBalance: Double,
    accentColor: Color,
    onPlaceBet: (Double) -> Unit,
    onCancelBet: () -> Unit,
    onCashOut: () -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = BET, 1 = AUTO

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

                // Aviator-style BET / AUTO Segmented Toggle
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DarkCardSurface)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf("BET", "AUTO").forEachIndexed { idx, tabTitle ->
                        val sel = modeTab == idx
                        Surface(
                            color = if (sel) accentColor else Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable { modeTab = idx }
                        ) {
                            Text(
                                text = tabTitle,
                                color = if (sel) DarkBackground else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                when {
                    wonAmount != null -> Text(
                        "WON ₹${String.format(Locale.US, "%.2f", wonAmount)} @ ${String.format(Locale.US, "%.2f", cashedMult ?: 1.0)}x",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    activeBet != null -> Text("LIVE: ₹${activeBet.toInt()}", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    queuedBet != null -> Text("QUEUED: ₹${queuedBet.toInt()}", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Amount Stepper + Main Action Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease Bet", tint = TextPrimary, modifier = Modifier.size(16.dp))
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
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase Bet", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }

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
                    Text(
                        text = when {
                            canCashOut -> "CASHOUT ₹${String.format(Locale.US, "%.0f", currentCashoutVal)}"
                            canCancel -> "CANCEL BET"
                            wonAmount != null -> "CASHED OUT ✅"
                            stage == CarCrashStage.RACING -> "BET NEXT ROUND"
                            else -> "BET ₹${betAmount.toInt()}"
                        },
                        color = if (canCancel) Color.White else DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (modeTab == 0) {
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
            } else {
                // AUTO MODE CONTROLS (Auto-Bet + Auto-Cashout Target)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Bet Every Round", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = autoBetEnabled,
                            onCheckedChange = onToggleAutoBet,
                            colors = SwitchDefaults.colors(checkedThumbColor = accentColor)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto Cash:", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        listOf(null, 1.5, 2.0, 3.0, 5.0, 10.0).forEach { target ->
                            val sel = autoCashoutTarget == target
                            Surface(
                                color = if (sel) accentColor else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onAutoCashoutChange(target) }
                            ) {
                                Text(
                                    text = target?.let { "${it}x" } ?: "OFF",
                                    color = if (sel) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
