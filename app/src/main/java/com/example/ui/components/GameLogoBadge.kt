package com.example.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.ui.theme.*

enum class GameLogoType {
    SPRIBE_AVIATOR,
    TURBO_JETX,
    PRAGMATIC_SPACEMAN,
    SMARTSOFT_BALLOON,
    EAGLE_AVIATOR,
    BIG_SMALL_WINGO,
    TEEN_PATTI,
    DRAGON_TIGER,
    COLOR_PARITY,
    CAR_RACING,
    CRICKET_BETTING,
    FANTASY_CRICKET,
    GANESH_SPIN,
    LUDO,
    FRUITS_SLOT,
    EAGLE_GAME,
    CHICKEN_ROAD,
    MINES_GAME,
    BALLOON_GAME,
    FORTUNE_CATCH,
    ROLLX_SPIN,
    MULTI_HOT_5,
    MINE_ISLAND,
    LIVE_CASINO,
    HOT_CRICKET,
    TRAINX,
    TORNADO_ROULETTE,
    CARX,
    BICHO,
    ROLLX_SMARTSOFT,
    TRIPLE_CHANCE,
    MINI_ROULETTE,
    FISH_PRAWN_CRAB,
    POKER_ROULETTE,
    ROYAL_RUMMY,
    POOL_CHAMPS,
    SNAKES_NUMBERS,
    BINGO_SKILL,
    CARROM,
    FRUIT_DART,
    SPEED_CHESS,
    FRUIT_CHOP,
    BLOCK_PUZZLE,
    SURFER_SHARK,
    DRAGONGEMS_CLASH,
    VORTEX,
    K3_LOTTERY,
    FIVE_D_LOTTERY,
    TRX_WIN,
    MOTO_RACING,
    LIMBO_91,
    PLINKO_91,
    DICE_91,
    DAMAN_HILO,
    DAMAN_GOAL,
    DAMAN_TOWER,
    DAMAN_MEGA_FISHING,
    DAMAN_KENO,
    DAMAN_7UP_DOWN,
    DAMAN_JHANDI_MUNDA,
    DAMAN_COIN_FLIP,
    WINFIX_EXCHANGE_CRICKET,
    WINFIX_AAA,
    WINFIX_32_CARDS,
    WINFIX_TP_2020,
    WINFIX_ANDAR_BAHAR,
    WINFIX_LUCKY7,
    WINFIX_WORLI_MATKA,
    WINFIX_BACCARAT,
    BLACKJACK_21,
    TEXAS_HOLDEM_POKER,
    CRASH_DUEL_X
}

