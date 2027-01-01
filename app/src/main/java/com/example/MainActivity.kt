package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.ui.components.CustomerServiceBotDialog
import com.example.ui.components.DepositApprovedCongratulationsDialog
import com.example.ui.components.FirstDepositBonusPopup
import com.example.ui.components.InAppNotificationBanner
import com.example.ui.components.InAppNotificationCenterDialog
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.components.LocalOpenAllGameHistory
import com.example.ui.components.PlayerIncomingCallOverlay
import com.example.ui.components.TopHeaderBar
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.AppLocalizer
import com.example.util.BiometricAuthHelper
import com.example.util.LocalAppStrings
import com.example.util.LuxuryImageLoader
import com.example.util.configureAppCheck

class MainActivity : FragmentActivity() {
    private fun handleReferralIntent(incomingIntent: android.content.Intent?, repository: GameRepository) {
        val refCode = GameRepository.extractReferralFromIntent(incomingIntent)
        if (!refCode.isNullOrBlank()) {
            repository.setPendingDeepLinkReferralCode(refCode)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LuxuryImageLoader.ensureInitialized(applicationContext)
        com.example.util.PlayerDepositNotificationHelper.ensureChannel(applicationContext)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val repository = GameRepository.getInstance(applicationContext)
        repository.setMiningOnlyMode(false)
        handleReferralIntent(intent, repository)
        val openWalletHistoryOnLaunch = intent?.getBooleanExtra(
            com.example.util.PlayerDepositNotificationHelper.EXTRA_OPEN_WALLET_HISTORY,
            false
        ) == true

        setContent {
            val darkThemeKey by repository.darkThemeKey.collectAsState()
            val appLanguage by repository.appLanguage.collectAsState()
            val themeStyle = DarkThemeStyle.fromKey(darkThemeKey)
            val appStrings = remember(appLanguage) { AppLocalizer.forCode(appLanguage) }
            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                MyApplicationTheme(darkTheme = true, themeStyle = themeStyle) {
                    MainAppRoot(
                        repository = repository,
                        openWalletHistoryOnLaunch = openWalletHistoryOnLaunch
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        GameRepository.getInstance(applicationContext).reportPlayerAppLifecycle(inBackground = false)
    }

    override fun onStop() {
        GameRepository.getInstance(applicationContext).reportPlayerAppLifecycle(inBackground = true)
        super.onStop()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val repository = GameRepository.getInstance(applicationContext)
        handleReferralIntent(intent, repository)
    }
}

@Composable
fun MainAppRoot(
    repository: GameRepository,
    openWalletHistoryOnLaunch: Boolean = false
) {
    val currentUser by repository.currentUser.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()
    val biometricAppLockEnabled by repository.biometricAppLockEnabled.collectAsState()
    val strings = LocalAppStrings.current
    val lockContext = LocalContext.current

    var currentScreen by remember {
        mutableStateOf(if (openWalletHistoryOnLaunch) AppScreen.WALLET_HISTORY else AppScreen.HOME)
    }
    var selectedFiftyGameId by remember { mutableStateOf("g50_01") }
    var showSupportDialog by remember { mutableStateOf(false) }
    var supportInitialTab by remember { mutableIntStateOf(0) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showFirstDepositPopup by remember { mutableStateOf(false) }
    var hasAutoShownPopupThisSession by remember { mutableStateOf(false) }
    var hasRequestedNotifPermThisSession by remember { mutableStateOf(false) }
    var prefillDepositAmount by remember { mutableStateOf<Double?>(null) }
    var isVaultLocked by remember { mutableStateOf(biometricAppLockEnabled && currentUser != null) }

    val pendingDeepLinkReferral by repository.pendingDeepLinkReferralCode.collectAsState()
    val approvedDepositPopup by repository.approvedDepositPopup.collectAsState()
    val inAppNotifications by repository.inAppNotifications.collectAsState()
    val activeInAppBanner by repository.activeInAppBanner.collectAsState()
    val unreadNotificationCount = remember(inAppNotifications) { inAppNotifications.count { !it.isRead } }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val playerNotifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.example.util.PlayerDepositNotificationHelper.ensureChannel(lockContext)
        }
    }

    LaunchedEffect(currentUser?.mobileNumber) {
        if (currentUser != null && !hasRequestedNotifPermThisSession &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            hasRequestedNotifPermThisSession = true
            if (!com.example.util.PlayerDepositNotificationHelper.hasNotificationPermission(lockContext)) {
                playerNotifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(activeInAppBanner?.id) {
        if (activeInAppBanner != null) {
            kotlinx.coroutines.delay(4500L)
            repository.dismissActiveInAppBanner()
        }
    }

    LaunchedEffect(currentScreen, selectedFiftyGameId, currentUser?.mobileNumber) {
        if (currentUser != null) {
            val nonGameScreens = setOf(
                AppScreen.AUTH, AppScreen.HOME, AppScreen.WALLET_DEPOSIT,
                AppScreen.WALLET_WITHDRAW, AppScreen.WALLET_HISTORY,
                AppScreen.WALLET_DEPOSIT_HISTORY, AppScreen.WALLET_WITHDRAW_HISTORY,
                AppScreen.ALL_GAME_HISTORY, AppScreen.USER_STATS,
                AppScreen.CHANGE_AVATAR, AppScreen.TOP_UP_COUPONS,
                AppScreen.SETTINGS, AppScreen.LANGUAGE,
                AppScreen.VIP_LEVEL, AppScreen.PROMOTION_AGENCY
            )
            val label = if (currentScreen == AppScreen.FIFTY_GAME_ARENA) {
                com.example.model.FiftyGamesCatalog.findById(selectedFiftyGameId).name
            } else {
                currentScreen.title
            }
            repository.reportPlayerScreenState(
                screenLabel = label,
                isWaitingInGame = currentScreen !in nonGameScreens
            )
        }
    }

    LaunchedEffect(currentUser?.mobileNumber, lifecycleOwner) {
        if (currentUser == null) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                repository.refreshPlayerPresenceHeartbeat()
            }
        }
    }

    LaunchedEffect(currentUser?.mobileNumber, pendingDeepLinkReferral) {
        val activeUser = currentUser
        val deepRef = pendingDeepLinkReferral
        if (activeUser != null && !deepRef.isNullOrBlank()) {
            if (activeUser.referredBy.isBlank()) {
                repository.applyReferralCodeInSettings(deepRef) { res ->
                    val msg = res.getOrNull()
                        ?: res.exceptionOrNull()?.message
                        ?: "Refer link code process hua"
                    android.widget.Toast.makeText(lockContext, msg, android.widget.Toast.LENGTH_LONG).show()
                    repository.clearPendingDeepLinkReferralCode()
                }
            } else {
                repository.clearPendingDeepLinkReferralCode()
            }
        }
        if (activeUser != null && currentScreen == AppScreen.AUTH) {
            currentScreen = AppScreen.HOME
        }
        val mobile = activeUser?.mobileNumber
        if (activeUser != null && !hasAutoShownPopupThisSession && !mobile.isNullOrBlank()) {
            hasAutoShownPopupThisSession = true
            if (!repository.isFirstDepositPopupDismissedToday(mobile)) {
                showFirstDepositPopup = true
            }
        }
        if (activeUser == null) {
            hasAutoShownPopupThisSession = false
            showFirstDepositPopup = false
            isVaultLocked = false
        }
    }

    // Intercept back button to return to Home when on sub-screens
    BackHandler(enabled = currentScreen != AppScreen.HOME && currentUser != null) {
        currentScreen = AppScreen.HOME
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (currentUser != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
                TopHeaderBar(
                    user = currentUser,
                    onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT },
                    onNavigateToWithdraw = { currentScreen = AppScreen.WALLET_WITHDRAW },
                    onNavigateToProfile = { currentScreen = AppScreen.USER_STATS },
                    onNavigateToHome = { currentScreen = AppScreen.HOME },
                    onOpenSupport = {
                        supportInitialTab = 0
                        showSupportDialog = true
                    },
                    unreadNotificationCount = unreadNotificationCount,
                    onOpenNotifications = { showNotificationsDialog = true },
                    onRefreshBalance = {
                        val res = repository.refreshUserBalance()
                        res.onSuccess { u ->
                            android.widget.Toast.makeText(
                                context,
                                "✅ Account Refreshed! Game ID: ${u.id} | Balance: ₹${String.format("%.2f", u.wallet.totalBalance)}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (currentUser != null) {
                GamerBottomBar(
                    currentScreen = currentScreen,
                    onSelect = { currentScreen = it }
                )
            }
        },
        floatingActionButton = {
            if (currentUser != null && currentScreen == AppScreen.HOME) {
                ExtendedFloatingActionButton(
                    onClick = {
                        supportInitialTab = 0
                        showSupportDialog = true
                    },
                    containerColor = GoldPrimary,
                    contentColor = DarkBackground,
                    shape = RoundedCornerShape(24.dp),
                    icon = { Icon(Icons.Default.SupportAgent, contentDescription = strings.help24x7) },
                    text = { Text(strings.help24x7, fontWeight = FontWeight.Black, fontSize = 12.sp) },
                    modifier = Modifier.testTag("floating_ai_support_button")
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (currentUser == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Show live game lobby behind the direct Login / Sign Up popup
                    HomeScreen(
                        user = null,
                        adminConfig = adminConfig,
                        repository = repository,
                        onNavigate = {},
                        onOpenFiftyGame = {},
                        onOpenSupport = {
                            supportInitialTab = 0
                            showSupportDialog = true
                        },
                        onOpenSupportFaq = {
                            supportInitialTab = 0
                            showSupportDialog = true
                        },
                        onOpenFirstDepositPopup = {}
                    )
                    // Direct Login & New Number Sign Up popup modal over the lobby
                    AuthScreen(
                        repository = repository,
                        onAuthSuccess = {
                            currentScreen = AppScreen.HOME
                        },
                        onOpenSupport = {
                            supportInitialTab = 0
                            showSupportDialog = true
                        },
                        isPopupOverlay = true
                    )
                }
            } else if (isVaultLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EmeraldObsidianBg)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, ChampagneGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = "Biometric Vault Lock", tint = GoldPrimary, modifier = Modifier.size(56.dp))
                            Text("VIP BIOMETRIC VAULT LOCK", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Text(
                                text = "Verify Face ID or Fingerprint to unlock ${currentUser?.name ?: "your VIP account"}.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    BiometricAuthHelper.authenticate(
                                        context = lockContext,
                                        title = "Unlock 51CLUB Vault",
                                        subtitle = "Face ID / Fingerprint verification",
                                        onSuccess = { isVaultLocked = false },
                                        onError = { msg ->
                                            android.widget.Toast.makeText(lockContext, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("vault_unlock_biometric_btn")
                            ) {
                                Text("UNLOCK WITH FACE ID / BIOMETRIC 🔐", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                            TextButton(
                                onClick = {
                                    isVaultLocked = false
                                    repository.logout()
                                }
                            ) {
                                Text("Switch Account / Login with PIN", color = EmeraldAccent, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                when (currentScreen) {
                    AppScreen.AUTH -> {
                        AuthScreen(
                            repository = repository,
                            onAuthSuccess = {
                                currentScreen = AppScreen.HOME
                            },
                            onOpenSupport = { showSupportDialog = true }
                        )
                    }
                    AppScreen.HOME -> {
                        HomeScreen(
                            user = currentUser,
                            adminConfig = adminConfig,
                            repository = repository,
                            onNavigate = {
                                if (it == AppScreen.WALLET_DEPOSIT) prefillDepositAmount = null
                                currentScreen = it
                            },
                            onOpenFiftyGame = { gameDef ->
                                selectedFiftyGameId = gameDef.id
                                currentScreen = AppScreen.FIFTY_GAME_ARENA
                            },
                            onOpenSupport = {
                                supportInitialTab = 0
                                showSupportDialog = true
                            },
                            onOpenSupportFaq = {
                                supportInitialTab = 1
                                showSupportDialog = true
                            },
                            onOpenFirstDepositPopup = { showFirstDepositPopup = true }
                        )
                    }
                    else -> Unit
                }

                // Check if user is inside a game screen while Maintenance Mode OR specific game is OFF
                val isGameScreen = currentScreen !in setOf(
                    AppScreen.AUTH, AppScreen.HOME, AppScreen.WALLET_DEPOSIT,
                    AppScreen.WALLET_WITHDRAW, AppScreen.WALLET_HISTORY,
                    AppScreen.WALLET_DEPOSIT_HISTORY, AppScreen.WALLET_WITHDRAW_HISTORY,
                    AppScreen.ALL_GAME_HISTORY,
                    AppScreen.USER_STATS, AppScreen.CHANGE_AVATAR, AppScreen.TOP_UP_COUPONS, AppScreen.SETTINGS, AppScreen.LANGUAGE, AppScreen.VIP_LEVEL, AppScreen.PROMOTION_AGENCY
                )
                val isSpecificGameDisabled = when (currentScreen) {
                    AppScreen.AVIATOR,
                    AppScreen.AVIATOR_JETX,
                    AppScreen.AVIATOR_SPACEMAN,
                    AppScreen.AVIATOR_BALLOON_X,
                    AppScreen.AVIATOR_BET_CRASH,
                    AppScreen.AVIATOR_EAGLE -> !adminConfig.isAviatorEnabled
                    AppScreen.COLOR_PARITY -> !adminConfig.isColorParityEnabled
                    AppScreen.SPIN -> !adminConfig.isSpinEnabled
                    AppScreen.TEEN_PATTI -> !adminConfig.isTeenPattiEnabled
                    AppScreen.DRAGON_TIGER -> !adminConfig.isDragonTigerEnabled
                    AppScreen.CAR_RACING -> !adminConfig.isCarRacingEnabled
                    AppScreen.CRICKET_BETTING -> !adminConfig.isCricketBettingEnabled
                    AppScreen.BIG_SMALL -> !adminConfig.isBigSmallEnabled
                    AppScreen.FANTASY -> !adminConfig.isFantasyEnabled
                    AppScreen.LUDO -> !adminConfig.isLudoEnabled
                    AppScreen.FRUITS_SLOT -> !adminConfig.isFruitsEnabled
                    AppScreen.EAGLE_GAME -> !adminConfig.isEagleEnabled
                    AppScreen.CHICKEN_ROAD -> !adminConfig.isChickenRoadEnabled
                    AppScreen.MINES_GAME -> !adminConfig.isMinesEnabled
                    AppScreen.BALLOON_GAME -> !adminConfig.isBalloonEnabled
                    AppScreen.FORTUNE_CATCH -> !adminConfig.isFortuneCatchEnabled
                    AppScreen.ROLLX_SPIN -> !adminConfig.isRollxSpinEnabled
                    AppScreen.MULTI_HOT_5 -> !adminConfig.isMultiHot5Enabled
                    AppScreen.MINE_ISLAND -> !adminConfig.isMineIslandEnabled
                    AppScreen.LIVE_CASINO -> !adminConfig.isLiveCasinoEnabled
                    AppScreen.HOT_CRICKET -> !adminConfig.isHotCricketEnabled
                    AppScreen.TRAINX -> !adminConfig.isTrainXEnabled
                    AppScreen.TORNADO_ROULETTE -> !adminConfig.isTornadoRouletteEnabled
                    AppScreen.CARX -> !adminConfig.isCarXEnabled
                    AppScreen.BICHO -> !adminConfig.isBichoEnabled
                    AppScreen.ROLLX_SMARTSOFT -> !adminConfig.isRollxSmartEnabled
                    AppScreen.TRIPLE_CHANCE -> !adminConfig.isTripleChanceEnabled
                    AppScreen.MINI_ROULETTE -> !adminConfig.isMiniRouletteEnabled
                    AppScreen.FISH_PRAWN_CRAB -> !adminConfig.isFishPrawnCrabEnabled
                    AppScreen.POKER_ROULETTE -> !adminConfig.isPokerRouletteEnabled
                    AppScreen.ROYAL_RUMMY -> !adminConfig.isRoyalRummyEnabled
                    AppScreen.POOL_CHAMPS -> !adminConfig.isPoolChampsEnabled
                    AppScreen.SNAKES_NUMBERS -> !adminConfig.isSnakesNumbersEnabled
                    AppScreen.BINGO_SKILL -> !adminConfig.isBingoSkillEnabled
                    AppScreen.CARROM -> !adminConfig.isCarromEnabled
                    AppScreen.FRUIT_DART -> !adminConfig.isFruitDartEnabled
                    AppScreen.SPEED_CHESS -> !adminConfig.isSpeedChessEnabled
                    AppScreen.FRUIT_CHOP -> !adminConfig.isFruitChopEnabled
                    AppScreen.BLOCK_PUZZLE -> !adminConfig.isBlockPuzzleEnabled
                    AppScreen.SURFER_SHARK -> !adminConfig.isSurferSharkEnabled
                    AppScreen.DRAGONGEMS_CLASH -> !adminConfig.isDragonGemsEnabled
                    AppScreen.VORTEX -> !adminConfig.isVortexEnabled
                    AppScreen.K3_LOTTERY -> !adminConfig.isK3Enabled
                    AppScreen.FIVE_D_LOTTERY -> !adminConfig.is5DEnabled
                    AppScreen.TRX_WIN -> !adminConfig.isTrxWinEnabled
                    AppScreen.MOTO_RACING -> !adminConfig.isMotoRacingEnabled
                    AppScreen.LIMBO_91 -> !adminConfig.isLimbo91Enabled
                    AppScreen.PLINKO_91 -> !adminConfig.isPlinko91Enabled
                    AppScreen.DICE_91 -> !adminConfig.isDice91Enabled
                    AppScreen.DAMAN_HILO -> !adminConfig.isDamanHiLoEnabled
                    AppScreen.DAMAN_GOAL -> !adminConfig.isDamanGoalEnabled
                    AppScreen.DAMAN_TOWER -> !adminConfig.isDamanTowerEnabled
                    AppScreen.DAMAN_MEGA_FISHING -> !adminConfig.isDamanFishingEnabled
                    AppScreen.DAMAN_KENO -> !adminConfig.isDamanKenoEnabled
                    AppScreen.DAMAN_7UP_DOWN -> !adminConfig.isDaman7UpDownEnabled
                    AppScreen.DAMAN_JHANDI_MUNDA -> !adminConfig.isDamanJhandiMundaEnabled
                    AppScreen.DAMAN_COIN_FLIP -> !adminConfig.isDamanCoinFlipEnabled
                    AppScreen.WINFIX_EXCHANGE_CRICKET -> !adminConfig.isWinfixExchangeEnabled
                    AppScreen.WINFIX_AAA -> !adminConfig.isWinfixAaaEnabled
                    AppScreen.WINFIX_32_CARDS -> !adminConfig.isWinfix32CardsEnabled
                    AppScreen.WINFIX_TP_2020 -> !adminConfig.isWinfixTp2020Enabled
                    AppScreen.WINFIX_ANDAR_BAHAR -> !adminConfig.isWinfixAndarBaharEnabled
                    AppScreen.WINFIX_LUCKY7 -> !adminConfig.isWinfixLucky7Enabled
                    AppScreen.WINFIX_WORLI_MATKA -> !adminConfig.isWinfixWorliMatkaEnabled
                    AppScreen.WINFIX_BACCARAT -> !adminConfig.isWinfixBaccaratEnabled
                    AppScreen.BLACKJACK_21 -> !adminConfig.isBlackjackEnabled
                    AppScreen.TEXAS_HOLDEM_POKER -> !adminConfig.isTexasPokerEnabled
                    AppScreen.CRASH_DUEL_X -> !adminConfig.isCrashDuelXEnabled
                    AppScreen.FIFTY_GAME_ARENA -> selectedFiftyGameId in adminConfig.disabledFiftyGameIds
                    else -> false
                }

                val fixedViewportGames = setOf(
                    AppScreen.BALLOON_GAME,
                    AppScreen.CHICKEN_ROAD,
                    AppScreen.CRICKET_BETTING,
                    AppScreen.DRAGON_TIGER,
                    AppScreen.EAGLE_GAME,
                    AppScreen.SPIN,
                    AppScreen.TEEN_PATTI
                )

                if (isGameScreen && (adminConfig.maintenanceMode || isSpecificGameDisabled)) {
                    val lockedTitle = if (currentScreen == AppScreen.FIFTY_GAME_ARENA) {
                        com.example.model.FiftyGamesCatalog.findById(selectedFiftyGameId).name
                    } else currentScreen.title
                    MaintenanceGameLockView(
                        message = if (adminConfig.maintenanceMode) adminConfig.maintenanceMessage else "$lockedTitle is currently under maintenance by Admin.",
                        onBackHome = { currentScreen = AppScreen.HOME }
                    )
                } else CompositionLocalProvider(
                    LocalOpenAllGameHistory provides { currentScreen = AppScreen.ALL_GAME_HISTORY }
                ) {
                    val renderCurrentScreen: @Composable () -> Unit = {
                        when (currentScreen) {
                    AppScreen.AUTH, AppScreen.HOME -> {}
                    AppScreen.AVIATOR,
                    AppScreen.AVIATOR_JETX,
                    AppScreen.AVIATOR_SPACEMAN,
                    AppScreen.AVIATOR_BALLOON_X,
                    AppScreen.AVIATOR_BET_CRASH,
                    AppScreen.AVIATOR_EAGLE -> {
                        val pageProvider = currentScreen.toAviatorProviderOrNull()
                            ?: com.example.model.AviatorProvider.SPRIBE
                        AviatorScreen(
                            repository = repository,
                            provider = pageProvider,
                            onSelectProviderPage = { nextProvider ->
                                repository.setAviatorProvider(nextProvider)
                                currentScreen = nextProvider.toAppScreen()
                            },
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.COLOR_PARITY -> {
                        ColorPredictionScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.SPIN -> {
                        SpinScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TEEN_PATTI -> {
                        TeenPattiScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT },
                            onNavigateToWithdraw = { currentScreen = AppScreen.WALLET_WITHDRAW }
                        )
                    }
                    AppScreen.DRAGON_TIGER -> {
                        DragonTigerScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CAR_RACING -> {
                        CarRacingScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CRICKET_BETTING -> {
                        CricketBettingScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BIG_SMALL -> {
                        BigSmallScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FANTASY -> {
                        FantasyScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.LUDO -> {
                        LudoScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FRUITS_SLOT -> {
                        FruitsSlotScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.EAGLE_GAME -> {
                        GoldenEagleScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CHICKEN_ROAD -> {
                        ChickenRoadScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.MINES_GAME -> {
                        MinesGameScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BALLOON_GAME -> {
                        BalloonGameScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FORTUNE_CATCH -> {
                        FortuneCatchScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.ROLLX_SPIN -> {
                        RollxSpinScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.MULTI_HOT_5 -> {
                        MultiHot5Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.MINE_ISLAND -> {
                        MineIslandScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WALLET_DEPOSIT -> {
                        WalletGatewayScreen(
                            repository = repository,
                            initialTab = WalletTab.DEPOSIT,
                            initialDepositAmount = prefillDepositAmount,
                            onBack = { currentScreen = AppScreen.HOME },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                        )
                    }
                    AppScreen.WALLET_WITHDRAW -> {
                        WalletGatewayScreen(
                            repository = repository,
                            initialTab = WalletTab.WITHDRAW,
                            onBack = { currentScreen = AppScreen.HOME },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                        )
                    }
                    AppScreen.WALLET_HISTORY -> {
                        WalletGatewayScreen(
                            repository = repository,
                            initialTab = WalletTab.PASSBOOK,
                            initialPassbookFilter = "DEP_WITHDRAW",
                            onBack = { currentScreen = AppScreen.HOME },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                        )
                    }
                    AppScreen.WALLET_DEPOSIT_HISTORY -> {
                        WalletGatewayScreen(
                            repository = repository,
                            initialTab = WalletTab.PASSBOOK,
                            initialPassbookFilter = "DEPOSIT",
                            onBack = { currentScreen = AppScreen.USER_STATS },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                        )
                    }
                    AppScreen.WALLET_WITHDRAW_HISTORY -> {
                        WalletGatewayScreen(
                            repository = repository,
                            initialTab = WalletTab.PASSBOOK,
                            initialPassbookFilter = "WITHDRAWAL",
                            onBack = { currentScreen = AppScreen.USER_STATS },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                        )
                    }
                    AppScreen.ALL_GAME_HISTORY -> {
                        AllGameHistoryScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME }
                        )
                    }
                    AppScreen.USER_STATS -> {
                        UserStatsScreen(
                            user = currentUser,
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onLogout = {
                                repository.logout()
                                currentScreen = AppScreen.AUTH
                            },
                            onOpenSupport = { showSupportDialog = true },
                            onNavigate = { currentScreen = it },
                            onOpenFirstDepositPopup = { showFirstDepositPopup = true }
                        )
                    }
                    AppScreen.CHANGE_AVATAR -> {
                        ChangeAvatarScreen(
                            user = currentUser,
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS }
                        )
                    }
                    AppScreen.SETTINGS -> {
                        SettingsScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS },
                            onOpenSupport = { showSupportDialog = true },
                            onOpenLanguage = { currentScreen = AppScreen.LANGUAGE }
                        )
                    }
                    AppScreen.LANGUAGE -> {
                        LanguageScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS }
                        )
                    }
                    AppScreen.VIP_LEVEL -> {
                        VipLevelScreen(
                            user = currentUser,
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS }
                        )
                    }
                    AppScreen.PROMOTION_AGENCY -> {
                        PromotionAgencyScreen(
                            user = currentUser,
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS }
                        )
                    }
                    AppScreen.LIVE_CASINO -> {
                        LiveCasinoScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.HOT_CRICKET -> {
                        HotCricketScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TRAINX -> {
                        TrainXScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TORNADO_ROULETTE -> {
                        TornadoRouletteScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CARX -> {
                        CarXScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BICHO -> {
                        BichoScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.ROLLX_SMARTSOFT -> {
                        RollxSmartScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TRIPLE_CHANCE -> {
                        TripleChanceScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.MINI_ROULETTE -> {
                        MiniRouletteScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FISH_PRAWN_CRAB -> {
                        FishPrawnCrabScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.POKER_ROULETTE -> {
                        PokerRouletteScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.ROYAL_RUMMY -> {
                        RoyalRummyScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.POOL_CHAMPS -> {
                        PoolChampsScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.SNAKES_NUMBERS -> {
                        SnakesNumbersScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BINGO_SKILL -> {
                        BingoSkillScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CARROM -> {
                        CarromScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FRUIT_DART -> {
                        FruitDartScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.SPEED_CHESS -> {
                        SpeedChessScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FRUIT_CHOP -> {
                        FruitChopScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BLOCK_PUZZLE -> {
                        BlockPuzzleScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.SURFER_SHARK -> {
                        SurferSharkScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TOP_UP_COUPONS -> {
                        MyTopUpCouponsScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.USER_STATS },
                            onUseCouponForDeposit = { currentScreen = AppScreen.WALLET_DEPOSIT },
                            onOpenSupport = { showSupportDialog = true }
                        )
                    }
                    AppScreen.DRAGONGEMS_CLASH -> {
                        DragonGemsClashScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.VORTEX -> {
                        VortexCrashScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.K3_LOTTERY -> {
                        K3LotteryScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FIVE_D_LOTTERY -> {
                        FiveDLotteryScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TRX_WIN -> {
                        TrxWinScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.MOTO_RACING -> {
                        MotoRacingScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.LIMBO_91 -> {
                        Limbo91Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.PLINKO_91 -> {
                        Plinko91Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DICE_91 -> {
                        Dice91Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_HILO -> {
                        DamanHiLoScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_GOAL -> {
                        DamanGoalScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_TOWER -> {
                        DamanTowerScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_MEGA_FISHING -> {
                        DamanMegaFishingScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_KENO -> {
                        DamanKenoScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_7UP_DOWN -> {
                        Daman7UpDownScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_JHANDI_MUNDA -> {
                        DamanJhandiMundaScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.DAMAN_COIN_FLIP -> {
                        DamanCoinFlipScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_EXCHANGE_CRICKET -> {
                        WinfixExchangeCricketScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_AAA -> {
                        WinfixAaaScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_32_CARDS -> {
                        Winfix32CardsScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_TP_2020 -> {
                        WinfixTp2020Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_ANDAR_BAHAR -> {
                        WinfixAndarBaharScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_LUCKY7 -> {
                        WinfixLucky7Screen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_WORLI_MATKA -> {
                        WinfixWorliMatkaScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.WINFIX_BACCARAT -> {
                        WinfixBaccaratScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.BLACKJACK_21 -> {
                        BlackjackScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.TEXAS_HOLDEM_POKER -> {
                        TexasHoldemPokerScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.CRASH_DUEL_X -> {
                        CrashDuelXScreen(
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    AppScreen.FIFTY_GAME_ARENA -> {
                        FiftyGamePlayScreen(
                            gameDef = com.example.model.FiftyGamesCatalog.findById(selectedFiftyGameId),
                            repository = repository,
                            onBack = { currentScreen = AppScreen.HOME },
                            onNavigateToWallet = { currentScreen = AppScreen.WALLET_DEPOSIT }
                        )
                    }
                    else -> {
                        currentScreen = AppScreen.HOME
                    }
                        }
                    }

                    if (currentScreen in fixedViewportGames) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val viewportHeight = maxHeight
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(viewportHeight)
                                ) {
                                    renderCurrentScreen()
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    InGameBetHistorySection(
                                        screen = currentScreen,
                                        repository = repository,
                                        onOpenAllGameHistory = { currentScreen = AppScreen.ALL_GAME_HISTORY }
                                    )
                                }
                            }
                        }
                    } else {
                        renderCurrentScreen()
                    }
                }
            }

            // Floating In-App Notification Banner & Live Incoming Support Call Banner inside Scaffold content BoxScope
            val activeUserForCall = currentUser
            if (activeUserForCall != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    PlayerIncomingCallOverlay(
                        repository = repository,
                        userMobile = activeUserForCall.mobileNumber,
                        playerName = activeUserForCall.name,
                        isChatDialogOpen = showSupportDialog
                    )
                    InAppNotificationBanner(
                        banner = activeInAppBanner,
                        onClick = { item ->
                            repository.markNotificationRead(item.id)
                            repository.dismissActiveInAppBanner()
                            showNotificationsDialog = true
                        },
                        onDismiss = { repository.dismissActiveInAppBanner() }
                    )
                }
            }
        }

        // Extra First Deposit Bonus Popup
        if (showFirstDepositPopup && currentUser != null) {
            FirstDepositBonusPopup(
                user = currentUser,
                repository = repository,
                onDismiss = { showFirstDepositPopup = false },
                onSelectDepositAmount = { amount ->
                    prefillDepositAmount = amount
                    showFirstDepositPopup = false
                    currentScreen = AppScreen.WALLET_DEPOSIT
                },
                onOpenActivity = {
                    showFirstDepositPopup = false
                    currentScreen = AppScreen.VIP_LEVEL
                }
            )
        }

        // Payment Approved Congratulations Popup (Game APK)
        val approvedAlert = approvedDepositPopup
        val activeUserForPopup = currentUser
        if (approvedAlert != null && activeUserForPopup != null) {
            DepositApprovedCongratulationsDialog(
                event = approvedAlert,
                walletBalance = activeUserForPopup.wallet.totalBalance,
                onPlayGames = {
                    repository.dismissApprovedDepositPopup()
                    currentScreen = AppScreen.HOME
                },
                onDismiss = {
                    repository.dismissApprovedDepositPopup()
                }
            )
        }

        // In-App Notification Center Modal
        if (showNotificationsDialog && currentUser != null) {
            InAppNotificationCenterDialog(
                notifications = inAppNotifications,
                onMarkRead = { repository.markNotificationRead(it) },
                onMarkAllRead = { repository.markAllNotificationsRead() },
                onClearAll = { repository.clearAllNotifications() },
                onActionRoute = { route ->
                    when (route) {
                        "WALLET_DEPOSIT" -> currentScreen = AppScreen.WALLET_DEPOSIT
                        "WALLET_WITHDRAW" -> currentScreen = AppScreen.WALLET_WITHDRAW
                        "WALLET_HISTORY" -> currentScreen = AppScreen.WALLET_HISTORY
                        "PROMOTION_AGENCY" -> currentScreen = AppScreen.PROMOTION_AGENCY
                        "VIP_LEVEL" -> currentScreen = AppScreen.VIP_LEVEL
                        else -> currentScreen = AppScreen.HOME
                    }
                },
                onOpenSupport = {
                    showNotificationsDialog = false
                    supportInitialTab = 1
                    showSupportDialog = true
                },
                onDismiss = { showNotificationsDialog = false }
            )
        }

        // 24x7 Customer Service Bot Dialog (Live Chat + FAQ & Help Desk)
        if (showSupportDialog) {
            CustomerServiceBotDialog(
                repository = repository,
                initialTab = supportInitialTab,
                onDismiss = { showSupportDialog = false }
            )
        }
    }
}

@Composable
fun GamerBottomBar(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LuxuryBrushes.bottomBarTopHairline)
        )
        NavigationBar(
            containerColor = DarkBackground,
            contentColor = GoldPrimary,
            tonalElevation = 10.dp
        ) {
            NavigationBarItem(
                selected = currentScreen == AppScreen.HOME,
                onClick = { onSelect(AppScreen.HOME) },
                icon = { Icon(Icons.Default.Home, contentDescription = strings.navLobby) },
                label = { Text(strings.navLobby, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = GoldCream,
                    indicatorColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("nav_lobby")
            )

            NavigationBarItem(
                selected = currentScreen.toAviatorProviderOrNull() != null,
                onClick = { onSelect(AppScreen.AVIATOR) },
                icon = { Icon(Icons.Default.FlightTakeoff, contentDescription = strings.navAviator) },
                label = { Text(strings.navAviator, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = GoldCream,
                    indicatorColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("nav_aviator")
            )

            NavigationBarItem(
                selected = currentScreen == AppScreen.COLOR_PARITY,
                onClick = { onSelect(AppScreen.COLOR_PARITY) },
                icon = { Icon(Icons.Default.ColorLens, contentDescription = strings.navParity) },
                label = { Text(strings.navParity, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = GoldCream,
                    indicatorColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("nav_parity")
            )

            NavigationBarItem(
                selected = currentScreen == AppScreen.WALLET_DEPOSIT || currentScreen == AppScreen.WALLET_WITHDRAW || currentScreen == AppScreen.WALLET_HISTORY,
                onClick = { onSelect(AppScreen.WALLET_DEPOSIT) },
                icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = strings.navWallet) },
                label = { Text(strings.navWallet, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = GoldCream,
                    indicatorColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("nav_wallet")
            )

            NavigationBarItem(
                selected = currentScreen in setOf(AppScreen.USER_STATS, AppScreen.CHANGE_AVATAR, AppScreen.TOP_UP_COUPONS, AppScreen.SETTINGS, AppScreen.LANGUAGE, AppScreen.VIP_LEVEL),
                onClick = { onSelect(AppScreen.USER_STATS) },
                icon = { Icon(Icons.Default.Person, contentDescription = strings.navAccount) },
                label = { Text(strings.navAccount, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = GoldCream,
                    indicatorColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("nav_profile")
            )
        }
    }
}

@Composable
fun MaintenanceGameLockView(
    message: String,
    onBackHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(20.dp),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.verticalGradient(listOf(NeonRed, DarkBorder))
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(NeonRed.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = "Under Maintenance",
                        tint = NeonRed,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "⚠️ GAME UNDER MAINTENANCE",
                    color = NeonRed,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message.ifBlank { "This game is temporarily paused by Admin for maintenance." },
                    color = TextPrimary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onBackHome,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("BACK TO LOBBY (लॉबी में जाएं)", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
