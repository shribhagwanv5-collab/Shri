package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpinScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    var betAmount by remember { mutableStateOf(20.0) }
    var lastRoundBet by remember { mutableStateOf(20.0) }
    var lastWonAmount by remember { mutableStateOf(0.0) }
    var lastSectorLabel by remember { mutableStateOf("") }
    var showResultPopup by remember { mutableStateOf(false) }
    var isSpinning by remember { mutableStateOf(false) }
    var winResultMessage by remember { mutableStateOf<String?>(null) }

    val rotation = remember { Animatable(0f) }

    val sectorData = remember {
        listOf(
            Pair("0X", Color(0xFF141B2B)),
            Pair("2X", Color(0xFF065F46)),
            Pair("0.5X", Color(0xFF9A6B12)),
            Pair("5X", Color(0xFF5B21B6)),
            Pair("1.5X", Color(0xFF1D4ED8)),
            Pair("10X", Color(0xFF9F1239))
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        NewGameTopBar(
            title = "51CLUB LUCKY SPIN",
            badge = "4K VIP",
            subtitle = "Royal Monte Carlo Multiplier Wheel",
            accentColor = GoldCream,
            walletBalance = currentUser?.wallet?.totalBalance ?: 0.0,
            backTestTag = "spin_back_btn",
            onBack = onBack,
            onNavigateToWallet = onNavigateToWallet,
            logoType = GameLogoType.GANESH_SPIN
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ROYAL FORTUNE WHEEL",
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        letterSpacing = 1.2.sp,
                        color = GoldCream
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "SPIN TO MULTIPLY UP TO 10X INSTANTLY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = GoldPrimary,
                            letterSpacing = 0.9.sp
                        )
                    )
                }

                // 4K Animated Monte Carlo Wheel
                Box(
                    modifier = Modifier.size(292.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Ambient radial gold glow halo behind wheel
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(
                                    GoldPrimary.copy(alpha = 0.34f),
                                    ChampagneGold.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            ),
                            radius = size.minDimension * 0.56f
                        )
                    }

                    // Outer 24K Gold Bezel + Diamond Studs
                    Box(
                        modifier = Modifier
                            .size(278.dp)
                            .clip(CircleShape)
                            .background(LuxuryBrushes.goldBezelSweep)
                            .border(2.dp, GoldCream.copy(alpha = 0.85f), CircleShape)
                            .padding(11.dp)
                    ) {
                        // Inner Wheel Canvas with Sector Labels & Gold Spokes
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .rotate(rotation.value)
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val radius = size.minDimension / 2f
                            val anglePerSector = 360f / sectorData.size

                            sectorData.forEachIndexed { i, (label, sectorColor) ->
                                val startDeg = i * anglePerSector
                                // Deep luxury sector fill
                                drawArc(
                                    brush = Brush.radialGradient(
                                        colors = listOf(sectorColor.copy(alpha = 0.92f), Color(0xFF060911)),
                                        center = Offset(cx, cy),
                                        radius = radius
                                    ),
                                    startAngle = startDeg,
                                    sweepAngle = anglePerSector,
                                    useCenter = true,
                                    size = Size(size.width, size.height)
                                )

                                // Gold spoke divider line
                                val rad = Math.toRadians(startDeg.toDouble())
                                drawLine(
                                    color = ChampagneGold.copy(alpha = 0.85f),
                                    start = Offset(cx, cy),
                                    end = Offset(
                                        cx + (radius * cos(rad)).toFloat(),
                                        cy + (radius * sin(rad)).toFloat()
                                    ),
                                    strokeWidth = 2.dp.toPx()
                                )

                                // Rotated crisp multiplier label in sector
                                val midDeg = startDeg + anglePerSector / 2f
                                val midRad = Math.toRadians(midDeg.toDouble())
                                val textR = radius * 0.64f
                                val tx = cx + (textR * cos(midRad)).toFloat()
                                val ty = cy + (textR * sin(midRad)).toFloat()

                                val measured = textMeasurer.measure(
                                    text = label,
                                    style = TextStyle(
                                        color = if (label == "10X" || label == "2X") GoldCream else Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                )
                                rotate(degrees = midDeg + 90f, pivot = Offset(tx, ty)) {
                                    drawText(
                                        textLayoutResult = measured,
                                        topLeft = Offset(
                                            tx - measured.size.width / 2f,
                                            ty - measured.size.height / 2f
                                        )
                                    )
                                }
                            }

                            // Inner 24K track ring
                            drawCircle(
                                color = ChampagneGold.copy(alpha = 0.75f),
                                radius = radius - 1.5.dp.toPx(),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    // 16 Brushed Gold Studs on Outer Rim
                    Canvas(modifier = Modifier.size(278.dp)) {
                        val r = size.minDimension / 2f - 5.5.dp.toPx()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        for (i in 0 until 16) {
                            val angle = Math.toRadians((i * 22.5).toDouble())
                            val sx = cx + (r * cos(angle)).toFloat()
                            val sy = cy + (r * sin(angle)).toFloat()
                            drawCircle(
                                color = if (i % 2 == 0) GoldCream else DarkBackground,
                                radius = 2.4.dp.toPx(),
                                center = Offset(sx, sy)
                            )
                        }
                    }

                    // Center Crown Medallion Hub
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(LuxuryBrushes.obsidianPopupCard)
                            .border(3.dp, LuxuryBrushes.goldBezelHorizontal, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = "Spin Hub",
                                tint = GoldPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "51CLUB",
                                color = GoldCream,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    // Diamond Top Pointer Arrow
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-2).dp)
                            .size(width = 24.dp, height = 28.dp)
                    ) {
                        val path = Path().apply {
                            moveTo(size.width / 2f, size.height)
                            lineTo(0f, 0f)
                            lineTo(size.width, 0f)
                            close()
                        }
                        drawPath(path = path, brush = LuxuryBrushes.goldButtonGradient)
                        drawPath(
                            path = path,
                            color = DarkBackground,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                // Controls Deck: Result Banner + 4K Chips + Spin CTA
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.92f)),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, LuxuryBrushes.goldCardBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (winResultMessage != null) {
                            GameResultAlertBanner(
                                message = winResultMessage,
                                isWin = winResultMessage?.contains("Won") == true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Text(
                            text = "SELECT SPIN STAKE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        CasinoChipSelectorRow(
                            chips = listOf(10.0, 20.0, 50.0, 100.0),
                            selectedChip = betAmount,
                            enabled = !isSpinning,
                            onSelectChip = { betAmount = it }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSpinning) Brush.horizontalGradient(listOf(DarkSurfaceVariant, DarkCardSurface))
                                    else LuxuryBrushes.goldButtonGradient
                                )
                                .border(
                                    width = 1.2.dp,
                                    color = if (isSpinning) DarkBorder else GoldCream,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = !isSpinning) {
                                    isSpinning = true
                                    winResultMessage = null
                                    showResultPopup = false
                                    lastRoundBet = betAmount
                                    scope.launch {
                                        val success = repository.playSpinWheel(betAmount) { sector, winAmt ->
                                            lastWonAmount = winAmt
                                            lastSectorLabel = sector.label
                                            if (winAmt > 0) {
                                                winResultMessage = "Won ₹${String.format("%.2f", winAmt)} (${sector.label})!"
                                            } else {
                                                winResultMessage = "Loss ₹${betAmount.toInt()} (${sector.label})"
                                            }
                                        }

                                        if (success) {
                                            val targetRotation = rotation.value + 1440f + (0..360).random()
                                            rotation.animateTo(
                                                targetValue = targetRotation,
                                                animationSpec = tween(
                                                    durationMillis = 3500,
                                                    easing = FastOutSlowInEasing
                                                )
                                            )
                                            showResultPopup = true
                                        } else {
                                            winResultMessage = "Insufficient balance! Please deposit to play."
                                        }
                                        isSpinning = false
                                    }
                                }
                                .testTag("spin_now_button")
                        ) {
                            Text(
                                text = if (isSpinning) "SPINNING WHEEL..." else "SPIN NOW • ₹${betAmount.toInt()}",
                                color = if (isSpinning) GoldLight else DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResultPopup) {
        GameResultPopupDialog(
            gameTitle = "51CLUB Lucky Spin",
            betAmount = lastRoundBet,
            wonAmount = lastWonAmount,
            detailText = lastSectorLabel,
            onDismiss = { showResultPopup = false }
        )
    }
}