@DrawableRes
private fun getLogoDrawable(type: GameLogoType): Int {
    return when (type) {
        GameLogoType.SPRIBE_AVIATOR -> R.drawable.img_aviator_spribe_logo
        GameLogoType.TURBO_JETX -> R.drawable.img_turbo_jetx_logo
        GameLogoType.PRAGMATIC_SPACEMAN -> R.drawable.img_spaceman_logo
        GameLogoType.SMARTSOFT_BALLOON,
        GameLogoType.BALLOON_GAME -> R.drawable.img_balloon_game_logo
        GameLogoType.EAGLE_AVIATOR -> R.drawable.img_eagle_aviator_logo_1796395365405
        GameLogoType.BIG_SMALL_WINGO -> R.drawable.img_wingo_bigsmall_logo
        GameLogoType.TEEN_PATTI -> R.drawable.img_teenpatti_royal_logo
        GameLogoType.DRAGON_TIGER -> R.drawable.img_dragon_tiger_logo
        GameLogoType.COLOR_PARITY -> R.drawable.img_color_prediction_logo
        GameLogoType.CAR_RACING -> R.drawable.img_car_racing_aviator_1797055157170
        GameLogoType.CRICKET_BETTING,
        GameLogoType.FANTASY_CRICKET -> R.drawable.img_cricket_fantasy_logo
        GameLogoType.GANESH_SPIN -> R.drawable.img_spin_wheel_logo
        GameLogoType.LUDO -> R.drawable.img_ludo_royal_logo
        GameLogoType.FRUITS_SLOT -> R.drawable.img_fruits_slot_logo
        GameLogoType.EAGLE_GAME -> R.drawable.img_eagle_game_logo
        GameLogoType.CHICKEN_ROAD -> R.drawable.img_chicken_road_logo
        GameLogoType.MINES_GAME -> R.drawable.img_mines_pro_logo
        GameLogoType.FORTUNE_CATCH -> R.drawable.img_fortune_catch_logo
        GameLogoType.ROLLX_SPIN -> R.drawable.img_rollx_spin_logo
        GameLogoType.MULTI_HOT_5 -> R.drawable.img_multi_hot_5_logo
        GameLogoType.MINE_ISLAND -> R.drawable.img_mine_island_logo
        GameLogoType.LIVE_CASINO -> R.drawable.img_casino_lightning_roulette_1794538688146
        GameLogoType.HOT_CRICKET -> R.drawable.img_hot_cricket_logo
        GameLogoType.TRAINX -> R.drawable.img_trainx_logo
        GameLogoType.TORNADO_ROULETTE -> R.drawable.img_tornado_roulette_logo
        GameLogoType.CARX -> R.drawable.img_carx_logo
        GameLogoType.BICHO -> R.drawable.img_bicho_logo
        GameLogoType.ROLLX_SMARTSOFT -> R.drawable.img_rollx_smart_logo
        GameLogoType.TRIPLE_CHANCE -> R.drawable.img_triple_chance_logo
        GameLogoType.MINI_ROULETTE -> R.drawable.img_mini_roulette_logo
        GameLogoType.FISH_PRAWN_CRAB -> R.drawable.img_fish_prawn_crab_logo
        GameLogoType.POKER_ROULETTE -> R.drawable.img_poker_roulette_logo
        GameLogoType.ROYAL_RUMMY -> R.drawable.img_royal_rummy_logo
        GameLogoType.POOL_CHAMPS -> R.drawable.img_pool_champs_logo
        GameLogoType.SNAKES_NUMBERS -> R.drawable.img_snakes_numbers_logo
        GameLogoType.BINGO_SKILL -> R.drawable.img_bingo_skill_logo
        GameLogoType.CARROM -> R.drawable.img_carrom_logo
        GameLogoType.FRUIT_DART -> R.drawable.img_fruit_dart_logo
        GameLogoType.SPEED_CHESS -> R.drawable.img_speed_chess_logo
        GameLogoType.FRUIT_CHOP -> R.drawable.img_fruit_chop_logo
        GameLogoType.BLOCK_PUZZLE -> R.drawable.img_block_puzzle_logo
        GameLogoType.SURFER_SHARK -> R.drawable.img_surfer_shark_logo
        GameLogoType.DRAGONGEMS_CLASH -> R.drawable.img_dragongems_clash_logo
        GameLogoType.VORTEX -> R.drawable.img_vortex_logo
        GameLogoType.K3_LOTTERY -> R.drawable.img_k3_lottery_logo
        GameLogoType.FIVE_D_LOTTERY -> R.drawable.img_5d_lottery_logo
        GameLogoType.TRX_WIN -> R.drawable.img_trx_win_logo
        GameLogoType.MOTO_RACING -> R.drawable.img_moto_racing_logo
        GameLogoType.LIMBO_91 -> R.drawable.img_limbo_91_logo_1796400496085
        GameLogoType.PLINKO_91 -> R.drawable.img_plinko_91_logo_1796400496926
        GameLogoType.DICE_91 -> R.drawable.img_dice_91_logo_1796400496843
        GameLogoType.DAMAN_HILO -> R.drawable.img_daman_hilo_logo_1796614556520
        GameLogoType.DAMAN_GOAL -> R.drawable.img_daman_goal_logo_1796614557381
        GameLogoType.DAMAN_TOWER -> R.drawable.img_daman_tower_logo_1796614555674
        GameLogoType.DAMAN_MEGA_FISHING -> R.drawable.img_daman_fishing_logo_1796614556881
        GameLogoType.DAMAN_KENO -> R.drawable.img_daman_keno_logo
        GameLogoType.DAMAN_7UP_DOWN -> R.drawable.img_daman_7up_down_logo
        GameLogoType.DAMAN_JHANDI_MUNDA -> R.drawable.img_daman_jhandi_munda_logo_1796614556503
        GameLogoType.DAMAN_COIN_FLIP -> R.drawable.img_daman_coin_flip_logo
        GameLogoType.WINFIX_EXCHANGE_CRICKET -> R.drawable.img_winfix_exchange_cricket_logo
        GameLogoType.WINFIX_AAA -> R.drawable.img_winfix_aaa_logo
        GameLogoType.WINFIX_32_CARDS -> R.drawable.img_winfix_32cards_logo
        GameLogoType.WINFIX_TP_2020 -> R.drawable.img_winfix_tp2020_logo
        GameLogoType.WINFIX_ANDAR_BAHAR -> R.drawable.img_winfix_andar_bahar_logo
        GameLogoType.WINFIX_LUCKY7 -> R.drawable.img_winfix_lucky7_logo
        GameLogoType.WINFIX_WORLI_MATKA -> R.drawable.img_winfix_worli_matka_logo
        GameLogoType.WINFIX_BACCARAT -> R.drawable.img_winfix_baccarat_logo
        GameLogoType.BLACKJACK_21 -> R.drawable.img_casino_blackjack_1794538688786
        GameLogoType.TEXAS_HOLDEM_POKER -> R.drawable.img_luxury_poker_lounge_1796646848683
        GameLogoType.CRASH_DUEL_X -> R.drawable.img_crash_duel_x_logo_1797411813394
    }
}

