package com.example.ui.screens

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

private enum class TrainXStage { DEPARTING, RUNNING, DERAILED }

@Composable
fun TrainXScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var stage by remember { mutableStateOf(TrainXStage.DEPARTING) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.00) }
    var betAmount by remember { mutableDoubleStateOf(25.0) }
    var buyBonus by remember { mutableStateOf(false) }
    var autoMode by remember { mutableStateOf(false) }
    var activeBet by remember { mutableStateOf<Double?>(null) }
    var cashedOut by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusWin by remember { mutableStateOf(true) }

    var history by remember { mutableStateOf(listOf(9.35, 1.91, 1.07, 2.36, 1.22, 4.10)) }
    val latestMode by rememberUpdatedState(adminConfig.trainXOutcomeMode)
    val latestWins by rememberUpdatedState(adminConfig.trainXPlayerWins)

    fun cashOutNow() {
        val bet = activeBet ?: return
        if (stage != TrainXStage.RUNNING || cashedOut) return
        val effMult = if (buyBonus) multiplier * 1.5 else multiplier
        val win = bet * effMult
        cashedOut = true
        repository.recordWin(win, "TrainX Express Cashout @ ${String.format(Locale.US, "%.2f", effMult)}x")
        statusWin = true
        statusText = "🚂 EXPRESS WIN! ₹${String.format(Locale.US, "%.2f", win)} (${String.format(Locale.US, "%.2f", effMult)}x)"
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            stage = TrainXStage.DEPARTING
            multiplier = 1.00
            cashedOut = false

            if (autoMode && activeBet == null && walletBalance >= betAmount) {
                val totalCost = betAmount + (if (buyBonus) 100.0 else 0.0)
                if (walletBalance >= totalCost && repository.deductBetAmount(totalCost, "TrainX Express Auto Bet")) {
                    activeBet = totalCost
                }
            }

            for (sec in 5 downTo 1) {
                countdown = sec
                delay(1000)
            }

            stage = TrainXStage.RUNNING
            statusText = null
            val target = when (latestMode) {
                "PLAYER_WIN" -> Random.nextDouble(4.50, 15.0)
                "FAIR" -> if (Random.nextDouble() < 0.35) Random.nextDouble(1.05, 1.65) else Random.nextDouble(1.75, 9.0)
                else -> if (latestWins) Random.nextDouble(4.5, 12.0) else if (activeBet != null) Random.nextDouble(1.03, 1.18) else Random.nextDouble(1.30, 5.20)
            }

            var ticks = 0
            while (multiplier < target && isActive) {
                delay(55)
                ticks++
                multiplier = minOf(1.0 + (ticks * 0.015).pow(1.35), target)
            }

            stage = TrainXStage.DERAILED
            val bet = activeBet
            if (bet != null && !cashedOut) {
                repository.recordLoss(bet, "TrainX Stopped @ ${String.format(Locale.US, "%.2f", target)}x")
                statusWin = false
                statusText = "🚂 Train Stopped @ ${String.format(Locale.US, "%.2f", target)}x • Lost ₹${bet.toInt()}"
            }
            history = listOf(target) + history.take(12)
            activeBet = null
            delay(2500)
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "TrainX",
                badge = "FANTASY",
                subtitle = "Desert Steam Express Multiplier",
                accentColor = Color(0xFFFF9100),
                walletBalance = walletBalance,
                backTestTag = "trainx_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF14131A),
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(history) { m ->
                    Surface(
                        color = Color(0xFF232530),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (m >= 2.0) NeonGreen else Color(0xFF3E4254))
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.2f", m)}x",
                            color = if (m >= 2.0) NeonGreen else Color(0xFFCFD8DC),
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Canyon Backdrop + Locomotive Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF26C6DA), Color(0xFF80DEEA), Color(0xFFFFB74D))))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Canyon Mesa Silhouette
                    drawRect(
                        color = Color(0xFFBF5A28),
                        topLeft = Offset(size.width * 0.14f, size.height * 0.42f),
                        size = Size(size.width * 0.22f, size.height * 0.34f)
                    )
                    drawRect(
                        color = Color(0xFFD2691E),
                        topLeft = Offset(size.width * 0.48f, size.height * 0.38f),
                        size = Size(size.width * 0.25f, size.height * 0.38f)
                    )
                    // Desert Floor
                    drawRect(
                        color = Color(0xFFECA869),
                        topLeft = Offset(0f, size.height * 0.72f),
                        size = Size(size.width, size.height * 0.28f)
                    )
                    // Railway Track
                    drawLine(
                        color = Color(0xFF3E2723),
                        start = Offset(0f, size.height * 0.73f),
                        end = Offset(size.width, size.height * 0.73f),
                        strokeWidth = 6f
                    )
                    val offsetFrac = if (stage == TrainXStage.DEPARTING) 0.12f
                    else (0.12f + ((multiplier - 1.0) / 8.0).coerceIn(0.0, 0.55).toFloat())
                    val trainStartX = size.width * offsetFrac
                    val carWidth = size.width * 0.12f
                    val carY = size.height * 0.61f
                    // 3 Red Passenger Cars
                    repeat(3) { i ->
                        val x = trainStartX + i * (carWidth + 8f)
                        drawRoundRect(
                            color = Color(0xFFD32F2F),
                            topLeft = Offset(x, carY),
                            size = Size(carWidth, size.height * 0.10f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    // Engine Head
                    val engX = trainStartX + 3 * (carWidth + 8f)
                    drawRoundRect(
                        color = Color(0xFFB71C1C),
                        topLeft = Offset(engX, carY - 8f),
                        size = Size(carWidth * 1.15f, size.height * 0.12f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawCircle(
                        color = Color(0xFFFFD54F),
                        radius = 7f,
                        center = Offset(engX + carWidth * 1.05f, carY + 12f)
                    )
                }

                Surface(
                    color = Color(0xFF6A1B9A),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                ) {
                    Text("Earn up to 5% CASH BACK", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }

                Column(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (stage == TrainXStage.DEPARTING) {
                        Text("DEPARTING IN", color = Color(0xFF1A237E), fontWeight = FontWeight.Black, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEDE7D5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$countdown", color = Color(0xFFB71C1C), fontWeight = FontWeight.Black, fontSize = 28.sp)
                        }
                    } else {
                        Text(
                            text = "${String.format(Locale.US, "%.2f", multiplier)}x",
                            color = if (stage == TrainXStage.DERAILED) NeonRed else Color(0xFF1B5E20),
                            fontWeight = FontWeight.Black,
                            fontSize = 40.sp
                        )
                        if (stage == TrainXStage.DERAILED) {
                            Text("TRAIN STOPPED!", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }
                }
            }

            GameResultAlertBanner(message = statusText, isWin = statusWin)

            // Bet Controls Card (Matches Screenshot 2)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color(0xFF1E2028),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF343846)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("BET • Min ₹25", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("₹${String.format(Locale.US, "%.2f", betAmount)}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { betAmount = maxOf(25.0, betAmount - 25.0) }, modifier = Modifier.height(38.dp)) {
                                Text("-", color = Color.White, fontWeight = FontWeight.Black)
                            }
                            OutlinedButton(onClick = { autoMode = !autoMode }, modifier = Modifier.height(38.dp)) {
                                Text(if (autoMode) "AUTO ON" else "AUTO", color = if (autoMode) NeonGreen else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                            OutlinedButton(onClick = { betAmount = minOf(5000.0, betAmount + 25.0) }, modifier = Modifier.height(38.dp)) {
                                Text("+", color = Color.White, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color(0xFF1E2028),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF343846))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("BUY BONUS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Text("₹100 (1.5x Boost)", color = Color(0xFFFFB74D), fontSize = 10.sp)
                            }
                            Switch(checked = buyBonus, onCheckedChange = { buyBonus = it }, enabled = activeBet == null)
                        }
                    }

                    val canCash = stage == TrainXStage.RUNNING && activeBet != null && !cashedOut
                    Button(
                        onClick = {
                            if (canCash) {
                                cashOutNow()
                            } else if (stage == TrainXStage.DEPARTING && activeBet == null) {
                                val cost = betAmount + if (buyBonus) 100.0 else 0.0
                                if (walletBalance < cost) {
                                    onNavigateToWallet()
                                } else if (repository.deductBetAmount(cost, "TrainX Express Ticket ₹${cost.toInt()}")) {
                                    activeBet = cost
                                    statusWin = true
                                    statusText = "🎫 Boarding TrainX with ₹${cost.toInt()}!"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canCash) NeonGreen else if (activeBet != null) Color(0xFF546E7A) else Color(0xFFD4AF37)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("trainx_bet_btn")
                    ) {
                        Text(
                            text = when {
                                canCash -> "CASH OUT ₹${String.format(Locale.US, "%.2f", (activeBet ?: 0.0) * (if (buyBonus) multiplier * 1.5 else multiplier))}"
                                activeBet != null -> "BOARDED • ₹${activeBet!!.toInt()}"
                                walletBalance < betAmount -> "ADD CASH"
                                else -> "PLACE BET"
                            },
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            InGameBetHistorySection(screen = AppScreen.TRAINX, repository = repository)
        }
    }
}
