package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.data.GameRepository
import com.example.model.DragonTigerChoice
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.random.Random

data class DTResult(val winner: DragonTigerChoice, val dragonCard: PlayingCard, val tigerCard: PlayingCard)

@Composable
fun DragonTigerScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()

    var selectedChip by remember { mutableStateOf(50.0) }
    val chipOptions = listOf(10.0, 50.0, 100.0, 250.0, 500.0, 1000.0)

    var userBets by remember { mutableStateOf(mapOf<DragonTigerChoice, Double>()) }
    var countdownSeconds by remember { mutableStateOf(10) }
    var isDealing by remember { mutableStateOf(false) }

    var lastDragonCard by remember { mutableStateOf<PlayingCard?>(null) }
    var lastTigerCard by remember { mutableStateOf<PlayingCard?>(null) }
    var lastWinner by remember { mutableStateOf<DragonTigerChoice?>(null) }
    var roundStatusText by remember { mutableStateOf("Place bets on Dragon, Tiger or Tie!") }
    var showResultPopup by remember { mutableStateOf(false) }
    var popupBetAmount by remember { mutableStateOf(0.0) }
    var popupWonAmount by remember { mutableStateOf(0.0) }
    var popupDetail by remember { mutableStateOf("") }

    var history by remember {
        mutableStateOf(
            listOf(
                DragonTigerChoice.DRAGON,
                DragonTigerChoice.TIGER,
                DragonTigerChoice.DRAGON,
                DragonTigerChoice.DRAGON,
                DragonTigerChoice.TIE,
                DragonTigerChoice.TIGER
            )
        )
    }

    // Auto round loop
    LaunchedEffect(Unit) {
        while (true) {
            countdownSeconds = 10
            isDealing = false
            roundStatusText = "Place your bets! Dealing soon."
            while (countdownSeconds > 0) {
                delay(1000)
                countdownSeconds--
            }

            isDealing = true
            roundStatusText = "Dealing Cards..."
            delay(1500)

            val override = adminConfig.dragonTigerOverride
            val ranks = listOf(
                "2" to 2, "3" to 3, "4" to 4, "5" to 5, "6" to 6, "7" to 7,
                "8" to 8, "9" to 9, "10" to 10, "J" to 11, "Q" to 12, "K" to 13, "A" to 1
            )

            val dtMode = adminConfig.dragonTigerOutcomeMode.ifBlank {
                if (adminConfig.dragonTigerPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
            }
            val (dCard, tCard, winner) = when {
                override == DragonTigerChoice.DRAGON -> {
                    val d = PlayingCard("♠", "K", 13, false)
                    val t = PlayingCard("♥", "7", 7, true)
                    Triple(d, t, DragonTigerChoice.DRAGON)
                }
                override == DragonTigerChoice.TIGER -> {
                    val d = PlayingCard("♦", "5", 5, true)
                    val t = PlayingCard("♣", "Q", 12, false)
                    Triple(d, t, DragonTigerChoice.TIGER)
                }
                override == DragonTigerChoice.TIE -> {
                    val d = PlayingCard("♠", "9", 9, false)
                    val t = PlayingCard("♥", "9", 9, true)
                    Triple(d, t, DragonTigerChoice.TIE)
                }
                dtMode == "PLAYER_WIN" -> {
                    val userChoice = userBets.entries.maxByOrNull { it.value }?.key ?: DragonTigerChoice.DRAGON
                    when (userChoice) {
                        DragonTigerChoice.TIGER -> {
                            val d = PlayingCard("♦", "5", 5, true)
                            val t = PlayingCard("♣", "K", 13, false)
                            Triple(d, t, DragonTigerChoice.TIGER)
                        }
                        DragonTigerChoice.TIE -> {
                            val d = PlayingCard("♠", "9", 9, false)
                            val t = PlayingCard("♥", "9", 9, true)
                            Triple(d, t, DragonTigerChoice.TIE)
                        }
                        else -> {
                            val d = PlayingCard("♠", "K", 13, false)
                            val t = PlayingCard("♥", "7", 7, true)
                            Triple(d, t, DragonTigerChoice.DRAGON)
                        }
                    }
                }
                dtMode == "HOUSE_WIN" && userBets.isNotEmpty() -> {
                    val userChoice = userBets.entries.maxByOrNull { it.value }?.key ?: DragonTigerChoice.DRAGON
                    if (userChoice == DragonTigerChoice.DRAGON) {
                        val d = PlayingCard("♠", "4", 4, false)
                        val t = PlayingCard("♥", "K", 13, true)
                        Triple(d, t, DragonTigerChoice.TIGER)
                    } else {
                        val d = PlayingCard("♠", "K", 13, false)
                        val t = PlayingCard("♥", "4", 4, true)
                        Triple(d, t, DragonTigerChoice.DRAGON)
                    }
                }
                else -> {
                    val dPick = ranks.random()
                    val tPick = ranks.random()
                    val d = PlayingCard(listOf("♠", "♣").random(), dPick.first, dPick.second, false)
                    val t = PlayingCard(listOf("♥", "♦").random(), tPick.first, tPick.second, true)
                    val win = when {
                        d.value > t.value -> DragonTigerChoice.DRAGON
                        t.value > d.value -> DragonTigerChoice.TIGER
                        else -> DragonTigerChoice.TIE
                    }
                    Triple(d, t, win)
                }
            }

            lastDragonCard = dCard
            lastTigerCard = tCard
            lastWinner = winner
            history = listOf(winner) + history.take(15)

            var totalWin = 0.0
            val dragonBet = userBets[DragonTigerChoice.DRAGON] ?: 0.0
            val tigerBet = userBets[DragonTigerChoice.TIGER] ?: 0.0
            val tieBet = userBets[DragonTigerChoice.TIE] ?: 0.0

            if (winner == DragonTigerChoice.DRAGON && dragonBet > 0) totalWin += dragonBet * 2
            if (winner == DragonTigerChoice.TIGER && tigerBet > 0) totalWin += tigerBet * 2
            if (winner == DragonTigerChoice.TIE && tieBet > 0) totalWin += tieBet * 9

            val totalBet = dragonBet + tigerBet + tieBet
            if (totalWin > 0) {
                repository.recordWin(totalWin, "Dragon vs Tiger (${winner.label}) Win")
                roundStatusText = "WINNER: ${winner.label}! Won ₹${totalWin.toInt()}!"
                popupBetAmount = totalBet
                popupWonAmount = totalWin
                popupDetail = "Winner: ${winner.label}"
                showResultPopup = true
            } else if (totalBet > 0) {
                repository.recordLoss(totalBet, "Dragon vs Tiger Round Loss")
                roundStatusText = "WINNER: ${winner.label}. Better luck next round!"
                popupBetAmount = totalBet
                popupWonAmount = 0.0
                popupDetail = "Winner: ${winner.label}"
                showResultPopup = true
            } else {
                roundStatusText = "Round finished. Winner: ${winner.label}."
            }

            userBets = emptyMap()
            delay(4000)
        }
    }

    fun placeBetOnSpot(spot: DragonTigerChoice) {
        val user = currentUser ?: return
        if (isDealing || countdownSeconds <= 1) return
        if (user.wallet.totalBalance < selectedChip) {
            roundStatusText = "Insufficient balance! Please recharge wallet."
            return
        }

        val deducted = repository.deductBetAmount(selectedChip, "Bet on ${spot.label}")
        if (deducted) {
            userBets = userBets + (spot to (userBets[spot] ?: 0.0) + selectedChip)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        NewGameTopBar(
            title = "DRAGON VS TIGER",
            badge = "4K LIVE",
            subtitle = "Monte Carlo 15-Sec Royal Casino Table",
            accentColor = GoldCream,
            walletBalance = currentUser?.wallet?.totalBalance ?: 0.0,
            backTestTag = "dragon_tiger_back_btn",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.DRAGON_TIGER
        )

        // 4K Emerald-Gold Monte Carlo Casino Table
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(12.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(2.5.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(26.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LuxuryBrushes.emeraldFeltGradient)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Timer & Road Beads Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (countdownSeconds <= 3) Color(0xFF6B0F24) else DarkBackground.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (countdownSeconds <= 3) NeonRed else ChampagneGold
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = if (countdownSeconds <= 3) NeonRed else GoldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDealing) "DEALING" else "00:${countdownSeconds.toString().padStart(2, '0')}",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            history.take(6).forEach { win ->
                                val color = when (win) {
                                    DragonTigerChoice.DRAGON -> NeonRed
                                    DragonTigerChoice.TIGER -> GoldPrimary
                                    DragonTigerChoice.TIE -> EmeraldAccent
                                }
                                val letter = when (win) {
                                    DragonTigerChoice.DRAGON -> "D"
                                    DragonTigerChoice.TIGER -> "T"
                                    DragonTigerChoice.TIE -> "X"
                                }
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(1.dp, GoldCream.copy(alpha = 0.65f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(letter, color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // Center Battle Arena: Dragon vs Tiger
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "DRAGON",
                                fontFamily = PlayfairDisplayFontFamily,
                                color = Color(0xFFFF6B8B),
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (lastDragonCard != null) {
                                PlayingCardItem(card = lastDragonCard!!)
                            } else {
                                CardBackPlaceholder()
                            }
                        }

                        // 24K Brushed Gold VS Medallion
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(LuxuryBrushes.goldButtonGradient)
                                .border(2.dp, GoldCream, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "VS",
                                fontFamily = PlayfairDisplayFontFamily,
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "TIGER",
                                fontFamily = PlayfairDisplayFontFamily,
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (lastTigerCard != null) {
                                PlayingCardItem(card = lastTigerCard!!)
                            } else {
                                CardBackPlaceholder()
                            }
                        }
                    }

                    // Status Capsule
                    Surface(
                        color = DarkBackground.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = roundStatusText,
                            color = if (roundStatusText.contains("WINNER")) NeonGreen else GoldCream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    // 3 Luxury Betting Spots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BettingSpotCard(
                            choice = DragonTigerChoice.DRAGON,
                            title = "DRAGON",
                            sub = "1:1 PAYOUT",
                            accentColor = NeonRed,
                            betAmount = userBets[DragonTigerChoice.DRAGON] ?: 0.0,
                            onClick = { placeBetOnSpot(DragonTigerChoice.DRAGON) },
                            modifier = Modifier.weight(1f)
                        )

                        BettingSpotCard(
                            choice = DragonTigerChoice.TIE,
                            title = "TIE",
                            sub = "1:8 PAYOUT",
                            accentColor = EmeraldAccent,
                            betAmount = userBets[DragonTigerChoice.TIE] ?: 0.0,
                            onClick = { placeBetOnSpot(DragonTigerChoice.TIE) },
                            modifier = Modifier.weight(0.85f)
                        )

                        BettingSpotCard(
                            choice = DragonTigerChoice.TIGER,
                            title = "TIGER",
                            sub = "1:1 PAYOUT",
                            accentColor = GoldPrimary,
                            betAmount = userBets[DragonTigerChoice.TIGER] ?: 0.0,
                            onClick = { placeBetOnSpot(DragonTigerChoice.TIGER) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Bottom Controls: 4K Monte Carlo Chips
        Surface(color = DarkSurface, shadowElevation = 10.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LuxuryBrushes.obsidianSpotlightGradient)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LuxuryBrushes.bottomBarTopHairline)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "SELECT 4K CASINO CHIP (TAP SPOT ABOVE TO BET)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                CasinoChipSelectorRow(
                    chips = chipOptions,
                    selectedChip = selectedChip,
                    enabled = !isDealing,
                    onSelectChip = { selectedChip = it }
                )
            }
        }
    }

    if (showResultPopup) {
        GameResultPopupDialog(
            gameTitle = "Dragon vs Tiger",
            betAmount = popupBetAmount,
            wonAmount = popupWonAmount,
            detailText = popupDetail,
            onDismiss = { showResultPopup = false }
        )
    }
}

@Composable
fun BettingSpotCard(
    choice: DragonTigerChoice,
    title: String,
    sub: String,
    accentColor: Color,
    betAmount: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasBet = betAmount > 0.0
    Box(
        modifier = modifier
            .height(98.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        DarkCardSurface.copy(alpha = 0.94f),
                        DarkBackground.copy(alpha = 0.95f)
                    )
                )
            )
            .border(
                width = if (hasBet) 2.dp else 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        if (hasBet) GoldCream else accentColor.copy(alpha = 0.85f),
                        ChampagneGold.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .testTag("bet_spot_${choice.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                fontFamily = PlayfairDisplayFontFamily,
                color = accentColor,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp
            )
            Text(
                text = sub,
                color = TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
            if (hasBet) {
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuxuryBrushes.goldButtonGradient)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "₹${betAmount.toInt()}",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
