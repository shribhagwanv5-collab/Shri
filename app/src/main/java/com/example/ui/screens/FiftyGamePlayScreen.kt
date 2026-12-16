package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.FiftyGameDef
import com.example.model.FiftyGameEngineType
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun FiftyGamePlayScreen(
    gameDef: FiftyGameDef,
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val accent = Color(gameDef.accentHex)
    val gradStart = Color(gameDef.gradStartHex)
    val gradEnd = Color(gameDef.gradEndHex)

    var betAmount by remember(gameDef.id) { mutableDoubleStateOf(50.0) }
    var feedbackMessage by remember(gameDef.id) { mutableStateOf<String?>(null) }
    var feedbackIsWin by remember(gameDef.id) { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("fifty_game_arena_screen")
    ) {
        // Header with Unique Game Logo + Unique Name + Wallet Chip
        Surface(color = DarkSurface, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fifty_game_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home", tint = TextPrimary)
                }

                GameLogoBadge(
                    customDrawableRes = gameDef.luxuryBackdropResId,
                    size = 42.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = gameDef.name.uppercase(),
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "♛ CASINO VIP • ${gameDef.engineType.displayLabel} • ${gameDef.livePlayers}",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clickable { onNavigateToWallet() }
                        .testTag("fifty_game_wallet_chip")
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Game Hero Banner with Logo & Description
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(gradStart, gradEnd)))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameLogoBadge(
                        customDrawableRes = gameDef.luxuryBackdropResId,
                        size = 58.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = gameDef.name,
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = Color(0xCC0B0E17),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.9.dp, GoldPrimary)
                            ) {
                                Text(
                                    text = "♛ CASINO #${gameDef.number}",
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = gameDef.tagline,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            if (feedbackMessage != null) {
                Surface(
                    color = if (feedbackIsWin) Color(0xFF133A1D) else Color(0xFF3A1318),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, if (feedbackIsWin) NeonGreen else NeonRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = feedbackMessage ?: "",
                        color = if (feedbackIsWin) NeonGreen else Color(0xFFFF8A80),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Outcome Mode from Admin Panel
            val outcomeMode = adminConfig.fiftyGamesOutcomeMode.ifBlank { "HOUSE_WIN" }

            when (gameDef.engineType) {
                FiftyGameEngineType.CRASH_MULTIPLIER -> {
                    FiftyCrashEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
                FiftyGameEngineType.CARD_SHOWDOWN -> {
                    FiftyCardShowdownEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
                FiftyGameEngineType.FORTUNE_WHEEL -> {
                    FiftyFortuneWheelEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
                FiftyGameEngineType.GRID_MINES -> {
                    FiftyGridMinesEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
                FiftyGameEngineType.DICE_ARENA -> {
                    FiftyDiceArenaEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
                FiftyGameEngineType.SLOT_REELS -> {
                    FiftySlotReelsEngineCard(
                        gameDef = gameDef,
                        accent = accent,
                        betAmount = betAmount,
                        walletBalance = walletBalance,
                        outcomeMode = outcomeMode,
                        repository = repository,
                        onBetAmountChange = { betAmount = it },
                        onResult = { win, msg ->
                            feedbackIsWin = win
                            feedbackMessage = msg
                        }
                    )
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.FIFTY_GAME_ARENA,
                repository = repository
            )
        }
    }
}

@Composable
private fun FiftyBetAmountBar(
    betAmount: Double,
    walletBalance: Double,
    accent: Color,
    enabled: Boolean,
    onBetAmountChange: (Double) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DarkCardSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onBetAmountChange((betAmount - 10.0).coerceAtLeast(10.0)) },
                enabled = enabled,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease Stake", tint = TextPrimary)
            }
            Text(
                text = "STAKE ₹${betAmount.toInt()}",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp
            )
            IconButton(
                onClick = { onBetAmountChange((betAmount + 10.0).coerceAtMost(10000.0)) },
                enabled = enabled,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase Stake", tint = TextPrimary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(10.0, 50.0, 100.0, 500.0, 1000.0).forEach { chip ->
                val sel = betAmount == chip
                Surface(
                    color = if (sel) accent.copy(alpha = 0.25f) else DarkCardSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (sel) accent else DarkBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = enabled) { onBetAmountChange(chip) }
                ) {
                    Text(
                        text = "₹${chip.toInt()}",
                        color = if (sel) accent else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
            Surface(
                color = GoldPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = enabled && walletBalance >= 10.0) {
                        onBetAmountChange(walletBalance.toInt().toDouble().coerceAtLeast(10.0))
                    }
            ) {
                Text(
                    text = "ALL",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
    }
}

// =====================================================================
// ENGINE 1: CRASH MULTIPLIER ENGINE (Games 1..10)
// =====================================================================
@Composable
private fun FiftyCrashEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    var stage by remember(gameDef.id) { mutableStateOf("IDLE") } // IDLE, RUNNING, CRASHED
    var multiplier by remember(gameDef.id) { mutableDoubleStateOf(1.00) }
    var activeBet by remember(gameDef.id) { mutableStateOf<Double?>(null) }
    var cashedOut by remember(gameDef.id) { mutableStateOf(false) }
    var runTrigger by remember(gameDef.id) { mutableIntStateOf(0) }
    val latestMode by rememberUpdatedState(outcomeMode)

    LaunchedEffect(runTrigger) {
        if (runTrigger == 0) return@LaunchedEffect
        stage = "RUNNING"
        multiplier = 1.00
        cashedOut = false

        val target = when (latestMode) {
            "PLAYER_WIN" -> Random.nextDouble(4.20, 16.0)
            "RANDOM_STEALTH" -> Random.nextDouble(1.06, 1.74)
            "HOUSE_WIN" -> Random.nextDouble(1.05, 1.22)
            else -> Random.nextDouble(1.25, 8.50)
        }

        var ticks = 0
        while (multiplier < target && isActive && !cashedOut) {
            delay(55)
            ticks++
            multiplier = minOf(1.0 + (ticks * 0.016).pow(1.36), target)
        }

        if (!cashedOut) {
            stage = "CRASHED"
            multiplier = target
            val bet = activeBet
            if (bet != null) {
                repository.recordLoss(bet, "${gameDef.name} Crash @ ${String.format(Locale.US, "%.2f", target)}x")
                onResult(false, "💥 Crashed @ ${String.format(Locale.US, "%.2f", target)}x! Lost ₹${bet.toInt()}")
                activeBet = null
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF070B13))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val progress = ((multiplier - 1.0) / 4.0).coerceIn(0.06, 0.90).toFloat()
                    val endX = w * progress
                    val endY = h - (h * progress * 0.80f)
                    if (stage != "IDLE") {
                        val path = Path().apply {
                            moveTo(16f, h - 16f)
                            quadraticTo(w * 0.35f, h - 16f, endX, endY)
                        }
                        drawPath(path, color = if (stage == "CRASHED") NeonRed else accent, style = Stroke(width = 4.dp.toPx()))
                        drawCircle(color = if (stage == "CRASHED") NeonRed else Color.White, radius = 8.dp.toPx(), center = Offset(endX, endY))
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (stage == "CRASHED") "💥 CRASHED" else gameDef.badgeTag,
                        color = if (stage == "CRASHED") NeonRed else accent,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.2f", multiplier)}x",
                        color = if (stage == "CRASHED") NeonRed else Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 40.sp
                    )
                }
            }

            FiftyBetAmountBar(
                betAmount = betAmount,
                walletBalance = walletBalance,
                accent = accent,
                enabled = activeBet == null,
                onBetAmountChange = onBetAmountChange
            )

            Button(
                onClick = {
                    if (stage == "RUNNING" && activeBet != null && !cashedOut) {
                        val bet = activeBet!!
                        val win = bet * multiplier
                        cashedOut = true
                        stage = "IDLE"
                        activeBet = null
                        repository.recordWin(win, "${gameDef.name} Cashout @ ${String.format(Locale.US, "%.2f", multiplier)}x")
                        onResult(true, "🎉 Cashed out ₹${String.format(Locale.US, "%.2f", win)} @ ${String.format(Locale.US, "%.2f", multiplier)}x!")
                    } else {
                        if (repository.deductBetAmount(betAmount, "${gameDef.name} Bet")) {
                            activeBet = betAmount
                            runTrigger++
                        } else {
                            onResult(false, "Insufficient balance! Add funds in Wallet.")
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (stage == "RUNNING" && activeBet != null) GoldPrimary else NeonGreen
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_crash_action_btn")
            ) {
                Text(
                    text = if (stage == "RUNNING" && activeBet != null) {
                        "CASHOUT ₹${String.format(Locale.US, "%.0f", activeBet!! * multiplier)}"
                    } else {
                        "LAUNCH & BET ₹${betAmount.toInt()}"
                    },
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }
        }
    }
}

// =====================================================================
// ENGINE 2: CARD SHOWDOWN ENGINE (Games 11..20)
// =====================================================================
@Composable
private fun FiftyCardShowdownEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    var selectedSide by remember(gameDef.id) { mutableStateOf("PLAYER") }
    var leftCard by remember(gameDef.id) { mutableStateOf("A♠") }
    var rightCard by remember(gameDef.id) { mutableStateOf("K♥") }
    var dealing by remember(gameDef.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Card Felt Table
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A2218))
                    .border(1.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PLAYER", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(66.dp, 88.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(leftCard, color = if (leftCard.contains("♥") || leftCard.contains("♦")) Color(0xFFD50000) else Color(0xFF111827), fontWeight = FontWeight.Black, fontSize = 24.sp)
                        }
                    }
                }

                Text("VS", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 20.sp)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("HOUSE", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(66.dp, 88.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(rightCard, color = if (rightCard.contains("♥") || rightCard.contains("♦")) Color(0xFFD50000) else Color(0xFF111827), fontWeight = FontWeight.Black, fontSize = 24.sp)
                        }
                    }
                }
            }

            // Pick Side
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PLAYER" to "PLAYER 2x", "TIE" to "TIE 8x", "HOUSE" to "HOUSE 2x").forEach { (sideKey, label) ->
                    val sel = selectedSide == sideKey
                    Surface(
                        color = if (sel) accent else DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(enabled = !dealing) { selectedSide = sideKey }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = if (sel) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            FiftyBetAmountBar(
                betAmount = betAmount,
                walletBalance = walletBalance,
                accent = accent,
                enabled = !dealing,
                onBetAmountChange = onBetAmountChange
            )

            Button(
                onClick = {
                    if (dealing) return@Button
                    if (!repository.deductBetAmount(betAmount, "${gameDef.name} Card Bet ($selectedSide)")) {
                        onResult(false, "Insufficient balance! Add funds in Wallet.")
                        return@Button
                    }
                    dealing = true
                    scope.launch {
                        delay(450)
                        val ranks = listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
                        val suits = listOf("♠", "♥", "♦", "♣")
                        val winSide = when (outcomeMode) {
                            "PLAYER_WIN" -> selectedSide
                            "RANDOM_STEALTH" -> listOf("PLAYER", "HOUSE").filter { it != selectedSide }.random()
                            "HOUSE_WIN" -> if (selectedSide == "HOUSE") "PLAYER" else "HOUSE"
                            else -> listOf("PLAYER", "PLAYER", "HOUSE", "HOUSE", "TIE").random()
                        }
                        var lIdx = (4..12).random()
                        var rIdx = (4..12).random()
                        when (winSide) {
                            "PLAYER" -> if (lIdx <= rIdx) {
                                lIdx = if (outcomeMode == "RANDOM_STEALTH") (rIdx + 1).coerceAtMost(12) else (rIdx + 1).coerceAtMost(12)
                                rIdx = if (outcomeMode == "RANDOM_STEALTH") (lIdx - 1).coerceAtLeast(0) else (lIdx - 2).coerceAtLeast(0)
                            }
                            "HOUSE" -> if (rIdx <= lIdx) {
                                rIdx = (lIdx + 1).coerceAtMost(12)
                                lIdx = if (outcomeMode == "RANDOM_STEALTH") (rIdx - 1).coerceAtLeast(0) else (rIdx - 2).coerceAtLeast(0)
                            }
                            "TIE" -> rIdx = lIdx
                        }
                        leftCard = "${ranks[lIdx]}${suits.random()}"
                        rightCard = "${ranks[rIdx]}${suits.random()}"

                        if (winSide == selectedSide) {
                            val mult = if (winSide == "TIE") 8.0 else 2.0
                            val win = betAmount * mult
                            repository.recordWin(win, "${gameDef.name} Win ($winSide ${mult}x)")
                            onResult(true, "🎉 $winSide Wins! You won ₹${String.format(Locale.US, "%.2f", win)}")
                        } else {
                            repository.recordLoss(betAmount, "${gameDef.name} Loss ($winSide)")
                            onResult(false, "😔 $winSide Wins! Lost ₹${betAmount.toInt()}")
                        }
                        dealing = false
                    }
                },
                enabled = !dealing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_card_deal_btn")
            ) {
                Text(if (dealing) "DEALING CARDS..." else "DEAL & PLAY ₹${betAmount.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        }
    }
}

// =====================================================================
// ENGINE 3: FORTUNE WHEEL ENGINE (Games 21..30)
// =====================================================================
@Composable
private fun FiftyFortuneWheelEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    val sectors = remember { listOf(2, 0, 3, 2, 5, 0, 10, 2) }
    var chosenMult by remember(gameDef.id) { mutableIntStateOf(2) }
    var targetRotation by remember(gameDef.id) { mutableFloatStateOf(0f) }
    var spinning by remember(gameDef.id) { mutableStateOf(false) }
    val animRotation by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
        label = "wheel_spin"
    )
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(188.dp)) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val sweep = 360f / sectors.size
                    sectors.forEachIndexed { idx, multVal ->
                        val startAngle = animRotation + idx * sweep - 90f
                        val sliceColor = when (multVal) {
                            10 -> GoldPrimary
                            5 -> RoyalViolet
                            3 -> Color(0xFF00E5FF)
                            2 -> NeonGreen
                            else -> Color(0xFF334155)
                        }
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true
                        )
                        val midRad = Math.toRadians((startAngle + sweep / 2f).toDouble())
                        val dotX = center.x + (radius * 0.65f) * cos(midRad).toFloat()
                        val dotY = center.y + (radius * 0.65f) * sin(midRad).toFloat()
                        drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 10.dp.toPx(), center = Offset(dotX, dotY))
                    }
                    drawCircle(color = DarkBackground, radius = 22.dp.toPx(), center = center)
                    drawCircle(color = GoldPrimary, radius = 22.dp.toPx(), center = center, style = Stroke(width = 3.dp.toPx()))
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Wheel Pointer",
                    tint = NeonRed,
                    modifier = Modifier.align(Alignment.TopCenter).size(36.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2, 3, 5, 10).forEach { mult ->
                    val sel = chosenMult == mult
                    Surface(
                        color = if (sel) accent else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable(enabled = !spinning) { chosenMult = mult }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("BET ${mult}X", color = if (sel) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            FiftyBetAmountBar(betAmount, walletBalance, accent, !spinning, onBetAmountChange)

            Button(
                onClick = {
                    if (spinning) return@Button
                    if (!repository.deductBetAmount(betAmount, "${gameDef.name} Wheel Bet (${chosenMult}x)")) {
                        onResult(false, "Insufficient balance! Add funds in Wallet.")
                        return@Button
                    }
                    spinning = true
                    targetRotation += 1080f + (45f * (0..7).random())
                    scope.launch {
                        delay(1650)
                        val winHit = when (outcomeMode) {
                            "PLAYER_WIN" -> true
                            "RANDOM_STEALTH", "HOUSE_WIN" -> false
                            else -> Random.nextDouble() < (0.85 / chosenMult.toDouble())
                        }
                        if (winHit) {
                            val win = betAmount * chosenMult
                            repository.recordWin(win, "${gameDef.name} Wheel Hit ${chosenMult}x")
                            onResult(true, "🎡 JACKPOT ${chosenMult}X! Won ₹${String.format(Locale.US, "%.2f", win)}!")
                        } else {
                            repository.recordLoss(betAmount, "${gameDef.name} Wheel Miss")
                            onResult(false, "🎡 Landed on 0x! Lost ₹${betAmount.toInt()}")
                        }
                        spinning = false
                    }
                },
                enabled = !spinning,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_wheel_spin_btn")
            ) {
                Text(if (spinning) "SPINNING..." else "SPIN WHEEL ₹${betAmount.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        }
    }
}

// =====================================================================
// ENGINE 4: GRID MINES ENGINE (Games 31..40)
// =====================================================================
@Composable
private fun FiftyGridMinesEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    var activeBet by remember(gameDef.id) { mutableStateOf<Double?>(null) }
    var revealedGems by remember(gameDef.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var bombCell by remember(gameDef.id) { mutableStateOf<Int?>(null) }
    val currentMult = remember(revealedGems.size) {
        1.0 + revealedGems.size * 0.45
    }
    val stealthBombAt = remember(activeBet) { (1..3).random() }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CURRENT MULT: ${String.format(Locale.US, "%.2f", currentMult)}x", color = accent, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text("GEMS: ${revealedGems.size}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }

            // 5x5 Tile Grid
            for (r in 0 until 5) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until 5) {
                        val idx = r * 5 + c
                        val isGem = idx in revealedGems
                        val isBomb = bombCell == idx
                        Surface(
                            color = when {
                                isBomb -> NeonRed.copy(alpha = 0.25f)
                                isGem -> NeonGreen.copy(alpha = 0.22f)
                                else -> DarkCardSurface
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isBomb -> NeonRed
                                    isGem -> NeonGreen
                                    else -> accent.copy(alpha = 0.3f)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.1f)
                                .clickable(enabled = activeBet != null && !isGem && bombCell == null) {
                                    val bet = activeBet ?: return@clickable
                                    val hitBomb = when (outcomeMode) {
                                        "PLAYER_WIN" -> false
                                        "RANDOM_STEALTH" -> revealedGems.size >= stealthBombAt
                                        "HOUSE_WIN" -> revealedGems.isNotEmpty()
                                        else -> Random.nextDouble() < 0.22
                                    }
                                    if (hitBomb) {
                                        bombCell = idx
                                        activeBet = null
                                        repository.recordLoss(bet, "${gameDef.name} Mine Hit")
                                        onResult(false, "💣 BOOM! Hit a hidden mine! Lost ₹${bet.toInt()}")
                                    } else {
                                        revealedGems = revealedGems + idx
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = when {
                                        isBomb -> "💣"
                                        isGem -> "💎"
                                        else -> "?"
                                    },
                                    color = if (!isGem && !isBomb) TextSecondary else Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }

            FiftyBetAmountBar(betAmount, walletBalance, accent, activeBet == null, onBetAmountChange)

            Button(
                onClick = {
                    val bet = activeBet
                    if (bet != null && revealedGems.isNotEmpty()) {
                        val win = bet * currentMult
                        activeBet = null
                        repository.recordWin(win, "${gameDef.name} Mines Cashout @ ${String.format(Locale.US, "%.2f", currentMult)}x")
                        onResult(true, "💎 Cashed out ₹${String.format(Locale.US, "%.2f", win)} (${revealedGems.size} gems)!")
                    } else if (bet == null) {
                        if (repository.deductBetAmount(betAmount, "${gameDef.name} Grid Bet")) {
                            revealedGems = emptySet()
                            bombCell = null
                            activeBet = betAmount
                        } else {
                            onResult(false, "Insufficient balance! Add funds in Wallet.")
                        }
                    }
                },
                enabled = activeBet == null || revealedGems.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeBet != null) GoldPrimary else NeonGreen
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_mines_action_btn")
            ) {
                Text(
                    text = if (activeBet != null) {
                        if (revealedGems.isEmpty()) "TAP ANY TILE ABOVE" else "CASHOUT ₹${String.format(Locale.US, "%.0f", activeBet!! * currentMult)}"
                    } else {
                        "START GRID BET ₹${betAmount.toInt()}"
                    },
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }
        }
    }
}

// =====================================================================
// ENGINE 5: DICE & SPORTS ARENA ENGINE (Games 41..50)
// =====================================================================
@Composable
private fun FiftyDiceArenaEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    var pick by remember(gameDef.id) { mutableStateOf("HIGH") }
    var d1 by remember(gameDef.id) { mutableIntStateOf(4) }
    var d2 by remember(gameDef.id) { mutableIntStateOf(5) }
    var rolling by remember(gameDef.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A1424))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color.White, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$d1", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 26.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TOTAL", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("${d1 + d2}", color = accent, fontWeight = FontWeight.Black, fontSize = 30.sp)
                }
                Surface(color = GoldLight, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$d2", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 26.sp)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("LOW" to "2–6 (2x)", "SEVEN" to "LUCKY 7 (5x)", "HIGH" to "8–12 (2x)").forEach { (key, label) ->
                    val sel = pick == key
                    Surface(
                        color = if (sel) accent else DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(enabled = !rolling) { pick = key }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = if (sel) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            FiftyBetAmountBar(betAmount, walletBalance, accent, !rolling, onBetAmountChange)

            Button(
                onClick = {
                    if (rolling) return@Button
                    if (!repository.deductBetAmount(betAmount, "${gameDef.name} Roll ($pick)")) {
                        onResult(false, "Insufficient balance! Add funds in Wallet.")
                        return@Button
                    }
                    rolling = true
                    scope.launch {
                        delay(420)
                        val resultBucket = when (outcomeMode) {
                            "PLAYER_WIN" -> pick
                            "RANDOM_STEALTH" -> listOf("LOW", "SEVEN", "HIGH").filter { it != pick }.random()
                            "HOUSE_WIN" -> if (pick == "HIGH") "LOW" else "HIGH"
                            else -> listOf("LOW", "LOW", "HIGH", "HIGH", "SEVEN").random()
                        }
                        when (resultBucket) {
                            "SEVEN" -> {
                                val pair = listOf(1 to 6, 2 to 5, 3 to 4).random()
                                d1 = pair.first; d2 = pair.second
                            }
                            "LOW" -> {
                                d1 = (1..3).random(); d2 = (1..3).random()
                            }
                            else -> {
                                d1 = (4..6).random(); d2 = (4..6).random()
                            }
                        }
                        if (resultBucket == pick) {
                            val mult = if (pick == "SEVEN") 5.0 else 2.0
                            val win = betAmount * mult
                            repository.recordWin(win, "${gameDef.name} Win (${d1 + d2} • ${mult}x)")
                            onResult(true, "🎲 Total ${d1 + d2}! Won ₹${String.format(Locale.US, "%.2f", win)}!")
                        } else {
                            repository.recordLoss(betAmount, "${gameDef.name} Loss (${d1 + d2})")
                            onResult(false, "🎲 Rolled ${d1 + d2}! Lost ₹${betAmount.toInt()}")
                        }
                        rolling = false
                    }
                },
                enabled = !rolling,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_dice_roll_btn")
            ) {
                Text(if (rolling) "ROLLING..." else "ROLL & WIN ₹${betAmount.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        }
    }
}

// =====================================================================
// ENGINE 6: 3-REEL LUXURY SLOT MACHINE ENGINE
// =====================================================================
@Composable
private fun FiftySlotReelsEngineCard(
    gameDef: FiftyGameDef,
    accent: Color,
    betAmount: Double,
    walletBalance: Double,
    outcomeMode: String,
    repository: GameRepository,
    onBetAmountChange: (Double) -> Unit,
    onResult: (Boolean, String) -> Unit
) {
    val symbols = remember(gameDef.id) {
        when {
            gameDef.name.contains("Book of Ra", ignoreCase = true) -> listOf("📖", "🪲", "🏺", "👑", "7️⃣")
            gameDef.name.contains("Starburst", ignoreCase = true) -> listOf("✨", "💎", "🔮", "⭐", "7️⃣")
            gameDef.name.contains("Mega Joker", ignoreCase = true) -> listOf("🃏", "🍒", "🔔", "🍋", "7️⃣")
            gameDef.name.contains("Wild West", ignoreCase = true) -> listOf("🤠", "⭐", "💰", "🐎", "7️⃣")
            gameDef.name.contains("Treasure", ignoreCase = true) -> listOf("💰", "🪙", "🏴‍☠️", "👑", "💎")
            else -> listOf("💎", "💠", "👑", "⭐", "7️⃣")
        }
    }
    var r1 by remember(gameDef.id) { mutableStateOf(symbols[0]) }
    var r2 by remember(gameDef.id) { mutableStateOf(symbols[1]) }
    var r3 by remember(gameDef.id) { mutableStateOf(symbols[2]) }
    var spinning by remember(gameDef.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF100B1C))
                    .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(r1, r2, r3).forEach { sym ->
                    Surface(
                        color = Color(0xFF1E1730),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = sym, fontSize = 36.sp)
                        }
                    }
                }
            }

            Text(
                text = "2-Match = 2.0x  •  3-Match = 5.0x  •  Triple ${symbols.last()} = 25.0x JACKPOT",
                color = GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            FiftyBetAmountBar(betAmount, walletBalance, accent, !spinning, onBetAmountChange)

            Button(
                onClick = {
                    if (spinning) return@Button
                    if (!repository.deductBetAmount(betAmount, "${gameDef.name} Spin ₹${betAmount.toInt()}")) {
                        onResult(false, "Insufficient balance! Add funds in Wallet.")
                        return@Button
                    }
                    spinning = true
                    scope.launch {
                        repeat(6) {
                            r1 = symbols.random()
                            r2 = symbols.random()
                            r3 = symbols.random()
                            delay(65)
                        }
                        val playerWins = when (outcomeMode) {
                            "PLAYER_WIN" -> true
                            "HOUSE_WIN", "RANDOM_STEALTH" -> false
                            else -> Random.nextFloat() < 0.42f
                        }
                        if (playerWins) {
                            val isTriple = Random.nextFloat() < 0.35f
                            val winSym = symbols.random()
                            r1 = winSym
                            r2 = winSym
                            r3 = if (isTriple) winSym else symbols.first { it != winSym }
                            val mult = when {
                                isTriple && winSym == symbols.last() -> 25.0
                                isTriple -> 5.0
                                else -> 2.0
                            }
                            val win = betAmount * mult
                            repository.recordWin(win, "${gameDef.name} Slot Hit ($r1 $r2 $r3 • ${mult}x)")
                            onResult(true, "🎰 $r1 $r2 $r3! Won ₹${String.format(Locale.US, "%.2f", win)} (${mult}x)!")
                        } else {
                            val shuffled = symbols.shuffled()
                            r1 = shuffled[0]
                            r2 = shuffled[1]
                            r3 = shuffled[2]
                            repository.recordLoss(betAmount, "${gameDef.name} Slot Miss ($r1 $r2 $r3)")
                            onResult(false, "🎰 $r1 $r2 $r3 — Try next spin! Lost ₹${betAmount.toInt()}")
                        }
                        spinning = false
                    }
                },
                enabled = !spinning,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("fifty_slot_spin_btn")
            ) {
                Text(
                    text = if (spinning) "SPINNING REELS..." else "SPIN SLOTS ₹${betAmount.toInt()}",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }
        }
    }
}
