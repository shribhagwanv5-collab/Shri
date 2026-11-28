package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.MinesTile
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import com.example.util.CasinoSoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun MinesGameScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var selectedMinesCount by remember { mutableStateOf(3) }
    var isGameActive by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }
    var didHitMine by remember { mutableStateOf(false) }
    var gemsFound by remember { mutableStateOf(0) }
    var statusText by remember { mutableStateOf("माइंड्स चुनें, बेट लगाएं और डायमंड ढूंढकर कभी भी कैशआउट करें!") }

    // 25 tiles state
    var tiles by remember {
        mutableStateOf(List(25) { index -> MinesTile(index, isMine = false, isRevealed = false) })
    }

    // Accurate Stake/Winzo Fair Multiplier Formula
    fun calculateMultiplier(mines: Int, gems: Int): Double {
        if (gems == 0) return 1.0
        var mult = 1.0
        val totalTiles = 25.0
        val safeTiles = (25 - mines).toDouble()
        for (i in 0 until gems) {
            val prob = (safeTiles - i) / (totalTiles - i)
            mult /= prob
        }
        val withEdge = mult * 0.97 // 3% standard casino house edge
        return String.format("%.2f", withEdge).toDouble().coerceAtLeast(1.05)
    }

    val currentMultiplier = calculateMultiplier(selectedMinesCount, gemsFound)
    val nextMultiplier = calculateMultiplier(selectedMinesCount, gemsFound + 1)
    val currentPotentialWin = String.format("%.2f", selectedBet * currentMultiplier).toDouble()

    fun startNewGame() {
        if (walletBalance < selectedBet) {
            statusText = "बैलेंस कम है! वॉलेट में पैसे जमा करें।"
            onNavigateToWallet()
            return
        }

        val deducted = repository.deductBetAmount(selectedBet, "Mines Pro (Bet ₹$selectedBet, $selectedMinesCount Mines)")
        if (!deducted) return

        // Place random mines
        val mineIndices = (0 until 25).shuffled().take(selectedMinesCount).toSet()

        tiles = List(25) { idx ->
            MinesTile(
                index = idx,
                isMine = mineIndices.contains(idx),
                isRevealed = false
            )
        }

        isGameActive = true
        isGameOver = false
        didHitMine = false
        gemsFound = 0
        statusText = "💎 कोई भी टाइल खोलें! डायमंड निकलते ही कैशआउट बटन एक्टिव होगा!"
        CasinoSoundEffects.playClick()
    }

    fun revealTile(index: Int) {
        if (!isGameActive || isGameOver || tiles[index].isRevealed) return

        val rigMode = adminConfig.minesRigMode
        val targetTile = tiles[index]

        // Rigging checks from Admin Panel (ALWAYS_WIN / EARLY_BOMB / FAIR)
        val hitsMine = when (rigMode) {
            "ALWAYS_WIN" -> false // YES: All 25 gems safe
            "EARLY_BOMB" -> true // NO: Explodes on tile 1
            "FAIR" -> targetTile.isMine
            else -> if (adminConfig.minesPlayerWins) false else targetTile.isMine
        }

        if (hitsMine) {
            // Explode!
            didHitMine = true
            isGameOver = true
            isGameActive = false
            CasinoSoundEffects.playBomb()

            // Reveal all tiles with exploded mine highlighted
            tiles = tiles.map { t ->
                if (t.index == index) t.copy(isMine = true, isRevealed = true)
                else t.copy(isRevealed = true)
            }
            repository.recordLoss(selectedBet, "Mines Pro Exploded at ${currentMultiplier}x")
            statusText = "💥 BOMB! बम ब्लास्ट हो गया! ₹${selectedBet.toInt()} का नुकसान।"
        } else {
            // Gem found!
            val newGems = gemsFound + 1
            gemsFound = newGems
            CasinoSoundEffects.playGem()

            tiles = tiles.map { t ->
                if (t.index == index) t.copy(isMine = false, isRevealed = true) else t
            }

            val newMult = calculateMultiplier(selectedMinesCount, newGems)
            statusText = "💎 डायमंड मिला! ($newGems डायमंड = ${newMult}x) तुरंत कैशआउट करें या अगला खोलें!"
        }
    }

    fun cashOut() {
        if (!isGameActive || gemsFound == 0) return

        isGameActive = false
        isGameOver = true
        CasinoSoundEffects.playCashout()

        // Reveal remaining tiles peacefully
        tiles = tiles.map { it.copy(isRevealed = true) }

        repository.recordWin(currentPotentialWin, "Mines Pro Cashout (${currentMultiplier}x)")
        statusText = "💰 कैशआउट सफल! ₹$currentPotentialWin विनिंग वॉलेट में जमा हुए!"
    }

    // Auto Pick Random Tile
    fun autoPickTile() {
        if (!isGameActive) return
        val unrevealed = tiles.filter { !it.isRevealed }
        if (unrevealed.isNotEmpty()) {
            val randomTile = unrevealed.random()
            revealTile(randomTile.index)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Bar
        Surface(color = Color(0xFF0F172A), shadowElevation = 6.dp) {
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
                            .background(Color(0xFF1E293B))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    GameLogoBadge(type = GameLogoType.MINES_GAME, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "MINES PRO",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color(0xFF00E5FF),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = Color(0xFF00E5FF).copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    "5x5",
                                    color = Color(0xFF00E5FF),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text("डायमंड निकालें • लाइव कैशआउट", color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                }

                // Balance
                Surface(
                    color = Color(0xFF1E293B),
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Status Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (didHitMine) Color(0xFF330B12) else if (gemsFound > 0) Color(0xFF0A291A) else Color(0xFF1E293B),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (didHitMine) NeonRed else if (gemsFound > 0) NeonGreen else Color(0xFF334155))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusText,
                            color = if (didHitMine) NeonRed else if (gemsFound > 0) NeonGreen else TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isGameActive && gemsFound > 0) {
                        Surface(
                            color = NeonGreen,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${currentMultiplier}x",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5x5 LUXURY 3D MINES GRID
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0A0F1D),
                border = BorderStroke(2.5.dp, Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFF3B82F6))))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    for (row in 0 until 5) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            for (col in 0 until 5) {
                                val tileIdx = row * 5 + col
                                val tile = tiles[tileIdx]

                                val tileColor = when {
                                    tile.isRevealed && tile.isMine -> Color(0xFFD50000)
                                    tile.isRevealed && !tile.isMine -> Color(0xFF052E16)
                                    isGameActive -> Color(0xFF1E293B)
                                    else -> Color(0xFF131D2E)
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(3.dp)
                                        .testTag("mines_tile_$tileIdx")
                                        .clickable(enabled = isGameActive && !tile.isRevealed) {
                                            revealTile(tileIdx)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = tileColor,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (tile.isRevealed) {
                                            if (tile.isMine) Color(0xFFFF1744) else NeonGreen
                                        } else {
                                            Color(0xFF334155)
                                        }
                                    ),
                                    shadowElevation = if (!tile.isRevealed) 3.dp else 0.dp
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (tile.isRevealed) {
                                            if (tile.isMine) {
                                                Text(text = "💣", fontSize = 26.sp)
                                            } else {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(text = "💎", fontSize = 24.sp)
                                                }
                                            }
                                        } else {
                                            // Closed tile diamond bevel
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(Color(0xFF334155).copy(alpha = 0.5f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons: CASHOUT vs START GAME
            if (isGameActive && gemsFound > 0) {
                // Pulsating Neon CASHOUT Button
                Button(
                    onClick = { cashOut() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "💰 CASHOUT ₹$currentPotentialWin (${currentMultiplier}x)",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Auto Pick Next Tile Button
                OutlinedButton(
                    onClick = { autoPickTile() },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoMode, contentDescription = null, tint = Color(0xFF00E5FF))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AUTO PICK RANDOM TILE 🎲", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { startNewGame() },
                    enabled = !isGameActive,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "BET ₹${selectedBet.toInt()} (START GAME) 🚀",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Control Box: Bet Selector & Mines Count Selector
            Surface(
                color = Color(0xFF131D2E),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Mines Count Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💣 MINES COUNT (माइंड्स संख्या):", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("$selectedMinesCount Mines", color = Color(0xFFFF5252), fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 3, 5, 10, 20).forEach { count ->
                            Surface(
                                color = if (selectedMinesCount == count) Color(0xFFFF5252) else Color(0xFF1E293B),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selectedMinesCount == count) Color(0xFFFF5252) else Color(0xFF334155)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isGameActive) {
                                        selectedMinesCount = count
                                        CasinoSoundEffects.playClick()
                                    }
                            ) {
                                Text(
                                    text = "$count",
                                    color = if (selectedMinesCount == count) Color.White else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bet Amount Selector
                    Text("🪙 BET AMOUNT (दांव राशि):", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                            Surface(
                                color = if (selectedBet == bet) GoldPrimary else Color(0xFF1E293B),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selectedBet == bet) GoldPrimary else Color(0xFF334155)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isGameActive) {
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
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.MINES_GAME,
                repository = repository
            )
        }
    }
}
