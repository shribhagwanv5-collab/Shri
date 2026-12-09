package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.TeenPattiRigMode
import com.example.model.User
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.random.Random

data class PlayingCard(val suit: String, val rank: String, val value: Int, val isRed: Boolean)

enum class HandType(val title: String, val hindiTitle: String, val score: Int) {
    TRAIL("Trail (Trio)", "👑 त्रिक (Trail)", 6),
    PURE_SEQUENCE("Pure Sequence", "🌈 शुद्ध रन (Pure Seq)", 5),
    SEQUENCE("Sequence (Straight)", "⚡ रन (Sequence)", 4),
    COLOR("Color (Flush)", "🎨 रंग (Color)", 3),
    PAIR("Pair", "👥 जोड़ी (Pair)", 2),
    HIGH_CARD("High Card", "🃏 ऊँचा पत्ता (High Card)", 1)
}

data class CasinoChip(val value: Double, val label: String, val color: Color, val borderGold: Color)

private val LUXURY_CHIPS = listOf(
    CasinoChip(10.0, "₹10", Color(0xFFE65100), Color(0xFFFFB300)),
    CasinoChip(50.0, "₹50", Color(0xFFC62828), Color(0xFFFFD54F)),
    CasinoChip(100.0, "₹100", Color(0xFF1565C0), Color(0xFF90CAF9)),
    CasinoChip(250.0, "₹250", Color(0xFF2E7D32), Color(0xFFA5D6A7)),
    CasinoChip(500.0, "₹500", Color(0xFFF9A825), Color(0xFFFFF59D)),
    CasinoChip(1000.0, "₹1K", Color(0xFF4A148C), Color(0xFFE1BEE7))
)

data class TeenPattiSeat(
    val seatIndex: Int,
    val playerId: String,
    val name: String,
    val isHuman: Boolean = false,
    val isLiveCloudUser: Boolean = false,
    val cards: List<PlayingCard> = emptyList(),
    val isBlind: Boolean = true,
    val isPacked: Boolean = false,
    val isWinner: Boolean = false,
    val lastAction: String = "READY",
    val totalBet: Double = 0.0
)

private data class FallbackKhiladi(val id: String, val name: String, val city: String = "India", val stack: String = "₹5,200")

private val VERIFIED_TABLE_PLAYERS = listOf(
    FallbackKhiladi("SG-4821", "Vikram Singh", "Delhi", "₹8,450"),
    FallbackKhiladi("SG-9104", "Priya Sharma", "Mumbai", "₹12,300"),
    FallbackKhiladi("SG-6632", "Amit Yadav", "Lucknow", "₹6,780"),
    FallbackKhiladi("SG-3319", "Neha Kapoor", "Jaipur", "₹9,120"),
    FallbackKhiladi("SG-7450", "Rohit Verma", "Patna", "₹5,640"),
    FallbackKhiladi("SG-5288", "Anjali Patel", "Surat", "₹14,900"),
    FallbackKhiladi("SG-8193", "Suresh Chauhan", "Indore", "₹7,250"),
    FallbackKhiladi("SG-2947", "Karan Malhotra", "Chandigarh", "₹18,400"),
    FallbackKhiladi("SG-4120", "Deepak Gupta", "Kanpur", "₹4,890"),
    FallbackKhiladi("SG-7782", "Pooja Nair", "Pune", "₹11,200"),
    FallbackKhiladi("SG-5591", "Rahul Tiwari", "Varanasi", "₹6,340"),
    FallbackKhiladi("SG-8840", "Simran Kaur", "Ludhiana", "₹15,750"),
    FallbackKhiladi("SG-3905", "Arjun Rajput", "Udaipur", "₹9,860"),
    FallbackKhiladi("SG-6174", "Kavita Joshi", "Bhopal", "₹5,430"),
    FallbackKhiladi("SG-9428", "Manish Chauhan", "Agra", "₹7,990"),
    FallbackKhiladi("SG-2615", "Sneha Deshmukh", "Nagpur", "₹10,600"),
    FallbackKhiladi("SG-7033", "Nitin Bansal", "Noida", "₹13,150"),
    FallbackKhiladi("SG-4496", "Ritu Choudhary", "Meerut", "₹6,120"),
    FallbackKhiladi("SG-8357", "Vikas Mehta", "Ahmedabad", "₹16,800"),
    FallbackKhiladi("SG-1924", "Divya Saxena", "Gwalior", "₹4,750"),
    FallbackKhiladi("SG-6811", "Sandeep Thakur", "Shimla", "₹8,920"),
    FallbackKhiladi("SG-5049", "Meera Iyer", "Bengaluru", "₹11,450"),
    FallbackKhiladi("SG-9273", "Gaurav Dubey", "Prayagraj", "₹5,980"),
    FallbackKhiladi("SG-3762", "Nisha Rawat", "Dehradun", "₹7,640"),
    FallbackKhiladi("SG-7518", "Harish Kulkarni", "Nashik", "₹9,540"),
    FallbackKhiladi("SG-4685", "Komal Agarwal", "Kolkata", "₹12,700"),
    FallbackKhiladi("SG-8902", "Ashish Mishra", "Ranchi", "₹6,410"),
    FallbackKhiladi("SG-2139", "Tanuja Soni", "Jodhpur", "₹8,180"),
    FallbackKhiladi("SG-6394", "Pankaj Tripathi", "Gorakhpur", "₹10,950"),
    FallbackKhiladi("SG-5876", "Shweta Verma", "Raipur", "₹7,320"),
    FallbackKhiladi("SG-7245", "Rajesh Sharma", "Bikaner", "₹14,200"),
    FallbackKhiladi("SG-9610", "Mohit Saini", "Gurgaon", "₹19,500")
)

private fun evaluateTeenPattiHand(cards: List<PlayingCard>): HandType {
    if (cards.size < 3) return HandType.HIGH_CARD
    val values = cards.map { it.value }.sorted()
    val suits = cards.map { it.suit }
    val isFlush = suits.distinct().size == 1
    val isStraight = (values[2] - values[1] == 1 && values[1] - values[0] == 1) ||
        (values[0] == 2 && values[1] == 3 && values[2] == 14)

    return when {
        values[0] == values[1] && values[1] == values[2] -> HandType.TRAIL
        isFlush && isStraight -> HandType.PURE_SEQUENCE
        isStraight -> HandType.SEQUENCE
        isFlush -> HandType.COLOR
        values[0] == values[1] || values[1] == values[2] -> HandType.PAIR
        else -> HandType.HIGH_CARD
    }
}

