package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.data.GameRepository
import com.example.model.CryptoHubSection
import com.example.ui.components.CustomerServiceBotDialog
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.AppLocalizer
import com.example.util.LocalAppStrings
import com.example.util.LuxuryImageLoader
import com.example.util.configureAppCheck

/**
 * Standalone Mining & Investment App Entry Point ("ANGPT MINING").
 * Opens directly into Authentication -> Live APY Bitcoin Mining, Normal/VIP/Daily Plans (INR & USDT),
 * ROI Calculator, Portfolio, UPI Deposit Gateway, and Account Payout (3% GST on Payout only).
 */
class StandaloneMiningActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LuxuryImageLoader.ensureInitialized(applicationContext)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val repository = GameRepository.getInstance(applicationContext)
        repository.setMiningOnlyMode(true)

        setContent {
            val darkThemeKey by repository.darkThemeKey.collectAsState()
            val appLanguage by repository.appLanguage.collectAsState()
            val themeStyle = DarkThemeStyle.fromKey(darkThemeKey)
            val appStrings = remember(appLanguage) { AppLocalizer.forCode(appLanguage) }
            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                MyApplicationTheme(darkTheme = true, themeStyle = themeStyle) {
                    StandaloneMiningAppRoot(repository = repository)
                }
            }
        }
    }
}

