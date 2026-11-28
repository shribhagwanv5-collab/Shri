package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

private enum class HotCricketStage { WAITING, FLYING, CRASHED }

@Composable
fun HotCricketScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var stage by remember { mutableStateOf(HotCricketStage.WAITING) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.00) }
    var betAmount by remember { mutableDoubleStateOf(10.0) }
    var activeBet by remember { mutableStateOf<Double?>(null) }
    var queuedBet by remember { mutableStateOf<Double?>(null) }
    var wonAmount by remember { mutableStateOf<Double?>(null) }
    var cashedAt by remember { mutableStateOf<Double?>(null) }
    var autoCashoutEnabled by remember { mutableStateOf(false) }
    var autoCashoutTarget by remember { mutableDoubleStateOf(2.00) }
    var autoBetEnabled by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    var history by remember {
        mutableStateOf(listOf(2.23, 1.14, 5.40, 1.82, 12.10, 1.09, 3.15, 2.75))
    }

    val latestOutcomeMode by rememberUpdatedState(adminConfig.hotCricketOutcomeMode)
    val latestFixedCrash by rememberUpdatedState(adminConfig.hotCricketFixedCrash)
    val latestPlayerWins by rememberUpdatedState(adminConfig.hotCricketPlayerWins)

    val starPoints = remember {
        List(38) { i ->
            Offset(
                x = ((i * 73 + 17) % 100) / 100f,
                y = ((i * 41 + 29) % 100) / 100f
            )
        }
    }

    fun cashOut(atMult: Double) {
        val bet = activeBet ?: return
        if (stage != HotCricketStage.FLYING || wonAmount != null) return
        val win = bet * atMult
        wonAmount = win
        cashedAt = atMult
        repository.recordWin(win, "Hot Cricket Crash @ ${String.format(Locale.US, "%.2f", atMult)}x")
        statusIsWin = true
        statusBanner = "🔥 SIXER CASHOUT! Won ₹${String.format(Locale.US, "%.2f", win)} (${String.format(Locale.US, "%.2f", atMult)}x)"
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            stage = HotCricketStage.WAITING
            multiplier = 1.00
            wonAmount = null
            cashedAt = null

            if (queuedBet != null && activeBet == null) {
                activeBet = queuedBet
                queuedBet = null
            } else if (autoBetEnabled && activeBet == null && walletBalance >= betAmount) {
                if (repository.deductBetAmount(betAmount, "Hot Cricket Auto Bet ₹${betAmount.toInt()}")) {
                    activeBet = betAmount
                }
            }

            for (sec in 5 downTo 1) {
                countdown = sec
                delay(1000)
            }

            stage = HotCricketStage.FLYING
            statusBanner = null

            val hasBet = activeBet != null
            val targetCrash = when (latestOutcomeMode) {
                "PLAYER_WIN" -> Random.nextDouble(4.50, 16.00)
                "FIXED" -> latestFixedCrash.coerceIn(1.01, 50.0)
                "FAIR" -> if (Random.nextDouble() < 0.35) Random.nextDouble(1.05, 1.75) else Random.nextDouble(1.80, 9.50)
                else -> if (latestPlayerWins) Random.nextDouble(4.50, 14.0) else if (hasBet) Random.nextDouble(1.03, 1.18) else Random.nextDouble(1.25, 4.80)
            }

            var ticks = 0
            while (multiplier < targetCrash && isActive) {
                delay(55)
                ticks++
                val next = 1.0 + (ticks * 0.016).pow(1.36)
                multiplier = minOf(next, targetCrash)
                if (autoCashoutEnabled && activeBet != null && wonAmount == null && multiplier >= autoCashoutTarget) {
                    cashOut(autoCashoutTarget)
                }
            }

            stage = HotCricketStage.CRASHED
            multiplier = targetCrash
            val bet = activeBet
            if (bet != null && wonAmount == null) {
                repository.recordLoss(bet, "Hot Cricket Bowled @ ${String.format(Locale.US, "%.2f", targetCrash)}x")
                statusIsWin = false
                statusBanner = "🏏 CLEAN BOWLED @ ${String.format(Locale.US, "%.2f", targetCrash)}x • Lost ₹${bet.toInt()}"
            }
            history = listOf(targetCrash) + history.take(14)
            activeBet = null
            delay(2500)
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "HOT CRICKET",
                badge = "PASCAL",
                subtitle = "Fiery Cricket Ball Crash • Up to 100x",
                accentColor = Color(0xFFFF5252),
                walletBalance = walletBalance,
                backTestTag = "hot_cricket_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF071B1A),
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // History Pills
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(history) { valX ->
                    val color = when {
                        valX >= 5.0 -> Color(0xFFFFD700)
                        valX >= 2.0 -> NeonGreen
                        else -> Color(0xFF64B5F6)
                    }
                    Surface(
                        color = color.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "x${String.format(Locale.US, "%.2f", valX)}",
                            color = color,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Starry Night Sky + Flying Cricket Ball Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0B2F52), Color(0xFF13487A), Color(0xFF0A2440))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    starPoints.forEachIndexed { idx, pt ->
                        drawCircle(
                            color = Color.White.copy(alpha = if (idx % 3 == 0) 0.7f else 0.35f),
                            radius = if (idx % 4 == 0) 2.2f else 1.3f,
                            center = Offset(pt.x * size.width, pt.y * size.height)
                        )
                    }
                    val progress = ((multiplier - 1.0) / 8.0).coerceIn(0.0, 1.0).toFloat()
                    if (stage != HotCricketStage.WAITING) {
                        val ballCenter = Offset(
                            x = size.width * (0.18f + progress * 0.52f),
                            y = size.height * (0.82f - progress * 0.56f)
                        )
                        val trailPath = Path().apply {
                            moveTo(size.width * 0.08f, size.height * 0.92f)
                            quadraticTo(
                                ballCenter.x * 0.55f,
                                size.height * 0.72f,
                                ballCenter.x,
                                ballCenter.y
                            )
                        }
                        drawPath(
                            path = trailPath,
                            brush = Brush.linearGradient(listOf(Color(0xFFFF6D00), Color(0xFFFFEB3B))),
                            style = Stroke(width = 10f)
                        )
                        // Glow + Red Leather Cricket Ball
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFFAB40).copy(alpha = 0.65f), Color.Transparent),
                                center = ballCenter,
                                radius = 64f
                            ),
                            center = ballCenter,
                            radius = 64f
                        )
                        drawCircle(
                            color = if (stage == HotCricketStage.CRASHED) Color(0xFF78909C) else Color(0xFFD50000),
                            center = ballCenter,
                            radius = 28f
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.8f),
                            center = ballCenter,
                            radius = 28f,
                            style = Stroke(width = 2.5f)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "HOT 🏏 CRICKET",
                        color = Color(0xFFFFD54F),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when (stage) {
                            HotCricketStage.WAITING -> "NEXT OVER IN ${countdown}s"
                            else -> "x${String.format(Locale.US, "%.2f", multiplier)}"
                        },
                        color = when (stage) {
                            HotCricketStage.CRASHED -> NeonRed
                            HotCricketStage.WAITING -> GoldLight
                            HotCricketStage.FLYING -> Color.White
                        },
                        fontWeight = FontWeight.Black,
                        fontSize = if (stage == HotCricketStage.WAITING) 22.sp else 42.sp
                    )
                    if (stage == HotCricketStage.CRASHED) {
                        Text("OUT / BOWLED!", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }
                }
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)

            // Bet Control Panel (Matches Screenshot 1 Green Controls)
            Surface(
                color = Color(0xFF0E332D),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF1F5D51)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { betAmount = maxOf(10.0, betAmount / 2.0) },
                            modifier = Modifier.height(44.dp),
                            border = BorderStroke(1.dp, Color(0xFF2B7A69))
                        ) { Text("1/2", color = Color.White, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { betAmount = maxOf(10.0, betAmount - 10.0) },
                            modifier = Modifier.height(44.dp),
                            border = BorderStroke(1.dp, Color(0xFF2B7A69))
                        ) { Text("-", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF07211D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "₹${betAmount.toInt()}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                        OutlinedButton(
                            onClick = { betAmount = minOf(5000.0, betAmount + 10.0) },
                            modifier = Modifier.height(44.dp),
                            border = BorderStroke(1.dp, Color(0xFF2B7A69))
                        ) { Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
                        OutlinedButton(
                            onClick = { betAmount = minOf(5000.0, betAmount * 2.0) },
                            modifier = Modifier.height(44.dp),
                            border = BorderStroke(1.dp, Color(0xFF2B7A69))
                        ) { Text("x2", color = Color.White, fontWeight = FontWeight.Bold) }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Min" to 10.0, "₹50" to 50.0, "₹100" to 100.0, "All-In" to walletBalance.coerceAtLeast(10.0).coerceAtMost(5000.0)).forEach { (lbl, amt) ->
                            Surface(
                                color = Color(0xFF14453D),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable { betAmount = amt }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(lbl, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                        IconButton(
                            onClick = { betAmount = 10.0 },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF14453D))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Bet", tint = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = Color(0xFF123F38), shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Auto Cash ${String.format(Locale.US, "%.1f", autoCashoutTarget)}x", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Switch(checked = autoCashoutEnabled, onCheckedChange = { autoCashoutEnabled = it })
                                }
                            }
                            Surface(color = Color(0xFF123F38), shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Auto Bet", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Switch(checked = autoBetEnabled, onCheckedChange = { autoBetEnabled = it })
                                }
                            }
                        }

                        val canCashout = stage == HotCricketStage.FLYING && activeBet != null && wonAmount == null
                        val hasBetWaiting = activeBet != null || queuedBet != null
                        Button(
                            onClick = {
                                when {
                                    canCashout -> cashOut(multiplier)
                                    hasBetWaiting -> {
                                        statusBanner = "Bet already active for current/next round!"
                                        statusIsWin = true
                                    }
                                    walletBalance < betAmount -> onNavigateToWallet()
                                    stage == HotCricketStage.WAITING -> {
                                        if (repository.deductBetAmount(betAmount, "Hot Cricket Bet ₹${betAmount.toInt()}")) {
                                            activeBet = betAmount
                                            statusIsWin = true
                                            statusBanner = "🏏 Bet Placed ₹${betAmount.toInt()}! Ball launches shortly..."
                                        }
                                    }
                                    else -> {
                                        if (repository.deductBetAmount(betAmount, "Hot Cricket Next Round Bet ₹${betAmount.toInt()}")) {
                                            queuedBet = betAmount
                                            statusIsWin = true
                                            statusBanner = "✅ Bet Queued for Next Round ₹${betAmount.toInt()}"
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canCashout) GoldPrimary else if (hasBetWaiting) Color(0xFF455A64) else Color(0xFF11C234)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(92.dp)
                                .testTag("hot_cricket_action_btn")
                        ) {
                            Text(
                                text = when {
                                    canCashout -> "CASH OUT\n₹${String.format(Locale.US, "%.2f", (activeBet ?: 0.0) * multiplier)}"
                                    hasBetWaiting -> "BET ACTIVE\n₹${(activeBet ?: queuedBet ?: 0.0).toInt()}"
                                    walletBalance < betAmount -> "ADD CASH\nTO BET"
                                    stage == HotCricketStage.WAITING -> "PLACE BET\n₹${betAmount.toInt()}"
                                    else -> "BET FOR NEXT\nROUND"
                                },
                                color = if (canCashout) Color.Black else Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(screen = AppScreen.HOT_CRICKET, repository = repository)
        }
    }
}
