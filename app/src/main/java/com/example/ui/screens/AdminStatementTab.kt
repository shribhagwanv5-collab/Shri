package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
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
import com.example.util.StatementExportResult
import com.example.util.StatementExporter
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StmtCardWhite = Color(0xFFFFFFFF)
private val StmtHeaderBg = Color(0xFFF8FAFC)
private val StmtDivider = Color(0xFFE2E8F0)
private val StmtTextDark = Color(0xFF0F172A)
private val StmtTextMuted = Color(0xFF64748B)
private val StmtSuccessBg = Color(0xFFDCFCE7)
private val StmtSuccessText = Color(0xFF15803D)
private val StmtPendingBg = Color(0xFFFEF3C7)
private val StmtPendingText = Color(0xFFB45309)
private val StmtFailedBg = Color(0xFFFEE2E2)
private val StmtFailedText = Color(0xFFB91C1C)
private val StmtDepositBg = Color(0xFFF3E8FF)
private val StmtDepositText = Color(0xFF7E22CE)
private val StmtWithdrawBg = Color(0xFFDBEAFE)
private val StmtWithdrawText = Color(0xFF1D4ED8)
private val StmtRefundBg = Color(0xFFE0F2FE)
private val StmtRefundText = Color(0xFF0369A1)
private val StmtTagBg = Color(0xFFEFF6FF)
private val StmtTagBorder = Color(0xFFBFDBFE)
private val StmtTagText = Color(0xFF1D4ED8)

