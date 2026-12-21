package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class FiftyGameEngineType(val displayLabel: String) {
    CRASH_MULTIPLIER("Crash Speed"),
    CARD_SHOWDOWN("Card Showdown"),
    FORTUNE_WHEEL("Fortune Wheel"),
    GRID_MINES("Grid Mines"),
    DICE_ARENA("Dice & Sports"),
    SLOT_REELS("3-Reel Slots")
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
    @DrawableRes val luxuryBackdropResId: Int,
    val crestGlyph: String,
    val livePlayers: String
)

object FiftyGamesCatalog {

    private val LUXURY_BACKDROPS_CASINO: IntArray = intArrayOf(
        R.drawable.img_lux_casino_royal_1797148937534,
        R.drawable.img_lux_cards_art_1797886096495,
        R.drawable.img_luxury_poker_lounge_1796646848683,
        R.drawable.img_royal_rummy_logo,
        R.drawable.img_poker_roulette_logo,
        R.drawable.img_daman_hilo_logo_1796614556520,
        R.drawable.img_casino_speed_baccarat_1794538687783,
        R.drawable.img_casino_blackjack_1794538688786,
        R.drawable.img_casino_andar_bahar_1794538688244,
        R.drawable.img_luxury_salon_prive_1796646848083,
        R.drawable.img_lux_dragongems_art_1797886097808,
        R.drawable.img_club51_luxury_seal_1796646848497
    )

    private val LUXURY_BACKDROPS_CRASH: IntArray = intArrayOf(
        R.drawable.img_turbo_jetx_logo,
        R.drawable.img_carx_logo,
        R.drawable.img_lux_moto_art_1797886097060,
        R.drawable.img_lux_crash_jet_1797148936428,
        R.drawable.img_eagle_aviator_logo_1796395365405,
        R.drawable.img_spaceman_logo,
        R.drawable.img_trainx_logo,
        R.drawable.img_car_racing_aviator_1797055157170,
        R.drawable.img_limbo_91_logo_1796400496085,
        R.drawable.img_lux_vortex_art_1797886094808,
        R.drawable.img_club51_luxury_seal_1796646848497
    )

    private val LUXURY_BACKDROPS_WHEEL: IntArray = intArrayOf(
        R.drawable.img_lux_fortune_wheel_1797148938386,
        R.drawable.img_lux_vortex_art_1797886094808,
        R.drawable.img_tornado_roulette_logo,
        R.drawable.img_mini_roulette_logo,
        R.drawable.img_luxury_salon_prive_1796646848083,
        R.drawable.img_casino_lightning_roulette_1794538688146,
        R.drawable.img_casino_namaste_roulette_1794538689285
    )

    private val LUXURY_BACKDROPS_VAULT: IntArray = intArrayOf(
        R.drawable.img_lux_mines_vault_1797148938415,
        R.drawable.img_lux_dragongems_art_1797886097808,
        R.drawable.img_daman_tower_logo_1796614555674,
        R.drawable.img_plinko_91_logo_1796400496926,
        R.drawable.img_angpt_luxury_logo_1795573842792,
        R.drawable.img_daman_fishing_logo_1796614556881,
        R.drawable.img_lux_lottery_art_1797886096839,
        R.drawable.img_club51_luxury_seal_1796646848497
    )

    private val LUXURY_BACKDROPS_ARENA: IntArray = intArrayOf(
        R.drawable.img_lux_sports_dice_1797148939822,
        R.drawable.img_lux_lottery_art_1797886096839,
        R.drawable.img_dice_91_logo_1796400496843,
        R.drawable.img_daman_jhandi_munda_logo_1796614556503,
        R.drawable.img_hot_cricket_logo,
        R.drawable.img_daman_goal_logo_1796614557381,
        R.drawable.img_casino_sic_bo_1794538689312
    )

    private val VECTOR_EMBLEM_POOL: IntArray = intArrayOf(
        R.drawable.img_g50_01, R.drawable.img_g50_02, R.drawable.img_g50_03, R.drawable.img_g50_04, R.drawable.img_g50_05,
        R.drawable.img_g50_06, R.drawable.img_g50_07, R.drawable.img_g50_08, R.drawable.img_g50_09, R.drawable.img_g50_10,
        R.drawable.img_g50_11, R.drawable.img_g50_12, R.drawable.img_g50_13, R.drawable.img_g50_14, R.drawable.img_g50_15,
        R.drawable.img_g50_16, R.drawable.img_g50_17, R.drawable.img_g50_18, R.drawable.img_g50_19, R.drawable.img_g50_20,
        R.drawable.img_g50_21, R.drawable.img_g50_22, R.drawable.img_g50_23, R.drawable.img_g50_24, R.drawable.img_g50_25,
        R.drawable.img_g50_26, R.drawable.img_g50_27, R.drawable.img_g50_28, R.drawable.img_g50_29, R.drawable.img_g50_30,
        R.drawable.img_g50_31, R.drawable.img_g50_32, R.drawable.img_g50_33, R.drawable.img_g50_34, R.drawable.img_g50_35,
        R.drawable.img_g50_36, R.drawable.img_g50_37, R.drawable.img_g50_38, R.drawable.img_g50_39, R.drawable.img_g50_40,
        R.drawable.img_g50_41, R.drawable.img_g50_42, R.drawable.img_g50_43, R.drawable.img_g50_44, R.drawable.img_g50_45,
        R.drawable.img_g50_46, R.drawable.img_g50_47, R.drawable.img_g50_48, R.drawable.img_g50_49, R.drawable.img_g50_50
    )

