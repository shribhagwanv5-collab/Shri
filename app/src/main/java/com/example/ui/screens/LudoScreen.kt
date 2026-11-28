package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val DEFAULT_LUDO_TABLES = listOf(
    LudoTable("tbl_1", "Bronze Classic 1v1", 20.0, 36.0, "STARTER", 1480),
    LudoTable("tbl_2", "Silver Royal 1v1", 50.0, 90.0, "HOT 🔥", 2140),
    LudoTable("tbl_3", "Gold High Stakes", 100.0, 180.0, "POPULAR", 1820),
    LudoTable("tbl_4", "Diamond VIP Room", 250.0, 460.0, "HIGH WIN", 640),
    LudoTable("tbl_5", "Grand Master Table", 500.0, 920.0, "JACKPOT 👑", 380)
)

private val FAKE_LUDO_OPPONENTS = listOf(
    LudoOpponentProfile("p1", "Rahul_Sharma", "Bhopal, MP", 24, 68, 74200.0, 0xFF00E676),
    LudoOpponentProfile("p2", "Vikas_Yadav", "Jaipur, RJ", 19, 64, 48500.0, 0xFF00B0FF),
    LudoOpponentProfile("p3", "Pooja_Verma", "Delhi, DL", 31, 72, 112000.0, 0xFFE040FB),
    LudoOpponentProfile("p4", "Aman_ProPlayer", "Indore, MP", 22, 65, 59000.0, 0xFFFFB300),
    LudoOpponentProfile("p5", "Lucky_Gamer_88", "Lucknow, UP", 27, 70, 89400.0, 0xFFFF5252),
    LudoOpponentProfile("p6", "Deepak_King", "Pune, MH", 18, 62, 38200.0, 0xFF7C4DFF),
    LudoOpponentProfile("p7", "Rohan_Das", "Kolkata, WB", 25, 67, 66800.0, 0xFF00E5FF),
    LudoOpponentProfile("p8", "Karan_007", "Ahmedabad, GJ", 29, 69, 93500.0, 0xFFFFAB00),
    LudoOpponentProfile("p9", "Vikram_Singh", "Chandigarh, PB", 33, 71, 104000.0, 0xFF69F0AE),
    LudoOpponentProfile("p10", "Priya_Nair", "Mumbai, MH", 26, 66, 78900.0, 0xFFFF4081),
    LudoOpponentProfile("p11", "Suresh_Chauhan", "Kanpur, UP", 21, 63, 52100.0, 0xFF40C4FF),
    LudoOpponentProfile("p12", "Anjali_Patel", "Surat, GJ", 28, 70, 91200.0, 0xFFB388FF),
    LudoOpponentProfile("p13", "Arjun_Rajput", "Udaipur, RJ", 30, 73, 118400.0, 0xFFFFD740),
    LudoOpponentProfile("p14", "Simran_Kaur", "Ludhiana, PB", 23, 66, 64300.0, 0xFFFF6E40),
    LudoOpponentProfile("p15", "Manish_Soni", "Agra, UP", 20, 61, 45800.0, 0xFF1DE9B6),
    LudoOpponentProfile("p16", "Sneha_Deshmukh", "Nagpur, MH", 27, 68, 82600.0, 0xFFEA80FC)
)

// Global 52 track safe cells: 0 (Red Start), 8 (Star), 13 (Green Start), 21 (Star), 26 (Yellow Start), 34 (Star), 39 (Blue Start), 47 (Star)
private val GLOBAL_SAFE_CELLS = setOf(0, 8, 13, 21, 26, 34, 39, 47)

