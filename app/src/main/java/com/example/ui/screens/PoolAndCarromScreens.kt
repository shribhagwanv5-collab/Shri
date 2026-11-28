package com.example.ui.screens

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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class PoolBall(
    val id: Int,
    var x: Float, // normalized 0.08..0.92
    var y: Float, // normalized 0.12..0.88
    var vx: Float = 0f,
    var vy: Float = 0f,
    val color: Color,
    var pocketed: Boolean = false
)

@Composable
fun PoolChampsScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var shotsLeft by remember { mutableStateOf(6) }
    var aimAngleDeg by remember { mutableStateOf(0f) }
    var shotPower by remember { mutableStateOf(0.75f) }
    var balls by remember { mutableStateOf<List<PoolBall>>(emptyList()) }
    var pocketedCount by remember { mutableStateOf(0) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val pockets = remember {
        listOf(
            Offset(0.06f, 0.09f), Offset(0.50f, 0.07f), Offset(0.94f, 0.09f),
            Offset(0.06f, 0.91f), Offset(0.50f, 0.93f), Offset(0.94f, 0.91f)
        )
    }

    fun initialRack(): List<PoolBall> = listOf(
        PoolBall(0, 0.24f, 0.50f, color = Color.White),
        PoolBall(1, 0.64f, 0.50f, color = Color(0xFFFFD600)),
        PoolBall(2, 0.70f, 0.43f, color = Color(0xFF1E88E5)),
        PoolBall(3, 0.70f, 0.57f, color = Color(0xFFE53935)),
        PoolBall(8, 0.76f, 0.50f, color = Color(0xFF111827)),
        PoolBall(4, 0.76f, 0.37f, color = Color(0xFF8E24AA)),
        PoolBall(5, 0.76f, 0.63f, color = Color(0xFFFF6D00)),
        PoolBall(6, 0.82f, 0.44f, color = Color(0xFF00C853)),
        PoolBall(7, 0.82f, 0.56f, color = Color(0xFFAD1457))
    )

    fun startPoolMatch() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Pool Champs 8-Ball Entry")) return

        val liveMode = repository.adminConfig.value.poolChampsOutcomeMode
        activeStake = selectedStake
        balls = initialRack()
        shotsLeft = if (liveMode == "HOUSE_WIN") 4 else 6
        pocketedCount = 0
        aimAngleDeg = 0f
        shotPower = 0.78f
        resultMessage = null
        isPlaying = true
        isSimulating = false
    }

    fun endMatch(won: Boolean, mult: Double, msg: String) {
        isPlaying = false
        isSimulating = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Pool Champs ($pocketedCount Balls ${String.format(Locale.US, "%.2f", mult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Pool Champs ($msg)")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun shootCueBall() {
        if (!isPlaying || isSimulating || shotsLeft <= 0) return
        isSimulating = true
        shotsLeft--

        val outcomeMode = repository.adminConfig.value.poolChampsOutcomeMode
        val cue = balls.first { it.id == 0 }
        // In PLAYER_WIN mode, magnetize aim toward nearest unpocketed object ball
        var shotAngle = aimAngleDeg * (PI / 180.0)
        if (outcomeMode == "PLAYER_WIN") {
            val target = balls.firstOrNull { it.id != 0 && !it.pocketed }
            if (target != null) {
                shotAngle = kotlin.math.atan2((target.y - cue.y).toDouble(), (target.x - cue.x).toDouble())
            }
        }
        val speed = (0.022f + shotPower * 0.032f)
        val simBalls = balls.map { it.copy() }
        val simCue = simBalls.first { it.id == 0 }
        simCue.vx = (cos(shotAngle) * speed).toFloat()
        simCue.vy = (sin(shotAngle) * speed).toFloat()

        scope.launch {
            var foulCuePocket = false
            var eightBallSunk = false
            val radius = 0.028f
            repeat(75) {
                val liveMode = repository.adminConfig.value.poolChampsOutcomeMode
                val currentPocketRadius = if (liveMode == "PLAYER_WIN") 0.085f else if (liveMode == "HOUSE_WIN") 0.030f else 0.052f
                var anyMoving = false
                for (b in simBalls) {
                    if (b.pocketed) continue
                    b.x += b.vx
                    b.y += b.vy
                    b.vx *= 0.945f
                    b.vy *= 0.945f
                    if (kotlin.math.abs(b.vx) < 0.0005f) b.vx = 0f
                    if (kotlin.math.abs(b.vy) < 0.0005f) b.vy = 0f
                    if (b.vx != 0f || b.vy != 0f) anyMoving = true

                    if (b.x < 0.06f) { b.x = 0.06f; b.vx = -b.vx * 0.85f }
                    if (b.x > 0.94f) { b.x = 0.94f; b.vx = -b.vx * 0.85f }
                    if (b.y < 0.09f) { b.y = 0.09f; b.vy = -b.vy * 0.85f }
                    if (b.y > 0.91f) { b.y = 0.91f; b.vy = -b.vy * 0.85f }

                    // Check pocket capture or HOUSE_WIN rim-out
                    for (pk in pockets) {
                        val distToPocket = hypot(b.x - pk.x, b.y - pk.y)
                        if (liveMode == "HOUSE_WIN" && b.id != 0 && distToPocket < currentPocketRadius * 1.45f) {
                            b.vx = (0.5f - pk.x) * 0.04f
                            b.vy = (0.5f - pk.y) * 0.04f
                        } else if (distToPocket < currentPocketRadius) {
                            if (b.id == 0) {
                                foulCuePocket = true
                                b.x = 0.24f; b.y = 0.50f; b.vx = 0f; b.vy = 0f
                            } else {
                                b.pocketed = true
                                b.vx = 0f; b.vy = 0f
                                if (b.id == 8) eightBallSunk = true
                            }
                            break
                        }
                    }
                }

                // Pairwise elastic collisions
                for (i in simBalls.indices) {
                    val a = simBalls[i]
                    if (a.pocketed) continue
                    for (j in i + 1 until simBalls.size) {
                        val b = simBalls[j]
                        if (b.pocketed) continue
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val dist = hypot(dx, dy)
                        if (dist in 0.0001f..(radius * 2f)) {
                            val nx = dx / dist
                            val ny = dy / dist
                            val overlap = (radius * 2f - dist) * 0.5f
                            a.x -= nx * overlap; a.y -= ny * overlap
                            b.x += nx * overlap; b.y += ny * overlap
                            val dvx = a.vx - b.vx
                            val dvy = a.vy - b.vy
                            val dot = dvx * nx + dvy * ny
                            if (dot > 0f) {
                                a.vx -= dot * nx * 0.92f
                                a.vy -= dot * ny * 0.92f
                                b.vx += dot * nx * 0.92f
                                b.vy += dot * ny * 0.92f
                                if (liveMode == "PLAYER_WIN" && (a.id == 0 || b.id == 0)) {
                                    val obj = if (a.id == 0) b else a
                                    val nearestPk = pockets.minByOrNull { hypot(obj.x - it.x, obj.y - it.y) }
                                    if (nearestPk != null) {
                                        val spd = hypot(obj.vx, obj.vy).coerceAtLeast(0.025f)
                                        val pAngle = kotlin.math.atan2((nearestPk.y - obj.y).toDouble(), (nearestPk.x - obj.x).toDouble())
                                        obj.vx = (cos(pAngle) * spd).toFloat()
                                        obj.vy = (sin(pAngle) * spd).toFloat()
                                    }
                                }
                            }
                        }
                    }
                }

                balls = simBalls.map { it.copy() }
                if (!anyMoving) return@repeat
                delay(24L)
            }

            val finalMode = repository.adminConfig.value.poolChampsOutcomeMode
            val sunkNow = simBalls.count { it.id != 0 && it.pocketed }
            pocketedCount = sunkNow
            isSimulating = false

            if (foulCuePocket && finalMode == "HOUSE_WIN") {
                endMatch(false, 0.0, "🎱 Cue Ball Scratch Foul!")
            } else if (eightBallSunk && sunkNow >= 4 && finalMode != "HOUSE_WIN") {
                endMatch(true, (2.5 + sunkNow * 0.4).coerceAtMost(6.0), "🎱 8-BALL POCKETED!")
            } else if (eightBallSunk && sunkNow < 4 && finalMode != "PLAYER_WIN") {
                endMatch(false, 0.0, "🎱 Early 8-Ball Foul! Clear other balls first.")
            } else if (shotsLeft == 0) {
                if (finalMode == "PLAYER_WIN") {
                    val boostedSunk = sunkNow.coerceAtLeast(2)
                    val m = (1.5 + boostedSunk * 0.35).coerceAtMost(4.5)
                    endMatch(true, m, "🏆 Bank-Shot Finish! $boostedSunk Balls Sunk!")
                } else if (finalMode == "HOUSE_WIN") {
                    if (sunkNow >= 5) {
                        val m = (1.1 + sunkNow * 0.35).coerceAtMost(4.5)
                        endMatch(true, m, "🏆 $sunkNow Balls Pocketed!")
                    } else {
                        endMatch(false, 0.0, "Out of shots ($sunkNow balls sunk)!")
                    }
                } else if (sunkNow >= 2) {
                    val m = (1.1 + sunkNow * 0.35).coerceAtMost(4.5)
                    endMatch(true, m, "🏆 $sunkNow Balls Pocketed!")
                } else {
                    endMatch(false, 0.0, "Out of shots ($sunkNow balls sunk)!")
                }
            }
        }
    }

    val liveMult = (0.5 + pocketedCount * 0.45).coerceAtMost(5.0)

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "POOL CHAMPS 8-BALL",
                badge = "6X PRO",
                subtitle = "Aim & Sink Colored Balls • Cashout Anytime",
                accentColor = Color(0xFF00B0FF),
                walletBalance = walletBalance,
                backTestTag = "pool_champs_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.POOL_CHAMPS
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
            // Stats Strip
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🎯 Shots Left: $shotsLeft", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("🎱 Sunk: $pocketedCount / 8", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("🔥 ${String.format(Locale.US, "%.2f", liveMult)}x", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            // 8-Ball Pool Table Canvas
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(4.dp, Color(0xFF6D4C41)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFF0A6C42))
                    drawRoundRect(
                        color = Color(0xFF064E2E),
                        topLeft = Offset(14f, 14f),
                        size = Size(size.width - 28f, size.height - 28f),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 12f)
                    )

                    pockets.forEach { pk ->
                        drawCircle(color = Color(0xFF0A0A0A), radius = 16f, center = Offset(pk.x * size.width, pk.y * size.height))
                    }

                    val activeBalls = if (balls.isEmpty()) initialRack() else balls
                    val cue = activeBalls.firstOrNull { it.id == 0 }
                    if (isPlaying && !isSimulating && cue != null) {
                        val rad = aimAngleDeg * (PI / 180.0)
                        val start = Offset(cue.x * size.width, cue.y * size.height)
                        val end = Offset(
                            start.x + cos(rad).toFloat() * (80f + shotPower * 90f),
                            start.y + sin(rad).toFloat() * (80f + shotPower * 90f)
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.8f),
                            start = start,
                            end = end,
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    activeBalls.forEach { b ->
                        if (!b.pocketed) {
                            val cx = b.x * size.width
                            val cy = b.y * size.height
                            drawCircle(color = b.color, radius = 12f, center = Offset(cx, cy))
                            drawCircle(color = Color.White.copy(alpha = 0.35f), radius = 4f, center = Offset(cx - 3f, cy - 3f))
                        }
                    }
                }
            }

            if (isPlaying) {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("AIM DIRECTION (${aimAngleDeg.toInt()}°)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Slider(
                            value = aimAngleDeg,
                            onValueChange = { aimAngleDeg = it },
                            valueRange = -180f..180f,
                            colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                        )
                        Text("SHOT POWER (${(shotPower * 100).toInt()}%)", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Slider(
                            value = shotPower,
                            onValueChange = { shotPower = it },
                            valueRange = 0.2f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF))
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { shootCueBall() },
                        enabled = !isSimulating && shotsLeft > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f).height(50.dp)
                    ) {
                        Text("🎱 SHOOT CUE BALL", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    if (pocketedCount > 0) {
                        val canCashout = pocketedCount >= (if (adminConfig.poolChampsOutcomeMode == "HOUSE_WIN") 3 else 1)
                        Button(
                            onClick = { endMatch(true, liveMult, "💰 Pool Cashout ($pocketedCount Balls)") },
                            enabled = !isSimulating && canCashout,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text(
                                text = if (canCashout) "CASHOUT ₹${(activeStake * liveMult).toInt()}" else "SINK 3 TO CASHOUT",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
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
                    onClick = { startPoolMatch() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_pool_btn")
                ) {
                    Text("PLAY 8-BALL POOL — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.POOL_CHAMPS,
                repository = repository
            )
        }
    }
}

private data class CarromCoin(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val color: Color,
    val points: Int,
    var pocketed: Boolean = false
)

@Composable
fun CarromScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var selectedStake by remember { mutableStateOf(20.0) }
    var activeStake by remember { mutableStateOf(0.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isStriking by remember { mutableStateOf(false) }
    var strikerX by remember { mutableStateOf(0.50f) }
    var aimAngleDeg by remember { mutableStateOf(-90f) }
    var strikePower by remember { mutableStateOf(0.80f) }
    var playerScore by remember { mutableStateOf(0) }
    var botScore by remember { mutableStateOf(0) }
    var coins by remember { mutableStateOf<List<CarromCoin>>(emptyList()) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    val cornerPockets = remember {
        listOf(Offset(0.08f, 0.08f), Offset(0.92f, 0.08f), Offset(0.08f, 0.92f), Offset(0.92f, 0.92f))
    }

    fun initialCoins(): List<CarromCoin> = listOf(
        CarromCoin(99, 0.50f, 0.50f, color = Color(0xFFD50000), points = 3), // Red Queen
        CarromCoin(1, 0.44f, 0.44f, color = Color(0xFFFFF8E1), points = 1),
        CarromCoin(2, 0.56f, 0.44f, color = Color(0xFF212121), points = 1),
        CarromCoin(3, 0.44f, 0.56f, color = Color(0xFF212121), points = 1),
        CarromCoin(4, 0.56f, 0.56f, color = Color(0xFFFFF8E1), points = 1),
        CarromCoin(5, 0.50f, 0.40f, color = Color(0xFFFFF8E1), points = 1),
        CarromCoin(6, 0.50f, 0.60f, color = Color(0xFF212121), points = 1)
    )

    fun startCarromMatch() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Carrom Royal Entry")) return
        activeStake = selectedStake
        coins = initialCoins()
        playerScore = 0
        botScore = 0
        strikerX = 0.50f
        aimAngleDeg = -90f
        resultMessage = null
        isPlaying = true
        isStriking = false
    }

    fun settleCarrom(won: Boolean, msg: String) {
        isPlaying = false
        isStriking = false
        if (won) {
            val mult = if (playerScore >= 5) 2.5 else 2.0
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Carrom Win (${playerScore}-${botScore})")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Carrom Lost (${playerScore}-${botScore})")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun strikeCarrom() {
        if (!isPlaying || isStriking) return
        isStriking = true
        val initialMode = repository.adminConfig.value.carromOutcomeMode
        val sim = coins.map { it.copy() }
        var sx = strikerX
        var sy = 0.84f
        var angle = aimAngleDeg * (PI / 180.0)
        if (initialMode == "PLAYER_WIN") {
            val target = sim.firstOrNull { !it.pocketed }
            if (target != null) {
                angle = kotlin.math.atan2((target.y - sy).toDouble(), (target.x - sx).toDouble())
            }
        }
        var svx = (cos(angle) * (0.025 + strikePower * 0.03)).toFloat()
        var svy = (sin(angle) * (0.025 + strikePower * 0.03)).toFloat()

        scope.launch {
            var gainedThisShot = 0
            repeat(60) {
                val liveMode = repository.adminConfig.value.carromOutcomeMode
                val pRadius = if (liveMode == "PLAYER_WIN") 0.095f else if (liveMode == "HOUSE_WIN") 0.034f else 0.058f
                sx += svx; sy += svy
                svx *= 0.94f; svy *= 0.94f
                if (sx < 0.07f) { sx = 0.07f; svx = -svx * 0.85f }
                if (sx > 0.93f) { sx = 0.93f; svx = -svx * 0.85f }
                if (sy < 0.07f) { sy = 0.07f; svy = -svy * 0.85f }
                if (sy > 0.93f) { sy = 0.93f; svy = -svy * 0.85f }

                for (c in sim) {
                    if (c.pocketed) continue
                    val dx = c.x - sx
                    val dy = c.y - sy
                    val d = hypot(dx, dy)
                    if (d in 0.0001f..0.068f) {
                        val nx = dx / d; val ny = dy / d
                        c.vx += svx * 0.85f + nx * 0.01f
                        c.vy += svy * 0.85f + ny * 0.01f
                        if (liveMode == "PLAYER_WIN") {
                            val pk = cornerPockets.minByOrNull { hypot(c.x - it.x, c.y - it.y) }
                            if (pk != null) {
                                val pAng = kotlin.math.atan2((pk.y - c.y).toDouble(), (pk.x - c.x).toDouble())
                                c.vx = (cos(pAng) * 0.042).toFloat()
                                c.vy = (sin(pAng) * 0.042).toFloat()
                            }
                        }
                        svx *= -0.45f; svy *= -0.45f
                    }
                }

                for (c in sim) {
                    if (c.pocketed) continue
                    c.x += c.vx; c.y += c.vy
                    c.vx *= 0.935f; c.vy *= 0.935f
                    if (c.x < 0.07f) { c.x = 0.07f; c.vx = -c.vx * 0.8f }
                    if (c.x > 0.93f) { c.x = 0.93f; c.vx = -c.vx * 0.8f }
                    if (c.y < 0.07f) { c.y = 0.07f; c.vy = -c.vy * 0.8f }
                    if (c.y > 0.93f) { c.y = 0.93f; c.vy = -c.vy * 0.8f }

                    val nearPocket = cornerPockets.firstOrNull { pk -> hypot(c.x - pk.x, c.y - pk.y) < pRadius }
                    val rimBounce = liveMode == "HOUSE_WIN" && cornerPockets.any { pk -> hypot(c.x - pk.x, c.y - pk.y) < pRadius * 1.45f }
                    if (rimBounce) {
                        c.vx = (0.5f - c.x) * 0.045f
                        c.vy = (0.5f - c.y) * 0.045f
                    } else if (nearPocket != null) {
                        c.pocketed = true
                        c.vx = 0f; c.vy = 0f
                        gainedThisShot += c.points
                    }
                }

                coins = sim.map { it.copy() }
                delay(24L)
            }

            val postMode = repository.adminConfig.value.carromOutcomeMode
            playerScore += gainedThisShot
            val remainingCoins = sim.filter { !it.pocketed }
            if (remainingCoins.isEmpty() || playerScore >= 5) {
                val won = when (postMode) {
                    "HOUSE_WIN" -> false
                    "PLAYER_WIN" -> true
                    else -> playerScore >= botScore
                }
                settleCarrom(won, if (won) "🎯 Board Cleared ($playerScore vs $botScore)" else "🤖 AI Striker won $botScore - $playerScore!")
                return@launch
            }

            // AI opponent counter-turn if player didn't pocket or if HOUSE_WIN is active
            if (gainedThisShot == 0 || postMode == "HOUSE_WIN") {
                delay(350L)
                val botPocketChance = when (postMode) {
                    "HOUSE_WIN" -> 2
                    "PLAYER_WIN" -> 0
                    else -> 1
                }
                if (botPocketChance > 0 && remainingCoins.isNotEmpty()) {
                    val botPicked = remainingCoins.first()
                    botPicked.pocketed = true
                    botScore += if (postMode == "HOUSE_WIN") (botPicked.points + 2) else botPicked.points
                    coins = sim.map { it.copy() }
                }
            }

            isStriking = false
            if (botScore >= 5 && postMode != "PLAYER_WIN") {
                settleCarrom(false, "🤖 AI Striker won $botScore - $playerScore!")
            } else if (sim.all { it.pocketed }) {
                val won = when (postMode) {
                    "HOUSE_WIN" -> false
                    "PLAYER_WIN" -> true
                    else -> playerScore >= botScore
                }
                settleCarrom(won, "🏁 Final Score: You $playerScore - $botScore AI")
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "CARROM ROYAL",
                badge = "2.5X 1v1",
                subtitle = "Strike Coins & Queen • Beat AI to 5 Pts",
                accentColor = Color(0xFFFFB300),
                walletBalance = walletBalance,
                backTestTag = "carrom_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.CARROM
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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("👤 YOU: $playerScore Pts", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text("🔴 Queen = 3 Pts", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("🤖 AI: $botScore Pts", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }

            // Square Wooden Carrom Board Canvas
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(5.dp, Color(0xFF4E342E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFFF3DCA9))
                    // Baseline
                    drawLine(
                        color = Color(0xFF8D6E63),
                        start = Offset(size.width * 0.16f, size.height * 0.84f),
                        end = Offset(size.width * 0.84f, size.height * 0.84f),
                        strokeWidth = 3f
                    )
                    // Center Circle
                    drawCircle(
                        color = Color(0xFFD50000).copy(alpha = 0.5f),
                        radius = 36f,
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        style = Stroke(width = 3f)
                    )
                    cornerPockets.forEach { pk ->
                        drawCircle(Color(0xFF1A1A1A), radius = 16f, center = Offset(pk.x * size.width, pk.y * size.height))
                    }
                    val activeCoins = if (coins.isEmpty()) initialCoins() else coins
                    activeCoins.forEach { c ->
                        if (!c.pocketed) {
                            drawCircle(c.color, radius = 12f, center = Offset(c.x * size.width, c.y * size.height))
                            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 12f, center = Offset(c.x * size.width, c.y * size.height), style = Stroke(2f))
                        }
                    }

                    // Striker & Aim Line
                    val sx = strikerX * size.width
                    val sy = 0.84f * size.height
                    if (isPlaying && !isStriking) {
                        val rad = aimAngleDeg * (PI / 180.0)
                        drawLine(
                            color = Color(0xFFD50000),
                            start = Offset(sx, sy),
                            end = Offset(sx + cos(rad).toFloat() * 110f, sy + sin(rad).toFloat() * 110f),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }
                    drawCircle(Color(0xFF00B0FF), radius = 14f, center = Offset(sx, sy))
                    drawCircle(Color.White, radius = 14f, center = Offset(sx, sy), style = Stroke(2f))
                }
            }

            if (isPlaying) {
                Surface(color = DarkSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("STRIKER POSITION", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Slider(value = strikerX, onValueChange = { strikerX = it }, valueRange = 0.18f..0.82f)
                        Text("AIM ANGLE (${aimAngleDeg.toInt()}°)", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Slider(value = aimAngleDeg, onValueChange = { aimAngleDeg = it }, valueRange = -165f..-15f)
                        Text("POWER ${(strikePower * 100).toInt()}%", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Slider(value = strikePower, onValueChange = { strikePower = it }, valueRange = 0.3f..1.0f)
                    }
                }
                Button(
                    onClick = { strikeCarrom() },
                    enabled = !isStriking,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("🎯 STRIKE COIN", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            } else {
                CasinoChipSelectorRow(
                    chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                    selectedChip = selectedStake,
                    enabled = !isPlaying,
                    onSelectChip = { selectedStake = it }
                )
                Button(
                    onClick = { startCarromMatch() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_carrom_btn")
                ) {
                    Text("PLAY CARROM 1v1 — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.CARROM,
                repository = repository
            )
        }
    }
}
