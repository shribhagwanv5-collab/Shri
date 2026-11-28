package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CryptoMarketService
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.CryptoCoin
import com.example.model.CryptoDualCurrencyFormatter
import com.example.model.CryptoHubSection
import com.example.model.CryptoInvestmentPosition
import com.example.model.CryptoMarketPrice
import com.example.model.CryptoRoiCalculator
import com.example.model.DashboardInvestPlan
import com.example.model.DashboardPlanCatalog
import com.example.model.DisplayCurrencyMode
import com.example.model.InvestPlanTier
import com.example.model.TransactionRecord
import com.example.model.TransactionType
import com.example.ui.components.DailyWithdrawalModuleTab
import com.example.ui.components.VaultDrawerAction
import com.example.ui.components.VaultDrawerSheetContent
import com.example.ui.theme.*
import com.example.util.BiometricAuthHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PlanCardLightBg = Color(0xFFF8FAFC)
private val PlanTileBg = Color(0xFFEFF4FA)
private val PlanDailyTileBg = Color(0xFFEAF7EE)
private val PlanTextDark = Color(0xFF0F172A)
private val PlanTextMuted = Color(0xFF475569)
private val PlanRoyalBlue = Color(0xFF124899)
private val PlanEmeraldGreen = Color(0xFF159922)
private val PlanVipGold = Color(0xFFB45309)

