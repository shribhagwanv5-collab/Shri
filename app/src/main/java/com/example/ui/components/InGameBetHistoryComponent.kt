package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppScreen
import com.example.model.AviatorLiveBetRecord
import com.example.model.TransactionRecord
import com.example.model.TransactionType
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

val LocalOpenAllGameHistory = compositionLocalOf<(() -> Unit)?> { null }

data class InGameBetChanceItem(
    val id: String,
    val details: String,
    val amount: Double,
    val isWin: Boolean,
    val statusBadge: String,
    val timestamp: Long
)

fun matchesGameScreen(screen: AppScreen, rawText: String): Boolean {
    return when (screen) {
        AppScreen.AVIATOR -> rawText.contains("Spribe", ignoreCase = true) ||
            (rawText.contains("Aviator", ignoreCase = true) &&
                !rawText.contains("JetX", ignoreCase = true) &&
                !rawText.contains("Spaceman", ignoreCase = true) &&
                !rawText.contains("Balloon X", ignoreCase = true) &&
                !rawText.contains("1xBet", ignoreCase = true) &&
                !rawText.contains("Eagle", ignoreCase = true))
        AppScreen.AVIATOR_JETX -> rawText.contains("JetX", ignoreCase = true)
        AppScreen.AVIATOR_SPACEMAN -> rawText.contains("Spaceman", ignoreCase = true)
        AppScreen.AVIATOR_BALLOON_X -> rawText.contains("Balloon X", ignoreCase = true)
        AppScreen.AVIATOR_BET_CRASH -> rawText.contains("1xBet", ignoreCase = true) ||
            rawText.contains("Bet365 Crash", ignoreCase = true) ||
            rawText.contains("Bet Crash", ignoreCase = true)
        AppScreen.AVIATOR_EAGLE -> rawText.contains("Eagle Aviator", ignoreCase = true) ||
            rawText.contains("SkyKing", ignoreCase = true)
        AppScreen.COLOR_PARITY -> rawText.contains("Color", ignoreCase = true) || rawText.contains("Parity", ignoreCase = true)
        AppScreen.SPIN -> rawText.contains("51CLUB Spin", ignoreCase = true) || rawText.contains("51CLUB Lucky Spin", ignoreCase = true) || rawText.contains("Ganesh Spin", ignoreCase = true) || rawText.contains("Shri Ganesh Spin", ignoreCase = true)
        AppScreen.TEEN_PATTI -> rawText.contains("Teen Patti", ignoreCase = true)
        AppScreen.DRAGON_TIGER -> rawText.contains("Dragon", ignoreCase = true) || rawText.contains("Tiger", ignoreCase = true) || rawText.contains("Bet on ", ignoreCase = true)
        AppScreen.CAR_RACING -> rawText.contains("Nitro Car", ignoreCase = true) || rawText.contains("Car", ignoreCase = true)
        AppScreen.CRICKET_BETTING -> rawText.contains("Cricket", ignoreCase = true)
        AppScreen.BIG_SMALL -> rawText.contains("Big Small", ignoreCase = true) || rawText.contains("Wingo", ignoreCase = true)
        AppScreen.FANTASY -> rawText.contains("Fantasy", ignoreCase = true)
        AppScreen.LUDO -> rawText.contains("Ludo", ignoreCase = true)
        AppScreen.FRUITS_SLOT -> rawText.contains("Fruits Slot", ignoreCase = true) || rawText.contains("Lucky Fruits", ignoreCase = true)
        AppScreen.EAGLE_GAME -> rawText.contains("Eagle", ignoreCase = true) &&
            !rawText.contains("Eagle Aviator", ignoreCase = true) &&
            !rawText.contains("SkyKing", ignoreCase = true)
        AppScreen.CHICKEN_ROAD -> rawText.contains("Chicken", ignoreCase = true)
        AppScreen.MINES_GAME -> rawText.contains("Mines Pro", ignoreCase = true) || (rawText.contains("Mines", ignoreCase = true) && !rawText.contains("Mine Island", ignoreCase = true))
        AppScreen.BALLOON_GAME -> rawText.contains("Balloon", ignoreCase = true)
        AppScreen.FORTUNE_CATCH -> rawText.contains("Fortune", ignoreCase = true)
        AppScreen.ROLLX_SPIN -> rawText.contains("Rolex", ignoreCase = true) || rawText.contains("Rollx", ignoreCase = true)
        AppScreen.MULTI_HOT_5 -> rawText.contains("Multi Hot", ignoreCase = true)
        AppScreen.MINE_ISLAND -> rawText.contains("Mine Island", ignoreCase = true)
        AppScreen.LIVE_CASINO -> rawText.contains("Live Casino", ignoreCase = true) || rawText.contains("Baccarat", ignoreCase = true)
        AppScreen.HOT_CRICKET -> rawText.contains("Hot Cricket", ignoreCase = true)
        AppScreen.TRAINX -> rawText.contains("TrainX", ignoreCase = true)
        AppScreen.TORNADO_ROULETTE -> rawText.contains("Tornado Roulette", ignoreCase = true)
        AppScreen.CARX -> rawText.contains("CarX", ignoreCase = true)
        AppScreen.BICHO -> rawText.contains("Bicho", ignoreCase = true)
        AppScreen.ROLLX_SMARTSOFT -> rawText.contains("Rollx Pro", ignoreCase = true) || rawText.contains("Rollx Smart", ignoreCase = true)
        AppScreen.TRIPLE_CHANCE -> rawText.contains("Triple Chance", ignoreCase = true)
        AppScreen.MINI_ROULETTE -> rawText.contains("Mini Roulette", ignoreCase = true)
        AppScreen.FISH_PRAWN_CRAB -> rawText.contains("Fish Prawn Crab", ignoreCase = true)
        AppScreen.POKER_ROULETTE -> rawText.contains("Poker Roulette", ignoreCase = true)
        AppScreen.ROYAL_RUMMY -> rawText.contains("Royal Rummy", ignoreCase = true) || rawText.contains("Rummy", ignoreCase = true)
        AppScreen.POOL_CHAMPS -> rawText.contains("Pool Champs", ignoreCase = true)
        AppScreen.SNAKES_NUMBERS -> rawText.contains("Snakes Numbers", ignoreCase = true) || rawText.contains("Snakes & Ladders", ignoreCase = true)
        AppScreen.BINGO_SKILL -> rawText.contains("Bingo Skill", ignoreCase = true)
        AppScreen.CARROM -> rawText.contains("Carrom", ignoreCase = true)
        AppScreen.FRUIT_DART -> rawText.contains("Fruit Dart", ignoreCase = true)
        AppScreen.SPEED_CHESS -> rawText.contains("Speed Chess", ignoreCase = true)
        AppScreen.FRUIT_CHOP -> rawText.contains("Fruit Chop", ignoreCase = true)
        AppScreen.BLOCK_PUZZLE -> rawText.contains("Block Puzzle", ignoreCase = true)
        AppScreen.SURFER_SHARK -> rawText.contains("Surfer Shark", ignoreCase = true)
        AppScreen.LIMBO_91 -> rawText.contains("Limbo 91", ignoreCase = true)
        AppScreen.PLINKO_91 -> rawText.contains("Plinko 91", ignoreCase = true)
        AppScreen.DICE_91 -> rawText.contains("Dice 91", ignoreCase = true)
        AppScreen.DAMAN_HILO -> rawText.contains("Daman Hi-Lo", ignoreCase = true) || rawText.contains("Hi-Lo", ignoreCase = true)
        AppScreen.DAMAN_GOAL -> rawText.contains("Daman Goal", ignoreCase = true)
        AppScreen.DAMAN_TOWER -> rawText.contains("Daman Tower", ignoreCase = true)
        AppScreen.DAMAN_MEGA_FISHING -> rawText.contains("Mega Fishing", ignoreCase = true)
        AppScreen.DAMAN_KENO -> rawText.contains("Daman Keno", ignoreCase = true)
        AppScreen.DAMAN_7UP_DOWN -> rawText.contains("7 Up Down", ignoreCase = true)
        AppScreen.DAMAN_JHANDI_MUNDA -> rawText.contains("Jhandi Munda", ignoreCase = true)
        AppScreen.DAMAN_COIN_FLIP -> rawText.contains("Coin Flip", ignoreCase = true)
        AppScreen.WINFIX_EXCHANGE_CRICKET -> rawText.contains("Winfix Exchange", ignoreCase = true) || rawText.contains("Winfix Cricket", ignoreCase = true)
        AppScreen.WINFIX_AAA -> rawText.contains("Amar Akbar Anthony", ignoreCase = true) || rawText.contains("Winfix AAA", ignoreCase = true)
        AppScreen.WINFIX_32_CARDS -> rawText.contains("32 Cards", ignoreCase = true)
        AppScreen.WINFIX_TP_2020 -> rawText.contains("Teen Patti 20-20", ignoreCase = true) || rawText.contains("20-20 TP", ignoreCase = true)
        AppScreen.WINFIX_ANDAR_BAHAR -> rawText.contains("Winfix Andar Bahar", ignoreCase = true) || rawText.contains("Andar Bahar Express", ignoreCase = true)
        AppScreen.WINFIX_LUCKY7 -> rawText.contains("Winfix Lucky 7", ignoreCase = true) || rawText.contains("Lucky 7 Card", ignoreCase = true)
        AppScreen.WINFIX_WORLI_MATKA -> rawText.contains("Worli Matka", ignoreCase = true)
        AppScreen.WINFIX_BACCARAT -> rawText.contains("Winfix Baccarat", ignoreCase = true)
        AppScreen.FIVE_D_LOTTERY -> rawText.contains("5D ", ignoreCase = true) || rawText.contains("5D Lottery", ignoreCase = true)
        AppScreen.BLACKJACK_21 -> rawText.contains("Blackjack", ignoreCase = true)
        AppScreen.TEXAS_HOLDEM_POKER -> rawText.contains("Texas Hold", ignoreCase = true)
        AppScreen.CRASH_DUEL_X -> rawText.contains("CrashDuelX", ignoreCase = true) || rawText.contains("Crash Duel", ignoreCase = true)
        else -> false
    }
}

