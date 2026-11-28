package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun FruitDartScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var wheelAngle by remember { mutableStateOf(0f) }
    var dartsLeft by remember { mutableStateOf(5) }
    var totalMult by remember { mutableStateOf(0.0) }
    var stuckAngles by remember { mutableStateOf<List<Float>>(emptyList()) }
    var lastHitLabel by remember { mutableStateOf("Tap THROW DART to hit Fruits & avoid Bombs!") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    // 8 wedges on wheel: 2 Bombs, 6 Fruits
    val wedgeLabels = remember {
        listOf("🍉 0.5x", "💣 BOMB", "🍍 0.8x", "🍎 0.6x", "💣 BOMB", "🥭 1.0x", "🍇 0.7x", "⭐ 1.8x")
    }
    val wedgeMults = remember { listOf(0.5, -1.0, 0.8, 0.6, -1.0, 1.0, 0.7, 1.8) }
    val wedgeColors = remember {
        listOf(
            Color(0xFF43A047), Color(0xFF212121), Color(0xFFFFB300), Color(0xFFE53935),
            Color(0xFF212121), Color(0xFFFF9100), Color(0xFF8E24AA), Color(0xFFFFD600)
        )
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (isPlaying) {
            delay(16L)
            val speed = when (repository.adminConfig.value.fruitDartOutcomeMode) {
                "HOUSE_WIN" -> 6.8f
                "PLAYER_WIN" -> 2.8f
                else -> 4.6f
            }
            wheelAngle = (wheelAngle + speed) % 360f
        }
    }

    fun endDartMatch(won: Boolean, mult: Double, msg: String) {
        isPlaying = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Fruit Dart (${String.format(Locale.US, "%.2f", mult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Fruit Dart Bomb/Bust")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun startDartGame() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Fruit Dart Bet")) return
        activeStake = selectedStake
        dartsLeft = 5
        totalMult = 0.0
        stuckAngles = emptyList()
        lastHitLabel = "Wheel spinning! Throw darts on glowing fruits!"
        resultMessage = null
        isPlaying = true
    }

    fun throwDart() {
        if (!isPlaying || dartsLeft <= 0) return
        dartsLeft--
        // Bottom edge pointer is at 90 degrees in Canvas coordinates
        val mode = repository.adminConfig.value.fruitDartOutcomeMode
        var hitRel = (90f - wheelAngle + 360f) % 360f
        var wedgeIdx = ((hitRel / 45f).toInt()) % 8

        if (mode == "PLAYER_WIN" && wedgeMults[wedgeIdx] < 0) {
            wedgeIdx = 7 // snap to Golden Star Fruit
            hitRel = wedgeIdx * 45f + 22f
        } else if (mode == "HOUSE_WIN" && dartsLeft <= 3) {
            wedgeIdx = 1 // Deterministic Bomb under HOUSE_WIN
            hitRel = wedgeIdx * 45f + 22f
        }

        stuckAngles = stuckAngles + hitRel
        val hitVal = wedgeMults[wedgeIdx]
        if (hitVal < 0) {
            endDartMatch(false, 0.0, "💣 BOOM! Dart hit a Bomb Wedge!")
        } else {
            totalMult += hitVal
            lastHitLabel = "Hit ${wedgeLabels[wedgeIdx]}! Total: ${String.format(Locale.US, "%.2f", totalMult)}x"
            if (dartsLeft == 0) {
                val finalMult = if (mode == "PLAYER_WIN") totalMult.coerceAtLeast(1.6) else totalMult.coerceAtLeast(0.5)
                endDartMatch(true, finalMult, "🎯 5/5 Darts Landed!")
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "FRUIT DART MASTER",
                badge = "5 DARTS",
                subtitle = "Throw Darts on Spinning Fruit Wheel",
                accentColor = Color(0xFFFF3D00),
                walletBalance = walletBalance,
                backTestTag = "fruit_dart_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.FRUIT_DART
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = DarkSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🎯 Darts Left: $dartsLeft", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("Multiplier: ${String.format(Locale.US, "%.2f", totalMult)}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.6f)),
                color = Color(0xFF0A241E),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = size.minDimension * 0.36f
                        val cx = size.width / 2f
                        val cy = size.height * 0.44f
                        val topLeft = Offset(cx - radius, cy - radius)
                        val arcSize = Size(radius * 2f, radius * 2f)

                        for (i in 0 until 8) {
                            drawArc(
                                color = wedgeColors[i],
                                startAngle = wheelAngle + i * 45f,
                                sweepAngle = 45f,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.55f),
                                startAngle = wheelAngle + i * 45f,
                                sweepAngle = 45f,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 2.5f)
                            )
                        }
                        drawCircle(color = Color(0xFF4E342E), radius = radius * 0.25f, center = Offset(cx, cy))

                        // Stuck darts rotating with wheel
                        stuckAngles.forEach { rel ->
                            val rad = ((wheelAngle + rel) * PI / 180.0).toFloat()
                            val x1 = cx + cos(rad) * radius * 0.72f
                            val y1 = cy + sin(rad) * radius * 0.72f
                            val x2 = cx + cos(rad) * (radius + 26f)
                            val y2 = cy + sin(rad) * (radius + 26f)
                            drawLine(Color.White, Offset(x1, y1), Offset(x2, y2), strokeWidth = 5f, cap = StrokeCap.Round)
                            drawCircle(Color(0xFF00E5FF), radius = 6f, center = Offset(x2, y2))
                        }

                        // Waiting Dart at bottom
                        val p = Path().apply {
                            moveTo(cx, cy + radius + 14f)
                            lineTo(cx - 10f, size.height - 12f)
                            lineTo(cx + 10f, size.height - 12f)
                            close()
                        }
                        drawPath(p, Color(0xFFFFD600))
                    }
                    Text(
                        text = lastHitLabel,
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                    )
                }
            }

            if (isPlaying) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { throwDart() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f).height(52.dp)
                    ) {
                        Text("🎯 THROW DART ($dartsLeft)", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    val minCashoutMult = if (adminConfig.fruitDartOutcomeMode == "HOUSE_WIN") 1.6 else 0.1
                    if (totalMult >= minCashoutMult) {
                        Button(
                            onClick = { endDartMatch(true, totalMult, "💰 Fruit Dart Cashout!") },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text("CASHOUT ₹${(activeStake * totalMult).toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startDartGame() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_fruit_dart_btn")
                ) {
                    Text("START FRUIT DART — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.FRUIT_DART,
                repository = repository
            )
        }
    }
}

private data class ChopArcadeFruit(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    val isBomb: Boolean,
    val valueMult: Double,
    var sliced: Boolean = false
)

@Composable
fun FruitChopScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var timeLeftSec by remember { mutableStateOf(20) }
    var slicedCount by remember { mutableStateOf(0) }
    var lives by remember { mutableStateOf(3) }
    var multEarned by remember { mutableStateOf(0.0) }
    var items by remember { mutableStateOf<List<ChopArcadeFruit>>(emptyList()) }
    var bladePoint by remember { mutableStateOf<Offset?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun finishChop(won: Boolean, mult: Double, msg: String) {
        if (!isPlaying) return
        isPlaying = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Fruit Chop ($slicedCount Sliced ${String.format(Locale.US, "%.2f", mult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Fruit Chop Bomb/Out")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun startChopGame() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Fruit Chop Entry")) return
        activeStake = selectedStake
        timeLeftSec = 18
        slicedCount = 0
        lives = 3
        multEarned = 0.0
        items = emptyList()
        resultMessage = null
        isPlaying = true
    }

    // Physics & spawning loop
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var tick = 0
        var nextId = 1
        while (isPlaying) {
            delay(33L)
            tick++
            val mode = repository.adminConfig.value.fruitChopOutcomeMode
            if (tick % 30 == 0) {
                timeLeftSec--
                if (timeLeftSec <= 0) {
                    if (mode == "PLAYER_WIN") {
                        val finalMult = multEarned.coerceAtLeast(1.5)
                        finishChop(true, finalMult, "🍍 TIME UP! $slicedCount Fruits Chopped!")
                    } else if (mode == "HOUSE_WIN") {
                        if (slicedCount >= 7) {
                            finishChop(true, multEarned, "🍍 TIME UP! $slicedCount Fruits Chopped!")
                        } else {
                            finishChop(false, 0.0, "🍍 Target Missed! Need 7+ Fruits ($slicedCount sliced)")
                        }
                    } else {
                        val finalMult = multEarned
                        finishChop(finalMult > 0.0, finalMult, if (finalMult > 0) "🍍 TIME UP! $slicedCount Fruits Chopped!" else "🍍 No fruits sliced!")
                    }
                    break
                }
            }

            val mutable = items.map { it.copy() }.toMutableList()
            if (tick % 16 == 0) {
                val bombProb = when (mode) {
                    "HOUSE_WIN" -> 0.52f
                    "PLAYER_WIN" -> 0f
                    else -> 0.22f
                }
                val isBomb = Random.nextFloat() < bombProb
                val colors = listOf(Color(0xFFFFCA28), Color(0xFFE53935), Color(0xFF7CB342), Color(0xFFFF9800))
                mutable.add(
                    ChopArcadeFruit(
                        id = nextId++,
                        x = 0.15f + Random.nextFloat() * 0.70f,
                        y = 0.98f,
                        vx = (Random.nextFloat() - 0.5f) * 0.015f,
                        vy = -0.044f - Random.nextFloat() * 0.016f,
                        color = if (isBomb) Color(0xFF1F2937) else colors.random(),
                        isBomb = isBomb,
                        valueMult = if (isBomb) 0.0 else 0.22
                    )
                )
            }

            mutable.forEach { f ->
                f.x += f.vx
                f.y += f.vy
                f.vy += 0.0016f // gravity
            }
            items = mutable.filter { it.y <= 1.15f && !it.sliced }
        }
    }

    fun sliceAtNormalized(nx: Float, ny: Float) {
        if (!isPlaying) return
        val hit = items.firstOrNull { !it.sliced && hypot(it.x - nx, it.y - ny) < 0.14f } ?: return
        hit.sliced = true
        if (hit.isBomb) {
            lives--
            if (lives <= 0) {
                finishChop(false, 0.0, "💣 Sliced a Bomb! Game Over!")
            }
        } else {
            slicedCount++
            multEarned = (multEarned + hit.valueMult).coerceAtMost(8.0)
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "FRUIT CHOP SLICER",
                badge = "SWIPE ⚡",
                subtitle = "Swipe/Tap Fruits to Slice • Dodge Bombs",
                accentColor = Color(0xFFFFC400),
                walletBalance = walletBalance,
                backTestTag = "fruit_chop_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.FRUIT_CHOP
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = DarkSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("⏱ ${timeLeftSec}s", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("🍍 $slicedCount • ❤️ $lives", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("🔥 ${String.format(Locale.US, "%.2f", multEarned)}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color(0xFF795548)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isPlaying) {
                            detectTapGestures { offset ->
                                bladePoint = offset
                                sliceAtNormalized(offset.x / size.width, offset.y / size.height)
                            }
                        }
                        .pointerInput(isPlaying) {
                            detectDragGestures(
                                onDrag = { change, _ ->
                                    bladePoint = change.position
                                    sliceAtNormalized(change.position.x / size.width, change.position.y / size.height)
                                },
                                onDragEnd = { bladePoint = null }
                            )
                        }
                ) {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF4E342E), Color(0xFF2B1B17)))
                    )
                    items.forEach { f ->
                        val cx = f.x * size.width
                        val cy = f.y * size.height
                        if (f.isBomb) {
                            drawCircle(Color(0xFF111827), radius = 22f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFFF1744), radius = 22f, center = Offset(cx, cy), style = Stroke(3f))
                            drawCircle(Color(0xFFFFD600), radius = 5f, center = Offset(cx + 14f, cy - 18f))
                        } else {
                            drawCircle(f.color, radius = 22f, center = Offset(cx, cy))
                            drawCircle(Color.White.copy(alpha = 0.35f), radius = 7f, center = Offset(cx - 6f, cy - 6f))
                        }
                    }
                    bladePoint?.let { bp ->
                        drawCircle(Color(0xFF00E5FF).copy(alpha = 0.55f), radius = 16f, center = bp)
                    }
                }
            }

            if (isPlaying) {
                val canCashout = if (adminConfig.fruitChopOutcomeMode == "HOUSE_WIN") slicedCount >= 7 else multEarned > 0.0
                Button(
                    onClick = {
                        if (canCashout) finishChop(true, multEarned, "💰 Cashout Early!")
                    },
                    enabled = canCashout,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        if (canCashout) "CASHOUT NOW ₹${(activeStake * multEarned).toInt()} (${String.format(Locale.US, "%.2f", multEarned)}x)" else "SLICE 7 FRUITS TO CASHOUT",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startChopGame() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_fruit_chop_btn")
                ) {
                    Text("START FRUIT CHOP — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.FRUIT_CHOP,
                repository = repository
            )
        }
    }
}