@Composable
fun CryptoInvestmentScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToDeposit: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val allPositions by repository.cryptoPositions.collectAsState()
    val transactions by repository.transactions.collectAsState()
    val cryptoVaultLockEnabled by repository.cryptoVaultLockEnabled.collectAsState()
    val selectedSection by repository.selectedCryptoHubSection.collectAsState()

    val userMobile = currentUser?.mobileNumber.orEmpty()
    val myPositions = remember(allPositions, userMobile) {
        allPositions.filter { it.userMobile == userMobile }
    }
    val activePositions = remember(myPositions) { myPositions.filter { it.isActive } }
    val closedPositions = remember(myPositions) { myPositions.filter { !it.isActive } }

    // Fingerprint Vault Gate when lock is enabled
    var isHubUnlocked by remember(cryptoVaultLockEnabled) { mutableStateOf(!cryptoVaultLockEnabled) }

    // Dual Currency & Plan Tier state
    var currencyMode by remember { mutableStateOf(DisplayCurrencyMode.BOTH) }
    var selectedPlanTier by remember { mutableStateOf(InvestPlanTier.NORMAL) }
    var pendingBuyPlan by remember { mutableStateOf<DashboardInvestPlan?>(null) }

    // ROI Calculator / Custom Invest state
    var selectedCoin by remember { mutableStateOf(CryptoCoin.BTC) }
    var calcAmountText by remember { mutableStateOf("5000") }
    var calcInputIsUsdt by remember { mutableStateOf(false) }
    var calcDurationMonths by remember { mutableIntStateOf(6) }
    var calcCompounded by remember { mutableStateOf(true) }

    // Live CoinGecko prices + 1-second live yield ticker
    val coroutineScope = rememberCoroutineScope()
    var marketPrices by remember { mutableStateOf(CryptoMarketService.baselineMarketMap()) }
    var isRefreshingPrices by remember { mutableStateOf(false) }
    var liveNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(Unit) {
        isRefreshingPrices = true
        marketPrices = CryptoMarketService.fetchLivePrices()
        isRefreshingPrices = false
    }

    LaunchedEffect(Unit) {
        repository.processHourlyProfitAutoCredits()
        while (true) {
            delay(1000L)
            val now = System.currentTimeMillis()
            liveNowMs = now
            if ((now / 1000L) % 30L == 0L) {
                repository.processHourlyProfitAutoCredits(now)
            }
        }
    }

    BackHandler {
        if (drawerState.isOpen) {
            coroutineScope.launch { drawerState.close() }
        } else {
            onBack()
        }
    }

    if (!isHubUnlocked) {
        CryptoFingerprintGateOverlay(
            userName = currentUser?.name ?: "VIP Investor",
            onUnlock = {
                BiometricAuthHelper.authenticate(
                    context = context,
                    title = "Unlock Crypto Mining & Portfolio",
                    subtitle = "Verify Fingerprint or Device PIN to access your investment vault",
                    onSuccess = { isHubUnlocked = true },
                    onError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onBack = onBack
        )
        return
    }

    val usdtRateInr = marketPrices[CryptoCoin.USDT]?.priceInr ?: CryptoCoin.USDT.baselinePriceInr
    val walletBalance = currentUser?.wallet?.totalBalance ?: 0.0
    val withdrawableBalance = currentUser?.wallet?.winningsBalance ?: 0.0
    val totalActivePrincipal = remember(activePositions) { activePositions.sumOf { it.principalInr } }
    val totalLiveAccruedYield = remember(activePositions, liveNowMs) {
        activePositions.sumOf { CryptoRoiCalculator.calculateAccruedYield(it, liveNowMs) }
    }
    val totalClaimedProfit = remember(myPositions) { myPositions.sumOf { it.totalClaimedInr } }
    val totalHashrateGh = remember(activePositions) {
        activePositions.sumOf { CryptoRoiCalculator.computeEffectiveHashrateGh(it) }
    }
    val netWorthInr = walletBalance + totalActivePrincipal + totalLiveAccruedYield + (currentUser?.safeVaultBalance ?: 0.0)
    val cryptoTxns = remember(transactions, userMobile) {
        transactions.filter {
            it.userMobile == userMobile &&
                (it.paymentMethod.contains("Crypto", ignoreCase = true) ||
                    it.paymentMethod.contains("Daily Plan Withdrawal", ignoreCase = true) ||
                    it.paymentMethod.contains("Hourly Auto-Profit", ignoreCase = true) ||
                    it.remarks.contains("Daily Withdrawal", ignoreCase = true) ||
                    it.remarks.contains("Hourly Daily Profit", ignoreCase = true) ||
                    it.remarks.contains("Hour #", ignoreCase = true) ||
                    it.remarks.contains("Profit", ignoreCase = true) ||
                    it.remarks.contains("Mining", ignoreCase = true) ||
                    it.remarks.contains("Plan", ignoreCase = true))
        }.sortedByDescending { it.timestamp }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            VaultDrawerSheetContent(
                user = currentUser,
                activeSection = selectedSection,
                netWorthInr = netWorthInr,
                walletCashInr = walletBalance,
                usdtRateInr = usdtRateInr,
                onActionClick = { action ->
                    coroutineScope.launch { drawerState.close() }
                    if (action.isUpiGateway) {
                        onNavigateToDeposit()
                    } else if (action.section != null) {
                        repository.setSelectedCryptoHubSection(action.section)
                    }
                },
                onClose = { coroutineScope.launch { drawerState.close() } }
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            // Top Vault Header Bar
            Surface(
                color = EmeraldVelvetSurface,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { coroutineScope.launch { drawerState.open() } },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("crypto_hub_drawer_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Open Vault Menu",
                                    tint = GoldPrimary
                                )
                            }
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("crypto_hub_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Lobby",
                                    tint = TextPrimary
                                )
                            }
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.app_logo),
                                contentDescription = "ANGPT MINING Logo",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .border(1.2.dp, GoldPrimary, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "ANGPT MINING",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedSection.label} • ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}%/Mo",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Fingerprint Vault Lock Pill
                            Surface(
                                color = if (cryptoVaultLockEnabled) NeonGreen.copy(alpha = 0.16f) else DarkCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (cryptoVaultLockEnabled) NeonGreen.copy(alpha = 0.7f) else DarkBorder
                                ),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clickable {
                                        if (!cryptoVaultLockEnabled) {
                                            BiometricAuthHelper.authenticate(
                                                context = context,
                                                title = "Activate Fingerprint Vault Lock",
                                                subtitle = "Verify Fingerprint to lock Crypto Mining & Portfolio page",
                                                onSuccess = {
                                                    repository.setCryptoVaultLockEnabled(true)
                                                    Toast.makeText(context, "Fingerprint Lock Activated", Toast.LENGTH_SHORT).show()
                                                },
                                                onError = { err ->
                                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        } else {
                                            repository.setCryptoVaultLockEnabled(false)
                                            Toast.makeText(context, "Fingerprint Lock Disabled", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("crypto_fingerprint_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Fingerprint Lock",
                                        tint = if (cryptoVaultLockEnabled) NeonGreen else TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (cryptoVaultLockEnabled) "LOCKED" else "LOCK",
                                        color = if (cryptoVaultLockEnabled) NeonGreen else TextSecondary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }

                            // Dual Currency Wallet Chip -> UPI Deposit
                            Surface(
                                color = NeonGreen,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clickable { onNavigateToDeposit() }
                                    .testTag("crypto_header_upi_deposit_btn")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = "UPI Deposit", tint = DarkBackground, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "₹${String.format(Locale.US, "%.0f", walletBalance)}",
                                            color = DarkBackground,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(walletBalance, usdtRateInr))} USDT",
                                        color = DarkBackground.copy(alpha = 0.85f),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    // Dual Currency Display Mode Switcher + Quick Section Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DisplayCurrencyMode.entries.forEach { mode ->
                            val isSel = currencyMode == mode
                            Surface(
                                color = if (isSel) GoldPrimary else DarkCardSurface,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, if (isSel) GoldCream else DarkBorder),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable { currencyMode = mode }
                                    .testTag("currency_mode_${mode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(
                                        text = mode.label,
                                        color = if (isSel) DarkBackground else TextPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        CryptoHubSection.entries.forEach { section ->
                            val isSel = selectedSection == section
                            Surface(
                                color = if (isSel) EmeraldAccent else DarkCardSurface,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, if (isSel) EmeraldAccent else DarkBorder),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable { repository.setSelectedCryptoHubSection(section) }
                                    .testTag("crypto_section_${section.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)) {
                                    Text(
                                        text = section.label,
                                        color = if (isSel) DarkBackground else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!adminConfig.isCryptoMiningEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.PauseCircle, contentDescription = "Paused", tint = NeonRed, modifier = Modifier.size(44.dp))
                            Text("CRYPTO MINING PAUSED BY ADMIN", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 15.sp, textAlign = TextAlign.Center)
                            Text("Admin has temporarily paused new crypto mining deposits. Check back shortly.", color = TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)) {
                                Text("Back to Lobby", color = DarkBackground, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                return@Column
            }

            when (selectedSection) {
                CryptoHubSection.NORMAL_VIP_PLANS -> {
                    DashboardPlansTab(
                        adminConfig = adminConfig,
                        selectedTier = selectedPlanTier,
                        onSelectTier = { selectedPlanTier = it },
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        walletBalance = walletBalance,
                        activePositionsCount = activePositions.size,
                        totalHashrateGh = totalHashrateGh,
                        totalLiveAccruedYield = totalLiveAccruedYield,
                        onBuyPlan = { plan ->
                            selectedCoin = plan.defaultCoin
                            pendingBuyPlan = plan
                        },
                        onOpenRoiCalculator = { repository.setSelectedCryptoHubSection(CryptoHubSection.INVEST_TRADE) },
                        onNavigateToDeposit = onNavigateToDeposit
                    )
                }

                CryptoHubSection.DAILY_WITHDRAW -> {
                    val dailyTxns = remember(cryptoTxns) {
                        cryptoTxns.filter {
                            it.paymentMethod.contains("Daily Plan Withdrawal", ignoreCase = true) ||
                                it.paymentMethod.contains("Hourly Auto-Profit", ignoreCase = true) ||
                                it.remarks.contains("Daily Withdrawal", ignoreCase = true) ||
                                it.remarks.contains("Hourly Daily Profit", ignoreCase = true) ||
                                it.remarks.contains("Hour #", ignoreCase = true) ||
                                it.remarks.contains("Daily Batch", ignoreCase = true)
                        }
                    }
                    DailyWithdrawalModuleTab(
                        activePositions = activePositions,
                        withdrawableWalletBalance = withdrawableBalance,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        liveNowMs = liveNowMs,
                        dailyWithdrawTransactions = dailyTxns,
                        onWithdrawDailyPosition = { posId ->
                            repository.withdrawDailyPlanAccrual(posId)
                                .onSuccess { receipt ->
                                    Toast.makeText(
                                        context,
                                        "Daily Withdrawal +₹${String.format(Locale.US, "%.2f", receipt.amountInr)} (${String.format(Locale.US, "%.2f", receipt.amountInr / usdtRateInr)} USDT) • Day ${receipt.dayNumber}/${receipt.totalDays}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Daily withdrawal failed", Toast.LENGTH_SHORT).show()
                                }
                        },
                        onWithdrawAllToday = {
                            repository.withdrawAllEligibleDailyAccruals()
                                .onSuccess { batch ->
                                    Toast.makeText(
                                        context,
                                        "Withdrew ₹${String.format(Locale.US, "%.2f", batch.totalAmountInr)} from ${batch.plansWithdrawnCount} plan(s) to Withdrawable Balance!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Nothing eligible today", Toast.LENGTH_SHORT).show()
                                }
                        },
                        onNavigateToPlans = { repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS) },
                        onNavigateToBankPayout = onNavigateToWithdraw
                    )
                }

                CryptoHubSection.E_NACH_MANDATE -> {
                    ENachMandateModule(
                        repository = repository,
                        onNavigateToDeposit = onNavigateToDeposit
                    )
                }

                CryptoHubSection.OVERVIEW -> {
                    VaultOverviewTab(
                        adminConfig = adminConfig,
                        walletBalance = walletBalance,
                        totalActivePrincipal = totalActivePrincipal,
                        totalLiveAccruedYield = totalLiveAccruedYield,
                        netWorthInr = netWorthInr,
                        activePositionsCount = activePositions.size,
                        totalHashrateGh = totalHashrateGh,
                        marketPrices = marketPrices,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        onOpenNormalPlans = {
                            selectedPlanTier = InvestPlanTier.NORMAL
                            repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                        },
                        onOpenVipPlans = {
                            selectedPlanTier = InvestPlanTier.VIP
                            repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                        },
                        onOpenDailyPlans = {
                            selectedPlanTier = InvestPlanTier.DAILY
                            repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                        },
                        onOpenDailyWithdraw = { repository.setSelectedCryptoHubSection(CryptoHubSection.DAILY_WITHDRAW) },
                        onOpenInvestTrade = { repository.setSelectedCryptoHubSection(CryptoHubSection.INVEST_TRADE) },
                        onOpenPortfolio = { repository.setSelectedCryptoHubSection(CryptoHubSection.PORTFOLIO) },
                        onNavigateToDeposit = onNavigateToDeposit
                    )
                }

                CryptoHubSection.INVEST_TRADE -> {
                    CryptoPlansAndRoiTab(
                        adminConfig = adminConfig,
                        walletBalance = walletBalance,
                        usdtRateInr = usdtRateInr,
                        currencyMode = currencyMode,
                        selectedCoin = selectedCoin,
                        onSelectCoin = { selectedCoin = it },
                        amountText = calcAmountText,
                        onAmountChange = { calcAmountText = it },
                        inputIsUsdt = calcInputIsUsdt,
                        onToggleInputCurrency = { isUsdt ->
                            val currentVal = calcAmountText.toDoubleOrNull() ?: 0.0
                            if (currentVal > 0.0 && isUsdt != calcInputIsUsdt) {
                                calcAmountText = if (isUsdt) {
                                    String.format(Locale.US, "%.2f", currentVal / usdtRateInr)
                                } else {
                                    (currentVal * usdtRateInr).roundToInt().toString()
                                }
                            }
                            calcInputIsUsdt = isUsdt
                        },
                        durationMonths = calcDurationMonths,
                        onDurationChange = { calcDurationMonths = it },
                        isCompounded = calcCompounded,
                        onCompoundedChange = { calcCompounded = it },
                        onStartInvestment = {
                            val rawAmt = calcAmountText.toDoubleOrNull() ?: 0.0
                            val inrAmt = if (calcInputIsUsdt) rawAmt * usdtRateInr else rawAmt
                            val res = repository.startCryptoInvestment(
                                coin = selectedCoin,
                                amount = inrAmt,
                                durationMonths = calcDurationMonths,
                                isCompounded = calcCompounded,
                                planName = "${selectedCoin.symbol} Custom ${calcDurationMonths}M Plan",
                                durationDays = calcDurationMonths * 30
                            )
                            res.onSuccess {
                                Toast.makeText(
                                    context,
                                    "Mining Started: ₹${inrAmt.toInt()} (${String.format(Locale.US, "%.2f", inrAmt / usdtRateInr)} USDT)",
                                    Toast.LENGTH_LONG
                                ).show()
                                repository.setSelectedCryptoHubSection(CryptoHubSection.PORTFOLIO)
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Unable to invest", Toast.LENGTH_LONG).show()
                            }
                        },
                        onNavigateToDeposit = onNavigateToDeposit
                    )
                }

                CryptoHubSection.MINING_HUB -> {
                    CryptoMiningMarketsTab(
                        adminConfig = adminConfig,
                        marketPrices = marketPrices,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        isRefreshingPrices = isRefreshingPrices,
                        activeCount = activePositions.size,
                        totalHashrateGh = totalHashrateGh,
                        totalLiveAccruedYield = totalLiveAccruedYield,
                        totalActivePrincipal = totalActivePrincipal,
                        onRefreshPrices = {
                            if (!isRefreshingPrices) {
                                coroutineScope.launch {
                                    isRefreshingPrices = true
                                    marketPrices = CryptoMarketService.fetchLivePrices()
                                    isRefreshingPrices = false
                                }
                            }
                        },
                        onSelectCoinToInvest = { coin ->
                            selectedCoin = coin
                            repository.setSelectedCryptoHubSection(CryptoHubSection.INVEST_TRADE)
                        },
                        onOpenPortfolio = { repository.setSelectedCryptoHubSection(CryptoHubSection.PORTFOLIO) },
                        onNavigateToDeposit = onNavigateToDeposit
                    )
                }

                CryptoHubSection.PORTFOLIO -> {
                    CryptoPortfolioTab(
                        adminConfig = adminConfig,
                        walletBalance = walletBalance,
                        withdrawableBalance = withdrawableBalance,
                        totalActivePrincipal = totalActivePrincipal,
                        totalLiveAccruedYield = totalLiveAccruedYield,
                        totalClaimedProfit = totalClaimedProfit,
                        activePositions = activePositions,
                        closedPositions = closedPositions,
                        marketPrices = marketPrices,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        liveNowMs = liveNowMs,
                        cryptoTransactions = cryptoTxns.take(12),
                        onClaimYield = { posId ->
                            repository.withdrawDailyPlanAccrual(posId)
                                .onSuccess { receipt ->
                                    Toast.makeText(
                                        context,
                                        "Daily Withdrawal +₹${String.format(Locale.US, "%.2f", receipt.amountInr)} (${String.format(Locale.US, "%.2f", receipt.amountInr / usdtRateInr)} USDT) • Day ${receipt.dayNumber}/${receipt.totalDays}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Daily withdrawal failed", Toast.LENGTH_SHORT).show()
                                }
                        },
                        onRedeemPrincipal = { posId ->
                            repository.redeemCryptoPrincipal(posId)
                                .onSuccess { amt ->
                                    Toast.makeText(
                                        context,
                                        "Redeemed ₹${String.format(Locale.US, "%.2f", amt)} to Wallet!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Redeem failed", Toast.LENGTH_SHORT).show()
                                }
                        },
                        onOpenCalculator = { repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS) },
                        onNavigateToDeposit = onNavigateToDeposit,
                        onNavigateToWithdraw = onNavigateToWithdraw
                    )
                }

                CryptoHubSection.ACTIVITY -> {
                    CryptoActivityTab(
                        cryptoTransactions = cryptoTxns,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        onOpenPlans = { repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS) }
                    )
                }
            }
        }
    }

    // Plan Purchase Confirmation Modal (Supports Coin Choice + Dual INR/USDT Readout)
    pendingBuyPlan?.let { plan ->
        BuyPlanConfirmationDialog(
            plan = plan,
            adminConfig = adminConfig,
            selectedCoin = selectedCoin,
            onSelectCoin = { selectedCoin = it },
            walletBalance = walletBalance,
            usdtRateInr = usdtRateInr,
            currencyMode = currencyMode,
            onDismiss = { pendingBuyPlan = null },
            onConfirmPurchase = { coin ->
                val res = repository.startCryptoInvestment(
                    coin = coin,
                    amount = plan.priceInr,
                    durationMonths = plan.durationMonthsRounded,
                    isCompounded = plan.isCompounded,
                    planName = plan.title,
                    durationDays = plan.durationDays,
                    overrideMonthlyReturnPct = if (plan.hasFixedRate) plan.monthlyReturnPct else null
                )
                res.onSuccess {
                    pendingBuyPlan = null
                    Toast.makeText(
                        context,
                        "${plan.title} Activated! (${coin.symbol} • ₹${plan.priceInr.toInt()} / ${String.format(Locale.US, "%.2f", plan.priceInr / usdtRateInr)} USDT)",
                        Toast.LENGTH_LONG
                    ).show()
                    repository.setSelectedCryptoHubSection(CryptoHubSection.PORTFOLIO)
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Purchase failed", Toast.LENGTH_LONG).show()
                }
            },
            onNavigateToDeposit = {
                pendingBuyPlan = null
                onNavigateToDeposit()
            }
        )
    }
}

// =============================================================================
// DASHBOARD PLAN VIEW (Matches Screenshot 1 & Screenshot 2 + Dual INR & USDT)
// =============================================================================
@Composable
private fun DashboardPlansTab(
    adminConfig: AdminConfig,
    selectedTier: InvestPlanTier,
    onSelectTier: (InvestPlanTier) -> Unit,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    walletBalance: Double,
    activePositionsCount: Int,
    totalHashrateGh: Double,
    totalLiveAccruedYield: Double,
    onBuyPlan: (DashboardInvestPlan) -> Unit,
    onOpenRoiCalculator: () -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    val allPlans = remember(adminConfig.cryptoMonthlyReturnPct, adminConfig.customMiningPlans) {
        DashboardPlanCatalog.resolvePlans(
            monthlyReturnPct = adminConfig.cryptoMonthlyReturnPct,
            customPlans = adminConfig.customMiningPlans
        ).filter { it.isEnabled }
    }
    val visiblePlans = remember(allPlans, selectedTier) {
        allPlans.filter { it.tier == selectedTier }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Capsule Segmented Toggle ("Normal" | "VIP" | "60 Days" | "90 Days" | "Daily")
        item {
            Surface(
                color = PlanCardLightBg,
                shape = CircleShape,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_tier_segmented_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    InvestPlanTier.entries.forEach { tier ->
                        val isSel = selectedTier == tier
                        val activeFill = when (tier) {
                            InvestPlanTier.NORMAL -> PlanRoyalBlue
                            InvestPlanTier.VIP -> PlanVipGold
                            InvestPlanTier.DAYS_60 -> Color(0xFF0F766E)
                            InvestPlanTier.DAYS_90 -> Color(0xFF6D28D9)
                            InvestPlanTier.DAILY -> PlanEmeraldGreen
                        }
                        Surface(
                            color = if (isSel) activeFill else Color.Transparent,
                            shape = CircleShape,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clickable { onSelectTier(tier) }
                                .testTag("plan_tier_${tier.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = tier.label,
                                    color = if (isSel) Color.White else PlanTextMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Wallet Dual Currency Strip
        item {
            Surface(
                color = EmeraldVelvetSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AVAILABLE BALANCE (INR & USDT)", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = CryptoDualCurrencyFormatter.formatDualLine(walletBalance, usdtRateInr, DisplayCurrencyMode.BOTH),
                            color = GoldCream,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.5.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = onOpenRoiCalculator,
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text("ROI Calc", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Button(
                            onClick = onNavigateToDeposit,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text("+ UPI", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (selectedTier == InvestPlanTier.DAILY) {
            // Screenshot 1 Layout: Section Title + Hero Graphic Banner + 4-Col Stat Row (Price | Daily | Days | Total) + Green Pill Buy Now
            items(visiblePlans, key = { it.id }) { plan ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = plan.sectionLabel,
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DailyHeroPlanCard(
                        plan = plan,
                        currencyMode = currencyMode,
                        usdtRateInr = usdtRateInr,
                        onBuyClick = { onBuyPlan(plan) }
                    )
                }
            }
        } else {
            // Screenshot 2 Layout: Corner Ribbon + Left Showcase Graphic + Title, INR/USDT Price, Daily & Total rows + Cart Buy Now CTA
            items(visiblePlans, key = { it.id }) { plan ->
                NormalVipProductPlanCard(
                    plan = plan,
                    currencyMode = currencyMode,
                    usdtRateInr = usdtRateInr,
                    onBuyClick = { onBuyPlan(plan) }
                )
            }
        }
    }
}

@Composable
private fun NormalVipProductPlanCard(
    plan: DashboardInvestPlan,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    onBuyClick: () -> Unit
) {
    val isVip = plan.tier == InvestPlanTier.VIP || plan.hasFixedRate
    val ribbonBg = when {
        plan.hasFixedRate -> Color(0xFFB91C1C)
        plan.tier == InvestPlanTier.VIP -> PlanVipGold
        plan.tier == InvestPlanTier.DAYS_60 -> Color(0xFF0F766E)
        plan.tier == InvestPlanTier.DAYS_90 -> Color(0xFF6D28D9)
        else -> PlanRoyalBlue
    }
    val buttonBg = when {
        plan.hasFixedRate -> Color(0xFF991B1B)
        plan.tier == InvestPlanTier.VIP -> Color(0xFF92400E)
        plan.tier == InvestPlanTier.DAYS_60 -> Color(0xFF0F766E)
        plan.tier == InvestPlanTier.DAYS_90 -> Color(0xFF5B21B6)
        else -> PlanRoyalBlue
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PlanCardLightBg),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, if (isVip) GoldPrimary.copy(alpha = 0.65f) else Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_plan_card_${plan.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Top-Right Diagonal Corner Ribbon (matches Screenshot 2)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(98.dp)
                    .clipToBounds()
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 28.dp, y = 18.dp)
                        .graphicsLayer { rotationZ = 45f }
                        .width(134.dp)
                        .background(ribbonBg)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = plan.ribbonBadge,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Showcase Graphic Tile
                    CryptoRigProductThumbnail(
                        plan = plan,
                        modifier = Modifier
                            .width(114.dp)
                            .height(142.dp)
                    )

                    // Right Plan Info Stack
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = plan.title,
                            color = PlanTextDark,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 36.dp)
                        )

                        // Dual INR & USDT Price Readout
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            if (currencyMode != DisplayCurrencyMode.USDT) {
                                Text(
                                    text = CryptoDualCurrencyFormatter.formatInr(plan.priceInr, decimalsIfSmall = false),
                                    color = PlanTextDark,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 23.sp
                                )
                            }
                            if (currencyMode != DisplayCurrencyMode.INR) {
                                Text(
                                    text = CryptoDualCurrencyFormatter.formatUsdt(plan.priceInr, usdtRateInr),
                                    color = if (currencyMode == DisplayCurrencyMode.USDT) PlanTextDark else PlanRoyalBlue,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (currencyMode == DisplayCurrencyMode.USDT) 20.sp else 12.5.sp
                                )
                            }
                        }

                        // Daily Return Row with Icon Pill
                        PlanMetricPillRow(
                            icon = Icons.Default.Equalizer,
                            iconTint = ribbonBg,
                            label = "Daily",
                            inrValue = CryptoDualCurrencyFormatter.formatInr(plan.dailyIncomeInr),
                            usdtValue = CryptoDualCurrencyFormatter.formatUsdt(plan.dailyIncomeInr, usdtRateInr),
                            currencyMode = currencyMode
                        )

                        // Total Maturity Row with Icon Pill
                        PlanMetricPillRow(
                            icon = Icons.Default.Toll,
                            iconTint = ribbonBg,
                            label = "Total (${plan.durationDays}D)",
                            inrValue = CryptoDualCurrencyFormatter.formatInr(plan.totalMaturityInr, decimalsIfSmall = false),
                            usdtValue = CryptoDualCurrencyFormatter.formatUsdt(plan.totalMaturityInr, usdtRateInr),
                            currencyMode = currencyMode
                        )
                    }
                }

                // Full-width Buy Now CTA Button with Cart Icon (Screenshot 2)
                Button(
                    onClick = onBuyClick,
                    colors = ButtonDefaults.buttonColors(containerColor = buttonBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("buy_plan_btn_${plan.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buy Now",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMetricPillRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    inrValue: String,
    usdtValue: String,
    currencyMode: DisplayCurrencyMode
) {
    Surface(
        color = PlanTileBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, color = PlanTextMuted, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (currencyMode != DisplayCurrencyMode.USDT) {
                    Text(inrValue, color = PlanTextDark, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
                if (currencyMode != DisplayCurrencyMode.INR) {
                    Text(
                        text = usdtValue,
                        color = if (currencyMode == DisplayCurrencyMode.USDT) PlanTextDark else PlanRoyalBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (currencyMode == DisplayCurrencyMode.USDT) 12.sp else 9.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CryptoRigProductThumbnail(
    plan: DashboardInvestPlan,
    modifier: Modifier = Modifier
) {
    val coinColor = Color(plan.defaultCoin.accentColorHex)
    val bgTop = if (plan.tier == InvestPlanTier.VIP) Color(0xFF1F1606) else Color(0xFF0A2463)
    val bgBottom = if (plan.tier == InvestPlanTier.VIP) Color(0xFF42280B) else Color(0xFF1E3A8A)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = coinColor.copy(alpha = 0.22f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.48f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension * 0.58f,
                center = Offset(size.width * 0.5f, size.height * 0.48f),
                style = Stroke(width = 2.5f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "${String.format(Locale.US, "%.0f", plan.monthlyReturnPct)}%/MO",
                    color = GoldCream,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.5.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(coinColor)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = plan.defaultCoin.symbol,
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = plan.defaultCoin.displayName,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
                Text(
                    text = plan.rigPowerLabel,
                    color = GoldLight,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DailyHeroPlanCard(
    plan: DashboardInvestPlan,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    onBuyClick: () -> Unit
) {
    val coinColor = Color(plan.defaultCoin.accentColorHex)

    Card(
        colors = CardDefaults.cardColors(containerColor = PlanCardLightBg),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_plan_card_${plan.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Hero Visual Banner matching Screenshot 1
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0E6E1E), Color(0xFF28B446), Color(0xFF7AD665))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = size.height * 0.65f,
                        center = Offset(size.width * 0.82f, size.height * 0.3f)
                    )
                    drawCircle(
                        color = coinColor.copy(alpha = 0.28f),
                        radius = size.height * 0.42f,
                        center = Offset(size.width * 0.18f, size.height * 0.78f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.28f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${plan.defaultCoin.displayName} • ${plan.rigPowerLabel}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = GoldPrimary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.0f", plan.monthlyReturnPct)}%/MO ROI",
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ANGPT CRYPTO VAULT",
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "${plan.sectionLabel} • INR & USDT",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "BTC • USDT • SOL • ETH • BNB • XRP",
                                color = Color(0xFFDCFCE7),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(coinColor)
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = plan.defaultCoin.symbol,
                                color = DarkBackground,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // 4-Column Stat Grid matching Screenshot 1 (Price | Daily | Days | Total)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DailyFourStatTile(
                    primaryValue = if (currencyMode == DisplayCurrencyMode.USDT) {
                        String.format(Locale.US, "$%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.priceInr, usdtRateInr))
                    } else {
                        CryptoDualCurrencyFormatter.formatInr(plan.priceInr, decimalsIfSmall = false)
                    },
                    secondaryValue = if (currencyMode == DisplayCurrencyMode.BOTH) {
                        "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.priceInr, usdtRateInr))} USDT"
                    } else null,
                    label = "Price",
                    modifier = Modifier.weight(1f)
                )
                DailyFourStatTile(
                    primaryValue = if (currencyMode == DisplayCurrencyMode.USDT) {
                        String.format(Locale.US, "$%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.dailyIncomeInr, usdtRateInr))
                    } else {
                        CryptoDualCurrencyFormatter.formatInr(plan.dailyIncomeInr)
                    },
                    secondaryValue = if (currencyMode == DisplayCurrencyMode.BOTH) {
                        "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.dailyIncomeInr, usdtRateInr))} USDT"
                    } else null,
                    label = "Daily",
                    modifier = Modifier.weight(1f)
                )
                DailyFourStatTile(
                    primaryValue = "${plan.durationDays}",
                    secondaryValue = null,
                    label = "Days",
                    modifier = Modifier.weight(0.75f)
                )
                DailyFourStatTile(
                    primaryValue = if (currencyMode == DisplayCurrencyMode.USDT) {
                        String.format(Locale.US, "$%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.totalMaturityInr, usdtRateInr))
                    } else {
                        CryptoDualCurrencyFormatter.formatInr(plan.totalMaturityInr, decimalsIfSmall = false)
                    },
                    secondaryValue = if (currencyMode == DisplayCurrencyMode.BOTH) {
                        "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(plan.totalMaturityInr, usdtRateInr))} USDT"
                    } else null,
                    label = "Total",
                    modifier = Modifier.weight(1.1f)
                )
            }

            // Green Pill CTA Button matching Screenshot 1
            val ctaAmountText = when (currencyMode) {
                DisplayCurrencyMode.BOTH -> "${CryptoDualCurrencyFormatter.formatInr(plan.priceInr, false)} / ${CryptoDualCurrencyFormatter.formatUsdt(plan.priceInr, usdtRateInr)}"
                DisplayCurrencyMode.INR -> CryptoDualCurrencyFormatter.formatInr(plan.priceInr, false)
                DisplayCurrencyMode.USDT -> CryptoDualCurrencyFormatter.formatUsdt(plan.priceInr, usdtRateInr)
            }
            Button(
                onClick = onBuyClick,
                colors = ButtonDefaults.buttonColors(containerColor = PlanEmeraldGreen),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("daily_buy_now_${plan.id}")
            ) {
                Text(
                    text = "Buy now ($ctaAmountText)",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DailyFourStatTile(
    primaryValue: String,
    secondaryValue: String?,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PlanDailyTileBg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = primaryValue,
                color = PlanTextDark,
                fontWeight = FontWeight.Black,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (secondaryValue != null) {
                Text(
                    text = secondaryValue,
                    color = PlanEmeraldGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                color = PlanTextMuted,
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
private fun BuyPlanConfirmationDialog(
    plan: DashboardInvestPlan,
    adminConfig: AdminConfig,
    selectedCoin: CryptoCoin,
    onSelectCoin: (CryptoCoin) -> Unit,
    walletBalance: Double,
    usdtRateInr: Double,
    currencyMode: DisplayCurrencyMode,
    onDismiss: () -> Unit,
    onConfirmPurchase: (CryptoCoin) -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    val activeCoin = if (selectedCoin.id in adminConfig.enabledCryptoCoins) selectedCoin else plan.defaultCoin
    val hasSufficientBalance = walletBalance >= plan.priceInr
    val priceUsdt = CryptoDualCurrencyFormatter.usdtFromInr(plan.priceInr, usdtRateInr)
    val dailyUsdt = CryptoDualCurrencyFormatter.usdtFromInr(plan.dailyIncomeInr, usdtRateInr)
    val totalUsdt = CryptoDualCurrencyFormatter.usdtFromInr(plan.totalMaturityInr, usdtRateInr)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Column {
                Text(plan.title, color = GoldCream, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    text = "${plan.durationDays} Days • ${String.format(Locale.US, "%.1f", plan.monthlyReturnPct)}%/Mo • ${if (plan.isCompounded) "Compound" else "Simple"}",
                    color = EmeraldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ALLOCATE TO CRYPTO ASSET", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CryptoCoin.entries.forEach { coin ->
                        val enabled = coin.id in adminConfig.enabledCryptoCoins
                        val isSel = activeCoin == coin
                        val accent = Color(coin.accentColorHex)
                        Surface(
                            color = if (isSel) accent else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSel) GoldCream else accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clickable(enabled = enabled) { onSelectCoin(coin) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = coin.symbol,
                                    color = if (isSel) DarkBackground else if (enabled) TextPrimary else TextMuted,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProjectionRow(
                            "Plan Price",
                            "₹${plan.priceInr.toInt()} (${String.format(Locale.US, "%.2f", priceUsdt)} USDT)",
                            GoldCream
                        )
                        ProjectionRow(
                            "Daily Yield",
                            "+₹${String.format(Locale.US, "%.2f", plan.dailyIncomeInr)} (${String.format(Locale.US, "%.2f", dailyUsdt)} USDT)",
                            NeonGreen
                        )
                        ProjectionRow(
                            "Total Maturity (${plan.durationDays}D)",
                            "₹${String.format(Locale.US, "%.2f", plan.totalMaturityInr)} (${String.format(Locale.US, "%.2f", totalUsdt)} USDT)",
                            GoldPrimary,
                            bold = true
                        )
                    }
                }

                Surface(
                    color = GoldPrimary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🔒 Validity Rule: Principal ₹${plan.priceInr.toInt()} ${plan.durationDays} din tak locked rahega. Validity poori hone se pehle poora paisa nahi nikal sakte — sirf Daily Profit (+₹${String.format(Locale.US, "%.2f", plan.dailyIncomeInr)}/day) roz withdraw kar sakte hain.",
                        color = GoldLight,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "Wallet Balance: ₹${String.format(Locale.US, "%.2f", walletBalance)} (${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(walletBalance, usdtRateInr))} USDT)",
                    color = if (hasSufficientBalance) EmeraldAccent else NeonRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            if (hasSufficientBalance) {
                Button(
                    onClick = { onConfirmPurchase(activeCoin) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Buy", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            } else {
                Button(
                    onClick = onNavigateToDeposit,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("UPI Deposit ₹${plan.priceInr.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

// =============================================================================
// VAULT OVERVIEW TAB (Net Worth + Dual INR/USDT Quick Hub)
// =============================================================================
@Composable
private fun VaultOverviewTab(
    adminConfig: AdminConfig,
    walletBalance: Double,
    totalActivePrincipal: Double,
    totalLiveAccruedYield: Double,
    netWorthInr: Double,
    activePositionsCount: Int,
    totalHashrateGh: Double,
    marketPrices: Map<CryptoCoin, CryptoMarketPrice>,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    onOpenNormalPlans: () -> Unit,
    onOpenVipPlans: () -> Unit,
    onOpenDailyPlans: () -> Unit,
    onOpenDailyWithdraw: () -> Unit,
    onOpenInvestTrade: () -> Unit,
    onOpenPortfolio: () -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(LuxuryBrushes.velvetWalletGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("TOTAL VAULT NET WORTH (₹ & USDT)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Text(
                        text = CryptoDualCurrencyFormatter.formatDualLine(netWorthInr, usdtRateInr, currencyMode),
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Wallet Cash", color = TextSecondary, fontSize = 10.sp)
                            Text(
                                text = CryptoDualCurrencyFormatter.formatDualLine(walletBalance, usdtRateInr, currencyMode),
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Active Rigs ($activePositionsCount)", color = TextSecondary, fontSize = 10.sp)
                            Text(
                                text = "${String.format(Locale.US, "%.1f", totalHashrateGh)} GH/s",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenNormalPlans,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Normal / VIP", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onNavigateToDeposit,
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("+ UPI Gateway", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewQuickTile("VIP 180D", "16%/Mo", GoldPrimary, onOpenVipPlans, Modifier.weight(1f))
                OverviewQuickTile("Daily Plans", "₹2.9K-9.5K", NeonGreen, onOpenDailyPlans, Modifier.weight(1f))
                OverviewQuickTile("Daily Payout", "Withdraw", EmeraldAccent, onOpenDailyWithdraw, Modifier.weight(1f))
                OverviewQuickTile("Portfolio", "₹${totalActivePrincipal.toInt()}", Color(0xFF38BDF8), onOpenPortfolio, Modifier.weight(1f))
            }
        }

        item {
            Text("LIVE CRYPTO RATES (INR & USDT)", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
        }

        items(CryptoCoin.entries, key = { it.id }) { coin ->
            val p = marketPrices[coin] ?: CryptoMarketPrice(coin, coin.baselinePriceInr, coin.baselinePriceUsd, 0.0)
            val accent = Color(coin.accentColorHex)
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenInvestTrade() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(coin.symbol, color = accent, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(coin.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Rate: ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}%/mo", color = EmeraldAccent, fontSize = 10.sp)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("₹${formatMoneyCompact(p.priceInr)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("${formatMoneyCompact(p.priceUsd)} USDT", color = GoldLight, fontSize = 10.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewQuickTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DarkSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = 66.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = accent, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1)
        }
    }
}

// =============================================================================
// FINGERPRINT LOCK GATE OVERLAY
// =============================================================================
@Composable
private fun CryptoFingerprintGateOverlay(
    userName: String,
    onUnlock: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EmeraldObsidianBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, ChampagneGold),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(GoldPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Fingerprint Vault Lock",
                        tint = GoldPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Text(
                    text = "FINGERPRINT VAULT LOCK",
                    color = GoldCream,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Verify your Fingerprint or Device PIN to unlock $userName's Crypto Mining & Portfolio Hub.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onUnlock,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("crypto_gate_unlock_btn")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = DarkBackground)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("UNLOCK WITH FINGERPRINT", color = DarkBackground, fontWeight = FontWeight.Black)
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Back to Lobby", color = EmeraldAccent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// =============================================================================
// MINING HUB & LIVE 6-COIN MARKET PRICES (Dual INR & USDT, Zero GST)
// =============================================================================
@Composable
private fun CryptoMiningMarketsTab(
    adminConfig: AdminConfig,
    marketPrices: Map<CryptoCoin, CryptoMarketPrice>,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    isRefreshingPrices: Boolean,
    activeCount: Int,
    totalHashrateGh: Double,
    totalLiveAccruedYield: Double,
    totalActivePrincipal: Double,
    onRefreshPrices: () -> Unit,
    onSelectCoinToInvest: (CryptoCoin) -> Unit,
    onOpenPortfolio: () -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mining_rig_anim")
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rig_rotation"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(LuxuryBrushes.obsidianSpotlightGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier.size(56.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val radius = size.minDimension / 2f - 4f
                                    drawCircle(
                                        color = EmeraldAccent.copy(alpha = 0.22f),
                                        radius = radius,
                                        center = center,
                                        style = Stroke(width = 3f)
                                    )
                                    for (i in 0 until 4) {
                                        val angleRad = Math.toRadians((rotationDeg + i * 90f).toDouble())
                                        val endX = center.x + (radius * 0.85f) * cos(angleRad).toFloat()
                                        val endY = center.y + (radius * 0.85f) * sin(angleRad).toFloat()
                                        drawLine(
                                            color = if (i % 2 == 0) GoldPrimary else EmeraldAccent,
                                            start = center,
                                            end = Offset(endX, endY),
                                            strokeWidth = 4f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    drawCircle(color = GoldCream, radius = 5f, center = center)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (activeCount > 0) "CLOUD MINING ACTIVE" else "CLOUD MINING CLUSTER READY",
                                    color = if (activeCount > 0) NeonGreen else GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "System Rate: ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}% Monthly Return",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Active Rigs: $activeCount • Power: ${String.format(Locale.US, "%.1f", totalHashrateGh)} GH/s",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            color = NeonGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("MINED YIELD", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "₹${String.format(Locale.US, "%.4f", totalLiveAccruedYield)}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.4f", totalLiveAccruedYield / usdtRateInr)} USDT",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSelectCoinToInvest(CryptoCoin.BTC) },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mining_open_calculator_btn")
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("ROI & Start Plan", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenPortfolio,
                            border = BorderStroke(1.dp, EmeraldAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mining_open_portfolio_btn")
                        ) {
                            Text(
                                text = "Portfolio (${CryptoDualCurrencyFormatter.formatInr(totalActivePrincipal, false)})",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // UPI Payment Gateway Strip
        item {
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToDeposit() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.QrCode2, contentDescription = "UPI Gateway", tint = NeonGreen, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("UPI PAYMENT GATEWAY CONNECTED", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                text = "Instant Deposit via PhonePe / GPay / Paytm • INR & USDT",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Text("+ DEPOSIT", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
                    text = "SUPPORTED ASSETS (BTC • USDT • SOL • ETH • BNB • XRP)",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRefreshPrices,
                    enabled = !isRefreshingPrices,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isRefreshingPrices) "Syncing..." else "Refresh",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        items(CryptoCoin.entries, key = { it.id }) { coin ->
            val price = marketPrices[coin] ?: CryptoMarketPrice(
                coin = coin,
                priceInr = coin.baselinePriceInr,
                priceUsd = coin.baselinePriceUsd,
                change24hPct = 0.0,
                isLiveApi = false
            )
            val isCoinEnabled = coin.id in adminConfig.enabledCryptoCoins
            val accent = Color(coin.accentColorHex)

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = if (isCoinEnabled) 0.55f else 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("crypto_asset_card_${coin.id.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(coin.symbol, color = accent, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(coin.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = EmeraldAccent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f", adminConfig.cryptoMonthlyReturnPct)}%/mo",
                                        color = EmeraldAccent,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = when (currencyMode) {
                                    DisplayCurrencyMode.BOTH -> "₹${formatMoneyCompact(price.priceInr)}  •  ${formatMoneyCompact(price.priceUsd)} USDT"
                                    DisplayCurrencyMode.INR -> "₹${formatMoneyCompact(price.priceInr)}"
                                    DisplayCurrencyMode.USDT -> "${formatMoneyCompact(price.priceUsd)} USDT"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            val chgColor = if (price.change24hPct >= 0) NeonGreen else NeonRed
                            val sign = if (price.change24hPct >= 0) "+" else ""
                            Text(
                                text = "24h: $sign${String.format(Locale.US, "%.2f", price.change24hPct)}% ${if (price.isLiveApi) "• LIVE" else "• CACHED"}",
                                color = chgColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Button(
                        onClick = { onSelectCoinToInvest(coin) },
                        enabled = isCoinEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            disabledContainerColor = DarkCardSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("crypto_invest_coin_${coin.id.lowercase()}")
                    ) {
                        Text(
                            text = if (isCoinEnabled) "Mine / Invest" else "Paused",
                            color = if (isCoinEnabled) DarkBackground else TextMuted,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// INVEST & TRADE TAB (Interactive ROI Calculator in INR & USDT — Zero GST)
// =============================================================================
@Composable
private fun CryptoPlansAndRoiTab(
    adminConfig: AdminConfig,
    walletBalance: Double,
    usdtRateInr: Double,
    currencyMode: DisplayCurrencyMode,
    selectedCoin: CryptoCoin,
    onSelectCoin: (CryptoCoin) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    inputIsUsdt: Boolean,
    onToggleInputCurrency: (Boolean) -> Unit,
    durationMonths: Int,
    onDurationChange: (Int) -> Unit,
    isCompounded: Boolean,
    onCompoundedChange: (Boolean) -> Unit,
    onStartInvestment: () -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    val rawAmount = amountText.toDoubleOrNull() ?: 0.0
    val parsedAmountInr = if (inputIsUsdt) rawAmount * usdtRateInr else rawAmount
    val projection = remember(
        parsedAmountInr,
        adminConfig.cryptoMonthlyReturnPct,
        durationMonths,
        isCompounded
    ) {
        CryptoRoiCalculator.projectRoi(
            principalInr = parsedAmountInr,
            monthlyReturnPct = adminConfig.cryptoMonthlyReturnPct,
            durationMonths = durationMonths,
            isCompounded = isCompounded
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RoiCalculatorCard(
                adminConfig = adminConfig,
                walletBalance = walletBalance,
                usdtRateInr = usdtRateInr,
                currencyMode = currencyMode,
                selectedCoin = selectedCoin,
                onSelectCoin = onSelectCoin,
                amountText = amountText,
                onAmountChange = onAmountChange,
                inputIsUsdt = inputIsUsdt,
                onToggleInputCurrency = onToggleInputCurrency,
                durationMonths = durationMonths,
                onDurationChange = onDurationChange,
                isCompounded = isCompounded,
                onCompoundedChange = onCompoundedChange,
                projection = projection,
                onStartInvestment = onStartInvestment,
                onNavigateToDeposit = onNavigateToDeposit
            )
        }
    }
}

@Composable
fun RoiCalculatorCard(
    adminConfig: AdminConfig,
    walletBalance: Double,
    usdtRateInr: Double,
    currencyMode: DisplayCurrencyMode,
    selectedCoin: CryptoCoin,
    onSelectCoin: (CryptoCoin) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    inputIsUsdt: Boolean,
    onToggleInputCurrency: (Boolean) -> Unit,
    durationMonths: Int,
    onDurationChange: (Int) -> Unit,
    isCompounded: Boolean,
    onCompoundedChange: (Boolean) -> Unit,
    projection: com.example.model.RoiProjection,
    onStartInvestment: () -> Unit,
    onNavigateToDeposit: () -> Unit
) {
    val parsedRaw = amountText.toDoubleOrNull() ?: 0.0
    val parsedInr = if (inputIsUsdt) parsedRaw * usdtRateInr else parsedRaw
    val isCoinEnabled = selectedCoin.id in adminConfig.enabledCryptoCoins
    val hasSufficientBalance = parsedInr >= 100.0 && walletBalance >= parsedInr

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roi_calculator_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Calculate, contentDescription = "ROI Calculator", tint = GoldPrimary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("ROI & EARNINGS CALCULATOR", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text(
                            text = "Live System Rate: ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}% / Month • INR & USDT",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }

            // Input Currency Toggle: Enter in INR vs USDT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (!inputIsUsdt) GoldPrimary else DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clickable { onToggleInputCurrency(false) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "Input in ₹ INR",
                            color = if (!inputIsUsdt) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Surface(
                    color = if (inputIsUsdt) EmeraldAccent else DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clickable { onToggleInputCurrency(true) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "Input in USDT ($)",
                            color = if (inputIsUsdt) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Coin Selector
            Text("SELECT MINING ASSET", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CryptoCoin.entries.forEach { coin ->
                    val enabled = coin.id in adminConfig.enabledCryptoCoins
                    val selected = selectedCoin == coin
                    val accent = Color(coin.accentColorHex)
                    Surface(
                        color = if (selected) accent else DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) GoldCream else accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clickable(enabled = enabled) { onSelectCoin(coin) }
                            .testTag("roi_coin_${coin.id.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = if (enabled) coin.symbol else "${coin.symbol} (Off)",
                                color = if (selected) DarkBackground else if (enabled) TextPrimary else TextMuted,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    if (raw.all { it.isDigit() || it == '.' }) onAmountChange(raw)
                },
                label = {
                    val walletUsdt = CryptoDualCurrencyFormatter.usdtFromInr(walletBalance, usdtRateInr)
                    Text(
                        if (inputIsUsdt) {
                            "Amount (USDT) • Wallet: ${String.format(Locale.US, "%.2f", walletUsdt)} USDT"
                        } else {
                            "Amount (₹) • Wallet: ₹${String.format(Locale.US, "%.0f", walletBalance)}"
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        if (inputIsUsdt) Icons.Default.AttachMoney else Icons.Default.CurrencyRupee,
                        contentDescription = null,
                        tint = GoldPrimary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    focusedLabelColor = GoldPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("roi_amount_input")
            )

            // Dual Conversion Preview Line
            Text(
                text = "Equivalent: ₹${String.format(Locale.US, "%,.2f", parsedInr)}  •  ${String.format(Locale.US, "%,.2f", CryptoDualCurrencyFormatter.usdtFromInr(parsedInr, usdtRateInr))} USDT",
                color = GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = if (inputIsUsdt) listOf(5, 10, 25, 50, 100, 500) else listOf(500, 1000, 5000, 10000, 50000)
                presets.forEach { preset ->
                    val isSel = amountText == preset.toString()
                    Surface(
                        color = if (isSel) NeonGreen else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clickable { onAmountChange(preset.toString()) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = if (inputIsUsdt) "$preset USDT" else "₹$preset",
                                color = if (isSel) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("INVESTMENT DURATION", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Text("$durationMonths Month${if (durationMonths > 1) "s" else ""}", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Slider(
                value = durationMonths.toFloat(),
                onValueChange = { onDurationChange(it.roundToInt().coerceIn(1, 24)) },
                valueRange = 1f..24f,
                steps = 22,
                colors = SliderDefaults.colors(
                    thumbColor = GoldPrimary,
                    activeTrackColor = GoldPrimary,
                    inactiveTrackColor = DarkBorder
                ),
                modifier = Modifier.testTag("roi_duration_slider")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1, 3, 6, 12, 24).forEach { m ->
                    val isSel = durationMonths == m
                    Surface(
                        color = if (isSel) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clickable { onDurationChange(m) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${m}M",
                                color = if (isSel) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Monthly Auto-Compounding", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            text = if (isCompounded) "Re-invest monthly profit for exponential growth" else "Fixed simple payout every 30 days",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = isCompounded,
                        onCheckedChange = onCompoundedChange,
                        modifier = Modifier.testTag("roi_compounding_switch")
                    )
                }
            }

            // Projected Earnings Output Grid (Dual INR + USDT, Zero GST on Investment)
            Surface(
                color = EmeraldVelvetSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("roi_projection_summary")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "PROJECTED EARNINGS (${selectedCoin.symbol} • $durationMonths M @ ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}%/mo)",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    )
                    ProjectionRow(
                        "Daily Mining Earnings",
                        "+${CryptoDualCurrencyFormatter.formatDualLine(projection.dailyYieldInr, usdtRateInr, currencyMode)}",
                        TextPrimary
                    )
                    ProjectionRow(
                        "Avg Monthly Profit",
                        "+${CryptoDualCurrencyFormatter.formatDualLine(projection.monthlyIncomeInr, usdtRateInr, currencyMode)}",
                        GoldLight
                    )
                    ProjectionRow(
                        "Total Projected Profit",
                        "+${CryptoDualCurrencyFormatter.formatDualLine(projection.totalProjectedProfitInr, usdtRateInr, currencyMode)}",
                        NeonGreen
                    )
                    HorizontalDivider(color = DarkBorder)
                    ProjectionRow(
                        "Total Maturity Value",
                        CryptoDualCurrencyFormatter.formatDualLine(projection.grossMaturityValueInr, usdtRateInr, currencyMode),
                        NeonGreen,
                        bold = true
                    )
                }
            }

            if (hasSufficientBalance) {
                Button(
                    onClick = onStartInvestment,
                    enabled = isCoinEnabled,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("roi_start_investment_btn")
                ) {
                    Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "START ${selectedCoin.symbol} MINING (₹${parsedInr.toInt()} / ${String.format(Locale.US, "%.2f", parsedInr / usdtRateInr)} USDT)",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Button(
                    onClick = onNavigateToDeposit,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("roi_upi_deposit_cta_btn")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (parsedInr < 100.0) "ENTER MIN ₹100 OR DEPOSIT VIA UPI"
                        else "ADD FUNDS VIA UPI GATEWAY (NEED ₹${(parsedInr - walletBalance).coerceAtLeast(0.0).toInt()})",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectionRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (bold) TextPrimary else TextSecondary,
            fontWeight = if (bold) FontWeight.Black else FontWeight.Medium,
            fontSize = if (bold) 12.5.sp else 11.sp,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = value,
            color = valueColor,
            fontWeight = FontWeight.Black,
            fontSize = if (bold) 13.5.sp else 11.5.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.3f)
        )
    }
}

// =============================================================================
// PORTFOLIO TAB (Dual INR & USDT + Zero GST on Mining Returns; 3% only on Account Payout)
// =============================================================================
@Composable
private fun CryptoPortfolioTab(
    adminConfig: AdminConfig,
    walletBalance: Double,
    withdrawableBalance: Double,
    totalActivePrincipal: Double,
    totalLiveAccruedYield: Double,
    totalClaimedProfit: Double,
    activePositions: List<CryptoInvestmentPosition>,
    closedPositions: List<CryptoInvestmentPosition>,
    marketPrices: Map<CryptoCoin, CryptoMarketPrice>,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    liveNowMs: Long,
    cryptoTransactions: List<TransactionRecord>,
    onClaimYield: (String) -> Unit,
    onRedeemPrincipal: (String) -> Unit,
    onOpenCalculator: () -> Unit,
    onNavigateToDeposit: () -> Unit,
    onNavigateToWithdraw: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, LuxuryBrushes.goldBezelHorizontal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("crypto_portfolio_summary_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(LuxuryBrushes.velvetWalletGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PORTFOLIO OVERVIEW (₹ INR & USDT)", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TOTAL INVESTED + LIVE YIELD", color = TextSecondary, fontSize = 10.sp)
                            val portfolioTotal = totalActivePrincipal + totalLiveAccruedYield
                            Text(
                                text = "₹${String.format(Locale.US, "%,.2f", portfolioTotal)}",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 23.sp
                            )
                            Text(
                                text = "${String.format(Locale.US, "%,.2f", CryptoDualCurrencyFormatter.usdtFromInr(portfolioTotal, usdtRateInr))} USDT",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        Surface(color = EmeraldAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}% / Mo",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Principal Locked", color = TextSecondary, fontSize = 10.sp)
                            Text(
                                text = CryptoDualCurrencyFormatter.formatDualLine(totalActivePrincipal, usdtRateInr, currencyMode),
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Claimable Yield", color = TextSecondary, fontSize = 10.sp)
                            Text(
                                text = "₹${String.format(Locale.US, "%.4f", totalLiveAccruedYield)} (${String.format(Locale.US, "%.4f", totalLiveAccruedYield / usdtRateInr)} USDT)",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Withdrawable: ₹${String.format(Locale.US, "%.2f", withdrawableBalance)}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Claimed: ₹${String.format(Locale.US, "%.2f", totalClaimedProfit)}",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNavigateToDeposit,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("portfolio_upi_deposit_btn")
                        ) {
                            Text("+ UPI Deposit", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onNavigateToWithdraw,
                            border = BorderStroke(1.dp, GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("portfolio_withdraw_btn")
                        ) {
                            Text("Account Payout", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (activePositions.isNotEmpty() && totalActivePrincipal > 0.0) {
            item {
                val groupedByCoin = activePositions.groupBy { it.coin }
                    .mapValues { (_, list) -> list.sumOf { it.principalInr } }
                    .entries
                    .sortedByDescending { it.value }

                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(92.dp)
                                .padding(4.dp)
                        ) {
                            var startAngle = -90f
                            val stroke = Stroke(width = 18f, cap = StrokeCap.Butt)
                            groupedByCoin.forEach { (coin, sum) ->
                                val sweep = ((sum / totalActivePrincipal) * 360.0).toFloat()
                                drawArc(
                                    color = Color(coin.accentColorHex),
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = stroke,
                                    size = Size(size.width, size.height)
                                )
                                startAngle += sweep
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("ASSET ALLOCATION", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            groupedByCoin.forEach { (coin, sum) ->
                                val pct = (sum / totalActivePrincipal) * 100.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(coin.accentColorHex))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("${coin.symbol} (${String.format(Locale.US, "%.1f", pct)}%)", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = "₹${sum.toInt()} / ${String.format(Locale.US, "%.1f", sum / usdtRateInr)} USDT",
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ACTIVE MINING POSITIONS (${activePositions.size})", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                TextButton(onClick = onOpenCalculator, modifier = Modifier.heightIn(min = 48.dp)) {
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
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(36.dp))
                        Text("No Active Mining Investments Yet", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "Start Normal, VIP, or Daily plans with ₹ INR or USDT at ${String.format(Locale.US, "%.1f", adminConfig.cryptoMonthlyReturnPct)}% monthly return.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onOpenCalculator,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Browse Plans & Start", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            items(activePositions, key = { it.id }) { pos ->
                val coin = pos.coin
                val accent = Color(coin.accentColorHex)
                val accrued = CryptoRoiCalculator.calculateAccruedYield(pos, liveNowMs)
                val priceInr = marketPrices[coin]?.priceInr ?: coin.baselinePriceInr
                val estCoins = if (priceInr > 0) pos.principalInr / priceInr else 0.0

                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portfolio_position_${pos.id}")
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
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(coin.symbol, color = accent, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${pos.planName.ifBlank { coin.displayName }} • ${pos.effectiveDurationDays}D",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "≈ ${String.format(Locale.US, "%.6f", estCoins)} ${coin.symbol} • ${dateFmt.format(Date(pos.startedAtMs))}",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Surface(color = NeonGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", pos.monthlyReturnPct)}%/mo",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        val isMatured = pos.isMatured(liveNowMs)
                        val remDays = pos.remainingDays(liveNowMs)
                        val elapsedDays = pos.elapsedDays(liveNowMs)
                        val validityProgress = pos.progressFraction(liveNowMs)
                        val maturityDateStr = remember(pos.maturityAtMs) {
                            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(pos.maturityAtMs))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Principal: ${CryptoDualCurrencyFormatter.formatDualLine(pos.principalInr, usdtRateInr, currencyMode)}",
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Daily: +₹${String.format(Locale.US, "%.2f", pos.dailyYieldInr)}/day • +₹${String.format(Locale.US, "%.2f", pos.hourlyYieldInr)}/hr Auto",
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "+₹${String.format(Locale.US, "%.4f", accrued)}",
                                    color = NeonGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Daily Profit Ready",
                                    color = TextSecondary,
                                    fontSize = 9.5.sp
                                )
                            }
                        }

                        // Plan Validity Lock & Progress Status
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isMatured) NeonGreen.copy(alpha = 0.5f) else GoldPrimary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isMatured) {
                                            "✅ Validity Complete • Principal Unlocked!"
                                        } else {
                                            "🔒 Principal Locked • $remDays/${pos.effectiveDurationDays} Days Left"
                                        },
                                        color = if (isMatured) NeonGreen else GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 10.5.sp
                                    )
                                    Text(
                                        text = "Day $elapsedDays/${pos.effectiveDurationDays}",
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { validityProgress },
                                    color = if (isMatured) NeonGreen else GoldPrimary,
                                    trackColor = DarkBorder,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                                Text(
                                    text = if (isMatured) {
                                        "Matured on $maturityDateStr — Poora paisa (Principal + Profit) nikal sakte hain."
                                    } else {
                                        "Matures: $maturityDateStr • Poora paisa validity ke baad hi niklega; abhi roz ka Daily Profit nikal sakte hain."
                                    },
                                    color = TextSecondary,
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val todayKey = remember(liveNowMs / 60_000L) { CryptoRoiCalculator.todayDateKey(liveNowMs) }
                            val canDailyWithdraw = pos.canWithdrawDailyToday(todayKey)
                            Button(
                                enabled = canDailyWithdraw,
                                onClick = { onClaimYield(pos.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldAccent,
                                    disabledContainerColor = DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("claim_daily_yield_${pos.id}")
                            ) {
                                Text(
                                    text = if (canDailyWithdraw) {
                                        "Withdraw ₹${String.format(Locale.US, "%.2f", pos.exactDailyAccrualInr)}"
                                    } else {
                                        "Claimed (${pos.dailyWithdrawCount}/${pos.effectiveDurationDays}D)"
                                    },
                                    color = if (canDailyWithdraw) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onRedeemPrincipal(pos.id) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isMatured) GoldPrimary.copy(alpha = 0.16f) else DarkSurfaceVariant
                                ),
                                border = BorderStroke(1.dp, if (isMatured) GoldPrimary else DarkBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("redeem_principal_${pos.id}")
                            ) {
                                if (!isMatured) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = if (isMatured) "Redeem Full" else "Locked (${remDays}D)",
                                    color = if (isMatured) GoldLight else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (closedPositions.isNotEmpty()) {
            item {
                Text("REDEEMED POSITIONS (${closedPositions.size})", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            items(closedPositions.take(5), key = { it.id }) { pos ->
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${pos.planName.ifBlank { pos.coin.symbol }} • ₹${pos.principalInr.toInt()}", color = TextPrimary, fontSize = 12.sp)
                        Text("Claimed: ₹${String.format(Locale.US, "%.2f", pos.totalClaimedInr)}", color = EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (cryptoTransactions.isNotEmpty()) {
            item {
                Text("RECENT CRYPTO LEDGER", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            items(cryptoTransactions.take(6), key = { it.id }) { txn ->
                ActivityLedgerRow(txn = txn, usdtRateInr = usdtRateInr, dateFmt = dateFmt)
            }
        }
    }
}

// =============================================================================
// ACTIVITY LEDGER TAB
// =============================================================================
@Composable
private fun CryptoActivityTab(
    cryptoTransactions: List<TransactionRecord>,
    currencyMode: DisplayCurrencyMode,
    usdtRateInr: Double,
    onOpenPlans: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    var activityFilter by remember { mutableStateOf("ALL") }

    val hourlyTxns = remember(cryptoTransactions) {
        cryptoTransactions.filter {
            it.paymentMethod.contains("Hourly Auto-Profit", ignoreCase = true) ||
                it.remarks.contains("Hour #", ignoreCase = true) ||
                it.remarks.contains("Hourly", ignoreCase = true)
        }
    }
    val dailyTxns = remember(cryptoTransactions) {
        cryptoTransactions.filter {
            it.paymentMethod.contains("Daily Plan Withdrawal", ignoreCase = true) ||
                it.remarks.contains("Daily Withdrawal", ignoreCase = true)
        }
    }
    val displayedTxns = remember(cryptoTransactions, hourlyTxns, dailyTxns, activityFilter) {
        when (activityFilter) {
            "HOURLY" -> hourlyTxns
            "DAILY" -> dailyTxns
            else -> cryptoTransactions
        }
    }
    val totalHourlyEarned = remember(hourlyTxns) { hourlyTxns.sumOf { it.amount } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HOURLY PROFIT HISTORY (हर घंटे का प्रॉफिट)",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${hourlyTxns.size} Hourly Entries Logged",
                            color = TextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "+₹${String.format(Locale.US, "%.2f", totalHourlyEarned)}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(totalHourlyEarned, usdtRateInr))} USDT",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "All Activity (${cryptoTransactions.size})",
                    "HOURLY" to "⏱️ Hourly Profit (${hourlyTxns.size})",
                    "DAILY" to "Daily Withdraw (${dailyTxns.size})"
                ).forEach { (key, label) ->
                    val isSel = activityFilter == key
                    FilterChip(
                        selected = isSel,
                        onClick = { activityFilter = key },
                        label = {
                            Text(
                                text = label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = DarkBackground,
                            containerColor = DarkSurface,
                            labelColor = TextPrimary
                        )
                    )
                }
            }
        }

        if (displayedTxns.isEmpty()) {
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
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(38.dp))
                        Text("No Profit / Investment Activity Yet", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Buy a Normal, VIP, or Daily plan to see every hour's profit history here.", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Button(onClick = onOpenPlans, colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary), modifier = Modifier.height(48.dp)) {
                            Text("Explore Plans", color = DarkBackground, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        } else {
            items(displayedTxns, key = { it.id }) { txn ->
                ActivityLedgerRow(txn = txn, usdtRateInr = usdtRateInr, dateFmt = dateFmt)
            }
        }
    }
}

@Composable
private fun ActivityLedgerRow(
    txn: TransactionRecord,
    usdtRateInr: Double,
    dateFmt: SimpleDateFormat
) {
    val isCredit = txn.type != TransactionType.GAME_BET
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
                Text(txn.remarks.ifBlank { txn.paymentMethod }, color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Text(dateFmt.format(Date(txn.timestamp)), color = TextSecondary, fontSize = 9.5.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isCredit) "+" else "-"}₹${String.format(Locale.US, "%.2f", txn.amount)}",
                    color = if (isCredit) NeonGreen else WarningOrange,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                Text(
                    text = "${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(txn.amount, usdtRateInr))} USDT",
                    color = TextSecondary,
                    fontSize = 9.5.sp
                )
            }
        }
    }
}

private fun formatMoneyCompact(value: Double): String {
    return if (value >= 1000.0) {
        String.format(Locale.US, "%,.0f", value)
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}
