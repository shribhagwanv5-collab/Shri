package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.R
import com.example.data.GameRepository
import com.example.model.CameraAngleOption
import com.example.model.User
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.ProvablyFairModal
import com.example.ui.theme.*
import com.example.util.CasinoHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

data class LiveCasinoTable(
    val id: String,
    val name: String,
    val category: String,
    val provider: String,
    val dealerName: String,
    val minBet: Double,
    val maxBet: Double,
    val livePlayers: Int,
    val badge: String,
    val gradient: List<Color>,
    val icon: ImageVector,
    @DrawableRes val bannerRes: Int
)

private val LIVE_TABLES = listOf(
    LiveCasinoTable(
        id = "tbl_roulette_1",
        name = "Lightning Roulette Live",
        category = "ROULETTE",
        provider = "Evolution Gaming",
        dealerName = "Priya Sharma (Monte Carlo Studio)",
        minBet = 10.0,
        maxBet = 50000.0,
        livePlayers = 2480,
        badge = "500X LIGHTNING ⚡",
        gradient = listOf(Color(0xFFD4AF37), Color(0xFF880E4F)),
        icon = Icons.Default.Casino,
        bannerRes = R.drawable.img_casino_lightning_roulette_1794538688146
    ),
    LiveCasinoTable(
        id = "tbl_baccarat_1",
        name = "Speed Baccarat Gold",
        category = "BACCARAT",
        provider = "Ezugi Live",
        dealerName = "Ananya Roy (Macau VIP Studio)",
        minBet = 50.0,
        maxBet = 100000.0,
        livePlayers = 1620,
        badge = "VIP FAST DEAL 12s",
        gradient = listOf(Color(0xFFD4AF37), Color(0xFF004D40)),
        icon = Icons.Default.Style,
        bannerRes = R.drawable.img_casino_speed_baccarat_1794538687783
    ),
    LiveCasinoTable(
        id = "tbl_andar_bahar_1",
        name = "Live Andar Bahar",
        category = "ANDAR_BAHAR",
        provider = "Super Spade Live",
        dealerName = "Kavita Verma (Royal Hindi Studio)",
        minBet = 20.0,
        maxBet = 25000.0,
        livePlayers = 3140,
        badge = "HINDI DEALER 🇮🇳",
        gradient = listOf(Color(0xFFFFB300), Color(0xFFB71C1C)),
        icon = Icons.Default.CardGiftcard,
        bannerRes = R.drawable.img_casino_andar_bahar_1794538688244
    ),
    LiveCasinoTable(
        id = "tbl_blackjack_1",
        name = "Infinite Blackjack 21",
        category = "BLACKJACK",
        provider = "Pragmatic Live",
        dealerName = "Elena V. (Penthouse VIP)",
        minBet = 100.0,
        maxBet = 50000.0,
        livePlayers = 890,
        badge = "UNLIMITED VIP SEATS",
        gradient = listOf(Color(0xFFD4AF37), Color(0xFF1A237E)),
        icon = Icons.Default.FilterFrames,
        bannerRes = R.drawable.img_casino_blackjack_1794538688786
    ),
    LiveCasinoTable(
        id = "tbl_sicbo_1",
        name = "Mega Sic Bo Live",
        category = "SIC_BO",
        provider = "Evolution Live",
        dealerName = "Jessica Lin (Macau Salon)",
        minBet = 10.0,
        maxBet = 20000.0,
        livePlayers = 740,
        badge = "1000X TRIPLE 🎲",
        gradient = listOf(Color(0xFFFFD54F), Color(0xFF4A148C)),
        icon = Icons.Default.Casino,
        bannerRes = R.drawable.img_casino_sic_bo_1794538689312
    ),
    LiveCasinoTable(
        id = "tbl_roulette_hindi",
        name = "Namaste Roulette Live",
        category = "ROULETTE",
        provider = "Ezugi Live",
        dealerName = "Meera Rajput (Jaipur Palace)",
        minBet = 20.0,
        maxBet = 30000.0,
        livePlayers = 1920,
        badge = "ROYAL DESI VIP 👑",
        gradient = listOf(Color(0xFFD4AF37), Color(0xFF9E1B32)),
        icon = Icons.Default.Casino,
        bannerRes = R.drawable.img_casino_namaste_roulette_1794538689285
    )
)

