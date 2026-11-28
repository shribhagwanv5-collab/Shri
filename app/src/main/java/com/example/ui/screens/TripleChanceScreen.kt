package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.random.Random

private enum class TripleBetType {
    ODD, EVEN, LOW, HIGH, HUNDRED, TEN, SINGLE
}

private data class TripleBetPick(
    val type: TripleBetType,
    val value: Int,
    val label: String,
    val multiplier: Double
)

@Composable
fun TripleChanceScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    var selectedChip by remember { mutableStateOf(20.0) }
    var activeBets by remember { mutableStateOf<Map<String, TripleBetPick>>(emptyMap()) }
    var activeStakes by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }

    var dOuter by remember { mutableStateOf(9) }
    var dMiddle by remember { mutableStateOf(4) }
    var dInner by remember { mutableStateOf(6) }

    var wheelRot by remember { mutableStateOf(0f) }
    val animRot by animateFloatAsState(
        targetValue = wheelRot,
        animationSpec = tween(2200, easing = FastOutSlowInEasing),
        label = "triple_wheel"
    )
    var isSpinning by remember { mutableStateOf(false) }
    var historyCodes by remember { mutableStateOf(listOf("946", "816", "106", "550", "633", "022")) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val totalBet = activeStakes.values.sum()

    fun addPick(key: String, pick: TripleBetPick) {
        if (isSpinning) return
        activeBets = activeBets + (key to pick)
        activeStakes = activeStakes.toMutableMap().apply {
            this[key] = (this[key] ?: 0.0) + selectedChip
        }
    }

    fun evaluateCode(codeInt: Int): Double {
        val h = codeInt / 100
        val t = (codeInt / 10) % 10
        val o = codeInt % 10
        var total = 0.0
        activeBets.forEach { (key, pick) ->
            val stake = activeStakes[key] ?: 0.0
            if (stake > 0) {
                val hit = when (pick.type) {
                    TripleBetType.ODD -> codeInt % 2 == 1
                    TripleBetType.EVEN -> codeInt % 2 == 0
                    TripleBetType.LOW -> codeInt in 0..499
                    TripleBetType.HIGH -> codeInt in 500..999
                    TripleBetType.HUNDRED -> h == pick.value
                    TripleBetType.TEN -> t == pick.value
                    TripleBetType.SINGLE -> o == pick.value
                }
                if (hit) total += stake * pick.multiplier
            }
        }
        return total
    }

    fun pickOutcomeCode(): String {
        val forced = adminConfig.tripleChanceForcedCode.filter { it.isDigit() }
        if (forced.length == 3) return forced

        return when (adminConfig.tripleChanceOutcomeMode) {
            "PLAYER_WIN" -> {
                val winCode = (0..999).shuffled().firstOrNull { evaluateCode(it) > totalBet }
                    ?: Random.nextInt(0, 1000)
                String.format(Locale.US, "%03d", winCode)
            }
            "HOUSE_WIN" -> {
                val loseCode = (0..999).shuffled().firstOrNull { evaluateCode(it) <= 0.01 }
                    ?: (0..999).minByOrNull { evaluateCode(it) } ?: 0
                String.format(Locale.US, "%03d", loseCode)
            }
            else -> String.format(Locale.US, "%03d", Random.nextInt(0, 1000))
        }
    }

    fun startSpin() {
        if (isSpinning) return
        if (totalBet <= 0.0) {
            resultIsWin = false
            resultMessage = "Tap ODD / EVEN / LOW / HIGH or range blocks to place bet!"
            return
        }
        if (walletBalance < totalBet) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(totalBet, "Triple Chance Bet")) return

        isSpinning = true
        resultMessage = null
        val targetCode = pickOutcomeCode()
        val codeInt = targetCode.toIntOrNull() ?: 0
        wheelRot += 1080f + (codeInt % 10) * 36f

        coroutineScope.launch {
            delay(2250)
            dOuter = targetCode[0].digitToInt()
            dMiddle = targetCode[1].digitToInt()
            dInner = targetCode[2].digitToInt()
            historyCodes = (listOf(targetCode) + historyCodes).take(8)

            val payout = evaluateCode(codeInt)
            val rounded = String.format(Locale.US, "%.2f", payout).toDouble()
            if (rounded > 0.0) {
                repository.recordWin(rounded, "Triple Chance #$targetCode")
                resultIsWin = true
                resultMessage = "🎯 Result $targetCode — WON ₹${String.format(Locale.US, "%.2f", rounded)}!"
            } else {
                repository.recordLoss(totalBet, "Triple Chance #$targetCode")
                resultIsWin = false
                resultMessage = "Result $targetCode — Try next round!"
            }
            isSpinning = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "TRIPLE CHANCE",
                badge = "9X",
                subtitle = "Kingmidas 3-Ring 000-999 Wheel",
                accentColor = Color(0xFFE040FB),
                walletBalance = walletBalance,
                backTestTag = "triple_chance_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF1A092B),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 3 Concentric Wheel + 3 Digit Gold Vertical Window
            Surface(
                color = Color(0xFF2B0E47),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            rotate(animRot, pivot = c) {
                                // Outer Ring (Purple/Blue)
                                for (i in 0..9) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFF4527A0) else Color(0xFF283593),
                                        startAngle = i * 36f,
                                        sweepAngle = 36f,
                                        useCenter = true
                                    )
                                }
                            }
                            rotate(-animRot * 0.8f, pivot = c) {
                                // Middle Ring (Pink/Purple)
                                val pad = size.width * 0.16f
                                for (i in 0..9) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFF8E24AA) else Color(0xFF6A1B9A),
                                        startAngle = i * 36f,
                                        sweepAngle = 36f,
                                        useCenter = true,
                                        topLeft = Offset(pad, pad),
                                        size = Size(size.width - pad * 2, size.height - pad * 2)
                                    )
                                }
                            }
                            rotate(animRot * 1.2f, pivot = c) {
                                // Inner Ring (Red/Crimson)
                                val pad2 = size.width * 0.32f
                                for (i in 0..9) {
                                    drawArc(
                                        color = if (i % 2 == 0) Color(0xFFC62828) else Color(0xFF880E4F),
                                        startAngle = i * 36f,
                                        sweepAngle = 36f,
                                        useCenter = true,
                                        topLeft = Offset(pad2, pad2),
                                        size = Size(size.width - pad2 * 2, size.height - pad2 * 2)
                                    )
                                }
                            }
                            drawCircle(color = GoldPrimary, radius = size.minDimension / 2f, style = Stroke(3f))
                        }

                        // Golden Vertical Frame Showing 3 Winning Digits
                        Surface(
                            color = Color(0xFF1A072E),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(2.dp, GoldPrimary)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(dOuter.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                Text(dMiddle.toString(), color = GoldLight, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                Text(dInner.toString(), color = Color(0xFF69F0AE), fontWeight = FontWeight.Black, fontSize = 17.sp)
                            }
                        }
                    }

                    // History Stack Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("RECENT CODES", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            historyCodes.take(5).forEachIndexed { idx, code ->
                                Surface(
                                    color = if (idx == 0) GoldPrimary else Color(0xFF1F0C36),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = code,
                                        color = if (idx == 0) Color.Black else Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Exact Match Pays: 1.95x (Odd/Even/Low/High) • 9.0x (Blocks)",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // ODD / EVEN / LOW / HIGH (WIN 1.95x)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TripleZoneTile("ODD", "All odd numbers", TripleBetType.ODD, 0, 1.95, Color(0xFF00897B), activeStakes["ODD"] ?: 0.0, Modifier.weight(1f)) {
                    addPick("ODD", TripleBetPick(TripleBetType.ODD, 0, "ODD", 1.95))
                }
                TripleZoneTile("EVEN", "All even numbers", TripleBetType.EVEN, 0, 1.95, Color(0xFFE53935), activeStakes["EVEN"] ?: 0.0, Modifier.weight(1f)) {
                    addPick("EVEN", TripleBetPick(TripleBetType.EVEN, 0, "EVEN", 1.95))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TripleZoneTile("LOW", "000 - 499", TripleBetType.LOW, 0, 1.95, Color(0xFFE53935), activeStakes["LOW"] ?: 0.0, Modifier.weight(1f)) {
                    addPick("LOW", TripleBetPick(TripleBetType.LOW, 0, "LOW", 1.95))
                }
                TripleZoneTile("HIGH", "500 - 999", TripleBetType.HIGH, 0, 1.95, Color(0xFF00897B), activeStakes["HIGH"] ?: 0.0, Modifier.weight(1f)) {
                    addPick("HIGH", TripleBetPick(TripleBetType.HIGH, 0, "HIGH", 1.95))
                }
            }

            // 100s, 10s, Single Digits (9X Blocks)
            TripleBlockGrid(
                title = "000 - 999 (9X)",
                labels = (0..9).map { "${it}00-${it}99" },
                prefix = "H_",
                stakes = activeStakes
            ) { idx ->
                addPick("H_$idx", TripleBetPick(TripleBetType.HUNDRED, idx, "${idx}00-${idx}99", 9.0))
            }

            TripleBlockGrid(
                title = "00 - 99 (9X)",
                labels = (0..9).map { "${it}0-${it}9" },
                prefix = "T_",
                stakes = activeStakes
            ) { idx ->
                addPick("T_$idx", TripleBetPick(TripleBetType.TEN, idx, "${idx}0-${idx}9", 9.0))
            }

            TripleBlockGrid(
                title = "0 - 9 (9X)",
                labels = (0..9).map { "$it" },
                prefix = "S_",
                stakes = activeStakes
            ) { idx ->
                addPick("S_$idx", TripleBetPick(TripleBetType.SINGLE, idx, "$idx", 9.0))
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            // Chip Selector & Spin Button
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CasinoChipSelectorRow(
                        chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                        selectedChip = selectedChip,
                        enabled = !isSpinning,
                        onSelectChip = { selectedChip = it }
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                activeBets = emptyMap()
                                activeStakes = emptyMap()
                                resultMessage = null
                            },
                            enabled = !isSpinning && totalBet > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("CLEAR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { startSpin() },
                            enabled = !isSpinning,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("triple_chance_spin_btn")
                        ) {
                            Text(
                                text = if (isSpinning) "SPINNING RINGS..." else "SPIN TRIPLE WHEEL (₹${totalBet.toInt()}) 🎯",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.TRIPLE_CHANCE,
                repository = repository
            )
        }
    }
}

@Composable
private fun TripleZoneTile(
    title: String,
    subtitle: String,
    type: TripleBetType,
    value: Int,
    mult: Double,
    bgColor: Color,
    stake: Double,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (stake > 0) 2.dp else 1.dp, if (stake > 0) GoldPrimary else Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .height(54.dp)
            .clickable { onClick() }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(
                text = if (stake > 0) "BET ₹${stake.toInt()}" else subtitle,
                color = if (stake > 0) GoldLight else Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun TripleBlockGrid(
    title: String,
    labels: List<String>,
    prefix: String,
    stakes: Map<String, Double>,
    onTapIndex: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp)
        for (row in 0..1) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0..4) {
                    val idx = row * 5 + col
                    val stake = stakes["$prefix$idx"] ?: 0.0
                    val bg = if ((idx + row) % 2 == 0) Color(0xFF00897B) else Color(0xFFE53935)
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(if (stake > 0) 2.dp else 1.dp, if (stake > 0) GoldPrimary else Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clickable { onTapIndex(idx) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(labels[idx], color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            if (stake > 0) {
                                Text("₹${stake.toInt()}", color = GoldLight, fontSize = 8.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}
