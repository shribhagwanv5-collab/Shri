package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*
import com.example.util.ProvablyFairEngine
import com.example.util.ProvablyFairVerificationResult
import java.util.Locale

private enum class LiveBetFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    CASHED_OUT("Cashed Out"),
    CRASHED("Crashed")
}

@Composable
fun AviatorTransparentControlTab(
    repository: GameRepository,
    config: AdminConfig,
    state: AviatorState,
    users: List<User>,
    transactions: List<TransactionRecord>
) {
    val context = LocalContext.current
    val liveBets by repository.liveAviatorBets.collectAsState()
    val crashHistory by repository.crashHistory.collectAsState()
    val providerHistories by repository.providerCrashHistories.collectAsState()
    val providerPublicStates by repository.providerPublicStates.collectAsState()
    val serverSeedHash by repository.pfServerSeedHash.collectAsState()
    val clientSeed by repository.pfClientSeed.collectAsState()
    val pfNonce by repository.pfNonce.collectAsState()
    val recentProofs by repository.pfRecentProofs.collectAsState()

    var selectedBetFilter by remember { mutableStateOf(LiveBetFilter.ALL) }
    var playerSearchQuery by remember { mutableStateOf("") }
    var expandedUserMobile by remember { mutableStateOf<String?>(null) }
    var bonusTargetUser by remember { mutableStateOf<User?>(null) }
    var selectedAuditItem by remember { mutableStateOf<AviatorHistoryItem?>(null) }
    var auditVerification by remember { mutableStateOf<ProvablyFairVerificationResult?>(null) }
    var clientSeedDraft by remember(clientSeed) { mutableStateOf(clientSeed) }

    val activePub = providerPublicStates[config.selectedAviatorProvider]
        ?: ProviderPublicState(provider = config.selectedAviatorProvider)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Transparent Provably Fair Status Header & Master Switch
        item {
            Surface(
                color = Color(0xFF0E1D1B),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, EmeraldAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Provably Fair Verified",
                            tint = EmeraldAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PROVABLY FAIR AVIATOR OPERATIONS",
                                color = EmeraldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = "SHA-256 Commit-Reveal • 97% RTP • Zero Secret Manipulation",
                                color = GoldLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Round #${activePub.nonce} • Hash: ${activePub.serverSeedHash.take(16)}...",
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Switch(
                        checked = config.isAviatorEnabled,
                        onCheckedChange = { enabled ->
                            repository.toggleNewGame("aviator", enabled)
                            Toast.makeText(
                                context,
                                if (enabled) "Aviator Game Enabled" else "Aviator Game Disabled",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = EmeraldAccent),
                        modifier = Modifier.testTag("admin_aviator_enable_switch")
                    )
                }
            }
        }

        // 2. Live Round Telemetry & Financial Exposure (Real-Time)
        item {
            AviatorLiveTelemetryCard(
                repository = repository,
                config = config,
                state = state,
                activePub = activePub,
                liveBets = liveBets,
                crashHistory = crashHistory,
                onInspectHistoryItem = { item ->
                    selectedAuditItem = item
                    auditVerification = if (item.revealedServerSeed.isNotBlank() && item.serverSeedHash.isNotBlank()) {
                        ProvablyFairEngine.verifyAviatorCrash(
                            serverSeed = item.revealedServerSeed,
                            clientSeed = item.clientSeed.ifBlank { clientSeed },
                            nonce = item.nonce.coerceAtLeast(1L),
                            expectedServerHash = item.serverSeedHash,
                            providerId = item.providerId
                        )
                    } else null
                }
            )
        }

        // 3. LIVE BET MONITORING (Active & Settled Real Player Bets)
        item {
            AviatorLiveBetMonitoringCard(
                liveBets = liveBets,
                selectedFilter = selectedBetFilter,
                onFilterChange = { selectedBetFilter = it }
            )
        }

        // 4. AVIATOR PLAYER MANAGEMENT (Per-Player Stats, Freeze & Bonus)
        item {
            AviatorPlayerManagementCard(
                users = users,
                transactions = transactions,
                liveBets = liveBets,
                searchQuery = playerSearchQuery,
                onSearchChange = { playerSearchQuery = it },
                expandedUserMobile = expandedUserMobile,
                onToggleExpand = { mobile ->
                    expandedUserMobile = if (expandedUserMobile == mobile) null else mobile
                },
                onToggleFreeze = { user ->
                    val nextFreeze = !user.isFrozen
                    if (nextFreeze) {
                        repository.freezeUserAccount(user.mobileNumber, "Suspended by Admin Operations")
                    } else {
                        repository.unfreezeUserAccount(user.mobileNumber)
                    }
                    Toast.makeText(
                        context,
                        if (nextFreeze) "${user.name} suspended" else "${user.name} activated",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onQuickBonusClick = { user -> bonusTargetUser = user }
            )
        }

        // 5. PROVABLY FAIR SHA-256 AUDIT & SEED VERIFICATION
        item {
            AviatorFairnessAuditCard(
                serverSeedHash = serverSeedHash,
                clientSeedDraft = clientSeedDraft,
                onClientSeedDraftChange = { clientSeedDraft = it },
                nonce = pfNonce,
                recentProofs = recentProofs,
                onSaveClientSeed = {
                    repository.updateProvablyFairClientSeed(clientSeedDraft)
                    Toast.makeText(context, "Public Client Seed Updated", Toast.LENGTH_SHORT).show()
                },
                onRotateSeed = {
                    val revealed = repository.rotateProvablyFairServerSeed()
                    Toast.makeText(context, "Revealed Seed: ${revealed.take(12)}...", Toast.LENGTH_SHORT).show()
                },
                onVerifyProof = { proof ->
                    selectedAuditItem = AviatorHistoryItem(
                        multiplier = proof.aviatorCrashMultiplier,
                        serverSeedHash = proof.serverSeedHash,
                        revealedServerSeed = proof.serverSeed,
                        clientSeed = proof.clientSeed,
                        nonce = proof.nonce,
                        providerId = proof.providerId
                    )
                    auditVerification = ProvablyFairEngine.verifyAviatorCrash(
                        serverSeed = proof.serverSeed,
                        clientSeed = proof.clientSeed,
                        nonce = proof.nonce,
                        expectedServerHash = proof.serverSeedHash,
                        providerId = proof.providerId
                    )
                }
            )
        }

        // 6. MULTI-COMPANY ENGINE MONITOR (Transparent View Switcher)
        item {
            AviatorMultiEngineMonitorCard(
                config = config,
                providerPublicStates = providerPublicStates,
                providerHistories = providerHistories,
                onSelectProvider = { provider ->
                    repository.setAviatorProvider(provider)
                    Toast.makeText(context, "Monitoring: ${provider.brandName}", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    // Bonus Credit Quick Dialog
    bonusTargetUser?.let { target ->
        var bonusAmtInput by remember { mutableStateOf("100") }
        AlertDialog(
            onDismissRequest = { bonusTargetUser = null },
            containerColor = DarkSurface,
            title = {
                Text("Credit Player Bonus: ${target.name}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 15.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mobile: +91 ${target.mobileNumber} • ID: ${target.id}", color = TextSecondary, fontSize = 12.sp)
                    OutlinedTextField(
                        value = bonusAmtInput,
                        onValueChange = { bonusAmtInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Bonus Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = bonusAmtInput.toDoubleOrNull()
                        if (amt != null && amt > 0) {
                            repository.adminAdjustBalance(
                                target.mobileNumber,
                                amt,
                                isAdd = true,
                                walletType = "BONUS",
                                remark = "Aviator Admin Bonus Credit"
                            )
                            Toast.makeText(context, "Credited ₹${amt.toInt()} to ${target.name}", Toast.LENGTH_SHORT).show()
                        }
                        bonusTargetUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)
                ) {
                    Text("CREDIT ₹", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { bonusTargetUser = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Independent SHA-256 Verification Dialog
    selectedAuditItem?.let { item ->
        AlertDialog(
            onDismissRequest = {
                selectedAuditItem = null
                auditVerification = null
            },
            containerColor = EmeraldVelvetSurface,
            title = {
                Text(
                    text = "🛡️ SHA-256 Crash Verification (${String.format(Locale.US, "%.2f", item.multiplier)}x)",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Provider Engine: ${item.providerId.uppercase(Locale.US)}", color = TextSecondary, fontSize = 11.sp)
                    Text("Nonce: #${item.nonce}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (item.serverSeedHash.isNotBlank()) {
                        Text(
                            text = "Committed SHA-256 Hash:\n${item.serverSeedHash}",
                            color = GoldLight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                    if (item.revealedServerSeed.isNotBlank()) {
                        Text(
                            text = "Revealed Server Seed:\n${item.revealedServerSeed}",
                            color = EmeraldAccent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    } else {
                        Text(
                            text = "Pre-seeded historical sample before live SHA-256 round settlement.",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (item.clientSeed.isNotBlank()) {
                        Text("Client Seed: ${item.clientSeed}", color = TextPrimary, fontSize = 11.sp)
                    }
                    auditVerification?.let { res ->
                        HorizontalDivider(color = DarkBorder)
                        Surface(
                            color = if (res.isServerHashValid) NeonGreen.copy(alpha = 0.14f) else NeonRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (res.isServerHashValid) NeonGreen else NeonRed)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (res.isServerHashValid) "✅ SHA-256 HASH MATCHED" else "⚠️ HASH MISMATCH",
                                    color = if (res.isServerHashValid) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Recomputed Crash Multiplier: ${String.format(Locale.US, "%.2f", res.aviatorCrashMultiplier)}x",
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedAuditItem = null
                        auditVerification = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("CLOSE", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        )
    }
}

@Composable
private fun AviatorLiveTelemetryCard(
    repository: GameRepository,
    config: AdminConfig,
    state: AviatorState,
    activePub: ProviderPublicState,
    liveBets: List<AviatorLiveBetRecord>,
    crashHistory: List<AviatorHistoryItem>,
    onInspectHistoryItem: (AviatorHistoryItem) -> Unit
) {
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    val onlinePlayers by repository.aviatorOnlinePlayers.collectAsState()
    val lastSyncMs by repository.lastAviatorSyncEpochMs.collectAsState()

    val realBets = remember(liveBets) {
        liveBets.filter {
            it.isRealPlayer && !it.betId.startsWith("TEST_") && !it.userName.contains("Rahul Verma")
        }
    }
    val activeStakes = remember(realBets) { realBets.filter { it.status == "ACTIVE" }.sumOf { it.amount } }
    val activeCount = remember(realBets) { realBets.count { it.status == "ACTIVE" } }
    val cashedOutTotal = remember(realBets) { realBets.filter { it.status == "CASHED_OUT" }.sumOf { it.winAmount } }
    val settledStakes = remember(realBets) { realBets.filter { it.status != "ACTIVE" }.sumOf { it.amount } }
    val liveExposure = activeStakes * (if (state == AviatorState.FLYING) currentMultiplier else 1.0)
    val realizedNetPnl = settledStakes - cashedOutTotal

    val multColor = when {
        state == AviatorState.CRASHED -> NeonRed
        state == AviatorState.WAITING_BETS -> GoldPrimary
        currentMultiplier >= 10.0 -> Color(0xFFD500F9)
        currentMultiplier >= 2.0 -> NeonGreen
        else -> TextGold
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.2.dp,
            if (state == AviatorState.FLYING) NeonGreen.copy(alpha = 0.7f) else GoldPrimary.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LIVE FLIGHT & EXPOSURE TELEMETRY",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = config.selectedAviatorProvider.brandName,
                        color = GoldLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Surface(
                    color = if (state == AviatorState.FLYING) NeonGreen.copy(alpha = 0.16f) else DarkCardSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (state == AviatorState.FLYING) NeonGreen else GoldPrimary)
                ) {
                    Text(
                        text = when (state) {
                            AviatorState.FLYING -> "🟢 FLYING"
                            AviatorState.CRASHED -> "💥 CRASHED"
                            AviatorState.WAITING_BETS -> "⏳ BETTING ${countdown}s"
                        },
                        color = if (state == AviatorState.FLYING) NeonGreen else GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state == AviatorState.WAITING_BETS) "Takeoff in ${countdown}s" else "${String.format(Locale.US, "%.2f", currentMultiplier)}x",
                    color = multColor,
                    fontWeight = FontWeight.Black,
                    fontSize = if (state == AviatorState.WAITING_BETS) 20.sp else 30.sp
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text("👥 Online: $onlinePlayers", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (lastSyncMs > 0L) "Cloud Synced" else "Local Engine Live",
                        color = EmeraldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Financial Exposure Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMetricPill(
                    label = "Active Stakes ($activeCount)",
                    value = "₹${activeStakes.toInt()}",
                    valueColor = GoldLight,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricPill(
                    label = "Live Exposure",
                    value = "₹${liveExposure.toInt()}",
                    valueColor = if (liveExposure > activeStakes * 3) NeonRed else EmeraldAccent,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricPill(
                    label = "Net Settled P&L",
                    value = "${if (realizedNetPnl >= 0) "+" else ""}₹${realizedNetPnl.toInt()}",
                    valueColor = if (realizedNetPnl >= 0) NeonGreen else NeonRed,
                    modifier = Modifier.weight(1f)
                )
            }

            // Recent Verifiable Crash Strip
            Text(
                text = "📊 RECENT VERIFIED CRASH RESULTS (TAP TO AUDIT SHA-256):",
                color = GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(crashHistory.take(12)) { item ->
                    Surface(
                        onClick = { onInspectHistoryItem(item) },
                        color = if (item.multiplier >= 10.0) Color(0xFF4A148C)
                        else if (item.multiplier >= 2.0) Color(0xFF1B5E20)
                        else Color(0xFF263238),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (item.revealedServerSeed.isNotBlank()) EmeraldAccent.copy(alpha = 0.7f) else DarkBorder
                        )
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.2f", item.multiplier)}x",
                            color = if (item.multiplier >= 10.0) Color.White
                            else if (item.multiplier >= 2.0) NeonGreen
                            else Color(0xFFB0BEC5),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(label, color = TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1)
        }
    }
}

@Composable
private fun AviatorLiveBetMonitoringCard(
    liveBets: List<AviatorLiveBetRecord>,
    selectedFilter: LiveBetFilter,
    onFilterChange: (LiveBetFilter) -> Unit
) {
    val realPlayerBets = remember(liveBets) {
        liveBets.filter {
            it.isRealPlayer &&
                !it.betId.startsWith("TEST_") &&
                !it.userName.contains("Rahul Verma") &&
                !it.userName.contains("टेस्ट")
        }
    }
    val filteredBets = remember(realPlayerBets, selectedFilter) {
        when (selectedFilter) {
            LiveBetFilter.ALL -> realPlayerBets
            LiveBetFilter.ACTIVE -> realPlayerBets.filter { it.status == "ACTIVE" }
            LiveBetFilter.CASHED_OUT -> realPlayerBets.filter { it.status == "CASHED_OUT" }
            LiveBetFilter.CRASHED -> realPlayerBets.filter { it.status == "CRASHED" || it.status == "LOST" }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141A26)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_live_bet_monitoring_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE BET MONITORING",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Real-time wagers, auto-cashout targets & settlement payouts",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${filteredBets.size} BETS",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LiveBetFilter.entries) { filter ->
                    val selected = filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Black else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("live_bet_filter_${filter.name.lowercase(Locale.US)}")
                    )
                }
            }

            if (filteredBets.isEmpty()) {
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No matching bets in this view yet. Real player bets appear here in real time.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredBets.take(20).forEach { bet ->
                        val isActive = bet.status == "ACTIVE"
                        val isWon = bet.status == "CASHED_OUT"
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isActive -> GoldPrimary.copy(alpha = 0.7f)
                                    isWon -> NeonGreen.copy(alpha = 0.6f)
                                    else -> DarkBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bet.userName} (+91 ${bet.userMobile})",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bet.gameName} • Stake ₹${bet.amount.toInt()}" +
                                            (bet.autoCashoutTarget?.let { " • Auto ${String.format(Locale.US, "%.2f", it)}x" } ?: ""),
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Surface(
                                    color = when {
                                        isActive -> GoldPrimary.copy(alpha = 0.2f)
                                        isWon -> NeonGreen.copy(alpha = 0.2f)
                                        else -> NeonRed.copy(alpha = 0.2f)
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isActive -> "ACTIVE"
                                            isWon -> "+₹${bet.winAmount.toInt()} (${String.format(Locale.US, "%.2f", bet.cashedOutMultiplier ?: 1.0)}x)"
                                            else -> "CRASHED (-₹${bet.amount.toInt()})"
                                        },
                                        color = when {
                                            isActive -> GoldLight
                                            isWon -> NeonGreen
                                            else -> NeonRed
                                        },
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

@Composable
private fun AviatorPlayerManagementCard(
    users: List<User>,
    transactions: List<TransactionRecord>,
    liveBets: List<AviatorLiveBetRecord>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    expandedUserMobile: String?,
    onToggleExpand: (String) -> Unit,
    onToggleFreeze: (User) -> Unit,
    onQuickBonusClick: (User) -> Unit
) {
    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val base = users.filterNot { it.mobileNumber == "9999999999" }
        if (q.isBlank()) base else base.filter {
            it.name.lowercase(Locale.US).contains(q) ||
                it.mobileNumber.contains(q) ||
                it.id.lowercase(Locale.US).contains(q)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, RoyalBlue.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_player_management_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLAYER MANAGEMENT (AVIATOR)",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Inspect wager history, win/loss P&L, account status & bonuses",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = RoyalBlue.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${filteredUsers.size} PLAYERS",
                        color = Color(0xFF90CAF9),
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search name, mobile, or Game ID...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = GoldPrimary) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("aviator_player_search_input")
            )

            if (filteredUsers.isEmpty()) {
                Text("No registered players match your search.", color = TextSecondary, fontSize = 11.sp)
            } else {
                filteredUsers.take(12).forEach { user ->
                    val isExpanded = expandedUserMobile == user.mobileNumber
                    val playerAviatorTxns = remember(transactions, user.mobileNumber) {
                        transactions.filter {
                            it.userMobile == user.mobileNumber &&
                                (it.paymentMethod.contains("Aviator", ignoreCase = true) ||
                                    it.paymentMethod.contains("JetX", ignoreCase = true) ||
                                    it.paymentMethod.contains("Spaceman", ignoreCase = true) ||
                                    it.paymentMethod.contains("Balloon", ignoreCase = true) ||
                                    it.paymentMethod.contains("Crash", ignoreCase = true) ||
                                    it.remarks.contains("Aviator", ignoreCase = true))
                        }
                    }
                    val playerLiveBets = remember(liveBets, user.mobileNumber) {
                        liveBets.filter { it.userMobile == user.mobileNumber && it.isRealPlayer }
                    }
                    val totalWagered = playerAviatorTxns.filter { it.type == TransactionType.GAME_BET || it.paymentMethod.contains("Bet", ignoreCase = true) }.sumOf { it.amount }
                    val totalWon = playerAviatorTxns.filter { it.type == TransactionType.GAME_WIN }.sumOf { it.amount }
                    val netPnl = totalWon - totalWagered

                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (user.isFrozen) NeonRed.copy(alpha = 0.7f) else DarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleExpand(user.mobileNumber) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.name.ifBlank { "Player ${user.mobileNumber.takeLast(4)}" },
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = if (user.isFrozen) NeonRed.copy(alpha = 0.2f) else NeonGreen.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (user.isFrozen) "SUSPENDED" else "ACTIVE",
                                                color = if (user.isFrozen) NeonRed else NeonGreen,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "+91 ${user.mobileNumber} • ${user.id} • ${user.vipTier.name}",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", user.wallet.totalBalance)}",
                                        color = TextGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Live Bets: ${playerLiveBets.size}",
                                        color = EmeraldAccent,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            if (isExpanded) {
                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Aviator Rounds: ${playerAviatorTxns.size}", color = TextSecondary, fontSize = 11.sp)
                                    Text("Wagered: ₹${totalWagered.toInt()}", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Net P&L: ${if (netPnl >= 0) "+" else ""}₹${netPnl.toInt()}",
                                        color = if (netPnl >= 0) NeonGreen else NeonRed,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onToggleFreeze(user) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (user.isFrozen) NeonGreen else NeonRed
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("player_freeze_btn_${user.mobileNumber}")
                                    ) {
                                        Text(
                                            text = if (user.isFrozen) "UNSUSPEND" else "SUSPEND",
                                            color = if (user.isFrozen) DarkBackground else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onQuickBonusClick(user) },
                                        border = BorderStroke(1.dp, GoldPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("player_bonus_btn_${user.mobileNumber}")
                                    ) {
                                        Text("CREDIT BONUS", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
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

@Composable
private fun AviatorFairnessAuditCard(
    serverSeedHash: String,
    clientSeedDraft: String,
    onClientSeedDraftChange: (String) -> Unit,
    nonce: Long,
    recentProofs: List<com.example.util.ProvablyFairRoundProof>,
    onSaveClientSeed: () -> Unit,
    onRotateSeed: () -> Unit,
    onVerifyProof: (com.example.util.ProvablyFairRoundProof) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Card(
        colors = CardDefaults.cardColors(containerColor = EmeraldObsidianBg),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, EmeraldAccent.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_fairness_audit_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TRANSPARENT SHA-256 CRASH AUDIT",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Pre-committed Server Hash + Client Seed + Nonce = Deterministic Crash",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
                Surface(color = ChampagneGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "Nonce #$nonce",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        clipboard.setText(AnnotatedString(serverSeedHash))
                        Toast.makeText(context, "SHA-256 Hash Copied", Toast.LENGTH_SHORT).show()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Committed Hash: $serverSeedHash",
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Hash", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                }
            }

            OutlinedTextField(
                value = clientSeedDraft,
                onValueChange = onClientSeedDraftChange,
                label = { Text("Public Client Seed") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSaveClientSeed,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("UPDATE CLIENT SEED", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onRotateSeed,
                    border = BorderStroke(1.dp, EmeraldAccent),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("REVEAL & ROTATE", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            if (recentProofs.isNotEmpty()) {
                Text("RECENT VERIFIABLE ROUNDS (TAP TO VERIFY)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                recentProofs.take(5).forEach { proof ->
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onVerifyProof(proof) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${proof.gameName} • Nonce #${proof.nonce}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text(
                                    text = "Hash: ${proof.serverSeedHash.take(14)}... | Seed: ${proof.serverSeed.take(10)}...",
                                    color = TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                            Text(
                                text = "${String.format(Locale.US, "%.2f", proof.aviatorCrashMultiplier)}x VERIFY",
                                color = EmeraldAccent,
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

@Composable
private fun AviatorMultiEngineMonitorCard(
    config: AdminConfig,
    providerPublicStates: Map<AviatorProvider, ProviderPublicState>,
    providerHistories: Map<AviatorProvider, List<AviatorHistoryItem>>,
    onSelectProvider: (AviatorProvider) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "MULTI-COMPANY LIVE CRASH MONITORS",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
            Text(
                text = "Select an engine to inspect its live SHA-256 commit, active round & verified history",
                color = TextSecondary,
                fontSize = 11.sp
            )
            AviatorProvider.entries.forEach { provider ->
                val isSelected = config.selectedAviatorProvider == provider
                val pColor = Color(provider.themeColorHex)
                val pPublic = providerPublicStates[provider]
                val pHist = providerHistories[provider].orEmpty().take(4)
                val logoType = when (provider) {
                    AviatorProvider.SPRIBE -> GameLogoType.SPRIBE_AVIATOR
                    AviatorProvider.TURBO_JETX -> GameLogoType.TURBO_JETX
                    AviatorProvider.PRAGMATIC_SPACEMAN -> GameLogoType.PRAGMATIC_SPACEMAN
                    AviatorProvider.SMARTSOFT_BALLOON -> GameLogoType.SMARTSOFT_BALLOON
                    AviatorProvider.BET_CRASH -> GameLogoType.SPRIBE_AVIATOR
                    AviatorProvider.EAGLE_CRASH -> GameLogoType.EAGLE_AVIATOR
                }
                Surface(
                    color = if (isSelected) pColor.copy(alpha = 0.14f) else DarkCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSelected) pColor else DarkBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectProvider(provider) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectProvider(provider) },
                                    colors = RadioButtonDefaults.colors(selectedColor = pColor)
                                )
                                GameLogoBadge(type = logoType, size = 24.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(provider.brandName, color = if (isSelected) pColor else TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    Text("Hash #${pPublic?.nonce ?: 1}: ${(pPublic?.serverSeedHash ?: "").take(12)}...", color = TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                                }
                            }
                            Surface(color = EmeraldAccent.copy(alpha = 0.15f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "FAIR SHA-256",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val liveTag = when (pPublic?.state) {
                                AviatorState.FLYING -> "FLY ${String.format(Locale.US, "%.2f", pPublic.multiplier)}x"
                                AviatorState.CRASHED -> "CRASH ${String.format(Locale.US, "%.2f", pPublic.multiplier)}x"
                                else -> "BET ${pPublic?.countdown ?: 5}s"
                            }
                            Surface(color = pColor.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(liveTag, color = pColor, fontWeight = FontWeight.Black, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            pHist.forEach { item ->
                                val c = if (item.multiplier >= 2.0) NeonGreen else NeonRed
                                Surface(color = c.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", item.multiplier)}x",
                                        color = c,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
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