@Composable
fun LiveCasinoScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val hapticsEnabled by repository.hapticsEnabled.collectAsState()
    val activeSalonRoom by repository.activeSalonRoom.collectAsState()
    val selectedAvatarId by repository.selectedAvatarId.collectAsState()
    val scope = rememberCoroutineScope()

    var lobbyViewMode by remember { mutableIntStateOf(0) } // 0=4K Studios, 1=3D/VR Lounge, 2=Salon Prive
    var selectedCategory by remember { mutableStateOf("ALL") }
    var activeTable by remember { mutableStateOf<LiveCasinoTable?>(null) }
    var cameraAngle by remember { mutableStateOf(CameraAngleOption.WIDE_4K) }
    var showProvablyFairModal by remember { mutableStateOf(false) }

    // Live Gameplay State (When inside a table)
    var activeBetType by remember { mutableStateOf<String?>("RED") }
    var selectedChip by remember { mutableStateOf(50.0) }
    var totalBetPlaced by remember { mutableStateOf(0.0) }
    var lastRoundBet by remember { mutableStateOf(0.0) }
    var lastBetLabel by remember { mutableStateOf("") }
    var liveGameStage by remember { mutableStateOf("BETS_OPEN") }
    var roundCountdown by remember { mutableStateOf(10) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var wonAmount by remember { mutableStateOf(0.0) }
    var showResultDialog by remember { mutableStateOf(false) }
    var lastFairTx by remember { mutableStateOf<String?>(null) }

    val categories = listOf("ALL", "ROULETTE", "BACCARAT", "ANDAR_BAHAR", "BLACKJACK", "SIC_BO")

    val filteredTables = remember(selectedCategory) {
        if (selectedCategory == "ALL") LIVE_TABLES
        else LIVE_TABLES.filter { it.category == selectedCategory }
    }

    // Wheel rotation animation for roulette
    val infiniteTransition = rememberInfiniteTransition(label = "wheel_spin")
    val wheelRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (liveGameStage == "SPINNING") 1200 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wheel_rot"
    )

    BackHandler(enabled = activeTable != null) {
        activeTable = null
        totalBetPlaced = 0.0
    }

    fun defaultBetForTable(category: String): String = when (category) {
        "ROULETTE" -> "RED"
        "BACCARAT" -> "PLAYER"
        "ANDAR_BAHAR" -> "ANDAR"
        "BLACKJACK" -> "PLAYER_WIN"
        "SIC_BO" -> "BIG"
        else -> "RED"
    }

    // Function to run a live casino round with Haptics + Provably Fair cryptographic proof
    fun startLiveRound(table: LiveCasinoTable) {
        if (totalBetPlaced <= 0.0) {
            Toast.makeText(context, "Please place a bet chip first!", Toast.LENGTH_SHORT).show()
            return
        }

        scope.launch {
            val roundBet = totalBetPlaced
            val chosenBet = activeBetType ?: "BET"
            lastRoundBet = roundBet
            lastBetLabel = chosenBet
            liveGameStage = "SPINNING"
            for (cd in 3 downTo 1) {
                roundCountdown = cd
                CasinoHaptics.wheelTick(context, hapticsEnabled)
                delay(700)
            }

            // Determine outcome strictly respecting Admin Panel per-table override OR Master Live Casino control
            val tableOverride = adminConfig.casinoTableOutcomes[table.id] ?: "FOLLOW_MASTER"
            val effectiveMode = if (tableOverride == "FOLLOW_MASTER") {
                adminConfig.liveCasinoOutcomeMode
            } else {
                tableOverride
            }
            val isPlayerWinner = when (effectiveMode) {
                "PLAYER_WIN" -> true
                "FAIR" -> Random.nextDouble() < 0.45
                else -> false
            }

            val winMult = when (chosenBet) {
                "TIE" -> 9.0
                "GREEN_ZERO" -> 36.0
                "BLACKJACK_21" -> 2.5
                "PERFECT_PAIR" -> 11.0
                "ANY_TRIPLE" -> 30.0
                "DOUBLE_DICE" -> 11.0
                "BANKER" -> 1.95
                "ANDAR" -> 1.90
                else -> 2.00
            }

            val proof = repository.recordProvablyFairRound(
                gameName = table.name,
                summaryOutcome = if (isPlayerWinner) "WIN ($chosenBet)" else "HOUSE ($chosenBet)"
            )
            lastFairTx = proof.blockchainAnchorTx

            if (isPlayerWinner) {
                val winCash = roundBet * winMult
                wonAmount = winCash
                CasinoHaptics.bigWin(context, hapticsEnabled)
                repository.recordWin(winCash, "Live Casino: ${table.name} ($chosenBet)")
                resultText = "🎉 Congratulations! आपने ₹${String.format("%.0f", winCash)} जीता! ($chosenBet)"
            } else {
                wonAmount = 0.0
                CasinoHaptics.cardFlip(context, hapticsEnabled)
                repository.recordLoss(roundBet, "Live Casino: ${table.name} Loss")
                resultText = "😔 Sorry! आपने ₹${String.format("%.0f", roundBet)} Loss किया! ($chosenBet)"
            }

            liveGameStage = "RESULT"
            showResultDialog = true
            delay(2500)
            totalBetPlaced = 0.0
            liveGameStage = "BETS_OPEN"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EmeraldObsidianBg)
    ) {
        // Top Bar (Emerald Noir & 24K Gold Minimalist Header)
        Surface(color = EmeraldVelvetSurface, shadowElevation = 8.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    IconButton(onClick = {
                        if (activeTable != null) activeTable = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (activeTable != null) activeTable!!.name else "LIVE CASINO SUITE",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 0.4.sp,
                                    fontSize = 15.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = NeonRed,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        "LIVE",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (activeTable != null) "${activeTable!!.provider} • Dealer: ${activeTable!!.dealerName}" else "Official HD Live Dealers • 24x7 Real Tables",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Balance Chip
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable { onNavigateToWallet() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "₹${String.format("%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                            color = TextGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.AddCircle, contentDescription = "Deposit", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // IF ACTIVE TABLE IS SELECTED: SHOW INTERACTIVE LIVE TABLE ARENA
        if (activeTable != null) {
            val table = activeTable!!
            val isTableActive = adminConfig.isLiveCasinoEnabled && (table.id !in adminConfig.disabledCasinoTables)
            if (!isTableActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, NeonRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = NeonRed, modifier = Modifier.size(48.dp))
                            Text("TABLE CLOSED BY ADMIN", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Text(
                                "${table.name} is temporarily turned OFF by Admin. Please choose another live table.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { activeTable = null },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("BACK TO CASINO LOBBY", color = DarkBackground, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            } else LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 4K UHD Multi-Angle Studio HUD + Provably Fair Shield + Salon Prive Strip
                item {
                    Live4KStudioHud(
                        table = table,
                        salonRoom = activeSalonRoom,
                        cameraAngle = cameraAngle,
                        liveGameStage = liveGameStage,
                        roundCountdown = roundCountdown,
                        wheelRotation = wheelRotation,
                        totalBetPlaced = totalBetPlaced,
                        hapticsEnabled = hapticsEnabled,
                        onSelectCameraAngle = { cameraAngle = it },
                        onOpenProvablyFair = { showProvablyFairModal = true },
                        onLeaveSalonRoom = { repository.leaveSalonPriveRoom() }
                    )
                    lastFairTx?.let { tx ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            color = EmeraldCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showProvablyFairModal = true }
                        ) {
                            Text(
                                text = "🛡️ Blockchain Fair Proof: ${tx.take(24)}... (Tap to Verify)",
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Interactive Betting Board
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "SELECT OUTCOME TO BET (दांव चुनें):",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            if (table.category == "ROULETTE") {
                                // Roulette Bets: RED (2x), BLACK (2x), EVEN (2x), ODD (2x), GREEN ZERO (36x)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "RED 🔴",
                                        multiplier = "2.0x",
                                        color = Color(0xFFD32F2F),
                                        isSelected = activeBetType == "RED",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "RED" }
                                    )
                                    CasinoBetButton(
                                        title = "BLACK ⚫",
                                        multiplier = "2.0x",
                                        color = Color(0xFF212121),
                                        isSelected = activeBetType == "BLACK",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "BLACK" }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "EVEN",
                                        multiplier = "2.0x",
                                        color = Color(0xFF1E3A8A),
                                        isSelected = activeBetType == "EVEN",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "EVEN" }
                                    )
                                    CasinoBetButton(
                                        title = "ODD",
                                        multiplier = "2.0x",
                                        color = Color(0xFF1E3A8A),
                                        isSelected = activeBetType == "ODD",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "ODD" }
                                    )
                                    CasinoBetButton(
                                        title = "0 ZERO 🟢",
                                        multiplier = "36.0x",
                                        color = Color(0xFF2E7D32),
                                        isSelected = activeBetType == "GREEN_ZERO",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "GREEN_ZERO" }
                                    )
                                }
                            } else if (table.category == "BACCARAT") {
                                // Baccarat Bets: PLAYER (2x), TIE (9x), BANKER (1.95x)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "PLAYER",
                                        multiplier = "2.0x",
                                        color = Color(0xFF1976D2),
                                        isSelected = activeBetType == "PLAYER",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "PLAYER" }
                                    )
                                    CasinoBetButton(
                                        title = "TIE (टाई)",
                                        multiplier = "9.0x",
                                        color = Color(0xFF388E3C),
                                        isSelected = activeBetType == "TIE",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "TIE" }
                                    )
                                    CasinoBetButton(
                                        title = "BANKER",
                                        multiplier = "1.95x",
                                        color = Color(0xFFC2185B),
                                        isSelected = activeBetType == "BANKER",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "BANKER" }
                                    )
                                }
                            } else if (table.category == "BLACKJACK") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "PLAYER WIN",
                                        multiplier = "2.0x",
                                        color = Color(0xFF1565C0),
                                        isSelected = activeBetType == "PLAYER_WIN",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "PLAYER_WIN" }
                                    )
                                    CasinoBetButton(
                                        title = "BLACKJACK 21",
                                        multiplier = "2.5x",
                                        color = Color(0xFFB8860B),
                                        isSelected = activeBetType == "BLACKJACK_21",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "BLACKJACK_21" }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "DEALER BUST",
                                        multiplier = "2.0x",
                                        color = Color(0xFF2E7D32),
                                        isSelected = activeBetType == "DEALER_BUST",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "DEALER_BUST" }
                                    )
                                    CasinoBetButton(
                                        title = "PERFECT PAIR",
                                        multiplier = "11.0x",
                                        color = Color(0xFF6A1B9A),
                                        isSelected = activeBetType == "PERFECT_PAIR",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "PERFECT_PAIR" }
                                    )
                                }
                            } else if (table.category == "SIC_BO") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "BIG (11-17)",
                                        multiplier = "2.0x",
                                        color = Color(0xFFD32F2F),
                                        isSelected = activeBetType == "BIG",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "BIG" }
                                    )
                                    CasinoBetButton(
                                        title = "SMALL (4-10)",
                                        multiplier = "2.0x",
                                        color = Color(0xFF1565C0),
                                        isSelected = activeBetType == "SMALL",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "SMALL" }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "DOUBLE DICE",
                                        multiplier = "11.0x",
                                        color = Color(0xFF00695C),
                                        isSelected = activeBetType == "DOUBLE_DICE",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "DOUBLE_DICE" }
                                    )
                                    CasinoBetButton(
                                        title = "ANY TRIPLE",
                                        multiplier = "30.0x",
                                        color = Color(0xFF6A1B9A),
                                        isSelected = activeBetType == "ANY_TRIPLE",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "ANY_TRIPLE" }
                                    )
                                }
                            } else {
                                // Andar Bahar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CasinoBetButton(
                                        title = "ANDAR (अंदर)",
                                        multiplier = "1.9x",
                                        color = Color(0xFF1565C0),
                                        isSelected = activeBetType == "ANDAR",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "ANDAR" }
                                    )
                                    CasinoBetButton(
                                        title = "BAHAR (बाहर)",
                                        multiplier = "2.0x",
                                        color = Color(0xFFC62828),
                                        isSelected = activeBetType == "BAHAR",
                                        modifier = Modifier.weight(1f),
                                        onClick = { activeBetType = "BAHAR" }
                                    )
                                }
                            }
                        }
                    }
                }

                // Interactive Chip Selector
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "SELECT BET CHIP (चिप चुनें):",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf(10.0, 50.0, 100.0, 500.0, 1000.0).forEach { chipVal ->
                                    val isSelected = selectedChip == chipVal
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (chipVal) {
                                                    10.0 -> Color(0xFF1E88E5)
                                                    50.0 -> Color(0xFFE53935)
                                                    100.0 -> Color(0xFF43A047)
                                                    500.0 -> Color(0xFF8E24AA)
                                                    else -> Color(0xFFFFB300)
                                                }
                                            )
                                            .border(
                                                width = if (isSelected) 3.dp else 1.dp,
                                                color = if (isSelected) Color.White else Color.Black.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                selectedChip = chipVal
                                                val userBal = currentUser?.wallet?.totalBalance ?: 0.0
                                                if (userBal >= (totalBetPlaced + chipVal)) {
                                                    val success = repository.deductBetAmount(chipVal, "Live Casino: ${table.name}")
                                                    if (success) {
                                                        CasinoHaptics.chipPlace(context, hapticsEnabled)
                                                        totalBetPlaced += chipVal
                                                        Toast.makeText(context, "₹${chipVal.toInt()} Chip added on $activeBetType", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    Toast.makeText(context, "Insufficient balance!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "₹${chipVal.toInt()}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Action Button: Confirm & Spin Table
                            Button(
                                onClick = { startLiveRound(table) },
                                enabled = liveGameStage == "BETS_OPEN" && totalBetPlaced > 0,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    disabledContainerColor = DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkBackground)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (totalBetPlaced > 0) "SPIN / DEAL (₹${totalBetPlaced.toInt()}) 🎰" else "TAP CHIPS TO BET",
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                item {
                    InGameBetHistorySection(
                        screen = AppScreen.LIVE_CASINO,
                        repository = repository
                    )
                }
            }
        } else {
            // LOBBY VIEW: LUXURY VIP CASINO SHOWCASE WITH ORIGINAL BANNERS
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Luxury Grand VIP Salon Hero Banner
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0D14)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.horizontalGradient(listOf(GoldPrimary, Color(0xFFFFE082), GoldDark))
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_casino_hero_banner),
                                contentDescription = "Royal VIP Live Casino Suite",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.88f),
                                                Color.Black.copy(alpha = 0.45f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    color = GoldPrimary,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "👑 MONTE CARLO • MACAU • JAIPUR VIP",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.6.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Row {
                                    Text(
                                        text = "ROYAL SALON • 4K UHD & 3D LOUNGE",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                                Column {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(NeonGreen)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "4K Dealers • Salon Privé • Provably Fair SHA-256",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Luxury 3-Mode Selector: 4K Studios | 3D/VR Lounge | Salon Prive + Provably Fair Pill
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modes = listOf(
                            "🎥 4K Studios",
                            "🌐 3D/VR Lounge",
                            "🔐 Salon Privé"
                        )
                        modes.forEachIndexed { idx, label ->
                            val isSelected = lobbyViewMode == idx
                            Surface(
                                color = if (isSelected) GoldPrimary else EmeraldVelvetSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isSelected) GoldLight else ChampagneGold.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        CasinoHaptics.loungeStep(context, hapticsEnabled)
                                        lobbyViewMode = idx
                                    }
                                    .testTag("casino_lobby_mode_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) EmeraldObsidianBg else TextPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (lobbyViewMode == 1) {
                    item {
                        Casino3DLoungeView(
                            selectedAvatarId = selectedAvatarId,
                            hapticsEnabled = hapticsEnabled,
                            playerName = currentUser?.name?.ifBlank { "VIP Player" } ?: "VIP Player",
                            onSelectAvatar = { repository.setSelectedAvatarStyle(it.id) },
                            onEnterTable = { tableId ->
                                val matchTable = LIVE_TABLES.firstOrNull { it.id == tableId } ?: LIVE_TABLES.first()
                                activeBetType = defaultBetForTable(matchTable.category)
                                totalBetPlaced = 0.0
                                liveGameStage = "BETS_OPEN"
                                activeTable = matchTable
                            },
                            onOpenSalonPrive = { lobbyViewMode = 2 }
                        )
                    }
                } else if (lobbyViewMode == 2) {
                    item {
                        SalonPriveLobbyCard(
                            repository = repository,
                            activeRoom = activeSalonRoom,
                            hapticsEnabled = hapticsEnabled,
                            onRoomEntered = { room ->
                                val matchTable = LIVE_TABLES.firstOrNull { it.id == room.tableId } ?: LIVE_TABLES.first()
                                activeBetType = defaultBetForTable(matchTable.category)
                                totalBetPlaced = 0.0
                                liveGameStage = "BETS_OPEN"
                                activeTable = matchTable
                            }
                        )
                    }
                }

                // Category Filter Tabs + Provably Fair Button
                if (lobbyViewMode == 0) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(categories) { cat ->
                                    val isSelected = selectedCategory == cat
                                    Surface(
                                        color = if (isSelected) GoldPrimary else EmeraldVelvetSurface,
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) GoldLight else ChampagneGold.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.clickable { selectedCategory = cat }
                                    ) {
                                        Text(
                                            text = cat.replace("_", " "),
                                            color = if (isSelected) EmeraldObsidianBg else TextPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = EmeraldCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EmeraldAccent),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clickable { showProvablyFairModal = true }
                                    .testTag("lobby_provably_fair_btn")
                            ) {
                                Text(
                                    text = "🛡️ Fair Proof",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Luxury Original Banner Table Cards List (with 4K UHD Badges)
                    items(filteredTables) { table ->
                    val isTableEnabled = adminConfig.isLiveCasinoEnabled && (table.id !in adminConfig.disabledCasinoTables)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E131E)),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isTableEnabled) {
                                Brush.horizontalGradient(
                                    listOf(GoldPrimary.copy(alpha = 0.85f), Color(0xFFFFE57F).copy(alpha = 0.6f), table.gradient[1])
                                )
                            } else {
                                Brush.horizontalGradient(listOf(NeonRed, DarkBorder))
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("casino_table_${table.id}")
                            .clickable {
                                if (!isTableEnabled) {
                                    Toast.makeText(context, "🔒 ${table.name} is temporarily turned OFF by Admin!", Toast.LENGTH_SHORT).show()
                                } else {
                                    activeBetType = defaultBetForTable(table.category)
                                    totalBetPlaced = 0.0
                                    liveGameStage = "BETS_OPEN"
                                    activeTable = table
                                }
                            }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Compact 16:9 Luxury Studio Banner
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = table.bannerRes),
                                    contentDescription = table.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Luxury Obsidian Vignette Gradient Scrim
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.45f),
                                                    Color.Transparent,
                                                    Color(0xFF0E131E).copy(alpha = 0.96f)
                                                )
                                            )
                                        )
                                )

                                // Top Row: LIVE HD Tag & High-Multiplier Gold Badge
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(NeonRed)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "LIVE 4K UHD",
                                                color = Color.White,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    }

                                    Surface(
                                        color = GoldPrimary,
                                        shape = RoundedCornerShape(8.dp),
                                        shadowElevation = 4.dp
                                    ) {
                                        Text(
                                            text = table.badge,
                                            color = DarkBackground,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Bottom Overlay on Banner: Game Title & Provider
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = table.name.uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 17.sp,
                                        letterSpacing = 0.6.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${table.provider} • Dealer: ${table.dealerName}",
                                        color = GoldLight,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Luxury Emerald-Gold Info & Action Footer
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EmeraldVelvetSurface)
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Min ₹${table.minBet.toInt()} • Max ₹${table.maxBet.toInt()}",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.People,
                                            contentDescription = null,
                                            tint = NeonGreen,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${table.livePlayers} VIP Players",
                                            color = NeonGreen,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isTableEnabled) {
                                                Brush.horizontalGradient(listOf(GoldPrimary, Color(0xFFFFE082)))
                                            } else {
                                                Brush.horizontalGradient(listOf(NeonRed, NeonRedDark))
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isTableEnabled) "4K VIP STUDIO" else "OFF BY ADMIN 🔒",
                                            color = if (isTableEnabled) DarkBackground else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                        if (isTableEnabled) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = DarkBackground,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    } // End items(filteredTables)
                } // End if lobbyViewMode == 0

                item {
                    InGameBetHistorySection(
                        screen = AppScreen.LIVE_CASINO,
                        repository = repository
                    )
                }
            }
        }
    }

    if (showProvablyFairModal) {
        ProvablyFairModal(
            repository = repository,
            onDismiss = { showProvablyFairModal = false }
        )
    }

    // Result Popup Dialog
    if (showResultDialog && activeTable != null) {
        GameResultPopupDialog(
            gameTitle = activeTable!!.name,
            betAmount = lastRoundBet,
            wonAmount = wonAmount,
            detailText = "Bet: $lastBetLabel",
            onDismiss = { showResultDialog = false }
        )
    }
}

@Composable
fun CasinoBetButton(
    title: String,
    multiplier: String,
    color: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        color = if (isSelected) color else color.copy(alpha = 0.25f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else color),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable {
                CasinoHaptics.cardFlip(context, hapticsEnabled = true)
                onClick()
            }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text(multiplier, color = if (isSelected) GoldLight else Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