fun extractLast10ChancesForGame(
    screen: AppScreen,
    transactions: List<TransactionRecord>,
    liveBets: List<AviatorLiveBetRecord>,
    userMobile: String,
    userId: String
): List<InGameBetChanceItem> {
    val list = mutableListOf<InGameBetChanceItem>()
    val seenKeys = mutableSetOf<String>()

    for (txn in transactions) {
        if ((txn.userMobile == userMobile || txn.userMobile.isEmpty()) &&
            (txn.type == TransactionType.GAME_BET || txn.type == TransactionType.GAME_WIN)
        ) {
            val combined = "${txn.paymentMethod} ${txn.remarks}"
            if (matchesGameScreen(screen, combined)) {
                val isWin = txn.type == TransactionType.GAME_WIN
                val cleanDetails = txn.remarks
                    .ifBlank { txn.paymentMethod }
                    .removePrefix("Credited to winnings wallet: ")
                val item = InGameBetChanceItem(
                    id = txn.id,
                    details = cleanDetails,
                    amount = txn.amount,
                    isWin = isWin,
                    statusBadge = if (isWin) "WON" else "BET",
                    timestamp = txn.timestamp
                )
                list.add(item)
                seenKeys.add("${isWin}_${txn.amount.toInt()}_${txn.timestamp / 2000}")
            }
        }
    }

    for (bet in liveBets) {
        if (bet.isRealPlayer && (bet.userMobile == userMobile || bet.userId == userId)) {
            val combined = "${bet.gameName} ${bet.betDetails}"
            if (matchesGameScreen(screen, combined)) {
                val key = "false_${bet.amount.toInt()}_${bet.timestamp / 2000}"
                if (key !in seenKeys) {
                    val isWin = bet.status == "CASHED_OUT" || bet.status == "WON"
                    val badge = when (bet.status) {
                        "CASHED_OUT", "WON" -> "${String.format(Locale.US, "%.2f", bet.cashedOutMultiplier ?: 1.0)}x WIN"
                        "CRASHED", "LOST" -> "CRASHED"
                        else -> "ACTIVE"
                    }
                    list.add(
                        InGameBetChanceItem(
                            id = bet.betId,
                            details = bet.betDetails.ifBlank { bet.gameName },
                            amount = if (isWin && bet.winAmount > 0.0) bet.winAmount else bet.amount,
                            isWin = isWin,
                            statusBadge = badge,
                            timestamp = bet.timestamp
                        )
                    )
                }
            }
        }
    }

    return list.sortedByDescending { it.timestamp }.take(10)
}