private fun sequenceRankScore(cards: List<PlayingCard>): Int {
    val v = cards.map { it.value }.sorted()
    return when {
        v == listOf(12, 13, 14) -> 100 // A-K-Q highest
        v == listOf(2, 3, 14) -> 99   // A-2-3 second highest in Indian Teen Patti
        else -> v[2]
    }
}

private fun compareTeenPattiHands(a: List<PlayingCard>, b: List<PlayingCard>): Int {
    val ha = evaluateTeenPattiHand(a)
    val hb = evaluateTeenPattiHand(b)
    if (ha.score != hb.score) return ha.score.compareTo(hb.score)

    val va = a.map { it.value }.sortedDescending()
    val vb = b.map { it.value }.sortedDescending()

    return when (ha) {
        HandType.TRAIL -> va[0].compareTo(vb[0])
        HandType.PURE_SEQUENCE, HandType.SEQUENCE -> sequenceRankScore(a).compareTo(sequenceRankScore(b))
        HandType.PAIR -> {
            val pairA = if (va[0] == va[1]) va[0] else va[1]
            val kickerA = if (va[0] == va[1]) va[2] else va[0]
            val pairB = if (vb[0] == vb[1]) vb[0] else vb[1]
            val kickerB = if (vb[0] == vb[1]) vb[2] else vb[0]
            if (pairA != pairB) pairA.compareTo(pairB) else kickerA.compareTo(kickerB)
        }
        else -> {
            for (i in 0 until minOf(va.size, vb.size)) {
                if (va[i] != vb[i]) return va[i].compareTo(vb[i])
            }
            0
        }
    }
}

private fun buildDeck(): List<PlayingCard> {
    val suits = listOf("♠" to false, "♥" to true, "♦" to true, "♣" to false)
    val ranks = listOf(
        "2" to 2, "3" to 3, "4" to 4, "5" to 5, "6" to 6, "7" to 7,
        "8" to 8, "9" to 9, "10" to 10, "J" to 11, "Q" to 12, "K" to 13, "A" to 14
    )
    return buildList {
        for ((suit, isRed) in suits) {
            for ((rank, value) in ranks) {
                add(PlayingCard(suit, rank, value, isRed))
            }
        }
    }.shuffled()
}

private fun buildLiveKhiladiDirectory(
    currentUser: User?,
    allUsers: List<User>
): List<TeenPattiSeat> {
    val myMobile = currentUser?.mobileNumber ?: ""
    val myId = currentUser?.id ?: "SG-YOU"

    val realOthers = allUsers
        .filter { it.mobileNumber != myMobile && it.id != myId && it.name.isNotBlank() }
        .distinctBy { it.id }

    val list = mutableListOf<TeenPattiSeat>()
    for (u in realOthers) {
        list.add(
            TeenPattiSeat(
                seatIndex = list.size,
                playerId = u.id,
                name = u.name,
                isHuman = false,
                isLiveCloudUser = true,
                lastAction = "LIVE"
            )
        )
    }
    for (f in VERIFIED_TABLE_PLAYERS) {
        if (list.none { it.name.equals(f.name, ignoreCase = true) }) {
            list.add(
                TeenPattiSeat(
                    seatIndex = list.size,
                    playerId = f.id,
                    name = f.name,
                    isHuman = false,
                    isLiveCloudUser = false,
                    lastAction = f.city
                )
            )
        }
    }
    return list
}

private fun buildTableSeats(
    currentUser: User?,
    allUsers: List<User>,
    shuffleSeed: Int,
    pinnedOpponents: List<TeenPattiSeat> = emptyList()
): List<TeenPattiSeat> {
    val myId = currentUser?.id ?: "SG-YOU"
    val myName = currentUser?.name?.takeIf { it.isNotBlank() } ?: "You"
    val directory = buildLiveKhiladiDirectory(currentUser, allUsers)

    val rotatedPool = if (directory.isEmpty()) emptyList() else {
        val shift = (shuffleSeed * 4) % directory.size
        directory.indices.map { i -> directory[(i + shift) % directory.size] }
    }

    val opponents = mutableListOf<TeenPattiSeat>()
    for (pinned in pinnedOpponents) {
        if (opponents.size >= 4) break
        if (opponents.none { it.playerId == pinned.playerId }) {
            opponents.add(pinned.copy(seatIndex = opponents.size, isPacked = false, isWinner = false, isBlind = true, cards = emptyList(), lastAction = "ONLINE"))
        }
    }
    for (cand in rotatedPool) {
        if (opponents.size >= 4) break
        if (opponents.none { it.playerId == cand.playerId || it.name.equals(cand.name, ignoreCase = true) }) {
            opponents.add(cand.copy(seatIndex = opponents.size, isPacked = false, isWinner = false, isBlind = true, cards = emptyList(), lastAction = "ONLINE"))
        }
    }

    val humanSeat = TeenPattiSeat(
        seatIndex = 4,
        playerId = myId,
        name = myName,
        isHuman = true,
        isLiveCloudUser = true,
        lastAction = "READY"
    )
    return opponents + humanSeat
}

