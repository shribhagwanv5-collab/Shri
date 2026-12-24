package com.example

import com.example.model.AviatorProvider

enum class AppScreen(val title: String) {
    AUTH("Login / Register"),
    HOME("51CLUB"),
    AVIATOR("Spribe Aviator"),
    AVIATOR_JETX("Turbo JetX"),
    AVIATOR_SPACEMAN("Pragmatic Spaceman"),
    AVIATOR_BALLOON_X("SmartSoft Balloon X"),
    AVIATOR_BET_CRASH("1xBet / Bet365 Crash"),
    AVIATOR_EAGLE("Eagle Aviator"),
    COLOR_PARITY("Color Prediction"),
    SPIN("51CLUB Lucky Spin"),
    TEEN_PATTI("Teen Patti 3-Card Poker"),
    DRAGON_TIGER("Dragon vs Tiger Fast Table"),
    CAR_RACING("Car Racing Aviator"),
    CRICKET_BETTING("Live Cricket Match Betting"),
    BIG_SMALL("Big Small Wingo (बड़ा / छोटा)"),
    FANTASY("Fantasy Cricket Pro"),
    LUDO("Ludo Real Money (लूडो)"),
    FRUITS_SLOT("Lucky Fruits Slot (फ्रूट्स स्लॉट)"),
    EAGLE_GAME("Golden Eagle (ईगल गेम)"),
    CHICKEN_ROAD("Chicken Roll (चिकन रोल)"),
    MINES_GAME("Mines Pro (माइंड्स गेम)"),
    BALLOON_GAME("SmartSoft Balloon (बैलून गेम)"),
    FORTUNE_CATCH("Fortune Catch (फॉर्च्यून कैच)"),
    ROLLX_SPIN("Rollx Spin & Win (रोलेक्स स्पिन)"),
    MULTI_HOT_5("Multi Hot 5 (मल्टी हॉट 5)"),
    MINE_ISLAND("Mine Island (माइन आइलैंड)"),
    HOT_CRICKET("Hot Cricket Crash"),
    TRAINX("TrainX Express Crash"),
    TORNADO_ROULETTE("Tornado Roulette 500x"),
    BLACKJACK_21("Blackjack 21 Royal"),
    TEXAS_HOLDEM_POKER("Texas Hold'em Poker"),
    CRASH_DUEL_X("CrashDuelX"),
    CARX("CarX SmartSoft"),
    BICHO("Bicho Animal Lottery"),
    ROLLX_SMARTSOFT("Rollx Wheel Pro"),
    TRIPLE_CHANCE("Triple Chance 3-Wheel"),
    MINI_ROULETTE("Mini Roulette 12"),
    FISH_PRAWN_CRAB("Fish Prawn Crab 2"),
    POKER_ROULETTE("Poker Roulette 12-Card"),
    ROYAL_RUMMY("Royal 13-Card Rummy"),
    POOL_CHAMPS("Pool Champs 8-Ball"),
    SNAKES_NUMBERS("Snakes & Ladders Numbers"),
    BINGO_SKILL("Bingo Skill Blitz"),
    CARROM("Carrom Royal Striker"),
    FRUIT_DART("Fruit Dart Master"),
    SPEED_CHESS("Speed Chess Blitz"),
    FRUIT_CHOP("Fruit Chop Slicer"),
    BLOCK_PUZZLE("Block Puzzle Jewel"),
    SURFER_SHARK("Surfer Shark Ocean"),
    DRAGONGEMS_CLASH("DragonGems Clash"),
    VORTEX("Vortex Elemental Wheel"),
    K3_LOTTERY("K3 Dice Lottery"),
    FIVE_D_LOTTERY("5D Number Lottery"),
    TRX_WIN("TRX WinGo Hash"),
    MOTO_RACING("Moto Racing Lottery"),
    LIMBO_91("Limbo 91 Target Multiplier"),
    PLINKO_91("Plinko 91 Pro"),
    DICE_91("Dice 91 Precision"),
    DAMAN_HILO("Daman Hi-Lo Card"),
    DAMAN_GOAL("Daman Goal Shootout"),
    DAMAN_TOWER("Daman Tower Climb"),
    DAMAN_MEGA_FISHING("Mega Fishing (JILI Ocean)"),
    DAMAN_KENO("Daman Keno 10-Ball"),
    DAMAN_7UP_DOWN("7 Up Down Lucky Dice"),
    DAMAN_JHANDI_MUNDA("Jhandi Munda (Langur Burja)"),
    DAMAN_COIN_FLIP("Daman Coin Flip Streak"),
    WINFIX_EXCHANGE_CRICKET("Winfix Exchange Cricket"),
    WINFIX_AAA("Winfix Amar Akbar Anthony"),
    WINFIX_32_CARDS("Winfix 32 Cards Casino"),
    WINFIX_TP_2020("Winfix Teen Patti 20-20"),
    WINFIX_ANDAR_BAHAR("Winfix Andar Bahar Express"),
    WINFIX_LUCKY7("Winfix Lucky 7 Card"),
    WINFIX_WORLI_MATKA("Winfix Instant Worli Matka"),
    WINFIX_BACCARAT("Winfix Baccarat Pro"),
    FIFTY_GAME_ARENA("51CLUB Arena Game"),
    WALLET_DEPOSIT("Deposit Cash"),
    WALLET_WITHDRAW("Withdraw Funds"),
    WALLET_HISTORY("Passbook History"),
    WALLET_DEPOSIT_HISTORY("Deposit History"),
    WALLET_WITHDRAW_HISTORY("Withdraw History"),
    ALL_GAME_HISTORY("All Game Betting History"),
    USER_STATS("My Account & Stats"),
    CHANGE_AVATAR("Change Avatar"),
    TOP_UP_COUPONS("My Top-Up Coupons"),
    SETTINGS("Settings & Info"),
    LANGUAGE("Language"),
    VIP_LEVEL("VIP Club & Rewards"),
    PROMOTION_AGENCY("Promotion & Agency Center"),
    LIVE_CASINO("Live Casino Suite (लाइव कसीनो)"),
    CRYPTO_MINING_INVEST("Crypto Mining & 16% Invest"),
    E_NACH_MANDATE("e-NACH Auto-Debit Mandate"),
    MOBILE_RECHARGE("Mobile Recharge"),
    CCTV_CAMERA("CCTV Camera Folder"),
    ADMIN_PANEL("Admin Control Panel")
}

