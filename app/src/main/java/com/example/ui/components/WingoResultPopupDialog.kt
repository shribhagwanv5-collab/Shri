package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.BigSmallChoice
import com.example.model.ParityColor
import com.example.model.RoundSettlementSummary
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun WingoResultPopupDialog(
    settlement: RoundSettlementSummary,
    gamePeriodLabel: String = "Period: WinGo 30sec",
    onDismiss: () -> Unit
) {
    val isUserWon = settlement.wonAmount > 0.0
    var autoCloseTimer by remember { mutableIntStateOf(4) }

    LaunchedEffect(settlement.periodId, settlement.timestamp) {
        while (autoCloseTimer > 0) {
            delay(1000L)
            autoCloseTimer--
        }
        onDismiss()
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            border = BorderStroke(
                2.dp,
                if (isUserWon) LuxuryBrushes.goldBezelHorizontal
                else Brush.horizontalGradient(listOf(NeonRed, GoldBronze, NeonRed))
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LuxuryBrushes.obsidianPopupCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(
                                if (isUserWon) Brush.radialGradient(listOf(GoldCream, GoldPrimary, GoldBronze))
                                else Brush.radialGradient(listOf(Color(0xFFFF6B8B), NeonRed, Color(0xFF6B0F24)))
                            )
                            .border(2.5.dp, if (isUserWon) GoldCream else NeonRed, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUserWon) Icons.Default.EmojiEvents else Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = if (isUserWon) DarkBackground else Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isUserWon) "ROYAL WINGO WIN" else "ROUND SETTLED",
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        color = if (isUserWon) GoldCream else Color(0xFFFF8A9E),
                        fontSize = 20.sp,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (isUserWon)
                            "बधाई हो! आपने ₹${settlement.wonAmount.toInt()} जीता!"
                        else
                            "इस राउंड में आपने ₹${settlement.totalBetAmount.toInt()} हारा!",
                        fontWeight = FontWeight.Bold,
                        color = if (isUserWon) EmeraldAccent else Color(0xFFFFB4C2),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Result Beads Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Result:", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                        settlement.colors.forEach { col ->
                            val badgeColor = when (col) {
                                ParityColor.GREEN -> EmeraldAccent
                                ParityColor.VIOLET -> RoyalViolet
                                else -> NeonRed
                            }
                            Surface(
                                color = badgeColor,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = col.name.lowercase().replaceFirstChar { it.uppercase() },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(LuxuryBrushes.goldButtonGradient)
                                .border(1.dp, GoldCream, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${settlement.winningNumber}",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }

                        Surface(
                            color = if (settlement.choice == BigSmallChoice.BIG) GoldPrimary.copy(alpha = 0.22f) else RoyalBlue.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (settlement.choice == BigSmallChoice.BIG) GoldPrimary else RoyalBlue)
                        ) {
                            Text(
                                text = if (settlement.choice == BigSmallChoice.BIG) "Big" else "Small",
                                color = GoldCream,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Obsidian Ticket Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LuxuryBrushes.velvetWalletGradient)
                            .border(
                                1.2.dp,
                                if (isUserWon) ChampagneGold.copy(alpha = 0.7f) else NeonRed.copy(alpha = 0.55f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isUserWon)
                                    "WIN +₹${String.format("%.2f", settlement.wonAmount)}"
                                else
                                    "LOSE -₹${String.format("%.2f", settlement.totalBetAmount)}",
                                fontWeight = FontWeight.Black,
                                color = if (isUserWon) NeonGreen else NeonRed,
                                fontSize = 24.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Bet Played: ₹${settlement.totalBetAmount.toInt()}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$gamePeriodLabel • #${settlement.periodId}",
                                color = GoldAccent.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$autoCloseTimer seconds auto close",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(DarkCardSurface)
                            .border(1.2.dp, ChampagneGold.copy(alpha = 0.5f), CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close Result Dialog",
                            tint = GoldCream,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
