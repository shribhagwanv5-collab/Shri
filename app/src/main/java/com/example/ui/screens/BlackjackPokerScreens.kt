package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.LocalOpenAllGameHistory
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class TableCard(
    val rank: String,
    val suit: String,
    val bjValue: Int,
    val pokerRank: Int,
    val isRed: Boolean,
    val hidden: Boolean = false
)

private fun buildShuffledDeck(): MutableList<TableCard> {
    val suits = listOf("♠" to false, "♥" to true, "♦" to true, "♣" to false)
    val ranks = listOf(
        Triple("2", 2, 2),
        Triple("3", 3, 3),
        Triple("4", 4, 4),
        Triple("5", 5, 5),
        Triple("6", 6, 6),
        Triple("7", 7, 7),
        Triple("8", 8, 8),
        Triple("9", 9, 9),
        Triple("10", 10, 10),
        Triple("J", 10, 11),
        Triple("Q", 10, 12),
        Triple("K", 10, 13),
        Triple("A", 11, 14)
    )
    val deck = mutableListOf<TableCard>()
    for ((suit, isRed) in suits) {
        for ((rank, bjVal, pokerRank) in ranks) {
            deck.add(TableCard(rank = rank, suit = suit, bjValue = bjVal, pokerRank = pokerRank, isRed = isRed))
        }
    }
    deck.shuffle()
    return deck
}

private fun calculateBlackjackScore(cards: List<TableCard>): Int {
    var total = 0
    var aces = 0
    for (c in cards) {
        if (c.hidden) continue
        total += c.bjValue
        if (c.rank == "A") aces++
    }
    while (total > 21 && aces > 0) {
        total -= 10
        aces--
    }
    return total
}

