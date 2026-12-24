package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.AppScreen
import com.example.BuildConfig
import com.example.data.GameRepository
import com.example.model.User
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.CUSTOM_AVATAR_ID
import com.example.ui.components.DailyCheckInStreakDialog
import com.example.ui.components.InAppNotificationCenterDialog
import com.example.ui.components.ProfileAvatarCatalog
import com.example.ui.components.ProfileAvatarImage
import com.example.ui.components.RealSafeVaultDialog
import com.example.ui.components.RedeemPromoCodeDialog
import com.example.ui.components.SupportFaqSection
import com.example.ui.components.VaultDrawerAction
import com.example.ui.components.VaultDrawerSheetContent
import com.example.model.CryptoCoin
import com.example.model.CryptoDualCurrencyFormatter
import com.example.model.CryptoHubSection
import com.example.model.CryptoRoiCalculator
import com.example.model.KycStatus
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.GmailAlertSender
import com.example.util.ImageUtils
import com.example.util.LocalAppStrings
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun UserStatsScreen(
    user: User?,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    repository: GameRepository? = null,
    onOpenSupport: () -> Unit = {},
    onNavigate: (AppScreen) -> Unit = {},
    onOpenFirstDepositPopup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    val adminConfig by (repository?.adminConfig?.collectAsState() ?: remember { mutableStateOf(null) })

    // State for interactive modals
    var showARWalletDialog by remember { mutableStateOf(false) }
    var showSafeVaultDialog by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var showGiftsDialog by remember { mutableStateOf(false) }
    var showCouponsDialog by remember { mutableStateOf(false) }
    var showGameStatsDialog by remember { mutableStateOf(false) }
    var showDailyCheckInDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var show18PlusDialog by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showKycDialog by remember { mutableStateOf(false) }

    val isMiningOnly by (repository?.isMiningOnlyMode?.collectAsState() ?: remember { mutableStateOf(false) })
    val darkThemeKey by (repository?.darkThemeKey?.collectAsState() ?: remember { mutableStateOf("LUXURY_DARK") })
    val appLanguage by (repository?.appLanguage?.collectAsState() ?: remember { mutableStateOf("en") })
    val transactions by (repository?.transactions?.collectAsState() ?: remember { mutableStateOf(emptyList()) })
    val currentThemeStyle = DarkThemeStyle.fromKey(darkThemeKey)

    val safeBalance = user?.safeVaultBalance ?: 0.0
    val inAppNotifications by (repository?.inAppNotifications?.collectAsState() ?: remember { mutableStateOf(emptyList()) })
    val unreadNotificationsCount = remember(inAppNotifications) { inAppNotifications.count { !it.isRead } }
    val canClaimCheckIn = repository?.canClaimDailyCheckIn(user) ?: false
    val cryptoPositions by (repository?.cryptoPositions?.collectAsState() ?: remember { mutableStateOf(emptyList()) })
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    val userMobile = user?.mobileNumber.orEmpty()
    val myActiveCrypto = remember(cryptoPositions, userMobile) {
        cryptoPositions.filter { it.userMobile == userMobile && it.isActive }
    }
    val walletCashInr = user?.wallet?.totalBalance ?: 0.0
    val activeInvestedInr = remember(myActiveCrypto) {
        myActiveCrypto.sumOf { it.principalInr + CryptoRoiCalculator.calculateAccruedYield(it) }
    }
    val netWorthInr = walletCashInr + activeInvestedInr + safeBalance
    val usdtRateInr = CryptoCoin.USDT.baselinePriceInr

    val handleVaultDrawerAction: (VaultDrawerAction) -> Unit = { action ->
        drawerScope.launch { drawerState.close() }
        if (action.isUpiGateway) {
            onNavigate(AppScreen.WALLET_DEPOSIT)
        } else {
            val sec = action.section ?: CryptoHubSection.NORMAL_VIP_PLANS
            repository?.setSelectedCryptoHubSection(sec)
            onNavigate(AppScreen.CRYPTO_MINING_INVEST)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isMiningOnly,
        drawerContent = {
            if (isMiningOnly) {
                VaultDrawerSheetContent(
                    user = user,
                    activeSection = null,
                    netWorthInr = netWorthInr,
                    walletCashInr = walletCashInr,
                    usdtRateInr = usdtRateInr,
                    onActionClick = handleVaultDrawerAction,
                    onClose = { drawerScope.launch { drawerState.close() } }
                )
            }
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Top Bar
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    if (isMiningOnly) {
                        IconButton(
                            onClick = { drawerScope.launch { drawerState.open() } },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("account_vault_drawer_btn")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Open Vault Menu", tint = GoldPrimary)
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.accountProfileTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            letterSpacing = 0.8.sp
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_settings_topbar_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = GoldLight)
                    }
                }
            }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Dynamic Banner (Admin Configured)
            if (!adminConfig?.bannerCustomImageUrl.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val bannerModel = remember(adminConfig?.bannerCustomImageUrl) {
                            ImageUtils.toCoilModel(adminConfig?.bannerCustomImageUrl ?: "")
                        }
                        if (bannerModel != null) {
                            AsyncImage(
                                model = bannerModel,
                                contentDescription = "Custom Profile Banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = adminConfig!!.bannerTitle.ifBlank { if (isMiningOnly) "ANGPT MINING" else "51CLUB" },
                                fontWeight = FontWeight.Black,
                                color = TextGold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isMiningOnly) "OFFICIAL CRYPTO MINING VAULT" else adminConfig!!.bannerBadge.ifBlank { "OFFICIAL 51CLUB VIP" },
                                color = GoldLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // User Info Header Card
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(GoldPrimary.copy(alpha = 0.5f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clickable { onNavigate(AppScreen.CHANGE_AVATAR) }
                            .testTag("profile_avatar_edit_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        ProfileAvatarImage(
                            user = user,
                            shape = CircleShape,
                            contentDescription = "Change Profile Avatar",
                            modifier = Modifier
                                .fillMaxSize()
                                .border(2.dp, GoldPrimary, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary)
                                .border(1.5.dp, DarkSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Change Avatar",
                                tint = DarkBackground,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        var showEditNameDialog by remember { mutableStateOf(false) }
                        var editNameInput by remember(user?.name) { mutableStateOf(user?.name ?: "") }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user?.name ?: "Player",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = TextPrimary),
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (repository != null && user != null) {
                                IconButton(
                                    onClick = {
                                        editNameInput = user.name
                                        showEditNameDialog = true
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("account_edit_name_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Account Name",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "ID: ${user?.id ?: "SG-7821"}",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (showEditNameDialog && repository != null) {
                            AlertDialog(
                                onDismissRequest = { showEditNameDialog = false },
                                title = {
                                    Text("Account Name Update Karein", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Apna sahi naam likhein taaki Account, Header aur Admin Panel me wahi show ho.",
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        OutlinedTextField(
                                            value = editNameInput,
                                            onValueChange = { editNameInput = it },
                                            label = { Text("Your Full Name") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = GoldPrimary,
                                                focusedLabelColor = GoldPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("account_edit_name_input")
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            repository.updateUserName(editNameInput)
                                                .onSuccess { updated ->
                                                    showEditNameDialog = false
                                                    Toast.makeText(context, "✅ Account Name Saved: ${updated.name}", Toast.LENGTH_SHORT).show()
                                                }
                                                .onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Invalid name", Toast.LENGTH_SHORT).show()
                                                }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                        modifier = Modifier.testTag("account_save_name_btn")
                                    ) {
                                        Text("SAVE NAME", color = DarkBackground, fontWeight = FontWeight.Black)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showEditNameDialog = false }) {
                                        Text("Cancel", color = TextSecondary)
                                    }
                                },
                                containerColor = DarkSurface
                            )
                        }
                        Text(
                            text = "+91 ${user?.mobileNumber ?: ""}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val vipLvlNum = repository?.calculateUserVipLevel(user) ?: when (user?.vipTier) {
                                com.example.model.VipTier.DIAMOND -> 5
                                com.example.model.VipTier.PLATINUM -> 4
                                com.example.model.VipTier.GOLD -> 3
                                com.example.model.VipTier.SILVER -> 2
                                else -> 1
                            }
                            Surface(
                                color = Color(user?.vipTier?.badgeColorHex ?: 0xFFCD7F32).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { onNavigate(AppScreen.VIP_LEVEL) }
                            ) {
                                Text(
                                    text = "👑 VIP $vipLvlNum",
                                    color = Color(user?.vipTier?.badgeColorHex ?: 0xFFCD7F32),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Surface(
                                color = NeonGreen.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "₹${String.format("%.2f", user?.wallet?.totalBalance ?: 0.0)}",
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (repository != null) {
                                val res = repository.refreshUserBalance()
                                res.onSuccess { u ->
                                    Toast.makeText(context, "✅ Balance Refreshed: ₹${String.format("%.2f", u.wallet.totalBalance)}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = GoldPrimary)
                    }
                }
            }

            // =========================================================================
            // 📩 GMAIL ALERT SETTINGS (DEPOSIT / WITHDRAWAL EMAIL UPDATES)
            // =========================================================================
            if (repository != null) {
                var profileGmailInput by remember(user?.email) { mutableStateOf(user?.email ?: "") }
                var profileAlertsEnabled by remember(user?.emailAlertsEnabled) { mutableStateOf(user?.emailAlertsEnabled ?: true) }
                var isEditingGmail by remember { mutableStateOf(user?.email.isNullOrBlank()) }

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
                                        text = "GMAIL DEPOSIT / WITHDRAW ALERTS",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = if (!user?.email.isNullOrBlank()) user!!.email else "Gmail ID add karein alerts ke liye",
                                        color = if (!user?.email.isNullOrBlank()) NeonGreen else TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = profileAlertsEnabled,
                                    onCheckedChange = { enabled ->
                                        profileAlertsEnabled = enabled
                                        repository.updateUserEmailPreferences(profileGmailInput, enabled)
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
                                    modifier = Modifier.testTag("profile_gmail_alerts_switch")
                                )
                                IconButton(
                                    onClick = { isEditingGmail = !isEditingGmail },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isEditingGmail) Icons.Default.Close else Icons.Default.Edit,
                                        contentDescription = "Edit Gmail",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (isEditingGmail) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = profileGmailInput,
                                onValueChange = { profileGmailInput = it.trim() },
                                label = { Text("Aapki Gmail ID (e.g. name@gmail.com)") },
                                leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = GoldPrimary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    focusedLabelColor = GoldPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_gmail_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (profileGmailInput.isNotBlank() && !GmailAlertSender.isValidEmail(profileGmailInput)) {
                                        Toast.makeText(context, "Kripya sahi Gmail ID dalein", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    repository.updateUserEmailPreferences(profileGmailInput, profileAlertsEnabled)
                                        .onSuccess {
                                            isEditingGmail = false
                                            Toast.makeText(context, "✅ Gmail ID Saved Successfully!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { e ->
                                            Toast.makeText(context, e.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_gmail_save_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SAVE GMAIL ID", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 🌟 SCREENSHOT 1 & 6: TOP 4 QUICK ACTIONS (ARWallet, Deposit, Withdraw, VIP)
            // =========================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.3f)))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileTopActionItem(
                        title = "ARWallet",
                        icon = Icons.Default.AccountBalanceWallet,
                        iconBg = Color(0xFFFF5252).copy(alpha = 0.2f),
                        iconTint = Color(0xFFFF5252),
                        onClick = { showARWalletDialog = true }
                    )
                    ProfileTopActionItem(
                        title = strings.deposit,
                        icon = Icons.Default.AddCircle,
                        iconBg = Color(0xFFFF9800).copy(alpha = 0.2f),
                        iconTint = Color(0xFFFF9800),
                        onClick = { onNavigate(AppScreen.WALLET_DEPOSIT) }
                    )
                    ProfileTopActionItem(
                        title = strings.withdraw,
                        icon = Icons.Default.CreditCard,
                        iconBg = Color(0xFF29B6F6).copy(alpha = 0.2f),
                        iconTint = Color(0xFF29B6F6),
                        onClick = { onNavigate(AppScreen.WALLET_WITHDRAW) }
                    )
                    ProfileTopActionItem(
                        title = strings.vip,
                        icon = Icons.Default.Diamond,
                        iconBg = Color(0xFF26A69A).copy(alpha = 0.2f),
                        iconTint = Color(0xFF26A69A),
                        onClick = { onNavigate(AppScreen.VIP_LEVEL) }
                    )
                }
            }

            // =========================================================================
            // 🌟 SCREENSHOT 1 & 6: SAFE CARD (0.1% daily interest rate)
            // =========================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(Color(0xFFFFB300).copy(alpha = 0.5f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSafeVaultDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFFC107).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockClock,
                            contentDescription = "Safe",
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Safe (वॉल्ट)",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "The daily interest rate is 0.1%, and the income is calculated once every 1 minutes.",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = Color(0xFFFF9800).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "₹${String.format("%.2f", safeBalance)}",
                                color = Color(0xFFFF9800),
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFFFF9800),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 🌟 SCREENSHOT 1 & 6: 4 FEATURE CARDS (Game History, Transaction, Deposit, Withdraw)
            // =========================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isMiningOnly) {
                    ProfileHistoryCard(
                        title = "Mining History",
                        subtitle = "Active plans & ROI logs",
                        icon = Icons.Default.CurrencyBitcoin,
                        iconTint = Color(0xFF42A5F5),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repository?.setSelectedCryptoHubSection(CryptoHubSection.ACTIVITY)
                            onNavigate(AppScreen.CRYPTO_MINING_INVEST)
                        }
                    )
                } else {
                    ProfileHistoryCard(
                        title = strings.allGameHistory,
                        subtitle = strings.allGameHistorySub,
                        icon = Icons.Default.ReceiptLong,
                        iconTint = Color(0xFF42A5F5),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppScreen.ALL_GAME_HISTORY) }
                    )
                }
                ProfileHistoryCard(
                    title = strings.accountStatement,
                    subtitle = strings.accountStatementSub,
                    icon = Icons.Default.SwapHoriz,
                    iconTint = Color(0xFF26A69A),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.WALLET_HISTORY) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileHistoryCard(
                    title = strings.depositStatement,
                    subtitle = strings.depositStatementSub,
                    icon = Icons.Default.BookmarkBorder,
                    iconTint = Color(0xFFEF5350),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.WALLET_DEPOSIT_HISTORY) }
                )
                ProfileHistoryCard(
                    title = strings.withdrawStatement,
                    subtitle = strings.withdrawStatementSub,
                    icon = Icons.Default.ShoppingBag,
                    iconTint = Color(0xFFFFA726),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppScreen.WALLET_WITHDRAW_HISTORY) }
                )
            }

            // =========================================================================
            // 🌟 SCREENSHOT 4: AGENCY & PROMOTION COMMISSION CENTER
            // =========================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.6f), GoldPrimary.copy(alpha = 0.6f)))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(AppScreen.PROMOTION_AGENCY) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("PROMOTION & AGENCY CENTER", fontWeight = FontWeight.Black, color = TextGold, fontSize = 13.sp)
                            Text("Total Commission: ₹25,959.84 | Subordinate Team", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = GoldPrimary)
                }
            }

            // =========================================================================
            // 🌟 SCREENSHOT 1 & 6: MENU LIST (Notification, Gifts, Coupons, Stats, Language)
            // =========================================================================
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(DarkBorder, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val isCustomPhoto = user?.avatarId == CUSTOM_AVATAR_ID && !user.customAvatarBase64.isBlank()
                    val avatarRightLabel = if (isCustomPhoto) "My Photo" else ProfileAvatarCatalog.findById(user?.avatarId).title
                    ProfileMenuRow(
                        icon = Icons.Default.AccountCircle,
                        iconTint = GoldLight,
                        title = strings.changeAvatarPhoto,
                        badge = "NEW",
                        rightText = avatarRightLabel,
                        onClick = { onNavigate(AppScreen.CHANGE_AVATAR) },
                        modifier = Modifier.testTag("account_change_avatar_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    val checkInAmt = repository?.getDailyCheckInRewardForDay(repository.getNextDailyCheckInDay(user))?.toInt() ?: 10
                    ProfileMenuRow(
                        icon = Icons.Default.CalendarMonth,
                        iconTint = GoldPrimary,
                        title = strings.checkInStreak,
                        badge = if (canClaimCheckIn) "CLAIM ₹$checkInAmt" else null,
                        rightText = "Day ${user?.dailyCheckInStreak ?: 0}/7",
                        onClick = { showDailyCheckInDialog = true },
                        modifier = Modifier.testTag("account_daily_checkin_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.MailOutline,
                        iconTint = Color(0xFFEF5350),
                        title = strings.notification,
                        badge = if (unreadNotificationsCount > 0) "$unreadNotificationsCount NEW" else inAppNotifications.size.takeIf { it > 0 }?.toString() ?: "INBOX",
                        onClick = { showNotificationDialog = true },
                        modifier = Modifier.testTag("account_notification_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.CardGiftcard,
                        iconTint = Color(0xFFFF7043),
                        title = strings.gifts,
                        badge = "PROMO",
                        onClick = { showGiftsDialog = true },
                        modifier = Modifier.testTag("account_gifts_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.ConfirmationNumber,
                        iconTint = Color(0xFFE91E63),
                        title = strings.myTopUpCoupons,
                        badge = "3",
                        onClick = { onNavigate(AppScreen.TOP_UP_COUPONS) },
                        modifier = Modifier.testTag("account_topup_coupons_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.PhoneAndroid,
                        iconTint = EmeraldAccent,
                        title = "Mobile Recharge",
                        badge = "1.5% CASHBACK",
                        rightText = "Jio • Airtel • Vi • BSNL",
                        onClick = { onNavigate(AppScreen.MOBILE_RECHARGE) },
                        modifier = Modifier.testTag("account_mobile_recharge_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    if (isMiningOnly) {
                        ProfileMenuRow(
                            icon = Icons.Default.CurrencyBitcoin,
                            iconTint = EmeraldAccent,
                            title = "Crypto Mining & Invest",
                            badge = "₹ + USDT",
                            rightText = "Normal / VIP Plans",
                            onClick = {
                                repository?.setSelectedCryptoHubSection(CryptoHubSection.NORMAL_VIP_PLANS)
                                onNavigate(AppScreen.CRYPTO_MINING_INVEST)
                            },
                            modifier = Modifier.testTag("account_crypto_invest_row")
                        )
                        HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                        ProfileMenuRow(
                            icon = Icons.Default.Folder,
                            iconTint = NeonRed,
                            title = "CCTV Camera",
                            badge = "LIVE",
                            rightText = "3-Cam DVR Folder",
                            onClick = { onNavigate(AppScreen.CCTV_CAMERA) },
                            modifier = Modifier.testTag("account_cctv_camera_folder_row")
                        )
                        HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                        ProfileMenuRow(
                            icon = Icons.Default.AccountBalance,
                            iconTint = NeonGreen,
                            title = "e-NACH & Aadhaar e-Mandate",
                            badge = "Aadhaar / NPCI",
                            rightText = "UIDAI OTP & Auto-SIP",
                            onClick = { onNavigate(AppScreen.E_NACH_MANDATE) },
                            modifier = Modifier.testTag("account_enach_mandate_row")
                        )
                        HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)
                    }

                }
            }

            // =========================================================================
            // ANGPT MINING VAULT MENU OPTION CARD (Mining-only mode)
            // =========================================================================
            if (isMiningOnly) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E131D)),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, Color(0xFF1F293B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_vault_menu_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "ANGPT MINING Vault",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(color = GoldPrimary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "₹ + USDT",
                                        color = GoldPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Surface(
                                color = Color(0xFF1F293B),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clickable { drawerScope.launch { drawerState.open() } }
                                    .testTag("account_open_drawer_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Side Drawer", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Drawer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        VaultDrawerAction.entries.forEachIndexed { idx, action ->
                            val isHighlight = idx == 0
                            Surface(
                                color = if (isHighlight) Color(0xFF1F293B) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { handleVaultDrawerAction(action) }
                                    .testTag("account_vault_option_${action.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = action.icon,
                                            contentDescription = action.title,
                                            tint = if (isHighlight) GoldPrimary else Color(0xFF94A3B8),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = action.title,
                                            color = if (isHighlight) Color.White else Color(0xFFCBD5E1),
                                            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF64748B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Net Worth", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text(
                                text = "₹${String.format(Locale.US, "%,.2f", netWorthInr)}  •  ${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(netWorthInr, usdtRateInr))} USDT",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.5.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("INR / USDT Cash", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text(
                                text = "₹${String.format(Locale.US, "%,.2f", walletCashInr)}  •  ${String.format(Locale.US, "%.2f", CryptoDualCurrencyFormatter.usdtFromInr(walletCashInr, usdtRateInr))} USDT",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(DarkBorder, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {

                    if (!isMiningOnly) {
                        ProfileMenuRow(
                            icon = Icons.Default.BarChart,
                            iconTint = Color(0xFFE53935),
                            title = strings.gameStatistics,
                            onClick = { showGameStatsDialog = true }
                        )
                        HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                        ProfileMenuRow(
                            icon = Icons.Default.CardMembership,
                            iconTint = WarningOrange,
                            title = strings.firstDepositBonus,
                            badge = "POPUP",
                            rightText = "Up to ₹5,888",
                            onClick = onOpenFirstDepositPopup,
                            modifier = Modifier.testTag("account_first_deposit_popup_row")
                        )
                        HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)
                    }

                    val kycSt = user?.kycStatus ?: KycStatus.NOT_SUBMITTED
                    ProfileMenuRow(
                        icon = Icons.Default.Badge,
                        iconTint = Color(kycSt.colorHex),
                        title = strings.kycVerification,
                        badge = when (kycSt) {
                            KycStatus.VERIFIED -> "VERIFIED"
                            KycStatus.PENDING_VERIFICATION -> "PENDING"
                            KycStatus.REJECTED -> "REJECTED"
                            KycStatus.NOT_SUBMITTED -> "SUBMIT"
                        },
                        rightText = kycSt.label,
                        onClick = { showKycDialog = true },
                        modifier = Modifier.testTag("account_kyc_menu_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.Language,
                        iconTint = Color(0xFFEF5350),
                        title = strings.languageLabel,
                        rightText = AppLanguage.fromCode(appLanguage).nativeName,
                        onClick = { onNavigate(AppScreen.LANGUAGE) },
                        modifier = Modifier.testTag("account_language_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.Settings,
                        iconTint = GoldPrimary,
                        title = strings.settingsLabel,
                        rightText = "Theme • About • 18+",
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                        modifier = Modifier.testTag("account_settings_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.DarkMode,
                        iconTint = GoldLight,
                        title = strings.themeDark,
                        badge = "DARK",
                        rightText = currentThemeStyle.label.substringBefore(" "),
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                        modifier = Modifier.testTag("account_theme_dark_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.VerifiedUser,
                        iconTint = WarningOrange,
                        title = strings.notice18Plus,
                        badge = "18+",
                        onClick = { show18PlusDialog = true },
                        modifier = Modifier.testTag("account_18plus_notice_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.Info,
                        iconTint = NeonGreen,
                        title = strings.aboutLabel,
                        rightText = if (isMiningOnly) "ANGPT MINING" else "51CLUB",
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.testTag("account_about_row")
                    )
                    HorizontalDivider(color = DarkBorder, thickness = 0.5.dp)

                    ProfileMenuRow(
                        icon = Icons.Default.NewReleases,
                        iconTint = RoyalBlue,
                        title = strings.versionLabel,
                        rightText = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        onClick = { showVersionDialog = true },
                        modifier = Modifier.testTag("account_version_row")
                    )
                }
            }

            // =========================================================================
            // 🌟 SCREENSHOT 1: "Get ₹500" SPIN ROULETTE WHEEL SHORTCUT
            // =========================================================================
            if (!isMiningOnly) {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(listOf(Color(0xFFFF5722), Color(0xFFFF9800)))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(AppScreen.SPIN) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFFFFC107), Color(0xFFFF5722)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Casino, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("GET ₹500 FREE SPIN WHEEL 🎡", fontWeight = FontWeight.Black, color = TextGold, fontSize = 13.sp)
                                Text("Daily lucky spin roulette: win instant cash rewards!", color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                        Surface(
                            color = Color(0xFFFF5722),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "GO →",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // KYC Verification Card in Account
            val currentKyc = user?.kycStatus ?: KycStatus.NOT_SUBMITTED
            val kycAccent = Color(currentKyc.colorHex)
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(kycAccent.copy(alpha = 0.7f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_kyc_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "KYC", tint = kycAccent, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("KYC VERIFICATION (केवाईसी)", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                                Text("PAN & Aadhaar Identity Verification", color = TextSecondary, fontSize = 10.5.sp)
                            }
                        }
                        Surface(
                            color = kycAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, kycAccent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = currentKyc.label.uppercase(),
                                color = kycAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (!user?.kycFullName.isNullOrBlank()) {
                        val maskedPan = user?.kycPanNumber?.let { p ->
                            if (p.length >= 6) "${p.take(2)}*****${p.takeLast(3)}" else p
                        }.orEmpty()
                        val maskedAadhaar = user?.kycAadhaarNumber?.let { a ->
                            if (a.length >= 4) "XXXX-XXXX-${a.takeLast(4)}" else a
                        }.orEmpty()
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Name: ${user?.kycFullName}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("PAN: $maskedPan • Aadhaar: $maskedAadhaar", color = TextSecondary, fontSize = 10.5.sp)
                                if (!user?.kycRemarks.isNullOrBlank()) {
                                    Text(user?.kycRemarks.orEmpty(), color = kycAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { showKycDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentKyc == KycStatus.VERIFIED) DarkCardSurface else GoldPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("account_kyc_action_btn")
                    ) {
                        Icon(
                            imageVector = if (currentKyc == KycStatus.VERIFIED) Icons.Default.CheckCircle else Icons.Default.Badge,
                            contentDescription = null,
                            tint = if (currentKyc == KycStatus.VERIFIED) NeonGreen else DarkBackground,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (currentKyc) {
                                KycStatus.VERIFIED -> "KYC VERIFIED ✅ (View Details)"
                                KycStatus.PENDING_VERIFICATION -> "PENDING ADMIN APPROVAL • UPDATE KYC"
                                KycStatus.REJECTED -> "RESUBMIT KYC DETAILS"
                                KycStatus.NOT_SUBMITTED -> "COMPLETE KYC NOW"
                            },
                            color = if (currentKyc == KycStatus.VERIFIED) NeonGreen else DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Enter Refer Code Option in Account
            if (repository != null) {
                var acctReferInput by remember { mutableStateOf("") }
                var acctIsApplyingRefer by remember { mutableStateOf(false) }
                var acctReferMsg by remember { mutableStateOf("") }
                var acctReferIsErr by remember { mutableStateOf(false) }
                val appliedReferrer = user?.referredBy.orEmpty()

                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.65f), NeonGreen.copy(alpha = 0.45f)))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_enter_refer_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🎁 ENTER REFER CODE (रेफर कोड डालें)", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Text("Referrals: ${user?.totalReferrals ?: 0}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        if (appliedReferrer == "FAILED") {
                            Surface(
                                color = NeonRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Cancel, contentDescription = "Refer Failed", tint = NeonRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Refer Failed ❌ (Rejected by Admin)",
                                        color = NeonRed,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        } else if (appliedReferrer.isNotBlank()) {
                            Surface(
                                color = NeonGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Refer Code Applied! Invited By: $appliedReferrer",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = acctReferInput,
                                onValueChange = {
                                    acctReferInput = it.uppercase()
                                    acctReferMsg = ""
                                },
                                label = { Text("Enter Refer Code / Link / Mobile", fontSize = 12.sp) },
                                placeholder = { Text("e.g. SG12345, Refer Link ya Mobile", fontSize = 12.sp) },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = NeonGreen)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonGreen,
                                    unfocusedBorderColor = DarkBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_refer_code_input")
                            )

                            Button(
                                enabled = !acctIsApplyingRefer && acctReferInput.isNotBlank(),
                                onClick = {
                                    acctIsApplyingRefer = true
                                    acctReferMsg = ""
                                    repository.applyReferralCodeInSettings(acctReferInput) { res ->
                                        acctIsApplyingRefer = false
                                        if (res.isSuccess) {
                                            val okMsg = res.getOrNull() ?: "Refer Code Applied!"
                                            acctReferIsErr = false
                                            acctReferMsg = okMsg
                                            acctReferInput = ""
                                            Toast.makeText(context, okMsg, Toast.LENGTH_LONG).show()
                                        } else {
                                            val errMsg = res.exceptionOrNull()?.message ?: "Invalid Refer Code"
                                            acctReferIsErr = true
                                            acctReferMsg = errMsg
                                            Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("account_apply_refer_code_btn")
                            ) {
                                Text(
                                    text = if (acctIsApplyingRefer) "VERIFYING..." else "APPLY REFER CODE (+BONUS)",
                                    color = DarkBackground,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }

                            if (acctReferMsg.isNotBlank()) {
                                Text(
                                    text = acctReferMsg,
                                    color = if (acctReferIsErr) NeonRed else NeonGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Refer & Earn Quick Link
            val refCode = user?.referralCode?.takeIf { it.isNotBlank() } ?: "SG${user?.mobileNumber?.takeLast(5) ?: "78210"}"
            val refLink = repository?.getReferralLinkForCode(refCode) ?: "${GameRepository.PUBLIC_APK_RELEASE_URL}?ref=$refCode"

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.5f), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("REFER & EARN (1 Refer = ₹100)", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Text("Code: $refCode", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = refLink,
                        color = TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(refLink))
                                Toast.makeText(context, "✅ Refer Link Copied!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_copy_refer_link_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy Link", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                val shareMsg = repository?.getReferralShareMessageForCode(refCode)
                                    ?: "👑 *51CLUB* 👑\n\n🎁 *Mera Refer Code use karo aur pao ₹100 Free Bonus!*\n👉 Refer Code: *$refCode*\n\n📲 APK Download Link:\n$refLink\n\n⚡ App Me Seedha Kholein:\n51club://refer?ref=$refCode"
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                                    type = "text/plain"
                                }
                                try {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Refer Link"))
                                } catch (_: Exception) {
                                    clipboardManager.setText(AnnotatedString(shareMsg))
                                    Toast.makeText(context, "✅ Refer Message & Link Copied!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_share_refer_link_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share Link", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }

            // 24x7 Customer Support Card
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(NeonGreen.copy(alpha = 0.5f), DarkBorder))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_customer_support_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SupportAgent, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("24x7 LIVE SUPPORT", fontWeight = FontWeight.Black, color = TextGold, fontSize = 13.sp)
                                Text("Instant Bot & Agent Chat", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = onOpenSupport) {
                            Icon(Icons.Default.SmartToy, contentDescription = "Open Bot", tint = GoldPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SupportFaqSection(
                        minDepositAmount = adminConfig?.minDepositAmount ?: 100.0,
                        minWithdrawalAmount = adminConfig?.minWithdrawalAmount ?: 100.0,
                        onNavigateToDeposit = { onNavigate(AppScreen.WALLET_DEPOSIT) },
                        onNavigateToWithdraw = { onNavigate(AppScreen.WALLET_WITHDRAW) },
                        onNavigateToPassbook = { onNavigate(AppScreen.WALLET_HISTORY) },
                        onOpenFullSupport = onOpenSupport,
                        isMiningApp = isMiningOnly,
                        testTagPrefix = "account_support_faq"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onOpenSupport,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("account_open_support_btn")
                    ) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open 24x7 Support Chat", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 18+ Notice Card in Account
            Responsible18PlusNoticeCard(
                onReadFull = { show18PlusDialog = true },
                compact = true,
                isMiningApp = isMiningOnly,
                modifier = Modifier.testTag("account_18plus_footer_card")
            )

            // Logout Button
            OutlinedButton(
                onClick = onLogout,
                border = ButtonDefaults.outlinedButtonBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, DarkBorder))),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = NeonRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.logout.uppercase(), color = NeonRed, fontWeight = FontWeight.Bold)
            }

            Text(
                text = "${if (isMiningOnly) "ANGPT MINING" else "51CLUB"} • v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Theme: Dark • 18+ Only",
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }
        }
    }

    // =========================================================================
    // DIALOGS & MODALS
    // =========================================================================

    // ARWallet Summary Dialog
    if (showARWalletDialog) {
        AlertDialog(
            onDismissRequest = { showARWalletDialog = false },
            containerColor = DarkSurface,
            title = {
                Text("ARWallet Account", fontWeight = FontWeight.Black, color = TextGold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Total Assets: ₹${String.format("%.2f", user?.wallet?.totalBalance ?: 0.0)}", fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("Main Wallet: ₹${String.format("%.2f", user?.wallet?.depositBalance ?: 0.0)}", color = TextSecondary)
                    Text("Bonus Wallet: ₹${String.format("%.2f", user?.wallet?.bonusBalance ?: 0.0)}", color = GoldLight)
                    Text("Safe Vault: ₹${String.format("%.2f", safeBalance)}", color = Color(0xFFFF9800))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showARWalletDialog = false
                        onNavigate(AppScreen.WALLET_DEPOSIT)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("Deposit Now", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showARWalletDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Safe Vault Dialog (Persistent 0.1% daily interest)
    if (showSafeVaultDialog && repository != null) {
        RealSafeVaultDialog(
            user = user,
            repository = repository,
            onDismiss = { showSafeVaultDialog = false }
        )
    }

    // 7-Day Daily Check-In Streak Dialog
    if (showDailyCheckInDialog && repository != null) {
        DailyCheckInStreakDialog(
            user = user,
            repository = repository,
            onDismiss = { showDailyCheckInDialog = false }
        )
    }

    // In-App Notification Center Dialog
    if (showNotificationDialog) {
        InAppNotificationCenterDialog(
            notifications = inAppNotifications,
            onMarkRead = { repository?.markNotificationRead(it) },
            onMarkAllRead = { repository?.markAllNotificationsRead() },
            onClearAll = { repository?.clearAllNotifications() },
            onActionRoute = { route ->
                when (route) {
                    "WALLET_DEPOSIT" -> onNavigate(AppScreen.WALLET_DEPOSIT)
                    "WALLET_WITHDRAW" -> onNavigate(AppScreen.WALLET_WITHDRAW)
                    "WALLET_HISTORY" -> onNavigate(AppScreen.WALLET_HISTORY)
                    "PROMOTION_AGENCY" -> onNavigate(AppScreen.PROMOTION_AGENCY)
                    "VIP_LEVEL" -> onNavigate(AppScreen.VIP_LEVEL)
                    else -> onNavigate(AppScreen.HOME)
                }
            },
            onOpenSupport = onOpenSupport,
            onDismiss = { showNotificationDialog = false }
        )
    }

    // KYC Verification Modal Dialog
    if (showKycDialog && repository != null) {
        var kycNameInput by remember(user?.kycFullName) { mutableStateOf(user?.kycFullName ?: user?.name.orEmpty()) }
        var kycPanInput by remember(user?.kycPanNumber) { mutableStateOf(user?.kycPanNumber.orEmpty()) }
        var kycAadhaarInput by remember(user?.kycAadhaarNumber) { mutableStateOf(user?.kycAadhaarNumber.orEmpty()) }
        var kycErrorMsg by remember { mutableStateOf("") }
        val kycSt = user?.kycStatus ?: KycStatus.NOT_SUBMITTED

        AlertDialog(
            onDismissRequest = { showKycDialog = false },
            containerColor = DarkSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = GoldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("KYC Verification", fontWeight = FontWeight.Black, color = GoldPrimary)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = Color(kycSt.colorHex).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(kycSt.colorHex).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Status: ${kycSt.label}",
                            color = Color(kycSt.colorHex),
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = kycNameInput,
                        onValueChange = {
                            kycNameInput = it
                            kycErrorMsg = ""
                        },
                        label = { Text("Full Name (As per PAN)") },
                        singleLine = true,
                        enabled = kycSt != KycStatus.VERIFIED,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kyc_full_name_input")
                    )

                    OutlinedTextField(
                        value = kycPanInput,
                        onValueChange = {
                            if (it.length <= 10) {
                                kycPanInput = it.uppercase()
                                kycErrorMsg = ""
                            }
                        },
                        label = { Text("PAN Number (e.g. ABCDE1234F)") },
                        singleLine = true,
                        enabled = kycSt != KycStatus.VERIFIED,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kyc_pan_input")
                    )

                    OutlinedTextField(
                        value = kycAadhaarInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            if (digits.length <= 12) {
                                kycAadhaarInput = digits
                                kycErrorMsg = ""
                            }
                        },
                        label = { Text("Aadhaar Number (12 Digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = kycSt != KycStatus.VERIFIED,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kyc_aadhaar_input")
                    )

                    if (kycErrorMsg.isNotBlank()) {
                        Text(kycErrorMsg, color = NeonRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(
                            text = "Submit karne ke baad Admin team aapki KYC verify karegi.",
                            color = TextSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                }
            },
            confirmButton = {
                if (kycSt != KycStatus.VERIFIED) {
                    Button(
                        onClick = {
                            repository.submitUserKyc(kycNameInput, kycPanInput, kycAadhaarInput)
                                .onSuccess {
                                    showKycDialog = false
                                    Toast.makeText(context, "✅ KYC Submitted for Admin Verification!", Toast.LENGTH_LONG).show()
                                }
                                .onFailure { err ->
                                    kycErrorMsg = err.message ?: "Invalid KYC details"
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("kyc_submit_btn")
                    ) {
                        Text("Submit KYC", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                } else {
                    Button(
                        onClick = { showKycDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Verified ✅", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showKycDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Real Gift / Promo Code Redemption Dialog
    if (showGiftsDialog && repository != null) {
        RedeemPromoCodeDialog(
            user = user,
            repository = repository,
            onDismiss = { showGiftsDialog = false }
        )
    }

    // Top-Up Coupons Dialog
    if (showCouponsDialog) {
        AlertDialog(
            onDismissRequest = { showCouponsDialog = false },
            containerColor = DarkSurface,
            title = {
                Text("My Top-Up Coupons", fontWeight = FontWeight.Black, color = TextGold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = DarkCardSurface)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("🎟️ EXTRA 10% ON ₹500+", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 12.sp)
                            Text("Valid on all UPI and QR Code deposits.", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = DarkCardSurface)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("🎟️ EXTRA 20% FIRST DEPOSIT", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 12.sp)
                            Text("Get up to ₹2,000 extra bonus cash.", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCouponsDialog = false
                        onNavigate(AppScreen.WALLET_DEPOSIT)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("Use in Deposit", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCouponsDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Game Statistics Dialog
    if (showGameStatsDialog) {
        AlertDialog(
            onDismissRequest = { showGameStatsDialog = false },
            containerColor = DarkSurface,
            title = {
                Text("Game Statistics", fontWeight = FontWeight.Black, color = TextGold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Total Games: ${user?.totalGamesPlayed ?: 0}", color = TextPrimary)
                    Text("Win Streak: ${user?.winStreak ?: 0} rounds 🔥", color = NeonGreen)
                    Text("Total Won: ₹${String.format("%.2f", user?.totalWonAmount ?: 0.0)}", color = GoldLight)
                    Text("Total Lost: ₹${String.format("%.2f", user?.totalLostAmount ?: 0.0)}", color = NeonRed)
                    Text("Favourite Game: Aviator Crash & WinGo 30s", color = TextSecondary)
                }
            },
            confirmButton = {
                Button(onClick = { showGameStatsDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)) {
                    Text("OK", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (show18PlusDialog) {
        Responsible18PlusDialog(
            onDismiss = { show18PlusDialog = false },
            isMiningApp = isMiningOnly
        )
    }
    if (showAboutDialog) {
        AboutAppDialog(
            onDismiss = { showAboutDialog = false },
            isMiningApp = isMiningOnly
        )
    }
    if (showVersionDialog) {
        VersionInfoDialog(
            onDismiss = { showVersionDialog = false },
            isMiningApp = isMiningOnly
        )
    }
}

@Composable
fun ProfileTopActionItem(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

@Composable
fun ProfileHistoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(DarkBorder, DarkBorder))),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(subtitle, color = TextSecondary, fontSize = 9.sp)
            }
        }
    }
}

@Composable
fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badge: String? = null,
    rightText: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Surface(
                    color = Color(0xFFEF5350),
                    shape = CircleShape
                ) {
                    Text(
                        text = badge,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (rightText != null) {
                Text(rightText, color = TextSecondary, fontSize = 11.sp)
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TextSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