@Composable
fun AdminStatementTab(
    repository: GameRepository,
    transactions: List<TransactionRecord>,
    users: List<User>,
    adminConfig: AdminConfig
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, DEPOSIT, WITHDRAW, SUCCESS, PENDING, REJECTED, REFUNDED
    var lastExport by remember { mutableStateOf<StatementExportResult?>(null) }
    var refundTargetTxn by remember { mutableStateOf<TransactionRecord?>(null) }
    var receiptProofState by remember { mutableStateOf<Triple<TransactionRecord, StatementExportResult, User?>?>(null) }

    val userByMobile = remember(users) { users.associateBy { it.mobileNumber } }

    val walletStatementTxns = remember(transactions) {
        transactions.filter {
            it.type == TransactionType.DEPOSIT ||
                it.type == TransactionType.WITHDRAWAL ||
                it.type == TransactionType.ADMIN_CREDIT ||
                it.type == TransactionType.ADMIN_DEBIT ||
                it.type == TransactionType.ADMIN_BALANCE_ADJUST ||
                repository.isRefundEntry(it)
        }.sortedByDescending { it.timestamp }
    }

    val filteredTxns = remember(walletStatementTxns, searchQuery, selectedFilter, userByMobile, adminConfig.merchantUpiId) {
        val q = searchQuery.trim()
        walletStatementTxns.filter { txn ->
            val isRefEntry = repository.isRefundEntry(txn)
            val isRefundedOrig = repository.isTransactionRefunded(txn)
            val filterMatch = when (selectedFilter) {
                "DEPOSIT" -> txn.type == TransactionType.DEPOSIT
                "WITHDRAW" -> txn.type == TransactionType.WITHDRAWAL
                "SUCCESS" -> txn.status == TransactionStatus.APPROVED && !isRefundedOrig
                "PENDING" -> txn.status == TransactionStatus.PENDING
                "REJECTED" -> txn.status == TransactionStatus.REJECTED && !isRefundedOrig
                "REFUNDED" -> isRefEntry || isRefundedOrig
                else -> true
            }
            val merchantId = userByMobile[txn.userMobile]?.id.orEmpty()
            val vpa = txn.upiId.ifBlank { adminConfig.merchantUpiId }
            val queryMatch = q.isEmpty() ||
                txn.id.contains(q, ignoreCase = true) ||
                txn.userName.contains(q, ignoreCase = true) ||
                txn.userMobile.contains(q, ignoreCase = true) ||
                merchantId.contains(q, ignoreCase = true) ||
                txn.utrNumber.contains(q, ignoreCase = true) ||
                vpa.contains(q, ignoreCase = true) ||
                txn.paymentMethod.contains(q, ignoreCase = true)
            filterMatch && queryMatch
        }
    }

    val successDepositsTotal = remember(walletStatementTxns) {
        walletStatementTxns.filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount }
    }
    val successWithdrawTotal = remember(walletStatementTxns) {
        walletStatementTxns.filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }
            .sumOf { it.amount }
    }
    val refundedTotal = remember(walletStatementTxns) {
        walletStatementTxns.filter { repository.isRefundEntry(it) }.sumOf { it.amount }
    }
    val pendingCount = remember(walletStatementTxns) {
        walletStatementTxns.count { it.status == TransactionStatus.PENDING }
    }

    val inrFmt = remember { NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 2 } }
    val timeFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }
    val hScrollState = rememberScrollState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("admin_statement_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header KPI & PDF/CSV Export Controls
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ADMIN PAYMENT STATEMENT LEDGER",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Live Merchant ID, Deposit/Withdraw, Refund, UTR & UPI Statement (${filteredTxns.size} rows)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${filteredTxns.size} TXNS",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFF0E2517),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("DEPOSITS", color = NeonGreen, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("₹${inrFmt.format(successDepositsTotal)}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("WITHDRAW", color = Color(0xFF60A5FA), fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("₹${inrFmt.format(successWithdrawTotal)}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Surface(
                            color = Color(0xFF0C2438),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("REFUNDED", color = Color(0xFF38BDF8), fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("₹${inrFmt.format(refundedTotal)}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Surface(
                            color = Color(0xFF281C0E),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(0.65f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("PEND", color = GoldPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("$pendingCount", color = GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val res = StatementExporter.generateAndSavePdfStatement(
                                    context = context,
                                    transactions = filteredTxns,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "51CLUB Admin Statement",
                                    userId = "ADMIN",
                                    typeFilter = "STATEMENT_${selectedFilter}"
                                )
                                lastExport = res
                                val toastMsg = if (res.success) "✅ PDF Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage ?: "Export failed"}"
                                Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_statement_export_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("EXPORT PDF", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val res = StatementExporter.generateAndSaveCsvStatement(
                                    context = context,
                                    transactions = filteredTxns,
                                    userMobile = "ALL_PLAYERS",
                                    userName = "51CLUB Admin Statement",
                                    userId = "ADMIN",
                                    typeFilter = "STATEMENT_${selectedFilter}"
                                )
                                lastExport = res
                                val toastMsg = if (res.success) "✅ CSV Saved: ${res.savedLocationLabel}" else "❌ ${res.errorMessage ?: "Export failed"}"
                                Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_statement_export_csv_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("EXPORT CSV", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                        }
                    }

                    lastExport?.takeIf { it.success }?.let { exp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✅ Saved: ${exp.fileName}",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { StatementExporter.openExportedFile(context, exp) }) {
                                Text("Open", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            TextButton(onClick = { StatementExporter.shareExportedFile(context, exp) }) {
                                Icon(Icons.Default.Share, contentDescription = "Share Statement", tint = NeonGreen, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Name, Mobile, Merchant ID, UTR or UPI ID...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Statement", tint = GoldPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_statement_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val filters = listOf(
                        "ALL" to "All (${walletStatementTxns.size})",
                        "DEPOSIT" to "Deposit",
                        "WITHDRAW" to "Withdraw",
                        "SUCCESS" to "Success",
                        "PENDING" to "Pending",
                        "REJECTED" to "Rejected",
                        "REFUNDED" to "Refunds"
                    )
                    items(filters) { (key, label) ->
                        val active = selectedFilter == key
                        Surface(
                            color = if (active) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (active) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedFilter = key }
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

        // Screenshot-style Clean Light Merchant Statement Table (Virtualized Vertical + Synchronized Horizontal Scroll)
        item(key = "stmt_header", contentType = "stmt_header") {
            Surface(
                color = StmtCardWhite,
                shape = if (filteredTxns.isEmpty()) RoundedCornerShape(12.dp) else RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                border = BorderStroke(1.dp, StmtDivider),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_statement_table")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScrollState)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier
                            .background(StmtHeaderBg)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StmtHeaderCell("MERCHANT / PLAYER", 168.dp)
                        StmtHeaderCell("AMOUNT", 84.dp)
                        StmtHeaderCell("SETTLED", 84.dp)
                        StmtHeaderCell("STATUS", 96.dp)
                        StmtHeaderCell("TYPE", 96.dp)
                        StmtHeaderCell("MODE", 86.dp)
                        StmtHeaderCell("CHANNEL", 112.dp)
                        StmtHeaderCell("FEE", 56.dp)
                        StmtHeaderCell("CREATED / SUCCESS", 156.dp)
                        StmtHeaderCell("GATEWAY", 90.dp)
                        StmtHeaderCell("ACCOUNT", 112.dp)
                        StmtHeaderCell("PAY STATUS", 96.dp)
                        StmtHeaderCell("UTR / REF NO", 132.dp)
                        StmtHeaderCell("UPI ID / ACCOUNT", 184.dp)
                        StmtHeaderCell("ACTION / PDF PROOF", 216.dp)
                    }
                    HorizontalDivider(color = StmtDivider, thickness = 1.dp)

                    if (filteredTxns.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .width(520.dp)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = StmtTextMuted,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "No statement records match this filter",
                                    color = StmtTextMuted,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredTxns.isNotEmpty()) {
            itemsIndexed(
                items = filteredTxns,
                key = { _, txn -> txn.id },
                contentType = { _, _ -> "stmt_row" }
            ) { index, txn ->
                val user = userByMobile[txn.userMobile]
                val merchantId = user?.id?.ifBlank { "10000" } ?: "10000"
                val displayName = txn.userName.ifBlank { user?.name ?: "Player" }
                            val tagHandle = txn.userMobile.ifBlank { merchantId }
                            val isRefEntry = repository.isRefundEntry(txn)
                            val isRefundedOrig = repository.isTransactionRefunded(txn)
                            val reqAmountText = inrFmt.format(txn.amount)
                            val settledAmt = when {
                                isRefEntry || (txn.status == TransactionStatus.APPROVED && txn.netPayout > 0.0) ->
                                    if (txn.netPayout > 0.0) inrFmt.format(txn.netPayout) else reqAmountText
                                txn.status == TransactionStatus.APPROVED -> reqAmountText
                                else -> "—"
                            }
                            val modeLabel = when {
                                isRefEntry -> "Refund\n(Credit)"
                                txn.paymentMethod.contains("Bank", true) || txn.bankAccountNumber.isNotBlank() -> "Bank\n(IMPS)"
                                txn.remarks.contains("AI", true) || txn.agentRemark.contains("Auto", true) -> "Auto\n(UPI)"
                                else -> "Auto\n(UPI)"
                            }
                            val channelName = txn.paymentMethod.ifBlank { "51CLUB UPI" }
                            val gatewayProvider = when {
                                isRefEntry -> "Refund"
                                txn.paymentMethod.contains("PhonePe", true) -> "PhonePe"
                                txn.paymentMethod.contains("Google", true) || txn.paymentMethod.contains("GPay", true) -> "GPay"
                                txn.paymentMethod.contains("Paytm", true) -> "Paytm"
                                txn.paymentMethod.contains("Bank", true) -> "IMPS"
                                else -> "51Pay"
                            }
                            val createdStr = timeFmt.format(Date(txn.timestamp))
                            val successStr = if (txn.status == TransactionStatus.APPROVED) createdStr else "—"
                            val displayUpi = when {
                                txn.upiId.isNotBlank() -> txn.upiId
                                txn.bankAccountNumber.isNotBlank() -> "${txn.bankAccountNumber} (${txn.bankIfsc})"
                                txn.type == TransactionType.DEPOSIT -> adminConfig.merchantUpiId.ifBlank { "abhi12015@fam" }
                                else -> "—"
                            }
                            val displayUtr = txn.utrNumber.ifBlank { txn.txnHash.take(12).ifBlank { "—" } }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StmtCardWhite)
                        .horizontalScroll(hScrollState)
                ) {
                    Row(
                        modifier = Modifier
                            .background(StmtCardWhite)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Merchant / Account + Copy + Merchant ID + Blue Tag
                        Column(modifier = Modifier.width(168.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName,
                                    color = StmtTextDark,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString("$displayName ($merchantId)"))
                                        Toast.makeText(context, "Copied: $displayName", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Account Name",
                                        tint = StmtTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Merchant ID: $merchantId",
                                color = StmtTextMuted,
                                fontSize = 10.5.sp,
                                maxLines = 1
                            )
                            Surface(
                                color = StmtTagBg,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.8.dp, StmtTagBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalOffer,
                                        contentDescription = null,
                                        tint = StmtTagText,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = tagHandle,
                                        color = StmtTagText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // 2. Requested Amount
                        Box(modifier = Modifier.width(84.dp)) {
                            Text(reqAmountText, color = StmtTextDark, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }

                        // 3. Settled Amount
                        Box(modifier = Modifier.width(84.dp)) {
                            Text(settledAmt, color = StmtTextDark, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }

                        // 4. Status Pill
                        Box(modifier = Modifier.width(96.dp)) {
                            StatementStatusPill(txn.status, isRefundedOrig || isRefEntry)
                        }

                        // 5. Type Pill
                        Box(modifier = Modifier.width(96.dp)) {
                            StatementTypePill(txn.type, isRefEntry)
                        }

                        // 6. Mode
                        Box(modifier = Modifier.width(86.dp)) {
                            Text(modeLabel, color = StmtTextDark, fontSize = 12.sp, lineHeight = 15.sp)
                        }

                        // 7. Channel
                        Box(modifier = Modifier.width(112.dp)) {
                            Text(
                                text = channelName,
                                color = StmtTextDark,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 8. Fee
                        Box(modifier = Modifier.width(56.dp)) {
                            Text(
                                text = if (txn.gstCharge > 0.0) "₹${txn.gstCharge.toInt()}" else "—",
                                color = StmtTextMuted,
                                fontSize = 12.sp
                            )
                        }

                        // 9. Created & Approved/Success Timestamps
                        Column(modifier = Modifier.width(156.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Created: $createdStr", color = StmtTextMuted, fontSize = 11.sp, maxLines = 1)
                            Text("Success: $successStr", color = StmtTextMuted, fontSize = 11.sp, maxLines = 1)
                        }

                        // 10. Gateway Provider
                        Box(modifier = Modifier.width(90.dp)) {
                            Text(gatewayProvider, color = StmtTextDark, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }

                        // 11. Sub-account / Player
                        Box(modifier = Modifier.width(112.dp)) {
                            Text(
                                text = displayName,
                                color = StmtTextDark,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 12. Gateway Pay Status Pill
                        Box(modifier = Modifier.width(96.dp)) {
                            StatementStatusPill(txn.status, isRefundedOrig || isRefEntry)
                        }

                        // 13. UTR / Reference Number
                        Box(modifier = Modifier.width(132.dp)) {
                            Text(
                                text = displayUtr,
                                color = StmtTextDark,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = displayUtr != "—") {
                                    clipboardManager.setText(AnnotatedString(displayUtr))
                                    Toast.makeText(context, "UTR Copied: $displayUtr", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        // 14. UPI ID / Bank + Copy icon
                        Row(
                            modifier = Modifier.width(184.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = displayUpi,
                                color = StmtTextDark,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (displayUpi != "—") {
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(displayUpi))
                                        Toast.makeText(context, "Copied: $displayUpi", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy UPI ID",
                                        tint = StmtTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // 15. Quick Action (Per-row Official PDF Proof + Approve/Reject/Refund)
                        Row(
                            modifier = Modifier.width(216.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val res = StatementExporter.generateAndSaveTransactionReceiptPdf(
                                        context = context,
                                        txn = txn,
                                        playerName = displayName,
                                        playerId = merchantId,
                                        merchantUpiId = adminConfig.merchantUpiId,
                                        currentDepositBalance = user?.wallet?.depositBalance,
                                        currentTotalWalletBalance = user?.wallet?.totalBalance
                                    )
                                    lastExport = res
                                    if (res.success) {
                                        receiptProofState = Triple(txn, res, user)
                                        Toast.makeText(context, "✅ Proof PDF Saved: ${res.savedLocationLabel}", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "❌ ${res.errorMessage ?: "PDF failed"}", Toast.LENGTH_LONG).show()
                                    }
                                },
                                border = BorderStroke(1.dp, GoldPrimary),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFFBEB)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_stmt_pdf_${txn.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Download PDF Proof",
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("PDF", color = Color(0xFF92400E), fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }

                            when {
                                txn.status == TransactionStatus.PENDING -> {
                                    IconButton(
                                        onClick = {
                                            repository.approveTransaction(txn.id, agentRemark = "Success")
                                            Toast.makeText(context, "Success: ₹${txn.amount.toInt()}", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Mark Success", tint = StmtSuccessText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            repository.rejectTransaction(txn.id, reason = "Rejected by Admin")
                                            Toast.makeText(context, "Rejected", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Reject", tint = StmtFailedText, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { refundTargetTxn = txn }
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = "Refund", tint = StmtRefundText, modifier = Modifier.size(17.dp))
                                    }
                                }
                                !isRefEntry && !isRefundedOrig && (txn.type == TransactionType.DEPOSIT || txn.type == TransactionType.WITHDRAWAL) -> {
                                    OutlinedButton(
                                        onClick = { refundTargetTxn = txn },
                                        border = BorderStroke(1.dp, StmtRefundText.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = null, tint = StmtRefundText, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Refund", color = StmtRefundText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                else -> {}
                            }
                        }
                    }

                    HorizontalDivider(
                        color = StmtDivider,
                        thickness = if (index == filteredTxns.lastIndex) 1.dp else 0.8.dp
                    )
                }
            }
        }
    }

    refundTargetTxn?.let { target ->
        IssueRefundDialog(
            txn = target,
            onDismiss = { refundTargetTxn = null },
            onConfirmRefund = { reason, wallet, creditToWallet ->
                val result = repository.processRefundTransaction(
                    txnId = target.id,
                    reason = reason,
                    targetWallet = wallet,
                    creditToWallet = creditToWallet
                )
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                refundTargetTxn = null
            }
        )
    }

    receiptProofState?.let { (txn, exportRes, playerUser) ->
        val verifyCode = remember(txn) { StatementExporter.buildTransactionProofHash(txn) }
        val proofText = remember(txn, playerUser, adminConfig.merchantUpiId) {
            StatementExporter.buildTransactionProofText(
                txn = txn,
                playerName = txn.userName.ifBlank { playerUser?.name ?: "Player" },
                playerId = playerUser?.id.orEmpty(),
                merchantUpiId = adminConfig.merchantUpiId,
                currentWalletBalance = playerUser?.wallet?.totalBalance
            )
        }
        AlertDialog(
            onDismissRequest = { receiptProofState = null },
            containerColor = DarkSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = GoldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Payment Proof PDF Ready",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${txn.type.title} • ₹${String.format(Locale.US, "%.2f", txn.amount)} • ${txn.status.label.uppercase(Locale.US)}",
                                color = if (txn.status == TransactionStatus.APPROVED) NeonGreen else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text("Player: ${txn.userName} (+91 ${txn.userMobile})", color = TextPrimary, fontSize = 11.5.sp)
                            Text("Txn ID: ${txn.id}", color = TextSecondary, fontSize = 10.5.sp)
                            if (txn.utrNumber.isNotBlank()) {
                                Text("UTR / Ref: ${txn.utrNumber}", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Text("Verify Code: $verifyCode", color = NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                            if (playerUser != null) {
                                Text(
                                    "Current Wallet: ₹${String.format(Locale.US, "%.2f", playerUser.wallet.totalBalance)}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = "Saved: ${exportRes.savedLocationLabel}",
                        color = TextSecondary,
                        fontSize = 10.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { StatementExporter.openExportedFile(context, exportRes) },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("OPEN PDF", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                StatementExporter.shareExportedFile(
                                    context,
                                    exportRes,
                                    "Payment Proof Receipt - ${txn.id}"
                                )
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("SHARE", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(proofText))
                            Toast.makeText(context, "Proof details copied!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = GoldLight, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Proof Summary Text", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { receiptProofState = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", color = TextSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun IssueRefundDialog(
    txn: TransactionRecord,
    onDismiss: () -> Unit,
    onConfirmRefund: (reason: String, targetWallet: String, creditToWallet: Boolean) -> Unit
) {
    var reason by remember(txn.id) { mutableStateOf("Payment failed / Refunded to wallet") }
    var targetWallet by remember(txn.id) {
        mutableStateOf(if (txn.type == TransactionType.WITHDRAWAL) "WINNINGS" else "DEPOSIT")
    }
    var creditToWallet by remember(txn.id) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Replay, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Process Refund • ₹${txn.amount.toInt()}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${txn.userName} (+91 ${txn.userMobile})", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Txn ID: ${txn.id} • ${txn.type.title}", color = TextSecondary, fontSize = 11.sp)
                        if (txn.utrNumber.isNotBlank()) {
                            Text("UTR: ${txn.utrNumber}", color = GoldPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Credit Player Wallet", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = creditToWallet,
                        onCheckedChange = { creditToWallet = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                    )
                }

                if (creditToWallet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("DEPOSIT" to "Deposit Wallet", "WINNINGS" to "Winnings Wallet").forEach { (key, label) ->
                            val selected = targetWallet == key
                            OutlinedButton(
                                onClick = { targetWallet = key },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) GoldPrimary.copy(alpha = 0.2f) else DarkCardSurface
                                ),
                                border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(label, color = if (selected) GoldLight else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Refund Reason / Remark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "UPI payment failed / debited",
                            "Duplicate UTR recharge",
                            "Withdrawal reversed to wallet",
                            "Network error refund"
                        )
                    ) { preset ->
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clickable { reason = preset }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(preset, color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRefund(reason, targetWallet, creditToWallet) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_refund_btn")
            ) {
                Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("CONFIRM REFUND", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun StmtHeaderCell(title: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width)) {
        Text(
            text = title,
            color = StmtTextMuted,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun StatementStatusPill(status: TransactionStatus, isRefunded: Boolean = false) {
    val (bg, fg, label) = if (isRefunded) {
        Triple(StmtRefundBg, StmtRefundText, "Refunded")
    } else {
        when (status) {
            TransactionStatus.APPROVED -> Triple(StmtSuccessBg, StmtSuccessText, "Success")
            TransactionStatus.PENDING -> Triple(StmtPendingBg, StmtPendingText, "Pending")
            TransactionStatus.REJECTED -> Triple(StmtFailedBg, StmtFailedText, "Rejected")
        }
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun StatementTypePill(type: TransactionType, isRefundEntry: Boolean = false) {
    val (bg, fg, label) = if (isRefundEntry) {
        Triple(StmtRefundBg, StmtRefundText, "Refund")
    } else {
        when (type) {
            TransactionType.DEPOSIT -> Triple(StmtDepositBg, StmtDepositText, "Deposit")
            TransactionType.WITHDRAWAL -> Triple(StmtWithdrawBg, StmtWithdrawText, "Withdraw")
            else -> Triple(StmtHeaderBg, StmtTextMuted, type.title.take(10))
        }
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
