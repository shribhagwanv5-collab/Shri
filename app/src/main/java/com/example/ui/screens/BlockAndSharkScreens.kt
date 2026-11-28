package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Path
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
import kotlin.random.Random

private data class BlockShape(
    val name: String,
    val cells: List<Pair<Int, Int>>,
    val color: Color
)

private val blockCatalog = listOf(
    BlockShape("I3", listOf(0 to 0, 0 to 1, 0 to 2), Color(0xFF00E5FF)),
    BlockShape("V3", listOf(0 to 0, 1 to 0, 2 to 0), Color(0xFFFFB300)),
    BlockShape("SQ2", listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1), Color(0xFFFFD600)),
    BlockShape("L3", listOf(0 to 0, 1 to 0, 1 to 1), Color(0xFFE040FB)),
    BlockShape("T4", listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1), Color(0xFF00E676)),
    BlockShape("DOT2", listOf(0 to 0, 0 to 1), Color(0xFFFF5252)),
    BlockShape("DOT1", listOf(0 to 0), Color(0xFF42A5F5))
)

@Composable
fun BlockPuzzleScreen(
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
    var grid by remember { mutableStateOf(List(8) { List<Color?>(8) { null } }) }
    var tray by remember { mutableStateOf<List<BlockShape?>>(emptyList()) }
    var selectedTrayIdx by remember { mutableStateOf(0) }
    var linesCleared by remember { mutableStateOf(0) }
    var mult by remember { mutableStateOf(0.6) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun refillTray(outcomeMode: String): List<BlockShape?> {
        return when (outcomeMode) {
            "PLAYER_WIN" -> listOf(blockCatalog[6], blockCatalog[5], blockCatalog[2])
            "HOUSE_WIN" -> listOf(blockCatalog[0], blockCatalog[4], blockCatalog[2])
            else -> List(3) { blockCatalog.random() }
        }
    }

    fun canPlace(g: List<List<Color?>>, shape: BlockShape, r0: Int, c0: Int): Boolean {
        return shape.cells.all { (dr, dc) ->
            val r = r0 + dr
            val c = c0 + dc
            r in 0..7 && c in 0..7 && g[r][c] == null
        }
    }

    fun hasAnyValidMove(g: List<List<Color?>>, currentTray: List<BlockShape?>): Boolean {
        val shapes = currentTray.filterNotNull()
        if (shapes.isEmpty()) return true
        return shapes.any { s ->
            (0..7).any { r -> (0..7).any { c -> canPlace(g, s, r, c) } }
        }
    }

    fun endBlockGame(won: Boolean, msg: String) {
        isPlaying = false
        if (won && mult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * mult).toDouble()
            repository.recordWin(payout, "Block Puzzle ($linesCleared Lines ${String.format(Locale.US, "%.2f", mult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Block Puzzle Grid Locked ($linesCleared Lines)")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun startBlockPuzzle() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Block Puzzle Jewel Entry")) return
        activeStake = selectedStake
        grid = List(8) { List<Color?>(8) { null } }
        tray = refillTray(repository.adminConfig.value.blockPuzzleOutcomeMode)
        selectedTrayIdx = 0
        linesCleared = 0
        mult = 0.6
        resultMessage = null
        isPlaying = true
    }

    fun placePieceAt(r0: Int, c0: Int) {
        if (!isPlaying) return
        val shape = tray.getOrNull(selectedTrayIdx) ?: return
        if (!canPlace(grid, shape, r0, c0)) return

        val liveMode = repository.adminConfig.value.blockPuzzleOutcomeMode
        val next = grid.map { it.toMutableList() }.toMutableList()
        shape.cells.forEach { (dr, dc) -> next[r0 + dr][c0 + dc] = shape.color }

        // Clear full rows and columns
        val fullRows = (0..7).filter { r -> next[r].all { it != null } }
        val fullCols = (0..7).filter { c -> (0..7).all { r -> next[r][c] != null } }
        fullRows.forEach { r -> for (c in 0..7) next[r][c] = null }
        fullCols.forEach { c -> for (r in 0..7) next[r][c] = null }

        val clearedNow = fullRows.size + fullCols.size
        if (clearedNow > 0) {
            linesCleared += clearedNow
            mult = (mult + clearedNow * 0.55).coerceAtMost(12.0)
        } else {
            mult = (mult + 0.05).coerceAtMost(12.0)
        }

        grid = next
        val nextTray = tray.toMutableList()
        nextTray[selectedTrayIdx] = null
        val resolvedTray = if (nextTray.all { it == null }) refillTray(liveMode) else nextTray
        tray = resolvedTray
        selectedTrayIdx = resolvedTray.indexOfFirst { it != null }.coerceAtLeast(0)

        if (!hasAnyValidMove(next, resolvedTray)) {
            val minLines = if (liveMode == "HOUSE_WIN") 2 else 1
            if (linesCleared >= minLines) endBlockGame(true, "🧱 Grid Full! $linesCleared Lines Cleared!")
            else endBlockGame(false, "🧱 No Space Left — Grid Locked!")
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "BLOCK PUZZLE JEWEL",
                badge = "12X GRID",
                subtitle = "Place Jewel Blocks • Clear Lines & Cashout",
                accentColor = Color(0xFF00E5FF),
                walletBalance = walletBalance,
                backTestTag = "block_puzzle_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.BLOCK_PUZZLE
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
                    Text("✨ Lines Cleared: $linesCleared", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("🔥 Multiplier: ${String.format(Locale.US, "%.2f", mult)}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            // 8x8 Jewel Grid
            Surface(
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, Color(0xFF00E5FF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (r in 0..7) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (c in 0..7) {
                                val cellColor = grid[r][c]
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(cellColor ?: Color(0xFF1E293B))
                                        .clickable(enabled = isPlaying) { placePieceAt(r, c) }
                                )
                            }
                        }
                    }
                }
            }

            if (isPlaying) {
                // Piece Tray
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tray.forEachIndexed { idx, piece ->
                        val sel = selectedTrayIdx == idx && piece != null
                        Surface(
                            color = if (sel) Color(0xFF1E293B) else DarkSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, if (sel) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clickable(enabled = piece != null) { selectedTrayIdx = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (piece != null) {
                                    Text(
                                        text = "${piece.name} (${piece.cells.size}💎)",
                                        color = piece.color,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Text("PLACED", color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                val canCashoutBlock = if (adminConfig.blockPuzzleOutcomeMode == "HOUSE_WIN") linesCleared >= 2 else true
                Button(
                    onClick = { endBlockGame(true, "💰 Jewel Cashout!") },
                    enabled = canCashoutBlock,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        if (canCashoutBlock) "CASHOUT ₹${(activeStake * mult).toInt()} (${String.format(Locale.US, "%.2f", mult)}x)" else "CLEAR 2 LINES TO CASHOUT",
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
                    onClick = { startBlockPuzzle() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_block_puzzle_btn")
                ) {
                    Text("PLAY BLOCK PUZZLE — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.BLOCK_PUZZLE,
                repository = repository
            )
        }
    }
}

private data class OceanObject(
    val id: Int,
    var lane: Int, // 0, 1, 2
    var yProgress: Float, // 0..1
    val isMine: Boolean
)

@Composable
fun SurferSharkScreen(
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
    var sharkLane by remember { mutableStateOf(1) }
    var isJumping by remember { mutableStateOf(false) }
    var distanceM by remember { mutableStateOf(0) }
    var coinsCollected by remember { mutableStateOf(0) }
    var oceanObjs by remember { mutableStateOf<List<OceanObject>>(emptyList()) }
    var mult by remember { mutableStateOf(0.5) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun finishShark(won: Boolean, finalMult: Double, msg: String) {
        if (!isPlaying) return
        isPlaying = false
        if (won && finalMult > 0.0) {
            val payout = String.format(Locale.US, "%.2f", activeStake * finalMult).toDouble()
            repository.recordWin(payout, "Surfer Shark (${distanceM}m ${String.format(Locale.US, "%.2f", finalMult)}x)")
            resultIsWin = true
            resultMessage = "$msg — WON ₹${String.format(Locale.US, "%.2f", payout)}!"
        } else {
            repository.recordLoss(activeStake, "Surfer Shark Mine Crash (${distanceM}m)")
            resultIsWin = false
            resultMessage = msg
        }
    }

    fun startSharkRun() {
        if (isPlaying) return
        if (walletBalance < selectedStake) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance!"
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(selectedStake, "Surfer Shark Entry")) return
        activeStake = selectedStake
        sharkLane = 1
        isJumping = false
        distanceM = 0
        coinsCollected = 0
        oceanObjs = emptyList()
        mult = 0.5
        resultMessage = null
        isPlaying = true
    }

    LaunchedEffect(isJumping) {
        if (isJumping) {
            delay(560L)
            isJumping = false
        }
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var tick = 0
        var objId = 1
        while (isPlaying) {
            delay(33L)
            tick++
            val mode = repository.adminConfig.value.surferSharkOutcomeMode
            val speed = when (mode) {
                "HOUSE_WIN" -> 0.028f
                "PLAYER_WIN" -> 0.017f
                else -> 0.022f
            }
            distanceM += 3
            mult = (0.5 + distanceM * 0.002 + coinsCollected * 0.14).coerceAtMost(8.0)

            val list = oceanObjs.map { it.copy() }.toMutableList()
            if (mode == "HOUSE_WIN" && distanceM >= 180 && tick % 26 == 0) {
                for (lane in 0..2) {
                    list.add(OceanObject(objId++, lane, -0.1f, isMine = true))
                    list.add(OceanObject(objId++, lane, -0.35f, isMine = true))
                }
            } else if (tick % 13 == 0) {
                val mineChance = when (mode) {
                    "HOUSE_WIN" -> 0.65f
                    "PLAYER_WIN" -> 0.18f
                    else -> 0.42f
                }
                list.add(OceanObject(objId++, (0..2).random(), -0.1f, isMine = Random.nextFloat() < mineChance))
            }
            var hitMine = false
            val kept = mutableListOf<OceanObject>()
            for (o in list) {
                o.yProgress += speed
                if (o.lane == sharkLane && o.yProgress in 0.72f..0.88f) {
                    if (o.isMine) {
                        if (!isJumping && mode != "PLAYER_WIN") hitMine = true
                    } else {
                        coinsCollected++
                        continue
                    }
                }
                if (o.yProgress <= 1.1f) kept.add(o)
            }
            oceanObjs = kept

            if (hitMine) {
                finishShark(false, 0.0, "💣 Shark hit a Sea Mine at ${distanceM}m!")
                break
            } else if (distanceM >= 1000) {
                finishShark(true, mult.coerceAtLeast(3.0), "🦈 1000m REEF CHAMPION!")
                break
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "SURFER SHARK OCEAN",
                badge = "8X SURF",
                subtitle = "Dodge Sea Mines • Grab Pearls & Cashout",
                accentColor = Color(0xFF18FFFF),
                walletBalance = walletBalance,
                backTestTag = "surfer_shark_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet,
                logoType = GameLogoType.SURFER_SHARK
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
                    Text("🌊 ${distanceM}m / 1000m", color = Color(0xFF18FFFF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("🪙 $coinsCollected Pearls", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("🔥 ${String.format(Locale.US, "%.2f", mult)}x", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }

            // 3-Lane Ocean Runner Canvas
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color(0xFF18FFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF006064), Color(0xFF0097A7), Color(0xFF00B8D4)))
                    )
                    val laneW = size.width / 3f
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(laneW, 0f), Offset(laneW, size.height), strokeWidth = 3f)
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(laneW * 2f, 0f), Offset(laneW * 2f, size.height), strokeWidth = 3f)

                    oceanObjs.forEach { o ->
                        val cx = laneW * (o.lane + 0.5f)
                        val cy = o.yProgress * size.height
                        if (o.isMine) {
                            drawCircle(Color(0xFF1F2937), radius = 18f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFFF1744), radius = 8f, center = Offset(cx, cy))
                        } else {
                            drawCircle(Color(0xFFFFD600), radius = 14f, center = Offset(cx, cy))
                            drawCircle(Color.White, radius = 5f, center = Offset(cx - 4f, cy - 4f))
                        }
                    }

                    // Surfer Shark
                    val sx = laneW * (sharkLane + 0.5f)
                    val sy = if (isJumping) size.height * 0.72f else size.height * 0.80f
                    // Surfboard
                    drawRoundRect(
                        color = Color(0xFFFFD600),
                        topLeft = Offset(sx - 20f, sy - 26f),
                        size = Size(40f, 52f),
                        cornerRadius = CornerRadius(18f, 18f)
                    )
                    // Shark fin & head
                    val fin = Path().apply {
                        moveTo(sx, sy - 18f)
                        lineTo(sx - 12f, sy + 10f)
                        lineTo(sx + 12f, sy + 10f)
                        close()
                    }
                    drawPath(fin, color = Color(0xFF0288D1))
                }
            }

            if (isPlaying) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { sharkLane = (sharkLane - 1).coerceAtLeast(0) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("◀ LEFT", color = Color.White, fontWeight = FontWeight.Black) }

                    Button(
                        onClick = { isJumping = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18FFFF)),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("🌊 JUMP", color = Color.Black, fontWeight = FontWeight.Black) }

                    Button(
                        onClick = { sharkLane = (sharkLane + 1).coerceAtMost(2) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("RIGHT ▶", color = Color.White, fontWeight = FontWeight.Black) }
                }

                val canCashoutShark = if (adminConfig.surferSharkOutcomeMode == "HOUSE_WIN") distanceM >= 350 else true
                Button(
                    onClick = { finishShark(true, mult, "💰 Shark Cashout!") },
                    enabled = canCashoutShark,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        if (canCashoutShark) "CASHOUT ₹${(activeStake * mult).toInt()} (${String.format(Locale.US, "%.2f", mult)}x)" else "SURF TO 350m TO CASHOUT",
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
                    onClick = { startSharkRun() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_surfer_shark_btn")
                ) {
                    Text("START SURFER SHARK — ₹${selectedStake.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            InGameBetHistorySection(
                screen = AppScreen.SURFER_SHARK,
                repository = repository
            )
        }
    }
}
