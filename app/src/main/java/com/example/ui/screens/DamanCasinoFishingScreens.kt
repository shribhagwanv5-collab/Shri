package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

// =============================================================================
// 5. MEGA FISHING (JILI OCEAN HUNTER HARPOON ARCADE)
// =============================================================================
private data class OceanFishTarget(
    val id: String,
    val name: String,
    val emoji: String,
    val multiplier: Double,
    val hitChance: Double,
    val color: Color,
    val laneY: Float,
    val speed: Float
)

@Composable
fun DamanMegaFishingScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val targets = remember {
        listOf(
            OceanFishTarget("clown", "Clownfish", "🐠", 2.0, 0.56, Color(0xFFFF9100), 0.25f, 1.2f),
            OceanFishTarget("puffer", "Pufferfish", "🐡", 3.5, 0.38, Color(0xFFFFEB3B), 0.44f, 0.95f),
            OceanFishTarget("turtle", "Sea Turtle", "🐢", 5.0, 0.28, Color(0xFF00E676), 0.62f, 0.8f),
            OceanFishTarget("shark", "Golden Shark", "🦈", 12.0, 0.14, Color(0xFF00E5FF), 0.36f, 1.45f),
            OceanFishTarget("dragon", "Dragon Boss", "🐉", 50.0, 0.05, Color(0xFFFFD700), 0.52f, 1.15f)
        )
    }

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedTarget by remember { mutableStateOf(targets[0]) }
    var isFiring by remember { mutableStateOf(false) }
    var laserProgress by remember { mutableFloatStateOf(0f) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val swimTransition = rememberInfiniteTransition(label = "ocean_swim")
    val swimPhase by swimTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "swim_phase"
    )

    fun fireHarpoon(target: OceanFishTarget = selectedTarget) {
        if (isFiring) return
        selectedTarget = target
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to fire Mega Fishing Cannon."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Mega Fishing Shot ₹${selectedChip.toInt()} (${target.name})")) {
            return
        }

        isFiring = true
        statusBanner = null
        CasinoSoundEffects.playClick()

        scope.launch {
            for (s in 1..6) {
                laserProgress = s / 6f
                delay(40L)
            }
            val caught = when (adminConfig.damanFishingOutcomeMode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextDouble() < target.hitChance
            }
            if (caught) {
                val payout = round((selectedChip * target.multiplier) * 100.0) / 100.0
                repository.recordWin(payout, "Mega Fishing Catch ${target.name} ${target.multiplier}x")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "${target.emoji} CAUGHT ${target.name.uppercase()} (${target.multiplier}x)! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Mega Fishing Escaped (${target.name})")
                statusIsWin = false
                statusBanner = "🌊 ${target.name} Dodged the Net! -₹${selectedChip.toInt()}"
            }
            delay(180L)
            laserProgress = 0f
            isFiring = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "MEGA FISHING",
                badge = "JILI",
                subtitle = "Ocean Hunter Harpoon • Catch Dragon Boss up to 50x",
                accentColor = Color(0xFF18FFFF),
                walletBalance = walletBalance,
                backTestTag = "daman_fishing_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF04141D)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Interactive Ocean Reef Canvas
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF052436)),
                border = BorderStroke(1.5.dp, Color(0xFF18FFFF).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF06324B), Color(0xFF052236), Color(0xFF031521))
                            )
                        )
                        // Bubbles
                        for (i in 0..8) {
                            val bx = w * ((i * 0.13f + 0.05f) % 0.95f)
                            val by = h * (1f - ((swimPhase + i * 0.17f) % 1f))
                            drawCircle(Color.White.copy(alpha = 0.18f), radius = 4f + (i % 3) * 2f, center = Offset(bx, by))
                        }

                        var lockedX = w * 0.5f
                        var lockedY = h * 0.4f
                        targets.forEachIndexed { idx, fish ->
                            val fx = ((swimPhase * fish.speed + idx * 0.22f) % 1.15f - 0.08f) * w
                            val fy = h * fish.laneY + sin(swimPhase * 6.28f + idx) * 10f
                            val isSel = fish.id == selectedTarget.id
                            if (isSel) {
                                lockedX = fx.coerceIn(30f, w - 30f)
                                lockedY = fy
                                drawCircle(
                                    color = GoldPrimary.copy(alpha = 0.75f),
                                    radius = 32f,
                                    center = Offset(lockedX, lockedY),
                                    style = Stroke(width = 3f)
                                )
                            }
                            drawCircle(
                                color = fish.color.copy(alpha = 0.30f),
                                radius = if (fish.id == "dragon") 26f else 20f,
                                center = Offset(fx, fy)
                            )
                            drawOval(
                                color = fish.color,
                                topLeft = Offset(fx - 18f, fy - 11f),
                                size = Size(36f, 22f)
                            )
                        }

                        // Cannon Base
                        val cannonPos = Offset(w * 0.5f, h * 0.90f)
                        drawCircle(GoldPrimary, radius = 24f, center = cannonPos)
                        drawCircle(Color(0xFF06324B), radius = 14f, center = cannonPos)

                        if (laserProgress > 0f) {
                            val tipX = cannonPos.x + (lockedX - cannonPos.x) * laserProgress
                            val tipY = cannonPos.y + (lockedY - cannonPos.y) * laserProgress
                            drawLine(
                                color = Color(0xFF18FFFF),
                                start = cannonPos,
                                end = Offset(tipX, tipY),
                                strokeWidth = 6f
                            )
                            drawCircle(GoldPrimary.copy(alpha = 0.8f), radius = 14f, center = Offset(tipX, tipY))
                        }
                    }

                    Surface(
                        color = DarkBackground.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "LOCKED: ${selectedTarget.emoji} ${selectedTarget.name} (${selectedTarget.multiplier}x)",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Target Fish Selector Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(targets, key = { it.id }) { fish ->
                    val sel = fish.id == selectedTarget.id
                    Surface(
                        color = if (sel) fish.color.copy(alpha = 0.25f) else DarkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, if (sel) fish.color else DarkBorder),
                        modifier = Modifier
                            .clickable(enabled = !isFiring) { selectedTarget = fish }
                            .testTag("daman_fishing_target_${fish.id}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(fish.emoji, fontSize = 22.sp)
                            Text(fish.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Text("${fish.multiplier}x", color = fish.color, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isFiring) selectedChip = it }
            )

            Button(
                onClick = { fireHarpoon(selectedTarget) },
                enabled = !isFiring,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18FFFF)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("daman_fishing_fire_btn")
            ) {
                Text(
                    text = if (isFiring) "FIRING HARPOON NET..." else "FIRE HARPOON ₹${selectedChip.toInt()} AT ${selectedTarget.emoji} ${selectedTarget.multiplier}x",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_MEGA_FISHING, repository = repository)
        }
    }
}