private fun getLogoDescription(type: GameLogoType): String {
    return when (type) {
        GameLogoType.SPRIBE_AVIATOR -> "Spribe Aviator Logo"
        GameLogoType.TURBO_JETX -> "Turbo JetX Logo"
        GameLogoType.PRAGMATIC_SPACEMAN -> "Pragmatic Spaceman Logo"
        GameLogoType.SMARTSOFT_BALLOON, GameLogoType.BALLOON_GAME -> "SmartSoft Balloon Logo"
        GameLogoType.EAGLE_AVIATOR -> "Eagle Aviator Crash Logo"
        GameLogoType.BIG_SMALL_WINGO -> "Big Small Wingo Logo"
        GameLogoType.TEEN_PATTI -> "Teen Patti Royal Logo"
        GameLogoType.DRAGON_TIGER -> "Dragon vs Tiger Logo"
        GameLogoType.COLOR_PARITY -> "Color Prediction Logo"
        GameLogoType.CAR_RACING -> "Car Racing Aviator Logo"
        GameLogoType.CRICKET_BETTING -> "Live Cricket Betting Logo"
        GameLogoType.FANTASY_CRICKET -> "Fantasy Cricket Pro Logo"
        GameLogoType.GANESH_SPIN -> "51CLUB Royal Spin Logo"
        GameLogoType.LUDO -> "Ludo Royal 1v1 Logo"
        GameLogoType.FRUITS_SLOT -> "Lucky Fruits Slot Logo"
        GameLogoType.EAGLE_GAME -> "Golden Eagle Soar Logo"
        GameLogoType.CHICKEN_ROAD -> "Chicken Road Logo"
        GameLogoType.MINES_GAME -> "Mines Pro Logo"
        GameLogoType.FORTUNE_CATCH -> "Fortune Catch Claw Logo"
        GameLogoType.ROLLX_SPIN -> "Rolex Spin & Win Logo"
        GameLogoType.MULTI_HOT_5 -> "Multi Hot 5 Slot Logo"
        GameLogoType.MINE_ISLAND -> "Mine Island Adventure Logo"
        GameLogoType.LIVE_CASINO -> "Royal Live Casino Suite Logo"
        GameLogoType.HOT_CRICKET -> "Hot Cricket Crash Logo"
        GameLogoType.TRAINX -> "TrainX Canyon Crash Logo"
        GameLogoType.TORNADO_ROULETTE -> "Tornado Roulette 500x Logo"
        GameLogoType.CARX -> "CarX Nitro Crash Logo"
        GameLogoType.BICHO -> "Bicho Jungle Lottery Logo"
        GameLogoType.ROLLX_SMARTSOFT -> "Rollx Wheel Pro Logo"
        GameLogoType.TRIPLE_CHANCE -> "Triple Chance 3-Ring Logo"
        GameLogoType.MINI_ROULETTE -> "Mini Roulette 1-12 Logo"
        GameLogoType.FISH_PRAWN_CRAB -> "Fish Prawn Crab 2 Logo"
        GameLogoType.POKER_ROULETTE -> "Poker Roulette J-Q-K Logo"
        GameLogoType.ROYAL_RUMMY -> "Royal 13-Card Rummy Logo"
        GameLogoType.POOL_CHAMPS -> "Pool Champs 8-Ball Logo"
        GameLogoType.SNAKES_NUMBERS -> "Snakes & Ladders Numbers Logo"
        GameLogoType.BINGO_SKILL -> "Bingo Skill Blitz Logo"
        GameLogoType.CARROM -> "Carrom Royal Striker Logo"
        GameLogoType.FRUIT_DART -> "Fruit Dart Master Logo"
        GameLogoType.SPEED_CHESS -> "Speed Chess Blitz Logo"
        GameLogoType.FRUIT_CHOP -> "Fruit Chop Slicer Logo"
        GameLogoType.BLOCK_PUZZLE -> "Block Puzzle Jewel Logo"
        GameLogoType.SURFER_SHARK -> "Surfer Shark Ocean Logo"
        GameLogoType.DRAGONGEMS_CLASH -> "DragonGems Clash Slot Logo"
        GameLogoType.VORTEX -> "Vortex Multiplier Wheel Logo"
        GameLogoType.K3_LOTTERY -> "K3 Dice Lottery Logo"
        GameLogoType.FIVE_D_LOTTERY -> "5D Number Lottery Logo"
        GameLogoType.TRX_WIN -> "TRX WinGo Hash Lottery Logo"
        GameLogoType.MOTO_RACING -> "Moto Racing Lottery Logo"
        GameLogoType.LIMBO_91 -> "Limbo 91 Target Multiplier Logo"
        GameLogoType.PLINKO_91 -> "Plinko 91 Pro Logo"
        GameLogoType.DICE_91 -> "Dice 91 Precision Logo"
        GameLogoType.DAMAN_HILO -> "Daman Hi-Lo Card Logo"
        GameLogoType.DAMAN_GOAL -> "Daman Goal Shootout Logo"
        GameLogoType.DAMAN_TOWER -> "Daman Tower Climb Logo"
        GameLogoType.DAMAN_MEGA_FISHING -> "Mega Fishing JILI Logo"
        GameLogoType.DAMAN_KENO -> "Daman Keno 10-Ball Logo"
        GameLogoType.DAMAN_7UP_DOWN -> "7 Up Down Lucky Dice Logo"
        GameLogoType.DAMAN_JHANDI_MUNDA -> "Jhandi Munda Crown Dice Logo"
        GameLogoType.DAMAN_COIN_FLIP -> "Daman Coin Flip Streak Logo"
        GameLogoType.WINFIX_EXCHANGE_CRICKET -> "Winfix Exchange Cricket Logo"
        GameLogoType.WINFIX_AAA -> "Winfix Amar Akbar Anthony Logo"
        GameLogoType.WINFIX_32_CARDS -> "Winfix 32 Cards Casino Logo"
        GameLogoType.WINFIX_TP_2020 -> "Winfix Teen Patti 20-20 Logo"
        GameLogoType.WINFIX_ANDAR_BAHAR -> "Winfix Andar Bahar Express Logo"
        GameLogoType.WINFIX_LUCKY7 -> "Winfix Lucky 7 Card Logo"
        GameLogoType.WINFIX_WORLI_MATKA -> "Winfix Worli Matka Logo"
        GameLogoType.WINFIX_BACCARAT -> "Winfix Baccarat Pro Logo"
        GameLogoType.BLACKJACK_21 -> "Blackjack 21 Royal Logo"
        GameLogoType.TEXAS_HOLDEM_POKER -> "Texas Hold'em Poker Logo"
        GameLogoType.CRASH_DUEL_X -> "CrashDuelX SmartSoft Logo"
    }
}

