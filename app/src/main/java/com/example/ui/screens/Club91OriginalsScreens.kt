package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round
import kotlin.random.Random

// =============================================================================
// 1. LIMBO 91 CLASSIC (91 CLUB ORIGINALS TARGET MULTIPLIER)
// =============================================================================
@Composable
fun Limbo91Screen(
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
    var targetMultiplier by remember { mutableDoubleStateOf(2.00) }
    var displayMultiplier by remember { mutableDoubleStateOf(1.00) }
    var isRolling by remember { mutableStateOf(false) }
    var lastWin by remember { mutableStateOf<Boolean?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }
    var recentRolls by remember {
        mutableStateOf(listOf(3.42, 1.18, 8.95, 2.14, 1.04, 12.60, 1.85))
    }

    val winChancePct = remember(targetMultiplier) {
        (98.0 / targetMultiplier).coerceIn(0.98, 95.0)
    }

    fun rollLimbo() {
        if (isRolling) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Limbo 91."
            return
        }
        val cleanTarget = round(targetMultiplier * 100.0) / 100.0
        if (!repository.deductBetAmount(selectedChip, "Limbo 91 Bet ₹${selectedChip.toInt()} • Target ${cleanTarget}x")) {
            return
        }

        isRolling = true
        statusBanner = null
        lastWin = null

        scope.launch {
            val finalRoll = when (adminConfig.limbo91OutcomeMode) {
                "PLAYER_WIN" -> round((cleanTarget + Random.nextDouble(0.15, (cleanTarget * 0.85).coerceAtLeast(1.25))) * 100.0) / 100.0
                "HOUSE_WIN" -> round((1.01 + Random.nextDouble(0.0, (cleanTarget - 1.03).coerceAtLeast(0.04) * 0.88)) * 100.0) / 100.0
                else -> {
                    val u = Random.nextDouble(0.004, 0.999)
                    (round((0.98 / u) * 100.0) / 100.0).coerceIn(1.00, 250.0)
                }
            }

            // Smooth rapid counter surge animation
            val steps = 10
            for (s in 1..steps) {
                val frac = s / steps.toFloat()
                displayMultiplier = round((1.00 + (finalRoll - 1.00) * frac) * 100.0) / 100.0
                delay(28L)
            }
            displayMultiplier = finalRoll
            recentRolls = (listOf(finalRoll) + recentRolls).take(12)

            val won = finalRoll >= cleanTarget
            lastWin = won
            if (won) {
                val payout = round((selectedChip * cleanTarget) * 100.0) / 100.0
                repository.recordWin(payout, "Limbo 91 Win @ ${cleanTarget}x (Roll ${finalRoll}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🚀 LIMBO HIT ${finalRoll}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Limbo 91 Miss (Roll ${finalRoll}x < ${cleanTarget}x)")
                statusIsWin = false
                statusBanner = "💥 Stopped at ${finalRoll}x (Needed ${cleanTarget}x) • -₹${selectedChip.toInt()}"
            }
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "LIMBO 91",
                badge = "91 CLUB",
                subtitle = "Set Target Multiplier 1.1x–100x • Instant Cashout",
                accentColor = Color(0xFF00E676),
                walletBalance = walletBalance,
                backTestTag = "limbo91_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF080D14)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Recent Multipliers Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentRolls) { mult ->
                    val isHot = mult >= targetMultiplier
                    Surface(
                        color = if (isHot) NeonGreen.copy(alpha = 0.2f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isHot) NeonGreen else DarkBorder)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.2f", mult)}x",
                            color = if (isHot) NeonGreen else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Main Limbo Surge Display Card
            val readoutColor = when (lastWin) {
                true -> NeonGreen
                false -> NeonRed
                null -> GoldCream
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1724)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, readoutColor.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "LIMBO MULTIPLIER RESULT",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${String.format(Locale.US, "%.2f", displayMultiplier)}x",
                        color = readoutColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 48.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val fillRatio = (displayMultiplier / targetMultiplier.coerceAtLeast(1.01)).toFloat().coerceIn(0f, 1f)
                    val animRatio by animateFloatAsState(fillRatio, tween(220), label = "limbo_bar")
                    LinearProgressIndicator(
                        progress = { animRatio },
                        color = readoutColor,
                        trackColor = DarkSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text(
                            text = "🎯 Target: ${String.format(Locale.US, "%.2f", targetMultiplier)}x",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "📊 Win Chance: ${String.format(Locale.US, "%.1f", winChancePct)}%",
                            color = Color(0xFF80D8FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Target Multiplier Presets & Slider
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TARGET MULTIPLIER", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Text(
                            text = "Win: ₹${String.format(Locale.US, "%.0f", selectedChip * targetMultiplier)}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    Slider(
                        value = targetMultiplier.toFloat().coerceIn(1.1f, 50f),
                        onValueChange = { if (!isRolling) targetMultiplier = round(it * 10.0) / 10.0 },
                        valueRange = 1.1f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = NeonGreen
                        ),
                        modifier = Modifier.testTag("limbo91_target_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.5, 2.0, 5.0, 10.0, 25.0, 50.0).forEach { preset ->
                            val isSel = kotlin.math.abs(targetMultiplier - preset) < 0.05
                            Surface(
                                color = if (isSel) NeonGreen else DarkSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isSel) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isRolling) { targetMultiplier = preset }
                            ) {
                                Text(
                                    text = "${preset.toInt()}x".let { if (preset == 1.5) "1.5x" else it },
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner!!, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isRolling) selectedChip = it }
            )

            Button(
                onClick = { rollLimbo() },
                enabled = !isRolling,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("limbo91_bet_btn")
            ) {
                Text(
                    text = if (isRolling) "LAUNCHING ROCKET..." else "BET ₹${selectedChip.toInt()} • TARGET ${String.format(Locale.US, "%.2f", targetMultiplier)}x 🚀",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(
                screen = AppScreen.LIMBO_91,
                repository = repository
            )
        }
    }
}

// =============================================================================
// 2. PLINKO 91 PRO (91 CLUB ORIGINALS PIN-DROP BOARD)
// =============================================================================
enum class PlinkoRisk(val title: String, val multipliers: List<Double>) {
    LOW("LOW", listOf(5.6, 2.1, 1.3, 1.0, 0.7, 1.0, 1.3, 2.1, 5.6)),
    MEDIUM("MEDIUM", listOf(13.0, 3.0, 1.6, 0.8, 0.4, 0.8, 1.6, 3.0, 13.0)),
    HIGH("HIGH", listOf(29.0, 5.2, 2.0, 0.5, 0.2, 0.5, 2.0, 5.2, 29.0))
}

@Composable
fun Plinko91Screen(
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
    var selectedRisk by remember { mutableStateOf(PlinkoRisk.MEDIUM) }
    var isDropping by remember { mutableStateOf(false) }
    var ballRow by remember { mutableIntStateOf(-1) }
    var ballColOffset by remember { mutableFloatStateOf(0f) } // -rows/2 .. +rows/2
    var landedBucket by remember { mutableIntStateOf(-1) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }
    var recentDrops by remember { mutableStateOf(listOf(3.0, 0.8, 13.0, 1.6, 0.4, 5.6)) }

    val totalRows = 8

    fun dropBall() {
        if (isDropping) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Plinko 91."
            return
        }
        val riskAtDrop = selectedRisk
        if (!repository.deductBetAmount(selectedChip, "Plinko 91 (${riskAtDrop.title}) Bet ₹${selectedChip.toInt()}")) {
            return
        }

        isDropping = true
        statusBanner = null
        landedBucket = -1
        ballRow = 0
        ballColOffset = 0f

        scope.launch {
            val targetBucket = when (adminConfig.plinko91OutcomeMode) {
                "PLAYER_WIN" -> listOf(0, 1, 2, 6, 7, 8).random()
                "HOUSE_WIN" -> listOf(3, 4, 5).filter { riskAtDrop.multipliers[it] <= 1.0 }.ifEmpty { listOf(4) }.random()
                else -> {
                    var rightCount = 0
                    repeat(totalRows) { if (Random.nextBoolean()) rightCount++ }
                    rightCount
                }
            }
            // Build step-by-step left/right path reaching targetBucket in 8 bounces
            val steps = MutableList(totalRows) { idx -> idx < targetBucket }.shuffled()
            var colPos = 0f
            for (r in 0 until totalRows) {
                ballRow = r
                colPos += if (steps[r]) 0.5f else -0.5f
                ballColOffset = colPos
                delay(95L)
            }
            ballRow = totalRows
            landedBucket = targetBucket

            val mult = riskAtDrop.multipliers[targetBucket]
            recentDrops = (listOf(mult) + recentDrops).take(10)
            val payout = round((selectedChip * mult) * 100.0) / 100.0
            if (mult >= 1.0) {
                repository.recordWin(payout, "Plinko 91 (${riskAtDrop.title}) Hit ${mult}x")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🔵 Landed in ${mult}x! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                if (payout > 0.0) {
                    repository.recordWin(payout, "Plinko 91 Return ${mult}x")
                } else {
                    repository.recordLoss(selectedChip, "Plinko 91 Miss ${mult}x")
                }
                statusIsWin = false
                statusBanner = "⬇️ Landed in ${mult}x • Returned ₹${String.format(Locale.US, "%.2f", payout)}"
            }
            isDropping = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "PLINKO 91 PRO",
                badge = "91 CLUB",
                subtitle = "8-Row Risk Pyramid • Drop Ball up to 29x Payout",
                accentColor = Color(0xFF00E5FF),
                walletBalance = walletBalance,
                backTestTag = "plinko91_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF070C17)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Recent Multipliers
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentDrops) { m ->
                    val hot = m >= 2.0
                    Surface(
                        color = if (hot) Color(0xFF00E5FF).copy(alpha = 0.2f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hot) Color(0xFF00E5FF) else DarkBorder)
                    ) {
                        Text(
                            text = "${m}x",
                            color = if (hot) Color(0xFF80D8FF) else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Plinko Peg Board
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1424)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, Color(0xFF00E5FF).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 18.dp.toPx()
                        val botPad = 24.dp.toPx()
                        val rowSpacing = (h - topPad - botPad) / totalRows
                        val colSpacing = w / (totalRows + 2.5f)

                        // Draw pyramid pegs
                        for (r in 0 until totalRows) {
                            val pegsInRow = r + 3
                            val y = topPad + r * rowSpacing
                            val startX = w / 2f - ((pegsInRow - 1) * colSpacing) / 2f
                            for (c in 0 until pegsInRow) {
                                val x = startX + c * colSpacing
                                val isLit = ballRow == r && kotlin.math.abs((c - (pegsInRow - 1) / 2f) - ballColOffset) < 1.2f
                                drawCircle(
                                    color = if (isLit) GoldPrimary else Color.White.copy(alpha = 0.72f),
                                    radius = if (isLit) 5.dp.toPx() else 3.6.dp.toPx(),
                                    center = Offset(x, y)
                                )
                            }
                        }

                        // Draw bouncing glowing ball
                        if (ballRow >= 0) {
                            val bx = w / 2f + ballColOffset * colSpacing
                            val by = (topPad + ballRow * rowSpacing - 4.dp.toPx()).coerceAtMost(h - 10.dp.toPx())
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(GoldCream, Color(0xFFFF9100), Color.Transparent),
                                    center = Offset(bx, by),
                                    radius = 16.dp.toPx()
                                ),
                                radius = 16.dp.toPx(),
                                center = Offset(bx, by)
                            )
                            drawCircle(
                                color = GoldCream,
                                radius = 7.dp.toPx(),
                                center = Offset(bx, by)
                            )
                        }
                    }

                    // Bottom 9 Multiplier Buckets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedRisk.multipliers.forEachIndexed { idx, mult ->
                            val isHit = landedBucket == idx
                            val bucketColor = when {
                                mult >= 10.0 -> NeonRed
                                mult >= 2.0 -> Color(0xFFFF9100)
                                mult >= 1.0 -> Color(0xFF00C853)
                                else -> Color(0xFF37474F)
                            }
                            Surface(
                                color = if (isHit) GoldPrimary else bucketColor.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp),
                                border = if (isHit) BorderStroke(1.5.dp, Color.White) else null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${mult}x",
                                    color = if (isHit) DarkBackground else Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Risk Mode Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlinkoRisk.entries.forEach { risk ->
                    val isSel = selectedRisk == risk
                    Surface(
                        color = if (isSel) Color(0xFF00E5FF).copy(alpha = 0.22f) else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSel) Color(0xFF00E5FF) else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isDropping) { selectedRisk = risk }
                            .testTag("plinko91_risk_${risk.name.lowercase()}")
                    ) {
                        Text(
                            text = "${risk.title} RISK",
                            color = if (isSel) Color(0xFF80D8FF) else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner!!, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isDropping) selectedChip = it }
            )

            Button(
                onClick = { dropBall() },
                enabled = !isDropping,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("plinko91_drop_btn")
            ) {
                Text(
                    text = if (isDropping) "BOUNCING BALL..." else "DROP BALL ₹${selectedChip.toInt()} (${selectedRisk.title}) 🔵",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(
                screen = AppScreen.PLINKO_91,
                repository = repository
            )
        }
    }
}