// =============================================================================
// 6. DAMAN KENO 10-BALL (1–40 GRID, PICK 1–8 NUMBERS, UP TO 50X)
// =============================================================================
@Composable
fun DamanKenoScreen(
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
    var pickedNumbers by remember { mutableStateOf(setOf(7, 14, 21, 28, 35)) }
    var drawnBalls by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isDrawing by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun payoutMultiplier(picks: Int, hits: Int): Double {
        if (picks == 0 || hits == 0) return 0.0
        val table = mapOf(
            1 to mapOf(1 to 3.6),
            2 to mapOf(1 to 1.2, 2 to 5.2),
            3 to mapOf(2 to 2.8, 3 to 12.0),
            4 to mapOf(2 to 1.8, 3 to 5.5, 4 to 22.0),
            5 to mapOf(2 to 1.3, 3 to 3.4, 4 to 11.0, 5 to 35.0),
            6 to mapOf(3 to 2.5, 4 to 7.0, 5 to 18.0, 6 to 42.0),
            7 to mapOf(3 to 1.9, 4 to 4.8, 5 to 12.0, 6 to 28.0, 7 to 48.0),
            8 to mapOf(3 to 1.6, 4 to 3.5, 5 to 9.0, 6 to 20.0, 7 to 36.0, 8 to 50.0)
        )
        return table[picks]?.get(hits) ?: 0.0
    }

    fun playKenoDraw() {
        if (isDrawing) return
        if (pickedNumbers.isEmpty()) {
            statusIsWin = false
            statusBanner = "Pick at least 1 number (up to 8) on the Keno board!"
            return
        }
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Daman Keno."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Daman Keno Bet ₹${selectedChip.toInt()} (${pickedNumbers.size} Picks)")) {
            return
        }

        isDrawing = true
        drawnBalls = emptyList()
        statusBanner = null

        scope.launch {
            val pool = (1..40).toList()
            val pickedList = pickedNumbers.toList()
            val nonPicked = pool.filter { it !in pickedNumbers }.shuffled()

            val targetDraw = when (adminConfig.damanKenoOutcomeMode) {
                "PLAYER_WIN" -> {
                    val forceHits = pickedList.size.coerceAtMost(4).coerceAtLeast(2)
                    (pickedList.shuffled().take(forceHits) + nonPicked.take(10 - forceHits)).shuffled()
                }
                "HOUSE_WIN" -> {
                    nonPicked.take(10)
                }
                else -> pool.shuffled().take(10)
            }

            val animated = mutableListOf<Int>()
            for (ball in targetDraw) {
                animated.add(ball)
                drawnBalls = animated.toList()
                delay(65L)
            }

            val hits = targetDraw.count { it in pickedNumbers }
            val mult = payoutMultiplier(pickedNumbers.size, hits)
            if (mult > 0.0) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Daman Keno Win ($hits/${pickedNumbers.size} Hits • ${mult}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🎱 $hits/${pickedNumbers.size} HITS (${mult}x)! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Daman Keno ($hits/${pickedNumbers.size} Hits)")
                statusIsWin = false
                statusBanner = "🎱 Only $hits/${pickedNumbers.size} Hits • Better Luck Next Draw (-₹${selectedChip.toInt()})"
            }
            isDrawing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DAMAN KENO",
                badge = "DAMAN",
                subtitle = "1–40 Keno Board • 10 Balls Drawn • Up to 50x Payout",
                accentColor = Color(0xFFE040FB),
                walletBalance = walletBalance,
                backTestTag = "daman_keno_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0E0819)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SELECTED: ${pickedNumbers.size}/8",
                    color = Color(0xFFE040FB),
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (!isDrawing) pickedNumbers = (1..40).shuffled().take(5).toSet()
                        },
                        enabled = !isDrawing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("⚡ QUICK 5", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldLight)
                    }
                    OutlinedButton(
                        onClick = { if (!isDrawing) pickedNumbers = emptySet() },
                        enabled = !isDrawing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("CLEAR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                    }
                }
            }

            // 5 rows x 8 columns = 1..40
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF170D28)),
                border = BorderStroke(1.5.dp, Color(0xFFE040FB).copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in 0..4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (col in 1..8) {
                                val num = row * 8 + col
                                val isPicked = num in pickedNumbers
                                val isDrawn = num in drawnBalls
                                val isHit = isPicked && isDrawn
                                Surface(
                                    color = when {
                                        isHit -> NeonGreen
                                        isDrawn -> Color(0xFFFF6D00)
                                        isPicked -> Color(0xFFE040FB)
                                        else -> DarkSurfaceVariant
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isHit) Color.White else if (isPicked) Color.White.copy(alpha = 0.6f) else DarkBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clickable(enabled = !isDrawing) {
                                            pickedNumbers = if (isPicked) {
                                                pickedNumbers - num
                                            } else if (pickedNumbers.size < 8) {
                                                pickedNumbers + num
                                            } else {
                                                pickedNumbers
                                            }
                                        }
                                        .testTag("daman_keno_num_$num")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = num.toString(),
                                            color = if (isHit || isPicked || isDrawn) DarkBackground else TextPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isDrawing) selectedChip = it }
            )

            Button(
                onClick = { playKenoDraw() },
                enabled = !isDrawing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE040FB)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("daman_keno_play_btn")
            ) {
                Text(
                    text = if (isDrawing) "DRAWING 10 KENO BALLS..." else "DRAW 10 BALLS • BET ₹${selectedChip.toInt()} 🎱",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_KENO, repository = repository)
        }
    }
}

