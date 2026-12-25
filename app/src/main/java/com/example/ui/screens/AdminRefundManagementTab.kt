package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.User
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCardSurface
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.StatementExporter
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminRefundManagementTab(
    repository: GameRepository,
    transactions: List<TransactionRecord>,
    users: List<User>
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ELIGIBLE") } // ELIGIBLE, REFUNDED, DEPOSITS, WITHDRAWALS, BETS
    var selectedRefundTxn by remember { mutableStateOf<TransactionRecord?>(null) }

    // Manual Direct Refund State
    var showManualRefundCard by remember { mutableStateOf(false) }
    var manualMobileOrId by remember { mutableStateOf("") }
    var manualAmount by remember { mutableStateOf("") }
    var manualUtr by remember { mutableStateOf("") }
    var manualReason by remember { mutableStateOf("UPI failed auto-debit refund") }
    var manualWallet by remember { mutableStateOf("DEPOSIT") }
    var manualCreditToWallet by remember { mutableStateOf(true) }

    val refundHistory = remember(transactions) {
        transactions.filter { repository.isRefundEntry(it) }.sortedByDescending { it.timestamp }
    }
    val totalRefundedAmount = remember(refundHistory) { refundHistory.sumOf { it.amount } }
    val refundableCandidates = remember(transactions) {
        transactions.filter { txn ->
            !repository.isRefundEntry(txn) &&
                (txn.type == TransactionType.DEPOSIT ||
                    txn.type == TransactionType.WITHDRAWAL ||
                    txn.type == TransactionType.GAME_BET)
        }.sortedByDescending { it.timestamp }
    }
    val pendingOrRejectedCount = remember(refundableCandidates) {
        refundableCandidates.count {
            (it.status == TransactionStatus.PENDING || it.status == TransactionStatus.REJECTED) &&
                !repository.isTransactionRefunded(it)
        }
    }

    val filteredItems = remember(transactions, refundableCandidates, refundHistory, activeFilter, searchQuery) {
        val base = when (activeFilter) {
            "REFUNDED" -> refundHistory
            "DEPOSITS" -> refundableCandidates.filter { it.type == TransactionType.DEPOSIT }
            "WITHDRAWALS" -> refundableCandidates.filter { it.type == TransactionType.WITHDRAWAL }
            "BETS" -> refundableCandidates.filter { it.type == TransactionType.GAME_BET }
            else -> refundableCandidates.filter { !repository.isTransactionRefunded(it) }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) base
        else base.filter { txn ->
            txn.id.contains(q, ignoreCase = true) ||
                txn.userName.contains(q, ignoreCase = true) ||
                txn.userMobile.contains(q, ignoreCase = true) ||
                txn.utrNumber.contains(q, ignoreCase = true) ||
                txn.upiId.contains(q, ignoreCase = true) ||
                txn.remarks.contains(q, ignoreCase = true)
        }
    }

    val inrFmt = remember { NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 2 } }
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("admin_refund_management_tab"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + KPI Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "REFUND MANAGEMENT",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Failed UPI, Rejected Deposit/Withdraw & Game Bet Refunds",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = { showManualRefundCard = !showManualRefundCard },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_manual_refund_btn")
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Direct Refund", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xFF0C2438),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("TOTAL REFUNDED", color = Color(0xFF38BDF8), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                Text("₹${inrFmt.format(totalRefundedAmount)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                Text("${refundHistory.size} Refunds", color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                        Surface(
                            color = Color(0xFF281C0E),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("OPEN / REJECTED", color = GoldPrimary, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                Text("$pendingOrRejectedCount Txns", color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                Text("Ready for review", color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val res = StatementExporter.generateAndSavePdfStatement(
                                    context = context,
                                    transactions = refundHistory,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "51CLUB Refund Report",
                                    userId = "ADMIN",
                                    typeFilter = "REFUND"
                                )
                                Toast.makeText(
                                    context,
                                    if (res.success) "✅ Refund PDF Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            border = BorderStroke(1.dp, GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("REFUND PDF", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val res = StatementExporter.generateAndSaveCsvStatement(
                                    context = context,
                                    transactions = refundHistory,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "51CLUB Refund Report",
                                    userId = "ADMIN",
                                    typeFilter = "REFUND"
                                )
                                Toast.makeText(
                                    context,
                                    if (res.success) "✅ Refund CSV Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("REFUND CSV", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Manual Direct Refund Form
        if (showManualRefundCard) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141D2E)),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("manual_refund_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ISSUE DIRECT PLAYER REFUND", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)

                        if (users.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(users.take(10)) { user ->
                                    val selected = manualMobileOrId == user.mobileNumber
                                    Surface(
                                        color = if (selected) GoldPrimary else DarkCardSurface,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clickable { manualMobileOrId = user.mobileNumber }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text(
                                                text = "${user.name} (${user.mobileNumber.takeLast(4)})",
                                                color = if (selected) DarkBackground else TextPrimary,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = manualMobileOrId,
                            onValueChange = { manualMobileOrId = it },
                            label = { Text("Player Mobile or Game ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_refund_mobile_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = manualAmount,
                                onValueChange = { manualAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Amount (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("manual_refund_amount_input")
                            )
                            OutlinedTextField(
                                value = manualUtr,
                                onValueChange = { manualUtr = it },
                                label = { Text("UTR / Ref (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Credit to Player Wallet", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = manualCreditToWallet,
                                onCheckedChange = { manualCreditToWallet = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                            )
                        }

                        if (manualCreditToWallet) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("DEPOSIT" to "Deposit Wallet", "WINNINGS" to "Winnings Wallet").forEach { (key, label) ->
                                    val selected = manualWallet == key
                                    OutlinedButton(
                                        onClick = { manualWallet = key },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (selected) GoldPrimary.copy(alpha = 0.2f) else DarkCardSurface
                                        ),
                                        border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(label, color = if (selected) GoldLight else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = manualReason,
                            onValueChange = { manualReason = it },
                            label = { Text("Refund Reason") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val amt = manualAmount.toDoubleOrNull() ?: 0.0
                                val res = repository.issueManualRefund(
                                    userIdOrMobile = manualMobileOrId,
                                    amount = amt,
                                    reason = manualReason,
                                    targetWallet = manualWallet,
                                    utrRef = manualUtr,
                                    creditToWallet = manualCreditToWallet
                                )
                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                if (res.success) {
                                    manualAmount = ""
                                    manualUtr = ""
                                    showManualRefundCard = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("submit_manual_refund_btn")
                        ) {
                            Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PROCESS DIRECT REFUND", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Search & Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Mobile, Name, Txn ID, UTR or UPI...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("refund_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val filters = listOf(
                        "ELIGIBLE" to "Refundable (${refundableCandidates.count { !repository.isTransactionRefunded(it) }})",
                        "REFUNDED" to "Refund History (${refundHistory.size})",
                        "DEPOSITS" to "Deposits",
                        "WITHDRAWALS" to "Withdrawals",
                        "BETS" to "Game Bets"
                    )
                    items(filters) { (key, label) ->
                        val active = activeFilter == key
                        Surface(
                            color = if (active) Color(0xFF38BDF8) else DarkSurface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (active) Color(0xFF38BDF8) else DarkBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { activeFilter = key }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    color = if (active) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("No transactions match this refund view.", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { txn ->
                val isRefEntry = repository.isRefundEntry(txn)
                val isAlreadyRefunded = repository.isTransactionRefunded(txn)
                val borderColor = when {
                    isRefEntry || isAlreadyRefunded -> Color(0xFF38BDF8).copy(alpha = 0.7f)
                    txn.status == TransactionStatus.REJECTED -> NeonRed.copy(alpha = 0.6f)
                    txn.status == TransactionStatus.PENDING -> GoldPrimary.copy(alpha = 0.6f)
                    else -> DarkBorder
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth().testTag("refund_item_${txn.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${txn.userName.ifBlank { "Player" }} (+91 ${txn.userMobile})",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${txn.id} • ${timeFmt.format(Date(txn.timestamp))}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "₹${inrFmt.format(txn.amount)}",
                                color = if (isRefEntry) Color(0xFF38BDF8) else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }

                        Text(
                            text = "${txn.type.title} • ${txn.paymentMethod}",
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                        if (txn.utrNumber.isNotBlank()) {
                            Text("UTR / Ref: ${txn.utrNumber}", color = GoldPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (txn.remarks.isNotBlank()) {
                            Text("Remark: ${txn.remarks}", color = TextPrimary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val badgeText = when {
                                isRefEntry -> "✅ REFUND CREDITED"
                                isAlreadyRefunded -> "↩️ REFUNDED"
                                else -> txn.status.label.uppercase(Locale.US)
                            }
                            val badgeColor = when {
                                isRefEntry || isAlreadyRefunded -> Color(0xFF38BDF8)
                                txn.status == TransactionStatus.APPROVED -> NeonGreen
                                txn.status == TransactionStatus.PENDING -> GoldPrimary
                                else -> NeonRed
                            }
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (!isRefEntry && !isAlreadyRefunded) {
                                Button(
                                    onClick = { selectedRefundTxn = txn },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("issue_refund_btn_${txn.id}")
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Issue Refund", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            } else if (isAlreadyRefunded) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Settled", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRefundTxn?.let { target ->
        IssueRefundDialog(
            txn = target,
            onDismiss = { selectedRefundTxn = null },
            onConfirmRefund = { reason, wallet, creditToWallet ->
                val result = repository.processRefundTransaction(
                    txnId = target.id,
                    reason = reason,
                    targetWallet = wallet,
                    creditToWallet = creditToWallet
                )
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                selectedRefundTxn = null
            }
        )
    }
}
