package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.BigSmallChoice
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.components.WingoResultPopupDialog
import com.example.ui.theme.*

@Composable
fun BigSmallScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val timerSeconds by repository.bigSmallTimerSeconds.collectAsState()
    val periodId by repository.bigSmallPeriod.collectAsState()
    val history by repository.bigSmallHistory.collectAsState()
    val activeBets by repository.myActiveBigSmallBets.collectAsState()

    var selectedChipAmount by remember { mutableStateOf(50.0) }
    var selectedMultiplier by remember { mutableStateOf(1) }
    var showHowToPlay by remember { mutableStateOf(false) }

    val effectiveBetAmount = selectedChipAmount * selectedMultiplier
    val isBettingLocked = timerSeconds <= 5

    val lastSettlement by repository.lastBigSmallSettlement.collectAsState()

    val latestResult = history.firstOrNull()

    // Automatic WinGo 30s Result Popup (Win: Congratulations आपने ₹X जीता / Loss: आपने ₹X हारा)
    var showResultPopup by remember { mutableStateOf(false) }
    var lastShownSettlementTs by remember { mutableLongStateOf(lastSettlement?.timestamp ?: 0L) }
    var activePopupSettlement by remember { mutableStateOf<com.example.model.RoundSettlementSummary?>(null) }

    LaunchedEffect(lastSettlement) {
        val settled = lastSettlement
        if (settled != null && settled.timestamp != lastShownSettlementTs && settled.totalBetAmount > 0.0) {
            lastShownSettlementTs = settled.timestamp
            activePopupSettlement = settled
            showResultPopup = true
        }
    }

    // Pulse animation for timer under 5s
    val infiniteTransition = rememberInfiniteTransition(label = "timer_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isBettingLocked) 1.15f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        NewGameTopBar(
            title = "BIG vs SMALL (WINGO)",
            badge = "4K VIP",
            subtitle = "बड़ा (5-9) या छोटा (0-4) • 30s Royal Draw",
            accentColor = GoldCream,
            walletBalance = currentUser?.wallet?.totalBalance ?: 0.0,
            backTestTag = "big_small_back_btn",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.BIG_SMALL_WINGO
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Period & Live Countdown Timer Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(
                            if (isBettingLocked) listOf(NeonRed, DarkBorder)
                            else listOf(GoldPrimary.copy(alpha = 0.6f), DarkBorder)
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PERIOD #$periodId", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isBettingLocked) "BETTING LOCKED!" else "BETS OPEN",
                                color = if (isBettingLocked) NeonRed else NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }

                        // Countdown Clock
                        Column(horizontalAlignment = Alignment.End) {
                            Text("TIME REMAINING", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                color = if (isBettingLocked) NeonRed.copy(alpha = 0.2f) else DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = CardDefaults.outlinedCardBorder().copy(
                                    brush = Brush.verticalGradient(
                                        if (isBettingLocked) listOf(NeonRed, NeonRed)
                                        else listOf(GoldPrimary, DarkBorder)
                                    )
                                ),
                                modifier = Modifier.scale(if (isBettingLocked) pulseScale else 1.0f)
                            ) {
                                Text(
                                    text = String.format("00:%02d", timerSeconds),
                                    color = if (isBettingLocked) NeonRed else GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // How To Play Accordion
            item {
                androidx.compose.animation.AnimatedVisibility(visible = showHowToPlay) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkCardSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("📖 BIG vs SMALL RULES & PAYOUTS", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("• BIG (बड़ा): Numbers 5, 6, 7, 8, 9 -> Payout 2.0x (₹100 bet -> ₹200 win)", color = TextPrimary, fontSize = 11.sp)
                            Text("• SMALL (छोटा): Numbers 0, 1, 2, 3, 4 -> Payout 2.0x (₹100 bet -> ₹200 win)", color = TextPrimary, fontSize = 11.sp)
                            Text("• EXACT NUMBER (0-9): Pick the exact number drawn -> Payout 9.0x (₹100 bet -> ₹900 win!)", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("• Countdown locks in the last 5 seconds. Results are provably generated every 30s.", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }

            // Latest Drawn Result Banner
            if (latestResult != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(12.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.3f)))),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("LAST RESULT (#${latestResult.periodId.takeLast(4)}):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Number Badge
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(latestResult.color.hex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = latestResult.winningNumber.toString(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp
                                    )
                                }

                                // Big / Small Badge
                                Surface(
                                    color = if (latestResult.choice == BigSmallChoice.BIG) GoldPrimary else Color(0xFF00B0FF),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = latestResult.choice.name,
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // PRIMARY BIG / SMALL BETTING CARDS
            item {
                Text(
                    text = "STEP 1: PLACE BET ON BIG OR SMALL (2X RETURN)",
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // BIG CARD (5 - 9)
                    val bigActive = activeBets["BIG"] ?: 0.0
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.verticalGradient(
                                if (bigActive > 0) listOf(GoldPrimary, GoldLight)
                                else listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder)
                            )
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isBettingLocked) {
                                if (repository.placeBigSmallBet("BIG", effectiveBetAmount)) {
                                    Toast.makeText(context, "Bet Placed on BIG: ₹${effectiveBetAmount.toInt()}", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Insufficient balance or time expired!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .testTag("bet_big_button")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LuxuryBrushes.obsidianPopupCard)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "BIG",
                                fontFamily = PlayfairDisplayFontFamily,
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 27.sp
                            )
                            Text("बड़ा (5, 6, 7, 8, 9)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, ChampagneGold.copy(alpha = 0.5f))
                            ) {
                                Text("2.0X PAYOUT", color = GoldCream, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }

                            if (bigActive > 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("My Bet: ₹${bigActive.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }

                    // SMALL CARD (0 - 4)
                    val smallActive = activeBets["SMALL"] ?: 0.0
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.verticalGradient(
                                if (smallActive > 0) listOf(Color(0xFF00E5FF), GoldCream)
                                else listOf(Color(0xFF00B0FF).copy(alpha = 0.65f), DarkBorder)
                            )
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isBettingLocked) {
                                if (repository.placeBigSmallBet("SMALL", effectiveBetAmount)) {
                                    Toast.makeText(context, "Bet Placed on SMALL: ₹${effectiveBetAmount.toInt()}", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Insufficient balance or time expired!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .testTag("bet_small_button")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LuxuryBrushes.obsidianPopupCard)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "SMALL",
                                fontFamily = PlayfairDisplayFontFamily,
                                color = Color(0xFF60EFFF),
                                fontWeight = FontWeight.Black,
                                fontSize = 27.sp
                            )
                            Text("छोटा (0, 1, 2, 3, 4)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = Color(0xFF00B0FF).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, Color(0xFF00B0FF).copy(alpha = 0.45f))
                            ) {
                                Text("2.0X PAYOUT", color = Color(0xFF80D8FF), fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }

                            if (smallActive > 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("My Bet: ₹${smallActive.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // STEP 2: NUMBER PREDICTION (9X PAYOUT)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("STEP 2: OR PREDICT EXACT NUMBER", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Surface(color = NeonGreen.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                        Text("9.0X MEGA WIN", color = NeonGreen, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Numbers 0 to 9 Grid (2 rows of 5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (0..4).forEach { num ->
                            NumberBetBall(
                                number = num,
                                activeBet = activeBets[num.toString()] ?: 0.0,
                                enabled = !isBettingLocked,
                                onSelect = {
                                    if (repository.placeBigSmallBet(num.toString(), effectiveBetAmount)) {
                                        Toast.makeText(context, "Bet Placed on #$num: ₹${effectiveBetAmount.toInt()} (9x Payout)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Insufficient balance!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (5..9).forEach { num ->
                            NumberBetBall(
                                number = num,
                                activeBet = activeBets[num.toString()] ?: 0.0,
                                enabled = !isBettingLocked,
                                onSelect = {
                                    if (repository.placeBigSmallBet(num.toString(), effectiveBetAmount)) {
                                        Toast.makeText(context, "Bet Placed on #$num: ₹${effectiveBetAmount.toInt()} (9x Payout)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Insufficient balance!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // CHIP SELECTION & MULTIPLIER BAR
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("SELECT CHIP VALUE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Current Bet: ₹${effectiveBetAmount.toInt()}", color = TextGold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 4K Monte Carlo Casino Chips Row
                        CasinoChipSelectorRow(
                            chips = listOf(10.0, 50.0, 100.0, 500.0, 1000.0),
                            selectedChip = selectedChipAmount,
                            enabled = !isBettingLocked,
                            onSelectChip = { selectedChipAmount = it }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Multiplier Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Multiplier:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                            listOf(1, 5, 10, 20).forEach { mul ->
                                val isSel = selectedMultiplier == mul
                                Surface(
                                    color = if (isSel) NeonGreen else DarkCardSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .clickable { selectedMultiplier = mul }
                                        .padding(1.dp)
                                ) {
                                    Text(
                                        text = "x$mul",
                                        color = if (isSel) DarkBackground else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // PAST RESULTS HISTORY TABLE
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text("PAST 25 ROUNDS HISTORY", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        // Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkCardSurface, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Period", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                            Text("Number", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                            Text("Result", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                            Text("Color", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Table Rows
                        history.take(15).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${row.periodId.takeLast(5)}", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))

                                Box(
                                    modifier = Modifier
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(row.color.hex)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(row.winningNumber.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                }

                                Box(modifier = Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
                                    Surface(
                                        color = if (row.choice == BigSmallChoice.BIG) GoldPrimary else Color(0xFF00B0FF),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = row.choice.name,
                                            color = DarkBackground,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                    Text(
                                        text = row.color.name,
                                        color = Color(row.color.hex),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                        }
                    }
                }
            }

            item {
                InGameBetHistorySection(
                    screen = AppScreen.BIG_SMALL,
                    repository = repository
                )
            }
        }
        }
    }

    if (showResultPopup && activePopupSettlement != null) {
        WingoResultPopupDialog(
            settlement = activePopupSettlement!!,
            gamePeriodLabel = "Big vs Small 30s",
            onDismiss = { showResultPopup = false }
        )
    }
}

@Composable
fun NumberBetBall(
    number: Int,
    activeBet: Double,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    val ballColor = when (number) {
        0 -> Color(0xFF9C27B0)
        5 -> Color(0xFF9C27B0)
        1, 3, 7, 9 -> Color(0xFF00E676)
        else -> Color(0xFFFF3366)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(56.dp)
    ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) { onSelect() }
    ) {
        Canvas(modifier = Modifier.size(46.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            if (activeBet > 0) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(GoldPrimary.copy(alpha = 0.55f), Color.Transparent)),
                    radius = radius * 1.18f,
                    center = center
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        ballColor,
                        Color(0xFF070A12)
                    ),
                    center = Offset(center.x * 0.72f, center.y * 0.58f),
                    radius = radius * 1.2f
                ),
                radius = radius - 1.dp.toPx(),
                center = center
            )

            drawCircle(
                color = if (activeBet > 0) GoldCream else ChampagneGold.copy(alpha = 0.65f),
                radius = radius - 1.dp.toPx(),
                center = center,
                style = Stroke(width = if (activeBet > 0) 2.2.dp.toPx() else 1.dp.toPx())
            )
        }
        Text(
            text = number.toString(),
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 18.sp
        )
    }

        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (number >= 5) "Big" else "Small",
            color = TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )

        if (activeBet > 0) {
            Text(
                text = "₹${activeBet.toInt()}",
                color = GoldLight,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}