// =============================================================================
// 7. 7 UP DOWN (LUCKY 7 DUAL DICE CASINO TABLE)
// =============================================================================
@Composable
fun Daman7UpDownScreen(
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
    var selectedZone by remember { mutableStateOf("UP") } // "DOWN", "SEVEN", "UP"
    var die1 by remember { mutableIntStateOf(4) }
    var die2 by remember { mutableIntStateOf(5) }
    var isRolling by remember { mutableStateOf(false) }
    var recentSums by remember { mutableStateOf(listOf(9, 4, 7, 11, 5, 8, 3)) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun roll7UpDown() {
        if (isRolling) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play 7 Up Down."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "7 Up Down Bet ₹${selectedChip.toInt()} ($selectedZone)")) {
            return
        }

        isRolling = true
        statusBanner = null

        scope.launch {
            repeat(6) {
                die1 = Random.nextInt(1, 7)
                die2 = Random.nextInt(1, 7)
                delay(55L)
            }

            val mode = adminConfig.daman7UpDownOutcomeMode
            val targetPair: Pair<Int, Int> = when (mode) {
                "PLAYER_WIN" -> when (selectedZone) {
                    "DOWN" -> listOf(1 to 2, 2 to 3, 1 to 4, 2 to 4).random()
                    "SEVEN" -> listOf(1 to 6, 2 to 5, 3 to 4).random()
                    else -> listOf(4 to 5, 5 to 6, 3 to 6, 4 to 4).random()
                }
                "HOUSE_WIN" -> when (selectedZone) {
                    "DOWN" -> listOf(4 to 5, 5 to 6, 3 to 4).random()
                    "SEVEN" -> listOf(1 to 3, 5 to 5, 2 to 4).random()
                    else -> listOf(1 to 2, 2 to 3, 3 to 4).random()
                }
                else -> Random.nextInt(1, 7) to Random.nextInt(1, 7)
            }

            die1 = targetPair.first
            die2 = targetPair.second
            val sum = die1 + die2
            recentSums = (listOf(sum) + recentSums).take(12)

            val mult = when {
                selectedZone == "DOWN" && sum in 2..6 -> 2.0
                selectedZone == "SEVEN" && sum == 7 -> 5.0
                selectedZone == "UP" && sum in 8..12 -> 2.0
                else -> 0.0
            }

            if (mult > 0.0) {
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "7 Up Down Win ($die1+$die2=$sum • ${mult}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "🎲 $die1 + $die2 = $sum! Won ₹${String.format(Locale.US, "%.2f", payout)} (${mult}x)"
            } else {
                repository.recordLoss(selectedChip, "7 Up Down Miss ($die1+$die2=$sum)")
                statusIsWin = false
                statusBanner = "🎲 Rolled $die1 + $die2 = $sum • Missed $selectedZone (-₹${selectedChip.toInt()})"
            }
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "7 UP DOWN",
                badge = "DAMAN",
                subtitle = "2–6 Down (2x) • Lucky 7 (5x) • 8–12 Up (2x)",
                accentColor = Color(0xFFFF5252),
                walletBalance = walletBalance,
                backTestTag = "daman_7updown_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF12080E)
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
                items(recentSums) { s ->
                    val badgeColor = when {
                        s == 7 -> GoldPrimary
                        s > 7 -> NeonGreen
                        else -> Color(0xFFFF5252)
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "$s",
                            color = badgeColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1018)),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("TOTAL SUM: ${die1 + die2}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        DicePipSquare(value = die1)
                        DicePipSquare(value = die2)
                    }
                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("DOWN", "2–6 DOWN", "2.0x"),
                            Triple("SEVEN", "LUCKY 7", "5.0x"),
                            Triple("UP", "8–12 UP", "2.0x")
                        ).forEach { (key, title, mult) ->
                            val sel = selectedZone == key
                            val zoneColor = when (key) {
                                "DOWN" -> Color(0xFFFF5252)
                                "SEVEN" -> GoldPrimary
                                else -> NeonGreen
                            }
                            Surface(
                                color = if (sel) zoneColor else DarkSurfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, if (sel) Color.White else zoneColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isRolling) { selectedZone = key }
                                    .testTag("daman_7updown_zone_$key")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    Text(title, color = if (sel) DarkBackground else Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    Text(mult, color = if (sel) DarkBackground else zoneColor, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isRolling) selectedChip = it }
            )

            Button(
                onClick = { roll7UpDown() },
                enabled = !isRolling,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("daman_7updown_roll_btn")
            ) {
                Text(
                    text = if (isRolling) "SHAKING DICE CUP..." else "ROLL DICE ₹${selectedChip.toInt()} ON $selectedZone 🎲",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_7UP_DOWN, repository = repository)
        }
    }
}

