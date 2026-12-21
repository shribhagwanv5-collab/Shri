package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.abs

// =============================================================================
// TAB 1: CLASSIC AVIATOR FLIGHT, LIVE RADAR, REAL BETS & CRASH CONTROL PANEL
// =============================================================================
@Composable
fun AviatorControlTab(
    repository: GameRepository,
    config: AdminConfig,
    state: AviatorState,
    users: List<User> = emptyList(),
    transactions: List<TransactionRecord> = emptyList()
) {
    val context = LocalContext.current
    val crashHistory by repository.crashHistory.collectAsState()
    val onlinePlayers by repository.aviatorOnlinePlayers.collectAsState()
    val patternStep by repository.aviator3Crash1HighStep.collectAsState()
    val targetCrashDisplay by repository.aviatorTargetCrashDisplay.collectAsState()
    val liveAviatorBets by repository.liveAviatorBets.collectAsState()
    val lastSyncEpochMs by repository.lastAviatorSyncEpochMs.collectAsState()
    val activeFlightUserId by repository.activeFlightUserId.collectAsState()
    val activeFlightUserName by repository.activeFlightUserName.collectAsState()
    val activeFlightUserMrp by repository.activeFlightUserMrp.collectAsState()
    val activeFlightUserMobile by repository.activeFlightUserMobile.collectAsState()
    val activeFlightUserBetAmount by repository.activeFlightUserBetAmount.collectAsState()
    val activeFlightUserQueuedAmount by repository.activeFlightUserQueuedAmount.collectAsState()
    val activeFlightUserInBackground by repository.activeFlightUserInBackground.collectAsState()
    val activeFlightUserBackgroundedAtMs by repository.activeFlightUserBackgroundedAtMs.collectAsState()
    val activeFlightUserLastActiveAtMs by repository.activeFlightUserLastActiveAtMs.collectAsState()
    val activeFlightUserWaitingSinceMs by repository.activeFlightUserWaitingSinceMs.collectAsState()
    val activeFlightUserLastBetAtMs by repository.activeFlightUserLastBetAtMs.collectAsState()
    val activeFlightUserScreenLabel by repository.activeFlightUserScreenLabel.collectAsState()

    var fixedMultiplierInput by remember(config.fixedNextCrashValue) {
        mutableStateOf(String.format(Locale.US, "%.2f", config.fixedNextCrashValue))
    }
    var autoCrashAmountInput by remember(config.aviatorAutoCrashAboveAmount) {
        mutableStateOf(config.aviatorAutoCrashAboveAmount.toInt().toString())
    }
    var autoCrashTargetInput by remember(config.aviatorAutoCrashTargetValue) {
        mutableStateOf(String.format(Locale.US, "%.2f", config.aviatorAutoCrashTargetValue))
    }
    var selectedProviderOverrideInput by remember(config.selectedAviatorProvider, config.providerCrashOverrides) {
        val ov = config.providerCrashOverrides[config.selectedAviatorProvider.id]
        mutableStateOf(ov?.let { String.format(Locale.US, "%.2f", it) } ?: "")
    }
    var showOnlyLiveDav by remember { mutableStateOf(true) }

    val avMode = config.aviatorOutcomeMode.ifBlank { if (config.aviatorPlayerWins) "PLAYER_WIN" else "AUTO" }

    val realPlayerBets = remember(liveAviatorBets) {
        liveAviatorBets.filter {
            it.isRealPlayer &&
                !it.betId.startsWith("TEST_") &&
                !it.userName.contains("Parity Tester", ignoreCase = true) &&
                !it.userName.contains("Rahul Verma", ignoreCase = true) &&
                it.userMobile != "9876502233" &&
                it.userMobile != "0000000000"
        }
    }
    val freshCutoffMs = remember(realPlayerBets, state) { System.currentTimeMillis() - 90_000L }
    val activeRealBets = remember(realPlayerBets, freshCutoffMs) {
        realPlayerBets.filter { it.status == "ACTIVE" && it.timestamp >= freshCutoffMs }
    }
    val queuedRealBets = remember(realPlayerBets, freshCutoffMs) {
        realPlayerBets.filter { it.status == "QUEUED" && it.timestamp >= freshCutoffMs }
    }
    val liveAndQueuedBets = remember(activeRealBets, queuedRealBets) {
        activeRealBets + queuedRealBets
    }
    val activePoolAmount = remember(activeRealBets, activeFlightUserBetAmount) {
        val listSum = activeRealBets.sumOf { it.amount }
        if (listSum > 0.0) listSum else activeFlightUserBetAmount
    }
    val queuedPoolAmount = remember(queuedRealBets, activeFlightUserQueuedAmount) {
        val listSum = queuedRealBets.sumOf { it.amount }
        if (listSum > 0.0) listSum else activeFlightUserQueuedAmount
    }
    val totalLiveDavAmount = activePoolAmount + queuedPoolAmount
    val aviatorNetHouseProfit = remember(transactions) {
        val avTxns = transactions.filter {
            val txt = "${it.paymentMethod} ${it.remarks}"
            (it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN) &&
                (txt.contains("Aviator", true) || txt.contains("JetX", true) ||
                    txt.contains("Spaceman", true) || txt.contains("Balloon X", true) ||
                    txt.contains("1xBet", true) || txt.contains("Bet365", true))
        }
        val totalBets = avTxns.filter { it.type == TransactionType.GAME_BET }.sumOf { it.amount }
        val totalWins = avTxns.filter { it.type == TransactionType.GAME_WIN }.sumOf { it.amount }
        totalBets - totalWins
    }
    val userByMobile = remember(users) { users.associateBy { it.mobileNumber } }
    val userById = remember(users) { users.associateBy { it.id } }
    val leadLiveBet = remember(activeRealBets, queuedRealBets, activeFlightUserMobile) {
        val matchingActive = activeRealBets.firstOrNull {
            activeFlightUserMobile.isNotBlank() && it.userMobile == activeFlightUserMobile
        } ?: activeRealBets.firstOrNull()
        val matchingQueued = queuedRealBets.firstOrNull {
            activeFlightUserMobile.isNotBlank() && it.userMobile == activeFlightUserMobile
        } ?: queuedRealBets.firstOrNull()
        matchingActive ?: matchingQueued
    }
    val leadMatchedUser = remember(leadLiveBet, activeFlightUserMobile, activeFlightUserId, users) {
        when {
            leadLiveBet != null -> userByMobile[leadLiveBet.userMobile] ?: userById[leadLiveBet.userId]
            activeFlightUserMobile.isNotBlank() -> userByMobile[activeFlightUserMobile] ?: userById[activeFlightUserId]
            activeFlightUserId.isNotBlank() -> userById[activeFlightUserId]
            else -> null
        }
    }
    val liveMonitorName = leadLiveBet?.userName?.substringBefore(" (Bet")?.ifBlank { "Player" }
        ?: leadMatchedUser?.name?.ifBlank { activeFlightUserName }
        ?: activeFlightUserName.ifBlank { "Waiting Player" }
    val liveMonitorGameId = leadMatchedUser?.id?.ifBlank { leadLiveBet?.userId ?: activeFlightUserId }
        ?: leadLiveBet?.userId?.ifBlank { activeFlightUserId }
        ?: activeFlightUserId.ifBlank { "—" }
    val liveMonitorMobile = leadMatchedUser?.mobileNumber?.ifBlank { leadLiveBet?.userMobile ?: activeFlightUserMobile }
        ?: leadLiveBet?.userMobile?.ifBlank { activeFlightUserMobile }
        ?: activeFlightUserMobile.ifBlank { "—" }
    val liveMonitorMrp = leadMatchedUser?.wallet?.totalBalance
        ?: leadLiveBet?.userWalletMrp?.takeIf { it > 0.0 }
        ?: activeFlightUserMrp
    val effectiveInBg = if (leadMatchedUser != null) {
        leadMatchedUser.isInBackground || (activeFlightUserInBackground && activeFlightUserMobile == leadMatchedUser.mobileNumber)
    } else {
        activeFlightUserInBackground
    }
    val effectiveBgAtMs = maxOf(leadMatchedUser?.backgroundedAtMs ?: 0L, activeFlightUserBackgroundedAtMs)
    val effectiveLastActiveAtMs = maxOf(leadMatchedUser?.lastActiveAtMs ?: 0L, activeFlightUserLastActiveAtMs)
    val effectiveWaitingSinceMs = maxOf(leadMatchedUser?.waitingStartedAtMs ?: 0L, activeFlightUserWaitingSinceMs)
    val effectiveLastBetAtMs = maxOf(leadMatchedUser?.lastBetAtMs ?: 0L, activeFlightUserLastBetAtMs, leadLiveBet?.timestamp ?: 0L)
    val effectiveScreenLabel = activeFlightUserScreenLabel.ifBlank { leadMatchedUser?.currentScreenLabel.orEmpty() }
    var quickSubMode by remember(config.crashMode) {
        mutableStateOf(
            when (config.crashMode) {
                CrashControlMode.BONUS_BOOST -> "PROMOTION"
                CrashControlMode.STANDARD_FAIR -> "FAIR"
                CrashControlMode.RIGGED_FIXED -> "FIXED"
                else -> "TARGET"
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("admin_aviator_crash_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. LIVE AVIATOR RADAR, TARGET CRASH & HOUSE EXPOSURE HEADER
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    when (state) {
                        AviatorState.FLYING -> NeonGreen.copy(alpha = 0.85f)
                        AviatorState.CRASHED -> NeonRed.copy(alpha = 0.85f)
                        AviatorState.WAITING_BETS -> ChampagneGold.copy(alpha = 0.7f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LuxuryBrushes.obsidianSpotlightGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "✈️ AVIATOR CRASH MASTER PANEL",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            LiveSyncAgeHeaderLine(
                                providerName = config.selectedAviatorProvider.brandName,
                                lastSyncEpochMs = lastSyncEpochMs,
                                onlinePlayers = onlinePlayers
                            )
                        }
                        Switch(
                            checked = config.isAviatorEnabled,
                            onCheckedChange = { enabled ->
                                repository.toggleNewGame("aviator", enabled)
                                Toast.makeText(
                                    context,
                                    if (enabled) "Aviator Game Enabled ✅" else "Aviator Game Disabled 🔒",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen, uncheckedThumbColor = NeonRed),
                            modifier = Modifier.testTag("admin_aviator_enable_switch")
                        )
                    }

                    // Live Multiplier + Target Crash Point + State Pill
                    Surface(
                        color = DarkBackground.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AviatorLiveMultiplierReadout(
                                repository = repository,
                                state = state,
                                targetCrashDisplay = targetCrashDisplay
                            )

                            Surface(
                                color = when (state) {
                                    AviatorState.FLYING -> NeonGreen.copy(alpha = 0.16f)
                                    AviatorState.CRASHED -> NeonRed.copy(alpha = 0.16f)
                                    AviatorState.WAITING_BETS -> GoldPrimary.copy(alpha = 0.16f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when (state) {
                                        AviatorState.FLYING -> NeonGreen
                                        AviatorState.CRASHED -> NeonRed
                                        AviatorState.WAITING_BETS -> GoldPrimary
                                    }
                                )
                            ) {
                                Text(
                                    text = when (state) {
                                        AviatorState.FLYING -> "🟢 FLYING"
                                        AviatorState.CRASHED -> "💥 CRASHED"
                                        AviatorState.WAITING_BETS -> "⏳ BETTING"
                                    },
                                    color = when (state) {
                                        AviatorState.FLYING -> NeonGreen
                                        AviatorState.CRASHED -> NeonRed
                                        AviatorState.WAITING_BETS -> GoldLight
                                    },
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // 3 Mini Exposure Telemetry Tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AviatorMetricChip(
                            label = "Live Dav (${liveAndQueuedBets.size})",
                            value = "₹${totalLiveDavAmount.toInt()}",
                            accent = if (totalLiveDavAmount > 0.0) NeonGreen else GoldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        AviatorLiveLiabilityChip(
                            repository = repository,
                            state = state,
                            activePoolAmount = activePoolAmount,
                            modifier = Modifier.weight(1f)
                        )
                        AviatorMetricChip(
                            label = "Aviator Net P/L",
                            value = "${if (aviatorNetHouseProfit >= 0) "+" else ""}₹${aviatorNetHouseProfit.toInt()}",
                            accent = if (aviatorNetHouseProfit >= 0) NeonGreen else NeonRed,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // ONE Unified Live Page Banner: Player Name • Game ID • Live MRP • Crash Live
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_aviator_live_monitor_strip")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PLAYER NAME",
                                        color = TextSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = liveMonitorName,
                                        color = GoldCream,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "📱 ${if (liveMonitorMobile == "—") "No Mobile" else "+91 $liveMonitorMobile"}",
                                        color = ChampagneGold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "GAME ID",
                                        color = TextSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = liveMonitorGameId,
                                        color = ChampagneGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(color = DarkBorder.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LIVE MRP WALLET",
                                        color = TextSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", liveMonitorMrp)}",
                                        color = GoldPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "CRASH LIVE",
                                        color = TextSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    AviatorBannerCrashLiveText(
                                        repository = repository,
                                        state = state,
                                        targetCrashDisplay = targetCrashDisplay
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        repository.forceCrashNow(config.selectedAviatorProvider)
                                        Toast.makeText(
                                            context,
                                            "💥 ${config.selectedAviatorProvider.brandName} CRASHED!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("admin_live_banner_crash_btn")
                                ) {
                                    Text(
                                        text = "💥 CRASH",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(color = DarkBorder.copy(alpha = 0.7f))
                            // LIVE DAV (ACTIVE / QUEUED STAKE) ROW RIGHT IN TOP BANNER
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_live_banner_dav_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LIVE DAV (दाँव)",
                                        color = TextSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    AviatorBannerLiveDavText(
                                        repository = repository,
                                        state = state,
                                        activePoolAmount = activePoolAmount,
                                        queuedPoolAmount = queuedPoolAmount,
                                        autoCashoutTarget = leadLiveBet?.autoCashoutTarget
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = when {
                                        activePoolAmount > 0.0 -> NeonGreen.copy(alpha = 0.16f)
                                        queuedPoolAmount > 0.0 -> Color(0xFF00B0FF).copy(alpha = 0.18f)
                                        else -> DarkBackground
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            activePoolAmount > 0.0 -> NeonGreen
                                            queuedPoolAmount > 0.0 -> Color(0xFF40C4FF)
                                            else -> DarkBorder
                                        }
                                    )
                                ) {
                                    Text(
                                        text = when {
                                            activePoolAmount > 0.0 && queuedPoolAmount > 0.0 ->
                                                "₹${activePoolAmount.toInt()} + ₹${queuedPoolAmount.toInt()} NEXT"
                                            activePoolAmount > 0.0 -> "LIVE ₹${activePoolAmount.toInt()}"
                                            queuedPoolAmount > 0.0 -> "NEXT ₹${queuedPoolAmount.toInt()}"
                                            else -> "0 LIVE"
                                        },
                                        color = when {
                                            activePoolAmount > 0.0 -> NeonGreen
                                            queuedPoolAmount > 0.0 -> Color(0xFF80D8FF)
                                            else -> TextMuted
                                        },
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = DarkBorder.copy(alpha = 0.7f))
                            // BACKGROUND BAND TIME & GAME WAITING TIMER ROW (Isolated 1s ticker leaf)
                            LivePresenceAndWaitingRow(
                                effectiveInBg = effectiveInBg,
                                effectiveBgAtMs = effectiveBgAtMs,
                                effectiveLastActiveAtMs = effectiveLastActiveAtMs,
                                effectiveWaitingSinceMs = effectiveWaitingSinceMs,
                                effectiveLastBetAtMs = effectiveLastBetAtMs,
                                effectiveScreenLabel = effectiveScreenLabel
                            )
                        }
                    }

                    if (crashHistory.isNotEmpty()) {
                        val lowCrashes = crashHistory.count { it.multiplier < 2.0 }
                        val highCrashes = crashHistory.count { it.multiplier >= 2.0 }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📊 RECENT CRASHES (${crashHistory.size})",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Low <2x: $lowCrashes • High >=2x: $highCrashes",
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            }
                            val recentCrashItems = remember(crashHistory) {
                                crashHistory.take(15).mapIndexed { index, item -> index to item }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(recentCrashItems, key = { (idx, it) -> "${idx}_${it.providerId}_${it.nonce}_${it.multiplier}" }) { (_, item) ->
                                    Surface(
                                        color = when {
                                            item.multiplier >= 10.0 -> Color(0xFF4A148C)
                                            item.multiplier >= 2.0 -> Color(0xFF1B5E20)
                                            else -> Color(0xFF1E293B)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (item.multiplier >= 10.0) GoldPrimary.copy(alpha = 0.6f)
                                            else if (item.multiplier >= 2.0) NeonGreen.copy(alpha = 0.5f)
                                            else DarkBorder
                                        )
                                    ) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.2f", item.multiplier)}x",
                                            color = if (item.multiplier >= 10.0) GoldCream else if (item.multiplier >= 2.0) NeonGreen else Color(0xFFCBD5E1),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. LIVE DAV & REAL PLAYER BETS MONITORING (IMMEDIATELY VISIBLE ABOVE CONTROLS)
        item {
            val shownBets = if (showOnlyLiveDav) liveAndQueuedBets else realPlayerBets
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.3.dp, if (liveAndQueuedBets.isNotEmpty()) NeonGreen.copy(alpha = 0.75f) else ChampagneGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_live_aviator_bets_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📡 LIVE AVIATOR MONITORING (${liveAndQueuedBets.size} LIVE)",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            AviatorMonitoringSummaryLine(
                                repository = repository,
                                state = state,
                                totalLiveDavAmount = totalLiveDavAmount,
                                crashHistorySize = crashHistory.size
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                repository.forceCrashNow(config.selectedAviatorProvider)
                                Toast.makeText(
                                    context,
                                    "💥 ${config.selectedAviatorProvider.brandName} CRASHED!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("admin_monitoring_crash_btn")
                        ) {
                            Text(
                                text = "💥 CRASH",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Recent Crash Strip directly inside Monitoring card
                    if (crashHistory.isNotEmpty()) {
                        Surface(
                            color = DarkBackground.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Recent Crash (${crashHistory.size}): ${crashHistory.take(8).joinToString(" • ") { "${String.format(Locale.US, "%.2f", it.multiplier)}x" }}",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Filter Chips: LIVE ONLY vs ALL BETS + Clear Stale
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showOnlyLiveDav,
                            onClick = { showOnlyLiveDav = true },
                            label = { Text("Live Dav (${liveAndQueuedBets.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        FilterChip(
                            selected = !showOnlyLiveDav,
                            onClick = { showOnlyLiveDav = false },
                            label = { Text("History (${realPlayerBets.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                repository.clearStaleLiveBets()
                                Toast.makeText(context, "🧹 Stale/Old Dav Cleared!", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_clear_stale_dav_btn")
                        ) {
                            Text("🧹 Clear", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }

                    if (shownBets.isEmpty()) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Radar,
                                        contentDescription = "Live session monitor",
                                        tint = GoldPrimary.copy(alpha = 0.8f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            totalLiveDavAmount > 0.0 ->
                                                "Live Dav ₹${totalLiveDavAmount.toInt()} • $liveMonitorName • ID: $liveMonitorGameId • Mobile: $liveMonitorMobile • MRP: ₹${String.format(Locale.US, "%.2f", liveMonitorMrp)}"
                                            activeFlightUserId.isNotBlank() ->
                                                "$liveMonitorName • ID: $liveMonitorGameId • Mobile: $liveMonitorMobile • MRP: ₹${String.format(Locale.US, "%.2f", liveMonitorMrp)}"
                                            else ->
                                                "Abhi koi live dav active nahi hai. Player bet lagate hi ID, Name, Mobile Number aur Live Dav yahan turant show hoga."
                                        },
                                        color = if (activeFlightUserId.isNotBlank() || totalLiveDavAmount > 0.0) GoldCream else TextSecondary,
                                        fontWeight = if (activeFlightUserId.isNotBlank() || totalLiveDavAmount > 0.0) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 11.sp
                                    )
                                }
                                AviatorEmptyRoundLine(
                                    repository = repository,
                                    state = state,
                                    targetCrashDisplay = targetCrashDisplay
                                )
                                MonitoringEmptyPresenceText(
                                    effectiveInBg = effectiveInBg,
                                    effectiveBgAtMs = effectiveBgAtMs,
                                    effectiveWaitingSinceMs = effectiveWaitingSinceMs
                                )
                            }
                        }
                    } else {
                        val betPresenceNowMs = rememberOneSecondTickerMs(intervalMs = 5000L)
                        shownBets.take(15).forEach { bet ->
                            val isLive = bet.status == "ACTIVE"
                            val isQueued = bet.status == "QUEUED"
                            val matchedUser = userByMobile[bet.userMobile] ?: userById[bet.userId]
                            val displayGameId = matchedUser?.id?.ifBlank { bet.userId } ?: bet.userId.ifBlank { "—" }
                            val displayMrp = matchedUser?.wallet?.totalBalance ?: bet.userWalletMrp
                            val isFrozen = matchedUser?.isFrozen == true
                            val statusColor = when (bet.status) {
                                "ACTIVE" -> NeonGreen
                                "QUEUED" -> Color(0xFF40C4FF)
                                "CASHED_OUT", "WON" -> GoldPrimary
                                else -> NeonRed
                            }
                            Surface(
                                color = when {
                                    isLive -> Color(0xFF0E2118)
                                    isQueued -> Color(0xFF0D1D2B)
                                    else -> DarkCardSurface
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isLive -> NeonGreen.copy(alpha = 0.7f)
                                        isQueued -> Color(0xFF40C4FF).copy(alpha = 0.7f)
                                        else -> DarkBorder
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = bet.userName.ifBlank { "Player" },
                                                color = GoldCream,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = statusColor.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = if (isQueued) "QUEUED" else bet.status,
                                                    color = statusColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Game ID: $displayGameId • ${bet.userMobile.ifBlank { "—" }} • ${bet.gameName}",
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Dav: ₹${bet.amount.toInt()} • MRP: ₹${String.format(Locale.US, "%.2f", displayMrp)}" +
                                                (bet.autoCashoutTarget?.let { " • Auto ${String.format(Locale.US, "%.2f", it)}x" } ?: ""),
                                            color = ChampagneGold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        AviatorBetLiveStatusLine(
                                            repository = repository,
                                            state = state,
                                            bet = bet,
                                            isLive = isLive,
                                            isQueued = isQueued,
                                            targetCrashDisplay = targetCrashDisplay
                                        )
                                        MonitoringBetPresenceLine(
                                            betTimestampMs = bet.timestamp,
                                            rowInBg = matchedUser?.isInBackground ?: false,
                                            rowBgAtMs = matchedUser?.backgroundedAtMs ?: 0L,
                                            rowWaitAtMs = matchedUser?.waitingStartedAtMs ?: 0L,
                                            nowMs = betPresenceNowMs
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isLive) {
                                            Button(
                                                onClick = {
                                                    repository.forceCrashNow(config.selectedAviatorProvider)
                                                    Toast.makeText(context, "💥 Instant Crash Triggered!", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Text("💥", fontSize = 14.sp)
                                            }
                                        }
                                        if (matchedUser != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (isFrozen) {
                                                        repository.unfreezeUserAccount(matchedUser.mobileNumber)
                                                        Toast.makeText(context, "🔓 Unfrozen ${matchedUser.name}", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        repository.freezeUserAccount(matchedUser.mobileNumber, "Admin Aviator Risk Control")
                                                        Toast.makeText(context, "🔒 Frozen ${matchedUser.name}", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                border = BorderStroke(1.dp, if (isFrozen) NeonGreen else WarningOrange),
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Text(
                                                    text = if (isFrozen) "UNFREEZE" else "FREEZE",
                                                    color = if (isFrozen) NeonGreen else WarningOrange,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. CLASSIC CRASH PANEL: CRASH NOW + PROMOTION • TARGET • FIXED • FAIR + PRESETS
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_crash_mode_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "⚡ AVIATOR CRASH CONTROL • PROMOTION / TARGET / FIXED / FAIR / RANDOM STEALTH",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )

                    // Big Emergency Force Crash & Next High Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                repository.forceCrashNow(config.selectedAviatorProvider)
                                Toast.makeText(
                                    context,
                                    "💥 ${config.selectedAviatorProvider.brandName} CRASHED NOW!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("admin_force_crash_now_btn")
                        ) {
                            AviatorCrashNowButtonLabel(repository = repository)
                        }
                        Button(
                            onClick = {
                                repository.triggerNextAviatorHighFlight()
                                Toast.makeText(context, "🚀 Next Round Forced HIGH (4x-18x)!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("admin_force_high_flight_btn")
                        ) {
                            Text(
                                text = "🚀 NEXT HIGH",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Classic 4-Button Mode Bar: Promotion • Target • Fixed • Fair
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isPromo = config.crashMode == CrashControlMode.BONUS_BOOST && !config.aviatorStealthLossEnabled
                        val isTarget = config.crashMode == CrashControlMode.RIGGED_FIXED && !config.aviatorStealthLossEnabled && quickSubMode == "TARGET"
                        val isFixed = config.crashMode == CrashControlMode.RIGGED_FIXED && !config.aviatorStealthLossEnabled && quickSubMode != "TARGET"
                        val isFair = config.crashMode == CrashControlMode.STANDARD_FAIR && !config.aviatorStealthLossEnabled

                        Button(
                            onClick = {
                                quickSubMode = "PROMOTION"
                                val target = fixedMultiplierInput.toDoubleOrNull()?.coerceIn(1.01, 100.0) ?: config.fixedNextCrashValue
                                repository.setCrashMode(CrashControlMode.BONUS_BOOST, target)
                                Toast.makeText(context, "🚀 Promotion Mode ON (10x-50x)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPromo) Color(0xFF7B1FA2) else DarkCardSurface
                            ),
                            border = BorderStroke(1.2.dp, if (isPromo) GoldPrimary else DarkBorder),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_mode_promotion_btn")
                        ) {
                            Text(
                                text = "Promotion",
                                color = if (isPromo) Color.White else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                quickSubMode = "TARGET"
                                val target = (fixedMultiplierInput.toDoubleOrNull() ?: 2.10).coerceIn(1.01, 100.0)
                                fixedMultiplierInput = String.format(Locale.US, "%.2f", target)
                                repository.setCrashMode(CrashControlMode.RIGGED_FIXED, target)
                                Toast.makeText(context, "🎯 Target Crash: ${target}x", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTarget) GoldPrimary else DarkCardSurface
                            ),
                            border = BorderStroke(1.2.dp, if (isTarget) Color.White else GoldPrimary.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_mode_target_btn")
                        ) {
                            Text(
                                text = "Target",
                                color = if (isTarget) DarkBackground else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                quickSubMode = "FIXED"
                                val target = (fixedMultiplierInput.toDoubleOrNull() ?: config.fixedNextCrashValue).coerceIn(1.01, 100.0)
                                fixedMultiplierInput = String.format(Locale.US, "%.2f", target)
                                repository.setCrashMode(CrashControlMode.RIGGED_FIXED, target)
                                Toast.makeText(context, "🔒 Fixed Crash: ${target}x", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFixed) WarningOrange else DarkCardSurface
                            ),
                            border = BorderStroke(1.2.dp, if (isFixed) Color.White else WarningOrange.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_mode_fixed_btn")
                        ) {
                            Text(
                                text = "Fixed",
                                color = if (isFixed) DarkBackground else WarningOrange,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                quickSubMode = "FAIR"
                                repository.setCrashMode(CrashControlMode.STANDARD_FAIR, 2.10)
                                Toast.makeText(context, "⚖️ Fair Random Mode (96% RTP)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFair) RoyalBlue else DarkCardSurface
                            ),
                            border = BorderStroke(1.2.dp, if (isFair) Color.White else RoyalBlue.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_mode_fair_btn")
                        ) {
                            Text(
                                text = "Fair",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // 🎲 Random Stealth Mode (पता भी न चले • चुपके से हारे) — Matches All Non-Aviator Games Master Control
                    val isRandomStealth = config.aviatorStealthLossEnabled && config.aviatorStealthStrategy == "RANDOM_STEALTH"
                    Button(
                        onClick = {
                            quickSubMode = "RANDOM_STEALTH"
                            repository.setAviatorStealthLoss(
                                enabled = true,
                                crashOnCashoutTap = true,
                                strategy = "RANDOM_STEALTH"
                            )
                            Toast.makeText(
                                context,
                                "🎲 Random Stealth ON: चुपके से हारे (पता न चले • सभी 5 Aviator Engines)",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRandomStealth) GoldPrimary else Color(0xFF1F1630)
                        ),
                        border = BorderStroke(
                            if (isRandomStealth) 2.dp else 1.2.dp,
                            if (isRandomStealth) Color.White else GoldPrimary.copy(alpha = 0.75f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("admin_mode_random_stealth_btn")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isRandomStealth) "🎲 RANDOM STEALTH ✅ ACTIVE — चुपके से हारे" else "🎲 RANDOM STEALTH — चुपके से हारे",
                                color = if (isRandomStealth) DarkBackground else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "बिना बेट 2x–12x असली जैसा • बेट लगते ही अलग-अलग पॉइंट या Cashout से पहले क्रैश (पता न चले)",
                                color = if (isRandomStealth) DarkBackground.copy(alpha = 0.85f) else TextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text("1-Tap Target Crash Multiplier (अगला क्रैश पॉइंट सेट करें):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    val presets = listOf(1.01, 1.05, 1.10, 1.20, 1.50, 2.00, 2.50, 3.00, 5.00, 10.00, 15.00, 25.00)
                    presets.chunked(4).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val isSel = config.crashMode == CrashControlMode.RIGGED_FIXED && abs(config.fixedNextCrashValue - preset) < 0.01
                                Surface(
                                    onClick = {
                                        quickSubMode = "TARGET"
                                        fixedMultiplierInput = String.format(Locale.US, "%.2f", preset)
                                        repository.setCrashMode(CrashControlMode.RIGGED_FIXED, preset)
                                        Toast.makeText(context, "🎯 Target Fixed at ${preset}x", Toast.LENGTH_SHORT).show()
                                    },
                                    color = if (isSel) GoldPrimary else DarkCardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isSel) Color.White else GoldPrimary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                        Text(
                                            text = "${preset}x",
                                            color = if (isSel) DarkBackground else GoldLight,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = fixedMultiplierInput,
                            onValueChange = { fixedMultiplierInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Custom Fixed Crash (x)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                quickSubMode = "FIXED"
                                val target = (fixedMultiplierInput.toDoubleOrNull() ?: 2.10).coerceIn(1.01, 100.0)
                                fixedMultiplierInput = String.format(Locale.US, "%.2f", target)
                                repository.setCrashMode(CrashControlMode.RIGGED_FIXED, target)
                                Toast.makeText(context, "Fixed Crash Set: ${target}x", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                        ) {
                            Text("APPLY", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    // YES / NO / FAIR Outcome Toggle
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Aviator: YES (High 10x-18x Run)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (avMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            border = if (avMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                text = "YES जीतेगा ✅",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (avMode == "PLAYER_WIN") DarkBackground else TextPrimary
                            )
                        }
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Aviator: NO (1.10x Crash)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (avMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            border = if (avMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                text = "NO हारेगा ❌",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (avMode == "HOUSE_WIN") Color.White else TextPrimary
                            )
                        }
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("AUTO")
                                Toast.makeText(context, "⚖️ Aviator: FAIR / AUTO Mode", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (avMode == "AUTO") RoyalBlue else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            border = if (avMode == "AUTO") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                text = "FAIR ⚖️",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }

                    // Player Harana / Auto-Kill Switch
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (config.autoKillPlayer) NeonRed else DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🎯 Auto-Kill Player Mode (खिलाड़ी हराना मोड)",
                                    color = if (config.autoKillPlayer) NeonRed else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "ON करने पर रियल खिलाड़ी के बेट लगाते ही प्लेन 1.01x-1.10x पर क्रैश होगा",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = config.autoKillPlayer,
                                onCheckedChange = {
                                    repository.setAviatorAutoKill(it)
                                    Toast.makeText(
                                        context,
                                        if (it) "🎯 Auto-Kill ON" else "Auto-Kill OFF",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonRed)
                            )
                        }
                    }
                }
            }
        }

        // 3B. BET LIMIT AUTO-CRASH SHIELD (20 / 50 / 80 / 100 + ON/OFF)
        item {
            val isLimitOn = config.isAviatorAutoCrashAboveEnabled
            val activeLimitAmt = config.aviatorAutoCrashAboveAmount.toInt()
            val activeTarget = String.format(Locale.US, "%.2f", config.aviatorAutoCrashTargetValue)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isLimitOn) Color(0xFF10221C) else DarkSurface
                ),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (isLimitOn) NeonGreen.copy(alpha = 0.85f) else DarkBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_aviator_bet_limit_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🛡️ BET LIMIT CRASH (20 / 50 / 80 / 100)",
                                color = if (isLimitOn) NeonGreen else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "चुने गए अमाउंट से ज़्यादा बेट लगते ही Aviator तुरंत क्रैश हो जाएगा",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = isLimitOn,
                            onCheckedChange = { enabled ->
                                val amt = (autoCrashAmountInput.toDoubleOrNull() ?: config.aviatorAutoCrashAboveAmount).coerceAtLeast(1.0)
                                val target = (autoCrashTargetInput.toDoubleOrNull() ?: config.aviatorAutoCrashTargetValue).coerceAtLeast(1.01)
                                repository.setAviatorAutoCrashAbove(enabled, amt, target)
                                Toast.makeText(
                                    context,
                                    if (enabled) "🛡️ Bet Limit Crash ON (>₹${amt.toInt()})" else "Bet Limit Crash OFF",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen, uncheckedThumbColor = NeonRed),
                            modifier = Modifier.testTag("admin_aviator_bet_limit_switch")
                        )
                    }

                    // Explicit ON / OFF Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val amt = (autoCrashAmountInput.toDoubleOrNull() ?: config.aviatorAutoCrashAboveAmount).coerceAtLeast(1.0)
                                val target = (autoCrashTargetInput.toDoubleOrNull() ?: config.aviatorAutoCrashTargetValue).coerceAtLeast(1.01)
                                repository.setAviatorAutoCrashAbove(true, amt, target)
                                Toast.makeText(
                                    context,
                                    "🟢 ON: ₹${amt.toInt()} से ज़्यादा बेट पर Aviator ${target}x पर क्रैश होगा!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLimitOn) NeonGreen else DarkSurfaceVariant
                            ),
                            border = if (isLimitOn) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, DarkBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_aviator_limit_on_btn")
                        ) {
                            Text(
                                text = "ON ✅ (चालू)",
                                color = if (isLimitOn) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                val amt = (autoCrashAmountInput.toDoubleOrNull() ?: config.aviatorAutoCrashAboveAmount).coerceAtLeast(1.0)
                                val target = (autoCrashTargetInput.toDoubleOrNull() ?: config.aviatorAutoCrashTargetValue).coerceAtLeast(1.01)
                                repository.setAviatorAutoCrashAbove(false, amt, target)
                                Toast.makeText(context, "🔴 OFF: Bet Limit Auto-Crash बंद", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isLimitOn) NeonRed else DarkSurfaceVariant
                            ),
                            border = if (!isLimitOn) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, DarkBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_aviator_limit_off_btn")
                        ) {
                            Text(
                                text = "OFF ❌ (बंद)",
                                color = if (!isLimitOn) Color.White else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Text(
                        text = "1-Tap Bet Limit Option चुनें (₹20 / ₹50 / ₹80 / ₹100):",
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(20, 50, 80, 100).forEach { limitVal ->
                            val isSelected = isLimitOn && activeLimitAmt == limitVal
                            Button(
                                onClick = {
                                    autoCrashAmountInput = limitVal.toString()
                                    val target = (autoCrashTargetInput.toDoubleOrNull() ?: config.aviatorAutoCrashTargetValue).coerceAtLeast(1.01)
                                    repository.setAviatorAutoCrashAbove(true, limitVal.toDouble(), target)
                                    Toast.makeText(
                                        context,
                                        "🛡️ Limit ₹$limitVal ON — ₹$limitVal से ज़्यादा बेट पर क्रैश!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) GoldPrimary else DarkCardSurface
                                ),
                                border = BorderStroke(
                                    if (isSelected) 2.dp else 1.dp,
                                    if (isSelected) Color.White else GoldPrimary.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("admin_aviator_limit_${limitVal}_btn")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "₹$limitVal",
                                        color = if (isSelected) DarkBackground else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "से ज़्यादा",
                                        color = if (isSelected) DarkBackground else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = if (isLimitOn) NeonGreen.copy(alpha = 0.12f) else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isLimitOn) NeonGreen.copy(alpha = 0.5f) else DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isLimitOn) {
                                "🟢 ACTIVE: ₹$activeLimitAmt से ज़्यादा (> ₹$activeLimitAmt) बेट लगाते ही Aviator ${activeTarget}x पर क्रैश हो जाएगा।"
                            } else {
                                "⚫ OFF: अभी बेट लिमिट क्रैश बंद है। चालू करने के लिए ON दबाएं या 20/50/80/100 चुनें।"
                            },
                            color = if (isLimitOn) NeonGreen else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = autoCrashAmountInput,
                            onValueChange = { autoCrashAmountInput = it.filter(Char::isDigit) },
                            label = { Text("Limit Bet (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = autoCrashTargetInput,
                            onValueChange = { autoCrashTargetInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Crash At (x)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            val amt = (autoCrashAmountInput.toDoubleOrNull() ?: 20.0).coerceAtLeast(1.0)
                            val target = (autoCrashTargetInput.toDoubleOrNull() ?: 1.10).coerceAtLeast(1.01)
                            repository.setAviatorAutoCrashAbove(true, amt, target)
                            Toast.makeText(context, "Saved & ON: Crash at ${target}x above ₹${amt.toInt()}", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkCardSurface),
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("admin_aviator_limit_apply_btn")
                    ) {
                        Text("APPLY CUSTOM LIMIT & TURN ON", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
            }
        }

        // (Live Dav Monitoring Card is now positioned right below Card 1 for instant visibility)

        // 4. STEALTH LOSE & CASHOUT-TRAP MODE (पता न चले • Cashout से पहले या Tap पर Crash)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.4.dp,
                    if (config.aviatorStealthLossEnabled) Color(0xFFD500F9).copy(alpha = 0.85f) else DarkBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_aviator_stealth_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🕶️ STEALTH LOSE MODE (पता न चले • खिलाड़ी हारे)",
                                color = if (config.aviatorStealthLossEnabled) Color(0xFFE040FB) else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "बिना बेट के 2x-12x तक असली जैसा उड़ेगा; बेट लगते ही अलग-अलग पॉइंट पर या Cashout से ठीक पहले क्रैश होगा",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = config.aviatorStealthLossEnabled,
                            onCheckedChange = { enabled ->
                                repository.setAviatorStealthLoss(enabled = enabled)
                                Toast.makeText(
                                    context,
                                    if (enabled) "🕶️ Stealth Lose Mode ON (Player ko pata nahi chalega)" else "Stealth Lose Mode OFF",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFFE040FB),
                                checkedTrackColor = Color(0xFF4A148C)
                            ),
                            modifier = Modifier.testTag("admin_aviator_stealth_switch")
                        )
                    }

                    // Cashout Tap / Auto-Cashout Snipe Sub-Option
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (config.aviatorStealthLossEnabled && config.aviatorCrashOnCashoutTap) NeonRed.copy(alpha = 0.7f) else DarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "💥 Cashout Tap / Pre-Cashout Crash",
                                    color = if (config.aviatorStealthLossEnabled && config.aviatorCrashOnCashoutTap) NeonRed else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "खिलाड़ी जैसे ही Cashout करने चलेगा (Manual या Auto), पैसा मिलने से पहले ही प्लेन क्रैश हो जाएगा",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = config.aviatorCrashOnCashoutTap,
                                onCheckedChange = { tapCrash ->
                                    repository.setAviatorStealthLoss(
                                        enabled = true,
                                        crashOnCashoutTap = tapCrash
                                    )
                                    Toast.makeText(
                                        context,
                                        if (tapCrash) "💥 Cashout Tap Crash ON" else "Pre-Auto Crash Only",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonRed),
                                modifier = Modifier.testTag("admin_aviator_cashout_trap_switch")
                            )
                        }
                    }

                    // Strategy Style Selector
                    Text(
                        text = "Stealth Strategy (असली जैसा दिखाने का तरीका):",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val strategies = listOf(
                        "RANDOM_STEALTH" to "🎲 Random (चुपके हारे)",
                        "SMART_BAIT" to "Smart Bait",
                        "CASHOUT_TRAP" to "Cashout Trap",
                        "SILENT_MICRO" to "Micro Varied"
                    )
                    strategies.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (key, label) ->
                                val isSel = config.aviatorStealthStrategy == key
                                OutlinedButton(
                                    onClick = {
                                        repository.setAviatorStealthLoss(
                                            enabled = true,
                                            strategy = key
                                        )
                                        Toast.makeText(context, "Stealth: $label Activated", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(
                                        if (isSel && config.aviatorStealthLossEnabled) 1.5.dp else 1.dp,
                                        if (isSel && config.aviatorStealthLossEnabled) {
                                            if (key == "RANDOM_STEALTH") GoldPrimary else Color(0xFFE040FB)
                                        } else DarkBorder
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSel && config.aviatorStealthLossEnabled) {
                                            if (key == "RANDOM_STEALTH") GoldPrimary.copy(alpha = 0.24f) else Color(0xFF4A148C).copy(alpha = 0.5f)
                                        } else DarkCardSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("admin_stealth_strategy_$key")
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSel && config.aviatorStealthLossEnabled) GoldLight else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Max Stealth Multiplier Ceiling Presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Max Cap:", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        listOf(1.25, 1.40, 1.55, 1.75).forEach { cap ->
                            val isCapSel = abs(config.aviatorStealthMaxMult - cap) < 0.02
                            Surface(
                                onClick = {
                                    repository.setAviatorStealthLoss(
                                        enabled = true,
                                        maxMult = cap
                                    )
                                    Toast.makeText(context, "Stealth Max Cap: ${cap}x", Toast.LENGTH_SHORT).show()
                                },
                                color = if (isCapSel && config.aviatorStealthLossEnabled) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isCapSel && config.aviatorStealthLossEnabled) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", cap)}x",
                                        color = if (isCapSel && config.aviatorStealthLossEnabled) DarkBackground else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. FULL CRASH CONTROL MODES LIST
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "🎛️ ALL CRASH CONTROL MODES",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    CrashControlMode.entries.forEach { mode ->
                        val selected = config.crashMode == mode
                        Surface(
                            onClick = {
                                val target = fixedMultiplierInput.toDoubleOrNull()?.coerceAtLeast(1.01) ?: 2.10
                                repository.setCrashMode(mode, target)
                                Toast.makeText(context, "Mode: ${mode.title}", Toast.LENGTH_SHORT).show()
                            },
                            color = if (selected) GoldPrimary.copy(alpha = 0.14f) else DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = GoldPrimary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.title, color = if (selected) GoldLight else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(mode.description, color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. CRASH PATTERN CYCLE & AUTO-CRASH ABOVE BET SHIELD
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🔄 ${config.aviatorCrashPatternCount} Crash : 1 High Pattern",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Current Cycle Step: $patternStep / ${config.aviatorCrashPatternCount + 1}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = config.isThreeCrashOneHighPatternEnabled,
                            onCheckedChange = { repository.setThreeCrashOneHighPattern(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldPrimary)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4, 5, 8).forEach { count ->
                            val selected = config.aviatorCrashPatternCount == count
                            OutlinedButton(
                                onClick = { repository.setAviatorCrashPatternCount(count) },
                                border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) GoldPrimary.copy(alpha = 0.2f) else Color.Transparent
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("${count}:1", color = if (selected) GoldLight else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // 6. ALL 6 AVIATOR COMPANIES LIVE MONITOR & PER-COMPANY CRASH OVERRIDE (Isolated state collector)
        item(key = "multi_company_aviator_providers") {
            MultiCompanyAviatorMonitorCard(
                repository = repository,
                config = config,
                selectedProviderOverrideInput = selectedProviderOverrideInput,
                onOverrideInputChange = { selectedProviderOverrideInput = it }
            )
        }

        // 7. PROVABLY FAIR SERVER SEED & ROUND HASH INSPECTOR (Isolated state collector)
        item(key = "provably_fair_inspector") {
            ProvablyFairInspectorCard(
                repository = repository,
                selectedProvider = config.selectedAviatorProvider
            )
        }
    }
}

@Composable
private fun AviatorLiveMultiplierReadout(
    repository: GameRepository,
    state: AviatorState,
    targetCrashDisplay: Double
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    Column {
        val multText = if (state == AviatorState.WAITING_BETS) {
            "Takeoff in ${countdown}s"
        } else {
            "${String.format(Locale.US, "%.2f", currentMultiplier)}x"
        }
        val multColor = when {
            state == AviatorState.CRASHED -> NeonRed
            state == AviatorState.WAITING_BETS -> GoldPrimary
            currentMultiplier >= 10.0 -> Color(0xFFD500F9)
            currentMultiplier >= 2.0 -> NeonGreen
            else -> TextGold
        }
        Text(
            text = multText,
            color = multColor,
            fontWeight = FontWeight.Black,
            fontSize = if (state == AviatorState.WAITING_BETS) 20.sp else 30.sp
        )
        Text(
            text = "🎯 Next Crash Target: ${String.format(Locale.US, "%.2f", targetCrashDisplay)}x",
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AviatorLiveLiabilityChip(
    repository: GameRepository,
    state: AviatorState,
    activePoolAmount: Double,
    modifier: Modifier = Modifier
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val liveLiability = if (state == AviatorState.FLYING) activePoolAmount * currentMultiplier else activePoolAmount
    AviatorMetricChip(
        label = "Live Liability",
        value = "₹${liveLiability.toInt()}",
        accent = if (liveLiability > 500.0) NeonRed else WarningOrange,
        modifier = modifier
    )
}

@Composable
private fun AviatorBannerCrashLiveText(
    repository: GameRepository,
    state: AviatorState,
    targetCrashDisplay: Double
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    Text(
        text = if (state == AviatorState.WAITING_BETS) {
            "⏳ ${countdown}s • T:${String.format(Locale.US, "%.2f", targetCrashDisplay)}x"
        } else {
            "${if (state == AviatorState.CRASHED) "💥" else "🟢"} ${String.format(Locale.US, "%.2f", currentMultiplier)}x (T:${String.format(Locale.US, "%.2f", targetCrashDisplay)}x)"
        },
        color = if (state == AviatorState.CRASHED) NeonRed else if (state == AviatorState.FLYING) NeonGreen else GoldLight,
        fontWeight = FontWeight.Black,
        fontSize = 12.sp,
        maxLines = 1
    )
}

@Composable
private fun AviatorBannerLiveDavText(
    repository: GameRepository,
    state: AviatorState,
    activePoolAmount: Double,
    queuedPoolAmount: Double,
    autoCashoutTarget: Double?
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val davText = when {
        activePoolAmount > 0.0 && state == AviatorState.FLYING ->
            "🔴 ACTIVE ₹${activePoolAmount.toInt()} • Win ₹${(activePoolAmount * currentMultiplier).toInt()}" +
                (autoCashoutTarget?.let { " • Auto ${String.format(Locale.US, "%.2f", it)}x" } ?: "")
        activePoolAmount > 0.0 ->
            "🔴 ACTIVE ₹${activePoolAmount.toInt()}" +
                (autoCashoutTarget?.let { " • Auto ${String.format(Locale.US, "%.2f", it)}x" } ?: "")
        queuedPoolAmount > 0.0 ->
            "⏳ NEXT ROUND ₹${queuedPoolAmount.toInt()}" +
                (autoCashoutTarget?.let { " • Auto ${String.format(Locale.US, "%.2f", it)}x" } ?: "")
        else -> "Waiting for player bet (कोई लाइव दाँव नहीं)"
    }
    Text(
        text = davText,
        color = when {
            activePoolAmount > 0.0 -> NeonGreen
            queuedPoolAmount > 0.0 -> Color(0xFF40C4FF)
            else -> TextSecondary
        },
        fontWeight = FontWeight.Black,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun AviatorMonitoringSummaryLine(
    repository: GameRepository,
    state: AviatorState,
    totalLiveDavAmount: Double,
    crashHistorySize: Int
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    Text(
        text = "Name • Game ID • Mobile • Live Dav ₹${totalLiveDavAmount.toInt()} • Live ${if (state == AviatorState.WAITING_BETS) "Bet ${countdown}s" else "${String.format(Locale.US, "%.2f", currentMultiplier)}x"} • Crash: $crashHistorySize",
        color = TextSecondary,
        fontSize = 10.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun AviatorEmptyRoundLine(
    repository: GameRepository,
    state: AviatorState,
    targetCrashDisplay: Double
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    Text(
        text = "Live Round: ${if (state == AviatorState.WAITING_BETS) "Betting (${countdown}s)" else "${String.format(Locale.US, "%.2f", currentMultiplier)}x (${state.name})"} • Target Crash: ${String.format(Locale.US, "%.2f", targetCrashDisplay)}x",
        color = if (state == AviatorState.CRASHED) NeonRed else NeonGreen,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp
    )
}

@Composable
private fun AviatorBetLiveStatusLine(
    repository: GameRepository,
    state: AviatorState,
    bet: AviatorLiveBetRecord,
    isLive: Boolean,
    isQueued: Boolean,
    targetCrashDisplay: Double
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    val livePayout = if (isLive && state == AviatorState.FLYING) bet.amount * currentMultiplier else bet.winAmount
    val crashLiveText = when {
        isLive && state == AviatorState.FLYING ->
            "Crash Live: 🟢 ${String.format(Locale.US, "%.2f", currentMultiplier)}x (Win ₹${livePayout.toInt()}) • Target: ${String.format(Locale.US, "%.2f", targetCrashDisplay)}x"
        isLive ->
            "Crash Live: ⏳ Betting (${countdown}s) • Target: ${String.format(Locale.US, "%.2f", targetCrashDisplay)}x"
        isQueued ->
            "Next Round Dav: ⏳ Queued ₹${bet.amount.toInt()} • Will enter next round automatically"
        bet.status == "CASHED_OUT" || bet.status == "WON" ->
            "Crash Live: ✅ Cashed @ ${String.format(Locale.US, "%.2f", bet.cashedOutMultiplier ?: 1.0)}x (+₹${bet.winAmount.toInt()})"
        else ->
            "Crash Live: 💥 Crashed / Lost"
    }
    Text(
        text = crashLiveText,
        color = when {
            bet.status == "CASHED_OUT" || bet.status == "WON" -> GoldLight
            isLive && state == AviatorState.FLYING -> NeonGreen
            isLive -> GoldPrimary
            isQueued -> Color(0xFF80D8FF)
            else -> NeonRed
        },
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun AviatorCrashNowButtonLabel(repository: GameRepository) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    Text(
        text = "💥 CRASH NOW (${String.format(Locale.US, "%.2f", currentMultiplier)}x)",
        color = Color.White,
        fontWeight = FontWeight.Black,
        fontSize = 11.sp,
        maxLines = 1
    )
}

@Composable
private fun rememberOneSecondTickerMs(intervalMs: Long = 2000L): Long {
    val nowState = produceState(initialValue = System.currentTimeMillis(), key1 = intervalMs) {
        while (true) {
            kotlinx.coroutines.delay(intervalMs)
            value = System.currentTimeMillis()
        }
    }
    return nowState.value
}

@Composable
private fun LiveSyncAgeHeaderLine(
    providerName: String,
    lastSyncEpochMs: Long,
    onlinePlayers: Int
) {
    val nowMs = rememberOneSecondTickerMs(intervalMs = 1500L)
    val syncAgeLabel = if (lastSyncEpochMs > 0L) {
        val sec = ((nowMs - lastSyncEpochMs) / 1000L).coerceAtLeast(0L)
        "Cloud Lead • ${sec}s ago"
    } else {
        "Engine Live"
    }
    Text(
        text = "$providerName • $syncAgeLabel • Online: $onlinePlayers",
        color = TextSecondary,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun LivePresenceAndWaitingRow(
    effectiveInBg: Boolean,
    effectiveBgAtMs: Long,
    effectiveLastActiveAtMs: Long,
    effectiveWaitingSinceMs: Long,
    effectiveLastBetAtMs: Long,
    effectiveScreenLabel: String
) {
    val nowMs = rememberOneSecondTickerMs()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_live_banner_presence_row"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "BACKGROUND STATUS",
                color = TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            val bgPrimaryText = when {
                effectiveInBg && effectiveBgAtMs > 0L ->
                    "⚫ BG Band: ${formatElapsedAgoShort(effectiveBgAtMs, nowMs)}"
                !effectiveInBg && effectiveLastActiveAtMs > 0L && (nowMs - effectiveLastActiveAtMs) > 45_000L ->
                    "⚠️ App Band/Inactive: ${formatElapsedAgoShort(effectiveLastActiveAtMs, nowMs)}"
                effectiveLastActiveAtMs > 0L || effectiveWaitingSinceMs > 0L ->
                    "🟢 App Open (LIVE)"
                else -> "⚪ Status Waiting..."
            }
            val bgPrimaryColor = when {
                effectiveInBg && effectiveBgAtMs > 0L -> NeonRed
                !effectiveInBg && effectiveLastActiveAtMs > 0L && (nowMs - effectiveLastActiveAtMs) > 45_000L -> WarningOrange
                effectiveLastActiveAtMs > 0L || effectiveWaitingSinceMs > 0L -> NeonGreen
                else -> TextSecondary
            }
            Text(
                text = bgPrimaryText,
                color = bgPrimaryColor,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!effectiveInBg && effectiveBgAtMs > 0L) {
                Text(
                    text = "Last BG Band: ${formatElapsedAgoShort(effectiveBgAtMs, nowMs)}",
                    color = TextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "WAITING & BET TIME",
                color = TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (effectiveWaitingSinceMs > 0L) {
                    "⏳ Wait: ${formatElapsedAgoShort(effectiveWaitingSinceMs, nowMs)}"
                } else {
                    "⏳ Wait: —"
                },
                color = ChampagneGold,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                maxLines = 1
            )
            Text(
                text = buildString {
                    append("🎯 Bet: ")
                    append(if (effectiveLastBetAtMs > 0L) formatElapsedAgoShort(effectiveLastBetAtMs, nowMs) else "—")
                    if (effectiveScreenLabel.isNotBlank()) {
                        append(" • ")
                        append(effectiveScreenLabel)
                    }
                },
                color = TextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonitoringEmptyPresenceText(
    effectiveInBg: Boolean,
    effectiveBgAtMs: Long,
    effectiveWaitingSinceMs: Long
) {
    val nowMs = rememberOneSecondTickerMs()
    Text(
        text = buildString {
            append(
                when {
                    effectiveInBg && effectiveBgAtMs > 0L ->
                        "⚫ BG Band: ${formatElapsedAgoShort(effectiveBgAtMs, nowMs)}"
                    effectiveBgAtMs > 0L ->
                        "🟢 App Open (Last BG: ${formatElapsedAgoShort(effectiveBgAtMs, nowMs)})"
                    else -> "🟢 App Open"
                }
            )
            append(" • ⏳ Wait: ${formatElapsedAgoShort(effectiveWaitingSinceMs, nowMs)}")
        },
        color = if (effectiveInBg) NeonRed else ChampagneGold,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MonitoringBetPresenceLine(
    betTimestampMs: Long,
    rowInBg: Boolean,
    rowBgAtMs: Long,
    rowWaitAtMs: Long,
    nowMs: Long
) {
    val rowPresenceLine = buildString {
        append("Dav: ${formatElapsedAgoShort(betTimestampMs, nowMs)}")
        if (rowWaitAtMs > 0L) {
            append(" • ⏳ Wait: ${formatElapsedAgoShort(rowWaitAtMs, nowMs)}")
        }
        append(
            when {
                rowInBg && rowBgAtMs > 0L -> " • ⚫ BG Band: ${formatElapsedAgoShort(rowBgAtMs, nowMs)}"
                rowBgAtMs > 0L -> " • 🟢 Live (Last BG: ${formatElapsedAgoShort(rowBgAtMs, nowMs)})"
                else -> " • 🟢 App Live"
            }
        )
    }
    Text(
        text = rowPresenceLine,
        color = if (rowInBg && rowBgAtMs > 0L) NeonRed else TextSecondary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MultiCompanyAviatorMonitorCard(
    repository: GameRepository,
    config: AdminConfig,
    selectedProviderOverrideInput: String,
    onOverrideInputChange: (String) -> Unit
) {
    val context = LocalContext.current
    val providerPublicStates by repository.providerPublicStates.collectAsState()
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "🛩️ MULTI-COMPANY AVIATOR PROVIDERS LIVE",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
            AviatorProvider.values().forEach { provider ->
                val isSelected = config.selectedAviatorProvider == provider
                val currentOv = config.providerCrashOverrides[provider.id]
                val pub = providerPublicStates[provider]
                val pState = pub?.state ?: AviatorState.WAITING_BETS
                val pMult = pub?.multiplier ?: 1.00
                val pCd = pub?.countdown ?: 5

                Surface(
                    onClick = {
                        repository.setAviatorProvider(provider)
                        Toast.makeText(context, "Active: ${provider.brandName}", Toast.LENGTH_SHORT).show()
                    },
                    color = if (isSelected) Color(provider.themeColorHex).copy(alpha = 0.16f) else DarkCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSelected) GoldPrimary else DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = provider.brandName,
                                    color = if (isSelected) GoldLight else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ACTIVE ✓", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 9.sp)
                                }
                            }
                            val livePill = when (pState) {
                                AviatorState.FLYING -> "🟢 ${String.format(Locale.US, "%.2f", pMult)}x"
                                AviatorState.CRASHED -> "💥 ${String.format(Locale.US, "%.2f", pMult)}x"
                                AviatorState.WAITING_BETS -> "⏳ ${pCd}s"
                            }
                            Text(
                                text = "$livePill • Override: ${currentOv?.let { "${it}x" } ?: "Auto"}",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Button(
                            onClick = {
                                repository.forceCrashNow(provider)
                                Toast.makeText(context, "💥 ${provider.brandName} Crashed!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed.copy(alpha = 0.9f)),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("💥 CRASH", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = selectedProviderOverrideInput,
                    onValueChange = { onOverrideInputChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                    label = { Text("${config.selectedAviatorProvider.brandName} Override (x)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val valD = selectedProviderOverrideInput.toDoubleOrNull()?.coerceAtLeast(1.01)
                        repository.setProviderCrashOverride(config.selectedAviatorProvider.id, valD)
                        Toast.makeText(
                            context,
                            if (valD != null) "${config.selectedAviatorProvider.brandName} fixed at ${valD}x" else "Override cleared",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                ) {
                    Text("SET", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
            if (config.providerCrashOverrides.containsKey(config.selectedAviatorProvider.id)) {
                TextButton(
                    onClick = {
                        onOverrideInputChange("")
                        repository.setProviderCrashOverride(config.selectedAviatorProvider.id, null)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Clear ${config.selectedAviatorProvider.brandName} Override (Reset to Auto)", color = NeonRed, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ProvablyFairInspectorCard(
    repository: GameRepository,
    selectedProvider: AviatorProvider
) {
    val context = LocalContext.current
    val providerPublicStates by repository.providerPublicStates.collectAsState()
    val activePub = providerPublicStates[selectedProvider]
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "🔐 PROVABLY FAIR ENGINE (${selectedProvider.brandName})",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp
            )
            Text(
                text = "Nonce: #${activePub?.nonce ?: 1} • Client Seed: ${activePub?.clientSeed.orEmpty().ifBlank { "default" }}",
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = "Hash: ${(activePub?.serverSeedHash.orEmpty().take(32))}...",
                color = TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(
                onClick = {
                    repository.rotateProvablyFairServerSeed()
                    Toast.makeText(context, "🔄 Server Seed Rotated!", Toast.LENGTH_SHORT).show()
                },
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ROTATE PROVABLY FAIR SEED", color = GoldCream, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun AviatorMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = accent,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

internal fun formatElapsedAgoShort(timestampMs: Long, nowMs: Long): String {
    if (timestampMs <= 0L) return "—"
    val totalSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hrs > 0L -> "${hrs}h ${mins}m pahle"
        mins > 0L -> "${mins}m ${secs}s pahle"
        else -> "${secs}s pahle"
    }
}
