package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

private enum class DragonGemSymbol(
    val icon: String,
    val label: String,
    val basePayout: Double,
    val bgTop: Color,
    val bgBottom: Color,
    val borderTint: Color
) {
    GOLDEN_DRAGON("🐉", "Dragon", 5.0, Color(0xFF5D2E05), Color(0xFF9C4E09), Color(0xFFFFD700)),
    RUBY_GEM("♦️", "Ruby", 2.5, Color(0xFF4D0916), Color(0xFF9A1228), Color(0xFFFF5252)),
    SAPPHIRE_GEM("🔷", "Sapphire", 2.0, Color(0xFF0A2454), Color(0xFF164C9E), Color(0xFF40C4FF)),
    EMERALD_ORB("💚", "Jade", 1.5, Color(0xFF073E23), Color(0xFF0D7A47), Color(0xFF00E676)),
    ROYAL_CROWN("👑", "Crown", 3.5, Color(0xFF3E1C5A), Color(0xFF6B2D99), Color(0xFFE040FB))
}

@Composable
fun DragonGemsClashScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val scope = rememberCoroutineScope()

    var baseBet by remember { mutableDoubleStateOf(10.0) }
    var extraBetEnabled by remember { mutableStateOf(false) }
    var turboEnabled by remember { mutableStateOf(false) }
    var autoSpinEnabled by remember { mutableStateOf(false) }
    var isSpinning by remember { mutableStateOf(false) }

    val totalBet = if (extraBetEnabled) baseBet * 1.5 else baseBet

    // 3 rows x 3 symbol columns + 3 rows of 4th Multiplier column
    var grid by remember {
        mutableStateOf(
            listOf(
                listOf(DragonGemSymbol.GOLDEN_DRAGON, DragonGemSymbol.RUBY_GEM, DragonGemSymbol.SAPPHIRE_GEM),
                listOf(DragonGemSymbol.GOLDEN_DRAGON, DragonGemSymbol.RUBY_GEM, DragonGemSymbol.SAPPHIRE_GEM),
                listOf(DragonGemSymbol.GOLDEN_DRAGON, DragonGemSymbol.RUBY_GEM, DragonGemSymbol.SAPPHIRE_GEM)
            )
        )
    }
    var multReel by remember { mutableStateOf(listOf(2, 15, 3)) }
    var lastWin by remember { mutableDoubleStateOf(0.0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsWin by remember { mutableStateOf(true) }

    val betSteps = listOf(10.0, 20.0, 50.0, 100.0, 200.0, 500.0, 1000.0)

    fun spinReels() {
        if (isSpinning) return
        if (walletBalance < totalBet) {
            autoSpinEnabled = false
            statusIsWin = false
            statusBanner = "Insufficient balance! Deposit funds to spin."
            return
        }
        if (!repository.deductBetAmount(totalBet, "DragonGems Clash ₹${String.format(Locale.US, "%.0f", totalBet)}")) {
            return
        }
        isSpinning = true
        statusBanner = null

        scope.launch {
            val spinTicks = if (turboEnabled) 6 else 12
            val tickMs = if (turboEnabled) 55L else 80L
            val allSyms = DragonGemSymbol.entries
            val multChoices = if (extraBetEnabled) listOf(2, 3, 5, 10, 15) else listOf(1, 2, 3, 5, 10)

            repeat(spinTicks) {
                grid = List(3) { List(3) { allSyms[Random.nextInt(allSyms.size)] } }
                multReel = List(3) { multChoices[Random.nextInt(multChoices.size)] }
                delay(tickMs)
            }

            val winRoll = when (adminConfig.dragonGemsOutcomeMode) {
                "PLAYER_WIN" -> true
                "HOUSE_WIN" -> false
                else -> Random.nextDouble() < 0.42
            }
            val finalGrid: List<List<DragonGemSymbol>>
            val finalMults = List(3) { multChoices[Random.nextInt(multChoices.size)] }

            if (winRoll) {
                val winSym = allSyms[Random.nextInt(allSyms.size)]
                finalGrid = listOf(
                    listOf(allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)]),
                    listOf(winSym, winSym, winSym), // Center winning payline
                    listOf(allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)])
                )
            } else {
                val a = allSyms[Random.nextInt(allSyms.size)]
                var b = allSyms[Random.nextInt(allSyms.size)]
                if (b == a) b = allSyms[(a.ordinal + 1) % allSyms.size]
                finalGrid = listOf(
                    listOf(allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)]),
                    listOf(a, b, allSyms[Random.nextInt(allSyms.size)]),
                    listOf(allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)], allSyms[Random.nextInt(allSyms.size)])
                )
            }

            grid = finalGrid
            multReel = finalMults

            val centerRow = finalGrid[1]
            val activeMult = finalMults[1]
            if (centerRow[0] == centerRow[1] && centerRow[1] == centerRow[2]) {
                val payout = baseBet * centerRow[0].basePayout * (activeMult.coerceAtLeast(1) * 0.4).coerceAtLeast(1.0)
                val roundedWin = kotlin.math.round(payout * 100.0) / 100.0
                lastWin = roundedWin
                repository.recordWin(roundedWin, "DragonGems Clash ${centerRow[0].label} x${activeMult} Win")
                statusIsWin = true
                statusBanner = "🐉 CLASH JACKPOT! ${centerRow[0].icon} ${centerRow[0].label} × ${activeMult}x = ₹${String.format(Locale.US, "%.2f", roundedWin)}"
            } else {
                lastWin = 0.0
                repository.recordLoss(totalBet, "DragonGems Clash Spin")
                statusIsWin = false
                statusBanner = "Next spin ready • Try EXTRA BET for higher multipliers!"
            }
            isSpinning = false
        }
    }

    LaunchedEffect(autoSpinEnabled, isSpinning) {
        if (autoSpinEnabled && !isSpinning) {
            delay(650L)
            if (autoSpinEnabled && !isSpinning) {
                spinReels()
            }
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "DRAGONGEMS CLASH",
                badge = "JILI SLOTS",
                subtitle = "Golden Temple 4th-Reel Multiplier • Up to 15x",
                accentColor = GoldPrimary,
                walletBalance = walletBalance,
                backTestTag = "dragongems_back_btn",
                onBack = {
                    autoSpinEnabled = false
                    onBack()
                },
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A101D)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Golden Temple Header Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1105)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, LuxuryBrushes.goldBezelHorizontal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF3E1D07), Color(0xFF1E0F05))
                            )
                        )
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🐉 DragonGems Clash",
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp
                    )
                    Text(
                        text = "Match 3 symbols on Center Payline × WIN MULTIPLIER Reel!",
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 4-Column Slot Board + WIN MULTIPLIER Reel
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF281205)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(3f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF451908))
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "DRAGON TEMPLE REELS",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.08f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF7B1611))
                                .border(1.dp, GoldPrimary, RoundedCornerShape(8.dp))
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "WIN MULT",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    for (rowIdx in 0..2) {
                        val isCenterLine = rowIdx == 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .let { m ->
                                    if (isCenterLine) {
                                        m.border(1.5.dp, NeonGreen.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                            .padding(3.dp)
                                    } else m
                                },
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (colIdx in 0..2) {
                                val sym = grid[rowIdx][colIdx]
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(70.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.verticalGradient(listOf(sym.bgTop, sym.bgBottom)))
                                        .border(1.2.dp, sym.borderTint.copy(alpha = 0.85f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(sym.icon, fontSize = 28.sp)
                                        Text(
                                            text = sym.label,
                                            color = GoldCream,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // 4th Multiplier Column
                            val multVal = multReel[rowIdx]
                            val multBg = when {
                                multVal >= 15 -> Color(0xFFB71C1C)
                                multVal >= 10 -> Color(0xFFE65100)
                                multVal >= 3 -> Color(0xFF0277BD)
                                else -> Color(0xFF1B5E20)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.08f)
                                    .height(70.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(multBg)
                                    .border(1.5.dp, GoldPrimary, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .border(1.5.dp, GoldLight, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${multVal}x",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                GameResultAlertBanner(
                    message = statusBanner!!,
                    isWin = statusIsWin
                )
            }

            // EXTRA BET Toggle Pill
            Surface(
                color = if (extraBetEnabled) Color(0xFF5A1678) else DarkSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (extraBetEnabled) Color(0xFFE040FB) else GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isSpinning) { extraBetEnabled = !extraBetEnabled }
                    .testTag("dragongems_extra_bet_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "EXTRA BET (+50% Bet)",
                            color = GoldCream,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Unlocks up to 15x high-multiplier orbs on 4th reel!",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = extraBetEnabled,
                        onCheckedChange = { if (!isSpinning) extraBetEnabled = it }
                    )
                }
            }

            // Balance / Win / Total Bet Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DragonHudBox("BALANCE", "₹${String.format(Locale.US, "%.2f", walletBalance)}", GoldCream, Modifier.weight(1f))
                DragonHudBox("WIN", "₹${String.format(Locale.US, "%.2f", lastWin)}", NeonGreen, Modifier.weight(1f))
                DragonHudBox("TOTAL BET", "₹${String.format(Locale.US, "%.2f", totalBet)}", GoldLight, Modifier.weight(1f))
            }

            // Spin Controls Bar: Turbo | - | SPIN | + | Auto
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (turboEnabled) GoldPrimary.copy(alpha = 0.25f) else DarkSurface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (turboEnabled) GoldPrimary else DarkBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { turboEnabled = !turboEnabled }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Turbo Mode",
                            tint = if (turboEnabled) GoldPrimary else TextSecondary
                        )
                    }
                }

                Surface(
                    color = Color(0xFF0D47A1),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0xFF40C4FF)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isSpinning) {
                            val idx = betSteps.indexOf(baseBet)
                            if (idx > 0) baseBet = betSteps[idx - 1]
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                }

                Surface(
                    color = Color(0xFFD50000),
                    shape = CircleShape,
                    border = BorderStroke(3.dp, GoldPrimary),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isSpinning) { spinReels() }
                        .testTag("dragongems_spin_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSpinning) {
                            CircularProgressIndicator(color = GoldLight, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Spin Reels",
                                tint = GoldCream,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = Color(0xFF0D47A1),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0xFF40C4FF)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isSpinning) {
                            val idx = betSteps.indexOf(baseBet)
                            if (idx in 0 until betSteps.lastIndex) baseBet = betSteps[idx + 1]
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                }

                Surface(
                    color = if (autoSpinEnabled) NeonGreen.copy(alpha = 0.25f) else DarkSurface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (autoSpinEnabled) NeonGreen else DarkBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { autoSpinEnabled = !autoSpinEnabled }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Auto Spin",
                            tint = if (autoSpinEnabled) NeonGreen else TextSecondary
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.DRAGONGEMS_CLASH,
                repository = repository
            )
        }
    }
}

@Composable
private fun DragonHudBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
