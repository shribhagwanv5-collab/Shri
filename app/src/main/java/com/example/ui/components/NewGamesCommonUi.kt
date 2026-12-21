package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun NewGameTopBar(
    title: String,
    badge: String,
    subtitle: String,
    accentColor: Color,
    walletBalance: Double,
    backTestTag: String,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    logoType: GameLogoType? = null
) {
    val resolvedLogo = logoType ?: inferGameLogoType(title, backTestTag)
    Surface(
        color = DarkBackground,
        tonalElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LuxuryBrushes.obsidianSpotlightGradient)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            .testTag(backTestTag)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(DarkCardSurface)
                            .border(1.dp, ChampagneGold.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Lobby",
                            tint = GoldCream
                        )
                    }
                    if (resolvedLogo != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        GameLogoBadge(type = resolvedLogo, size = 38.dp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                fontFamily = PlayfairDisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = if (accentColor == GoldPrimary || accentColor == GoldLight) GoldCream else accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(LuxuryBrushes.goldButtonGradient)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = badge,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    color = DarkBackground,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            text = subtitle,
                            fontSize = 10.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(LuxuryBrushes.velvetWalletGradient)
                        .border(1.2.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(22.dp))
                        .clickable { onNavigateToWallet() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Wallet",
                            tint = GoldPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "₹${String.format(Locale.US, "%.2f", walletBalance)}",
                            fontWeight = FontWeight.Black,
                            color = GoldCream,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.2.dp)
                    .background(LuxuryBrushes.bottomBarTopHairline)
            )
        }
    }
}

