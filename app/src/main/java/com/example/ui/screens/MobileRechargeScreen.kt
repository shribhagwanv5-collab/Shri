package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.MobileRechargeCatalog
import com.example.model.MobileRechargeRecord
import com.example.model.RechargeStatus
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MobileRechargeScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToDeposit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val allRecharges by repository.mobileRecharges.collectAsState()

    val myRecharges = remember(allRecharges, currentUser?.mobileNumber) {
        val mob = currentUser?.mobileNumber.orEmpty()
        allRecharges.filter { it.userMobile == mob }.sortedByDescending { it.timestamp }
    }

    var selectedOperator by remember { mutableStateOf("Jio") }
    var rechargeNumber by remember { mutableStateOf("") }
    var selectedCircle by remember { mutableStateOf("All India") }
    var showCircleDropdown by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("299") }
    var selectedPlanLabel by remember { mutableStateOf("1.5GB/Day • Unlimited • 28 Days") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var successBanner by remember { mutableStateOf<String?>(null) }

    val plans = remember(selectedOperator) { MobileRechargeCatalog.popularPlansFor(selectedOperator) }
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Bar
        Surface(
            color = DarkSurface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("recharge_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = GoldLight
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mobile Recharge",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "Jio • Airtel • Vi • BSNL Prepaid",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Wallet Balance",
                            tint = GoldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "₹${String.format(Locale.US, "%.2f", walletBalance)}",
                            color = TextGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!successBanner.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NeonGreen.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = successBanner.orEmpty(),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { successBanner = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 1.5% Cashback + 24 Hours SLA Highlight Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = GoldPrimary.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎁 1.5% Instant Cashback",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "24 hours ke andar recharge successful ho jayega",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp
                            )
                        }
                        val previewCashback = remember(parsedAmount) {
                            MobileRechargeCatalog.computeCashback(parsedAmount)
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = if (previewCashback > 0.0) "+₹${String.format(Locale.US, "%.2f", previewCashback)}" else "1.5% BACK",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Form Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        Brush.verticalGradient(listOf(GoldPrimary.copy(alpha = 0.6f), DarkBorder))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = GoldPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Prepaid Mobile Recharge Request",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }

                        // SIM Provider / Operator selector (realistic branded cards)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SimCard, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Select SIM Provider (Jio / Airtel / Vi / BSNL)",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MobileRechargeCatalog.operators.forEach { op ->
                                val isSel = selectedOperator == op
                                val opAccent = telecomOperatorAccent(op)
                                val opSub = telecomOperatorTagline(op)
                                Surface(
                                    color = if (isSel) opAccent.copy(alpha = 0.22f) else DarkCardSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSel) 1.8.dp else 1.dp,
                                        color = if (isSel) opAccent else DarkBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 82.dp)
                                        .clickable {
                                            selectedOperator = op
                                            val first = MobileRechargeCatalog.popularPlansFor(op).getOrNull(2)
                                                ?: MobileRechargeCatalog.popularPlansFor(op).firstOrNull()
                                            if (first != null) {
                                                amountText = first.amount.toInt().toString()
                                                selectedPlanLabel = "${first.dataBenefit} • ${first.validity}"
                                            }
                                        }
                                        .testTag("recharge_op_${op.lowercase()}")
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
                                        if (isSel) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = NeonGreen,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .align(Alignment.TopEnd)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.Center)
                                                .padding(top = 4.dp, bottom = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            SimOperatorEmblem(operator = op, size = 38.dp)
                                            Text(
                                                text = op,
                                                color = if (isSel) Color.White else TextPrimary,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = opSub,
                                                color = if (isSel) GoldLight else TextMuted,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Mobile Number input
                        OutlinedTextField(
                            value = rechargeNumber,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(10)
                                rechargeNumber = digits
                                errorMessage = null
                            },
                            label = { Text("10-Digit Mobile Number") },
                            placeholder = { Text("Enter number to recharge") },
                            leadingIcon = { Icon(Icons.Default.Call, contentDescription = null, tint = GoldPrimary) },
                            trailingIcon = {
                                val myMob = currentUser?.mobileNumber.orEmpty()
                                if (myMob.length == 10 && rechargeNumber != myMob) {
                                    TextButton(onClick = { rechargeNumber = myMob }) {
                                        Text("My No.", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = GoldLight,
                                unfocusedLabelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recharge_number_input")
                        )

                        // Circle selector
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = selectedCircle,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Telecom Circle / State") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = GoldPrimary) },
                                trailingIcon = {
                                    IconButton(onClick = { showCircleDropdown = true }) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Circle", tint = GoldLight)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedLabelColor = GoldLight,
                                    unfocusedLabelColor = TextSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCircleDropdown = true }
                            )
                            DropdownMenu(
                                expanded = showCircleDropdown,
                                onDismissRequest = { showCircleDropdown = false },
                                modifier = Modifier.background(DarkSurface)
                            ) {
                                MobileRechargeCatalog.circles.forEach { circle ->
                                    DropdownMenuItem(
                                        text = { Text(circle, color = TextPrimary, fontSize = 13.sp) },
                                        onClick = {
                                            selectedCircle = circle
                                            showCircleDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        // Popular Plans Horizontal Strip
                        Text(
                            text = "Popular $selectedOperator Plans",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(plans) { plan ->
                                val isSel = parsedAmount == plan.amount
                                Surface(
                                    color = if (isSel) GoldPrimary.copy(alpha = 0.2f) else DarkCardSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) GoldPrimary else DarkBorder),
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clickable {
                                            amountText = plan.amount.toInt().toString()
                                            selectedPlanLabel = "${plan.dataBenefit} • ${plan.validity}"
                                            errorMessage = null
                                        }
                                        .testTag("recharge_plan_${plan.amount.toInt()}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "₹${plan.amount.toInt()}",
                                                color = if (isSel) GoldLight else TextPrimary,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 16.sp
                                            )
                                            if (plan.tag.isNotBlank()) {
                                                Surface(
                                                    color = GoldPrimary.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = plan.tag,
                                                        color = GoldLight,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Black,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = plan.validity,
                                            color = NeonGreen,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = plan.dataBenefit,
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Custom amount input
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { input ->
                                val cleaned = input.filter { it.isDigit() || it == '.' }.take(7)
                                amountText = cleaned
                                selectedPlanLabel = "Custom Recharge"
                                errorMessage = null
                            },
                            label = { Text("Recharge Amount (₹10 – ₹10,000)") },
                            leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = GoldPrimary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = GoldLight,
                                unfocusedLabelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recharge_amount_input")
                        )

                        // Info banner
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "24 hours ke andar recharge successful ho jayega aur aapko 1.5% cashback seedhe wallet me milega. Reject hone par pura paisa wallet me refund hoga.",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = NeonRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (parsedAmount > walletBalance && parsedAmount > 0.0) {
                            OutlinedButton(
                                onClick = onNavigateToDeposit,
                                border = BorderStroke(1.dp, GoldPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = GoldLight, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Balance kam hai • Add Money karein",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                errorMessage = null
                                when {
                                    rechargeNumber.length != 10 -> {
                                        errorMessage = "Kripya sahi 10-digit mobile number daalein."
                                    }
                                    parsedAmount < 10.0 || parsedAmount > 10_000.0 -> {
                                        errorMessage = "Recharge amount ₹10 se ₹10,000 ke beech hona chahiye."
                                    }
                                    walletBalance < parsedAmount -> {
                                        errorMessage = "Insufficient wallet balance (₹${String.format(Locale.US, "%.2f", walletBalance)}). Pehle Add Money karein."
                                    }
                                    else -> {
                                        showConfirmDialog = true
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("recharge_submit_btn")
                        ) {
                            Icon(Icons.Default.SendToMobile, contentDescription = null, tint = DarkBackground)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (parsedAmount >= 10.0) "REQUEST RECHARGE ₹${parsedAmount.toInt()}" else "SUBMIT RECHARGE REQUEST",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Recharge History (${myRecharges.size})",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Live Admin Status",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            if (myRecharges.isEmpty()) {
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
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = TextMuted, modifier = Modifier.size(30.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Abhi tak koi mobile recharge request nahi hai.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                items(myRecharges, key = { it.id }) { item ->
                    PlayerRechargeHistoryCard(record = item)
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = DarkSurface,
            title = {
                Text("Confirm Recharge Request", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Number: +91 $rechargeNumber", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Operator: $selectedOperator ($selectedCircle)", color = TextSecondary, fontSize = 12.sp)
                    Text("Plan: $selectedPlanLabel", color = TextSecondary, fontSize = 12.sp)
                    val confirmCashback = MobileRechargeCatalog.computeCashback(parsedAmount)
                    Text("Amount: ₹${String.format(Locale.US, "%.2f", parsedAmount)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    Text("Cashback (1.5%): +₹${String.format(Locale.US, "%.2f", confirmCashback)}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "24 hours ke andar recharge successful ho jayega aur ₹${String.format(Locale.US, "%.2f", confirmCashback)} cashback wallet me credit hoga.",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        val res = repository.submitMobileRechargeRequest(
                            rechargeNumber = rechargeNumber,
                            operator = selectedOperator,
                            circle = selectedCircle,
                            amount = parsedAmount,
                            planLabel = selectedPlanLabel
                        )
                        res.onSuccess { rec ->
                            successBanner = "Recharge Request ${rec.id} sent to Admin Panel! (+91 ${rec.rechargeNumber} • ₹${rec.amount.toInt()} ${rec.operator})"
                            Toast.makeText(context, "✅ Recharge request sent to Admin!", Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Recharge request failed"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("recharge_confirm_btn")
                ) {
                    Text("Confirm & Send", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlayerRechargeHistoryCard(record: MobileRechargeRecord) {
    val statusColor = Color(record.status.colorHex)
    val sdf = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SimOperatorEmblem(operator = record.operator, size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "+91 ${record.rechargeNumber} (${record.operator})",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${record.id} • ${sdf.format(Date(record.timestamp))}",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${String.format(Locale.US, "%.2f", record.amount)}",
                        color = TextGold,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Surface(
                        color = statusColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = record.status.label.uppercase(),
                            color = statusColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (record.planLabel.isNotBlank()) {
                Text("Plan: ${record.planLabel} • ${record.circle}", color = TextSecondary, fontSize = 11.sp)
            }
            val expectedCashback = if (record.cashbackAmount > 0.0) record.cashbackAmount else MobileRechargeCatalog.computeCashback(record.amount)
            when (record.status) {
                RechargeStatus.PENDING -> Text(
                    text = "⏱ 24 hours ke andar successful hoga • Cashback: +₹${String.format(Locale.US, "%.2f", expectedCashback)} (1.5%)",
                    color = GoldLight,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                RechargeStatus.SUCCESS -> Text(
                    text = "🎁 1.5% Cashback Credited: +₹${String.format(Locale.US, "%.2f", expectedCashback)}",
                    color = NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black
                )
                RechargeStatus.REJECTED -> Unit
            }
            if (record.operatorRefId.isNotBlank()) {
                Text("Operator Ref / TXN ID: ${record.operatorRefId}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (record.adminRemark.isNotBlank()) {
                Text(
                    text = if (record.status == RechargeStatus.REJECTED) "Note (Refunded): ${record.adminRemark}" else "Note: ${record.adminRemark}",
                    color = if (record.status == RechargeStatus.REJECTED) NeonRed else TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

fun telecomOperatorAccent(operator: String): Color = when (operator.lowercase()) {
    "jio" -> Color(0xFF0A66FF)
    "airtel" -> Color(0xFFE40000)
    "vi" -> Color(0xFFED1C24)
    else -> Color(0xFF00A651)
}

fun telecomOperatorTagline(operator: String): String = when (operator.lowercase()) {
    "jio" -> "True 5G"
    "airtel" -> "5G Plus"
    "vi" -> "Hero Unl."
    else -> "Bharat 4G"
}

@Composable
fun SimOperatorEmblem(
    operator: String,
    size: androidx.compose.ui.unit.Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    when (operator.lowercase()) {
        "jio" -> {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0A2885),
                border = BorderStroke(1.5.dp, Color(0xFF4F93FF)),
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Jio",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = (size.value * 0.34f).sp,
                        letterSpacing = (-0.5).sp
                    )
                }
            }
        }
        "airtel" -> {
            Surface(
                shape = CircleShape,
                color = Color(0xFFE40000),
                border = BorderStroke(1.5.dp, Color(0xFFFF7A7A)),
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "airtel",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (size.value * 0.25f).sp,
                        letterSpacing = (-0.3).sp
                    )
                }
            }
        }
        "vi" -> {
            Surface(
                shape = CircleShape,
                color = Color(0xFFED1C24),
                border = BorderStroke(1.5.dp, Color(0xFFFFD100)),
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "V",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = (size.value * 0.34f).sp
                        )
                        Text(
                            text = "I",
                            color = Color(0xFFFFD100),
                            fontWeight = FontWeight.Black,
                            fontSize = (size.value * 0.34f).sp
                        )
                    }
                }
            }
        }
        else -> {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0054A6),
                border = BorderStroke(1.5.dp, Color(0xFF00C853)),
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "BSNL",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = (size.value * 0.24f).sp,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}
