package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class FpcSymbol(
    val id: Int,
    val name: String,
    val emoji: String,
    val accent: Color,
    val hitRate: String
)

@Composable
fun FishPrawnCrabScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    val symbols = remember {
        listOf(
            FpcSymbol(0, "Fish", "🐟", Color(0xFFFF7043), "36.7%"),
            FpcSymbol(1, "Prawn", "🦐", Color(0xFF4CAF50), "48.3%"),
            FpcSymbol(2, "Gourd", "🍐", Color(0xFF42A5F5), "31.7%"),
            FpcSymbol(3, "Deer", "🦌", Color(0xFF5C6BC0), "36.7%"),
            FpcSymbol(4, "Crab", "🦀", Color(0xFF26A69A), "36.7%"),
            FpcSymbol(5, "Rooster", "🐓", Color(0xFFFF5722), "40.0%")
        )
    }

    var selectedChip by remember { mutableStateOf(20.0) }
    var symbolBets by remember { mutableStateOf<Map<Int, Double>>(emptyMap()) }
    var rolledDice by remember { mutableStateOf(listOf(0, 1, 4)) }
    var recentTriples by remember {
        mutableStateOf(listOf(listOf(4, 0, 4), listOf(3, 5, 3), listOf(4, 4, 2)))
    }
    var isRolling by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val totalBet = symbolBets.values.sum()

    fun evaluateDice(dice: List<Int>): Double {
        var total = 0.0
        symbolBets.forEach { (symId, stake) ->
            if (stake > 0) {
                val matches = dice.count { it == symId }
                if (matches > 0) {
                    // 1:1 -> 2x return, 2:1 -> 3x return, 3:1 -> 4x return
                    total += stake * (matches + 1)
                }
            }
        }
        return total
    }

    fun pickDiceOutcome(): List<Int> {
        return when (adminConfig.fishPrawnCrabOutcomeMode) {
            "PLAYER_WIN" -> {
                val topPicked = symbolBets.maxByOrNull { it.value }?.key ?: 0
                val other = (0..5).filter { it != topPicked }.random()
                listOf(topPicked, topPicked, other)
            }
            "HOUSE_WIN" -> {
                val nonBet = (0..5).filter { (symbolBets[it] ?: 0.0) <= 0.0 }
                if (nonBet.isNotEmpty()) {
                    List(3) { nonBet.random() }
                } else {
                    val leastBet = symbolBets.minByOrNull { it.value }?.key ?: 0
                    listOf(leastBet, leastBet, leastBet)
                }
            }
            else -> List(3) { (0..5).random() }
        }
    }

    fun rollThreeDice() {
        if (isRolling) return
        if (totalBet <= 0.0) {
            resultIsWin = false
            resultMessage = "Place chips on Fish, Prawn, Gourd, Deer, Crab or Rooster!"
            return
        }
        if (walletBalance < totalBet) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(totalBet, "Fish Prawn Crab 2 Bet")) return

        isRolling = true
        resultMessage = null
        val targetDice = pickDiceOutcome()

        coroutineScope.launch {
            repeat(6) {
                rolledDice = List(3) { (0..5).random() }
                delay(120)
            }
            rolledDice = targetDice
            recentTriples = (listOf(targetDice) + recentTriples).take(6)

            val payout = evaluateDice(targetDice)
            val rounded = String.format(Locale.US, "%.2f", payout).toDouble()
            val diceNames = targetDice.joinToString(" ") { symbols[it].emoji }
            if (rounded > 0.0) {
                repository.recordWin(rounded, "Fish Prawn Crab ($diceNames)")
                resultIsWin = true
                resultMessage = "$diceNames — WON ₹${String.format(Locale.US, "%.2f", rounded)}!"
            } else {
                repository.recordLoss(totalBet, "Fish Prawn Crab ($diceNames)")
                resultIsWin = false
                resultMessage = "Dice: $diceNames — No match!"
            }
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "FISH PRAWN CRAB 2",
                badge = "3:1",
                subtitle = "Kingmidas 6-Symbol Dice Table",
                accentColor = Color(0xFFFF5252),
                walletBalance = walletBalance,
                backTestTag = "fish_prawn_crab_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF42080E),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Dealer & 3 Rolled Dice Tray
            Surface(
                color = Color(0xFF6B0F1A),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isRolling) "🎲 SHAKING DICE CUP..." else "🏮 DEALER DICE RESULT (1:1 • 2:1 • 3:1)",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rolledDice.forEach { symIdx ->
                            val sym = symbols[symIdx]
                            Surface(
                                color = Color(0xFFF5EFE6),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(2.dp, GoldPrimary),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(sym.emoji, fontSize = 28.sp)
                                    Text(sym.name, color = Color(0xFF3E2723), fontWeight = FontWeight.Black, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2x3 Betting Felt Tiles
            for (r in 0..1) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0..2) {
                        val sym = symbols[r * 3 + c]
                        val stake = symbolBets[sym.id] ?: 0.0
                        Surface(
                            color = Color(0xFF7B101C),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (stake > 0) 2.2.dp else 1.2.dp,
                                color = if (stake > 0) GoldPrimary else Color(0xFFA94442)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(104.dp)
                                .clickable(enabled = !isRolling) {
                                    symbolBets = symbolBets.toMutableMap().apply {
                                        this[sym.id] = (this[sym.id] ?: 0.0) + selectedChip
                                    }
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier.padding(6.dp)
                            ) {
                                Surface(
                                    color = Color(0xFFEFE6D5),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(sym.emoji, fontSize = 28.sp)
                                    }
                                }
                                Text(sym.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Text(
                                    text = if (stake > 0) "BET ₹${stake.toInt()}" else "1x Rate: ${sym.hitRate}",
                                    color = if (stake > 0) GoldPrimary else Color(0xFFFFCDD2),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // Past Dice Bead Strip
            Surface(
                color = Color(0xFF520B13),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF8C1D2A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HISTORY:", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentTriples.take(4).forEach { triple ->
                            Surface(
                                color = Color(0xFFF3EAD8),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = triple.joinToString("") { symbols[it].emoji },
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CasinoChipSelectorRow(
                        chips = listOf(5.0, 10.0, 20.0, 50.0, 100.0),
                        selectedChip = selectedChip,
                        enabled = !isRolling,
                        onSelectChip = { selectedChip = it }
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                symbolBets = emptyMap()
                                resultMessage = null
                            },
                            enabled = !isRolling && totalBet > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("CLEAR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { rollThreeDice() },
                            enabled = !isRolling,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("fpc_roll_btn")
                        ) {
                            Text(
                                text = if (isRolling) "ROLLING DICE..." else "ROLL 3 DICE (₹${totalBet.toInt()}) 🎲",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.FISH_PRAWN_CRAB,
                repository = repository
            )
        }
    }
}
