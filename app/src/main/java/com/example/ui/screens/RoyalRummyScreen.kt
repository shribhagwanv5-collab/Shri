package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class RummySuit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    CLUBS("♣", false),
    DIAMONDS("♦", true)
}

private data class RummyCard(
    val id: String,
    val rank: Int, // 1=A .. 13=K, 0=Printed Joker
    val suit: RummySuit,
    val isPrintedJoker: Boolean = false
) {
    fun rankLabel(): String = when (rank) {
        0 -> "JKR"
        1 -> "A"
        11 -> "J"
        12 -> "Q"
        13 -> "K"
        else -> rank.toString()
    }

    fun points(wildRank: Int): Int {
        if (isPrintedJoker || rank == wildRank) return 0
        return when (rank) {
            1, 11, 12, 13 -> 10
            else -> rank
        }
    }
}

private enum class MeldTag(val label: String, val color: Color) {
    PURE("Pure Seq", Color(0xFF00C853)),
    IMPURE("Sequence", Color(0xFF2E7D32)),
    SET("Set", Color(0xFF00B0FF)),
    INVALID("Invalid", Color(0xFFD50000))
}

private fun createShuffledRummyDeck(): MutableList<RummyCard> {
    val list = mutableListOf<RummyCard>()
    var counter = 0
    for (suit in RummySuit.values()) {
        for (rank in 1..13) {
            list.add(RummyCard("c_${counter++}", rank, suit))
        }
    }
    list.add(RummyCard("jkr_1", 0, RummySuit.SPADES, isPrintedJoker = true))
    list.add(RummyCard("jkr_2", 0, RummySuit.HEARTS, isPrintedJoker = true))
    list.shuffle()
    return list
}

private fun isCardWild(card: RummyCard, wildRank: Int): Boolean {
    return card.isPrintedJoker || card.rank == wildRank
}

private fun classifyMeld(group: List<RummyCard>, wildRank: Int): MeldTag {
    if (group.size < 3) return MeldTag.INVALID
    // Check Pure Sequence (same suit, consecutive ranks, no wilds unless acting as own rank)
    val noPrinted = group.none { it.isPrintedJoker }
    if (noPrinted && group.map { it.suit }.distinct().size == 1) {
        val sorted = group.map { it.rank }.sorted()
        val isConsecutive = sorted.zipWithNext().all { (a, b) -> b == a + 1 }
        val isAceHigh = sorted.contains(1) && sorted.drop(1).let { tail ->
            tail.size + 1 == group.size && tail.firstOrNull() == 14 - tail.size &&
                tail.zipWithNext().all { (a, b) -> b == a + 1 }
        }
        if (isConsecutive || isAceHigh) return MeldTag.PURE
    }
    // Check Impure Sequence
    val wildCount = group.count { isCardWild(it, wildRank) }
    val naturals = group.filter { !isCardWild(it, wildRank) }
    if (naturals.map { it.suit }.distinct().size <= 1 && naturals.map { it.rank }.distinct().size == naturals.size) {
        if (naturals.isNotEmpty()) {
            val minR = naturals.minOf { it.rank }
            val maxR = naturals.maxOf { it.rank }
            val neededGaps = (maxR - minR + 1) - naturals.size
            if (neededGaps <= wildCount) return MeldTag.IMPURE
        } else return MeldTag.IMPURE
    }
    // Check Set (3 or 4 cards of same rank, distinct suits)
    if (group.size in 3..4) {
        if (naturals.map { it.rank }.distinct().size <= 1 &&
            naturals.map { it.suit }.distinct().size == naturals.size
        ) {
            return MeldTag.SET
        }
    }
    return MeldTag.INVALID
}

