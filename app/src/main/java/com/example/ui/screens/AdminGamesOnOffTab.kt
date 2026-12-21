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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.DrawableRes
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.FiftyGamesCatalog
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*

private data class GameSwitchItem(
    val key: String,
    val title: String,
    val logoType: GameLogoType?,
    val category: String,
    @DrawableRes val customDrawableRes: Int? = null,
    val isFiftyGame: Boolean = false,
    @DrawableRes val luxuryBackdropRes: Int? = null
)

@Composable
fun GamesOnOffControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // "ALL", "ON", "OFF"
    var customMaintenanceMsg by remember(config.maintenanceMessage) { mutableStateOf(config.maintenanceMessage) }

    val baseGameItems = remember {
        listOf(
            GameSwitchItem("aviator", "Aviator Crash Engine", GameLogoType.SPRIBE_AVIATOR, "CRASH"),
            GameSwitchItem("carRacing", "Car Racing Aviator", GameLogoType.CAR_RACING, "CRASH"),
            GameSwitchItem("liveCasino", "Royal Live Casino Suite", GameLogoType.LIVE_CASINO, "CASINO"),
            GameSwitchItem("colorParity", "Color Parity Wingo", GameLogoType.COLOR_PARITY, "PREDICTION"),
            GameSwitchItem("bigSmall", "Big / Small Wingo", GameLogoType.BIG_SMALL_WINGO, "PREDICTION"),
            GameSwitchItem("ludo", "Ludo Real Money", GameLogoType.LUDO, "BOARD"),
            GameSwitchItem("spin", "51CLUB Royal Spin", GameLogoType.GANESH_SPIN, "CASINO"),
            GameSwitchItem("teenPatti", "Teen Patti Royal", GameLogoType.TEEN_PATTI, "CASINO"),
            GameSwitchItem("blackjack", "Blackjack 21 Royal", GameLogoType.BLACKJACK_21, "CASINO"),
            GameSwitchItem("texasPoker", "Texas Hold'em Poker", GameLogoType.TEXAS_HOLDEM_POKER, "CASINO"),
            GameSwitchItem("crashDuelX", "CrashDuelX (SmartSoft)", GameLogoType.CRASH_DUEL_X, "CRASH"),
            GameSwitchItem("dragonTiger", "Dragon vs Tiger", GameLogoType.DRAGON_TIGER, "CASINO"),
            GameSwitchItem("cricket", "Live Cricket Betting", GameLogoType.CRICKET_BETTING, "SPORTS"),
            GameSwitchItem("fantasy", "Fantasy Dream Team", GameLogoType.FANTASY_CRICKET, "SPORTS"),
            GameSwitchItem("fruits", "Lucky Fruits 777", GameLogoType.FRUITS_SLOT, "SLOTS"),
            GameSwitchItem("eagle", "Eagle Sky Crash", GameLogoType.EAGLE_GAME, "CRASH"),
            GameSwitchItem("chickenRoad", "Chicken Road Crossing", GameLogoType.CHICKEN_ROAD, "ARCADE"),
            GameSwitchItem("mines", "Mines Gold & Bombs", GameLogoType.MINES_GAME, "ARCADE"),
            GameSwitchItem("balloon", "Balloon Pump Burst", GameLogoType.BALLOON_GAME, "CRASH"),
            GameSwitchItem("fortuneCatch", "Fortune Claw Catcher", GameLogoType.FORTUNE_CATCH, "ARCADE"),
            GameSwitchItem("rollxSpin", "RollX VIP Wheel", GameLogoType.ROLLX_SPIN, "CASINO"),
            GameSwitchItem("multiHot5", "Multi Hot 5 Slots", GameLogoType.MULTI_HOT_5, "SLOTS"),
            GameSwitchItem("mineIsland", "Mine Island Adventure", GameLogoType.MINE_ISLAND, "ARCADE"),
            GameSwitchItem("hotCricket", "Hot Cricket Crash", GameLogoType.HOT_CRICKET, "CRASH"),
            GameSwitchItem("trainX", "TrainX Canyon Crash", GameLogoType.TRAINX, "CRASH"),
            GameSwitchItem("tornadoRoulette", "Tornado Roulette 500x", GameLogoType.TORNADO_ROULETTE, "CASINO"),
            GameSwitchItem("carX", "CarX Nitro Crash", GameLogoType.CARX, "CRASH"),
            GameSwitchItem("bicho", "Bicho Animal Lottery", GameLogoType.BICHO, "LOTTERY"),
            GameSwitchItem("rollxSmart", "Rollx Wheel Pro (SmartSoft)", GameLogoType.ROLLX_SMARTSOFT, "CASINO"),
            GameSwitchItem("tripleChance", "Triple Chance (000-999)", GameLogoType.TRIPLE_CHANCE, "LOTTERY"),
            GameSwitchItem("miniRoulette", "Mini Roulette (1-12)", GameLogoType.MINI_ROULETTE, "CASINO"),
            GameSwitchItem("fishPrawnCrab", "Fish Prawn Crab 2", GameLogoType.FISH_PRAWN_CRAB, "CASINO"),
            GameSwitchItem("pokerRoulette", "Poker Roulette (J-Q-K)", GameLogoType.POKER_ROULETTE, "CASINO"),
            GameSwitchItem("royalRummy", "Royal 13-Card Rummy", GameLogoType.ROYAL_RUMMY, "CARDS"),
            GameSwitchItem("poolChamps", "Pool Champs 8-Ball", GameLogoType.POOL_CHAMPS, "SPORTS"),
            GameSwitchItem("snakesNumbers", "Snakes & Ladders Numbers", GameLogoType.SNAKES_NUMBERS, "BOARD"),
            GameSwitchItem("bingoSkill", "Bingo Skill Blitz", GameLogoType.BINGO_SKILL, "ARCADE"),
            GameSwitchItem("carrom", "Carrom Royal Striker", GameLogoType.CARROM, "BOARD"),
            GameSwitchItem("fruitDart", "Fruit Dart Master", GameLogoType.FRUIT_DART, "ARCADE"),
            GameSwitchItem("speedChess", "Speed Chess Blitz", GameLogoType.SPEED_CHESS, "BOARD"),
            GameSwitchItem("fruitChop", "Fruit Chop Slicer", GameLogoType.FRUIT_CHOP, "ARCADE"),
            GameSwitchItem("blockPuzzle", "Block Puzzle Jewel", GameLogoType.BLOCK_PUZZLE, "PUZZLE"),
            GameSwitchItem("surferShark", "Surfer Shark Ocean", GameLogoType.SURFER_SHARK, "ARCADE"),
            GameSwitchItem("dragonGems", "DragonGems Clash Slot", GameLogoType.DRAGONGEMS_CLASH, "SLOTS"),
            GameSwitchItem("vortex", "Vortex Elemental Crash", GameLogoType.VORTEX, "CRASH"),
            GameSwitchItem("k3", "K3 Dice Lottery", GameLogoType.K3_LOTTERY, "LOTTERY"),
            GameSwitchItem("fiveD", "5D Lottery", GameLogoType.FIVE_D_LOTTERY, "LOTTERY"),
            GameSwitchItem("trxWin", "TRX Win Hash Lottery", GameLogoType.TRX_WIN, "LOTTERY"),
            GameSwitchItem("motoRacing", "Moto Racing Lottery", GameLogoType.MOTO_RACING, "LOTTERY"),
            GameSwitchItem("limbo91", "Limbo 91 Target Multiplier", GameLogoType.LIMBO_91, "CRASH"),
            GameSwitchItem("plinko91", "Plinko 91 Pro Pyramid", GameLogoType.PLINKO_91, "ARCADE"),
            GameSwitchItem("dice91", "Dice 91 Over/Under", GameLogoType.DICE_91, "CASINO"),
            GameSwitchItem("damanHiLo", "Daman Hi-Lo Card", GameLogoType.DAMAN_HILO, "DAMAN"),
            GameSwitchItem("damanGoal", "Daman Goal Shootout", GameLogoType.DAMAN_GOAL, "DAMAN"),
            GameSwitchItem("damanTower", "Daman Tower Climb", GameLogoType.DAMAN_TOWER, "DAMAN"),
            GameSwitchItem("damanFishing", "Mega Fishing (JILI)", GameLogoType.DAMAN_MEGA_FISHING, "DAMAN"),
            GameSwitchItem("damanKeno", "Daman Keno 10-Ball", GameLogoType.DAMAN_KENO, "DAMAN"),
            GameSwitchItem("daman7UpDown", "7 Up Down Lucky 7", GameLogoType.DAMAN_7UP_DOWN, "DAMAN"),
            GameSwitchItem("damanJhandiMunda", "Jhandi Munda (Langur Burja)", GameLogoType.DAMAN_JHANDI_MUNDA, "DAMAN"),
            GameSwitchItem("damanCoinFlip", "Daman Coin Flip Streak", GameLogoType.DAMAN_COIN_FLIP, "DAMAN"),
            GameSwitchItem("winfixExchange", "Winfix Cricket Exchange", GameLogoType.WINFIX_EXCHANGE_CRICKET, "WINFIX"),
            GameSwitchItem("winfixAaa", "Winfix Amar Akbar Anthony", GameLogoType.WINFIX_AAA, "WINFIX"),
            GameSwitchItem("winfix32Cards", "Winfix 32 Cards", GameLogoType.WINFIX_32_CARDS, "WINFIX"),
            GameSwitchItem("winfixTp2020", "Winfix Teen Patti 20-20", GameLogoType.WINFIX_TP_2020, "WINFIX"),
            GameSwitchItem("winfixAndarBahar", "Winfix Andar Bahar", GameLogoType.WINFIX_ANDAR_BAHAR, "WINFIX"),
            GameSwitchItem("winfixLucky7", "Winfix Lucky 7 Card", GameLogoType.WINFIX_LUCKY7, "WINFIX"),
            GameSwitchItem("winfixWorliMatka", "Winfix Worli Matka", GameLogoType.WINFIX_WORLI_MATKA, "WINFIX"),
            GameSwitchItem("winfixBaccarat", "Winfix Baccarat Pro", GameLogoType.WINFIX_BACCARAT, "WINFIX")
        ) + FiftyGamesCatalog.ALL_CATALOG_GAMES.map { def ->
            GameSwitchItem(
                key = def.id,
                title = "${def.number}. ${def.name}",
                logoType = null,
                category = if (def.id.startsWith("g_nl_")) "DICE & TABLE • ${def.category}" else "250 CASINO • ${def.category}",
                customDrawableRes = def.logoResId,
                isFiftyGame = true,
                luxuryBackdropRes = def.luxuryBackdropResId
            )
        }
    }

    val switchToggleKey = remember(
        config.isAviatorEnabled, config.isCarRacingEnabled, config.isLiveCasinoEnabled,
        config.isColorParityEnabled, config.isBigSmallEnabled, config.isLudoEnabled,
        config.isSpinEnabled, config.isTeenPattiEnabled, config.isBlackjackEnabled,
        config.isTexasPokerEnabled, config.isCrashDuelXEnabled, config.isDragonTigerEnabled,
        config.isCricketBettingEnabled, config.isFantasyEnabled, config.isFruitsEnabled,
        config.isEagleEnabled, config.isChickenRoadEnabled, config.isMinesEnabled,
        config.isBalloonEnabled, config.isFortuneCatchEnabled, config.isRollxSpinEnabled,
        config.isMultiHot5Enabled, config.isMineIslandEnabled, config.isHotCricketEnabled,
        config.isTrainXEnabled, config.isTornadoRouletteEnabled, config.isCarXEnabled,
        config.isBichoEnabled, config.isRollxSmartEnabled, config.isTripleChanceEnabled,
        config.isMiniRouletteEnabled, config.isFishPrawnCrabEnabled, config.isPokerRouletteEnabled,
        config.isRoyalRummyEnabled, config.isPoolChampsEnabled, config.isSnakesNumbersEnabled,
        config.isBingoSkillEnabled, config.isCarromEnabled, config.isFruitDartEnabled,
        config.isSpeedChessEnabled, config.isFruitChopEnabled, config.isBlockPuzzleEnabled,
        config.isSurferSharkEnabled, config.isDragonGemsEnabled, config.isVortexEnabled,
        config.isK3Enabled, config.is5DEnabled, config.isTrxWinEnabled,
        config.isMotoRacingEnabled, config.isLimbo91Enabled, config.isPlinko91Enabled,
        config.isDice91Enabled, config.isDamanHiLoEnabled, config.isDamanGoalEnabled,
        config.isDamanTowerEnabled, config.isDamanFishingEnabled, config.isDamanKenoEnabled,
        config.isDaman7UpDownEnabled, config.isDamanJhandiMundaEnabled, config.isDamanCoinFlipEnabled,
        config.isWinfixExchangeEnabled, config.isWinfixAaaEnabled, config.isWinfix32CardsEnabled,
        config.isWinfixTp2020Enabled, config.isWinfixAndarBaharEnabled, config.isWinfixLucky7Enabled,
        config.isWinfixWorliMatkaEnabled, config.isWinfixBaccaratEnabled,
        config.disabledFiftyGameIds
    ) {
        Any()
    }

    val enabledByKey = remember(baseGameItems, switchToggleKey) {
        baseGameItems.associate { item -> item.key to isGameSwitchItemEnabled(item, config) }
    }
    val enabledCount = remember(enabledByKey) { enabledByKey.values.count { it } }
    val disabledCount = baseGameItems.size - enabledCount

    val filteredGames = remember(baseGameItems, enabledByKey, searchQuery, statusFilter) {
        baseGameItems.filter { item ->
            val enabled = enabledByKey[item.key] ?: true
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (statusFilter) {
                "ON" -> enabled
                "OFF" -> !enabled
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. MASTER ALL GAMES ON / OFF HERO CARD
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (config.maintenanceMode) Color(0xFF281014) else Color(0xFF0E1F18)
                ),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.5.dp,
                    Brush.horizontalGradient(
                        if (config.maintenanceMode) listOf(NeonRed, GoldPrimary) else listOf(NeonGreen, GoldPrimary)
                    )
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
                                text = "⚡ ALL GAMES ON / OFF CENTER",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "सभी गेम चालू या बंद करने का अलग पेज (Live Cloud Sync)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            color = if (config.maintenanceMode) NeonRed.copy(alpha = 0.2f) else NeonGreen.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (config.maintenanceMode) NeonRed else NeonGreen)
                        ) {
                            Text(
                                text = if (config.maintenanceMode) "MAINTENANCE ON" else "$enabledCount / ${baseGameItems.size} LIVE",
                                color = if (config.maintenanceMode) NeonRed else NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Two Bulk Action Buttons: Turn ALL ON vs Turn ALL OFF
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.setAllGamesMaintenance(false, customMaintenanceMsg)
                                Toast.makeText(context, "✅ सभी ${baseGameItems.size} गेम्स ON हो गए!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("all_games_on_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ALL ON ✅", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                repository.setAllGamesMaintenance(true, customMaintenanceMsg)
                                Toast.makeText(context, "🔒 सभी ${baseGameItems.size} गेम्स OFF (Maintenance) हो गए!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("all_games_off_btn")
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ALL OFF 🔒", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = customMaintenanceMsg,
                        onValueChange = { customMaintenanceMsg = it },
                        label = { Text("Maintenance Banner Message (बंद होने पर दिखेगा)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        trailingIcon = {
                            TextButton(onClick = {
                                repository.setAllGamesMaintenance(config.maintenanceMode, customMaintenanceMsg)
                                Toast.makeText(context, "Message saved!", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("SAVE", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. SEARCH + FILTER STRIP
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search game name (e.g. Aviator, Ludo, Casino...)", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = DarkBorder,
                        focusedContainerColor = DarkSurface,
                        unfocusedContainerColor = DarkSurface,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val filters = listOf(
                        "ALL" to "ALL (${baseGameItems.size})",
                        "ON" to "ACTIVE ON 🟢 ($enabledCount)",
                        "OFF" to "DISABLED OFF 🔴 ($disabledCount)"
                    )
                    items(filters) { (key, label) ->
                        val selected = statusFilter == key
                        Surface(
                            color = if (selected) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) GoldLight else DarkBorder),
                            modifier = Modifier.clickable { statusFilter = key }
                        ) {
                            Text(
                                text = label,
                                color = if (selected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. INDIVIDUAL GAME ON/OFF ROWS
        items(filteredGames, key = { it.key }, contentType = { "game_switch_row" }) { game ->
            val gameIsEnabled = enabledByKey[game.key] ?: true
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (gameIsEnabled) DarkSurface else Color(0xFF1A1115)
                ),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (gameIsEnabled) NeonGreen.copy(alpha = 0.4f) else NeonRed.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (game.customDrawableRes != null) {
                            GameLogoBadge(
                                customDrawableRes = game.customDrawableRes,
                                luxuryBackdropRes = game.luxuryBackdropRes,
                                size = 46.dp
                            )
                        } else if (game.logoType != null) {
                            GameLogoBadge(
                                type = game.logoType,
                                size = 46.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GoldPrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Casino,
                                    contentDescription = game.title,
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = game.title,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = DarkCardSurface,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = game.category,
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (gameIsEnabled) NeonGreen else NeonRed)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (gameIsEnabled) "GAME ON (चालू)" else "GAME OFF (बंद)",
                                    color = if (gameIsEnabled) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Switch(
                        checked = gameIsEnabled,
                        onCheckedChange = { enabled ->
                            if (game.isFiftyGame) {
                                repository.toggleFiftyGame(game.key, enabled)
                            } else {
                                repository.toggleNewGame(game.key, enabled)
                            }
                            Toast.makeText(
                                context,
                                "${game.title}: ${if (enabled) "ON ✅" else "OFF 🔒"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = NeonGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = NeonRed.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag("switch_game_${game.key}")
                    )
                }
            }
        }
    }
}

private fun isGameSwitchItemEnabled(item: GameSwitchItem, config: AdminConfig): Boolean {
    if (item.isFiftyGame) return item.key !in config.disabledFiftyGameIds
    return when (item.key) {
        "aviator" -> config.isAviatorEnabled
        "carRacing" -> config.isCarRacingEnabled
        "liveCasino" -> config.isLiveCasinoEnabled
        "colorParity" -> config.isColorParityEnabled
        "bigSmall" -> config.isBigSmallEnabled
        "ludo" -> config.isLudoEnabled
        "spin" -> config.isSpinEnabled
        "teenPatti" -> config.isTeenPattiEnabled
        "blackjack" -> config.isBlackjackEnabled
        "texasPoker" -> config.isTexasPokerEnabled
        "crashDuelX" -> config.isCrashDuelXEnabled
        "dragonTiger" -> config.isDragonTigerEnabled
        "cricket" -> config.isCricketBettingEnabled
        "fantasy" -> config.isFantasyEnabled
        "fruits" -> config.isFruitsEnabled
        "eagle" -> config.isEagleEnabled
        "chickenRoad" -> config.isChickenRoadEnabled
        "mines" -> config.isMinesEnabled
        "balloon" -> config.isBalloonEnabled
        "fortuneCatch" -> config.isFortuneCatchEnabled
        "rollxSpin" -> config.isRollxSpinEnabled
        "multiHot5" -> config.isMultiHot5Enabled
        "mineIsland" -> config.isMineIslandEnabled
        "hotCricket" -> config.isHotCricketEnabled
        "trainX" -> config.isTrainXEnabled
        "tornadoRoulette" -> config.isTornadoRouletteEnabled
        "carX" -> config.isCarXEnabled
        "bicho" -> config.isBichoEnabled
        "rollxSmart" -> config.isRollxSmartEnabled
        "tripleChance" -> config.isTripleChanceEnabled
        "miniRoulette" -> config.isMiniRouletteEnabled
        "fishPrawnCrab" -> config.isFishPrawnCrabEnabled
        "pokerRoulette" -> config.isPokerRouletteEnabled
        "royalRummy" -> config.isRoyalRummyEnabled
        "poolChamps" -> config.isPoolChampsEnabled
        "snakesNumbers" -> config.isSnakesNumbersEnabled
        "bingoSkill" -> config.isBingoSkillEnabled
        "carrom" -> config.isCarromEnabled
        "fruitDart" -> config.isFruitDartEnabled
        "speedChess" -> config.isSpeedChessEnabled
        "fruitChop" -> config.isFruitChopEnabled
        "blockPuzzle" -> config.isBlockPuzzleEnabled
        "surferShark" -> config.isSurferSharkEnabled
        "dragonGems" -> config.isDragonGemsEnabled
        "vortex" -> config.isVortexEnabled
        "k3" -> config.isK3Enabled
        "fiveD" -> config.is5DEnabled
        "trxWin" -> config.isTrxWinEnabled
        "motoRacing" -> config.isMotoRacingEnabled
        "limbo91" -> config.isLimbo91Enabled
        "plinko91" -> config.isPlinko91Enabled
        "dice91" -> config.isDice91Enabled
        "damanHiLo" -> config.isDamanHiLoEnabled
        "damanGoal" -> config.isDamanGoalEnabled
        "damanTower" -> config.isDamanTowerEnabled
        "damanFishing" -> config.isDamanFishingEnabled
        "damanKeno" -> config.isDamanKenoEnabled
        "daman7UpDown" -> config.isDaman7UpDownEnabled
        "damanJhandiMunda" -> config.isDamanJhandiMundaEnabled
        "damanCoinFlip" -> config.isDamanCoinFlipEnabled
        "winfixExchange" -> config.isWinfixExchangeEnabled
        "winfixAaa" -> config.isWinfixAaaEnabled
        "winfix32Cards" -> config.isWinfix32CardsEnabled
        "winfixTp2020" -> config.isWinfixTp2020Enabled
        "winfixAndarBahar" -> config.isWinfixAndarBaharEnabled
        "winfixLucky7" -> config.isWinfixLucky7Enabled
        "winfixWorliMatka" -> config.isWinfixWorliMatkaEnabled
        "winfixBaccarat" -> config.isWinfixBaccaratEnabled
        else -> true
    }
}
