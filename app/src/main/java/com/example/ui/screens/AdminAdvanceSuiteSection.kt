package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun AdminAnalyticsDashboardCard(
    users: List<User>,
    transactions: List<TransactionRecord>,
    config: AdminConfig,
    modifier: Modifier = Modifier
) {
    val totalPlayerBalance = remember(users) {
        users.sumOf { it.wallet.totalBalance + it.safeVaultBalance }
    }
    val approvedDeposits = remember(transactions) {
        transactions.filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount }
    }
    val approvedWithdrawals = remember(transactions) {
        transactions.filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount }
    }
    val pendingCount = remember(transactions) {
        transactions.count { it.status == TransactionStatus.PENDING }
    }
    val netHouseCashflow = approvedDeposits - approvedWithdrawals
    val activePromosCount = remember(config.promoCodes) {
        config.promoCodes.count { it.isEnabled && it.usedCount < it.maxUses }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(listOf(GoldPrimary, NeonGreen.copy(alpha = 0.7f)))
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_analytics_dashboard_card")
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GoldPrimary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = "Platform Analytics", tint = GoldPrimary)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("LIVE PLATFORM ANALYTICS", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 14.sp)
                        Text("Real-time Wallet Liability, Deposits & Promo Health", color = TextSecondary, fontSize = 11.sp)
                    }
                }

                Surface(color = NeonGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${users.size} USERS",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricBox(
                    label = "Total Deposits",
                    value = "₹${approvedDeposits.toLong()}",
                    accent = NeonGreen,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricBox(
                    label = "Paid Withdrawals",
                    value = "₹${approvedWithdrawals.toLong()}",
                    accent = WarningOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricBox(
                    label = "Net Cashflow",
                    value = "${if (netHouseCashflow >= 0) "+" else "-"}₹${kotlin.math.abs(netHouseCashflow).toLong()}",
                    accent = if (netHouseCashflow >= 0) Color(0xFF00E5FF) else NeonRed,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricBox(
                    label = "User Liabilities",
                    value = "₹${totalPlayerBalance.toLong()}",
                    accent = GoldLight,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminMetricBox(
                    label = "Pending Approvals",
                    value = "$pendingCount Req",
                    accent = if (pendingCount > 0) NeonRed else TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricBox(
                    label = "Active Gift Codes",
                    value = "$activePromosCount Live",
                    accent = GoldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AdminMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = TextSecondary, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = accent, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1)
        }
    }
}

@Composable
fun AdminPromoCodeManagerCard(
    repository: GameRepository,
    config: AdminConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("50") }
    var maxUsesInput by remember { mutableStateOf("500") }
    var descInput by remember { mutableStateOf("VIP Promo Bonus 🎁") }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFFF7043).copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_promo_manager_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ConfirmationNumber, contentDescription = "Promo Codes", tint = Color(0xFFFF7043))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("GIFT / PROMO CODE ENGINE", fontWeight = FontWeight.Black, color = Color(0xFFFF8A65), fontSize = 14.sp)
                    Text("Create voucher codes synced live to all Player apps", color = TextSecondary, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.uppercase().replace(" ", "") },
                label = { Text("Promo Code (e.g. DIWALI100)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_promo_code_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Bonus (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxUsesInput,
                    onValueChange = { maxUsesInput = it },
                    label = { Text("Max Uses") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = descInput,
                onValueChange = { descInput = it },
                label = { Text("Description / Campaign Note") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                    val maxU = maxUsesInput.toIntOrNull() ?: 100
                    repository.createOrUpdatePromoCode(codeInput, amt, maxU, descInput)
                        .onSuccess { saved ->
                            Toast.makeText(context, "✅ Promo ${saved.code} (₹${saved.bonusAmount.toInt()}) saved & synced!", Toast.LENGTH_SHORT).show()
                            codeInput = ""
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                        }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_promo_save_btn")
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null, tint = DarkBackground)
                Spacer(modifier = Modifier.width(6.dp))
                Text("CREATE / UPDATE GIFT CODE", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = DarkBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Text("Active & Saved Gift Codes (${config.promoCodes.size})", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))

            if (config.promoCodes.isEmpty()) {
                Text("No promo codes created yet.", color = TextSecondary, fontSize = 11.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    config.promoCodes.forEach { promo ->
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (promo.isEnabled) NeonGreen.copy(alpha = 0.45f) else DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(promo.code, color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = NeonGreen.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "₹${promo.bonusAmount.toInt()}",
                                                color = NeonGreen,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Used: ${promo.usedCount}/${promo.maxUses} • ${promo.description}",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = promo.isEnabled,
                                        onCheckedChange = { repository.togglePromoCode(promo.code, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                                    )
                                    IconButton(
                                        onClick = { repository.deletePromoCode(promo.code) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${promo.code}", tint = NeonRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
