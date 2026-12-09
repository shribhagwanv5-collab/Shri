package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.FruitsSlotResult
import com.example.model.FruitsSlotSymbol
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.LuxuryGameHeaderCard
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

data class FlyingFruit(
    val id: Int,
    var x: Float, // 0f to 1f normalized
    var y: Float, // 0f to 1f normalized
    var vx: Float,
    var vy: Float,
    val emoji: String,
    val name: String,
    val color: Color,
    val points: Int,
    val isBomb: Boolean = false,
    var isSliced: Boolean = false,
    var sliceOffset: Float = 0f
)

data class SliceTrailPoint(val x: Float, val y: Float, val alpha: Float)

private val FRUIT_CHOP_OPPONENT_NAMES = listOf(
    "Vikram S.", "Priya M.", "Amit Y.", "Neha K.",
    "Rohit V.", "Anjali P.", "Suresh C.", "Karan M.",
    "Deepak G.", "Pooja N.", "Simran K.", "Arjun R.",
    "Kavita J.", "Manish C.", "Sneha D.", "Nitin B.",
    "Ritu S.", "Vikas M.", "Divya S.", "Sandeep T.",
    "Meera I.", "Gaurav D.", "Nisha R.", "Harish K.",
    "Komal A.", "Ashish M.", "Pankaj T.", "Mohit S."
)