@Composable
private fun DicePipSquare(value: Int) {
    Surface(
        color = Color(0xFFFFFBF2),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, GoldPrimary),
        shadowElevation = 6.dp,
        modifier = Modifier.size(68.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val w = size.width
            val h = size.height
            val r = 6.5f
            val dots = when (value) {
                1 -> listOf(Offset(w * 0.5f, h * 0.5f))
                2 -> listOf(Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f))
                3 -> listOf(Offset(w * 0.25f, h * 0.25f), Offset(w * 0.5f, h * 0.5f), Offset(w * 0.75f, h * 0.75f))
                4 -> listOf(Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), Offset(w * 0.75f, h * 0.75f))
                5 -> listOf(Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.25f), Offset(w * 0.5f, h * 0.5f), Offset(w * 0.25f, h * 0.75f), Offset(w * 0.75f, h * 0.75f))
                else -> listOf(Offset(w * 0.25f, h * 0.2f), Offset(w * 0.75f, h * 0.2f), Offset(w * 0.25f, h * 0.5f), Offset(w * 0.75f, h * 0.5f), Offset(w * 0.25f, h * 0.8f), Offset(w * 0.75f, h * 0.8f))
            }
            dots.forEach { pt ->
                drawCircle(color = if (value == 1) Color(0xFFD32F2F) else Color(0xFF111827), radius = r, center = pt)
            }
        }
    }
}

