package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round
import kotlin.random.Random

private data class WinfixTableCard(val rank: Int, val suit: String) {
    val label: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }
    val isRed: Boolean get() = suit == "♥️" || suit == "♦️"
    val aceHighRank: Int get() = if (rank == 1) 14 else rank
}

private val tableSuits = listOf("♠️", "♥️", "♦️", "♣️")

private fun scoreTeenPattiHand(hand: List<WinfixTableCard>): Pair<Int, String> {
    val ranks = hand.map { it.aceHighRank }.sortedDescending()
    val suits = hand.map { it.suit }.toSet()
    val isFlush = suits.size == 1
    val isSeq = (ranks[0] - ranks[1] == 1 && ranks[1] - ranks[2] == 1) ||
        ranks == listOf(14, 3, 2)
    val isTrail = ranks[0] == ranks[1] && ranks[1] == ranks[2]
    val isPair = ranks[0] == ranks[1] || ranks[1] == ranks[2] || ranks[0] == ranks[2]
    val tieBreak = ranks[0] * 400 + ranks[1] * 20 + ranks[2]
    return when {
        isTrail -> (600_000 + tieBreak) to "TRAIL"
        isFlush && isSeq -> (500_000 + tieBreak) to "PURE SEQ"
        isSeq -> (400_000 + tieBreak) to "SEQUENCE"
        isFlush -> (300_000 + tieBreak) to "COLOR"
        isPair -> (200_000 + tieBreak) to "PAIR"
        else -> (100_000 + tieBreak) to "HIGH CARD"
    }
}

