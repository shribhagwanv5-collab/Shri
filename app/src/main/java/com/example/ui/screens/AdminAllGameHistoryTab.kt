package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.model.TransactionType
import com.example.ui.theme.*
import com.example.util.StatementExportResult
import com.example.util.StatementExporter
import java.text.SimpleDateFormat
import java.util.*

private data class AdminGameHistoryRow(
    val id: String,
    val playerName: String,
    val playerMobile: String,
    val gameTag: String,
    val filterCategory: String,
    val details: String,
    val amount: Double,
    val isWin: Boolean,
    val statusBadge: String,
    val isRealPlayer: Boolean,
    val timestamp: Long
)

private data class PlayerGameSummary(
    val playerMobile: String,
    val playerName: String,
    val gameId: String,
    val gamesPlayedCounts: List<Pair<String, Int>>,
    val totalRounds: Int,
    val totalBet: Double,
    val totalWon: Double,
    val lastPlayedAt: Long
)

private fun adminResolveGameCategoryAndTag(text: String): Pair<String, String> {
    return when {
        text.contains("Hot Cricket", true) -> "AVIATOR" to "🏏 Hot Cricket"
        text.contains("Exchange Cricket", true) || text.contains("Winfix Exchange", true) -> "SPORTS_LUDO" to "🏏 Exchange Cricket"
        text.contains("Crash Duel", true) -> "AVIATOR" to "⚔️ Crash Duel X"
        text.contains("TrainX", true) -> "AVIATOR" to "🚂 TrainX Crash"
        text.contains("JetX", true) -> "AVIATOR" to "🛩️ JetX"
        text.contains("Spaceman", true) -> "AVIATOR" to "🚀 Spaceman"
        text.contains("Aviator", true) -> "AVIATOR" to "✈️ Aviator"
        text.contains("CarX", true) -> "CRASH_SLOTS" to "🏁 CarX"
        text.contains("Moto Racing", true) -> "SPORTS_LUDO" to "🏍️ Moto Racing"
        text.contains("Tornado Roulette", true) -> "CASINO_CARDS" to "🌪️ Tornado Roulette"
        text.contains("Mini Roulette", true) -> "CASINO_CARDS" to "🎡 Mini Roulette"
        text.contains("Poker Roulette", true) -> "CASINO_CARDS" to "♠️ Poker Roulette"
        text.contains("Triple Chance", true) -> "CASINO_CARDS" to "🎯 Triple Chance"
        text.contains("Fish Prawn Crab", true) -> "CASINO_CARDS" to "🦀 Fish Prawn Crab"
        text.contains("Bicho", true) -> "CASINO_CARDS" to "🦁 Bicho 25"
        text.contains("Rollx Pro", true) || text.contains("Rollx Smart", true) -> "CRASH_SLOTS" to "🟢 Rollx Pro"
        text.contains("Limbo", true) -> "CRASH_SLOTS" to "📈 Limbo 91"
        text.contains("Plinko", true) -> "CRASH_SLOTS" to "🔵 Plinko 91"
        text.contains("Dice 91", true) || text.contains("Dice", true) -> "CRASH_SLOTS" to "🎲 Dice 91"
        text.contains("HiLo", true) -> "CASINO_CARDS" to "↕️ HiLo"
        text.contains("Goal", true) -> "SPORTS_LUDO" to "⚽ Goal"
        text.contains("Tower", true) -> "CRASH_SLOTS" to "🗼 Tower"
        text.contains("Mega Fishing", true) || text.contains("Fishing", true) -> "CRASH_SLOTS" to "🎣 Mega Fishing"
        text.contains("Keno", true) -> "COLOR_WINGO" to "🔢 Keno"
        text.contains("7 Up", true) || text.contains("7Up", true) -> "CASINO_CARDS" to "7️⃣ 7 Up Down"
        text.contains("Jhandi Munda", true) -> "CASINO_CARDS" to "🚩 Jhandi Munda"
        text.contains("Coin Flip", true) -> "CRASH_SLOTS" to "🪙 Coin Flip"
        text.contains("Andar Bahar", true) -> "CASINO_CARDS" to "🃏 Andar Bahar"
        text.contains("Lucky 7", true) || text.contains("Lucky7", true) -> "CASINO_CARDS" to "🍀 Lucky 7"
        text.contains("32 Cards", true) -> "CASINO_CARDS" to "🃏 32 Cards"
        text.contains("AAA", true) -> "CASINO_CARDS" to "🅰️ Amar Akbar Anthony"
        text.contains("Worli", true) || text.contains("Matka", true) -> "COLOR_WINGO" to "🔢 Worli Matka"
        text.contains("Baccarat", true) -> "CASINO_CARDS" to "🎴 Baccarat"
        text.contains("Blackjack", true) -> "CASINO_CARDS" to "🂡 Blackjack 21"
        text.contains("Texas", true) || text.contains("Hold'em", true) || text.contains("Poker", true) -> "CASINO_CARDS" to "♠️ Texas Hold'em"
        text.contains("K3", true) -> "COLOR_WINGO" to "🎲 K3 Lottery"
        text.contains("5D", true) -> "COLOR_WINGO" to "🎰 5D Lottery"
        text.contains("TRX", true) -> "COLOR_WINGO" to "💎 TRX Win"
        text.contains("Vortex", true) -> "CRASH_SLOTS" to "🌀 Vortex"
        text.contains("Rummy", true) -> "CASINO_CARDS" to "🃏 Royal Rummy"
        text.contains("Carrom", true) -> "SPORTS_LUDO" to "🎯 Carrom"
        text.contains("Pool", true) -> "SPORTS_LUDO" to "🎱 Pool Champs"
        text.contains("Chess", true) -> "SPORTS_LUDO" to "♟️ Speed Chess"
        text.contains("Fruit Dart", true) -> "CRASH_SLOTS" to "🎯 Fruit Dart"
        text.contains("Fruit Chop", true) -> "CRASH_SLOTS" to "🍍 Fruit Chop"
        text.contains("Block Puzzle", true) -> "CRASH_SLOTS" to "🧱 Block Puzzle"
        text.contains("Surfer Shark", true) -> "CRASH_SLOTS" to "🦈 Surfer Shark"
        text.contains("Bingo", true) -> "CASINO_CARDS" to "🔵 Bingo Skill"
        text.contains("Snakes", true) -> "SPORTS_LUDO" to "🐍 Snakes Numbers"
        text.contains("DragonGems", true) || text.contains("Dragon Gems", true) -> "CRASH_SLOTS" to "🐉 Dragon Gems"
        text.contains("Teen Patti", true) || text.contains("TP 2020", true) -> "TEEN_PATTI" to "🃏 Teen Patti"
        text.contains("Parity", true) || text.contains("Color", true) -> "COLOR_WINGO" to "🎨 Color Parity"
        text.contains("Big Small", true) || text.contains("Wingo", true) -> "COLOR_WINGO" to "🔢 Wingo 30s"
        text.contains("Dragon", true) || text.contains("Tiger", true) || text.contains("Bet on ", true) -> "CASINO_CARDS" to "🐉 Dragon Tiger"
        text.contains("Casino", true) -> "CASINO_CARDS" to "🎰 Live Casino"
        text.contains("Car", true) -> "SPORTS_LUDO" to "🏎️ Car Racing"
        text.contains("Cricket", true) || text.contains("Fantasy", true) -> "SPORTS_LUDO" to "🏏 Cricket/Fantasy"
        text.contains("Ludo", true) -> "SPORTS_LUDO" to "🎲 Ludo 1v1"
        text.contains("Mine Island", true) -> "CRASH_SLOTS" to "🏝️ Mine Island"
        text.contains("Mines", true) -> "CRASH_SLOTS" to "💎 Mines Pro"
        text.contains("Balloon", true) -> "CRASH_SLOTS" to "🎈 Balloon X"
        text.contains("Eagle", true) -> "CRASH_SLOTS" to "🦅 Golden Eagle"
        text.contains("Chicken", true) -> "CRASH_SLOTS" to "🐔 Chicken Road"
        text.contains("Fruit", true) -> "CRASH_SLOTS" to "🍉 Lucky Fruits"
        text.contains("Multi Hot", true) -> "CRASH_SLOTS" to "🔥 Multi Hot 5"
        text.contains("Fortune", true) -> "CRASH_SLOTS" to "🦾 Fortune Catch"
        text.contains("Rollx", true) || text.contains("Rolex", true) || text.contains("Spin", true) -> "CRASH_SLOTS" to "🎡 Spin & Rollx"
        else -> "OTHERS" to "🎮 Live Game"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAllGameHistoryTab(
    repository: GameRepository,
    initialSearchQuery: String = ""
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val transactions by repository.transactions.collectAsState()
    val liveBets by repository.liveAviatorBets.collectAsState()
    val allUsers by repository.allUsers.collectAsState()

    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    var viewMode by remember { mutableStateOf(if (initialSearchQuery.isNotBlank()) "ROUNDS" else "PLAYERS") } // "PLAYERS" | "ROUNDS"
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedStatus by remember { mutableStateOf("ALL") } // "ALL", "WIN", "BET"
    var lastExport by remember { mutableStateOf<StatementExportResult?>(null) }

    LaunchedEffect(initialSearchQuery) {
        if (initialSearchQuery.isNotBlank()) {
            searchQuery = initialSearchQuery
            viewMode = "ROUNDS"
        }
    }

    val allGameTxns = remember(transactions) {
        transactions.filter { it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN }
    }

    val userIdByMobile = remember(allUsers) {
        allUsers.associate { it.mobileNumber to it.id }
    }
    val userNameByMobile = remember(allUsers) {
        allUsers.associate { it.mobileNumber to it.name }
    }

    val mergedRows = remember(allGameTxns, liveBets, userNameByMobile) {
        val list = mutableListOf<AdminGameHistoryRow>()
        val seenKeys = mutableSetOf<String>()

        for (txn in allGameTxns) {
            val isWin = txn.type == TransactionType.GAME_WIN
            val (cat, tag) = adminResolveGameCategoryAndTag("${txn.paymentMethod} ${txn.remarks}")
            val detailText = txn.remarks.ifBlank { txn.paymentMethod }
                .removePrefix("Credited to winnings wallet: ")
            val resolvedName = txn.userName.takeIf { it.isNotBlank() }
                ?: userNameByMobile[txn.userMobile]?.takeIf { it.isNotBlank() }
                ?: "Player"
            list.add(
                AdminGameHistoryRow(
                    id = txn.id,
                    playerName = resolvedName,
                    playerMobile = txn.userMobile,
                    gameTag = tag,
                    filterCategory = cat,
                    details = detailText,
                    amount = txn.amount,
                    isWin = isWin,
                    statusBadge = if (isWin) "WON" else "BET PLACED",
                    isRealPlayer = true,
                    timestamp = txn.timestamp
                )
            )
            seenKeys.add("${txn.userMobile}_${isWin}_${txn.amount.toInt()}_${txn.timestamp / 2000}")
        }

        for (bet in liveBets) {
            val (cat, tag) = adminResolveGameCategoryAndTag("${bet.gameName} ${bet.betDetails}")
            val isWin = bet.status == "CASHED_OUT" || bet.status == "WON"
            val key = "${bet.userMobile}_${isWin}_${bet.amount.toInt()}_${bet.timestamp / 2000}"
            if (key !in seenKeys) {
                val badge = when (bet.status) {
                    "CASHED_OUT", "WON" -> "WON (${String.format(Locale.US, "%.2f", bet.cashedOutMultiplier ?: 1.0)}x)"
                    "CRASHED", "LOST" -> "CRASHED"
                    "QUEUED" -> "QUEUED NEXT"
                    else -> "ACTIVE"
                }
                list.add(
                    AdminGameHistoryRow(
                        id = bet.betId,
                        playerName = bet.userName,
                        playerMobile = bet.userMobile,
                        gameTag = tag,
                        filterCategory = cat,
                        details = bet.betDetails.ifBlank { bet.gameName },
                        amount = if (isWin && bet.winAmount > 0.0) bet.winAmount else bet.amount,
                        isWin = isWin,
                        statusBadge = badge,
                        isRealPlayer = bet.isRealPlayer,
                        timestamp = bet.timestamp
                    )
                )
            }
        }

        list.sortedByDescending { it.timestamp }
    }

    val playerSummaries = remember(mergedRows, userIdByMobile, userNameByMobile, searchQuery, selectedCategory) {
        val q = searchQuery.trim()
        val scopedRows = mergedRows.filter { row ->
            val realMatch = row.isRealPlayer
            val catMatch = selectedCategory == "ALL" || row.filterCategory == selectedCategory
            realMatch && catMatch
        }
        scopedRows
            .groupBy { it.playerMobile.ifBlank { it.playerName } }
            .map { (mobileKey, rows) ->
                val gameCounts = rows.groupingBy { it.gameTag }.eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
                val sample = rows.first()
                val resolvedMobile = sample.playerMobile
                PlayerGameSummary(
                    playerMobile = resolvedMobile,
                    playerName = userNameByMobile[resolvedMobile]?.takeIf { it.isNotBlank() } ?: sample.playerName,
                    gameId = userIdByMobile[resolvedMobile].orEmpty(),
                    gamesPlayedCounts = gameCounts,
                    totalRounds = rows.count { !it.isWin },
                    totalBet = rows.filter { !it.isWin }.sumOf { it.amount },
                    totalWon = rows.filter { it.isWin }.sumOf { it.amount },
                    lastPlayedAt = rows.maxOfOrNull { it.timestamp } ?: 0L
                )
            }
            .filter { summary ->
                if (q.isEmpty()) true else {
                    summary.playerName.contains(q, true) ||
                        summary.playerMobile.contains(q, true) ||
                        summary.gameId.contains(q, true) ||
                        summary.gamesPlayedCounts.any { it.first.contains(q, true) }
                }
            }
            .sortedByDescending { it.lastPlayedAt }
    }

    val filteredRows = remember(mergedRows, searchQuery, selectedCategory, selectedStatus, userIdByMobile) {
        val q = searchQuery.trim()
        mergedRows.filter { row ->
            val catMatch = selectedCategory == "ALL" || row.filterCategory == selectedCategory
            val statusMatch = when (selectedStatus) {
                "WIN" -> row.isWin
                "BET" -> !row.isWin
                else -> true
            }
            val qMatch = if (q.isEmpty()) true else {
                val gameId = userIdByMobile[row.playerMobile] ?: ""
                row.playerName.contains(q, true) ||
                    row.playerMobile.contains(q, true) ||
                    gameId.contains(q, true) ||
                    row.gameTag.contains(q, true) ||
                    row.details.contains(q, true)
            }
            catMatch && statusMatch && qMatch
        }
    }

    val totalBetAmt = remember(mergedRows) { mergedRows.filter { !it.isWin }.sumOf { it.amount } }
    val totalWinAmt = remember(mergedRows) { mergedRows.filter { it.isWin }.sumOf { it.amount } }
    val houseNet = totalBetAmt - totalWinAmt
    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.US) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("admin_all_game_history_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header KPI & Export Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(GoldPrimary, NeonGreen.copy(alpha = 0.6f)))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PLAYER GAME HISTORY",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Kaun sa player kaun sa game khela — live bet, win aur P&L report",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${playerSummaries.size} Players",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TOTAL WAGERED", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format(Locale.US, "%.2f", totalBetAmt)}", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PLAYER WON", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format(Locale.US, "%.2f", totalWinAmt)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("HOUSE P&L", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${if (houseNet >= 0) "+" else "-"}₹${String.format(Locale.US, "%.2f", kotlin.math.abs(houseNet))}",
                                color = if (houseNet >= 0) NeonGreen else NeonRed,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val res = StatementExporter.generateAndSavePdfStatement(
                                    context = context,
                                    transactions = allGameTxns,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "Master Admin Report",
                                    userId = "ADMIN",
                                    typeFilter = "GAMES"
                                )
                                lastExport = res
                                Toast.makeText(
                                    context,
                                    if (res.success) "✅ Admin PDF Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ADMIN PDF", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                val res = StatementExporter.generateAndSaveCsvStatement(
                                    context = context,
                                    transactions = allGameTxns,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "Master Admin Report",
                                    userId = "ADMIN",
                                    typeFilter = "GAMES"
                                )
                                lastExport = res
                                Toast.makeText(
                                    context,
                                    if (res.success) "✅ Admin CSV Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = "Export CSV", tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ADMIN CSV", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "✅ ${lastExport!!.fileName}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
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

        // View Mode Switch: Player-wise Summary vs All Rounds Feed
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "PLAYERS" to "👤 Player-wise (${playerSummaries.size})",
                    "ROUNDS" to "📜 All Rounds (${filteredRows.size})"
                ).forEach { (key, label) ->
                    val selected = viewMode == key
                    Surface(
                        color = if (selected) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable { viewMode = key }
                            .testTag("game_history_mode_$key")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                            Text(
                                text = label,
                                color = if (selected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Player / Game Search Input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Player Name, Mobile, Game ID or Game...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = GoldPrimary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear Search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = DarkBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_game_history_search")
            )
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
                    val selected = selectedCategory == key
                    Surface(
                        color = if (selected) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { selectedCategory = key }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = label,
                                color = if (selected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        if (viewMode == "PLAYERS") {
            if (playerSummaries.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.SportsEsports, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Abhi koi player game history nahi hai", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Jaise hi koi player koi bhi game khelega, uska naam aur khele gaye games yahan dikhenge.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(playerSummaries, key = { it.playerMobile.ifBlank { it.playerName } }) { summary ->
                    val playerNet = summary.totalWon - summary.totalBet
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_game_summary_${summary.playerMobile}")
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary.playerName,
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = buildString {
                                            if (summary.playerMobile.isNotBlank()) append("+91 ${summary.playerMobile}")
                                            if (summary.gameId.isNotBlank()) append(" • ID: ${summary.gameId}")
                                        },
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (playerNet >= 0) "+" else "-"}₹${String.format(Locale.US, "%.0f", kotlin.math.abs(playerNet))}",
                                        color = if (playerNet >= 0) NeonGreen else NeonRed,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "Net P&L • ${summary.totalRounds} Bets",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Text(
                                text = "Games Played:",
                                color = TextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                summary.gamesPlayedCounts.forEach { (gameLabel, count) ->
                                    Surface(
                                        color = Color(0xFF231B36),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.8.dp, GoldPrimary.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "$gameLabel ($count)",
                                            color = GoldLight,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Bet: ₹${String.format(Locale.US, "%.0f", summary.totalBet)} | Won: ₹${String.format(Locale.US, "%.0f", summary.totalWon)}",
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Last played: ${sdf.format(Date(summary.lastPlayedAt))}",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Button(
                                    onClick = {
                                        searchQuery = summary.playerMobile.ifBlank { summary.playerName }
                                        viewMode = "ROUNDS"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("View Rounds", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Outcome Filter Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All (${mergedRows.size})",
                        "WIN" to "🏆 Won (${mergedRows.count { it.isWin }})",
                        "BET" to "🎯 Bet/Loss (${mergedRows.count { !it.isWin }})"
                    ).forEach { (key, label) ->
                        val selected = selectedStatus == key
                        Surface(
                            color = if (selected) NeonGreen else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) NeonGreen else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { selectedStatus = key }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    color = if (selected) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (filteredRows.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Koi betting record nahi mila", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Jaise hi koi player kisi bhi game me bet lagayega, live history yahan dikhegi.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredRows.take(250), key = { "${it.id}_${it.timestamp}_${it.isWin}" }) { row ->
                    val gid = userIdByMobile[row.playerMobile]
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (row.isWin) NeonGreen.copy(alpha = 0.5f) else DarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (row.isRealPlayer) {
                                        Surface(
                                            color = NeonRed,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.padding(end = 6.dp)
                                        ) {
                                            Text(
                                                text = "REAL",
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = row.playerName,
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.playerMobile.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "+91 ${row.playerMobile}",
                                            color = TextSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = Color(0xFF2B1D3A),
                                        shape = RoundedCornerShape(5.dp),
                                        border = BorderStroke(0.8.dp, GoldPrimary.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = row.gameTag,
                                            color = GoldLight,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (!gid.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ID: $gid", color = TextMuted, fontSize = 10.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = row.details,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sdf.format(Date(row.timestamp)),
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (row.isWin) "+" else "-"}₹${String.format(Locale.US, "%.2f", row.amount)}",
                                    color = if (row.isWin) NeonGreen else TextGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = if (row.isWin) NeonGreen.copy(alpha = 0.18f) else DarkCardSurface,
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        text = row.statusBadge,
                                        color = if (row.isWin) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
