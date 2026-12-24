package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.example.data.GameRepository
import com.example.ui.components.DailyCheckInStreakDialog
import com.example.ui.components.RealSafeVaultDialog
import com.example.ui.components.RedeemPromoCodeDialog
import com.example.ui.components.SupportFaqSection
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.R
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.util.ImageUtils
import com.example.ui.components.GameArtworkTile
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.AppScreen
import com.example.BuildConfig
import androidx.annotation.DrawableRes
import com.example.model.AdminConfig
import com.example.model.AviatorProvider
import com.example.model.FiftyGameDef
import com.example.model.FiftyGamesCatalog
import com.example.model.User
import com.example.ui.components.AdaptivePromoBannerCard
import com.example.ui.components.LiveCricketScoreHomeSection
import com.example.ui.components.ProvablyFairModal
import com.example.ui.theme.*
import com.example.util.LocalAppStrings

data class LiveGameHeroData(
    val name: String,
    val hindiName: String,
    val tag: String,
    val tagColor: Color,
    val livePlayers: String,
    val screen: AppScreen,
    val logoType: GameLogoType? = null,
    val enabled: Boolean,
    val aviatorProvider: AviatorProvider? = null,
    val icon: ImageVector = Icons.Default.Casino
)

data class FeaturedGameItem(
    val screen: AppScreen,
    val category: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val tagColor: Color,
    val icon: ImageVector,
    val gradient: List<Color>,
    val testTag: String,
    val logoType: GameLogoType? = null,
    val livePlayers: String,
    val enabled: Boolean,
    val aviatorProvider: AviatorProvider? = null,
    @DrawableRes val customDrawableRes: Int? = null,
    val fiftyGameId: String? = null,
    @DrawableRes val luxuryBackdropRes: Int? = null,
    val isLuxuryCasino: Boolean = false,
    val luxuryGlyph: String? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    user: User?,
    adminConfig: AdminConfig,
    onNavigate: (AppScreen) -> Unit,
    onOpenFiftyGame: (FiftyGameDef) -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onOpenSupportFaq: () -> Unit = onOpenSupport,
    onOpenFirstDepositPopup: () -> Unit = {},
    repository: GameRepository? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val refCode = user?.referralCode?.takeIf { it.isNotBlank() } ?: "SG${user?.mobileNumber?.takeLast(5) ?: "78210"}"
    val refLink = repository?.getReferralLinkForCode(refCode) ?: "${GameRepository.PUBLIC_APK_RELEASE_URL}?ref=$refCode"
    var showAllWinners by remember { mutableStateOf(false) }
    var show18PlusDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showDailyCheckInDialog by remember { mutableStateOf(false) }
    var showSafeVaultDialog by remember { mutableStateOf(false) }
    var showPromoDialog by remember { mutableStateOf(false) }
    var showProvablyFairDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val favoriteRoutes by (repository?.favoriteGameRoutes ?: remember { MutableStateFlow(emptySet<String>()) }).collectAsState()
    val hapticsEnabled by (repository?.hapticsEnabled ?: remember { MutableStateFlow(true) }).collectAsState()

    val baseFeaturedGames = remember {
        listOf(
            // Top SMART visual tiles (matching reference screenshot 3-column grid)
            FeaturedGameItem(AppScreen.CRASH_DUEL_X, "CRASH", "CrashDuelX", "SmartSoft Wild West Tug-of-War • Sheriff vs Outlaw 3-Bet Crash", "DUEL X 🤠", Color(0xFFFFB300), Icons.Default.Bolt, listOf(Color(0xFF4A2511), Color(0xFFD08362)), "game_crash_duel_x_card", GameLogoType.CRASH_DUEL_X, "1,960 Players Live", true),
            FeaturedGameItem(AppScreen.AVIATOR_JETX, "CRASH", "Turbo JetX", "Supersonic Jet Fighter • Galaxy Boost Multiplier", "JETX ⚡", Color(0xFFFFB300), Icons.Default.FlightTakeoff, listOf(Color(0xFF795548), Color(0xFFFF8F00)), "game_aviator_jetx_card", GameLogoType.TURBO_JETX, "1,120 Players Live", true, AviatorProvider.TURBO_JETX),
            FeaturedGameItem(AppScreen.CAR_RACING, "CRASH", "Car Racing Aviator", "Nitro Supercar Curve • Dual Bets & Auto Cashout", "AVIATOR 🏎️", NeonGreen, Icons.Default.DirectionsCar, listOf(Color(0xFFBF360C), Color(0xFFE64A19)), "game_car_racing_card", GameLogoType.CAR_RACING, "2,140 Players Live", true),
            FeaturedGameItem(AppScreen.CHICKEN_ROAD, "CRASH", "Chicken Road", "Cross 5 Lanes of Traffic • 10x Max Cashout", "10X CROSS 🐔", Color(0xFFFF9100), Icons.Default.DirectionsCar, listOf(Color(0xFFE65100), Color(0xFFFF9100)), "game_chicken_road_card", GameLogoType.CHICKEN_ROAD, "740 Players Live", true),
            FeaturedGameItem(AppScreen.BALLOON_GAME, "CRASH", "Balloon", "Pump the Balloon Multiplier • Cashout Before POP!", "PUMP 🎈", Color(0xFFFFEB3B), Icons.Default.Bolt, listOf(Color(0xFFF57F17), Color(0xFFFFD54F)), "game_balloon_card", GameLogoType.BALLOON_GAME, "980 Players Live", true),
            FeaturedGameItem(AppScreen.HOT_CRICKET, "CRASH", "CricketX", "Fiery Cricket Ball Multiplier • Auto Cashout & Auto Bet", "100X HOT 🏏", Color(0xFFFF5722), Icons.Default.SportsCricket, listOf(Color(0xFFB71C1C), Color(0xFFFF5722)), "game_hot_cricket_card", GameLogoType.HOT_CRICKET, "1,520 Players Live", true),
            FeaturedGameItem(AppScreen.PLINKO_91, "ARCADE", "PlinkoX", "8-Row Glowing Peg Pyramid • Up to 29x Risk", "29X 🔵", Color(0xFF00E5FF), Icons.Default.Casino, listOf(Color(0xFF0D47A1), Color(0xFF00B0FF)), "game_plinko_91_card", GameLogoType.PLINKO_91, "1,940 Players Live", true),
            FeaturedGameItem(AppScreen.MULTI_HOT_5, "CASINO", "Multi Hot 5", "5-Reel Blazing Vegas Slot • Flaming 7s & 150x Paylines", "HOT 🔥", Color(0xFFFF3D00), Icons.Default.Casino, listOf(Color(0xFFBF360C), Color(0xFFFF5722)), "game_multi_hot_5_card", GameLogoType.MULTI_HOT_5, "690 Players Live", true),
            FeaturedGameItem(AppScreen.AVIATOR, "CRASH", "Spribe Aviator", "Classic Red Airplane • Instant Cashout • Live Radar", "HOT 🔥", NeonRed, Icons.Default.FlightTakeoff, listOf(Color(0xFF880E4F), Color(0xFFC2185B)), "game_aviator_card", GameLogoType.SPRIBE_AVIATOR, "1,480 Players Live", true, AviatorProvider.SPRIBE),
            FeaturedGameItem(AppScreen.DAMAN_TOWER, "DAMAN", "TowerX", "8 Crystal Floors • Easy/Medium/Hard • Up to 50x", "50X 🏰", GoldPrimary, Icons.Default.Apartment, listOf(Color(0xFF311B92), Color(0xFF512DA8)), "game_daman_tower_card", GameLogoType.DAMAN_TOWER, "1,610 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_GOAL, "DAMAN", "FootballX", "5-Zone Penalty Kick vs Keeper • Up to 9.5x", "9.5X ⚽", Color(0xFF00B0FF), Icons.Default.SportsSoccer, listOf(Color(0xFF01579B), Color(0xFF0288D1)), "game_daman_goal_card", GameLogoType.DAMAN_GOAL, "1,290 Players Live", true),
            FeaturedGameItem(AppScreen.FORTUNE_CATCH, "SKILL", "Fortune Catch", "Arcade Mechanical Claw • Grab Golden Chest 10x", "ARCADE 🦾", Color(0xFFFFD700), Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFFAB47BC)), "game_fortune_catch_card", GameLogoType.FORTUNE_CATCH, "530 Players Live", true),
            FeaturedGameItem(AppScreen.CARX, "CRASH", "CarX", "SmartSoft Supercar Crash • Dual Range Bets up to 25000x", "25000X 🏁", Color(0xFFFF6D00), Icons.Default.DirectionsCar, listOf(Color(0xFFBF360C), Color(0xFFFF9100)), "game_carx_card", GameLogoType.CARX, "1,180 Players Live", true),
            FeaturedGameItem(AppScreen.ROLLX_SMARTSOFT, "CASINO", "RollX", "Custom Win Probability Slider • 1.1x to 20.0x Instant Spin", "SLIDER 🟢", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF00C853)), "game_rollx_smart_card", GameLogoType.ROLLX_SMARTSOFT, "710 Players Live", true),
            FeaturedGameItem(AppScreen.MINE_ISLAND, "CRASH", "Mine Island", "Hop Across Tropical Islands • 20x Golden Volcano", "20X VOLCANO 🏝️", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF00C853)), "game_mine_island_card", GameLogoType.MINE_ISLAND, "770 Players Live", true),
            FeaturedGameItem(AppScreen.TRAINX, "CRASH", "TrainX Crash", "Desert Locomotive Multiplier • Buy Bonus ₹100 Option", "BONUS 🚂", Color(0xFFFF9800), Icons.Default.Bolt, listOf(Color(0xFFE65100), Color(0xFFFFB300)), "game_trainx_card", GameLogoType.TRAINX, "920 Players Live", true),
            FeaturedGameItem(AppScreen.ROLLX_SPIN, "CASINO", "Rolex Spin & Win", "Luxury Rolex Wheel • 1.5X • 1.8X • 2.0X • 2.5X • 0.5X • 8X", "8X VIP 👑", Color(0xFFFFD700), Icons.Default.Casino, listOf(Color(0xFF212121), Color(0xFF757575)), "game_rollx_spin_card", GameLogoType.ROLLX_SPIN, "810 Players Live", true),
            FeaturedGameItem(AppScreen.AVIATOR_SPACEMAN, "CRASH", "Pragmatic Spaceman", "Astronaut Spacewalk • Celestial Planets Multiplier", "SPACE 🚀", Color(0xFF7C4DFF), Icons.Default.FlightTakeoff, listOf(Color(0xFF311B92), Color(0xFF651FFF)), "game_aviator_spaceman_card", GameLogoType.PRAGMATIC_SPACEMAN, "960 Players Live", true, AviatorProvider.PRAGMATIC_SPACEMAN),
            FeaturedGameItem(AppScreen.AVIATOR_EAGLE, "CRASH", "Eagle Aviator", "Soaring Golden Eagle • Live Aviator Curve • Instant Cashout", "EAGLE 🦅", Color(0xFFFF9100), Icons.Default.FlightTakeoff, listOf(Color(0xFF4A1803), Color(0xFFFF9100)), "game_aviator_eagle_card", GameLogoType.EAGLE_AVIATOR, "1,195 Players Live", true, AviatorProvider.EAGLE_CRASH),
            FeaturedGameItem(AppScreen.LIMBO_91, "CRASH", "Limbo 91", "91 Club Original • Set Target Multiplier 1.1x–50x • Instant Roll", "100X 🚀", NeonGreen, Icons.Default.Bolt, listOf(Color(0xFF004D40), Color(0xFF00C853)), "game_limbo_91_card", GameLogoType.LIMBO_91, "2,180 Players Live", true),
            FeaturedGameItem(AppScreen.DICE_91, "CASINO", "Dice 91", "91 Club Original • Roll Over / Under Slider • Custom Win Odds", "19.7X 🎲", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFF880E4F)), "game_dice_91_card", GameLogoType.DICE_91, "1,670 Players Live", true),
            FeaturedGameItem(AppScreen.MINES_GAME, "CRASH", "Mines Pro", "Find Diamonds • Avoid Hidden Bombs • Cashout Anytime", "DIAMOND 💎", Color(0xFF00E5FF), Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00B0FF)), "game_mines_card", GameLogoType.MINES_GAME, "1,120 Players Live", true),
            FeaturedGameItem(AppScreen.FRUITS_SLOT, "CASINO", "Lucky Fruits Slot", "Vegas 3-Reel Classic • 100x Triple 7 Jackpot", "100X JACKPOT 🍉", Color(0xFFFF3D00), Icons.Default.Casino, listOf(Color(0xFFB71C1C), Color(0xFFFF3D00)), "game_fruits_slot_card", GameLogoType.FRUITS_SLOT, "620 Players Live", true),
            FeaturedGameItem(AppScreen.TORNADO_ROULETTE, "CASINO", "Tornado Roulette", "0-36 European Wheel • Lightning 50x-500x Tornado Cards", "500X ⚡", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF1A237E), Color(0xFF00838F)), "game_tornado_roulette_card", GameLogoType.TORNADO_ROULETTE, "1,310 Players Live", true),
            FeaturedGameItem(AppScreen.LIVE_CASINO, "CASINO", "Live Casino Suite", "Lightning Roulette • Speed Baccarat • Hindi Andar Bahar • Blackjack", "500X LIVE DEALER", Color(0xFFE91E63), Icons.Default.Casino, listOf(Color(0xFF880E4F), Color(0xFFE91E63)), "game_live_casino_card", GameLogoType.LIVE_CASINO, "3,140 Players Live", true),
            FeaturedGameItem(AppScreen.TEEN_PATTI, "CASINO", "Teen Patti Royal", "Classic 3-Card Indian Poker • Chaal & Blind", "HOT 🔥", NeonRed, Icons.Default.Style, listOf(Color(0xFF311B92), Color(0xFF512DA8)), "game_teen_patti_card", GameLogoType.TEEN_PATTI, "890 Players Live", true),
            FeaturedGameItem(AppScreen.DRAGON_TIGER, "CASINO", "Dragon vs Tiger", "Fast 15-Sec Live Casino Table • 1:1 Payout", "FAST ⚡", GoldPrimary, Icons.Default.Bolt, listOf(Color(0xFF880E4F), Color(0xFFAD1457)), "game_dragon_tiger_card", GameLogoType.DRAGON_TIGER, "710 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_MEGA_FISHING, "DAMAN", "Mega Fishing", "Daman Fishing Arcade • Lock & Fire Harpoon Net • Dragon Boss 50x", "50X 🐠", Color(0xFF18FFFF), Icons.Default.Waves, listOf(Color(0xFF004D40), Color(0xFF00838F)), "game_daman_fishing_card", GameLogoType.DAMAN_MEGA_FISHING, "2,340 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_HILO, "DAMAN", "Daman Hi-Lo", "Daman Original • Predict Higher / Lower Cards • Cashout Anytime 24x", "24X 🃏", Color(0xFF00E676), Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00C853)), "game_daman_hilo_card", GameLogoType.DAMAN_HILO, "1,480 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_JHANDI_MUNDA, "DAMAN", "Jhandi Munda", "Daman Traditional • 6 Dice Symbols • 2–6 Matches Pay 2x–6x", "6X 👑", Color(0xFFFF9100), Icons.Default.EmojiEvents, listOf(Color(0xFF4E342E), Color(0xFFE65100)), "game_daman_jhandi_card", GameLogoType.DAMAN_JHANDI_MUNDA, "1,940 Players Live", true),
            FeaturedGameItem(AppScreen.COLOR_PARITY, "CASINO", "Color Prediction", "Red • Green • Violet • 30-Second Fast Rounds", "2X / 9X", NeonGreen, Icons.Default.ColorLens, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_color_card", GameLogoType.COLOR_PARITY, "620 Players Live", true),
            FeaturedGameItem(AppScreen.BIG_SMALL, "CASINO", "Big vs Small", "बड़ा (5-9) या छोटा (0-4) • 2.0x Double & 9.0x Number Win", "WINGO 🔥", NeonGreen, Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_big_small_card", GameLogoType.BIG_SMALL_WINGO, "940 Players Live", true),
            FeaturedGameItem(AppScreen.SPIN, "CASINO", "51CLUB Lucky Spin", "Mega Multiplier Wheel • Up to 10x Instant Jackpot", "10X WIN", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF3E2723), Color(0xFF5D4037)), "game_spin_card", GameLogoType.GANESH_SPIN, "340 Players Live", true),
            FeaturedGameItem(AppScreen.ROYAL_RUMMY, "CASINO", "Royal Rummy", "Indian Points Rummy • Pure Sequence, Jokers & 2.8x Pot", "2.8X 🃏", Color(0xFF00E676), Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00C853)), "game_royal_rummy_card", GameLogoType.ROYAL_RUMMY, "2,410 Players Live", true),
            FeaturedGameItem(AppScreen.LUDO, "SKILL", "Ludo Real Money", "Live 1v1 Authentic Matches • Safe Stars • Win ₹36 to ₹920", "POPULAR 🎲", Color(0xFFFF9100), Icons.Default.Casino, listOf(Color(0xFFE65100), Color(0xFFFF9100)), "game_ludo_card", GameLogoType.LUDO, "1,840 Players Live", true),
            FeaturedGameItem(AppScreen.EAGLE_GAME, "CRASH", "Golden Eagle Soar", "Soaring Eagle Multiplier • Cashout before dive", "50X SOAR 🦅", Color(0xFFFFD700), Icons.Default.Bolt, listOf(Color(0xFF78350F), Color(0xFFD97706)), "game_golden_eagle_card", GameLogoType.EAGLE_GAME, "890 Players Live", true),
            FeaturedGameItem(AppScreen.AVIATOR_BALLOON_X, "CRASH", "Balloon X Crash", "High-Altitude Hot-Air Balloon • Rapid Multiplier", "FLY 🎈", Color(0xFF00B0FF), Icons.Default.FlightTakeoff, listOf(Color(0xFF01579B), Color(0xFF0091EA)), "game_aviator_balloonx_card", GameLogoType.SMARTSOFT_BALLOON, "840 Players Live", true, AviatorProvider.SMARTSOFT_BALLOON),
            FeaturedGameItem(AppScreen.AVIATOR_BET_CRASH, "CRASH", "1xBet Crash", "High-Octane Rocket • Hyper-Speed Cashout Tables", "ROCKET 💎", NeonGreen, Icons.Default.FlightTakeoff, listOf(Color(0xFF004D40), Color(0xFF00C853)), "game_aviator_betcrash_card", GameLogoType.SPRIBE_AVIATOR, "1,290 Players Live", true, AviatorProvider.BET_CRASH),
            FeaturedGameItem(AppScreen.CRICKET_BETTING, "CRICKET", "Live Cricket Betting", "Match & Session Odds • Ball-by-Ball Live", "LIVE 🏏", RoyalBlue, Icons.Default.SportsCricket, listOf(Color(0xFF004D40), Color(0xFF00897B)), "game_cricket_card", GameLogoType.CRICKET_BETTING, "560 Players Live", true),
            FeaturedGameItem(AppScreen.FANTASY, "CRASH", "Fantasy Pro AI", "AI Team Predictor • Live Points • 2nd Inn • BGMI/Valo/FF", "AI + ₹10L", RoyalBlue, Icons.Default.EmojiEvents, listOf(Color(0xFF0D47A1), Color(0xFF1976D2)), "game_fantasy_card", GameLogoType.FANTASY_CRICKET, "2,450 Contestants", true),
            FeaturedGameItem(AppScreen.BICHO, "CASINO", "Bicho Lottery", "25 Animals (01-00) • Simple/Double/Triple/Penta & Numbers", "60X 🦁", Color(0xFFFFB300), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF558B2F)), "game_bicho_card", GameLogoType.BICHO, "860 Players Live", true),
            FeaturedGameItem(AppScreen.TRIPLE_CHANCE, "CASINO", "Triple Chance", "3-Ring Concentric Wheel • Odd/Even • Low/High • 9x Blocks", "9X 🎯", Color(0xFFE040FB), Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_triple_chance_card", GameLogoType.TRIPLE_CHANCE, "640 Players Live", true),
            FeaturedGameItem(AppScreen.MINI_ROULETTE, "CASINO", "Mini Roulette", "Fast 1-12 Casino Felt • Red/Black • Odd/Even • 11.4x Payout", "11.4X 🎡", Color(0xFF4CAF50), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF2E7D32)), "game_mini_roulette_card", GameLogoType.MINI_ROULETTE, "590 Players Live", true),
            FeaturedGameItem(AppScreen.FISH_PRAWN_CRAB, "CASINO", "Fish Prawn Crab", "6 Classic Symbols & 3 Dice Cup Roll • Up to 3:1 Triple Win", "3:1 DICE 🦀", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFF7B1FA2), Color(0xFFC62828)), "game_fish_prawn_crab_card", GameLogoType.FISH_PRAWN_CRAB, "780 Players Live", true),
            FeaturedGameItem(AppScreen.POKER_ROULETTE, "CASINO", "Poker Roulette", "Concentric Card & Suit Wheel • 10x Exact • Roadmap Stats", "10X ♠️", Color(0xFFAB47BC), Icons.Default.Style, listOf(Color(0xFF004D40), Color(0xFF6A1B9A)), "game_poker_roulette_card", GameLogoType.POKER_ROULETTE, "680 Players Live", true),
            FeaturedGameItem(AppScreen.POOL_CHAMPS, "SKILL", "Pool Champs", "Aim & Sink Colored Balls • Real Physics • Up to 6x Payout", "6X 🎱", Color(0xFF00B0FF), Icons.Default.SportsBaseball, listOf(Color(0xFF01579B), Color(0xFF00838F)), "game_pool_champs_card", GameLogoType.POOL_CHAMPS, "1,230 Players Live", true),
            FeaturedGameItem(AppScreen.SNAKES_NUMBERS, "SKILL", "Snakes & Ladders", "1-100 Board Race vs AI • Climb Ladders & Win 2.5x", "2.5X 🐍", Color(0xFF76FF03), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF558B2F)), "game_snakes_numbers_card", GameLogoType.SNAKES_NUMBERS, "960 Players Live", true),
            FeaturedGameItem(AppScreen.BINGO_SKILL, "SKILL", "Bingo Blitz", "5x5 Live Caller Card • Daub Numbers & Claim up to 8x", "8X 🔵", Color(0xFFE040FB), Icons.Default.GridOn, listOf(Color(0xFF4A148C), Color(0xFF8E24AA)), "game_bingo_skill_card", GameLogoType.BINGO_SKILL, "880 Players Live", true),
            FeaturedGameItem(AppScreen.CARROM, "SKILL", "Carrom Royal", "1v1 Wooden Carrom Board • Pocket Coins & Red Queen 2.5x", "2.5X 🎯", Color(0xFFFFB300), Icons.Default.Adjust, listOf(Color(0xFF4E342E), Color(0xFF8D6E63)), "game_carrom_card", GameLogoType.CARROM, "1,410 Players Live", true),
            FeaturedGameItem(AppScreen.FRUIT_DART, "SKILL", "Fruit Dart", "Spinning Fruit Wheel • 5 Darts • Cashout & Dodge Bombs", "ARCADE 🎯", Color(0xFFFF3D00), Icons.Default.TrackChanges, listOf(Color(0xFF1B5E20), Color(0xFFD84315)), "game_fruit_dart_card", GameLogoType.FRUIT_DART, "740 Players Live", true),
            FeaturedGameItem(AppScreen.SPEED_CHESS, "SKILL", "Speed Chess", "8x8 Live Chess vs AI • Capture Pieces & Checkmate 5x", "5X ♟️", Color(0xFFAEEA00), Icons.Default.EmojiEvents, listOf(Color(0xFF263238), Color(0xFF33691E)), "game_speed_chess_card", GameLogoType.SPEED_CHESS, "1,110 Players Live", true),
            FeaturedGameItem(AppScreen.FRUIT_CHOP, "SKILL", "Fruit Chop", "Swipe to Slice Flying Fruits • Combo Multipliers up to 8x", "8X 🍍", Color(0xFFFFC400), Icons.Default.Bolt, listOf(Color(0xFF3E2723), Color(0xFFFF6F00)), "game_fruit_chop_card", GameLogoType.FRUIT_CHOP, "990 Players Live", true),
            FeaturedGameItem(AppScreen.BLOCK_PUZZLE, "SKILL", "Block Puzzle", "8x8 Jewel Grid • Clear Full Rows & Columns for 12x", "12X 🧱", Color(0xFF00E5FF), Icons.Default.GridView, listOf(Color(0xFF0D47A1), Color(0xFF00838F)), "game_block_puzzle_card", GameLogoType.BLOCK_PUZZLE, "830 Players Live", true),
            FeaturedGameItem(AppScreen.SURFER_SHARK, "SKILL", "Surfer Shark", "3-Lane Ocean Runner • Collect Gold Pearls & Dodge Mines", "8X 🦈", Color(0xFF18FFFF), Icons.Default.Waves, listOf(Color(0xFF006064), Color(0xFF0277BD)), "game_surfer_shark_card", GameLogoType.SURFER_SHARK, "1,020 Players Live", true),
            FeaturedGameItem(AppScreen.BLACKJACK_21, "CASINO", "Blackjack 21", "Single & 3-Seat Multiplayer • Hit, Stand & Double 3:2", "21 ROYAL 🃏", EmeraldAccent, Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00897B)), "game_blackjack_card", GameLogoType.BLACKJACK_21, "1,260 Players Live", true),
            FeaturedGameItem(AppScreen.TEXAS_HOLDEM_POKER, "CASINO", "Texas Hold'em", "Cash Tables & VIP Sit & Go Tournaments • 7-Card Showdown", "VIP POKER ♠️", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF1A237E), Color(0xFF4A148C)), "game_texas_poker_card", GameLogoType.TEXAS_HOLDEM_POKER, "1,540 Players Live", true),
            FeaturedGameItem(AppScreen.DRAGONGEMS_CLASH, "CASINO", "DragonGems", "4-Reel Imperial Slots + Win Multiplier Reel & Extra Bet", "15X SLOTS", GoldPrimary, Icons.Default.AutoAwesome, listOf(Color(0xFF6A1B9A), Color(0xFFC62828)), "game_dragongems_card", GameLogoType.DRAGONGEMS_CLASH, "1,650 Players Live", true),
            FeaturedGameItem(AppScreen.VORTEX, "CRASH", "Vortex Wheel", "3-Ring Fire, Earth & Water Concentric Wheel • Instant Cashout", "20.5X 🔥", Color(0xFFFF6D00), Icons.Default.Cyclone, listOf(Color(0xFF880E4F), Color(0xFF4A148C)), "game_vortex_card", GameLogoType.VORTEX, "1,380 Players Live", true),
            FeaturedGameItem(AppScreen.K3_LOTTERY, "CASINO", "K3 Dice", "3-Dice Sum (3–18) • Big/Small • Odd/Even • Any Triple 28x", "28X K3 🎲", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFFD84315), Color(0xFFFF8F00)), "game_k3_lottery_card", GameLogoType.K3_LOTTERY, "2,120 Players Live", true),
            FeaturedGameItem(AppScreen.FIVE_D_LOTTERY, "CASINO", "5D Lottery", "1:30 Min Draw • Big/Small, Green/Red/Violet & Number 9x", "5D 1:30 🔥", Color(0xFF00E676), Icons.Default.FormatListNumbered, listOf(Color(0xFF00695C), Color(0xFF00C853)), "game_5d_lottery_card", GameLogoType.FIVE_D_LOTTERY, "1,740 Players Live", true),
            FeaturedGameItem(AppScreen.TRX_WIN, "CASINO", "TRX WinGo", "Tron Blockchain Hash Verifiable Draw • Red/Green/Violet & 0–9", "TRON ⚡", Color(0xFFE040FB), Icons.Default.CurrencyBitcoin, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_trx_win_card", GameLogoType.TRX_WIN, "1,930 Players Live", true),
            FeaturedGameItem(AppScreen.MOTO_RACING, "SKILL", "Moto Racing", "30s Superbike Finish Order (#1–#10) • Odd/Even & Podium 8x", "MOTO 🏍️", Color(0xFFFF6E40), Icons.Default.TwoWheeler, listOf(Color(0xFFBF360C), Color(0xFFE64A19)), "game_moto_racing_card", GameLogoType.MOTO_RACING, "1,290 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_KENO, "DAMAN", "Daman Keno", "Daman Lottery • Pick 1–8 Numbers (1–40) • 10-Ball Draw up to 50x", "50X 🎱", Color(0xFFE040FB), Icons.Default.GridOn, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_daman_keno_card", GameLogoType.DAMAN_KENO, "1,150 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_7UP_DOWN, "DAMAN", "7 Up Down", "Daman Casino • 2–6 Down (2x) • Lucky 7 (5x) • 8–12 Up (2x)", "5X 🎲", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFF880E4F), Color(0xFFC62828)), "game_daman_7updown_card", GameLogoType.DAMAN_7UP_DOWN, "1,820 Players Live", true),
            FeaturedGameItem(AppScreen.DAMAN_COIN_FLIP, "DAMAN", "Coin Flip", "Daman Original • Heads or Tails • 5x Win Streak up to 30x", "30X 🪙", GoldPrimary, Icons.Default.MonetizationOn, listOf(Color(0xFF3E2723), Color(0xFFF57F17)), "game_daman_coinflip_card", GameLogoType.DAMAN_COIN_FLIP, "1,370 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_EXCHANGE_CRICKET, "WINFIX", "Cricket Exchange", "Winfix.one Exchange • Back / Lay Match & Session Fancy Markets", "BACK/LAY 🏏", Color(0xFF00E5FF), Icons.Default.SportsCricket, listOf(Color(0xFF062A44), Color(0xFF00838F)), "game_winfix_exchange_card", GameLogoType.WINFIX_EXCHANGE_CRICKET, "3,420 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_AAA, "WINFIX", "Amar Akbar Anthony", "Winfix.one Live Casino • Amar (A-6) • Akbar (7-10) • Anthony (J-K)", "3.95X 🎬", Color(0xFFE040FB), Icons.Default.Style, listOf(Color(0xFF4A148C), Color(0xFF880E4F)), "game_winfix_aaa_card", GameLogoType.WINFIX_AAA, "2,150 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_32_CARDS, "WINFIX", "32 Cards", "Winfix.one Classic • Player 8, 9, 10 & 11 Fast Table Odds", "10.5X 🃏", Color(0xFFFFD54F), Icons.Default.Style, listOf(Color(0xFF1B5E20), Color(0xFF004D40)), "game_winfix_32cards_card", GameLogoType.WINFIX_32_CARDS, "1,860 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_TP_2020, "WINFIX", "Teen Patti 20-20", "Winfix.one Live • Player A vs Player B + Pair Plus Bonus 6x", "TP 20-20 ♠️", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_winfix_tp2020_card", GameLogoType.WINFIX_TP_2020, "2,640 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_ANDAR_BAHAR, "WINFIX", "Andar Bahar", "Winfix.one Live • Joker Card Reveal • Andar (1.9x) vs Bahar (2.0x)", "LIVE AB 🔴", Color(0xFFFF5252), Icons.Default.Style, listOf(Color(0xFF7F0000), Color(0xFFC62828)), "game_winfix_ab_card", GameLogoType.WINFIX_ANDAR_BAHAR, "2,310 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_LUCKY7, "WINFIX", "Lucky 7 Card", "Winfix.one Fast • Low (A-6), Lucky 7 (11x) or High (8-K) + Red/Black", "11X 7️⃣", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF3E2723), Color(0xFFBF360C)), "game_winfix_lucky7_card", GameLogoType.WINFIX_LUCKY7, "1,970 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_WORLI_MATKA, "WINFIX", "Worli Matka", "Winfix.one Matka • Single Digit 0-9 (9.5x) & Odd/Even Markets", "9.5X 🔮", Color(0xFFFF9100), Icons.Default.AutoAwesome, listOf(Color(0xFF311B92), Color(0xFF6A1B9A)), "game_winfix_matka_card", GameLogoType.WINFIX_WORLI_MATKA, "2,080 Players Live", true),
            FeaturedGameItem(AppScreen.WINFIX_BACCARAT, "WINFIX", "Baccarat Pro", "Winfix.one VIP Table • Player, Banker, Tie (8x) & Pair Side Bets", "8X VIP 👑", Color(0xFF00B0FF), Icons.Default.Casino, listOf(Color(0xFF0D47A1), Color(0xFF006064)), "game_winfix_baccarat_card", GameLogoType.WINFIX_BACCARAT, "1,790 Players Live", true)
        ) + FiftyGamesCatalog.CLASSIC_TABLE_GAMES.map { def ->
            FeaturedGameItem(
                screen = AppScreen.FIFTY_GAME_ARENA,
                category = def.category,
                title = def.name,
                subtitle = def.tagline,
                tag = def.badgeTag,
                tagColor = Color(def.accentHex),
                icon = Icons.Default.Casino,
                gradient = listOf(Color(def.gradStartHex), Color(def.gradEndHex)),
                testTag = "game_50_${def.id}",
                logoType = null,
                livePlayers = def.livePlayers,
                enabled = true,
                customDrawableRes = def.logoResId,
                fiftyGameId = def.id,
                luxuryBackdropRes = def.luxuryBackdropResId,
                isLuxuryCasino = true,
                luxuryGlyph = def.crestGlyph
            )
        } + FiftyGamesCatalog.FIFTY_NEW_GAMES.map { def ->
            FeaturedGameItem(
                screen = AppScreen.FIFTY_GAME_ARENA,
                category = def.category,
                title = def.name,
                subtitle = def.tagline,
                tag = def.badgeTag,
                tagColor = Color(def.accentHex),
                icon = Icons.Default.Casino,
                gradient = listOf(Color(def.gradStartHex), Color(def.gradEndHex)),
                testTag = "game_50_${def.id}",
                logoType = null,
                livePlayers = def.livePlayers,
                enabled = true,
                customDrawableRes = def.logoResId,
                fiftyGameId = def.id,
                luxuryBackdropRes = def.luxuryBackdropResId,
                isLuxuryCasino = true,
                luxuryGlyph = def.crestGlyph
            )
        }
    }

    val gameVisibilityKey = remember(
        adminConfig.isCrashDuelXEnabled,
        adminConfig.isAviatorEnabled,
        adminConfig.isCarRacingEnabled,
        adminConfig.isChickenRoadEnabled,
        adminConfig.isBalloonEnabled,
        adminConfig.isHotCricketEnabled,
        adminConfig.isPlinko91Enabled,
        adminConfig.isMultiHot5Enabled,
        adminConfig.isDamanTowerEnabled,
        adminConfig.isDamanGoalEnabled,
        adminConfig.isFortuneCatchEnabled,
        adminConfig.isCarXEnabled,
        adminConfig.isRollxSmartEnabled,
        adminConfig.isMineIslandEnabled,
        adminConfig.isTrainXEnabled,
        adminConfig.isRollxSpinEnabled,
        adminConfig.isLimbo91Enabled,
        adminConfig.isDice91Enabled,
        adminConfig.isMinesEnabled,
        adminConfig.isFruitsEnabled,
        adminConfig.isTornadoRouletteEnabled,
        adminConfig.isLiveCasinoEnabled,
        adminConfig.isTeenPattiEnabled,
        adminConfig.isDragonTigerEnabled,
        adminConfig.isDamanFishingEnabled,
        adminConfig.isDamanHiLoEnabled,
        adminConfig.isDamanJhandiMundaEnabled,
        adminConfig.isColorParityEnabled,
        adminConfig.isBigSmallEnabled,
        adminConfig.isSpinEnabled,
        adminConfig.isRoyalRummyEnabled,
        adminConfig.isLudoEnabled,
        adminConfig.isEagleEnabled,
        adminConfig.isCricketBettingEnabled,
        adminConfig.isFantasyEnabled,
        adminConfig.isBichoEnabled,
        adminConfig.isTripleChanceEnabled,
        adminConfig.isMiniRouletteEnabled,
        adminConfig.isFishPrawnCrabEnabled,
        adminConfig.isPokerRouletteEnabled,
        adminConfig.isPoolChampsEnabled,
        adminConfig.isSnakesNumbersEnabled,
        adminConfig.isBingoSkillEnabled,
        adminConfig.isCarromEnabled,
        adminConfig.isFruitDartEnabled,
        adminConfig.isSpeedChessEnabled,
        adminConfig.isFruitChopEnabled,
        adminConfig.isBlockPuzzleEnabled,
        adminConfig.isSurferSharkEnabled,
        adminConfig.isBlackjackEnabled,
        adminConfig.isTexasPokerEnabled,
        adminConfig.isDragonGemsEnabled,
        adminConfig.isVortexEnabled,
        adminConfig.isK3Enabled,
        adminConfig.is5DEnabled,
        adminConfig.isTrxWinEnabled,
        adminConfig.isMotoRacingEnabled,
        adminConfig.isDamanKenoEnabled,
        adminConfig.isDaman7UpDownEnabled,
        adminConfig.isDamanCoinFlipEnabled,
        adminConfig.isWinfixExchangeEnabled,
        adminConfig.isWinfixAaaEnabled,
        adminConfig.isWinfix32CardsEnabled,
        adminConfig.isWinfixTp2020Enabled,
        adminConfig.isWinfixAndarBaharEnabled,
        adminConfig.isWinfixLucky7Enabled,
        adminConfig.isWinfixWorliMatkaEnabled,
        adminConfig.isWinfixBaccaratEnabled,
        adminConfig.disabledFiftyGameIds
    ) {
        adminConfig.disabledFiftyGameIds.hashCode() * 31 + listOf(
            adminConfig.isCrashDuelXEnabled,
            adminConfig.isAviatorEnabled,
            adminConfig.isCarRacingEnabled,
            adminConfig.isChickenRoadEnabled,
            adminConfig.isBalloonEnabled,
            adminConfig.isHotCricketEnabled,
            adminConfig.isPlinko91Enabled,
            adminConfig.isMultiHot5Enabled,
            adminConfig.isDamanTowerEnabled,
            adminConfig.isDamanGoalEnabled,
            adminConfig.isFortuneCatchEnabled,
            adminConfig.isCarXEnabled,
            adminConfig.isRollxSmartEnabled,
            adminConfig.isMineIslandEnabled,
            adminConfig.isTrainXEnabled,
            adminConfig.isRollxSpinEnabled,
            adminConfig.isLimbo91Enabled,
            adminConfig.isDice91Enabled,
            adminConfig.isMinesEnabled,
            adminConfig.isFruitsEnabled,
            adminConfig.isTornadoRouletteEnabled,
            adminConfig.isLiveCasinoEnabled,
            adminConfig.isTeenPattiEnabled,
            adminConfig.isDragonTigerEnabled,
            adminConfig.isDamanFishingEnabled,
            adminConfig.isDamanHiLoEnabled,
            adminConfig.isDamanJhandiMundaEnabled,
            adminConfig.isColorParityEnabled,
            adminConfig.isBigSmallEnabled,
            adminConfig.isSpinEnabled,
            adminConfig.isRoyalRummyEnabled,
            adminConfig.isLudoEnabled,
            adminConfig.isEagleEnabled,
            adminConfig.isCricketBettingEnabled,
            adminConfig.isFantasyEnabled,
            adminConfig.isBichoEnabled,
            adminConfig.isTripleChanceEnabled,
            adminConfig.isMiniRouletteEnabled,
            adminConfig.isFishPrawnCrabEnabled,
            adminConfig.isPokerRouletteEnabled,
            adminConfig.isPoolChampsEnabled,
            adminConfig.isSnakesNumbersEnabled,
            adminConfig.isBingoSkillEnabled,
            adminConfig.isCarromEnabled,
            adminConfig.isFruitDartEnabled,
            adminConfig.isSpeedChessEnabled,
            adminConfig.isFruitChopEnabled,
            adminConfig.isBlockPuzzleEnabled,
            adminConfig.isSurferSharkEnabled,
            adminConfig.isBlackjackEnabled,
            adminConfig.isTexasPokerEnabled,
            adminConfig.isDragonGemsEnabled,
            adminConfig.isVortexEnabled,
            adminConfig.isK3Enabled,
            adminConfig.is5DEnabled,
            adminConfig.isTrxWinEnabled,
            adminConfig.isMotoRacingEnabled,
            adminConfig.isDamanKenoEnabled,
            adminConfig.isDaman7UpDownEnabled,
            adminConfig.isDamanCoinFlipEnabled,
            adminConfig.isWinfixExchangeEnabled,
            adminConfig.isWinfixAaaEnabled,
            adminConfig.isWinfix32CardsEnabled,
            adminConfig.isWinfixTp2020Enabled,
            adminConfig.isWinfixAndarBaharEnabled,
            adminConfig.isWinfixLucky7Enabled,
            adminConfig.isWinfixWorliMatkaEnabled,
            adminConfig.isWinfixBaccaratEnabled
        ).hashCode()
    }

    val filteredGames = remember(baseFeaturedGames, gameVisibilityKey, searchQuery, selectedCategory, favoriteRoutes) {
        val queryTrimmed = searchQuery.trim()
        baseFeaturedGames.filter { game ->
            val favKey = game.fiftyGameId ?: game.screen.name
            isHomeGameEnabled(game, adminConfig) &&
                (selectedCategory == "ALL" ||
                    (selectedCategory == "50_NEW" && game.fiftyGameId != null) ||
                    (selectedCategory == "FAV" && favKey in favoriteRoutes) ||
                    (selectedCategory == "CASINO" && (game.category == "CASINO" || game.category == "DICE_TABLE" || game.category == "SLOTS")) ||
                    (selectedCategory == "CRICKET" && (game.category == "CRICKET" || game.screen == AppScreen.WINFIX_EXCHANGE_CRICKET || game.screen == AppScreen.FANTASY)) ||
                    game.category == selectedCategory) &&
                (queryTrimmed.isBlank() ||
                    game.title.contains(queryTrimmed, ignoreCase = true) ||
                    game.subtitle.contains(queryTrimmed, ignoreCase = true) ||
                    game.tag.contains(queryTrimmed, ignoreCase = true))
        }.let { list ->
            if (selectedCategory == "ALL" && queryTrimmed.isBlank() && favoriteRoutes.isNotEmpty()) {
                val (favs, others) = list.partition { (it.fiftyGameId ?: it.screen.name) in favoriteRoutes }
                favs + others
            } else {
                list
            }
        }
    }

    val chunkedGames = remember(filteredGames) { filteredGames.chunked(3) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF10131A))
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
    ) {
        // Maintenance Mode Alert Banner (Admin Controlled)
        if (adminConfig.maintenanceMode) {
            item {
                Surface(
                    color = NeonRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeonRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Maintenance",
                            tint = NeonRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "SERVER & GAMES UNDER MAINTENANCE",
                                color = NeonRed,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                            Text(
                                text = adminConfig.maintenanceMessage.ifBlank { "All games are temporarily paused for scheduled maintenance." },
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // Top Crimson Ticker + Deposit & Withdraw Strip (Matches Screenshot Header)
        item(key = "top_ticker_deposit_withdraw_bar") {
            val tickerMessage = if (adminConfig.broadcast.isEnabled && adminConfig.broadcast.message.isNotBlank()) {
                adminConfig.broadcast.message
            } else {
                "BEST ONLINE GAMING • INSTANT WITHDRAW"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = Color(0xFFA71D2A),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tickerMessage,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Announcement",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = { onNavigate(AppScreen.WALLET_DEPOSIT) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF339E47)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxHeight()
                        .testTag("home_deposit_btn")
                ) {
                    Text(
                        text = strings.deposit,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = { onNavigate(AppScreen.WALLET_WITHDRAW) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9383A)),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxHeight()
                        .testTag("home_withdraw_btn")
                ) {
                    Text(
                        text = strings.withdraw,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Compact Mobile Recharge Strip (Jio • Airtel • Vi • BSNL • 1.5% Cashback • 24h)
        item(key = "home_mobile_recharge_strip") {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF141C2B),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onNavigate(AppScreen.MOBILE_RECHARGE) }
                    .testTag("home_recharge_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF132238), Color(0xFF1A251D))
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GoldPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = "Mobile Recharge",
                                tint = GoldPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Mobile Recharge",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Surface(
                                    color = NeonGreen.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(0.6.dp, NeonGreen.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "1.5% CASHBACK",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SimOperatorEmblem(operator = "Jio", size = 18.dp)
                                SimOperatorEmblem(operator = "Airtel", size = 18.dp)
                                SimOperatorEmblem(operator = "Vi", size = 18.dp)
                                SimOperatorEmblem(operator = "BSNL", size = 18.dp)
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "• 24h",
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Surface(
                        color = GoldPrimary,
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = "Recharge",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Compact Wallet Balance & Category Header Strip ("SMART" + filters + search toggle)
        item(key = "smart_header_and_filters") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF171B24))
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("home_wallet_card"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SMART",
                            color = Color(0xFFF5A623),
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color(0xFF222836),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = "₹${String.format("%.2f", user?.wallet?.totalBalance ?: 0.0)} • ${user?.id ?: "SG-7821"}",
                                color = GoldCream,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = Color(0xFF222836),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onNavigate(AppScreen.ALL_GAME_HISTORY) }
                                .testTag("home_all_game_history_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.History, contentDescription = strings.allGameHistory, tint = Color(0xFF42A5F5), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("History", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }

                        Surface(
                            color = if (showSearchBar || searchQuery.isNotEmpty()) GoldPrimary.copy(alpha = 0.2f) else Color(0xFF222836),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showSearchBar = !showSearchBar }
                                .testTag("home_search_toggle_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "Search Games",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                if (showSearchBar || searchQuery.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchGamesPlaceholder, fontSize = 12.sp, color = TextSecondary) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search Games", tint = GoldPrimary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder,
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_game_search_input")
                    )
                }

                val categories = remember(favoriteRoutes.size, strings) {
                    listOf(
                        "ALL" to "SMART",
                        "DICE_TABLE" to "DICE & TABLE 🎲",
                        "SLOTS" to "SLOTS 🎰",
                        "50_NEW" to "250 CASINO 👑",
                        "CRICKET" to "CRICKET 🏏",
                        "CRASH" to "CRASH",
                        "CASINO" to "CASINO",
                        "SKILL" to "SKILL",
                        "DAMAN" to "DAMAN",
                        "WINFIX" to "WINFIX",
                        "FAV" to "★ ${favoriteRoutes.size}"
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories, key = { it.first }, contentType = { "filter_chip" }) { (key, label) ->
                        val selected = selectedCategory == key
                        Surface(
                            color = if (selected) Color(0xFFF5A623) else Color(0xFF1A1F2B),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                0.8.dp,
                                if (selected) Color(0xFFF5A623) else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedCategory = key }
                                .testTag("home_filter_chip_${key.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color(0xFF10131A) else TextPrimary,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3-Column Edge-to-Edge Game Artwork Grid (Matches Screenshot Layout)
        if (filteredGames.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.SearchOff, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (selectedCategory == "FAV") "No Favorite Games Pinned Yet" else "No Matching Games Found",
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (selectedCategory == "FAV") "Long-press any game tile to pin it to your Favorites list." else "Try another keyword or reset category filters.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                searchQuery = ""
                                selectedCategory = "ALL"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reset_game_filters_btn")
                        ) {
                            Text("Reset Filters", color = DarkBackground, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        } else {
            items(
                items = chunkedGames,
                key = { rowGames -> rowGames.joinToString("_") { "${it.screen.name}_${it.fiftyGameId ?: it.aviatorProvider?.id ?: "d"}" } },
                contentType = { "game_grid_row_3" }
            ) { rowGames ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    for (col in 0 until 3) {
                        val game = rowGames.getOrNull(col)
                        if (game != null) {
                            val favKey = game.fiftyGameId ?: game.screen.name
                            val isFav = favKey in favoriteRoutes
                            val aviatorProvider = game.aviatorProvider
                            GameArtworkTile(
                                type = game.logoType,
                                title = game.title,
                                fallbackIcon = game.icon,
                                fallbackGradient = game.gradient,
                                liveBadge = if (game.isLuxuryCasino) game.livePlayers else null,
                                customDrawableRes = game.customDrawableRes,
                                luxuryBackdropRes = game.luxuryBackdropRes,
                                isLuxuryCasino = game.isLuxuryCasino,
                                luxuryGlyph = game.luxuryGlyph,
                                liveBadgeSlot = if (aviatorProvider != null && repository != null) {
                                    {
                                        AviatorTileLiveBadge(
                                            repository = repository,
                                            provider = aviatorProvider,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                        )
                                    }
                                } else null,
                                isFavorite = isFav,
                                modifier = Modifier
                                    .weight(1f)
                                    .combinedClickable(
                                        onClick = {
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (game.fiftyGameId != null) {
                                                onOpenFiftyGame(FiftyGamesCatalog.findById(game.fiftyGameId))
                                            } else {
                                                game.aviatorProvider?.let { repository?.setAviatorProvider(it) }
                                                onNavigate(game.screen)
                                            }
                                        },
                                        onLongClick = if (repository != null) {
                                            {
                                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val nowFav = !isFav
                                                repository.toggleFavoriteGame(favKey)
                                                Toast.makeText(
                                                    context,
                                                    if (nowFav) "★ ${game.title} pinned to Favorites!" else "Removed from Favorites",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } else null
                                    )
                                    .testTag(game.testTag)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Secondary Quick Actions, Bonuses & VIP Hub (Preserved cleanly below the game grid)
        item(key = "wallet_quick_actions_below_grid") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable { onNavigate(AppScreen.WALLET_HISTORY) }
                            .testTag("home_statement_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.pdfCsvStatement, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    if (repository != null) {
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clickable { showProvablyFairDialog = true }
                                .testTag("home_provably_fair_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = "Provably Fair SHA-256", tint = EmeraldAccent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SHA-256 Fair", color = EmeraldAccent, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = WarningOrange.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clickable { onOpenFirstDepositPopup() }
                            .testTag("home_first_deposit_bonus_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.firstBonus, color = WarningOrange, fontWeight = FontWeight.Black, fontSize = 10.5.sp, maxLines = 1)
                        }
                    }

                    Surface(
                        color = Color(0xFFFB5855).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFFB5855).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clickable { onNavigate(AppScreen.TOP_UP_COUPONS) }
                            .testTag("home_topup_coupons_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = Color(0xFFFF7A77), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.coupons, color = Color(0xFFFF9A97), fontWeight = FontWeight.Black, fontSize = 10.5.sp, maxLines = 1)
                        }
                    }

                    Surface(
                        color = GoldPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clickable { onNavigate(AppScreen.VIP_LEVEL) }
                            .testTag("home_vip_1_10_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("VIP 1–10", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.5.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (repository != null) {
            item(key = "rewards_vault_promo_row") {
                val canClaimCheckIn = repository.canClaimDailyCheckIn(user)
                val nextCheckInDay = repository.getNextDailyCheckInDay(user)
                val safeBalance = user?.safeVaultBalance ?: 0.0
                val activePromosCount = remember(adminConfig.promoCodes, user?.mobileNumber) {
                    val mob = user?.mobileNumber.orEmpty()
                    adminConfig.promoCodes.count {
                        it.isEnabled && it.usedCount < it.maxUses && !repository.hasUserRedeemedPromo(mob, it.code)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (canClaimCheckIn) NeonGreen.copy(alpha = 0.14f) else DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (canClaimCheckIn) NeonGreen.copy(alpha = 0.7f) else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDailyCheckInDialog = true
                            }
                            .testTag("home_daily_checkin_pill")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = "7-Day Check-In", tint = if (canClaimCheckIn) NeonGreen else GoldPrimary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Day $nextCheckInDay/7", color = if (canClaimCheckIn) NeonGreen else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val dailyRewardAmt = repository.getDailyCheckInRewardForDay(nextCheckInDay).toInt()
                            Text(if (canClaimCheckIn) "CLAIM ₹$dailyRewardAmt" else "STREAK ✅", color = if (canClaimCheckIn) NeonGreen else TextSecondary, fontWeight = FontWeight.Black, fontSize = 9.sp)
                        }
                    }

                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSafeVaultDialog = true
                            }
                            .testTag("home_safe_vault_pill")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LockClock, contentDescription = "Safe Vault", tint = Color(0xFFFFB300), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Safe Vault", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("₹${String.format("%.0f", safeBalance)} (0.1%)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                        }
                    }

                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clickable {
                                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showPromoDialog = true
                            }
                            .testTag("home_gift_code_pill")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CardGiftcard, contentDescription = "Gift Code", tint = WarningOrange, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gift Code", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(if (activePromosCount > 0) "$activePromosCount Active 🎁" else "Redeem Now", color = if (activePromosCount > 0) WarningOrange else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            AutoRotating6BannersCarousel(
                adminConfig = adminConfig,
                onNavigate = onNavigate
            )
        }

        item {
            LiveCricketScoreHomeSection(
                onOpenFantasy = { onNavigate(AppScreen.FANTASY) },
                onOpenCricketBetting = { onNavigate(AppScreen.CRICKET_BETTING) }
            )
        }

        // Live Winners Today Section with 36+ Fake Winners!
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.liveWinnersToday,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = GoldLight)
                            )
                        }

                        Surface(
                            color = NeonRed.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.linearGradient(listOf(NeonRed, DarkBorder)))
                        ) {
                            Text(
                                text = "● LIVE DRAWS",
                                color = NeonRed,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Live Payout Counter
                    Surface(
                        color = DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.totalWonToday, color = TextSecondary, fontSize = 11.sp)
                            Text("₹18,45,290.00 Paid Out", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val displayedWinners = if (showAllWinners) fakeWinnersList else fakeWinnersList.take(8)

                    displayedWinners.forEachIndexed { index, winner ->
                        WinnerRow(
                            name = winner.name,
                            game = winner.game,
                            prize = winner.prize,
                            time = winner.time
                        )
                        if (index < displayedWinners.size - 1) {
                            HorizontalDivider(color = DarkBorder.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Show More / Show Less Button
                    OutlinedButton(
                        onClick = { showAllWinners = !showAllWinners },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkSurfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (showAllWinners) strings.showLess else "${strings.viewAllWinners} (${fakeWinnersList.size}) ▾",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 24x7 Customer Service Helpline Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.5f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_customer_service_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonGreen, GoldPrimary))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SupportAgent,
                                    contentDescription = "Customer Service",
                                    tint = DarkBackground,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "24x7 CUSTOMER SERVICE BOT",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        color = TextGold,
                                        fontSize = 13.sp
                                    )
                                )
                                Text(
                                    text = "24x7 Live Chat Support",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                        }

                        Surface(
                            color = NeonGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "ONLINE 🟢",
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Deposit, withdrawal, or game rules problem? Connect directly with our instant customer care bot or live support agent anytime.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SupportFaqSection(
                        minDepositAmount = adminConfig.minDepositAmount,
                        minWithdrawalAmount = adminConfig.minWithdrawalAmount,
                        onNavigateToDeposit = { onNavigate(AppScreen.WALLET_DEPOSIT) },
                        onNavigateToWithdraw = { onNavigate(AppScreen.WALLET_WITHDRAW) },
                        onNavigateToPassbook = { onNavigate(AppScreen.WALLET_HISTORY) },
                        onOpenFullSupport = onOpenSupportFaq,
                        testTagPrefix = "home_support_faq"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenSupport,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_support_bot_btn")
                        ) {
                            Icon(Icons.Default.SmartToy, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Live Support Chat", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 18+ Responsible Gaming Notice + About + Dark Theme + Version Footer
            Responsible18PlusNoticeCard(
                onReadFull = { show18PlusDialog = true },
                compact = true,
                modifier = Modifier.testTag("home_18plus_notice_card")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("home_footer_settings_btn")
                    ) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dark • Settings", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showAboutDialog = true },
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(44.dp)
                            .testTag("home_footer_about_btn")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("About App", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showVersionDialog = true },
                        border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(44.dp)
                            .testTag("home_footer_version_btn")
                    ) {
                        Text("v${BuildConfig.VERSION_NAME}", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (show18PlusDialog) {
        Responsible18PlusDialog(onDismiss = { show18PlusDialog = false })
    }
    if (showAboutDialog) {
        AboutAppDialog(onDismiss = { showAboutDialog = false })
    }
    if (showVersionDialog) {
        VersionInfoDialog(onDismiss = { showVersionDialog = false })
    }
    if (showDailyCheckInDialog && repository != null) {
        DailyCheckInStreakDialog(
            user = user,
            repository = repository,
            onDismiss = { showDailyCheckInDialog = false }
        )
    }
    if (showSafeVaultDialog && repository != null) {
        RealSafeVaultDialog(
            user = user,
            repository = repository,
            onDismiss = { showSafeVaultDialog = false }
        )
    }
    if (showPromoDialog && repository != null) {
        RedeemPromoCodeDialog(
            user = user,
            repository = repository,
            onDismiss = { showPromoDialog = false }
        )
    }
    if (showProvablyFairDialog && repository != null) {
        ProvablyFairModal(
            repository = repository,
            onDismiss = { showProvablyFairDialog = false }
        )
    }
}

@Composable
private fun CasinoGamesFeatures6CardGrid(
    adminConfig: AdminConfig,
    onNavigate: (AppScreen) -> Unit
) {
    data class CasinoFeatureTile(
        val title: String,
        val subtitle: String,
        val badge: String,
        val screen: AppScreen,
        val logoType: GameLogoType,
        val enabled: Boolean,
        val tag: String
    )
    val tiles = listOf(
        CasinoFeatureTile("Slot Games", "Slot Themes • Jackpots • Free Practice", "SLOTS", AppScreen.FRUITS_SLOT, GameLogoType.FRUITS_SLOT, adminConfig.isFruitsEnabled, "casino_feature_slots"),
        CasinoFeatureTile("Roulette", "Practice Mode • 500x Lightning Wheel", "500X", AppScreen.TORNADO_ROULETTE, GameLogoType.TORNADO_ROULETTE, adminConfig.isTornadoRouletteEnabled, "casino_feature_roulette"),
        CasinoFeatureTile("Blackjack", "Single & 3-Seat • 3:2 Payout", "21 ROYAL", AppScreen.BLACKJACK_21, GameLogoType.BLACKJACK_21, adminConfig.isBlackjackEnabled, "casino_feature_blackjack"),
        CasinoFeatureTile("Poker", "Texas Hold'em • VIP Tournaments", "HOLD'EM", AppScreen.TEXAS_HOLDEM_POKER, GameLogoType.TEXAS_HOLDEM_POKER, adminConfig.isTexasPokerEnabled, "casino_feature_poker"),
        CasinoFeatureTile("Bingo", "Daily Bingo • Multiplayer Halls", "8X CALLER", AppScreen.BINGO_SKILL, GameLogoType.BINGO_SKILL, adminConfig.isBingoSkillEnabled, "casino_feature_bingo"),
        CasinoFeatureTile("Teen Patti", "Live Table • Private #TP Rooms", "3-CARD", AppScreen.TEEN_PATTI, GameLogoType.TEEN_PATTI, adminConfig.isTeenPattiEnabled, "casino_feature_teen_patti")
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("casino_games_features_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "1. Casino Games Features",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        color = GoldCream,
                        fontSize = 15.sp
                    )
                )
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(0.8.dp, GoldPrimary.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "6 GAMES LIVE",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            for (rowIndex in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (colIndex in 0..1) {
                        val tile = tiles[rowIndex * 2 + colIndex]
                        Surface(
                            color = if (tile.enabled) DarkCardSurface else DarkSurfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (tile.enabled) GoldPrimary.copy(alpha = 0.45f) else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 102.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = tile.enabled) { onNavigate(tile.screen) }
                                .testTag(tile.tag)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GameLogoBadge(type = tile.logoType, size = 38.dp)
                                    Surface(
                                        color = if (tile.enabled) EmeraldAccent.copy(alpha = 0.18f) else NeonRed.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (tile.enabled) tile.badge else "OFF",
                                            color = if (tile.enabled) NeonGreen else NeonRed,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 8.5.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = tile.title,
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = tile.subtitle,
                                    color = TextSecondary,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameFeatureCard(
    title: String,
    subtitle: String,
    tag: String,
    tagColor: Color,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    testTag: String,
    logoType: GameLogoType? = null,
    livePlayers: String? = null,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    favoriteTestTag: String? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isFavorite == true) 1.2.dp else 0.9.dp,
            brush = if (isFavorite == true) LuxuryBrushes.goldCardBorderFavorite else LuxuryBrushes.goldCardBorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logoType != null) {
                GameLogoBadge(type = logoType, size = 70.dp, showProviderTag = true)
            } else {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(gradient))
                        .border(1.5.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xE60B0E17))
                            .border(1.dp, GoldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = GoldLight,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = tagColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = tag,
                            color = tagColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp),
                    maxLines = 1
                )

                if (livePlayers != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(NeonGreen)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = livePlayers,
                            color = NeonGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isFavorite != null && onToggleFavorite != null) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .let { if (favoriteTestTag != null) it.testTag(favoriteTestTag) else it }
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                        tint = if (isFavorite) GoldPrimary else TextSecondary
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Play $title",
                tint = GoldPrimary
            )
        }
    }
}

data class FakeWinner(val name: String, val game: String, val prize: String, val time: String)

val fakeWinnersList = listOf(
    FakeWinner("Rahul_Sharma_99", "Aviator (18.4x Crash)", "₹18,400", "Just now ⚡"),
    FakeWinner("Vikram_Yadav_UP", "Teen Patti (Trail of Aces)", "₹45,000", "1m ago"),
    FakeWinner("Rohan_Gamer_DL", "Dragon vs Tiger (Dragon 2x)", "₹8,500", "1m ago"),
    FakeWinner("Ankit_Patel_07", "Aviator (9.8x)", "₹9,800", "2m ago"),
    FakeWinner("Deepak_Jaipur_RJ", "Speed Car Racing (Ferrari 40x)", "₹40,000", "2m ago"),
    FakeWinner("Sonu_Bhai_HR", "Roulette (Red 32)", "₹35,000", "3m ago"),
    FakeWinner("Mukesh_Kumar_01", "Big vs Small (BIG 2x)", "₹6,000", "3m ago"),
    FakeWinner("Pooja_Verma_MP", "Aviator (24.5x Mega)", "₹24,500", "4m ago"),
    FakeWinner("Sunil_Rathore_GJ", "Teen Patti (Pure Sequence)", "₹16,800", "4m ago"),
    FakeWinner("Manoj_Khatri_PB", "Dragon vs Tiger (Tie 9x)", "₹27,000", "5m ago"),
    FakeWinner("Aakash_Singh_BR", "Color Parity (Violet 4.5x)", "₹9,000", "5m ago"),
    FakeWinner("Dinesh_Gaming_UK", "Aviator (12.1x)", "₹12,100", "6m ago"),
    FakeWinner("Rajesh_Bishnoi", "Big vs Small (Exact Num 9x)", "₹18,000", "7m ago"),
    FakeWinner("Sanjay_Chauhan_HP", "Teen Patti (Color Win)", "₹9,500", "8m ago"),
    FakeWinner("Rohit_Pawar_MH", "Aviator (31.0x Super)", "₹31,000", "9m ago"),
    FakeWinner("Amit_Mishra_UP", "Dragon vs Tiger (Tiger 2x)", "₹11,000", "10m ago"),
    FakeWinner("Kuldeep_Yadav_HR", "Speed Car Racing (Porsche 10x)", "₹15,000", "11m ago"),
    FakeWinner("Pankaj_Verma_MP", "Roulette (Black 17)", "₹7,400", "12m ago"),
    FakeWinner("Vikas_Gupta_DL", "Aviator (15.6x)", "₹15,600", "14m ago"),
    FakeWinner("Harish_Thakur_RJ", "Big vs Small (SMALL 2x)", "₹5,000", "15m ago"),
    FakeWinner("Ravi_Shankar_BR", "Teen Patti (Sequence)", "₹7,600", "16m ago"),
    FakeWinner("Gaurav_Tiwari_UP", "Aviator (8.4x)", "₹8,400", "18m ago"),
    FakeWinner("Ajay_Bhai_Surat", "Dragon vs Tiger (Dragon 2x)", "₹14,200", "20m ago"),
    FakeWinner("Naveen_Chaudhary", "Speed Car Racing (Lambo 20x)", "₹20,000", "22m ago"),
    FakeWinner("Suraj_Rawat_UK", "Aviator (42.0x Jackpot)", "₹42,000", "24m ago"),
    FakeWinner("Vinod_Kumar_RJ", "Teen Patti (Trail of Kings)", "₹50,000", "26m ago"),
    FakeWinner("Manish_Soni_MP", "Roulette (Zero Green 36x)", "₹36,000", "28m ago"),
    FakeWinner("Karan_Singh_PB", "Cricket Betting (Six 6)", "₹12,000", "30m ago"),
    FakeWinner("Bablu_Pandit_Gkp", "Aviator (19.2x)", "₹19,200", "32m ago"),
    FakeWinner("Guddu_Bhaiya_UP", "Dragon vs Tiger (Tiger 2x)", "₹22,000", "35m ago"),
    FakeWinner("Munna_Mirzapur", "Speed Car Racing (Ferrari 40x)", "₹38,000", "38m ago"),
    FakeWinner("Jethalal_Gada_GJ", "Big vs Small (BIG 2x)", "₹10,000", "40m ago"),
    FakeWinner("Taarak_Mehta_Mum", "Aviator (14.5x)", "₹14,500", "42m ago"),
    FakeWinner("Ashok_Gehlot_Fan", "Teen Patti (High Card)", "₹4,800", "45m ago"),
    FakeWinner("Sachin_Fan_10", "Cricket Betting (Four 4)", "₹8,000", "48m ago"),
    FakeWinner("Chintu_Bhai_IND", "Aviator (11.0x)", "₹11,000", "50m ago")
)

@Composable
fun WinnerRow(name: String, game: String, prize: String, time: String = "Just now") {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "🎉 $name", style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp))
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = DarkSurfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(text = time, color = TextSecondary, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
            Text(text = "Game: $game", style = MaterialTheme.typography.bodySmall.copy(color = GoldLight.copy(alpha = 0.85f), fontSize = 11.sp))
        }
        Text(text = prize, style = MaterialTheme.typography.bodySmall.copy(color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp))
    }
}

@Composable
fun CategoryExploreCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color = ChampagneGold,
    @androidx.annotation.DrawableRes logoResId: Int? = null,
    onExplore: () -> Unit
) {
    val cardShape = RoundedCornerShape(20.dp)
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = cardShape,
        border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LuxuryBrushes.obsidianSpotlightGradient)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (logoResId != null) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(DarkCardSurface)
                        .border(2.dp, LuxuryBrushes.goldBezelHorizontal, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val tileContext = LocalContext.current
                    val cardLogoRequest = remember(logoResId) {
                        ImageRequest.Builder(tileContext)
                            .data(logoResId)
                            .size(220, 220)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = cardLogoRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(DarkCardSurface)
                        .border(1.5.dp, LuxuryBrushes.goldBezelHorizontal, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.22f))
                            .border(1.dp, accentColor.copy(alpha = 0.75f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = GoldCream, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(accentColor, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFontFamily,
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        letterSpacing = 0.4.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(LuxuryBrushes.goldButtonGradient)
                    .clickable(onClick = onExplore)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Explore VIP Suite →",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    letterSpacing = 0.4.sp
                )
            }
        }
    }
}

data class RotatingBannerItem(
    val id: Int,
    val badge: String,
    val badgeColor: Color,
    val title: String,
    val subtitle: String,
    val gradient: List<Color>,
    val icon: ImageVector,
    val actionText: String,
    val targetScreen: AppScreen,
    val customImageUrl: String = "",
    val useDefaultArtwork: Boolean = false
)

@Composable
fun AutoRotating6BannersCarousel(
    adminConfig: AdminConfig,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBanners = remember(
        adminConfig.homeBanners,
        adminConfig.bannerTitle,
        adminConfig.bannerSubtitle,
        adminConfig.bannerBadge,
        adminConfig.bannerTheme,
        adminConfig.bannerCustomImageUrl
    ) {
        val raw = if (adminConfig.homeBanners.size == 6) {
            adminConfig.homeBanners
        } else {
            com.example.model.defaultHomeBanners()
        }
        val filtered = raw.filter { it.isEnabled }.ifEmpty { com.example.model.defaultHomeBanners() }
        filtered.map { cfg ->
            val gradient = when (cfg.theme) {
                "AVIATOR_RED" -> listOf(Color(0xFF4A081C), Color(0xFF850D2E))
                "NEON_CYAN" -> listOf(Color(0xFF072D38), Color(0xFF0B4B59))
                "ROYAL_PURPLE" -> listOf(Color(0xFF290C4A), Color(0xFF4B167A))
                "EMERALD_GREEN" -> listOf(Color(0xFF083324), Color(0xFF0D5239))
                "SUNSET_ORANGE" -> listOf(Color(0xFF4A1D06), Color(0xFF82360A))
                else -> listOf(Color(0xFF2B1E08), Color(0xFF52380C))
            }
            val badgeColor = when (cfg.theme) {
                "AVIATOR_RED" -> Color(0xFFFF4D6D)
                "NEON_CYAN" -> Color(0xFF22D3EE)
                "ROYAL_PURPLE" -> Color(0xFFD946EF)
                "EMERALD_GREEN" -> EmeraldAccent
                "SUNSET_ORANGE" -> Color(0xFFFFAB40)
                else -> GoldPrimary
            }
            val icon = when (cfg.slot) {
                2 -> Icons.Default.ColorLens
                3 -> Icons.Default.Diamond
                4 -> Icons.Default.MonetizationOn
                5 -> Icons.Default.SportsEsports
                6 -> Icons.Default.Casino
                else -> Icons.Default.WorkspacePremium
            }
            val rawTarget = runCatching { AppScreen.valueOf(cfg.targetRoute) }.getOrDefault(AppScreen.AVIATOR)
            val target = if (rawTarget == AppScreen.CRYPTO_MINING_INVEST || rawTarget == AppScreen.CCTV_CAMERA) {
                AppScreen.AVIATOR
            } else {
                rawTarget
            }
            val safeTitle = if (cfg.title.contains("MINING", ignoreCase = true) || cfg.title.contains("ANGPT", ignoreCase = true)) {
                "51CLUB • VIP CASINO & AVIATOR"
            } else {
                cfg.title.ifBlank { "51CLUB" }
            }
            val safeSubtitle = if (cfg.subtitle.contains("Mining", ignoreCase = true) || cfg.subtitle.contains("Hashrate", ignoreCase = true) || cfg.subtitle.contains("60-Day", ignoreCase = true)) {
                "Spribe Aviator • Wingo 30s • Teen Patti • Instant UPI Payout"
            } else {
                cfg.subtitle.ifBlank { "Spribe Aviator • Wingo 30s • Teen Patti • Dragon vs Tiger" }
            }
            val safeBadge = if (cfg.badge.contains("MINING", ignoreCase = true) || cfg.badge.contains("ANGPT", ignoreCase = true) || cfg.badge.contains("ASIC", ignoreCase = true)) {
                "🔥 OFFICIAL 51CLUB VIP • LIVE"
            } else {
                cfg.badge.ifBlank { "🔥 OFFICIAL VIP CASINO" }
            }
            val safeAction = if (cfg.actionText.contains("MINE", ignoreCase = true) || cfg.actionText.contains("PLANS", ignoreCase = true) || cfg.actionText.contains("BUY PLAN", ignoreCase = true)) {
                "PLAY NOW 👑"
            } else {
                cfg.actionText.ifBlank { "PLAY NOW 👑" }
            }
            RotatingBannerItem(
                id = cfg.slot,
                badge = safeBadge,
                badgeColor = badgeColor,
                title = safeTitle,
                subtitle = safeSubtitle,
                gradient = gradient,
                icon = icon,
                actionText = safeAction,
                targetScreen = target,
                customImageUrl = cfg.customImageUrl,
                useDefaultArtwork = (cfg.slot == 1)
            )
        }
    }

    val pageCount = activeBanners.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })

    // Pause auto-rotation while user is dragging/touching so pager never fights finger swipes
    LaunchedEffect(pagerState, pageCount) {
        if (pageCount <= 1) return@LaunchedEffect
        while (true) {
            delay(4200)
            if (!pagerState.isScrollInProgress) {
                val nextPage = (pagerState.currentPage + 1) % pageCount
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            pageSpacing = 10.dp,
            key = { page -> activeBanners[page % activeBanners.size].id },
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val banner = activeBanners[page % activeBanners.size]
            AdaptivePromoBannerCard(
                badge = banner.badge,
                badgeColor = banner.badgeColor,
                title = banner.title,
                subtitle = banner.subtitle,
                actionText = banner.actionText,
                gradient = banner.gradient,
                icon = banner.icon,
                customImageUrl = banner.customImageUrl,
                useDefaultArtwork = banner.useDefaultArtwork,
                pageNumber = page + 1,
                totalPages = pageCount,
                onClick = { onNavigate(banner.targetScreen) },
                cornerRadius = 22.dp,
                minHeight = 148.dp,
                maxHeight = 248.dp,
                testTagName = "home_rotating_banner_$page"
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pageCount) { idx ->
                val isSelected = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(5.dp)
                        .width(if (isSelected) 22.dp else 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) GoldPrimary else DarkBorder)
                )
            }
        }
    }
}

@Composable
private fun AviatorTileLiveBadge(
    repository: GameRepository,
    provider: AviatorProvider,
    modifier: Modifier = Modifier
) {
    val snapshot by remember(repository, provider) {
        repository.providerLiveSnapshots
            .map { it[provider] }
            .distinctUntilChanged()
    }.collectAsState(initial = null)

    val liveMultBadge = if (snapshot != null && snapshot?.first == com.example.model.AviatorState.FLYING) {
        "${String.format(java.util.Locale.US, "%.2f", snapshot?.second ?: 1.0)}x"
    } else {
        null
    }

    if (!liveMultBadge.isNullOrBlank()) {
        Surface(
            color = Color(0xCC0B101B),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(0.6.dp, NeonGreen.copy(alpha = 0.75f)),
            modifier = modifier
        ) {
            Text(
                text = liveMultBadge,
                color = NeonGreen,
                fontWeight = FontWeight.Black,
                fontSize = 8.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

private fun isHomeGameEnabled(game: FeaturedGameItem, config: AdminConfig): Boolean {
    if (game.fiftyGameId != null) return game.fiftyGameId !in config.disabledFiftyGameIds
    return when (game.screen) {
        AppScreen.CRASH_DUEL_X -> config.isCrashDuelXEnabled
        AppScreen.AVIATOR_JETX, AppScreen.AVIATOR, AppScreen.AVIATOR_SPACEMAN,
        AppScreen.AVIATOR_EAGLE, AppScreen.AVIATOR_BALLOON_X, AppScreen.AVIATOR_BET_CRASH -> config.isAviatorEnabled
        AppScreen.CAR_RACING -> config.isCarRacingEnabled
        AppScreen.CHICKEN_ROAD -> config.isChickenRoadEnabled
        AppScreen.BALLOON_GAME -> config.isBalloonEnabled
        AppScreen.HOT_CRICKET -> config.isHotCricketEnabled
        AppScreen.PLINKO_91 -> config.isPlinko91Enabled
        AppScreen.MULTI_HOT_5 -> config.isMultiHot5Enabled
        AppScreen.DAMAN_TOWER -> config.isDamanTowerEnabled
        AppScreen.DAMAN_GOAL -> config.isDamanGoalEnabled
        AppScreen.FORTUNE_CATCH -> config.isFortuneCatchEnabled
        AppScreen.CARX -> config.isCarXEnabled
        AppScreen.ROLLX_SMARTSOFT -> config.isRollxSmartEnabled
        AppScreen.MINE_ISLAND -> config.isMineIslandEnabled
        AppScreen.TRAINX -> config.isTrainXEnabled
        AppScreen.ROLLX_SPIN -> config.isRollxSpinEnabled
        AppScreen.LIMBO_91 -> config.isLimbo91Enabled
        AppScreen.DICE_91 -> config.isDice91Enabled
        AppScreen.MINES_GAME -> config.isMinesEnabled
        AppScreen.FRUITS_SLOT -> config.isFruitsEnabled
        AppScreen.TORNADO_ROULETTE -> config.isTornadoRouletteEnabled
        AppScreen.LIVE_CASINO -> config.isLiveCasinoEnabled
        AppScreen.TEEN_PATTI -> config.isTeenPattiEnabled
        AppScreen.DRAGON_TIGER -> config.isDragonTigerEnabled
        AppScreen.DAMAN_MEGA_FISHING -> config.isDamanFishingEnabled
        AppScreen.DAMAN_HILO -> config.isDamanHiLoEnabled
        AppScreen.DAMAN_JHANDI_MUNDA -> config.isDamanJhandiMundaEnabled
        AppScreen.COLOR_PARITY -> config.isColorParityEnabled
        AppScreen.BIG_SMALL -> config.isBigSmallEnabled
        AppScreen.SPIN -> config.isSpinEnabled
        AppScreen.ROYAL_RUMMY -> config.isRoyalRummyEnabled
        AppScreen.LUDO -> config.isLudoEnabled
        AppScreen.EAGLE_GAME -> config.isEagleEnabled
        AppScreen.CRICKET_BETTING -> config.isCricketBettingEnabled
        AppScreen.FANTASY -> config.isFantasyEnabled
        AppScreen.BICHO -> config.isBichoEnabled
        AppScreen.TRIPLE_CHANCE -> config.isTripleChanceEnabled
        AppScreen.MINI_ROULETTE -> config.isMiniRouletteEnabled
        AppScreen.FISH_PRAWN_CRAB -> config.isFishPrawnCrabEnabled
        AppScreen.POKER_ROULETTE -> config.isPokerRouletteEnabled
        AppScreen.POOL_CHAMPS -> config.isPoolChampsEnabled
        AppScreen.SNAKES_NUMBERS -> config.isSnakesNumbersEnabled
        AppScreen.BINGO_SKILL -> config.isBingoSkillEnabled
        AppScreen.CARROM -> config.isCarromEnabled
        AppScreen.FRUIT_DART -> config.isFruitDartEnabled
        AppScreen.SPEED_CHESS -> config.isSpeedChessEnabled
        AppScreen.FRUIT_CHOP -> config.isFruitChopEnabled
        AppScreen.BLOCK_PUZZLE -> config.isBlockPuzzleEnabled
        AppScreen.SURFER_SHARK -> config.isSurferSharkEnabled
        AppScreen.BLACKJACK_21 -> config.isBlackjackEnabled
        AppScreen.TEXAS_HOLDEM_POKER -> config.isTexasPokerEnabled
        AppScreen.DRAGONGEMS_CLASH -> config.isDragonGemsEnabled
        AppScreen.VORTEX -> config.isVortexEnabled
        AppScreen.K3_LOTTERY -> config.isK3Enabled
        AppScreen.FIVE_D_LOTTERY -> config.is5DEnabled
        AppScreen.TRX_WIN -> config.isTrxWinEnabled
        AppScreen.MOTO_RACING -> config.isMotoRacingEnabled
        AppScreen.DAMAN_KENO -> config.isDamanKenoEnabled
        AppScreen.DAMAN_7UP_DOWN -> config.isDaman7UpDownEnabled
        AppScreen.DAMAN_COIN_FLIP -> config.isDamanCoinFlipEnabled
        AppScreen.WINFIX_EXCHANGE_CRICKET -> config.isWinfixExchangeEnabled
        AppScreen.WINFIX_AAA -> config.isWinfixAaaEnabled
        AppScreen.WINFIX_32_CARDS -> config.isWinfix32CardsEnabled
        AppScreen.WINFIX_TP_2020 -> config.isWinfixTp2020Enabled
        AppScreen.WINFIX_ANDAR_BAHAR -> config.isWinfixAndarBaharEnabled
        AppScreen.WINFIX_LUCKY7 -> config.isWinfixLucky7Enabled
        AppScreen.WINFIX_WORLI_MATKA -> config.isWinfixWorliMatkaEnabled
        AppScreen.WINFIX_BACCARAT -> config.isWinfixBaccaratEnabled
        else -> true
    }
}

