package com.example.model

enum class CrashControlMode(val title: String, val description: String) {
    STANDARD_FAIR("Fair Random (RTP 96%)", "Simulates standard provably-fair multiplier curve."),
    RIGGED_FIXED("Force Target Multiplier", "Forces round to crash at specific configured multiplier."),
    HOUSE_PROFIT("House Advantage Protect", "Crashes early when aggregate user bets exceed safety threshold."),
    THREE_CRASH_ONE_HIGH("3 Crash : 1 High (३ बार क्रैश : १ बार ऊपर)", "3 rounds crash early (1.01x-1.15x), followed by 1 high run (4x-18x)."),
    BONUS_BOOST("Promotion Run (10x-50x)", "Encourages higher runs to engage players.")
}

enum class TeenPattiRigMode(val title: String) {
    FAIR("Fair RNG (Unbiased)"),
    HOUSE_WIN("Dealer Always Wins (House Profit)"),
    PLAYER_WIN("Player Wins (Promo Run)")
}

enum class LudoRigMode(val title: String, val description: String) {
    FAIR("Fair Match (50-50 RNG)", "Natural random dice rolls for bot and player"),
    BOT_WIN("Bot Always Wins (House Profit)", "Fake player gets lucky 6s, captures player tokens, house wins"),
    PLAYER_WIN("Player Always Wins (Promo)", "Player gets high rolls & 6s, bot misses chances"),
    FORCE_BOT_SIX("Bot Always Rolls 6", "Fake player gets instant 6 to exit base and capture")
}

enum class DragonTigerChoice(val label: String, val payout: String) {
    DRAGON("Dragon (ड्रैगन)", "1:1"),
    TIGER("Tiger (टाइगर)", "1:1"),
    TIE("Tie (टाई)", "1:8")
}

enum class CarBrand(val brandName: String, val multiplier: Double, val colorHex: Long) {
    FERRARI("Ferrari Supercar", 40.0, 0xFFFF1744),
    LAMBORGHINI("Lamborghini V12", 20.0, 0xFFFFEA00),
    PORSCHE("Porsche 911 GT", 10.0, 0xFF2979FF),
    MERCEDES("Mercedes AMG", 5.0, 0xFFE0E0E0),
    BMW("BMW M-Sport", 5.0, 0xFF00E676)
}

enum class CricketBallOutcome(val label: String, val runs: Int, val isWicket: Boolean, val odds: Double) {
    DOT("Dot Ball (0)", 0, false, 1.8),
    SINGLE("Single (1 Run)", 1, false, 1.5),
    FOUR("Boundary Four (4)", 4, false, 3.5),
    SIX("Maximum Six (6) 🔥", 6, false, 5.0),
    WICKET("Wicket Fall 🚨", 0, true, 4.2)
}

enum class BigSmallChoice(val label: String, val hindiLabel: String, val multiplier: Double) {
    BIG("BIG (5-9)", "बड़ा (5-9)", 2.0),
    SMALL("SMALL (0-4)", "छोटा (0-4)", 2.0)
}