@Composable
fun CasinoChipSelectorRow(
    chips: List<Double>,
    selectedChip: Double,
    enabled: Boolean = true,
    onSelectChip: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { chip ->
            val selected = selectedChip == chip
            val chipColor = when {
                chip >= 1000 -> Color(0xFF1E1B2E) // Obsidian Royal
                chip >= 500 -> Color(0xFF6B21A8)  // Imperial Violet
                chip >= 250 -> Color(0xFF0F766E)  // Deep Teal
                chip >= 100 -> Color(0xFF047857)  // Emerald Velvet
                chip >= 50 -> Color(0xFF9A3412)   // Amber Bronze
                chip >= 25 -> Color(0xFF1D4ED8)   // Sapphire
                chip >= 20 -> Color(0xFFB45309)   // Gold Amber
                else -> Color(0xFF9F1239)         // Ruby Crimson
            }
            val labelText = if (chip >= 1000) "1K" else "₹${chip.toInt()}"

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .scale(if (selected) 1.07f else 1f)
                    .clip(CircleShape)
                    .clickable(enabled = enabled) { onSelectChip(chip) }
            ) {
                Canvas(modifier = Modifier.size(46.dp)) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Outer active glow halo
                    if (selected) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(GoldPrimary.copy(alpha = 0.5f), Color.Transparent)
                            ),
                            radius = radius * 1.18f,
                            center = center
                        )
                    }

                    // Chip body with subtle overhead spotlight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                chipColor.copy(alpha = 0.95f),
                                Color(0xFF090C14)
                            ),
                            center = Offset(center.x, center.y * 0.65f),
                            radius = radius * 1.15f
                        ),
                        radius = radius,
                        center = center
                    )

                    // 8 Monte Carlo perimeter inlay stripes
                    val inlayColor = if (selected) GoldCream else ChampagneGold.copy(alpha = 0.72f)
                    val arcPadding = 3.dp.toPx()
                    val arcSize = Size(size.width - arcPadding * 2, size.height - arcPadding * 2)
                    val topLeft = Offset(arcPadding, arcPadding)
                    for (i in 0 until 8) {
                        drawArc(
                            color = inlayColor,
                            startAngle = i * 45f + 6f,
                            sweepAngle = 22f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }

                    // Outer metallic bezel
                    drawCircle(
                        color = if (selected) GoldCream else ChampagneGold.copy(alpha = 0.55f),
                        radius = radius - 0.8.dp.toPx(),
                        center = center,
                        style = Stroke(width = if (selected) 2.dp.toPx() else 1.2.dp.toPx())
                    )

                    // Inner brushed medallion ring
                    drawCircle(
                        color = if (selected) GoldPrimary else GoldBronze.copy(alpha = 0.65f),
                        radius = radius * 0.68f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                Text(
                    text = labelText,
                    color = if (selected) GoldCream else TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun GameResultAlertBanner(
    message: String?,
    isWin: Boolean
) {
    if (message.isNullOrBlank()) return
    val bgBrush = remember(isWin) {
        Brush.horizontalGradient(
            if (isWin) listOf(Color(0xFF07291A), Color(0xFF0E3D28), Color(0xFF07291A))
            else listOf(Color(0xFF280B12), Color(0xFF3E101B), Color(0xFF280B12))
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .border(
                width = 1.2.dp,
                color = if (isWin) ChampagneGold else NeonRed.copy(alpha = 0.85f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = message,
            color = if (isWin) GoldCream else Color(0xFFFFB4C2),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun inferGameLogoType(title: String, backTestTag: String): GameLogoType? {
    val key = "$title $backTestTag".lowercase(Locale.US)
    return when {
        "hot_cricket" in key || "hot cricket" in key -> GameLogoType.HOT_CRICKET
        "trainx" in key || "train x" in key -> GameLogoType.TRAINX
        "tornado" in key -> GameLogoType.TORNADO_ROULETTE
        "carx" in key -> GameLogoType.CARX
        "bicho" in key -> GameLogoType.BICHO
        "rollx_smart" in key || "rollx wheel" in key || "rollx pro" in key -> GameLogoType.ROLLX_SMARTSOFT
        "triple" in key -> GameLogoType.TRIPLE_CHANCE
        "mini_roulette" in key || "mini roulette" in key -> GameLogoType.MINI_ROULETTE
        "blackjack" in key -> GameLogoType.BLACKJACK_21
        "texas" in key || "hold'em" in key || "holdem" in key -> GameLogoType.TEXAS_HOLDEM_POKER
        "crashduel" in key || "crash duel" in key -> GameLogoType.CRASH_DUEL_X
        "fish" in key || "prawn" in key || "crab" in key -> GameLogoType.FISH_PRAWN_CRAB
        "poker" in key -> GameLogoType.POKER_ROULETTE
        "mine_island" in key || "mine island" in key -> GameLogoType.MINE_ISLAND
        "rummy" in key -> GameLogoType.ROYAL_RUMMY
        "pool" in key -> GameLogoType.POOL_CHAMPS
        "snake" in key || "ladder" in key -> GameLogoType.SNAKES_NUMBERS
        "bingo" in key -> GameLogoType.BINGO_SKILL
        "carrom" in key -> GameLogoType.CARROM
        "dart" in key -> GameLogoType.FRUIT_DART
        "chess" in key -> GameLogoType.SPEED_CHESS
        "chop" in key || "slicer" in key -> GameLogoType.FRUIT_CHOP
        "block" in key -> GameLogoType.BLOCK_PUZZLE
        "shark" in key || "surfer" in key -> GameLogoType.SURFER_SHARK
        "dragongems" in key || "dragon gems" in key -> GameLogoType.DRAGONGEMS_CLASH
        "vortex" in key -> GameLogoType.VORTEX
        "k3" in key -> GameLogoType.K3_LOTTERY
        "5d" in key || "five d" in key -> GameLogoType.FIVE_D_LOTTERY
        "trx" in key -> GameLogoType.TRX_WIN
        "moto" in key -> GameLogoType.MOTO_RACING
        "limbo" in key -> GameLogoType.LIMBO_91
        "plinko" in key -> GameLogoType.PLINKO_91
        "dice" in key -> GameLogoType.DICE_91
        "hi-lo" in key || "hilo" in key -> GameLogoType.DAMAN_HILO
        "goal" in key || "football" in key -> GameLogoType.DAMAN_GOAL
        "tower" in key -> GameLogoType.DAMAN_TOWER
        "fishing" in key -> GameLogoType.DAMAN_MEGA_FISHING
        "keno" in key -> GameLogoType.DAMAN_KENO
        "7 up" in key || "7up" in key -> GameLogoType.DAMAN_7UP_DOWN
        "jhandi" in key || "munda" in key -> GameLogoType.DAMAN_JHANDI_MUNDA
        "coin flip" in key || "coinflip" in key -> GameLogoType.DAMAN_COIN_FLIP
        "exchange" in key -> GameLogoType.WINFIX_EXCHANGE_CRICKET
        "amar" in key || "akbar" in key || "aaa" in key -> GameLogoType.WINFIX_AAA
        "32 card" in key || "32card" in key -> GameLogoType.WINFIX_32_CARDS
        "20-20" in key || "tp2020" in key -> GameLogoType.WINFIX_TP_2020
        "andar" in key || "bahar" in key -> GameLogoType.WINFIX_ANDAR_BAHAR
        "lucky 7" in key || "lucky7" in key -> GameLogoType.WINFIX_LUCKY7
        "matka" in key || "worli" in key -> GameLogoType.WINFIX_WORLI_MATKA
        "baccarat" in key -> GameLogoType.WINFIX_BACCARAT
        "teen patti" in key || "teenpatti" in key -> GameLogoType.TEEN_PATTI
        "dragon" in key && "tiger" in key -> GameLogoType.DRAGON_TIGER
        "big" in key && "small" in key || "wingo" in key -> GameLogoType.BIG_SMALL_WINGO
        "color" in key || "parity" in key -> GameLogoType.COLOR_PARITY
        "ludo" in key -> GameLogoType.LUDO
        "spin" in key -> GameLogoType.GANESH_SPIN
        "balloon" in key -> GameLogoType.BALLOON_GAME
        "chicken" in key -> GameLogoType.CHICKEN_ROAD
        "mine" in key -> GameLogoType.MINES_GAME
        "fruit" in key -> GameLogoType.FRUITS_SLOT
        "eagle" in key -> GameLogoType.EAGLE_GAME
        "aviator" in key -> GameLogoType.SPRIBE_AVIATOR
        "jetx" in key -> GameLogoType.TURBO_JETX
        "spaceman" in key -> GameLogoType.PRAGMATIC_SPACEMAN
        else -> GameLogoType.LIVE_CASINO
    }
}
