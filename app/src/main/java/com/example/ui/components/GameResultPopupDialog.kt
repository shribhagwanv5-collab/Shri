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
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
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
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun GameResultPopupDialog(
    gameTitle: String,
    betAmount: Double,
    wonAmount: Double,
    detailText: String = "",
    autoCloseSeconds: Int = 4,
    onDismiss: () -> Unit
) {
    val isFullWin = wonAmount >= betAmount && wonAmount > 0.0
    val isPartialReturn = wonAmount > 0.0 && wonAmount < betAmount
    val netLoss = (betAmount - wonAmount).coerceAtLeast(0.0)
    var autoCloseTimer by remember { mutableIntStateOf(autoCloseSeconds) }

    LaunchedEffect(gameTitle, betAmount, wonAmount, detailText) {
        autoCloseTimer = autoCloseSeconds
        while (autoCloseTimer > 0) {
            delay(1000L)
            autoCloseTimer--
        }
        onDismiss()
    }

    val accentColor = when {
        isFullWin -> GoldPrimary
        isPartialReturn -> WarningOrange
        else -> NeonRed
    }

    fun formatMoney(value: Double): String {
        return if (value % 1.0 == 0.0) "${value.toInt()}" else String.format("%.2f", value)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            border = BorderStroke(
                2.dp,
                if (isFullWin) LuxuryBrushes.goldBezelHorizontal
                else Brush.horizontalGradient(listOf(accentColor, GoldBronze, accentColor))
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp)
                .testTag("game_result_popup")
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
                    // Royal Emblem Medallion
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFullWin -> Brush.radialGradient(listOf(GoldCream, GoldPrimary, GoldBronze))
                                    isPartialReturn -> Brush.radialGradient(listOf(Color(0xFFFFD180), WarningOrange, Color(0xFF9A3412)))
                                    else -> Brush.radialGradient(listOf(Color(0xFFFF6B8B), NeonRed, Color(0xFF6B0F24)))
                                }
                            )
                            .border(2.5.dp, if (isFullWin) GoldCream else accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFullWin) Icons.Default.EmojiEvents else Icons.Default.SentimentVeryDissatisfied,
                            contentDescription = if (isFullWin) "Winner Trophy" else "Loss Result",
                            tint = if (isFullWin) DarkBackground else Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = when {
                            isFullWin -> "ROYAL VICTORY"
                            isPartialReturn -> "HALF RETURN (0.5X)"
                            else -> "BETTER LUCK NEXT ROUND"
                        },
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        color = when {
                            isFullWin -> GoldCream
                            isPartialReturn -> WarningOrange
                            else -> Color(0xFFFF8A9E)
                        },
                        fontSize = 20.sp,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            isFullWin -> "बधाई हो! आपने ₹${formatMoney(wonAmount)} जीता!"
                            isPartialReturn -> "आपको ₹${formatMoney(wonAmount)} मिला • ₹${formatMoney(netLoss)} Loss"
                            else -> "इस राउंड में आपने ₹${formatMoney(betAmount)} Loss किया!"
                        },
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isFullWin -> EmeraldAccent
                            isPartialReturn -> GoldLight
                            else -> Color(0xFFFFB4C2)
                        },
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )

                    if (detailText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = DarkCardSurface.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = detailText,
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Obsidian VIP Settlement Ticket
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LuxuryBrushes.velvetWalletGradient)
                            .border(
                                width = 1.2.dp,
                                color = if (isFullWin) ChampagneGold.copy(alpha = 0.7f) else NeonRed.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when {
                                    isFullWin -> "WIN +₹${formatMoney(wonAmount)}"
                                    isPartialReturn -> "RETURN ₹${formatMoney(wonAmount)} (LOSS -₹${formatMoney(netLoss)})"
                                    else -> "LOSS -₹${formatMoney(betAmount)}"
                                },
                                fontWeight = FontWeight.Black,
                                color = when {
                                    isFullWin -> NeonGreen
                                    isPartialReturn -> WarningOrange
                                    else -> NeonRed
                                },
                                fontSize = if (isPartialReturn) 16.sp else 24.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Bet Played: ₹${formatMoney(betAmount)}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$gameTitle • 51CLUB VIP",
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isFullWin) LuxuryBrushes.goldButtonGradient
                                    else Brush.horizontalGradient(listOf(DarkSurfaceVariant, DarkCardSurface))
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isFullWin) GoldCream else ChampagneGold.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onDismiss() }
                                .testTag("popup_continue_btn")
                        ) {
                            Text(
                                text = "OK / CONTINUE",
                                color = if (isFullWin) DarkBackground else GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                letterSpacing = 0.5.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(DarkCardSurface)
                                .border(1.dp, ChampagneGold.copy(alpha = 0.4f), CircleShape)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close Result Popup",
                                tint = GoldCream,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
