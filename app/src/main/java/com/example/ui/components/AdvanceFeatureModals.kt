package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.User
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LiveNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val badge: String,
    val accentColor: Color
)

fun buildLiveNotificationItems(
    user: User?,
    adminConfig: AdminConfig,
    transactions: List<TransactionRecord>,
    repository: GameRepository?
): List<LiveNotificationItem> {
    val list = mutableListOf<LiveNotificationItem>()
    if (adminConfig.broadcast.isEnabled && adminConfig.broadcast.message.isNotBlank()) {
        list.add(
            LiveNotificationItem(
                id = "broadcast",
                title = "📢 ${adminConfig.broadcast.title.ifBlank { "Official Announcement" }}",
                body = adminConfig.broadcast.message,
                badge = "ADMIN",
                accentColor = GoldPrimary
            )
        )
    }

    if (repository != null && repository.canClaimDailyCheckIn(user)) {
        val nextDay = repository.getNextDailyCheckInDay(user)
        val reward = repository.getDailyCheckInRewardForDay(nextDay)
        list.add(
            LiveNotificationItem(
                id = "checkin_ready",
                title = "📅 Day $nextDay/7 Check-In Reward Ready!",
                body = "Claim ₹${reward.toInt()} free bonus today to keep your 7-day winning streak alive.",
                badge = "CLAIM",
                accentColor = NeonGreen
            )
        )
    }

    val mobile = user?.mobileNumber.orEmpty()
    val userTxns = transactions.filter { it.userMobile == mobile }
        .filter {
            it.type == TransactionType.DEPOSIT ||
                it.type == TransactionType.WITHDRAWAL ||
                it.type == TransactionType.BONUS_CREDIT ||
                it.type == TransactionType.ADMIN_CREDIT
        }
        .take(5)

    val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    userTxns.forEach { txn ->
        val (statusColor, badge) = when (txn.status) {
            TransactionStatus.APPROVED -> NeonGreen to "SUCCESS"
            TransactionStatus.PENDING -> WarningOrange to "PENDING"
            TransactionStatus.REJECTED -> NeonRed to "REJECTED"
        }
        list.add(
            LiveNotificationItem(
                id = txn.id,
                title = "${txn.type.title}: ₹${String.format("%.2f", txn.amount)}",
                body = "${txn.paymentMethod} • ${txn.remarks.ifBlank { txn.status.label }} (${fmt.format(Date(txn.timestamp))})",
                badge = badge,
                accentColor = statusColor
            )
        )
    }

    val activePromos = adminConfig.promoCodes.filter {
        it.isEnabled && it.usedCount < it.maxUses &&
            (repository == null || !repository.hasUserRedeemedPromo(mobile, it.code))
    }
    if (activePromos.isNotEmpty()) {
        val sample = activePromos.first()
        list.add(
            LiveNotificationItem(
                id = "promo_${sample.code}",
                title = "🎁 Active Gift Code: ${sample.code}",
                body = "Redeem code ${sample.code} in Gifts to get ₹${sample.bonusAmount.toInt()} instant bonus!",
                badge = "BONUS",
                accentColor = Color(0xFFFF7043)
            )
        )
    }

    if (list.isEmpty()) {
        val isMiningOnly = repository?.isMiningOnlyMode?.value == true
        list.add(
            LiveNotificationItem(
                id = "welcome",
                title = if (isMiningOnly) "👑 Welcome to ANGPT MINING" else "👑 Welcome to 51CLUB",
                body = if (isMiningOnly) {
                    "Start Bitcoin & Crypto Cloud Mining plans with Daily Profit Withdrawal, Safe Vault 0.1% interest & instant UPI deposits."
                } else {
                    "Play Aviator, Wingo, Teen Patti, Live Casino & Sports with Safe Vault 0.1% interest, 7-Day Streak & instant UPI payouts."
                },
                badge = "VIP",
                accentColor = GoldLight
            )
        )
    }
    return list
}

