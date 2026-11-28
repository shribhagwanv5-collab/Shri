package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.ui.theme.*
import com.example.util.StatementExportResult
import com.example.util.StatementExporter
import java.text.SimpleDateFormat
import java.util.*

private data class GameBetEntry(
    val id: String,
    val gameTag: String,
    val filterCategory: String,
    val details: String,
    val amount: Double,
    val isWin: Boolean,
    val statusLabel: String,
    val timestamp: Long
)

private fun resolveGameCategoryAndTag(text: String): Pair<String, String> {
    return when {
        text.contains("Hot Cricket", true) -> "AVIATOR" to "🏏 Hot Cricket"
        text.contains("TrainX", true) -> "AVIATOR" to "🚂 TrainX Crash"
        text.contains("CarX", true) -> "CRASH_SLOTS" to "🏁 CarX Nitro"
        text.contains("Tornado Roulette", true) -> "CASINO_CARDS" to "🌪️ Tornado Roulette"
        text.contains("Mini Roulette", true) -> "CASINO_CARDS" to "🎡 Mini Roulette"
        text.contains("Poker Roulette", true) -> "CASINO_CARDS" to "♠️ Poker Roulette"
        text.contains("Triple Chance", true) -> "CASINO_CARDS" to "🎯 Triple Chance"
        text.contains("Fish Prawn Crab", true) -> "CASINO_CARDS" to "🦀 Fish Prawn Crab 2"
        text.contains("Bicho", true) -> "CASINO_CARDS" to "🦁 Bicho 25"
        text.contains("Rollx Pro", true) || text.contains("Rollx Smart", true) -> "CRASH_SLOTS" to "🟢 Rollx Pro"
        text.contains("Royal Rummy", true) || text.contains("Rummy", true) -> "CASINO_CARDS" to "🃏 Royal Rummy"
        text.contains("Pool Champs", true) -> "SPORTS_LUDO" to "🎱 Pool Champs"
        text.contains("Snakes Numbers", true) || text.contains("Snakes & Ladders", true) -> "SPORTS_LUDO" to "🐍 Snakes Numbers"
        text.contains("Bingo Skill", true) -> "CASINO_CARDS" to "🔵 Bingo Skill"
        text.contains("Carrom", true) -> "SPORTS_LUDO" to "🎯 Carrom Striker"
        text.contains("Fruit Dart", true) -> "CRASH_SLOTS" to "🎯 Fruit Dart"
        text.contains("Speed Chess", true) -> "SPORTS_LUDO" to "♟️ Speed Chess"
        text.contains("Fruit Chop", true) -> "CRASH_SLOTS" to "🍍 Fruit Chop"
        text.contains("Block Puzzle", true) -> "CRASH_SLOTS" to "🧱 Block Puzzle"
        text.contains("Surfer Shark", true) -> "CRASH_SLOTS" to "🦈 Surfer Shark"
        text.contains("Aviator", true) -> "AVIATOR" to "✈️ Aviator Crash"
        text.contains("Teen Patti", true) -> "TEEN_PATTI" to "🃏 Teen Patti"
        text.contains("Parity", true) || text.contains("Color", true) -> "COLOR_WINGO" to "🎨 Color Prediction"
        text.contains("Big Small", true) || text.contains("Wingo", true) -> "COLOR_WINGO" to "🔢 Wingo 30s"
        text.contains("Dragon", true) || text.contains("Tiger", true) || text.contains("Bet on ", true) -> "CASINO_CARDS" to "🐉 Dragon vs Tiger"
        text.contains("Casino", true) -> "CASINO_CARDS" to "🎰 Live Casino"
        text.contains("Car", true) -> "SPORTS_LUDO" to "🏎️ Car Racing"
        text.contains("Cricket", true) || text.contains("Fantasy", true) -> "SPORTS_LUDO" to "🏏 Cricket Betting"
        text.contains("Ludo", true) -> "SPORTS_LUDO" to "🎲 Ludo 1v1"
        text.contains("Mine Island", true) -> "CRASH_SLOTS" to "🏝️ Mine Island"
        text.contains("Mines", true) -> "CRASH_SLOTS" to "💎 Mines Pro"
        text.contains("Balloon", true) -> "CRASH_SLOTS" to "🎈 SmartSoft Balloon"
        text.contains("Eagle", true) -> "CRASH_SLOTS" to "🦅 Golden Eagle"
        text.contains("Chicken", true) -> "CRASH_SLOTS" to "🐔 Chicken Road"
        text.contains("Fruit", true) -> "CRASH_SLOTS" to "🍉 Lucky Fruits"
        text.contains("Multi Hot", true) -> "CRASH_SLOTS" to "🔥 Multi Hot 5"
        text.contains("Fortune", true) -> "CRASH_SLOTS" to "🦾 Fortune Catch"
        text.contains("Rollx", true) || text.contains("Rolex", true) || text.contains("Spin", true) -> "CRASH_SLOTS" to "🎡 Spin & Rollx"
        else -> "OTHERS" to "🎮 Live Game"
    }
}