    private val LUXURY_PALETTES: List<Triple<Long, Long, Long>> = listOf(
        Triple(0xFFFFD54F, 0xFF151008, 0xFF3A280E), // 24K Sovereign Gold
        Triple(0xFF00E5FF, 0xFF091624, 0xFF15344A), // Sapphire Crown
        Triple(0xFF00E676, 0xFF071E16, 0xFF104935), // Emerald Velvet
        Triple(0xFFFF6E9C, 0xFF210B1E, 0xFF4B163C), // Ruby Royale
        Triple(0xFFFFB300, 0xFF1F1205, 0xFF4A2C0A), // Champagne Amber
        Triple(0xFFE0B0FF, 0xFF180D29, 0xFF391D5C), // Imperial Amethyst
        Triple(0xFFF5E6C8, 0xFF11131C, 0xFF282D42), // Platinum Obsidian
        Triple(0xFFFF8A65, 0xFF220C06, 0xFF531D10)  // Rose Gold
    )

    private val CORE_FIFTY_LUXURY: List<FiftyGameDef> = listOf(
        // 1..10 Luxury Crash & Speed
        FiftyGameDef("g50_01", 1, "Turbo Jet X VIP", "Supersonic gold jet multiplier • Cashout before Mach burst", "CRASH", "50X JET ✈️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD54F, 0xFF0D1B2A, 0xFF2B200B, R.drawable.img_g50_01, R.drawable.img_turbo_jetx_logo, "✈", "1,420 Live"),
        FiftyGameDef("g50_02", 2, "Monaco Hyper Drift", "Midnight gold supercar drift • Instant Nitro exit", "CRASH", "DRIFT 🏎️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFB300, 0xFF1A0B2E, 0xFF3D2209, R.drawable.img_g50_02, R.drawable.img_carx_logo, "🏎", "1,850 Live"),
        FiftyGameDef("g50_03", 3, "Dubai Gold Rocket", "Orbital gold booster flight • Auto cashout up to 99x", "CRASH", "99X 🚀", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD200, 0xFF0F2027, 0xFF2D2208, R.drawable.img_g50_03, R.drawable.img_lux_crash_jet_1797148936428, "🚀", "2,110 Live"),
        FiftyGameDef("g50_04", 4, "Bellagio Nitro GP", "Luxury superbike highway surge • Dual nitro boost", "CRASH", "MOTO 🏍️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFF8A65, 0xFF140B0B, 0xFF3A1C12, R.drawable.img_g50_04, R.drawable.img_lux_moto_art_1797886097060, "🏍", "1,190 Live"),
        FiftyGameDef("g50_05", 5, "Imperial Falcon X", "Royal golden falcon climb • Rapid VIP cashout", "CRASH", "FALCON 🦅", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_05, R.drawable.img_eagle_aviator_logo_1796395365405, "🦅", "960 Live"),
        FiftyGameDef("g50_06", 6, "Sovereign Comet 99", "Blazing gold meteor curve • Live VIP multiplier", "CRASH", "COMET ☄️", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_06, R.drawable.img_spaceman_logo, "☄", "1,080 Live"),
        FiftyGameDef("g50_07", 7, "Obsidian Cyber Wing", "Stealth carbon wing glide • Zero lag cashout", "CRASH", "CYBER 🛸", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_07, R.drawable.img_limbo_91_logo_1796400496085, "🛸", "890 Live"),
        FiftyGameDef("g50_08", 8, "Royal Hawk Dash", "Supersonic hawk ascent • Auto cashout VIP", "CRASH", "HAWK ⚡", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_08, R.drawable.img_trainx_logo, "⚡", "1,240 Live"),
        FiftyGameDef("g50_09", 9, "Mirage Sonic Boom", "Shockwave flight multiplier • Beat the sonic wall", "CRASH", "SONIC 💥", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_09, R.drawable.img_turbo_jetx_logo, "💥", "1,530 Live"),
        FiftyGameDef("g50_10", 10, "Golden Phoenix 100X", "Rising royal firebird flames • Golden phoenix 100x", "CRASH", "PHOENIX 🔥", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFFFD54F, 0xFF1C1005, 0xFF472B08, R.drawable.img_g50_10, R.drawable.img_club51_luxury_seal_1796646848497, "🔥", "1,670 Live"),

        // 11..20 Luxury Casino & Card Tables
        FiftyGameDef("g50_11", 11, "Royal Flush Privé", "Draw Ace-to-King gold cards • Beat VIP Dealer", "CASINO", "FLUSH ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD54F, 0xFF0D1B2A, 0xFF261D0A, R.drawable.img_g50_11, R.drawable.img_luxury_poker_lounge_1796646848683, "♠", "1,340 Live"),
        FiftyGameDef("g50_12", 12, "Maharaja Patti VIP", "Royal Indian 3-Card Showdown • Instant 2x–5x", "CASINO", "PATTI 👑", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFF6E9C, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_12, R.drawable.img_lux_casino_royal_1797148937534, "♛", "2,040 Live"),
        FiftyGameDef("g50_13", 13, "Emperor Dragon Tiger", "Fast 1-Card Luxury Duel • Dragon, Tiger or Tie 8x", "CASINO", "D vs T 🐉", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD200, 0xFF0F2027, 0xFF2B2009, R.drawable.img_g50_13, R.drawable.img_lux_dragongems_art_1797886097808, "🐉", "2,560 Live"),
        FiftyGameDef("g50_14", 14, "Macau Gold Baccarat", "Player vs Banker Salon Privé • Tie pays 8x", "CASINO", "BACCARAT 💎", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD54F, 0xFF140B0B, 0xFF3A2412, R.drawable.img_g50_14, R.drawable.img_casino_speed_baccarat_1794538687783, "♦", "1,490 Live"),
        FiftyGameDef("g50_15", 15, "Bellagio Blackjack 21", "Closest to 21 instant showdown • 2.5x Blackjack", "CASINO", "21 VIP 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_15, R.drawable.img_casino_blackjack_1794538688786, "♣", "1,720 Live"),
        FiftyGameDef("g50_16", 16, "Crown Joker 777", "Wild Joker gold draw • Triple 777 VIP bonus", "CASINO", "777 👑", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_16, R.drawable.img_lux_cards_art_1797886096495, "7", "1,110 Live"),
        FiftyGameDef("g50_17", 17, "Venetian Ace War", "High Card War against House • Instant double", "CASINO", "WAR ⚔️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_17, R.drawable.img_royal_rummy_logo, "⚔", "920 Live"),
        FiftyGameDef("g50_18", 18, "Palais Imperial Rummy", "Luxury 3-Card Sequence Clash • Win up to 4x pot", "CASINO", "RUMMY 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_18, R.drawable.img_casino_andar_bahar_1794538688244, "♥", "1,880 Live"),
        FiftyGameDef("g50_19", 19, "Spade Monarch Club", "Pick Black Spade or Red Heart • 2x VIP table", "CASINO", "SPADE ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_19, R.drawable.img_luxury_poker_lounge_1796646848683, "♠", "1,020 Live"),
        FiftyGameDef("g50_20", 20, "Diamond Stud Salon", "Luxury Diamond Card Poker • Instant deal win", "CASINO", "DIAMOND ♦️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF00E5FF, 0xFF051923, 0xFF003554, R.drawable.img_g50_20, R.drawable.img_luxury_salon_prive_1796646848083, "♦", "1,290 Live"),

        // 21..30 Luxury Wheel & Roulette
        FiftyGameDef("g50_21", 21, "Monte Carlo Spin 10X", "8-Sector 24K Golden Fortune Wheel • Up to 10x", "CASINO", "10X SPIN 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFFD54F, 0xFF191206, 0xFF3D2B0D, R.drawable.img_g50_21, R.drawable.img_lux_fortune_wheel_1797148938386, "🎡", "1,950 Live"),
        FiftyGameDef("g50_22", 22, "Prism Fortune Wheel", "Pick your royal velvet sector • Instant 5x payout", "CASINO", "PRISM 💎", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_22, R.drawable.img_tornado_roulette_logo, "✦", "1,410 Live"),
        FiftyGameDef("g50_23", 23, "Celestial Zodiac Spin", "Celestial Gold Star Wheel • Multiply stake up to 8x", "CASINO", "ZODIAC ✨", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_23, R.drawable.img_mini_roulette_logo, "✧", "870 Live"),
        FiftyGameDef("g50_24", 24, "Maharani Chakra 88", "8-Spoke Royal Chakra • Land on Sovereign Gold 8x", "CASINO", "88X 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_24, R.drawable.img_casino_namaste_roulette_1794538689285, "☸", "1,560 Live"),
        FiftyGameDef("g50_25", 25, "Riviera Jackpot Wheel", "Gold Roulette sectors • Pick Red, Gold or 10x", "CASINO", "ROULETTE 🎯", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_25, R.drawable.img_casino_lightning_roulette_1794538688146, "🎯", "2,240 Live"),
        FiftyGameDef("g50_26", 26, "Sovereign Crown Spin", "Royal Crown Wheel • Spin for 2x, 3x, 5x & 10x", "CASINO", "CROWN 👑", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_26, R.drawable.img_luxury_salon_prive_1796646848083, "👑", "1,120 Live"),
        FiftyGameDef("g50_27", 27, "Emerald VIP Roulette", "Obsidian Emerald Wheel • Instant Salon Privé spin", "CASINO", "EMERALD 💚", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00E676, 0xFF0C1E14, 0xFF1E4A32, R.drawable.img_g50_27, R.drawable.img_mini_roulette_logo, "❖", "940 Live"),
        FiftyGameDef("g50_28", 28, "Starlight Gold Wheel", "Cosmic Gold Star Multiplier Wheel • Quick spin", "CASINO", "STAR ⭐", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_28, R.drawable.img_lux_fortune_wheel_1797148938386, "★", "1,080 Live"),
        FiftyGameDef("g50_29", 29, "Imperial Vortex 500X", "Spinning Vortex Jackpot • Up to 10x instant win", "CASINO", "VORTEX 🌀", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_29, R.drawable.img_lux_vortex_art_1797886094808, "🌀", "1,360 Live"),
        FiftyGameDef("g50_30", 30, "Grand Compass Casino", "Four-Winds Gold Fortune Wheel • 5x Sovereign Gold", "CASINO", "COMPASS 🧭", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_30, R.drawable.img_casino_lightning_roulette_1794538688146, "🧭", "790 Live"),

        // 31..40 Luxury Bullion Vaults & Mines
        FiftyGameDef("g50_31", 31, "Swiss Ruby Mines", "5x5 Ruby Vault Minefield • Cashout gems anytime", "CASINO", "MINES 💎", FiftyGameEngineType.GRID_MINES, 0xFFFFD54F, 0xFF15120A, 0xFF3A2B11, R.drawable.img_g50_31, R.drawable.img_lux_mines_vault_1797148938415, "💎", "2,190 Live"),
        FiftyGameDef("g50_32", 32, "Sovereign Pirate Vault", "25-Tile Gold Treasure Vault • Dodge Skull Traps", "SKILL", "VAULT 🏴‍☠️", FiftyGameEngineType.GRID_MINES, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_32, R.drawable.img_daman_tower_logo_1796614555674, "🗝", "1,320 Live"),
        FiftyGameDef("g50_33", 33, "Cartier Crystal Rush", "Tap cut diamonds to stack multipliers up to 25x", "CASINO", "CRYSTAL 🔮", FiftyGameEngineType.GRID_MINES, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_33, R.drawable.img_lux_dragongems_art_1797886097808, "💠", "1,470 Live"),
        FiftyGameDef("g50_34", 34, "Bullion Tower Climb", "Climb safe 24K gold tiles • Instant cashout", "SKILL", "TOWER 🏰", FiftyGameEngineType.GRID_MINES, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_34, R.drawable.img_daman_tower_logo_1796614555674, "🏰", "1,610 Live"),
        FiftyGameDef("g50_35", 35, "Vault Laser Grid", "Dodge Security Lasers inside the Gold Vault", "SKILL", "LASER ⚡", FiftyGameEngineType.GRID_MINES, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_35, R.drawable.img_angpt_luxury_logo_1795573842792, "⚡", "990 Live"),
        FiftyGameDef("g50_36", 36, "Pharaoh Gold Tomb", "Ancient Pyramid Chests • Collect Scarab Bullion", "CASINO", "TOMB 🏺", FiftyGameEngineType.GRID_MINES, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_36, R.drawable.img_lux_mines_vault_1797148938415, "🏺", "1,230 Live"),
        FiftyGameDef("g50_37", 37, "Obsidian Matrix 5x5", "Luxury Onyx Grid Tiles • Multipliers every tap", "SKILL", "MATRIX 🧩", FiftyGameEngineType.GRID_MINES, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_37, R.drawable.img_daman_fishing_logo_1796614556881, "❖", "1,150 Live"),
        FiftyGameDef("g50_38", 38, "Geneva Safe Cracker", "Crack Swiss Bank compartments • Avoid Alarm", "CASINO", "SAFE 🔐", FiftyGameEngineType.GRID_MINES, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_38, R.drawable.img_club51_luxury_seal_1796646848497, "🔐", "1,400 Live"),
        FiftyGameDef("g50_39", 39, "Emerald Isle Gems", "Hidden Emerald & Sapphire tiles • Cashout anytime", "CASINO", "EMERALD 🌿", FiftyGameEngineType.GRID_MINES, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_39, R.drawable.img_lux_dragongems_art_1797886097808, "💚", "860 Live"),
        FiftyGameDef("g50_40", 40, "Diamond Sweep Pro", "Classic Minesweeper VIP • Stack up to 25x win", "SKILL", "SWEEP 💣", FiftyGameEngineType.GRID_MINES, 0xFF00A6FB, 0xFF051923, 0xFF003554, R.drawable.img_g50_40, R.drawable.img_plinko_91_logo_1796400496926, "💣", "1,540 Live"),

        // 41..50 Luxury Sports, Trophy & Dice
        FiftyGameDef("g50_41", 41, "IPL Royal Sixer", "Predict Six, Boundary or Over/Under ball outcome", "CRICKET", "SIXER 🏏", FiftyGameEngineType.DICE_ARENA, 0xFF00E5FF, 0xFF0D1B2A, 0xFF1B3A4B, R.drawable.img_g50_41, R.drawable.img_hot_cricket_logo, "🏏", "2,480 Live"),
        FiftyGameDef("g50_42", 42, "Wembley Penalty VIP", "Aim Left, Center or Right corner • Beat Goalie", "SKILL", "GOAL ⚽", FiftyGameEngineType.DICE_ARENA, 0xFFFF2A85, 0xFF1A0B2E, 0xFF3B185F, R.drawable.img_g50_42, R.drawable.img_daman_goal_logo_1796614557381, "⚽", "1,770 Live"),
        FiftyGameDef("g50_43", 43, "Monte Carlo Lucky 7", "Roll 2–6 Down, Exact 7 (5x) or 8–12 Up", "CASINO", "DICE 🎲", FiftyGameEngineType.DICE_ARENA, 0xFFFFD200, 0xFF0F2027, 0xFF203A43, R.drawable.img_g50_43, R.drawable.img_dice_91_logo_1796400496843, "🎲", "1,910 Live"),
        FiftyGameDef("g50_44", 44, "Macau Sic Bo Dragon", "Triple Dragon Gold Dice Sum • High / Low & Double", "CASINO", "SIC BO 🐉", FiftyGameEngineType.DICE_ARENA, 0xFFFF4B2B, 0xFF140B0B, 0xFF3A1212, R.drawable.img_g50_44, R.drawable.img_casino_sic_bo_1794538689312, "🐉", "1,340 Live"),
        FiftyGameDef("g50_45", 45, "Crown Bullseye Club", "Pick target ring & release arrow • Up to 6x", "SKILL", "TARGET 🎯", FiftyGameEngineType.DICE_ARENA, 0xFF00E676, 0xFF071E17, 0xFF114B3A, R.drawable.img_g50_45, R.drawable.img_lux_sports_dice_1797148939822, "🎯", "910 Live"),
        FiftyGameDef("g50_46", 46, "Nawab Ludo Dice VIP", "1v1 Fast Royal Dice Roll Duel • Higher Roll Wins", "SKILL", "LUDO 🎲", FiftyGameEngineType.DICE_ARENA, 0xFF4CC9F0, 0xFF0A1128, 0xFF1E3888, R.drawable.img_g50_46, R.drawable.img_daman_jhandi_munda_logo_1796614556503, "🎲", "1,650 Live"),
        FiftyGameDef("g50_47", 47, "MGM Knockout Ring", "Pick Corner Red or Blue Fighter • Instant KO Round", "SKILL", "KO 🥊", FiftyGameEngineType.DICE_ARENA, 0xFFFF9E00, 0xFF1F1135, 0xFF431259, R.drawable.img_g50_47, R.drawable.img_lux_sports_dice_1797148939822, "🥊", "1,180 Live"),
        FiftyGameDef("g50_48", 48, "Pro Kabaddi Gold", "Safe Raid vs Super Tackle • Pick winning side", "CRICKET", "RAID 🤼", FiftyGameEngineType.DICE_ARENA, 0xFFF0EBD8, 0xFF0D1321, 0xFF1D2D44, R.drawable.img_g50_48, R.drawable.img_hot_cricket_logo, "🏆", "1,490 Live"),
        FiftyGameDef("g50_49", 49, "Grand Champion Cup", "Pick Championship Gold Trophy • Instant Prize", "SKILL", "TROPHY 🏆", FiftyGameEngineType.DICE_ARENA, 0xFFFFD166, 0xFF220901, 0xFF621708, R.drawable.img_g50_49, R.drawable.img_lux_sports_dice_1797148939822, "🏆", "1,310 Live"),
        FiftyGameDef("g50_50", 50, "24K Sovereign Coin", "Golden Heads vs Obsidian Tails • 2x / 5x Streak", "CASINO", "COIN 🪙", FiftyGameEngineType.DICE_ARENA, 0xFFFFD54F, 0xFF191205, 0xFF3E2D0B, R.drawable.img_g50_50, R.drawable.img_club51_luxury_seal_1796646848497, "🪙", "2,070 Live")
    )

    private data class FormatTemplate(
        val formatName: String,
        val tagline: String,
        val category: String,
        val badgeTag: String,
        val engineType: FiftyGameEngineType,
        val glyph: String,
        val vectorOffset: Int
    )

    private fun buildLuxuryExpansionGames(): List<FiftyGameDef> {
        val houses = listOf(
            "Caesars", "Mayfair", "St. Moritz", "Capri", "Ritz",
            "Versailles", "Taj Royale", "Luxor", "Mandalay", "Wynn",
            "Marina Bay", "Baden", "Atlantis", "Aria", "Cosmopolitan",
            "Bora Gold", "Venice", "Claridge", "Kensington", "Platinum"
        )
        val formats = listOf(
            FormatTemplate("Baccarat Salon", "VIP Player vs Banker table • Tie pays 8x • 24K Privé", "CASINO", "BACCARAT 👑", FiftyGameEngineType.CARD_SHOWDOWN, "♛", 13),
            FormatTemplate("Blackjack Privé", "High-stakes 21 card showdown • Blackjack 2.5x", "CASINO", "21 VIP ♠️", FiftyGameEngineType.CARD_SHOWDOWN, "♠", 14),
            FormatTemplate("Roulette Royale", "European velvet & gold wheel • Up to 10x sector", "CASINO", "ROULETTE 🎡", FiftyGameEngineType.FORTUNE_WHEEL, "🎡", 24),
            FormatTemplate("Teen Patti Club", "Royal 3-Card Indian Poker • Instant Salon payout", "CASINO", "PATTI 🃏", FiftyGameEngineType.CARD_SHOWDOWN, "♦", 11),
            FormatTemplate("Andar Bahar Gold", "Live Joker reveal showdown • Andar / Bahar VIP", "CASINO", "A/B VIP ♥", FiftyGameEngineType.CARD_SHOWDOWN, "♥", 17),
            FormatTemplate("Hold'em Poker", "Luxury VIP 3-card Poker Duel • High Hand Bonus", "CASINO", "POKER ♣️", FiftyGameEngineType.CARD_SHOWDOWN, "♣", 18),
            FormatTemplate("Bullion Mines", "25-tile Swiss diamond & gold vault • Cashout anytime", "CASINO", "MINES 💎", FiftyGameEngineType.GRID_MINES, "💎", 30),
            FormatTemplate("Aviator Jet", "Luxury supersonic gold flight • Instant 100x exit", "CRASH", "100X JET ✈️", FiftyGameEngineType.CRASH_MULTIPLIER, "✈", 0),
            FormatTemplate("Fortune Wheel", "8-Sector diamond crown wheel • Multiply up to 10x", "CASINO", "10X SPIN ⭐", FiftyGameEngineType.FORTUNE_WHEEL, "★", 20),
            FormatTemplate("Sic Bo Dice", "Triple obsidian-gold dice roll • Exact 7 & High/Low", "CASINO", "DICE 🎲", FiftyGameEngineType.DICE_ARENA, "🎲", 42)
        )

        val result = ArrayList<FiftyGameDef>(200)
        var num = 51
        for (hIdx in houses.indices) {
            val house = houses[hIdx]
            for (fIdx in formats.indices) {
                val fmt = formats[fIdx]
                val index0 = num - 51
                val id = "g250_${num.toString().padStart(3, '0')}"
                val palette = LUXURY_PALETTES[(hIdx * 3 + fIdx) % LUXURY_PALETTES.size]
                val logoRes = VECTOR_EMBLEM_POOL[(fmt.vectorOffset + hIdx + fIdx) % VECTOR_EMBLEM_POOL.size]
                val backdropPool = when (fmt.engineType) {
                    FiftyGameEngineType.CARD_SHOWDOWN -> LUXURY_BACKDROPS_CASINO
                    FiftyGameEngineType.CRASH_MULTIPLIER -> LUXURY_BACKDROPS_CRASH
                    FiftyGameEngineType.FORTUNE_WHEEL -> LUXURY_BACKDROPS_WHEEL
                    FiftyGameEngineType.GRID_MINES -> LUXURY_BACKDROPS_VAULT
                    FiftyGameEngineType.DICE_ARENA -> LUXURY_BACKDROPS_ARENA
                    FiftyGameEngineType.SLOT_REELS -> LUXURY_BACKDROPS_CASINO
                }
                val backdropRes = backdropPool[(hIdx * 3 + fIdx * 5) % backdropPool.size]
                val liveCount = 680 + ((index0 * 97 + 140) % 2450)
                val formattedLive = if (liveCount >= 1000) {
                    "${liveCount / 1000},${(liveCount % 1000).toString().padStart(3, '0')} Live"
                } else {
                    "$liveCount Live"
                }
                result.add(
                    FiftyGameDef(
                        id = id,
                        number = num,
                        name = "$house ${fmt.formatName}",
                        tagline = "$house Luxury Casino • ${fmt.tagline}",
                        category = fmt.category,
                        badgeTag = fmt.badgeTag,
                        engineType = fmt.engineType,
                        accentHex = palette.first,
                        gradStartHex = palette.second,
                        gradEndHex = palette.third,
                        logoResId = logoRes,
                        luxuryBackdropResId = backdropRes,
                        crestGlyph = fmt.glyph,
                        livePlayers = formattedLive
                    )
                )
                num++
            }
        }
        return result
    }

    val CLASSIC_TABLE_GAMES: List<FiftyGameDef> = listOf(
        // Dice & Table Games
        FiftyGameDef("g_nl_01", 251, "Dice", "Classic Over / Under & Lucky 7 Dice Roll • Up to 5x", "DICE_TABLE", "DICE 🎲", FiftyGameEngineType.DICE_ARENA, 0xFF10B981, 0xFF062E1F, 0xFF14532D, R.drawable.img_nl_dice, R.drawable.img_dice_91_logo_1796400496843, "🎲", "1,840 Live"),
        FiftyGameDef("g_nl_02", 252, "Sic Bo Dice", "Triple Casino Dice Roll • Big / Small & Lucky Sum 5x", "DICE_TABLE", "SIC BO 🐉", FiftyGameEngineType.DICE_ARENA, 0xFFEF4444, 0xFF2A080C, 0xFF5C0D18, R.drawable.img_nl_sic_bo_dice, R.drawable.img_casino_sic_bo_1794538689312, "🎲", "1,620 Live"),
        FiftyGameDef("g_nl_03", 253, "Craps", "Shooter 2-Dice Table • Pass 8-12, Seven 5x & Don't Pass", "DICE_TABLE", "CRAPS 🎯", FiftyGameEngineType.DICE_ARENA, 0xFF34D399, 0xFF052E16, 0xFF065F46, R.drawable.img_nl_craps, R.drawable.img_lux_sports_dice_1797148939822, "🎲", "1,290 Live"),
        FiftyGameDef("g_nl_04", 254, "Chuck-a-Luck", "Birdcage Brass Dice Tumbler • Pick Range or Lucky 7", "DICE_TABLE", "CAGE ⏳", FiftyGameEngineType.DICE_ARENA, 0xFFF59E0B, 0xFF1E1409, 0xFF451A03, R.drawable.img_nl_chuck_a_luck, R.drawable.img_daman_jhandi_munda_logo_1796614556503, "⏳", "910 Live"),
        FiftyGameDef("g_nl_05", 255, "Keno", "10-Ball Lotto Grid • Tap Jewels & Cashout up to 25x", "DICE_TABLE", "KENO 🎱", FiftyGameEngineType.GRID_MINES, 0xFF38BDF8, 0xFF1E1B4B, 0xFF312E81, R.drawable.img_nl_keno, R.drawable.img_lux_lottery_art_1797886096839, "🎱", "1,410 Live"),
        FiftyGameDef("g_nl_06", 256, "Bingo", "5x5 Royal Bingo Ticket • Reveal Stars & Win up to 25x", "DICE_TABLE", "BINGO 🎫", FiftyGameEngineType.GRID_MINES, 0xFFC084FC, 0xFF3B0764, 0xFF581C87, R.drawable.img_nl_bingo, R.drawable.img_lux_lottery_art_1797886096839, "🎫", "1,340 Live"),
        FiftyGameDef("g_nl_07", 257, "Plinko", "Glowing Neon Peg Pyramid • Safe Path Multipliers 25x", "DICE_TABLE", "PLINKO 🔵", FiftyGameEngineType.GRID_MINES, 0xFF00E5FF, 0xFF09152B, 0xFF0F294A, R.drawable.img_nl_plinko, R.drawable.img_plinko_91_logo_1796400496926, "🔵", "2,180 Live"),
        FiftyGameDef("g_nl_08", 258, "Wheel of Fortune", "8-Segment Prize Wheel • Spin for 2x, 3x, 5x & 10x", "DICE_TABLE", "WHEEL 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFBBF24, 0xFF111827, 0xFF374151, R.drawable.img_nl_wheel_of_fortune, R.drawable.img_lux_fortune_wheel_1797148938386, "🎡", "1,950 Live"),
        FiftyGameDef("g_nl_09", 259, "Hi-Lo", "High vs Low Card Showdown • Double or 8x Tie Bonus", "DICE_TABLE", "HI-LO 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF10B981, 0xFF06281E, 0xFF064E3B, R.drawable.img_nl_hilo, R.drawable.img_daman_hilo_logo_1796614556520, "🃏", "1,560 Live"),
        FiftyGameDef("g_nl_10", 260, "Lucky Dice", "Golden 7-Pip Lucky Dice • Roll 2-6, Exact 7 or 8-12", "DICE_TABLE", "LUCKY 🍀", FiftyGameEngineType.DICE_ARENA, 0xFFFDE047, 0xFF14320F, 0xFF166534, R.drawable.img_nl_lucky_dice, R.drawable.img_dice_91_logo_1796400496843, "🍀", "1,470 Live"),
        FiftyGameDef("g_nl_11", 261, "Crash", "High-Speed Multiplier Curve • Cashout Before Burst", "CRASH", "CRASH 🚀", FiftyGameEngineType.CRASH_MULTIPLIER, 0xFFEF4444, 0xFF190814, 0xFF450A0A, R.drawable.img_nl_crash, R.drawable.img_lux_crash_jet_1797148936428, "🚀", "2,490 Live"),
        FiftyGameDef("g_nl_12", 262, "Dream Catcher", "Live Money Wheel Show • Hit 2x, 5x & 10x Segments", "DICE_TABLE", "SHOW 🎡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFEC4899, 0xFF2E0B36, 0xFF581C87, R.drawable.img_nl_dream_catcher, R.drawable.img_lux_fortune_wheel_1797148938386, "🎡", "1,720 Live"),
        FiftyGameDef("g_nl_13", 263, "Monopoly Live", "Board Fortune Wheel • Spin Crown & Chance 10x", "DICE_TABLE", "BOARD 🎩", FiftyGameEngineType.FORTUNE_WHEEL, 0xFF34D399, 0xFF064E3B, 0xFF047857, R.drawable.img_nl_monopoly_live, R.drawable.img_luxury_salon_prive_1796646848083, "🎩", "2,310 Live"),
        FiftyGameDef("g_nl_14", 264, "Crazy Time", "Electric Top-Slot Carnival Wheel • Bonus up to 10x", "DICE_TABLE", "CRAZY ⚡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFF472B6, 0xFF4A044E, 0xFF701A75, R.drawable.img_nl_crazy_time, R.drawable.img_casino_lightning_roulette_1794538688146, "⚡", "2,890 Live"),
        FiftyGameDef("g_nl_15", 265, "Lightning Roulette", "Struck Red & Black European Wheel • Up to 10x Flash", "DICE_TABLE", "FLASH ⚡", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFFDE047, 0xFF11131C, 0xFF450A0A, R.drawable.img_nl_lightning_roulette, R.drawable.img_casino_lightning_roulette_1794538688146, "⚡", "2,120 Live"),
        FiftyGameDef("g_nl_16", 266, "Mega Wheel", "Royal Purple Giant Wheel • Instant 2x–10x Win", "DICE_TABLE", "MEGA 👑", FiftyGameEngineType.FORTUNE_WHEEL, 0xFFA855F7, 0xFF1E1B4B, 0xFF4C1D95, R.drawable.img_nl_mega_wheel, R.drawable.img_lux_vortex_art_1797886094808, "👑", "1,830 Live"),

        // Iconic Slots
        FiftyGameDef("g_nl_17", 267, "Book of Ra", "Ancient Egyptian Scarab Reels • Expanding 25x Bonus", "SLOTS", "EGYPT 🏺", FiftyGameEngineType.SLOT_REELS, 0xFFF59E0B, 0xFF271406, 0xFF78350F, R.drawable.img_nl_book_of_ra, R.drawable.img_lux_casino_royal_1797148937534, "🏺", "2,410 Live"),
        FiftyGameDef("g_nl_18", 268, "Starburst", "Cosmic Rainbow Crystal Reels • Wild Star Jackpot", "SLOTS", "STAR ✨", FiftyGameEngineType.SLOT_REELS, 0xFF38BDF8, 0xFF0F0529, 0xFF3B0764, R.drawable.img_nl_starburst, R.drawable.img_lux_dragongems_art_1797886097808, "✨", "2,150 Live"),
        FiftyGameDef("g_nl_19", 269, "Mega Joker", "Classic Jester Crown 777 Reels • Supermeter 25x", "SLOTS", "JOKER 🃏", FiftyGameEngineType.SLOT_REELS, 0xFFEF4444, 0xFF2D0614, 0xFF7F1D1D, R.drawable.img_nl_mega_joker, R.drawable.img_club51_luxury_seal_1796646848497, "🃏", "1,680 Live"),
        FiftyGameDef("g_nl_20", 270, "Wild West Slots", "Sheriff Star & Gold Rush 3-Reel Saloon Spinner", "SLOTS", "WEST 🤠", FiftyGameEngineType.SLOT_REELS, 0xFFFBBF24, 0xFF3D1C0A, 0xFF7C2D12, R.drawable.img_nl_wild_west_slots, R.drawable.img_angpt_luxury_logo_1795573842792, "🤠", "1,790 Live"),
        FiftyGameDef("g_nl_21", 271, "Treasure Slots", "Pirate Bullion Chest 3-Reel Jackpot • Up to 25x", "SLOTS", "CHEST 💰", FiftyGameEngineType.SLOT_REELS, 0xFFFDE047, 0xFF1F1205, 0xFF713F12, R.drawable.img_nl_treasure_slots, R.drawable.img_daman_tower_logo_1796614555674, "💰", "1,540 Live"),
        FiftyGameDef("g_nl_22", 272, "Diamond Slots", "Brilliant Cut Diamond 3-Reel VIP • 25x Triple Gem", "SLOTS", "DIAMOND 💎", FiftyGameEngineType.SLOT_REELS, 0xFF38BDF8, 0xFF082F49, 0xFF0369A1, R.drawable.img_nl_diamond_slots, R.drawable.img_lux_dragongems_art_1797886097808, "💎", "1,920 Live"),

        // Indian & Global Card Table Games
        FiftyGameDef("g_nl_23", 273, "Teen Patti", "Classic 3-Card Indian Showdown • 2x & 8x Tie", "DICE_TABLE", "PATTI 👑", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFC084FC, 0xFF2E1065, 0xFF4C1D95, R.drawable.img_nl_teen_patti, R.drawable.img_lux_casino_royal_1797148937534, "👑", "2,670 Live"),
        FiftyGameDef("g_nl_24", 274, "3 Patti Gold", "24K Royal Gold Teen Patti Duel • Instant Payout", "DICE_TABLE", "GOLD 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFDE047, 0xFF1C1405, 0xFF78350F, R.drawable.img_nl_3_patti_gold, R.drawable.img_lux_cards_art_1797886096495, "🃏", "2,390 Live"),
        FiftyGameDef("g_nl_25", 275, "Poker", "Royal Spade Poker Duel • Player vs House Showdown", "DICE_TABLE", "POKER ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFEF4444, 0xFF0F172A, 0xFF1E293B, R.drawable.img_nl_poker, R.drawable.img_luxury_poker_lounge_1796646848683, "♠", "1,880 Live"),
        FiftyGameDef("g_nl_26", 276, "Texas Hold'em", "Pocket Aces Showdown • Beat House Hand 2x–8x", "DICE_TABLE", "TEXAS ⭐", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFF59E0B, 0xFF1E293B, 0xFF334155, R.drawable.img_nl_texas_holdem, R.drawable.img_luxury_poker_lounge_1796646848683, "⭐", "1,740 Live"),
        FiftyGameDef("g_nl_27", 277, "Omaha Poker", "4-Card Omaha Hi-Hand Showdown • 2x / 8x Tie", "DICE_TABLE", "OMAHA ♦️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF14B8A6, 0xFF042F2E, 0xFF115E59, R.drawable.img_nl_omaha_poker, R.drawable.img_casino_speed_baccarat_1794538687783, "♦", "1,190 Live"),
        FiftyGameDef("g_nl_28", 278, "Rummy", "Fast K-Q-J Card Sequence Clash • Instant Win", "DICE_TABLE", "RUMMY 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF22C55E, 0xFF064E3B, 0xFF047857, R.drawable.img_nl_rummy, R.drawable.img_casino_andar_bahar_1794538688244, "♣", "2,040 Live"),
        FiftyGameDef("g_nl_29", 279, "Indian Rummy", "Classic 13-Card Desi Showdown • Player vs Dealer", "DICE_TABLE", "DESI 🪷", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFF97316, 0xFF431407, 0xFF9A3412, R.drawable.img_nl_indian_rummy, R.drawable.img_casino_andar_bahar_1794538688244, "♥", "2,250 Live"),
        FiftyGameDef("g_nl_30", 280, "Flush", "All-Suit Royal Flush Table • 2x Win & 8x Tie", "DICE_TABLE", "FLUSH ♠️", FiftyGameEngineType.CARD_SHOWDOWN, 0xFF38BDF8, 0xFF0F172A, 0xFF0369A1, R.drawable.img_nl_flush, R.drawable.img_casino_blackjack_1794538688786, "♠", "1,320 Live"),
        FiftyGameDef("g_nl_31", 281, "High Card", "Single High Card Battle • Ace Beats All 2x / 8x", "DICE_TABLE", "ACE 🃏", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFFBBF24, 0xFF18181B, 0xFF3F3F46, R.drawable.img_nl_high_card, R.drawable.img_daman_hilo_logo_1796614556520, "A", "1,480 Live"),
        FiftyGameDef("g_nl_32", 282, "Red Dog", "Spread Card Poker Duel • Hit Between Two Cards 8x", "DICE_TABLE", "RED DOG 🔴", FiftyGameEngineType.CARD_SHOWDOWN, 0xFFEF4444, 0xFF450A0A, 0xFF991B1B, R.drawable.img_nl_red_dog, R.drawable.img_casino_speed_baccarat_1794538687783, "♦", "1,160 Live")
    )

    val FIFTY_NEW_GAMES: List<FiftyGameDef> = CORE_FIFTY_LUXURY + buildLuxuryExpansionGames()

    val ALL_CATALOG_GAMES: List<FiftyGameDef> get() = CLASSIC_TABLE_GAMES + FIFTY_NEW_GAMES

    val LUXURY_250_GAMES: List<FiftyGameDef> get() = FIFTY_NEW_GAMES

    fun findById(id: String): FiftyGameDef =
        CLASSIC_TABLE_GAMES.firstOrNull { it.id == id }
            ?: FIFTY_NEW_GAMES.firstOrNull { it.id == id }
            ?: FIFTY_NEW_GAMES.first()
}
