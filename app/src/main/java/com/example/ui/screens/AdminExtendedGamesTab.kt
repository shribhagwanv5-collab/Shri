package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.ui.theme.*

private fun matchesExtendedFilter(
    indexNum: Int,
    title: String,
    searchQuery: String,
    categoryFilter: String
): Boolean {
    val categoryOk = when (categoryFilter) {
        "CORE_20", "CORE_12" -> false
        "NEW_26" -> true
        "NEW_11" -> indexNum >= 23
        "EXT_10" -> indexNum in 13..22
        "WINFIX" -> indexNum in 50..57
        else -> true
    }
    if (!categoryOk) return false
    val q = searchQuery.trim()
    return q.isBlank() || title.contains(q, ignoreCase = true)
}

fun LazyListScope.extendedGamesAdminItems(
    repository: GameRepository,
    config: AdminConfig,
    searchQuery: String = "",
    categoryFilter: String = "ALL"
) {
    // 1. HOT CRICKET (PASCAL CRASH)
    if (matchesExtendedFilter(13, "Hot Cricket Crash हॉट क्रिकेट", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🏏 13. HOT CRICKET CRASH (हॉट क्रिकेट)",
            accentColor = Color(0xFFFF5722),
            isEnabled = config.isHotCricketEnabled,
            outcomeMode = config.hotCricketOutcomeMode,
            includeFixed = true,
            onToggleEnabled = { repository.toggleNewGame("hotCricket", it) },
            onSelectMode = { mode ->
                repository.setHotCricketControl(mode, config.hotCricketFixedCrash)
                Toast.makeText(context, "🏏 Hot Cricket: $mode", Toast.LENGTH_SHORT).show()
            }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Fixed Crash Target (${config.hotCricketFixedCrash}x):",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.05, 1.15, 1.50, 2.50, 5.00, 12.00).forEach { target ->
                    val sel = config.hotCricketOutcomeMode == "FIXED" && config.hotCricketFixedCrash == target
                    Surface(
                        color = if (sel) Color(0xFFFF5722) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                repository.setHotCricketControl("FIXED", target)
                                Toast.makeText(context, "🏏 Hot Cricket Fixed at ${target}x", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Text(
                            text = "${target}x",
                            color = if (sel) Color.White else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(vertical = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    // 2. TRAINX (FANTASY CRASH)
    if (matchesExtendedFilter(14, "TrainX Canyon Crash ट्रेनएक्स", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🚂 14. TRAINX CANYON CRASH (ट्रेनएक्स)",
            accentColor = Color(0xFFFF9800),
            isEnabled = config.isTrainXEnabled,
            outcomeMode = config.trainXOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("trainX", it) },
            onSelectMode = { mode ->
                repository.setTrainXControl(mode)
                Toast.makeText(context, "🚂 TrainX: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 3. TORNADO ROULETTE (PASCAL 500X)
    if (matchesExtendedFilter(15, "Tornado Roulette 500x", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        var forcedText by remember(config.tornadoRouletteForcedNumber) {
            mutableStateOf(if (config.tornadoRouletteForcedNumber in 0..36) config.tornadoRouletteForcedNumber.toString() else "")
        }
        ExtendedGameControlCard(
            title = "🌪️ 15. TORNADO ROULETTE (500X)",
            accentColor = GoldPrimary,
            isEnabled = config.isTornadoRouletteEnabled,
            outcomeMode = config.tornadoRouletteOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("tornadoRoulette", it) },
            onSelectMode = { mode ->
                repository.setTornadoRouletteControl(mode, config.tornadoRouletteForcedNumber)
                Toast.makeText(context, "🌪️ Tornado Roulette: $mode", Toast.LENGTH_SHORT).show()
            }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Force Exact Roulette Number (-1 = Auto, 0..36 = Fixed):",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    val isAuto = config.tornadoRouletteForcedNumber !in 0..36
                    Surface(
                        color = if (isAuto) NeonGreen else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            forcedText = ""
                            repository.setTornadoRouletteControl(config.tornadoRouletteOutcomeMode, -1)
                        }
                    ) {
                        Text(
                            text = "AUTO",
                            color = if (isAuto) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                items(listOf(0, 7, 17, 22, 29, 32, 36)) { num ->
                    val sel = config.tornadoRouletteForcedNumber == num
                    Surface(
                        color = if (sel) GoldPrimary else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            forcedText = num.toString()
                            repository.setTornadoRouletteControl(config.tornadoRouletteOutcomeMode, num)
                        }
                    ) {
                        Text(
                            text = "#$num",
                            color = if (sel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = forcedText,
                    onValueChange = { forcedText = it.filter { ch -> ch.isDigit() }.take(2) },
                    placeholder = { Text("0-36", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val n = forcedText.toIntOrNull()
                        if (n != null && n in 0..36) {
                            repository.setTornadoRouletteControl(config.tornadoRouletteOutcomeMode, n)
                            Toast.makeText(context, "🌪️ Forced #$n", Toast.LENGTH_SHORT).show()
                        } else {
                            repository.setTornadoRouletteControl(config.tornadoRouletteOutcomeMode, -1)
                            Toast.makeText(context, "🌪️ Reset to Auto", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("SET", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }
    }

    // 4. CARX NITRO CRASH (SMARTSOFT)
    if (matchesExtendedFilter(16, "CarX Canyon Nitro कारएक्स", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🏁 16. CARX CANYON NITRO (कारएक्स)",
            accentColor = Color(0xFFFF6D00),
            isEnabled = config.isCarXEnabled,
            outcomeMode = config.carXOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("carX", it) },
            onSelectMode = { mode ->
                repository.setCarXControl(mode)
                Toast.makeText(context, "🏁 CarX: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 5. BICHO ANIMAL LOTTERY (KINGMIDAS)
    if (matchesExtendedFilter(17, "Bicho Animal Lottery बिचो", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        val quickAnimals = remember {
            listOf(0 to "AUTO", 1 to "🐦 Ostrich", 2 to "🦅 Eagle", 12 to "🐘 Elephant", 16 to "🦁 Lion", 22 to "🐅 Tiger", 25 to "🐄 Cow")
        }
        ExtendedGameControlCard(
            title = "🦁 17. BICHO ANIMAL LOTTERY (बिचो)",
            accentColor = Color(0xFFFFB300),
            isEnabled = config.isBichoEnabled,
            outcomeMode = config.bichoOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("bicho", it) },
            onSelectMode = { mode ->
                repository.setBichoControl(mode, config.bichoForcedAnimal)
                Toast.makeText(context, "🦁 Bicho: $mode", Toast.LENGTH_SHORT).show()
            }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Force Exact Animal (0 = Auto, 1..25):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickAnimals) { (id, label) ->
                    val sel = config.bichoForcedAnimal == id
                    Surface(
                        color = if (sel) GoldPrimary else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            repository.setBichoControl(config.bichoOutcomeMode, id)
                            Toast.makeText(context, "🦁 Bicho Target: $label", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(
                            text = label,
                            color = if (sel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    // 6. ROLLX WHEEL PRO (SMARTSOFT)
    if (matchesExtendedFilter(18, "Rollx Wheel Pro Smartsoft", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🟢 18. ROLLX WHEEL PRO (SMARTSOFT)",
            accentColor = Color(0xFF00E676),
            isEnabled = config.isRollxSmartEnabled,
            outcomeMode = config.rollxSmartOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("rollxSmart", it) },
            onSelectMode = { mode ->
                repository.setRollxSmartControl(mode)
                Toast.makeText(context, "🟢 Rollx Pro: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 7. TRIPLE CHANCE (000-999)
    if (matchesExtendedFilter(19, "Triple Chance 000-999", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        var codeText by remember(config.tripleChanceForcedCode) { mutableStateOf(config.tripleChanceForcedCode) }
        ExtendedGameControlCard(
            title = "🎯 19. TRIPLE CHANCE (000-999)",
            accentColor = Color(0xFFE040FB),
            isEnabled = config.isTripleChanceEnabled,
            outcomeMode = config.tripleChanceOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("tripleChance", it) },
            onSelectMode = { mode ->
                repository.setTripleChanceControl(mode, config.tripleChanceForcedCode)
                Toast.makeText(context, "🎯 Triple Chance: $mode", Toast.LENGTH_SHORT).show()
            }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { codeText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Force 3-Digit (e.g. 946)", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        repository.setTripleChanceControl(config.tripleChanceOutcomeMode, codeText)
                        Toast.makeText(
                            context,
                            if (codeText.length == 3) "🎯 Triple Chance Forced: $codeText" else "🎯 Triple Chance Reset Auto",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("SET", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = {
                        codeText = ""
                        repository.setTripleChanceControl(config.tripleChanceOutcomeMode, "")
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("AUTO", color = TextPrimary, fontSize = 11.sp)
                }
            }
        }
    }

    // 8. MINI ROULETTE (1-12)
    if (matchesExtendedFilter(20, "Mini Roulette 1-12 Pockets", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎡 20. MINI ROULETTE (1-12 POCKETS)",
            accentColor = Color(0xFF4CAF50),
            isEnabled = config.isMiniRouletteEnabled,
            outcomeMode = config.miniRouletteOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("miniRoulette", it) },
            onSelectMode = { mode ->
                repository.setMiniRouletteControl(mode, config.miniRouletteForcedNumber)
                Toast.makeText(context, "🎡 Mini Roulette: $mode", Toast.LENGTH_SHORT).show()
            }
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Force Exact Number (0 = Auto, 1..12):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                item {
                    val isAuto = config.miniRouletteForcedNumber !in 1..12
                    Surface(
                        color = if (isAuto) NeonGreen else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            repository.setMiniRouletteControl(config.miniRouletteOutcomeMode, 0)
                        }
                    ) {
                        Text(
                            text = "AUTO",
                            color = if (isAuto) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
                items((1..12).toList()) { n ->
                    val sel = config.miniRouletteForcedNumber == n
                    Surface(
                        color = if (sel) GoldPrimary else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            repository.setMiniRouletteControl(config.miniRouletteOutcomeMode, n)
                            Toast.makeText(context, "🎡 Mini Roulette Forced #$n", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(
                            text = n.toString(),
                            color = if (sel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    // 9. FISH PRAWN CRAB 2
    if (matchesExtendedFilter(21, "Fish Prawn Crab 2 मछली झींगा केकड़ा", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🦀 21. FISH PRAWN CRAB 2 (मछली झींगा केकड़ा)",
            accentColor = Color(0xFFFF5252),
            isEnabled = config.isFishPrawnCrabEnabled,
            outcomeMode = config.fishPrawnCrabOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("fishPrawnCrab", it) },
            onSelectMode = { mode ->
                repository.setFishPrawnCrabControl(mode)
                Toast.makeText(context, "🦀 Fish Prawn Crab: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 10. POKER ROULETTE (J-Q-K)
    if (matchesExtendedFilter(22, "Poker Roulette J-Q-K Wheel", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "♠️ 22. POKER ROULETTE (J-Q-K WHEEL)",
            accentColor = Color(0xFFAB47BC),
            isEnabled = config.isPokerRouletteEnabled,
            outcomeMode = config.pokerRouletteOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("pokerRoulette", it) },
            onSelectMode = { mode ->
                repository.setPokerRouletteControl(mode)
                Toast.makeText(context, "♠️ Poker Roulette: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 11. ROYAL 13-CARD RUMMY
    if (matchesExtendedFilter(23, "Royal 13-Card Rummy रम्मी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🃏 23. ROYAL 13-CARD RUMMY (रम्मी)",
            accentColor = Color(0xFF00E676),
            isEnabled = config.isRoyalRummyEnabled,
            outcomeMode = config.royalRummyOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("royalRummy", it) },
            onSelectMode = { mode ->
                repository.setRoyalRummyControl(mode)
                Toast.makeText(context, "🃏 Royal Rummy: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 12. POOL CHAMPS 8-BALL
    if (matchesExtendedFilter(24, "Pool Champs 8-Ball पूल चैम्प्स", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎱 24. POOL CHAMPS 8-BALL (पूल चैम्प्स)",
            accentColor = Color(0xFF00B0FF),
            isEnabled = config.isPoolChampsEnabled,
            outcomeMode = config.poolChampsOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("poolChamps", it) },
            onSelectMode = { mode ->
                repository.setPoolChampsControl(mode)
                Toast.makeText(context, "🎱 Pool Champs: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 13. SNAKES & LADDERS NUMBERS
    if (matchesExtendedFilter(25, "Snakes Ladders Numbers सांप सीढ़ी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🐍 25. SNAKES & LADDERS NUMBERS (सांप सीढ़ी)",
            accentColor = Color(0xFF76FF03),
            isEnabled = config.isSnakesNumbersEnabled,
            outcomeMode = config.snakesNumbersOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("snakesNumbers", it) },
            onSelectMode = { mode ->
                repository.setSnakesNumbersControl(mode)
                Toast.makeText(context, "🐍 Snakes Numbers: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 14. BINGO SKILL BLITZ
    if (matchesExtendedFilter(26, "Bingo Skill Blitz बिंगो स्किल", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🔵 26. BINGO SKILL BLITZ (बिंगो स्किल)",
            accentColor = Color(0xFFE040FB),
            isEnabled = config.isBingoSkillEnabled,
            outcomeMode = config.bingoSkillOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("bingoSkill", it) },
            onSelectMode = { mode ->
                repository.setBingoSkillControl(mode)
                Toast.makeText(context, "🔵 Bingo Skill: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 15. CARROM ROYAL STRIKER
    if (matchesExtendedFilter(27, "Carrom Royal Striker कैरम", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎯 27. CARROM ROYAL STRIKER (कैरम)",
            accentColor = Color(0xFFFFB300),
            isEnabled = config.isCarromEnabled,
            outcomeMode = config.carromOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("carrom", it) },
            onSelectMode = { mode ->
                repository.setCarromControl(mode)
                Toast.makeText(context, "🎯 Carrom: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 16. FRUIT DART MASTER
    if (matchesExtendedFilter(28, "Fruit Dart Master फ्रूट डार्ट", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎯 28. FRUIT DART MASTER (फ्रूट डार्ट)",
            accentColor = Color(0xFFFF3D00),
            isEnabled = config.isFruitDartEnabled,
            outcomeMode = config.fruitDartOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("fruitDart", it) },
            onSelectMode = { mode ->
                repository.setFruitDartControl(mode)
                Toast.makeText(context, "🎯 Fruit Dart: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 17. SPEED CHESS BLITZ
    if (matchesExtendedFilter(29, "Speed Chess Blitz स्पीड चेस", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "♟️ 29. SPEED CHESS BLITZ (स्पीड चेस)",
            accentColor = Color(0xFFAEEA00),
            isEnabled = config.isSpeedChessEnabled,
            outcomeMode = config.speedChessOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("speedChess", it) },
            onSelectMode = { mode ->
                repository.setSpeedChessControl(mode)
                Toast.makeText(context, "♟️ Speed Chess: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 18. FRUIT CHOP SLICER
    if (matchesExtendedFilter(30, "Fruit Chop Slicer फ्रूट चॉप", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🍍 30. FRUIT CHOP SLICER (फ्रूट चॉप)",
            accentColor = Color(0xFFFFC400),
            isEnabled = config.isFruitChopEnabled,
            outcomeMode = config.fruitChopOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("fruitChop", it) },
            onSelectMode = { mode ->
                repository.setFruitChopControl(mode)
                Toast.makeText(context, "🍍 Fruit Chop: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 19. BLOCK PUZZLE JEWEL
    if (matchesExtendedFilter(31, "Block Puzzle Jewel ब्लॉक पज़ल", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🧱 31. BLOCK PUZZLE JEWEL (ब्लॉक पज़ल)",
            accentColor = Color(0xFF00E5FF),
            isEnabled = config.isBlockPuzzleEnabled,
            outcomeMode = config.blockPuzzleOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("blockPuzzle", it) },
            onSelectMode = { mode ->
                repository.setBlockPuzzleControl(mode)
                Toast.makeText(context, "🧱 Block Puzzle: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 20. SURFER SHARK OCEAN
    if (matchesExtendedFilter(32, "Surfer Shark Ocean सर्फर शार्क", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🦈 32. SURFER SHARK OCEAN (सर्फर शार्क)",
            accentColor = Color(0xFF18FFFF),
            isEnabled = config.isSurferSharkEnabled,
            outcomeMode = config.surferSharkOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("surferShark", it) },
            onSelectMode = { mode ->
                repository.setSurferSharkControl(mode)
                Toast.makeText(context, "🦈 Surfer Shark: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 21. DRAGONGEMS CLASH
    if (matchesExtendedFilter(33, "DragonGems Clash ड्रैगन जेम्स स्लॉट", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🐉 33. DRAGONGEMS CLASH (ड्रैगन जेम्स)",
            accentColor = Color(0xFFFFD54F),
            isEnabled = config.isDragonGemsEnabled,
            outcomeMode = config.dragonGemsOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("dragonGems", it) },
            onSelectMode = { mode ->
                repository.setDragonGemsControl(mode)
                Toast.makeText(context, "🐉 DragonGems Clash: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 22. VORTEX CRASH
    if (matchesExtendedFilter(34, "Vortex Elemental Crash वोर्टेक्स", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🌀 34. VORTEX CRASH (वोर्टेक्स)",
            accentColor = Color(0xFFFF5722),
            isEnabled = config.isVortexEnabled,
            outcomeMode = config.vortexOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("vortex", it) },
            onSelectMode = { mode ->
                repository.setVortexControl(mode)
                Toast.makeText(context, "🌀 Vortex: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 23. K3 DICE LOTTERY
    if (matchesExtendedFilter(35, "K3 Dice Lottery के3 लॉटरी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎲 35. K3 DICE LOTTERY (के3 लॉटरी)",
            accentColor = Color(0xFFFF7043),
            isEnabled = config.isK3Enabled,
            outcomeMode = config.k3OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("k3", it) },
            onSelectMode = { mode ->
                repository.setK3Control(mode)
                Toast.makeText(context, "🎲 K3 Lottery: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 24. 5D LOTTERY
    if (matchesExtendedFilter(36, "5D Lottery 5डी लॉटरी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🟢 36. 5D LOTTERY (5डी लॉटरी)",
            accentColor = NeonGreen,
            isEnabled = config.is5DEnabled,
            outcomeMode = config.fiveDOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("fiveD", it) },
            onSelectMode = { mode ->
                repository.set5DControl(mode)
                Toast.makeText(context, "🟢 5D Lottery: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 25. TRX WIN HASH
    if (matchesExtendedFilter(37, "TRX Win Hash Tron टीआरएक्स लॉटरी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "⚡ 37. TRX WIN HASH (टीआरएक्स लॉटरी)",
            accentColor = Color(0xFFAB47BC),
            isEnabled = config.isTrxWinEnabled,
            outcomeMode = config.trxWinOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("trxWin", it) },
            onSelectMode = { mode ->
                repository.setTrxWinControl(mode)
                Toast.makeText(context, "⚡ TRX Win: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 26. MOTO RACING LOTTERY
    if (matchesExtendedFilter(38, "Moto Racing Superbike Lottery मोटो रेसिंग", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🏍️ 38. MOTO RACING LOTTERY (मोटो रेसिंग)",
            accentColor = NeonRed,
            isEnabled = config.isMotoRacingEnabled,
            outcomeMode = config.motoRacingOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("motoRacing", it) },
            onSelectMode = { mode ->
                repository.setMotoRacingControl(mode)
                Toast.makeText(context, "🏍️ Moto Racing: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 27. LIMBO 91 CLASSIC
    if (matchesExtendedFilter(39, "Limbo 91 91 Club Target Multiplier लिम्बो", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🚀 39. LIMBO 91 CLASSIC (91 क्लब)",
            accentColor = NeonGreen,
            isEnabled = config.isLimbo91Enabled,
            outcomeMode = config.limbo91OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("limbo91", it) },
            onSelectMode = { mode ->
                repository.setLimbo91Control(mode)
                Toast.makeText(context, "🚀 Limbo 91: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 28. PLINKO 91 PRO
    if (matchesExtendedFilter(40, "Plinko 91 Pro 91 Club Pinball Pyramid प्लिंको", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🔵 40. PLINKO 91 PRO (91 क्लब)",
            accentColor = Color(0xFF00E5FF),
            isEnabled = config.isPlinko91Enabled,
            outcomeMode = config.plinko91OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("plinko91", it) },
            onSelectMode = { mode ->
                repository.setPlinko91Control(mode)
                Toast.makeText(context, "🔵 Plinko 91 Pro: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 29. DICE 91 PRECISION
    if (matchesExtendedFilter(41, "Dice 91 Over Under 91 Club डाइस", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎲 41. DICE 91 PRECISION (91 क्लब)",
            accentColor = GoldPrimary,
            isEnabled = config.isDice91Enabled,
            outcomeMode = config.dice91OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("dice91", it) },
            onSelectMode = { mode ->
                repository.setDice91Control(mode)
                Toast.makeText(context, "🎲 Dice 91: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 42. DAMAN HI-LO CARD
    if (matchesExtendedFilter(42, "Daman Hi-Lo Card हाई-लो", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🃏 42. DAMAN HI-LO CARD",
            accentColor = Color(0xFF00E676),
            isEnabled = config.isDamanHiLoEnabled,
            outcomeMode = config.damanHiLoOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanHiLo", it) },
            onSelectMode = { mode ->
                repository.setDamanHiLoControl(mode)
                Toast.makeText(context, "🃏 Daman Hi-Lo: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 43. DAMAN GOAL SHOOTOUT
    if (matchesExtendedFilter(43, "Daman Goal Football Shootout गोल", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "⚽ 43. DAMAN GOAL SHOOTOUT",
            accentColor = Color(0xFF00B0FF),
            isEnabled = config.isDamanGoalEnabled,
            outcomeMode = config.damanGoalOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanGoal", it) },
            onSelectMode = { mode ->
                repository.setDamanGoalControl(mode)
                Toast.makeText(context, "⚽ Daman Goal: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 44. DAMAN TOWER CLIMB
    if (matchesExtendedFilter(44, "Daman Tower Climb टावर", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🏰 44. DAMAN TOWER CLIMB",
            accentColor = GoldPrimary,
            isEnabled = config.isDamanTowerEnabled,
            outcomeMode = config.damanTowerOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanTower", it) },
            onSelectMode = { mode ->
                repository.setDamanTowerControl(mode)
                Toast.makeText(context, "🏰 Daman Tower: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 45. MEGA FISHING (JILI OCEAN)
    if (matchesExtendedFilter(45, "Mega Fishing Jili Ocean फिशिंग", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🐠 45. MEGA FISHING (JILI)",
            accentColor = Color(0xFF18FFFF),
            isEnabled = config.isDamanFishingEnabled,
            outcomeMode = config.damanFishingOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanFishing", it) },
            onSelectMode = { mode ->
                repository.setDamanFishingControl(mode)
                Toast.makeText(context, "🐠 Mega Fishing: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 46. DAMAN KENO 10-BALL
    if (matchesExtendedFilter(46, "Daman Keno Lottery केनो", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎱 46. DAMAN KENO 10-BALL",
            accentColor = Color(0xFFE040FB),
            isEnabled = config.isDamanKenoEnabled,
            outcomeMode = config.damanKenoOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanKeno", it) },
            onSelectMode = { mode ->
                repository.setDamanKenoControl(mode)
                Toast.makeText(context, "🎱 Daman Keno: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 47. 7 UP DOWN LUCKY DICE
    if (matchesExtendedFilter(47, "7 Up Down Lucky Dice 7 अप डाउन", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎲 47. 7 UP DOWN (LUCKY 7)",
            accentColor = Color(0xFFFF5252),
            isEnabled = config.isDaman7UpDownEnabled,
            outcomeMode = config.daman7UpDownOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("daman7UpDown", it) },
            onSelectMode = { mode ->
                repository.setDaman7UpDownControl(mode)
                Toast.makeText(context, "🎲 7 Up Down: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 48. JHANDI MUNDA (LANGUR BURJA)
    if (matchesExtendedFilter(48, "Jhandi Munda Langur Burja झंडी मुंडा", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "👑 48. JHANDI MUNDA",
            accentColor = Color(0xFFFF9100),
            isEnabled = config.isDamanJhandiMundaEnabled,
            outcomeMode = config.damanJhandiMundaOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanJhandiMunda", it) },
            onSelectMode = { mode ->
                repository.setDamanJhandiMundaControl(mode)
                Toast.makeText(context, "👑 Jhandi Munda: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 49. DAMAN COIN FLIP STREAK
    if (matchesExtendedFilter(49, "Coin Flip Heads Tails कॉइन फ्लिप", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🪙 49. DAMAN COIN FLIP",
            accentColor = GoldPrimary,
            isEnabled = config.isDamanCoinFlipEnabled,
            outcomeMode = config.damanCoinFlipOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("damanCoinFlip", it) },
            onSelectMode = { mode ->
                repository.setDamanCoinFlipControl(mode)
                Toast.makeText(context, "🪙 Coin Flip: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 50. WINFIX EXCHANGE CRICKET
    if (matchesExtendedFilter(50, "Winfix Cricket Exchange Back Lay विनफिक्स क्रिकेट", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🏏 50. WINFIX CRICKET EXCHANGE",
            accentColor = Color(0xFF00E5FF),
            isEnabled = config.isWinfixExchangeEnabled,
            outcomeMode = config.winfixExchangeOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixExchange", it) },
            onSelectMode = { mode ->
                repository.setWinfixExchangeControl(mode)
                Toast.makeText(context, "🏏 Winfix Exchange: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 51. WINFIX AMAR AKBAR ANTHONY
    if (matchesExtendedFilter(51, "Winfix Amar Akbar Anthony AAA अमर अकबर एंथनी", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🎬 51. AMAR AKBAR ANTHONY (WINFIX)",
            accentColor = Color(0xFFE040FB),
            isEnabled = config.isWinfixAaaEnabled,
            outcomeMode = config.winfixAaaOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixAaa", it) },
            onSelectMode = { mode ->
                repository.setWinfixAaaControl(mode)
                Toast.makeText(context, "🎬 Winfix AAA: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 52. WINFIX 32 CARDS CASINO
    if (matchesExtendedFilter(52, "Winfix 32 Cards Casino Player 8 9 10 11", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🃏 52. WINFIX 32 CARDS CASINO",
            accentColor = Color(0xFFFFD54F),
            isEnabled = config.isWinfix32CardsEnabled,
            outcomeMode = config.winfix32CardsOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfix32Cards", it) },
            onSelectMode = { mode ->
                repository.setWinfix32CardsControl(mode)
                Toast.makeText(context, "🃏 Winfix 32 Cards: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 53. WINFIX TEEN PATTI 20-20
    if (matchesExtendedFilter(53, "Winfix Teen Patti 20-20 तीन पत्ती", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "♠️ 53. TEEN PATTI 20-20 (WINFIX)",
            accentColor = Color(0xFF00E676),
            isEnabled = config.isWinfixTp2020Enabled,
            outcomeMode = config.winfixTp2020OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixTp2020", it) },
            onSelectMode = { mode ->
                repository.setWinfixTp2020Control(mode)
                Toast.makeText(context, "♠️ Winfix TP 20-20: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 54. WINFIX ANDAR BAHAR EXPRESS
    if (matchesExtendedFilter(54, "Winfix Andar Bahar Express अंदर बाहर", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🔴 54. ANDAR BAHAR EXPRESS (WINFIX)",
            accentColor = Color(0xFFFF5252),
            isEnabled = config.isWinfixAndarBaharEnabled,
            outcomeMode = config.winfixAndarBaharOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixAndarBahar", it) },
            onSelectMode = { mode ->
                repository.setWinfixAndarBaharControl(mode)
                Toast.makeText(context, "🔴 Winfix Andar Bahar: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 55. WINFIX LUCKY 7 CARD
    if (matchesExtendedFilter(55, "Winfix Lucky 7 Card High Low लकी 7", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "7️⃣ 55. WINFIX LUCKY 7 CARD",
            accentColor = GoldPrimary,
            isEnabled = config.isWinfixLucky7Enabled,
            outcomeMode = config.winfixLucky7OutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixLucky7", it) },
            onSelectMode = { mode ->
                repository.setWinfixLucky7Control(mode)
                Toast.makeText(context, "7️⃣ Winfix Lucky 7: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 56. WINFIX INSTANT WORLI MATKA
    if (matchesExtendedFilter(56, "Winfix Instant Worli Matka वरली मटका", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🔮 56. INSTANT WORLI MATKA (WINFIX)",
            accentColor = Color(0xFFFF9100),
            isEnabled = config.isWinfixWorliMatkaEnabled,
            outcomeMode = config.winfixWorliMatkaOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixWorliMatka", it) },
            onSelectMode = { mode ->
                repository.setWinfixWorliMatkaControl(mode)
                Toast.makeText(context, "🔮 Winfix Worli Matka: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 57. WINFIX BACCARAT PRO
    if (matchesExtendedFilter(57, "Winfix Baccarat Pro VIP बकाराट", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "👑 57. WINFIX BACCARAT PRO",
            accentColor = Color(0xFF00B0FF),
            isEnabled = config.isWinfixBaccaratEnabled,
            outcomeMode = config.winfixBaccaratOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("winfixBaccarat", it) },
            onSelectMode = { mode ->
                repository.setWinfixBaccaratControl(mode)
                Toast.makeText(context, "👑 Winfix Baccarat: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 58. BLACKJACK 21 ROYAL
    if (matchesExtendedFilter(58, "Blackjack 21 Royal Casino ब्लैकजैक", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🃏 58. BLACKJACK 21 ROYAL",
            accentColor = EmeraldAccent,
            isEnabled = config.isBlackjackEnabled,
            outcomeMode = config.blackjackOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("blackjack", it) },
            onSelectMode = { mode ->
                repository.setBlackjackControl(mode)
                Toast.makeText(context, "🃏 Blackjack 21: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 59. TEXAS HOLD'EM POKER VIP
    if (matchesExtendedFilter(59, "Texas Hold'em Poker VIP Tournament पोकर", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "♠️ 59. TEXAS HOLD'EM POKER",
            accentColor = GoldPrimary,
            isEnabled = config.isTexasPokerEnabled,
            outcomeMode = config.texasPokerOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("texasPoker", it) },
            onSelectMode = { mode ->
                repository.setTexasPokerControl(mode)
                Toast.makeText(context, "♠️ Texas Hold'em Poker: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 60. CRASH DUEL X (SMARTSOFT WILD WEST TUG OF WAR)
    if (matchesExtendedFilter(60, "CrashDuelX Crash Duel X SmartSoft Wild West Tug of War Sheriff Outlaw", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        ExtendedGameControlCard(
            title = "🤠 60. CRASH DUEL X (SMARTSOFT)",
            accentColor = Color(0xFFFFB300),
            isEnabled = config.isCrashDuelXEnabled,
            outcomeMode = config.crashDuelXOutcomeMode,
            onToggleEnabled = { repository.toggleNewGame("crashDuelX", it) },
            onSelectMode = { mode ->
                repository.setCrashDuelXControl(mode)
                Toast.makeText(context, "🤠 CrashDuelX: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 60. 250 LUXURY CASINO GAMES ARENA SUITE CONTROL
    if (matchesExtendedFilter(60, "250 Luxury Casino Games Arena Suite 250 नए गेम्स Turbo Drift Mines Wheel", searchQuery, categoryFilter)) item {
        val context = LocalContext.current
        val totalNewGames = com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES.size
        val enabledFiftyCount = totalNewGames - config.disabledFiftyGameIds.count { id ->
            com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES.any { it.id == id }
        }
        ExtendedGameControlCard(
            title = "👑 60. $totalNewGames LUXURY CASINO ARENA ($enabledFiftyCount/$totalNewGames ON)",
            accentColor = Color(0xFFFFD54F),
            isEnabled = enabledFiftyCount > 0,
            outcomeMode = config.fiftyGamesOutcomeMode,
            onToggleEnabled = { repository.toggleAllFiftyGames(it) },
            onSelectMode = { mode ->
                repository.setFiftyGamesOutcomeMode(mode)
                Toast.makeText(context, "👑 $totalNewGames Luxury Casino Outcome: $mode", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun ExtendedGameControlCard(
    title: String,
    accentColor: Color,
    isEnabled: Boolean,
    outcomeMode: String,
    includeFixed: Boolean = false,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMode: (String) -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(accentColor, DarkBorder))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    color = accentColor,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(checkedThumbColor = accentColor)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "खिलाड़ी जीतेगा कि हारेगा? (Cloud Sync):",
                    color = GoldLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                val statusLabel = when (outcomeMode) {
                    "PLAYER_WIN" -> "ACTIVE: YES ✅"
                    "HOUSE_WIN" -> "ACTIVE: NO ❌"
                    "FIXED" -> "ACTIVE: FIXED 🎯"
                    else -> "ACTIVE: FAIR ⚖️"
                }
                val statusColor = when (outcomeMode) {
                    "PLAYER_WIN" -> NeonGreen
                    "HOUSE_WIN" -> NeonRed
                    "FIXED" -> GoldPrimary
                    else -> RoyalBlue
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val modes = buildList {
                    add("HOUSE_WIN" to "NO (हारेगा ❌)")
                    add("PLAYER_WIN" to "YES (जीतेगा ✅)")
                    add("FAIR" to "FAIR ⚖️")
                    if (includeFixed) add("FIXED" to "FIXED 🎯")
                }
                modes.forEach { (modeKey, label) ->
                    val selected = outcomeMode == modeKey
                    val bg = when {
                        !selected -> DarkSurfaceVariant
                        modeKey == "PLAYER_WIN" -> NeonGreen
                        modeKey == "HOUSE_WIN" -> NeonRed
                        modeKey == "FIXED" -> GoldPrimary
                        else -> RoyalBlue
                    }
                    val txtColor = when {
                        !selected -> TextPrimary
                        modeKey == "HOUSE_WIN" -> Color.White
                        else -> Color.Black
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) BorderStroke(1.5.dp, Color.White) else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clickable { onSelectMode(modeKey) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = txtColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            if (extraContent != null) {
                extraContent()
            }
        }
    }
}
