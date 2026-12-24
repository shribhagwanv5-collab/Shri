package com.example.model

enum class AviatorState {
    WAITING_BETS,
    FLYING,
    CRASHED
}

data class AviatorHistoryItem(
    val multiplier: Double,
    val isHot: Boolean = multiplier >= 2.0,
    val serverSeedHash: String = "",
    val revealedServerSeed: String = "",
    val clientSeed: String = "",
    val nonce: Long = 0L,
    val providerId: String = "spribe",
    val timestamp: Long = System.currentTimeMillis()
)

data class LiveBet(
    val username: String,
    val betAmount: Double,
    val cashOutMultiplier: Double? = null,
    val cashedOut: Boolean = false,
    val targetMultiplier: Double = 1.80
)

enum class ParityColor(val hex: Long) {
    GREEN(0xFF00E676),
    VIOLET(0xFF9C27B0),
    RED(0xFFFF3366)
}

data class ParityRoundResult(
    val periodId: String,
    val winningNumber: Int,
    val winningColors: List<ParityColor>,
    val totalPool: Double,
    val timestamp: Long = System.currentTimeMillis()
)

data class FiveDRoundResult(
    val periodId: String,
    val digits: List<Int>, // [A, B, C, D, E]
    val totalSum: Int = digits.sum(),
    val primaryDigit: Int = digits.firstOrNull() ?: 0,
    val isBig: Boolean = primaryDigit >= 5,
    val color: ParityColor = when (primaryDigit) {
        0, 5 -> ParityColor.VIOLET
        1, 3, 7, 9 -> ParityColor.GREEN
        else -> ParityColor.RED
    },
    val totalPool: Double = 55000.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class SpinSector(
    val id: Int,
    val label: String,
    val multiplier: Double,
    val colorHex: Long
)

enum class PlayerRole(val abbreviation: String) {
    BATSMAN("BAT"),
    BOWLER("BOWL"),
    ALL_ROUNDER("AR"),
    WICKET_KEEPER("WK")
}

data class CricketPlayer(
    val id: String,
    val name: String,
    val team: String,
    val role: PlayerRole,
    val credits: Double,
    val points: Int,
    val selectedByPercent: Int
)

data class FantasyContest(
    val id: String,
    val title: String,
    val matchTitle: String,
    val entryFee: Double,
    val prizePool: Double,
    val firstPrize: Double,
    val totalSpots: Int,
    val filledSpots: Int,
    val maxWinnersPercent: Int
)

data class FantasyTeam(
    val contestId: String,
    val selectedPlayerIds: List<String>,
    val captainId: String,
    val viceCaptainId: String,
    val totalPoints: Int = 0,
    val currentRank: Int = 1
)

enum class GameCategory(val title: String) {
    AVIATOR("Aviator Crash"),
    COLOR_PARITY("Color Prediction"),
    GANESH_SPIN("51CLUB Spin"),
    FANTASY_CRICKET("Fantasy Cricket")
}

enum class TransactionType(val title: String) {
    DEPOSIT("Deposit Recharge"),
    WITHDRAWAL("Payout Withdrawal"),
    GAME_BET("Game Bet"),
    GAME_WIN("Game Winnings"),
    BONUS_CREDIT("Bonus Cashback"),
    ADMIN_CREDIT("Admin Wallet Credit"),
    ADMIN_DEBIT("Admin Wallet Debit"),
    ADMIN_BALANCE_ADJUST("Admin Balance Adjustment"),
    MOBILE_RECHARGE("Mobile Recharge")
}

enum class TransactionStatus(val label: String, val colorHex: Long) {
    PENDING("Awaiting Approval", 0xFFFF9800),
    APPROVED("Success", 0xFF00E676),
    REJECTED("Rejected", 0xFFFF3366)
}

data class TransactionRecord(
    val id: String,
    val userName: String,
    val userMobile: String,
    val type: TransactionType,
    val amount: Double,
    val status: TransactionStatus,
    val paymentMethod: String,
    val utrNumber: String = "",
    val txnHash: String = "",
    val remarks: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val bankAccountNumber: String = "",
    val bankIfsc: String = "",
    val bankHolderName: String = "",
    val upiId: String = "",
    val receiptImageBase64: String = "",
    val gstCharge: Double = 0.0,
    val netPayout: Double = 0.0,
    val agentRemark: String = ""
)
