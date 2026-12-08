package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.ParityColor
import com.example.model.RoundSettlementSummary
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.components.WingoResultPopupDialog
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

// =========================================================================
// 1. K3 DICE LOTTERY (3-Dice Total Sum 3-18 • Big/Small • Odd/Even • Triple)
// =========================================================================
@Composable
fun K3LotteryScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var dice by remember { mutableStateOf(listOf(2, 4, 5)) }
    var selectedChoice by remember { mutableStateOf("BIG") }
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var isRolling by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }
    var roundHistory by remember { mutableStateOf(listOf("11 • Big • Odd", "6 • Small • Even", "14 • Big • Even")) }

    val options = listOf(
        Triple("BIG", "Big (11-18)", 1.98),
        Triple("SMALL", "Small (3-10)", 1.98),
        Triple("ODD", "Odd Sum", 1.98),
        Triple("EVEN", "Even Sum", 1.98),
        Triple("TRIPLE", "Any Triple", 28.0)
    )

    fun rollK3() {
        if (isRolling) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Please deposit."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "K3 Dice Bet ($selectedChoice) ₹${selectedChip.toInt()}")) return

        isRolling = true
        statusBanner = null
        scope.launch {
            repeat(10) {
                dice = listOf(Random.nextInt(1, 7), Random.nextInt(1, 7), Random.nextInt(1, 7))
                delay(65L)
            }
            val playerShouldWin = when (adminConfig.k3OutcomeMode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextDouble() < 0.45
            }
            val finalDice = if (playerShouldWin) {
                when (selectedChoice) {
                    "BIG" -> listOf(4, 5, Random.nextInt(3, 7))
                    "SMALL" -> listOf(1, 2, Random.nextInt(1, 4))
                    "ODD" -> listOf(2, 4, listOf(1, 3, 5).random())
                    "EVEN" -> listOf(2, 4, listOf(2, 4, 6).random())
                    "TRIPLE" -> {
                        val t = Random.nextInt(1, 7)
                        listOf(t, t, t)
                    }
                    else -> listOf(Random.nextInt(1, 7), Random.nextInt(1, 7), Random.nextInt(1, 7))
                }
            } else if (adminConfig.k3OutcomeMode == "HOUSE_WIN") {
                when (selectedChoice) {
                    "BIG" -> listOf(1, 2, Random.nextInt(1, 5))
                    "SMALL" -> listOf(4, 5, Random.nextInt(3, 7))
                    "ODD" -> listOf(2, 4, listOf(2, 4, 6).random())
                    "EVEN" -> listOf(2, 4, listOf(1, 3, 5).random())
                    else -> listOf(1, 2, 3)
                }
            } else {
                listOf(Random.nextInt(1, 7), Random.nextInt(1, 7), Random.nextInt(1, 7))
            }
            dice = finalDice
            val sum = finalDice.sum()
            val isBig = sum >= 11
            val isOdd = sum % 2 == 1
            val isTriple = finalDice[0] == finalDice[1] && finalDice[1] == finalDice[2]

            val matched = when (selectedChoice) {
                "BIG" -> isBig
                "SMALL" -> !isBig
                "ODD" -> isOdd
                "EVEN" -> !isOdd
                "TRIPLE" -> isTriple
                else -> false
            }
            val mult = options.first { it.first == selectedChoice }.third
            if (matched) {
                val win = selectedChip * mult
                repository.recordWin(win, "K3 Dice Win (Sum $sum)")
                statusIsWin = true
                statusBanner = "🎲 K3 WIN! Dice ${finalDice.joinToString("-")} (Sum $sum) → +₹${String.format(Locale.US, "%.2f", win)}"
            } else {
                repository.recordLoss(selectedChip, "K3 Dice Loss (Sum $sum)")
                statusIsWin = false
                statusBanner = "🎲 Result: ${finalDice.joinToString("-")} (Sum $sum • ${if (isBig) "Big" else "Small"})"
            }
            roundHistory = listOf("$sum • ${if (isBig) "Big" else "Small"} • ${if (isOdd) "Odd" else "Even"}") + roundHistory.take(8)
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "K3 LOTTERY",
                badge = "3 DICE",
                subtitle = "Sum 3-18 • Big/Small • Odd/Even • 28x Triple",
                accentColor = Color(0xFFFF7043),
                walletBalance = walletBalance,
                backTestTag = "k3_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Color(0xFFFF7043).copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("LIVE 3-DICE DRAW", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        dice.forEach { d ->
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d.toString(), color = Color(0xFFD32F2F), fontWeight = FontWeight.Black, fontSize = 26.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Total Sum: ${dice.sum()} (${if (dice.sum() >= 11) "BIG" else "SMALL"} • ${if (dice.sum() % 2 == 1) "ODD" else "EVEN"})",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            if (statusBanner != null) GameResultAlertBanner(statusBanner!!, statusIsWin)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, label, mult) ->
                            val isSel = selectedChoice == id
                            Surface(
                                color = if (isSel) Color(0xFFFF7043).copy(alpha = 0.25f) else DarkSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) Color(0xFFFF7043) else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isRolling) { selectedChoice = id }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("${mult}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { rollK3() },
                enabled = !isRolling,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF7043)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("k3_roll_btn")
            ) {
                Text(if (isRolling) "ROLLING DICE..." else "ROLL K3 DICE ₹${selectedChip.toInt()}", color = Color.White, fontWeight = FontWeight.Black)
            }

            roundHistory.take(4).forEach { h ->
                Text("Recent: $h", color = TextSecondary, fontSize = 11.sp)
            }

            InGameBetHistorySection(screen = AppScreen.K3_LOTTERY, repository = repository)
        }
    }
}