@Composable
fun StandaloneMiningAppRoot(repository: GameRepository) {
    val currentUser by repository.currentUser.collectAsState()
    val selectedCryptoSection by repository.selectedCryptoHubSection.collectAsState()
    val strings = LocalAppStrings.current
    var currentScreen by remember {
        mutableStateOf(if (currentUser == null) AppScreen.AUTH else AppScreen.CRYPTO_MINING_INVEST)
    }
    var showSupportDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUser?.mobileNumber) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && repository.currentUser.value != null) {
                repository.processHourlyProfitAutoCredits()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentUser) {
        if (currentUser == null) {
            currentScreen = AppScreen.AUTH
        } else {
            repository.processHourlyProfitAutoCredits()
            if (currentScreen == AppScreen.AUTH) {
                repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                currentScreen = AppScreen.CRYPTO_MINING_INVEST
            }
        }
    }

    val showBottomNav = currentUser != null && currentScreen in setOf(
        AppScreen.CRYPTO_MINING_INVEST,
        AppScreen.WALLET_DEPOSIT,
        AppScreen.WALLET_WITHDRAW,
        AppScreen.USER_STATS
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (currentUser != null && currentScreen == AppScreen.CRYPTO_MINING_INVEST) {
                ExtendedFloatingActionButton(
                    onClick = { showSupportDialog = true },
                    containerColor = GoldPrimary,
                    contentColor = DarkBackground,
                    shape = RoundedCornerShape(24.dp),
                    icon = { Icon(Icons.Default.SupportAgent, contentDescription = strings.help24x7) },
                    text = { Text(strings.help24x7, fontWeight = FontWeight.Black, fontSize = 11.5.sp) },
                    modifier = Modifier.testTag("mining_floating_ai_support_button")
                )
            }
        },
        bottomBar = {
            if (showBottomNav) {
                NavigationBar(
                    containerColor = DarkBackground,
                    contentColor = GoldPrimary,
                    tonalElevation = 10.dp
                ) {
                    val isPlansSelected = currentScreen == AppScreen.CRYPTO_MINING_INVEST &&
                        selectedCryptoSection != CryptoHubSection.PORTFOLIO
                    NavigationBarItem(
                        selected = isPlansSelected,
                        onClick = {
                            repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                            currentScreen = AppScreen.CRYPTO_MINING_INVEST
                        },
                        icon = { Icon(Icons.Default.Layers, contentDescription = strings.navPlans) },
                        label = { Text(strings.navPlans, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DarkBackground,
                            selectedTextColor = GoldCream,
                            indicatorColor = GoldPrimary,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("mining_nav_plans")
                    )

                    NavigationBarItem(
                        selected = currentScreen == AppScreen.CRYPTO_MINING_INVEST &&
                            selectedCryptoSection == CryptoHubSection.PORTFOLIO,
                        onClick = {
                            repository.setSelectedCryptoHubSection(CryptoHubSection.PORTFOLIO)
                            currentScreen = AppScreen.CRYPTO_MINING_INVEST
                        },
                        icon = { Icon(Icons.Default.PieChart, contentDescription = strings.navPortfolio) },
                        label = { Text(strings.navPortfolio, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DarkBackground,
                            selectedTextColor = GoldCream,
                            indicatorColor = GoldPrimary,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("mining_nav_portfolio")
                    )

                    NavigationBarItem(
                        selected = currentScreen == AppScreen.WALLET_DEPOSIT || currentScreen == AppScreen.WALLET_WITHDRAW,
                        onClick = { currentScreen = AppScreen.WALLET_DEPOSIT },
                        icon = { Icon(Icons.Default.QrCode2, contentDescription = strings.navUpiPay) },
                        label = { Text(strings.navUpiPay, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DarkBackground,
                            selectedTextColor = GoldCream,
                            indicatorColor = NeonGreen,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("mining_nav_upi")
                    )

                    NavigationBarItem(
                        selected = currentScreen == AppScreen.USER_STATS,
                        onClick = { currentScreen = AppScreen.USER_STATS },
                        icon = { Icon(Icons.Default.Person, contentDescription = strings.navAccount) },
                        label = { Text(strings.navAccount, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DarkBackground,
                            selectedTextColor = GoldCream,
                            indicatorColor = GoldPrimary,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("mining_nav_account")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                AppScreen.AUTH -> {
                    AuthScreen(
                        repository = repository,
                        onAuthSuccess = {
                            repository.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                            currentScreen = AppScreen.CRYPTO_MINING_INVEST
                        },
                        onOpenSupport = { showSupportDialog = true }
                    )
                }

                AppScreen.CRYPTO_MINING_INVEST, AppScreen.HOME -> {
                    CryptoInvestmentScreen(
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS },
                        onNavigateToDeposit = { currentScreen = AppScreen.WALLET_DEPOSIT },
                        onNavigateToWithdraw = { currentScreen = AppScreen.WALLET_WITHDRAW }
                    )
                }

                AppScreen.WALLET_DEPOSIT -> {
                    BackHandler { currentScreen = AppScreen.CRYPTO_MINING_INVEST }
                    WalletGatewayScreen(
                        repository = repository,
                        initialTab = WalletTab.DEPOSIT,
                        onBack = { currentScreen = AppScreen.CRYPTO_MINING_INVEST },
                        onOpenSupport = { showSupportDialog = true },
                        onOpenAllGameHistory = { currentScreen = AppScreen.WALLET_HISTORY }
                    )
                }

                AppScreen.WALLET_WITHDRAW -> {
                    BackHandler { currentScreen = AppScreen.CRYPTO_MINING_INVEST }
                    WalletGatewayScreen(
                        repository = repository,
                        initialTab = WalletTab.WITHDRAW,
                        onBack = { currentScreen = AppScreen.CRYPTO_MINING_INVEST },
                        onOpenSupport = { showSupportDialog = true },
                        onOpenAllGameHistory = { currentScreen = AppScreen.WALLET_HISTORY }
                    )
                }

                AppScreen.WALLET_HISTORY, AppScreen.WALLET_DEPOSIT_HISTORY, AppScreen.WALLET_WITHDRAW_HISTORY -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    WalletGatewayScreen(
                        repository = repository,
                        initialTab = WalletTab.PASSBOOK,
                        initialPassbookFilter = when (currentScreen) {
                            AppScreen.WALLET_DEPOSIT_HISTORY -> "DEPOSIT"
                            AppScreen.WALLET_WITHDRAW_HISTORY -> "WITHDRAWAL"
                            else -> "DEP_WITHDRAW"
                        },
                        onBack = { currentScreen = AppScreen.USER_STATS },
                        onOpenSupport = { showSupportDialog = true },
                        onOpenAllGameHistory = { currentScreen = AppScreen.CRYPTO_MINING_INVEST }
                    )
                }

                AppScreen.USER_STATS -> {
                    BackHandler { currentScreen = AppScreen.CRYPTO_MINING_INVEST }
                    UserStatsScreen(
                        user = currentUser,
                        repository = repository,
                        onBack = { currentScreen = AppScreen.CRYPTO_MINING_INVEST },
                        onLogout = {
                            repository.logout()
                            currentScreen = AppScreen.AUTH
                        },
                        onOpenSupport = { showSupportDialog = true },
                        onNavigate = { target ->
                            currentScreen = when (target) {
                                AppScreen.HOME -> AppScreen.CRYPTO_MINING_INVEST
                                else -> target
                            }
                        }
                    )
                }

                AppScreen.CHANGE_AVATAR -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    ChangeAvatarScreen(
                        user = currentUser,
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS }
                    )
                }

                AppScreen.SETTINGS -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    SettingsScreen(
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS },
                        onOpenSupport = { showSupportDialog = true },
                        onOpenLanguage = { currentScreen = AppScreen.LANGUAGE }
                    )
                }

                AppScreen.LANGUAGE -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    LanguageScreen(
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS }
                    )
                }

                AppScreen.VIP_LEVEL -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    VipLevelScreen(
                        user = currentUser,
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS }
                    )
                }

                AppScreen.PROMOTION_AGENCY -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    PromotionAgencyScreen(
                        user = currentUser,
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS }
                    )
                }

                AppScreen.CCTV_CAMERA -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    CctvCameraScreen(
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS }
                    )
                }

                AppScreen.E_NACH_MANDATE -> {
                    BackHandler { currentScreen = AppScreen.USER_STATS }
                    ENachMandateScreen(
                        repository = repository,
                        onBack = { currentScreen = AppScreen.USER_STATS },
                        onNavigateToDeposit = { currentScreen = AppScreen.WALLET_DEPOSIT }
                    )
                }

                else -> {
                    currentScreen = AppScreen.CRYPTO_MINING_INVEST
                }
            }
        }
    }

    if (showSupportDialog) {
        CustomerServiceBotDialog(
            repository = repository,
            onDismiss = { showSupportDialog = false }
        )
    }
}