@Composable
fun RoyalRummyScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedStake by remember { mutableStateOf(50.0) }
    var isMatchActive by remember { mutableStateOf(false) }
    var activePot by remember { mutableStateOf(0.0) }
    var deck by remember { mutableStateOf<List<RummyCard>>(emptyList()) }
    var discardPile by remember { mutableStateOf<List<RummyCard>>(emptyList()) }
    var wildCard by remember { mutableStateOf<RummyCard?>(null) }
    var handGroups by remember { mutableStateOf<List<List<RummyCard>>>(emptyList()) }
    var selectedCardIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hasDrawnThisTurn by remember { mutableStateOf(false) }
    var playerTurn by remember { mutableStateOf(true) }
    var turnCount by remember { mutableStateOf(1) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val wildRank = wildCard?.rank ?: -1

    fun totalDeadwoodPoints(): Int {
        var pureCount = 0
        var seqCount = 0
        var raw = 0
        handGroups.forEach { g ->
            val tag = classifyMeld(g, wildRank)
            if (tag == MeldTag.PURE) pureCount++
            if (tag == MeldTag.PURE || tag == MeldTag.IMPURE) seqCount++
            if (tag == MeldTag.INVALID) {
                raw += g.sumOf { it.points(wildRank) }
            }
        }
        return if (pureCount >= 1 && seqCount >= 2) {
            raw.coerceAtMost(80)
        } else {
            handGroups.flatten().sumOf { it.points(wildRank) }.coerceAtMost(80)
        }
    }

    fun startRummyTable() {
        if (isMatchActive) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance to join ₹${selectedStake.toInt()} Rummy table."
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Royal Rummy Entry")) return

        val d = createShuffledRummyDeck()
        val wild = d.removeAt(0)
        val openTop = d.removeAt(0)
        val dealt = mutableListOf<RummyCard>()
        val mode = repository.adminConfig.value.royalRummyOutcomeMode
        if (mode == "PLAYER_WIN") {
            // Deal an ultra-strong winning 13-card hand (Pure Sequence + Pure Sequence + 4-of-a-Kind Set + Pure Sequence = 0 Deadwood)
            dealt.addAll(
                listOf(
                    RummyCard("pw1", 2, RummySuit.HEARTS),
                    RummyCard("pw2", 3, RummySuit.HEARTS),
                    RummyCard("pw3", 4, RummySuit.HEARTS),
                    RummyCard("pw4", 7, RummySuit.SPADES),
                    RummyCard("pw5", 8, RummySuit.SPADES),
                    RummyCard("pw6", 9, RummySuit.SPADES),
                    RummyCard("pw7", 11, RummySuit.DIAMONDS),
                    RummyCard("pw8", 11, RummySuit.CLUBS),
                    RummyCard("pw9", 11, RummySuit.HEARTS),
                    RummyCard("pw10", 11, RummySuit.SPADES),
                    RummyCard("pw11", 5, RummySuit.CLUBS),
                    RummyCard("pw12", 6, RummySuit.CLUBS),
                    RummyCard("pw13", 7, RummySuit.CLUBS)
                )
            )
            handGroups = listOf(
                dealt.subList(0, 3),
                dealt.subList(3, 6),
                dealt.subList(6, 10),
                dealt.subList(10, 13)
            )
        } else {
            repeat(13) { if (d.isNotEmpty()) dealt.add(d.removeAt(0)) }
            val bySuit = dealt.groupBy { it.suit }.values.map { it.sortedBy { c -> c.rank } }
            handGroups = bySuit.ifEmpty { listOf(dealt) }
        }

        deck = d
        wildCard = wild
        discardPile = listOf(openTop)
        selectedCardIds = emptySet()
        activePot = selectedStake
        hasDrawnThisTurn = false
        playerTurn = true
        turnCount = 1
        resultMessage = null
        isMatchActive = true
    }

    fun aiOpponentStep() {
        playerTurn = false
        scope.launch {
            delay(850L)
            if (!isMatchActive) return@launch
            val mode = repository.adminConfig.value.royalRummyOutcomeMode
            val aiShouldDeclare = when (mode) {
                "HOUSE_WIN" -> turnCount >= 2
                "FAIR" -> turnCount >= 6
                else -> false
            }
            if (aiShouldDeclare) {
                isMatchActive = false
                repository.recordLoss(activePot, "Royal Rummy AI Declared")
                resultIsWin = false
                resultMessage = "Opponent Priya R. declared Rummy! You lost ₹${activePot.toInt()}."
                return@launch
            }
            // AI draws & discards a random card to open pile
            val currentDeck = deck.toMutableList()
            if (currentDeck.size > 2) {
                val aiDiscard = currentDeck.removeAt(0)
                deck = currentDeck
                discardPile = discardPile + aiDiscard
            }
            turnCount++
            hasDrawnThisTurn = false
            playerTurn = true
        }
    }

    fun drawCard(fromOpen: Boolean) {
        if (!isMatchActive || !playerTurn || hasDrawnThisTurn) return
        if (fromOpen && discardPile.isEmpty()) return
        if (!fromOpen && deck.isEmpty()) return

        val newCard = if (fromOpen) {
            val last = discardPile.last()
            discardPile = discardPile.dropLast(1)
            last
        } else {
            val first = deck.first()
            deck = deck.drop(1)
            first
        }

        val updated = handGroups.toMutableList()
        if (updated.isEmpty()) updated.add(listOf(newCard))
        else updated[updated.lastIndex] = updated.last() + newCard
        handGroups = updated
        hasDrawnThisTurn = true
    }

    fun discardSelected() {
        if (!isMatchActive || !playerTurn || !hasDrawnThisTurn) return
        if (selectedCardIds.size != 1) {
            resultIsWin = false
            resultMessage = "Select exactly 1 card to discard!"
            return
        }
        val targetId = selectedCardIds.first()
        val cardToDrop = handGroups.flatten().find { it.id == targetId } ?: return
        handGroups = handGroups.map { grp -> grp.filterNot { it.id == targetId } }.filter { it.isNotEmpty() }
        discardPile = discardPile + cardToDrop
        selectedCardIds = emptySet()
        aiOpponentStep()
    }

    fun autoSortHand() {
        val all = handGroups.flatten()
        val sortedGroups = all.groupBy { it.suit }.values
            .map { grp -> grp.sortedBy { it.rank } }
            .sortedBy { it.firstOrNull()?.suit?.ordinal ?: 0 }
        handGroups = sortedGroups
    }

    fun groupSelectedCards() {
        if (selectedCardIds.size < 2) return
        val selectedCards = handGroups.flatten().filter { it.id in selectedCardIds }
        val remaining = handGroups.map { grp -> grp.filterNot { it.id in selectedCardIds } }.filter { it.isNotEmpty() }
        handGroups = remaining + listOf(selectedCards)
        selectedCardIds = emptySet()
    }

    fun dropGame() {
        if (!isMatchActive) return
        isMatchActive = false
        val refundRatio = if (turnCount <= 1 && !hasDrawnThisTurn) 0.75 else 0.50
        val refund = String.format(Locale.US, "%.2f", activePot * refundRatio).toDouble()
        repository.recordWin(refund, "Royal Rummy Drop Refund")
        resultIsWin = false
        resultMessage = "Dropped Table — ₹${String.format(Locale.US, "%.2f", refund)} returned."
    }

    fun declareRummy() {
        if (!isMatchActive) return
        val liveMode = repository.adminConfig.value.royalRummyOutcomeMode
        val pts = totalDeadwoodPoints()
        isMatchActive = false
        if (liveMode == "HOUSE_WIN") {
            repository.recordLoss(activePot, "Royal Rummy AI Declared First ($pts pts)")
            resultIsWin = false
            resultMessage = "❌ Opponent Priya R. declared Rummy (0 Pts) before you! Lost ₹${activePot.toInt()}."
        } else if (pts == 0) {
            val winPayout = String.format(Locale.US, "%.2f", activePot * 2.8).toDouble()
            repository.recordWin(winPayout, "Royal Rummy Valid Declare (2.8x)")
            resultIsWin = true
            resultMessage = "🏆 VALID RUMMY DECLARE (0 Pts)! WON ₹${String.format(Locale.US, "%.2f", winPayout)}!"
        } else {
            repository.recordLoss(activePot, "Royal Rummy Invalid Declare ($pts pts)")
            resultIsWin = false
            resultMessage = "❌ Invalid Show ($pts pts remaining). Need 1 Pure + 1 Sequence & 0 Deadwood!"
        }
    }

    val livePoints = remember(handGroups, wildCard) { totalDeadwoodPoints() }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "ROYAL 13-CARD RUMMY",
                badge = "2.8X POT",
                subtitle = "Indian Points Rummy • Pure Seq + Set",
                accentColor = Color(0xFF00E676),
                walletBalance = walletBalance,
                backTestTag = "royal_rummy_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.ROYAL_RUMMY
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Green Velvet Felt Rummy Table
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(3.dp, Color(0xFF5D4037)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF0D7A43), Color(0xFF064E2B), Color(0xFF042F1A))
                            )
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Opponents + Wild Joker Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RummySeatPill("Priya R.", if (!playerTurn && isMatchActive) "TURN..." else "13 Cards", !playerTurn && isMatchActive)
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary)
                        ) {
                            Text(
                                text = "🃏 WILD JOKER: ${wildCard?.let { "${it.rankLabel()}${it.suit.symbol}" } ?: "--"}",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        RummySeatPill("Vikram", "Active", false)
                    }

                    // Center Decks: Closed Deck | Open Discard | Finish Slot
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Closed Deck
                        Surface(
                            color = Color(0xFF1A237E),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, Color.White),
                            modifier = Modifier
                                .size(width = 64.dp, height = 86.dp)
                                .clickable(enabled = isMatchActive && playerTurn && !hasDrawnThisTurn) {
                                    drawCard(fromOpen = false)
                                }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("🂠", fontSize = 24.sp)
                                Text("CLOSED\n(${deck.size})", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                            }
                        }

                        // Open Discard Pile
                        val topOpen = discardPile.lastOrNull()
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(2.dp, if (!hasDrawnThisTurn && isMatchActive) GoldPrimary else Color.Gray),
                            modifier = Modifier
                                .size(width = 64.dp, height = 86.dp)
                                .clickable(enabled = isMatchActive && playerTurn && !hasDrawnThisTurn) {
                                    drawCard(fromOpen = true)
                                }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (topOpen != null) {
                                    Text(
                                        text = "${topOpen.rankLabel()}\n${topOpen.suit.symbol}",
                                        color = if (topOpen.suit.isRed) Color(0xFFD50000) else Color.Black,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Text("OPEN", color = Color.Gray, fontSize = 10.sp)
                                }
                                Text("OPEN", color = Color.DarkGray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Finish Slot
                        Surface(
                            color = GoldPrimary.copy(alpha = if (livePoints == 0 && isMatchActive) 0.35f else 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.5.dp, GoldPrimary),
                            modifier = Modifier
                                .size(width = 72.dp, height = 86.dp)
                                .clickable(enabled = isMatchActive && playerTurn) { declareRummy() }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("🏆", fontSize = 20.sp)
                                Text("FINISH\nSHOW", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                            }
                        }
                    }

                    // Player Status Strip
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (!isMatchActive) "Tap DEAL to start 13-Card Rummy"
                                else if (!playerTurn) "⏳ Opponent turn..."
                                else if (!hasDrawnThisTurn) "👆 Tap Closed/Open deck to Draw"
                                else "👇 Select 1 card & Tap DISCARD",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Surface(
                                color = if (livePoints == 0) NeonGreen else Color(0xFFD50000),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "SCORE: $livePoints",
                                    color = if (livePoints == 0) DarkBackground else Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Meld Groups & Player Cards
                    if (isMatchActive) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(handGroups) { _, group ->
                                val tag = classifyMeld(group, wildRank)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        group.forEach { card ->
                                            val isSel = card.id in selectedCardIds
                                            val isWild = isCardWild(card, wildRank)
                                            Surface(
                                                color = if (isSel) Color(0xFFFFF59D) else Color.White,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(
                                                    width = if (isSel) 2.5.dp else 1.dp,
                                                    color = if (isSel) Color(0xFFFF6D00) else Color(0xFFCFD8DC)
                                                ),
                                                modifier = Modifier
                                                    .size(width = 44.dp, height = 64.dp)
                                                    .offset(y = if (isSel) (-6).dp else 0.dp)
                                                    .clickable {
                                                        selectedCardIds = if (isSel) selectedCardIds - card.id else selectedCardIds + card.id
                                                    }
                                            ) {
                                                Box(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                                                    Text(
                                                        text = "${card.rankLabel()}\n${card.suit.symbol}",
                                                        color = if (card.suit.isRed) Color(0xFFD50000) else Color.Black,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 12.sp,
                                                        lineHeight = 13.sp
                                                    )
                                                    if (isWild) {
                                                        Text(
                                                            text = "J",
                                                            color = Color(0xFFAA00FF),
                                                            fontWeight = FontWeight.Black,
                                                            fontSize = 9.sp,
                                                            modifier = Modifier.align(Alignment.BottomEnd)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(color = tag.color, shape = RoundedCornerShape(4.dp)) {
                                        Text(
                                            text = tag.label,
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 8.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Action Toolbar: AUTO SORT | GROUP | DISCARD | DROP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { autoSortHand() },
                                border = BorderStroke(1.dp, GoldPrimary),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("SORT", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            OutlinedButton(
                                onClick = { groupSelectedCards() },
                                enabled = selectedCardIds.size >= 2,
                                border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("GROUP", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            Button(
                                onClick = { discardSelected() },
                                enabled = hasDrawnThisTurn && selectedCardIds.size == 1,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6D00)),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1.1f).height(44.dp)
                            ) {
                                Text("DISCARD", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            Button(
                                onClick = { dropGame() },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(0.9f).height(44.dp)
                            ) {
                                Text("DROP", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            if (!isMatchActive) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isMatchActive,
                    onSelectChip = { selectedStake = it }
                )

                Button(
                    onClick = { startRummyTable() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_rummy_btn")
                ) {
                    Text(
                        text = "DEAL 13 CARDS — ₹${selectedStake.toInt()} TABLE",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.ROYAL_RUMMY,
                repository = repository
            )
        }
    }
}

@Composable
private fun RummySeatPill(name: String, status: String, activeTurn: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, if (activeTurn) GoldPrimary else Color.Transparent, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(GoldPrimary),
            contentAlignment = Alignment.Center
        ) {
            Text(name.take(1), color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            Text(status, color = if (activeTurn) GoldLight else NeonGreen, fontSize = 8.sp)
        }
    }
}