// =============================================================================
// 3. DICE 91 PRO (91 CLUB ORIGINALS OVER / UNDER PRECISION SLIDER)
// =============================================================================
@Composable
fun Dice91Screen(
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
    var rollOver by remember { mutableStateOf(true) }
    var threshold by remember { mutableIntStateOf(50) } // 5..95
    var lastRolledNumber by remember { mutableDoubleStateOf(52.40) }
    var isRolling by remember { mutableStateOf(false) }
    var lastWin by remember { mutableStateOf<Boolean?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }
    var recentRolls by remember { mutableStateOf(listOf(71.40, 23.15, 88.02, 41.90, 63.55)) }

    val winChance = if (rollOver) (100 - threshold).toDouble() else threshold.toDouble()
    val multiplier = round((98.5 / winChance.coerceAtLeast(5.0)) * 100.0) / 100.0

    val needleFraction by animateFloatAsState(
        targetValue = (lastRolledNumber / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "dice91_needle"
    )

    fun rollDice() {
        if (isRolling) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Dice 91."
            return
        }
        val modeLabel = if (rollOver) "Over $threshold" else "Under $threshold"
        if (!repository.deductBetAmount(selectedChip, "Dice 91 ($modeLabel) Bet ₹${selectedChip.toInt()}")) {
            return
        }

        isRolling = true
        statusBanner = null

        scope.launch {
            delay(360L)
            val rollVal = when (adminConfig.dice91OutcomeMode) {
                "PLAYER_WIN" -> {
                    if (rollOver) Random.nextDouble(threshold + 0.5, 99.8)
                    else Random.nextDouble(0.2, threshold - 0.5)
                }
                "HOUSE_WIN" -> {
                    if (rollOver) Random.nextDouble(0.2, threshold - 0.2)
                    else Random.nextDouble(threshold + 0.2, 99.8)
                }
                else -> Random.nextDouble(0.01, 99.99)
            }
            val cleanRoll = round(rollVal * 100.0) / 100.0
            lastRolledNumber = cleanRoll
            recentRolls = (listOf(cleanRoll) + recentRolls).take(10)

            val won = if (rollOver) cleanRoll > threshold else cleanRoll < threshold
            lastWin = won
            if (won) {
                val payout = round((selectedChip * multiplier) * 100.0) / 100.0
                repository.recordWin(payout, "Dice 91 Win ($cleanRoll • $modeLabel @ ${multiplier}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🎲 Rolled $cleanRoll ($modeLabel)! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Dice 91 Loss ($cleanRoll • $modeLabel)")
                statusIsWin = false
                statusBanner = "🎲 Rolled $cleanRoll (Needed $modeLabel) • -₹${selectedChip.toInt()}"
            }
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DICE 91",
                badge = "91 CLUB",
                subtitle = "Roll Over / Under Slider • Custom Win Odds up to 19.7x",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "dice91_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A0B12)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentRolls) { r ->
                    val hit = if (rollOver) r > threshold else r < threshold
                    Surface(
                        color = if (hit) NeonGreen.copy(alpha = 0.18f) else NeonRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (hit) NeonGreen else NeonRed.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f", r),
                            color = if (hit) NeonGreen else Color(0xFFFF8A80),
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Rolled Result & Visual Bar
            val numColor = when (lastWin) {
                true -> NeonGreen
                false -> NeonRed
                null -> GoldCream
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131622)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, numColor.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("PRECISION ROLL (0.00 – 100.00)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = String.format(Locale.US, "%.2f", lastRolledNumber),
                        color = numColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 46.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Precision Track Canvas
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val barH = 14.dp.toPx()
                        val barY = (size.height - barH) / 2f
                        val splitX = size.width * (threshold / 100f)

                        // Left segment
                        drawRoundRect(
                            color = if (rollOver) NeonRed.copy(alpha = 0.75f) else NeonGreen.copy(alpha = 0.85f),
                            topLeft = Offset(0f, barY),
                            size = Size(splitX, barH),
                            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                        )
                        // Right segment
                        drawRoundRect(
                            color = if (rollOver) NeonGreen.copy(alpha = 0.85f) else NeonRed.copy(alpha = 0.75f),
                            topLeft = Offset(splitX, barY),
                            size = Size(size.width - splitX, barH),
                            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                        )
                        // Threshold divider
                        drawLine(
                            color = Color.White,
                            start = Offset(splitX, 2.dp.toPx()),
                            end = Offset(splitX, size.height - 2.dp.toPx()),
                            strokeWidth = 2.5.dp.toPx()
                        )
                        // Rolled marker
                        val markerX = size.width * needleFraction
                        drawCircle(
                            color = GoldPrimary,
                            radius = 10.dp.toPx(),
                            center = Offset(markerX, size.height / 2f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 5.dp.toPx(),
                            center = Offset(markerX, size.height / 2f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Multiplier: ${multiplier}x", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Text("Win Chance: ${winChance.toInt()}%", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Text("Win: ₹${String.format(Locale.US, "%.0f", selectedChip * multiplier)}", color = Color(0xFF80D8FF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }

            // Roll Over vs Roll Under + Threshold Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { if (!isRolling) rollOver = true },
                    colors = ButtonDefaults.buttonColors(containerColor = if (rollOver) NeonGreen else DarkSurface),
                    border = BorderStroke(1.dp, if (rollOver) Color.White else DarkBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dice91_over_btn")
                ) {
                    Text(
                        "ROLL OVER $threshold",
                        color = if (rollOver) DarkBackground else TextSecondary,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = { if (!isRolling) rollOver = false },
                    colors = ButtonDefaults.buttonColors(containerColor = if (!rollOver) GoldPrimary else DarkSurface),
                    border = BorderStroke(1.dp, if (!rollOver) Color.White else DarkBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dice91_under_btn")
                ) {
                    Text(
                        "ROLL UNDER $threshold",
                        color = if (!rollOver) DarkBackground else TextSecondary,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }

            Slider(
                value = threshold.toFloat(),
                onValueChange = { if (!isRolling) threshold = it.toInt().coerceIn(5, 95) },
                valueRange = 5f..95f,
                colors = SliderDefaults.colors(
                    thumbColor = GoldPrimary,
                    activeTrackColor = GoldPrimary
                ),
                modifier = Modifier.testTag("dice91_slider")
            )

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner!!, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isRolling) selectedChip = it }
            )

            Button(
                onClick = { rollDice() },
                enabled = !isRolling,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("dice91_roll_btn")
            ) {
                Text(
                    text = if (isRolling) "ROLLING DICE..." else "ROLL DICE ₹${selectedChip.toInt()} (${multiplier}x) 🎲",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(
                screen = AppScreen.DICE_91,
                repository = repository
            )
        }
    }
}
