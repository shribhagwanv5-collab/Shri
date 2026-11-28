package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.ui.components.CasinoChipSelectorRow
import com.example.ui.components.GameResultAlertBanner
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.NewGameTopBar
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

private data class BichoAnimal(
    val id: Int,
    val name: String,
    val emoji: String,
    val numbersLabel: String,
    val isHot: Boolean = false,
    val isCold: Boolean = false
)

private enum class BichoBetMode(val label: String, val maxSelect: Int, val payoutMult: Double) {
    SIMPLE("SIMPLE", 1, 18.0),
    DOUBLE("DOUBLE", 2, 9.0),
    TRIPLE("TRIPLE", 3, 6.0),
    QUADRA("QUADRA", 4, 4.5),
    PENTA("PENTA", 5, 3.6),
    NUMBERS("NUMBERS", 1, 60.0)
}

@Composable
fun BichoScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val coroutineScope = rememberCoroutineScope()

    val animals = remember {
        listOf(
            BichoAnimal(1, "Ostrich", "🐦", "01-02-03-04"),
            BichoAnimal(2, "Eagle", "🦅", "05-06-07-08"),
            BichoAnimal(3, "Donkey", "🫏", "09-10-11-12", isCold = true),
            BichoAnimal(4, "Butterfly", "🦋", "13-14-15-16"),
            BichoAnimal(5, "Dog", "🐕", "17-18-19-20"),
            BichoAnimal(6, "Goat", "🐐", "21-22-23-24"),
            BichoAnimal(7, "Sheep", "🐑", "25-26-27-28"),
            BichoAnimal(8, "Camel", "🐪", "29-30-31-32"),
            BichoAnimal(9, "Snake", "🐍", "33-34-35-36"),
            BichoAnimal(10, "Rabbit", "🐇", "37-38-39-40"),
            BichoAnimal(11, "Horse", "🐎", "41-42-43-44", isCold = true),
            BichoAnimal(12, "Elephant", "🐘", "45-46-47-48", isHot = true),
            BichoAnimal(13, "Rooster", "🐓", "49-50-51-52"),
            BichoAnimal(14, "Cat", "🐈", "53-54-55-56", isCold = true),
            BichoAnimal(15, "Alligator", "🐊", "57-58-59-60"),
            BichoAnimal(16, "Lion", "🦁", "61-62-63-64"),
            BichoAnimal(17, "Monkey", "🦍", "65-66-67-68", isHot = true),
            BichoAnimal(18, "Pig", "🐖", "69-70-71-72"),
            BichoAnimal(19, "Peacock", "🦚", "73-74-75-76"),
            BichoAnimal(20, "Turkey", "🦃", "77-78-79-80", isHot = true),
            BichoAnimal(21, "Bull", "🐂", "81-82-83-84", isCold = true),
            BichoAnimal(22, "Tiger", "🐅", "85-86-87-88", isHot = true),
            BichoAnimal(23, "Bear", "🐻", "89-90-91-92", isCold = true),
            BichoAnimal(24, "Deer", "🦌", "93-94-95-96"),
            BichoAnimal(25, "Cow", "🐄", "97-98-99-00", isHot = true)
        )
    }

    var selectedMode by remember { mutableStateOf(BichoBetMode.SIMPLE) }
    var selectedAnimals by remember { mutableStateOf<List<Int>>(listOf(12)) }
    var lastBetAnimals by remember { mutableStateOf<List<Int>>(listOf(12)) }
    var betAmount by remember { mutableStateOf(20.0) }

    var isDrawing by remember { mutableStateOf(false) }
    var winningAnimal by remember { mutableStateOf<BichoAnimal?>(null) }
    var drawnNumber by remember { mutableStateOf<String?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultIsWin by remember { mutableStateOf(false) }

    fun toggleAnimal(id: Int) {
        if (isDrawing) return
        selectedAnimals = if (id in selectedAnimals) {
            selectedAnimals - id
        } else {
            val next = (selectedAnimals + id)
            if (next.size > selectedMode.maxSelect) next.takeLast(selectedMode.maxSelect) else next
        }
    }

    fun pickWinnerAnimal(): BichoAnimal {
        val forcedId = adminConfig.bichoForcedAnimal
        if (forcedId in 1..25) {
            return animals[forcedId - 1]
        }
        return when (adminConfig.bichoOutcomeMode) {
            "PLAYER_WIN" -> {
                val pickId = selectedAnimals.firstOrNull() ?: Random.nextInt(1, 26)
                animals[pickId - 1]
            }
            "HOUSE_WIN" -> {
                val nonSelected = animals.filter { it.id !in selectedAnimals }
                (if (nonSelected.isNotEmpty()) nonSelected else animals).random()
            }
            else -> animals.random()
        }
    }

    fun playDraw() {
        if (isDrawing) return
        if (selectedAnimals.isEmpty()) {
            resultIsWin = false
            resultMessage = "Select at least 1 animal from the 5x5 Jungle Board!"
            return
        }
        if (walletBalance < betAmount) {
            resultIsWin = false
            resultMessage = "❌ Insufficient balance! Please deposit to play."
            onNavigateToWallet()
            return
        }
        if (!repository.deductBetAmount(betAmount, "Bicho ${selectedMode.label} Bet")) return

        lastBetAnimals = selectedAnimals
        isDrawing = true
        resultMessage = null

        val chosen = pickWinnerAnimal()
        val numChoices = chosen.numbersLabel.split("-")
        val pickedNum = numChoices.random()

        coroutineScope.launch {
            delay(1100)
            winningAnimal = chosen
            drawnNumber = pickedNum
            val isWin = chosen.id in selectedAnimals
            if (isWin) {
                val winAmt = String.format(Locale.US, "%.2f", betAmount * selectedMode.payoutMult).toDouble()
                repository.recordWin(winAmt, "Bicho ${chosen.name} ($pickedNum)")
                resultIsWin = true
                resultMessage = "${chosen.emoji} ${chosen.name} [$pickedNum] — WON ₹${String.format(Locale.US, "%.2f", winAmt)} (${selectedMode.payoutMult}x)!"
            } else {
                repository.recordLoss(betAmount, "Bicho Draw ${chosen.name} [$pickedNum]")
                resultIsWin = false
                resultMessage = "Draw: ${chosen.emoji} ${chosen.name} [$pickedNum] — Not matched!"
            }
            isDrawing = false
        }
    }

    Scaffold(
        topBar = {
            NewGameTopBar(
                title = "BICHO LOTTERY",
                badge = "60X",
                subtitle = "Kingmidas 25-Animal Jungle Draw",
                accentColor = Color(0xFFFFB300),
                walletBalance = walletBalance,
                backTestTag = "bicho_back_btn",
                onBack = onBack,
                onNavigateToWallet = onNavigateToWallet
            )
        },
        containerColor = Color(0xFF0A1A10),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Frequency Ranking Bar (Hot / Cold)
            Surface(
                color = Color(0xFF14311E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("🔥 Result Frequency Ranking", color = Color(0xFFFFD54F), fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text(
                            text = winningAnimal?.let { "Last: ${it.emoji} ${it.name} [$drawnNumber]" } ?: "200 Rounds Stats",
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(animals.filter { it.isHot || it.isCold }) { a ->
                            Surface(
                                color = if (a.isHot) Color(0xFF4A1818) else Color(0xFF122C4A),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (a.isHot) Color(0xFFFF5722) else Color(0xFF29B6F6))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text(if (a.isHot) "🔥" else "❄️", fontSize = 10.sp)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(a.emoji, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 5x5 Jungle Board
            Surface(
                color = Color(0xFF5D4037),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, Color(0xFFA1887F)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0..4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0..4) {
                                val animal = animals[r * 5 + c]
                                val isSel = animal.id in selectedAnimals
                                val isWon = winningAnimal?.id == animal.id
                                val borderColor = when {
                                    isWon -> NeonGreen
                                    isSel -> GoldPrimary
                                    animal.isHot -> Color(0xFFFF5722)
                                    animal.isCold -> Color(0xFF29B6F6)
                                    else -> Color(0xFF4FC3F7).copy(alpha = 0.5f)
                                }
                                Surface(
                                    color = if (isSel) Color(0xFF1B5E20) else Color(0xFF184A5E),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(if (isSel || isWon) 2.2.dp else 1.dp, borderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                        .clickable(enabled = !isDrawing) { toggleAnimal(animal.id) }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(2.dp)
                                    ) {
                                        Text(animal.emoji, fontSize = 22.sp)
                                        Text(
                                            text = animal.numbersLabel,
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 7.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mode Tabs: NUMBERS / SIMPLE / DOUBLE / TRIPLE / QUADRA / PENTA
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BichoBetMode.values().toList()) { mode ->
                    val sel = selectedMode == mode
                    Surface(
                        color = if (sel) Color(0xFFFF8F00) else Color(0xFF3E2723),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) GoldLight else Color(0xFF6D4C41)),
                        modifier = Modifier.clickable(enabled = !isDrawing) {
                            selectedMode = mode
                            if (selectedAnimals.size > mode.maxSelect) {
                                selectedAnimals = selectedAnimals.take(mode.maxSelect)
                            }
                        }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (sel) Color.Black else Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "${mode.payoutMult}x",
                                color = if (sel) Color.Black else GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }

            GameResultAlertBanner(message = resultMessage, isWin = resultIsWin)

            // Bet Controls: Chip Selector + Repeat Last / Random / Play Draw
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF4E342E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CasinoChipSelectorRow(
                        chips = listOf(10.0, 20.0, 50.0, 100.0, 500.0),
                        selectedChip = betAmount,
                        enabled = !isDrawing,
                        onSelectChip = { betAmount = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { selectedAnimals = lastBetAnimals },
                            enabled = !isDrawing,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("REPEAT LAST", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                selectedAnimals = (1..25).shuffled().take(selectedMode.maxSelect)
                            },
                            enabled = !isDrawing,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD54F)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("RANDOM 🎲", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    Button(
                        onClick = { playDraw() },
                        enabled = !isDrawing,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("bicho_play_btn")
                    ) {
                        Text(
                            text = if (isDrawing) "DRAWING ANIMAL..." else "PLAY DRAW (₹${betAmount.toInt()}) 🦁",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.BICHO,
                repository = repository
            )
        }
    }
}
