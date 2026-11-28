package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
// 2. 5D LOTTERY (Positions A-B-C-D-E • Big/Small • Exact Digit 9x)
// =========================================================================
@Composable
fun FiveDLotteryScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var digits by remember { mutableStateOf(listOf(5, 8, 2, 7, 4)) }
    var selectedPos by remember { mutableIntStateOf(0) } // A..E
    var betSide by remember { mutableStateOf("BIG") } // BIG, SMALL, ODD, EVEN
    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var isDrawing by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val posNames = listOf("A", "B", "C", "D", "E")

    fun draw5D() {
        if (isDrawing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds first."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "5D ${posNames[selectedPos]} $betSide ₹${selectedChip.toInt()}")) return

        isDrawing = true
        statusBanner = null
        scope.launch {
            repeat(10) {
                digits = List(5) { Random.nextInt(0, 10) }
                delay(65L)
            }
            val finalDigits = MutableList(5) { Random.nextInt(0, 10) }
            val forceWin5D = adminConfig.fiveDOutcomeMode == "PLAYER_WIN"
            val forceLoss5D = adminConfig.fiveDOutcomeMode == "HOUSE_WIN"
            if (forceWin5D) {
                finalDigits[selectedPos] = when (betSide) {
                    "BIG" -> Random.nextInt(5, 10)
                    "SMALL" -> Random.nextInt(0, 5)
                    "ODD" -> listOf(1, 3, 5, 7, 9).random()
                    else -> listOf(0, 2, 4, 6, 8).random()
                }
            } else if (forceLoss5D) {
                finalDigits[selectedPos] = when (betSide) {
                    "BIG" -> Random.nextInt(0, 5)
                    "SMALL" -> Random.nextInt(5, 10)
                    "ODD" -> listOf(0, 2, 4, 6, 8).random()
                    else -> listOf(1, 3, 5, 7, 9).random()
                }
            }
            digits = finalDigits
            val targetDigit = finalDigits[selectedPos]
            val won = when (betSide) {
                "BIG" -> targetDigit >= 5
                "SMALL" -> targetDigit <= 4
                "ODD" -> targetDigit % 2 == 1
                else -> targetDigit % 2 == 0
            }
            if (won) {
                val winAmt = selectedChip * 1.98
                repository.recordWin(winAmt, "5D ${posNames[selectedPos]}=$targetDigit Win")
                statusIsWin = true
                statusBanner = "🎯 5D WIN! Pos ${posNames[selectedPos]} = $targetDigit → +₹${String.format(Locale.US, "%.2f", winAmt)}"
            } else {
                repository.recordLoss(selectedChip, "5D ${posNames[selectedPos]}=$targetDigit Loss")
                statusIsWin = false
                statusBanner = "Result ${finalDigits.joinToString(" ")} • Pos ${posNames[selectedPos]}=$targetDigit"
            }
            isDrawing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "5D LOTTERY",
                badge = "5D",
                subtitle = "A • B • C • D • E Ball Draw & Sum Prediction",
                accentColor = NeonGreen,
                walletBalance = walletBalance,
                backTestTag = "five_d_back_btn",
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
                border = BorderStroke(1.2.dp, NeonGreen.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("5D LIVE RESULT • SUM ${digits.sum()}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        digits.forEachIndexed { idx, d ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(posNames[idx], color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(if (idx == selectedPos) GoldPrimary else DarkCardSurface)
                                        .border(1.5.dp, if (idx == selectedPos) Color.White else NeonGreen, CircleShape)
                                        .clickable { if (!isDrawing) selectedPos = idx },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$d", color = if (idx == selectedPos) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) GameResultAlertBanner(statusBanner!!, statusIsWin)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BIG", "SMALL", "ODD", "EVEN").forEach { side ->
                    val isSel = betSide == side
                    Surface(
                        color = if (isSel) NeonGreen else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSel) NeonGreen else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isDrawing) { betSide = side }
                    ) {
                        Column(modifier = Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(side, color = if (isSel) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Text("1.98x", color = if (isSel) DarkBackground else GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                onClick = { draw5D() },
                enabled = !isDrawing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("five_d_draw_btn")
            ) {
                Text(if (isDrawing) "DRAWING 5D..." else "DRAW 5D (${posNames[selectedPos]} $betSide) ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            InGameBetHistorySection(screen = AppScreen.FIVE_D_LOTTERY, repository = repository)
        }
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
