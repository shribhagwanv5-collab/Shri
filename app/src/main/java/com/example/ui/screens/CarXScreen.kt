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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

private data class CarXRangeBet(
    val id: String,
    val labelMult: String,
    val minX: Double,
    val maxX: Double,
    val payoutMult: Double
)

private val CARX_RANGES = listOf(
    CarXRangeBet("r1", "X48", 1.00, 1.00, 48.0),
    CarXRangeBet("r2", "X2", 1.02, 2.00, 2.0),
    CarXRangeBet("r3", "X2", 1.50, 6.00, 2.0),
    CarXRangeBet("r4", "X5000", 5000.0, 25000.0, 5000.0)
)

@Composable
fun CarXScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var isWaiting by remember { mutableStateOf(true) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.00) }
    var isCrashed by remember { mutableStateOf(false) }

    var betAmount by remember { mutableDoubleStateOf(20.0) }
    var autoCashout by remember { mutableStateOf(false) }
    var autoCashoutTarget by remember { mutableDoubleStateOf(2.00) }
    var activeMainBet by remember { mutableStateOf<Double?>(null) }
    var cashedMain by remember { mutableStateOf(false) }
    var activeRangeBet by remember { mutableStateOf<Pair<CarXRangeBet, Double>?>(null) }

    var history by remember { mutableStateOf(listOf(6.31, 1.87, 1.40, 6.49, 1.38, 4.29, 34.07)) }
    var bannerText by remember { mutableStateOf<String?>(null) }
    var bannerWin by remember { mutableStateOf(true) }

    val latestMode by rememberUpdatedState(adminConfig.carXOutcomeMode)
    val latestWins by rememberUpdatedState(adminConfig.carXPlayerWins)

    fun cashoutMain() {
        val bet = activeMainBet ?: return
        if (isWaiting || isCrashed || cashedMain) return
        val win = bet * multiplier
        cashedMain = true
        repository.recordWin(win, "CarX SmartSoft Cashout @ ${String.format(Locale.US, "%.2f", multiplier)}x")
        bannerWin = true
        bannerText = "🏎️ NITRO CASHOUT! Won ₹${String.format(Locale.US, "%.2f", win)} (${String.format(Locale.US, "%.2f", multiplier)}x)"
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            isWaiting = true
            isCrashed = false
            multiplier = 1.00
            cashedMain = false

            for (s in 5 downTo 1) {
                countdown = s
                delay(1000)
            }

            isWaiting = false
            bannerText = null

            val hasBet = activeMainBet != null || activeRangeBet != null
            val target = when (latestMode) {
                "PLAYER_WIN" -> activeRangeBet?.let { (r, _) ->
                    if (r.id == "r1") 1.00 else Random.nextDouble(maxOf(r.minX, 1.5), minOf(r.maxX, 12.0))
                } ?: Random.nextDouble(4.20, 14.0)
                "FAIR" -> if (Random.nextDouble() < 0.35) Random.nextDouble(1.03, 1.65) else Random.nextDouble(1.70, 9.0)
                else -> if (latestWins) Random.nextDouble(4.0, 12.0) else if (hasBet) 1.01 else Random.nextDouble(1.20, 6.0)
            }

            var ticks = 0
            while (multiplier < target && isActive) {
                delay(55)
                ticks++
                multiplier = minOf(1.0 + (ticks * 0.017).pow(1.38), target)
                if (autoCashout && activeMainBet != null && !cashedMain && multiplier >= autoCashoutTarget) {
                    cashoutMain()
                }
            }

            isCrashed = true
            multiplier = target
            activeMainBet?.let { bet ->
                if (!cashedMain) {
                    repository.recordLoss(bet, "CarX Engine Blown @ ${String.format(Locale.US, "%.2f", target)}x")
                    bannerWin = false
                    bannerText = "💥 Engine Blown @ ${String.format(Locale.US, "%.2f", target)}x"
                }
            }
            activeRangeBet?.let { (range, amt) ->
                if (target in range.minX..range.maxX) {
                    val win = amt * range.payoutMult
                    repository.recordWin(win, "CarX Range ${range.labelMult} (${range.minX}x-${range.maxX}x)")
                    bannerWin = true
                    bannerText = "🏆 RANGE HIT ${range.labelMult}! Won ₹${String.format(Locale.US, "%.2f", win)}"
                } else {
                    repository.recordLoss(amt, "CarX Range Missed (${String.format(Locale.US, "%.2f", target)}x)")
                    if (activeMainBet == null) {
                        bannerWin = false
                        bannerText = "Range ${range.labelMult} missed @ ${String.format(Locale.US, "%.2f", target)}x"
                    }
                }
            }
            history = listOf(target) + history.take(14)
            activeMainBet = null
            activeRangeBet = null
            delay(2500)
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "CarX",
                badge = "SMARTSOFT",
                subtitle = "Nitro Highway & Multiplier Range Bets",
                accentColor = Color(0xFFFFEA00),
                walletBalance = walletBalance,
                backTestTag = "carx_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF131922),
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
                items(history) { mult ->
                    val c = if (mult >= 3.0) NeonGreen else if (mult >= 1.5) GoldPrimary else Color(0xFF90A4AE)
                    Surface(color = c.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, c)) {
                        Text("${String.format(Locale.US, "%.2f", mult)}x", color = c, fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            // Canyon Sunset Highway & Orange Supercar Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF5D3A58), Color(0xFFD87A56), Color(0xFF2B2435)))),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Perspective Road
                    val roadPath = Path().apply {
                        moveTo(size.width * 0.42f, size.height * 0.46f)
                        lineTo(size.width * 0.58f, size.height * 0.46f)
                        lineTo(size.width * 0.94f, size.height)
                        lineTo(size.width * 0.06f, size.height)
                        close()
                    }
                    drawPath(roadPath, Color(0xFF263238))
                    // Supercar Rear + Blue Nitro Flames
                    val carX = size.width * 0.5f
                    val carY = size.height * 0.78f
                    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.7f), radius = 14f, center = Offset(carX - 28f, carY + 18f))
                    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.7f), radius = 14f, center = Offset(carX + 28f, carY + 18f))
                    drawRoundRect(
                        color = Color(0xFFFF6D00),
                        topLeft = Offset(carX - 46f, carY - 14f),
                        size = Size(92f, 32f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
                    )
                    drawRect(Color(0xFF102027), topLeft = Offset(carX - 30f, carY - 24f), size = Size(60f, 14f))
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)) {
                    Text("CAR X", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 2.sp)
                    Text(
                        text = if (isWaiting) "RACE IN ${countdown}s" else "${String.format(Locale.US, "%.2f", multiplier)}X",
                        color = if (isCrashed) NeonRed else Color(0xFFFFEA00),
                        fontWeight = FontWeight.Black,
                        fontSize = if (isWaiting) 22.sp else 36.sp
                    )
                }
            }

            GameResultAlertBanner(message = bannerText, isWin = bannerWin)

            // Main Cashout Bet Card
            Surface(color = Color(0xFF1E2633), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, DarkBorder)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto Cashout ${String.format(Locale.US, "%.1f", autoCashoutTarget)}x", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(checked = autoCashout, onCheckedChange = { autoCashout = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10.0, 50.0, 100.0).forEach { chip ->
                                Surface(
                                    color = if (betAmount == chip) GoldPrimary else Color(0xFF283244),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.clickable { betAmount = chip }
                                ) {
                                    Text("₹${chip.toInt()}", color = if (betAmount == chip) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }

                    val canCash = !isWaiting && !isCrashed && activeMainBet != null && !cashedMain
                    Button(
                        onClick = {
                            if (canCash) cashoutMain()
                            else if (isWaiting && activeMainBet == null) {
                                if (walletBalance < betAmount) onNavigateToWallet()
                                else if (repository.deductBetAmount(betAmount, "CarX Cashout Bet ₹${betAmount.toInt()}")) {
                                    activeMainBet = betAmount
                                    bannerWin = true
                                    bannerText = "🏎️ Main Bet Active ₹${betAmount.toInt()}!"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (canCash) NeonGreen else Color(0xFFFFD54F)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("carx_bet_btn")
                    ) {
                        Text(
                            text = when {
                                canCash -> "CASHOUT ₹${String.format(Locale.US, "%.2f", (activeMainBet ?: 0.0) * multiplier)}"
                                activeMainBet != null -> "RACING BET • ₹${activeMainBet!!.toInt()}"
                                else -> "BET ₹${betAmount.toInt()}"
                            },
                            color = Color.Black,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Text("SELECT RANGE & PLACE BET", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)

            // 2x2 Range Bet Cards (Matches Screenshot 4)
            CARX_RANGES.chunked(2).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { r ->
                        val isThisActive = activeRangeBet?.first?.id == r.id
                        Surface(
                            color = Color(0xFF1A2230),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (isThisActive) NeonGreen else Color(0xFF2D394D)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🏆 ${r.labelMult}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                Text("RANGE ${r.minX}x - ${r.maxX}x", color = TextSecondary, fontSize = 10.sp)
                                Button(
                                    onClick = {
                                        if (isWaiting && activeRangeBet == null) {
                                            if (walletBalance < betAmount) onNavigateToWallet()
                                            else if (repository.deductBetAmount(betAmount, "CarX Range ${r.labelMult} (${r.minX}x-${r.maxX}x)")) {
                                                activeRangeBet = r to betAmount
                                                bannerWin = true
                                                bannerText = "Range ${r.labelMult} Bet ₹${betAmount.toInt()} Placed!"
                                            }
                                        }
                                    },
                                    enabled = isWaiting && activeRangeBet == null,
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isThisActive) NeonGreen else Color(0xFFFFD54F)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().height(40.dp)
                                ) {
                                    Text(
                                        text = if (isThisActive) "PLACED" else "BET ₹${betAmount.toInt()}",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            InGameBetHistorySection(screen = AppScreen.CARX, repository = repository)
        }
    }
}