fun AviatorProvider.toAppScreen(): AppScreen = when (this) {
    AviatorProvider.SPRIBE -> AppScreen.AVIATOR
    AviatorProvider.TURBO_JETX -> AppScreen.AVIATOR_JETX
    AviatorProvider.PRAGMATIC_SPACEMAN -> AppScreen.AVIATOR_SPACEMAN
    AviatorProvider.SMARTSOFT_BALLOON -> AppScreen.AVIATOR_BALLOON_X
    AviatorProvider.BET_CRASH -> AppScreen.AVIATOR_BET_CRASH
    AviatorProvider.EAGLE_CRASH -> AppScreen.AVIATOR_EAGLE
}

fun AppScreen.toAviatorProviderOrNull(): AviatorProvider? = when (this) {
    AppScreen.AVIATOR -> AviatorProvider.SPRIBE
    AppScreen.AVIATOR_JETX -> AviatorProvider.TURBO_JETX
    AppScreen.AVIATOR_SPACEMAN -> AviatorProvider.PRAGMATIC_SPACEMAN
    AppScreen.AVIATOR_BALLOON_X -> AviatorProvider.SMARTSOFT_BALLOON
    AppScreen.AVIATOR_BET_CRASH -> AviatorProvider.BET_CRASH
    AppScreen.AVIATOR_EAGLE -> AviatorProvider.EAGLE_CRASH
    else -> null
}

