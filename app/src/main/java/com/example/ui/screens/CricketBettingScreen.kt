package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.data.LiveCricketMatch
import com.example.data.LiveSportsApiService
import com.example.model.CricketBallOutcome
import com.example.ui.components.CricketLiveVideoCard
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

private data class CricketDeliveryLogItem(
    val overBall: String,
    val outcome: CricketBallOutcome,
    val betOn: CricketBallOutcome,
    val stake: Double,
    val payout: Double
)

@Composable
fun CricketBettingScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var selectedChip by remember { mutableStateOf(50.0) }
    val chipOptions = listOf(10.0, 50.0, 100.0, 250.0, 500.0, 1000.0)

    var currentBet by remember { mutableStateOf<CricketBallOutcome?>(null) }
    var betAmount by remember { mutableFloatStateOf(0f) }
    var isBowlerRunning by remember { mutableStateOf(false) }
    var lastOutcome by remember { mutableStateOf<CricketBallOutcome?>(null) }
    var lastBallWon by remember { mutableStateOf<Boolean?>(null) }
    var lastBallPayout by remember { mutableDoubleStateOf(0.0) }
    var commentary by remember { mutableStateOf("Bowler at the mark. Place your next ball prediction!") }

    var runs by remember { mutableIntStateOf(168) }
    var wickets by remember { mutableIntStateOf(3) }
    var ballsInOver by remember { mutableIntStateOf(2) }
    var overNumber by remember { mutableIntStateOf(17) }

    // Dashboard session telemetry
    var hasPlacedAnyBet by remember { mutableStateOf(false) }
    var sessionBetsCount by remember { mutableIntStateOf(0) }
    var sessionWinsCount by remember { mutableIntStateOf(0) }
    var sessionTotalStaked by remember { mutableDoubleStateOf(0.0) }
    var sessionTotalWon by remember { mutableDoubleStateOf(0.0) }
    var recentDeliveries by remember { mutableStateOf<List<CricketDeliveryLogItem>>(emptyList()) }

    var liveRealMatches by remember { mutableStateOf<List<LiveCricketMatch>>(emptyList()) }
    LaunchedEffect(Unit) {
        while (true) {
            LiveSportsApiService.fetchLiveCricketMatches().onSuccess { list ->
                liveRealMatches = list.filter { it.isLive || (it.isToday && it.state != "post") }
                    .ifEmpty { list.filter { it.isToday } }
                    .take(5)
            }
            delay(20_000L)
        }
    }

    val ballOptions = listOf(
        CricketBallOutcome.SIX,
        CricketBallOutcome.FOUR,
        CricketBallOutcome.WICKET,
        CricketBallOutcome.SINGLE,
        CricketBallOutcome.DOT
    )

    fun shortLabelFor(outcome: CricketBallOutcome): String = when (outcome) {
        CricketBallOutcome.SIX -> "6 RUNS"
        CricketBallOutcome.FOUR -> "4 RUNS"
        CricketBallOutcome.WICKET -> "WICKET"
        CricketBallOutcome.SINGLE -> "1 RUN"
        CricketBallOutcome.DOT -> "DOT 0"
    }

    fun badgeCodeFor(outcome: CricketBallOutcome): String = when (outcome) {
        CricketBallOutcome.SIX -> "6"
        CricketBallOutcome.FOUR -> "4"
        CricketBallOutcome.WICKET -> "W"
        CricketBallOutcome.SINGLE -> "1"
        CricketBallOutcome.DOT -> "0"
    }

    fun bowlNextBall() {
        val activeBet = currentBet
        if (activeBet == null) {
            commentary = "Please select an outcome prediction first!"
            return
        }
        if (isBowlerRunning) return

        isBowlerRunning = true
        commentary = "⚡ Bowler charges in... releases delivery!"

        coroutineScope.launch {
            delay(1500)

            val override = adminConfig.cricketBallOverride
            val cricketMode = adminConfig.cricketOutcomeMode.ifBlank {
                if (adminConfig.cricketPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
            }
            val outcome: CricketBallOutcome = when {
                override != null -> override
                cricketMode == "PLAYER_WIN" -> activeBet
                cricketMode == "HOUSE_WIN" -> CricketBallOutcome.entries.filter { it != activeBet }.random()
                else -> {
                    // Fair balanced cricket probabilities (no forced DOT bias)
                    val rand = Random.nextDouble(0.0, 100.0)
                    when {
                        rand < 24.0 -> CricketBallOutcome.DOT
                        rand < 56.0 -> CricketBallOutcome.SINGLE
                        rand < 78.0 -> CricketBallOutcome.FOUR
                        rand < 90.0 -> CricketBallOutcome.SIX
                        else -> CricketBallOutcome.WICKET
                    }
                }
            }

            lastOutcome = outcome
            isBowlerRunning = false

            // Update match score
            if (outcome.isWicket) {
                wickets = (wickets + 1).coerceAtMost(10)
            } else {
                runs += outcome.runs
            }
            val currentOverLabel = "$overNumber.${ballsInOver + 1}"
            ballsInOver++
            if (ballsInOver >= 6) {
                ballsInOver = 0
                overNumber++
            }

            // Settlement
            val stakeDouble = betAmount.toDouble()
            if (activeBet == outcome) {
                val winAmt = stakeDouble * outcome.odds
                repository.recordWin(winAmt, "Cricket Bet Victory (${outcome.label})")
                lastBallWon = true
                lastBallPayout = winAmt
                sessionWinsCount += 1
                sessionTotalWon += winAmt
                commentary = "🎉 OUTCOME: ${outcome.label}! You WON ₹${String.format(Locale.US, "%.2f", winAmt)}!"
            } else {
                repository.recordLoss(stakeDouble, "Cricket Ball Bet Loss (${outcome.label})")
                lastBallWon = false
                lastBallPayout = 0.0
                commentary = "Outcome: ${outcome.label}. Predicted ${shortLabelFor(activeBet)} — try next ball!"
            }

            recentDeliveries = (listOf(
                CricketDeliveryLogItem(
                    overBall = currentOverLabel,
                    outcome = outcome,
                    betOn = activeBet,
                    stake = stakeDouble,
                    payout = lastBallPayout
                )
            ) + recentDeliveries).take(10)

            currentBet = null
            betAmount = 0f
        }
    }

    fun selectOutcome(outcome: CricketBallOutcome) {
        val user = currentUser ?: return
        if (isBowlerRunning) return

        if (currentBet != null) {
            // Allow switching active prediction on the already-placed stake without double charging
            currentBet = outcome
            hasPlacedAnyBet = true
            commentary = "Switched bet to ${shortLabelFor(outcome)} (₹${betAmount.toInt()}). Tap BOWL DELIVERY!"
            return
        }

        if (user.wallet.totalBalance < selectedChip) {
            commentary = "Insufficient balance! Please recharge wallet."
            return
        }

        if (!repository.deductBetAmount(selectedChip, "Cricket Bet: ${outcome.label}")) {
            commentary = "Unable to place bet. Check balance."
            return
        }

        currentBet = outcome
        betAmount = selectedChip.toFloat()
        hasPlacedAnyBet = true
        sessionBetsCount += 1
        sessionTotalStaked += selectedChip
        commentary = "✅ Bet ₹${selectedChip.toInt()} placed on ${shortLabelFor(outcome)}! Dashboard updated — tap BOWL DELIVERY."
    }

    Scaffold(
        topBar = {
            Surface(color = DarkSurface, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cricket_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE CRICKET BETTING",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 0.8.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = liveRealMatches.firstOrNull()?.let { "${it.teamA} vs ${it.teamB} • Today Live" } ?: "Today's Live Ball-by-Ball Cricket",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(DarkCardSurface)
                            .border(1.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .clickable { onNavigateToWallet() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Wallet", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "₹${String.format(Locale.US, "%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextGold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Sticky Betting Controls Footer
            Surface(color = DarkSurface, shadowElevation = 10.dp) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (currentBet == null) "TAP TO PLACE BET (ODDS)" else "ACTIVE BET LOCKED • TAP TO SWITCH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (currentBet != null) NeonGreen else TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        )
                        if (currentBet != null) {
                            Text(
                                text = "₹${betAmount.toInt()} on ${shortLabelFor(currentBet!!)}",
                                color = GoldLight,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ballOptions.forEach { outcome ->
                            val isSelected = currentBet == outcome
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) GoldPrimary.copy(alpha = 0.24f) else DarkCardSurface
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) GoldPrimary else DarkBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isBowlerRunning) { selectOutcome(outcome) }
                                    .testTag("cricket_option_${outcome.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = shortLabelFor(outcome),
                                        color = if (outcome.isWicket) NeonRed else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${outcome.odds}x",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(chipOptions) { chip ->
                                val isChipSelected = selectedChip == chip
                                Surface(
                                    shape = CircleShape,
                                    color = if (isChipSelected) GoldPrimary else DarkSurfaceVariant,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clickable(enabled = !isBowlerRunning && currentBet == null) { selectedChip = chip }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "₹${chip.toInt()}",
                                            color = if (isChipSelected) DarkBackground else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { bowlNextBall() },
                            enabled = !isBowlerRunning && currentBet != null,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("cricket_bowl_delivery_btn")
                        ) {
                            Icon(Icons.Default.SportsCricket, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isBowlerRunning) "BOWLING..." else "BOWL DELIVERY",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        },
        containerColor = DarkBackground
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Real-time ESPN Cricket API strip
            if (liveRealMatches.isNotEmpty()) {
                val topReal = liveRealMatches.first()
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ESPN LIVE • ${topReal.leagueName}",
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${topReal.teamA} ${topReal.scoreA}  vs  ${topReal.teamB} ${topReal.scoreB}",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (topReal.isLive) NeonRed.copy(alpha = 0.2f) else GoldPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = topReal.statusLabel,
                                color = if (topReal.isLive) NeonRed else GoldLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Live Cricket Scoreboard Card (Synced to Today's Live Match)
            val topTodayMatch = liveRealMatches.firstOrNull()
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(RoyalBlue, GoldPrimary))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(color = RoyalBlue.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = if (topTodayMatch?.isLive == true) "LIVE" else "TODAY",
                                    color = NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (topTodayMatch != null) "${topTodayMatch.teamA} VS ${topTodayMatch.teamB}" else "TODAY'S T20 MATCH",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (topTodayMatch != null) "${topTodayMatch.teamB}: ${topTodayMatch.scoreB}" else "LIVE BALL-BY-BALL",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = if (topTodayMatch != null) "${topTodayMatch.teamA} • ${topTodayMatch.leagueName}" else "LIVE INNINGS SCORE",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$runs/$wickets",
                                color = GoldLight,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("OVERS", color = TextSecondary, fontSize = 10.sp)
                            Text(
                                text = "$overNumber.$ballsInOver / 20.0",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Req. RR: 6.8", color = NeonGreen, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Live Animated Broadcast Video + Live Sports Channel Switcher
            CricketLiveVideoCard(
                match = liveRealMatches.firstOrNull(),
                isDeliveryActive = isBowlerRunning,
                lastDeliveryEventLabel = lastOutcome?.let { badgeCodeFor(it) }
            )

            // Live Commentary Box
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (lastBallWon == true) NeonGreen else DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = commentary,
                    color = when {
                        lastBallWon == true && currentBet == null -> NeonGreen
                        currentBet != null -> GoldLight
                        else -> GoldCream
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // LIVE CRICKET BETTING DASHBOARD (Shown immediately when placing or playing bets)
            AnimatedVisibility(visible = hasPlacedAnyBet || currentBet != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1726)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.4.dp, LuxuryBrushes.goldBezelHorizontal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cricket_betting_dashboard")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Assessment, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "CRICKET BETTING DASHBOARD",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                            Surface(
                                color = if (currentBet != null) NeonGreen.copy(alpha = 0.2f) else GoldPrimary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (currentBet != null) "BET ACTIVE" else "SETTLED",
                                    color = if (currentBet != null) NeonGreen else GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Active Bet Slip Summary
                        if (currentBet != null) {
                            val active = currentBet!!
                            val potentialWin = betAmount * active.odds
                            Surface(
                                color = Color(0xFF15243B),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Active Prediction: ${shortLabelFor(active)} (${active.odds}x)",
                                            color = GoldCream,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "Stake: ₹${betAmount.toInt()}  •  Potential Win: ₹${String.format(Locale.US, "%.2f", potentialWin)}",
                                            color = NeonGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                    Button(
                                        onClick = { bowlNextBall() },
                                        enabled = !isBowlerRunning,
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Text(
                                            text = if (isBowlerRunning) "..." else "BOWL 🏏",
                                            color = DarkBackground,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        } else if (lastOutcome != null && lastBallWon != null) {
                            Surface(
                                color = if (lastBallWon == true) NeonGreen.copy(alpha = 0.14f) else NeonRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (lastBallWon == true) NeonGreen else NeonRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Last Ball: ${shortLabelFor(lastOutcome!!)}",
                                        color = GoldCream,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = if (lastBallWon == true) "+₹${String.format(Locale.US, "%.2f", lastBallPayout)} WON" else "MISSED",
                                        color = if (lastBallWon == true) NeonGreen else NeonRed,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        // 4-Column Session P&L Telemetry Strip
                        val netPl = sessionTotalWon - sessionTotalStaked
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CricketDashMetric("BETS / WINS", "$sessionBetsCount / $sessionWinsCount", GoldCream, Modifier.weight(1f))
                            CricketDashMetric("STAKED", "₹${sessionTotalStaked.toInt()}", TextPrimary, Modifier.weight(1f))
                            CricketDashMetric("WON", "₹${sessionTotalWon.toInt()}", NeonGreen, Modifier.weight(1f))
                            CricketDashMetric(
                                "NET P&L",
                                "${if (netPl >= 0) "+" else ""}₹${netPl.toInt()}",
                                if (netPl >= 0) NeonGreen else NeonRed,
                                Modifier.weight(1f)
                            )
                        }

                        // Recent Ball-by-Ball Timeline
                        if (recentDeliveries.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "RECENT BALLS TIMELINE",
                                    color = TextSecondary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(recentDeliveries) { item ->
                                        val ballColor = when (item.outcome) {
                                            CricketBallOutcome.SIX -> Color(0xFFE040FB)
                                            CricketBallOutcome.FOUR -> NeonGreen
                                            CricketBallOutcome.WICKET -> NeonRed
                                            CricketBallOutcome.SINGLE -> RoyalBlue
                                            CricketBallOutcome.DOT -> Color(0xFF475569)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(ballColor.copy(alpha = 0.25f))
                                                    .border(1.2.dp, ballColor, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = badgeCodeFor(item.outcome),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = item.overBall,
                                                color = TextSecondary,
                                                fontSize = 8.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.CRICKET_BETTING,
                repository = repository
            )
        }
    }
}

@Composable
private fun CricketDashMetric(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = TextSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
