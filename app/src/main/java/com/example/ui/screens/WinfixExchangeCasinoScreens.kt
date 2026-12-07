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

private data class WinfixCard(val rank: Int, val suit: String) {
    val label: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }
    val isRed: Boolean get() = suit == "♥️" || suit == "♦️"
    val baccaratPoints: Int get() = if (rank >= 10) 0 else rank
    val cardValue32: Int get() = rank
}

private val winfixSuits = listOf("♠️", "♥️", "♦️", "♣️")

// =============================================================================
// 1. WINFIX EXCHANGE CRICKET (BACK BLUE / LAY PINK + FANCY SESSION BOOK)
// =============================================================================
private data class ExchangeMarketOption(
    val id: String,
    val title: String,
    val sideLabel: String,
    val odds: Double,
    val isBack: Boolean,
    val baseWinChance: Double
)

@Composable
fun WinfixExchangeCricketScreen(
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

    val matches = remember {
        listOf(
            "IND vs AUS • T20 World Exchange",
            "MI vs CSK • IPL Super Book",
            "RCB vs KKR • Live Fancy Over"
        )
    }
    var selectedMatchIndex by remember { mutableIntStateOf(0) }
    var selectedChip by remember { mutableDoubleStateOf(50.0) }
    var selectedOptionId by remember { mutableStateOf("back_home") }
    var isSettling by remember { mutableStateOf(false) }
    var liveScore by remember { mutableStateOf("IND 148/3 (16.4 ov) • Need 28 in 20 balls") }
    var lastBalls by remember { mutableStateOf(listOf("1", "4", "6", "W", "2", "4")) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val marketOptions = remember(selectedMatchIndex) {
        val homeTeam = when (selectedMatchIndex) {
            0 -> "INDIA"
            1 -> "MUMBAI"
            else -> "BENGALURU"
        }
        val awayTeam = when (selectedMatchIndex) {
            0 -> "AUSTRALIA"
            1 -> "CHENNAI"
            else -> "KOLKATA"
        }
        listOf(
            ExchangeMarketOption("back_home", "$homeTeam Match Win", "BACK (LAGAI)", 1.85, true, 0.52),
            ExchangeMarketOption("lay_home", "$homeTeam Not Win", "LAY (KHAI)", 2.05, false, 0.46),
            ExchangeMarketOption("back_away", "$awayTeam Match Win", "BACK (LAGAI)", 2.15, true, 0.44),
            ExchangeMarketOption("fancy_yes", "Over Run 12+ YES", "FANCY YES", 1.95, true, 0.48),
            ExchangeMarketOption("fancy_no", "Over Run <12 NO", "FANCY NO", 1.90, false, 0.50),
            ExchangeMarketOption("wicket_over", "Next Over Wicket YES", "BOOK 3.4x", 3.40, true, 0.27)
        )
    }

    fun placeExchangeOrder() {
        if (isSettling) return
        val option = marketOptions.firstOrNull { it.id == selectedOptionId } ?: marketOptions.first()
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to trade on Winfix Exchange."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Winfix Exchange ${option.sideLabel} ₹${selectedChip.toInt()}")) {
            return
        }
        isSettling = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            val ballOutcomes = listOf("0", "1", "4", "6", "2", "W", "1", "4")
            repeat(4) {
                delay(180L)
                lastBalls = (lastBalls.drop(1) + ballOutcomes.random()).takeLast(6)
            }

            val won = when (adminConfig.winfixExchangeOutcomeMode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextDouble() < option.baseWinChance
            }

            val finalBall = if (won) listOf("6", "4", "4", "2").random() else listOf("W", "0", "1").random()
            lastBalls = (lastBalls.drop(1) + finalBall).takeLast(6)
            liveScore = "${matches[selectedMatchIndex].substringBefore(" •")} • Over Settled ($finalBall)"

            if (won) {
                val payout = round((selectedChip * option.odds) * 100.0) / 100.0
                repository.recordWin(payout, "Winfix Exchange Won (${option.title} @ ${option.odds}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "⚡ EXCHANGE MATCHED & WON! ${option.sideLabel} @ ${option.odds}x • +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Winfix Exchange Lost (${option.title})")
                statusIsWin = false
                statusBanner = "📉 Exchange Settled Against ${option.sideLabel} • -₹${selectedChip.toInt()}"
            }
            isSettling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "WINFIX EXCHANGE",
                badge = "WINFIX",
                subtitle = "Back (Lagai) & Lay (Khai) Sports & Fancy Exchange",
                accentColor = Color(0xFF00E5FF),
                walletBalance = walletBalance,
                backTestTag = "winfix_exchange_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_EXCHANGE_CRICKET
            )
        },
        containerColor = Color(0xFF07111B)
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                items(matches.indices.toList()) { idx ->
                    val sel = selectedMatchIndex == idx
                    FilterChip(
                        selected = sel,
                        onClick = { if (!isSettling) selectedMatchIndex = idx },
                        label = {
                            Text(
                                matches[idx].substringBefore(" •"),
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF00E5FF),
                            selectedLabelColor = DarkBackground,
                            containerColor = DarkSurfaceVariant,
                            labelColor = TextPrimary
                        )
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1F33)),
                border = BorderStroke(1.5.dp, Color(0xFF00E5FF).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏏 IN-PLAY EXCHANGE", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Surface(color = NeonGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                            Text("0% COMM", color = NeonGreen, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Text(liveScore, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Over:", color = TextSecondary, fontSize = 11.sp)
                        lastBalls.forEach { ball ->
                            val ballColor = when (ball) {
                                "6" -> GoldPrimary
                                "4" -> NeonGreen
                                "W" -> NeonRed
                                else -> Color(0xFF334155)
                            }
                            Surface(color = ballColor.copy(alpha = 0.25f), shape = CircleShape, border = BorderStroke(1.dp, ballColor)) {
                                Text(
                                    text = ball,
                                    color = if (ball == "W") NeonRed else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        marketOptions.chunked(2).forEach { rowOpts ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowOpts.forEach { opt ->
                                    val selected = selectedOptionId == opt.id
                                    val boxColor = if (opt.isBack) Color(0xFF1565C0) else Color(0xFFC2185B)
                                    Surface(
                                        color = if (selected) boxColor else boxColor.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, if (selected) GoldLight else boxColor.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !isSettling) { selectedOptionId = opt.id }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(opt.sideLabel, color = if (selected) Color.White else GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                            Text(opt.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, textAlign = TextAlign.Center)
                                            Text("${opt.odds}x", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                enabled = !isSettling,
                onSelectChip = { selectedChip = it }
            )

            Button(
                onClick = { placeExchangeOrder() },
                enabled = !isSettling,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .height(52.dp)
                    .testTag("winfix_exchange_bet_btn")
            ) {
                Text(
                    text = if (isSettling) "SETTLING OVER..." else "PLACE EXCHANGE ORDER ₹${selectedChip.toInt()}",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_EXCHANGE_CRICKET, repository = repository)
        }
    }
}

// =============================================================================
// 2. WINFIX AMAR AKBAR ANTHONY (AAA LIVE CARD TABLE)
// =============================================================================
@Composable
fun WinfixAaaScreen(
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
    var selectedBet by remember { mutableStateOf("AMAR") } // AMAR, AKBAR, ANTHONY, EVEN, ODD, RED, BLACK
    var isDealing by remember { mutableStateOf(false) }
    var drawnCard by remember { mutableStateOf(WinfixCard(1, "♠️")) }
    var recentWinners by remember { mutableStateOf(listOf("AMAR", "ANTHONY", "AKBAR", "AMAR", "AKBAR")) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val betChoices = remember {
        listOf(
            Triple("AMAR", "AMAR (A–6)", 2.10),
            Triple("AKBAR", "AKBAR (7–10)", 3.10),
            Triple("ANTHONY", "ANTHONY (J–K)", 4.00),
            Triple("EVEN", "EVEN CARD", 2.00),
            Triple("ODD", "ODD CARD", 1.90),
            Triple("RED", "RED ♥️♦️", 1.95),
            Triple("BLACK", "BLACK ♠️♣️", 1.95)
        )
    }

    fun dealAaa() {
        if (isDealing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Amar Akbar Anthony."
            return
        }
        val (_, betTitle, payoutMult) = betChoices.first { it.first == selectedBet }
        if (!repository.deductBetAmount(selectedChip, "Winfix AAA Bet ($betTitle) ₹${selectedChip.toInt()}")) {
            return
        }
        isDealing = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            repeat(5) {
                delay(110L)
                drawnCard = WinfixCard(Random.nextInt(1, 14), winfixSuits.random())
            }
            val mode = adminConfig.winfixAaaOutcomeMode
            val candidatePool = (1..13).flatMap { r -> winfixSuits.map { s -> WinfixCard(r, s) } }
            fun matchesBet(c: WinfixCard): Boolean = when (selectedBet) {
                "AMAR" -> c.rank in 1..6
                "AKBAR" -> c.rank in 7..10
                "ANTHONY" -> c.rank in 11..13
                "EVEN" -> c.rank % 2 == 0
                "ODD" -> c.rank % 2 == 1
                "RED" -> c.isRed
                else -> !c.isRed
            }

            val finalCard = when (mode) {
                "PLAYER_WIN" -> candidatePool.filter { matchesBet(it) }.random()
                "HOUSE_WIN" -> candidatePool.filter { !matchesBet(it) }.random()
                else -> candidatePool.random()
            }
            drawnCard = finalCard
            val zone = when (finalCard.rank) {
                in 1..6 -> "AMAR"
                in 7..10 -> "AKBAR"
                else -> "ANTHONY"
            }
            recentWinners = (listOf(zone) + recentWinners).take(8)
            val won = matchesBet(finalCard)
            if (won) {
                val payout = round((selectedChip * payoutMult) * 100.0) / 100.0
                repository.recordWin(payout, "Winfix AAA Won (${finalCard.label}${finalCard.suit} • $zone)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🃏 ${finalCard.label}${finalCard.suit} ($zone) WON ${payoutMult}x! +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Winfix AAA Lost (${finalCard.label}${finalCard.suit} • $zone)")
                statusIsWin = false
                statusBanner = "🃏 Drawn ${finalCard.label}${finalCard.suit} ($zone) • -₹${selectedChip.toInt()}"
            }
            isDealing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "AMAR AKBAR ANTHONY",
                badge = "WINFIX",
                subtitle = "A-6 Amar (2.1x) • 7-10 Akbar (3.1x) • J-K Anthony (4x)",
                accentColor = Color(0xFFE040FB),
                walletBalance = walletBalance,
                backTestTag = "winfix_aaa_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_AAA
            )
        },
        containerColor = Color(0xFF0E0819)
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
                items(recentWinners) { w ->
                    val c = when (w) {
                        "AMAR" -> Color(0xFF42A5F5)
                        "AKBAR" -> NeonGreen
                        else -> NeonRed
                    }
                    Surface(color = c.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, c)) {
                        Text(w, color = c, fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1030)),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("LIVE CENTER CARD", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Surface(
                        color = Color(0xFFFFF8E1),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.5.dp, GoldPrimary),
                        modifier = Modifier.size(width = 102.dp, height = 140.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = drawnCard.label,
                                color = if (drawnCard.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                fontWeight = FontWeight.Black,
                                fontSize = 36.sp
                            )
                            Text(text = drawnCard.suit, fontSize = 28.sp)
                        }
                    }
                    Text(
                        text = when (drawnCard.rank) {
                            in 1..6 -> "Zone: AMAR (A–6)"
                            in 7..10 -> "Zone: AKBAR (7–10)"
                            else -> "Zone: ANTHONY (J–K)"
                        },
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    betChoices.take(3).forEach { (id, title, mult) ->
                        val sel = selectedBet == id
                        Surface(
                            color = if (sel) Color(0xFFE040FB).copy(alpha = 0.3f) else DarkSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, if (sel) GoldLight else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isDealing) { selectedBet = id }
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(title, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp, textAlign = TextAlign.Center)
                                Text("${mult}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    betChoices.drop(3).forEach { (id, title, mult) ->
                        val sel = selectedBet == id
                        Surface(
                            color = if (sel) GoldPrimary.copy(alpha = 0.25f) else DarkSurfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (sel) GoldLight else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isDealing) { selectedBet = id }
                        ) {
                            Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 9.sp, textAlign = TextAlign.Center)
                                Text("${mult}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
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
                onClick = { dealAaa() },
                enabled = !isDealing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE040FB)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_aaa_deal_btn")
            ) {
                Text(if (isDealing) "DEALING..." else "DEAL CARD ₹${selectedChip.toInt()}", color = Color.White, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_AAA, repository = repository)
        }
    }
}

// =============================================================================
// 3. WINFIX 32 CARDS CASINO (PLAYER 8 / 9 / 10 / 11 RACE)
// =============================================================================
@Composable
fun Winfix32CardsScreen(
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

    val seats = remember {
        listOf(
            Triple(8, "Player 8", 11.20),
            Triple(9, "Player 9", 5.60),
            Triple(10, "Player 10", 3.40),
            Triple(11, "Player 11", 2.10)
        )
    }

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedSeatBase by remember { mutableIntStateOf(11) }
    var isDealing by remember { mutableStateOf(false) }
    var seatCards by remember { mutableStateOf(mapOf(8 to WinfixCard(6, "♠️"), 9 to WinfixCard(7, "♥️"), 10 to WinfixCard(8, "♦️"), 11 to WinfixCard(9, "♣️"))) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun deal32Cards() {
        if (isDealing) return
        val seat = seats.first { it.first == selectedSeatBase }
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play 32 Cards."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "32 Cards ${seat.second} ₹${selectedChip.toInt()}")) return

        isDealing = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            val deck32Ranks = (6..13).toList()
            repeat(5) {
                delay(120L)
                seatCards = seats.associate { (base, _, _) ->
                    base to WinfixCard(deck32Ranks.random(), winfixSuits.random())
                }
            }

            val mode = adminConfig.winfix32CardsOutcomeMode
            val drawnMap = mutableMapOf<Int, WinfixCard>()
            when (mode) {
                "PLAYER_WIN" -> {
                    drawnMap[selectedSeatBase] = WinfixCard(13, winfixSuits.random())
                    val targetTotal = selectedSeatBase + 13
                    seats.filter { it.first != selectedSeatBase }.forEach { (base, _, _) ->
                        val maxRank = (targetTotal - base - 1).coerceIn(6, 12)
                        drawnMap[base] = WinfixCard(Random.nextInt(6, maxRank + 1), winfixSuits.random())
                    }
                }
                "HOUSE_WIN" -> {
                    drawnMap[selectedSeatBase] = WinfixCard(6, winfixSuits.random())
                    val minWinRank = (selectedSeatBase + 6 - 11 + 1).coerceIn(7, 13)
                    seats.filter { it.first != selectedSeatBase }.forEach { (base, _, _) ->
                        val r = if (base == 11) Random.nextInt(minWinRank, 14) else Random.nextInt(8, 14)
                        drawnMap[base] = WinfixCard(r, winfixSuits.random())
                    }
                }
                else -> {
                    val shuffled = deck32Ranks.shuffled()
                    seats.forEachIndexed { idx, (base, _, _) ->
                        drawnMap[base] = WinfixCard(shuffled[idx], winfixSuits.random())
                    }
                }
            }
            seatCards = drawnMap
            val totals = seats.associate { (base, _, _) -> base to (base + (drawnMap[base]?.cardValue32 ?: 6)) }
            val topScore = totals.values.maxOrNull() ?: 0
            val winners = totals.filter { it.value == topScore }.keys
            val won = selectedSeatBase in winners

            if (won) {
                val payout = round((selectedChip * seat.third) * 100.0) / 100.0
                repository.recordWin(payout, "32 Cards Won (${seat.second} Total $topScore @ ${seat.third}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🃏 ${seat.second} WON with Score $topScore (${seat.third}x)! +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                val winSeat = seats.firstOrNull { it.first in winners }?.second ?: "Opponent"
                repository.recordLoss(selectedChip, "32 Cards Lost ($winSeat won with $topScore)")
                statusIsWin = false
                statusBanner = "💥 $winSeat Won with Total $topScore • -₹${selectedChip.toInt()}"
            }
            isDealing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "WINFIX 32 CARDS",
                badge = "WINFIX",
                subtitle = "6 to K Deck • Base + Card Score Wins • Up to 11.2x",
                accentColor = NeonGreen,
                walletBalance = walletBalance,
                backTestTag = "winfix_32cards_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_32_CARDS
            )
        },
        containerColor = Color(0xFF071710)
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
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                seats.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (base, label, odds) ->
                            val card = seatCards[base] ?: WinfixCard(6, "♠️")
                            val total = base + card.cardValue32
                            val selected = selectedSeatBase == base
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF103624) else Color(0xFF0D2118)),
                                border = BorderStroke(1.8.dp, if (selected) GoldLight else NeonGreen.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isDealing) { selectedSeatBase = base }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(label, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                        Text("${odds}x", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    }
                                    Surface(color = Color(0xFFFFF8E1), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "${card.label}${card.suit} (+${card.cardValue32})",
                                            color = if (card.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Text("Total: $base + ${card.cardValue32} = $total", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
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
                onClick = { deal32Cards() },
                enabled = !isDealing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_32cards_deal_btn")
            ) {
                Text(if (isDealing) "DEALING 4 HANDS..." else "BET ON PLAYER $selectedSeatBase ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_32_CARDS, repository = repository)
        }
    }
}

// =============================================================================
// 4. WINFIX BACCARAT PRO (PLAYER / BANKER / TIE / PAIRS + BEAD ROAD)
// =============================================================================
@Composable
fun WinfixBaccaratScreen(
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
    var selectedSide by remember { mutableStateOf("PLAYER") } // PLAYER (2.0x), BANKER (1.95x), TIE (9.0x), PAIR (11.0x)
    var isDealing by remember { mutableStateOf(false) }
    var playerCards by remember { mutableStateOf(listOf(WinfixCard(9, "♠️"), WinfixCard(10, "♥️"))) }
    var bankerCards by remember { mutableStateOf(listOf(WinfixCard(4, "♦️"), WinfixCard(3, "♣️"))) }
    var beadRoad by remember { mutableStateOf(listOf("P", "B", "P", "T", "B", "B", "P")) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val bets = remember {
        listOf(
            Triple("PLAYER", "PLAYER", 2.00),
            Triple("BANKER", "BANKER", 1.95),
            Triple("TIE", "TIE", 9.00),
            Triple("PAIR", "ANY PAIR", 11.00)
        )
    }

    fun dealBaccarat() {
        if (isDealing) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Winfix Baccarat."
            return
        }
        val (_, betName, mult) = bets.first { it.first == selectedSide }
        if (!repository.deductBetAmount(selectedChip, "Winfix Baccarat $betName ₹${selectedChip.toInt()}")) return

        isDealing = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            repeat(4) {
                delay(120L)
                playerCards = listOf(WinfixCard(Random.nextInt(1, 14), winfixSuits.random()), WinfixCard(Random.nextInt(1, 14), winfixSuits.random()))
                bankerCards = listOf(WinfixCard(Random.nextInt(1, 14), winfixSuits.random()), WinfixCard(Random.nextInt(1, 14), winfixSuits.random()))
            }

            fun randCard() = WinfixCard(Random.nextInt(1, 14), winfixSuits.random())
            var pHand = listOf(randCard(), randCard())
            var bHand = listOf(randCard(), randCard())

            val mode = adminConfig.winfixBaccaratOutcomeMode
            if (mode == "PLAYER_WIN") {
                when (selectedSide) {
                    "PLAYER" -> {
                        pHand = listOf(WinfixCard(9, "♠️"), WinfixCard(10, "♥️"))
                        bHand = listOf(WinfixCard(4, "♦️"), WinfixCard(2, "♣️"))
                    }
                    "BANKER" -> {
                        bHand = listOf(WinfixCard(9, "♦️"), WinfixCard(12, "♣️"))
                        pHand = listOf(WinfixCard(3, "♠️"), WinfixCard(2, "♥️"))
                    }
                    "TIE" -> {
                        pHand = listOf(WinfixCard(8, "♠️"), WinfixCard(10, "♥️"))
                        bHand = listOf(WinfixCard(8, "♦️"), WinfixCard(12, "♣️"))
                    }
                    else -> {
                        pHand = listOf(WinfixCard(7, "♠️"), WinfixCard(7, "♥️"))
                        bHand = listOf(WinfixCard(5, "♦️"), WinfixCard(3, "♣️"))
                    }
                }
            } else if (mode == "HOUSE_WIN") {
                when (selectedSide) {
                    "PLAYER" -> {
                        pHand = listOf(WinfixCard(2, "♠️"), WinfixCard(3, "♥️"))
                        bHand = listOf(WinfixCard(9, "♦️"), WinfixCard(11, "♣️"))
                    }
                    "BANKER" -> {
                        pHand = listOf(WinfixCard(9, "♠️"), WinfixCard(13, "♥️"))
                        bHand = listOf(WinfixCard(1, "♦️"), WinfixCard(2, "♣️"))
                    }
                    else -> {
                        pHand = listOf(WinfixCard(8, "♠️"), WinfixCard(10, "♥️"))
                        bHand = listOf(WinfixCard(4, "♦️"), WinfixCard(2, "♣️"))
                    }
                }
            } else {
                val pInit = pHand.sumOf { it.baccaratPoints } % 10
                val bInit = bHand.sumOf { it.baccaratPoints } % 10
                if (pInit < 8 && bInit < 8) {
                    if (pInit <= 5) pHand = pHand + randCard()
                    if (bInit <= 5) bHand = bHand + randCard()
                }
            }

            playerCards = pHand
            bankerCards = bHand
            val pScore = pHand.sumOf { it.baccaratPoints } % 10
            val bScore = bHand.sumOf { it.baccaratPoints } % 10
            val outcome = when {
                pScore > bScore -> "PLAYER"
                bScore > pScore -> "BANKER"
                else -> "TIE"
            }
            val hasPair = (pHand[0].rank == pHand[1].rank) || (bHand[0].rank == bHand[1].rank)
            beadRoad = (listOf(outcome.take(1)) + beadRoad).take(10)

            val won = when (selectedSide) {
                "PAIR" -> hasPair
                else -> selectedSide == outcome
            }
            if (won) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Winfix Baccarat Won ($outcome P:$pScore B:$bScore)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🎴 $outcome WON (P:$pScore vs B:$bScore) • +₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Winfix Baccarat Lost ($outcome P:$pScore B:$bScore)")
                statusIsWin = false
                statusBanner = "🎴 Result: $outcome (P:$pScore vs B:$bScore) • -₹${selectedChip.toInt()}"
            }
            isDealing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "WINFIX BACCARAT",
                badge = "WINFIX",
                subtitle = "Live Player vs Banker Natural 9 & Pair Side Bets",
                accentColor = Color(0xFF00E676),
                walletBalance = walletBalance,
                backTestTag = "winfix_baccarat_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.WINFIX_BACCARAT
            )
        },
        containerColor = Color(0xFF061A15)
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
                items(beadRoad) { b ->
                    val c = when (b) {
                        "P" -> Color(0xFF2196F3)
                        "B" -> Color(0xFFE91E63)
                        else -> NeonGreen
                    }
                    Surface(color = c.copy(alpha = 0.22f), shape = CircleShape, border = BorderStroke(1.dp, c)) {
                        Text(b, color = c, fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("PLAYER", playerCards, Color(0xFF2196F3)),
                    Triple("BANKER", bankerCards, Color(0xFFE91E63))
                ).forEach { (title, cards, accent) ->
                    val score = cards.sumOf { it.baccaratPoints } % 10
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C241E)),
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$title ($score)", color = accent, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                cards.forEach { card ->
                                    Surface(color = Color(0xFFFFF8E1), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "${card.label}${card.suit}",
                                            color = if (card.isRed) Color(0xFFD32F2F) else Color(0xFF111827),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bets.forEach { (id, title, mult) ->
                    val sel = selectedSide == id
                    val col = when (id) {
                        "PLAYER" -> Color(0xFF2196F3)
                        "BANKER" -> Color(0xFFE91E63)
                        "TIE" -> NeonGreen
                        else -> GoldPrimary
                    }
                    Surface(
                        color = if (sel) col.copy(alpha = 0.3f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (sel) GoldLight else col.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isDealing) { selectedSide = id }
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp)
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
                onClick = { dealBaccarat() },
                enabled = !isDealing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(52.dp).testTag("winfix_baccarat_deal_btn")
            ) {
                Text(if (isDealing) "DEALING..." else "DEAL $selectedSide ₹${selectedChip.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
            }

            GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            InGameBetHistorySection(screen = AppScreen.WINFIX_BACCARAT, repository = repository)
        }
    }
}
