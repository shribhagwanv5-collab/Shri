package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.MobileRechargeRecord
import com.example.model.RechargeStatus
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminMobileRechargeTab(
    repository: GameRepository,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val recharges by repository.mobileRecharges.collectAsState()

    var statusFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var approveTarget by remember { mutableStateOf<MobileRechargeRecord?>(null) }
    var rejectTarget by remember { mutableStateOf<MobileRechargeRecord?>(null) }
    var refIdInput by remember { mutableStateOf("") }
    var remarkInput by remember { mutableStateOf("") }

    val pendingList = remember(recharges) { recharges.filter { it.status == RechargeStatus.PENDING } }
    val successList = remember(recharges) { recharges.filter { it.status == RechargeStatus.SUCCESS } }
    val rejectedList = remember(recharges) { recharges.filter { it.status == RechargeStatus.REJECTED } }

    val filtered = remember(recharges, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        recharges.filter { rec ->
            val matchesStatus = when (statusFilter) {
                "PENDING" -> rec.status == RechargeStatus.PENDING
                "SUCCESS" -> rec.status == RechargeStatus.SUCCESS
                "REJECTED" -> rec.status == RechargeStatus.REJECTED
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                rec.rechargeNumber.lowercase().contains(q) ||
                rec.userName.lowercase().contains(q) ||
                rec.userMobile.lowercase().contains(q) ||
                rec.operator.lowercase().contains(q) ||
                rec.id.lowercase().contains(q)
            matchesStatus && matchesQuery
        }.sortedByDescending { it.timestamp }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // KPI Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RechargeKpiCard(
                label = "PENDING",
                count = pendingList.size,
                amount = pendingList.sumOf { it.amount },
                accent = Color(0xFFFF9800),
                modifier = Modifier.weight(1f)
            )
            RechargeKpiCard(
                label = "SUCCESS",
                count = successList.size,
                amount = successList.sumOf { it.amount },
                accent = NeonGreen,
                modifier = Modifier.weight(1f)
            )
            RechargeKpiCard(
                label = "REJECTED",
                count = rejectedList.size,
                amount = rejectedList.sumOf { it.amount },
                accent = NeonRed,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search number, operator, player, ID...", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GoldPrimary,
                unfocusedBorderColor = DarkBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_recharge_search")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                "ALL" to "All (${recharges.size})",
                "PENDING" to "Pending (${pendingList.size})",
                "SUCCESS" to "Success (${successList.size})",
                "REJECTED" to "Rejected (${rejectedList.size})"
            )
            items(filters) { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = DarkBackground
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = TextMuted, modifier = Modifier.size(34.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Koi mobile recharge request nahi mili.", color = TextSecondary, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filtered, key = { it.id }) { rec ->
                    AdminRechargeRequestCard(
                        record = rec,
                        onCopyNumber = {
                            clipboard.setText(AnnotatedString(rec.rechargeNumber))
                            Toast.makeText(context, "Copied: ${rec.rechargeNumber}", Toast.LENGTH_SHORT).show()
                        },
                        onApproveClick = {
                            approveTarget = rec
                            refIdInput = ""
                            remarkInput = "Recharge successful"
                        },
                        onRejectClick = {
                            rejectTarget = rec
                            remarkInput = "Operator server issue — refunded to wallet"
                        }
                    )
                }
            }
        }
    }

    // Mark Success Dialog
    val targetApprove = approveTarget
    if (targetApprove != null) {
        AlertDialog(
            onDismissRequest = { approveTarget = null },
            containerColor = DarkSurface,
            title = {
                Text("Mark Recharge Success ✅", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "+91 ${targetApprove.rechargeNumber} (${targetApprove.operator}) • ₹${targetApprove.amount.toInt()}",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    val approveCashback = if (targetApprove.cashbackAmount > 0.0) targetApprove.cashbackAmount else com.example.model.MobileRechargeCatalog.computeCashback(targetApprove.amount)
                    Text("Player: ${targetApprove.userName} (${targetApprove.userId})", color = TextSecondary, fontSize = 11.sp)
                    Text(
                        text = "🎁 Auto 1.5% Cashback to Player: +₹${String.format(Locale.US, "%.2f", approveCashback)}",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = refIdInput,
                        onValueChange = { refIdInput = it.take(40) },
                        label = { Text("Operator Ref / TXN ID (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = remarkInput,
                        onValueChange = { remarkInput = it.take(120) },
                        label = { Text("Admin Remark") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = repository.adminApproveMobileRecharge(
                            rechargeId = targetApprove.id,
                            operatorRefId = refIdInput.trim(),
                            adminRemark = remarkInput.trim()
                        )
                        res.onSuccess {
                            Toast.makeText(context, "✅ Recharge marked SUCCESS for ${targetApprove.rechargeNumber}", Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "❌ ${err.message}", Toast.LENGTH_LONG).show()
                        }
                        approveTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_recharge_confirm_success_btn")
                ) {
                    Text("Confirm Success", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { approveTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Reject & Refund Dialog
    val targetReject = rejectTarget
    if (targetReject != null) {
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = DarkSurface,
            title = {
                Text("Reject & Refund Recharge?", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "+91 ${targetReject.rechargeNumber} • ₹${String.format(Locale.US, "%.2f", targetReject.amount)}",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Reject karne par ₹${String.format(Locale.US, "%.2f", targetReject.amount)} automatically ${targetReject.userName} ke wallet me refund ho jayega.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = remarkInput,
                        onValueChange = { remarkInput = it.take(120) },
                        label = { Text("Rejection Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = repository.adminRejectAndRefundMobileRecharge(
                            rechargeId = targetReject.id,
                            reason = remarkInput.trim().ifBlank { "Recharge failed — refunded to wallet" }
                        )
                        res.onSuccess {
                            Toast.makeText(context, "💸 Rejected & ₹${targetReject.amount.toInt()} refunded!", Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "❌ ${err.message}", Toast.LENGTH_LONG).show()
                        }
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_recharge_confirm_reject_btn")
                ) {
                    Text("Reject & Refund", color = Color.White, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { rejectTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun RechargeKpiCard(
    label: String,
    count: Int,
    amount: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
            Text("$count", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text("₹${amount.toInt()}", color = TextGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdminRechargeRequestCard(
    record: MobileRechargeRecord,
    onCopyNumber: () -> Unit,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit
) {
    val statusColor = Color(record.status.colorHex)
    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SimOperatorEmblem(operator = record.operator, size = 30.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+91 ${record.rechargeNumber}",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                        IconButton(onClick = onCopyNumber) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Number", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = "${record.operator} • ${record.circle} • ${record.planLabel}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${String.format(Locale.US, "%.2f", record.amount)}",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                    Surface(
                        color = statusColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = record.status.label.uppercase(),
                            color = statusColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Player: ${record.userName} (${record.userId})",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${record.id} • ${sdf.format(Date(record.timestamp))}",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
            val cardCashback = if (record.cashbackAmount > 0.0) record.cashbackAmount else com.example.model.MobileRechargeCatalog.computeCashback(record.amount)
            Text(
                text = if (record.cashbackCredited) {
                    "🎁 1.5% Cashback Paid: +₹${String.format(Locale.US, "%.2f", cardCashback)}"
                } else if (record.status == RechargeStatus.PENDING) {
                    "⏱ Target: 24 Hours • 1.5% Cashback: +₹${String.format(Locale.US, "%.2f", cardCashback)}"
                } else {
                    "Account Mobile: +91 ${record.userMobile}"
                },
                color = if (record.cashbackCredited) NeonGreen else GoldLight,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (record.status != RechargeStatus.REJECTED || record.cashbackCredited) {
                Text("Account Mobile: +91 ${record.userMobile}", color = TextMuted, fontSize = 10.sp)
            }

            if (record.operatorRefId.isNotBlank()) {
                Text("Ref / TXN ID: ${record.operatorRefId}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (record.adminRemark.isNotBlank()) {
                Text("Remark: ${record.adminRemark}", color = TextSecondary, fontSize = 11.sp)
            }

            if (record.status == RechargeStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApproveClick,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_recharge_approve_${record.id}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Recharge Success", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        border = BorderStroke(1.dp, NeonRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_recharge_reject_${record.id}")
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, tint = NeonRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject & Refund", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
