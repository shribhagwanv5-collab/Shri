package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class FiftyGameEngineType(val displayLabel: String) {
    CRASH_MULTIPLIER("Crash Speed"),
    CARD_SHOWDOWN("Card Showdown"),
    FORTUNE_WHEEL("Fortune Wheel"),
    GRID_MINES("Grid Mines"),
    DICE_ARENA("Dice & Sports")
}

data class FiftyGameDef(
    val id: String,
    val number: Int,
    val name: String,
    val tagline: String,
    val category: String,
    val badgeTag: String,
    val engineType: FiftyGameEngineType,
    val accentHex: Long,
    val gradStartHex: Long,
    val gradEndHex: Long,
    @DrawableRes val logoResId: Int,
    val livePlayers: String
)

object FiftyGamesCatalog {

    val FIFTY_NEW_GAMES: List<FiftyGameDef> = listOf(
        // 1..10 Crash & Speed
        FiftyGameDef("g50_01", 1, "Turbo Jet X", "Supersonic jet multiplier • Cashout before Mach burst", "CRASH", "50X JET ✈️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_01, "1,420 Live"),
        FiftyGameDef("g50_02", 2, "Hyper Car Drift", "Midnight neon drift curve • Instant Nitro exit", "CRASH", "DRIFT 🏎️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_02, "1,850 Live"),
        FiftyGameDef("g50_03", 3, "Space Rocket 99", "Orbital booster flight • Auto cashout up to 99x", "CRASH", "99X 🚀", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_03, "2,110 Live"),
        FiftyGameDef("g50_04", 4, "Nitro Moto GP", "Superbike highway surge • Dual nitro boost", "CRASH", "MOTO 🏍️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_04, "1,190 Live"),
        FiftyGameDef("g50_05", 5, "Neon Falcon X", "High-altitude falcon dive • Rapid cashout", "CRASH", "FALCON 🦅", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_05, "960 Live"),
        FiftyGameDef("g50_06", 6, "Comet Blaze", "Blazing meteor multiplier trail • Live curve", "CRASH", "COMET ☄️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_06, "1,080 Live"),
        FiftyGameDef("g50_07", 7, "Cyber Glider", "Futuristic stealth wing glide • Zero lag cashout", "CRASH", "CYBER 🛸", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_07, "890 Live"),
        FiftyGameDef("g50_08", 8, "Sky Hawk Dash", "Supersonic hawk climb • Auto cashout mode", "CRASH", "HAWK ⚡", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_08, "1,240 Live"),
        FiftyGameDef("g50_09", 9, "Supersonic Boom", "Shockwave flight multiplier • Beat the sonic wall", "CRASH", "SONIC 💥", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_09, "1,530 Live"),
        FiftyGameDef("g50_10", 10, "Phoenix Rise", "Rising firebird flames • Golden phoenix 100x", "CRASH", "PHOENIX 🔥", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_10, "1,670 Live"),

        // 11..20 Casino & Card Tables
        FiftyGameDef("g50_11", 11, "Royal Flush VIP", "Draw Ace-to-King cards • Beat the VIP Dealer", "CASINO", "FLUSH ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_11, "1,340 Live"),
        FiftyGameDef("g50_12", 12, "Maharaja Patti", "Indian 3-Card Royal Showdown • Instant 2x–5x", "CASINO", "PATTI 👑", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_12, "2,040 Live"),
        FiftyGameDef("g50_13", 13, "Dragon vs Tiger Pro", "Fast 1-Card Duel • Dragon, Tiger or Tie 8x", "CASINO", "D vs T 🐉", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_13, "2,560 Live"),
        FiftyGameDef("g50_14", 14, "Golden Baccarat", "Player vs Banker fast baccarat • Tie pays 8x", "CASINO", "BACCARAT 💎", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_14, "1,490 Live"),
        FiftyGameDef("g50_15", 15, "Vegas Blackjack", "Closest to 21 instant showdown • 2.5x Blackjack", "CASINO", "21 VIP 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_15, "1,720 Live"),
        FiftyGameDef("g50_16", 16, "Joker Queen 777", "Wild Joker multiplier draw • Triple 777 bonus", "CASINO", "777 👑", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_16, "1,110 Live"),
        FiftyGameDef("g50_17", 17, "Ace High War", "High Card War against House • Instant double", "CASINO", "WAR ⚔️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_17, "920 Live"),
        FiftyGameDef("g50_18", 18, "Imperial Rummy", "3-Card Sequence Clash • Win up to 4x pot", "CASINO", "RUMMY 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_18, "1,880 Live"),
        FiftyGameDef("g50_19", 19, "Spade Emperor", "Pick Black Spade or Red Heart • 2x fast table", "CASINO", "SPADE ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_19, "1,020 Live"),
        FiftyGameDef("g50_20", 20, "Diamond Stud", "Luxury Diamond Card Poker • Instant deal win", "CASINO", "DIAMOND ♦️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_20, "1,290 Live"),

        // 21..30 Wheel & Fortune
        FiftyGameDef("g50_21", 21, "Mega Spin Gold", "8-Sector Golden Fortune Wheel • Up to 10x", "CASINO", "10X SPIN 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_21, "1,950 Live"),
        FiftyGameDef("g50_22", 22, "Rainbow Wheel X", "Pick your neon color sector • Instant 5x payout", "CASINO", "RAINBOW 🌈", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_22, "1,410 Live"),
        FiftyGameDef("g50_23", 23, "Zodiac Fortune", "Celestial Star Wheel • Multiply stake up to 8x", "CASINO", "ZODIAC ✨", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_23, "870 Live"),
        FiftyGameDef("g50_24", 24, "Lucky Chakra 88", "8-Spoke Lucky Chakra • Land on Gold 8x", "CASINO", "88X 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_24, "1,560 Live"),
        FiftyGameDef("g50_25", 25, "Jackpot Roulette", "Fast Neon Roulette sectors • Pick Red, Gold or 10x", "CASINO", "ROULETTE 🎯", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_25, "2,240 Live"),
        FiftyGameDef("g50_26", 26, "Crown Spinner", "Royal Crown Wheel • Spin for 2x, 3x, 5x & 10x", "CASINO", "CROWN 👑", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_26, "1,120 Live"),
        FiftyGameDef("g50_27", 27, "Emerald Wheel", "Obsidian Emerald Wheel • Instant VIP spin", "CASINO", "EMERALD 💚", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_27, "940 Live"),
        FiftyGameDef("g50_28", 28, "Starburst Spin", "Cosmic Star Multiplier Wheel • Quick spin", "CASINO", "STAR ⭐", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_28, "1,080 Live"),
        FiftyGameDef("g50_29", 29, "Royal Vortex", "Spinning Vortex Jackpot • Up to 10x instant win", "CASINO", "VORTEX 🌀", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_29, "1,360 Live"),
        FiftyGameDef("g50_30", 30, "Mystic Compass", "North-South-East-West Fortune Wheel • 5x Gold", "CASINO", "COMPASS 🧭", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_30, "790 Live"),

        // 31..40 Arcade & Grid Mines
        FiftyGameDef("g50_31", 31, "Ruby Mines Pro", "5x5 Ruby Minefield • Uncover gems, cashout anytime", "SKILL", "MINES 💎", FiftyGameEngineType.GRID_MINES, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_31, "2,190 Live"),
        FiftyGameDef("g50_32", 32, "Pirate Vault", "25-Tile Treasure Vault • Avoid Skull Traps", "SKILL", "VAULT 🏴‍☠️", FiftyGameEngineType.GRID_MINES, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_32, "1,320 Live"),
        FiftyGameDef("g50_33", 33, "Crystal Rush", "Tap glowing crystals to stack multipliers up to 25x", "SKILL", "CRYSTAL 🔮", FiftyGameEngineType.GRID_MINES, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_33, "1,470 Live"),
        FiftyGameDef("g50_34", 34, "Gold Tower Climb", "Climb safe gold tiles • Instant cashout multiplier", "SKILL", "TOWER 🏰", FiftyGameEngineType.GRID_MINES, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_34, "1,610 Live"),
        FiftyGameDef("g50_35", 35, "Laser Grid X", "Dodge Neon Lasers on 5x5 Security Grid", "SKILL", "LASER ⚡", FiftyGameEngineType.GRID_MINES, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_35, "990 Live"),
        FiftyGameDef("g50_36", 36, "Pharaoh Tomb", "Ancient Pyramid Chests • Collect Scarab Gold", "SKILL", "TOMB 🏺", FiftyGameEngineType.GRID_MINES, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_36, "1,230 Live"),
        FiftyGameDef("g50_37", 37, "Neon Matrix 5x5", "Cyber Grid Hacker Tiles • Multipliers every tap", "SKILL", "MATRIX 🧩", FiftyGameEngineType.GRID_MINES, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_37, "1,150 Live"),
        FiftyGameDef("g50_38", 38, "Safe Cracker VIP", "Crack safe compartments • Avoid Bank Alarm", "SKILL", "SAFE 🔐", FiftyGameEngineType.GRID_MINES, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_38, "1,400 Live"),
        FiftyGameDef("g50_39", 39, "Jungle Gems", "Hidden Emerald & Sapphire tiles • Cashout anytime", "SKILL", "JUNGLE 🌿", FiftyGameEngineType.GRID_MINES, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_39, "860 Live"),
        FiftyGameDef("g50_40", 40, "Cyber Bomb Sweep", "Classic Minesweeper Pro • Stack up to 25x win", "SKILL", "SWEEP 💣", FiftyGameEngineType.GRID_MINES, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_40, "1,540 Live"),

        // 41..50 Sports, Dice & Arena
        FiftyGameDef("g50_41", 41, "Super Sixer Clash", "Predict Six, Boundary or Over/Under ball outcome", "CRICKET", "SIXER 🏏", FiftyGameEngineType.DICE_ARENA, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_41, "2,480 Live"),
        FiftyGameDef("g50_42", 42, "Penalty King FC", "Aim Left, Center or Right corner • Beat Goalie", "SKILL", "GOAL ⚽", FiftyGameEngineType.DICE_ARENA, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_42, "1,770 Live"),
        FiftyGameDef("g50_43", 43, "Lucky 7 Dice", "Roll 2–6 Down, Exact 7 (5x) or 8–12 Up", "CASINO", "DICE 🎲", FiftyGameEngineType.DICE_ARENA, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_43, "1,910 Live"),
        FiftyGameDef("g50_44", 44, "Sic Bo Dragon", "Triple Dragon Dice Sum • High / Low & Double", "CASINO", "SIC BO 🐉", FiftyGameEngineType.DICE_ARENA, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_44, "1,340 Live"),
        FiftyGameDef("g50_45", 45, "Bullseye Archery", "Pick target ring & release arrow • Up to 6x", "SKILL", "TARGET 🎯", FiftyGameEngineType.DICE_ARENA, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_45, "910 Live"),
        FiftyGameDef("g50_46", 46, "Thunder Ludo Roll", "1v1 Fast Ludo Dice Roll Duel • Higher Roll Wins", "SKILL", "LUDO 🎲", FiftyGameEngineType.DICE_ARENA, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_46, "1,650 Live"),
        FiftyGameDef("g50_47", 47, "Boxing KO Ring", "Pick Corner Red or Blue Fighter • Instant KO Round", "SKILL", "KO 🥊", FiftyGameEngineType.DICE_ARENA, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_47, "1,180 Live"),
        FiftyGameDef("g50_48", 48, "Kabaddi Raid X", "Safe Raid vs Super Tackle • Pick winning side", "CRICKET", "RAID 🤼", FiftyGameEngineType.DICE_ARENA, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_48, "1,490 Live"),
        FiftyGameDef("g50_49", 49, "Champion Trophy", "Pick Championship Winner Cup • Instant Prize", "SKILL", "TROPHY 🏆", FiftyGameEngineType.DICE_ARENA, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_49, "1,310 Live"),
        FiftyGameDef("g50_50", 50, "Cosmic Coin Flip", "Golden Heads vs Cosmic Tails • 2x / 5x Streak", "CASINO", "COIN 🪙", FiftyGameEngineType.DICE_ARENA, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_50, "2,070 Live")
    )

    fun findById(id: String): FiftyGameDef =
        FIFTY_NEW_GAMES.firstOrNull { it.id == id } ?: FIFTY_NEW_GAMES.first()
}
