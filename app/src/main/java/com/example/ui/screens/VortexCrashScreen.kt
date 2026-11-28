package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.random.Random

@Composable
fun VortexCrashScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var activeStake by remember { mutableDoubleStateOf(0.0) }
    var currentMultiplier by remember { mutableDoubleStateOf(1.0) }
    var fireLevel by remember { mutableIntStateOf(0) } // 0..6
    var earthLevel by remember { mutableIntStateOf(0) } // 0..5
    var waterLevel by remember { mutableIntStateOf(0) } // 0..4
    var isSpinning by remember { mutableStateOf(false) }
    var lastOutcome by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val animFire by animateFloatAsState(fireLevel / 6f, label = "fireRing")
    val animEarth by animateFloatAsState(earthLevel / 5f, label = "earthRing")
    val animWater by animateFloatAsState(waterLevel / 4f, label = "waterRing")

    fun recomputeMultiplier(): Double {
        val fBoost = 1.0 + fireLevel * 1.45
        val eBoost = 1.0 + earthLevel * 0.85
        val wBoost = 1.0 + waterLevel * 0.55
        val combined = (fBoost + eBoost + wBoost - 2.0)
        return (kotlin.math.round(combined * 100.0) / 100.0).coerceAtLeast(1.0)
    }

    fun spinVortex() {
        if (isSpinning) return
        val stakeToCharge = if (activeStake <= 0.0) selectedChip else 0.0
        if (stakeToCharge > 0.0) {
            if (walletBalance < stakeToCharge) {
                statusIsWin = false
                statusBanner = "Insufficient balance! Deposit funds to enter Vortex."
                return
            }
            if (!repository.deductBetAmount(stakeToCharge, "Vortex Bet ₹${stakeToCharge.toInt()}")) {
                return
            }
            activeStake = stakeToCharge
        }

        isSpinning = true
        statusBanner = null

        scope.launch {
            delay(480L)
            val roll = Random.nextDouble()
            val isHazard = when (adminConfig.vortexOutcomeMode) {
                "PLAYER_WIN" -> false
                "HOUSE_WIN" -> true
                else -> roll < 0.22
            }
            if (isHazard) {
                // Skull resets progress
                val lost = activeStake
                repository.recordLoss(lost, "Vortex Skull Reset")
                activeStake = 0.0
                fireLevel = 0
                earthLevel = 0
                waterLevel = 0
                currentMultiplier = 1.0
                lastOutcome = "💀 VORTEX SKULL!"
                statusIsWin = false
                statusBanner = "💀 Skull Hit! Rings reset — Lost ₹${lost.toInt()}"
            } else {
                when {
                    roll < 0.56 -> waterLevel = (waterLevel + 1).coerceAtMost(4)
                    roll < 0.82 -> earthLevel = (earthLevel + 1).coerceAtMost(5)
                    else -> fireLevel = (fireLevel + 1).coerceAtMost(6)
                }
                currentMultiplier = recomputeMultiplier()
                if (fireLevel >= 6) {
                    val bonusWin = activeStake * 20.5
                    repository.recordWin(bonusWin, "Vortex 20.5x Fire Ring Bonus")
                    statusIsWin = true
                    statusBanner = "🔥 VORTEX BONUS JACKPOT! Won ₹${String.format(Locale.US, "%.2f", bonusWin)} (20.5x)"
                    lastOutcome = "🔥 BONUS 20.5X"
                    activeStake = 0.0
                    fireLevel = 0
                    earthLevel = 0
                    waterLevel = 0
                    currentMultiplier = 1.0
                } else {
                    lastOutcome = "⚡ ${String.format(Locale.US, "%.2f", currentMultiplier)}x"
                    statusIsWin = true
                    statusBanner = "Rings Charged! Potential Payout: ₹${String.format(Locale.US, "%.2f", activeStake * currentMultiplier)}"
                }
            }
            isSpinning = false
        }
    }

    fun cashoutVortex() {
        if (isSpinning || activeStake <= 0.0 || currentMultiplier <= 1.0) return
        val payout = kotlin.math.round((activeStake * currentMultiplier) * 100.0) / 100.0
        repository.recordWin(payout, "Vortex Cashout @ ${String.format(Locale.US, "%.2f", currentMultiplier)}x")
        statusIsWin = true
        statusBanner = "💰 CASHED OUT! Won ₹${String.format(Locale.US, "%.2f", payout)} (${String.format(Locale.US, "%.2f", currentMultiplier)}x)"
        activeStake = 0.0
        fireLevel = 0
        earthLevel = 0
        waterLevel = 0
        currentMultiplier = 1.0
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "VORTEX",
                badge = "TURBO",
                subtitle = "Elemental Rings Multiplier • Bonus up to 20.5x+",
                accentColor = Color(0xFFFF5722),
                walletBalance = walletBalance,
                backTestTag = "vortex_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A0918)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Concentric 3-Ring Vortex Wheel
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF130F29)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFF5722).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(250.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val maxR = size.minDimension / 2f - 14.dp.toPx()

                            // Outer Fire Ring
                            drawCircle(
                                color = Color(0xFFFF3D00).copy(alpha = 0.16f),
                                radius = maxR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 18.dp.toPx())
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(Color(0xFFFF9100), Color(0xFFFF1744), Color(0xFFFFD700))),
                                startAngle = -90f,
                                sweepAngle = 360f * animFire,
                                useCenter = false,
                                topLeft = Offset(cx - maxR, cy - maxR),
                                size = Size(maxR * 2f, maxR * 2f),
                                style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Middle Earth Ring
                            val midR = maxR - 28.dp.toPx()
                            drawCircle(
                                color = Color(0xFF00E676).copy(alpha = 0.16f),
                                radius = midR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 16.dp.toPx())
                            )
                            drawArc(
                                color = Color(0xFF00E676),
                                startAngle = -90f,
                                sweepAngle = 360f * animEarth,
                                useCenter = false,
                                topLeft = Offset(cx - midR, cy - midR),
                                size = Size(midR * 2f, midR * 2f),
                                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Inner Water Ring
                            val innerR = midR - 26.dp.toPx()
                            drawCircle(
                                color = Color(0xFF00B0FF).copy(alpha = 0.16f),
                                radius = innerR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 14.dp.toPx())
                            )
                            drawArc(
                                color = Color(0xFF00B0FF),
                                startAngle = -90f,
                                sweepAngle = 360f * animWater,
                                useCenter = false,
                                topLeft = Offset(cx - innerR, cy - innerR),
                                size = Size(innerR * 2f, innerR * 2f),
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = "Vortex Core",
                                tint = Color(0xFFFF6D00),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2f", currentMultiplier)}x",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp
                            )
                            if (lastOutcome != null) {
                                Text(
                                    text = lastOutcome!!,
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text("🔥 Fire: $fireLevel/6", color = Color(0xFFFF7043), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("🌿 Earth: $earthLevel/5", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("💧 Water: $waterLevel/4", color = Color(0xFF40C4FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner!!, isWin = statusIsWin)
            }

            if (activeStake <= 0.0) {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                    selectedChip = selectedChip,
                    onSelectChip = { selectedChip = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { spinVortex() },
                    enabled = !isSpinning,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("vortex_spin_btn")
                ) {
                    Text(
                        text = when {
                            isSpinning -> "SPINNING..."
                            activeStake > 0.0 -> "SPIN AGAIN 🔥"
                            else -> "PLAY ₹${selectedChip.toInt()} 🔥"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }

                if (activeStake > 0.0 && currentMultiplier > 1.0) {
                    Button(
                        onClick = { cashoutVortex() },
                        enabled = !isSpinning,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("vortex_cashout_btn")
                    ) {
                        Text(
                            text = "CASHOUT ₹${(activeStake * currentMultiplier).toInt()}",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.VORTEX,
                repository = repository
            )
        }
    }
}