// =========================================================================
// 2. 5D LOTTERY 1:30 (Big/Small • Green/Red/Violet Color • Exact Digit 9x)
// =========================================================================
@Composable
fun FiveDLotteryScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val timerSeconds by repository.fiveDTimerSeconds.collectAsState()
    val periodId by repository.fiveDPeriod.collectAsState()
    val history by repository.fiveDHistory.collectAsState()
    val activeBets by repository.myActiveFiveDBets.collectAsState()
    val lastSettlement by repository.lastFiveDSettlement.collectAsState()

    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    var selectedPos by remember { mutableIntStateOf(0) } // 0=A..4=E
    var selectedChipAmount by remember { mutableDoubleStateOf(50.0) }
    var selectedMultiplier by remember { mutableIntStateOf(1) }

    val effectiveBetAmount = selectedChipAmount * selectedMultiplier
    val isBettingLocked = timerSeconds <= 5
    val posNames = listOf("A", "B", "C", "D", "E")
    val latestResult = history.firstOrNull()
    val drawnDigits = latestResult?.digits ?: listOf(7, 2, 9, 4, 5)

    // Automatic Result Popup (Win: Congratulations / Loss summary)
    var showResultPopup by remember { mutableStateOf(false) }
    var lastShownSettlementTs by remember { mutableLongStateOf(lastSettlement?.timestamp ?: 0L) }
    var activePopupSettlement by remember { mutableStateOf<RoundSettlementSummary?>(null) }

    LaunchedEffect(lastSettlement) {
        val settled = lastSettlement
        if (settled != null && settled.timestamp != lastShownSettlementTs && settled.totalBetAmount > 0.0) {
            lastShownSettlementTs = settled.timestamp
            activePopupSettlement = settled
            showResultPopup = true
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "five_d_timer_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isBettingLocked) 1.15f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "five_d_pulse_scale"
    )

    fun placeBetForSelectedPos(betKey: String, displayLabel: String) {
        if (repository.placeFiveDBet(selectedPos, betKey, effectiveBetAmount)) {
            Toast.makeText(
                context,
                "5D Pos ${posNames[selectedPos]} • $displayLabel: ₹${effectiveBetAmount.toInt()}",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            val msg = if (isBettingLocked) "Betting locked for last 5 seconds!" else "Insufficient balance! Please deposit."
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun colorForDigit(digit: Int): Color = when (digit) {
        0, 5 -> Color(ParityColor.VIOLET.hex)
        1, 3, 7, 9 -> Color(ParityColor.GREEN.hex)
        else -> Color(ParityColor.RED.hex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        NewGameTopBar(
            title = "5D LOTTERY • 1:30",
            badge = "90s VIP",
            subtitle = "Big/Small • Green/Red/Violet • Exact Digit 9x",
            accentColor = GoldCream,
            walletBalance = walletBalance,
            backTestTag = "five_d_back_btn",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.FIVE_D_LOTTERY
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Period & 01:30 Countdown Timer Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.horizontalGradient(
                                if (isBettingLocked) listOf(NeonRed, DarkBorder)
                                else listOf(GoldPrimary.copy(alpha = 0.6f), DarkBorder)
                            )
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PERIOD #$periodId", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isBettingLocked) "BETTING LOCKED!" else "BETS OPEN • 01:30 DRAW",
                                    color = if (isBettingLocked) NeonRed else NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("TIME REMAINING", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    color = if (isBettingLocked) NeonRed.copy(alpha = 0.2f) else DarkCardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = CardDefaults.outlinedCardBorder().copy(
                                        brush = Brush.verticalGradient(
                                            if (isBettingLocked) listOf(NeonRed, NeonRed)
                                            else listOf(GoldPrimary, DarkBorder)
                                        )
                                    ),
                                    modifier = Modifier.scale(if (isBettingLocked) pulseScale else 1.0f)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%02d:%02d", timerSeconds / 60, timerSeconds % 60),
                                        color = if (isBettingLocked) NeonRed else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 24.sp,
                                        modifier = Modifier
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                            .testTag("five_d_timer_text")
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Live 5D Drawn Balls (A-B-C-D-E) & Position Selector
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SELECT BALL POSITION (A–E)",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                                Surface(
                                    color = GoldPrimary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    val sumVal = drawnDigits.sum()
                                    Text(
                                        text = "LAST SUM: $sumVal (${if (sumVal >= 23) "BIG" else "SMALL"})",
                                        color = GoldCream,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                drawnDigits.forEachIndexed { idx, d ->
                                    val isSel = idx == selectedPos
                                    val posBetTotal = activeBets
                                        .filterKeys { it.startsWith("$idx:") }
                                        .values
                                        .sum()
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedPos = idx }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .testTag("five_d_pos_${posNames[idx]}")
                                    ) {
                                        Text(
                                            text = "BALL ${posNames[idx]}",
                                            color = if (isSel) GoldCream else TextSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(colorForDigit(d))
                                                .border(
                                                    width = if (isSel) 2.5.dp else 1.dp,
                                                    color = if (isSel) GoldCream else Color.White.copy(alpha = 0.45f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$d",
                                                color = Color.White,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 18.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (isSel) "ACTIVE" else if (posBetTotal > 0.0) "₹${posBetTotal.toInt()}" else "Tap",
                                            color = if (isSel) NeonGreen else if (posBetTotal > 0.0) GoldLight else TextSecondary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. STEP 1: BIG / SMALL (2.0X RETURN)
                item {
                    Text(
                        text = "STEP 1: BALL ${posNames[selectedPos]} • BIG OR SMALL (2X RETURN)",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val bigActive = activeBets["$selectedPos:BIG"] ?: 0.0
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(16.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.verticalGradient(
                                    if (bigActive > 0.0) listOf(GoldPrimary, GoldLight)
                                    else listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder)
                                )
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isBettingLocked) {
                                    placeBetForSelectedPos("BIG", "BIG")
                                }
                                .testTag("bet_5d_big_btn")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LuxuryBrushes.obsidianPopupCard)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "BIG",
                                    fontFamily = PlayfairDisplayFontFamily,
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 26.sp
                                )
                                Text("बड़ा (5, 6, 7, 8, 9)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = GoldPrimary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, ChampagneGold.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        "2.0X PAYOUT",
                                        color = GoldCream,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                if (bigActive > 0.0) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("My Bet: ₹${bigActive.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }

                        val smallActive = activeBets["$selectedPos:SMALL"] ?: 0.0
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.5.dp,
                                Brush.verticalGradient(
                                    if (smallActive > 0.0) listOf(Color(0xFF00E5FF), GoldCream)
                                    else listOf(Color(0xFF00B0FF).copy(alpha = 0.65f), DarkBorder)
                                )
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isBettingLocked) {
                                    placeBetForSelectedPos("SMALL", "SMALL")
                                }
                                .testTag("bet_5d_small_btn")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LuxuryBrushes.obsidianPopupCard)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "SMALL",
                                    fontFamily = PlayfairDisplayFontFamily,
                                    color = Color(0xFF60EFFF),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 26.sp
                                )
                                Text("छोटा (0, 1, 2, 3, 4)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xFF00B0FF).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, Color(0xFF00B0FF).copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        "2.0X PAYOUT",
                                        color = Color(0xFF80D8FF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                if (smallActive > 0.0) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("My Bet: ₹${smallActive.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // 4. STEP 2: COLOR PREDICTION (GREEN / VIOLET / RED)
                item {
                    Text(
                        text = "STEP 2: BALL ${posNames[selectedPos]} • COLOR PREDICTION",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val colorSpecs = listOf(
                        Triple("GREEN", Color(ParityColor.GREEN.hex), "1,3,7,9 • 2.0X"),
                        Triple("VIOLET", Color(ParityColor.VIOLET.hex), "0,5 • 4.5X"),
                        Triple("RED", Color(ParityColor.RED.hex), "2,4,6,8 • 2.0X")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        colorSpecs.forEach { (colorKey, colorTint, descLabel) ->
                            val activeColorBet = activeBets["$selectedPos:$colorKey"] ?: 0.0
                            val tag = when (colorKey) {
                                "GREEN" -> "bet_5d_green_btn"
                                "VIOLET" -> "bet_5d_violet_btn"
                                else -> "bet_5d_red_btn"
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (activeColorBet > 0.0) 1.8.dp else 1.2.dp,
                                    color = if (activeColorBet > 0.0) GoldCream else colorTint.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isBettingLocked) {
                                        placeBetForSelectedPos(colorKey, colorKey)
                                    }
                                    .testTag(tag)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colorTint.copy(alpha = 0.16f))
                                        .padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(colorTint)
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = colorKey,
                                        color = colorTint,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = descLabel,
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    if (activeColorBet > 0.0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "₹${activeColorBet.toInt()}",
                                            color = GoldCream,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. STEP 3: EXACT NUMBER PREDICTION (0-9 • 9.0X PAYOUT)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "STEP 3: BALL ${posNames[selectedPos]} EXACT NUMBER",
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                        Surface(color = NeonGreen.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                            Text(
                                "9.0X MEGA WIN",
                                color = NeonGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            (0..4).forEach { num ->
                                NumberBetBall(
                                    number = num,
                                    activeBet = activeBets["$selectedPos:$num"] ?: 0.0,
                                    enabled = !isBettingLocked,
                                    onSelect = { placeBetForSelectedPos(num.toString(), "#$num (9x)") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            (5..9).forEach { num ->
                                NumberBetBall(
                                    number = num,
                                    activeBet = activeBets["$selectedPos:$num"] ?: 0.0,
                                    enabled = !isBettingLocked,
                                    onSelect = { placeBetForSelectedPos(num.toString(), "#$num (9x)") }
                                )
                            }
                        }
                    }
                }

                // 6. CHIP & MULTIPLIER SELECTOR
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(14.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SELECT CHIP VALUE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "Current Bet: ₹${effectiveBetAmount.toInt()}",
                                    color = TextGold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            CasinoChipSelectorRow(
                                chips = listOf(10.0, 50.0, 100.0, 500.0, 1000.0),
                                selectedChip = selectedChipAmount,
                                enabled = !isBettingLocked,
                                onSelectChip = { selectedChipAmount = it }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Multiplier:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                listOf(1, 5, 10, 20).forEach { mul ->
                                    val isSel = selectedMultiplier == mul
                                    Surface(
                                        color = if (isSel) NeonGreen else DarkCardSurface,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .clickable { selectedMultiplier = mul }
                                            .padding(1.dp)
                                    ) {
                                        Text(
                                            text = "x$mul",
                                            color = if (isSel) DarkBackground else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. PAST 25 ROUNDS 5D HISTORY TABLE
                item {
                    Text("PAST 25 ROUNDS 5D HISTORY", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkCardSurface, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Period", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                                Text("A B C D E", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center)
                                Text("${posNames[selectedPos]} B/S", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                Text("Color", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            history.take(15).forEach { row ->
                                val d = row.digits.getOrElse(selectedPos) { row.primaryDigit }
                                val dIsBig = d >= 5
                                val dColor = when (d) {
                                    0, 5 -> ParityColor.VIOLET
                                    1, 3, 7, 9 -> ParityColor.GREEN
                                    else -> ParityColor.RED
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#${row.periodId.takeLast(5)}", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                                    Text(
                                        text = row.digits.joinToString(" "),
                                        color = GoldCream,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        Surface(
                                            color = if (dIsBig) GoldPrimary else Color(0xFF00B0FF),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "$d • ${if (dIsBig) "BIG" else "SMALL"}",
                                                color = DarkBackground,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.weight(0.9f), contentAlignment = Alignment.CenterEnd) {
                                        Text(
                                            text = dColor.name,
                                            color = Color(dColor.hex),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                            }
                        }
                    }
                }

                item {
                    InGameBetHistorySection(screen = AppScreen.FIVE_D_LOTTERY, repository = repository)
                }
            }
        }
    }

    if (showResultPopup && activePopupSettlement != null) {
        WingoResultPopupDialog(
            settlement = activePopupSettlement!!,
            gamePeriodLabel = "5D Lottery 1:30",
            onDismiss = { showResultPopup = false }
        )
    }
}

// =========================================================================
// 3. TRX WIN HASH LOTTERY (TRON Block Hash + Red/Green/Violet + Number)
// =========================================================================
@Composable
fun TrxWinScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var blockHeight by remember { mutableIntStateOf(67489210) }
    var blockHash by remember { mutableStateOf("000000000405a9f7...9e4b7") }
    var winningNum by remember { mutableIntStateOf(7) }
    var betChoice by remember { mutableStateOf("GREEN") } // GREEN, RED, VIOLET, BIG, SMALL
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var isHashing by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun playTrxHash() {
        if (isHashing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance!"
            return
        }
        if (!repository.deductBetAmount(selectedChip, "TRX Win $betChoice ₹${selectedChip.toInt()}")) return

        isHashing = true
        statusBanner = null
        scope.launch {
            delay(850L)
            blockHeight += 1
            val hexChars = "0123456789abcdef"
            val prefix = (1..14).map { hexChars[Random.nextInt(hexChars.length)] }.joinToString("")
            val forceWinTrx = adminConfig.trxWinOutcomeMode == "PLAYER_WIN"
            val forceLossTrx = adminConfig.trxWinOutcomeMode == "HOUSE_WIN"
            val num = when {
                forceWinTrx -> when (betChoice) {
                    "GREEN" -> listOf(1, 3, 7, 9).random()
                    "RED" -> listOf(2, 4, 6, 8).random()
                    "VIOLET" -> listOf(0, 5).random()
                    "BIG" -> Random.nextInt(5, 10)
                    else -> Random.nextInt(0, 5)
                }
                forceLossTrx -> when (betChoice) {
                    "GREEN" -> listOf(2, 4, 6, 8).random()
                    "RED" -> listOf(1, 3, 7, 9).random()
                    "VIOLET" -> listOf(1, 2, 3, 4, 6, 7, 8, 9).random()
                    "BIG" -> Random.nextInt(0, 5)
                    else -> Random.nextInt(5, 10)
                }
                else -> Random.nextInt(0, 10)
            }
            blockHash = "000000$prefix...$num"
            winningNum = num

            val isGreen = num in setOf(1, 3, 7, 9, 5)
            val isRed = num in setOf(2, 4, 6, 8, 0)
            val isViolet = num in setOf(0, 5)
            val won = when (betChoice) {
                "GREEN" -> isGreen
                "RED" -> isRed
                "VIOLET" -> isViolet
                "BIG" -> num >= 5
                else -> num <= 4
            }
            val mult = if (betChoice == "VIOLET") 4.5 else 1.98
            if (won) {
                val winAmt = selectedChip * mult
                repository.recordWin(winAmt, "TRX Win Block #$blockHeight ($num)")
                statusIsWin = true
                statusBanner = "⚡ TRX BLOCK #$blockHeight → Digit $num! Won ₹${String.format(Locale.US, "%.2f", winAmt)}"
            } else {
                repository.recordLoss(selectedChip, "TRX Loss Block #$blockHeight ($num)")
                statusIsWin = false
                statusBanner = "Block #$blockHeight Hash Digit: $num"
            }
            isHashing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "TRX WIN HASH",
                badge = "TRON",
                subtitle = "TRON Block Hash Result • Green/Red/Violet & Big/Small",
                accentColor = Color(0xFFAB47BC),
                walletBalance = walletBalance,
                backTestTag = "trx_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Color(0xFFAB47BC).copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BLOCK #$blockHeight", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(blockHash, color = Color(0xFFCE93D8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(if (winningNum % 2 == 1) NeonGreen else NeonRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$winningNum", color = Color.White, fontWeight = FontWeight.Black, fontSize = 26.sp)
                    }
                }
            }

            if (statusBanner != null) GameResultAlertBanner(statusBanner!!, statusIsWin)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("GREEN" to NeonGreen, "VIOLET" to Color(0xFFAB47BC), "RED" to NeonRed).forEach { (id, col) ->
                    val isSel = betChoice == id
                    Surface(
                        color = if (isSel) col else col.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, col),
                        modifier = Modifier.weight(1f).clickable(enabled = !isHashing) { betChoice = id }
                    ) {
                        Text(
                            text = id,
                            color = if (isSel) Color.White else col,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BIG", "SMALL").forEach { side ->
                    val isSel = betChoice == side
                    Surface(
                        color = if (isSel) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSel) GoldPrimary else DarkBorder),
                        modifier = Modifier.weight(1f).clickable(enabled = !isHashing) { betChoice = side }
                    ) {
                        Text(
                            text = "$side (1.98x)",
                            color = if (isSel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { playTrxHash() },
                enabled = !isHashing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFAB47BC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("trx_play_btn")
            ) {
                Text(if (isHashing) "MINING BLOCK..." else "VERIFY TRX HASH ₹${selectedChip.toInt()}", color = Color.White, fontWeight = FontWeight.Black)
            }

            InGameBetHistorySection(screen = AppScreen.TRX_WIN, repository = repository)
        }
    }
}

// =========================================================================
// 4. MOTO RACING LOTTERY (10 Superbikes • Lane 1-10 • Big/Small • Odd/Even)
// =========================================================================
@Composable
fun MotoRacingScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var winningBike by remember { mutableIntStateOf(7) }
    var selectedMode by remember { mutableStateOf("BIG") } // BIG (6-10), SMALL (1-5), ODD, EVEN
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var isRacing by remember { mutableStateOf(false) }
    var raceProgress by remember { mutableFloatStateOf(0f) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun startRace() {
        if (isRacing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance!"
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Moto Racing $selectedMode ₹${selectedChip.toInt()}")) return

        isRacing = true
        statusBanner = null
        scope.launch {
            for (p in 1..10) {
                raceProgress = p / 10f
                delay(90L)
            }
            val forceWinMoto = adminConfig.motoRacingOutcomeMode == "PLAYER_WIN"
            val forceLossMoto = adminConfig.motoRacingOutcomeMode == "HOUSE_WIN"
            val bike = when {
                forceWinMoto -> when (selectedMode) {
                    "BIG" -> Random.nextInt(6, 11)
                    "SMALL" -> Random.nextInt(1, 6)
                    "ODD" -> listOf(1, 3, 5, 7, 9).random()
                    else -> listOf(2, 4, 6, 8, 10).random()
                }
                forceLossMoto -> when (selectedMode) {
                    "BIG" -> Random.nextInt(1, 6)
                    "SMALL" -> Random.nextInt(6, 11)
                    "ODD" -> listOf(2, 4, 6, 8, 10).random()
                    else -> listOf(1, 3, 5, 7, 9).random()
                }
                else -> Random.nextInt(1, 11)
            }
            winningBike = bike
            val won = when (selectedMode) {
                "BIG" -> bike >= 6
                "SMALL" -> bike <= 5
                "ODD" -> bike % 2 == 1
                else -> bike % 2 == 0
            }
            if (won) {
                val winAmt = selectedChip * 1.98
                repository.recordWin(winAmt, "Moto Racing Bike #$bike Win")
                statusIsWin = true
                statusBanner = "🏍️ BIKE #$bike WON! Payout ₹${String.format(Locale.US, "%.2f", winAmt)}"
            } else {
                repository.recordLoss(selectedChip, "Moto Racing Bike #$bike Loss")
                statusIsWin = false
                statusBanner = "🏍️ Finish: Bike #$bike (${if (bike >= 6) "Big" else "Small"})"
            }
            raceProgress = 0f
            isRacing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "MOTO RACING",
                badge = "1-10 RACE",
                subtitle = "Superbike Podium Lottery • Big(6-10) / Small(1-5)",
                accentColor = NeonRed,
                walletBalance = walletBalance,
                backTestTag = "moto_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, NeonRed.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isRacing) "🏍️ SUPERBIKES RACING..." else "🏁 LAST PODIUM WINNER: BIKE #$winningBike",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (isRacing) raceProgress else 1f },
                        color = NeonRed,
                        trackColor = DarkCardSurface,
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "#$winningBike",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 30.sp
                    )
                }
            }

            if (statusBanner != null) GameResultAlertBanner(statusBanner!!, statusIsWin)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BIG (6-10)" to "BIG", "SMALL (1-5)" to "SMALL", "ODD" to "ODD", "EVEN" to "EVEN").forEach { (label, id) ->
                    val isSel = selectedMode == id
                    Surface(
                        color = if (isSel) NeonRed else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSel) NeonRed else DarkBorder),
                        modifier = Modifier.weight(1f).clickable(enabled = !isRacing) { selectedMode = id }
                    ) {
                        Column(modifier = Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = if (isSel) Color.White else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            Text("1.98x", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { startRace() },
                enabled = !isRacing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("moto_race_btn")
            ) {
                Text(if (isRacing) "RACING..." else "START MOTO RACE ₹${selectedChip.toInt()} 🏍️", color = Color.White, fontWeight = FontWeight.Black)
            }

            InGameBetHistorySection(screen = AppScreen.MOTO_RACING, repository = repository)
        }
    }
}
