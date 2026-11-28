package com.example.ui.screens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun RollxSmartScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedMultiplier by remember { mutableFloatStateOf(1.4f) }
    var betAmount by remember { mutableDoubleStateOf(20.0) }
    var isSpinning by remember { mutableStateOf(false) }
    var wheelRotation by remember { mutableFloatStateOf(0f) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var resultWin by remember { mutableStateOf(true) }

    // Green winning sector angle (96% RTP -> sweepAngle = 360 * (0.96 / mult))
    val winChanceFraction = (0.96f / selectedMultiplier).coerceIn(0.04f, 0.90f)
    val winSweepAngle = 360f * winChanceFraction
    val potentialWin = betAmount * selectedMultiplier

    val animRotation by animateFloatAsState(
        targetValue = wheelRotation,
        animationSpec = tween(durationMillis = 2000, easing = CubicBezierEasing(0.15f, 0.85f, 0.2f, 1.0f)),
        label = "rollx_pro_rot"
    )

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "RollX Wheel Pro",
                badge = "SMARTSOFT",
                subtitle = "Adjust Multiplier Pie • Instant Win",
                accentColor = Color(0xFF4CAF50),
                walletBalance = walletBalance,
                backTestTag = "rollx_smart_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF1F2124),
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "RollX",
                color = Color(0xFF4CAF50),
                fontWeight = FontWeight.Black,
                fontSize = 24.sp
            )

            // Minimalist SmartSoft Pie Wheel (Matches Screenshot 7)
            Box(
                modifier = Modifier.size(260.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rotOffset = -90f + (animRotation % 360f)
                    // Dark Loss Circle Base
                    drawCircle(color = Color(0xFF2B2E33), radius = size.minDimension / 2f)
                    // Bright Green Winning Arc
                    drawArc(
                        color = Color(0xFF43A047),
                        startAngle = rotOffset,
                        sweepAngle = winSweepAngle,
                        useCenter = true
                    )
                    // Top White Triangle Pointer
                    val ptrPath = Path().apply {
                        moveTo(size.width / 2f - 14f, 0f)
                        lineTo(size.width / 2f + 14f, 0f)
                        lineTo(size.width / 2f, 24f)
                        close()
                    }
                    drawPath(ptrPath, Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isSpinning) "SPINNING" else "WIN",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", potentialWin),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 28.sp
                    )
                    Text("INR", color = Color(0xFFE0E0E0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            GameResultAlertBanner(message = resultText, isWin = resultWin)

            // Multiplier Slider
            Surface(color = Color(0xFF272A2E), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF3A3E44))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("MULTIPLIER ADJUSTMENT", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${String.format(Locale.US, "%.1f", selectedMultiplier)} X (${(winChanceFraction * 100).roundToInt()}%)",
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                    }
                    Slider(
                        value = selectedMultiplier,
                        onValueChange = { selectedMultiplier = (it * 10f).roundToInt() / 10f },
                        valueRange = 1.1f..20.0f,
                        enabled = !isSpinning,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF4CAF50))
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("BET AMOUNT: ₹${betAmount.toInt()}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    CasinoChipSelectorRow(
                        chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                        selectedChip = betAmount,
                        enabled = !isSpinning,
                        onSelectChip = { betAmount = it }
                    )
                }
            }

            Button(
                onClick = {
                    if (isSpinning) return@Button
                    if (walletBalance < betAmount) {
                        onNavigateToWallet()
                        return@Button
                    }
                    if (!repository.deductBetAmount(betAmount, "Rollx Pro ${String.format(Locale.US, "%.1f", selectedMultiplier)}x")) return@Button

                    isSpinning = true
                    resultText = null
                    val mode = adminConfig.rollxSmartOutcomeMode
                    val win = when (mode) {
                        "PLAYER_WIN" -> true
                        "FAIR" -> Random.nextFloat() < winChanceFraction
                        else -> adminConfig.rollxSmartPlayerWins
                    }

                    // Pointer is at -90deg (12 o'clock). Green arc covers [rotOffset, rotOffset + winSweepAngle].
                    // So if (wheelRotation % 360) in [360 - winSweepAngle, 360], or 0 -> WIN!
                    val targetMod = if (win) {
                        val safeSlice = Random.nextFloat() * (winSweepAngle * 0.7f) + (winSweepAngle * 0.15f)
                        (360f - safeSlice) % 360f
                    } else {
                        val lossSpan = (360f - winSweepAngle).coerceAtLeast(10f)
                        val lossOffset = Random.nextFloat() * (lossSpan * 0.7f) + (lossSpan * 0.15f)
                        (winSweepAngle + lossOffset) % 360f
                    }
                    val currentMod = ((wheelRotation % 360f) + 360f) % 360f
                    val delta = ((targetMod - currentMod) + 360f) % 360f
                    wheelRotation += (1440f + delta)

                    scope.launch {
                        delay(2050)
                        isSpinning = false
                        if (win) {
                            val payout = betAmount * selectedMultiplier
                            repository.recordWin(payout, "Rollx Pro Win @ ${String.format(Locale.US, "%.1f", selectedMultiplier)}x")
                            resultWin = true
                            resultText = "🟢 WON ₹${String.format(Locale.US, "%.2f", payout)}!"
                        } else {
                            repository.recordLoss(betAmount, "Rollx Pro Missed")
                            resultWin = false
                            resultText = "Missed green zone • Lost ₹${betAmount.toInt()}"
                        }
                    }
                },
                enabled = !isSpinning,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(54.dp)
                    .testTag("rollx_smart_spin_btn")
            ) {
                Text(
                    text = if (isSpinning) "SPINNING..." else "SPIN • ₹${betAmount.toInt()}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
            }

            InGameBetHistorySection(screen = AppScreen.ROLLX_SMARTSOFT, repository = repository)
        }
    }
}