data class BigSmallRoundResult(
    val periodId: String,
    val winningNumber: Int,
    val choice: BigSmallChoice,
    val color: ParityColor,
    val totalPool: Double = 50000.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class RoundSettlementSummary(
    val gameType: String,
    val periodId: String,
    val winningNumber: Int,
    val choice: BigSmallChoice,
    val colors: List<ParityColor>,
    val totalBetAmount: Double,
    val wonAmount: Double,
    val timestamp: Long = System.currentTimeMillis()
)

data class SystemBroadcast(
    val id: String = "BC-1",
    val title: String = "Official Announcement",
    val message: String = "Welcome to 51CLUB! Play Aviator, Wingo, Teen Patti, Ludo & Sports with Safe Vault 0.1% interest & instant UPI payouts.",
    val isEnabled: Boolean = true
)

data class SecurityAuditEntry(
    val id: String,
    val action: String,
    val targetUser: String,
    val remarks: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class HomeBannerConfig(
    val slot: Int = 1, // 1..6
    val title: String = "51CLUB",
    val subtitle: String = "India's #1 Luxury Gaming • Aviator • Wingo • Live Casino & Sports",
    val badge: String = "51CLUB OFFICIAL • INSTANT UPI PAYOUT",
    val theme: String = "LUXURY_GOLD", // "LUXURY_GOLD", "AVIATOR_RED", "NEON_CYAN", "ROYAL_PURPLE", "EMERALD_GREEN", "SUNSET_ORANGE"
    val customImageUrl: String = "",
    val targetRoute: String = "AVIATOR",
    val actionText: String = "PLAY NOW ✈️",
    val isEnabled: Boolean = true
)

fun defaultHomeBanners(): List<HomeBannerConfig> = listOf(
    HomeBannerConfig(
        slot = 1,
        title = "51CLUB • SPRIBE AVIATOR",
        subtitle = "India's #1 Crash Multiplier Game • Cashout up to 50x Instant!",
        badge = "51CLUB OFFICIAL • LIVE MULTIPLIER",
        theme = "AVIATOR_RED",
        customImageUrl = "",
        targetRoute = "AVIATOR",
        actionText = "FLY AVIATOR ✈️",
        isEnabled = true
    ),
    HomeBannerConfig(
        slot = 2,
        title = "WINGO 1-MIN COLOR & BIG/SMALL",
        subtitle = "Fast 60-Second Rounds • Green, Red, Violet & Lucky Number 9x",
        badge = "⚡ 1-MIN WINGO • INSTANT RESULT",
        theme = "EMERALD_GREEN",
        customImageUrl = "",
        targetRoute = "COLOR_PREDICTION",
        actionText = "PLAY WINGO 🎯",
        isEnabled = true
    ),
    HomeBannerConfig(
        slot = 3,
        title = "VIP CLUB & 0.1% INTEREST VAULT",
        subtitle = "Earn 0.1% daily vault interest • ₹60+ level-up bonus • VIP rebates",
        badge = "👑 VIP CLUB & REWARDS • SAFE",
        theme = "ROYAL_PURPLE",
        customImageUrl = "",
        targetRoute = "VIP_LEVEL",
        actionText = "VIEW VIP 👑",
        isEnabled = true
    ),
    HomeBannerConfig(
        slot = 4,
        title = "AGENCY COMMISSIONS & REFERRAL",
        subtitle = "Invite friends & build a team • Earn ₹25,959+ monthly commission",
        badge = "💰 1 REFER = ₹100 • UNLIMITED",
        theme = "NEON_CYAN",
        customImageUrl = "",
        targetRoute = "PROMOTION_AGENCY",
        actionText = "EARN CASH 🎁",
        isEnabled = true
    ),
    HomeBannerConfig(
        slot = 5,
        title = "TEEN PATTI & DRAGON TIGER LIVE",
        subtitle = "Royal 3-Card Poker & 15-Second Dragon vs Tiger Tables • 8x Tie",
        badge = "🃏 LIVE CASINO TABLES • 24x7",
        theme = "SUNSET_ORANGE",
        customImageUrl = "",
        targetRoute = "TEEN_PATTI",
        actionText = "PLAY TABLES 🃏",
        isEnabled = true
    ),
    HomeBannerConfig(
        slot = 6,
        title = "ROYAL LUDO & LIVE CRICKET",
        subtitle = "Classic Multiplayer Ludo & Live Ball-by-Ball Cricket Odds",
        badge = "🎲 BOARD & SPORTS • INSTANT WIN",
        theme = "LUXURY_GOLD",
        customImageUrl = "",
        targetRoute = "LUDO_KING",
        actionText = "PLAY NOW 🎲",
        isEnabled = true
    )
)

data class PromoGiftCode(
    val code: String = "CLUB51VIP50",
    val bonusAmount: Double = 50.0,
    val maxUses: Int = 500,
    val usedCount: Int = 0,
    val isEnabled: Boolean = true,
    val description: String = "51CLUB VIP Welcome Gift Code",
    val createdAt: Long = System.currentTimeMillis()
)

enum class TopUpCouponStatus { UNUSED, USED, EXPIRED }

data class TopUpCoupon(
    val id: String,
    val code: String,
    val bonusPercent: Int,
    val maxBonusAmount: Double,
    val channelRestriction: String = "8 channels only",
    val validUntil: String = "2026-11-26",
    val status: TopUpCouponStatus = TopUpCouponStatus.UNUSED
)

fun defaultTopUpCoupons(): List<TopUpCoupon> = listOf(
    TopUpCoupon(
        id = "cpn_1",
        code = "QKKVGT9AJJTK",
        bonusPercent = 5,
        maxBonusAmount = 2000.0,
        channelRestriction = "8 channels only",
        validUntil = "2026-11-26",
        status = TopUpCouponStatus.UNUSED
    ),
    TopUpCoupon(
        id = "cpn_2",
        code = "XDJE5OYG53AW",
        bonusPercent = 8,
        maxBonusAmount = 2000.0,
        channelRestriction = "8 channels only",
        validUntil = "2026-11-26",
        status = TopUpCouponStatus.UNUSED
    ),
    TopUpCoupon(
        id = "cpn_3",
        code = "EZUVMIP5K5G7",
        bonusPercent = 2,
        maxBonusAmount = 2000.0,
        channelRestriction = "8 channels only",
        validUntil = "2026-11-26",
        status = TopUpCouponStatus.UNUSED
    ),
    TopUpCoupon(
        id = "cpn_exp_1",
        code = "WELCOME10VIP",
        bonusPercent = 10,
        maxBonusAmount = 1000.0,
        channelRestriction = "All UPI channels",
        validUntil = "2026-10-31",
        status = TopUpCouponStatus.EXPIRED
    )
)

fun defaultPromoCodes(): List<PromoGiftCode> = listOf(
    PromoGiftCode(
        code = "CLUB51VIP50",
        bonusAmount = 50.0,
        maxUses = 1000,
        usedCount = 0,
        isEnabled = true,
        description = "Official 51CLUB ₹50 Gift Code"
    ),
    PromoGiftCode(
        code = "CLUB51LUCKY100",
        bonusAmount = 100.0,
        maxUses = 500,
        usedCount = 0,
        isEnabled = true,
        description = "Special ₹100 51CLUB Bonus Voucher"
    )
)

data class DamanSuiteConfig(
    val isDamanHiLoEnabled: Boolean = true,
    val damanHiLoPlayerWins: Boolean = false,
    val damanHiLoOutcomeMode: String = "HOUSE_WIN",
    val isDamanGoalEnabled: Boolean = true,
    val damanGoalPlayerWins: Boolean = false,
    val damanGoalOutcomeMode: String = "HOUSE_WIN",
    val isDamanTowerEnabled: Boolean = true,
    val damanTowerPlayerWins: Boolean = false,
    val damanTowerOutcomeMode: String = "HOUSE_WIN",
    val isDamanFishingEnabled: Boolean = true,
    val damanFishingPlayerWins: Boolean = false,
    val damanFishingOutcomeMode: String = "HOUSE_WIN",
    val isDamanKenoEnabled: Boolean = true,
    val damanKenoPlayerWins: Boolean = false,
    val damanKenoOutcomeMode: String = "HOUSE_WIN",
    val isDaman7UpDownEnabled: Boolean = true,
    val daman7UpDownPlayerWins: Boolean = false,
    val daman7UpDownOutcomeMode: String = "HOUSE_WIN",
    val isDamanJhandiMundaEnabled: Boolean = true,
    val damanJhandiMundaPlayerWins: Boolean = false,
    val damanJhandiMundaOutcomeMode: String = "HOUSE_WIN",
    val isDamanCoinFlipEnabled: Boolean = true,
    val damanCoinFlipPlayerWins: Boolean = false,
    val damanCoinFlipOutcomeMode: String = "HOUSE_WIN"
)

data class WinfixSuiteConfig(
    val isWinfixExchangeEnabled: Boolean = true,
    val winfixExchangePlayerWins: Boolean = false,
    val winfixExchangeOutcomeMode: String = "FAIR",
    val isWinfixAaaEnabled: Boolean = true,
    val winfixAaaPlayerWins: Boolean = false,
    val winfixAaaOutcomeMode: String = "FAIR",
    val isWinfix32CardsEnabled: Boolean = true,
    val winfix32CardsPlayerWins: Boolean = false,
    val winfix32CardsOutcomeMode: String = "FAIR",
    val isWinfixTp2020Enabled: Boolean = true,
    val winfixTp2020PlayerWins: Boolean = false,
    val winfixTp2020OutcomeMode: String = "FAIR",
    val isWinfixAndarBaharEnabled: Boolean = true,
    val winfixAndarBaharPlayerWins: Boolean = false,
    val winfixAndarBaharOutcomeMode: String = "FAIR",
    val isWinfixLucky7Enabled: Boolean = true,
    val winfixLucky7PlayerWins: Boolean = false,
    val winfixLucky7OutcomeMode: String = "FAIR",
    val isWinfixWorliMatkaEnabled: Boolean = true,
    val winfixWorliMatkaPlayerWins: Boolean = false,
    val winfixWorliMatkaOutcomeMode: String = "FAIR",
    val isWinfixBaccaratEnabled: Boolean = true,
    val winfixBaccaratPlayerWins: Boolean = false,
    val winfixBaccaratOutcomeMode: String = "FAIR"
)

data class LotteryClub91SuiteConfig(
    val isDragonGemsEnabled: Boolean = true,
    val dragonGemsPlayerWins: Boolean = false,
    val dragonGemsOutcomeMode: String = "HOUSE_WIN",
    val isVortexEnabled: Boolean = true,
    val vortexPlayerWins: Boolean = false,
    val vortexOutcomeMode: String = "HOUSE_WIN",
    val isK3Enabled: Boolean = true,
    val k3PlayerWins: Boolean = false,
    val k3OutcomeMode: String = "HOUSE_WIN",
    val is5DEnabled: Boolean = true,
    val fiveDPlayerWins: Boolean = false,
    val fiveDOutcomeMode: String = "HOUSE_WIN",
    val isTrxWinEnabled: Boolean = true,
    val trxWinPlayerWins: Boolean = false,
    val trxWinOutcomeMode: String = "HOUSE_WIN",
    val isMotoRacingEnabled: Boolean = true,
    val motoRacingPlayerWins: Boolean = false,
    val motoRacingOutcomeMode: String = "HOUSE_WIN",
    val isLimbo91Enabled: Boolean = true,
    val limbo91PlayerWins: Boolean = false,
    val limbo91OutcomeMode: String = "HOUSE_WIN",
    val isPlinko91Enabled: Boolean = true,
    val plinko91PlayerWins: Boolean = false,
    val plinko91OutcomeMode: String = "HOUSE_WIN",
    val isDice91Enabled: Boolean = true,
    val dice91PlayerWins: Boolean = false,
    val dice91OutcomeMode: String = "HOUSE_WIN"
)

data class GmailOtpConfig(
    val provider: String = "APPS_SCRIPT", // "EMAIL_API", "GMAIL_SMTP", "FIREBASE_AUTH", "APPS_SCRIPT"
    val otpLength: Int = 6,               // 4 or 6 digits
    val expiryMinutes: Int = 5,
    val smtpHost: String = "smtp.gmail.com",
    val smtpPort: Int = 465,              // 465 (SSL) or 587 (STARTTLS)
    val smtpEmail: String = "techboy8416@gmail.com",
    val isSmtpPasswordSaved: Boolean = false,
    val emailApiService: String = "RESEND", // "RESEND", "BREVO", "SENDGRID", "MAILGUN", "AMAZON_SES"
    val emailApiSenderEmail: String = "techboy8416@gmail.com",
    val emailApiDomain: String = "",
    val isEmailApiKeySaved: Boolean = false
)

data class RtpAndRiskConfig(
    val globalRtpPercent: Double = 96.0,
    val aviatorRtpPercent: Double = 97.0,
    val colorParityRtpPercent: Double = 95.0,
    val slotsRtpPercent: Double = 96.0,
    val liveCasinoRtpPercent: Double = 97.3,
    val crashMaxMultiplier: Double = 1000.0,
    val crashAlgorithmMode: String = "PROVABLY_FAIR_HMAC", // "PROVABLY_FAIR_HMAC", "CONTROLLED_RTP", "FIXED_ADMIN"
    val highWithdrawalAlertAmount: Double = 5000.0,
    val highDepositAlertAmount: Double = 25000.0,
    val abnormalWinRatioThreshold: Double = 1.35,
    val maxPendingWithdrawalsAlertCount: Int = 5
)

data class AdminConfig(
    val masterPin: String = "8888",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "Server under maintenance. We will be back online shortly!",

    // Game Switches
    val isAviatorEnabled: Boolean = true,
    val isColorParityEnabled: Boolean = true,
    val isSpinEnabled: Boolean = true,
    val isTeenPattiEnabled: Boolean = true,
    val isDragonTigerEnabled: Boolean = true,
    val isCarRacingEnabled: Boolean = true,
    val isCricketBettingEnabled: Boolean = true,
    val isBigSmallEnabled: Boolean = true,
    val isFantasyEnabled: Boolean = true,
    val isLudoEnabled: Boolean = true,
    val isFruitsEnabled: Boolean = true,
    val isEagleEnabled: Boolean = true,
    val isChickenRoadEnabled: Boolean = true,
    val isMinesEnabled: Boolean = true,
    val isBalloonEnabled: Boolean = true,
    val isFortuneCatchEnabled: Boolean = true,
    val isRollxSpinEnabled: Boolean = true,
    val isMultiHot5Enabled: Boolean = true,
    val isMineIslandEnabled: Boolean = true,
    val isLiveCasinoEnabled: Boolean = true,
    val liveCasinoPlayerWins: Boolean = false, // Direct YES / NO (true = Player Wins, false = House Wins)
    val liveCasinoOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val disabledCasinoTables: List<String> = emptyList(), // e.g. ["tbl_roulette_1", "tbl_baccarat_1"]
    val casinoTableOutcomes: Map<String, String> = emptyMap(), // tableId -> "PLAYER_WIN" | "HOUSE_WIN" | "FAIR"

    // 9 New Games Rigging & Outcome Controls (Direct YES / NO: खिलाड़ी जीतेगा (YES) / हारेगा (NO))
    val fruitsOutcomeMode: String = "FORCE_LOSS", // "FAIR", "JACKPOT_777", "WATERMELON", "FORCE_LOSS"
    val fruitsPlayerWins: Boolean = false, // Direct YES / NO (true = Player Wins, false = Player Loses)
    val eagleCrashTarget: Double = 1.10,
    val eagleRigMode: String = "EARLY_CRASH", // "FAIR", "HIGH_FLY", "EARLY_CRASH"
    val eaglePlayerWins: Boolean = false, // Direct YES / NO (true = Soars high 10x+, false = Crashes immediately 1.1x)
    val chickenSafeLanes: Int = 1, // 1 to 5 safe lanes
    val chickenRoadPlayerWins: Boolean = false, // Direct YES / NO (true = All 5 lanes safe 10x win, false = Hits car at lane 1)
    val minesRigMode: String = "EARLY_BOMB", // "FAIR", "ALWAYS_WIN", "EARLY_BOMB"
    val minesPlayerWins: Boolean = false, // Direct YES / NO (true = All 25 tiles are safe gems, false = Hits bomb immediately)
    val balloonPopTarget: Double = 1.10,
    val balloonPlayerWins: Boolean = false, // Direct YES / NO (true = Inflates to 10x+ without popping, false = Pops instantly at 1.1x)
    val fortuneCatchMultiplier: Double = 0.0,
    val fortuneCatchPlayerWins: Boolean = false, // Direct YES / NO (true = Grabs 10x Gold Chest, false = Misses claw 0x)
    val rollxSpinWinningSector: Int = 7, // 1=1.5x, 2=1.8x, 3=2.0x, 4=2.5x, 5=0.5x, 6=8x, 7=0x
    val rollxSpinPlayerWins: Boolean = false, // Direct YES / NO (true = Wins selected sector, false = Lands on 0x)
    val multiHot5Mode: String = "FORCE_LOSS", // "FAIR", "WIN_ALL_5", "FORCE_LOSS"
    val multiHot5PlayerWins: Boolean = false, // Direct YES / NO (true = All 5 Flaming 7s match 150x, false = No match loss)
    val mineIslandSafeIslands: Int = 1, // 1 to 10 safe islands
    val mineIslandPlayerWins: Boolean = false, // Direct YES / NO (true = Reaches 100x safely, false = Collapses on island 1)

    // 10 New Casino, Crash & Arcade Games (All Admin Controlled + Live Cloud Sync)
    val isHotCricketEnabled: Boolean = true,
    val hotCricketPlayerWins: Boolean = false,
    val hotCricketOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR", "FIXED"
    val hotCricketFixedCrash: Double = 1.15,

    val isTrainXEnabled: Boolean = true,
    val trainXPlayerWins: Boolean = false,
    val trainXOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val isTornadoRouletteEnabled: Boolean = true,
    val tornadoRoulettePlayerWins: Boolean = false,
    val tornadoRouletteOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val tornadoRouletteForcedNumber: Int = -1, // -1 = Auto, 0..36 = Exact forced number

    val isCarXEnabled: Boolean = true,
    val carXPlayerWins: Boolean = false,
    val carXOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val isBichoEnabled: Boolean = true,
    val bichoPlayerWins: Boolean = false,
    val bichoOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val bichoForcedAnimal: Int = 0, // 0 = Auto, 1..25 = Exact Animal Group

    val isRollxSmartEnabled: Boolean = true,
    val rollxSmartPlayerWins: Boolean = false,
    val rollxSmartOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val isTripleChanceEnabled: Boolean = true,
    val tripleChancePlayerWins: Boolean = false,
    val tripleChanceOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val tripleChanceForcedCode: String = "", // "" = Auto, "000".."999" = Exact 3-digit result

    val isMiniRouletteEnabled: Boolean = true,
    val miniRoulettePlayerWins: Boolean = false,
    val miniRouletteOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val miniRouletteForcedNumber: Int = 0, // 0 = Auto, 1..12 = Exact forced number

    val isFishPrawnCrabEnabled: Boolean = true,
    val fishPrawnCrabPlayerWins: Boolean = false,
    val fishPrawnCrabOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val isPokerRouletteEnabled: Boolean = true,
    val pokerRoulettePlayerWins: Boolean = false,
    val pokerRouletteOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val isBlackjackEnabled: Boolean = true,
    val blackjackPlayerWins: Boolean = false,
    val blackjackOutcomeMode: String = "HOUSE_WIN",

    val isTexasPokerEnabled: Boolean = true,
    val texasPokerPlayerWins: Boolean = false,
    val texasPokerOutcomeMode: String = "HOUSE_WIN",

    val isCrashDuelXEnabled: Boolean = true,
    val crashDuelXPlayerWins: Boolean = false,
    val crashDuelXOutcomeMode: String = "HOUSE_WIN",

    // Playable Rummy, Board & Arcade Games (Full Admin Control)
    val isRoyalRummyEnabled: Boolean = true,
    val royalRummyPlayerWins: Boolean = false,
    val royalRummyOutcomeMode: String = "HOUSE_WIN",

    val isPoolChampsEnabled: Boolean = true,
    val poolChampsPlayerWins: Boolean = false,
    val poolChampsOutcomeMode: String = "HOUSE_WIN",

    val isSnakesNumbersEnabled: Boolean = true,
    val snakesNumbersPlayerWins: Boolean = false,
    val snakesNumbersOutcomeMode: String = "HOUSE_WIN",

    val isBingoSkillEnabled: Boolean = true,
    val bingoSkillPlayerWins: Boolean = false,
    val bingoSkillOutcomeMode: String = "HOUSE_WIN",

    val isCarromEnabled: Boolean = true,
    val carromPlayerWins: Boolean = false,
    val carromOutcomeMode: String = "HOUSE_WIN",

    val isFruitDartEnabled: Boolean = true,
    val fruitDartPlayerWins: Boolean = false,
    val fruitDartOutcomeMode: String = "HOUSE_WIN",

    val isSpeedChessEnabled: Boolean = true,
    val speedChessPlayerWins: Boolean = false,
    val speedChessOutcomeMode: String = "HOUSE_WIN",

    val isFruitChopEnabled: Boolean = true,
    val fruitChopPlayerWins: Boolean = false,
    val fruitChopOutcomeMode: String = "HOUSE_WIN",

    val isBlockPuzzleEnabled: Boolean = true,
    val blockPuzzlePlayerWins: Boolean = false,
    val blockPuzzleOutcomeMode: String = "HOUSE_WIN",

    val isSurferSharkEnabled: Boolean = true,
    val surferSharkPlayerWins: Boolean = false,
    val surferSharkOutcomeMode: String = "HOUSE_WIN",

    // Deposit & Withdrawal Limits (कम / ज्यादा लिमिट)
    val minDepositAmount: Double = 100.0,
    val maxDepositAmount: Double = 2000000.0,
    val minWithdrawalAmount: Double = 100.0,
    val requireDepositVerification: Boolean = true,
    val requireManualWithdrawalApproval: Boolean = true,

    // Game Outcome Rigging & Controls (Direct YES / NO / FAIR: PLAYER_WIN / HOUSE_WIN / FAIR)
    val aviatorPlayerWins: Boolean = false, // true = YES (Plane flies high 10x-50x), false = NO (Crashes at 1.1x)
    val aviatorOutcomeMode: String = "AUTO", // "PLAYER_WIN", "HOUSE_WIN", "AUTO" (uses Kill/Provider/Mode rules)
    val colorParityPlayerWins: Boolean = false, // true = YES (User wins color/number), false = NO (Opposite color wins)
    val colorParityOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val spinPlayerWins: Boolean = false, // true = YES (Lands on 10x Golden Jackpot), false = NO (Lands on 0x / 1x)
    val spinOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val teenPattiPlayerWins: Boolean = false, // true = YES (Player gets Trail/Pure Sequence), false = NO (Dealer wins)
    val dragonTigerPlayerWins: Boolean = false, // true = YES (Player side wins), false = NO (House side wins)
    val dragonTigerOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val carRacingPlayerWins: Boolean = false, // true = YES (Ferrari 40x wins), false = NO (Low multiplier wins)
    val carRacingOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val cricketPlayerWins: Boolean = false, // true = YES (Forces Six 6), false = NO (Forces Wicket)
    val cricketOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val bigSmallPlayerWins: Boolean = false, // true = YES (Player choice wins), false = NO (Opposite choice wins)
    val bigSmallOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val chickenRoadOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val balloonOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val fortuneCatchOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val rollxSpinOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"
    val mineIslandOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    val crashMode: CrashControlMode = CrashControlMode.STANDARD_FAIR,
    val fixedNextCrashValue: Double = 2.10,
    val colorPredictionOverride: ParityColor? = null,
    val colorPredictionNumberOverride: Int? = null,
    val teenPattiMode: TeenPattiRigMode = TeenPattiRigMode.FAIR,
    val dragonTigerOverride: DragonTigerChoice? = null,
    val carRacingOverride: CarBrand? = null,
    val carRacingForcedCrash: Double? = null,
    val cricketBallOverride: CricketBallOutcome? = null,
    val bigSmallOverride: BigSmallChoice? = null,
    val bigSmallNumberOverride: Int? = null,
    val ludoRigMode: LudoRigMode = LudoRigMode.BOT_WIN,
    val ludoPlayerWins: Boolean = false, // Direct YES / NO: true = Player Wins (YES), false = Bot Wins (NO / House Profit)
    val ludoDiceOverride: Int? = null,

    // Aviator Auto Crash: ₹20 से ज्यादा दांव लगाने पर तुरंत 1.1x पर क्रैश
    val isAviatorAutoCrashAboveEnabled: Boolean = true,
    val aviatorAutoCrashAboveAmount: Double = 20.0,
    val aviatorAutoCrashTargetValue: Double = 1.10,

    // Aviator 1..10 Crash : 1 High Pattern (1 से 10 चांस क्रैश : 1 बार ऊपर)
    val isThreeCrashOneHighPatternEnabled: Boolean = true,
    val aviatorCrashPatternCount: Int = 3,

    // Multi-Company Aviator Suite (Spribe, Turbo JetX, Pragmatic Spaceman, SmartSoft Balloon)
    val selectedAviatorProvider: AviatorProvider = AviatorProvider.SPRIBE,
    val providerCrashOverrides: Map<String, Double> = emptyMap(),

    // Bonus Management System (एडमिन बोनस कंट्रोल)
    val defaultReferralBonus: Double = 100.0,
    val isReferralEnabled: Boolean = true,
    val welcomeBonusAmount: Double = 100.0,
    val dailyLoginBonus: Double = 10.0,
    val dailyCheckInAmount: Double = 10.0,
    val isDailyBonusEnabled: Boolean = true,

    // Payment Gateway QR Timer (10 Minutes)
    val qrValidityMinutes: Int = 10,

    // Display Banner Customization
    val bannerTitle: String = "51CLUB",
    val bannerSubtitle: String = "India's #1 Luxury Gaming • Aviator • Wingo • Live Casino & Sports",
    val bannerBadge: String = "51CLUB OFFICIAL • INSTANT UPI PAYOUT",
    val bannerTheme: String = "LUXURY_GOLD", // "LUXURY_GOLD", "AVIATOR_RED", "NEON_CYAN", "ROYAL_PURPLE"
    val bannerCustomImageUrl: String = "",

    // 🎯 100% AUTO-KILL: कैसे भी खिलाड़ी को हराना है (TARGET: PLAYER MUST LOSE)
    val autoKillPlayer: Boolean = true,

    // 🎯 MASTER NON-AVIATOR CONTROL (Aviator को छोड़कर सभी गेम 1 जगह से कंट्रोल):
    // "YES" (Player Wins), "NO" (House Wins / Player Loses), "RANDOM_STEALTH" (पता भी न चले और Player हारे)
    val nonAviatorMasterMode: String = "NO",

    // 🕶️ STEALTH CASHOUT-TRAP: Player ko pata na chale aur Cashout karne se pehle / tap par Crash ho
    val aviatorStealthLossEnabled: Boolean = false,
    val aviatorCrashOnCashoutTap: Boolean = true,
    val aviatorStealthMaxMult: Double = 1.55,
    val aviatorStealthStrategy: String = "SMART_BAIT", // "RANDOM_STEALTH", "SMART_BAIT", "CASHOUT_TRAP", "SILENT_MICRO"

    val merchantUpiId: String = "abhi12015@fam",
    val merchantUpiId2: String = "",
    val merchantUpiId3: String = "",
    val isAutoRotateUpiEnabled: Boolean = true,
    val homeBanners: List<HomeBannerConfig> = defaultHomeBanners(),
    val promoCodes: List<PromoGiftCode> = defaultPromoCodes(),
    val broadcast: SystemBroadcast = SystemBroadcast(),

    // Secure Backend OTP & Gmail Proxy URL (Zero secrets stored in APK or Firestore)
    val otpBackendProxyUrl: String = "",

    // Gmail Deposit & Withdrawal Alert & OTP Settings
    val isGmailAlertEnabled: Boolean = true,
    val isGmailOtpEnabled: Boolean = true,
    val requireGmailOtpOnLogin: Boolean = false,
    val adminAlertGmail: String = "techboy8416@gmail.com",
    val sendGmailToPlayer: Boolean = true,
    val sendGmailToAdmin: Boolean = true,
    val gmailWebhookUrl: String = "",

    // Gmail OTP Methods (Matches Email API / Direct Gmail SMTP / Firebase Auth / Apps Script Proxy)
    val gmailOtpConfig: GmailOtpConfig = GmailOtpConfig(),

    // WhatsApp & SMS OTP Settings (Password + OTP dual login/reset enabled)
    val isWhatsAppOtpEnabled: Boolean = true,
    val requireWhatsAppOtpOnLogin: Boolean = false,
    val requireWhatsAppOtpOnSignup: Boolean = false,
    val adminWhatsAppNumber: String = "",

    // New Slots, Vortex, Lottery & 91 Club Originals Suite Toggles & Admin Outcomes
    val lotteryClub91Suite: LotteryClub91SuiteConfig = LotteryClub91SuiteConfig(),

    // Daman Game Suite (Hi-Lo, Goal, Tower, Mega Fishing, Keno, 7 Up Down, Jhandi Munda, Coin Flip)
    val damanSuite: DamanSuiteConfig = DamanSuiteConfig(),

    // Winfix.one Exchange & Live Casino Suite (Cricket Exchange, AAA, 32 Cards, 20-20 TP, Andar Bahar, Lucky 7, Worli Matka, Baccarat)
    val winfixSuite: WinfixSuiteConfig = WinfixSuiteConfig(),

    // Crypto Cloud Mining & Investment Hub + Account Payout GST (3% on Account Payout Only)
    val isCryptoMiningEnabled: Boolean = true,
    val cryptoMonthlyReturnPct: Double = 16.0,
    val withdrawalGstPercent: Double = 3.0,
    val enabledCryptoCoins: List<String> = listOf("BTC", "USDT", "SOL", "ETH", "BNB", "XRP"),
    val isLiveMiningVideoEnabled: Boolean = true,
    val btcLiveStreamUrl: String = "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k",
    val btcMiningApyPct: Double = 192.0,
    val btcHashrateMultiplier: Double = 1.0,
    val btcPoolDifficultyLabel: String = "AntPool • SHA-256D • 24x7 Verified",
    val customMiningPlans: List<DashboardInvestPlan> = emptyList(),

    // NPCI e-NACH & Aadhaar e-Mandate Controls (ANGPT MINING)
    val isENachMandateEnabled: Boolean = true,
    val requireManualENachApproval: Boolean = false,

    // Admin-Controlled Cricket Betting Matches & Markets
    val cricketMatches: List<AdminCricketMatch> = AdminCricketMatchCodec.defaultMatches(),

    // 50 New Games Arena Suite Controls (g50_01 .. g50_50)
    val disabledFiftyGameIds: List<String> = emptyList(),
    val fiftyGamesOutcomeMode: String = "HOUSE_WIN", // "PLAYER_WIN", "HOUSE_WIN", "FAIR"

    // Mathematical RTP, Crash Algorithm & Risk/Fraud Threshold Configuration
    val rtpAndRiskConfig: RtpAndRiskConfig = RtpAndRiskConfig()
) {
    val globalRtpPercent: Double get() = rtpAndRiskConfig.globalRtpPercent
    val aviatorRtpPercent: Double get() = rtpAndRiskConfig.aviatorRtpPercent
    val colorParityRtpPercent: Double get() = rtpAndRiskConfig.colorParityRtpPercent
    val slotsRtpPercent: Double get() = rtpAndRiskConfig.slotsRtpPercent
    val liveCasinoRtpPercent: Double get() = rtpAndRiskConfig.liveCasinoRtpPercent
    val crashMaxMultiplier: Double get() = rtpAndRiskConfig.crashMaxMultiplier
    val crashAlgorithmMode: String get() = rtpAndRiskConfig.crashAlgorithmMode
    val highWithdrawalAlertAmount: Double get() = rtpAndRiskConfig.highWithdrawalAlertAmount
    val highDepositAlertAmount: Double get() = rtpAndRiskConfig.highDepositAlertAmount
    val abnormalWinRatioThreshold: Double get() = rtpAndRiskConfig.abnormalWinRatioThreshold
    val maxPendingWithdrawalsAlertCount: Int get() = rtpAndRiskConfig.maxPendingWithdrawalsAlertCount

    val gmailOtpProvider: String get() = gmailOtpConfig.provider
    val gmailOtpLength: Int get() = gmailOtpConfig.otpLength
    val gmailOtpExpiryMinutes: Int get() = gmailOtpConfig.expiryMinutes
    val gmailSmtpHost: String get() = gmailOtpConfig.smtpHost
    val gmailSmtpPort: Int get() = gmailOtpConfig.smtpPort
    val gmailSmtpEmail: String get() = gmailOtpConfig.smtpEmail
    val isGmailSmtpPasswordSaved: Boolean get() = gmailOtpConfig.isSmtpPasswordSaved
    val emailApiService: String get() = gmailOtpConfig.emailApiService
    val emailApiSenderEmail: String get() = gmailOtpConfig.emailApiSenderEmail
    val emailApiDomain: String get() = gmailOtpConfig.emailApiDomain
    val isEmailApiKeySaved: Boolean get() = gmailOtpConfig.isEmailApiKeySaved

    val isDamanHiLoEnabled: Boolean get() = damanSuite.isDamanHiLoEnabled
    val damanHiLoPlayerWins: Boolean get() = damanSuite.damanHiLoPlayerWins
    val damanHiLoOutcomeMode: String get() = damanSuite.damanHiLoOutcomeMode
    val isDamanGoalEnabled: Boolean get() = damanSuite.isDamanGoalEnabled
    val damanGoalPlayerWins: Boolean get() = damanSuite.damanGoalPlayerWins
    val damanGoalOutcomeMode: String get() = damanSuite.damanGoalOutcomeMode
    val isDamanTowerEnabled: Boolean get() = damanSuite.isDamanTowerEnabled
    val damanTowerPlayerWins: Boolean get() = damanSuite.damanTowerPlayerWins
    val damanTowerOutcomeMode: String get() = damanSuite.damanTowerOutcomeMode
    val isDamanFishingEnabled: Boolean get() = damanSuite.isDamanFishingEnabled
    val damanFishingPlayerWins: Boolean get() = damanSuite.damanFishingPlayerWins
    val damanFishingOutcomeMode: String get() = damanSuite.damanFishingOutcomeMode
    val isDamanKenoEnabled: Boolean get() = damanSuite.isDamanKenoEnabled
    val damanKenoPlayerWins: Boolean get() = damanSuite.damanKenoPlayerWins
    val damanKenoOutcomeMode: String get() = damanSuite.damanKenoOutcomeMode
    val isDaman7UpDownEnabled: Boolean get() = damanSuite.isDaman7UpDownEnabled
    val daman7UpDownPlayerWins: Boolean get() = damanSuite.daman7UpDownPlayerWins
    val daman7UpDownOutcomeMode: String get() = damanSuite.daman7UpDownOutcomeMode
    val isDamanJhandiMundaEnabled: Boolean get() = damanSuite.isDamanJhandiMundaEnabled
    val damanJhandiMundaPlayerWins: Boolean get() = damanSuite.damanJhandiMundaPlayerWins
    val damanJhandiMundaOutcomeMode: String get() = damanSuite.damanJhandiMundaOutcomeMode
    val isDamanCoinFlipEnabled: Boolean get() = damanSuite.isDamanCoinFlipEnabled
    val damanCoinFlipPlayerWins: Boolean get() = damanSuite.damanCoinFlipPlayerWins
    val damanCoinFlipOutcomeMode: String get() = damanSuite.damanCoinFlipOutcomeMode

    val isWinfixExchangeEnabled: Boolean get() = winfixSuite.isWinfixExchangeEnabled
    val winfixExchangePlayerWins: Boolean get() = winfixSuite.winfixExchangePlayerWins
    val winfixExchangeOutcomeMode: String get() = winfixSuite.winfixExchangeOutcomeMode
    val isWinfixAaaEnabled: Boolean get() = winfixSuite.isWinfixAaaEnabled
    val winfixAaaPlayerWins: Boolean get() = winfixSuite.winfixAaaPlayerWins
    val winfixAaaOutcomeMode: String get() = winfixSuite.winfixAaaOutcomeMode
    val isWinfix32CardsEnabled: Boolean get() = winfixSuite.isWinfix32CardsEnabled
    val winfix32CardsPlayerWins: Boolean get() = winfixSuite.winfix32CardsPlayerWins
    val winfix32CardsOutcomeMode: String get() = winfixSuite.winfix32CardsOutcomeMode
    val isWinfixTp2020Enabled: Boolean get() = winfixSuite.isWinfixTp2020Enabled
    val winfixTp2020PlayerWins: Boolean get() = winfixSuite.winfixTp2020PlayerWins
    val winfixTp2020OutcomeMode: String get() = winfixSuite.winfixTp2020OutcomeMode
    val isWinfixAndarBaharEnabled: Boolean get() = winfixSuite.isWinfixAndarBaharEnabled
    val winfixAndarBaharPlayerWins: Boolean get() = winfixSuite.winfixAndarBaharPlayerWins
    val winfixAndarBaharOutcomeMode: String get() = winfixSuite.winfixAndarBaharOutcomeMode
    val isWinfixLucky7Enabled: Boolean get() = winfixSuite.isWinfixLucky7Enabled
    val winfixLucky7PlayerWins: Boolean get() = winfixSuite.winfixLucky7PlayerWins
    val winfixLucky7OutcomeMode: String get() = winfixSuite.winfixLucky7OutcomeMode
    val isWinfixWorliMatkaEnabled: Boolean get() = winfixSuite.isWinfixWorliMatkaEnabled
    val winfixWorliMatkaPlayerWins: Boolean get() = winfixSuite.winfixWorliMatkaPlayerWins
    val winfixWorliMatkaOutcomeMode: String get() = winfixSuite.winfixWorliMatkaOutcomeMode
    val isWinfixBaccaratEnabled: Boolean get() = winfixSuite.isWinfixBaccaratEnabled
    val winfixBaccaratPlayerWins: Boolean get() = winfixSuite.winfixBaccaratPlayerWins
    val winfixBaccaratOutcomeMode: String get() = winfixSuite.winfixBaccaratOutcomeMode

    val isDragonGemsEnabled: Boolean get() = lotteryClub91Suite.isDragonGemsEnabled
    val dragonGemsPlayerWins: Boolean get() = lotteryClub91Suite.dragonGemsPlayerWins
    val dragonGemsOutcomeMode: String get() = lotteryClub91Suite.dragonGemsOutcomeMode
    val isVortexEnabled: Boolean get() = lotteryClub91Suite.isVortexEnabled
    val vortexPlayerWins: Boolean get() = lotteryClub91Suite.vortexPlayerWins
    val vortexOutcomeMode: String get() = lotteryClub91Suite.vortexOutcomeMode
    val isK3Enabled: Boolean get() = lotteryClub91Suite.isK3Enabled
    val k3PlayerWins: Boolean get() = lotteryClub91Suite.k3PlayerWins
    val k3OutcomeMode: String get() = lotteryClub91Suite.k3OutcomeMode
    val is5DEnabled: Boolean get() = lotteryClub91Suite.is5DEnabled
    val fiveDPlayerWins: Boolean get() = lotteryClub91Suite.fiveDPlayerWins
    val fiveDOutcomeMode: String get() = lotteryClub91Suite.fiveDOutcomeMode
    val isTrxWinEnabled: Boolean get() = lotteryClub91Suite.isTrxWinEnabled
    val trxWinPlayerWins: Boolean get() = lotteryClub91Suite.trxWinPlayerWins
    val trxWinOutcomeMode: String get() = lotteryClub91Suite.trxWinOutcomeMode
    val isMotoRacingEnabled: Boolean get() = lotteryClub91Suite.isMotoRacingEnabled
    val motoRacingPlayerWins: Boolean get() = lotteryClub91Suite.motoRacingPlayerWins
    val motoRacingOutcomeMode: String get() = lotteryClub91Suite.motoRacingOutcomeMode
    val isLimbo91Enabled: Boolean get() = lotteryClub91Suite.isLimbo91Enabled
    val limbo91PlayerWins: Boolean get() = lotteryClub91Suite.limbo91PlayerWins
    val limbo91OutcomeMode: String get() = lotteryClub91Suite.limbo91OutcomeMode
    val isPlinko91Enabled: Boolean get() = lotteryClub91Suite.isPlinko91Enabled
    val plinko91PlayerWins: Boolean get() = lotteryClub91Suite.plinko91PlayerWins
    val plinko91OutcomeMode: String get() = lotteryClub91Suite.plinko91OutcomeMode
    val isDice91Enabled: Boolean get() = lotteryClub91Suite.isDice91Enabled
    val dice91PlayerWins: Boolean get() = lotteryClub91Suite.dice91PlayerWins
    val dice91OutcomeMode: String get() = lotteryClub91Suite.dice91OutcomeMode
}

enum class AviatorProvider(
    val id: String,
    val brandName: String,
    val company: String,
    val themeColorHex: Long,
    val accentColorHex: Long,
    val flightSpeedFactor: Float,
    val description: String
) {
    SPRIBE(
        id = "spribe",
        brandName = "Spribe Aviator",
        company = "Spribe Gaming Ltd (Official)",
        themeColorHex = 0xFFE50914,
        accentColorHex = 0xFFFF5252,
        flightSpeedFactor = 1.0f,
        description = "The classic red propeller airplane with parabolic radar trajectory."
    ),
    TURBO_JETX(
        id = "jetx",
        brandName = "Turbo JetX",
        company = "SmartSoft / Turbo Games",
        themeColorHex = 0xFFFFB300,
        accentColorHex = 0xFFFFD54F,
        flightSpeedFactor = 1.15f,
        description = "Supersonic jet fighter with galaxy boost and cosmic stars."
    ),
    PRAGMATIC_SPACEMAN(
        id = "spaceman",
        brandName = "Pragmatic Spaceman",
        company = "Pragmatic Play Gaming",
        themeColorHex = 0xFF7C4DFF,
        accentColorHex = 0xFFB388FF,
        flightSpeedFactor = 0.95f,
        description = "Interstellar astronaut spacewalk soaring towards celestial planets."
    ),
    SMARTSOFT_BALLOON(
        id = "balloon",
        brandName = "SmartSoft Balloon X",
        company = "SmartSoft Gaming",
        themeColorHex = 0xFF00B0FF,
        accentColorHex = 0xFF80D8FF,
        flightSpeedFactor = 1.05f,
        description = "Rapid inflating hot-air balloon with high-altitude atmospheric multiplier."
    ),
    BET_CRASH(
        id = "betcrash",
        brandName = "1xBet / Bet365 Crash",
        company = "Global Sportsbook Engine",
        themeColorHex = 0xFF00E676,
        accentColorHex = 0xFF69F0AE,
        flightSpeedFactor = 1.2f,
        description = "High-octane rocket propulsion with hyper-speed cashout tables."
    ),
    EAGLE_CRASH(
        id = "eagle",
        brandName = "Eagle Aviator",
        company = "SkyKing / Royal Crash Engine",
        themeColorHex = 0xFFFF9100,
        accentColorHex = 0xFFFFD54F,
        flightSpeedFactor = 1.12f,
        description = "Soaring golden eagle across neon canyon peaks with live multiplier cashout."
    )
}

data class ProviderPublicState(
    val provider: AviatorProvider,
    val state: AviatorState = AviatorState.WAITING_BETS,
    val multiplier: Double = 1.00,
    val countdown: Int = 5,
    val targetCrash: Double = 2.10,
    val onlinePlayers: Int = 1436,
    val simulatedBets: List<LiveBet> = emptyList(),
    val activeBet1: Double? = null,
    val activeBet2: Double? = null,
    val wonAmount1: Double? = null,
    val wonAmount2: Double? = null,
    val cashoutMult1: Double? = null,
    val cashoutMult2: Double? = null,
    val queuedBet1: Double? = null,
    val queuedBet2: Double? = null,
    val autoCashout1: Double? = null,
    val autoCashout2: Double? = null,
    val serverSeedHash: String = "",
    val clientSeed: String = "",
    val nonce: Long = 1L,
    val revealedServerSeed: String? = null
)

data class AviatorLiveBetRecord(
    val betId: String,
    val userId: String,
    val userName: String,
    val userMobile: String,
    val amount: Double,
    val cashedOutMultiplier: Double? = null,
    val winAmount: Double = 0.0,
    val status: String = "ACTIVE", // "ACTIVE", "CASHED_OUT", "CRASHED", "LOST", "WON"
    val timestamp: Long = System.currentTimeMillis(),
    val isRealPlayer: Boolean = false,
    val gameName: String = "Spribe Aviator ✈️",
    val betDetails: String = "Live Bet",
    val autoCashoutTarget: Double? = null,
    val roundId: String = "",
    val userWalletMrp: Double = 0.0
)

data class EmailAlertLog(
    val id: String,
    val txnId: String,
    val type: String,
    val amount: Double,
    val playerName: String,
    val playerMobile: String,
    val recipients: String,
    val subject: String,
    val body: String,
    val deliveryStatus: String, // "SENT_AUTO", "GMAIL_APP_READY", "FAILED"
    val detailMessage: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class WhatsAppOtpLog(
    val id: String,
    val mobile: String,
    val purpose: String, // "LOGIN" | "SIGNUP"
    val otpCode: String = "****",
    val playerName: String = "",
    val messagePreview: String = "",
    val deliveryStatus: String = "NO_API_CONFIGURED", // "SENT_API", "SENT_AUTO", "NO_API_CONFIGURED", "FAILED"
    val detailMessage: String = "",
    val verified: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val channel: String = "WHATSAPP", // "WHATSAPP" | "GMAIL"
    val recipient: String = ""
)

data class PaymentRingtoneEvent(
    val eventId: String,
    val txnId: String,
    val userName: String,
    val userMobile: String,
    val amount: Double,
    val statusLabel: String,
    val isAdminSide: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

enum class InAppNotificationCategory(val label: String) {
    ALL("All"),
    WALLET("Wallet"),
    PROMO("Promos & VIP"),
    GAME("Games"),
    SECURITY("Alerts")
}

data class InAppNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val category: InAppNotificationCategory = InAppNotificationCategory.WALLET,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val badgeText: String = "LIVE",
    val targetRoute: String? = null
)

data class AdminCricketMarket(
    val id: String,
    val label: String,
    val marketType: String = "MATCH_WINNER", // "MATCH_WINNER", "TOSS", "SESSION_FANCY", "CUSTOM"
    val odds: Double = 1.90,
    val isSuspended: Boolean = false
)

data class AdminCricketMatch(
    val id: String,
    val league: String,
    val teamA: String,
    val teamB: String,
    val scoreA: String = "0/0 (0.0)",
    val scoreB: String = "Yet to bat",
    val status: String = "OPEN", // "OPEN", "LOCKED", "SETTLED"
    val winningMarketId: String = "",
    val winningMarketLabel: String = "",
    val markets: List<AdminCricketMarket> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CricketMatchBetRecord(
    val betId: String,
    val matchId: String,
    val matchTitle: String,
    val marketId: String,
    val marketLabel: String,
    val odds: Double,
    val amount: Double,
    val potentialWin: Double,
    val userId: String,
    val userName: String,
    val userMobile: String,
    val status: String = "OPEN", // "OPEN", "WON", "LOST", "REFUNDED"
    val payout: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class PlayerGameAlertEvent(
    val eventId: String,
    val userId: String,
    val userName: String,
    val userMobile: String,
    val gameName: String,
    val walletMrp: Double,
    val alertType: String = "ENTERED_GAME", // "ENTERED_GAME", "PLACED_BET"
    val amount: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

object AdminCricketMatchCodec {
    fun defaultMatches(): List<AdminCricketMatch> = listOf(
        AdminCricketMatch(
            id = "CRIC_IND_AUS",
            league = "T20 International • Live",
            teamA = "India",
            teamB = "Australia",
            scoreA = "168/3 (17.2)",
            scoreB = "Target 182",
            status = "OPEN",
            markets = listOf(
                AdminCricketMarket("opt_ind_win", "India Win", "MATCH_WINNER", 1.85),
                AdminCricketMarket("opt_aus_win", "Australia Win", "MATCH_WINNER", 2.10),
                AdminCricketMarket("opt_over_12", "Next Over 12+ Runs YES", "SESSION_FANCY", 2.20),
                AdminCricketMarket("opt_wicket_over", "Next Over Wicket YES", "SESSION_FANCY", 2.65)
            )
        ),
        AdminCricketMatch(
            id = "CRIC_MI_CSK",
            league = "IPL 2026 • El Clasico",
            teamA = "Mumbai Indians",
            teamB = "Chennai Super Kings",
            scoreA = "142/4 (15.0)",
            scoreB = "Yet to bat",
            status = "OPEN",
            markets = listOf(
                AdminCricketMarket("opt_mi_win", "Mumbai Indians Win", "MATCH_WINNER", 1.92),
                AdminCricketMarket("opt_csk_win", "CSK Win", "MATCH_WINNER", 1.98),
                AdminCricketMarket("opt_180_yes", "180+ Total Runs YES", "SESSION_FANCY", 2.05)
            )
        )
    )

    fun serialize(matches: List<AdminCricketMatch>): String {
        val arr = org.json.JSONArray()
        matches.forEach { m ->
            val obj = org.json.JSONObject().apply {
                put("id", m.id)
                put("league", m.league)
                put("teamA", m.teamA)
                put("teamB", m.teamB)
                put("scoreA", m.scoreA)
                put("scoreB", m.scoreB)
                put("status", m.status)
                put("winningMarketId", m.winningMarketId)
                put("winningMarketLabel", m.winningMarketLabel)
                put("updatedAtMs", m.updatedAtMs)
                val mArr = org.json.JSONArray()
                m.markets.forEach { opt ->
                    mArr.put(
                        org.json.JSONObject().apply {
                            put("id", opt.id)
                            put("label", opt.label)
                            put("marketType", opt.marketType)
                            put("odds", opt.odds)
                            put("isSuspended", opt.isSuspended)
                        }
                    )
                }
                put("markets", mArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(raw: String?): List<AdminCricketMatch>? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return try {
            val arr = org.json.JSONArray(trimmed)
            val result = mutableListOf<AdminCricketMatch>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().ifBlank { continue }
                val mArr = obj.optJSONArray("markets")
                val markets = mutableListOf<AdminCricketMarket>()
                if (mArr != null) {
                    for (j in 0 until mArr.length()) {
                        val mObj = mArr.optJSONObject(j) ?: continue
                        val optId = mObj.optString("id").trim().ifBlank { "opt_${i}_$j" }
                        val optLabel = mObj.optString("label").trim().ifBlank { continue }
                        markets.add(
                            AdminCricketMarket(
                                id = optId,
                                label = optLabel,
                                marketType = mObj.optString("marketType", "MATCH_WINNER").ifBlank { "MATCH_WINNER" },
                                odds = mObj.optDouble("odds", 1.90).coerceIn(1.05, 100.0),
                                isSuspended = mObj.optBoolean("isSuspended", false)
                            )
                        )
                    }
                }
                result.add(
                    AdminCricketMatch(
                        id = id,
                        league = obj.optString("league", "T20 Live"),
                        teamA = obj.optString("teamA", "Team A"),
                        teamB = obj.optString("teamB", "Team B"),
                        scoreA = obj.optString("scoreA", "0/0 (0.0)"),
                        scoreB = obj.optString("scoreB", "Yet to bat"),
                        status = obj.optString("status", "OPEN").ifBlank { "OPEN" },
                        winningMarketId = obj.optString("winningMarketId", ""),
                        winningMarketLabel = obj.optString("winningMarketLabel", ""),
                        markets = markets,
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
            result
        } catch (_: Exception) {
            null
        }
    }
}

