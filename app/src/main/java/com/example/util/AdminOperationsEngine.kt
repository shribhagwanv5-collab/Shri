package com.example.util

import com.example.model.RtpAndRiskConfig
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.User
import java.util.Calendar
import kotlin.math.max

enum class ReportTimeframe(val label: String) {
    TODAY("Today"),
    DAYS_7("7 Days"),
    DAYS_30("30 Days"),
    ALL("All Time")
}

enum class FraudSeverity(val label: String, val sortOrder: Int) {
    CRITICAL("CRITICAL", 0),
    HIGH("HIGH", 1),
    MEDIUM("MEDIUM", 2)
}

data class RiskSnapshot(
    val totalPlayers: Int,
    val frozenPlayers: Int,
    val totalWalletLiability: Double,
    val depositWalletLiability: Double,
    val winningsWalletLiability: Double,
    val bonusWalletLiability: Double,
    val approvedDepositsTotal: Double,
    val approvedWithdrawalsTotal: Double,
    val pendingWithdrawalExposure: Double,
    val pendingWithdrawalCount: Int,
    val pendingDepositAmount: Double,
    val pendingDepositCount: Int,
    val maxSinglePendingWithdrawal: Double,
    val netHouseCashflow: Double,
    val liquidityCoverageRatio: Double, // netCashflow / max(1, totalWalletLiability)
    val riskLevelLabel: String // "LOW", "MODERATE", "HIGH"
)

data class FraudAlert(
    val id: String,
    val severity: FraudSeverity,
    val category: String,
    val title: String,
    val description: String,
    val userMobile: String,
    val playerName: String,
    val amount: Double = 0.0,
    val isAlreadyFrozen: Boolean = false
)

data class GamePerformanceRow(
    val gameName: String,
    val rounds: Int,
    val totalBet: Double,
    val totalWon: Double,
    val realizedRtpPct: Double,
    val houseProfit: Double
)

data class FinancialReportSnapshot(
    val timeframe: ReportTimeframe,
    val approvedDeposits: Double,
    val approvedWithdrawals: Double,
    val pendingDeposits: Double,
    val pendingWithdrawals: Double,
    val totalGstCollected: Double,
    val netCashflow: Double,
    val totalBets: Double,
    val totalWinningsPaid: Double,
    val grossGamingRevenue: Double,
    val realizedRtpPct: Double,
    val targetRtpPct: Double,
    val betCount: Int,
    val winCount: Int,
    val gameBreakdown: List<GamePerformanceRow>
)

/**
 * Pure Kotlin analytics engine computing live Risk Management, Fraud Detection,
 * and Financial Reports directly from real repository users & transactions.
 */
object AdminOperationsEngine {

    private fun startOfTimeframeMs(timeframe: ReportTimeframe, nowMs: Long = System.currentTimeMillis()): Long {
        if (timeframe == ReportTimeframe.ALL) return 0L
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (timeframe) {
            ReportTimeframe.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            ReportTimeframe.DAYS_7 -> cal.add(Calendar.DAY_OF_YEAR, -7)
            ReportTimeframe.DAYS_30 -> cal.add(Calendar.DAY_OF_YEAR, -30)
            ReportTimeframe.ALL -> Unit
        }
        return cal.timeInMillis
    }

    fun resolveGameLabel(txn: TransactionRecord): String {
        val text = "${txn.paymentMethod} ${txn.remarks}"
        return when {
            text.contains("Hot Cricket", true) -> "Hot Cricket"
            text.contains("TrainX", true) -> "TrainX"
            text.contains("CarX", true) -> "CarX"
            text.contains("Aviator", true) -> "Aviator"
            text.contains("Color", true) || text.contains("Parity", true) -> "Color Parity"
            text.contains("Wingo", true) || text.contains("Big Small", true) -> "WinGo / Big Small"
            text.contains("Teen Patti", true) -> "Teen Patti"
            text.contains("Dragon", true) || text.contains("Tiger", true) -> "Dragon Tiger"
            text.contains("Roulette", true) -> "Roulette"
            text.contains("Mines", true) -> "Mines"
            text.contains("Mine Island", true) -> "Mine Island"
            text.contains("Chicken", true) -> "Chicken Road"
            text.contains("Balloon", true) -> "Balloon X"
            text.contains("Ludo", true) -> "Ludo 1v1"
            text.contains("Cricket", true) || text.contains("Fantasy", true) -> "Cricket / Fantasy"
            text.contains("Fruit", true) -> "Lucky Fruits"
            text.contains("Spin", true) || text.contains("Rollx", true) -> "Spin & Rollx"
            text.contains("Casino", true) -> "Live Casino"
            else -> txn.paymentMethod.ifBlank { "Arcade Games" }.take(24)
        }
    }