@Composable
fun InGameBetHistoryBar(
    currentScreen: AppScreen,
    transactions: List<TransactionRecord>,
    liveBets: List<AviatorLiveBetRecord>,
    userMobile: String,
    userId: String,
    onOpenAllGameHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showModal by remember { mutableStateOf(false) }

    val last10Chances = remember(currentScreen, transactions, liveBets, userMobile, userId) {
        extractLast10ChancesForGame(
            screen = currentScreen,
            transactions = transactions,
            liveBets = liveBets,
            userMobile = userMobile,
            userId = userId
        )
    }

    val latest = last10Chances.firstOrNull()

    Surface(
        color = Color(0xFF0E1422),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { showModal = true }
            .testTag("in_game_history_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = GoldPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Betting History",
                        tint = GoldPrimary,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "बेटिंग हिस्ट्री (Last ${last10Chances.size}/10 Chances)",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (latest != null) {
                            "${latest.statusBadge}: ${if (latest.isWin) "+" else "-"}₹${latest.amount.toInt()} • ${latest.details}"
                        } else {
                            "इस गेम की पिछली 10 चालों (10 Chances) का रिकॉर्ड देखें"
                        },
                        color = if (latest?.isWin == true) NeonGreen else TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = GoldPrimary,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "10 Chances",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        tint = DarkBackground,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }

    if (showModal) {
        InGameBetHistoryDialog(
            gameTitle = currentScreen.title,
            chances = last10Chances,
            onDismiss = { showModal = false },
            onOpenAllGameHistory = {
                showModal = false
                onOpenAllGameHistory()
            }
        )
    }
}

@Composable
fun InGameBetHistoryDialog(
    gameTitle: String,
    chances: List<InGameBetChanceItem>,
    onDismiss: () -> Unit,
    onOpenAllGameHistory: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DarkBackground,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.78f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Dialog Header
                Surface(color = DarkSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$gameTitle — Betting History",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "पिछले 10 चांस (Last ${chances.size}/10 Chances)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                        }
                    }
                }

                // KPI Mini Strip
                val betSum = chances.filter { !it.isWin }.sumOf { it.amount }
                val winSum = chances.filter { it.isWin }.sumOf { it.amount }
                Surface(
                    color = DarkCardSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("10 CHANCE BETS", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format(Locale.US, "%.2f", betSum)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("10 CHANCE WON", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format(Locale.US, "%.2f", winSum)}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }
                }

                // List of up to 10 chances
                Box(modifier = Modifier.weight(1f)) {
                    if (chances.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "इस गेम में अभी कोई बेट नहीं लगी है",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "जैसे ही आप इस गेम में दांव लगाएंगे, पिछले 10 चांस (10 Chance tak) यहाँ तुरंत दिखेंगे।",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(chances) { index, item ->
                                Surface(
                                    color = DarkSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (item.isWin) NeonGreen.copy(alpha = 0.55f) else DarkBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                color = if (item.isWin) NeonGreen.copy(alpha = 0.2f) else GoldPrimary.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "#${index + 1}",
                                                    color = if (item.isWin) NeonGreen else GoldLight,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.details,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = sdf.format(Date(item.timestamp)),
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${if (item.isWin) "+" else "-"}₹${String.format(Locale.US, "%.2f", item.amount)}",
                                                color = if (item.isWin) NeonGreen else TextGold,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 14.sp
                                            )
                                            Surface(
                                                color = if (item.isWin) NeonGreen.copy(alpha = 0.18f) else DarkCardSurface,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = item.statusBadge,
                                                    color = if (item.isWin) NeonGreen else TextSecondary,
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

                // Footer Button to jump to All Game History Page
                Surface(color = DarkSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("CLOSE", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Button(
                            onClick = onOpenAllGameHistory,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier.weight(1.4f).height(44.dp)
                        ) {
                            Text("ALL GAME HISTORY →", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inline scrollable Betting History Card placed at the bottom ("niche ki taraf") of every game screen.
 * Displays up to the last 10 chances (10 Chance tak) for that specific game without cramping gameplay controls.
 */
@Composable
fun InGameBetHistorySection(
    screen: AppScreen,
    repository: com.example.data.GameRepository,
    onOpenAllGameHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val transactions by repository.transactions.collectAsState()
    val liveBets by repository.liveAviatorBets.collectAsState()

    val userMobile = currentUser?.mobileNumber ?: ""
    val userId = currentUser?.id ?: ""

    val last10Chances = remember(screen, transactions, liveBets, userMobile, userId) {
        extractLast10ChancesForGame(
            screen = screen,
            transactions = transactions,
            liveBets = liveBets,
            userMobile = userMobile,
            userId = userId
        )
    }

    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.US) }
    val betSum = remember(last10Chances) { last10Chances.filter { !it.isWin }.sumOf { it.amount } }
    val winSum = remember(last10Chances) { last10Chances.filter { it.isWin }.sumOf { it.amount } }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("in_game_history_section")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Betting History",
                        tint = GoldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "MY BETTING HISTORY (10 Chance तक)",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${screen.title} • Last ${last10Chances.size}/10 Chances",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val openAllAction = onOpenAllGameHistory ?: LocalOpenAllGameHistory.current
                if (openAllAction != null) {
                    TextButton(
                        onClick = openAllAction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("ALL HISTORY →", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mini Totals Strip
            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Bets (10): ₹${String.format(Locale.US, "%.0f", betSum)}",
                        color = TextGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Won (10): ₹${String.format(Locale.US, "%.0f", winSum)}",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (last10Chances.isEmpty()) {
                Surface(
                    color = DarkBackground,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "अभी इस गेम में कोई बेट नहीं लगी है — दांव लगाने के बाद पिछले 10 चांस यहाँ नीचे दिखेंगे।",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    last10Chances.forEachIndexed { index, item ->
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (item.isWin) NeonGreen.copy(alpha = 0.45f) else DarkBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = if (item.isWin) NeonGreen.copy(alpha = 0.18f) else GoldPrimary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "#${index + 1}",
                                            color = if (item.isWin) NeonGreen else GoldLight,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.details,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sdf.format(Date(item.timestamp)),
                                            color = TextSecondary,
                                            fontSize = 9.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (item.isWin) "+" else "-"}₹${String.format(Locale.US, "%.2f", item.amount)}",
                                        color = if (item.isWin) NeonGreen else TextGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = item.statusBadge,
                                        color = if (item.isWin) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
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
