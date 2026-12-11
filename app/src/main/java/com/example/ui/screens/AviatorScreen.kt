package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.AviatorHistoryItem
import com.example.model.AviatorProvider
import com.example.model.AviatorState
import com.example.model.LiveBet
import com.example.model.ProviderPublicState
import com.example.toAppScreen
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.ProvablyFairModal
import com.example.ui.theme.*
import com.example.util.ProvablyFairEngine
import com.example.util.ProvablyFairVerificationResult
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun AviatorScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    provider: AviatorProvider? = null,
    onSelectProviderPage: ((AviatorProvider) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val adminConfig by repository.adminConfig.collectAsState()
    val activeProvider = provider ?: adminConfig.selectedAviatorProvider

    val providerStatesMap by repository.providerPublicStates.collectAsState()
    val pubState = providerStatesMap[activeProvider] ?: ProviderPublicState(provider = activeProvider)
    val state = pubState.state
    val countdown = pubState.countdown

    // Dual Bet States (Bet 1 and Bet 2) scoped strictly to this company
    val myBet1 = pubState.activeBet1
    val wonAmount1 = pubState.wonAmount1
    val cashoutMult1 = pubState.cashoutMult1
    val queuedBet1 = pubState.queuedBet1
    val autoCashout1 = pubState.autoCashout1

    val myBet2 = pubState.activeBet2
    val wonAmount2 = pubState.wonAmount2
    val cashoutMult2 = pubState.cashoutMult2
    val queuedBet2 = pubState.queuedBet2
    val autoCashout2 = pubState.autoCashout2

    val providerHistories by repository.providerCrashHistories.collectAsState()
    val crashHistory = providerHistories[activeProvider].orEmpty()
    val simulatedBets = pubState.simulatedBets
    val liveAviatorBets by repository.liveAviatorBets.collectAsState()
    val onlinePlayers = pubState.onlinePlayers
    val currentUser by repository.currentUser.collectAsState()
    val multiplierFlow = remember(activeProvider) { repository.aviatorMultiplierFlowFor(activeProvider) }

    val providerThemeColor = Color(activeProvider.themeColorHex)
    val providerAccentColor = Color(activeProvider.accentColorHex)

    // User-selected bet inputs for Option 1 and Option 2
    var betAmount1 by remember(activeProvider) { mutableStateOf(50.0) }
    var betAmount2 by remember(activeProvider) { mutableStateOf(100.0) }
    var snackbarMessage by remember(activeProvider) { mutableStateOf<String?>(null) }
    var betsTab by remember { mutableStateOf(0) }
    var selectedHistoryItem by remember { mutableStateOf<AviatorHistoryItem?>(null) }
    var showProvablyFairModal by remember { mutableStateOf(false) }

    LaunchedEffect(activeProvider) {
        selectedHistoryItem = null
        if (provider != null && adminConfig.selectedAviatorProvider != provider) {
            repository.setAviatorProvider(provider)
        }
    }

    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val electricBlue = Color(0xFF2979FF)

    DisposableEffect(Unit) {
        repository.setPlayerOnAviatorScreen(true)
        onDispose {
            repository.setPlayerOnAviatorScreen(false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Screen Top Bar
        Surface(color = DarkSurface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    val activeLogo = when (activeProvider) {
                        AviatorProvider.SPRIBE -> GameLogoType.SPRIBE_AVIATOR
                        AviatorProvider.TURBO_JETX -> GameLogoType.TURBO_JETX
                        AviatorProvider.PRAGMATIC_SPACEMAN -> GameLogoType.PRAGMATIC_SPACEMAN
                        AviatorProvider.SMARTSOFT_BALLOON -> GameLogoType.SMARTSOFT_BALLOON
                        AviatorProvider.BET_CRASH -> GameLogoType.SPRIBE_AVIATOR
                        AviatorProvider.EAGLE_CRASH -> GameLogoType.EAGLE_AVIATOR
                    }
                    GameLogoBadge(type = activeLogo, size = 30.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeProvider.brandName.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = providerThemeColor,
                                letterSpacing = 0.5.sp,
                                fontSize = 14.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "${currentUser?.name ?: "Player"} • ID: ${currentUser?.id ?: "SG-LIVE"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = GoldCream,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                // Provably Fair SHA-256 Button
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clickable { showProvablyFairModal = true }
                        .testTag("aviator_provably_fair_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Verify Provably Fair SHA-256",
                            tint = EmeraldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "FAIR",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                }

                // Balance / Live MRP Chip
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.5f)))),
                    modifier = Modifier
                        .clickable { onNavigateToWallet() }
                        .testTag("aviator_live_mrp_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "MRP ₹${String.format(Locale.US, "%.2f", walletBalance)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Black,
                                color = TextGold
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "+",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }

        // Live Provider Switcher Strip
        Surface(color = Color(0xFF0F141F), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state == AviatorState.FLYING) NeonGreen else GoldPrimary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIVE CRASH ENGINE",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AviatorProvider.entries) { itemProvider ->
                        val isSelected = itemProvider == activeProvider
                        val pColor = Color(itemProvider.themeColorHex)
                        Surface(
                            color = if (isSelected) pColor.copy(alpha = 0.25f) else DarkSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) pColor else DarkBorder.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .testTag("provider_page_chip_${itemProvider.id}")
                                .clickable {
                                    if (onSelectProviderPage != null) {
                                        onSelectProviderPage(itemProvider)
                                    } else {
                                        repository.setAviatorProvider(itemProvider)
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                val logoType = when (itemProvider) {
                                    AviatorProvider.SPRIBE -> GameLogoType.SPRIBE_AVIATOR
                                    AviatorProvider.TURBO_JETX -> GameLogoType.TURBO_JETX
                                    AviatorProvider.PRAGMATIC_SPACEMAN -> GameLogoType.PRAGMATIC_SPACEMAN
                                    AviatorProvider.SMARTSOFT_BALLOON -> GameLogoType.SMARTSOFT_BALLOON
                                    AviatorProvider.BET_CRASH -> GameLogoType.SPRIBE_AVIATOR
                                    AviatorProvider.EAGLE_CRASH -> GameLogoType.EAGLE_AVIATOR
                                }
                                GameLogoBadge(type = logoType, size = 14.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = itemProvider.brandName,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                    color = if (isSelected) pColor else TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Company-Specific Multiplier Result History Bar (हमेशा ऊपर दिखने वाले पिछले परिणाम)
        val topResults = crashHistory.take(20)
        Surface(
            color = Color(0xFF090D15),
            border = BorderStroke(0.8.dp, providerThemeColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = providerThemeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, providerThemeColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(providerThemeColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = providerHistoryLabel(activeProvider),
                            color = providerThemeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (topResults.isEmpty()) {
                    Text("पिछला राउंड लोड हो रहा है...", color = TextSecondary, fontSize = 11.sp)
                } else {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(
                            items = topResults,
                            key = { item -> "${activeProvider.id}_${item.multiplier}_${System.identityHashCode(item)}" }
                        ) { item ->
                            HistoryPill(
                                item = item,
                                onClick = { selectedHistoryItem = item }
                            )
                        }
                    }
                }
            }
        }

        // Main Scrollable Body (LazyColumn keeps scrolling & flight rendering silky-smooth 60fps)
        val totalRoundPool = remember(simulatedBets, myBet1, myBet2) {
            simulatedBets.sumOf { it.betAmount } + (myBet1 ?: 0.0) + (myBet2 ?: 0.0)
        }
        val totalRoundWin = remember(simulatedBets, wonAmount1, wonAmount2) {
            simulatedBets.filter { it.cashedOut }.sumOf { it.betAmount * (it.cashOutMultiplier ?: 1.0) } +
                (wonAmount1 ?: 0.0) + (wonAmount2 ?: 0.0)
        }
        val latestCashout = remember(simulatedBets) {
            simulatedBets.lastOrNull { it.cashedOut }
        }
        val topWinnerEntries = remember(simulatedBets, liveAviatorBets, wonAmount1, wonAmount2, cashoutMult1, cashoutMult2, myBet1, myBet2) {
            data class TopWinItem(val name: String, val bet: Double, val mult: Double, val win: Double, val isMe: Boolean = false)
            val list = mutableListOf<TopWinItem>()
            if (wonAmount1 != null && wonAmount1 > 0.0) {
                val m = cashoutMult1 ?: 1.0
                list.add(TopWinItem(currentUser?.name ?: "You (Bet 1)", myBet1 ?: (wonAmount1 / m.coerceAtLeast(1.0)), m, wonAmount1, isMe = true))
            }
            if (wonAmount2 != null && wonAmount2 > 0.0) {
                val m = cashoutMult2 ?: 1.0
                list.add(TopWinItem(currentUser?.name ?: "You (Bet 2)", myBet2 ?: (wonAmount2 / m.coerceAtLeast(1.0)), m, wonAmount2, isMe = true))
            }
            liveAviatorBets
                .filter { it.isRealPlayer && (it.status == "CASHED_OUT" || it.status == "WON") && it.winAmount > 0.0 }
                .forEach { rb ->
                    list.add(TopWinItem(rb.userName.substringBefore(" (Bet"), rb.amount, rb.cashedOutMultiplier ?: 1.0, rb.winAmount))
                }
            simulatedBets
                .filter { it.cashedOut }
                .forEach { sb ->
                    val m = sb.cashOutMultiplier ?: 1.0
                    list.add(TopWinItem(sb.username, sb.betAmount, m, sb.betAmount * m))
                }
            if (list.isEmpty()) {
                simulatedBets
                    .sortedByDescending { it.betAmount }
                    .take(12)
                    .map { sb -> TopWinItem(sb.username, sb.betAmount, sb.cashOutMultiplier ?: 0.0, 0.0) }
            } else {
                list.sortedByDescending { it.win }.take(15)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "fair_commit_strip_${activeProvider.id}") {
                Surface(
                    color = Color(0xFF0C1A18),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showProvablyFairModal = true }
                        .testTag("aviator_commit_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "SHA-256 Round Hash",
                                tint = EmeraldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SHA-256 #${pubState.nonce}: ${pubState.serverSeedHash.take(14)}...",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "Verify Proof ↗",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            item(key = "flight_viewport_${activeProvider.id}") {
                AviatorFlightViewport(
                    state = state,
                    countdown = countdown,
                    activeProvider = activeProvider,
                    providerThemeColor = providerThemeColor,
                    providerAccentColor = providerAccentColor,
                    electricBlue = electricBlue,
                    multiplierFlow = multiplierFlow
                )
            }

            // Won celebration banners if player successfully cashed out
            if (wonAmount1 != null || wonAmount2 != null) {
                item(key = "won_banner") {
                    Surface(
                        color = Color(0xFF1B5E20),
                        shape = RoundedCornerShape(12.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("🎉 CASHOUT SUCCESSFUL!", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                val details = listOfNotNull(
                                    wonAmount1?.let { "Bet 1: +₹${String.format("%.2f", it)}" },
                                    wonAmount2?.let { "Bet 2: +₹${String.format("%.2f", it)}" }
                                ).joinToString(" | ")
                                Text(details, color = TextPrimary, fontSize = 11.sp)
                            }
                            val totalWin = (wonAmount1 ?: 0.0) + (wonAmount2 ?: 0.0)
                            Text(
                                text = "+₹${String.format("%.2f", totalWin)}",
                                color = TextGold,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // DUAL BETTING OPTIONS (BET 1 & BET 2) WITH "ALL" CHIP
            // =========================================================================
            item(key = "bet_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "⚡ DUAL BETTING CONTROLS (दो दांव विकल्प)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            color = GoldLight,
                            letterSpacing = 0.5.sp
                        )
                    )

                    // Panel 1: BET OPTION 1
                    AviatorBetOptionCard(
                        panelTitle = "${activeProvider.brandName.uppercase()} • BET 1",
                        panelIndex = 1,
                        currentBetAmount = betAmount1,
                        onAmountChange = { betAmount1 = it },
                        activeBet = myBet1,
                        wonAmount = wonAmount1,
                        cashoutMult = cashoutMult1,
                        queuedBet = queuedBet1,
                        autoCashoutTarget = autoCashout1,
                        onAutoCashoutChange = { repository.setAviatorAutoCashout(1, it, activeProvider) },
                        state = state,
                        multiplierFlow = multiplierFlow,
                        walletBalance = walletBalance,
                        accentColor = providerThemeColor,
                        onPlaceBet = { amt ->
                            val success = repository.placeAviatorBet(amt, panelIndex = 1, targetProvider = activeProvider)
                            snackbarMessage = if (!success) {
                                "Insufficient balance! Please deposit to play."
                            } else {
                                null
                            }
                        },
                        onQueueBet = { amt ->
                            val ok = repository.queueNextRoundAviatorBet(amt, panelIndex = 1, targetProvider = activeProvider)
                            snackbarMessage = if (ok) {
                                "⏳ Bet 1 (₹${amt.toInt()}) queued for next ${activeProvider.brandName} round!"
                            } else {
                                "Insufficient balance! Please deposit to play."
                            }
                        },
                        onCancelBet = {
                            if (repository.cancelAviatorBet(panelIndex = 1, targetProvider = activeProvider)) {
                                snackbarMessage = "Bet 1 cancelled & refunded."
                            }
                        },
                        onCancelQueuedBet = {
                            repository.cancelQueuedAviatorBet(panelIndex = 1, targetProvider = activeProvider)
                            snackbarMessage = "Queued Bet 1 cancelled."
                        },
                        onCashOut = {
                            val win = repository.cashOutAviator(panelIndex = 1, targetProvider = activeProvider)
                            snackbarMessage = if (win != null) {
                                "Bet 1 Cashed out ₹${String.format(java.util.Locale.US, "%.2f", win)} successfully!"
                            } else {
                                "💥 ${providerCrashedBannerText(activeProvider)} Before cashout!"
                            }
                        }
                    )

                    // Panel 2: BET OPTION 2
                    AviatorBetOptionCard(
                        panelTitle = "${activeProvider.brandName.uppercase()} • BET 2",
                        panelIndex = 2,
                        currentBetAmount = betAmount2,
                        onAmountChange = { betAmount2 = it },
                        activeBet = myBet2,
                        wonAmount = wonAmount2,
                        cashoutMult = cashoutMult2,
                        queuedBet = queuedBet2,
                        autoCashoutTarget = autoCashout2,
                        onAutoCashoutChange = { repository.setAviatorAutoCashout(2, it, activeProvider) },
                        state = state,
                        multiplierFlow = multiplierFlow,
                        walletBalance = walletBalance,
                        accentColor = providerAccentColor,
                        onPlaceBet = { amt ->
                            val success = repository.placeAviatorBet(amt, panelIndex = 2, targetProvider = activeProvider)
                            snackbarMessage = if (!success) {
                                "Insufficient balance! Please deposit to play."
                            } else {
                                null
                            }
                        },
                        onQueueBet = { amt ->
                            val ok = repository.queueNextRoundAviatorBet(amt, panelIndex = 2, targetProvider = activeProvider)
                            snackbarMessage = if (ok) {
                                "⏳ Bet 2 (₹${amt.toInt()}) queued for next ${activeProvider.brandName} round!"
                            } else {
                                "Insufficient balance! Please deposit to play."
                            }
                        },
                        onCancelBet = {
                            if (repository.cancelAviatorBet(panelIndex = 2, targetProvider = activeProvider)) {
                                snackbarMessage = "Bet 2 cancelled & refunded."
                            }
                        },
                        onCancelQueuedBet = {
                            repository.cancelQueuedAviatorBet(panelIndex = 2, targetProvider = activeProvider)
                            snackbarMessage = "Queued Bet 2 cancelled."
                        },
                        onCashOut = {
                            val win = repository.cashOutAviator(panelIndex = 2, targetProvider = activeProvider)
                            snackbarMessage = if (win != null) {
                                "Bet 2 Cashed out ₹${String.format(java.util.Locale.US, "%.2f", win)} successfully!"
                            } else {
                                "💥 ${providerCrashedBannerText(activeProvider)} Before cashout!"
                            }
                        }
                    )

                    if (snackbarMessage != null) {
                        val isCrashMsg = snackbarMessage?.startsWith("💥") == true
                        Surface(
                            color = if (isCrashMsg) Color(0xFF2B0E12) else DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isCrashMsg) NeonRed else GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = snackbarMessage ?: "",
                                color = if (isCrashMsg) NeonRed else TextGold,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isCrashMsg) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Live Lobby Bets Card Header & Active Bets
            item(key = "lobby_bets") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.3f)))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$onlinePlayers LIVE PLAYERS",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.4f), DarkBorder)))
                            ) {
                                Text(
                                    text = "Pool: ₹${totalRoundPool.toInt()}",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (latestCashout != null && state == AviatorState.FLYING) {
                            val winVal = latestCashout.betAmount * (latestCashout.cashOutMultiplier ?: 1.0)
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = NeonGreenDark.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(8.dp),
                                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.5f), Color.Transparent))),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⚡", fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${latestCashout.username} cashed out ₹${String.format("%.0f", winVal)} at ${String.format("%.2f", latestCashout.cashOutMultiplier)}x!",
                                        color = NeonGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 3-Segment Tab Bar: Players | Rounds | Top (matching screenshot)
                        val myBetsCount = (if (myBet1 != null || queuedBet1 != null) 1 else 0) + (if (myBet2 != null || queuedBet2 != null) 1 else 0)
                        val tabTitles = listOf("Players", "Rounds", "Top")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DarkBackground)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tabTitles.forEachIndexed { idx, title ->
                                val isTabSelected = betsTab == idx
                                val tabTag = when (idx) {
                                    0 -> "aviator_tab_players"
                                    1 -> "aviator_tab_rounds"
                                    else -> "aviator_tab_top"
                                }
                                Surface(
                                    color = if (isTabSelected) providerThemeColor.copy(alpha = 0.25f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (isTabSelected) BorderStroke(1.dp, providerThemeColor.copy(alpha = 0.7f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { betsTab = idx }
                                        .testTag(tabTag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            color = if (isTabSelected) providerThemeColor else TextSecondary,
                                            fontWeight = if (isTabSelected) FontWeight.Black else FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Summary Strip: Total Bets & Players | Total Win (just like screenshot)
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${simulatedBets.size + myBetsCount} Bets",
                                        color = GoldCream,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "$onlinePlayers Players • Pool ₹${totalRoundPool.toInt()}",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", totalRoundWin)}",
                                        color = if (totalRoundWin > 0.0) NeonGreen else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Total win",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        when (betsTab) {
                            // TAB 0: PLAYERS (Live Bets, Multiplier X & Win)
                            0 -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Player", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.3f))
                                    Text("Bet", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                    Text("X", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                    Text("Win", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                }

                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                                Spacer(modifier = Modifier.height(4.dp))

                                if (myBet1 != null || wonAmount1 != null) {
                                    val displayStake1 = myBet1 ?: (if (cashoutMult1 != null && wonAmount1 != null && cashoutMult1!! > 0.0) wonAmount1!! / cashoutMult1!! else betAmount1)
                                    ActiveUserBetRow(
                                        label = "You (Bet 1)",
                                        betAmount = displayStake1,
                                        wonAmount = wonAmount1,
                                        cashoutMult = cashoutMult1,
                                        state = state,
                                        multiplierFlow = multiplierFlow,
                                        tagColor = providerThemeColor
                                    )
                                } else if (queuedBet1 != null) {
                                    ActiveUserBetRow(
                                        label = "You (Bet 1 • Next)",
                                        betAmount = queuedBet1!!,
                                        wonAmount = null,
                                        cashoutMult = null,
                                        state = state,
                                        multiplierFlow = multiplierFlow,
                                        tagColor = Color(0xFF40C4FF),
                                        isQueued = true
                                    )
                                }

                                if (myBet2 != null || wonAmount2 != null) {
                                    val displayStake2 = myBet2 ?: (if (cashoutMult2 != null && wonAmount2 != null && cashoutMult2!! > 0.0) wonAmount2!! / cashoutMult2!! else betAmount2)
                                    ActiveUserBetRow(
                                        label = "You (Bet 2)",
                                        betAmount = displayStake2,
                                        wonAmount = wonAmount2,
                                        cashoutMult = cashoutMult2,
                                        state = state,
                                        multiplierFlow = multiplierFlow,
                                        tagColor = providerAccentColor
                                    )
                                } else if (queuedBet2 != null) {
                                    ActiveUserBetRow(
                                        label = "You (Bet 2 • Next)",
                                        betAmount = queuedBet2!!,
                                        wonAmount = null,
                                        cashoutMult = null,
                                        state = state,
                                        multiplierFlow = multiplierFlow,
                                        tagColor = Color(0xFF40C4FF),
                                        isQueued = true
                                    )
                                }

                                simulatedBets.forEach { bet ->
                                    key(bet.username) {
                                        LiveBetRow(bet = bet, state = state)
                                    }
                                }
                            }

                            // TAB 1: ROUNDS (Recent Crash Rounds & Provably Fair Details)
                            1 -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Round", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f))
                                    Text("Crash X", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.0f), textAlign = TextAlign.Center)
                                    Text("Status", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                }
                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                if (crashHistory.isEmpty()) {
                                    Text(
                                        text = "Rounds history loading...",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                } else {
                                    crashHistory.take(15).forEachIndexed { rIdx, roundItem ->
                                        val isMega = roundItem.multiplier >= 10.0
                                        val isHigh = roundItem.multiplier >= 2.0
                                        val badgeColor = when {
                                            isMega -> RoyalViolet
                                            isHigh -> NeonGreen
                                            else -> NeonRed
                                        }
                                        val badgeLabel = when {
                                            isMega -> "MEGA 10x+"
                                            isHigh -> "HIGH 2x+"
                                            else -> "LOW <2x"
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedHistoryItem = roundItem }
                                                .padding(horizontal = 4.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (roundItem.nonce > 0L) "Round #${roundItem.nonce}" else "Round #${crashHistory.size - rIdx}",
                                                color = GoldCream,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                modifier = Modifier.weight(1.1f)
                                            )
                                            Box(modifier = Modifier.weight(1.0f), contentAlignment = Alignment.Center) {
                                                HistoryPill(item = roundItem, onClick = { selectedHistoryItem = roundItem })
                                            }
                                            Text(
                                                text = "$badgeLabel ↗",
                                                color = badgeColor,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 10.sp,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1.1f)
                                            )
                                        }
                                        HorizontalDivider(color = DarkBorder.copy(alpha = 0.25f), thickness = 0.5.dp)
                                    }
                                }
                            }

                            // TAB 2: TOP (Highest Payouts & Multipliers Leaderboard)
                            else -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("# Player", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.4f))
                                    Text("Bet", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                    Text("X", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                    Text("Top Win", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                }
                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                if (topWinnerEntries.isEmpty()) {
                                    Text(
                                        text = "Top winners will appear as players cash out!",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                } else {
                                    topWinnerEntries.forEachIndexed { rankIdx, entry ->
                                        val rankColor = when (rankIdx) {
                                            0 -> GoldPrimary
                                            1 -> Color(0xFFE2E8F0)
                                            2 -> Color(0xFFCD7F32)
                                            else -> TextSecondary
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (entry.isMe) providerThemeColor.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 4.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(modifier = Modifier.weight(1.4f), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "#${rankIdx + 1}",
                                                    color = rankColor,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 10.sp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = entry.name,
                                                    color = if (entry.isMe) GoldLight else TextPrimary,
                                                    fontWeight = if (rankIdx < 3 || entry.isMe) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "₹${entry.bet.toInt()}",
                                                color = TextSecondary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.8f)
                                            )
                                            Text(
                                                text = if (entry.mult > 0.0) "${String.format(Locale.US, "%.2f", entry.mult)}x" else "--",
                                                color = if (entry.mult >= 2.0) NeonGreen else GoldLight,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.8f)
                                            )
                                            Text(
                                                text = if (entry.win > 0.0) "₹${String.format(Locale.US, "%.0f", entry.win)}" else "--",
                                                color = if (entry.win > 0.0) NeonGreen else TextMuted,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 11.sp,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1.1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // RECENT RESULTS SECTION
            // =========================================================================
            item(key = "recent_results") {
                val recent10 = crashHistory.take(10)
                val hotCount = recent10.count { it.multiplier >= 2.0 }
                val avgMult = if (recent10.isNotEmpty()) recent10.map { it.multiplier }.average() else 1.0

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0C101A)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E283D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "📊 RECENT RESULTS (LAST 10)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        color = GoldLight,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Default.Cloud,
                                    contentDescription = "Synced from DB",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            Surface(
                                color = if (hotCount >= 5) NeonGreen.copy(alpha = 0.15f) else GoldPrimary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "2x+ Rate: ${(hotCount * 10)}% • Avg: ${String.format("%.2f", avgMult)}x",
                                    color = if (hotCount >= 5) NeonGreen else TextGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (recent10.isEmpty()) {
                            Text(
                                text = "Loading provably fair crash history from DB...",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(recent10) { item ->
                                    HistoryPill(
                                        item = item,
                                        onClick = { selectedHistoryItem = item }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "💡 Tap any multiplier to view provably fair pattern analytics",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            item(key = "in_game_history_${activeProvider.id}") {
                InGameBetHistorySection(
                    screen = activeProvider.toAppScreen(),
                    repository = repository
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Cryptographic Proof Dialog when tapping any Recent Result
        if (selectedHistoryItem != null) {
            val item = selectedHistoryItem!!
            val verifiedRes = remember(item) {
                if (item.revealedServerSeed.isNotBlank() && item.serverSeedHash.isNotBlank()) {
                    ProvablyFairEngine.verifyAviatorCrash(
                        serverSeed = item.revealedServerSeed,
                        clientSeed = item.clientSeed.ifBlank { pubState.clientSeed },
                        nonce = item.nonce.coerceAtLeast(1L),
                        expectedServerHash = item.serverSeedHash,
                        providerId = item.providerId
                    )
                } else null
            }
            AlertDialog(
                onDismissRequest = { selectedHistoryItem = null },
                containerColor = DarkSurface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🛡️ Verified Crash: ", color = TextPrimary, fontSize = 16.sp)
                        Text(
                            "${String.format(Locale.US, "%.2f", item.multiplier)}x",
                            color = if (item.multiplier >= 10.0) RoyalViolet else if (item.isHot) GoldPrimary else electricBlue,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Engine: ${item.providerId.uppercase(Locale.US)} • Nonce #${item.nonce}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        if (item.serverSeedHash.isNotBlank()) {
                            Text(
                                "Pre-Committed Hash:\n${item.serverSeedHash}",
                                color = GoldLight,
                                fontSize = 10.sp
                            )
                        }
                        if (item.revealedServerSeed.isNotBlank()) {
                            Text(
                                "Revealed Server Seed:\n${item.revealedServerSeed}",
                                color = EmeraldAccent,
                                fontSize = 10.sp
                            )
                        }
                        if (verifiedRes != null) {
                            Surface(
                                color = if (verifiedRes.isServerHashValid) NeonGreen.copy(alpha = 0.14f) else NeonRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (verifiedRes.isServerHashValid) NeonGreen else NeonRed)
                            ) {
                                Text(
                                    text = if (verifiedRes.isServerHashValid)
                                        "✅ SHA-256 Match Confirmed • Recomputed Multiplier: ${String.format(Locale.US, "%.2f", verifiedRes.aviatorCrashMultiplier)}x"
                                    else
                                        "⚠️ Seed Hash Mismatch",
                                    color = if (verifiedRes.isServerHashValid) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        } else {
                            Text(
                                "This is an initial seeded lobby sample. Live settled rounds include full SHA-256 server seed reveal for independent verification.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            selectedHistoryItem = null
                            showProvablyFairModal = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                    ) {
                        Text("OPEN VERIFIER", color = DarkBackground, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedHistoryItem = null }) {
                        Text("Close", color = TextSecondary)
                    }
                }
            )
        }

        if (showProvablyFairModal) {
            ProvablyFairModal(
                repository = repository,
                onDismiss = { showProvablyFairModal = false },
                initialProviderId = activeProvider.id
            )
        }
    }
}

// =============================================================================
// ISOLATED 60FPS FLIGHT VIEWPORT (ONLY THIS RECOMPOSES DURING MULTIPLIER TICKS)
// =============================================================================
@Composable
fun AviatorFlightViewport(
    state: AviatorState,
    countdown: Int,
    activeProvider: AviatorProvider,
    providerThemeColor: Color,
    providerAccentColor: Color,
    electricBlue: Color,
    multiplierFlow: StateFlow<Double>
) {
    val multiplier by multiplierFlow.collectAsState()
    val isBluePhase = multiplier >= 1.50 && state == AviatorState.FLYING
    val isJackpotPhase = multiplier >= 10.0 && state == AviatorState.FLYING

    // Smooth asymptotic curve so plane climbs steadily from 1.00x up through 50x+ without freezing at 4.6x
    val targetProgress = remember(state, multiplier) {
        when (state) {
            AviatorState.WAITING_BETS -> 0.05f
            AviatorState.FLYING -> {
                val m = (multiplier - 1.0).coerceAtLeast(0.0).toFloat()
                val raw = 0.08f + 0.80f * (1f - 1f / (1f + m * 0.45f))
                raw.coerceIn(0.08f, 0.88f)
            }
            AviatorState.CRASHED -> 1.12f
        }
    }
    val smoothProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(
            durationMillis = if (state == AviatorState.CRASHED) 420 else 70,
            easing = LinearEasing
        ),
        label = "aviator_curve_progress"
    )
    val hoverPulse by rememberInfiniteTransition(label = "plane_hover").animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "plane_hover_offset"
    )
    val flightPath = remember { Path() }
    val fillPath = remember { Path() }

    val activeLineColor = when {
        state == AviatorState.CRASHED -> NeonRed
        isJackpotPhase -> Color(0xFFD500F9)
        isBluePhase -> electricBlue
        else -> providerThemeColor
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF06080E)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.6.dp,
            brush = Brush.verticalGradient(
                listOf(
                    if (state == AviatorState.CRASHED) NeonRed else providerThemeColor.copy(alpha = 0.85f),
                    activeLineColor.copy(alpha = 0.45f),
                    DarkBorder
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(254.dp)
            .testTag("aviator_arena_${activeProvider.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(providerArenaGradientColors(activeProvider)))
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val hoverY = if (state == AviatorState.FLYING) hoverPulse else 0f
                val tipFractionX = smoothProgress.coerceIn(0.05f, 1.12f)
                val tipFractionY = (0.90f - smoothProgress * 0.72f).coerceIn(-0.15f, 0.90f)

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer()
                ) {
                    val w = size.width
                    val h = size.height

                    // Company-specific themed backdrop (Radar / Mach Jet / Space Planet / Clouds / Cyber Matrix)
                    drawProviderArenaBackdrop(
                        provider = activeProvider,
                        themeColor = providerThemeColor,
                        accentColor = providerAccentColor,
                        pulsePhase = hoverPulse
                    )

                    if (state == AviatorState.FLYING) {
                        val endX = w * tipFractionX.coerceAtMost(0.92f)
                        val endY = (h * tipFractionY) + hoverY

                        flightPath.reset()
                        flightPath.moveTo(12f, h - 14f)
                        flightPath.quadraticTo(w * 0.32f, h - 14f, endX, endY)

                        fillPath.reset()
                        fillPath.moveTo(12f, h - 14f)
                        fillPath.quadraticTo(w * 0.32f, h - 14f, endX, endY)
                        fillPath.lineTo(endX, h - 14f)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    activeLineColor.copy(alpha = 0.40f),
                                    providerThemeColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )

                        // Outer volumetric glow halo along curve
                        drawPath(
                            path = flightPath,
                            color = activeLineColor.copy(alpha = 0.28f),
                            style = Stroke(width = 9.dp.toPx())
                        )

                        // Crisp inner trajectory
                        drawPath(
                            path = flightPath,
                            color = activeLineColor,
                            style = Stroke(width = 3.2.dp.toPx())
                        )

                        val tipColor = when {
                            isJackpotPhase -> Color(0xFFE040FB)
                            isBluePhase -> Color(0xFF00E5FF)
                            else -> providerAccentColor
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(tipColor.copy(alpha = 0.55f), Color.Transparent),
                                center = Offset(endX, endY),
                                radius = 26.dp.toPx()
                            ),
                            radius = 26.dp.toPx(),
                            center = Offset(endX, endY)
                        )
                        drawProviderCraft(
                            provider = activeProvider,
                            center = Offset(endX, endY),
                            isCrashed = false,
                            themeColor = providerThemeColor,
                            accentColor = providerAccentColor,
                            hoverPulse = hoverPulse
                        )
                    } else if (state == AviatorState.CRASHED) {
                        val crashX = (w * 0.88f).coerceAtMost(w - 28.dp.toPx())
                        val crashY = h * 0.18f
                        drawProviderCraft(
                            provider = activeProvider,
                            center = Offset(crashX, crashY),
                            isCrashed = true,
                            themeColor = providerThemeColor,
                            accentColor = providerAccentColor,
                            hoverPulse = 0f
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Surface(
                        color = DarkBackground.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, providerThemeColor.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = providerVehicleTitle(activeProvider),
                            color = providerAccentColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (state) {
                        AviatorState.WAITING_BETS -> {
                            val badgeLogo = when (activeProvider) {
                                AviatorProvider.SPRIBE -> GameLogoType.SPRIBE_AVIATOR
                                AviatorProvider.TURBO_JETX -> GameLogoType.TURBO_JETX
                                AviatorProvider.PRAGMATIC_SPACEMAN -> GameLogoType.PRAGMATIC_SPACEMAN
                                AviatorProvider.SMARTSOFT_BALLOON -> GameLogoType.SMARTSOFT_BALLOON
                                AviatorProvider.BET_CRASH -> GameLogoType.SPRIBE_AVIATOR
                                AviatorProvider.EAGLE_CRASH -> GameLogoType.EAGLE_AVIATOR
                            }
                            GameLogoBadge(type = badgeLogo, size = 38.dp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "NEXT ${activeProvider.brandName.uppercase()} ROUND",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = providerAccentColor,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${countdown}s",
                                fontFamily = PlayfairDisplayFontFamily,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldCream
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (countdown.coerceIn(0, 5) / 5f) },
                                color = providerThemeColor,
                                trackColor = DarkSurfaceVariant,
                                modifier = Modifier
                                    .width(150.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Place Bet 1 & Bet 2 on ${activeProvider.brandName}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                        AviatorState.FLYING -> {
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.2f", multiplier)}x",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = PlayfairDisplayFontFamily,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        isJackpotPhase -> Color(0xFFE040FB)
                                        isBluePhase -> Color(0xFF00E5FF)
                                        else -> GoldCream
                                    }
                                )
                            )
                        }
                        AviatorState.CRASHED -> {
                            Text(
                                text = providerCrashedBannerText(activeProvider),
                                fontFamily = PlayfairDisplayFontFamily,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    color = NeonRed,
                                    letterSpacing = 2.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "@ ${String.format(java.util.Locale.US, "%.2f", multiplier)}x",
                                fontFamily = PlayfairDisplayFontFamily,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFF8A9E)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// REUSABLE BET OPTION CARD (BET 1 & BET 2) WITH "ALL" CHIP & INDEPENDENT ACTIONS
// =============================================================================
@Composable
fun AviatorBetOptionCard(
    panelTitle: String,
    panelIndex: Int,
    currentBetAmount: Double,
    onAmountChange: (Double) -> Unit,
    activeBet: Double?,
    wonAmount: Double?,
    cashoutMult: Double?,
    queuedBet: Double?,
    autoCashoutTarget: Double?,
    onAutoCashoutChange: (Double?) -> Unit,
    state: AviatorState,
    multiplierFlow: StateFlow<Double>,
    walletBalance: Double,
    accentColor: Color,
    onPlaceBet: (Double) -> Unit,
    onQueueBet: (Double) -> Unit,
    onCancelBet: () -> Unit,
    onCancelQueuedBet: () -> Unit,
    onCashOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canAdjustAmount = activeBet == null && queuedBet == null
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            when {
                wonAmount != null -> NeonGreen.copy(alpha = 0.85f)
                activeBet != null -> NeonGreen.copy(alpha = 0.7f)
                queuedBet != null -> Color(0xFF00B0FF).copy(alpha = 0.7f)
                else -> DarkBorder
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Panel Header: Title + Status Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = panelTitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accentColor,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                )

                Surface(
                    color = when {
                        wonAmount != null -> NeonGreen.copy(alpha = 0.2f)
                        activeBet != null -> NeonGreenDark.copy(alpha = 0.3f)
                        queuedBet != null -> Color(0xFF00B0FF).copy(alpha = 0.2f)
                        else -> DarkCardSurface
                    },
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = when {
                            wonAmount != null -> "WON ₹${wonAmount.toInt()}"
                            activeBet != null -> "ACTIVE ₹${activeBet.toInt()}"
                            queuedBet != null -> "QUEUED ₹${queuedBet.toInt()}"
                            else -> "READY"
                        },
                        color = when {
                            wonAmount != null -> NeonGreen
                            activeBet != null -> NeonGreen
                            queuedBet != null -> Color(0xFF80D8FF)
                            else -> TextMuted
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Stepper Row: [-] [ ₹Amount ] [+] (Enabled anytime player doesn't have an active/queued bet!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        val step = if (currentBetAmount > 100.0) 50.0 else 10.0
                        val next = (currentBetAmount - step).coerceAtLeast(10.0)
                        onAmountChange(next)
                    },
                    enabled = canAdjustAmount,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(DarkCardSurface)
                        .border(1.dp, DarkBorder, CircleShape)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = if (canAdjustAmount) TextPrimary else TextMuted, modifier = Modifier.size(18.dp))
                }

                Surface(
                    color = DarkBackground,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "₹${currentBetAmount.toInt()}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = TextGold
                        ),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val maxAmt = if (walletBalance > 10.0) walletBalance else 50000.0
                        val step = if (currentBetAmount < 100.0) 10.0 else 50.0
                        val next = (currentBetAmount + step).coerceAtMost(maxAmt)
                        onAmountChange(next)
                    },
                    enabled = canAdjustAmount,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(DarkCardSurface)
                        .border(1.dp, DarkBorder, CircleShape)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase", tint = if (canAdjustAmount) TextPrimary else TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Preset Chips Row + "ALL" (पूरा बैलेंस) Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(10.0, 50.0, 100.0, 500.0).forEach { amt ->
                    val isSelected = currentBetAmount == amt
                    Surface(
                        color = if (isSelected) accentColor else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = if (isSelected) null else BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = canAdjustAmount) { onAmountChange(amt) }
                    ) {
                        Text(
                            text = "₹${amt.toInt()}",
                            color = if (isSelected) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                }

                Surface(
                    color = if (walletBalance > 0 && currentBetAmount == walletBalance) GoldPrimary else GoldDark.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier
                        .weight(1.3f)
                        .clickable(enabled = canAdjustAmount && walletBalance > 0) {
                            onAmountChange(walletBalance.coerceAtLeast(10.0))
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ALL (पूरा)",
                            color = if (walletBalance > 0 && currentBetAmount == walletBalance) DarkBackground else TextGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Auto Cashout Selector Chips (OFF / 1.5x / 2x / 3x / 5x)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AUTO:",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                listOf<Double?>(null, 1.50, 2.00, 3.00, 5.00).forEach { target ->
                    val isAutoSelected = autoCashoutTarget == target
                    Surface(
                        color = if (isAutoSelected) GoldPrimary.copy(alpha = 0.25f) else DarkBackground,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isAutoSelected) GoldPrimary else DarkBorder.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onAutoCashoutChange(target) }
                    ) {
                        Text(
                            text = if (target == null) "OFF" else "${String.format(java.util.Locale.US, "%.1f", target)}x",
                            color = if (isAutoSelected) TextGold else TextMuted,
                            fontWeight = if (isAutoSelected) FontWeight.Black else FontWeight.Medium,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Action Button (Active Bet / Won / Queued / Place / Queue Next)
            when {
                wonAmount != null -> {
                    Surface(
                        color = Color(0xFF1B5E20),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val multTag = cashoutMult?.let { " @ ${String.format(java.util.Locale.US, "%.2f", it)}x" } ?: ""
                            Text(
                                text = "✅ CASHED OUT ₹${String.format(java.util.Locale.US, "%.2f", wonAmount)}$multTag",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                activeBet != null -> {
                    when (state) {
                        AviatorState.WAITING_BETS -> {
                            Button(
                                onClick = onCancelBet,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("aviator_cancel_button_$panelIndex")
                            ) {
                                Text(
                                    text = "CANCEL BET ₹${activeBet.toInt()} (वापस लें)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        AviatorState.FLYING -> {
                            val liveMult by multiplierFlow.collectAsState()
                            val potentialWin = String.format(java.util.Locale.US, "%.2f", activeBet * liveMult)
                            Button(
                                onClick = onCashOut,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("aviator_cashout_button_$panelIndex")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "CASHOUT (BET $panelIndex)",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Win ₹$potentialWin (${String.format(java.util.Locale.US, "%.2f", liveMult)}x)",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        AviatorState.CRASHED -> {
                            val crashMult by multiplierFlow.collectAsState()
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "💥 CRASHED @ ${String.format(java.util.Locale.US, "%.2f", crashMult)}x",
                                        color = NeonRed,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                queuedBet != null -> {
                    Button(
                        onClick = onCancelQueuedBet,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD84315)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("aviator_cancel_queue_button_$panelIndex")
                    ) {
                        Text(
                            text = "⏳ QUEUED ₹${queuedBet.toInt()} • TAP TO CANCEL",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                }

                else -> {
                    if (state == AviatorState.WAITING_BETS) {
                        Button(
                            onClick = { onPlaceBet(currentBetAmount) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("aviator_bet_button_$panelIndex")
                        ) {
                            Text(
                                text = "BET $panelIndex ₹${currentBetAmount.toInt()}",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = { onQueueBet(currentBetAmount) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00838F)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("aviator_queue_button_$panelIndex")
                        ) {
                            Text(
                                text = "⏳ BET NEXT ROUND ₹${currentBetAmount.toInt()}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// Active User Bet Row in Table
@Composable
fun ActiveUserBetRow(
    label: String,
    betAmount: Double,
    wonAmount: Double?,
    cashoutMult: Double?,
    state: AviatorState,
    multiplierFlow: StateFlow<Double>,
    tagColor: Color,
    isQueued: Boolean = false
) {
    val isUserWon = wonAmount != null
    val multiplier by multiplierFlow.collectAsState()
    val effectiveWinMult = cashoutMult ?: if (betAmount > 0.0 && wonAmount != null) wonAmount / betAmount else multiplier
    Surface(
        color = tagColor.copy(alpha = 0.15f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, tagColor.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(tagColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ME", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 8.sp)
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(label, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }

            Text("₹${betAmount.toInt()}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)

            Box(modifier = Modifier.weight(1.1f), contentAlignment = Alignment.CenterEnd) {
                if (isQueued) {
                    Surface(color = Color(0xFF00B0FF).copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "⏳ NEXT",
                            color = Color(0xFF80D8FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                } else if (isUserWon) {
                    Surface(color = NeonGreen.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.2f", effectiveWinMult)}x",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                } else if (state == AviatorState.FLYING) {
                    Surface(color = GoldPrimary.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.2f", multiplier)}x",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                } else {
                    Text("Wait", color = TextMuted, fontSize = 10.sp)
                }
            }

            Box(modifier = Modifier.weight(1.1f), contentAlignment = Alignment.CenterEnd) {
                if (isUserWon) {
                    Text("+₹${String.format(java.util.Locale.US, "%.0f", wonAmount)}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                } else {
                    Text("-", color = TextMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun HistoryPill(item: AviatorHistoryItem, onClick: (() -> Unit)? = null) {
    val pillColor = if (item.multiplier >= 10.0) RoyalViolet else if (item.multiplier >= 2.0) GoldDark else if (item.multiplier >= 1.50) Color(0xFF1E3A8A) else DarkSurfaceVariant
    val textColor = if (item.multiplier >= 10.0) Color.White else if (item.multiplier >= 2.0) TextGold else if (item.multiplier >= 1.50) Color(0xFF90CAF9) else TextSecondary

    Surface(
        onClick = { onClick?.invoke() },
        color = pillColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DarkBorder)
    ) {
        Text(
            text = "${String.format("%.2f", item.multiplier)}x",
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun LiveBetRow(bet: LiveBet, state: AviatorState) {
    val avatarBg = remember(bet.username) {
        val colors = listOf(Color(0xFF263238), Color(0xFF1A237E), Color(0xFF1B5E20), Color(0xFF4A148C), Color(0xFF3E2723), Color(0xFF212121))
        colors[Math.abs(bet.username.hashCode()) % colors.size]
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bet.username.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = bet.username,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }

        Text(
            text = "₹${bet.betAmount.toInt()}",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.weight(0.8f),
            textAlign = TextAlign.End
        )

        Box(modifier = Modifier.weight(1.1f), contentAlignment = Alignment.CenterEnd) {
            if (bet.cashedOut) {
                Surface(
                    color = NeonGreenDark.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${String.format("%.2f", bet.cashOutMultiplier ?: 1.0)}x",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            } else if (state == AviatorState.FLYING) {
                Surface(
                    color = GoldPrimary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "✈️ FLYING",
                        color = TextGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            } else if (state == AviatorState.CRASHED) {
                Text("Crashed", color = NeonRed.copy(alpha = 0.8f), fontSize = 10.sp)
            } else {
                Text("Waiting", color = TextMuted, fontSize = 10.sp)
            }
        }

        Box(modifier = Modifier.weight(1.1f), contentAlignment = Alignment.CenterEnd) {
            if (bet.cashedOut) {
                val win = bet.betAmount * (bet.cashOutMultiplier ?: 1.0)
                Text(
                    text = "+₹${String.format("%.0f", win)}",
                    color = NeonGreen,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            } else {
                Text(
                    text = "-",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}
