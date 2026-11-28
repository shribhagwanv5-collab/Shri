package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ENACH_BANKS = listOf(
    "State Bank of India",
    "HDFC Bank",
    "ICICI Bank",
    "Axis Bank",
    "Kotak Mahindra Bank",
    "Punjab National Bank"
)

@Composable
fun ENachMandateScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToDeposit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Surface(
            color = EmeraldVelvetSurface,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("enach_screen_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "e-NACH & AADHAAR e-MANDATE",
                            color = GoldCream,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ANGPT MINING • UIDAI Aadhaar e-Sign & NPCI",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = NeonGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "NPCI LIVE",
                        color = NeonGreen,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        ENachMandateModule(
            repository = repository,
            onNavigateToDeposit = onNavigateToDeposit,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ENachMandateModule(
    repository: GameRepository,
    onNavigateToDeposit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val allMandates by repository.eNachMandates.collectAsState()

    val userMobile = currentUser?.mobileNumber.orEmpty()
    val myMandates = remember(allMandates, userMobile) {
        allMandates.filter { it.userMobile == userMobile }
    }
    val activeMandates = remember(myMandates) {
        myMandates.filter { it.status == ENachMandateStatus.ACTIVE }
    }
    val totalActiveLimit = remember(activeMandates) {
        activeMandates.sumOf { it.maxAmountInr }
    }

    // Registration form state
    var selectedBank by remember(currentUser?.savedBank?.bankName) {
        mutableStateOf(currentUser?.savedBank?.bankName?.ifBlank { "State Bank of India" } ?: "State Bank of India")
    }
    var holderName by remember(currentUser?.name, currentUser?.savedBank?.holderName) {
        mutableStateOf(currentUser?.savedBank?.holderName?.ifBlank { currentUser?.name ?: "" } ?: (currentUser?.name ?: ""))
    }
    var accountNumber by remember(currentUser?.savedBank?.accountNumber) {
        mutableStateOf(currentUser?.savedBank?.accountNumber ?: "")
    }
    var confirmAccountNumber by remember(currentUser?.savedBank?.accountNumber) {
        mutableStateOf(currentUser?.savedBank?.accountNumber ?: "")
    }
    var ifscCode by remember(currentUser?.savedBank?.ifscCode) {
        mutableStateOf(currentUser?.savedBank?.ifscCode ?: "")
    }
    var maxLimitText by remember { mutableStateOf("25000") }
    var selectedFrequency by remember { mutableStateOf(ENachFrequency.MONTHLY) }
    var selectedAuthMode by remember { mutableStateOf(ENachAuthMode.AADHAAR_ESIGN) }
    var aadhaarNumberInput by remember { mutableStateOf("") }
    var showAadhaarDigits by remember { mutableStateOf(false) }
    var aadhaarUidaiConsent by remember { mutableStateOf(true) }
    var linkedPlanText by remember { mutableStateOf("Auto-Invest SIP & Wallet Top-Up") }
    var consentChecked by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Dialog states
    var pendingESignMandate by remember { mutableStateOf<ENachMandateRecord?>(null) }
    var otpInput by remember { mutableStateOf("") }
    var autoDebitMandate by remember { mutableStateOf<ENachMandateRecord?>(null) }
    var autoDebitAmtText by remember { mutableStateOf("1000") }

    val ifscValid = remember(ifscCode) { ENachMandateCodec.isValidIfsc(ifscCode) }
    val aadhaarValid = remember(aadhaarNumberInput) { ENachMandateCodec.isValidAadhaarOrVid(aadhaarNumberInput) }
    val accountMatch = remember(accountNumber, confirmAccountNumber) {
        ENachMandateCodec.isValidAccountNumber(accountNumber) &&
            accountNumber.filter { it.isDigit() } == confirmAccountNumber.filter { it.isDigit() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("enach_mandate_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = "NPCI e-NACH",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "NPCI e-NACH AUTO-DEBIT",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "Bank Auto-SIP & Instant Wallet Top-Up via NPCI",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "AADHAAR / NPCI",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Active Mandates", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = "${activeMandates.size} / ${myMandates.size}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                        }
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Approved Auto-Limit", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = "₹${String.format(Locale.US, "%,.0f", totalActiveLimit)}",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!adminConfig.isENachMandateEnabled) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.PauseCircle, contentDescription = "Paused", tint = NeonRed, modifier = Modifier.size(34.dp))
                        Text("e-NACH MANDATE PAUSED BY ADMIN", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text("New e-NACH registrations are currently paused by Admin.", color = TextSecondary, fontSize = 11.5.sp)
                    }
                }
            }
        } else {
            // 2. Register New e-NACH Mandate Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "REGISTER NEW e-NACH BANK MANDATE",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )

                        Text("Select Bank", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ENACH_BANKS) { bank ->
                                val isSel = selectedBank.equals(bank, ignoreCase = true)
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedBank = bank },
                                    label = {
                                        Text(
                                            text = bank.replace(" Bank", "").replace("State Bank of India", "SBI").replace("Punjab National", "PNB"),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    modifier = Modifier.testTag("enach_bank_chip_${bank.take(4).lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = selectedBank,
                            onValueChange = { selectedBank = it },
                            label = { Text("Bank Name") },
                            leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = "Bank Name", tint = GoldPrimary) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_bank_name_input")
                        )

                        OutlinedTextField(
                            value = holderName,
                            onValueChange = { holderName = it },
                            label = { Text("Account Holder Full Name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = "Holder Name", tint = GoldPrimary) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_holder_name_input")
                        )

                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { raw -> accountNumber = raw.filter { it.isDigit() }.take(18) },
                            label = { Text("Bank Account Number (9-18 Digits)") },
                            leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = "Account Number", tint = GoldPrimary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_account_number_input")
                        )

                        OutlinedTextField(
                            value = confirmAccountNumber,
                            onValueChange = { raw -> confirmAccountNumber = raw.filter { it.isDigit() }.take(18) },
                            label = { Text("Confirm Bank Account Number") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (accountMatch) Icons.Default.CheckCircle else Icons.Default.VerifiedUser,
                                    contentDescription = "Confirm Account",
                                    tint = if (accountMatch) NeonGreen else GoldPrimary
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_confirm_account_input")
                        )

                        OutlinedTextField(
                            value = ifscCode,
                            onValueChange = { raw -> ifscCode = raw.uppercase(Locale.US).filter { it.isLetterOrDigit() }.take(11) },
                            label = { Text("11-Character Bank IFSC (e.g. SBIN0001234)") },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = "IFSC Code", tint = if (ifscValid) NeonGreen else GoldPrimary) },
                            trailingIcon = {
                                if (ifscCode.isNotBlank()) {
                                    Text(
                                        text = if (ifscValid) "VALID" else "CHECK",
                                        color = if (ifscValid) NeonGreen else WarningOrange,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_ifsc_input")
                        )

                        OutlinedTextField(
                            value = maxLimitText,
                            onValueChange = { raw -> if (raw.all { it.isDigit() }) maxLimitText = raw.take(7) },
                            label = { Text("Max Auto-Debit Mandate Limit (₹500 - ₹10,00,000)") },
                            leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = "Max Limit", tint = GoldPrimary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enach_max_limit_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("5000", "25000", "100000", "500000").forEach { preset ->
                                val isSel = maxLimitText == preset
                                Surface(
                                    color = if (isSel) GoldPrimary else DarkCardSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .clickable { maxLimitText = preset }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "₹${preset.toInt() / 1000}K",
                                            color = if (isSel) DarkBackground else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        Text("Debit Frequency", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ENachFrequency.entries) { freq ->
                                FilterChip(
                                    selected = selectedFrequency == freq,
                                    onClick = { selectedFrequency = freq },
                                    label = { Text(freq.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        Text("Verification Method", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        ENachAuthMode.entries.forEach { mode ->
                            val isSel = selectedAuthMode == mode
                            Surface(
                                color = if (isSel) EmeraldVelvetSurface else DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isSel) EmeraldAccent else DarkBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAuthMode = mode }
                                    .testTag("enach_auth_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = isSel, onClick = { selectedAuthMode = mode })
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(mode.label, color = if (isSel) GoldCream else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                            if (mode == ENachAuthMode.AADHAAR_ESIGN) {
                                                Surface(
                                                    color = GoldPrimary.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "UIDAI OTP",
                                                        color = GoldPrimary,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 9.sp,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(mode.subtitle, color = TextSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        if (selectedAuthMode == ENachAuthMode.AADHAAR_ESIGN) {
                            Surface(
                                color = EmeraldVelvetSurface.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = "Aadhaar Card e-Mandate",
                                            tint = GoldPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "AADHAAR CARD e-MANDATE DETAILS",
                                            color = GoldCream,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }

                                    OutlinedTextField(
                                        value = aadhaarNumberInput,
                                        onValueChange = { raw -> aadhaarNumberInput = raw.filter { it.isDigit() }.take(16) },
                                        label = { Text("12-Digit Aadhaar Number or 16-Digit VID") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Fingerprint,
                                                contentDescription = "Aadhaar Number",
                                                tint = if (aadhaarValid) NeonGreen else GoldPrimary
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showAadhaarDigits = !showAadhaarDigits },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("enach_aadhaar_visibility_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (showAadhaarDigits) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (showAadhaarDigits) "Hide Aadhaar Digits" else "Show Aadhaar Digits",
                                                    tint = TextSecondary
                                                )
                                            }
                                        },
                                        visualTransformation = if (showAadhaarDigits) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("enach_aadhaar_input")
                                    )

                                    if (aadhaarNumberInput.isNotBlank()) {
                                        val maskedPreview = ENachMandateCodec.maskAadhaarOrVid(aadhaarNumberInput)
                                        Text(
                                            text = if (aadhaarValid) {
                                                "Valid UIDAI Number • Stored Masked Only: $maskedPreview"
                                            } else {
                                                "Enter valid 12-digit Aadhaar (Verhoeff verified) or 16-digit VID"
                                            },
                                            color = if (aadhaarValid) NeonGreen else WarningOrange,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { aadhaarUidaiConsent = !aadhaarUidaiConsent },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = aadhaarUidaiConsent,
                                            onCheckedChange = { aadhaarUidaiConsent = it },
                                            modifier = Modifier.testTag("enach_aadhaar_consent_checkbox")
                                        )
                                        Text(
                                            text = "I authorize UIDAI Aadhaar OTP e-Sign for NPCI e-Mandate. Full Aadhaar is never stored (masked last 4 digits only).",
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = linkedPlanText,
                            onValueChange = { linkedPlanText = it },
                            label = { Text("Mandate Purpose / Linked Mining Plan") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { consentChecked = !consentChecked },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it },
                                modifier = Modifier.testTag("enach_consent_checkbox")
                            )
                            Text(
                                text = "I authorize ANGPT MINING & NPCI to debit up to my configured mandate limit for wallet top-up & mining SIPs.",
                                color = TextSecondary,
                                fontSize = 10.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!statusBanner.isNullOrBlank()) {
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = statusBanner ?: "",
                                    color = GoldLight,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Submit Actions
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (!consentChecked) {
                                        Toast.makeText(context, "Kripya authorization checkbox tick karein", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (selectedAuthMode == ENachAuthMode.AADHAAR_ESIGN && !aadhaarUidaiConsent) {
                                        Toast.makeText(context, "Kripya UIDAI Aadhaar e-Sign consent checkbox tick karein", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val maxAmt = maxLimitText.toDoubleOrNull() ?: 0.0
                                    val regRes = repository.registerENachMandate(
                                        bankName = selectedBank,
                                        accountNumber = accountNumber,
                                        confirmAccountNumber = confirmAccountNumber,
                                        ifscCode = ifscCode,
                                        accountHolderName = holderName,
                                        maxAmountInr = maxAmt,
                                        frequency = selectedFrequency,
                                        authMode = selectedAuthMode,
                                        linkedPlanTitle = linkedPlanText,
                                        aadhaarNumberOrVid = if (selectedAuthMode == ENachAuthMode.AADHAAR_ESIGN) aadhaarNumberInput else ""
                                    )
                                    regRes.onSuccess { mandate ->
                                        aadhaarNumberInput = ""
                                        statusBanner = if (mandate.authMode == ENachAuthMode.AADHAAR_ESIGN) {
                                            "Aadhaar e-Mandate ${mandate.umrn} (${mandate.aadhaarMasked}) registered! Enter 6-digit UIDAI Aadhaar OTP to activate."
                                        } else {
                                            "Mandate ${mandate.umrn} registered! Complete 6-digit NPCI e-Sign OTP to activate."
                                        }
                                        otpInput = ""
                                        pendingESignMandate = mandate
                                    }.onFailure { err ->
                                        statusBanner = err.message
                                        Toast.makeText(context, err.message ?: "Registration failed", Toast.LENGTH_LONG).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("enach_register_esign_btn")
                            ) {
                                Icon(
                                    imageVector = if (selectedAuthMode == ENachAuthMode.AADHAAR_ESIGN) Icons.Default.Fingerprint else Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = DarkBackground
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (selectedAuthMode == ENachAuthMode.AADHAAR_ESIGN) {
                                        "REGISTER & VERIFY AADHAAR e-SIGN OTP"
                                    } else {
                                        "REGISTER & VERIFY NPCI e-SIGN OTP"
                                    },
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. My Registered Mandates Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MY REGISTERED MANDATES (${myMandates.size})",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
                TextButton(onClick = onNavigateToDeposit) {
                    Text("UPI / Wallet Deposit", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        if (myMandates.isEmpty()) {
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
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = "No Mandates", tint = TextSecondary, modifier = Modifier.size(34.dp))
                        Text("Abhi koi e-NACH Mandate register nahi hai", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Upar apna Bank Account aur IFSC bharkar automatic SIP aur fast wallet top-up ke liye e-NACH Mandate chalu karein.", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        } else {
            items(myMandates, key = { it.id }) { m ->
                val statusColor = Color(m.status.colorHex)
                val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enach_mandate_card_${m.id}")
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
                                Text(m.bankName, color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("UMRN: ${m.umrn}", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = m.status.label.uppercase(Locale.US),
                                    color = statusColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("${m.accountHolderName} • A/C ${m.maskedAccountNumber} • IFSC ${m.ifscCode}", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text("Max Limit: ₹${String.format(Locale.US, "%,.0f", m.maxAmountInr)} (${m.frequency.label}) • ${m.authMode.label}", color = GoldLight, fontSize = 11.sp)
                                if (m.aadhaarMasked.isNotBlank()) {
                                    Text(
                                        text = "Aadhaar e-Sign: ${m.aadhaarMasked}${if (m.eSignTxnRef.isNotBlank()) " • Ref ${m.eSignTxnRef}" else ""}",
                                        color = NeonGreen,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text("Debited: ₹${String.format(Locale.US, "%,.2f", m.totalDebitedInr)} (${m.totalDebitsCount} txns) • Created ${dateFmt.format(Date(m.createdAtMs))}", color = TextSecondary, fontSize = 10.sp)
                                if (m.remarks.isNotBlank()) {
                                    Text(m.remarks, color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (m.status) {
                                ENachMandateStatus.PENDING_ESIGN -> {
                                    Button(
                                        onClick = {
                                            otpInput = ""
                                            pendingESignMandate = m
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("enach_esign_btn_${m.id}")
                                    ) {
                                        Text("Complete e-Sign OTP", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                }

                                ENachMandateStatus.ACTIVE -> {
                                    Button(
                                        onClick = {
                                            autoDebitAmtText = minOf(1000.0, m.maxAmountInr).toInt().toString()
                                            autoDebitMandate = m
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("enach_autodebit_btn_${m.id}")
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Auto-Debit Top-Up", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            repository.toggleENachMandatePause(m.id, pause = true)
                                                .onSuccess { Toast.makeText(context, "Mandate paused", Toast.LENGTH_SHORT).show() }
                                        },
                                        border = BorderStroke(1.dp, WarningOrange),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Pause", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }

                                ENachMandateStatus.PAUSED -> {
                                    Button(
                                        onClick = {
                                            repository.toggleENachMandatePause(m.id, pause = false)
                                                .onSuccess { Toast.makeText(context, "Mandate resumed", Toast.LENGTH_SHORT).show() }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Text("Resume Mandate", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                }

                                else -> {}
                            }

                            if (m.status != ENachMandateStatus.CANCELLED && m.status != ENachMandateStatus.REJECTED) {
                                OutlinedButton(
                                    onClick = {
                                        repository.cancelENachMandate(m.id)
                                            .onSuccess { Toast.makeText(context, "Mandate cancelled", Toast.LENGTH_SHORT).show() }
                                    },
                                    border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text("Cancel", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // e-Sign OTP Verification Dialog
    pendingESignMandate?.let { mandate ->
        val isAadhaar = mandate.authMode == ENachAuthMode.AADHAAR_ESIGN
        AlertDialog(
            onDismissRequest = { pendingESignMandate = null },
            containerColor = DarkSurface,
            titleContentColor = GoldCream,
            title = {
                Text(
                    text = if (isAadhaar) "UIDAI Aadhaar e-Sign OTP" else "NPCI e-Sign Verification",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${mandate.bankName} (${mandate.maskedAccountNumber}) • UMRN ${mandate.umrn}",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    if (isAadhaar && mandate.aadhaarMasked.isNotBlank()) {
                        Surface(
                            color = EmeraldVelvetSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Aadhaar: ${mandate.aadhaarMasked} • Ref: ${mandate.eSignTxnRef}",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isAadhaar) {
                            "Enter the 6-digit UIDAI Aadhaar OTP to sign your auto-debit e-Mandate up to ₹${String.format(Locale.US, "%,.0f", mandate.maxAmountInr)}."
                        } else {
                            "Enter the 6-digit e-Sign / Bank OTP to authorize recurring auto-debit up to ₹${String.format(Locale.US, "%,.0f", mandate.maxAmountInr)}."
                        },
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { raw -> otpInput = raw.filter { it.isDigit() }.take(6) },
                        label = { Text(if (isAadhaar) "6-Digit Aadhaar e-Sign OTP" else "6-Digit e-Sign OTP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enach_esign_otp_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.verifyENachMandateESign(mandate.id, otpInput)
                            .onSuccess { updated ->
                                pendingESignMandate = null
                                statusBanner = "Mandate ${updated.umrn} is now ${updated.status.label}!"
                                Toast.makeText(context, "e-NACH ${updated.status.label}!", Toast.LENGTH_LONG).show()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, err.message ?: "Invalid OTP", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    modifier = Modifier.testTag("enach_confirm_otp_btn")
                ) {
                    Text("VERIFY & ACTIVATE", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingESignMandate = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // 1-Tap Auto-Debit Top-Up Dialog
    autoDebitMandate?.let { mandate ->
        AlertDialog(
            onDismissRequest = { autoDebitMandate = null },
            containerColor = DarkSurface,
            titleContentColor = GoldCream,
            title = { Text("e-NACH Auto-Debit Top-Up", fontWeight = FontWeight.Black, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Debit from ${mandate.bankName} ${mandate.maskedAccountNumber} (Max: ₹${String.format(Locale.US, "%,.0f", mandate.maxAmountInr)})",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                    OutlinedTextField(
                        value = autoDebitAmtText,
                        onValueChange = { raw -> autoDebitAmtText = raw.filter { it.isDigit() } },
                        label = { Text("Amount to Top-Up (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enach_autodebit_amount_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(500, 1000, 5000, 10000).filter { it <= mandate.maxAmountInr }.forEach { preset ->
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { autoDebitAmtText = preset.toString() }
                            ) {
                                Text(
                                    text = "₹$preset",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = autoDebitAmtText.toDoubleOrNull() ?: 0.0
                        repository.executeENachAutoDebitDeposit(mandate.id, amt)
                            .onSuccess { txn ->
                                autoDebitMandate = null
                                statusBanner = "₹${txn.amount.toInt()} auto-debited via ${mandate.umrn} to Wallet!"
                                Toast.makeText(context, "₹${txn.amount.toInt()} credited via e-NACH!", Toast.LENGTH_LONG).show()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, err.message ?: "Auto-debit failed", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    modifier = Modifier.testTag("enach_autodebit_confirm_btn")
                ) {
                    Text("DEBIT NOW", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { autoDebitMandate = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
