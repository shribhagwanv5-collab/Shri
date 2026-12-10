package com.example.model

enum class VipTier(val label: String, val bonusPercentage: Double, val badgeColorHex: Long) {
    BRONZE("Bronze Tier", 0.0, 0xFFCD7F32),
    SILVER("Silver Tier", 2.0, 0xFFC0C0C0),
    GOLD("Gold Tier", 5.0, 0xFFFFD700),
    PLATINUM("Platinum Tier", 8.0, 0xFFE5E4E2),
    DIAMOND("Diamond Tier", 12.0, 0xFF00E5FF)
}

enum class KycStatus(val label: String, val colorHex: Long) {
    NOT_SUBMITTED("Not Verified", 0xFF9E9E9E),
    PENDING_VERIFICATION("Pending Approval", 0xFFFF9800),
    VERIFIED("Verified", 0xFF00E676),
    REJECTED("Rejected", 0xFFFF3366)
}

data class Wallet(
    val depositBalance: Double = 0.0,
    val winningsBalance: Double = 0.0,
    val bonusBalance: Double = 0.0
) {
    val totalBalance: Double
        get() {
            val dep = if (depositBalance.isFinite() && depositBalance >= 0.0) depositBalance.coerceAtMost(10_000_000.0) else 0.0
            val win = if (winningsBalance.isFinite() && winningsBalance >= 0.0) winningsBalance.coerceAtMost(10_000_000.0) else 0.0
            val bon = if (bonusBalance.isFinite() && bonusBalance >= 0.0) bonusBalance.coerceAtMost(10_000_000.0) else 0.0
            return dep + win + bon
        }
    val withdrawableBalance: Double
        get() = if (winningsBalance.isFinite() && winningsBalance >= 0.0) winningsBalance.coerceAtMost(10_000_000.0) else 0.0
}

data class SavedBankAccount(
    val accountNumber: String = "",
    val ifscCode: String = "",
    val holderName: String = "",
    val bankName: String = "",
    val upiId: String = ""
) {
    val isConfigured: Boolean get() = accountNumber.isNotBlank() || upiId.isNotBlank()
}

data class User(
    val id: String = "USR-7821",
    val name: String = "51CLUB VIP Member",
    val mobileNumber: String = "9876543210",
    val securityPin: String = "1234",
    val wallet: Wallet = Wallet(depositBalance = 0.0, winningsBalance = 0.0, bonusBalance = 0.0),
    val vipTier: VipTier = VipTier.BRONZE,
    val kycStatus: KycStatus = KycStatus.NOT_SUBMITTED,
    val isFrozen: Boolean = false,
    val freezeReason: String = "",
    val isOtpVerified: Boolean = true,
    val totalGamesPlayed: Int = 0,
    val winStreak: Int = 0,
    val totalWonAmount: Double = 0.0,
    val totalLostAmount: Double = 0.0,
    val deviceId: String = "ANDR-SECURE-982",
    val registeredDate: String = "2026-10-24",
    val referralCode: String = "CLUB7821",
    val totalReferrals: Int = 0,
    val referralEarnings: Double = 0.0,
    val referredBy: String = "",
    val savedBank: SavedBankAccount = SavedBankAccount(),
    val email: String = "",
    val emailAlertsEnabled: Boolean = true,
    val safeVaultBalance: Double = 0.0,
    val safeLastInterestAt: Long = 0L,
    val dailyCheckInStreak: Int = 0,
    val lastCheckInDate: String = "",
    val dailyDepositLimit: Double = 0.0,
    val avatarId: String = "vip_queen",
    val customAvatarBase64: String = "",
    val kycFullName: String = "",
    val kycPanNumber: String = "",
    val kycAadhaarNumber: String = "",
    val kycSubmittedAt: Long = 0L,
    val kycRemarks: String = "",
    val isInBackground: Boolean = false,
    val backgroundedAtMs: Long = 0L,
    val lastActiveAtMs: Long = 0L,
    val waitingStartedAtMs: Long = 0L,
    val lastBetAtMs: Long = 0L,
    val currentScreenLabel: String = ""
)