@Composable
private fun TablePlayingCardView(
    card: TableCard,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(8.dp)
    if (card.hidden) {
        Box(
            modifier = modifier
                .size(width = 50.dp, height = 70.dp)
                .clip(cardShape)
                .background(LuxuryBrushes.obsidianPopupCard)
                .border(1.4.dp, ChampagneGold, cardShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "51",
                color = GoldPrimary,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp
            )
        }
    } else {
        val textColor = if (card.isRed) Color(0xFFD32F2F) else Color(0xFF111827)
        Box(
            modifier = modifier
                .size(width = 50.dp, height = 70.dp)
                .clip(cardShape)
                .background(Color(0xFFFFFBF2))
                .border(1.4.dp, ChampagneGold, cardShape)
                .padding(4.dp)
        ) {
            Text(
                text = card.rank,
                color = textColor,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Text(
                text = card.suit,
                color = textColor,
                fontSize = 20.sp,
                modifier = Modifier.align(Alignment.Center)
            )
            Text(
                text = card.rank,
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
fun BlackjackScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val openAllHistory = LocalOpenAllGameHistory.current
    val realWalletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var isPracticeMode by remember { mutableStateOf(false) }
    var practiceBalance by remember { mutableStateOf(5000.0) }
    var isThreeSeatMode by remember { mutableStateOf(false) }
    var selectedChip by remember { mutableStateOf(50.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isHandActive by remember { mutableStateOf(false) }
    var isDealerResolving by remember { mutableStateOf(false) }

    var deck by remember { mutableStateOf(buildShuffledDeck()) }
    var dealerCards by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var playerCards by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var seat1Cards by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var seat3Cards by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var statusBanner by remember { mutableStateOf("Place your chip & tap DEAL 21 to play!") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val effectiveBalance = if (isPracticeMode) practiceBalance else realWalletBalance

    fun settleBlackjack(
        payoutMultiplier: Double,
        isWin: Boolean,
        isPush: Boolean,
        reasonText: String
    ) {
        isHandActive = false
        isDealerResolving = false
        val stake = activeStake
        if (stake <= 0.0) return
        val payout = String.format(Locale.US, "%.2f", stake * payoutMultiplier).toDouble()
        if (isPracticeMode) {
            if (isWin || isPush) practiceBalance += payout
        } else {
            if (isWin || isPush) {
                repository.recordWin(payout, reasonText)
            } else {
                repository.recordLoss(stake, reasonText)
            }
        }
        resultIsWin = isWin || isPush
        resultMessage = if (isPush) {
            "$reasonText — ₹${String.format(Locale.US, "%.2f", payout)} Returned!"
        } else if (isWin) {
            "$reasonText — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            reasonText
        }
        statusBanner = if (isWin) "🏆 Winner Winner!" else if (isPush) "🤝 Push — Stake Refunded" else "Dealer takes the hand. Deal again!"
    }

    fun finishDealerTurn(currentPlayer: List<TableCard>, currentDealerHidden: List<TableCard>) {
        if (isDealerResolving) return
        isDealerResolving = true
        scope.launch {
            val mode = adminConfig.blackjackOutcomeMode
            val revealedDealer = currentDealerHidden.map { it.copy(hidden = false) }.toMutableList()
            dealerCards = revealedDealer.toList()
            delay(350L)

            val workingDeck = deck.toMutableList()
            if (workingDeck.size < 12) {
                workingDeck.addAll(buildShuffledDeck())
            }
            val playerScore = calculateBlackjackScore(currentPlayer)

            while (calculateBlackjackScore(revealedDealer) < 17) {
                var nextCard = workingDeck.removeAt(0)
                if (mode == "PLAYER_WIN" && calculateBlackjackScore(revealedDealer) + nextCard.bjValue in 17..21 &&
                    calculateBlackjackScore(revealedDealer) + nextCard.bjValue >= playerScore
                ) {
                    // Pick a bust card for dealer when Admin favors player
                    val bustCandidate = workingDeck.firstOrNull { calculateBlackjackScore(revealedDealer) + it.bjValue > 21 }
                    if (bustCandidate != null) {
                        workingDeck.remove(bustCandidate)
                        nextCard = bustCandidate
                    }
                } else if (mode == "HOUSE_WIN" && calculateBlackjackScore(revealedDealer) + nextCard.bjValue > 21) {
                    val safeCandidate = workingDeck.firstOrNull {
                        val s = calculateBlackjackScore(revealedDealer) + it.bjValue
                        s in playerScore..21
                    } ?: workingDeck.firstOrNull { calculateBlackjackScore(revealedDealer) + it.bjValue <= 21 }
                    if (safeCandidate != null) {
                        workingDeck.remove(safeCandidate)
                        nextCard = safeCandidate
                    }
                }
                revealedDealer.add(nextCard)
                dealerCards = revealedDealer.toList()
                delay(350L)
            }
            deck = workingDeck

            val dealerScore = calculateBlackjackScore(revealedDealer)
            when {
                playerScore > 21 -> settleBlackjack(0.0, isWin = false, isPush = false, reasonText = "Blackjack 21 Bust ($playerScore)")
                dealerScore > 21 -> settleBlackjack(2.0, isWin = true, isPush = false, reasonText = "Blackjack 21 Win (Dealer Bust $dealerScore)")
                playerScore > dealerScore -> settleBlackjack(2.0, isWin = true, isPush = false, reasonText = "Blackjack 21 Win ($playerScore vs $dealerScore)")
                playerScore == dealerScore -> settleBlackjack(1.0, isWin = false, isPush = true, reasonText = "Blackjack 21 Push ($playerScore = $dealerScore)")
                else -> settleBlackjack(0.0, isWin = false, isPush = false, reasonText = "Blackjack 21 Dealer Won ($dealerScore vs $playerScore)")
            }
        }
    }

    fun dealNewHand() {
        if (isHandActive || isDealerResolving) return
        if (effectiveBalance < selectedChip) {
            resultIsWin = false
            resultMessage = if (isPracticeMode) "❌ Low practice chips! Resetting +₹5,000..." else "❌ Insufficient wallet balance!"
            if (isPracticeMode) {
                practiceBalance += 5000.0
            } else {
                onNavigateToWallet()
            }
            return
        }

        if (isPracticeMode) {
            practiceBalance -= selectedChip
        } else {
            if (!repository.deductBetAmount(selectedChip, "Blackjack 21 Royal Bet")) return
        }

        val freshDeck = buildShuffledDeck()
        val pCards = mutableListOf(freshDeck.removeAt(0), freshDeck.removeAt(0))
        val dCards = mutableListOf(freshDeck.removeAt(0), freshDeck.removeAt(0).copy(hidden = true))
        val s1 = if (isThreeSeatMode) listOf(freshDeck.removeAt(0), freshDeck.removeAt(0)) else emptyList()
        val s3 = if (isThreeSeatMode) listOf(freshDeck.removeAt(0), freshDeck.removeAt(0)) else emptyList()

        val mode = adminConfig.blackjackOutcomeMode
        if (mode == "PLAYER_WIN" && calculateBlackjackScore(pCards) < 17) {
            val highCard = freshDeck.firstOrNull { it.bjValue >= 10 }
            if (highCard != null) {
                freshDeck.remove(highCard)
                pCards[1] = highCard
            }
        } else if (mode == "HOUSE_WIN" && calculateBlackjackScore(pCards) == 21) {
            val nonAce = freshDeck.firstOrNull { it.bjValue in 4..8 }
            if (nonAce != null) {
                freshDeck.remove(nonAce)
                pCards[1] = nonAce
            }
        }

        deck = freshDeck
        playerCards = pCards
        dealerCards = dCards
        seat1Cards = s1
        seat3Cards = s3
        activeStake = selectedChip
        resultMessage = null
        isHandActive = true
        isDealerResolving = false
        statusBanner = "Your Turn: HIT, STAND, or DOUBLE DOWN"

        if (calculateBlackjackScore(pCards) == 21) {
            dealerCards = dCards.map { it.copy(hidden = false) }
            settleBlackjack(2.5, isWin = true, isPush = false, reasonText = "Blackjack 21 NATURAL (3:2 Payout)")
        }
    }

    fun playerHit() {
        if (!isHandActive || isDealerResolving) return
        val workingDeck = deck.toMutableList()
        if (workingDeck.isEmpty()) workingDeck.addAll(buildShuffledDeck())
        val curScore = calculateBlackjackScore(playerCards)
        val mode = adminConfig.blackjackOutcomeMode
        val drawn = when (mode) {
            "PLAYER_WIN" -> workingDeck.firstOrNull { curScore + it.bjValue in 18..21 } ?: workingDeck.firstOrNull { curScore + it.bjValue <= 21 } ?: workingDeck.first()
            "HOUSE_WIN" -> workingDeck.firstOrNull { curScore + it.bjValue > 21 } ?: workingDeck.first()
            else -> workingDeck.first()
        }
        workingDeck.remove(drawn)
        deck = workingDeck
        val nextPlayer = playerCards + drawn
        playerCards = nextPlayer
        val nextScore = calculateBlackjackScore(nextPlayer)
        if (nextScore > 21) {
            dealerCards = dealerCards.map { it.copy(hidden = false) }
            settleBlackjack(0.0, isWin = false, isPush = false, reasonText = "Blackjack 21 BUST ($nextScore)")
        } else if (nextScore == 21) {
            finishDealerTurn(nextPlayer, dealerCards)
        } else {
            statusBanner = "Score: $nextScore — Hit again or Stand"
        }
    }

    fun playerStand() {
        if (!isHandActive || isDealerResolving) return
        finishDealerTurn(playerCards, dealerCards)
    }

    fun playerDoubleDown() {
        if (!isHandActive || isDealerResolving || playerCards.size != 2) return
        if (effectiveBalance < activeStake) {
            resultIsWin = false
            resultMessage = "❌ Balance insufficient to Double Down!"
            return
        }
        if (isPracticeMode) {
            practiceBalance -= activeStake
        } else {
            if (!repository.deductBetAmount(activeStake, "Blackjack 21 Double Down")) return
        }
        activeStake *= 2.0
        val workingDeck = deck.toMutableList()
        if (workingDeck.isEmpty()) workingDeck.addAll(buildShuffledDeck())
        val drawn = workingDeck.removeAt(0)
        deck = workingDeck
        val nextPlayer = playerCards + drawn
        playerCards = nextPlayer
        if (calculateBlackjackScore(nextPlayer) > 21) {
            dealerCards = dealerCards.map { it.copy(hidden = false) }
            settleBlackjack(0.0, isWin = false, isPush = false, reasonText = "Blackjack 21 Double Bust")
        } else {
            finishDealerTurn(nextPlayer, dealerCards)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .verticalScroll(rememberScrollState())
    ) {
        NewGameTopBar(
            title = "BLACKJACK 21 ROYAL",
            badge = "3:2 VIP",
            subtitle = "Single & 3-Seat Multiplayer • Hit, Stand & Double",
            accentColor = EmeraldAccent,
            walletBalance = effectiveBalance,
            backTestTag = "blackjack_back_button",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.BLACKJACK_21
        )

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode switches: Real vs Practice, Single vs 3-Seat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !isPracticeMode,
                    onClick = { if (!isHandActive) isPracticeMode = false },
                    label = { Text("Real Money", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldAccent.copy(alpha = 0.25f),
                        selectedLabelColor = GoldCream
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isPracticeMode,
                    onClick = { if (!isHandActive) isPracticeMode = true },
                    label = { Text("Practice (Free)", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary.copy(alpha = 0.25f),
                        selectedLabelColor = GoldCream
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isThreeSeatMode,
                    onClick = { if (!isHandActive) isThreeSeatMode = !isThreeSeatMode },
                    label = { Text(if (isThreeSeatMode) "3-Seat" else "1-Seat", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoyalBlue.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary
                    ),
                    modifier = Modifier.weight(0.8f)
                )
            }

            // Emerald Felt Casino Table
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, ChampagneGold.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LuxuryBrushes.emeraldFeltGradient)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Dealer Zone
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val dScore = calculateBlackjackScore(dealerCards)
                        Text(
                            text = if (dealerCards.isEmpty()) "DEALER • STANDS ON 17" else "DEALER ($dScore)",
                            color = GoldCream,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (dealerCards.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .height(70.dp)
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, ChampagneGold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Waiting Deal", color = TextSecondary, fontSize = 11.sp)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                dealerCards.forEach { card -> TablePlayingCardView(card) }
                            }
                        }
                    }

                    HorizontalDivider(color = ChampagneGold.copy(alpha = 0.25f))

                    // Optional 3-Seat AI Co-Players
                    if (isThreeSeatMode && seat1Cards.isNotEmpty() && seat3Cards.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Aarav (${calculateBlackjackScore(seat1Cards)})", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    seat1Cards.forEach { TablePlayingCardView(it, modifier = Modifier.size(36.dp, 50.dp)) }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Priya (${calculateBlackjackScore(seat3Cards)})", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    seat3Cards.forEach { TablePlayingCardView(it, modifier = Modifier.size(36.dp, 50.dp)) }
                                }
                            }
                        }
                    }

                    // Status Pill
                    Surface(
                        color = DarkBackground.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = statusBanner,
                            color = GoldCream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    // Player Zone
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val pScore = calculateBlackjackScore(playerCards)
                        Text(
                            text = if (playerCards.isEmpty()) "YOUR HAND" else "YOUR HAND ($pScore) • STAKE ₹${activeStake.toInt()}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (playerCards.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .height(70.dp)
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NeonGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Tap Deal 21", color = TextSecondary, fontSize = 11.sp)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                playerCards.forEach { card -> TablePlayingCardView(card) }
                            }
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            // Chip Selector
            Text(
                text = "SELECT CHIP STAKE",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            CasinoChipSelectorRow(
                chips = listOf(10.0, 50.0, 100.0, 250.0, 500.0),
                selectedChip = selectedChip,
                enabled = !isHandActive,
                onSelectChip = { selectedChip = it }
            )

            // Action Buttons (48dp+ touch targets)
            if (!isHandActive) {
                Button(
                    onClick = { dealNewHand() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("blackjack_deal_button")
                ) {
                    Icon(Icons.Default.Style, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DEAL 21 (₹${selectedChip.toInt()})",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { playerHit() },
                        enabled = !isDealerResolving,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("blackjack_hit_button")
                    ) {
                        Text("HIT", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { playerStand() },
                        enabled = !isDealerResolving,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("blackjack_stand_button")
                    ) {
                        Text("STAND", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { playerDoubleDown() },
                        enabled = !isDealerResolving && playerCards.size == 2,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("blackjack_double_button")
                    ) {
                        Text("2X", color = Color.White, fontWeight = FontWeight.Black)
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.BLACKJACK_21,
                repository = repository,
                onOpenAllGameHistory = openAllHistory
            )
        }
    }
}

private enum class PokerHandRank(val label: String, val score: Int) {
    HIGH_CARD("High Card", 1),
    ONE_PAIR("One Pair", 2),
    TWO_PAIR("Two Pair", 3),
    THREE_OF_A_KIND("Three of a Kind", 4),
    STRAIGHT("Straight", 5),
    FLUSH("Flush", 6),
    FULL_HOUSE("Full House", 7),
    FOUR_OF_A_KIND("Four of a Kind", 8),
    STRAIGHT_FLUSH("Straight Flush", 9)
}

private data class EvaluatedPokerHand(
    val rank: PokerHandRank,
    val tiebreakers: List<Int>
) : Comparable<EvaluatedPokerHand> {
    override fun compareTo(other: EvaluatedPokerHand): Int {
        if (rank.score != other.rank.score) return rank.score.compareTo(other.rank.score)
        for (i in 0 until minOf(tiebreakers.size, other.tiebreakers.size)) {
            if (tiebreakers[i] != other.tiebreakers[i]) return tiebreakers[i].compareTo(other.tiebreakers[i])
        }
        return 0
    }
}

private fun evaluateBest5Of7Poker(cards: List<TableCard>): EvaluatedPokerHand {
    if (cards.size < 5) {
        val sorted = cards.map { it.pokerRank }.sortedDescending()
        return EvaluatedPokerHand(PokerHandRank.HIGH_CARD, sorted)
    }
    var best: EvaluatedPokerHand? = null
    val n = cards.size
    for (a in 0 until n) {
        for (b in a + 1 until n) {
            for (c in b + 1 until n) {
                for (d in c + 1 until n) {
                    for (e in d + 1 until n) {
                        val five = listOf(cards[a], cards[b], cards[c], cards[d], cards[e])
                        val eval = evaluate5CardPoker(five)
                        if (best == null || eval > best) {
                            best = eval
                        }
                    }
                }
            }
        }
    }
    return best ?: EvaluatedPokerHand(PokerHandRank.HIGH_CARD, emptyList())
}

private fun evaluate5CardPoker(five: List<TableCard>): EvaluatedPokerHand {
    val ranksDesc = five.map { it.pokerRank }.sortedDescending()
    val isFlush = five.map { it.suit }.distinct().size == 1
    val distinctRanks = ranksDesc.distinct()
    val straightHigh = when {
        distinctRanks.size == 5 && distinctRanks.first() - distinctRanks.last() == 4 -> distinctRanks.first()
        distinctRanks == listOf(14, 5, 4, 3, 2) -> 5
        else -> 0
    }
    val isStraight = straightHigh > 0

    val counts = ranksDesc.groupingBy { it }.eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })

    return when {
        isFlush && isStraight -> EvaluatedPokerHand(PokerHandRank.STRAIGHT_FLUSH, listOf(straightHigh))
        counts[0].value == 4 -> EvaluatedPokerHand(PokerHandRank.FOUR_OF_A_KIND, counts.map { it.key })
        counts[0].value == 3 && counts.size > 1 && counts[1].value == 2 -> EvaluatedPokerHand(PokerHandRank.FULL_HOUSE, counts.map { it.key })
        isFlush -> EvaluatedPokerHand(PokerHandRank.FLUSH, ranksDesc)
        isStraight -> EvaluatedPokerHand(PokerHandRank.STRAIGHT, listOf(straightHigh))
        counts[0].value == 3 -> EvaluatedPokerHand(PokerHandRank.THREE_OF_A_KIND, counts.map { it.key })
        counts[0].value == 2 && counts.size > 1 && counts[1].value == 2 -> EvaluatedPokerHand(PokerHandRank.TWO_PAIR, counts.map { it.key })
        counts[0].value == 2 -> EvaluatedPokerHand(PokerHandRank.ONE_PAIR, counts.map { it.key })
        else -> EvaluatedPokerHand(PokerHandRank.HIGH_CARD, ranksDesc)
    }
}

@Composable
fun TexasHoldemPokerScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val openAllHistory = LocalOpenAllGameHistory.current
    val realWalletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var isPracticeMode by remember { mutableStateOf(false) }
    var practiceBalance by remember { mutableStateOf(5000.0) }
    var isSitAndGo by remember { mutableStateOf(false) }
    var selectedBlind by remember { mutableStateOf(50.0) }

    var stage by remember { mutableStateOf("IDLE") } // IDLE, PREFLOP, FLOP, TURN, RIVER
    var potAmount by remember { mutableStateOf(0.0) }
    var playerInvested by remember { mutableStateOf(0.0) }
    var deck by remember { mutableStateOf(buildShuffledDeck()) }
    var playerHole by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var aiHole by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var community by remember { mutableStateOf<List<TableCard>>(emptyList()) }
    var statusText by remember { mutableStateOf("Select blinds & tap DEAL HOLD'EM to enter the pot!") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val effectiveBalance = if (isPracticeMode) practiceBalance else realWalletBalance

    fun settleShowdown(finalCommunity: List<TableCard>) {
        stage = "IDLE"
        val revealedAi = aiHole.map { it.copy(hidden = false) }
        aiHole = revealedAi

        val mode = adminConfig.texasPokerOutcomeMode
        val pEval = evaluateBest5Of7Poker(playerHole + finalCommunity)
        val aiEval = evaluateBest5Of7Poker(revealedAi + finalCommunity)

        val playerWins = when (mode) {
            "PLAYER_WIN" -> true
            "HOUSE_WIN" -> false
            else -> pEval >= aiEval
        }

        if (playerWins) {
            val payout = String.format(Locale.US, "%.2f", potAmount).toDouble()
            if (isPracticeMode) {
                practiceBalance += payout
            } else {
                repository.recordWin(payout, "Texas Hold'em Poker Win (${pEval.rank.label})")
            }
            resultIsWin = true
            resultMessage = "🏆 WON ₹${String.format(Locale.US, "%.2f", payout)} with ${pEval.rank.label}!"
            statusText = "Showdown: You (${pEval.rank.label}) beat VIP Rival!"
        } else {
            if (!isPracticeMode && playerInvested > 0.0) {
                repository.recordLoss(playerInvested, "Texas Hold'em Poker Lost (${aiEval.rank.label})")
            }
            resultIsWin = false
            resultMessage = "VIP Rival wins pot with ${aiEval.rank.label} (Your: ${pEval.rank.label})"
            statusText = "Showdown: Rival took the pot."
        }
    }

    fun startPokerHand() {
        if (stage != "IDLE") return
        if (effectiveBalance < selectedBlind) {
            resultIsWin = false
            resultMessage = if (isPracticeMode) "❌ Adding +₹5,000 free practice chips..." else "❌ Insufficient wallet balance!"
            if (isPracticeMode) practiceBalance += 5000.0 else onNavigateToWallet()
            return
        }
        if (isPracticeMode) {
            practiceBalance -= selectedBlind
        } else {
            if (!repository.deductBetAmount(selectedBlind, "Texas Hold'em Poker Ante")) return
        }

        val freshDeck = buildShuffledDeck()
        val pCards = listOf(freshDeck.removeAt(0), freshDeck.removeAt(0))
        val aCards = listOf(freshDeck.removeAt(0).copy(hidden = true), freshDeck.removeAt(0).copy(hidden = true))
        deck = freshDeck
        playerHole = pCards
        aiHole = aCards
        community = emptyList()
        playerInvested = selectedBlind
        potAmount = selectedBlind * if (isSitAndGo) 2.5 else 2.0
        resultMessage = null
        stage = "PREFLOP"
        statusText = "Pre-Flop: CHECK / CALL or RAISE to see the Flop!"
    }

    fun advancePokerStage(extraBet: Double) {
        if (stage == "IDLE") return
        if (extraBet > 0.0) {
            if (effectiveBalance < extraBet) {
                resultIsWin = false
                resultMessage = "❌ Insufficient balance to Raise!"
                return
            }
            if (isPracticeMode) {
                practiceBalance -= extraBet
            } else {
                if (!repository.deductBetAmount(extraBet, "Texas Hold'em Poker Raise")) return
            }
            playerInvested += extraBet
            potAmount += extraBet * 2.0
        }

        val workingDeck = deck.toMutableList()
        when (stage) {
            "PREFLOP" -> {
                val flop = listOf(workingDeck.removeAt(0), workingDeck.removeAt(0), workingDeck.removeAt(0))
                deck = workingDeck
                community = flop
                stage = "FLOP"
                statusText = "The Flop is out! Check/Call or Raise for Turn."
            }
            "FLOP" -> {
                val next = community + workingDeck.removeAt(0)
                deck = workingDeck
                community = next
                stage = "TURN"
                statusText = "The Turn! Check/Call or Raise for River."
            }
            "TURN" -> {
                val next = community + workingDeck.removeAt(0)
                deck = workingDeck
                community = next
                stage = "RIVER"
                statusText = "River card dealt! Tap SHOWDOWN or Raise."
            }
            "RIVER" -> {
                settleShowdown(community)
            }
        }
    }

    fun foldHand() {
        if (stage == "IDLE") return
        stage = "IDLE"
        if (!isPracticeMode && playerInvested > 0.0) {
            repository.recordLoss(playerInvested, "Texas Hold'em Poker Fold")
        }
        resultIsWin = false
        resultMessage = "Hand Folded — Pot forfeited"
        statusText = "You folded. Deal a new hand anytime!"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .verticalScroll(rememberScrollState())
    ) {
        NewGameTopBar(
            title = "TEXAS HOLD'EM POKER",
            badge = "PRO",
            subtitle = "Cash Table & VIP Sit & Go • Flop, Turn & River",
            accentColor = GoldPrimary,
            walletBalance = effectiveBalance,
            backTestTag = "texas_poker_back_button",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.TEXAS_HOLDEM_POKER
        )

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !isPracticeMode,
                    onClick = { if (stage == "IDLE") isPracticeMode = false },
                    label = { Text("Real Money", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isPracticeMode,
                    onClick = { if (stage == "IDLE") isPracticeMode = true },
                    label = { Text("Practice (Free)", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isSitAndGo,
                    onClick = { if (stage == "IDLE") isSitAndGo = !isSitAndGo },
                    label = { Text(if (isSitAndGo) "VIP Sit & Go" else "Cash Table", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Poker Felt Table
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, ChampagneGold.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LuxuryBrushes.emeraldFeltGradient)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Rival Seat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSitAndGo) "VIP SHARK #7" else "RAJA PRO",
                            color = GoldCream,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Surface(
                            color = DarkBackground.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GoldPrimary)
                        ) {
                            Text(
                                text = "POT ₹${String.format(Locale.US, "%.0f", potAmount)}",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (aiHole.isEmpty()) {
                            Text("Opponent waiting...", color = TextSecondary, fontSize = 11.sp)
                        } else {
                            aiHole.forEach { TablePlayingCardView(it) }
                        }
                    }

                    HorizontalDivider(color = ChampagneGold.copy(alpha = 0.25f))

                    // Community Cards (Flop, Turn, River)
                    Text(
                        text = "COMMUNITY BOARD ($stage)",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (community.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, ChampagneGold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Flop • Turn • River Cards Appear Here", color = TextSecondary, fontSize = 11.sp)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                community.forEach { TablePlayingCardView(it) }
                            }
                        }
                    }

                    Surface(
                        color = DarkBackground.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = statusText,
                            color = GoldCream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    // Player Hole Cards
                    val currentEval = if (playerHole.size == 2 && community.size >= 3) {
                        evaluateBest5Of7Poker(playerHole + community).rank.label
                    } else {
                        "Pocket Cards"
                    }
                    Text(
                        text = "YOUR HAND ($currentEval)",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (playerHole.isEmpty()) {
                            Text("Tap Deal Hold'em below", color = TextSecondary, fontSize = 11.sp)
                        } else {
                            playerHole.forEach { TablePlayingCardView(it) }
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            Text(
                text = "SELECT TABLE BLIND",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            CasinoChipSelectorRow(
                chips = listOf(20.0, 50.0, 100.0, 250.0, 500.0),
                selectedChip = selectedBlind,
                enabled = stage == "IDLE",
                onSelectChip = { selectedBlind = it }
            )

            if (stage == "IDLE") {
                Button(
                    onClick = { startPokerHand() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("poker_deal_button")
                ) {
                    Icon(Icons.Default.Style, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DEAL HOLD'EM (₹${selectedBlind.toInt()})",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { foldHand() },
                        border = BorderStroke(1.dp, NeonRed),
                        modifier = Modifier
                            .weight(0.85f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("poker_fold_button")
                    ) {
                        Text("FOLD", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { advancePokerStage(0.0) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier
                            .weight(1.1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("poker_check_call_button")
                    ) {
                        Text(
                            text = if (stage == "RIVER") "SHOWDOWN" else "CHECK / CALL",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = { advancePokerStage(selectedBlind) },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .weight(1.05f)
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("poker_raise_button")
                    ) {
                        Text(
                            text = "RAISE +₹${selectedBlind.toInt()}",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.TEXAS_HOLDEM_POKER,
                repository = repository,
                onOpenAllGameHistory = openAllHistory
            )
        }
    }
}
