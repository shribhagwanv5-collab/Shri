package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.ParityColor
import com.example.model.ParityRoundResult
import com.example.model.RoundSettlementSummary
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.components.WingoResultPopupDialog
import com.example.ui.theme.*

@Composable
fun ColorPredictionScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val period by repository.parityPeriod.collectAsState()
    val timerSeconds by repository.parityTimerSeconds.collectAsState()
    val history by repository.parityHistory.collectAsState()
    val lastSettlement by repository.lastParitySettlement.collectAsState()
    val currentUser by repository.currentUser.collectAsState()

    var selectedColor by remember { mutableStateOf<ParityColor?>(null) }
    var selectedNumber by remember { mutableStateOf<Int?>(null) }
    var betAmount by remember { mutableStateOf(50.0) }
    var resultMessage by remember { mutableStateOf<String?>(null) }

    var showResultPopup by remember { mutableStateOf(false) }
    var lastShownSettlementTs by remember { mutableLongStateOf(lastSettlement?.timestamp ?: 0L) }
    var activePopupSettlement by remember { mutableStateOf<RoundSettlementSummary?>(null) }

    LaunchedEffect(lastSettlement) {
        val settled = lastSettlement
        if (settled != null && settled.timestamp != lastShownSettlementTs && settled.totalBetAmount > 0.0) {
            lastShownSettlementTs = settled.timestamp
            activePopupSettlement = settled
            showResultPopup = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        NewGameTopBar(
            title = "COLOR PREDICTION",
            badge = "4K WINGO",
            subtitle = "Royal 30-Sec Parity VIP Draw",
            accentColor = GoldCream,
            walletBalance = currentUser?.wallet?.totalBalance ?: 0.0,
            backTestTag = "color_parity_back_btn",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.COLOR_PARITY
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 4K Chronograph Period & Timer Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.92f)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.4.dp,
                            if (timerSeconds <= 5) Brush.horizontalGradient(listOf(NeonRed, GoldBronze, NeonRed))
                            else LuxuryBrushes.goldBezelHorizontal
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
                                Text(
                                    text = "ACTIVE ROYAL PERIOD",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChampagneGold,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = period,
                                    fontFamily = PlayfairDisplayFontFamily,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        color = GoldCream
                                    )
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = if (timerSeconds <= 5) NeonRed else GoldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "COUNTDOWN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextSecondary,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                }
                                Text(
                                    text = "00:${if (timerSeconds < 10) "0$timerSeconds" else timerSeconds}",
                                    fontFamily = PlayfairDisplayFontFamily,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        color = if (timerSeconds <= 5) NeonRed else GoldCream
                                    )
                                )
                            }
                        }
                    }
                }

                // Luxury Metallic Color Selection Buttons
                item {
                    Text(
                        text = "SELECT ROYAL COLOR (2X - 4.5X)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = GoldCream,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorChoiceButton(
                            colorName = "GREEN\n2.0X",
                            color = EmeraldAccent,
                            isSelected = selectedColor == ParityColor.GREEN,
                            onClick = {
                                selectedColor = ParityColor.GREEN
                                selectedNumber = null
                            },
                            modifier = Modifier.weight(1f)
                        )

                        ColorChoiceButton(
                            colorName = "VIOLET\n4.5X",
                            color = RoyalViolet,
                            isSelected = selectedColor == ParityColor.VIOLET,
                            onClick = {
                                selectedColor = ParityColor.VIOLET
                                selectedNumber = null
                            },
                            modifier = Modifier.weight(1f)
                        )

                        ColorChoiceButton(
                            colorName = "RED\n2.0X",
                            color = NeonRed,
                            isSelected = selectedColor == ParityColor.RED,
                            onClick = {
                                selectedColor = ParityColor.RED
                                selectedNumber = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 4K 3D Glass Orb Number Grid (0 to 9 - 9x Payout)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SELECT 4K ORB NUMBER",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = GoldCream,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(LuxuryBrushes.goldButtonGradient)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "9.0X PAYOUT",
                                color = DarkBackground,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.88f)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, LuxuryBrushes.goldCardBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (0..4).forEach { num ->
                                    NumberChoiceChip(
                                        number = num,
                                        isSelected = selectedNumber == num,
                                        onClick = {
                                            selectedNumber = num
                                            selectedColor = null
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (5..9).forEach { num ->
                                    NumberChoiceChip(
                                        number = num,
                                        isSelected = selectedNumber == num,
                                        onClick = {
                                            selectedNumber = num
                                            selectedColor = null
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4K Casino Chip Amount & Place Bet
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.92f)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.2.dp, LuxuryBrushes.goldCardBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "SELECT STAKE CHIP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            CasinoChipSelectorRow(
                                chips = listOf(10.0, 50.0, 100.0, 500.0),
                                selectedChip = betAmount,
                                enabled = timerSeconds > 5,
                                onSelectChip = { betAmount = it }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            val hasChoice = selectedColor != null || selectedNumber != null
                            val isEnabled = hasChoice && timerSeconds > 5
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isEnabled) LuxuryBrushes.goldButtonGradient
                                        else Brush.horizontalGradient(listOf(DarkSurfaceVariant, DarkCardSurface))
                                    )
                                    .border(
                                        width = 1.2.dp,
                                        color = if (isEnabled) GoldCream else DarkBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = isEnabled) {
                                        val success = repository.playColorBet(selectedColor, selectedNumber, betAmount)
                                        if (success) {
                                            val choice = selectedColor?.name ?: "Number $selectedNumber"
                                            resultMessage = "Bet of ₹${betAmount.toInt()} placed on $choice for Period $period!"
                                        } else {
                                            resultMessage = "Insufficient balance! Please deposit to play."
                                        }
                                    }
                                    .testTag("color_place_bet_button")
                            ) {
                                Text(
                                    text = if (timerSeconds <= 5) "BETTING LOCKED (Wait for result)"
                                    else if (hasChoice) "CONFIRM ROYAL BET • ₹${betAmount.toInt()}"
                                    else "SELECT COLOR OR NUMBER FIRST",
                                    color = if (isEnabled) DarkBackground else TextMuted,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            if (resultMessage != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                GameResultAlertBanner(
                                    message = resultMessage,
                                    isWin = resultMessage?.contains("Insufficient") != true
                                )
                            }
                        }
                    }
                }

                // Recent Round Results Table
                item {
                    Text(
                        text = "RECENT PARITY LEDGER",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = GoldCream,
                            letterSpacing = 0.8.sp
                        )
                    )
                }

                items(history) { round ->
                    ParityHistoryRow(round)
                }

                item {
                    InGameBetHistorySection(
                        screen = AppScreen.COLOR_PARITY,
                        repository = repository
                    )
                }
            }
        }
    }

    if (showResultPopup && activePopupSettlement != null) {
        WingoResultPopupDialog(
            settlement = activePopupSettlement!!,
            gamePeriodLabel = "Color Prediction 30s",
            onDismiss = { showResultPopup = false }
        )
    }
}