    fun computeRiskSnapshot(
        users: List<User>,
        transactions: List<TransactionRecord>,
        config: RtpAndRiskConfig
    ): RiskSnapshot {
        val depositWallet = users.sumOf { it.wallet.depositBalance.coerceAtLeast(0.0) }
        val winningsWallet = users.sumOf { it.wallet.winningsBalance.coerceAtLeast(0.0) }
        val bonusWallet = users.sumOf { it.wallet.bonusBalance.coerceAtLeast(0.0) }
        val totalLiability = depositWallet + winningsWallet + bonusWallet

        val approvedDeposits = transactions
            .filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val approvedWithdrawals = transactions
            .filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount.coerceAtLeast(0.0) }

        val pendingWithdrawals = transactions.filter {
            it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.PENDING
        }
        val pendingDeposits = transactions.filter {
            it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.PENDING
        }

        val pendingWithdrawAmt = pendingWithdrawals.sumOf { it.amount.coerceAtLeast(0.0) }
        val maxSinglePending = pendingWithdrawals.maxOfOrNull { it.amount } ?: 0.0
        val pendingDepAmt = pendingDeposits.sumOf { it.amount.coerceAtLeast(0.0) }
        val netCashflow = approvedDeposits - approvedWithdrawals
        val coverage = if (totalLiability <= 0.01) 1.0 else (netCashflow / max(1.0, totalLiability))

        val riskLevel = when {
            pendingWithdrawals.size >= config.maxPendingWithdrawalsAlertCount ||
                maxSinglePending >= config.highWithdrawalAlertAmount * 2.0 ||
                (totalLiability > 0.0 && pendingWithdrawAmt > approvedDeposits && approvedDeposits > 0.0) -> "HIGH"
            pendingWithdrawals.isNotEmpty() && maxSinglePending >= config.highWithdrawalAlertAmount ||
                (totalLiability > 10_000.0 && coverage < 0.25) -> "MODERATE"
            else -> "LOW"
        }

