package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.HotSymbol
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.GameResultPopupDialog
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MultiHot5Screen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var lastRoundBet by remember { mutableStateOf(50.0) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }
    var lastMatchCount by remember { mutableStateOf(0) }
    var showResultPopup by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Spin all 5 reels! Match 3, 4 or 5 hot symbols to win up to 150x!") }

    val defaultSymbols = remember {
        listOf(
            HotSymbol(7, "Flaming 7", "🔥7️⃣", 50.0, 0xFFFF3D00),
            HotSymbol(5, "Burning Bell", "🔔", 8.0, 0xFFFFD700),
            HotSymbol(6, "Fiery Star", "⭐", 15.0, 0xFFFFAB00),
            HotSymbol(1, "Hot Cherry", "🍒", 1.5, 0xFFFF1744),
            HotSymbol(7, "Flaming 7", "🔥7️⃣", 50.0, 0xFFFF3D00)
        )
    }
    var currentReels by remember { mutableStateOf(defaultSymbols) }

    Scaffold(
        topBar = {
            Surface(
                color = DarkSurface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .testTag("multi_hot_5_back_btn")
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "MULTI HOT 5",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = Color(0xFFFF3D00),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "5-REEL",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .background(Color(0xFFFF3D00), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "Flaming 7s & Hot Vegas lines",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier.clickable { onNavigateToWallet() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = "🪙", fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "₹${String.format("%.2f", walletBalance)}",
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GameLogoBadge(
                type = GameLogoType.MULTI_HOT_5,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 5-Reel Slot Housing
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0B132B),
                border = BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFF3D00), Color(0xFFFFD700))))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🔥 5 BLAZING PAYLINES 🔥",
                        color = Color(0xFFFFAB00),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 5 Reels Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentReels.forEachIndexed { index, symbol ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF1E293B),
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isSpinning) Color(0xFFFF3D00) else Color(symbol.colorHex)
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = if (isSpinning) "🌀" else symbol.emoji,
                                            fontSize = 24.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${symbol.multiplier}x",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(symbol.colorHex)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = statusText,
                        color = if (lastWinnings != null && lastWinnings!! > 0) Color(0xFF00E676) else TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Controls
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "CHOOSE BET AMOUNT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { bet ->
                            val isSelected = selectedBet == bet
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isSpinning) { selectedBet = bet },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFFFF3D00) else Color(0xFF0F172A),
                                border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0xFF334155))
                            ) {
                                Text(
                                    text = "₹${bet.toInt()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.White else TextPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (isSpinning) return@Button
                            if (walletBalance < selectedBet) {
                                statusText = "❌ Insufficient balance! Please deposit to spin."
                                onNavigateToWallet()
                                return@Button
                            }

                            scope.launch {
                                isSpinning = true
                                lastRoundBet = selectedBet
                                showResultPopup = false
                                statusText = "Reels are flaming hot & rolling..."

                                val started = repository.playMultiHot5(selectedBet) { reels, win, matches ->
                                    currentReels = reels
                                    lastWinnings = win
                                    lastMatchCount = matches
                                    if (win > 0) {
                                        statusText = "🔥 BLAZING WIN! $matches matching symbols! Won ₹${win}!"
                                    } else {
                                        statusText = "No line completed. Try next hot spin!"
                                    }
                                }

                                if (started) {
                                    delay(1200)
                                    showResultPopup = true
                                }
                                isSpinning = false
                            }
                        },
                        enabled = !isSpinning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("multi_hot_5_spin_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D00)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isSpinning) "SPINNING REELS..." else "SPIN MULTI HOT 5 (₹${selectedBet.toInt()}) 🔥",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.MULTI_HOT_5,
                repository = repository
            )
        }
    }

    if (showResultPopup && lastWinnings != null) {
        GameResultPopupDialog(
            gameTitle = "Multi Hot 5 Slots",
            betAmount = lastRoundBet,
            wonAmount = lastWinnings!!,
            detailText = if (lastWinnings!! > 0) "$lastMatchCount Matching Symbols!" else "No Winning Line",
            onDismiss = { showResultPopup = false }
        )
    }
}