@Composable
fun ColorChoiceButton(
    colorName: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        color.copy(alpha = if (isSelected) 0.98f else 0.72f),
                        Color(0xFF0A0F1A)
                    )
                )
            )
            .border(
                width = if (isSelected) 2.2.dp else 1.2.dp,
                color = if (isSelected) GoldCream else color.copy(alpha = 0.8f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
    ) {
        Text(
            text = colorName,
            color = if (isSelected) GoldCream else Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun NumberChoiceChip(
    number: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numberColor = when (number) {
        0, 5 -> RoyalViolet
        1, 3, 7, 9 -> EmeraldAccent
        else -> NeonRed
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(50.dp)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Canvas(modifier = Modifier.size(46.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            if (isSelected) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(GoldPrimary.copy(alpha = 0.55f), Color.Transparent)),
                    radius = radius * 1.18f,
                    center = center
                )
            }

            // 3D Glass Orb sphere shading
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        if (isSelected) GoldPrimary else numberColor,
                        Color(0xFF080C15)
                    ),
                    center = Offset(center.x * 0.72f, center.y * 0.58f),
                    radius = radius * 1.2f
                ),
                radius = radius - 1.dp.toPx(),
                center = center
            )

            // Gold bezel ring
            drawCircle(
                color = if (isSelected) GoldCream else ChampagneGold.copy(alpha = 0.6f),
                radius = radius - 1.dp.toPx(),
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = if (isSelected) 2.2.dp.toPx() else 1.dp.toPx()
                )
            )
        }
        Text(
            text = "$number",
            color = if (isSelected) DarkBackground else Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 17.sp
        )
    }
}

@Composable
fun ParityHistoryRow(round: ParityRoundResult) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.9f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DarkBorder.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(round.periodId, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontWeight = FontWeight.Bold))

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(LuxuryBrushes.goldButtonGradient)
                    .border(1.dp, GoldCream, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${round.winningNumber}",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                round.winningColors.forEach { c ->
                    val color = when (c) {
                        ParityColor.GREEN -> EmeraldAccent
                        ParityColor.RED -> NeonRed
                        ParityColor.VIOLET -> RoyalViolet
                    }
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    )
                }
            }
        }
    }
}