        return RiskSnapshot(
            totalPlayers = users.size,
            frozenPlayers = users.count { it.isFrozen },
            totalWalletLiability = totalLiability,
            depositWalletLiability = depositWallet,
            winningsWalletLiability = winningsWallet,
            bonusWalletLiability = bonusWallet,
            approvedDepositsTotal = approvedDeposits,
            approvedWithdrawalsTotal = approvedWithdrawals,
            pendingWithdrawalExposure = pendingWithdrawAmt,
            pendingWithdrawalCount = pendingWithdrawals.size,
            pendingDepositAmount = pendingDepAmt,
            pendingDepositCount = pendingDeposits.size,
            maxSinglePendingWithdrawal = maxSinglePending,
            netHouseCashflow = netCashflow,
            liquidityCoverageRatio = coverage,
            riskLevelLabel = riskLevel
        )
    }

    fun detectFraudAlerts(
        users: List<User>,
        transactions: List<TransactionRecord>,
        config: RtpAndRiskConfig
    ): List<FraudAlert> {
        val alerts = mutableListOf<FraudAlert>()
        val usersByMobile = users.associateBy { it.mobileNumber.trim() }

        // 1. Duplicate UTR reuse across deposit records
        val utrGroups = transactions
            .filter { it.type == TransactionType.DEPOSIT && it.utrNumber.trim().length >= 6 }
            .groupBy { it.utrNumber.trim().uppercase() }
            .filter { it.value.size > 1 }
        utrGroups.forEach { (utr, group) ->
            val first = group.first()
            val frozen = usersByMobile[first.userMobile.trim()]?.isFrozen == true
            val distinctUsers = group.map { it.userMobile }.distinct()
            alerts.add(
                FraudAlert(
                    id = "DUP_UTR_$utr",
                    severity = FraudSeverity.CRITICAL,
                    category = "DUPLICATE_UTR",
                    title = "Duplicate UTR Detected ($utr)",
                    description = "Used ${group.size} times across ${distinctUsers.size} account(s). Total claimed: ₹${String.format("%.0f", group.sumOf { it.amount })}.",
                    userMobile = first.userMobile,
                    playerName = first.userName.ifBlank { first.userMobile },
                    amount = group.sumOf { it.amount },
                    isAlreadyFrozen = frozen
                )
            )
        }

        // 2. Multi-account Bank Account or UPI collision
        val bankGroups = users
            .filter { it.savedBank.accountNumber.trim().length >= 8 }
            .groupBy { it.savedBank.accountNumber.trim() }
            .filter { (_, list) -> list.map { it.mobileNumber }.distinct().size > 1 }
        bankGroups.forEach { (acc, list) ->
            val first = list.first()
            alerts.add(
                FraudAlert(
                    id = "MULTI_BANK_${acc.takeLast(6)}",
                    severity = FraudSeverity.HIGH,
                    category = "MULTI_ACCOUNT_PAYOUT",
                    title = "Shared Bank A/C (•••${acc.takeLast(4)})",
                    description = "Same bank account linked to ${list.size} players: ${list.joinToString(", ") { it.mobileNumber }}.",
                    userMobile = first.mobileNumber,
                    playerName = first.name,
                    isAlreadyFrozen = list.all { it.isFrozen }
                )
            )
        }

        val upiGroups = users
            .filter { it.savedBank.upiId.trim().contains("@") }
            .groupBy { it.savedBank.upiId.trim().lowercase() }
            .filter { (_, list) -> list.map { it.mobileNumber }.distinct().size > 1 }
        upiGroups.forEach { (upi, list) ->
            val first = list.first()
            alerts.add(
                FraudAlert(
                    id = "MULTI_UPI_${upi.hashCode()}",
                    severity = FraudSeverity.HIGH,
                    category = "MULTI_ACCOUNT_UPI",
                    title = "Shared UPI ID ($upi)",
                    description = "Linked across ${list.size} accounts: ${list.joinToString(", ") { it.mobileNumber }}.",
                    userMobile = first.mobileNumber,
                    playerName = first.name,
                    isAlreadyFrozen = list.all { it.isFrozen }
                )
            )
        }

        // 3. Abnormal Win-to-Bet Ratio per player
        val betsByUser = transactions.filter { it.type == TransactionType.GAME_BET }.groupBy { it.userMobile.trim() }
        val winsByUser = transactions.filter { it.type == TransactionType.GAME_WIN }.groupBy { it.userMobile.trim() }
        betsByUser.forEach { (mobile, userBets) ->
            val totalBet = userBets.sumOf { it.amount.coerceAtLeast(0.0) }
            if (totalBet >= 1000.0) {
                val totalWin = winsByUser[mobile]?.sumOf { it.amount.coerceAtLeast(0.0) } ?: 0.0
                val ratio = totalWin / totalBet
                if (ratio >= config.abnormalWinRatioThreshold) {
                    val user = usersByMobile[mobile]
                    alerts.add(
                        FraudAlert(
                            id = "HIGH_RTP_$mobile",
                            severity = FraudSeverity.HIGH,
                            category = "ABNORMAL_WIN_RATIO",
                            title = "High Win Ratio (${String.format("%.0f", ratio * 100)}%)",
                            description = "Staked ₹${String.format("%.0f", totalBet)} vs Won ₹${String.format("%.0f", totalWin)} (Threshold: ${String.format("%.0f", config.abnormalWinRatioThreshold * 100)}%).",
                            userMobile = mobile,
                            playerName = user?.name ?: userBets.first().userName,
                            amount = totalWin - totalBet,
                            isAlreadyFrozen = user?.isFrozen == true
                        )
                    )
                }
            }
        }

        // 4. High-value pending withdrawals or deposits exceeding thresholds
        transactions
            .filter {
                it.type == TransactionType.WITHDRAWAL &&
                    it.status == TransactionStatus.PENDING &&
                    it.amount >= config.highWithdrawalAlertAmount
            }
            .forEach { txn ->
                val user = usersByMobile[txn.userMobile.trim()]
                alerts.add(
                    FraudAlert(
                        id = "HIGH_WTH_${txn.id}",
                        severity = FraudSeverity.MEDIUM,
                        category = "HIGH_VALUE_WITHDRAWAL",
                        title = "High Withdrawal Pending (₹${String.format("%.0f", txn.amount)})",
                        description = "Pending payout ${txn.id} exceeds alert limit ₹${String.format("%.0f", config.highWithdrawalAlertAmount)}.",
                        userMobile = txn.userMobile,
                        playerName = user?.name ?: txn.userName,
                        amount = txn.amount,
                        isAlreadyFrozen = user?.isFrozen == true
                    )
                )
            }

        transactions
            .filter {
                it.type == TransactionType.DEPOSIT &&
                    it.status != TransactionStatus.REJECTED &&
                    it.amount >= config.highDepositAlertAmount
            }
            .forEach { txn ->
                val user = usersByMobile[txn.userMobile.trim()]
                alerts.add(
                    FraudAlert(
                        id = "HIGH_DEP_${txn.id}",
                        severity = FraudSeverity.MEDIUM,
                        category = "HIGH_VALUE_DEPOSIT",
                        title = "High Deposit Alert (₹${String.format("%.0f", txn.amount)})",
                        description = "Deposit ${txn.id} exceeds threshold ₹${String.format("%.0f", config.highDepositAlertAmount)}.",
                        userMobile = txn.userMobile,
                        playerName = user?.name ?: txn.userName,
                        amount = txn.amount,
                        isAlreadyFrozen = user?.isFrozen == true
                    )
                )
            }

        // 5. Repeated rejected deposits/withdrawals (potential abuse)
        transactions
            .filter {
                (it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL) &&
                    it.status == TransactionStatus.REJECTED
            }
            .groupBy { it.userMobile.trim() }
            .filter { it.value.size >= 3 }
            .forEach { (mobile, list) ->
                val user = usersByMobile[mobile]
                alerts.add(
                    FraudAlert(
                        id = "REJ_BURST_$mobile",
                        severity = FraudSeverity.MEDIUM,
                        category = "REPEATED_REJECTIONS",
                        title = "${list.size} Rejected Transactions",
                        description = "Account has multiple rejected deposit/withdrawal attempts. Verify bank/UTR history.",
                        userMobile = mobile,
                        playerName = user?.name ?: list.first().userName,
                        amount = list.sumOf { it.amount },
                        isAlreadyFrozen = user?.isFrozen == true
                    )
                )
            }

        return alerts.sortedWith(compareBy<FraudAlert> { it.severity.sortOrder }.thenByDescending { it.amount })
    }

    fun computeFinancialReport(
        transactions: List<TransactionRecord>,
        timeframe: ReportTimeframe,
        targetRtpPct: Double,
        nowMs: Long = System.currentTimeMillis()
    ): FinancialReportSnapshot {
        val cutoff = startOfTimeframeMs(timeframe, nowMs)
        val scoped = if (cutoff == 0L) transactions else transactions.filter { it.timestamp >= cutoff }

        val approvedDeposits = scoped
            .filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val approvedWithdrawals = scoped
            .filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val pendingDeposits = scoped
            .filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.PENDING }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val pendingWithdrawals = scoped
            .filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.PENDING }
            .sumOf { it.amount.coerceAtLeast(0.0) }
        val gstCollected = scoped
            .filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
            .sumOf { it.gstCharge.coerceAtLeast(0.0) }

        val bets = scoped.filter { it.type == TransactionType.GAME_BET }
        val wins = scoped.filter { it.type == TransactionType.GAME_WIN }
        val totalBets = bets.sumOf { it.amount.coerceAtLeast(0.0) }
        val totalWins = wins.sumOf { it.amount.coerceAtLeast(0.0) }
        val ggr = totalBets - totalWins
        val realizedRtp = if (totalBets <= 0.01) 0.0 else (totalWins / totalBets) * 100.0

        val gameGroups = (bets + wins).groupBy { resolveGameLabel(it) }
        val breakdown = gameGroups.map { (name, items) ->
            val gBets = items.filter { it.type == TransactionType.GAME_BET }
            val gWins = items.filter { it.type == TransactionType.GAME_WIN }
            val sumBet = gBets.sumOf { it.amount.coerceAtLeast(0.0) }
            val sumWin = gWins.sumOf { it.amount.coerceAtLeast(0.0) }
            val rtp = if (sumBet <= 0.01) 0.0 else (sumWin / sumBet) * 100.0
            GamePerformanceRow(
                gameName = name,
                rounds = gBets.size.coerceAtLeast(gWins.size),
                totalBet = sumBet,
                totalWon = sumWin,
                realizedRtpPct = rtp,
                houseProfit = sumBet - sumWin
            )
        }.sortedByDescending { it.totalBet }

        return FinancialReportSnapshot(
            timeframe = timeframe,
            approvedDeposits = approvedDeposits,
            approvedWithdrawals = approvedWithdrawals,
            pendingDeposits = pendingDeposits,
            pendingWithdrawals = pendingWithdrawals,
            totalGstCollected = gstCollected,
            netCashflow = approvedDeposits - approvedWithdrawals,
            totalBets = totalBets,
            totalWinningsPaid = totalWins,
            grossGamingRevenue = ggr,
            realizedRtpPct = realizedRtp,
            targetRtpPct = targetRtpPct,
            betCount = bets.size,
            winCount = wins.size,
            gameBreakdown = breakdown
        )
    }
}