// =============================================================================
// 5. WINFIX TEEN PATTI 20-20 (PLAYER A vs PLAYER B + PAIR PLUS / TRAIL)
// =============================================================================
@Composable
fun WinfixTp2020Screen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedSide by remember { mutableStateOf("PLAYER_A") } // PLAYER_A, PLAYER_B, PAIR_PLUS, TRAIL
    var isDealing by remember { mutableStateOf(false) }
    var handA by remember { mutableStateOf(listOf(WinfixTableCard(1, "♠️"), WinfixTableCard(13, "♠️"), WinfixTableCard(12, "♠️"))) }
    var handB by remember { mutableStateOf(listOf(WinfixTableCard(10, "♥️"), WinfixTableCard(10, "♦️"), WinfixTableCard(8, "♣️"))) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val options = remember {
        listOf(
            Triple("PLAYER_A", "PLAYER A", 1.98),
            Triple("PLAYER_B", "PLAYER B", 1.98),
            Triple("PAIR_PLUS", "PAIR PLUS+", 3.50),
            Triple("TRAIL", "ANY TRAIL", 25.00)
        )
    }

    fun deal2020() {
        if (isDealing) return
        val (_, title, mult) = options.first { it.first == selectedSide }
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Teen Patti 20-20."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Teen Patti 20-20 $title ₹${selectedChip.toInt()}")) return

        isDealing = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            val fullDeck = (1..13).flatMap { r -> tableSuits.map { s -> WinfixTableCard(r, s) } }
            repeat(4) {
                delay(120L)
                val sh = fullDeck.shuffled()
                handA = sh.take(3)
                handB = sh.drop(3).take(3)
            }

            val mode = adminConfig.winfixTp2020OutcomeMode
            var finalA: List<WinfixTableCard>
            var finalB: List<WinfixTableCard>
            when (mode) {
                "PLAYER_WIN" -> {
                    when (selectedSide) {
                        "PLAYER_A" -> {
                            finalA = listOf(WinfixTableCard(1, "♠️"), WinfixTableCard(13, "♠️"), WinfixTableCard(12, "♠️"))
                            finalB = listOf(WinfixTableCard(9, "♥️"), WinfixTableCard(5, "♦️"), WinfixTableCard(2, "♣️"))
                        }
                        "PLAYER_B" -> {
                            finalA = listOf(WinfixTableCard(8, "♠️"), WinfixTableCard(4, "♦️"), WinfixTableCard(2, "♣️"))
                            finalB = listOf(WinfixTableCard(1, "♥️"), WinfixTableCard(13, "♥️"), WinfixTableCard(12, "♥️"))
                        }
                        "PAIR_PLUS" -> {
                            finalA = listOf(WinfixTableCard(11, "♠️"), WinfixTableCard(11, "♥️"), WinfixTableCard(5, "♦️"))
                            finalB = listOf(WinfixTableCard(8, "♣️"), WinfixTableCard(6, "♦️"), WinfixTableCard(3, "♠️"))
                        }
                        else -> {
                            finalA = listOf(WinfixTableCard(1, "♠️"), WinfixTableCard(1, "♥️"), WinfixTableCard(1, "♦️"))
                            finalB = listOf(WinfixTableCard(10, "♣️"), WinfixTableCard(7, "♦️"), WinfixTableCard(3, "♠️"))
                        }
                    }
                }
                "HOUSE_WIN" -> {
                    if (selectedSide == "PLAYER_B") {
                        finalA = listOf(WinfixTableCard(1, "♠️"), WinfixTableCard(13, "♠️"), WinfixTableCard(12, "♠️"))
                        finalB = listOf(WinfixTableCard(7, "♥️"), WinfixTableCard(4, "♦️"), WinfixTableCard(2, "♣️"))
                    } else {
                        finalA = listOf(WinfixTableCard(7, "♠️"), WinfixTableCard(4, "♦️"), WinfixTableCard(2, "♣️"))
                        finalB = listOf(WinfixTableCard(1, "♥️"), WinfixTableCard(13, "♥️"), WinfixTableCard(12, "♥️"))
                    }
                }
                else -> {
                    val sh = fullDeck.shuffled()
                    finalA = sh.take(3)
                    finalB = sh.drop(3).take(3)
                }
            }

            handA = finalA
            handB = finalB
            val (sA, tagA) = scoreTeenPattiHand(finalA)
            val (sB, tagB) = scoreTeenPattiHand(finalB)
            val won = when (selectedSide) {
                "PLAYER_A" -> sA >= sB
                "PLAYER_B" -> sB > sA
                "PAIR_PLUS" -> sA >= 200_000 || sB >= 200_000
                else -> sA >= 600_000 || sB >= 600_000
            }

            if (won) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Teen Patti 20-20 Won ($title • A:$tagA B:$tagB)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🃏 $title WON ${mult}x (A: $tagA | B: $tagB)! +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Teen Patti 20-20 Lost (A:$tagA B:$tagB)")
                statusIsWin = false
                statusBanner = "🃏 Hand Result: A ($tagA) vs B ($tagB) • -₹${selectedChip.toInt()}"
            }
            isDealing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "TEEN PATTI 20-20",
                badge = "WINFIX",
                subtitle = "Player A vs Player B + Pair Plus (3.5x) & Trail (25x)",
                accentColor = Color(0xFFFF9100),
                walletBalance = walletBalance,
                backTestTag = "winfix_tp2020_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_TP_2020
            )
        },
        containerColor = Color(0xFF170B06)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("PLAYER A" to handA, "PLAYER B" to handB).forEach { (label, hand) ->
                    val (_, handTag) = scoreTeenPattiHand(hand)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF24130B)),
                        border = BorderStroke(1.4.dp, GoldPrimary.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(label, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                hand.forEach { c ->
                                    Surface(color = Color(0xFFFFF8E1), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "${c.label}${c.suit}",
                                            color = if (c.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Text(handTag, color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (id, title, mult) ->
                    val sel = selectedSide == id
                    Surface(
                        color = if (sel) Color(0xFFFF9100).copy(alpha = 0.28f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (sel) GoldLight else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isDealing) { selectedSide = id }
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp, textAlign = TextAlign.Center)
                            Text("${mult}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                enabled = !isDealing,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { deal2020() },
                enabled = !isDealing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_tp2020_deal_btn")
            ) {
                Text(if (isDealing) "DEALING..." else "DEAL 20-20 ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_TP_2020, repository = repository)
        }
    }
}

// =============================================================================
// 6. WINFIX ANDAR BAHAR EXPRESS
// =============================================================================
@Composable
fun WinfixAndarBaharScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedSide by remember { mutableStateOf("ANDAR") } // ANDAR (1.90x), BAHAR (2.00x)
    var isDealing by remember { mutableStateOf(false) }
    var jokerCard by remember { mutableStateOf(WinfixTableCard(7, "♠️")) }
    var andarPile by remember { mutableStateOf(listOf<WinfixTableCard>()) }
    var baharPile by remember { mutableStateOf(listOf<WinfixTableCard>()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun dealAndarBahar() {
        if (isDealing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Andar Bahar Express."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Winfix Andar Bahar $selectedSide ₹${selectedChip.toInt()}")) return

        isDealing = true
        statusBanner = null
        andarPile = emptyList()
        baharPile = emptyList()
        CasinoSoundEffects.playClick()

        scope.launch {
            val j = WinfixTableCard(Random.nextInt(1, 14), tableSuits.random())
            jokerCard = j
            val mode = adminConfig.winfixAndarBaharOutcomeMode
            val targetWinSide = when (mode) {
                "PLAYER_WIN" -> selectedSide
                "HOUSE_WIN" -> if (selectedSide == "ANDAR") "BAHAR" else "ANDAR"
                else -> if (Random.nextBoolean()) "ANDAR" else "BAHAR"
            }

            val fillerRanks = (1..13).filter { it != j.rank }
            val fillerCount = Random.nextInt(2, 5) * 2 + if (targetWinSide == "BAHAR") 1 else 0
            for (step in 0 until fillerCount) {
                delay(150L)
                val c = WinfixTableCard(fillerRanks.random(), tableSuits.random())
                if (step % 2 == 0) andarPile = (andarPile + c).takeLast(5)
                else baharPile = (baharPile + c).takeLast(5)
            }
            delay(180L)
            val matchSuit = tableSuits.first { it != j.suit }
            val matchCard = WinfixTableCard(j.rank, matchSuit)
            if (targetWinSide == "ANDAR") andarPile = (andarPile + matchCard).takeLast(5)
            else baharPile = (baharPile + matchCard).takeLast(5)

            val won = targetWinSide == selectedSide
            val mult = if (selectedSide == "ANDAR") 1.90 else 2.00
            if (won) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Winfix Andar Bahar Won ($targetWinSide matched ${j.label})")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🃏 $targetWinSide MATCHED ${j.label}${matchSuit}! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Winfix Andar Bahar Lost ($targetWinSide matched ${j.label})")
                statusIsWin = false
                statusBanner = "🃏 $targetWinSide matched ${j.label}${matchSuit} • -₹${selectedChip.toInt()}"
            }
            isDealing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "ANDAR BAHAR EXPRESS",
                badge = "WINFIX",
                subtitle = "Match Center Joker Card • Andar 1.9x / Bahar 2.0x",
                accentColor = Color(0xFF18FFFF),
                walletBalance = walletBalance,
                backTestTag = "winfix_ab_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_ANDAR_BAHAR
            )
        },
        containerColor = Color(0xFF041918)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B2A28)),
                border = BorderStroke(1.5.dp, Color(0xFF18FFFF).copy(alpha = 0.65f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("CENTER JOKER CARD", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Surface(
                        color = Color(0xFFFFF8E1),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, GoldPrimary),
                        modifier = Modifier.size(width = 74.dp, height = 100.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(jokerCard.label, color = if (jokerCard.isRed) Color(0xFFD32F2F) else Color(0xFF111827), fontWeight = FontWeight.Black, fontSize = 26.sp)
                            Text(jokerCard.suit, fontSize = 20.sp)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("ANDAR", andarPile, NeonGreen),
                            Triple("BAHAR", baharPile, Color(0xFFFF5252))
                        ).forEach { (title, pile, accent) ->
                            Surface(
                                color = Color(0xFF061514),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 72.dp)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(title, color = accent, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(pile) { c ->
                                            Surface(color = Color(0xFFFFF8E1), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    "${c.label}${c.suit}",
                                                    color = if (c.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple("ANDAR", "ANDAR (IN)", 1.90), Triple("BAHAR", "BAHAR (OUT)", 2.00)).forEach { (id, label, mult) ->
                    val sel = selectedSide == id
                    val col = if (id == "ANDAR") NeonGreen else Color(0xFFFF5252)
                    Surface(
                        color = if (sel) col.copy(alpha = 0.25f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, if (sel) GoldLight else col.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isDealing) { selectedSide = id }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Text("${mult}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                enabled = !isDealing,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { dealAndarBahar() },
                enabled = !isDealing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18FFFF)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_ab_deal_btn")
            ) {
                Text(if (isDealing) "DEALING CARDS..." else "DEAL ON $selectedSide ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_ANDAR_BAHAR, repository = repository)
        }
    }
}

// =============================================================================
// 7. WINFIX LUCKY 7 CARD (LOW / LUCKY 7 12X / HIGH)
// =============================================================================
@Composable
fun WinfixLucky7Screen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedPick by remember { mutableStateOf("LOW") } // LOW (2.0x), SEVEN (12.0x), HIGH (2.0x), RED (1.95x), BLACK (1.95x)
    var isDrawing by remember { mutableStateOf(false) }
    var centerCard by remember { mutableStateOf(WinfixTableCard(7, "♥️")) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val picks = remember {
        listOf(
            Triple("LOW", "7 DOWN (A–6)", 2.00),
            Triple("SEVEN", "LUCKY 7", 12.00),
            Triple("HIGH", "7 UP (8–K)", 2.00),
            Triple("RED", "RED ♥️♦️", 1.95),
            Triple("BLACK", "BLACK ♠️♣️", 1.95)
        )
    }

    fun drawLucky7() {
        if (isDrawing) return
        val (_, label, mult) = picks.first { it.first == selectedPick }
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Winfix Lucky 7."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Winfix Lucky 7 $label ₹${selectedChip.toInt()}")) return

        isDrawing = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            repeat(5) {
                delay(100L)
                centerCard = WinfixTableCard(Random.nextInt(1, 14), tableSuits.random())
            }
            val deck = (1..13).flatMap { r -> tableSuits.map { s -> WinfixTableCard(r, s) } }
            fun matches(c: WinfixTableCard): Boolean = when (selectedPick) {
                "LOW" -> c.rank in 1..6
                "SEVEN" -> c.rank == 7
                "HIGH" -> c.rank in 8..13
                "RED" -> c.isRed
                else -> !c.isRed
            }
            val finalCard = when (adminConfig.winfixLucky7OutcomeMode) {
                "PLAYER_WIN" -> deck.filter { matches(it) }.random()
                "HOUSE_WIN" -> deck.filter { !matches(it) }.random()
                else -> deck.random()
            }
            centerCard = finalCard
            val won = matches(finalCard)
            if (won) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Winfix Lucky 7 Won (${finalCard.label}${finalCard.suit} • $label)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "7️⃣ ${finalCard.label}${finalCard.suit} HIT $label (${mult}x)! +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Winfix Lucky 7 Lost (${finalCard.label}${finalCard.suit})")
                statusIsWin = false
                statusBanner = "🃏 Drawn ${finalCard.label}${finalCard.suit} • -₹${selectedChip.toInt()}"
            }
            isDrawing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "WINFIX LUCKY 7",
                badge = "WINFIX",
                subtitle = "7 Down (2x) • Exact Lucky 7 (12x) • 7 Up (2x)",
                accentColor = Color(0xFFFF5252),
                walletBalance = walletBalance,
                backTestTag = "winfix_lucky7_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_LUCKY7
            )
        },
        containerColor = Color(0xFF1A070D)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF280D16)),
                border = BorderStroke(1.5.dp, Color(0xFFFF5252).copy(alpha = 0.65f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = Color(0xFFFFF8E1),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.5.dp, GoldPrimary),
                        modifier = Modifier.size(width = 104.dp, height = 144.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(centerCard.label, color = if (centerCard.isRed) Color(0xFFD32F2F) else Color(0xFF111827), fontWeight = FontWeight.Black, fontSize = 38.sp)
                            Text(centerCard.suit, fontSize = 30.sp)
                        }
                    }
                    Text(
                        text = when {
                            centerCard.rank < 7 -> "Result: 7 DOWN (${centerCard.label})"
                            centerCard.rank == 7 -> "Result: EXACT LUCKY 7!"
                            else -> "Result: 7 UP (${centerCard.label})"
                        },
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                picks.take(3).forEach { (id, title, mult) ->
                    val sel = selectedPick == id
                    Surface(
                        color = if (sel) Color(0xFFFF5252).copy(alpha = 0.28f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (sel) GoldLight else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isDrawing) { selectedPick = id }
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp, textAlign = TextAlign.Center)
                            Text("${mult}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                picks.drop(3).forEach { (id, title, mult) ->
                    val sel = selectedPick == id
                    Surface(
                        color = if (sel) GoldPrimary.copy(alpha = 0.24f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (sel) GoldLight else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isDrawing) { selectedPick = id }
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$title • ${mult}x", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                enabled = !isDrawing,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { drawLucky7() },
                enabled = !isDrawing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_lucky7_draw_btn")
            ) {
                Text(if (isDrawing) "DRAWING..." else "DRAW LUCKY 7 ₹${selectedChip.toInt()}", color = Color.White, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_LUCKY7, repository = repository)
        }
    }
}

// =============================================================================
// 8. WINFIX INSTANT WORLI MATKA (SINGLE 0-9 • LINE 1-5 / 6-0 • PANA)
// =============================================================================
@Composable
fun WinfixWorliMatkaScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedDigit by remember { mutableIntStateOf(7) } // 0..9 (9.5x) OR -1 for Line1-5 (1.95x) OR -2 for Line6-0 (1.95x)
    var isSpinning by remember { mutableStateOf(false) }
    var panaDigits by remember { mutableStateOf(Triple(2, 6, 9)) }
    var winningSingle by remember { mutableIntStateOf(7) }
    var matkaHistory by remember { mutableStateOf(listOf("7 (269)", "4 (158)", "0 (370)", "9 (450)", "2 (129)")) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun spinMatka() {
        if (isSpinning) return
        val label = when (selectedDigit) {
            -1 -> "Line 1-5"
            -2 -> "Line 6-0"
            else -> "Single $selectedDigit"
        }
        val mult = if (selectedDigit >= 0) 9.50 else 1.95
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Worli Matka."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Worli Matka $label ₹${selectedChip.toInt()}")) return

        isSpinning = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            repeat(6) {
                delay(110L)
                val a = Random.nextInt(1, 9)
                val b = Random.nextInt(1, 9)
                val c = Random.nextInt(1, 9)
                panaDigits = Triple(a, b, c)
                winningSingle = (a + b + c) % 10
            }

            fun matchesDigit(d: Int): Boolean = when (selectedDigit) {
                -1 -> d in 1..5
                -2 -> d == 0 || d in 6..9
                else -> d == selectedDigit
            }

            val resultDigit = when (adminConfig.winfixWorliMatkaOutcomeMode) {
                "PLAYER_WIN" -> (0..9).filter { matchesDigit(it) }.random()
                "HOUSE_WIN" -> (0..9).filter { !matchesDigit(it) }.random()
                else -> Random.nextInt(0, 10)
            }
            val a = Random.nextInt(1, 5)
            val b = Random.nextInt(1, 5)
            val c = ((resultDigit - (a + b) % 10) + 10) % 10
            panaDigits = Triple(a, b, c)
            winningSingle = resultDigit
            matkaHistory = (listOf("$resultDigit ($a$b$c)") + matkaHistory).take(6)

            val won = matchesDigit(resultDigit)
            if (won) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Worli Matka Won (Pana $a$b$c = $resultDigit)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🏺 MATKA PANA $a$b$c → SINGLE $resultDigit WON ${mult}x! +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Worli Matka Lost (Pana $a$b$c = $resultDigit)")
                statusIsWin = false
                statusBanner = "🏺 Matka Result: $a$b$c = $resultDigit • -₹${selectedChip.toInt()}"
            }
            isSpinning = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "WORLI MATKA",
                badge = "WINFIX",
                subtitle = "Instant 3-Pana Reveal • Single (9.5x) & Line (1.95x)",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "winfix_matka_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_WORLI_MATKA
            )
        },
        containerColor = Color(0xFF150E04)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(matkaHistory) { item ->
                    Surface(color = GoldPrimary.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))) {
                        Text(item, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF231607)),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("INSTANT PANA POT", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(panaDigits.first, panaDigits.second, panaDigits.third).forEach { d ->
                            Surface(
                                color = Color(0xFF120B03),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, GoldLight),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$d", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 24.sp)
                                }
                            }
                        }
                        Text("=", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        Surface(
                            color = NeonGreen.copy(alpha = 0.2f),
                            shape = CircleShape,
                            border = BorderStroke(2.dp, NeonGreen),
                            modifier = Modifier.size(62.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("$winningSingle", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 26.sp)
                            }
                        }
                    }
                }
            }

            // 0..9 Single Digit Grid
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..9).chunked(5).forEach { rowNums ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowNums.forEach { num ->
                            val sel = selectedDigit == num
                            Surface(
                                color = if (sel) GoldPrimary else DarkSurfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, if (sel) GoldCream else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isSpinning) { selectedDigit = num }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$num", color = if (sel) DarkBackground else GoldLight, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-1 to "LINE 1–5 (1.95x)", -2 to "LINE 6–0 (1.95x)").forEach { (id, title) ->
                        val sel = selectedDigit == id
                        Surface(
                            color = if (sel) NeonGreen.copy(alpha = 0.24f) else DarkSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (sel) NeonGreen else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isSpinning) { selectedDigit = id }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(title, color = if (sel) NeonGreen else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                selectedChip = selectedChip,
                enabled = !isSpinning,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { spinMatka() },
                enabled = !isSpinning,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_matka_spin_btn")
            ) {
                Text(if (isSpinning) "OPENING MATKA..." else "OPEN MATKA ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_WORLI_MATKA, repository = repository)
        }
    }
}