@Composable
fun LudoScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val allUsers by repository.allUsers.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val scope = rememberCoroutineScope()

    var selectedTable by remember { mutableStateOf(DEFAULT_LUDO_TABLES[1]) }
    var isInGame by remember { mutableStateOf(false) }
    var isMatchmaking by remember { mutableStateOf(false) }
    var opponentProfile by remember { mutableStateOf(FAKE_LUDO_OPPONENTS.random()) }
    var recentOpponentNames by remember { mutableStateOf<List<String>>(listOf(opponentProfile.name)) }

    // Match Turn State
    var isPlayerTurn by remember { mutableStateOf(true) }
    var diceValue by remember { mutableStateOf(1) }
    var isDiceRolling by remember { mutableStateOf(false) }
    var hasRolledDice by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Roll the dice to start!") }

    // 4 Authentic Tokens for Player (Red) and 4 for Opponent (Green)
    var playerTokens by remember {
        mutableStateOf(
            listOf(
                LudoToken(1, LudoColor.RED),
                LudoToken(2, LudoColor.RED),
                LudoToken(3, LudoColor.RED),
                LudoToken(4, LudoColor.RED)
            )
        )
    }
    var opponentTokens by remember {
        mutableStateOf(
            listOf(
                LudoToken(1, LudoColor.GREEN),
                LudoToken(2, LudoColor.GREEN),
                LudoToken(3, LudoColor.GREEN),
                LudoToken(4, LudoColor.GREEN)
            )
        )
    }

    var gameWinner by remember { mutableStateOf<String?>(null) } // "PLAYER" or "OPPONENT"
    var showWinnerDialog by remember { mutableStateOf(false) }

    // Forward declaration of bot execution
    fun executeBotTurn() {
        scope.launch {
            delay(900)
            isDiceRolling = true
            delay(500)
            isDiceRolling = false

            // Bot Dice Rigging based on Admin YES/NO winner control
            val roll = if (adminConfig.ludoPlayerWins) {
                // If Admin forces player to win: Opponent rolls lower (1..4) and rarely gets 6
                if (opponentTokens.all { it.isInBase }) {
                    if (Random.nextDouble() < 0.25) 6 else Random.nextInt(1, 5)
                } else {
                    Random.nextInt(1, 4)
                }
            } else {
                // Admin forces House/Opponent to win: Opponent gets frequent 6s and high rolls
                if (opponentTokens.any { it.isInBase } && Random.nextDouble() < 0.65) {
                    6
                } else {
                    Random.nextInt(4, 7)
                }
            }
            diceValue = roll

            // Find valid movable bot tokens
            val movable = opponentTokens.filter {
                if (it.isFinished) false
                else if (it.isInBase) roll == 6
                else (it.step + roll) <= 56
            }

            if (movable.isEmpty()) {
                statusMessage = "${opponentProfile.name} rolled $roll. No moves! Your turn."
                delay(1000)
                isPlayerTurn = true
                hasRolledDice = false
            } else {
                // Prefer capturing player token, else prefer unlocking, else furthest advance
                val chosen = movable.find { tok ->
                    val nextStep = if (tok.isInBase) 0 else tok.step + roll
                    if (nextStep <= 50) {
                        val globalCell = (13 + nextStep) % 52
                        if (globalCell !in GLOBAL_SAFE_CELLS) {
                            playerTokens.any { !it.isInBase && !it.isFinished && it.step <= 50 && it.step == globalCell }
                        } else false
                    } else false
                } ?: movable.find { it.isInBase && roll == 6 }
                ?: movable.maxByOrNull { it.step }!!

                val targetStep = if (chosen.isInBase) 0 else chosen.step + roll
                val isFin = targetStep >= 56

                opponentTokens = opponentTokens.map {
                    if (it.id == chosen.id) it.copy(step = targetStep.coerceAtMost(56), isHome = isFin) else it
                }

                // Check capture player
                var captured = false
                if (targetStep <= 50) {
                    val globalCell = (13 + targetStep) % 52
                    if (globalCell !in GLOBAL_SAFE_CELLS) {
                        val hitPlayer = playerTokens.find { !it.isInBase && !it.isFinished && it.step <= 50 && it.step == globalCell }
                        if (hitPlayer != null) {
                            playerTokens = playerTokens.map {
                                if (it.id == hitPlayer.id) it.copy(step = -1) else it
                            }
                            captured = true
                            statusMessage = "💥 ${opponentProfile.name} captured your token!"
                        }
                    }
                }

                // Check victory
                if (opponentTokens.all { it.isFinished }) {
                    gameWinner = "OPPONENT"
                    showWinnerDialog = true
                    repository.recordLoss(selectedTable.entryFee, "1v1 Ludo Match vs ${opponentProfile.name}")
                    return@launch
                }

                if (roll == 6 || captured) {
                    statusMessage = if (captured) "💥 Opponent captured and rolls again!" else "🎲 Opponent rolled 6 and rolls again!"
                    delay(1200)
                    executeBotTurn()
                } else {
                    statusMessage = "Your turn! Roll the dice 🎲"
                    delay(800)
                    isPlayerTurn = true
                    hasRolledDice = false
                }
            }
        }
    }

    // Player dice roll handler
    fun handlePlayerDiceRoll() {
        if (!isPlayerTurn || hasRolledDice || isDiceRolling) return
        scope.launch {
            isDiceRolling = true
            delay(500)
            isDiceRolling = false
            hasRolledDice = true

            // Admin Panel Winner Rig Control
            val roll = if (adminConfig.ludoDiceOverride != null && adminConfig.ludoDiceOverride in 1..6) {
                adminConfig.ludoDiceOverride!!
            } else if (adminConfig.ludoPlayerWins) {
                // Admin guarantees Player Wins: High rolls and automatic 6 to unlock tokens
                if (playerTokens.any { it.isInBase } && (playerTokens.all { it.isInBase } || Random.nextDouble() < 0.65)) {
                    6
                } else {
                    // Check if a capture is possible within 1..6
                    var captureRoll: Int? = null
                    for (tok in playerTokens.filter { !it.isInBase && !it.isFinished && it.step <= 50 }) {
                        for (r in 1..6) {
                            val nextS = tok.step + r
                            if (nextS <= 50 && nextS !in GLOBAL_SAFE_CELLS) {
                                if (opponentTokens.any { !it.isInBase && !it.isFinished && it.step <= 50 && ((13 + it.step) % 52) == nextS }) {
                                    captureRoll = r
                                    break
                                }
                            }
                        }
                        if (captureRoll != null) break
                    }
                    captureRoll ?: listOf(5, 6, 4, 6).random()
                }
            } else {
                // Admin forces House to win: Player gets lower rolls (1, 2, 3)
                if (playerTokens.all { it.isInBase }) {
                    if (Random.nextDouble() < 0.20) 6 else Random.nextInt(1, 5)
                } else {
                    Random.nextInt(1, 4)
                }
            }
            diceValue = roll

            val movable = playerTokens.filter {
                if (it.isFinished) false
                else if (it.isInBase) roll == 6
                else (it.step + roll) <= 56
            }

            if (movable.isEmpty()) {
                statusMessage = "Rolled $roll! No possible moves. Opponent's turn."
                delay(1200)
                isPlayerTurn = false
                hasRolledDice = false
                executeBotTurn()
            } else if (movable.size == 1) {
                // Auto move single movable token for fluid experience
                val tok = movable.first()
                delay(300)
                val targetStep = if (tok.isInBase) 0 else tok.step + roll
                val isFin = targetStep >= 56

                playerTokens = playerTokens.map {
                    if (it.id == tok.id) it.copy(step = targetStep.coerceAtMost(56), isHome = isFin) else it
                }

                // Check capture opponent
                var captured = false
                if (targetStep <= 50 && targetStep !in GLOBAL_SAFE_CELLS) {
                    val hitOpp = opponentTokens.find { !it.isInBase && !it.isFinished && it.step <= 50 && ((13 + it.step) % 52) == targetStep }
                    if (hitOpp != null) {
                        opponentTokens = opponentTokens.map {
                            if (it.id == hitOpp.id) it.copy(step = -1) else it
                        }
                        captured = true
                        Toast.makeText(context, "💥 You captured ${opponentProfile.name}'s token! Extra Roll!", Toast.LENGTH_SHORT).show()
                    }
                }

                // Check victory
                if (playerTokens.all { it.isFinished }) {
                    gameWinner = "PLAYER"
                    showWinnerDialog = true
                    repository.winLudoMatch(selectedTable.entryFee, selectedTable.prizePool, opponentProfile.name)
                    return@launch
                }

                if (roll == 6 || captured) {
                    statusMessage = if (captured) "🎉 Captured! You get an extra roll!" else "🎉 Rolled a 6! Roll again!"
                    hasRolledDice = false
                } else {
                    statusMessage = "${opponentProfile.name}'s turn..."
                    delay(800)
                    isPlayerTurn = false
                    hasRolledDice = false
                    executeBotTurn()
                }
            } else {
                statusMessage = "Choose which token to move!"
            }
        }
    }

    // Player manually selects a token to advance
    fun handlePlayerTokenClick(token: LudoToken) {
        if (!isPlayerTurn || !hasRolledDice) return
        val roll = diceValue
        val canMove = if (token.isFinished) false
        else if (token.isInBase) roll == 6
        else (token.step + roll) <= 56

        if (!canMove) {
            Toast.makeText(context, "This token cannot move with $roll", Toast.LENGTH_SHORT).show()
            return
        }

        val targetStep = if (token.isInBase) 0 else token.step + roll
        val isFin = targetStep >= 56

        playerTokens = playerTokens.map {
            if (it.id == token.id) it.copy(step = targetStep.coerceAtMost(56), isHome = isFin) else it
        }

        // Check capture opponent
        var captured = false
        if (targetStep <= 50 && targetStep !in GLOBAL_SAFE_CELLS) {
            val hitOpp = opponentTokens.find { !it.isInBase && !it.isFinished && it.step <= 50 && ((13 + it.step) % 52) == targetStep }
            if (hitOpp != null) {
                opponentTokens = opponentTokens.map {
                    if (it.id == hitOpp.id) it.copy(step = -1) else it
                }
                captured = true
                Toast.makeText(context, "💥 You captured ${opponentProfile.name}'s token! Extra Roll!", Toast.LENGTH_SHORT).show()
            }
        }

        // Check victory
        if (playerTokens.all { it.isFinished }) {
            gameWinner = "PLAYER"
            showWinnerDialog = true
            repository.winLudoMatch(selectedTable.entryFee, selectedTable.prizePool, opponentProfile.name)
            return
        }

        if (roll == 6 || captured) {
            statusMessage = if (captured) "🎉 Captured! You get an extra roll!" else "🎉 Rolled a 6! Roll again!"
            hasRolledDice = false
        } else {
            statusMessage = "${opponentProfile.name}'s turn..."
            scope.launch {
                delay(800)
                isPlayerTurn = false
                hasRolledDice = false
                executeBotTurn()
            }
        }
    }

    fun startMatchmaking() {
        val user = currentUser ?: return
        if (user.wallet.totalBalance < selectedTable.entryFee) {
            Toast.makeText(context, "Insufficient balance! Please recharge wallet.", Toast.LENGTH_LONG).show()
            onNavigateToWallet()
            return
        }

        repository.deductBetAmount(selectedTable.entryFee, "1v1 Ludo Match Entry Fee: ${selectedTable.name}")
        isMatchmaking = true
        scope.launch {
            delay(1600)
            val liveCloudProfiles = allUsers
                .filter { it.id != user.id && it.mobileNumber != user.mobileNumber && it.name.isNotBlank() }
                .mapIndexed { idx, u ->
                    LudoOpponentProfile(
                        id = u.id,
                        name = u.name.trim(),
                        city = "Live Player",
                        level = 20 + (idx % 18),
                        winRate = 62 + (idx % 14),
                        totalWon = 50000.0 + (idx * 7500),
                        avatarColorHex = listOf(0xFF00E676, 0xFF00B0FF, 0xFFE040FB, 0xFFFFB300, 0xFFFF5252)[idx % 5]
                    )
                }
            val pool = (liveCloudProfiles + FAKE_LUDO_OPPONENTS).distinctBy { it.name.lowercase() }
            val freshCandidates = pool.filter { it.name != opponentProfile.name && it.name !in recentOpponentNames }
                .ifEmpty { pool.filter { it.name != opponentProfile.name } }
                .ifEmpty { FAKE_LUDO_OPPONENTS }
            val picked = freshCandidates.random()
            opponentProfile = picked
            recentOpponentNames = (recentOpponentNames + picked.name).takeLast(12)
            isMatchmaking = false
            isInGame = true
            isPlayerTurn = true
            diceValue = 1
            hasRolledDice = false
            statusMessage = "Match started! Roll the dice 🎲"
            playerTokens = listOf(
                LudoToken(1, LudoColor.RED),
                LudoToken(2, LudoColor.RED),
                LudoToken(3, LudoColor.RED),
                LudoToken(4, LudoColor.RED)
            )
            opponentTokens = listOf(
                LudoToken(1, LudoColor.GREEN),
                LudoToken(2, LudoColor.GREEN),
                LudoToken(3, LudoColor.GREEN),
                LudoToken(4, LudoColor.GREEN)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Luxury Top Bar
        Surface(color = DarkSurface, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "LUDO KING ROYAL",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFF9100),
                                    letterSpacing = 1.sp
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("1v1 PRO", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                            }
                        }
                        Text(
                            text = if (isInGame) "Table: ${selectedTable.name} • Pot ₹${selectedTable.prizePool.toInt()}" else "Authentic 4-Token Classic Indian Ludo",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                        )
                    }
                }

                // Balance Chip
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(DarkCardSurface)
                        .border(1.dp, Color(0xFFFF9100).copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .clickable { onNavigateToWallet() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color(0xFFFF9100), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "₹${String.format("%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextGold)
                    )
                }
            }
        }

        if (isMatchmaking) {
            // MATCHMAKING RADAR SCREEN
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "radar")
                    val pulseScale by infiniteTransition.animateFloat(
                        initialValue = 0.8f,
                        targetValue = 1.3f,
                        animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "pulse"
                    )

                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFFFF9100).copy(alpha = 0.4f), Color.Transparent))),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .clip(CircleShape)
                                .background(DarkSurface)
                                .border(2.dp, Color(0xFFFF9100), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Casino, contentDescription = null, tint = Color(0xFFFF9100), modifier = Modifier.size(44.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "CONNECTING TO LIVE OPPONENT...",
                        fontWeight = FontWeight.Black,
                        color = GoldLight,
                        fontSize = 18.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Table: ${selectedTable.name} • Entry ₹${selectedTable.entryFee.toInt()}",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        color = Color(0xFFFF9100),
                        trackColor = DarkSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        } else if (!isInGame) {
            // LOBBY & TABLE SELECTION
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    // Luxury Hero Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFF9100), GoldPrimary))),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("LUDO KING VIP 1v1", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 18.sp)
                                    Text("Classic 4 Tokens • Real Dice Rolling • Safe Stars & Captures", color = TextSecondary, fontSize = 11.sp)
                                }
                                Surface(
                                    color = NeonGreen.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("LIVE MULTIPLAYER", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    Text("SELECT MATCH TABLE", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextGold))
                }

                items(DEFAULT_LUDO_TABLES) { table ->
                    val isSelected = selectedTable.id == table.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF1E2230) else DarkSurface),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color(0xFFFF9100) else DarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTable = table }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedTable = table },
                                    colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFFF9100))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(table.name, fontWeight = FontWeight.Bold, color = if (isSelected) GoldLight else TextPrimary, fontSize = 14.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = if (table.badge.contains("HOT")) NeonRed.copy(alpha = 0.2f) else DarkSurfaceVariant,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(table.badge, fontSize = 9.sp, fontWeight = FontWeight.Black, color = if (table.badge.contains("HOT")) NeonRed else TextGold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("🟢 ${table.activePlayers} Players waiting", color = TextMuted, fontSize = 11.sp)
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("Entry: ₹${table.entryFee.toInt()}", color = TextSecondary, fontSize = 12.sp)
                                Text("Win: ₹${table.prizePool.toInt()}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { startMatchmaking() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "START 1v1 MATCH • ENTRY ₹${selectedTable.entryFee.toInt()}",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                    }
                }

                item {
                    InGameBetHistorySection(
                        screen = AppScreen.LUDO,
                        repository = repository
                    )
                }
            }
        } else {
            // IN-GAME ACTIVE LUDO MATCH SCREEN
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Opponent Bar
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (!isPlayerTurn) Color(0xFF00E676).copy(alpha = 0.15f) else DarkSurface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(
                            if (!isPlayerTurn) listOf(Color(0xFF00E676), GoldPrimary)
                            else listOf(DarkBorder, DarkBorder)
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(opponentProfile.avatarColorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(opponentProfile.name.take(1), color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(opponentProfile.name, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(color = GoldPrimary.copy(alpha = 0.2f), shape = RoundedCornerShape(3.dp)) {
                                        Text("Lv.${opponentProfile.level}", color = GoldLight, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 3.dp))
                                    }
                                }
                                Text("📍 ${opponentProfile.city} • Win ${opponentProfile.winRate}%", color = TextSecondary, fontSize = 10.sp)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!isPlayerTurn) {
                                Surface(color = Color(0xFF00E676).copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                                    Text("ROLLING...", color = Color(0xFF00E676), fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            // Tokens Finished Count
                            Text("🏁 ${opponentTokens.count { it.isFinished }}/4", color = Color(0xFF00E676), fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }

                // Middle: 15x15 Authentic Classic Ludo Board
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2C1E11)) // Mahogany wood frame
                        .border(3.dp, Brush.linearGradient(listOf(GoldPrimary, Color(0xFF8D6E63))), RoundedCornerShape(12.dp))
                        .padding(4.dp)
                ) {
                    LudoClassic15x15Board(
                        playerTokens = playerTokens,
                        opponentTokens = opponentTokens,
                        onPlayerTokenClick = { handlePlayerTokenClick(it) },
                        isPlayerTurn = isPlayerTurn && hasRolledDice,
                        activeDiceRoll = diceValue
                    )
                }

                // Status Strip
                Surface(
                    color = DarkSurfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        color = if (isPlayerTurn) GoldLight else Color(0xFF00E676),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp)
                    )
                }

                // Bottom Player Bar & 3D Dice Box
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isPlayerTurn) Color(0xFFFF3D00).copy(alpha = 0.15f) else DarkSurface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(
                            if (isPlayerTurn) listOf(Color(0xFFFF3D00), GoldPrimary)
                            else listOf(DarkBorder, DarkBorder)
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF3D00)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("ME", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(currentUser?.name ?: "You", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                                Text("🏁 Tokens Home: ${playerTokens.count { it.isFinished }}/4", color = Color(0xFFFF3D00), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }

                        // Dice Area
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LudoDiceBox(
                                value = diceValue,
                                isRolling = isDiceRolling,
                                isEnabled = isPlayerTurn && !hasRolledDice,
                                onClick = { handlePlayerDiceRoll() }
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            if (isPlayerTurn && !hasRolledDice) {
                                Button(
                                    onClick = { handlePlayerDiceRoll() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text("ROLL 🎲", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // GAME OVER / WINNER DIALOG (विजेता का नाम और जीती हुई राशि)
    if (showWinnerDialog) {
        val isUserWinner = gameWinner == "PLAYER"
        val winnerName = if (isUserWinner) (currentUser?.name?.ifBlank { "Player" } ?: "Player") else opponentProfile.name
        val winnerId = if (isUserWinner) (currentUser?.id ?: "SG-7821") else opponentProfile.id
        val wonAmount = selectedTable.prizePool.toInt()

        AlertDialog(
            onDismissRequest = { },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                if (isUserWinner) Brush.radialGradient(listOf(GoldLight, GoldDark))
                                else Brush.radialGradient(listOf(NeonRed, Color(0xFF880E4F)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUserWinner) Icons.Default.EmojiEvents else Icons.Default.Close,
                            contentDescription = "Trophy",
                            tint = if (isUserWinner) DarkBackground else Color.White,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isUserWinner) "🎉 Congratulations! ${winnerName}" else "😔 Sorry! आप हार गए",
                        color = if (isUserWinner) GoldPrimary else NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 19.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isUserWinner) "आप विजेता बन चुके हैं! आपने ₹$wonAmount जीता!" else "आपने ₹${selectedTable.entryFee.toInt()} हारा!",
                        color = if (isUserWinner) NeonGreen else NeonRed,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Winner Name Card with Golden border
                    Surface(
                        color = if (isUserWinner) Color(0xFF1E2818) else DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (isUserWinner) NeonGreen else DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "🏆 LUDO 1v1 MATCH WINNER",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = winnerName.uppercase(),
                                color = if (isUserWinner) NeonGreen else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Player ID: $winnerId",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Won / Lost Amount Prize Box
                    Surface(
                        color = DarkBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, (if (isUserWinner) GoldPrimary else NeonRed).copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isUserWinner) "आपने जीता (YOU WON)" else "आपने हारा (YOU LOST)",
                                color = if (isUserWinner) TextGold else NeonRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isUserWinner) "+₹$wonAmount.00" else "-₹${selectedTable.entryFee.toInt()}.00",
                                color = if (isUserWinner) NeonGreen else NeonRed,
                                fontWeight = FontWeight.Black,
                                fontSize = 28.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isUserWinner)
                                    "✅ बधाई हो! ₹$wonAmount.00 आपके विनिंग वॉलेट में तुरंत जोड़ दिया गया है!"
                                else
                                    "विपक्षी खिलाड़ी ${opponentProfile.name} ने ₹$wonAmount का मैच पहले पूरा किया।",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Opponent Details
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "टेबल: ${selectedTable.name}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "प्रवेश शुल्क: ₹${selectedTable.entryFee.toInt()}",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWinnerDialog = false
                        startMatchmaking()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PLAY REMATCH (दोबारा खेलें)", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showWinnerDialog = false
                        isInGame = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("LUDO LOBBY (लॉबी में जाएं)", color = TextSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// 3D Animated Ludo Dice Graphic
@Composable
fun LudoDiceBox(
    value: Int,
    isRolling: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (isRolling) 720f else 0f,
        animationSpec = tween(500, easing = LinearEasing),
        label = "diceRoll"
    )

    Surface(
        onClick = onClick,
        enabled = isEnabled,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFFFFDF5),
        border = BorderStroke(2.dp, if (isEnabled) Color(0xFFFF9100) else Color(0xFFCCCCCC)),
        shadowElevation = if (isEnabled) 8.dp else 2.dp,
        modifier = Modifier
            .size(46.dp)
            .rotate(rotation)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(36.dp)) {
                val dotRadius = 2.5.dp.toPx()
                val w = size.width
                val h = size.height

                fun drawDot(x: Float, y: Float) {
                    drawCircle(color = Color(0xFF1A1A1A), radius = dotRadius, center = Offset(x, y))
                }

                val left = w * 0.25f
                val midX = w * 0.5f
                val right = w * 0.75f
                val top = h * 0.25f
                val midY = h * 0.5f
                val bot = h * 0.75f

                when (value) {
                    1 -> drawDot(midX, midY)
                    2 -> { drawDot(left, top); drawDot(right, bot) }
                    3 -> { drawDot(left, top); drawDot(midX, midY); drawDot(right, bot) }
                    4 -> { drawDot(left, top); drawDot(right, top); drawDot(left, bot); drawDot(right, bot) }
                    5 -> { drawDot(left, top); drawDot(right, top); drawDot(midX, midY); drawDot(left, bot); drawDot(right, bot) }
                    6 -> { drawDot(left, top); drawDot(right, top); drawDot(left, midY); drawDot(right, midY); drawDot(left, bot); drawDot(right, bot) }
                }
            }
        }
    }
}

// Complete 15x15 Authentic Classic Ludo Board
@Composable
fun LudoClassic15x15Board(
    playerTokens: List<LudoToken>,
    opponentTokens: List<LudoToken>,
    onPlayerTokenClick: (LudoToken) -> Unit,
    isPlayerTurn: Boolean,
    activeDiceRoll: Int
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boardWidth = maxWidth
        val cellDp = boardWidth / 15f

        // 1. Draw 15x15 Board Grid & Layout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cW = w / 15f
            val cH = h / 15f

            // Background Board Felt
            drawRect(color = Color(0xFFF9F7F1), size = Size(w, h))

            // Red Yard (Top-Left 6x6)
            drawRect(color = Color(0xFFD32F2F), topLeft = Offset(0f, 0f), size = Size(cW * 6, cH * 6))
            drawRect(color = Color.White, topLeft = Offset(cW * 1, cH * 1), size = Size(cW * 4, cH * 4))
            drawCircle(color = Color(0xFFD32F2F), radius = cW * 0.5f, center = Offset(cW * 2f, cH * 2f))
            drawCircle(color = Color(0xFFD32F2F), radius = cW * 0.5f, center = Offset(cW * 4f, cH * 2f))
            drawCircle(color = Color(0xFFD32F2F), radius = cW * 0.5f, center = Offset(cW * 2f, cH * 4f))
            drawCircle(color = Color(0xFFD32F2F), radius = cW * 0.5f, center = Offset(cW * 4f, cH * 4f))

            // Green Yard (Top-Right 6x6)
            drawRect(color = Color(0xFF2E7D32), topLeft = Offset(cW * 9, 0f), size = Size(cW * 6, cH * 6))
            drawRect(color = Color.White, topLeft = Offset(cW * 10, cH * 1), size = Size(cW * 4, cH * 4))
            drawCircle(color = Color(0xFF2E7D32), radius = cW * 0.5f, center = Offset(cW * 11f, cH * 2f))
            drawCircle(color = Color(0xFF2E7D32), radius = cW * 0.5f, center = Offset(cW * 13f, cH * 2f))
            drawCircle(color = Color(0xFF2E7D32), radius = cW * 0.5f, center = Offset(cW * 11f, cH * 4f))
            drawCircle(color = Color(0xFF2E7D32), radius = cW * 0.5f, center = Offset(cW * 13f, cH * 4f))

            // Blue Yard (Bottom-Left 6x6)
            drawRect(color = Color(0xFF1976D2), topLeft = Offset(0f, cH * 9), size = Size(cW * 6, cH * 6))
            drawRect(color = Color.White, topLeft = Offset(cW * 1, cH * 10), size = Size(cW * 4, cH * 4))
            drawCircle(color = Color(0xFF1976D2), radius = cW * 0.5f, center = Offset(cW * 2f, cH * 11f))
            drawCircle(color = Color(0xFF1976D2), radius = cW * 0.5f, center = Offset(cW * 4f, cH * 11f))
            drawCircle(color = Color(0xFF1976D2), radius = cW * 0.5f, center = Offset(cW * 2f, cH * 13f))
            drawCircle(color = Color(0xFF1976D2), radius = cW * 0.5f, center = Offset(cW * 4f, cH * 13f))

            // Yellow Yard (Bottom-Right 6x6)
            drawRect(color = Color(0xFFFBC02D), topLeft = Offset(cW * 9, cH * 9), size = Size(cW * 6, cH * 6))
            drawRect(color = Color.White, topLeft = Offset(cW * 10, cH * 10), size = Size(cW * 4, cH * 4))
            drawCircle(color = Color(0xFFFBC02D), radius = cW * 0.5f, center = Offset(cW * 11f, cH * 11f))
            drawCircle(color = Color(0xFFFBC02D), radius = cW * 0.5f, center = Offset(cW * 13f, cH * 11f))
            drawCircle(color = Color(0xFFFBC02D), radius = cW * 0.5f, center = Offset(cW * 11f, cH * 13f))
            drawCircle(color = Color(0xFFFBC02D), radius = cW * 0.5f, center = Offset(cW * 13f, cH * 13f))

            // Home Stretch Columns
            // Red Home Column (row 7, col 1..5)
            for (col in 1..5) {
                drawRect(color = Color(0xFFE53935), topLeft = Offset(cW * col, cH * 7), size = Size(cW, cH))
            }
            // Green Home Column (col 7, row 1..5)
            for (row in 1..5) {
                drawRect(color = Color(0xFF43A047), topLeft = Offset(cW * 7, cH * row), size = Size(cW, cH))
            }
            // Yellow Home Column (row 7, col 9..13)
            for (col in 9..13) {
                drawRect(color = Color(0xFFFDD835), topLeft = Offset(cW * col, cH * 7), size = Size(cW, cH))
            }
            // Blue Home Column (col 7, row 9..13)
            for (row in 9..13) {
                drawRect(color = Color(0xFF1E88E5), topLeft = Offset(cW * 7, cH * row), size = Size(cW, cH))
            }

            // Start cells with starting arrows / color
            // Red Start: row 6, col 1
            drawRect(color = Color(0xFFEF5350), topLeft = Offset(cW * 1, cH * 6), size = Size(cW, cH))
            // Green Start: row 1, col 8
            drawRect(color = Color(0xFF66BB6A), topLeft = Offset(cW * 8, cH * 1), size = Size(cW, cH))
            // Yellow Start: row 8, col 13
            drawRect(color = Color(0xFFFFF176), topLeft = Offset(cW * 13, cH * 8), size = Size(cW, cH))
            // Blue Start: row 13, col 6
            drawRect(color = Color(0xFF42A5F5), topLeft = Offset(cW * 6, cH * 13), size = Size(cW, cH))

            // Center Home Triangle (3x3)
            val pathGreen = Path().apply {
                moveTo(cW * 6, cH * 6)
                lineTo(cW * 9, cH * 6)
                lineTo(cW * 7.5f, cH * 7.5f)
                close()
            }
            drawPath(pathGreen, color = Color(0xFF2E7D32))

            val pathRed = Path().apply {
                moveTo(cW * 6, cH * 6)
                lineTo(cW * 7.5f, cH * 7.5f)
                lineTo(cW * 6, cH * 9)
                close()
            }
            drawPath(pathRed, color = Color(0xFFD32F2F))

            val pathBlue = Path().apply {
                moveTo(cW * 6, cH * 9)
                lineTo(cW * 7.5f, cH * 7.5f)
                lineTo(cW * 9, cH * 9)
                close()
            }
            drawPath(pathBlue, color = Color(0xFF1976D2))

            val pathYellow = Path().apply {
                moveTo(cW * 9, cH * 6)
                lineTo(cW * 9, cH * 9)
                lineTo(cW * 7.5f, cH * 7.5f)
                close()
            }
            drawPath(pathYellow, color = Color(0xFFFBC02D))

            // Center Golden Crown Circle
            drawCircle(color = Color(0xFFFFD700), radius = cW * 0.6f, center = Offset(cW * 7.5f, cH * 7.5f))

            // Grid Lines across tracks
            for (i in 0..15) {
                drawLine(
                    color = Color(0xFF424242).copy(alpha = 0.35f),
                    start = Offset(cW * i, 0f),
                    end = Offset(cW * i, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color(0xFF424242).copy(alpha = 0.35f),
                    start = Offset(0f, cH * i),
                    end = Offset(w, cH * i),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Safe Stars on designated track cells
            val starCells = listOf(
                Pair(6, 1),  // Red Start
                Pair(2, 6),  // Safe Star
                Pair(1, 8),  // Green Start
                Pair(6, 12), // Safe Star
                Pair(8, 13), // Yellow Start
                Pair(12, 8), // Safe Star
                Pair(13, 6), // Blue Start
                Pair(8, 2)   // Safe Star
            )
            starCells.forEach { (r, c) ->
                drawCircle(color = Color(0xFFFFB300), radius = cW * 0.28f, center = Offset(cW * (c + 0.5f), cH * (r + 0.5f)))
            }
        }

        // 2. Render Player Tokens (Red)
        playerTokens.forEachIndexed { idx, tok ->
            val canMoveThis = isPlayerTurn && (
                    (tok.isInBase && activeDiceRoll == 6) ||
                            (!tok.isInBase && !tok.isFinished && tok.step + activeDiceRoll <= 56)
                    )
            val (r, c) = getLudoRowCol(isPlayer = true, step = tok.step, index = idx)

            Box(
                modifier = Modifier
                    .offset(x = cellDp * c + cellDp * 0.05f, y = cellDp * r + cellDp * 0.05f)
                    .size(cellDp * 0.9f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFFF5252), Color(0xFFB71C1C))
                        )
                    )
                    .border(
                        if (canMoveThis) 2.5.dp else 1.5.dp,
                        if (canMoveThis) Color(0xFFFFD700) else Color.White,
                        CircleShape
                    )
                    .clickable(enabled = isPlayerTurn) { onPlayerTokenClick(tok) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (tok.isFinished) "🏆" else "${tok.id}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }

        // 3. Render Opponent Tokens (Green)
        opponentTokens.forEachIndexed { idx, tok ->
            val (r, c) = getLudoRowCol(isPlayer = false, step = tok.step, index = idx)

            Box(
                modifier = Modifier
                    .offset(x = cellDp * c + cellDp * 0.05f, y = cellDp * r + cellDp * 0.05f)
                    .size(cellDp * 0.9f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF69F0AE), Color(0xFF1B5E20))
                        )
                    )
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (tok.isFinished) "🏆" else "${tok.id}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp
                )
            }
        }
    }
}

// Global 52 track coordinate mapping
private val TRACK_52_CELLS = listOf(
    Pair(6, 1), Pair(6, 2), Pair(6, 3), Pair(6, 4), Pair(6, 5),
    Pair(5, 6), Pair(4, 6), Pair(3, 6), Pair(2, 6), Pair(1, 6), Pair(0, 6),
    Pair(0, 7), Pair(0, 8),
    Pair(1, 8), Pair(2, 8), Pair(3, 8), Pair(4, 8), Pair(5, 8),
    Pair(6, 9), Pair(6, 10), Pair(6, 11), Pair(6, 12), Pair(6, 13), Pair(6, 14),
    Pair(7, 14), Pair(8, 14),
    Pair(8, 13), Pair(8, 12), Pair(8, 11), Pair(8, 10), Pair(8, 9),
    Pair(9, 8), Pair(10, 8), Pair(11, 8), Pair(12, 8), Pair(13, 8), Pair(14, 8),
    Pair(14, 7), Pair(14, 6),
    Pair(13, 6), Pair(12, 6), Pair(11, 6), Pair(10, 6), Pair(9, 6),
    Pair(8, 5), Pair(8, 4), Pair(8, 3), Pair(8, 2), Pair(8, 1), Pair(8, 0),
    Pair(7, 0)
)

// Map player / opponent token step to board (row, col)
private fun getLudoRowCol(isPlayer: Boolean, step: Int, index: Int): Pair<Float, Float> {
    if (step == -1) {
        // Base Yard (4 circles)
        return if (isPlayer) {
            // Red Base (Top-Left)
            when (index) {
                0 -> Pair(1.5f, 1.5f)
                1 -> Pair(1.5f, 3.5f)
                2 -> Pair(3.5f, 1.5f)
                else -> Pair(3.5f, 3.5f)
            }
        } else {
            // Green Base (Top-Right)
            when (index) {
                0 -> Pair(1.5f, 10.5f)
                1 -> Pair(1.5f, 12.5f)
                2 -> Pair(3.5f, 10.5f)
                else -> Pair(3.5f, 12.5f)
            }
        }
    }

    if (isPlayer) {
        // Player (Red) starts at Track cell 0
        if (step in 0..50) {
            val cell = TRACK_52_CELLS[step % TRACK_52_CELLS.size]
            return Pair(cell.first.toFloat(), cell.second.toFloat())
        }
        // Red Home Corridor (step 51..55) -> row 7, col 1..5
        if (step in 51..55) {
            val col = (step - 50).toFloat()
            return Pair(7f, col)
        }
        // Home Finished -> Center Red triangle
        return Pair(7f, 6.2f)
    } else {
        // Opponent (Green) starts at Track cell 13
        if (step in 0..50) {
            val globalIndex = (13 + step) % TRACK_52_CELLS.size
            val cell = TRACK_52_CELLS[globalIndex]
            return Pair(cell.first.toFloat(), cell.second.toFloat())
        }
        // Green Home Corridor (step 51..55) -> col 7, row 1..5
        if (step in 51..55) {
            val row = (step - 50).toFloat()
            return Pair(row, 7f)
        }
        // Home Finished -> Center Green triangle
        return Pair(6.2f, 7f)
    }
}
