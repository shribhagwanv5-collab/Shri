package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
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
import com.example.R
import coil.compose.AsyncImage
import com.example.util.ImageUtils
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.AppScreen
import com.example.BuildConfig
import com.example.model.AdminConfig
import com.example.model.AviatorProvider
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
    val aviatorProvider: AviatorProvider? = null
)

@Composable
fun HomeScreen(
    user: User?,
    adminConfig: AdminConfig,
    onNavigate: (AppScreen) -> Unit,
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
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val favoriteRoutes by (repository?.favoriteGameRoutes ?: remember { MutableStateFlow(emptySet<String>()) }).collectAsState()
    val hapticsEnabled by (repository?.hapticsEnabled ?: remember { MutableStateFlow(true) }).collectAsState()
    val providerCrashHistories by (repository?.providerCrashHistories ?: remember { MutableStateFlow(emptyMap()) }).collectAsState()
    val providerLiveSnapshots by (repository?.providerLiveSnapshots ?: remember { MutableStateFlow(emptyMap()) }).collectAsState()

    val allFeaturedGames = remember(adminConfig) {
        listOf(
            FeaturedGameItem(AppScreen.AVIATOR, "CRASH", "Spribe Aviator (Official)", "Classic Red Airplane • Instant Cashout • Live Radar", "HOT 🔥", NeonRed, Icons.Default.FlightTakeoff, listOf(Color(0xFF880E4F), Color(0xFFC2185B)), "game_aviator_card", GameLogoType.SPRIBE_AVIATOR, "1,480 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.SPRIBE),
            FeaturedGameItem(AppScreen.AVIATOR_JETX, "CRASH", "Turbo JetX (SmartSoft)", "Supersonic Jet Fighter • Galaxy Boost Multiplier", "JETX ⚡", Color(0xFFFFB300), Icons.Default.FlightTakeoff, listOf(Color(0xFF795548), Color(0xFFFF8F00)), "game_aviator_jetx_card", GameLogoType.TURBO_JETX, "1,120 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.TURBO_JETX),
            FeaturedGameItem(AppScreen.AVIATOR_SPACEMAN, "CRASH", "Pragmatic Spaceman", "Astronaut Spacewalk • Celestial Planets Multiplier", "SPACE 🚀", Color(0xFF7C4DFF), Icons.Default.FlightTakeoff, listOf(Color(0xFF311B92), Color(0xFF651FFF)), "game_aviator_spaceman_card", GameLogoType.PRAGMATIC_SPACEMAN, "960 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.PRAGMATIC_SPACEMAN),
            FeaturedGameItem(AppScreen.AVIATOR_BALLOON_X, "CRASH", "SmartSoft Balloon X", "High-Altitude Hot-Air Balloon • Rapid Multiplier", "FLY 🎈", Color(0xFF00B0FF), Icons.Default.FlightTakeoff, listOf(Color(0xFF01579B), Color(0xFF0091EA)), "game_aviator_balloonx_card", GameLogoType.SMARTSOFT_BALLOON, "840 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.SMARTSOFT_BALLOON),
            FeaturedGameItem(AppScreen.AVIATOR_BET_CRASH, "CRASH", "1xBet / Bet365 Crash", "High-Octane Rocket • Hyper-Speed Cashout Tables", "ROCKET 💎", NeonGreen, Icons.Default.FlightTakeoff, listOf(Color(0xFF004D40), Color(0xFF00C853)), "game_aviator_betcrash_card", GameLogoType.SPRIBE_AVIATOR, "1,290 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.BET_CRASH),
            FeaturedGameItem(AppScreen.AVIATOR_EAGLE, "CRASH", "Eagle Aviator (SkyKing)", "Soaring Golden Eagle • Live Aviator Curve • Instant Cashout", "EAGLE 🦅", Color(0xFFFF9100), Icons.Default.FlightTakeoff, listOf(Color(0xFF4A1803), Color(0xFFFF9100)), "game_aviator_eagle_card", GameLogoType.EAGLE_AVIATOR, "1,195 Players Live", adminConfig.isAviatorEnabled, AviatorProvider.EAGLE_CRASH),
            FeaturedGameItem(AppScreen.COLOR_PARITY, "CASINO", "Color Prediction (Parity)", "Red • Green • Violet • 30-Second Fast Rounds", "2X / 9X", NeonGreen, Icons.Default.ColorLens, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_color_card", GameLogoType.COLOR_PARITY, "620 Players Live", adminConfig.isColorParityEnabled),
            FeaturedGameItem(AppScreen.SPIN, "CASINO", "51CLUB Lucky Spin", "Mega Multiplier Wheel • Up to 10x Instant Jackpot", "10X WIN", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF3E2723), Color(0xFF5D4037)), "game_spin_card", GameLogoType.GANESH_SPIN, "340 Players Live", adminConfig.isSpinEnabled),
            FeaturedGameItem(AppScreen.TEEN_PATTI, "CASINO", "Teen Patti Royal", "Classic 3-Card Indian Poker • Chaal & Blind", "HOT 🔥", NeonRed, Icons.Default.Style, listOf(Color(0xFF311B92), Color(0xFF512DA8)), "game_teen_patti_card", GameLogoType.TEEN_PATTI, "890 Players Live", adminConfig.isTeenPattiEnabled),
            FeaturedGameItem(AppScreen.BLACKJACK_21, "CASINO", "Blackjack 21 Royal", "Single & 3-Seat Multiplayer • Hit, Stand & Double 3:2", "21 ROYAL 🃏", EmeraldAccent, Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00897B)), "game_blackjack_card", GameLogoType.BLACKJACK_21, "1,260 Players Live", adminConfig.isBlackjackEnabled),
            FeaturedGameItem(AppScreen.TEXAS_HOLDEM_POKER, "CASINO", "Texas Hold'em Poker", "Cash Tables & VIP Sit & Go Tournaments • 7-Card Showdown", "VIP POKER ♠️", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF1A237E), Color(0xFF4A148C)), "game_texas_poker_card", GameLogoType.TEXAS_HOLDEM_POKER, "1,540 Players Live", adminConfig.isTexasPokerEnabled),
            FeaturedGameItem(AppScreen.DRAGON_TIGER, "CASINO", "Dragon vs Tiger", "Fast 15-Sec Live Casino Table • 1:1 Payout", "FAST ⚡", GoldPrimary, Icons.Default.Bolt, listOf(Color(0xFF880E4F), Color(0xFFAD1457)), "game_dragon_tiger_card", GameLogoType.DRAGON_TIGER, "710 Players Live", adminConfig.isDragonTigerEnabled),
            FeaturedGameItem(AppScreen.CAR_RACING, "SKILL", "Speed Car Racing", "Supercar Speed Track • Ferrari 40x Jackpot", "40X MAX", NeonGreen, Icons.Default.DirectionsCar, listOf(Color(0xFFBF360C), Color(0xFFE64A19)), "game_car_racing_card", GameLogoType.CAR_RACING, "430 Players Live", adminConfig.isCarRacingEnabled),
            FeaturedGameItem(AppScreen.CRICKET_BETTING, "CRASH", "Live Cricket Match Betting", "IND vs PAK Asia Cup • Ball-by-Ball Live Odds", "LIVE 🔴", RoyalBlue, Icons.Default.SportsCricket, listOf(Color(0xFF004D40), Color(0xFF00897B)), "game_cricket_card", GameLogoType.CRICKET_BETTING, "560 Players Live", adminConfig.isCricketBettingEnabled),
            FeaturedGameItem(AppScreen.FANTASY, "CRASH", "Fantasy Pro & eSports AI", "AI Team Predictor • Live Points • 2nd Inn • BGMI/Valo/FF", "AI + ₹10L", RoyalBlue, Icons.Default.EmojiEvents, listOf(Color(0xFF0D47A1), Color(0xFF1976D2)), "game_fantasy_card", GameLogoType.FANTASY_CRICKET, "2,450 Contestants", adminConfig.isFantasyEnabled),
            FeaturedGameItem(AppScreen.BIG_SMALL, "CASINO", "Big vs Small (Wingo 30s)", "बड़ा (5-9) या छोटा (0-4) • 2.0x Double & 9.0x Number Win", "WINGO 🔥", NeonGreen, Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_big_small_card", GameLogoType.BIG_SMALL_WINGO, "940 Players Live", adminConfig.isBigSmallEnabled),
            FeaturedGameItem(AppScreen.LUDO, "SKILL", "Ludo Real Money (लूडो 1v1)", "Live 1v1 Authentic Matches • Safe Stars • Win ₹36 to ₹920", "POPULAR 🎲", Color(0xFFFF9100), Icons.Default.Casino, listOf(Color(0xFFE65100), Color(0xFFFF9100)), "game_ludo_card", GameLogoType.LUDO, "1,840 Players Live", adminConfig.isLudoEnabled),
            FeaturedGameItem(AppScreen.FRUITS_SLOT, "CASINO", "Lucky Fruits Slot", "Vegas 3-Reel Classic • 100x Triple 7 Jackpot", "100X JACKPOT 🍉", Color(0xFFFF3D00), Icons.Default.Casino, listOf(Color(0xFFB71C1C), Color(0xFFFF3D00)), "game_fruits_slot_card", GameLogoType.FRUITS_SLOT, "620 Players Live", adminConfig.isFruitsEnabled),
            FeaturedGameItem(AppScreen.EAGLE_GAME, "CRASH", "Golden Eagle Soar", "Soaring Eagle Multiplier • Cashout before dive", "50X SOAR 🦅", Color(0xFFFFD700), Icons.Default.Bolt, listOf(Color(0xFF78350F), Color(0xFFD97706)), "game_golden_eagle_card", GameLogoType.EAGLE_GAME, "890 Players Live", adminConfig.isEagleEnabled),
            FeaturedGameItem(AppScreen.CHICKEN_ROAD, "CRASH", "Chicken Road (Chicken Roll)", "Cross 5 Lanes of Traffic • 10x Max Cashout", "10X CROSS 🐔", Color(0xFFFF9100), Icons.Default.DirectionsCar, listOf(Color(0xFFE65100), Color(0xFFFF9100)), "game_chicken_road_card", GameLogoType.CHICKEN_ROAD, "740 Players Live", adminConfig.isChickenRoadEnabled),
            FeaturedGameItem(AppScreen.MINES_GAME, "CRASH", "Mines Pro (5x5 Grid)", "Find Diamonds • Avoid Hidden Bombs • Cashout Anytime", "DIAMOND 💎", Color(0xFF00E5FF), Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00B0FF)), "game_mines_card", GameLogoType.MINES_GAME, "1,120 Players Live", adminConfig.isMinesEnabled),
            FeaturedGameItem(AppScreen.BALLOON_GAME, "CRASH", "SmartSoft Balloon Game", "Pump the Balloon Multiplier • Cashout Before POP!", "PUMP 🎈", Color(0xFFFFEB3B), Icons.Default.Bolt, listOf(Color(0xFFF57F17), Color(0xFFFFD54F)), "game_balloon_card", GameLogoType.BALLOON_GAME, "980 Players Live", adminConfig.isBalloonEnabled),
            FeaturedGameItem(AppScreen.FORTUNE_CATCH, "SKILL", "Fortune Catch Claw", "Arcade Mechanical Claw • Grab Golden Chest 10x", "ARCADE 🦾", Color(0xFFFFD700), Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFFAB47BC)), "game_fortune_catch_card", GameLogoType.FORTUNE_CATCH, "530 Players Live", adminConfig.isFortuneCatchEnabled),
            FeaturedGameItem(AppScreen.ROLLX_SPIN, "CASINO", "Rolex Spin & Win", "Luxury Rolex Wheel • 1.5X • 1.8X • 2.0X • 2.5X • 0.5X • 8X", "8X VIP 👑", Color(0xFFFFD700), Icons.Default.Casino, listOf(Color(0xFF212121), Color(0xFF757575)), "game_rollx_spin_card", GameLogoType.ROLLX_SPIN, "810 Players Live", adminConfig.isRollxSpinEnabled),
            FeaturedGameItem(AppScreen.MULTI_HOT_5, "CASINO", "Multi Hot 5 Slot", "5-Reel Blazing Vegas Slot • Flaming 7s & 150x Paylines", "HOT 🔥", Color(0xFFFF3D00), Icons.Default.Casino, listOf(Color(0xFFBF360C), Color(0xFFFF5722)), "game_multi_hot_5_card", GameLogoType.MULTI_HOT_5, "690 Players Live", adminConfig.isMultiHot5Enabled),
            FeaturedGameItem(AppScreen.MINE_ISLAND, "CRASH", "Mine Island Adventure", "Hop Across Tropical Islands • 20x Golden Volcano", "20X VOLCANO 🏝️", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF00C853)), "game_mine_island_card", GameLogoType.MINE_ISLAND, "770 Players Live", adminConfig.isMineIslandEnabled),
            FeaturedGameItem(AppScreen.LIVE_CASINO, "CASINO", "Live Casino Suite 🔴", "Lightning Roulette • Speed Baccarat • Hindi Andar Bahar • Blackjack", "500X LIVE DEALER", Color(0xFFE91E63), Icons.Default.Casino, listOf(Color(0xFF880E4F), Color(0xFFE91E63)), "game_live_casino_card", GameLogoType.LIVE_CASINO, "3,140 Players Live", adminConfig.isLiveCasinoEnabled),
            FeaturedGameItem(AppScreen.HOT_CRICKET, "CRASH", "Hot Cricket Crash (Pascal)", "Fiery Cricket Ball Multiplier • Auto Cashout & Auto Bet", "100X HOT 🏏", Color(0xFFFF5722), Icons.Default.SportsCricket, listOf(Color(0xFFB71C1C), Color(0xFFFF5722)), "game_hot_cricket_card", GameLogoType.HOT_CRICKET, "1,520 Players Live", adminConfig.isHotCricketEnabled),
            FeaturedGameItem(AppScreen.TRAINX, "CRASH", "TrainX Canyon Crash", "Desert Locomotive Multiplier • Buy Bonus ₹100 Option", "BONUS 🚂", Color(0xFFFF9800), Icons.Default.Bolt, listOf(Color(0xFFE65100), Color(0xFFFFB300)), "game_trainx_card", GameLogoType.TRAINX, "920 Players Live", adminConfig.isTrainXEnabled),
            FeaturedGameItem(AppScreen.TORNADO_ROULETTE, "CASINO", "Tornado Roulette ⚡", "0-36 European Wheel • Lightning 50x-500x Tornado Cards", "500X ⚡", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF1A237E), Color(0xFF00838F)), "game_tornado_roulette_card", GameLogoType.TORNADO_ROULETTE, "1,310 Players Live", adminConfig.isTornadoRouletteEnabled),
            FeaturedGameItem(AppScreen.CARX, "CRASH", "CarX Canyon Nitro", "SmartSoft Supercar Crash • Dual Range Bets up to 25000x", "25000X 🏁", Color(0xFFFF6D00), Icons.Default.DirectionsCar, listOf(Color(0xFFBF360C), Color(0xFFFF9100)), "game_carx_card", GameLogoType.CARX, "1,180 Players Live", adminConfig.isCarXEnabled),
            FeaturedGameItem(AppScreen.BICHO, "CASINO", "Bicho Jungle Lottery", "25 Animals (01-00) • Simple/Double/Triple/Penta & Numbers", "60X 🦁", Color(0xFFFFB300), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF558B2F)), "game_bicho_card", GameLogoType.BICHO, "860 Players Live", adminConfig.isBichoEnabled),
            FeaturedGameItem(AppScreen.ROLLX_SMARTSOFT, "CASINO", "Rollx Wheel Pro (SmartSoft)", "Custom Win Probability Slider • 1.1x to 20.0x Instant Spin", "SLIDER 🟢", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF00C853)), "game_rollx_smart_card", GameLogoType.ROLLX_SMARTSOFT, "710 Players Live", adminConfig.isRollxSmartEnabled),
            FeaturedGameItem(AppScreen.TRIPLE_CHANCE, "CASINO", "Triple Chance (000-999)", "3-Ring Concentric Wheel • Odd/Even • Low/High • 9x Blocks", "9X 🎯", Color(0xFFE040FB), Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_triple_chance_card", GameLogoType.TRIPLE_CHANCE, "640 Players Live", adminConfig.isTripleChanceEnabled),
            FeaturedGameItem(AppScreen.MINI_ROULETTE, "CASINO", "Mini Roulette (12 Pockets)", "Fast 1-12 Casino Felt • Red/Black • Odd/Even • 11.4x Payout", "11.4X 🎡", Color(0xFF4CAF50), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF2E7D32)), "game_mini_roulette_card", GameLogoType.MINI_ROULETTE, "590 Players Live", adminConfig.isMiniRouletteEnabled),
            FeaturedGameItem(AppScreen.FISH_PRAWN_CRAB, "CASINO", "Fish Prawn Crab 2", "6 Classic Symbols & 3 Dice Cup Roll • Up to 3:1 Triple Win", "3:1 DICE 🦀", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFF7B1FA2), Color(0xFFC62828)), "game_fish_prawn_crab_card", GameLogoType.FISH_PRAWN_CRAB, "780 Players Live", adminConfig.isFishPrawnCrabEnabled),
            FeaturedGameItem(AppScreen.POKER_ROULETTE, "CASINO", "Poker Roulette (J-Q-K)", "Concentric Card & Suit Wheel • 10x Exact • Roadmap Stats", "10X ♠️", Color(0xFFAB47BC), Icons.Default.Style, listOf(Color(0xFF004D40), Color(0xFF6A1B9A)), "game_poker_roulette_card", GameLogoType.POKER_ROULETTE, "680 Players Live", adminConfig.isPokerRouletteEnabled),
            FeaturedGameItem(AppScreen.ROYAL_RUMMY, "CASINO", "Royal 13-Card Rummy", "Indian Points Rummy • Pure Sequence, Jokers & 2.8x Pot", "2.8X 🃏", Color(0xFF00E676), Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00C853)), "game_royal_rummy_card", GameLogoType.ROYAL_RUMMY, "2,410 Players Live", adminConfig.isRoyalRummyEnabled),
            FeaturedGameItem(AppScreen.POOL_CHAMPS, "SKILL", "Pool Champs 8-Ball", "Aim & Sink Colored Balls • Real Physics • Up to 6x Payout", "6X 🎱", Color(0xFF00B0FF), Icons.Default.SportsBaseball, listOf(Color(0xFF01579B), Color(0xFF00838F)), "game_pool_champs_card", GameLogoType.POOL_CHAMPS, "1,230 Players Live", adminConfig.isPoolChampsEnabled),
            FeaturedGameItem(AppScreen.SNAKES_NUMBERS, "SKILL", "Snakes & Ladders Numbers", "1-100 Board Race vs AI • Climb Ladders & Win 2.5x", "2.5X 🐍", Color(0xFF76FF03), Icons.Default.Casino, listOf(Color(0xFF1B5E20), Color(0xFF558B2F)), "game_snakes_numbers_card", GameLogoType.SNAKES_NUMBERS, "960 Players Live", adminConfig.isSnakesNumbersEnabled),
            FeaturedGameItem(AppScreen.BINGO_SKILL, "SKILL", "Bingo Skill Blitz", "5x5 Live Caller Card • Daub Numbers & Claim up to 8x", "8X 🔵", Color(0xFFE040FB), Icons.Default.GridOn, listOf(Color(0xFF4A148C), Color(0xFF8E24AA)), "game_bingo_skill_card", GameLogoType.BINGO_SKILL, "880 Players Live", adminConfig.isBingoSkillEnabled),
            FeaturedGameItem(AppScreen.CARROM, "SKILL", "Carrom Royal Striker", "1v1 Wooden Carrom Board • Pocket Coins & Red Queen 2.5x", "2.5X 🎯", Color(0xFFFFB300), Icons.Default.Adjust, listOf(Color(0xFF4E342E), Color(0xFF8D6E63)), "game_carrom_card", GameLogoType.CARROM, "1,410 Players Live", adminConfig.isCarromEnabled),
            FeaturedGameItem(AppScreen.FRUIT_DART, "SKILL", "Fruit Dart Master", "Spinning Fruit Wheel • 5 Darts • Cashout & Dodge Bombs", "ARCADE 🎯", Color(0xFFFF3D00), Icons.Default.TrackChanges, listOf(Color(0xFF1B5E20), Color(0xFFD84315)), "game_fruit_dart_card", GameLogoType.FRUIT_DART, "740 Players Live", adminConfig.isFruitDartEnabled),
            FeaturedGameItem(AppScreen.SPEED_CHESS, "SKILL", "Speed Chess Blitz", "8x8 Live Chess vs AI • Capture Pieces & Checkmate 5x", "5X ♟️", Color(0xFFAEEA00), Icons.Default.EmojiEvents, listOf(Color(0xFF263238), Color(0xFF33691E)), "game_speed_chess_card", GameLogoType.SPEED_CHESS, "1,110 Players Live", adminConfig.isSpeedChessEnabled),
            FeaturedGameItem(AppScreen.FRUIT_CHOP, "SKILL", "Fruit Chop Slicer", "Swipe to Slice Flying Fruits • Combo Multipliers up to 8x", "8X 🍍", Color(0xFFFFC400), Icons.Default.Bolt, listOf(Color(0xFF3E2723), Color(0xFFFF6F00)), "game_fruit_chop_card", GameLogoType.FRUIT_CHOP, "990 Players Live", adminConfig.isFruitChopEnabled),
            FeaturedGameItem(AppScreen.BLOCK_PUZZLE, "SKILL", "Block Puzzle Jewel", "8x8 Jewel Grid • Clear Full Rows & Columns for 12x", "12X 🧱", Color(0xFF00E5FF), Icons.Default.GridView, listOf(Color(0xFF0D47A1), Color(0xFF00838F)), "game_block_puzzle_card", GameLogoType.BLOCK_PUZZLE, "830 Players Live", adminConfig.isBlockPuzzleEnabled),
            FeaturedGameItem(AppScreen.SURFER_SHARK, "SKILL", "Surfer Shark Ocean", "3-Lane Ocean Runner • Collect Gold Pearls & Dodge Mines", "8X 🦈", Color(0xFF18FFFF), Icons.Default.Waves, listOf(Color(0xFF006064), Color(0xFF0277BD)), "game_surfer_shark_card", GameLogoType.SURFER_SHARK, "1,020 Players Live", adminConfig.isSurferSharkEnabled),
            FeaturedGameItem(AppScreen.DRAGONGEMS_CLASH, "CASINO", "DragonGems Clash", "4-Reel Imperial Slots + Win Multiplier Reel & Extra Bet", "15X SLOTS", GoldPrimary, Icons.Default.AutoAwesome, listOf(Color(0xFF6A1B9A), Color(0xFFC62828)), "game_dragongems_card", GameLogoType.DRAGONGEMS_CLASH, "1,650 Players Live", adminConfig.isDragonGemsEnabled),
            FeaturedGameItem(AppScreen.VORTEX, "CRASH", "Vortex Elemental Wheel", "3-Ring Fire, Earth & Water Concentric Wheel • Instant Cashout", "20.5X 🔥", Color(0xFFFF6D00), Icons.Default.Cyclone, listOf(Color(0xFF880E4F), Color(0xFF4A148C)), "game_vortex_card", GameLogoType.VORTEX, "1,380 Players Live", adminConfig.isVortexEnabled),
            FeaturedGameItem(AppScreen.K3_LOTTERY, "CASINO", "K3 Dice Lottery", "3-Dice Sum (3–18) • Big/Small • Odd/Even • Any Triple 28x", "28X K3 🎲", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFFD84315), Color(0xFFFF8F00)), "game_k3_lottery_card", GameLogoType.K3_LOTTERY, "2,120 Players Live", adminConfig.isK3Enabled),
            FeaturedGameItem(AppScreen.FIVE_D_LOTTERY, "CASINO", "5D Number Lottery (1:30)", "1:30 Min Draw • Big/Small, Green/Red/Violet & Number 9x", "5D 1:30 🔥", Color(0xFF00E676), Icons.Default.FormatListNumbered, listOf(Color(0xFF00695C), Color(0xFF00C853)), "game_5d_lottery_card", GameLogoType.FIVE_D_LOTTERY, "1,740 Players Live", adminConfig.is5DEnabled),
            FeaturedGameItem(AppScreen.TRX_WIN, "CASINO", "TRX WinGo Hash", "Tron Blockchain Hash Verifiable Draw • Red/Green/Violet & 0–9", "TRON ⚡", Color(0xFFE040FB), Icons.Default.CurrencyBitcoin, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_trx_win_card", GameLogoType.TRX_WIN, "1,930 Players Live", adminConfig.isTrxWinEnabled),
            FeaturedGameItem(AppScreen.MOTO_RACING, "SKILL", "Moto Racing Lottery", "30s Superbike Finish Order (#1–#10) • Odd/Even & Podium 8x", "MOTO 🏍️", Color(0xFFFF6E40), Icons.Default.TwoWheeler, listOf(Color(0xFFBF360C), Color(0xFFE64A19)), "game_moto_racing_card", GameLogoType.MOTO_RACING, "1,290 Players Live", adminConfig.isMotoRacingEnabled),
            FeaturedGameItem(AppScreen.LIMBO_91, "CRASH", "Limbo 91 (Target 100x)", "91 Club Original • Set Target Multiplier 1.1x–50x • Instant Roll", "100X 🚀", NeonGreen, Icons.Default.Bolt, listOf(Color(0xFF004D40), Color(0xFF00C853)), "game_limbo_91_card", GameLogoType.LIMBO_91, "2,180 Players Live", adminConfig.isLimbo91Enabled),
            FeaturedGameItem(AppScreen.PLINKO_91, "ARCADE", "Plinko 91 Pro", "91 Club Original • 8-Row Glowing Peg Pyramid • Up to 29x Risk", "29X 🔵", Color(0xFF00E5FF), Icons.Default.Casino, listOf(Color(0xFF0D47A1), Color(0xFF00B0FF)), "game_plinko_91_card", GameLogoType.PLINKO_91, "1,940 Players Live", adminConfig.isPlinko91Enabled),
            FeaturedGameItem(AppScreen.DICE_91, "CASINO", "Dice 91 Precision", "91 Club Original • Roll Over / Under Slider • Custom Win Odds", "19.7X 🎲", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF4A148C), Color(0xFF880E4F)), "game_dice_91_card", GameLogoType.DICE_91, "1,670 Players Live", adminConfig.isDice91Enabled),
            FeaturedGameItem(AppScreen.DAMAN_HILO, "DAMAN", "Daman Hi-Lo Card", "Daman Original • Predict Higher / Lower Cards • Cashout Anytime 24x", "24X 🃏", Color(0xFF00E676), Icons.Default.Style, listOf(Color(0xFF064E2B), Color(0xFF00C853)), "game_daman_hilo_card", GameLogoType.DAMAN_HILO, "1,480 Players Live", adminConfig.isDamanHiLoEnabled),
            FeaturedGameItem(AppScreen.DAMAN_GOAL, "DAMAN", "Daman Goal Shootout", "Daman Original • 5-Zone Penalty Kick vs Keeper • Up to 9.5x", "9.5X ⚽", Color(0xFF00B0FF), Icons.Default.SportsSoccer, listOf(Color(0xFF01579B), Color(0xFF0288D1)), "game_daman_goal_card", GameLogoType.DAMAN_GOAL, "1,290 Players Live", adminConfig.isDamanGoalEnabled),
            FeaturedGameItem(AppScreen.DAMAN_TOWER, "DAMAN", "Daman Tower Climb", "Daman Original • 8 Crystal Floors • Easy/Medium/Hard • Up to 50x", "50X 🏰", GoldPrimary, Icons.Default.Apartment, listOf(Color(0xFF311B92), Color(0xFF512DA8)), "game_daman_tower_card", GameLogoType.DAMAN_TOWER, "1,610 Players Live", adminConfig.isDamanTowerEnabled),
            FeaturedGameItem(AppScreen.DAMAN_MEGA_FISHING, "DAMAN", "Mega Fishing (JILI)", "Daman Fishing Arcade • Lock & Fire Harpoon Net • Dragon Boss 50x", "50X 🐠", Color(0xFF18FFFF), Icons.Default.Waves, listOf(Color(0xFF004D40), Color(0xFF00838F)), "game_daman_fishing_card", GameLogoType.DAMAN_MEGA_FISHING, "2,340 Players Live", adminConfig.isDamanFishingEnabled),
            FeaturedGameItem(AppScreen.DAMAN_KENO, "DAMAN", "Daman Keno 10-Ball", "Daman Lottery • Pick 1–8 Numbers (1–40) • 10-Ball Draw up to 50x", "50X 🎱", Color(0xFFE040FB), Icons.Default.GridOn, listOf(Color(0xFF4A148C), Color(0xFF7B1FA2)), "game_daman_keno_card", GameLogoType.DAMAN_KENO, "1,150 Players Live", adminConfig.isDamanKenoEnabled),
            FeaturedGameItem(AppScreen.DAMAN_7UP_DOWN, "DAMAN", "7 Up Down (Lucky 7)", "Daman Casino • 2–6 Down (2x) • Lucky 7 (5x) • 8–12 Up (2x)", "5X 🎲", Color(0xFFFF5252), Icons.Default.Casino, listOf(Color(0xFF880E4F), Color(0xFFC62828)), "game_daman_7updown_card", GameLogoType.DAMAN_7UP_DOWN, "1,820 Players Live", adminConfig.isDaman7UpDownEnabled),
            FeaturedGameItem(AppScreen.DAMAN_JHANDI_MUNDA, "DAMAN", "Jhandi Munda (Langur Burja)", "Daman Traditional • 6 Dice Symbols • 2–6 Matches Pay 2x–6x", "6X 👑", Color(0xFFFF9100), Icons.Default.EmojiEvents, listOf(Color(0xFF4E342E), Color(0xFFE65100)), "game_daman_jhandi_card", GameLogoType.DAMAN_JHANDI_MUNDA, "1,940 Players Live", adminConfig.isDamanJhandiMundaEnabled),
            FeaturedGameItem(AppScreen.DAMAN_COIN_FLIP, "DAMAN", "Daman Coin Flip Streak", "Daman Original • Heads or Tails • 5x Win Streak up to 30x", "30X 🪙", GoldPrimary, Icons.Default.MonetizationOn, listOf(Color(0xFF3E2723), Color(0xFFF57F17)), "game_daman_coinflip_card", GameLogoType.DAMAN_COIN_FLIP, "1,370 Players Live", adminConfig.isDamanCoinFlipEnabled),
            FeaturedGameItem(AppScreen.WINFIX_EXCHANGE_CRICKET, "WINFIX", "Winfix Cricket Exchange", "Winfix.one Exchange • Back / Lay Match & Session Fancy Markets", "BACK/LAY 🏏", Color(0xFF00E5FF), Icons.Default.SportsCricket, listOf(Color(0xFF062A44), Color(0xFF00838F)), "game_winfix_exchange_card", GameLogoType.WINFIX_EXCHANGE_CRICKET, "3,420 Players Live", adminConfig.isWinfixExchangeEnabled),
            FeaturedGameItem(AppScreen.WINFIX_AAA, "WINFIX", "Amar Akbar Anthony", "Winfix.one Live Casino • Amar (A-6) • Akbar (7-10) • Anthony (J-K)", "3.95X 🎬", Color(0xFFE040FB), Icons.Default.Style, listOf(Color(0xFF4A148C), Color(0xFF880E4F)), "game_winfix_aaa_card", GameLogoType.WINFIX_AAA, "2,150 Players Live", adminConfig.isWinfixAaaEnabled),
            FeaturedGameItem(AppScreen.WINFIX_32_CARDS, "WINFIX", "32 Cards Casino", "Winfix.one Classic • Player 8, 9, 10 & 11 Fast Table Odds", "10.5X 🃏", Color(0xFFFFD54F), Icons.Default.Style, listOf(Color(0xFF1B5E20), Color(0xFF004D40)), "game_winfix_32cards_card", GameLogoType.WINFIX_32_CARDS, "1,860 Players Live", adminConfig.isWinfix32CardsEnabled),
            FeaturedGameItem(AppScreen.WINFIX_TP_2020, "WINFIX", "Teen Patti 20-20", "Winfix.one Live • Player A vs Player B + Pair Plus Bonus 6x", "TP 20-20 ♠️", Color(0xFF00E676), Icons.Default.Casino, listOf(Color(0xFF004D40), Color(0xFF00796B)), "game_winfix_tp2020_card", GameLogoType.WINFIX_TP_2020, "2,640 Players Live", adminConfig.isWinfixTp2020Enabled),
            FeaturedGameItem(AppScreen.WINFIX_ANDAR_BAHAR, "WINFIX", "Andar Bahar Express", "Winfix.one Live • Joker Card Reveal • Andar (1.9x) vs Bahar (2.0x)", "LIVE AB 🔴", Color(0xFFFF5252), Icons.Default.Style, listOf(Color(0xFF7F0000), Color(0xFFC62828)), "game_winfix_ab_card", GameLogoType.WINFIX_ANDAR_BAHAR, "2,310 Players Live", adminConfig.isWinfixAndarBaharEnabled),
            FeaturedGameItem(AppScreen.WINFIX_LUCKY7, "WINFIX", "Winfix Lucky 7 Card", "Winfix.one Fast • Low (A-6), Lucky 7 (11x) or High (8-K) + Red/Black", "11X 7️⃣", GoldPrimary, Icons.Default.Casino, listOf(Color(0xFF3E2723), Color(0xFFBF360C)), "game_winfix_lucky7_card", GameLogoType.WINFIX_LUCKY7, "1,970 Players Live", adminConfig.isWinfixLucky7Enabled),
            FeaturedGameItem(AppScreen.WINFIX_WORLI_MATKA, "WINFIX", "Instant Worli Matka", "Winfix.one Matka • Single Digit 0-9 (9.5x) & Odd/Even Markets", "9.5X 🔮", Color(0xFFFF9100), Icons.Default.AutoAwesome, listOf(Color(0xFF311B92), Color(0xFF6A1B9A)), "game_winfix_matka_card", GameLogoType.WINFIX_WORLI_MATKA, "2,080 Players Live", adminConfig.isWinfixWorliMatkaEnabled),
            FeaturedGameItem(AppScreen.WINFIX_BACCARAT, "WINFIX", "Winfix Baccarat Pro", "Winfix.one VIP Table • Player, Banker, Tie (8x) & Pair Side Bets", "8X VIP 👑", Color(0xFF00B0FF), Icons.Default.Casino, listOf(Color(0xFF0D47A1), Color(0xFF006064)), "game_winfix_baccarat_card", GameLogoType.WINFIX_BACCARAT, "1,790 Players Live", adminConfig.isWinfixBaccaratEnabled)
        )
    }

    val filteredGames = remember(allFeaturedGames, searchQuery, selectedCategory, favoriteRoutes) {
        val queryTrimmed = searchQuery.trim()
        allFeaturedGames.filter { game ->
            game.enabled &&
                (selectedCategory == "ALL" ||
                    (selectedCategory == "FAV" && game.screen.name in favoriteRoutes) ||
                    game.category == selectedCategory) &&
                (queryTrimmed.isBlank() ||
                    game.title.contains(queryTrimmed, ignoreCase = true) ||
                    game.subtitle.contains(queryTrimmed, ignoreCase = true) ||
                    game.tag.contains(queryTrimmed, ignoreCase = true))
        }.let { list ->
            if (selectedCategory == "ALL" && queryTrimmed.isBlank() && favoriteRoutes.isNotEmpty()) {
                val (favs, others) = list.partition { it.screen.name in favoriteRoutes }
                favs + others
            } else {
                list
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Maintenance Mode Alert Banner (Admin Controlled)
        if (adminConfig.maintenanceMode) {
            item {
                Surface(
                    color = NeonRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, NeonRed))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Maintenance",
                            tint = NeonRed,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "⚠️ SERVER & GAMES UNDER MAINTENANCE",
                                color = NeonRed,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = adminConfig.maintenanceMessage.ifBlank { "All games are temporarily paused for scheduled maintenance." },
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // System Broadcast ticker if enabled
        if (adminConfig.broadcast.isEnabled) {
            item {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Announcement",
                            tint = GoldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = adminConfig.broadcast.message,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextGold,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // 6-Banner Auto-Rotating Carousel (सभी 6 बैनर एडमिन पैनल से लाइव अपडेट होते हैं)
        item {
            AutoRotating6BannersCarousel(
                adminConfig = adminConfig,
                onNavigate = onNavigate
            )
        }

        // VIP Wallet Vault Card
        item(key = "wallet_card", contentType = "wallet") {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_wallet_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(LuxuryBrushes.velvetWalletGradient)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                color = ChampagneGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(0.8.dp, ChampagneGold.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "✦ GAME ID: ${user?.id ?: "SG-7821"}",
                                    color = GoldCream,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = strings.totalWalletBalance,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.9.sp
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "₹${String.format("%.2f", user?.wallet?.totalBalance ?: 0.0)}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlayfairDisplayFontFamily,
                                    fontWeight = FontWeight.Black,
                                    color = GoldCream,
                                    fontSize = 23.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Deposit & Withdraw Action Buttons
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Button(
                                onClick = { onNavigate(AppScreen.WALLET_DEPOSIT) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("home_deposit_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(strings.deposit, color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }

                            OutlinedButton(
                                onClick = { onNavigate(AppScreen.WALLET_WITHDRAW) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.85f)),
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("home_withdraw_btn")
                            ) {
                                Text(strings.withdraw, color = GoldCream, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.deposit}: ₹${String.format("%.2f", user?.wallet?.depositBalance ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                        )
                        Text(
                            text = "${strings.winnings}: ₹${String.format("%.2f", user?.wallet?.winningsBalance ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = NeonGreen, fontSize = 11.sp)
                        )
                        Text(
                            text = "${strings.bonus}: ₹${String.format("%.2f", user?.wallet?.bonusBalance ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = GoldLight, fontSize = 11.sp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Dedicated All Game Betting History & Statement Shortcut Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.horizontalGradient(listOf(RoyalBlue.copy(alpha = 0.7f), DarkBorder))
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(AppScreen.ALL_GAME_HISTORY) }
                                .testTag("home_all_game_history_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = Color(0xFF42A5F5), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = strings.allGameHistory,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.7f), DarkBorder))
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(AppScreen.WALLET_HISTORY) }
                                .testTag("home_statement_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = strings.pdfCsvStatement,
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Extra First Deposit Bonus Popup & VIP 1-10 Quick Access Row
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
                                .clickable { onOpenFirstDepositPopup() }
                                .testTag("home_first_deposit_bonus_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.firstBonus,
                                    color = WarningOrange,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.5.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = Color(0xFFFB5855).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFFB5855).copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(AppScreen.TOP_UP_COUPONS) }
                                .testTag("home_topup_coupons_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = Color(0xFFFF7A77), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.coupons,
                                    color = Color(0xFFFF9A97),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.5.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = GoldPrimary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(AppScreen.VIP_LEVEL) }
                                .testTag("home_vip_1_10_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "VIP 1–10",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }



        // Quick Advance Action Row: 7-Day Check-In, Safe Vault, Gift Code
        if (repository != null) {
            item {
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
                    // 7-Day Check-In Pill
                    Surface(
                        color = if (canClaimCheckIn) NeonGreen.copy(alpha = 0.14f) else DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canClaimCheckIn) NeonGreen.copy(alpha = 0.7f) else DarkBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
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
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = "7-Day Check-In",
                                    tint = if (canClaimCheckIn) NeonGreen else GoldPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Day $nextCheckInDay/7",
                                    color = if (canClaimCheckIn) NeonGreen else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val dailyRewardAmt = repository.getDailyCheckInRewardForDay(nextCheckInDay).toInt()
                            Surface(
                                color = if (canClaimCheckIn) NeonGreen else DarkCardSurface,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = if (canClaimCheckIn) "CLAIM ₹$dailyRewardAmt" else "STREAK ✅",
                                    color = if (canClaimCheckIn) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    // Safe Vault Pill
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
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
                                Icon(
                                    Icons.Default.LockClock,
                                    contentDescription = "Safe Vault",
                                    tint = Color(0xFFFFB300),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Safe Vault",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${String.format("%.0f", safeBalance)} (0.1%)",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Gift Code Pill
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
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
                                Icon(
                                    Icons.Default.CardGiftcard,
                                    contentDescription = "Gift Code",
                                    tint = WarningOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Gift Code",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (activePromosCount > 0) "$activePromosCount Active 🎁" else "Redeem Now",
                                color = if (activePromosCount > 0) WarningOrange else TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Community Online Users & 24h Payout Bar + Provably Fair Shield
        item {
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(12.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(NeonGreen)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("3,480+ Live", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    if (repository != null) {
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clickable { showProvablyFairDialog = true }
                                .testTag("home_provably_fair_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = "Provably Fair SHA-256", tint = EmeraldAccent, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SHA-256 Fair", color = EmeraldAccent, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                        }
                    }
                    Text("💰 ₹24.8L Won", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }

        // =============================================================================
        // 🏏 REAL-TIME LIVE CRICKET SCORES (ESPN LIVE API)
        // =============================================================================
        item {
            LiveCricketScoreHomeSection(
                onOpenFantasy = { onNavigate(AppScreen.FANTASY) },
                onOpenCricketBetting = { onNavigate(AppScreen.CRICKET_BETTING) }
            )
        }

        // =============================================================================
        // 🔥 LIVE REAL-MONEY GAMES HERO SECTION (लाइव गेम्स - तुरंत खेलें)
        // =============================================================================
        item(key = "live_hero_section", contentType = "live_hero") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(NeonRed)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.liveRoyalLounge,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                color = GoldCream,
                                letterSpacing = 0.4.sp,
                                fontSize = 15.sp
                            ),
                            maxLines = 1
                        )
                    }

                    Surface(
                        color = EmeraldAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(0.75.dp, EmeraldAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "35 LIVE",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                    val liveGamesList = remember(adminConfig) {
                        listOf(
                            LiveGameHeroData("Blackjack 21 Royal", "ब्लैकजैक 21", "3:2 ROYAL 🃏", EmeraldAccent, "1.3k Live", AppScreen.BLACKJACK_21, GameLogoType.BLACKJACK_21, adminConfig.isBlackjackEnabled),
                            LiveGameHeroData("Texas Hold'em Poker", "टेक्सास पोकर", "VIP ♠️", GoldPrimary, "1.5k Live", AppScreen.TEXAS_HOLDEM_POKER, GameLogoType.TEXAS_HOLDEM_POKER, adminConfig.isTexasPokerEnabled),
                            LiveGameHeroData("Spribe Aviator", "स्प्राइब एविएटर", "HOT 🔥", NeonRed, "1.4k Live", AppScreen.AVIATOR, GameLogoType.SPRIBE_AVIATOR, adminConfig.isAviatorEnabled, AviatorProvider.SPRIBE),
                        LiveGameHeroData("Turbo JetX", "टर्बो जेटएक्स", "JETX ⚡", Color(0xFFFFB300), "1.1k Live", AppScreen.AVIATOR_JETX, GameLogoType.TURBO_JETX, adminConfig.isAviatorEnabled, AviatorProvider.TURBO_JETX),
                        LiveGameHeroData("Pragmatic Spaceman", "स्पेसमैन", "SPACE 🚀", Color(0xFF7C4DFF), "960 Live", AppScreen.AVIATOR_SPACEMAN, GameLogoType.PRAGMATIC_SPACEMAN, adminConfig.isAviatorEnabled, AviatorProvider.PRAGMATIC_SPACEMAN),
                        LiveGameHeroData("Balloon X Crash", "बैलून एक्स", "FLY 🎈", Color(0xFF00B0FF), "840 Live", AppScreen.AVIATOR_BALLOON_X, GameLogoType.SMARTSOFT_BALLOON, adminConfig.isAviatorEnabled, AviatorProvider.SMARTSOFT_BALLOON),
                        LiveGameHeroData("1xBet Crash", "1एक्सबेट क्रैश", "ROCKET 💎", NeonGreen, "1.3k Live", AppScreen.AVIATOR_BET_CRASH, GameLogoType.SPRIBE_AVIATOR, adminConfig.isAviatorEnabled, AviatorProvider.BET_CRASH),
                        LiveGameHeroData("Eagle Aviator", "ईगल एविएटर", "EAGLE 🦅", Color(0xFFFF9100), "1.2k Live", AppScreen.AVIATOR_EAGLE, GameLogoType.EAGLE_AVIATOR, adminConfig.isAviatorEnabled, AviatorProvider.EAGLE_CRASH),
                        LiveGameHeroData("Royal 13-Card Rummy", "रॉयल रम्मी", "2.8X 🃏", Color(0xFF00E676), "2.4k Live", AppScreen.ROYAL_RUMMY, GameLogoType.ROYAL_RUMMY, adminConfig.isRoyalRummyEnabled),
                        LiveGameHeroData("Pool Champs 8-Ball", "पूल चैम्प्स", "6X 🎱", Color(0xFF00B0FF), "1.2k Live", AppScreen.POOL_CHAMPS, GameLogoType.POOL_CHAMPS, adminConfig.isPoolChampsEnabled),
                        LiveGameHeroData("Snakes & Ladders", "सांप सीढ़ी", "2.5X 🐍", Color(0xFF76FF03), "960 Live", AppScreen.SNAKES_NUMBERS, GameLogoType.SNAKES_NUMBERS, adminConfig.isSnakesNumbersEnabled),
                        LiveGameHeroData("Bingo Skill Blitz", "बिंगो स्किल", "8X 🔵", Color(0xFFE040FB), "880 Live", AppScreen.BINGO_SKILL, GameLogoType.BINGO_SKILL, adminConfig.isBingoSkillEnabled),
                        LiveGameHeroData("Carrom Striker", "कैरम रॉयल", "2.5X 🎯", Color(0xFFFFB300), "1.4k Live", AppScreen.CARROM, GameLogoType.CARROM, adminConfig.isCarromEnabled),
                        LiveGameHeroData("Fruit Dart Master", "फ्रूट डार्ट", "5 DARTS 🎯", Color(0xFFFF3D00), "740 Live", AppScreen.FRUIT_DART, GameLogoType.FRUIT_DART, adminConfig.isFruitDartEnabled),
                        LiveGameHeroData("Speed Chess Blitz", "स्पीड चेस", "5X ♟️", Color(0xFFAEEA00), "1.1k Live", AppScreen.SPEED_CHESS, GameLogoType.SPEED_CHESS, adminConfig.isSpeedChessEnabled),
                        LiveGameHeroData("Fruit Chop Slicer", "फ्रूट चॉप", "8X 🍍", Color(0xFFFFC400), "990 Live", AppScreen.FRUIT_CHOP, GameLogoType.FRUIT_CHOP, adminConfig.isFruitChopEnabled),
                        LiveGameHeroData("Block Puzzle Jewel", "ब्लॉक पज़ल", "12X 🧱", Color(0xFF00E5FF), "830 Live", AppScreen.BLOCK_PUZZLE, GameLogoType.BLOCK_PUZZLE, adminConfig.isBlockPuzzleEnabled),
                        LiveGameHeroData("Surfer Shark Ocean", "सर्फर शार्क", "8X 🦈", Color(0xFF18FFFF), "1.0k Live", AppScreen.SURFER_SHARK, GameLogoType.SURFER_SHARK, adminConfig.isSurferSharkEnabled),
                        LiveGameHeroData("Live Casino Suite", "लाइव कसीनो", "DEALER 🔴", Color(0xFFE91E63), "3.1k Live", AppScreen.LIVE_CASINO, GameLogoType.LIVE_CASINO, adminConfig.isLiveCasinoEnabled),
                        LiveGameHeroData("Hot Cricket", "हॉट क्रिकेट", "100X 🏏", Color(0xFFFF5722), "1.5k Live", AppScreen.HOT_CRICKET, GameLogoType.HOT_CRICKET, adminConfig.isHotCricketEnabled),
                        LiveGameHeroData("TrainX Crash", "ट्रेनएक्स", "BONUS 🚂", Color(0xFFFF9800), "920 Live", AppScreen.TRAINX, GameLogoType.TRAINX, adminConfig.isTrainXEnabled),
                        LiveGameHeroData("Tornado Roulette", "टोर्नाडो रूलेट", "500X ⚡", GoldPrimary, "1.3k Live", AppScreen.TORNADO_ROULETTE, GameLogoType.TORNADO_ROULETTE, adminConfig.isTornadoRouletteEnabled),
                        LiveGameHeroData("CarX Nitro", "कारएक्स", "25000X 🏁", Color(0xFFFF6D00), "1.1k Live", AppScreen.CARX, GameLogoType.CARX, adminConfig.isCarXEnabled),
                        LiveGameHeroData("Bicho Lottery", "बिचो लॉटरी", "60X 🦁", Color(0xFFFFB300), "860 Live", AppScreen.BICHO, GameLogoType.BICHO, adminConfig.isBichoEnabled),
                        LiveGameHeroData("Rollx Wheel Pro", "रोलेक्स प्रो", "20X 🟢", Color(0xFF00E676), "710 Live", AppScreen.ROLLX_SMARTSOFT, GameLogoType.ROLLX_SMARTSOFT, adminConfig.isRollxSmartEnabled),
                        LiveGameHeroData("Triple Chance", "ट्रिपल चांस", "9X 🎯", Color(0xFFE040FB), "640 Live", AppScreen.TRIPLE_CHANCE, GameLogoType.TRIPLE_CHANCE, adminConfig.isTripleChanceEnabled),
                        LiveGameHeroData("Mini Roulette", "मिनी रूलेट", "11.4X 🎡", Color(0xFF4CAF50), "590 Live", AppScreen.MINI_ROULETTE, GameLogoType.MINI_ROULETTE, adminConfig.isMiniRouletteEnabled),
                        LiveGameHeroData("Fish Prawn Crab 2", "फिश प्रॉन क्रैब", "3:1 🦀", Color(0xFFFF5252), "780 Live", AppScreen.FISH_PRAWN_CRAB, GameLogoType.FISH_PRAWN_CRAB, adminConfig.isFishPrawnCrabEnabled),
                        LiveGameHeroData("Poker Roulette", "पोकर रूलेट", "10X ♠️", Color(0xFFAB47BC), "680 Live", AppScreen.POKER_ROULETTE, GameLogoType.POKER_ROULETTE, adminConfig.isPokerRouletteEnabled),
                        LiveGameHeroData("SmartSoft Balloon", "बैलून गेम", "PUMP 🎈", Color(0xFFFFEB3B), "980 Live", AppScreen.BALLOON_GAME, GameLogoType.BALLOON_GAME, adminConfig.isBalloonEnabled),
                        LiveGameHeroData("Chicken Road", "मुर्गा सड़क पार", "10X 🐔", Color(0xFFFF9100), "740 Live", AppScreen.CHICKEN_ROAD, GameLogoType.CHICKEN_ROAD, adminConfig.isChickenRoadEnabled),
                        LiveGameHeroData("Mines Pro", "माइन्स 5x5", "DIAMOND 💎", Color(0xFF00E5FF), "1.1k Live", AppScreen.MINES_GAME, GameLogoType.MINES_GAME, adminConfig.isMinesEnabled),
                        LiveGameHeroData("Lucky Fruits Slot", "फ्रूट्स स्लॉट", "100X 🍉", Color(0xFFFF3D00), "620 Live", AppScreen.FRUITS_SLOT, GameLogoType.FRUITS_SLOT, adminConfig.isFruitsEnabled),
                        LiveGameHeroData("Golden Eagle Soar", "गोल्डन ईगल", "50X 🦅", Color(0xFFFFD700), "890 Live", AppScreen.EAGLE_GAME, GameLogoType.EAGLE_GAME, adminConfig.isEagleEnabled),
                        LiveGameHeroData("Fortune Catch", "फॉर्च्यून कैच", "ARCADE 🦾", Color(0xFFFFD700), "530 Live", AppScreen.FORTUNE_CATCH, GameLogoType.FORTUNE_CATCH, adminConfig.isFortuneCatchEnabled),
                        LiveGameHeroData("Rollx Spin & Win", "रोलेक्स स्पिन", "ROLEX 👑", Color(0xFFFFD700), "670 Live", AppScreen.ROLLX_SPIN, GameLogoType.ROLLX_SPIN, adminConfig.isRollxSpinEnabled),
                        LiveGameHeroData("Multi Hot 5 Slot", "मल्टी हॉट 5", "150X 🔥", Color(0xFFFF3D00), "780 Live", AppScreen.MULTI_HOT_5, GameLogoType.MULTI_HOT_5, adminConfig.isMultiHot5Enabled),
                        LiveGameHeroData("Mine Island", "माइन आइलैंड", "100X 🏝️", Color(0xFF00E676), "810 Live", AppScreen.MINE_ISLAND, GameLogoType.MINE_ISLAND, adminConfig.isMineIslandEnabled),
                        LiveGameHeroData("Limbo 91", "लिम्बो 91", "100X 🚀", NeonGreen, "2.2k Live", AppScreen.LIMBO_91, GameLogoType.LIMBO_91, adminConfig.isLimbo91Enabled),
                        LiveGameHeroData("Plinko 91 Pro", "प्लिंको 91", "29X 🔵", Color(0xFF00E5FF), "1.9k Live", AppScreen.PLINKO_91, GameLogoType.PLINKO_91, adminConfig.isPlinko91Enabled),
                        LiveGameHeroData("Dice 91", "डाइस 91", "19.7X 🎲", GoldPrimary, "1.7k Live", AppScreen.DICE_91, GameLogoType.DICE_91, adminConfig.isDice91Enabled),
                        LiveGameHeroData("Daman Hi-Lo", "दमन हाई-लो", "24X 🃏", Color(0xFF00E676), "1.5k Live", AppScreen.DAMAN_HILO, GameLogoType.DAMAN_HILO, adminConfig.isDamanHiLoEnabled, icon = Icons.Default.Style),
                        LiveGameHeroData("Daman Goal", "दमन गोल", "9.5X ⚽", Color(0xFF00B0FF), "1.3k Live", AppScreen.DAMAN_GOAL, GameLogoType.DAMAN_GOAL, adminConfig.isDamanGoalEnabled, icon = Icons.Default.SportsSoccer),
                        LiveGameHeroData("Daman Tower", "दमन टावर", "50X 🏰", GoldPrimary, "1.6k Live", AppScreen.DAMAN_TOWER, GameLogoType.DAMAN_TOWER, adminConfig.isDamanTowerEnabled, icon = Icons.Default.Apartment),
                        LiveGameHeroData("Mega Fishing", "मेगा फिशिंग", "50X 🐠", Color(0xFF18FFFF), "2.3k Live", AppScreen.DAMAN_MEGA_FISHING, GameLogoType.DAMAN_MEGA_FISHING, adminConfig.isDamanFishingEnabled, icon = Icons.Default.Waves),
                        LiveGameHeroData("Daman Keno", "दमन केनो", "50X 🎱", Color(0xFFE040FB), "1.1k Live", AppScreen.DAMAN_KENO, GameLogoType.DAMAN_KENO, adminConfig.isDamanKenoEnabled, icon = Icons.Default.GridOn),
                        LiveGameHeroData("7 Up Down", "7 अप डाउन", "5X 🎲", Color(0xFFFF5252), "1.8k Live", AppScreen.DAMAN_7UP_DOWN, GameLogoType.DAMAN_7UP_DOWN, adminConfig.isDaman7UpDownEnabled, icon = Icons.Default.Casino),
                        LiveGameHeroData("Jhandi Munda", "झंडी मुंडा", "6X 👑", Color(0xFFFF9100), "1.9k Live", AppScreen.DAMAN_JHANDI_MUNDA, GameLogoType.DAMAN_JHANDI_MUNDA, adminConfig.isDamanJhandiMundaEnabled, icon = Icons.Default.EmojiEvents),
                        LiveGameHeroData("Coin Flip", "कॉइन फ्लिप", "30X 🪙", GoldPrimary, "1.4k Live", AppScreen.DAMAN_COIN_FLIP, GameLogoType.DAMAN_COIN_FLIP, adminConfig.isDamanCoinFlipEnabled, icon = Icons.Default.MonetizationOn),
                        LiveGameHeroData("Cricket Exchange", "विनफिक्स एक्सचेंज", "BACK/LAY 🏏", Color(0xFF00E5FF), "3.4k Live", AppScreen.WINFIX_EXCHANGE_CRICKET, GameLogoType.WINFIX_EXCHANGE_CRICKET, adminConfig.isWinfixExchangeEnabled, icon = Icons.Default.SportsCricket),
                        LiveGameHeroData("Amar Akbar Anthony", "अमर अकबर एंथनी", "3.95X 🎬", Color(0xFFE040FB), "2.1k Live", AppScreen.WINFIX_AAA, GameLogoType.WINFIX_AAA, adminConfig.isWinfixAaaEnabled, icon = Icons.Default.Style),
                        LiveGameHeroData("32 Cards", "32 कार्ड्स", "10.5X 🃏", Color(0xFFFFD54F), "1.9k Live", AppScreen.WINFIX_32_CARDS, GameLogoType.WINFIX_32_CARDS, adminConfig.isWinfix32CardsEnabled, icon = Icons.Default.Style),
                        LiveGameHeroData("Teen Patti 20-20", "तीन पत्ती 20-20", "6X ♠️", Color(0xFF00E676), "2.6k Live", AppScreen.WINFIX_TP_2020, GameLogoType.WINFIX_TP_2020, adminConfig.isWinfixTp2020Enabled, icon = Icons.Default.Casino),
                        LiveGameHeroData("Andar Bahar Exp", "अंदर बाहर", "1.9X 🔴", Color(0xFFFF5252), "2.3k Live", AppScreen.WINFIX_ANDAR_BAHAR, GameLogoType.WINFIX_ANDAR_BAHAR, adminConfig.isWinfixAndarBaharEnabled, icon = Icons.Default.Style),
                        LiveGameHeroData("Lucky 7 Card", "लकी 7", "11X 7️⃣", GoldPrimary, "2.0k Live", AppScreen.WINFIX_LUCKY7, GameLogoType.WINFIX_LUCKY7, adminConfig.isWinfixLucky7Enabled, icon = Icons.Default.Casino),
                        LiveGameHeroData("Worli Matka", "वरली मटका", "9.5X 🔮", Color(0xFFFF9100), "2.1k Live", AppScreen.WINFIX_WORLI_MATKA, GameLogoType.WINFIX_WORLI_MATKA, adminConfig.isWinfixWorliMatkaEnabled, icon = Icons.Default.AutoAwesome),
                        LiveGameHeroData("Baccarat Pro", "बकाराट प्रो", "8X 👑", Color(0xFF00B0FF), "1.8k Live", AppScreen.WINFIX_BACCARAT, GameLogoType.WINFIX_BACCARAT, adminConfig.isWinfixBaccaratEnabled, icon = Icons.Default.Casino)
                    ).filter { it.enabled }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        liveGamesList,
                        key = { "${it.screen.name}_${it.aviatorProvider?.id ?: "default"}" },
                        contentType = { "live_hero_card" }
                    ) { game ->
                        Surface(
                            color = DarkSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, LuxuryBrushes.goldCardBorderSubtle),
                            modifier = Modifier
                                .width(138.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    game.aviatorProvider?.let { repository?.setAviatorProvider(it) }
                                    onNavigate(game.screen)
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(LuxuryBrushes.obsidianSpotlightGradient)
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val livePair = game.aviatorProvider?.let { providerLiveSnapshots[it] }
                                    val latestMult = game.aviatorProvider?.let {
                                        providerCrashHistories[it]?.firstOrNull()?.multiplier
                                    }
                                    val displayTag = when {
                                        livePair != null && livePair.first == com.example.model.AviatorState.FLYING ->
                                            "${String.format(java.util.Locale.US, "%.2f", livePair.second)}x"
                                        latestMult != null ->
                                            "${String.format(java.util.Locale.US, "%.2f", latestMult)}x"
                                        else -> game.tag
                                    }
                                    Surface(
                                        color = game.tagColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = displayTag,
                                            color = game.tagColor,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(NeonRed)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("LIVE", color = NeonRed, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                    }
                                }

                                Spacer(modifier = Modifier.height(7.dp))

                                if (game.logoType != null) {
                                    GameLogoBadge(
                                        type = game.logoType,
                                        size = 54.dp
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(game.tagColor.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = game.icon,
                                            contentDescription = game.name,
                                            tint = game.tagColor,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(7.dp))

                                Text(
                                    text = game.name,
                                    color = GoldCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = game.hindiName,
                                    color = GoldLight.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(7.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(LuxuryBrushes.goldButtonGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(strings.playNow, color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 0.4.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search & Category Filter Bar for 41+ Games
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                    shape = RoundedCornerShape(14.dp),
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

                val categories = remember(favoriteRoutes.size, strings) {
                    listOf(
                        "ALL" to strings.allGames,
                        "WINFIX" to "⚡ Winfix.one",
                        "DAMAN" to "🔥 Daman All",
                        "FAV" to "${strings.favorites} (${favoriteRoutes.size})",
                        "CRASH" to strings.crashAndFast,
                        "CASINO" to strings.casinoAndCards,
                        "SKILL" to strings.arcadeAndSkill
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories, key = { it.first }, contentType = { "filter_chip" }) { (key, label) ->
                        val selected = selectedCategory == key
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = key },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = DarkBackground,
                                containerColor = DarkSurface,
                                labelColor = TextPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ChampagneGold.copy(alpha = 0.25f),
                                selectedBorderColor = GoldCream
                            ),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("home_filter_chip_${key.lowercase()}")
                        )
                    }
                }
            }
        }

        // Section Title: Popular Games
        item(key = "featured_section_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .background(LuxuryBrushes.goldButtonGradient, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.featuredRoyalGames,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        color = GoldCream,
                        letterSpacing = 0.5.sp,
                        fontSize = 15.5.sp
                    )
                )
            }
        }

        // Category Spotlight cards (shown in default unfiltered view)
        if (searchQuery.isBlank() && selectedCategory == "ALL") {
            if (adminConfig.isTeenPattiEnabled) {
                item(key = "spotlight_poker", contentType = "spotlight_card") {
                    CategoryExploreCard(
                        title = "Royal Poker & Card Lounge",
                        description = "Play Teen Patti Royal and classic VIP card tables crafted with silky obsidian luxury.",
                        icon = Icons.Default.Style,
                        accentColor = Color(0xFFE53935),
                        logoResId = R.drawable.img_luxury_poker_lounge_1796646848683,
                        onExplore = { onNavigate(AppScreen.TEEN_PATTI) }
                    )
                }
            }

            if (adminConfig.isLiveCasinoEnabled) {
                item(key = "spotlight_live_casino", contentType = "spotlight_card") {
                    CategoryExploreCard(
                        title = "4K Live Casino • Salon Privé",
                        description = "4K Multi-Angle Dealers, Invitation-Only Private Tables, Monte Carlo 3D/VR Lounge & Emerald Haptics.",
                        icon = Icons.Default.Casino,
                        accentColor = EmeraldAccent,
                        logoResId = R.drawable.img_luxury_salon_prive_1796646848083,
                        onExplore = { onNavigate(AppScreen.LIVE_CASINO) }
                    )
                }
            }

            // 1. Casino Games Features (All 6 Showcase Cards)
            item(key = "casino_games_features_6_grid", contentType = "casino_features_grid") {
                CasinoGamesFeatures6CardGrid(
                    adminConfig = adminConfig,
                    onNavigate = onNavigate
                )
            }
        }

        if (filteredGames.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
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
                            text = if (selectedCategory == "FAV") "Tap the ★ icon on any game card to pin it to your Favorites list." else "Try another keyword or reset category filters.",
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
                filteredGames,
                key = { "${it.screen.name}_${it.aviatorProvider?.id ?: "default"}" },
                contentType = { "game_feature_card" }
            ) { game ->
                val isFav = game.screen.name in favoriteRoutes
                val provHistory = game.aviatorProvider?.let { providerCrashHistories[it] }.orEmpty()
                val provSnapshot = game.aviatorProvider?.let { providerLiveSnapshots[it] }
                val dynamicSubtitle = if (provHistory.isNotEmpty()) {
                    val recentPills = provHistory.take(3).joinToString(" • ") {
                        "${String.format(java.util.Locale.US, "%.2f", it.multiplier)}x"
                    }
                    "Results: $recentPills"
                } else {
                    game.subtitle
                }
                val dynamicTag = when {
                    provSnapshot != null && provSnapshot.first == com.example.model.AviatorState.FLYING ->
                        "LIVE ${String.format(java.util.Locale.US, "%.2f", provSnapshot.second)}x"
                    provHistory.isNotEmpty() ->
                        "${String.format(java.util.Locale.US, "%.2f", provHistory.first().multiplier)}x"
                    else -> game.tag
                }
                GameFeatureCard(
                    title = game.title,
                    subtitle = dynamicSubtitle,
                    tag = dynamicTag,
                    tagColor = game.tagColor,
                    icon = game.icon,
                    gradient = game.gradient,
                    onClick = {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        game.aviatorProvider?.let { repository?.setAviatorProvider(it) }
                        onNavigate(game.screen)
                    },
                    testTag = game.testTag,
                    logoType = game.logoType,
                    livePlayers = game.livePlayers,
                    isFavorite = if (repository != null) isFav else null,
                    onToggleFavorite = if (repository != null) {
                        {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val nowFav = !isFav
                            repository.toggleFavoriteGame(game.screen.name)
                            Toast.makeText(
                                context,
                                if (nowFav) "⭐ ${game.title} pinned to Favorites!" else "Removed from Favorites",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else null,
                    favoriteTestTag = "fav_${game.screen.name.lowercase()}_${game.aviatorProvider?.id ?: "default"}"
                )
            }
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
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(gradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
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
                    Image(
                        painter = painterResource(id = logoResId),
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