private val luxuryLogoSheenBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.16f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.24f)
    )
)

@Composable
fun GameLogoBadge(
    type: GameLogoType = GameLogoType.CAR_RACING,
    size: Dp = 64.dp,
    showProviderTag: Boolean = false,
    modifier: Modifier = Modifier,
    @DrawableRes customDrawableRes: Int? = null,
    customLabel: String? = null,
    @DrawableRes luxuryBackdropRes: Int? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(size, density) {
        with(density) { size.roundToPx().coerceIn(72, 260) }
    }
    val drawableRes = customDrawableRes ?: getLogoDrawable(type)
    val imageRequest = remember(drawableRes, sizePx, context) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .size(sizePx, sizePx)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .memoryCacheKey("logo_${drawableRes}_$sizePx")
            .crossfade(false)
            .build()
    }
    val backdropRequest = remember(luxuryBackdropRes, sizePx, context) {
        luxuryBackdropRes?.let { res ->
            ImageRequest.Builder(context)
                .data(res)
                .size(sizePx, sizePx)
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .memoryCacheKey("luxbg_${res}_$sizePx")
                .crossfade(false)
                .build()
        }
    }

    val cornerRadius = when {
        size >= 60.dp -> 16.dp
        size >= 40.dp -> 12.dp
        else -> 8.dp
    }
    val outerShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val innerRadius = (cornerRadius - 2.dp).coerceAtLeast(6.dp)
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val borderWidth = if (size >= 44.dp) 1.75.dp else 1.25.dp

    val luxuryGoldBezel = remember(type, luxuryBackdropRes) {
        val accent = if (luxuryBackdropRes != null) GoldPrimary else getBorderColor(type)
        Brush.linearGradient(
            listOf(
                GoldCream,
                GoldPrimary,
                GoldBronze,
                accent.copy(alpha = 0.85f),
                GoldLight,
                GoldCream
            )
        )
    }

    Box(
        modifier = Modifier
            .size(size)
            .then(modifier)
            .clip(outerShape)
            .background(DarkBackground)
            .border(
                width = borderWidth,
                brush = luxuryGoldBezel,
                shape = outerShape
            )
            .padding(borderWidth),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(innerShape)
                .border(
                    width = 0.8.dp,
                    color = ChampagneGold.copy(alpha = 0.55f),
                    shape = innerShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (backdropRequest != null) {
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xAA080B12),
                                    Color(0x55080B12)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(size * 0.64f)
                        .clip(CircleShape)
                        .background(Color(0xE60B0E17))
                        .border(1.2.dp, GoldPrimary, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = customLabel ?: getLogoDescription(type),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            } else {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = customLabel ?: getLogoDescription(type),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(luxuryLogoSheenBrush)
            )
        }

        if (showProviderTag && size >= 44.dp) {
            Surface(
                color = DarkBackground.copy(alpha = 0.92f),
                shape = RoundedCornerShape(topStart = 7.dp, bottomEnd = innerRadius),
                border = BorderStroke(0.8.dp, ChampagneGold.copy(alpha = 0.85f)),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = customLabel ?: getProviderName(type),
                    color = GoldLight,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.35.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                )
            }
        }
    }
}

