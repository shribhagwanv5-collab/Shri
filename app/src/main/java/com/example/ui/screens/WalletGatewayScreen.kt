package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.util.ImageUtils
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.CryptoRoiCalculator
import com.example.model.TransactionRecord
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.User
import com.example.util.BiometricAuthHelper
import com.example.util.GmailAlertSender
import com.example.util.StatementExportResult
import com.example.util.StatementExporter
import com.example.ui.theme.*

enum class WalletTab { DEPOSIT, WITHDRAW, PASSBOOK }

enum class PaymentCategory(val title: String, val icon: ImageVector) {
    UPI_APPS("UPI Apps", Icons.Default.QrCodeScanner),
    DEBIT_CREDIT_CARD("Debit / Credit Card", Icons.Default.CreditCard),
    NET_BANKING("Net Banking", Icons.Default.AccountBalance),
    WALLETS("Wallets", Icons.Default.AccountBalanceWallet)
}

@Composable
fun WalletGatewayScreen(
    repository: GameRepository,
    initialTab: WalletTab = WalletTab.DEPOSIT,
    initialPassbookFilter: String = "DEP_WITHDRAW",
    initialDepositAmount: Double? = null,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit = {},
    onOpenAllGameHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    val context = LocalContext.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val transactions by repository.transactions.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Top Header
        Surface(color = DarkSurface, shadowElevation = 4.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PAYMENT & WALLET",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                fontSize = 15.sp,
                                letterSpacing = 0.8.sp
                            )
                        )
                    }

                    // 24x7 Customer Support Icon in Wallet Header
                    Surface(
                        color = DarkSurfaceVariant,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onOpenSupport() }
                            .testTag("wallet_support_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.SupportAgent,
                                contentDescription = "24x7 Customer Service",
                                tint = NeonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Compact Balance summary card with direct Refresh action
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkCardSurface),
                    shape = RoundedCornerShape(10.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.4f), DarkBorder))),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TOTAL BALANCE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 9.sp
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "₹${String.format("%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = TextGold,
                                    fontSize = 15.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Compact Refresh Button (रिफ्रेश बैलेंस)
                        Surface(
                            color = DarkSurfaceVariant,
                            shape = RoundedCornerShape(7.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.4f), DarkBorder))),
                            modifier = Modifier
                                .clickable {
                                    val res = repository.refreshUserBalance()
                                    res.onSuccess { u ->
                                        Toast.makeText(context, "✅ Balance Refreshed: ₹${String.format("%.2f", u.wallet.totalBalance)}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .testTag("wallet_refresh_balance_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = GoldPrimary, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("REFRESH", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "WINNINGS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 9.sp
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "₹${String.format("%.2f", currentUser?.wallet?.winningsBalance ?: 0.0)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = NeonGreen,
                                    fontSize = 14.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Tab Switcher
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = DarkSurface,
                    contentColor = GoldPrimary
                ) {
                    Tab(
                        selected = selectedTab == WalletTab.DEPOSIT,
                        onClick = { selectedTab = WalletTab.DEPOSIT },
                        text = { Text("Deposit", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == WalletTab.WITHDRAW,
                        onClick = { selectedTab = WalletTab.WITHDRAW },
                        text = { Text("Withdraw", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == WalletTab.PASSBOOK,
                        onClick = { selectedTab = WalletTab.PASSBOOK },
                        text = { Text("Passbook", fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }

        // Dynamic Promo Banner (Admin Configured)
        if (adminConfig.bannerCustomImageUrl.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val walletBannerModel = remember(adminConfig.bannerCustomImageUrl) {
                        ImageUtils.toCoilModel(adminConfig.bannerCustomImageUrl)
                    }
                    if (walletBannerModel != null) {
                        AsyncImage(
                            model = walletBannerModel,
                            contentDescription = "Wallet Banner",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = adminConfig.bannerTitle.ifBlank { "VIP REWARDS ACTIVE" },
                                fontWeight = FontWeight.Black,
                                color = TextGold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = adminConfig.bannerBadge.ifBlank { "INSTANT UPI CASHOUT 24x7" },
                                color = GoldLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            WalletTab.DEPOSIT -> DepositTab(repository, adminConfig.merchantUpiId, adminConfig.minDepositAmount, adminConfig.maxDepositAmount, initialDepositAmount)
            WalletTab.WITHDRAW -> WithdrawTab(repository, currentUser?.wallet?.winningsBalance ?: 0.0, adminConfig.minWithdrawalAmount)
            WalletTab.PASSBOOK -> PassbookTab(
                transactions = transactions,
                userMobile = currentUser?.mobileNumber ?: "",
                userName = currentUser?.name ?: "Player",
                userId = currentUser?.id ?: "",
                initialFilter = initialPassbookFilter,
                isMiningOnly = isMiningOnly,
                onOpenAllGameHistory = onOpenAllGameHistory
            )
        }
    }
}

@Composable
fun DepositTab(
    repository: GameRepository,
    merchantUpiId: String,
    minDeposit: Double = 100.0,
    maxDeposit: Double = 50000.0,
    initialDepositAmount: Double? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()

    val startingAmount = remember(minDeposit, initialDepositAmount) {
        (initialDepositAmount ?: minDeposit).coerceAtLeast(minDeposit)
    }
    var depositAmount by remember(startingAmount) { mutableStateOf(startingAmount) }
    var customAmountText by remember(startingAmount) { mutableStateOf(startingAmount.toInt().toString()) }
    var selectedMethod by remember { mutableStateOf(PaymentCategory.UPI_APPS) }
    var utrNumber by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var autoOpenGmail by remember { mutableStateOf(repository.isAutoOpenGmailAppEnabled()) }
    var lastGmailPayload by remember { mutableStateOf<Triple<List<String>, String, String>?>(null) }

    val triggerDepositGmailAlert = {
        val latestTxn = repository.transactions.value.firstOrNull { it.type == TransactionType.DEPOSIT }
        if (latestTxn != null) {
            val payload = repository.buildGmailPayloadForTransaction(latestTxn, currentUser)
            lastGmailPayload = payload
            if (autoOpenGmail && !repository.isSilentAutoGmailConfigured() && payload.first.isNotEmpty()) {
                GmailAlertSender.openGmailAppCompose(context, payload.first, payload.second, payload.third)
            }
        }
    }

    // Payment Screenshot Upload & Automatic UTR Extraction State
    var uploadedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var uploadedReceiptBase64 by remember { mutableStateOf("") }
    var isOcrScanning by remember { mutableStateOf(false) }
    var ocrDetectedUtr by remember { mutableStateOf<String?>(null) }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            uploadedReceiptUri = uri
            isOcrScanning = true
            ocrDetectedUtr = null
            statusMessage = "🔍 स्क्रीनशॉट से UTR स्कैन हो रहा है..."

            coroutineScope.launch {
                val b64 = ImageUtils.uriToBase64(context, uri)
                if (b64 != null) {
                    uploadedReceiptBase64 = b64
                }

                val bmp = ImageUtils.uriToBitmap(context, uri)
                if (bmp != null) {
                    ImageUtils.extractUtrFromBitmap(bmp) { foundUtr ->
                        isOcrScanning = false
                        if (!foundUtr.isNullOrBlank()) {
                            utrNumber = foundUtr.trim()
                            ocrDetectedUtr = foundUtr.trim()
                            statusMessage = "✅ रसीद से UTR नंबर ($foundUtr) ऑटो-डिटेक्ट होकर भर गया है! नीचे सबमिट करें।"
                            Toast.makeText(context, "✅ UTR नंबर भर गया: $foundUtr", Toast.LENGTH_LONG).show()
                        } else {
                            statusMessage = "📸 रसीद अपलोड हो गई। यदि UTR खाली है तो कृपया रसीद देखकर 12 अंक टाइप करें।"
                        }
                    }
                } else {
                    isOcrScanning = false
                }
            }
        }
    }

    // 10-Minute Live QR Countdown Timer (600s)
    var qrSecondsRemaining by remember { mutableStateOf(600) }

    LaunchedEffect(depositAmount) {
        qrSecondsRemaining = 600
        while (qrSecondsRemaining > 0) {
            kotlinx.coroutines.delay(1000L)
            qrSecondsRemaining--
        }
    }

    // Card Details state
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }
    var cardHolder by remember { mutableStateOf("") }
    var isProcessingCard by remember { mutableStateOf(false) }

    // Net Banking & Wallet selection
    var selectedBank by remember { mutableStateOf("State Bank of India") }
    var selectedWalletName by remember { mutableStateOf("Paytm Wallet") }

    // Automatic 3-UPI Gateway Rotation (जितनी बार Deposit खोले, अगली UPI ID अपने आप दिखे)
    val availableUpis = remember(
        adminConfig.merchantUpiId,
        adminConfig.merchantUpiId2,
        adminConfig.merchantUpiId3
    ) { repository.getAvailableUpiIds(adminConfig) }

    var activeUpiPair by remember { mutableStateOf(repository.getNextRotatingUpiId(advance = true)) }

    LaunchedEffect(
        adminConfig.merchantUpiId,
        adminConfig.merchantUpiId2,
        adminConfig.merchantUpiId3,
        adminConfig.isAutoRotateUpiEnabled
    ) {
        if (activeUpiPair.first !in availableUpis || !adminConfig.isAutoRotateUpiEnabled) {
            activeUpiPair = repository.getNextRotatingUpiId(advance = false)
        }
    }

    val activeUpiId = activeUpiPair.first.ifBlank { merchantUpiId }
    val activeUpiSlot = activeUpiPair.second
    val merchantPayeeName = if (isMiningOnly) "ANGPT%20MINING" else "51CLUB"

    val upiIntentUrl = "upi://pay?pa=$activeUpiId&pn=$merchantPayeeName&am=$depositAmount&cu=INR"

    val selectedCoupon by repository.selectedTopUpCoupon.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (selectedCoupon != null) {
            item {
                val cpn = selectedCoupon!!
                val previewBonus = ((depositAmount * cpn.bonusPercent) / 100.0).coerceAtMost(cpn.maxBonusAmount)
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF331117)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFFB5855)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_deposit_coupon_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎟️ COUPON APPLIED: ${cpn.bonusPercent}% EXTRA (${cpn.code})",
                                color = Color(0xFFFF8A80),
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Extra +₹${String.format("%.0f", previewBonus)} bonus on ₹${depositAmount.toInt()} deposit (Up to ₹${cpn.maxBonusAmount.toInt()})",
                                color = GoldLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { repository.clearSelectedTopUpCoupon() }) {
                            Text("Remove", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Step 1: Select Amount
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.4f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. SELECT RECHARGE AMOUNT (INR)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = GoldLight)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Dynamic Preset chips based on minDeposit
                    val presetChips = listOf(minDeposit, 200.0, 500.0, 1000.0, 2000.0).distinct().sorted()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        presetChips.forEach { amt ->
                            val isSelected = depositAmount == amt
                            Surface(
                                color = if (isSelected) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clickable {
                                        depositAmount = amt
                                        customAmountText = amt.toInt().toString()
                                    }
                                    .padding(2.dp)
                            ) {
                                Text(
                                    text = "₹${amt.toInt()}",
                                    color = if (isSelected) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = {
                            customAmountText = it
                            val parsed = it.toDoubleOrNull()
                            if (parsed != null && parsed > 0) {
                                depositAmount = parsed
                            }
                        },
                        label = { Text("Enter Amount (Min ₹${minDeposit.toInt()} - Max ₹${maxDeposit.toInt()})") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, focusedLabelColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Step 2: Choose Payment Category
        item {
            Text(
                text = "2. CHOOSE PAYMENT METHOD",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary)
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(PaymentCategory.entries) { cat ->
                    val isSel = selectedMethod == cat
                    Surface(
                        color = if (isSel) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(if (isSel) GoldPrimary else DarkBorder, DarkBorder))),
                        modifier = Modifier
                            .clickable { selectedMethod = cat }
                            .testTag("payment_category_${cat.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(cat.icon, contentDescription = cat.title, tint = if (isSel) DarkBackground else GoldLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(cat.title, color = if (isSel) DarkBackground else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Step 3: Payment Category Specific View
        item {
            when (selectedMethod) {
                PaymentCategory.UPI_APPS -> {
                    // UPI Apps View (PhonePe, Google Pay, Paytm, BHIM + BharatPe Merchant)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("⚡ 1-CLICK PAY VIA UPI APPS", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = NeonGreen))
                            Spacer(modifier = Modifier.height(10.dp))

                            // UPI App Launch Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UpiAppLaunchButton(
                                    appName = "PhonePe",
                                    color = Color(0xFF5F259F),
                                    onClick = { launchUpiApp(context, upiIntentUrl, "com.phonepe.app") },
                                    modifier = Modifier.weight(1f)
                                )
                                UpiAppLaunchButton(
                                    appName = "Google Pay",
                                    color = Color(0xFF1A73E8),
                                    onClick = { launchUpiApp(context, upiIntentUrl, "com.google.android.apps.nbu.paisa.user") },
                                    modifier = Modifier.weight(1f)
                                )
                                UpiAppLaunchButton(
                                    appName = "Paytm",
                                    color = Color(0xFF00B9F5),
                                    onClick = { launchUpiApp(context, upiIntentUrl, "net.one97.paytm") },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Generic "All UPI Apps" Button
                            Button(
                                onClick = { launchUpiApp(context, upiIntentUrl, null) },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Payment, contentDescription = null, tint = DarkBackground)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("PAY ₹${depositAmount.toInt()} VIA ANY UPI APP", color = DarkBackground, fontWeight = FontWeight.Black)
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = DarkBorder)
                            Spacer(modifier = Modifier.height(14.dp))

                            // BharatPe Merchant QR & Live QR Display
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkCardSurface),
                                shape = RoundedCornerShape(14.dp),
                                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("SCAN & PAY UPI QR CODE", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                        }
                                        Surface(
                                            color = NeonGreen.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "₹${depositAmount.toInt()}",
                                                color = NeonGreen,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // 10-Minute Live Countdown Timer Pill & Dynamic Progress Bar
                                    val qrMinutes = qrSecondsRemaining / 60
                                    val qrSeconds = qrSecondsRemaining % 60
                                    val qrTimeText = String.format("%02d:%02d", qrMinutes, qrSeconds)
                                    val qrProgress = (qrSecondsRemaining / 600f).coerceIn(0f, 1f)
                                    val timerStatusColor = when {
                                        qrSecondsRemaining > 300 -> NeonGreen
                                        qrSecondsRemaining > 120 -> GoldPrimary
                                        else -> NeonRed
                                    }

                                    Surface(
                                        color = timerStatusColor.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = CardDefaults.outlinedCardBorder().copy(
                                            brush = Brush.horizontalGradient(listOf(timerStatusColor, timerStatusColor.copy(alpha = 0.4f)))
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Timer,
                                                        contentDescription = "Timer",
                                                        tint = timerStatusColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (qrSecondsRemaining > 0) "QR VALID FOR: $qrTimeText MINS" else "⚠️ QR CODE EXPIRED",
                                                        color = timerStatusColor,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 12.sp,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                }

                                                Text(
                                                    text = "${(qrProgress * 100).toInt()}% TIME",
                                                    color = timerStatusColor,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = { qrProgress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp)),
                                                color = timerStatusColor,
                                                trackColor = DarkSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Real Dynamic UPI QR Code View
                                    val upiPayload = "upi://pay?pa=$activeUpiId&pn=$merchantPayeeName&am=$depositAmount&cu=INR"
                                    val encodedPayload = java.net.URLEncoder.encode(upiPayload, "UTF-8")
                                    val qrCodeImageUrl = "https://api.qrserver.com/v1/create-qr-code/?size=500x500&margin=8&data=$encodedPayload"

                                    if (qrSecondsRemaining > 0) {
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(12.dp),
                                            shadowElevation = 4.dp,
                                            modifier = Modifier
                                                .size(200.dp)
                                                .clickable { showQrDialog = true }
                                                .padding(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                // Fallback Canvas QR
                                                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                                                    val w = size.width
                                                    val h = size.height
                                                    drawRect(Color.Black, Offset(0f, 0f), Size(w * 0.28f, h * 0.28f))
                                                    drawRect(Color.White, Offset(w * 0.05f, h * 0.05f), Size(w * 0.18f, h * 0.18f))
                                                    drawRect(Color.Black, Offset(w * 0.08f, h * 0.08f), Size(w * 0.12f, h * 0.12f))

                                                    drawRect(Color.Black, Offset(w * 0.72f, 0f), Size(w * 0.28f, h * 0.28f))
                                                    drawRect(Color.White, Offset(w * 0.77f, h * 0.05f), Size(w * 0.18f, h * 0.18f))
                                                    drawRect(Color.Black, Offset(w * 0.80f, h * 0.08f), Size(w * 0.12f, h * 0.12f))

                                                    drawRect(Color.Black, Offset(0f, h * 0.72f), Size(w * 0.28f, h * 0.28f))
                                                    drawRect(Color.White, Offset(w * 0.05f, h * 0.77f), Size(w * 0.18f, h * 0.18f))
                                                    drawRect(Color.Black, Offset(w * 0.08f, h * 0.80f), Size(w * 0.12f, h * 0.12f))

                                                    for (r in 3..13) {
                                                        for (c in 3..13) {
                                                            if ((r * 11 + c * 17) % 3 == 0) {
                                                                drawRect(Color.Black, Offset(w * (c / 16f), h * (r / 16f)), Size(w * 0.05f, h * 0.05f))
                                                            }
                                                        }
                                                    }
                                                }

                                                // Real Coil AsyncImage online QR code overlay
                                                AsyncImage(
                                                    model = qrCodeImageUrl,
                                                    contentDescription = "UPI Payment QR Code",
                                                    modifier = Modifier.fillMaxSize().padding(8.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        // Expired State Box
                                        Surface(
                                            color = DarkBackground,
                                            shape = RoundedCornerShape(12.dp),
                                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, DarkBorder))),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(Icons.Default.HourglassDisabled, contentDescription = null, tint = NeonRed, modifier = Modifier.size(36.dp))
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("10-MINUTE QR CODE HAS EXPIRED", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                                Text("Security timeout reached. Please generate a fresh QR to continue payment.", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Button(
                                                    onClick = {
                                                        activeUpiPair = repository.getNextRotatingUpiId(advance = true)
                                                        qrSecondsRemaining = 600
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = DarkBackground)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("GENERATE FRESH QR (10 MINS)", color = DarkBackground, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Kisi bhi UPI App se Scan karein", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        OutlinedButton(
                                            onClick = {
                                                activeUpiPair = repository.getNextRotatingUpiId(advance = true)
                                                qrSecondsRemaining = 600
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = GoldLight, modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (availableUpis.size > 1) "Next UPI / Reset" else "Reset 10m",
                                                color = GoldLight,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text("PhonePe • Google Pay • Paytm • BHIM • Cred", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)

                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(color = DarkBorder)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Merchant UPI ID Copy Bar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(DarkSurfaceVariant)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text("OFFICIAL MERCHANT UPI ID", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                if (availableUpis.size > 1) {
                                                    Surface(color = NeonGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                                                        Text(
                                                            text = "🔄 GATEWAY #$activeUpiSlot/${availableUpis.size}",
                                                            color = NeonGreen,
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(activeUpiId, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                        }

                                        Button(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(activeUpiId))
                                                Toast.makeText(context, "UPI ID Copied!", Toast.LENGTH_SHORT).show()
                                                statusMessage = "Copied UPI ID: $activeUpiId"
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("COPY UPI", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PaymentCategory.DEBIT_CREDIT_CARD -> {
                    // Card Payment Form
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("💳 DEBIT / CREDIT CARD", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                                Text("Visa • Master • RuPay", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = cardNumber,
                                onValueChange = { if (it.length <= 16) cardNumber = it },
                                label = { Text("16-Digit Card Number") },
                                leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null, tint = GoldPrimary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = cardExpiry,
                                    onValueChange = { if (it.length <= 5) cardExpiry = it },
                                    label = { Text("MM/YY") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = cardCvv,
                                    onValueChange = { if (it.length <= 3) cardCvv = it },
                                    label = { Text("CVV") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = cardHolder,
                                onValueChange = { cardHolder = it },
                                label = { Text("Cardholder Name") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    if (cardNumber.length >= 12 && cardCvv.length >= 3) {
                                        isProcessingCard = true
                                        val simulatedUtr = "CARD${System.currentTimeMillis() % 100000000}"
                                        val ok = repository.depositViaGateway(depositAmount, simulatedUtr, "Card: *${cardNumber.takeLast(4)}")
                                        if (ok) {
                                            triggerDepositGmailAlert()
                                            statusMessage = "✅ Card Payment Initiated (Ref: $simulatedUtr). Awaiting gateway settlement."
                                        } else {
                                            statusMessage = "Failed to initiate card payment."
                                        }
                                        isProcessingCard = false
                                        cardNumber = ""
                                        cardCvv = ""
                                    } else {
                                        statusMessage = "Please enter valid 16-digit card and 3-digit CVV"
                                    }
                                },
                                enabled = !isProcessingCard,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(
                                    text = if (isProcessingCard) "PROCESSING..." else "PAY ₹${depositAmount.toInt()} VIA CARD",
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }

                PaymentCategory.NET_BANKING -> {
                    // Net Banking View
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("🏦 POPULAR INDIAN BANKS", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                            Spacer(modifier = Modifier.height(10.dp))

                            listOf("State Bank of India", "HDFC Bank", "ICICI Bank", "Axis Bank", "Punjab National Bank", "Kotak Mahindra Bank").forEach { bank ->
                                val isSel = selectedBank == bank
                                Surface(
                                    color = if (isSel) DarkCardSurface else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedBank = bank }
                                        .padding(vertical = 4.dp, horizontal = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = isSel, onClick = { selectedBank = bank })
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(bank, color = if (isSel) GoldLight else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    val netUtr = "NET${System.currentTimeMillis() % 100000000}"
                                    val ok = repository.depositViaGateway(depositAmount, netUtr, "NetBanking: $selectedBank")
                                    if (ok) {
                                        triggerDepositGmailAlert()
                                        statusMessage = "✅ Net Banking deposit order created ($selectedBank). Ref: $netUtr"
                                    } else {
                                        statusMessage = "Failed to create net banking order."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("PAY ₹${depositAmount.toInt()} WITH $selectedBank", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                }

                PaymentCategory.WALLETS -> {
                    // Wallets View
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("👛 DIGITAL WALLETS", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                            Spacer(modifier = Modifier.height(10.dp))

                            listOf("Paytm Wallet", "PhonePe Wallet", "Amazon Pay", "Mobikwik Wallet").forEach { w ->
                                val isSel = selectedWalletName == w
                                Surface(
                                    color = if (isSel) DarkCardSurface else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedWalletName = w }
                                        .padding(vertical = 4.dp, horizontal = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = isSel, onClick = { selectedWalletName = w })
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(w, color = if (isSel) GoldLight else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    val wUtr = "WLT${System.currentTimeMillis() % 100000000}"
                                    val ok = repository.depositViaGateway(depositAmount, wUtr, "Wallet: $selectedWalletName")
                                    if (ok) {
                                        triggerDepositGmailAlert()
                                        statusMessage = "✅ Payment initiated with $selectedWalletName (Ref: $wUtr)."
                                    } else {
                                        statusMessage = "Failed to initiate wallet payment."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("LINK & PAY ₹${depositAmount.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }

        // Step 4: UTR Submission Card (For UPI/BharatPe)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. UPLOAD PAYMENT SCREENSHOT & SUBMIT UTR",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = GoldLight)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "पेमेंट करने के बाद स्क्रीनशॉट अपलोड करें। हमारा AI सिस्टम रसीद से 12-अंक का UTR नंबर अपने आप निकालकर ऑटो-सबमिट कर देगा!",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // 📸 Payment Screenshot Upload Button
                    Surface(
                        color = if (uploadedReceiptUri != null) Color(0xFF0F2316) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (uploadedReceiptUri != null) NeonGreen else GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                receiptPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (uploadedReceiptUri != null) Icons.Default.CheckCircle else Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = if (uploadedReceiptUri != null) NeonGreen else GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uploadedReceiptUri != null) "📸 रसीद सेलेक्ट हो गई (बदलने के लिए टैप करें)" else "📸 पेमेंट स्क्रीनशॉट / रसीद अपलोड करें",
                                    color = if (uploadedReceiptUri != null) NeonGreen else GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            if (uploadedReceiptUri != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                AsyncImage(
                                    model = uploadedReceiptUri,
                                    contentDescription = "Uploaded Receipt Preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black)
                                )
                            }
                        }
                    }

                    // OCR Scanning Progress Indicator
                    if (isOcrScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .padding(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = GoldPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("🔍 AI स्कैनर रसीद से 12-अंक का UTR नंबर निकाल रहा है...", color = GoldLight, fontSize = 12.sp)
                        }
                    }

                    // ⚡ Automatic UTR Detected Card & Quick 1-Click Auto Submit
                    if (ocrDetectedUtr != null && !isOcrScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF06331A)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, NeonGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ऑटो-डिटेक्टेड UTR: $ocrDetectedUtr", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        val success = repository.depositViaGateway(depositAmount, utrNumber, "UPI (Auto OCR Verified)", uploadedReceiptBase64)
                                        if (success) {
                                            triggerDepositGmailAlert()
                                            statusMessage = "✅ UTR $utrNumber और स्क्रीनशॉट सबमिट हो गया! एडमिन अप्रूव करते ही ₹${depositAmount.toInt()} वॉलेट में जुड़ जाएंगे।"
                                            utrNumber = ""
                                            ocrDetectedUtr = null
                                            uploadedReceiptUri = null
                                            uploadedReceiptBase64 = ""
                                            Toast.makeText(context, "✅ UTR ऑटो-सबमिट हो गया!", Toast.LENGTH_LONG).show()
                                        } else {
                                            statusMessage = "Failed to submit. Please check details."
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Default.FlashOn, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("⚡ ऑटो-सबमिट करें (CONFIRM ₹${depositAmount.toInt()})", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Manual UTR Input Field (With Paste from Clipboard & Auto-Detected Highlight)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = utrNumber,
                            onValueChange = { utrNumber = it },
                            label = { Text(if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) "✅ UTR नंबर (फोटो से ऑटो भरा गया)" else "12-Digit UTR / Transaction Ref No.") },
                            leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = if (utrNumber.isNotBlank()) NeonGreen else GoldPrimary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen else GoldPrimary,
                                focusedLabelColor = if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen else GoldPrimary,
                                unfocusedBorderColor = if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen.copy(alpha = 0.8f) else DarkBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("utr_number_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                val clip = clipboardManager.getText()?.text.orEmpty()
                                val digitsOnly = clip.filter { it.isDigit() }
                                if (digitsOnly.length >= 12) {
                                    utrNumber = digitsOnly.take(12)
                                    Toast.makeText(context, "UTR Pasted: $utrNumber", Toast.LENGTH_SHORT).show()
                                } else if (clip.isNotBlank()) {
                                    utrNumber = clip.trim()
                                    Toast.makeText(context, "Pasted: $utrNumber", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("PASTE", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            if (utrNumber.length >= 8) {
                                val success = repository.depositViaGateway(depositAmount, utrNumber, "UPI (BharatPe Gateway)", uploadedReceiptBase64)
                                if (success) {
                                    triggerDepositGmailAlert()
                                    statusMessage = "✅ UTR $utrNumber और स्क्रीनशॉट सबमिट हो गया! एडमिन अप्रूवल के लिए भेजा गया।"
                                    utrNumber = ""
                                    ocrDetectedUtr = null
                                    uploadedReceiptUri = null
                                    uploadedReceiptBase64 = ""
                                } else {
                                    statusMessage = "Failed to submit. Please check details."
                                }
                            } else {
                                statusMessage = "Please enter valid 12-digit UTR number"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_deposit_button")
                    ) {
                        Text("CONFIRM DEPOSIT (₹${depositAmount.toInt()})", color = DarkBackground, fontWeight = FontWeight.Black)
                    }

                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = statusMessage ?: "",
                            color = GoldLight,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (lastGmailPayload != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val p = lastGmailPayload!!
                                val opened = GmailAlertSender.openGmailAppCompose(context, p.first, p.second, p.third)
                                if (!opened) {
                                    Toast.makeText(context, "Gmail app nahi mila. Admin Gmail: ${adminConfig.adminAlertGmail}", Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, GoldPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkCardSurface),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("deposit_send_gmail_btn")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("📩 GMAIL PAR MESSAGE BHEJEIN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Shared Feedback Banner for Card / NetBanking / Wallet + Gmail Alert Preferences Card
        if (statusMessage != null && selectedMethod != PaymentCategory.UPI_APPS) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = statusMessage ?: "",
                            color = GoldLight,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (lastGmailPayload != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val p = lastGmailPayload!!
                                    GmailAlertSender.openGmailAppCompose(context, p.first, p.second, p.third)
                                },
                                border = BorderStroke(1.dp, GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("📩 GMAIL PAR MESSAGE BHEJEIN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item {
            WalletGmailAlertOptionCard(
                repository = repository,
                currentUser = currentUser,
                adminConfig = adminConfig,
                autoOpenGmail = autoOpenGmail,
                onAutoOpenChange = { enabled ->
                    autoOpenGmail = enabled
                    repository.setAutoOpenGmailAppEnabled(enabled)
                }
            )
        }
    }

    // BharatPe QR Code Dialog
    if (showQrDialog) {
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = GoldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("BharatPe Merchant QR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("Scan to Pay ₹${depositAmount.toInt()}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    val qrMinutes = qrSecondsRemaining / 60
                    val qrSeconds = qrSecondsRemaining % 60
                    val qrTimeText = String.format("%02d:%02d", qrMinutes, qrSeconds)
                    val timerStatusColor = when {
                        qrSecondsRemaining > 300 -> NeonGreen
                        qrSecondsRemaining > 120 -> GoldPrimary
                        else -> NeonRed
                    }

                    Surface(
                        color = timerStatusColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = if (qrSecondsRemaining > 0) "⏱️ VALID FOR: $qrTimeText MINS" else "⚠️ EXPIRED",
                            color = timerStatusColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Stylized Canvas QR Code
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(200.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            val w = size.width
                            val h = size.height
                            // Corner markers
                            drawRect(Color.Black, Offset(0f, 0f), Size(w * 0.28f, h * 0.28f))
                            drawRect(Color.White, Offset(w * 0.05f, h * 0.05f), Size(w * 0.18f, h * 0.18f))
                            drawRect(Color.Black, Offset(w * 0.08f, h * 0.08f), Size(w * 0.12f, h * 0.12f))

                            drawRect(Color.Black, Offset(w * 0.72f, 0f), Size(w * 0.28f, h * 0.28f))
                            drawRect(Color.White, Offset(w * 0.77f, h * 0.05f), Size(w * 0.18f, h * 0.18f))
                            drawRect(Color.Black, Offset(w * 0.80f, h * 0.08f), Size(w * 0.12f, h * 0.12f))

                            drawRect(Color.Black, Offset(0f, h * 0.72f), Size(w * 0.28f, h * 0.28f))
                            drawRect(Color.White, Offset(w * 0.05f, h * 0.77f), Size(w * 0.18f, h * 0.18f))
                            drawRect(Color.Black, Offset(w * 0.08f, h * 0.08f), Size(w * 0.12f, h * 0.12f))

                            // Grid pattern
                            for (r in 4..12) {
                                for (c in 4..12) {
                                    if ((r * 7 + c * 13) % 3 == 0) {
                                        drawRect(Color.Black, Offset(w * (c / 16f), h * (r / 16f)), Size(w * 0.05f, h * 0.05f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(activeUpiId, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Accepts PhonePe, GPay, Paytm & BHIM", color = TextMuted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(activeUpiId))
                        Toast.makeText(context, "UPI ID Copied!", Toast.LENGTH_SHORT).show()
                        showQrDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("Copy UPI & Close", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = DarkSurface
        )
    }
}

@Composable
fun UpiAppLaunchButton(
    appName: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(44.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = appName,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

fun launchUpiApp(context: android.content.Context, uriString: String, packageName: String?) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(uriString)
            if (packageName != null) {
                setPackage(packageName)
            }
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fallback: chooser
        try {
            val chooser = Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(uriString)), "Pay via UPI")
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No UPI app found. Please copy the UPI ID to pay.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun WithdrawTab(repository: GameRepository, winningsBalance: Double, minWithdrawal: Double) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val cryptoPositions by repository.cryptoPositions.collectAsState()
    val cryptoVaultLockEnabled by repository.cryptoVaultLockEnabled.collectAsState()
    val biometricAppLockEnabled by repository.biometricAppLockEnabled.collectAsState()
    val savedBank = currentUser?.savedBank

    val todayKey = remember { CryptoRoiCalculator.todayDateKey() }
    val myActivePlans = remember(cryptoPositions, currentUser?.mobileNumber) {
        cryptoPositions.filter { it.userMobile == currentUser?.mobileNumber.orEmpty() && it.isActive }
    }
    val eligibleDailyPlans = remember(myActivePlans, todayKey) {
        myActivePlans.filter { it.canWithdrawDailyToday(todayKey) }
    }
    val readyDailyAmount = remember(eligibleDailyPlans) {
        eligibleDailyPlans.sumOf { it.exactDailyAccrualInr }
    }

    var withdrawAmount by remember(minWithdrawal) { mutableStateOf(minWithdrawal.toInt().toString()) }
    var upiId by remember(savedBank) { mutableStateOf(savedBank?.upiId ?: "") }
    var bankAccount by remember(savedBank) { mutableStateOf(savedBank?.accountNumber ?: "") }
    var ifscCode by remember(savedBank) { mutableStateOf(savedBank?.ifscCode ?: "") }
    var holderName by remember(savedBank) { mutableStateOf(savedBank?.holderName ?: (currentUser?.name ?: "")) }
    var bankName by remember(savedBank) { mutableStateOf(savedBank?.bankName ?: "") }

    var isSavedAccountChecked by remember { mutableStateOf(true) }
    var requireWithdrawFingerprint by remember(cryptoVaultLockEnabled, biometricAppLockEnabled) {
        mutableStateOf(cryptoVaultLockEnabled || biometricAppLockEnabled)
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var saveSuccessNotice by remember { mutableStateOf<String?>(null) }
    var autoOpenGmail by remember { mutableStateOf(repository.isAutoOpenGmailAppEnabled()) }
    var lastWithdrawGmailPayload by remember { mutableStateOf<Triple<List<String>, String, String>?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Daily Plan Accrual Withdrawal Shortcut Card (Mining-only mode)
        if (isMiningOnly && myActivePlans.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1D18)),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (eligibleDailyPlans.isNotEmpty()) NeonGreen.copy(alpha = 0.75f) else GoldPrimary.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_daily_accrual_card")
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
                                    text = "DAILY PLAN ACCRUAL PAYOUT",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${eligibleDailyPlans.size}/${myActivePlans.size} Plans Ready Today • Ready: ₹${String.format("%.2f", readyDailyAmount)}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Surface(
                                color = if (eligibleDailyPlans.isNotEmpty()) NeonGreen.copy(alpha = 0.16f) else GoldPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (eligibleDailyPlans.isNotEmpty()) "READY TODAY" else "CLAIMED",
                                    color = if (eligibleDailyPlans.isNotEmpty()) NeonGreen else GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        val totalHourlyRate = myActivePlans.sumOf { it.hourlyYieldInr }
                        Text(
                            text = "Har 1 ghante (+₹${String.format("%.2f", totalHourlyRate)}/hr) daily profit automatically balance me add hota rehta hai, ya aap niche button se Daily Accrual claim kar sakte hain.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Button(
                            enabled = eligibleDailyPlans.isNotEmpty(),
                            onClick = {
                                val res = repository.withdrawAllEligibleDailyAccruals()
                                res.onSuccess { batch ->
                                    statusMessage = "✅ ₹${String.format("%.2f", batch.totalAmountInr)} daily accrual (${batch.plansWithdrawnCount} plan) withdrawable balance me credit ho gaya!"
                                    Toast.makeText(
                                        context,
                                        "✅ ₹${String.format("%.2f", batch.totalAmountInr)} credited to Withdrawable Balance!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Already claimed today", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (eligibleDailyPlans.isNotEmpty()) NeonGreen else DarkSurfaceVariant,
                                disabledContainerColor = DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("wallet_claim_daily_accrual_btn")
                        ) {
                            Text(
                                text = if (eligibleDailyPlans.isNotEmpty()) {
                                    "CLAIM DAILY ₹${String.format("%.2f", readyDailyAmount)} TO WITHDRAWABLE"
                                } else {
                                    "TODAY'S DAILY ACCRUAL CLAIMED"
                                },
                                color = if (eligibleDailyPlans.isNotEmpty()) DarkBackground else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Saved Account Summary Card (if already saved)
        if (savedBank?.isConfigured == true) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.8f), GoldPrimary.copy(alpha = 0.5f)))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SAVED WITHDRAWAL ACCOUNT", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Surface(
                                color = NeonGreen.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("AUTO-SAVED", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (savedBank.accountNumber.isNotBlank()) {
                            Text("🏦 Bank A/C: ${savedBank.accountNumber}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("🏛️ IFSC: ${savedBank.ifscCode} • Name: ${savedBank.holderName}", color = TextSecondary, fontSize = 12.sp)
                        }

                        if (savedBank.upiId.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("📱 UPI ID: ${savedBank.upiId}", color = TextGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "INSTANT WITHDRAWAL & ACCOUNT DETAILS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = TextPrimary)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Available to withdraw: ₹${String.format("%.2f", winningsBalance)} • Min: ₹${minWithdrawal.toInt()}",
                        color = NeonGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Withdrawal Amount Field
                    OutlinedTextField(
                        value = withdrawAmount,
                        onValueChange = { withdrawAmount = it },
                        label = { Text("Withdraw Amount (₹)") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_amount_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick chips for withdrawal based on minWithdrawal
                    val withdrawChips = listOf(minWithdrawal, 200.0, 500.0, 1000.0, 2000.0).distinct().sorted()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        withdrawChips.forEach { amt ->
                            val isSel = withdrawAmount == amt.toInt().toString()
                            Surface(
                                color = if (isSel) NeonGreen else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clickable { withdrawAmount = amt.toInt().toString() }
                                    .padding(1.dp)
                            ) {
                                Text(
                                    text = "₹${amt.toInt()}",
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Live Withdrawal GST & Net Payout Card (6% default, Admin-controlled)
                    val parsedWithdrawAmt = withdrawAmount.toDoubleOrNull() ?: 0.0
                    val gstPct = adminConfig.withdrawalGstPercent.coerceIn(0.0, 50.0)
                    val gstAmount = (parsedWithdrawAmt * (gstPct / 100.0)).coerceAtLeast(0.0)
                    val netReceivable = (parsedWithdrawAmt - gstAmount).coerceAtLeast(0.0)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_gst_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ACCOUNT PAYOUT GST SUMMARY", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                Surface(color = WarningOrange.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "${String.format("%.1f", gstPct)}% PAYOUT GST",
                                        color = WarningOrange,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Requested Gross Amount", color = TextSecondary, fontSize = 11.sp)
                                Text("₹${String.format("%.2f", parsedWithdrawAmt)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("GST Charge (${String.format("%.1f", gstPct)}%)", color = NeonRed, fontSize = 11.sp)
                                Text("- ₹${String.format("%.2f", gstAmount)}", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            HorizontalDivider(color = DarkBorder)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Cashout (UPI / Bank)", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                Text("₹${String.format("%.2f", netReceivable)}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("BANK ACCOUNT DETAILS (बैंक खाता)", color = TextGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Account Holder Name
                    OutlinedTextField(
                        value = holderName,
                        onValueChange = { holderName = it },
                        label = { Text("Account Holder Name (खाताधारक का नाम)") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = GoldPrimary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bank Account Number
                    OutlinedTextField(
                        value = bankAccount,
                        onValueChange = { bankAccount = it },
                        label = { Text("Bank Account Number (बैंक खाता नंबर)") },
                        leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // IFSC Code
                    OutlinedTextField(
                        value = ifscCode,
                        onValueChange = { ifscCode = it.uppercase() },
                        label = { Text("Bank IFSC Code (IFSC कोड e.g. SBIN0001234)") },
                        leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null, tint = GoldPrimary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bank Name (Optional)
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name (Optional e.g. SBI, PNB, HDFC)") },
                        leadingIcon = { Icon(Icons.Default.Domain, contentDescription = null, tint = TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("UPI PAYOUT (UPI आईडी)", color = TextGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    // UPI ID
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("Receiving UPI ID (e.g. 9876543210@upi, mobile@paytm)") },
                        leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = GoldPrimary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receiving_upi_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dedicated Save Account Details Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (bankAccount.isBlank() && upiId.isBlank()) {
                                    Toast.makeText(context, "Kripya Bank Account ya UPI ID likhein", Toast.LENGTH_SHORT).show()
                                    return@OutlinedButton
                                }
                                val res = repository.updateSavedBankAccount(
                                    accountNumber = bankAccount,
                                    ifscCode = ifscCode,
                                    holderName = holderName,
                                    bankName = bankName,
                                    upiId = upiId
                                )
                                if (res.isSuccess) {
                                    saveSuccessNotice = "✅ Bank Account & UPI ID safaltapoorvak save ho gaya!"
                                    Toast.makeText(context, "✅ Account Details Saved Successfully!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = ButtonDefaults.outlinedButtonBorder().copy(brush = Brush.horizontalGradient(listOf(GoldLight, DarkBorder))),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE ACCOUNT DETAILS", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    if (saveSuccessNotice != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(saveSuccessNotice ?: "", color = NeonGreen, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Fingerprint Lock Guard Switch for Payouts
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (requireWithdrawFingerprint) NeonGreen.copy(alpha = 0.55f) else DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Fingerprint, contentDescription = "Fingerprint Lock", tint = GoldPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Fingerprint Withdrawal Security", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Require biometric verification before payout", color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                            Switch(
                                checked = requireWithdrawFingerprint,
                                onCheckedChange = { requireWithdrawFingerprint = it },
                                modifier = Modifier.testTag("withdraw_fingerprint_switch")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val submitWithdrawalAction = {
                        val amt = withdrawAmount.toDoubleOrNull() ?: 0.0
                        val gstPct = adminConfig.withdrawalGstPercent.coerceIn(0.0, 50.0)
                        val netPay = (amt - amt * (gstPct / 100.0)).coerceAtLeast(0.0)
                        val res = repository.requestWithdrawal(
                            amount = amt,
                            upiId = upiId,
                            accountNumber = bankAccount,
                            ifscCode = ifscCode,
                            holderName = holderName,
                            bankName = bankName,
                            saveAccountDetails = isSavedAccountChecked
                        )
                        if (res.isSuccess) {
                            val latestWithdrawTxn = repository.transactions.value.firstOrNull { it.type == TransactionType.WITHDRAWAL }
                            if (latestWithdrawTxn != null) {
                                val payload = repository.buildGmailPayloadForTransaction(latestWithdrawTxn, currentUser)
                                lastWithdrawGmailPayload = payload
                                if (autoOpenGmail && !repository.isSilentAutoGmailConfigured() && payload.first.isNotEmpty()) {
                                    GmailAlertSender.openGmailAppCompose(context, payload.first, payload.second, payload.third)
                                }
                            }
                            statusMessage = "✅ Withdrawal submitted! Net Payout ₹${String.format("%.2f", netPay)} (after ${String.format("%.1f", gstPct)}% GST) sent for UPI/Bank approval."
                            Toast.makeText(context, "Withdrawal Request Submitted! Net ₹${String.format("%.2f", netPay)}", Toast.LENGTH_LONG).show()
                        } else {
                            statusMessage = res.exceptionOrNull()?.message ?: "Failed to process withdrawal"
                        }
                    }

                    // Confirm Withdrawal Button
                    Button(
                        onClick = {
                            val amt = withdrawAmount.toDoubleOrNull() ?: 0.0
                            if (amt < minWithdrawal || currentUser?.wallet?.winningsBalance ?: 0.0 < amt) {
                                submitWithdrawalAction()
                                return@Button
                            }
                            if (requireWithdrawFingerprint) {
                                BiometricAuthHelper.authenticate(
                                    context = context,
                                    title = "Verify Fingerprint for Payout",
                                    subtitle = "Confirm ₹${amt.toInt()} withdrawal via Fingerprint / PIN",
                                    onSuccess = { submitWithdrawalAction() },
                                    onError = { err ->
                                        statusMessage = "🔒 Biometric check failed: $err"
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            } else {
                                submitWithdrawalAction()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_withdraw_button")
                    ) {
                        Icon(
                            imageVector = if (requireWithdrawFingerprint) Icons.Default.Fingerprint else Icons.Default.Send,
                            contentDescription = null,
                            tint = DarkBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CONFIRM WITHDRAWAL (निकासी करें)", color = DarkBackground, fontWeight = FontWeight.Black)
                    }

                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = statusMessage ?: "",
                            color = if (statusMessage?.contains("✅") == true) NeonGreen else NeonRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (lastWithdrawGmailPayload != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val p = lastWithdrawGmailPayload!!
                                val opened = GmailAlertSender.openGmailAppCompose(context, p.first, p.second, p.third)
                                if (!opened) {
                                    Toast.makeText(context, "Gmail app nahi mila. Admin Gmail: ${adminConfig.adminAlertGmail}", Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, GoldPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = DarkCardSurface),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("withdraw_send_gmail_btn")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("📩 GMAIL PAR MESSAGE BHEJEIN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            WalletGmailAlertOptionCard(
                repository = repository,
                currentUser = currentUser,
                adminConfig = adminConfig,
                autoOpenGmail = autoOpenGmail,
                onAutoOpenChange = { enabled ->
                    autoOpenGmail = enabled
                    repository.setAutoOpenGmailAppEnabled(enabled)
                }
            )
        }
    }
}

@Composable
fun WalletGmailAlertOptionCard(
    repository: GameRepository,
    currentUser: User?,
    adminConfig: AdminConfig,
    autoOpenGmail: Boolean,
    onAutoOpenChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var gmailInput by remember(currentUser?.email) { mutableStateOf(currentUser?.email ?: "") }
    var alertsEnabled by remember(currentUser?.emailAlertsEnabled) { mutableStateOf(currentUser?.emailAlertsEnabled ?: true) }
    val isSilentConfigured = repository.isSilentAutoGmailConfigured()

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "📩 GMAIL MESSAGE OPTION",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                        Text(
                            text = if (isSilentConfigured)
                                "Auto-Email Active (${adminConfig.adminAlertGmail})"
                            else
                                "Deposit/Withdraw par Gmail alert (Admin: ${adminConfig.adminAlertGmail})",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = { enabled ->
                        alertsEnabled = enabled
                        repository.updateUserEmailPreferences(gmailInput, enabled)
                            .onSuccess {
                                Toast.makeText(
                                    context,
                                    if (enabled) "✅ Gmail Alerts ON" else "Gmail Alerts OFF",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .onFailure { e ->
                                Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_SHORT).show()
                            }
                    },
                    modifier = Modifier.testTag("wallet_gmail_alerts_switch")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = gmailInput,
                    onValueChange = { gmailInput = it.trim() },
                    label = { Text("Aapki Gmail ID (Receipt ke liye)") },
                    placeholder = { Text("example@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        focusedLabelColor = GoldPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wallet_gmail_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (gmailInput.isNotBlank() && !GmailAlertSender.isValidEmail(gmailInput)) {
                            Toast.makeText(context, "Kripya sahi Gmail ID dalein", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        repository.updateUserEmailPreferences(gmailInput, alertsEnabled)
                            .onSuccess {
                                Toast.makeText(context, "✅ Gmail ID Saved!", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { e ->
                                Toast.makeText(context, e.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("wallet_save_gmail_btn")
                ) {
                    Text("SAVE", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                color = DarkBackground,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Submit ke baad Gmail App auto-open karein",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = autoOpenGmail,
                        onCheckedChange = onAutoOpenChange,
                        modifier = Modifier.testTag("wallet_auto_open_gmail_switch")
                    )
                }
            }
        }
    }
}

@Composable
fun PassbookTab(
    transactions: List<TransactionRecord>,
    userMobile: String,
    userName: String = "Player",
    userId: String = "",
    initialFilter: String = "DEP_WITHDRAW",
    isMiningOnly: Boolean = false,
    onOpenAllGameHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var lastExportResult by remember { mutableStateOf<StatementExportResult?>(null) }

    val myAllTransactions = transactions.filter { it.userMobile == userMobile || it.userMobile.isEmpty() }
    val filteredTransactions = when (selectedFilter) {
        "DEP_WITHDRAW" -> myAllTransactions.filter { it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL }
        "DEPOSIT" -> myAllTransactions.filter { it.type == TransactionType.DEPOSIT }
        "WITHDRAWAL" -> myAllTransactions.filter { it.type == TransactionType.WITHDRAWAL }
        "PROFIT" -> myAllTransactions.filter {
            it.type == TransactionType.BONUS_CREDIT ||
                it.paymentMethod.contains("Hourly", ignoreCase = true) ||
                it.paymentMethod.contains("Daily Plan", ignoreCase = true)
        }
        "GAMES" -> myAllTransactions.filter { it.type == TransactionType.GAME_BET || it.type == TransactionType.GAME_WIN }
        "WINS" -> myAllTransactions.filter { it.type == TransactionType.GAME_WIN }
        else -> myAllTransactions
    }

    val totalDeposited = myAllTransactions.filter { it.type == TransactionType.DEPOSIT && it.status == TransactionStatus.APPROVED }.sumOf { it.amount }
    val totalWithdrawn = myAllTransactions.filter { it.type == TransactionType.WITHDRAWAL && it.status == TransactionStatus.APPROVED }.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Statement Summary & Real Binary PDF / CSV Export Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DEPOSIT & WITHDRAWAL STATEMENT",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = GoldLight)
                        )
                        Surface(color = DarkCardSurface, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "${filteredTransactions.size} Records",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Totals Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DarkCardSurface)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TOTAL DEPOSITS (जमा)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format("%.2f", totalDeposited)}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("TOTAL WITHDRAWALS (निकासी)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format("%.2f", totalWithdrawn)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Real Binary PDF & CSV Download Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // CSV (.CSV) Download Button
                        Button(
                            onClick = {
                                val res = StatementExporter.generateAndSaveCsvStatement(
                                    context = context,
                                    transactions = myAllTransactions,
                                    userMobile = userMobile,
                                    userName = userName,
                                    userId = userId,
                                    typeFilter = selectedFilter
                                )
                                lastExportResult = res
                                if (res.success) {
                                    Toast.makeText(context, "✅ CSV Downloaded: ${res.savedLocationLabel}", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "❌ CSV Failed: ${res.errorMessage}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("download_csv_statement_btn")
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("DOWNLOAD CSV", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        // Real Binary PDF Statement Download Button
                        Button(
                            onClick = {
                                val res = StatementExporter.generateAndSavePdfStatement(
                                    context = context,
                                    transactions = myAllTransactions,
                                    userMobile = userMobile,
                                    userName = userName,
                                    userId = userId,
                                    typeFilter = selectedFilter
                                )
                                lastExportResult = res
                                if (res.success) {
                                    Toast.makeText(context, "✅ PDF Downloaded: ${res.savedLocationLabel}", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "❌ PDF Failed: ${res.errorMessage}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("download_pdf_statement_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("DOWNLOAD PDF", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    if (lastExportResult?.success == true) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = NeonGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("✅ Statement Ready: ${lastExportResult!!.fileName}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(lastExportResult!!.savedLocationLabel, color = TextSecondary, fontSize = 10.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { StatementExporter.openExportedFile(context, lastExportResult!!) }) {
                                        Text("OPEN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { StatementExporter.shareExportedFile(context, lastExportResult!!) }) {
                                        Text("SHARE", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (!isMiningOnly) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenAllGameHistory,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = Color(0xFF42A5F5), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("OPEN ALL GAME BETTING HISTORY PAGE", color = Color(0xFF42A5F5), fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Filter Chips (Deposit+Withdraw / Deposits / Withdrawals / All / Game History / Wins)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterList = if (isMiningOnly) {
                    listOf(
                        "DEP_WITHDRAW" to "💳 बैंक स्टेटमेंट (DEP + WD)",
                        "PROFIT" to "⏱️ प्रॉफिट हिस्ट्री (PROFIT)",
                        "DEPOSIT" to "⬇️ डिपॉजिट (DEPOSITS)",
                        "WITHDRAWAL" to "⬆️ विथड्रॉल (WITHDRAWALS)",
                        "ALL" to "📋 सभी (ALL)"
                    )
                } else {
                    listOf(
                        "DEP_WITHDRAW" to "💳 बैंक स्टेटमेंट (DEP + WD)",
                        "DEPOSIT" to "⬇️ डिपॉजिट (DEPOSITS)",
                        "WITHDRAWAL" to "⬆️ विथड्रॉल (WITHDRAWALS)",
                        "ALL" to "📋 सभी (ALL)",
                        "GAMES" to "🎮 गेम हिस्ट्री (GAMES)",
                        "WINS" to "🏆 जीती राशि (WINS)"
                    )
                }
                items(filterList) { (key, label) ->
                    val isSel = selectedFilter == key
                    Surface(
                        color = if (isSel) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.horizontalGradient(
                                if (isSel) listOf(GoldPrimary, GoldLight)
                                else listOf(DarkBorder, DarkBorder)
                            )
                        ),
                        modifier = Modifier
                            .clickable { selectedFilter = key }
                            .padding(1.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No transactions found for $selectedFilter filter.", color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        } else {
            items(filteredTransactions) { txn ->
                PassbookCard(txn)
            }
        }
    }
}

@Composable
fun PassbookCard(txn: TransactionRecord) {
    val statusColor = when (txn.status) {
        TransactionStatus.APPROVED -> NeonGreen
        TransactionStatus.PENDING -> WarningOrange
        TransactionStatus.REJECTED -> NeonRed
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, DarkBorder))),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val passbookDateStr = remember(txn.timestamp) {
                java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                    .format(java.util.Date(txn.timestamp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (txn.paymentMethod.contains("Hourly", ignoreCase = true)) "Hourly Profit Credit" else txn.type.title,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(txn.remarks.ifEmpty { txn.paymentMethod }, color = TextSecondary, fontSize = 11.sp, maxLines = 2)
                Text(passbookDateStr, color = TextMuted, fontSize = 9.5.sp)
                if (txn.utrNumber.isNotBlank()) {
                    Text("UTR: ${txn.utrNumber}", color = TextMuted, fontSize = 10.sp)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                val isCredit = txn.type == TransactionType.DEPOSIT ||
                    txn.type == TransactionType.GAME_WIN ||
                    txn.type == TransactionType.ADMIN_CREDIT ||
                    txn.type == TransactionType.BONUS_CREDIT
                val prefix = if (isCredit) "+" else "-"
                val amountColor = if (isCredit) NeonGreen else TextPrimary

                Text(
                    text = "$prefix₹${String.format("%.2f", txn.amount)}",
                    color = amountColor,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = txn.status.label,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