@Composable
fun AllGameHistoryScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val transactions by repository.transactions.collectAsState()
    val liveBets by repository.liveAviatorBets.collectAsState()

    var selectedGameFilter by remember { mutableStateOf("ALL") }
    var selectedOutcomeFilter by remember { mutableStateOf("ALL") } // "ALL", "WIN", "BET"
    var lastExport by remember { mutableStateOf<StatementExportResult?>(null) }

    val userMobile = currentUser?.mobileNumber ?: ""
    val userId = currentUser?.id ?: ""
    val userName = currentUser?.name ?: "Player"

    val gameTransactions = remember(transactions, userMobile) {
        transactions.filter {
            (it.userMobile == userMobile || it.userMobile.isEmpty()) &&
                (it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN)
        }
    }

    val allGameEntries = remember(gameTransactions, liveBets, userMobile, userId) {
        val entries = mutableListOf<GameBetEntry>()
        val seenKeys = mutableSetOf<String>()

        for (txn in gameTransactions) {
            val isWin = txn.type == TransactionType.GAME_WIN
            val rawInfo = "${txn.paymentMethod} ${txn.remarks}"
            val (cat, tag) = resolveGameCategoryAndTag(rawInfo)
            val detailText = txn.remarks.ifBlank { txn.paymentMethod }
                .removePrefix("Credited to winnings wallet: ")
            val row = GameBetEntry(
                id = txn.id,
                gameTag = tag,
                filterCategory = cat,
                details = detailText,
                amount = txn.amount,
                isWin = isWin,
                statusLabel = if (isWin) "WON" else "BET PLACED",
                timestamp = txn.timestamp
            )
            entries.add(row)
            seenKeys.add("${row.isWin}_${row.amount.toInt()}_${row.timestamp / 2000}")
        }

        // Also surface any real-player live bets not yet mirrored in transactions
        for (bet in liveBets) {
            if (bet.isRealPlayer && (bet.userMobile == userMobile || bet.userId == userId)) {
                val (cat, tag) = resolveGameCategoryAndTag("${bet.gameName} ${bet.betDetails}")
                val key = "false_${bet.amount.toInt()}_${bet.timestamp / 2000}"
                if (key !in seenKeys) {
                    val statusLbl = when (bet.status) {
                        "CASHED_OUT" -> "WON (${String.format(Locale.US, "%.2f", bet.cashedOutMultiplier ?: 1.0)}x)"
                        "CRASHED" -> "LOST / CRASHED"
                        else -> "ACTIVE ROUND"
                    }
                    entries.add(
                        GameBetEntry(
                            id = bet.betId,
                            gameTag = tag,
                            filterCategory = cat,
                            details = bet.betDetails.ifBlank { bet.gameName },
                            amount = if (bet.status == "CASHED_OUT" && (bet.winAmount ?: 0.0) > 0) bet.winAmount ?: bet.amount else bet.amount,
                            isWin = bet.status == "CASHED_OUT",
                            statusLabel = statusLbl,
                            timestamp = bet.timestamp
                        )
                    )
                }
            }
        }

        entries.sortedByDescending { it.timestamp }
    }

    val filteredEntries = remember(allGameEntries, selectedGameFilter, selectedOutcomeFilter) {
        allGameEntries.filter { entry ->
            val gameMatch = selectedGameFilter == "ALL" || entry.filterCategory == selectedGameFilter
            val outcomeMatch = when (selectedOutcomeFilter) {
                "WIN" -> entry.isWin
                "BET" -> !entry.isWin
                else -> true
            }
            gameMatch && outcomeMatch
        }
    }

    val totalBetAmount = remember(allGameEntries) {
        allGameEntries.filter { !it.isWin }.sumOf { it.amount }
    }
    val totalWonAmount = remember(allGameEntries) {
        allGameEntries.filter { it.isWin }.sumOf { it.amount }
    }
    val netProfit = totalWonAmount - totalBetAmount

    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Header
        Surface(color = DarkSurface, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("game_history_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "ALL GAME BETTING HISTORY",
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "सभी गेम्स की बेट और जीत का पूरा रिकॉर्ड",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${allGameEntries.size} Bets",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Dashboard Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.6f), RoyalBlue.copy(alpha = 0.6f)))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TOTAL STAKED (कुल दांव)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", totalBetAmount)}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("TOTAL WON (कुल जीत)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", totalWonAmount)}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("NET P&L", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${if (netProfit >= 0) "+" else "-"}₹${String.format(Locale.US, "%.2f", kotlin.math.abs(netProfit))}",
                                    color = if (netProfit >= 0) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = DarkBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val res = StatementExporter.generateAndSavePdfStatement(
                                        context = context,
                                        transactions = gameTransactions,
                                        userMobile = userMobile,
                                        userName = userName,
                                        userId = userId,
                                        typeFilter = "GAMES"
                                    )
                                    lastExport = res
                                    Toast.makeText(
                                        context,
                                        if (res.success) "✅ PDF Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DOWNLOAD PDF", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }

                            Button(
                                onClick = {
                                    val res = StatementExporter.generateAndSaveCsvStatement(
                                        context = context,
                                        transactions = gameTransactions,
                                        userMobile = userMobile,
                                        userName = userName,
                                        userId = userId,
                                        typeFilter = "GAMES"
                                    )
                                    lastExport = res
                                    Toast.makeText(
                                        context,
                                        if (res.success) "✅ CSV Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.TableView, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DOWNLOAD CSV", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }

                        if (lastExport?.success == true) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = NeonGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("✅ Saved: ${lastExport!!.fileName}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(lastExport!!.savedLocationLabel, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { StatementExporter.openExportedFile(context, lastExport!!) }) {
                                            Text("OPEN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        }
                                        TextButton(onClick = { StatementExporter.shareExportedFile(context, lastExport!!) }) {
                                            Text("SHARE", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Game Category Chips
            item {
                val categories = listOf(
                    "ALL" to "🎮 All Games",
                    "AVIATOR" to "✈️ Aviator",
                    "TEEN_PATTI" to "🃏 Teen Patti",
                    "COLOR_WINGO" to "🎨 Color / Wingo",
                    "CASINO_CARDS" to "🐉 Dragon & Casino",
                    "CRASH_SLOTS" to "💎 Mines / Slots",
                    "SPORTS_LUDO" to "🏏 Cricket / Ludo"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { (key, label) ->
                        val selected = selectedGameFilter == key
                        Surface(
                            color = if (selected) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                            modifier = Modifier.clickable { selectedGameFilter = key }
                        ) {
                            Text(
                                text = label,
                                color = if (selected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Outcome Filter Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "सभी (${allGameEntries.size})",
                        "WIN" to "🏆 जीते (${allGameEntries.count { it.isWin }})",
                        "BET" to "🎯 लगाए गए दांव (${allGameEntries.count { !it.isWin }})"
                    ).forEach { (key, label) ->
                        val selected = selectedOutcomeFilter == key
                        Surface(
                            color = if (selected) NeonGreen else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) NeonGreen else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedOutcomeFilter = key }
                        ) {
                            Text(
                                text = label,
                                color = if (selected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.SportsEsports, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "अभी कोई गेम बेटिंग रिकॉर्ड नहीं मिला",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Aviator, Teen Patti, Wingo, Dragon vs Tiger या कोई भी गेम खेलें — आपकी हर बेट और जीत यहाँ तुरंत दिखेगी।",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredEntries, key = { "${it.id}_${it.timestamp}_${it.isWin}" }) { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (entry.isWin) NeonGreen.copy(alpha = 0.45f) else DarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = if (entry.isWin) NeonGreen.copy(alpha = 0.18f) else GoldPrimary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = entry.gameTag,
                                            color = if (entry.isWin) NeonGreen else GoldLight,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = entry.id.take(12),
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = entry.details,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = sdf.format(Date(entry.timestamp)),
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (entry.isWin) "+" else "-"}₹${String.format(Locale.US, "%.2f", entry.amount)}",
                                    color = if (entry.isWin) NeonGreen else TextGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = if (entry.isWin) NeonGreen.copy(alpha = 0.2f) else DarkCardSurface,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = entry.statusLabel,
                                        color = if (entry.isWin) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