// =============================================================================
// 8. JHANDI MUNDA (LANGUR BURJA — 6 DICE TRADITIONAL INDIAN DAMAN TABLE)
// =============================================================================
private data class JhandiSymbol(val id: String, val name: String, val emoji: String, val color: Color)

@Composable
fun DamanJhandiMundaScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    val symbols = remember {
        listOf(
            JhandiSymbol("spade", "Spade", "♠️", Color(0xFF90CAF9)),
            JhandiSymbol("heart", "Heart", "♥️", Color(0xFFFF5252)),
            JhandiSymbol("diamond", "Diamond", "♦️", Color(0xFFFF8A65)),
            JhandiSymbol("club", "Club", "♣️", Color(0xFF69F0AE)),
            JhandiSymbol("crown", "Crown", "👑", GoldPrimary),
            JhandiSymbol("flag", "Flag", "🚩", Color(0xFFFFB300))
        )
    }

    var selectedChip by remember { mutableDoubleStateOf(20.0) }
    var selectedSymbol by remember { mutableStateOf(symbols[4]) } // Crown default
    var rolledFaces by remember { mutableStateOf(List(6) { symbols[it % 6] }) }
    var isRolling by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    fun rollJhandiMunda() {
        if (isRolling) return
        if (walletBalance < selectedChip) {
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to play Jhandi Munda."
            return
        }
        if (!repository.deductBetAmount(selectedChip, "Jhandi Munda Bet ₹${selectedChip.toInt()} (${selectedSymbol.name})")) {
            return
        }

        isRolling = true
        statusBanner = null

        scope.launch {
            repeat(6) {
                rolledFaces = List(6) { symbols.random() }
                delay(65L)
            }

            val others = symbols.filter { it.id != selectedSymbol.id }
            val finalFaces = when (adminConfig.damanJhandiMundaOutcomeMode) {
                "PLAYER_WIN" -> {
                    val matchCount = Random.nextInt(2, 5)
                    (List(matchCount) { selectedSymbol } + List(6 - matchCount) { others.random() }).shuffled()
                }
                "HOUSE_WIN" -> {
                    val matchCount = if (Random.nextBoolean()) 0 else 1
                    (List(matchCount) { selectedSymbol } + List(6 - matchCount) { others.random() }).shuffled()
                }
                else -> List(6) { symbols.random() }
            }

            rolledFaces = finalFaces
            val matches = finalFaces.count { it.id == selectedSymbol.id }

            if (matches >= 2) {
                val mult = matches.toDouble() // 2 matches = 2x, 3 matches = 3x ... 6 matches = 6x
                val payout = round((selectedChip * mult) * 100.0) / 100.0
                repository.recordWin(payout, "Jhandi Munda $matches× ${selectedSymbol.name} (${mult}x)")
                CasinoSoundEffects.playBigWin()
                statusIsWin = true
                statusBanner = "${selectedSymbol.emoji} $matches MATCHES (${mult.toInt()}x)! Won ₹${String.format(Locale.US, "%.2f", payout)}"
            } else {
                repository.recordLoss(selectedChip, "Jhandi Munda Only $matches Match (${selectedSymbol.name})")
                statusIsWin = false
                statusBanner = "${selectedSymbol.emoji} Only $matches Match (Need 2+ to Win) • -₹${selectedChip.toInt()}"
            }
            isRolling = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "JHANDI MUNDA",
                badge = "DAMAN",
                subtitle = "Langur Burja • 6 Dice • 2 to 6 Matches Pay 2x–6x",
                accentColor = Color(0xFFFF9100),
                walletBalance = walletBalance,
                backTestTag = "daman_jhandi_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF140C07)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 6 Rolled Dice Tray
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1F130B)),
                border = BorderStroke(1.5.dp, Color(0xFFFF9100).copy(alpha = 0.65f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("6-DICE CUP RESULT", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rolledFaces.forEach { sym ->
                            val isMatch = sym.id == selectedSymbol.id
                            Surface(
                                color = if (isMatch) sym.color.copy(alpha = 0.25f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, if (isMatch) sym.color else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(sym.emoji, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Pick Your Betting Symbol (2x3 Grid)
            Text("CHOOSE SYMBOL TO BET ON (2+ MATCHES WIN)", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                symbols.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { sym ->
                            val sel = selectedSymbol.id == sym.id
                            Surface(
                                color = if (sel) sym.color else DarkSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, if (sel) Color.White else sym.color.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isRolling) { selectedSymbol = sym }
                                    .testTag("daman_jhandi_sym_${sym.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    Text(sym.emoji, fontSize = 24.sp)
                                    Text(
                                        text = sym.name.uppercase(),
                                        color = if (sel) DarkBackground else Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(message = statusBanner, isWin = statusIsWin)
            }

            CasinoChipSelectorRow(
                chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0, 1000.0),
                selectedChip = selectedChip,
                onSelectChip = { if (!isRolling) selectedChip = it }
            )

            Button(
                onClick = { rollJhandiMunda() },
                enabled = !isRolling,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("daman_jhandi_roll_btn")
            ) {
                Text(
                    text = if (isRolling) "ROLLING 6 DICE..." else "ROLL 6 DICE ₹${selectedChip.toInt()} ON ${selectedSymbol.emoji}",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            InGameBetHistorySection(screen = AppScreen.DAMAN_JHANDI_MUNDA, repository = repository)
        }
    }
}