@Composable
fun TeenPattiScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToWithdraw: () -> Unit = onNavigateToWallet,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val allUsers by repository.allUsers.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()

    BackHandler { onBack() }

    var tableMode by remember { mutableStateOf("LIVE") } // "LIVE", "PRACTICE", "PRIVATE"
    var privateRoomCode by remember { mutableStateOf("#TP${Random.nextInt(1000, 9999)}") }
    var practiceChips by remember { mutableStateOf(10_000.0) }
    var roundIsPractice by remember { mutableStateOf(false) }

    var tableShuffleSeed by remember { mutableStateOf(0) }
    var tableNumber by remember { mutableStateOf(108) }
    var selectedChip by remember { mutableStateOf(50.0) }
    var currentBlindStake by remember { mutableStateOf(50.0) }
    var raiseMultiplier by remember { mutableStateOf(1) } // 1x normal, 2x double raise
    var potAmount by remember { mutableStateOf(0.0) }
    var humanRoundBet by remember { mutableStateOf(0.0) }
    var isRoundActive by remember { mutableStateOf(false) }
    var isShowDown by remember { mutableStateOf(false) }
    var activeTurnSeat by remember { mutableStateOf(4) } // 0..3 AI Khiladi, 4 = You
    var lastBettingSeat by remember { mutableStateOf(-1) }
    var roundStatusText by remember { mutableStateOf("Boot chunein aur DEAL CARDS dabayein") }
    var sideShowMessage by remember { mutableStateOf<String?>(null) }
    var winnerBannerText by remember { mutableStateOf<String?>(null) }
    var showResultPopup by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showAllKhiladiDialog by remember { mutableStateOf(false) }
    var lastWonAmount by remember { mutableStateOf(0.0) }
    var rigHouseSeat by remember { mutableStateOf(-1) }
    var pinnedOpponents by remember { mutableStateOf<List<TeenPattiSeat>>(emptyList()) }

    val allLiveKhiladiDirectory = remember(currentUser, allUsers) {
        buildLiveKhiladiDirectory(currentUser, allUsers)
    }

    var seats by remember {
        mutableStateOf(buildTableSeats(currentUser, allUsers, tableShuffleSeed, pinnedOpponents))
    }

    // Keep player names synced from cloud when idle between rounds
    LaunchedEffect(allUsers, currentUser?.name, currentUser?.id, tableShuffleSeed, pinnedOpponents) {
        if (!isRoundActive && !isShowDown) {
            seats = buildTableSeats(currentUser, allUsers, tableShuffleSeed, pinnedOpponents)
        }
    }

    fun nextActiveSeatIndex(currentSeat: Int, seatList: List<TeenPattiSeat>): Int {
        for (offset in 1..seatList.size) {
            val candidate = (currentSeat + offset) % seatList.size
            if (!seatList[candidate].isPacked) return candidate
        }
        return currentSeat
    }

    fun prevActiveSeatIndex(currentSeat: Int, seatList: List<TeenPattiSeat>): Int {
        for (offset in 1..seatList.size) {
            val candidate = (currentSeat - offset + seatList.size) % seatList.size
            if (!seatList[candidate].isPacked) return candidate
        }
        return currentSeat
    }

    fun finishRoundWithShow(seatList: List<TeenPattiSeat>, reasonPrefix: String = "SHOWDOWN") {
        val activeSeats = seatList.filter { !it.isPacked }
        if (activeSeats.isEmpty()) return

        var winningSeat = activeSeats.first()
        for (candidate in activeSeats.drop(1)) {
            if (compareTeenPattiHands(candidate.cards, winningSeat.cards) > 0) {
                winningSeat = candidate
            }
        }

        val updated = seatList.map { s ->
            if (s.seatIndex == winningSeat.seatIndex) {
                s.copy(isWinner = true, isBlind = false, lastAction = "🏆 WINNER")
            } else if (!s.isPacked) {
                s.copy(isBlind = false)
            } else s
        }
        seats = updated
        isRoundActive = false
        isShowDown = true

        val winningHand = evaluateTeenPattiHand(winningSeat.cards).title
        if (winningSeat.isHuman) {
            val winAmount = potAmount
            lastWonAmount = winAmount
            if (roundIsPractice) {
                practiceChips += winAmount
                winnerBannerText = "🎉 [PRACTICE] AAP JEET GAYE ${winAmount.toInt()} Chips! ($winningHand)"
                roundStatusText = "$reasonPrefix (Practice): Aapka $winningHand jeeta!"
            } else {
                winnerBannerText = "🎉 AAP JEET GAYE ₹${String.format("%.2f", winAmount)}! ($winningHand)"
                roundStatusText = "$reasonPrefix: Aapka $winningHand sabse bada nikla!"
                repository.recordWin(winAmount, "Teen Patti Live Win ($winningHand vs Table #$tableNumber)")
            }
        } else {
            lastWonAmount = 0.0
            winnerBannerText = "🏆 ${winningSeat.name} JEETA (₹${potAmount.toInt()})"
            roundStatusText = "$reasonPrefix: ${winningSeat.name} ka $winningHand jeeta."
            if (!roundIsPractice) {
                repository.recordLoss(humanRoundBet, "Teen Patti Lost vs ${winningSeat.name}")
            }
        }
        showResultPopup = true
    }

    fun startNewRound() {
        val user = currentUser ?: return
        val usePractice = tableMode == "PRACTICE"
        if (usePractice) {
            if (practiceChips < selectedChip) {
                practiceChips = 10_000.0
            }
            practiceChips -= selectedChip
            roundIsPractice = true
        } else {
            if (user.wallet.totalBalance < selectedChip) {
                Toast.makeText(context, "Insufficient balance! Please Deposit to play.", Toast.LENGTH_LONG).show()
                onNavigateToWallet()
                return
            }

            val roomTag = if (tableMode == "PRIVATE") "Private Room $privateRoomCode" else "Table #$tableNumber"
            val deducted = repository.deductBetAmount(selectedChip, "Teen Patti Boot ($roomTag)")
            if (!deducted) {
                Toast.makeText(context, "Could not place Boot bet!", Toast.LENGTH_SHORT).show()
                return
            }
            roundIsPractice = false
        }

        tableShuffleSeed += 1
        pinnedOpponents = emptyList()
        val baseSeats = buildTableSeats(user, allUsers, tableShuffleSeed)
        val deck = buildDeck()
        val rigMode = adminConfig.teenPattiMode

        val dealtCardsBySeat = MutableList(5) { idx -> deck.drop(idx * 3).take(3) }
        var forcedHouseIdx = -1

        if (rigMode == TeenPattiRigMode.PLAYER_WIN) {
            dealtCardsBySeat[4] = listOf(
                PlayingCard("♠", "A", 14, false),
                PlayingCard("♥", "A", 14, true),
                PlayingCard("♦", "A", 14, true)
            )
            dealtCardsBySeat[0] = listOf(
                PlayingCard("♣", "K", 13, false),
                PlayingCard("♦", "9", 9, true),
                PlayingCard("♠", "4", 4, false)
            )
        } else if (rigMode == TeenPattiRigMode.HOUSE_WIN) {
            forcedHouseIdx = Random.nextInt(0, 4)
            dealtCardsBySeat[4] = listOf(
                PlayingCard("♣", "J", 11, false),
                PlayingCard("♥", "8", 8, true),
                PlayingCard("♦", "4", 4, true)
            )
            dealtCardsBySeat[forcedHouseIdx] = listOf(
                PlayingCard("♠", "K", 13, false),
                PlayingCard("♥", "K", 13, true),
                PlayingCard("♦", "K", 13, true)
            )
        }

        rigHouseSeat = forcedHouseIdx
        seats = baseSeats.mapIndexed { idx, s ->
            s.copy(
                cards = dealtCardsBySeat[idx],
                isBlind = true,
                isPacked = false,
                isWinner = false,
                lastAction = "BOOT ₹${selectedChip.toInt()}",
                totalBet = selectedChip
            )
        }

        potAmount = selectedChip * 5
        currentBlindStake = selectedChip
        raiseMultiplier = 1
        humanRoundBet = selectedChip
        isRoundActive = true
        isShowDown = false
        winnerBannerText = null
        sideShowMessage = null
        lastBettingSeat = -1
        activeTurnSeat = 4 // Player gets first action right after cards are dealt
        roundStatusText = "Cards Dealt! Aapki baari hai — Blind khelein ya See karein."
    }

    // Automated Realistic Opponent Turn Loop when activeTurnSeat is 0..3
    LaunchedEffect(isRoundActive, activeTurnSeat) {
        if (!isRoundActive || activeTurnSeat == 4) return@LaunchedEffect

        val actingSeat = seats.getOrNull(activeTurnSeat) ?: return@LaunchedEffect
        if (actingSeat.isPacked) {
            activeTurnSeat = nextActiveSeatIndex(activeTurnSeat, seats)
            return@LaunchedEffect
        }

        roundStatusText = "⏳ ${actingSeat.name} soch raha hai..."
        delay(650)
        if (!isRoundActive) return@LaunchedEffect

        val activeList = seats.filter { !it.isPacked }
        if (activeList.size <= 1) {
            finishRoundWithShow(seats, "LAST PLAYER WIN")
            return@LaunchedEffect
        }

        val hand = evaluateTeenPattiHand(actingSeat.cards)
        val isHouseProtected = actingSeat.seatIndex == rigHouseSeat && adminConfig.teenPattiMode == TeenPattiRigMode.HOUSE_WIN
        val roll = Random.nextInt(100)

        // Realistic Teen Patti decision by opponent
        val shouldPack = !isHouseProtected &&
            activeList.size > 2 &&
            ((hand == HandType.HIGH_CARD && !actingSeat.isBlind && roll < 65) ||
                (hand == HandType.HIGH_CARD && actingSeat.isBlind && actingSeat.totalBet >= currentBlindStake * 2 && roll < 45))

        var nextSeats = seats
        if (shouldPack) {
            nextSeats = seats.map {
                if (it.seatIndex == actingSeat.seatIndex) it.copy(isPacked = true, lastAction = "PACK ❌") else it
            }
            seats = nextSeats
            roundStatusText = "❌ ${actingSeat.name} ne PACK kiya."
        } else {
            val seesCardsNow = actingSeat.isBlind && (roll < 45 || isHouseProtected)
            val nowBlind = if (seesCardsNow) false else actingSeat.isBlind
            val stakePaid = if (nowBlind) currentBlindStake else currentBlindStake * 2
            val didRaise = !nowBlind && hand.score >= HandType.SEQUENCE.score && roll < 25 && currentBlindStake < selectedChip * 4
            val finalStake = if (didRaise) stakePaid * 2 else stakePaid
            if (didRaise) currentBlindStake *= 2

            potAmount += finalStake
            lastBettingSeat = actingSeat.seatIndex
            val actionTag = when {
                didRaise -> "CHAAL 2X ₹${finalStake.toInt()}"
                nowBlind -> "BLIND ₹${finalStake.toInt()}"
                else -> "CHAAL ₹${finalStake.toInt()}"
            }
            nextSeats = seats.map {
                if (it.seatIndex == actingSeat.seatIndex) {
                    it.copy(
                        isBlind = nowBlind,
                        lastAction = actionTag,
                        totalBet = it.totalBet + finalStake
                    )
                } else it
            }
            seats = nextSeats
            roundStatusText = "💰 ${actingSeat.name} ne $actionTag chala."
        }

        val remaining = nextSeats.filter { !it.isPacked }
        if (remaining.size <= 1) {
            delay(350)
            finishRoundWithShow(nextSeats, "ALL OTHERS PACKED")
        } else {
            activeTurnSeat = nextActiveSeatIndex(actingSeat.seatIndex, nextSeats)
            if (activeTurnSeat == 4) {
                roundStatusText = "🎯 AAPKI BAARI! Blind / See / Chaal / Side Show chunein."
            }
        }
    }

    val humanSeat = seats.find { it.isHuman } ?: seats.last()
    val activeSeats = seats.filter { !it.isPacked }
    val isHumanTurn = isRoundActive && activeTurnSeat == 4 && !humanSeat.isPacked
    val humanHandType = if (humanSeat.cards.size == 3) evaluateTeenPattiHand(humanSeat.cards) else null

    val baseStakeForHuman = if (humanSeat.isBlind) currentBlindStake else currentBlindStake * 2
    val selectedStakeToPay = baseStakeForHuman * raiseMultiplier

    val prevSeatIdx = prevActiveSeatIndex(4, seats)
    val prevOpponentSeat = seats.getOrNull(prevSeatIdx)
    val canSideShow = isHumanTurn &&
        !humanSeat.isBlind &&
        activeSeats.size > 2 &&
        prevOpponentSeat != null &&
        !prevOpponentSeat.isHuman &&
        !prevOpponentSeat.isPacked &&
        !prevOpponentSeat.isBlind

    val canShow = isHumanTurn && activeSeats.size == 2

    fun performHumanChaal() {
        val user = currentUser ?: return
        if (!isHumanTurn) return
        if (roundIsPractice) {
            if (practiceChips < selectedStakeToPay) {
                Toast.makeText(context, "Practice chips low — tap Refill or Pack!", Toast.LENGTH_SHORT).show()
                return
            }
            practiceChips -= selectedStakeToPay
        } else {
            if (user.wallet.totalBalance < selectedStakeToPay) {
                Toast.makeText(context, "Insufficient balance! Please Deposit first.", Toast.LENGTH_SHORT).show()
                onNavigateToWallet()
                return
            }

            val label = if (humanSeat.isBlind) "Teen Patti Blind" else "Teen Patti Chaal"
            if (!repository.deductBetAmount(selectedStakeToPay, label)) return
        }

        if (raiseMultiplier == 2) currentBlindStake *= 2
        raiseMultiplier = 1
        humanRoundBet += selectedStakeToPay
        potAmount += selectedStakeToPay
        lastBettingSeat = 4

        val tag = if (humanSeat.isBlind) "BLIND ₹${selectedStakeToPay.toInt()}" else "CHAAL ₹${selectedStakeToPay.toInt()}"
        seats = seats.map {
            if (it.isHuman) it.copy(lastAction = tag, totalBet = it.totalBet + selectedStakeToPay) else it
        }
        roundStatusText = "✅ Aapne $tag chala!"
        activeTurnSeat = nextActiveSeatIndex(4, seats)
    }

    fun performSideShow() {
        val user = currentUser ?: return
        val target = prevOpponentSeat ?: return
        if (!canSideShow) return

        if (roundIsPractice) {
            if (practiceChips < baseStakeForHuman) {
                Toast.makeText(context, "Not enough Practice Chips!", Toast.LENGTH_SHORT).show()
                return
            }
            practiceChips -= baseStakeForHuman
        } else {
            if (user.wallet.totalBalance < baseStakeForHuman) {
                Toast.makeText(context, "Insufficient balance for Side Show!", Toast.LENGTH_SHORT).show()
                onNavigateToWallet()
                return
            }
            if (!repository.deductBetAmount(baseStakeForHuman, "Teen Patti Side Show vs ${target.name}")) return
        }

        humanRoundBet += baseStakeForHuman
        potAmount += baseStakeForHuman

        val cmp = compareTeenPattiHands(humanSeat.cards, target.cards)
        val yourHandName = evaluateTeenPattiHand(humanSeat.cards).title
        val oppHandName = evaluateTeenPattiHand(target.cards).title

        if (cmp >= 0) {
            // Human wins Side Show -> opponent packs!
            val nextSeats = seats.map {
                when {
                    it.seatIndex == target.seatIndex -> it.copy(isPacked = true, isBlind = false, lastAction = "PACK (SS)")
                    it.isHuman -> it.copy(lastAction = "SIDE SHOW WON")
                    else -> it
                }
            }
            seats = nextSeats
            sideShowMessage = "🤝 Side Show vs ${target.name}: Aapka $yourHandName jeeta ($oppHandName se bada)! ${target.name} Pack hua."
            val remaining = nextSeats.filter { !it.isPacked }
            if (remaining.size <= 1) {
                finishRoundWithShow(nextSeats, "SIDE SHOW WIN")
            } else {
                activeTurnSeat = nextActiveSeatIndex(4, nextSeats)
            }
        } else {
            // Opponent wins Side Show -> human packs!
            val nextSeats = seats.map {
                when {
                    it.isHuman -> it.copy(isPacked = true, lastAction = "PACK (SS)")
                    it.seatIndex == target.seatIndex -> it.copy(isBlind = false, lastAction = "SS WON 🏆")
                    else -> it
                }
            }
            seats = nextSeats
            isRoundActive = false
            isShowDown = true
            lastWonAmount = 0.0
            sideShowMessage = "🤝 Side Show vs ${target.name}: ${target.name} ka $oppHandName bada tha ($yourHandName se). Aap Pack hue."
            winnerBannerText = "❌ SIDE SHOW HAARE — ${target.name} JEETA"
            if (!roundIsPractice) {
                repository.recordLoss(humanRoundBet, "Teen Patti Side Show Lost vs ${target.name}")
            }
            showResultPopup = true
        }
    }

    fun performFinalShow() {
        val user = currentUser ?: return
        if (!canShow) return
        if (roundIsPractice) {
            if (practiceChips < baseStakeForHuman) {
                Toast.makeText(context, "Not enough Practice Chips!", Toast.LENGTH_SHORT).show()
                return
            }
            practiceChips -= baseStakeForHuman
        } else {
            if (user.wallet.totalBalance < baseStakeForHuman) {
                Toast.makeText(context, "Insufficient balance for Show!", Toast.LENGTH_SHORT).show()
                onNavigateToWallet()
                return
            }
            if (!repository.deductBetAmount(baseStakeForHuman, "Teen Patti Show")) return
        }
        humanRoundBet += baseStakeForHuman
        potAmount += baseStakeForHuman
        seats = seats.map { if (it.isHuman) it.copy(lastAction = "SHOW ₹${baseStakeForHuman.toInt()}") else it }
        finishRoundWithShow(seats, "FINAL SHOW")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Clean Single-Line Header inside Teen Patti (no wrapping/overflow)
        Surface(color = Color(0xFF111722), shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "TEEN PATTI ROYAL",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                fontSize = 14.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "TABLE #$tableNumber",
                                color = NeonGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${activeSeats.size}/5 Khiladi Active • Classic Indian 3-Card",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Rules Guide Button
                IconButton(
                    onClick = { showRulesDialog = true },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(DarkCardSurface)
                        .border(1.dp, GoldPrimary.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(Icons.Default.Info, contentDescription = "Teen Patti Rules", tint = GoldLight, modifier = Modifier.size(16.dp))
                }

                // Change Table Button (idle only)
                if (!isRoundActive) {
                    IconButton(
                        onClick = {
                            tableShuffleSeed += 1
                            pinnedOpponents = emptyList()
                            tableNumber = 101 + Random.nextInt(10, 99)
                            isShowDown = false
                            winnerBannerText = null
                            sideShowMessage = null
                            seats = buildTableSeats(currentUser, allUsers, tableShuffleSeed)
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(DarkCardSurface)
                            .border(1.dp, NeonGreen.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Switch Table", tint = NeonGreen, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Table Mode & Private Room Switcher (Live Table / Practice Table / Private #TPxxxx)
        Surface(
            color = Color(0xFF0A101B),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "LIVE" to "Live Table",
                    "PRACTICE" to "Practice (${practiceChips.toInt()})",
                    "PRIVATE" to "Private $privateRoomCode"
                ).forEach { (modeKey, label) ->
                    val selected = tableMode == modeKey
                    Surface(
                        color = if (selected) GoldPrimary.copy(alpha = 0.2f) else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clickable(enabled = !isRoundActive) {
                                tableMode = modeKey
                                if (modeKey == "PRIVATE") {
                                    privateRoomCode = "#TP${Random.nextInt(1000, 9999)}"
                                    Toast.makeText(context, "Private Room $privateRoomCode ready to share!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .testTag("tp_mode_${modeKey.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = label,
                                color = if (selected) GoldPrimary else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Live Khiladi Name Strip ("किसके साथ खेल रहे हैं + 32+ Online Players")
        Surface(
            color = Color(0xFF0E1624),
            modifier = Modifier.fillMaxWidth()
        ) {
            val currentTableOpponents = seats.filter { !it.isHuman }
            val extraPoolPlayers = allLiveKhiladiDirectory.filter { cand ->
                currentTableOpponents.none { it.playerId == cand.playerId }
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                        modifier = Modifier.clickable { showAllKhiladiDialog = true }
                    ) {
                        Text(
                            text = "👥 ${allLiveKhiladiDirectory.size} Live Khiladi ▾",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                items(currentTableOpponents) { opp ->
                    val statusColor = when {
                        opp.isWinner -> GoldPrimary
                        opp.isPacked -> TextSecondary
                        activeTurnSeat == opp.seatIndex && isRoundActive -> NeonGreen
                        else -> Color(0xFF60A5FA)
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (opp.isPacked) Color.Gray else NeonGreen)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "★ ${opp.name} (${opp.playerId})",
                                color = if (opp.isPacked) TextSecondary else TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                items(extraPoolPlayers) { cand ->
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.clickable {
                            if (!isRoundActive) {
                                pinnedOpponents = (listOf(cand) + currentTableOpponents).distinctBy { it.playerId }.take(4)
                                isShowDown = false
                                winnerBannerText = null
                                sideShowMessage = null
                                Toast.makeText(context, "✅ ${cand.name} (${cand.playerId}) टेबल पर जुड़ गए!", Toast.LENGTH_SHORT).show()
                            } else {
                                showAllKhiladiDialog = true
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(NeonGreen)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${cand.name} (${cand.playerId})",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 4K Royal Emerald Velvet Casino Table (5-Player Layout)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(
                    BorderStroke(3.dp, LuxuryBrushes.goldBezelHorizontal),
                    RoundedCornerShape(26.dp)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LuxuryBrushes.emeraldFeltGradient)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: 2 Opponents (Seat 0 & Seat 1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OpponentSeatCard(
                        seat = seats[0],
                        isTurn = isRoundActive && activeTurnSeat == 0,
                        revealCards = isShowDown && !seats[0].isPacked,
                        modifier = Modifier.weight(1f)
                    )
                    OpponentSeatCard(
                        seat = seats[1],
                        isTurn = isRoundActive && activeTurnSeat == 1,
                        revealCards = isShowDown && !seats[1].isPacked,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Middle Row: Left Opponent (Seat 2) + Center Pot + Right Opponent (Seat 3)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OpponentSeatCard(
                        seat = seats[2],
                        isTurn = isRoundActive && activeTurnSeat == 2,
                        revealCards = isShowDown && !seats[2].isPacked,
                        modifier = Modifier.weight(0.95f)
                    )

                    // Center Pot Box
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.5.dp, GoldPrimary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "POT AMOUNT",
                            color = GoldPrimary.copy(alpha = 0.8f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "₹${String.format("%.0f", potAmount)}",
                            color = TextGold,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        if (isRoundActive) {
                            Text(
                                text = "Blind: ₹${currentBlindStake.toInt()} | Seen: ₹${(currentBlindStake * 2).toInt()}",
                                color = GoldLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = winnerBannerText ?: roundStatusText,
                            color = when {
                                winnerBannerText?.contains("AAP JEET") == true -> NeonGreen
                                winnerBannerText != null -> NeonRed
                                isHumanTurn -> GoldPrimary
                                else -> Color.White
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OpponentSeatCard(
                        seat = seats[3],
                        isTurn = isRoundActive && activeTurnSeat == 3,
                        revealCards = isShowDown && !seats[3].isPacked,
                        modifier = Modifier.weight(0.95f)
                    )
                }

                // Side Show Feed Banner if any
                if (sideShowMessage != null) {
                    Surface(
                        color = Color(0xFF1F2937).copy(alpha = 0.92f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary)
                    ) {
                        Text(
                            text = sideShowMessage ?: "",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Bottom Center: YOUR SEAT (Real User Name + Cards + Seen/Blind Badge)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isHumanTurn) GoldPrimary.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.35f)
                        )
                        .border(
                            width = if (isHumanTurn) 1.5.dp else 1.dp,
                            color = when {
                                humanSeat.isWinner -> NeonGreen
                                isHumanTurn -> GoldPrimary
                                else -> GoldPrimary.copy(alpha = 0.3f)
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "👤 ${humanSeat.name} (${humanSeat.playerId})",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                        if ((!humanSeat.isBlind || isShowDown) && humanHandType != null && humanSeat.cards.isNotEmpty()) {
                            Surface(
                                color = Color(0xFF1B2C1F),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, NeonGreen)
                            ) {
                                Text(
                                    text = humanHandType.hindiTitle,
                                    color = NeonGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isRoundActive) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Color.Gray)
                            ) {
                                Text(
                                    text = if (humanSeat.isPacked) "❌ PACKED" else "🕶️ BLIND PLAYER",
                                    color = if (humanSeat.isPacked) NeonRed else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(enabled = isRoundActive && humanSeat.isBlind && !humanSeat.isPacked) {
                            seats = seats.map { if (it.isHuman) it.copy(isBlind = false, lastAction = "SEEN 👁️") else it }
                        }
                    ) {
                        if (humanSeat.cards.isEmpty()) {
                            repeat(3) { LuxuryCardBack(compact = true) }
                        } else {
                            humanSeat.cards.forEach { card ->
                                if (!humanSeat.isBlind || isShowDown) {
                                    LuxuryCardItem(card = card, compact = true)
                                } else {
                                    LuxuryCardBack(compact = true)
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        // Bottom Controls & Original Teen Patti Action Buttons
        Surface(color = Color(0xFF111722), shadowElevation = 10.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (!isRoundActive) {
                    Text(
                        text = "BOOT AMOUNT CHUNEIN (सभी 5 खिलाड़ी डालेंगे)",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CasinoChipSelectorRow(
                        chips = remember { LUXURY_CHIPS.map { it.value } },
                        selectedChip = selectedChip,
                        onSelectChip = { selectedChip = it }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { startNewRound() },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("teen_patti_deal_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DEAL CARDS (BOOT: ₹${selectedChip.toInt()} • POT: ₹${(selectedChip * 5).toInt()})",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                } else {
                    // Turn Info + Stake Multiplier Row (- / + Chaal Raise)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHumanTurn) "🎯 AAPKI BAARI — Action chunein" else "⏳ ${seats.getOrNull(activeTurnSeat)?.name ?: "Khiladi"} ki baari...",
                            color = if (isHumanTurn) GoldPrimary else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Authentic Teen Patti Stake Stepper (- / + for 1x or 2x Raise)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { raiseMultiplier = 1 },
                                enabled = isHumanTurn && raiseMultiplier > 1,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("- 1X", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "₹${selectedStakeToPay.toInt()}",
                                    color = TextGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { raiseMultiplier = 2 },
                                enabled = isHumanTurn && raiseMultiplier == 1,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("+ 2X", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Action Row: PACK | SEE | BLIND/CHAAL | SIDE SHOW | SHOW
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // PACK
                        OutlinedButton(
                            onClick = {
                                if (!isHumanTurn) return@OutlinedButton
                                val nextSeats = seats.map {
                                    if (it.isHuman) it.copy(isPacked = true, lastAction = "PACK ❌") else it
                                }
                                seats = nextSeats
                                isRoundActive = false
                                isShowDown = true
                                lastWonAmount = 0.0
                                winnerBannerText = "YOU PACKED (FOLDED)"
                                roundStatusText = "Aapne Pack kiya. Round khatam."
                                if (!roundIsPractice) {
                                    repository.recordLoss(humanRoundBet, "Teen Patti Packed")
                                }
                            },
                            enabled = isHumanTurn,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonRed),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Text("PACK", fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                        }

                        // SEE CARDS (when Blind)
                        if (humanSeat.isBlind) {
                            Button(
                                onClick = {
                                    seats = seats.map {
                                        if (it.isHuman) it.copy(isBlind = false, lastAction = "SEEN 👁️") else it
                                    }
                                },
                                enabled = isHumanTurn,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier.weight(0.95f)
                            ) {
                                Text("SEE 👁️", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                            }
                        } else {
                            // SIDE SHOW (when Seen and >2 players & prev opponent Seen)
                            Button(
                                onClick = { performSideShow() },
                                enabled = canSideShow,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF7C3AED),
                                    disabledContainerColor = DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1.05f)
                            ) {
                                Text("SIDE SHOW", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1)
                            }
                        }

                        // BLIND or CHAAL
                        Button(
                            onClick = { performHumanChaal() },
                            enabled = isHumanTurn,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.25f)
                        ) {
                            Text(
                                text = "${if (humanSeat.isBlind) "BLIND" else "CHAAL"} ₹${selectedStakeToPay.toInt()}",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }

                        // SHOW (unlocked when 2 active players remain, per original Teen Patti rules)
                        Button(
                            onClick = { performFinalShow() },
                            enabled = canShow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                disabledContainerColor = DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text(
                                text = "SHOW",
                                color = if (canShow) DarkBackground else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }

                    if (!canShow && isHumanTurn && activeSeats.size > 2) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (canSideShow) {
                                "💡 Side Show available vs ${prevOpponentSeat?.name}! Show unlocks at 2 players."
                            } else {
                                "ℹ️ Classic Rule: Show 2 players bachne par unlock hota hai • Chaal / Side Show khelein."
                            },
                            color = TextSecondary,
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showResultPopup) {
        val winner = seats.find { it.isWinner }
        GameResultPopupDialog(
            gameTitle = "Teen Patti Royal (Table #$tableNumber)",
            betAmount = humanRoundBet,
            wonAmount = lastWonAmount,
            detailText = if (lastWonAmount > 0) {
                "🏆 Winner: ${humanSeat.name} (${humanHandType?.title ?: "Win"})"
            } else {
                "🏆 Winner: ${winner?.name ?: "Opponent"} (${winner?.cards?.let { evaluateTeenPattiHand(it).title } ?: "Won"})"
            },
            onDismiss = { showResultPopup = false }
        )
    }

    if (showAllKhiladiDialog) {
        val currentIds = seats.filter { !it.isHuman }.map { it.playerId }.toSet()
        AlertDialog(
            onDismissRequest = { showAllKhiladiDialog = false },
            containerColor = DarkSurface,
            title = {
                Text(
                    text = "👥 LIVE KHILADI LOBBY (${allLiveKhiladiDirectory.size} Online)",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "किसी भी खिलाड़ी को अपनी टेबल पर बैठाने के लिए टैप करें:",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    allLiveKhiladiDirectory.forEach { player ->
                        val isAtTable = player.playerId in currentIds
                        Surface(
                            color = if (isAtTable) NeonGreen.copy(alpha = 0.14f) else DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isAtTable) NeonGreen else DarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isRoundActive && !isAtTable) {
                                    val existing = seats.filter { !it.isHuman }
                                    pinnedOpponents = (listOf(player) + existing).distinctBy { it.playerId }.take(4)
                                    isShowDown = false
                                    winnerBannerText = null
                                    sideShowMessage = null
                                    Toast.makeText(context, "✅ ${player.name} आपकी टेबल #${tableNumber} पर जुड़ गए!", Toast.LENGTH_SHORT).show()
                                    showAllKhiladiDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(NeonGreen)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "${player.name} (${player.playerId})",
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = if (player.isLiveCloudUser) "Live Cloud Player • Online" else "${player.lastAction} • Online Now",
                                            color = TextSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Surface(
                                    color = if (isAtTable) NeonGreen else GoldPrimary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isAtTable) "AT TABLE" else if (isRoundActive) "PLAYING" else "INVITE +",
                                        color = if (isAtTable) DarkBackground else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllKhiladiDialog = false }) {
                    Text("बंद करें", color = GoldPrimary, fontWeight = FontWeight.Black)
                }
            }
        )
    }

    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = DarkSurface,
            title = {
                Text("🃏 Original Teen Patti Rules & Rank", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Hand Ranking (सबसे बड़ा से छोटा):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("1. 👑 Trail (Trio) — Teen ek jaise patte (A-A-A sabse bada)", color = TextPrimary, fontSize = 11.sp)
                    Text("2. 🌈 Pure Sequence — Ek hi suit ki lagatar 3 card (A-K-Q > A-2-3)", color = TextPrimary, fontSize = 11.sp)
                    Text("3. ⚡ Sequence — Alag suit ki lagatar 3 card", color = TextPrimary, fontSize = 11.sp)
                    Text("4. 🎨 Color (Flush) — Ek hi suit ke 3 card", color = TextPrimary, fontSize = 11.sp)
                    Text("5. 👥 Pair — Do ek jaise patte", color = TextPrimary, fontSize = 11.sp)
                    Text("6. 🃏 High Card — Sabse bada patta", color = TextPrimary, fontSize = 11.sp)
                    HorizontalDivider(color = DarkBorder, modifier = Modifier.padding(vertical = 4.dp))
                    Text("Original Game Options:", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("• BLIND: Bina patte dekhe 1x Chaal khelein.", color = TextSecondary, fontSize = 11.sp)
                    Text("• SEE & CHAAL: Patte dekhne ke baad 2x Chaal lagti hai (+ 2X se raise karein).", color = TextSecondary, fontSize = 11.sp)
                    Text("• SIDE SHOW: Seen khiladi pichle Seen khiladi se patte compare kar sakta hai (chhota hand Pack).", color = TextSecondary, fontSize = 11.sp)
                    Text("• SHOW: Jab table par 2 khiladi bachein tab final Show karke Pot jeetein.", color = TextSecondary, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = { showRulesDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("SAMJHA ✅", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        )
    }
}

@Composable
private fun OpponentSeatCard(
    seat: TeenPattiSeat,
    isTurn: Boolean,
    revealCards: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        seat.isWinner -> GoldPrimary
        isTurn -> NeonGreen
        seat.isPacked -> Color.Gray.copy(alpha = 0.4f)
        else -> GoldPrimary.copy(alpha = 0.4f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    seat.isWinner -> GoldPrimary.copy(alpha = 0.2f)
                    seat.isPacked -> Color.Black.copy(alpha = 0.3f)
                    else -> Color.Black.copy(alpha = 0.55f)
                }
            )
            .border(if (isTurn || seat.isWinner) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (seat.isLiveCloudUser) NeonGreen.copy(alpha = 0.25f) else GoldPrimary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = seat.name.firstOrNull()?.uppercase() ?: "K",
                    color = if (seat.isLiveCloudUser) NeonGreen else GoldLight,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = seat.name,
                color = if (seat.isPacked) TextSecondary else TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = seat.playerId,
            color = TextSecondary,
            fontSize = 8.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (seat.cards.isEmpty()) {
                repeat(3) { MiniCardBack() }
            } else {
                seat.cards.forEach { card ->
                    if (revealCards && !seat.isPacked) {
                        MiniCardFace(card)
                    } else {
                        MiniCardBack(dimmed = seat.isPacked)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))
        Surface(
            color = when {
                seat.isWinner -> GoldPrimary
                seat.isPacked -> NeonRed.copy(alpha = 0.2f)
                isTurn -> NeonGreen.copy(alpha = 0.2f)
                else -> Color.White.copy(alpha = 0.08f)
            },
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = seat.lastAction,
                color = when {
                    seat.isWinner -> DarkBackground
                    seat.isPacked -> NeonRed
                    isTurn -> NeonGreen
                    else -> GoldLight
                },
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun MiniCardFace(card: PlayingCard) {
    Surface(
        color = Color(0xFFFFFDF8),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .width(24.dp)
            .height(34.dp)
            .border(1.dp, GoldPrimary, RoundedCornerShape(4.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = card.rank,
                color = if (card.isRed) Color(0xFFC62828) else Color(0xFF1A1A1A),
                fontWeight = FontWeight.Black,
                fontSize = 8.sp,
                lineHeight = 9.sp
            )
            Text(
                text = card.suit,
                color = if (card.isRed) Color(0xFFC62828) else Color(0xFF1A1A1A),
                fontSize = 10.sp,
                lineHeight = 11.sp
            )
        }
    }
}

@Composable
private fun MiniCardBack(dimmed: Boolean = false) {
    Surface(
        color = if (dimmed) Color(0xFF2D2D35) else Color(0xFF7A0E1A),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .width(24.dp)
            .height(34.dp)
            .border(1.dp, if (dimmed) Color.Gray else Color(0xFFFFD700), RoundedCornerShape(4.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(if (dimmed) "✕" else "👑", fontSize = 9.sp, color = if (dimmed) Color.Gray else Color(0xFFFFD700))
        }
    }
}

// 4K Luxury Gold-Edged Playing Card Graphic
@Composable
fun LuxuryCardItem(card: PlayingCard, compact: Boolean = false) {
    Surface(
        color = Color(0xFFFFFBF2),
        shape = RoundedCornerShape(9.dp),
        shadowElevation = 8.dp,
        modifier = Modifier
            .width(if (compact) 48.dp else 58.dp)
            .height(if (compact) 70.dp else 86.dp)
            .border(1.8.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(9.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFFFDF6E7), Color(0xFFF3E7CE))
                    )
                )
                .padding(if (compact) 3.dp else 4.dp)
                .border(0.6.dp, ChampagneGold.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(if (compact) 2.dp else 3.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = card.rank,
                    color = if (card.isRed) Color(0xFFB71C1C) else Color(0xFF111827),
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 11.sp else 13.sp,
                    lineHeight = if (compact) 12.sp else 14.sp
                )
                Text(
                    text = card.suit,
                    color = if (card.isRed) Color(0xFFB71C1C) else Color(0xFF111827),
                    fontSize = if (compact) 19.sp else 23.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = card.rank,
                    color = if (card.isRed) Color(0xFFB71C1C) else Color(0xFF111827),
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 10.sp else 11.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// 4K Luxury Card Back with Royal 51CLUB Gold Foil Filigree
@Composable
fun LuxuryCardBack(compact: Boolean = false) {
    Surface(
        color = Color(0xFF3E0614),
        shape = RoundedCornerShape(9.dp),
        shadowElevation = 8.dp,
        modifier = Modifier
            .width(if (compact) 48.dp else 58.dp)
            .height(if (compact) 70.dp else 86.dp)
            .border(1.8.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(9.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF6B0D24), Color(0xFF3B0613), Color(0xFF1B0309))
                    )
                )
                .padding(3.5.dp)
                .border(1.dp, GoldCream.copy(alpha = 0.65f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("♛", color = GoldCream, fontSize = if (compact) 14.sp else 17.sp)
                Text(
                    text = "51CLUB",
                    color = GoldPrimary,
                    fontSize = if (compact) 6.5.sp else 7.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

// Compatibility aliases for other casino games (e.g. Dragon Tiger)
@Composable
fun PlayingCardItem(card: PlayingCard) = LuxuryCardItem(card = card)

@Composable
fun CardBackPlaceholder() = LuxuryCardBack()