private fun getBorderColor(type: GameLogoType): Color {
    return when (type) {
        GameLogoType.SPRIBE_AVIATOR -> NeonRed
        GameLogoType.BIG_SMALL_WINGO -> GoldPrimary
        GameLogoType.TEEN_PATTI -> GoldPrimary
        GameLogoType.DRAGON_TIGER -> NeonGreen
        GameLogoType.TURBO_JETX -> Color(0xFFFFB300)
        GameLogoType.PRAGMATIC_SPACEMAN -> Color(0xFF9D7BFF)
        GameLogoType.SMARTSOFT_BALLOON, GameLogoType.BALLOON_GAME -> Color(0xFF00B0FF)
        GameLogoType.EAGLE_AVIATOR -> Color(0xFFFF9100)
        GameLogoType.COLOR_PARITY -> NeonGreen
        GameLogoType.CAR_RACING -> Color(0xFFFF5252)
        GameLogoType.CRICKET_BETTING -> Color(0xFF00E676)
        GameLogoType.FANTASY_CRICKET -> RoyalBlue
        GameLogoType.GANESH_SPIN -> GoldPrimary
        GameLogoType.LUDO -> Color(0xFFFF9100)
        GameLogoType.FRUITS_SLOT -> Color(0xFFE91E63)
        GameLogoType.EAGLE_GAME -> Color(0xFFFFB300)
        GameLogoType.CHICKEN_ROAD -> Color(0xFFFF9800)
        GameLogoType.MINES_GAME -> Color(0xFF00E5FF)
        GameLogoType.FORTUNE_CATCH -> Color(0xFFFFD700)
        GameLogoType.ROLLX_SPIN -> Color(0xFFFFD700)
        GameLogoType.MULTI_HOT_5 -> Color(0xFFFF1744)
        GameLogoType.MINE_ISLAND -> Color(0xFF00BFA5)
        GameLogoType.LIVE_CASINO -> Color(0xFFE91E63)
        GameLogoType.HOT_CRICKET -> Color(0xFFFF5252)
        GameLogoType.TRAINX -> Color(0xFFFF9100)
        GameLogoType.TORNADO_ROULETTE -> Color(0xFFFFD700)
        GameLogoType.CARX -> Color(0xFFFF6D00)
        GameLogoType.BICHO -> Color(0xFF00E676)
        GameLogoType.ROLLX_SMARTSOFT -> Color(0xFF00E676)
        GameLogoType.TRIPLE_CHANCE -> Color(0xFFBA68C8)
        GameLogoType.MINI_ROULETTE -> Color(0xFF00B0FF)
        GameLogoType.FISH_PRAWN_CRAB -> Color(0xFFFF5252)
        GameLogoType.POKER_ROULETTE -> Color(0xFFFFD700)
        GameLogoType.ROYAL_RUMMY -> Color(0xFF00E676)
        GameLogoType.POOL_CHAMPS -> Color(0xFF00B0FF)
        GameLogoType.SNAKES_NUMBERS -> Color(0xFF76FF03)
        GameLogoType.BINGO_SKILL -> Color(0xFFE040FB)
        GameLogoType.CARROM -> Color(0xFFFFB300)
        GameLogoType.FRUIT_DART -> Color(0xFFFF3D00)
        GameLogoType.SPEED_CHESS -> Color(0xFFAEEA00)
        GameLogoType.FRUIT_CHOP -> Color(0xFFFFC400)
        GameLogoType.BLOCK_PUZZLE -> Color(0xFF00E5FF)
        GameLogoType.SURFER_SHARK -> Color(0xFF18FFFF)
        GameLogoType.DRAGONGEMS_CLASH -> Color(0xFFFFD700)
        GameLogoType.VORTEX -> Color(0xFFFF5722)
        GameLogoType.K3_LOTTERY -> Color(0xFFFF7043)
        GameLogoType.FIVE_D_LOTTERY -> Color(0xFF00E676)
        GameLogoType.TRX_WIN -> Color(0xFFAB47BC)
        GameLogoType.MOTO_RACING -> Color(0xFFFF5252)
        GameLogoType.LIMBO_91 -> NeonGreen
        GameLogoType.PLINKO_91 -> Color(0xFF00E5FF)
        GameLogoType.DICE_91 -> GoldPrimary
        GameLogoType.DAMAN_HILO -> Color(0xFF00E676)
        GameLogoType.DAMAN_GOAL -> Color(0xFF00B0FF)
        GameLogoType.DAMAN_TOWER -> Color(0xFFE040FB)
        GameLogoType.DAMAN_MEGA_FISHING -> Color(0xFF18FFFF)
        GameLogoType.DAMAN_KENO -> Color(0xFFE040FB)
        GameLogoType.DAMAN_7UP_DOWN -> Color(0xFFFF5252)
        GameLogoType.DAMAN_JHANDI_MUNDA -> Color(0xFFFF9100)
        GameLogoType.DAMAN_COIN_FLIP -> GoldPrimary
        GameLogoType.WINFIX_EXCHANGE_CRICKET -> Color(0xFF00E5FF)
        GameLogoType.WINFIX_AAA -> Color(0xFFE040FB)
        GameLogoType.WINFIX_32_CARDS -> NeonGreen
        GameLogoType.WINFIX_TP_2020 -> Color(0xFFFF9100)
        GameLogoType.WINFIX_ANDAR_BAHAR -> Color(0xFF18FFFF)
        GameLogoType.WINFIX_LUCKY7 -> Color(0xFFFF5252)
        GameLogoType.WINFIX_WORLI_MATKA -> GoldPrimary
        GameLogoType.WINFIX_BACCARAT -> Color(0xFF00E676)
        GameLogoType.BLACKJACK_21 -> Color(0xFF00E676)
        GameLogoType.TEXAS_HOLDEM_POKER -> GoldPrimary
        GameLogoType.CRASH_DUEL_X -> Color(0xFFFFB300)
    }
}

