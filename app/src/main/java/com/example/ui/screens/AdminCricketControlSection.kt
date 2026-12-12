package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.AdminCricketMarket
import com.example.model.AdminCricketMatch
import com.example.model.CricketBallOutcome
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun AdminCricketControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AdminCricketBallControlCard(repository = repository, config = config)
        }
        item {
            AdminCricketMatchManagerSection(repository = repository, config = config)
        }
    }
}

@Composable
fun AdminCricketBallControlCard(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🏏 LIVE CRICKET BETTING (BALL-BY-BALL)", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 14.sp)
                Switch(
                    checked = config.isCricketBettingEnabled,
                    onCheckedChange = { repository.toggleNewGame("cricket", it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("खिलाड़ी जीतेगा कि हारेगा? (Cricket Ball Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            val cricMode = config.cricketOutcomeMode.ifBlank { if (config.cricketPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        repository.setCricketOutcomeMode("PLAYER_WIN")
                        Toast.makeText(context, "✅ Cricket: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                    border = if (cricMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                ) {
                    Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cricMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                }
                Button(
                    onClick = {
                        repository.setCricketOutcomeMode("HOUSE_WIN")
                        Toast.makeText(context, "❌ Cricket: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                    border = if (cricMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                ) {
                    Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cricMode == "HOUSE_WIN") Color.White else TextPrimary)
                }
                Button(
                    onClick = {
                        repository.setCricketOutcomeMode("FAIR")
                        Toast.makeText(context, "⚖️ Cricket: FAIR Delivery", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                    border = if (cricMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                ) {
                    Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Force Next Delivery Ball Outcome:", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { repository.setCricketBallOverride(CricketBallOutcome.SIX) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.SIX) NeonGreen else DarkSurfaceVariant),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Force 6", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { repository.setCricketBallOverride(CricketBallOutcome.FOUR) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.FOUR) GoldPrimary else DarkSurfaceVariant),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Force 4", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { repository.setCricketBallOverride(CricketBallOutcome.WICKET) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.WICKET) NeonRed else DarkSurfaceVariant),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Wicket", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { repository.setCricketBallOverride(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == null) RoyalBlue else DarkSurfaceVariant),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Fair", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AdminCricketMatchManagerSection(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    val cricketBets by repository.cricketMatchBets.collectAsState()
    var editingMatch by remember { mutableStateOf<AdminCricketMatch?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SportsCricket, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "🏏 CRICKET MATCHES & ODDS MANAGER",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Naye Match, Teams, Live Score, Market Options & Odds yahan se Add / Change / Settle karein",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        editingMatch = null
                        showEditorDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_add_cricket_match_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Cricket Match", tint = DarkBackground, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ADD CRICKET MATCH / BETTING OPTION", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }

        config.cricketMatches.forEach { match ->
            val matchBets = cricketBets.filter { it.matchId == match.id }
            val openBets = matchBets.filter { it.status == "OPEN" }
            val openStake = openBets.sumOf { it.amount }
            val statusColor = when (match.status) {
                "OPEN" -> NeonGreen
                "LOCKED" -> GoldPrimary
                else -> RoyalBlue
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_cricket_match_card_${match.id}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(match.league, color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("${match.teamA} vs ${match.teamB}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black)
                            Text("${match.scoreA}  •  ${match.scoreB}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, statusColor)
                            ) {
                                Text(
                                    text = match.status,
                                    color = statusColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Live Dav: ₹${openStake.toInt()} (${openBets.size})",
                                color = GoldCream,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Action Bar: Edit | Lock/Open | Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                editingMatch = match
                                showEditorDialog = true
                            },
                            border = BorderStroke(1.dp, GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_edit_cricket_match_${match.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Match", tint = GoldPrimary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit / Odds", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        val nextStatus = if (match.status == "OPEN") "LOCKED" else "OPEN"
                        OutlinedButton(
                            onClick = {
                                repository.adminUpdateCricketMatchStatus(match.id, nextStatus)
                                Toast.makeText(context, "Match status -> $nextStatus", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, if (match.status == "OPEN") GoldPrimary else NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_toggle_cricket_lock_${match.id}")
                        ) {
                            Icon(
                                imageVector = if (match.status == "OPEN") Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Lock or Open Match",
                                tint = if (match.status == "OPEN") GoldPrimary else NeonGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (match.status == "OPEN") "Lock Bet" else "Open Bet",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                repository.adminDeleteCricketMatch(match.id)
                                Toast.makeText(context, "Match deleted", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_delete_cricket_match_${match.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Match", tint = NeonRed, modifier = Modifier.size(16.dp))
                        }
                    }

                    // Market Options (Tap to Suspend / Resume)
                    Text("Options (Tap to Suspend/Resume):", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(match.markets, key = { it.id }) { opt ->
                            Surface(
                                color = if (opt.isSuspended) NeonRed.copy(alpha = 0.16f) else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (opt.isSuspended) NeonRed else EmeraldAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        repository.adminToggleCricketMarketSuspended(match.id, opt.id, !opt.isSuspended)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = opt.label,
                                        color = if (opt.isSuspended) NeonRed else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = if (opt.isSuspended) "SUSP" else "${opt.odds}x",
                                        color = if (opt.isSuspended) NeonRed else NeonGreen,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    // Declare Result / Settle Winners
                    if (match.status != "SETTLED") {
                        Text("🏆 Declare Result & Pay Winners:", color = GoldLight, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(match.markets, key = { "settle_${it.id}" }) { opt ->
                                Button(
                                    onClick = {
                                        val count = repository.adminSettleCricketMatch(match.id, opt.id)
                                        Toast.makeText(
                                            context,
                                            "🏆 Settled: ${opt.label} ($count bets paid/closed)",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_settle_cricket_${match.id}_${opt.id}")
                                ) {
                                    Text("Win: ${opt.label}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        val refunded = repository.adminRefundCricketMatch(match.id)
                                        Toast.makeText(context, "↩️ Refunded $refunded bets", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, RoyalBlue),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_refund_cricket_${match.id}")
                                ) {
                                    Text("Refund All", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    } else if (match.winningMarketLabel.isNotBlank()) {
                        Surface(
                            color = RoyalBlue.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, RoyalBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🏆 Settled Winner: ${match.winningMarketLabel}",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Cricket Match Bets Feed
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, DarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "📊 LIVE CRICKET MATCH BETS (${cricketBets.size})",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                if (cricketBets.isEmpty()) {
                    Text("Abhi koi live cricket match dav nahi laga hai.", color = TextSecondary, fontSize = 11.sp)
                } else {
                    cricketBets.take(25).forEach { bet ->
                        val stColor = when (bet.status) {
                            "WON" -> NeonGreen
                            "LOST" -> NeonRed
                            "REFUNDED" -> RoyalBlue
                            else -> GoldLight
                        }
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, stColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bet.userName} (${bet.userId}) • +91 ${bet.userMobile}",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bet.matchTitle} -> ${bet.marketLabel} (${bet.odds}x)",
                                        color = GoldCream,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("₹${bet.amount.toInt()}", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    Text(
                                        text = when (bet.status) {
                                            "WON" -> "WON +₹${String.format(Locale.US, "%.0f", bet.payout)}"
                                            else -> "${bet.status} (₹${String.format(Locale.US, "%.0f", bet.potentialWin)})"
                                        },
                                        color = stColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        AdminCricketMatchEditorDialog(
            initial = editingMatch,
            onDismiss = { showEditorDialog = false },
            onSave = { savedMatch ->
                repository.adminUpsertCricketMatch(savedMatch)
                showEditorDialog = false
                Toast.makeText(
                    context,
                    "✅ Saved: ${savedMatch.teamA} vs ${savedMatch.teamB}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

private data class EditableMarketRow(
    val id: String,
    val label: String,
    val odds: String,
    val marketType: String,
    val isSuspended: Boolean
)

@Composable
private fun AdminCricketMatchEditorDialog(
    initial: AdminCricketMatch?,
    onDismiss: () -> Unit,
    onSave: (AdminCricketMatch) -> Unit
) {
    var league by remember(initial?.id) { mutableStateOf(initial?.league ?: "IPL / T20 Live") }
    var teamA by remember(initial?.id) { mutableStateOf(initial?.teamA ?: "") }
    var scoreA by remember(initial?.id) { mutableStateOf(initial?.scoreA ?: "0/0 (0.0)") }
    var teamB by remember(initial?.id) { mutableStateOf(initial?.teamB ?: "") }
    var scoreB by remember(initial?.id) { mutableStateOf(initial?.scoreB ?: "Yet to bat") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: "OPEN") }

    val marketRows = remember(initial?.id) {
        mutableStateListOf<EditableMarketRow>().apply {
            val seed = initial?.markets?.takeIf { it.isNotEmpty() } ?: listOf(
                AdminCricketMarket("opt_a_${System.currentTimeMillis()}", "Team A Win", "MATCH_WINNER", 1.90),
                AdminCricketMarket("opt_b_${System.currentTimeMillis() + 1}", "Team B Win", "MATCH_WINNER", 1.95)
            )
            seed.forEach { m ->
                add(
                    EditableMarketRow(
                        id = m.id,
                        label = m.label,
                        odds = m.odds.toString(),
                        marketType = m.marketType,
                        isSuspended = m.isSuspended
                    )
                )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = DarkSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, GoldPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) "➕ ADD CRICKET MATCH" else "✏️ EDIT CRICKET MATCH",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                OutlinedTextField(
                    value = league,
                    onValueChange = { league = it },
                    label = { Text("League / Tournament", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamA,
                        onValueChange = { teamA = it },
                        label = { Text("Team A", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scoreA,
                        onValueChange = { scoreA = it },
                        label = { Text("Score A", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamB,
                        onValueChange = { teamB = it },
                        label = { Text("Team B", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scoreB,
                        onValueChange = { scoreB = it },
                        label = { Text("Score B", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("OPEN", "LOCKED").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Betting Options & Odds:", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                marketRows.forEachIndexed { idx, row ->
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = row.label,
                                    onValueChange = { marketRows[idx] = row.copy(label = it) },
                                    label = { Text("Option Name", fontSize = 10.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.7f)
                                )
                                OutlinedTextField(
                                    value = row.odds,
                                    onValueChange = { v ->
                                        marketRows[idx] = row.copy(odds = v.filter { it.isDigit() || it == '.' })
                                    },
                                    label = { Text("Odds", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f)
                                )
                                if (marketRows.size > 1) {
                                    IconButton(
                                        onClick = { marketRows.removeAt(idx) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Option", tint = NeonRed)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("MATCH_WINNER", "SESSION_FANCY", "TOSS").forEach { mType ->
                                    FilterChip(
                                        selected = row.marketType == mType,
                                        onClick = { marketRows[idx] = row.copy(marketType = mType) },
                                        label = {
                                            Text(
                                                text = when (mType) {
                                                    "MATCH_WINNER" -> "Winner"
                                                    "SESSION_FANCY" -> "Session"
                                                    else -> "Toss"
                                                },
                                                fontSize = 10.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        marketRows.add(
                            EditableMarketRow(
                                id = "opt_${System.currentTimeMillis()}_${marketRows.size}",
                                label = "New Option ${marketRows.size + 1}",
                                odds = "1.90",
                                marketType = "SESSION_FANCY",
                                isSuspended = false
                            )
                        )
                    },
                    border = BorderStroke(1.dp, NeonGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Option", tint = NeonGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ADD BETTING OPTION", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel", color = TextPrimary)
                    }
                    Button(
                        onClick = {
                            val cleanA = teamA.trim().ifBlank { "Team A" }
                            val cleanB = teamB.trim().ifBlank { "Team B" }
                            val parsedMarkets = marketRows.mapNotNull { r ->
                                val lbl = r.label.trim()
                                if (lbl.isBlank()) null
                                else AdminCricketMarket(
                                    id = r.id,
                                    label = lbl,
                                    marketType = r.marketType,
                                    odds = (r.odds.toDoubleOrNull() ?: 1.90).coerceIn(1.05, 100.0),
                                    isSuspended = r.isSuspended
                                )
                            }
                            if (parsedMarkets.isNotEmpty()) {
                                onSave(
                                    AdminCricketMatch(
                                        id = initial?.id ?: "CRIC_${System.currentTimeMillis()}",
                                        league = league.trim().ifBlank { "T20 Live" },
                                        teamA = cleanA,
                                        teamB = cleanB,
                                        scoreA = scoreA.trim().ifBlank { "0/0 (0.0)" },
                                        scoreB = scoreB.trim().ifBlank { "Yet to bat" },
                                        status = status,
                                        winningMarketId = if (status == "SETTLED") initial?.winningMarketId.orEmpty() else "",
                                        winningMarketLabel = if (status == "SETTLED") initial?.winningMarketLabel.orEmpty() else "",
                                        markets = parsedMarkets,
                                        updatedAtMs = System.currentTimeMillis()
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_save_cricket_match_btn")
                    ) {
                        Text("SAVE MATCH", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
