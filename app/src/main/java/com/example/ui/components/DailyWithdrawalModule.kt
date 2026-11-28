package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CryptoDualCurrencyFormatter
import com.example.model.CryptoInvestmentPosition
import com.example.model.CryptoRoiCalculator
import com.example.model.DisplayCurrencyMode
import com.example.model.TransactionRecord
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DailyWithdrawalModuleTab(
    activePositions: List<CryptoInvestmentPosition>,
    withdrawableWalletBalance: Double,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    liveNowMs: Long,
    dailyWithdrawTransactions: List<TransactionRecord>,
    onWithdrawDailyPosition: (String) -> Unit,
    onWithdrawAllToday: () -> Unit,
    onNavigateToPlans: () -> Unit,
    onNavigateToBankPayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember(liveNowMs / 60_000L) { CryptoRoiCalculator.todayDateKey(liveNowMs) }
    val countdownHms = remember(liveNowMs) {
        CryptoRoiCalculator.formatCountdownHms(CryptoRoiCalculator.millisUntilNextDay(liveNowMs))
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val eligibleToday = remember(activePositions, todayKey) {
        activePositions.filter { it.canWithdrawDailyToday(todayKey) }
    }
    val totalDailyRateInr = remember(activePositions) {
        activePositions.sumOf { it.exactDailyAccrualInr }
    }
    val totalHourlyRateInr = remember(activePositions) {
        activePositions.sumOf { it.hourlyYieldInr }
    }
    val totalHourlyCreditedInr = remember(activePositions) {
        activePositions.sumOf { it.totalHourlyCreditedInr }
    }
    val totalHourlyCreditsCount = remember(activePositions) {
        activePositions.sumOf { it.hourlyCreditsCount }
    }
    val nextHourCountdown = remember(activePositions, liveNowMs) {
        val nextMs = activePositions
            .filter { it.isActive && it.remainingHourlyCredits > 0 && !it.isMatured(liveNowMs) }
            .minOfOrNull { it.millisUntilNextHourCredit(liveNowMs) }
            ?: 0L
        CryptoRoiCalculator.formatCountdownHms(nextMs)
    }
    val totalAvailableTodayInr = remember(eligibleToday) {
        eligibleToday.sumOf { it.exactDailyAccrualInr }
    }
    val totalClaimedAllTimeInr = remember(activePositions) {
        activePositions.sumOf { it.totalClaimedInr }
    }
    val hourlyProfitTxns = remember(dailyWithdrawTransactions) {
        dailyWithdrawTransactions.filter {
            it.paymentMethod.contains("Hourly Auto-Profit", ignoreCase = true) ||
                it.remarks.contains("Hour #", ignoreCase = true) ||
                it.remarks.contains("Hourly", ignoreCase = true)
        }.sortedByDescending { it.timestamp }
    }
    val manualDailyWithdrawTxns = remember(dailyWithdrawTransactions) {
        dailyWithdrawTransactions.filter {
            !it.paymentMethod.contains("Hourly Auto-Profit", ignoreCase = true) &&
                !it.remarks.contains("Hour #", ignoreCase = true) &&
                !it.remarks.contains("Hourly Daily Profit", ignoreCase = true)
        }.sortedByDescending { it.timestamp }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("daily_withdrawal_module_list"),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Summary Card for Daily Withdrawal Module
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.3.dp, LuxuryBrushes.goldBezelHorizontal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_withdrawal_summary_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(LuxuryBrushes.velvetWalletGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAILY ACCRUAL WITHDRAWAL MODULE",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = "Withdraw Daily Plan Earnings Anytime",
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Reset: $countdownHms",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AVAILABLE TO WITHDRAW TODAY", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalAvailableTodayInr)}",
                                color = if (totalAvailableTodayInr > 0.0) NeonGreen else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(totalAvailableTodayInr, usdtRateInr))} USDT • ${eligibleToday.size}/${activePositions.size} Plans Ready",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Daily Accrual Rate", color = TextSecondary, fontSize = 9.5.sp)
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalDailyRateInr)}/day",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Total Claimed: ₹${String.format(Locale.US, "%.2f", totalClaimedAllTimeInr)}",
                                color = EmeraldAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        color = DarkBackground.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Withdrawable Cash Wallet", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = CryptoDualCurrencyFormatter.formatDualLine(withdrawableWalletBalance, usdtRateInr, currencyMode),
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp
                                )
                            }
                            TextButton(
                                onClick = onNavigateToBankPayout,
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("daily_module_bank_payout_btn")
                            ) {
                                Text("Bank/UPI Payout →", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }
                    }

                    if (eligibleToday.isNotEmpty()) {
                        Button(
                            onClick = onWithdrawAllToday,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("daily_withdraw_all_today_btn")
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "WITHDRAW ALL TODAY'S ₹${String.format(Locale.US, "%.2f", totalAvailableTodayInr)}",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (activePositions.isNotEmpty()) {
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Aaj ke sabhi plans ka Daily Withdrawal ho chuka hai • Next in $countdownHms",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hourly Auto-Credit Live Engine Card
        item {
            Surface(
                color = EmeraldVelvetSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, EmeraldAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hourly_auto_credit_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AUTO HOURLY PROFIT CREDIT (हर घंटे)",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "Adds Daily ÷ 24 every hour directly to your account",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (activePositions.isNotEmpty()) "AUTO ON • $nextHourCountdown" else "STANDBY",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Hourly Auto-Credit Rate", color = TextSecondary, fontSize = 9.5.sp)
                            Text(
                                text = "+₹${String.format(Locale.US, "%.2f", totalHourlyRateInr)} / hour",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Auto-Credited", color = TextSecondary, fontSize = 9.5.sp)
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalHourlyCreditedInr)} ($totalHourlyCreditsCount hrs)",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.5.sp
                            )
                        }
                    }

                    Text(
                        text = "Har 1 ghante aapke active plan ka hourly profit automatically Withdrawable Cash Balance me add hota rehta hai — validity poori hone ka intezaar kiye bina.",
                        color = GoldLight,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACTIVE PLAN DAILY PAYOUTS (${activePositions.size})",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                TextButton(onClick = onNavigateToPlans, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("+ Buy Plan", color = EmeraldAccent, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }

        if (activePositions.isEmpty()) {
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
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.EventAvailable, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(38.dp))
                        Text("No Active Plans for Daily Withdrawal", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "Koi bhi Normal, VIP, 60-Day, 90-Day ya Daily Plan (₹2,900 – ₹9,500) buy karein aur roz apna Daily Accrual withdraw karein.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onNavigateToPlans,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Browse Plans", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            items(activePositions, key = { it.id }) { pos ->
                val coin = pos.coin
                val accent = Color(coin.accentColorHex)
                val dailyAccrual = pos.exactDailyAccrualInr
                val dailyUsdt = CryptoDualCurrencyFormatter.usdtFromInr(dailyAccrual, usdtRateInr)
                val canWithdrawToday = pos.canWithdrawDailyToday(todayKey)
                val remDays = pos.remainingDays(liveNowMs)
                val isMatured = pos.isMatured(liveNowMs)
                val maturityStr = remember(pos.maturityAtMs) { dateFmt.format(Date(pos.maturityAtMs)) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(15.dp),
                    border = BorderStroke(1.1.dp, if (canWithdrawToday) NeonGreen.copy(alpha = 0.6f) else accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_withdraw_plan_card_${pos.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(coin.symbol, color = accent, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = pos.planName.ifBlank { coin.displayName },
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = "Principal: ₹${pos.principalInr.toInt()} • ${String.format(Locale.US, "%.1f", pos.monthlyReturnPct)}%/Mo • ${pos.effectiveDurationDays}D",
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                            Surface(
                                color = if (canWithdrawToday) NeonGreen.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (canWithdrawToday) "READY TODAY" else if (pos.remainingDailyClaims <= 0) "COMPLETED" else "CLAIMED TODAY",
                                    color = if (canWithdrawToday) NeonGreen else GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Calculation & Days Claimed Breakdown
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Daily / Hourly Accrual", color = TextSecondary, fontSize = 10.sp)
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", dailyAccrual)} / day",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "+₹${String.format(Locale.US, "%.2f", pos.hourlyYieldInr)}/hr Auto • ${String.format(Locale.US, "%.2f", dailyUsdt)} USDT/day",
                                        color = GoldLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val planNextHr = CryptoRoiCalculator.formatCountdownHms(pos.millisUntilNextHourCredit(liveNowMs))
                                    Text("Auto-Added: ${pos.hourlyCreditsCount} hrs", color = EmeraldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Next Hour: $planNextHr",
                                        color = GoldCream,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = if (isMatured) "Validity Complete" else "Principal Locked (${remDays}D • $maturityStr)",
                                        color = if (isMatured) EmeraldAccent else TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }
                        }

                        Button(
                            enabled = canWithdrawToday,
                            onClick = { onWithdrawDailyPosition(pos.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                disabledContainerColor = DarkCardSurface
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("daily_withdraw_btn_${pos.id}")
                        ) {
                            Icon(
                                imageVector = if (canWithdrawToday) Icons.Default.CurrencyRupee else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (canWithdrawToday) DarkBackground else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    canWithdrawToday -> "WITHDRAW TODAY'S ₹${String.format(Locale.US, "%.2f", dailyAccrual)}"
                                    pos.remainingDailyClaims <= 0 -> "ALL ${pos.effectiveDurationDays} DAILY PAYOUTS COMPLETED"
                                    else -> "WITHDRAWN TODAY • NEXT IN $countdownHms"
                                },
                                color = if (canWithdrawToday) DarkBackground else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (hourlyProfitTxns.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HOURLY PROFIT HISTORY (${hourlyProfitTxns.size} HRS)",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp
                    )
                    Text(
                        text = "हर घंटे का प्रॉफिट रिकॉर्ड",
                        color = GoldLight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(hourlyProfitTxns.take(48), key = { it.id }) { txn ->
                val usdtAmt = CryptoDualCurrencyFormatter.usdtFromInr(txn.amount, usdtRateInr)
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hourly_profit_history_row_${txn.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(txn.remarks, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text(timeFmt.format(Date(txn.timestamp)), color = TextSecondary, fontSize = 9.5.sp)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+₹${String.format(Locale.US, "%.2f", txn.amount)}",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.3f", usdtAmt)} USDT",
                                color = GoldLight,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                }
            }
        }

        if (manualDailyWithdrawTxns.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT DAILY WITHDRAWALS (${manualDailyWithdrawTxns.size})",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
            items(manualDailyWithdrawTxns.take(12), key = { it.id }) { txn ->
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(txn.remarks, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(timeFmt.format(Date(txn.timestamp)), color = TextSecondary, fontSize = 9.5.sp)
                        }
                        Text(
                            text = "+₹${String.format(Locale.US, "%.2f", txn.amount)}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