@Composable
fun DailyCheckInStreakDialog(
    user: User?,
    repository: GameRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adminConfig by repository.adminConfig.collectAsState()
    val canClaim = repository.canClaimDailyCheckIn(user)
    val activeDay = repository.getNextDailyCheckInDay(user)
    val streakDone = user?.dailyCheckInStreak ?: 0
    val alreadyDoneToday = user?.lastCheckInDate?.isNotBlank() == true && !canClaim && adminConfig.isDailyBonusEnabled

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(GoldLight, GoldDark))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "7-Day Check-In", tint = DarkBackground)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "7-DAY CHECK-IN STREAK",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (alreadyDoneToday) "Day $streakDone/7 Claimed Today ✅" else "Current Day: $activeDay of 7 🔥",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!adminConfig.isDailyBonusEnabled) {
                    Surface(
                        color = NeonRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Daily Check-In Bonus is currently paused by Admin.",
                            color = NeonRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    val dailyReward = repository.getDailyCheckInRewardForDay(activeDay).toInt()
                    Text(
                        text = "Check in daily to claim ₹$dailyReward free bonus every day (7-Day Streak)!",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                val days = (1..7).toList()
                days.chunked(2).forEach { rowDays ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowDays.forEach { day ->
                            val reward = repository.getDailyCheckInRewardForDay(day)
                            val isClaimed = when {
                                alreadyDoneToday -> day <= streakDone
                                else -> day < activeDay
                            }
                            val isTodayTarget = !alreadyDoneToday && day == activeDay
                            Surface(
                                color = when {
                                    isTodayTarget -> GoldPrimary.copy(alpha = 0.18f)
                                    isClaimed -> NeonGreen.copy(alpha = 0.12f)
                                    else -> DarkCardSurface
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isTodayTarget) 1.5.dp else 1.dp,
                                    color = when {
                                        isTodayTarget -> GoldPrimary
                                        isClaimed -> NeonGreen.copy(alpha = 0.6f)
                                        else -> DarkBorder
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = if (day == 7) "Day 7 👑" else "Day $day",
                                            color = if (isTodayTarget) GoldLight else TextPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "₹${reward.toInt()}",
                                            color = if (isClaimed) NeonGreen else GoldPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    if (isClaimed) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Claimed",
                                            tint = NeonGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else if (isTodayTarget) {
                                        Surface(
                                            color = GoldPrimary,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "TODAY",
                                                color = DarkBackground,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (rowDays.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    repository.claimDailyCheckIn()
                        .onSuccess { (day, amt) ->
                            Toast.makeText(
                                context,
                                "🎉 Day $day/7 Bonus Claimed! +₹${amt.toInt()} added to Bonus Wallet",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "Already claimed", Toast.LENGTH_SHORT).show()
                        }
                },
                enabled = canClaim,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("claim_daily_checkin_btn")
            ) {
                Text(
                    text = if (canClaim) "Claim Day $activeDay (₹${repository.getDailyCheckInRewardForDay(activeDay).toInt()})" else "Claimed Today ✅",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", color = TextSecondary)
            }
        }
    )
}

@Composable
fun RealSafeVaultDialog(
    user: User?,
    repository: GameRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isTransferIn by remember { mutableStateOf(true) }
    var amountInput by remember { mutableStateOf("100") }
    val safeBalance = user?.safeVaultBalance ?: 0.0
    val walletBalance = user?.wallet?.totalBalance ?: 0.0
    val pendingInterest = remember(user?.safeVaultBalance, user?.safeLastInterestAt) {
        repository.calculatePendingSafeInterest(user)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LockClock, contentDescription = "Safe Vault", tint = Color(0xFFFFB300))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Safe Vault (0.1% Daily Interest)",
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFFB300),
                    fontSize = 15.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFFFB300).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Safe Vault Balance", color = TextSecondary, fontSize = 11.sp)
                            Text("₹${String.format("%.2f", safeBalance)}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Main Wallet Available", color = TextSecondary, fontSize = 11.sp)
                            Text("₹${String.format("%.2f", walletBalance)}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Accrued Interest (0.1%/day)", color = TextSecondary, fontSize = 11.sp)
                            Text("+₹${String.format("%.2f", pendingInterest)}", color = Color(0xFF00E5FF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }

                if (pendingInterest >= 0.01) {
                    Button(
                        onClick = {
                            repository.claimSafeInterest()
                                .onSuccess { interest ->
                                    Toast.makeText(context, "✅ Credited ₹${String.format("%.2f", interest)} Safe Interest!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Error", Toast.LENGTH_SHORT).show()
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("safe_vault_claim_interest_btn")
                    ) {
                        Text("Claim +₹${String.format("%.2f", pendingInterest)} Interest", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isTransferIn,
                        onClick = { isTransferIn = true },
                        label = { Text("Transfer In 🔒", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("safe_vault_in_tab")
                    )
                    FilterChip(
                        selected = !isTransferIn,
                        onClick = { isTransferIn = false },
                        label = { Text("Transfer Out 🔓", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("safe_vault_out_tab")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("100", "500", "1000", "5000").forEach { preset ->
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { amountInput = preset }
                        ) {
                            Text(
                                text = "₹$preset",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = {
                        Text(
                            if (isTransferIn) "Amount to Lock in Safe (₹)" else "Amount to Withdraw to Wallet (₹)",
                            color = TextSecondary
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safe_vault_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                    val res = if (isTransferIn) repository.transferToSafeVault(amt) else repository.withdrawFromSafeVault(amt)
                    res.onSuccess {
                        Toast.makeText(
                            context,
                            if (isTransferIn) "🔒 ₹${amt.toInt()} moved to Safe Vault!" else "🔓 ₹${amt.toInt()} returned to Wallet!",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Operation failed", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("safe_vault_confirm_btn")
            ) {
                Text(
                    text = if (isTransferIn) "Transfer In" else "Transfer Out",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", color = TextSecondary)
            }
        }
    )
}

@Composable
fun RedeemPromoCodeDialog(
    user: User?,
    repository: GameRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adminConfig by repository.adminConfig.collectAsState()
    var codeInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val mobile = user?.mobileNumber.orEmpty()

    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val availableCodes = remember(adminConfig.promoCodes, mobile) {
        adminConfig.promoCodes.filter {
            it.isEnabled && it.usedCount < it.maxUses && !repository.hasUserRedeemedPromo(mobile, it.code)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CardGiftcard, contentDescription = "Gift Code", tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Redeem Gift / Promo Code", fontWeight = FontWeight.Black, color = TextGold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter an official promo or channel voucher code to credit instant cash into your Bonus Wallet.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    placeholder = { Text(if (isMiningOnly) "e.g. ANGPTVIP50" else "e.g. CLUB51VIP50", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("promo_code_input")
                )

                if (availableCodes.isNotEmpty()) {
                    Text("Available Active Codes (Tap to Apply):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableCodes.take(3).forEach { promo ->
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { codeInput = promo.code }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(promo.code, color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                        Text(promo.description, color = TextSecondary, fontSize = 10.sp)
                                    }
                                    Surface(color = NeonGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "+₹${promo.bonusAmount.toInt()}",
                                            color = NeonGreen,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                statusMsg?.let { (ok, msg) ->
                    Surface(
                        color = if (ok) NeonGreen.copy(alpha = 0.15f) else NeonRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = if (ok) NeonGreen else NeonRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    repository.redeemPromoCode(codeInput)
                        .onSuccess { amt ->
                            val msg = "🎁 Code redeemed! +₹${amt.toInt()} added to Bonus Wallet."
                            statusMsg = true to msg
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            codeInput = ""
                        }
                        .onFailure { err ->
                            statusMsg = false to (err.message ?: "Invalid gift code")
                        }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("promo_code_redeem_btn")
            ) {
                Text("Redeem Now", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", color = TextSecondary)
            }
        }
    )
}

@Composable
fun DynamicNotificationsDialog(
    items: List<LiveNotificationItem>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsActive, contentDescription = "Notifications", tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Notifications (${items.size})", fontWeight = FontWeight.Black, color = TextGold)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkCardSurface),
                        border = BorderStroke(1.dp, item.accentColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    color = item.accentColor,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = item.accentColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = item.badge,
                                        color = item.accentColor,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.body,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Got It", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        }
    )
}
