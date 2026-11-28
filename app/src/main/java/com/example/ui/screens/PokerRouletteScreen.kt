package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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

private data class PokerCardOption(
    val key: String,
    val rank: String,
    val suit: String,
    val isRed: Boolean
)

@Composable
fun PokerRouletteScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    val ranks = remember { listOf("K", "Q", "J") }
    val suits = remember { listOf("♠", "♥", "♣", "♦") }
    val allCards = remember {
        ranks.flatMap { r ->
            suits.map { s ->
                PokerCardOption("$r$s", r, s, s == "♥" || s == "♦")
            }
        }
    }

    var selectedChip by remember { mutableStateOf(20.0) }
    var cardBets by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var rankBets by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var suitBets by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }

    var wheelAngle by remember { mutableStateOf(0f) }
    val animAngle by animateFloatAsState(
        targetValue = wheelAngle,
        animationSpec = tween(2200, easing = FastOutSlowInEasing),
        label = "poker_wheel"
    )
    var isSpinning by remember { mutableStateOf(false) }
    var winningCard by remember { mutableStateOf(PokerCardOption("Q♦", "Q", "♦", true)) }
    var roadmap by remember {
        mutableStateOf(
            listOf("Q♦", "Q♣", "J♦", "K♠", "Q♥", "J♠", "Q♣", "Q♦", "Q♣", "K♠", "Q♣", "Q♣", "J♣", "Q♦")
        )
    }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val totalStake = cardBets.values.sum() + rankBets.values.sum() + suitBets.values.sum()

    fun evaluateCardPayout(card: PokerCardOption): Double {
        var win = (cardBets[card.key] ?: 0.0) * 10.0
        win += (rankBets[card.rank] ?: 0.0) * 2.9
        win += (suitBets[card.suit] ?: 0.0) * 3.9
        return win
    }

    fun pickOutcomeCard(): PokerCardOption {
        return when (adminConfig.pokerRouletteOutcomeMode) {
            "PLAYER_WIN" -> allCards.maxByOrNull { evaluateCardPayout(it) } ?: allCards.random()
            "HOUSE_WIN" -> allCards.filter { evaluateCardPayout(it) <= 0.01 }.randomOrNull()
                ?: allCards.minByOrNull { evaluateCardPayout(it) } ?: allCards.first()
            else -> allCards.random()
        }
    }

    fun spinPokerWheel() {
        if (isSpinning) return
        if (totalStake <= 0.0) {
            resultIsWin = false
            resultMessage = "Tap any Card (10x), Any K/Q/J (2.9x) or Any Suit (3.9x) first!"
            return
        }
        if (walletBalance < totalStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(totalStake, "Poker Roulette Bet")) return

        isSpinning = true
        resultMessage = null
        val target = pickOutcomeCard()
        val idx = allCards.indexOf(target).coerceAtLeast(0)
        wheelAngle += 1080f + (idx * 30f)

        coroutineScope.launch {
            delay(2250)
            winningCard = target
            roadmap = (listOf(target.key) + roadmap).take(14)

            val payout = evaluateCardPayout(target)
            val rounded = String.format(Locale.US, "%.2f", payout).toDouble()
            if (rounded > 0.0) {
                repository.recordWin(rounded, "Poker Roulette ${target.key}")
                resultIsWin = true
                resultMessage = "🃏 Card ${target.key} — WON ₹${String.format(Locale.US, "%.2f", rounded)}!"
            } else {
                repository.recordLoss(totalStake, "Poker Roulette ${target.key}")
                resultIsWin = false
                resultMessage = "Card ${target.key} — Better luck next round!"
            }
            isSpinning = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "POKER ROULETTE",
                badge = "10X",
                subtitle = "Kingmidas J-Q-K × Suit Wheel",
                accentColor = Color(0xFFAB47BC),
                walletBalance = walletBalance,
                backTestTag = "poker_roulette_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A2E1F),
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
            // Roadmap Strip
            Surface(
                color = Color(0xFFF6F6F6),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(roadmap) { idx, key ->
                        val isRed = key.contains("♥") || key.contains("♦")
                        Surface(
                            color = if (idx == 0) Color(0xFFE8F5E9) else Color.White,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(if (idx == 0) 2.dp else 0.8.dp, if (idx == 0) NeonGreen else Color(0xFFCBD5E1))
                        ) {
                            Text(
                                text = key,
                                color = if (isRed) Color(0xFFD50000) else Color(0xFF1E293B),
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Concentric Poker Wheel (Outer Rank, Inner Suit)
            Surface(
                color = Color(0xFF14422F),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            rotate(animAngle, pivot = c) {
                                for (i in 0..11) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFF7B1FA2) else Color(0xFFAB47BC),
                                        startAngle = i * 30f,
                                        sweepAngle = 30f,
                                        useCenter = true
                                    )
                                }
                            }
                            rotate(-animAngle * 0.7f, pivot = c) {
                                val pad = size.width * 0.22f
                                for (i in 0..3) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFF1A237E) else Color(0xFF283593),
                                        startAngle = i * 90f,
                                        sweepAngle = 90f,
                                        useCenter = true,
                                        topLeft = Offset(pad, pad),
                                        size = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2)
                                    )
                                }
                            }
                            drawCircle(color = GoldPrimary, radius = size.minDimension / 2f, style = Stroke(3f))
                        }

                        Surface(
                            color = Color(0xFF0A2E1F),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(2.dp, GoldPrimary)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isSpinning) "?" else winningCard.rank,
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 20.sp
                                )
                                Text(
                                    text = if (isSpinning) "..." else winningCard.suit,
                                    color = if (winningCard.isRed) Color(0xFFFF5252) else Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("PAYOUT ODDS", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text("• Exact Card: 10.0x", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("• Any Suit (♠ ♥ ♣ ♦): 3.9x", color = Color(0xFF80D8FF), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("• Any Rank (K / Q / J): 2.9x", color = Color(0xFFE040FB), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Total Stake: ₹${totalStake.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }

            // 3 Rows (K, Q, J) x 4 Suits + Any Rank column
            ranks.forEach { rank ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    suits.forEach { suit ->
                        val key = "$rank$suit"
                        val isRed = suit == "♥" || suit == "♦"
                        val stake = cardBets[key] ?: 0.0
                        Surface(
                            color = if (winningCard.key == key && !isSpinning) Color(0xFFFFFDE7) else Color(0xFFECEFF1),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(if (stake > 0) 2.2.dp else 1.dp, if (stake > 0) GoldPrimary else Color(0xFF607D8B)),
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clickable(enabled = !isSpinning) {
                                    cardBets = cardBets.toMutableMap().apply { this[key] = (this[key] ?: 0.0) + selectedChip }
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "$rank $suit",
                                    color = if (isRed) Color(0xFFD50000) else Color(0xFF111827),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (stake > 0) "₹${stake.toInt()}" else "10x BET",
                                    color = if (stake > 0) Color(0xFFE65100) else Color(0xFF475569),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }

                    val rStake = rankBets[rank] ?: 0.0
                    Surface(
                        color = if (rStake > 0) Color(0xFF7B1FA2) else Color(0xFF4A148C),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (rStake > 0) 2.dp else 1.dp, if (rStake > 0) GoldPrimary else Color(0xFFCE93D8)),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(58.dp)
                            .clickable(enabled = !isSpinning) {
                                rankBets = rankBets.toMutableMap().apply { this[rank] = (this[rank] ?: 0.0) + selectedChip }
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Any $rank", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            Text(
                                text = if (rStake > 0) "₹${rStake.toInt()}" else "2.9x",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }

            // Bottom Suit Row (Any ♠ ♥ ♣ ♦ - 3.9x)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                suits.forEach { suit ->
                    val isRed = suit == "♥" || suit == "♦"
                    val sStake = suitBets[suit] ?: 0.0
                    Surface(
                        color = if (sStake > 0) Color(0xFF0277BD) else Color(0xFF1565C0),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (sStake > 0) 2.dp else 1.dp, if (sStake > 0) GoldPrimary else Color(0xFF81D4FA)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(enabled = !isSpinning) {
                                suitBets = suitBets.toMutableMap().apply { this[suit] = (this[suit] ?: 0.0) + selectedChip }
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Any $suit",
                                color = if (isRed) Color(0xFFFFCDD2) else Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (sStake > 0) "₹${sStake.toInt()}" else "3.9x",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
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
                        enabled = !isSpinning,
                        onSelectChip = { selectedChip = it }
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                cardBets = emptyMap()
                                rankBets = emptyMap()
                                suitBets = emptyMap()
                                resultMessage = null
                            },
                            enabled = !isSpinning && totalStake > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("CLEAR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { spinPokerWheel() },
                            enabled = !isSpinning,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("poker_roulette_spin_btn")
                        ) {
                            Text(
                                text = if (isSpinning) "SPINNING CARDS..." else "SPIN POKER WHEEL (₹${totalStake.toInt()}) ♠️",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.POKER_ROULETTE,
                repository = repository
            )
        }
    }
}
