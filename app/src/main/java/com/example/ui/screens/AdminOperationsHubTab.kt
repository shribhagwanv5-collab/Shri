package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.RtpAndRiskConfig
import com.example.model.TransactionRecord
import com.example.model.TransactionType
import com.example.model.User
import com.example.ui.theme.*
import com.example.util.AdminOperationsEngine
import com.example.util.FraudAlert
import com.example.util.FraudSeverity
import com.example.util.ProvablyFairEngine
import com.example.util.ProvablyFairVerificationResult
import com.example.util.ReportTimeframe
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OpsHubSection(val label: String) {
    RTP("RTP Config"),
    CRASH_ALGO("Crash Algo"),
    PROVABLY_FAIR("Provably Fair"),
    RISK("Risk Mgmt"),
    FRAUD("Fraud Scan"),
    REPORTS("Reports"),
    HISTORY("Game History"),
    PLAYERS("Players")
}

@Composable
fun AdminOperationsHubTab(
    repository: GameRepository,
    config: AdminConfig,
    users: List<User>,
    transactions: List<TransactionRecord>,
    onOpenTab: (AdminTab) -> Unit
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableStateOf(OpsHubSection.RTP) }

    val rtpCfg = config.rtpAndRiskConfig
    val riskSnapshot = remember(users, transactions, rtpCfg) {
        AdminOperationsEngine.computeRiskSnapshot(users, transactions, rtpCfg)
    }
    val fraudAlerts = remember(users, transactions, rtpCfg) {
        AdminOperationsEngine.detectFraudAlerts(users, transactions, rtpCfg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Horizontal section selector covering all 8 requested Admin Setting modules
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(OpsHubSection.entries) { section ->
                val badge = when (section) {
                    OpsHubSection.FRAUD -> if (fraudAlerts.isNotEmpty()) " (${fraudAlerts.size})" else ""
                    OpsHubSection.PLAYERS -> " (${users.size})"
                    else -> ""
                }
                FilterChip(
                    selected = selectedSection == section,
                    onClick = { selectedSection = section },
                    label = {
                        Text(
                            text = "${section.label}$badge",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ops_section_${section.name.lowercase()}")
                )
            }
        }

        HorizontalDivider(color = DarkBorder)

        when (selectedSection) {
            OpsHubSection.RTP -> RtpConfigurationSection(
                rtpCfg = rtpCfg,
                onSave = { updated ->
                    repository.updateRtpAndRiskConfig(updated) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            OpsHubSection.CRASH_ALGO -> CrashAlgorithmSection(
                repository = repository,
                rtpCfg = rtpCfg,
                onSave = { updated ->
                    repository.updateRtpAndRiskConfig(updated) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            OpsHubSection.PROVABLY_FAIR -> ProvablyFairAdminSection(
                repository = repository,
                rtpCfg = rtpCfg
            )
            OpsHubSection.RISK -> RiskManagementSection(
                risk = riskSnapshot,
                rtpCfg = rtpCfg,
                onSaveThresholds = { updated ->
                    repository.updateRtpAndRiskConfig(updated) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            OpsHubSection.FRAUD -> FraudDetectionSection(
                alerts = fraudAlerts,
                onFreezeUser = { mobile, reason ->
                    repository.freezeUserAccount(mobile, reason)
                    Toast.makeText(context, "Account $mobile frozen", Toast.LENGTH_SHORT).show()
                },
                onUnfreezeUser = { mobile ->
                    repository.unfreezeUserAccount(mobile)
                    Toast.makeText(context, "Account $mobile unfrozen", Toast.LENGTH_SHORT).show()
                }
            )
            OpsHubSection.REPORTS -> FinancialReportsSection(
                transactions = transactions,
                targetRtpPct = rtpCfg.globalRtpPercent
            )
            OpsHubSection.HISTORY -> GameHistorySummarySection(
                repository = repository,
                transactions = transactions,
                onOpenStatement = { onOpenTab(AdminTab.STATEMENT) }
            )
            OpsHubSection.PLAYERS -> PlayerQuickManagementSection(
                users = users,
                onFreezeUser = { mobile, reason ->
                    repository.freezeUserAccount(mobile, reason)
                    Toast.makeText(context, "Account $mobile frozen", Toast.LENGTH_SHORT).show()
                },
                onUnfreezeUser = { mobile ->
                    repository.unfreezeUserAccount(mobile)
                    Toast.makeText(context, "Account $mobile unfrozen", Toast.LENGTH_SHORT).show()
                },
                onOpenFullUsersTab = { onOpenTab(AdminTab.USERS) }
            )
        }
    }
}

@Composable
private fun RtpConfigurationSection(
    rtpCfg: RtpAndRiskConfig,
    onSave: (RtpAndRiskConfig) -> Unit
) {
    var globalRtp by remember(rtpCfg) { mutableStateOf(rtpCfg.globalRtpPercent.toFloat()) }
    var aviatorRtp by remember(rtpCfg) { mutableStateOf(rtpCfg.aviatorRtpPercent.toFloat()) }
    var colorRtp by remember(rtpCfg) { mutableStateOf(rtpCfg.colorParityRtpPercent.toFloat()) }
    var slotsRtp by remember(rtpCfg) { mutableStateOf(rtpCfg.slotsRtpPercent.toFloat()) }
    var casinoRtp by remember(rtpCfg) { mutableStateOf(rtpCfg.liveCasinoRtpPercent.toFloat()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "RTP Configuration",
                subtitle = "Game ka mathematical Return-to-Player (RTP %) set karein. House Edge = 100% − RTP%."
            )
        }
        item {
            RtpSliderCard("Global Default RTP", globalRtp, { globalRtp = it })
        }
        item {
            RtpSliderCard("Aviator / Crash Games RTP", aviatorRtp, { aviatorRtp = it })
        }
        item {
            RtpSliderCard("Color Parity / WinGo RTP", colorRtp, { colorRtp = it })
        }
        item {
            RtpSliderCard("Slots & Arcade RTP", slotsRtp, { slotsRtp = it })
        }
        item {
            RtpSliderCard("Live Casino / Table RTP", casinoRtp, { casinoRtp = it })
        }
        item {
            Button(
                onClick = {
                    onSave(
                        rtpCfg.copy(
                            globalRtpPercent = globalRtp.toDouble(),
                            aviatorRtpPercent = aviatorRtp.toDouble(),
                            colorParityRtpPercent = colorRtp.toDouble(),
                            slotsRtpPercent = slotsRtp.toDouble(),
                            liveCasinoRtpPercent = casinoRtp.toDouble()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ops_save_rtp_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("SAVE RTP SETTINGS", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun RtpSliderCard(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    val houseEdge = (100f - value).coerceAtLeast(0f)
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    text = String.format(Locale.US, "RTP %.1f%% • Edge %.1f%%", value, houseEdge),
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
            Slider(
                value = value,
                onValueChange = { onValueChange((kotlin.math.round(it * 10f) / 10f).coerceIn(70f, 99f)) },
                valueRange = 70f..99f,
                colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
            )
        }
    }
}

@Composable
private fun CrashAlgorithmSection(
    repository: GameRepository,
    rtpCfg: RtpAndRiskConfig,
    onSave: (RtpAndRiskConfig) -> Unit
) {
    val clientSeed by repository.pfClientSeed.collectAsState()
    val serverHash by repository.pfServerSeedHash.collectAsState()
    var mode by remember(rtpCfg) { mutableStateOf(rtpCfg.crashAlgorithmMode) }
    var capInput by remember(rtpCfg) { mutableStateOf(rtpCfg.crashMaxMultiplier.toInt().toString()) }
    var simSeed by remember { mutableStateOf("demo_server_seed_2026") }
    var simResults by remember { mutableStateOf<List<ProvablyFairEngine.SimulatedCrashRound>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Crash Algorithm",
                subtitle = "Crash Multiplier determine karne wala HMAC-SHA256 formula aur simulation."
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Algorithm Mode", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "PROVABLY_FAIR_HMAC" to "HMAC Fair",
                            "CONTROLLED_RTP" to "RTP Tuned",
                            "FIXED_ADMIN" to "Admin Fixed"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = mode == id,
                                onClick = { mode = id },
                                label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = capInput,
                        onValueChange = { capInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Max Multiplier Cap (2x – 10000x)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Formula: HMAC-SHA256(serverSeed, \"clientSeed:nonce:provider\") → 52-bit entropy (h). Instant 1.00x bust jab h % round(1/edge) == 0.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Active Server Hash: ${serverHash.take(24)}… • Aviator RTP: ${String.format(Locale.US, "%.1f%%", rtpCfg.aviatorRtpPercent)}",
                        color = NeonGreen,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Button(
                        onClick = {
                            val cap = (capInput.toDoubleOrNull() ?: 1000.0).coerceIn(2.0, 10_000.0)
                            onSave(rtpCfg.copy(crashAlgorithmMode = mode, crashMaxMultiplier = cap))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_save_crash_algo_btn")
                    ) {
                        Text("SAVE CRASH ALGORITHM", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("10-Round Deterministic Simulator", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = simSeed,
                        onValueChange = { simSeed = it },
                        label = { Text("Sample Server Seed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val cap = (capInput.toDoubleOrNull() ?: rtpCfg.crashMaxMultiplier).coerceIn(2.0, 10_000.0)
                            simResults = ProvablyFairEngine.simulateCrashBatch(
                                serverSeed = simSeed.ifBlank { "sample_seed" },
                                clientSeed = clientSeed.ifBlank { "client" },
                                startNonce = 1L,
                                count = 10,
                                rtpPercent = rtpCfg.aviatorRtpPercent,
                                maxMultiplier = cap
                            )
                        },
                        border = BorderStroke(1.dp, NeonGreen),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_simulate_crash_btn")
                    ) {
                        Text("SIMULATE 10 ROUNDS", color = NeonGreen, fontWeight = FontWeight.Bold)
                    }

                    if (simResults.isNotEmpty()) {
                        simResults.forEach { round ->
                            val multColor = when {
                                round.multiplier <= 1.05 -> NeonRed
                                round.multiplier >= 5.0 -> NeonGreen
                                else -> GoldLight
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Nonce #${round.nonce} (${round.hmacPrefix}…)",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = String.format(Locale.US, "%.2fx", round.multiplier),
                                    color = multColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProvablyFairAdminSection(
    repository: GameRepository,
    rtpCfg: RtpAndRiskConfig
) {
    val context = LocalContext.current
    val activeHash by repository.pfServerSeedHash.collectAsState()
    val clientSeed by repository.pfClientSeed.collectAsState()
    val nonce by repository.pfNonce.collectAsState()
    val lastRevealed by repository.pfLastRevealedServerSeed.collectAsState()
    val recentProofs by repository.pfRecentProofs.collectAsState()

    var verifyServerSeed by remember { mutableStateOf("") }
    var verifyClientSeed by remember(clientSeed) { mutableStateOf(clientSeed) }
    var verifyNonce by remember { mutableStateOf("1") }
    var verifyExpectedHash by remember { mutableStateOf("") }
    var verifyResult by remember { mutableStateOf<ProvablyFairVerificationResult?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Provably Fair Verifier",
                subtitle = "SHA-256 Server Seed Hash & HMAC-SHA256 se kisi bhi round ki nishpakshta verify karein."
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Active Server Seed Hash (SHA-256)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(activeHash, color = NeonGreen, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("Client Seed: $clientSeed • Nonce: $nonce", color = TextSecondary, fontSize = 11.sp)
                    if (!lastRevealed.isNullOrBlank()) {
                        Text("Last Revealed Seed: $lastRevealed", color = GoldLight, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val revealed = repository.rotateProvablyFairServerSeed()
                            verifyServerSeed = revealed
                            verifyExpectedHash = ProvablyFairEngine.sha256(revealed)
                            Toast.makeText(context, "New seed generated & previous seed revealed!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_rotate_seed_btn")
                    ) {
                        Text("ROTATE SERVER SEED", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verify Any Round", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = verifyServerSeed,
                        onValueChange = { verifyServerSeed = it.trim() },
                        label = { Text("Revealed Server Seed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = verifyClientSeed,
                        onValueChange = { verifyClientSeed = it.trim() },
                        label = { Text("Client Seed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = verifyNonce,
                        onValueChange = { verifyNonce = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Nonce") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = verifyExpectedHash,
                        onValueChange = { verifyExpectedHash = it.trim() },
                        label = { Text("Expected SHA-256 Hash") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (verifyServerSeed.isBlank()) {
                                Toast.makeText(context, "Enter revealed server seed first", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            verifyResult = ProvablyFairEngine.verifyRound(
                                serverSeed = verifyServerSeed,
                                clientSeed = verifyClientSeed,
                                nonce = verifyNonce.toLongOrNull() ?: 1L,
                                expectedServerHash = verifyExpectedHash
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_verify_pf_btn")
                    ) {
                        Text("VERIFY ROUND FAIRNESS", color = DarkBackground, fontWeight = FontWeight.Black)
                    }

                    verifyResult?.let { res ->
                        val ok = res.isServerHashValid
                        Surface(
                            color = (if (ok) NeonGreen else NeonRed).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (ok) NeonGreen else NeonRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (ok) "✅ VERIFIED — Hash Matches!" else "❌ HASH MISMATCH",
                                    color = if (ok) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Crash Multiplier: ${String.format(Locale.US, "%.2fx", res.aviatorCrashMultiplier)} • Roulette Pocket: ${res.roulettePocket} • Roll: ${res.normalizedRoll}",
                                    color = TextPrimary,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "HMAC: ${res.computedHmacHex.take(28)}…",
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
        if (recentProofs.isNotEmpty()) {
            item {
                Text("Recent Proofs (${recentProofs.size})", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            items(recentProofs.take(10)) { proof ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${proof.gameName} • #${proof.nonce}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(proof.summaryOutcome, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            onClick = {
                                verifyServerSeed = proof.serverSeed
                                verifyClientSeed = proof.clientSeed
                                verifyNonce = proof.nonce.toString()
                                verifyExpectedHash = proof.serverSeedHash
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("LOAD", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiskManagementSection(
    risk: com.example.util.RiskSnapshot,
    rtpCfg: RtpAndRiskConfig,
    onSaveThresholds: (RtpAndRiskConfig) -> Unit
) {
    var highWithdrawInput by remember(rtpCfg) { mutableStateOf(rtpCfg.highWithdrawalAlertAmount.toInt().toString()) }
    var highDepositInput by remember(rtpCfg) { mutableStateOf(rtpCfg.highDepositAlertAmount.toInt().toString()) }
    var winRatioInput by remember(rtpCfg) { mutableStateOf(String.format(Locale.US, "%.2f", rtpCfg.abnormalWinRatioThreshold)) }
    var maxPendingInput by remember(rtpCfg) { mutableStateOf(rtpCfg.maxPendingWithdrawalsAlertCount.toString()) }

    val riskColor = when (risk.riskLevelLabel) {
        "HIGH" -> NeonRed
        "MODERATE" -> GoldLight
        else -> NeonGreen
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Risk Management (${risk.riskLevelLabel})",
                subtitle = "Company ka live financial exposure, wallet liability aur liquidity coverage.",
                accent = riskColor
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard("Wallet Liability", "₹${String.format(Locale.US, "%.0f", risk.totalWalletLiability)}", GoldLight, Modifier.weight(1f))
                OpsKpiCard("Pending Payout", "₹${String.format(Locale.US, "%.0f", risk.pendingWithdrawalExposure)} (${risk.pendingWithdrawalCount})", NeonRed, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard("Net Cashflow", "₹${String.format(Locale.US, "%.0f", risk.netHouseCashflow)}", if (risk.netHouseCashflow >= 0) NeonGreen else NeonRed, Modifier.weight(1f))
                OpsKpiCard("Coverage Ratio", String.format(Locale.US, "%.2fx", risk.liquidityCoverageRatio), NeonGreen, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard("Winnings Pool", "₹${String.format(Locale.US, "%.0f", risk.winningsWalletLiability)}", GoldPrimary, Modifier.weight(1f))
                OpsKpiCard("Max Single Payout", "₹${String.format(Locale.US, "%.0f", risk.maxSinglePendingWithdrawal)}", NeonRed, Modifier.weight(1f))
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Alert Thresholds", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(
                        value = highWithdrawInput,
                        onValueChange = { highWithdrawInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("High Withdrawal Alert (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = highDepositInput,
                        onValueChange = { highDepositInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("High Deposit Alert (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = winRatioInput,
                        onValueChange = { winRatioInput = it },
                        label = { Text("Abnormal Win Ratio Threshold (e.g. 1.35)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maxPendingInput,
                        onValueChange = { maxPendingInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Max Pending Withdrawals Alert Count") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveThresholds(
                                rtpCfg.copy(
                                    highWithdrawalAlertAmount = (highWithdrawInput.toDoubleOrNull() ?: 5000.0).coerceAtLeast(100.0),
                                    highDepositAlertAmount = (highDepositInput.toDoubleOrNull() ?: 25000.0).coerceAtLeast(100.0),
                                    abnormalWinRatioThreshold = (winRatioInput.toDoubleOrNull() ?: 1.35).coerceIn(1.05, 5.0),
                                    maxPendingWithdrawalsAlertCount = (maxPendingInput.toIntOrNull() ?: 5).coerceIn(1, 100)
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_save_risk_btn")
                    ) {
                        Text("SAVE RISK THRESHOLDS", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun FraudDetectionSection(
    alerts: List<FraudAlert>,
    onFreezeUser: (String, String) -> Unit,
    onUnfreezeUser: (String) -> Unit
) {
    val criticalCount = alerts.count { it.severity == FraudSeverity.CRITICAL }
    val highCount = alerts.count { it.severity == FraudSeverity.HIGH }
    val mediumCount = alerts.count { it.severity == FraudSeverity.MEDIUM }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Fraud Detection (${alerts.size} Flags)",
                subtitle = "Duplicate UTR, multi-account Bank/UPI collision, abnormal win ratio & repeated rejections."
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OpsKpiCard("Critical", "$criticalCount", NeonRed, Modifier.weight(1f))
                OpsKpiCard("High", "$highCount", GoldLight, Modifier.weight(1f))
                OpsKpiCard("Medium", "$mediumCount", NeonGreen, Modifier.weight(1f))
            }
        }
        if (alerts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "✅ Abhi koi suspicious activity detect nahi hui hai.",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
                val color = when (alert.severity) {
                    FraudSeverity.CRITICAL -> NeonRed
                    FraudSeverity.HIGH -> GoldLight
                    FraudSeverity.MEDIUM -> NeonGreen
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(alert.title, color = color, fontWeight = FontWeight.Black, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(alert.severity.label, color = color, fontWeight = FontWeight.Black, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text("${alert.playerName} (+91 ${alert.userMobile})", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(alert.description, color = TextSecondary, fontSize = 11.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (alert.isAlreadyFrozen) {
                                OutlinedButton(
                                    onClick = { onUnfreezeUser(alert.userMobile) },
                                    border = BorderStroke(1.dp, NeonGreen),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("UNFREEZE", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = { onFreezeUser(alert.userMobile, "Fraud Flag: ${alert.title}") },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("FREEZE ACCOUNT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
private fun FinancialReportsSection(
    transactions: List<TransactionRecord>,
    targetRtpPct: Double
) {
    var timeframe by remember { mutableStateOf(ReportTimeframe.TODAY) }
    val report = remember(transactions, timeframe, targetRtpPct) {
        AdminOperationsEngine.computeFinancialReport(transactions, timeframe, targetRtpPct)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Revenue & Statistics Reports",
                subtitle = "Live GGR (House Profit), Realized RTP %, Deposits, Withdrawals aur GST summary."
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportTimeframe.entries) { tf ->
                    FilterChip(
                        selected = timeframe == tf,
                        onClick = { timeframe = tf },
                        label = { Text(tf.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard(
                    "GGR (House Profit)",
                    "₹${String.format(Locale.US, "%.0f", report.grossGamingRevenue)}",
                    if (report.grossGamingRevenue >= 0) NeonGreen else NeonRed,
                    Modifier.weight(1f)
                )
                OpsKpiCard(
                    "Realized RTP",
                    String.format(Locale.US, "%.1f%% (Target %.1f%%)", report.realizedRtpPct, report.targetRtpPct),
                    GoldLight,
                    Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard("Approved Deposits", "₹${String.format(Locale.US, "%.0f", report.approvedDeposits)}", NeonGreen, Modifier.weight(1f))
                OpsKpiCard("Approved Withdrawals", "₹${String.format(Locale.US, "%.0f", report.approvedWithdrawals)}", NeonRed, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpsKpiCard("Total Bets (${report.betCount})", "₹${String.format(Locale.US, "%.0f", report.totalBets)}", GoldPrimary, Modifier.weight(1f))
                OpsKpiCard("GST Collected", "₹${String.format(Locale.US, "%.2f", report.totalGstCollected)}", NeonGreen, Modifier.weight(1f))
            }
        }
        item {
            Text(
                text = "Game-by-Game Breakdown (${report.gameBreakdown.size})",
                color = GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        if (report.gameBreakdown.isEmpty()) {
            item {
                Text("Selected timeframe me koi game bet records nahi hain.", color = TextSecondary, fontSize = 11.sp)
            }
        } else {
            items(report.gameBreakdown.take(20)) { row ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.gameName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                text = "Rounds: ${row.rounds} • Bet: ₹${String.format(Locale.US, "%.0f", row.totalBet)} • Won: ₹${String.format(Locale.US, "%.0f", row.totalWon)}",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.US, "RTP %.1f%%", row.realizedRtpPct),
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "P/L ₹${String.format(Locale.US, "%.0f", row.houseProfit)}",
                                color = if (row.houseProfit >= 0) NeonGreen else NeonRed,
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
private fun GameHistorySummarySection(
    repository: GameRepository,
    transactions: List<TransactionRecord>,
    onOpenStatement: () -> Unit
) {
    val crashHistory by repository.crashHistory.collectAsState()
    val recentGameTxns = remember(transactions) {
        transactions.filter { it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN }
            .sortedByDescending { it.timestamp }
            .take(30)
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Game History",
                subtitle = "Aviator recent crash points aur sabhi games ke latest round results."
            )
        }
        item {
            OutlinedButton(
                onClick = onOpenStatement,
                border = BorderStroke(1.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("OPEN FULL STATEMENT & EXPORT", color = GoldLight, fontWeight = FontWeight.Bold)
            }
        }
        if (crashHistory.isNotEmpty()) {
            item {
                Text("Recent Aviator Rounds", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(crashHistory.take(15)) { item ->
                        val c = when {
                            item.multiplier < 1.5 -> NeonRed
                            item.multiplier >= 5.0 -> NeonGreen
                            else -> GoldLight
                        }
                        Surface(
                            color = c.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, c.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", item.multiplier),
                                color = c,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        items(recentGameTxns, key = { it.id }) { txn ->
            val isWin = txn.type == TransactionType.GAME_WIN
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${AdminOperationsEngine.resolveGameLabel(txn)} • ${txn.userName}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(dateFmt.format(Date(txn.timestamp)), color = TextSecondary, fontSize = 10.sp)
                    }
                    Text(
                        text = "${if (isWin) "+" else "-"}₹${String.format(Locale.US, "%.0f", txn.amount)}",
                        color = if (isWin) NeonGreen else NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerQuickManagementSection(
    users: List<User>,
    onFreezeUser: (String, String) -> Unit,
    onUnfreezeUser: (String) -> Unit,
    onOpenFullUsersTab: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) users.take(25)
        else users.filter {
            it.name.lowercase().contains(q) || it.mobileNumber.contains(q) || it.email.lowercase().contains(q)
        }.take(25)
    }
    val frozenCount = remember(users) { users.count { it.isFrozen } }
    val totalBalance = remember(users) { users.sumOf { it.wallet.totalBalance } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Player Management",
                subtitle = "Quick account search, wallet overview & freeze/unfreeze controls."
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OpsKpiCard("Total Players", "${users.size}", GoldLight, Modifier.weight(1f))
                OpsKpiCard("Frozen", "$frozenCount", NeonRed, Modifier.weight(1f))
                OpsKpiCard("Wallets", "₹${String.format(Locale.US, "%.0f", totalBalance)}", NeonGreen, Modifier.weight(1f))
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenFullUsersTab,
                border = BorderStroke(1.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("OPEN FULL USERS MANAGER", color = GoldLight, fontWeight = FontWeight.Bold)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search name, mobile or Gmail") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.mobileNumber }) { user ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (user.isFrozen) NeonRed.copy(alpha = 0.5f) else DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.name.ifBlank { "Player" }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("+91 ${user.mobileNumber} • ₹${String.format(Locale.US, "%.0f", user.wallet.totalBalance)}", color = TextSecondary, fontSize = 10.sp)
                    }
                    if (user.isFrozen) {
                        OutlinedButton(
                            onClick = { onUnfreezeUser(user.mobileNumber) },
                            border = BorderStroke(1.dp, NeonGreen),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("UNFREEZE", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onFreezeUser(user.mobileNumber, "Admin review") },
                            border = BorderStroke(1.dp, NeonRed),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("FREEZE", color = NeonRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderCard(
    title: String,
    subtitle: String,
    accent: Color = GoldPrimary
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = accent, fontWeight = FontWeight.Black, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun OpsKpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