@Composable
fun FruitsSlotScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val allUsers by repository.allUsers.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedMode by remember { mutableStateOf(0) } // 0: WinZO Fruit Chop (रियल फल काटो), 1: Vegas 3-Reel Slot
    var selectedBet by remember { mutableStateOf(50.0) }

    // ==========================================
    // WINZO FRUIT CHOP (फल काटो) STATE
    // ==========================================
    var isChopGameActive by remember { mutableStateOf(false) }
    var chopScore by remember { mutableStateOf(0) }
    var chopTimeRemaining by remember { mutableStateOf(30) }
    var chopOpponentScore by remember { mutableStateOf(0) }
    var chopOpponentName by remember { mutableStateOf(FRUIT_CHOP_OPPONENT_NAMES.random()) }
    var recentChopOpponents by remember { mutableStateOf<List<String>>(listOf(chopOpponentName)) }
    var chopStatusText by remember { mutableStateOf("स्क्रीन पर उंगली चलाकर फल काटें (WinZO फल काटो बैटल)!") }
    var flyingFruits by remember { mutableStateOf<List<FlyingFruit>>(emptyList()) }
    var sliceTrail by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var showChopWinDialog by remember { mutableStateOf(false) }
    var chopFinalWinAmount by remember { mutableStateOf(0.0) }

    BackHandler { onBack() }

    // ==========================================
    // VEGAS 3-REEL SLOT STATE
    // ==========================================
    var isSpinning by remember { mutableStateOf(false) }
    var reel1Index by remember { mutableStateOf(0) }
    var reel2Index by remember { mutableStateOf(1) }
    var reel3Index by remember { mutableStateOf(2) }
    var lastSlotResult by remember { mutableStateOf<FruitsSlotResult?>(null) }
    var slotStatusText by remember { mutableStateOf("स्पिन बटन दबाएं और 100x ट्रिपल 7 जैकपॉट जीतें!") }
    var showBigWinBanner by remember { mutableStateOf(false) }
    var slotTheme by remember { mutableStateOf("Vegas 777") } // "Vegas 777", "Neon", "Royal Gold"
    var isPracticeMode by remember { mutableStateOf(false) }
    var practicePoints by remember { mutableStateOf(5000.0) }

    val slotSymbols = remember {
        listOf(
            FruitsSlotSymbol(7, "Lucky 7", "7️⃣", 100.0, 0xFFFF3D00),
            FruitsSlotSymbol(6, "Bell", "🔔", 50.0, 0xFFFFD700),
            FruitsSlotSymbol(5, "Watermelon", "🍉", 25.0, 0xFF00E676),
            FruitsSlotSymbol(4, "Grapes", "🍇", 15.0, 0xFFAB47BC),
            FruitsSlotSymbol(3, "Orange", "🍊", 10.0, 0xFFFF9800),
            FruitsSlotSymbol(2, "Lemon", "🍋", 8.0, 0xFFFFEB3B),
            FruitsSlotSymbol(1, "Cherry", "🍒", 5.0, 0xFFFF1744)
        )
    }

    // Fruit Chop Game Loop
    fun startFruitChopGame() {
        if (walletBalance < selectedBet) {
            chopStatusText = "बैलेंस कम है! वॉलेट में पैसे जमा करें।"
            onNavigateToWallet()
            return
        }

        val deducted = repository.deductBetAmount(selectedBet, "WinZO Fruit Chop Battle ₹$selectedBet")
        if (!deducted) return

        val realOtherNames = allUsers
            .filter { it.id != currentUser?.id && it.mobileNumber != currentUser?.mobileNumber && it.name.isNotBlank() }
            .map { it.name.trim() }
        val pool = (realOtherNames + FRUIT_CHOP_OPPONENT_NAMES).distinct()
        val freshOpponents = pool.filter { it != chopOpponentName && it !in recentChopOpponents }
            .ifEmpty { pool.filter { it != chopOpponentName } }
            .ifEmpty { FRUIT_CHOP_OPPONENT_NAMES }
        val nextOpponent = freshOpponents.random()
        chopOpponentName = nextOpponent
        recentChopOpponents = (recentChopOpponents + nextOpponent).takeLast(12)

        isChopGameActive = true
        chopScore = 0
        chopOpponentScore = 0
        chopTimeRemaining = 30
        chopStatusText = "🔪 $nextOpponent vs YOU — फल काटें! बम से बचें!"
        flyingFruits = emptyList()
        showChopWinDialog = false

        CasinoSoundEffects.playClick()

        scope.launch {
            var fruitCounter = 0
            while (chopTimeRemaining > 0 && isChopGameActive) {
                delay(1000)
                chopTimeRemaining -= 1
                // Opponent bot score advances realistically based on admin panel setting
                if (adminConfig.fruitsPlayerWins) {
                    chopOpponentScore += Random.nextInt(4, 9)
                } else {
                    chopOpponentScore += Random.nextInt(14, 24)
                }

                // Spawn new fruits each second
                val fruitTypes = listOf(
                    Triple("🍉", "Watermelon", Color(0xFF00E676)),
                    Triple("🍊", "Orange", Color(0xFFFF9800)),
                    Triple("🍋", "Lemon", Color(0xFFFFEB3B)),
                    Triple("🍇", "Grapes", Color(0xFFAB47BC)),
                    Triple("🍎", "Apple", Color(0xFFFF1744)),
                    Triple("🍌", "Banana", Color(0xFFFFEE58)),
                    Triple("💣", "BOMB", Color(0xFFFF1744))
                )

                val newBatch = (0..Random.nextInt(2, 4)).map {
                    val picked = fruitTypes.random()
                    val isBomb = picked.first == "💣"
                    fruitCounter++
                    FlyingFruit(
                        id = fruitCounter,
                        x = Random.nextFloat() * 0.7f + 0.15f,
                        y = 1.05f,
                        vx = (Random.nextFloat() - 0.5f) * 0.015f,
                        vy = -(Random.nextFloat() * 0.04f + 0.045f),
                        emoji = picked.first,
                        name = picked.second,
                        color = picked.third,
                        points = if (isBomb) -50 else 20,
                        isBomb = isBomb
                    )
                }

                flyingFruits = (flyingFruits.filter { it.y in -0.2f..1.1f } + newBatch).takeLast(12)
            }

            if (isChopGameActive) {
                isChopGameActive = false
                val isPlayerWin = adminConfig.fruitsPlayerWins

                if (isPlayerWin) {
                    // Visually ensure player score is higher than opponent
                    if (chopScore <= chopOpponentScore) {
                        chopScore = chopOpponentScore + Random.nextInt(15, 35)
                    }
                    // STRICTLY 2X DOUBLE PAYOUT: Rs 20 -> Rs 40, Rs 50 -> Rs 100
                    val win = String.format("%.2f", selectedBet * 2.0).toDouble()
                    chopFinalWinAmount = win
                    repository.recordWin(win, "WinZO Fruit Chop Win vs $chopOpponentName (2X)")
                    CasinoSoundEffects.playBigWin()
                    chopStatusText = "🏆 $chopOpponentName को हराया! ₹${win.toInt()} विनिंग वॉलेट में जमा!"
                } else {
                    // Visually ensure opponent score is higher
                    if (chopOpponentScore <= chopScore) {
                        chopOpponentScore = chopScore + Random.nextInt(20, 45)
                    }
                    chopFinalWinAmount = 0.0
                    repository.recordLoss(selectedBet, "WinZO Fruit Chop Lost vs $chopOpponentName")
                    CasinoSoundEffects.playBomb()
                    chopStatusText = "💔 $chopOpponentName से हार गए! अगली बार तेज फल काटें!"
                }
                showChopWinDialog = true
            }
        }

        // Fast Animation Physics Loop (60 FPS)
        scope.launch {
            while (isChopGameActive) {
                delay(30)
                flyingFruits = flyingFruits.map { f ->
                    val newVy = f.vy + 0.0018f // Gravity pulling fruits down
                    f.copy(
                        x = f.x + f.vx,
                        y = f.y + newVy,
                        vy = newVy,
                        sliceOffset = if (f.isSliced) f.sliceOffset + 12f else 0f
                    )
                }.filter { it.y < 1.2f }
            }
        }
    }

    // Vegas Slot Spin
    fun spinSlotReels() {
        if (isSpinning) return
        if (isPracticeMode) {
            if (practicePoints < selectedBet) {
                practicePoints = 5000.0
                slotStatusText = "🎁 5,000 Practice Points refilled! Spin again."
                return
            }
            practicePoints -= selectedBet
            isSpinning = true
            showBigWinBanner = false
            slotStatusText = "Practice Spin running... ($slotTheme) 🎰"
            CasinoSoundEffects.playClick()

            scope.launch {
                val totalTicks = 18
                for (tick in 0 until totalTicks) {
                    delay(55)
                    reel1Index = (reel1Index + 1) % slotSymbols.size
                    if (tick < 13) reel2Index = (reel2Index + 1) % slotSymbols.size
                    if (tick < 17) reel3Index = (reel3Index + 1) % slotSymbols.size
                    CasinoSoundEffects.playReelStop()
                }
                val isWin = Random.nextInt(100) < 38
                val pickedReels = if (isWin) {
                    val winSym = slotSymbols.random()
                    listOf(winSym, winSym, winSym)
                } else {
                    val shuffled = slotSymbols.shuffled()
                    listOf(shuffled[0], shuffled[1], shuffled[2])
                }
                val winAmt = if (isWin) String.format(java.util.Locale.US, "%.2f", selectedBet * pickedReels[0].multiplier).toDouble() else 0.0
                if (isWin) practicePoints += winAmt

                reel1Index = slotSymbols.indexOf(pickedReels[0]).coerceAtLeast(0)
                reel2Index = slotSymbols.indexOf(pickedReels[1]).coerceAtLeast(0)
                reel3Index = slotSymbols.indexOf(pickedReels[2]).coerceAtLeast(0)
                val lineDesc = if (isWin) "PRACTICE JACKPOT! 3x ${pickedReels[0].emoji} (${pickedReels[0].multiplier}x)" else "Practice Spin — Try again!"
                lastSlotResult = FruitsSlotResult(pickedReels, isWin, winAmt, lineDesc)
                isSpinning = false
                if (isWin) {
                    slotStatusText = "🎉 PRACTICE WIN! +${winAmt.toInt()} Pts (${pickedReels[0].name} 3X)"
                    showBigWinBanner = true
                    CasinoSoundEffects.playBigWin()
                } else {
                    slotStatusText = "Practice Spin: No match, spin again!"
                    CasinoSoundEffects.playClick()
                }
            }
            return
        }

        if (walletBalance < selectedBet) {
            slotStatusText = "बैलेंस कम है! वॉलेट में पैसे जोड़ें।"
            onNavigateToWallet()
            return
        }

        isSpinning = true
        showBigWinBanner = false
        slotStatusText = "रील घूम रही हैं... 🎰"
        CasinoSoundEffects.playClick()

        scope.launch {
            // Mechanical spinning with individual reel stop timings
            val totalTicks = 20
            for (tick in 0 until totalTicks) {
                delay(65)
                reel1Index = (reel1Index + 1) % slotSymbols.size
                if (tick < 15) reel2Index = (reel2Index + 1) % slotSymbols.size
                if (tick < 19) reel3Index = (reel3Index + 1) % slotSymbols.size
                CasinoSoundEffects.playReelStop()
            }

            // Real backend call
            repository.playFruitsSlot(selectedBet) { res ->
                val sym1 = slotSymbols.find { it.emoji == res.reels[0].emoji } ?: slotSymbols[0]
                val sym2 = slotSymbols.find { it.emoji == res.reels[1].emoji } ?: slotSymbols[1]
                val sym3 = slotSymbols.find { it.emoji == res.reels[2].emoji } ?: slotSymbols[2]

                reel1Index = slotSymbols.indexOf(sym1).coerceAtLeast(0)
                reel2Index = slotSymbols.indexOf(sym2).coerceAtLeast(0)
                reel3Index = slotSymbols.indexOf(sym3).coerceAtLeast(0)

                lastSlotResult = res
                isSpinning = false

                if (res.isWin) {
                    slotStatusText = "🎉 जैकपॉट! ₹${String.format("%.2f", res.winAmount)} जीत गए (${res.reels[0].name} 3X)!"
                    showBigWinBanner = true
                    CasinoSoundEffects.playBigWin()
                } else {
                    slotStatusText = "इस बार नहीं लगा, दोबारा स्पिन करें!"
                    CasinoSoundEffects.playClick()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Luxury Top Bar
        Surface(color = Color(0xFF131927), shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(DarkSurfaceVariant)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    GameLogoBadge(type = GameLogoType.FRUITS_SLOT, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedMode == 0) "WINZO FRUIT CHOP 🍉" else "VEGAS 3-REEL SLOT 🎰",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = if (selectedMode == 0) NeonGreen else Color(0xFFFF5252),
                                fontSize = 15.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedMode == 0) "रियल फल काटो • 1v1 लाइव टूर्नामेंट" else "क्लासिक 100x ट्रिपल 7 जैकपॉट",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Balance Chip
                Surface(
                    color = Color(0xFF0F172A),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier.clickable { onNavigateToWallet() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(text = "🪙", fontSize = 13.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "₹${String.format("%.2f", walletBalance)}",
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Switch Mode Tabs (WinZO फल काटो vs Vegas Slot)
        TabRow(
            selectedTabIndex = selectedMode,
            containerColor = DarkSurface,
            contentColor = GoldPrimary,
            indicator = {},
            divider = {}
        ) {
            Tab(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🍉 WinZO फल काटो (Chop)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            )
            Tab(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🎰 Vegas 3-Reel Slot", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            )
        }

        // =========================================================================
        // MODE 0: WINZO FRUIT CHOP (फल काटो रियल गेम)
        // =========================================================================
        if (selectedMode == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Battle HUD (You vs Opponent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1B2433))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // You
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YOU (आप)", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("$chopScore Pts", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }

                    // Timer in Center
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(if (chopTimeRemaining <= 5) NeonRedDark else Color(0xFF0F172A))
                            .border(2.dp, if (chopTimeRemaining <= 5) NeonRed else GoldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${chopTimeRemaining}s",
                            color = if (chopTimeRemaining <= 5) Color.White else GoldPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }

                    // Dynamic Opponent Player
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "$chopOpponentName (Live)",
                            color = RoyalBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("$chopOpponentScore Pts", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Interactive Fruit Slice Canvas Arena
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF070B14))
                        .border(2.dp, Brush.horizontalGradient(listOf(NeonGreen, GoldPrimary)), RoundedCornerShape(18.dp))
                        .pointerInput(isChopGameActive) {
                            if (!isChopGameActive) return@pointerInput
                            detectDragGestures(
                                onDragStart = { offset ->
                                    sliceTrail = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    val touchPos = change.position
                                    sliceTrail = (sliceTrail + touchPos).takeLast(8)

                                    // Check collision with flying fruits
                                    val canvasW = size.width.toFloat()
                                    val canvasH = size.height.toFloat()

                                    flyingFruits.forEach { fruit ->
                                        if (!fruit.isSliced) {
                                            val fx = fruit.x * canvasW
                                            val fy = fruit.y * canvasH
                                            val dist = (touchPos.x - fx) * (touchPos.x - fx) + (touchPos.y - fy) * (touchPos.y - fy)
                                            if (dist < 3200f) { // Slice hit!
                                                fruit.isSliced = true
                                                if (fruit.isBomb) {
                                                    CasinoSoundEffects.playBomb()
                                                    chopScore = (chopScore - 50).coerceAtLeast(0)
                                                } else {
                                                    CasinoSoundEffects.playSlice()
                                                    chopScore += fruit.points
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    sliceTrail = emptyList()
                                }
                            )
                        }
                ) {
                    // Canvas to draw slice trail and visual splashes
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw glowing neon slice trail
                        if (sliceTrail.size >= 2) {
                            for (i in 0 until sliceTrail.size - 1) {
                                val p1 = sliceTrail[i]
                                val p2 = sliceTrail[i + 1]
                                val alpha = (i + 1).toFloat() / sliceTrail.size.toFloat()
                                drawLine(
                                    color = NeonGreen.copy(alpha = alpha),
                                    start = p1,
                                    end = p2,
                                    strokeWidth = 10f * alpha,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = alpha),
                                    start = p1,
                                    end = p2,
                                    strokeWidth = 4f * alpha,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Render Flying Fruits
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val boxW = maxWidth
                        val boxH = maxHeight

                        flyingFruits.forEach { fruit ->
                            val xPos = boxW * fruit.x
                            val yPos = boxH * fruit.y

                            if (fruit.isSliced) {
                                // Sliced into two pieces
                                Row(
                                    modifier = Modifier.offset(x = xPos - 30.dp, y = yPos - 30.dp)
                                ) {
                                    Text(
                                        text = fruit.emoji,
                                        fontSize = 32.sp,
                                        modifier = Modifier.offset(x = (-fruit.sliceOffset).dp)
                                    )
                                    Text(
                                        text = "💥",
                                        fontSize = 24.sp,
                                        modifier = Modifier.offset(x = fruit.sliceOffset.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .offset(x = xPos - 25.dp, y = yPos - 25.dp)
                                        .size(54.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = fruit.emoji, fontSize = 42.sp)
                                }
                            }
                        }
                    }

                    // Pre-game Overlay (when not playing)
                    if (!isChopGameActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.78f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "🍉 WINZO FRUIT CHOP (2X डबल)",
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    fontSize = 18.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "उंगली घुमाकर हवा में उड़ते फल काटें!\nबम (💣) से बचें और बोट से ज्यादा स्कोर बनाएं!\nजीतने पर दांव का ठीक 2X डबल मिलेगा (जैसे ₹20 का ₹40)!",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { startFruitChopGame() },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fruit_chop_start_overlay_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkBackground)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "START BATTLE (दांव ₹${selectedBet.toInt()})",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bet selector chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                        Surface(
                            color = if (selectedBet == bet) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selectedBet == bet) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isChopGameActive) {
                                    selectedBet = bet
                                    CasinoSoundEffects.playClick()
                                }
                        ) {
                            Text(
                                text = "₹${bet.toInt()}",
                                color = if (selectedBet == bet) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Always-visible Dedicated Play Battle CTA below Bet Chips
                Button(
                    onClick = { startFruitChopGame() },
                    enabled = !isChopGameActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        disabledContainerColor = NeonGreen.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("fruit_chop_play_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isChopGameActive) "BATTLE LIVE • SLICE FRUITS! (${chopTimeRemaining}s)" else "PLAY BATTLE • WIN 2X (दांव ₹${selectedBet.toInt()})",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                InGameBetHistorySection(
                    screen = AppScreen.FRUITS_SLOT,
                    repository = repository
                )
            }
        }

        // =========================================================================
        // MODE 1: VEGAS 3-REEL SLOT MACHINE (100X TRIPLE 7)
        // =========================================================================
        if (selectedMode == 1) {
            val cabinetBg = when (slotTheme) {
                "Neon" -> Color(0xFF0A1424)
                "Royal Gold" -> Color(0xFF1C1608)
                else -> Color(0xFF1E0E14)
            }
            val cabinetBorderColors = when (slotTheme) {
                "Neon" -> listOf(Color(0xFF00E5FF), NeonGreen, Color(0xFF7C4DFF))
                "Royal Gold" -> listOf(GoldPrimary, GoldLight, ChampagneGold)
                else -> listOf(Color(0xFFFF1744), GoldPrimary, Color(0xFFFF1744))
            }
            val reelBgColor = when (slotTheme) {
                "Neon" -> Color(0xFF0E1D33)
                "Royal Gold" -> Color(0xFF261D0B)
                else -> Color(0xFF220E15)
            }
            val spinBtnColor = when (slotTheme) {
                "Neon" -> Color(0xFF00B0FF)
                "Royal Gold" -> GoldPrimary
                else -> Color(0xFFFF1744)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Slot Themes & Practice Points Strip
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Vegas 777", "Neon", "Royal Gold").forEach { themeName ->
                                val selected = slotTheme == themeName
                                Surface(
                                    color = if (selected) GoldPrimary else DarkSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selected) GoldLight else DarkBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable(enabled = !isSpinning) { slotTheme = themeName }
                                        .testTag("slot_theme_${themeName.lowercase().replace(" ", "_")}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = themeName,
                                            color = if (selected) DarkBackground else TextPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = if (!isPracticeMode) NeonGreen.copy(alpha = 0.2f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (!isPracticeMode) NeonGreen else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = !isSpinning) { isPracticeMode = false }
                                    .testTag("slot_mode_real")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Real Cash (₹${walletBalance.toInt()})",
                                        color = if (!isPracticeMode) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                color = if (isPracticeMode) Color(0xFF00E5FF).copy(alpha = 0.2f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isPracticeMode) Color(0xFF00E5FF) else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = !isSpinning) { isPracticeMode = true }
                                    .testTag("slot_mode_practice")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Practice (${practicePoints.toInt()} Pts)",
                                        color = if (isPracticeMode) Color(0xFF00E5FF) else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Main Slot Machine Cabinet
                Card(
                    colors = CardDefaults.cardColors(containerColor = cabinetBg),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(3.dp, Brush.horizontalGradient(cabinetBorderColors)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Jackpot Banner
                        Surface(
                            color = GoldPrimary,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "★ 100X MEGA JACKPOT 777 • ${slotTheme.uppercase()} ★",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 3 Slot Reels Window
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0B0507))
                                .border(2.5.dp, cabinetBorderColors.first().copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val reelsList = listOf(reel1Index, reel2Index, reel3Index)
                            reelsList.forEachIndexed { i, symIdx ->
                                val sym = slotSymbols[symIdx]
                                Surface(
                                    color = reelBgColor,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        2.dp,
                                        if (lastSlotResult?.isWin == true) GoldPrimary else cabinetBorderColors.last().copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.size(86.dp, 104.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(text = sym.emoji, fontSize = 42.sp)
                                            Text(
                                                text = sym.name,
                                                color = if (lastSlotResult?.isWin == true) GoldPrimary else TextMuted,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                if (i < 2) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(80.dp)
                                            .background(Color(0xFF4A1F2B))
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = slotStatusText,
                            color = if (lastSlotResult?.isWin == true) NeonGreen else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Bet selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                        Surface(
                            color = if (selectedBet == bet) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selectedBet == bet) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isSpinning) {
                                    selectedBet = bet
                                    CasinoSoundEffects.playClick()
                                }
                        ) {
                            Text(
                                text = if (isPracticeMode) "${bet.toInt()}P" else "₹${bet.toInt()}",
                                color = if (selectedBet == bet) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                // SPIN BUTTON
                Button(
                    onClick = { spinSlotReels() },
                    enabled = !isSpinning,
                    colors = ButtonDefaults.buttonColors(containerColor = spinBtnColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("slot_spin_btn")
                ) {
                    val spinTxtColor = if (slotTheme == "Royal Gold") DarkBackground else Color.White
                    Icon(Icons.Default.Casino, contentDescription = null, tint = spinTxtColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isSpinning -> "SPINNING..."
                            isPracticeMode -> "FREE PRACTICE SPIN (${selectedBet.toInt()} Pts) 🎰"
                            else -> "SPIN REELS (दांव ₹${selectedBet.toInt()}) 🎰"
                        },
                        color = spinTxtColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }

                InGameBetHistorySection(
                    screen = AppScreen.FRUITS_SLOT,
                    repository = repository
                )
            }
        }
    }

    // Win dialog for Fruit Chop
    if (showChopWinDialog) {
        AlertDialog(
            onDismissRequest = { showChopWinDialog = false },
            title = {
                Text(
                    text = if (chopFinalWinAmount > 0) "🏆 BATTLE VICTORY (2X WIN)!" else "💔 MATCH COMPLETE (DEFEAT)",
                    color = if (chopFinalWinAmount > 0) NeonGreen else NeonRed,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column {
                    Text(
                        text = "आपका स्कोर: $chopScore pts\n$chopOpponentName: $chopOpponentScore pts",
                        color = TextPrimary,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (chopFinalWinAmount > 0) {
                        Text(
                            text = "🎉 बधाई हो! आपने $chopOpponentName को हराकर ₹${chopFinalWinAmount.toInt()} जीते (2X डबल)!\nदांव: ₹${selectedBet.toInt()} ➔ जीत: ₹${chopFinalWinAmount.toInt()}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    } else {
                        Text(
                            text = "💔 $chopOpponentName जीत गया! अगली बार और तेजी से फल काटें।",
                            color = NeonRed,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showChopWinDialog = false
                        startFruitChopGame()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text("PLAY AGAIN (₹${selectedBet.toInt()})", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChopWinDialog = false }) {
                    Text("CLOSE", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }
}
