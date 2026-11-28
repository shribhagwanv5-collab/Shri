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
import com.example.model.FortunePrizeItem
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FortuneCatchScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val scope = rememberCoroutineScope()
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0

    var selectedBet by remember { mutableStateOf(50.0) }
    var isClawDropping by remember { mutableStateOf(false) }
    var caughtPrize by remember { mutableStateOf<FortunePrizeItem?>(null) }
    var lastWinnings by remember { mutableStateOf<Double?>(null) }
    var statusText by remember { mutableStateOf("Drop the golden claw to grab treasures up to 10x!") }

    val clawOffsetY by animateFloatAsState(
        targetValue = if (isClawDropping) 120f else 0f,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "claw_offset"
    )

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
                                .testTag("fortune_catch_back_btn")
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
                                    text = "FORTUNE CATCH",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = Color(0xFFFFD700),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "CLAW",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .background(Color(0xFFFFD700), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "Grab prize items & win real cash",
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
                type = GameLogoType.FORTUNE_CATCH,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Claw Machine Chamber
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(2.dp, Brush.verticalGradient(listOf(Color(0xFFFFD700), Color(0xFFFF6D00))))
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Claw Apparatus
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.offset(y = clawOffsetY.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(50.dp + (clawOffsetY * 0.5f).dp)
                                .background(Color(0xFF94A3B8))
                        )
                        Text(text = "🦾", fontSize = 42.sp)

                        if (caughtPrize != null && !isClawDropping) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(caughtPrize!!.colorHex),
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = caughtPrize!!.emoji, fontSize = 24.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${caughtPrize!!.name} (${caughtPrize!!.multiplier}x)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Treasure Pit
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(70.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xFF1E293B))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "👑", fontSize = 28.sp)
                            Text(text = "💎", fontSize = 28.sp)
                            Text(text = "🏺", fontSize = 28.sp)
                            Text(text = "🪙", fontSize = 28.sp)
                            Text(text = "🥈", fontSize = 28.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Result Text
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Text(
                    text = statusText,
                    color = if (lastWinnings != null && lastWinnings!! > 0) Color(0xFF00E676) else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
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
                                    .clickable(enabled = !isClawDropping) { selectedBet = bet },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFFFFD700) else Color(0xFF0F172A),
                                border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0xFF334155))
                            ) {
                                Text(
                                    text = "₹${bet.toInt()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (isClawDropping) return@Button
                            if (walletBalance < selectedBet) {
                                statusText = "❌ Insufficient balance! Please deposit to play."
                                onNavigateToWallet()
                                return@Button
                            }

                            scope.launch {
                                isClawDropping = true
                                statusText = "Claw descending into the treasure pit..."
                                delay(1100)

                                repository.playFortuneCatch(selectedBet) { prize, win ->
                                    caughtPrize = prize
                                    lastWinnings = win
                                    if (win > 0) {
                                        statusText = "🎉 Caught ${prize.name}! Won ₹${win} (${prize.multiplier}x)!"
                                    } else {
                                        statusText = "Claw slipped! Better luck next drop."
                                    }
                                }

                                delay(1000)
                                isClawDropping = false
                            }
                        },
                        enabled = !isClawDropping,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("fortune_catch_drop_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isClawDropping) "GRABBING TREASURE..." else "DROP CLAW (₹${selectedBet.toInt()}) 🦾",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.Black
                        )
                    }
                }
            }

            InGameBetHistorySection(
                screen = AppScreen.FORTUNE_CATCH,
                repository = repository
            )
        }
    }
}