private fun getProviderName(type: GameLogoType): String {
    return when (type) {
        GameLogoType.SPRIBE_AVIATOR -> "SPRIBE"
        GameLogoType.BIG_SMALL_WINGO -> "WINGO"
        GameLogoType.TEEN_PATTI -> "ROYAL"
        GameLogoType.DRAGON_TIGER -> "VIP"
        GameLogoType.TURBO_JETX -> "SMARTSOFT"
        GameLogoType.PRAGMATIC_SPACEMAN -> "PRAGMATIC"
        GameLogoType.SMARTSOFT_BALLOON, GameLogoType.BALLOON_GAME -> "SMARTSOFT"
        GameLogoType.EAGLE_AVIATOR -> "SKYKING"
        GameLogoType.COLOR_PARITY -> "CLUB"
        GameLogoType.CAR_RACING -> "AVIATOR"
        GameLogoType.CRICKET_BETTING -> "LIVE"
        GameLogoType.FANTASY_CRICKET -> "FANTASY"
        GameLogoType.GANESH_SPIN -> "51CLUB"
        GameLogoType.LUDO -> "LUDO PRO"
        GameLogoType.FRUITS_SLOT -> "SLOTS"
        GameLogoType.EAGLE_GAME -> "SKY VIP"
        GameLogoType.CHICKEN_ROAD -> "ROAD"
        GameLogoType.MINES_GAME -> "PRO"
        GameLogoType.FORTUNE_CATCH -> "FORTUNE"
        GameLogoType.ROLLX_SPIN -> "LUXURY"
        GameLogoType.MULTI_HOT_5 -> "HOT"
        GameLogoType.MINE_ISLAND -> "ISLAND"
        GameLogoType.LIVE_CASINO -> "LIVE VIP"
        GameLogoType.HOT_CRICKET -> "PASCAL"
        GameLogoType.TRAINX -> "FANTASY"
        GameLogoType.TORNADO_ROULETTE -> "PASCAL"
        GameLogoType.CARX -> "SMARTSOFT"
        GameLogoType.BICHO -> "KINGMIDAS"
        GameLogoType.ROLLX_SMARTSOFT -> "SMARTSOFT"
        GameLogoType.TRIPLE_CHANCE -> "KINGMIDAS"
        GameLogoType.MINI_ROULETTE -> "CASINO"
        GameLogoType.FISH_PRAWN_CRAB -> "KINGMIDAS"
        GameLogoType.POKER_ROULETTE -> "KINGMIDAS"
        GameLogoType.ROYAL_RUMMY -> "13 CARDS"
        GameLogoType.POOL_CHAMPS -> "8-BALL"
        GameLogoType.SNAKES_NUMBERS -> "BOARD"
        GameLogoType.BINGO_SKILL -> "SKILL"
        GameLogoType.CARROM -> "STRIKER"
        GameLogoType.FRUIT_DART -> "ARCADE"
        GameLogoType.SPEED_CHESS -> "BLITZ"
        GameLogoType.FRUIT_CHOP -> "SLICER"
        GameLogoType.BLOCK_PUZZLE -> "JEWEL"
        GameLogoType.SURFER_SHARK -> "OCEAN"
        GameLogoType.DRAGONGEMS_CLASH -> "JILI SLOTS"
        GameLogoType.VORTEX -> "TURBO"
        GameLogoType.K3_LOTTERY -> "LOTTERY"
        GameLogoType.FIVE_D_LOTTERY -> "5D LOTRE"
        GameLogoType.TRX_WIN -> "TRON"
        GameLogoType.MOTO_RACING -> "RACING"
        GameLogoType.LIMBO_91 -> "91 CLUB"
        GameLogoType.PLINKO_91 -> "91 CLUB"
        GameLogoType.DICE_91 -> "91 CLUB"
        GameLogoType.DAMAN_HILO -> "DAMAN"
        GameLogoType.DAMAN_GOAL -> "DAMAN"
        GameLogoType.DAMAN_TOWER -> "DAMAN"
        GameLogoType.DAMAN_MEGA_FISHING -> "JILI"
        GameLogoType.DAMAN_KENO -> "DAMAN"
        GameLogoType.DAMAN_7UP_DOWN -> "DAMAN"
        GameLogoType.DAMAN_JHANDI_MUNDA -> "DAMAN"
        GameLogoType.DAMAN_COIN_FLIP -> "DAMAN"
        GameLogoType.WINFIX_EXCHANGE_CRICKET -> "WINFIX"
        GameLogoType.WINFIX_AAA -> "WINFIX"
        GameLogoType.WINFIX_32_CARDS -> "WINFIX"
        GameLogoType.WINFIX_TP_2020 -> "WINFIX"
        GameLogoType.WINFIX_ANDAR_BAHAR -> "WINFIX"
        GameLogoType.WINFIX_LUCKY7 -> "WINFIX"
        GameLogoType.WINFIX_WORLI_MATKA -> "WINFIX"
        GameLogoType.WINFIX_BACCARAT -> "WINFIX"
        GameLogoType.BLACKJACK_21 -> "VIP 21"
        GameLogoType.TEXAS_HOLDEM_POKER -> "TEXAS"
        GameLogoType.CRASH_DUEL_X -> "SMARTSOFT"
    }
}

