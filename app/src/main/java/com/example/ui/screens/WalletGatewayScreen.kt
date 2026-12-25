package com.example.ui.screens

import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.example.R
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.example.util.LocalAppStrings
import com.example.util.LocalizedStrings
import com.example.util.StatementExportResult
import com.example.util.StatementExporter
import com.example.util.UpiPaymentHelper
import com.example.util.UtrOcrScanner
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
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var passbookFilter by remember(initialPassbookFilter) { mutableStateOf(initialPassbookFilter) }
    val strings = LocalAppStrings.current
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
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = TextPrimary)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.paymentAndWallet,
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
                                text = strings.totalBalance,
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

                        // Compact Refresh Button
                        Surface(
                            color = DarkSurfaceVariant,
                            shape = RoundedCornerShape(7.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.4f), DarkBorder))),
                            modifier = Modifier
                                .clickable {
                                    val res = repository.refreshUserBalance()
                                    res.onSuccess { u ->
                                        Toast.makeText(context, "✅ ₹${String.format("%.2f", u.wallet.totalBalance)}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .testTag("wallet_refresh_balance_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = strings.refresh, tint = GoldPrimary, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(strings.refresh, color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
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
                        text = { Text(strings.tabDeposit, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == WalletTab.WITHDRAW,
                        onClick = { selectedTab = WalletTab.WITHDRAW },
                        text = { Text(strings.tabWithdraw, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == WalletTab.PASSBOOK,
                        onClick = { selectedTab = WalletTab.PASSBOOK },
                        text = { Text(strings.tabPassbook, fontWeight = FontWeight.Bold) }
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
            WalletTab.DEPOSIT -> DepositTab(
                repository = repository,
                merchantUpiId = adminConfig.merchantUpiId,
                minDeposit = adminConfig.minDepositAmount,
                maxDeposit = adminConfig.maxDepositAmount,
                initialDepositAmount = initialDepositAmount,
                onOpenDepositStatement = {
                    passbookFilter = "DEPOSIT"
                    selectedTab = WalletTab.PASSBOOK
                }
            )
            WalletTab.WITHDRAW -> WithdrawTab(repository, currentUser?.wallet?.winningsBalance ?: 0.0, adminConfig.minWithdrawalAmount)
            WalletTab.PASSBOOK -> PassbookTab(
                transactions = transactions,
                userMobile = currentUser?.mobileNumber ?: "",
                userName = currentUser?.name ?: "Player",
                userId = currentUser?.id ?: "",
                currentDepositBalance = currentUser?.wallet?.depositBalance,
                currentTotalWalletBalance = currentUser?.wallet?.totalBalance,
                repository = repository,
                selectedFilter = passbookFilter,
                onFilterChange = { passbookFilter = it },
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
    initialDepositAmount: Double? = null,
    onOpenDepositStatement: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val allTransactions by repository.transactions.collectAsState()

    val startingAmount = remember(minDeposit, initialDepositAmount) {
        (initialDepositAmount ?: minDeposit).coerceAtLeast(minDeposit)
    }
    var depositAmount by remember(startingAmount) { mutableStateOf(startingAmount) }
    var customAmountText by remember(startingAmount) { mutableStateOf(startingAmount.toInt().toString()) }
    var selectedMethod by remember { mutableStateOf(PaymentCategory.UPI_APPS) }
    var utrNumber by remember { mutableStateOf("") }
    var paymentRemark by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var autoOpenGmail by remember { mutableStateOf(repository.isAutoOpenGmailAppEnabled()) }
    var lastGmailPayload by remember { mutableStateOf<Triple<List<String>, String, String>?>(null) }

    val triggerDepositGmailAlert = {
        val latestTxn = repository.transactions.value.firstOrNull {
            it.type == TransactionType.DEPOSIT && it.userMobile == currentUser?.mobileNumber
        }
        if (latestTxn != null) {
            val payload = repository.buildGmailPayloadForTransaction(latestTxn, currentUser)
            lastGmailPayload = payload
            if (autoOpenGmail && !repository.isSilentAutoGmailConfigured() && payload.first.isNotEmpty()) {
                GmailAlertSender.openGmailAppCompose(context, payload.first, payload.second, payload.third)
            }
        }
    }

    // Payment Screenshot Upload & Automatic On-Device UTR OCR State
    var uploadedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var uploadedReceiptBase64 by remember { mutableStateOf("") }
    var uploadedReceiptBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var isOcrScanning by remember { mutableStateOf(false) }
    var ocrDetectedUtr by remember { mutableStateOf<String?>(null) }
    var ocrDetectedApp by remember { mutableStateOf("UPI") }
    var ocrFullText by remember { mutableStateOf("") }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            uploadedReceiptUri = uri
            isOcrScanning = true
            ocrDetectedUtr = null
            ocrDetectedApp = "UPI"
            ocrFullText = ""
            statusMessage = "🔍 Screenshot se UTR scan ho raha hai..."

            coroutineScope.launch {
                try {
                    val b64 = ImageUtils.uriToBase64(context, uri)
                    if (b64 != null) {
                        uploadedReceiptBase64 = b64
                    }

                    val bmp = ImageUtils.uriToBitmap(context, uri, maxDim = 1600)
                    uploadedReceiptBitmap = bmp
                    if (bmp != null) {
                        val scanResult = UtrOcrScanner.scanBitmapForUtr(bmp)
                        ocrFullText = scanResult.fullText
                        ocrDetectedApp = scanResult.detectedApp
                        val foundUtr = scanResult.detectedUtr
                        if (!foundUtr.isNullOrBlank()) {
                            ocrDetectedUtr = foundUtr
                            utrNumber = foundUtr
                            if (repository.isUtrAlreadySubmitted(foundUtr)) {
                                statusMessage = "⚠️ UTR already submit ($foundUtr)"
                                Toast.makeText(
                                    context,
                                    "UTR already submit",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                statusMessage = "✅ Screenshot se UTR auto-fill ho gaya: $foundUtr (${scanResult.detectedApp})"
                                Toast.makeText(
                                    context,
                                    "✅ UTR Auto-Filled: $foundUtr",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            statusMessage = "📸 Screenshot attached! Agar UTR auto-detect na ho to neeche 12-digit UTR daalein."
                        }
                    } else {
                        statusMessage = "⚠️ Screenshot image could not be decoded."
                    }
                } finally {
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
    var lastSyncedUpis by remember { mutableStateOf(availableUpis) }

    LaunchedEffect(availableUpis, adminConfig.isAutoRotateUpiEnabled) {
        val listChanged = availableUpis != lastSyncedUpis
        lastSyncedUpis = availableUpis
        if (!adminConfig.isAutoRotateUpiEnabled || availableUpis.size <= 1) {
            activeUpiPair = (availableUpis.firstOrNull() ?: "abhi12015@fam") to 1
        } else if (listChanged || activeUpiPair.first !in availableUpis) {
            activeUpiPair = repository.getNextRotatingUpiId(advance = false)
        }
    }

    val activeUpiId = activeUpiPair.first.ifBlank { merchantUpiId.ifBlank { "abhi12015@fam" } }
    val maskedActiveUpiId = remember(activeUpiId) { UpiPaymentHelper.maskUpiIdLast4(activeUpiId) }
    val activeUpiSlot = activeUpiPair.second
    val merchantPayeeName = if (isMiningOnly) "ANGPT MINING" else "51CLUB"
    val upiTxnRef = remember(activeUpiId, depositAmount, activeUpiSlot) {
        "51C${depositAmount.toInt()}${System.currentTimeMillis() % 100000L}"
    }
    val upiIntentUrl = remember(activeUpiId, merchantPayeeName, depositAmount, upiTxnRef) {
        UpiPaymentHelper.buildUpiPaymentUri(
            upiId = activeUpiId,
            payeeName = merchantPayeeName,
            amountInr = depositAmount,
            txnRef = upiTxnRef,
            note = "$merchantPayeeName Recharge"
        )
    }
    val qrCodeImageUrl = remember(upiIntentUrl) {
        val encodedPayload = java.net.URLEncoder.encode(upiIntentUrl, "UTF-8")
        "https://api.qrserver.com/v1/create-qr-code/?size=500x500&margin=8&data=$encodedPayload"
    }
    val activeUpiMobile = remember(activeUpiId) {
        UpiPaymentHelper.extractUpiMobileIfPresent(activeUpiId)
    }
    val maskedActiveUpiMobile = remember(activeUpiMobile) {
        activeUpiMobile?.let { "••••${it.takeLast(4)}" }
    }

    var pendingUpiAppChoice by remember { mutableStateOf<Triple<String, String?, Color>?>(null) }
    var isSavingQr by remember { mutableStateOf(false) }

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
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(activeUpiId))
                                        pendingUpiAppChoice = Triple("PhonePe", "com.phonepe.app", Color(0xFF5F259F))
                                    },
                                    modifier = Modifier.weight(1f).testTag("upi_phonepe_btn")
                                )
                                UpiAppLaunchButton(
                                    appName = "Google Pay",
                                    color = Color(0xFF1A73E8),
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(activeUpiId))
                                        pendingUpiAppChoice = Triple("Google Pay", "com.google.android.apps.nbu.paisa.user", Color(0xFF1A73E8))
                                    },
                                    modifier = Modifier.weight(1f).testTag("upi_gpay_btn")
                                )
                                UpiAppLaunchButton(
                                    appName = "Paytm",
                                    color = Color(0xFF00B9F5),
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(activeUpiId))
                                        pendingUpiAppChoice = Triple("Paytm", "net.one97.paytm", Color(0xFF00B9F5))
                                    },
                                    modifier = Modifier.weight(1f).testTag("upi_paytm_btn")
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "ℹ️ PhonePe par 'Security Declined' aaye to Save QR karke Scan (Gallery) se ya UPI ID ($maskedActiveUpiId) copy karke pay karein.",
                                color = GoldLight,
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Generic "All UPI Apps" Button
                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(activeUpiId))
                                    pendingUpiAppChoice = Triple("Any UPI App", null, GoldPrimary)
                                },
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

                                    // Real Dynamic UPI QR Code View (uses properly formatted upiIntentUrl & qrCodeImageUrl)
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
                                            Text(maskedActiveUpiId, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                        }

                                        Button(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(activeUpiId))
                                                Toast.makeText(context, "UPI ID Copied!", Toast.LENGTH_SHORT).show()
                                                statusMessage = "Copied UPI ID: $maskedActiveUpiId"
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

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            enabled = !isSavingQr,
                                            onClick = {
                                                isSavingQr = true
                                                coroutineScope.launch {
                                                    val res = UpiPaymentHelper.saveQrAndPrepareShare(
                                                        context = context,
                                                        qrImageUrl = qrCodeImageUrl,
                                                        upiId = activeUpiId,
                                                        amountInr = depositAmount
                                                    )
                                                    isSavingQr = false
                                                    statusMessage = res.message
                                                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("deposit_save_qr_btn")
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isSavingQr) "SAVING..." else "SAVE QR", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }

                                        OutlinedButton(
                                            enabled = !isSavingQr,
                                            onClick = {
                                                isSavingQr = true
                                                coroutineScope.launch {
                                                    val res = UpiPaymentHelper.saveQrAndPrepareShare(
                                                        context = context,
                                                        qrImageUrl = qrCodeImageUrl,
                                                        upiId = activeUpiId,
                                                        amountInr = depositAmount
                                                    )
                                                    isSavingQr = false
                                                    val shareUri = res.shareFileUri ?: res.galleryUri
                                                    if (shareUri != null) {
                                                        UpiPaymentHelper.shareQrToUpiApp(context, shareUri, null, activeUpiId, depositAmount)
                                                    } else {
                                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            },
                                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .testTag("deposit_share_qr_btn")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, tint = GoldLight, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("SHARE QR", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }

                                        if (!activeUpiMobile.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(activeUpiMobile))
                                                    Toast.makeText(context, "Mobile Copied: $activeUpiMobile", Toast.LENGTH_SHORT).show()
                                                    statusMessage = "Copied Mobile Number: $activeUpiMobile"
                                                },
                                                border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.7f)),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 42.dp)
                                                    .testTag("deposit_copy_mobile_btn")
                                            ) {
                                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Color(0xFF64B5F6), modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("MOBILE", color = Color(0xFF64B5F6), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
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
                                        val ok = repository.depositViaGateway(
                                            amount = depositAmount,
                                            utrNumber = simulatedUtr,
                                            paymentMethod = "Card: *${cardNumber.takeLast(4)}",
                                            receiptImageBase64 = uploadedReceiptBase64,
                                            userRemark = paymentRemark
                                        )
                                        if (ok) {
                                            triggerDepositGmailAlert()
                                            statusMessage = "✅ Card Payment Initiated (Ref: $simulatedUtr). Awaiting gateway settlement."
                                            paymentRemark = ""
                                            uploadedReceiptUri = null
                                            uploadedReceiptBase64 = ""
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
                                    val ok = repository.depositViaGateway(
                                        amount = depositAmount,
                                        utrNumber = netUtr,
                                        paymentMethod = "NetBanking: $selectedBank",
                                        receiptImageBase64 = uploadedReceiptBase64,
                                        userRemark = paymentRemark
                                    )
                                    if (ok) {
                                        triggerDepositGmailAlert()
                                        statusMessage = "✅ Net Banking deposit order created ($selectedBank). Ref: $netUtr"
                                        paymentRemark = ""
                                        uploadedReceiptUri = null
                                        uploadedReceiptBase64 = ""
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
                                    val ok = repository.depositViaGateway(
                                        amount = depositAmount,
                                        utrNumber = wUtr,
                                        paymentMethod = "Wallet: $selectedWalletName",
                                        receiptImageBase64 = uploadedReceiptBase64,
                                        userRemark = paymentRemark
                                    )
                                    if (ok) {
                                        triggerDepositGmailAlert()
                                        statusMessage = "✅ Payment initiated with $selectedWalletName (Ref: $wUtr)."
                                        paymentRemark = ""
                                        uploadedReceiptUri = null
                                        uploadedReceiptBase64 = ""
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

        // Step 3/4: Screenshot Proof, Remark & UTR Submission Card (Screenshot & Remark available for ALL methods)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val hasUploadedScreenshot = uploadedReceiptBase64.isNotBlank() && !isOcrScanning
                    val isDuplicateUtr = remember(utrNumber, allTransactions) {
                        repository.isUtrAlreadySubmitted(utrNumber)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.uploadScreenshotTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = GoldLight),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = if (hasUploadedScreenshot) NeonGreen.copy(alpha = 0.16f) else WarningOrange.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (hasUploadedScreenshot) NeonGreen else WarningOrange)
                        ) {
                            Text(
                                text = if (hasUploadedScreenshot) "✓ PHOTO READY" else "REQUIRED",
                                color = if (hasUploadedScreenshot) NeonGreen else WarningOrange,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.uploadScreenshotDesc,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // 📸 Payment Screenshot Upload Button (Android Photo Picker - Zero Permission)
                    Surface(
                        color = if (uploadedReceiptUri != null) Color(0xFF0F2316) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (uploadedReceiptUri != null) NeonGreen else GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deposit_upload_screenshot_btn")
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
                                    contentDescription = strings.screenshotLabel,
                                    tint = if (uploadedReceiptUri != null) NeonGreen else GoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (uploadedReceiptUri != null) strings.screenshotSelectedBtn else strings.uploadScreenshotBtn,
                                    color = if (uploadedReceiptUri != null) NeonGreen else GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            if (uploadedReceiptUri != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                AsyncImage(
                                    model = uploadedReceiptUri,
                                    contentDescription = strings.screenshotLabel,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            uploadedReceiptUri = null
                                            uploadedReceiptBase64 = ""
                                            uploadedReceiptBitmap = null
                                            ocrDetectedUtr = null
                                            ocrDetectedApp = "UPI"
                                            ocrFullText = ""
                                        }
                                    ) {
                                        Text(strings.cancel, color = NeonRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // On-device OCR UTR Scanning Progress Indicator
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
                            Text(
                                text = "🔍 Screenshot se 12-digit UTR auto-scan ho raha hai...",
                                color = GoldLight,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Optional User Remark Field (shown in Deposit Statement & Admin Panel)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = paymentRemark,
                        onValueChange = { paymentRemark = it },
                        label = { Text(strings.remarkLabel) },
                        placeholder = { Text(strings.remarkPlaceholder, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = strings.remarkLabel, tint = GoldPrimary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            focusedLabelColor = GoldPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deposit_remark_input")
                    )

                    // ⚡ Automatic UTR Detected Card & Quick 1-Click Auto Submit
                    if (ocrDetectedUtr != null && !isOcrScanning) {
                        val isOcrDup = isDuplicateUtr
                        Spacer(modifier = Modifier.height(10.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isOcrDup) Color(0xFF330A10) else Color(0xFF06331A)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, if (isOcrDup) NeonRed else NeonGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (isOcrDup) Icons.Default.ErrorOutline else Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (isOcrDup) NeonRed else NeonGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isOcrDup) "UTR already submit ($ocrDetectedUtr)" else "UTR: $ocrDetectedUtr",
                                            color = if (isOcrDup) NeonRed else NeonGreen,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        if (!hasUploadedScreenshot) {
                                            statusMessage = "📸 Pehle payment screenshot photo upload karein."
                                            Toast.makeText(context, "Pehle photo upload karein", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        val success = repository.depositViaGateway(
                                            amount = depositAmount,
                                            utrNumber = utrNumber,
                                            paymentMethod = "UPI ($ocrDetectedApp • Auto UTR)",
                                            receiptImageBase64 = uploadedReceiptBase64,
                                            userRemark = paymentRemark,
                                            requireScreenshot = true
                                        )
                                        if (success) {
                                            triggerDepositGmailAlert()
                                            statusMessage = "✅ UTR $utrNumber + Screenshot submitted for Admin approval!"
                                            utrNumber = ""
                                            paymentRemark = ""
                                            ocrDetectedUtr = null
                                            ocrDetectedApp = "UPI"
                                            ocrFullText = ""
                                            uploadedReceiptUri = null
                                            uploadedReceiptBase64 = ""
                                            uploadedReceiptBitmap = null
                                            Toast.makeText(context, "✅ Submitted!", Toast.LENGTH_LONG).show()
                                        } else {
                                            val errMsg = repository.lastDepositError.ifBlank { "Failed to submit. Please check details." }
                                            statusMessage = "⚠️ $errMsg"
                                            Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    enabled = hasUploadedScreenshot && !isOcrDup,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isOcrDup) NeonRed.copy(alpha = 0.3f) else NeonGreen,
                                        disabledContainerColor = if (isOcrDup) NeonRed.copy(alpha = 0.25f) else DarkSurfaceVariant
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("deposit_auto_submit_btn")
                                ) {
                                    Icon(
                                        if (isOcrDup) Icons.Default.Block else Icons.Default.FlashOn,
                                        contentDescription = null,
                                        tint = if (isOcrDup) NeonRed else DarkBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isOcrDup) "UTR ALREADY SUBMIT" else "${strings.confirmDeposit} (₹${depositAmount.toInt()})",
                                        color = if (isOcrDup) NeonRed else DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    if (selectedMethod == PaymentCategory.UPI_APPS) {
                        Spacer(modifier = Modifier.height(12.dp))

                        if (!hasUploadedScreenshot) {
                            Surface(
                                color = WarningOrange.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .testTag("utr_photo_required_banner")
                            ) {
                                Text(
                                    text = "📸 Pehle payment screenshot photo upload karein — photo ke bina UTR submit nahi hoga.",
                                    color = WarningOrange,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        } else if (isDuplicateUtr) {
                            Surface(
                                color = NeonRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .testTag("utr_already_submit_banner")
                            ) {
                                Text(
                                    text = "⚠️ UTR already submit — ye UTR pehle hi submit ho chuka hai.",
                                    color = NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Manual UTR Input Field (Locked until payment screenshot photo is uploaded)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = utrNumber,
                                onValueChange = { utrNumber = it },
                                enabled = hasUploadedScreenshot,
                                isError = isDuplicateUtr,
                                label = { Text(if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) "✅ UTR (Auto)" else strings.utrHint) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = if (isDuplicateUtr) NeonRed else if (utrNumber.isNotBlank()) NeonGreen else GoldPrimary
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = if (isDuplicateUtr) NeonRed else if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen else GoldPrimary,
                                    focusedLabelColor = if (isDuplicateUtr) NeonRed else if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen else GoldPrimary,
                                    unfocusedBorderColor = if (isDuplicateUtr) NeonRed else if (ocrDetectedUtr != null && utrNumber == ocrDetectedUtr) NeonGreen.copy(alpha = 0.8f) else DarkBorder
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
                                    val nextUtr = if (digitsOnly.length >= 12) digitsOnly.take(12) else clip.trim()
                                    if (nextUtr.isNotBlank()) {
                                        utrNumber = nextUtr
                                        if (repository.isUtrAlreadySubmitted(nextUtr)) {
                                            statusMessage = "⚠️ UTR already submit"
                                            Toast.makeText(context, "UTR already submit", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "UTR Pasted: $utrNumber", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                enabled = hasUploadedScreenshot,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DarkSurfaceVariant,
                                    disabledContainerColor = DarkSurfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = if (hasUploadedScreenshot) 0.5f else 0.2f)),
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text("PASTE", color = if (hasUploadedScreenshot) GoldLight else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!hasUploadedScreenshot) {
                                    statusMessage = "📸 Pehle payment screenshot photo upload karein."
                                    Toast.makeText(context, "Pehle photo upload karein", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (repository.isUtrAlreadySubmitted(utrNumber)) {
                                    statusMessage = "⚠️ UTR already submit"
                                    Toast.makeText(context, "UTR already submit", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (utrNumber.trim().length >= 8) {
                                    val success = repository.depositViaGateway(
                                        amount = depositAmount,
                                        utrNumber = utrNumber,
                                        paymentMethod = "UPI (BharatPe Gateway)",
                                        receiptImageBase64 = uploadedReceiptBase64,
                                        userRemark = paymentRemark,
                                        requireScreenshot = true
                                    )
                                    if (success) {
                                        triggerDepositGmailAlert()
                                        statusMessage = "✅ UTR $utrNumber + Screenshot submitted for Admin verification."
                                        utrNumber = ""
                                        paymentRemark = ""
                                        ocrDetectedUtr = null
                                        ocrDetectedApp = "UPI"
                                        ocrFullText = ""
                                        uploadedReceiptUri = null
                                        uploadedReceiptBase64 = ""
                                        uploadedReceiptBitmap = null
                                    } else {
                                        val errMsg = repository.lastDepositError.ifBlank { "Failed to submit. Please check details." }
                                        statusMessage = "⚠️ $errMsg"
                                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    statusMessage = "Please enter valid 12-digit UTR number"
                                    Toast.makeText(context, "Please enter valid 12-digit UTR number", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = hasUploadedScreenshot && !isDuplicateUtr,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                disabledContainerColor = if (isDuplicateUtr) NeonRed.copy(alpha = 0.25f) else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_deposit_button")
                        ) {
                            Text(
                                text = when {
                                    !hasUploadedScreenshot -> "📸 PEHLE PHOTO UPLOAD KAREIN"
                                    isDuplicateUtr -> "⚠️ UTR ALREADY SUBMIT"
                                    else -> "${strings.confirmDeposit} (₹${depositAmount.toInt()})"
                                },
                                color = when {
                                    !hasUploadedScreenshot -> TextSecondary
                                    isDuplicateUtr -> NeonRed
                                    else -> DarkBackground
                                },
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenDepositStatement,
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("deposit_open_statement_btn")
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = strings.depositStatement, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.viewDepositStatementsChip, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    if (statusMessage != null && selectedMethod == PaymentCategory.UPI_APPS) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = statusMessage ?: "",
                            color = GoldLight,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (lastGmailPayload != null && selectedMethod == PaymentCategory.UPI_APPS) {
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

    // Official Merchant UPI QR Zoom Dialog
    if (showQrDialog) {
        val zoomQrUrl = qrCodeImageUrl
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = GoldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Official Merchant UPI QR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

                    // Live Dynamic UPI QR Code with Canvas Fallback
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(210.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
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

                                for (r in 4..12) {
                                    for (c in 4..12) {
                                        if ((r * 7 + c * 13) % 3 == 0) {
                                            drawRect(Color.Black, Offset(w * (c / 16f), h * (r / 16f)), Size(w * 0.05f, h * 0.05f))
                                        }
                                    }
                                }
                            }
                            AsyncImage(
                                model = zoomQrUrl,
                                contentDescription = "Zoomed Merchant UPI QR Code",
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(maskedActiveUpiId, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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

    // Smart UPI App Payment Dialog (Solves PhonePe/GPay NPCI P2P 'declined for security reasons' block)
    pendingUpiAppChoice?.let { (appLabel, pkgName, accentColor) ->
        AlertDialog(
            onDismissRequest = { pendingUpiAppChoice = null },
            containerColor = DarkSurface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Pay ₹${depositAmount.toInt()} via $appLabel",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "UPI ID Copied ✅: $maskedActiveUpiId",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = Color(0xFF1D180A),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "Agar $appLabel me 'declined for security reasons' aaye, to direct intent ki jagah neeche diya QR Gallery ya Copy UPI ID / Mobile use karein — 100% pass hoga!",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Button(
                        enabled = !isSavingQr,
                        onClick = {
                            isSavingQr = true
                            coroutineScope.launch {
                                val res = UpiPaymentHelper.saveQrAndPrepareShare(
                                    context = context,
                                    qrImageUrl = qrCodeImageUrl,
                                    upiId = activeUpiId,
                                    amountInr = depositAmount
                                )
                                isSavingQr = false
                                statusMessage = res.message
                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                pendingUpiAppChoice = null
                                if (pkgName != null) {
                                    UpiPaymentHelper.openUpiAppHome(context, pkgName, appLabel)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSavingQr) "SAVING QR..." else "1. SAVE QR & OPEN $appLabel",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }

                    if (pkgName != null) {
                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(activeUpiId))
                                Toast.makeText(context, "UPI ID ($maskedActiveUpiId) copied! $appLabel me paste karke pay karein.", Toast.LENGTH_LONG).show()
                                pendingUpiAppChoice = null
                                UpiPaymentHelper.openUpiAppHome(context, pkgName, appLabel)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "2. COPY UPI ID & OPEN $appLabel",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    if (!activeUpiMobile.isNullOrBlank() && pkgName != null) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(activeUpiMobile))
                                Toast.makeText(context, "Mobile (${maskedActiveUpiMobile ?: maskedActiveUpiId}) copied! 'To Mobile Number' me paste karein.", Toast.LENGTH_LONG).show()
                                pendingUpiAppChoice = null
                                UpiPaymentHelper.openUpiAppHome(context, pkgName, appLabel)
                            },
                            border = BorderStroke(1.dp, RoyalBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Color(0xFF64B5F6), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("3. COPY MOBILE (${maskedActiveUpiMobile ?: maskedActiveUpiId}) & OPEN", color = Color(0xFF64B5F6), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    if (availableUpis.size > 1) {
                        OutlinedButton(
                            onClick = {
                                val switched = repository.getNextRotatingUpiId(advance = true)
                                activeUpiPair = switched
                                clipboardManager.setText(AnnotatedString(switched.first))
                                qrSecondsRemaining = 600
                            },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = GoldLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SWITCH UPI ID ($maskedActiveUpiId)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val choicePkg = pkgName
                            pendingUpiAppChoice = null
                            launchUpiApp(context, upiIntentUrl, choicePkg)
                        },
                        border = BorderStroke(1.dp, DarkBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text("DIRECT UPI LINK TRY KAREIN", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingUpiAppChoice = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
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
    UpiPaymentHelper.launchUpiIntent(context, uriString, packageName)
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

    val transactions by repository.transactions.collectAsState()
    val pendingWithdrawal = remember(transactions, currentUser?.mobileNumber) {
        repository.getPendingWithdrawalForUser(currentUser?.mobileNumber)
    }

    val alreadyCreatedText = stringResource(R.string.withdrawal_request_already_created)
    val pendingLockTitle = stringResource(R.string.withdrawal_pending_lock_title)
    val pendingLockDesc = stringResource(R.string.withdrawal_pending_lock_desc)
    val pendingButtonLabel = stringResource(R.string.withdrawal_pending_button_label)

    var showRequestAlreadyBanner by remember { mutableStateOf(false) }
    var requestAlreadyBannerTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(showRequestAlreadyBanner, requestAlreadyBannerTick) {
        if (showRequestAlreadyBanner) {
            delay(3500L)
            showRequestAlreadyBanner = false
        }
    }

    var withdrawAmount by remember(minWithdrawal) { mutableStateOf(minWithdrawal.toInt().toString()) }
    var upiId by remember(savedBank) { mutableStateOf(savedBank?.upiId ?: "") }
    var isEditingReceivingUpi by remember(savedBank) { mutableStateOf(savedBank?.upiId.isNullOrBlank()) }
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Active Pending Withdrawal Lock Card (Blocks second withdrawal until Success/Fail)
            if (pendingWithdrawal != null) {
                item(key = "pending_withdrawal_lock_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pending_withdrawal_status_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Cancel,
                                        contentDescription = alreadyCreatedText,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = alreadyCreatedText,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = pendingWithdrawal.status.label.uppercase(),
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "$pendingLockTitle • ${pendingWithdrawal.id} • ₹${String.format("%.2f", pendingWithdrawal.amount)}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = pendingLockDesc,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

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
                            Text("📱 UPI ID: ${UpiPaymentHelper.maskUpiIdLast4(savedBank.upiId)}", color = TextGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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

                    // UPI ID (mask saved UPI ID to last 4 digits until player chooses Change)
                    if (!isEditingReceivingUpi && upiId.isNotBlank()) {
                        Surface(
                            color = DarkSurfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = GoldPrimary)
                                    Column {
                                        Text("Saved Receiving UPI ID", color = TextSecondary, fontSize = 10.sp)
                                        Text(
                                            text = UpiPaymentHelper.maskUpiIdLast4(upiId),
                                            color = TextGold,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        upiId = ""
                                        isEditingReceivingUpi = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("change_receiving_upi_btn")
                                ) {
                                    Text("Change", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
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
                    }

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
                                    if (upiId.isNotBlank()) isEditingReceivingUpi = false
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

                    val triggerAlreadyCreatedAlert = {
                        showRequestAlreadyBanner = true
                        requestAlreadyBannerTick++
                        statusMessage = "$alreadyCreatedText — $pendingLockDesc"
                        Toast.makeText(context, alreadyCreatedText, Toast.LENGTH_SHORT).show()
                    }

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
                            val latestWithdrawTxn = repository.transactions.value.firstOrNull {
                                it.type == TransactionType.WITHDRAWAL && it.userMobile == currentUser?.mobileNumber
                            }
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
                            val errMsg = res.exceptionOrNull()?.message ?: "Failed to process withdrawal"
                            if (errMsg.equals("Request Already Created", ignoreCase = true)) {
                                triggerAlreadyCreatedAlert()
                            } else {
                                statusMessage = errMsg
                            }
                        }
                    }

                    val hasPendingWithdrawal = pendingWithdrawal != null

                    // Confirm Withdrawal Button
                    Button(
                        onClick = {
                            if (hasPendingWithdrawal) {
                                submitWithdrawalAction()
                                return@Button
                            }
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasPendingWithdrawal) MaterialTheme.colorScheme.error else GoldPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_withdraw_button")
                    ) {
                        Icon(
                            imageVector = when {
                                hasPendingWithdrawal -> Icons.Default.Lock
                                requireWithdrawFingerprint -> Icons.Default.Fingerprint
                                else -> Icons.Default.Send
                            },
                            contentDescription = null,
                            tint = if (hasPendingWithdrawal) MaterialTheme.colorScheme.onError else DarkBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasPendingWithdrawal) pendingButtonLabel else "CONFIRM WITHDRAWAL (निकासी करें)",
                            color = if (hasPendingWithdrawal) MaterialTheme.colorScheme.onError else DarkBackground,
                            fontWeight = FontWeight.Black
                        )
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

        AnimatedVisibility(
            visible = showRequestAlreadyBanner,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.error,
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { showRequestAlreadyBanner = false }
                    .testTag("withdraw_request_already_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = alreadyCreatedText,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = alreadyCreatedText,
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
            }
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
    val isSilentConfigured = remember(adminConfig) { repository.isSilentAutoGmailConfigured() }
    val targetAdminGmail = adminConfig.adminAlertGmail.trim().ifBlank { GameRepository.DEFAULT_ADMIN_ALERT_GMAIL }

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
                                "Auto-Email Active ($targetAdminGmail)"
                            else
                                "Fail/Success alert target: $targetAdminGmail (Admin Panel setup pending for direct auto-send)",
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
    currentDepositBalance: Double? = null,
    currentTotalWalletBalance: Double? = null,
    repository: GameRepository? = null,
    selectedFilter: String = "DEP_WITHDRAW",
    onFilterChange: (String) -> Unit = {},
    isMiningOnly: Boolean = false,
    onOpenAllGameHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    var lastExportResult by remember { mutableStateOf<StatementExportResult?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var previewReceiptBase64 by remember { mutableStateOf<String?>(null) }
    var uploadTargetTxnId by remember { mutableStateOf<String?>(null) }

    val statementScreenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetId = uploadTargetTxnId
        uploadTargetTxnId = null
        if (uri != null && targetId != null) {
            coroutineScope.launch {
                val b64 = ImageUtils.uriToBase64(context, uri)
                if (!b64.isNullOrBlank()) {
                    val saved = repository?.attachDepositScreenshot(targetId, b64) == true
                    Toast.makeText(
                        context,
                        if (saved) "✅ ${strings.screenshotLabel} ${strings.save} (Admin approval pending)" else "Failed to attach screenshot",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(context, "Unable to read image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val myAllTransactions = transactions.filter { it.userMobile == userMobile || it.userMobile.isEmpty() }
    val filteredByType = when (selectedFilter) {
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
        "REFUND" -> myAllTransactions.filter {
            it.id.startsWith("REF-", ignoreCase = true) ||
                it.paymentMethod.contains("Refund", ignoreCase = true) ||
                it.remarks.contains("REFUND", ignoreCase = true) ||
                it.agentRemark.contains("REFUNDED", ignoreCase = true)
        }
        else -> myAllTransactions
    }
    val filteredTransactions = remember(filteredByType, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            filteredByType
        } else {
            filteredByType.filter { txn ->
                txn.utrNumber.contains(q, ignoreCase = true) ||
                    txn.remarks.contains(q, ignoreCase = true) ||
                    txn.agentRemark.contains(q, ignoreCase = true) ||
                    txn.paymentMethod.contains(q, ignoreCase = true) ||
                    txn.amount.toInt().toString().contains(q)
            }
        }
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
                            text = if (selectedFilter == "DEPOSIT") strings.depositStatement.uppercase()
                            else if (selectedFilter == "WITHDRAWAL") strings.withdrawStatement.uppercase()
                            else strings.depositAndWithdrawStatement,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = GoldLight),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(color = DarkCardSurface, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "${filteredTransactions.size}",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Search Statement input
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchStatementHint, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = strings.close, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("statement_search_input")
                    )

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
                            Text(strings.totalDeposits, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format("%.2f", totalDeposited)}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.totalWithdrawals, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("₹${String.format("%.2f", totalWithdrawn)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Real Binary PDF & CSV Download Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                    Toast.makeText(context, "✅ CSV: ${res.savedLocationLabel}", Toast.LENGTH_LONG).show()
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
                            Text(strings.downloadCsv, color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                        }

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
                                    Toast.makeText(context, "✅ PDF: ${res.savedLocationLabel}", Toast.LENGTH_LONG).show()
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
                            Text(strings.downloadPdf, color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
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
                                    Text("✅ ${lastExportResult!!.fileName}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(lastExportResult!!.savedLocationLabel, color = TextSecondary, fontSize = 10.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { StatementExporter.openExportedFile(context, lastExportResult!!) }) {
                                        Text(strings.open, color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { StatementExporter.shareExportedFile(context, lastExportResult!!) }) {
                                        Text(strings.share, color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
                            Text(strings.openAllGameHistory, color = Color(0xFF42A5F5), fontWeight = FontWeight.Black, fontSize = 11.sp)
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
                        "DEP_WITHDRAW" to strings.filterDepWithdraw,
                        "PROFIT" to strings.filterProfit,
                        "DEPOSIT" to strings.filterDeposit,
                        "WITHDRAWAL" to strings.filterWithdrawal,
                        "ALL" to strings.filterAll
                    )
                } else {
                    listOf(
                        "DEP_WITHDRAW" to strings.filterDepWithdraw,
                        "DEPOSIT" to strings.filterDeposit,
                        "WITHDRAWAL" to strings.filterWithdrawal,
                        "REFUND" to "Refunds 💸",
                        "ALL" to strings.filterAll,
                        "GAMES" to strings.filterGames,
                        "WINS" to strings.filterWins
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
                            .clickable { onFilterChange(key) }
                            .padding(1.dp)
                            .testTag("statement_filter_${key.lowercase()}")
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
                    Text(strings.noTransactionsFound, color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        } else {
            items(filteredTransactions, key = { it.id }) { txn ->
                PassbookCard(
                    txn = txn,
                    strings = strings,
                    canUploadScreenshot = repository != null && txn.type == TransactionType.DEPOSIT,
                    playerName = userName.ifBlank { txn.userName },
                    playerId = userId,
                    currentDepositBalance = currentDepositBalance,
                    currentTotalWalletBalance = currentTotalWalletBalance,
                    onViewScreenshot = { b64 -> previewReceiptBase64 = b64 },
                    onUploadScreenshot = { txnId ->
                        uploadTargetTxnId = txnId
                        statementScreenshotLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }
    }

    // Full-screen zoom modal for viewing deposit receipt screenshot
    if (previewReceiptBase64 != null) {
        val previewData = previewReceiptBase64 ?: ""
        val zoomBmp by produceState<Bitmap?>(
            initialValue = ImageUtils.peekSampledBitmap(previewData, 1440),
            key1 = previewData
        ) {
            if (value == null && previewData.isNotBlank()) {
                value = withContext(Dispatchers.Default) {
                    ImageUtils.base64ToSampledBitmap(previewData, 1440)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { previewReceiptBase64 = null },
            containerColor = DarkSurface,
            title = {
                Text(strings.receiptProofTitle, color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .background(Color.Black, RoundedCornerShape(10.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val loadedZoomBmp = zoomBmp
                    if (loadedZoomBmp != null) {
                        Image(
                            bitmap = loadedZoomBmp.asImageBitmap(),
                            contentDescription = strings.screenshotLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(strings.noScreenshot, color = TextSecondary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { previewReceiptBase64 = null },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text(strings.close, color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun PassbookCard(
    txn: TransactionRecord,
    strings: LocalizedStrings = LocalAppStrings.current,
    canUploadScreenshot: Boolean = false,
    playerName: String = txn.userName,
    playerId: String = "",
    currentDepositBalance: Double? = null,
    currentTotalWalletBalance: Double? = null,
    onViewScreenshot: (String) -> Unit = {},
    onUploadScreenshot: (String) -> Unit = {}
) {
    val cardContext = LocalContext.current
    val isRefundEntry = txn.id.startsWith("REF-", ignoreCase = true) ||
        txn.paymentMethod.contains("Refund", ignoreCase = true) ||
        txn.remarks.startsWith("REFUND:", ignoreCase = true)
    val isRefundedOrig = !isRefundEntry && (
        txn.agentRemark.contains("REFUNDED", ignoreCase = true) ||
            txn.remarks.contains("[REFUNDED]", ignoreCase = true)
        )
    val statusColor = when {
        isRefundEntry || isRefundedOrig -> Color(0xFF38BDF8)
        txn.status == TransactionStatus.APPROVED -> NeonGreen
        txn.status == TransactionStatus.PENDING -> WarningOrange
        else -> NeonRed
    }
    val statusText = when {
        isRefundEntry -> "Refund Credited"
        isRefundedOrig -> "Refunded"
        txn.status == TransactionStatus.APPROVED -> strings.statusApproved
        txn.status == TransactionStatus.PENDING -> strings.statusPending
        else -> strings.statusRejected
    }
    val passbookDateStr = remember(txn.timestamp) {
        java.text.SimpleDateFormat("dd/MM/yyyy hh:mm:ss a", java.util.Locale.getDefault())
            .format(java.util.Date(txn.timestamp))
    }
    val isCredit = txn.type == TransactionType.DEPOSIT ||
        txn.type == TransactionType.GAME_WIN ||
        txn.type == TransactionType.ADMIN_CREDIT ||
        txn.type == TransactionType.BONUS_CREDIT
    val prefix = if (isCredit) "+" else "-"
    val amountColor = if (isCredit) NeonGreen else TextPrimary

    val effectiveAgentRemark = when {
        txn.agentRemark.isNotBlank() -> txn.agentRemark
        txn.status == TransactionStatus.APPROVED -> strings.statusApproved
        txn.status == TransactionStatus.PENDING -> "Awaiting Admin Verification"
        else -> strings.statusRejected
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.25f)))),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("passbook_card_${txn.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Card Header: Title + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (txn.paymentMethod.contains("Hourly", ignoreCase = true)) "Hourly Profit Credit" else "${txn.type.title} (${txn.paymentMethod})",
                    color = GoldLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = statusColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            HorizontalDivider(color = DarkBorder.copy(alpha = 0.6f))

            // Amount Row
            StatementFieldRow(
                label = strings.amountLabel,
                value = "$prefix₹${String.format("%.2f", txn.amount)}",
                valueColor = amountColor,
                valueBold = true
            )

            // Date Row
            StatementFieldRow(
                label = strings.dateLabel,
                value = passbookDateStr,
                valueColor = TextPrimary
            )

            // Screenshot Row (Deposits show View/Upload thumbnail + action; other types show "—")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.screenshotLabel,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(105.dp)
                )
                if (txn.type == TransactionType.DEPOSIT) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (txn.receiptImageBase64.isNotBlank()) {
                            val thumbBmp by produceState<Bitmap?>(
                                initialValue = ImageUtils.peekSampledBitmap(txn.receiptImageBase64, 180),
                                key1 = txn.receiptImageBase64
                            ) {
                                if (value == null && txn.receiptImageBase64.isNotBlank()) {
                                    value = withContext(Dispatchers.Default) {
                                        ImageUtils.base64ToSampledBitmap(txn.receiptImageBase64, 180)
                                    }
                                }
                            }
                            val loadedThumbBmp = thumbBmp
                            if (loadedThumbBmp != null) {
                                Image(
                                    bitmap = loadedThumbBmp.asImageBitmap(),
                                    contentDescription = strings.screenshotLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, GoldPrimary, RoundedCornerShape(6.dp))
                                        .clickable { onViewScreenshot(txn.receiptImageBase64) }
                                )
                            }
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clickable { onViewScreenshot(txn.receiptImageBase64) }
                                    .testTag("view_screenshot_${txn.id}")
                            ) {
                                Text(
                                    text = strings.viewScreenshotBtn,
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                text = strings.noScreenshot,
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }

                        if (canUploadScreenshot) {
                            Surface(
                                color = NeonGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clickable { onUploadScreenshot(txn.id) }
                                    .testTag("upload_screenshot_${txn.id}")
                            ) {
                                Text(
                                    text = if (txn.receiptImageBase64.isNotBlank()) strings.changeScreenshotBtn else strings.attachScreenshotBtn,
                                    color = NeonGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "—",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Status Row
            StatementFieldRow(
                label = strings.statusLabel,
                value = statusText,
                valueColor = statusColor,
                valueBold = true
            )

            // Remark Row (UTR + User Remark, with any embedded UPI IDs masked)
            val remarkDisplay = UpiPaymentHelper.maskUpiIdsInText(
                listOfNotNull(
                    txn.remarks.takeIf { it.isNotBlank() },
                    txn.utrNumber.takeIf { it.isNotBlank() }?.let { "UTR: $it" }
                ).joinToString(" • ").ifBlank { txn.paymentMethod }
            )
            StatementFieldRow(
                label = strings.remarkLabel,
                value = remarkDisplay,
                valueColor = TextSecondary
            )

            // Agent Remark Row
            StatementFieldRow(
                label = strings.agentRemarkLabel,
                value = UpiPaymentHelper.maskUpiIdsInText(effectiveAgentRemark),
                valueColor = if (txn.status == TransactionStatus.REJECTED) NeonRed else TextPrimary
            )

            // 1-Tap Official PDF Proof Receipt for Deposit / Withdrawal / Refund
            if (txn.type == TransactionType.DEPOSIT || txn.type == TransactionType.WITHDRAWAL || isRefundEntry) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val res = StatementExporter.generateAndSaveTransactionReceiptPdf(
                                context = cardContext,
                                txn = txn,
                                playerName = playerName,
                                playerId = playerId,
                                currentDepositBalance = currentDepositBalance,
                                currentTotalWalletBalance = currentTotalWalletBalance,
                                maskUpiForPlayer = true
                            )
                            if (res.success) {
                                Toast.makeText(cardContext, "✅ Receipt PDF Saved: ${res.savedLocationLabel}", Toast.LENGTH_SHORT).show()
                                StatementExporter.openExportedFile(cardContext, res)
                            } else {
                                Toast.makeText(cardContext, "❌ ${res.errorMessage ?: "PDF failed"}", Toast.LENGTH_LONG).show()
                            }
                        },
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.85f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = GoldPrimary.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_receipt_pdf_${txn.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Download PDF Receipt",
                            tint = GoldLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download PDF Receipt", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val res = StatementExporter.generateAndSaveTransactionReceiptPdf(
                                context = cardContext,
                                txn = txn,
                                playerName = playerName,
                                playerId = playerId,
                                currentDepositBalance = currentDepositBalance,
                                currentTotalWalletBalance = currentTotalWalletBalance,
                                maskUpiForPlayer = true
                            )
                            if (res.success) {
                                StatementExporter.shareExportedFile(cardContext, res, "Payment Proof Receipt - ${txn.id}")
                            } else {
                                Toast.makeText(cardContext, "❌ ${res.errorMessage ?: "PDF failed"}", Toast.LENGTH_LONG).show()
                            }
                        },
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("share_receipt_pdf_${txn.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share PDF Receipt",
                            tint = NeonGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementFieldRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    valueBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(105.dp)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.5.sp,
            fontWeight = if (valueBold) FontWeight.Black else FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
    }
}