@Composable
fun LuxuryGameHeaderCard(
    type: GameLogoType,
    title: String,
    subtitle: String,
    tag: String,
    tagColor: Color = GoldPrimary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)),
        color = Color(0xFF141926),
        border = BorderStroke(
            1.5.dp,
            Brush.horizontalGradient(
                listOf(
                    GoldLight.copy(alpha = 0.9f),
                    Color(0xFF334155),
                    tagColor.copy(alpha = 0.85f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GameLogoBadge(
                type = type,
                size = 72.dp,
                showProviderTag = true
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            fontSize = 17.sp
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = tagColor.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, tagColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = tag,
                            color = tagColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(NeonGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "100% Real Money • Certified Provably Fair",
                        color = NeonGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun GameArtworkTile(
    type: GameLogoType?,
    title: String,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    fallbackGradient: List<Color>,
    liveBadge: String? = null,
    liveBadgeSlot: (@Composable BoxScope.() -> Unit)? = null,
    isFavorite: Boolean = false,
    @DrawableRes customDrawableRes: Int? = null,
    @DrawableRes luxuryBackdropRes: Int? = null,
    isLuxuryCasino: Boolean = false,
    luxuryGlyph: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(12.dp) }
    val resolvedDrawableRes = customDrawableRes ?: type?.let { getLogoDrawable(it) }
    val luxuryFrameBrush = remember {
        Brush.linearGradient(
            listOf(
                GoldCream,
                GoldPrimary,
                GoldBronze,
                GoldLight,
                GoldCream
            )
        )
    }
    val footerHeight = if (isLuxuryCasino) 28.dp else 22.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.08f)
            .clip(shape)
            .background(Color(0xFF0A0D16))
            .border(
                width = if (isFavorite) 1.7.dp else if (isLuxuryCasino) 1.25.dp else 1.05.dp,
                brush = luxuryFrameBrush,
                shape = shape
            )
    ) {
        if (isLuxuryCasino && luxuryBackdropRes != null) {
            val backdropRequest = remember(luxuryBackdropRes, context) {
                ImageRequest.Builder(context)
                    .data(luxuryBackdropRes)
                    .size(360, 260)
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .memoryCacheKey("luxtile_${luxuryBackdropRes}_360x260")
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = footerHeight),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x44070910),
                                    Color(0x66070910),
                                    Color(0xC8080A12)
                                )
                            )
                        )
                )
                // 24K Gold Luxury Crest Medallion in center
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xF0181308), Color(0xF5090B12))
                            )
                        )
                        .border(1.5.dp, luxuryFrameBrush, CircleShape)
                        .padding(3.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (resolvedDrawableRes != null) {
                        val crestRequest = remember(resolvedDrawableRes, context) {
                            ImageRequest.Builder(context)
                                .data(resolvedDrawableRes)
                                .size(120, 120)
                                .precision(Precision.INEXACT)
                                .bitmapConfig(Bitmap.Config.RGB_565)
                                .memoryCacheKey("crest_${resolvedDrawableRes}_120")
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = crestRequest,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        androidx.compose.material3.Icon(
                            imageVector = fallbackIcon,
                            contentDescription = title,
                            tint = GoldLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (!luxuryGlyph.isNullOrBlank()) {
                    Surface(
                        color = Color(0xEA0B0D16),
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, GoldPrimary),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(x = 16.dp, y = 15.dp)
                    ) {
                        Text(
                            text = luxuryGlyph,
                            color = GoldLight,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        } else if (resolvedDrawableRes != null) {
            val request = remember(resolvedDrawableRes, context) {
                ImageRequest.Builder(context)
                    .data(resolvedDrawableRes)
                    .size(360, 260)
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .memoryCacheKey("tile_${resolvedDrawableRes}_360x260")
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = footerHeight)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = footerHeight)
                    .background(Brush.linearGradient(fallbackGradient)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xF01C1508), Color(0xF5090B12))
                            )
                        )
                        .border(1.5.dp, luxuryFrameBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = fallbackIcon,
                        contentDescription = title,
                        tint = GoldLight,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Bottom Nameplate (Luxury Casino Nameplate when isLuxuryCasino = true)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(footerHeight)
                .align(Alignment.BottomCenter)
                .background(
                    if (isLuxuryCasino) {
                        Brush.horizontalGradient(
                            listOf(Color(0xFA090B12), Color(0xFA1B1407), Color(0xFA090B12))
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xF50B101B), Color(0xF50B101B)))
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLuxuryCasino) 0.9.dp else 0.5.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        if (isLuxuryCasino) luxuryFrameBrush
                        else Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.25f), GoldPrimary.copy(alpha = 0.25f)))
                    )
            )
            if (isLuxuryCasino) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.8.sp,
                        lineHeight = 11.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "♛ CASINO VIP",
                        color = GoldPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 7.sp,
                        letterSpacing = 0.6.sp,
                        lineHeight = 8.sp,
                        maxLines = 1
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (liveBadgeSlot != null) {
            liveBadgeSlot()
        } else if (!liveBadge.isNullOrBlank()) {
            Surface(
                color = Color(0xD9090B12),
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(0.7.dp, if (isLuxuryCasino) GoldPrimary.copy(alpha = 0.8f) else NeonGreen.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
            ) {
                Text(
                    text = liveBadge,
                    color = if (isLuxuryCasino) GoldLight else NeonGreen,
                    fontWeight = FontWeight.Black,
                    fontSize = 7.5.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        if (isLuxuryCasino) {
            Surface(
                color = Color(0xE60B0E17),
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(0.75.dp, GoldPrimary),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                Text(
                    text = if (isFavorite) "★ CASINO" else "CASINO",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 7.sp,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        } else if (isFavorite) {
            Surface(
                color = Color(0xCC0B101B),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                Text(
                    text = "★",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

